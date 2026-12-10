import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type {
  AuthenticatedUser,
  ChatStreamChunkDto,
  ChatSuccessResponse,
  ProviderId,
  ProviderStatusDto
} from '../types/api.types.ts';
import {
  AppHttpError,
  buildMultilingualSystemInstruction,
  detectChatScriptLanguage,
  type ValidatedChatInput
} from '../utils/validation.ts';
import { AiRouterService } from './aiRouter.service.ts';

const RETRYABLE_PROVIDER_ERROR_CODES = new Set([
  'RATE_LIMITED',
  'PROVIDER_UNAVAILABLE',
  'REQUEST_TIMEOUT'
]);

export interface ChatStreamCallbacks {
  onChunk: (chunk: ChatStreamChunkDto) => void;
  abortSignal?: AbortSignal;
}

export class ChatService {
  private readonly router: AiRouterService;
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.router = new AiRouterService(providers);
  }

  getProvidersStatus(): ProviderStatusDto[] {
    return this.providers.map((p) => p.getStatusSnapshot());
  }

  getDynamicProviderModelsMap(): Map<ProviderId, Set<string>> {
    const map = new Map<ProviderId, Set<string>>();
    for (const provider of this.providers) {
      map.set(
        provider.providerId,
        new Set(provider.getSupportedModels().map((m) => m.id))
      );
    }
    return map;
  }

  async probeAllProviders(): Promise<ProviderStatusDto[]> {
    await Promise.all(
      this.providers.map((p) =>
        p.isConfigured() ? p.probeConnection(Math.min(this.env.requestTimeoutMs, 8000)) : Promise.resolve()
      )
    );
    return this.getProvidersStatus();
  }

  async processChat(
    input: ValidatedChatInput,
    user: AuthenticatedUser
  ): Promise<ChatSuccessResponse> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider: input.provider,
      requestedModel: input.model,
      message: input.message,
      responseLanguage: input.responseLanguage,
      userTier: user.tier,
      attachments: input.attachments
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: selection.taskType
    });

    const { systemInstruction, normalizedLanguage } = buildMultilingualSystemInstruction(
      input.responseLanguage
    );

    const attachmentNote =
      input.attachments.length > 0
        ? `\n\n[Attached file metadata: ${input.attachments.map((a) => `${a.name} (${a.mimeType})`).join(', ')}]`
        : '';

    const chatInput = {
      modelId: selection.model.id,
      userMessage: `${input.message}${attachmentNote}`,
      systemPrompt: systemInstruction,
      context: input.context,
      timeoutMs: this.env.requestTimeoutMs
    };

    const candidates = [
      { provider: selection.provider, model: selection.model },
      ...selection.fallbackCandidates
    ];

    let lastError: unknown;
    for (let idx = 0; idx < candidates.length; idx++) {
      const candidate = candidates[idx];
      if (!candidate) continue;
      try {
        const completion = await candidate.provider.generateChatCompletion({
          ...chatInput,
          modelId: candidate.model.id
        });
        const fallbackUsed = idx > 0;
        const routingNotice = fallbackUsed
          ? `Switched from ${selection.provider.displayName} to ${candidate.provider.displayName} (${candidate.model.displayName}) because the primary provider was unavailable.`
          : selection.routingNotice;

        const detectedLanguage =
          normalizedLanguage === 'auto'
            ? detectChatScriptLanguage(input.message)
            : normalizedLanguage;

        return {
          success: true,
          conversationId: input.conversationId ?? `conv_${randomUUID()}`,
          provider: completion.providerId,
          model: completion.modelId,
          message: completion.text,
          detectedLanguage,
          fallbackUsed,
          routingNotice,
          streamingSupported: this.env.enableStreaming && candidate.model.supportsStreaming
        };
      } catch (err) {
        lastError = err;
        const isRetryable =
          err instanceof AppHttpError && RETRYABLE_PROVIDER_ERROR_CODES.has(err.code);
        const canFallback = input.provider === 'auto' && isRetryable && idx < candidates.length - 1;
        if (!canFallback) {
          throw err;
        }
      }
    }

    throw lastError instanceof Error
      ? lastError
      : new AppHttpError(503, 'PROVIDER_UNAVAILABLE', 'No AI provider could complete the request.');
  }

  async processChatStream(
    input: ValidatedChatInput,
    user: AuthenticatedUser,
    callbacks: ChatStreamCallbacks
  ): Promise<void> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider: input.provider,
      requestedModel: input.model,
      message: input.message,
      responseLanguage: input.responseLanguage,
      userTier: user.tier,
      attachments: input.attachments
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: selection.taskType
    });

    const { systemInstruction, normalizedLanguage } = buildMultilingualSystemInstruction(
      input.responseLanguage
    );

    const attachmentNote =
      input.attachments.length > 0
        ? `\n\n[Attached file metadata: ${input.attachments.map((a) => `${a.name} (${a.mimeType})`).join(', ')}]`
        : '';

    const conversationId = input.conversationId ?? `conv_${randomUUID()}`;
    const detectedLanguage =
      normalizedLanguage === 'auto'
        ? detectChatScriptLanguage(input.message)
        : normalizedLanguage;

    const candidates = [
      { provider: selection.provider, model: selection.model },
      ...selection.fallbackCandidates
    ];

    let lastError: unknown;
    for (let idx = 0; idx < candidates.length; idx++) {
      const candidate = candidates[idx];
      if (!candidate) continue;
      let emittedAnyDelta = false;
      const fallbackUsed = idx > 0;
      const routingNotice = fallbackUsed
        ? `Switched from ${selection.provider.displayName} to ${candidate.provider.displayName} (${candidate.model.displayName}) because the primary provider was unavailable.`
        : selection.routingNotice;

      try {
        const useStreaming = this.env.enableStreaming && candidate.model.supportsStreaming;
        const completion = useStreaming
          ? await candidate.provider.generateChatStream(
              {
                modelId: candidate.model.id,
                userMessage: `${input.message}${attachmentNote}`,
                systemPrompt: systemInstruction,
                context: input.context,
                timeoutMs: this.env.requestTimeoutMs,
                abortSignal: callbacks.abortSignal
              },
              (delta) => {
                emittedAnyDelta = true;
                callbacks.onChunk({
                  delta,
                  conversationId,
                  provider: candidate.provider.providerId,
                  model: candidate.model.id,
                  detectedLanguage,
                  done: false
                });
              }
            )
          : await (async () => {
              const nonStreamed = await candidate.provider.generateChatCompletion({
                modelId: candidate.model.id,
                userMessage: `${input.message}${attachmentNote}`,
                systemPrompt: systemInstruction,
                context: input.context,
                timeoutMs: this.env.requestTimeoutMs,
                abortSignal: callbacks.abortSignal
              });
              emittedAnyDelta = true;
              callbacks.onChunk({
                delta: nonStreamed.text,
                conversationId,
                provider: nonStreamed.providerId,
                model: nonStreamed.modelId,
                detectedLanguage,
                fallbackUsed,
                routingNotice:
                  routingNotice ??
                  (!candidate.model.supportsStreaming
                    ? `${candidate.model.displayName} does not support token streaming; returned complete response.`
                    : undefined),
                done: false
              });
              return nonStreamed;
            })();

        callbacks.onChunk({
          conversationId,
          provider: completion.providerId,
          model: completion.modelId,
          detectedLanguage,
          fallbackUsed,
          routingNotice,
          done: true
        });
        return;
      } catch (err) {
        lastError = err;
        const isRetryable =
          err instanceof AppHttpError && RETRYABLE_PROVIDER_ERROR_CODES.has(err.code);
        const canFallback =
          !emittedAnyDelta &&
          !callbacks.abortSignal?.aborted &&
          input.provider === 'auto' &&
          isRetryable &&
          idx < candidates.length - 1;
        if (!canFallback) {
          throw err;
        }
      }
    }

    throw lastError instanceof Error
      ? lastError
      : new AppHttpError(503, 'PROVIDER_UNAVAILABLE', 'No AI provider could stream the response.');
  }
}
