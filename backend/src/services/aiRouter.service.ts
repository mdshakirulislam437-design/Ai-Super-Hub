import { PROVIDER_NOT_CONFIGURED_MESSAGE, type AIProvider } from '../providers/AIProvider.interface.ts';
import type {
  ChatAttachmentMeta,
  ModelCategoryId,
  ProviderCapability,
  ProviderId,
  ProviderModelDescriptor,
  RequestedProviderId,
  SubscriptionPlanTier,
  TaskType
} from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface RouteSelectionInput {
  requestedProvider: RequestedProviderId;
  requestedModel: string;
  message: string;
  responseLanguage: string;
  userTier: SubscriptionPlanTier;
  attachments?: ChatAttachmentMeta[];
}

export interface RouteSelectionResult {
  provider: AIProvider;
  model: ProviderModelDescriptor;
  modelCategory: ModelCategoryId;
  taskType: TaskType;
  fallbackCandidates: Array<{ provider: AIProvider; model: ProviderModelDescriptor }>;
  routingNotice?: string;
}

const DEFAULT_AUTO_PRIORITY: ProviderId[] = ['gemini', 'openai', 'claude', 'deepseek', 'other'];

export class AiRouterService {
  private readonly providers: AIProvider[];

  constructor(providers: AIProvider[]) {
    this.providers = providers;
  }

  inferTaskType(
    message: string,
    requestedModel: string,
    attachments: ChatAttachmentMeta[] = []
  ): TaskType {
    const lowerModel = requestedModel.toLowerCase();
    const lowerMsg = message.toLowerCase();

    if (attachments.some((a) => a.mimeType.startsWith('image/'))) {
      return 'image_input';
    }
    if (lowerModel === 'research' || /\b(research|citations?|sources?|literature review)\b/.test(lowerMsg)) {
      return 'research';
    }
    if (
      /\b(code|kotlin|typescript|javascript|python|refactor|function|sql|regex|compile|stack trace|unit test)\b/.test(
        lowerMsg
      )
    ) {
      return 'coding';
    }
    if (
      lowerModel === 'reasoning' ||
      /\b(prove|algorithm|debug|architecture|complexity|math|analyze|compare)\b/.test(lowerMsg)
    ) {
      return 'reasoning';
    }
    if (/\b(translate|translation|অর্থ|অনুবাদ|ترجمة)\b/.test(lowerMsg)) {
      return 'translation';
    }
    if (lowerModel === 'advanced') return 'advanced';
    if (lowerModel === 'fast') return 'fast';
    return 'general';
  }

  inferModelCategory(requestedModel: string, taskType: TaskType): ModelCategoryId {
    const lower = requestedModel.toLowerCase();
    if (
      lower === 'auto' ||
      lower === 'general' ||
      lower === 'fast' ||
      lower === 'advanced' ||
      lower === 'reasoning' ||
      lower === 'research'
    ) {
      return lower;
    }

    for (const provider of this.providers) {
      const match = provider.getSupportedModels().find((m) => m.id === requestedModel);
      if (match) return match.categoryId;
    }

    if (taskType === 'coding' || taskType === 'reasoning') return 'reasoning';
    if (taskType === 'research') return 'research';
    return 'general';
  }

  selectProviderAndModel(input: RouteSelectionInput): RouteSelectionResult {
    const taskType = this.inferTaskType(
      input.message,
      input.requestedModel,
      input.attachments ?? []
    );
    const category = this.inferModelCategory(input.requestedModel, taskType);
    const configuredProviders = this.providers.filter((p) => p.isConfigured());

    if (configuredProviders.length === 0) {
      throw new AppHttpError(503, 'NO_AI_PROVIDER', 'No AI provider is currently configured.');
    }

    const isExplicitProvider = input.requestedProvider !== 'auto';
    let candidateProviders: AIProvider[];

    if (!isExplicitProvider) {
      // Order configured providers: healthy ('CONNECTED' / 'AVAILABLE') ahead of degraded ones
      const prioritized = DEFAULT_AUTO_PRIORITY
        .map((id) => configuredProviders.find((p) => p.providerId === id))
        .filter((p): p is AIProvider => Boolean(p));

      const healthy = prioritized.filter((p) => {
        const health = p.getHealthStatus();
        return health === 'CONNECTED' || health === 'AVAILABLE';
      });
      const degraded = prioritized.filter((p) => !healthy.includes(p));
      candidateProviders = [...healthy, ...degraded];
    } else {
      // Never silently switch providers when the user selected a specific provider
      const explicit = this.providers.find((p) => p.providerId === input.requestedProvider);
      if (!explicit || !explicit.isConfigured()) {
        throw new AppHttpError(
          503,
          'PROVIDER_NOT_CONFIGURED',
          PROVIDER_NOT_CONFIGURED_MESSAGE
        );
      }
      candidateProviders = [explicit];
    }

    const isCategoryRequest = new Set([
      'auto',
      'general',
      'fast',
      'advanced',
      'reasoning',
      'research'
    ]).has(input.requestedModel.toLowerCase());

    if (!isCategoryRequest) {
      for (const provider of candidateProviders) {
        const exact = provider.getSupportedModels().find((m) => m.id === input.requestedModel);
        if (exact) {
          return {
            provider,
            model: exact,
            modelCategory: exact.categoryId,
            taskType,
            fallbackCandidates: []
          };
        }
      }
      throw new AppHttpError(
        400,
        'INVALID_MODEL',
        `Requested model "${input.requestedModel}" is not available on the selected provider.`
      );
    }

    const requiredCap = this.requiredCapabilityFor(category, taskType);
    const allowAdvanced = input.userTier !== 'free';

    const rankedCandidates: Array<{ provider: AIProvider; model: ProviderModelDescriptor }> = [];
    for (const provider of candidateProviders) {
      const models = provider.getSupportedModels();
      const matched =
        models.find((m) => {
          const tierAllowed = allowAdvanced || m.categoryId !== 'advanced';
          const catMatches = category === 'auto' || m.categoryId === category;
          const capMatches = m.capabilities.includes(requiredCap);
          return tierAllowed && catMatches && capMatches;
        }) ??
        models.find((m) => {
          const tierAllowed = allowAdvanced || m.categoryId !== 'advanced';
          const catMatches = category === 'auto' || m.categoryId === category;
          return tierAllowed && catMatches && m.capabilities.includes('CHAT');
        }) ??
        models.find((m) => allowAdvanced || m.categoryId !== 'advanced') ??
        models[0];

      if (matched) {
        rankedCandidates.push({ provider, model: matched });
      }
    }

    const primary = rankedCandidates[0];
    if (!primary) {
      throw new AppHttpError(503, 'NO_AI_PROVIDER', 'No AI provider is currently configured.');
    }

    const fallbackCandidates = isExplicitProvider ? [] : rankedCandidates.slice(1);
    const routingNotice =
      !isExplicitProvider && category === 'auto'
        ? `Auto selected ${primary.provider.displayName} (${primary.model.displayName}) for ${taskType.replace('_', ' ')} task.`
        : undefined;

    return {
      provider: primary.provider,
      model: primary.model,
      modelCategory: category,
      taskType,
      fallbackCandidates,
      routingNotice
    };
  }

  private requiredCapabilityFor(category: ModelCategoryId, taskType: TaskType): ProviderCapability {
    if (taskType === 'image_input') return 'IMAGE_INPUT';
    if (category === 'fast') return 'FAST';
    if (category === 'advanced') return 'ADVANCED';
    if (category === 'reasoning' || taskType === 'reasoning') return 'REASONING';
    if (category === 'research' || taskType === 'research') return 'RESEARCH';
    if (taskType === 'coding') return 'CODING';
    if (taskType === 'translation') return 'MULTILINGUAL';
    return 'CHAT';
  }
}
