import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { VideoGenerationProviderAdapter } from '../providers/VideoProvider.adapter.ts';
import type { AuthenticatedUser, ProviderId } from '../types/api.types.ts';
import type {
  RequestedVideoProviderId,
  StoryboardSubmitResponse,
  VideoCapabilitiesResponse,
  VideoGenerationJobDto,
  VideoJobSubmitResponse,
  VideoPromptEnhanceResponse
} from '../types/video.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import type {
  ValidatedImageToVideoRequest,
  ValidatedPromptEnhanceRequest,
  ValidatedStoryboardRequest,
  ValidatedTextToVideoRequest
} from '../utils/videoValidation.ts';
import type { StoredVideoBinaryAsset, VideoJobStore } from './videoJob.store.ts';
import type { NotificationService } from './notification.service.ts';

export class VideoService {
  private readonly videoAdapters: VideoGenerationProviderAdapter[];
  private readonly chatProviders: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly jobStore: VideoJobStore;
  private readonly notificationService?: NotificationService;

  constructor(
    videoAdapters: VideoGenerationProviderAdapter[],
    chatProviders: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    jobStore: VideoJobStore,
    notificationService?: NotificationService
  ) {
    this.videoAdapters = videoAdapters;
    this.chatProviders = chatProviders;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.jobStore = jobStore;
    this.notificationService = notificationService;
  }

  private async notifyVideoTerminalStatus(dto: VideoGenerationJobDto): Promise<void> {
    if (!this.notificationService) return;
    if (dto.status === 'completed') {
      await this.notificationService.dispatchToUser({
        uid: dto.userId,
        eventKey: `ai_video_done:${dto.generationId}`,
        category: 'ai_studio',
        severity: 'success',
        localizedKey: 'ai.video.completed',
        localizedParams: { summary: dto.prompt.slice(0, 60) },
        actionRoute: 'video',
        resourceId: dto.generationId
      });
    } else if (dto.status === 'failed') {
      await this.notificationService.dispatchToUser({
        uid: dto.userId,
        eventKey: `ai_video_failed:${dto.generationId}`,
        category: 'ai_studio',
        severity: 'warning',
        localizedKey: 'ai.task.failed',
        localizedParams: {
          studioName: 'Video Studio',
          reason: (dto.errorMessage ?? 'Video provider error').slice(0, 120)
        },
        actionRoute: 'video',
        resourceId: dto.generationId
      });
    }
  }

  getCapabilities(): VideoCapabilitiesResponse {
    const promptEnhanceAvailable = this.chatProviders.some(
      (p) => p.isConfigured() && p.getSupportedModels().length > 0
    );
    const providers = this.videoAdapters.map((adapter) => {
      const caps = adapter.getVideoCapabilities();
      return {
        ...caps,
        supportsPromptEnhance: caps.supportsPromptEnhance || promptEnhanceAvailable
      };
    });
    return {
      success: true,
      maxUploadBytes: this.env.maxImageUploadBytes,
      promptEnhanceAvailable,
      providers
    };
  }

  async submitTextToVideo(
    input: ValidatedTextToVideoRequest,
    user: AuthenticatedUser
  ): Promise<VideoJobSubmitResponse> {
    const adapter = this.selectCapableAdapter(input.provider, 'text_to_video');
    const caps = adapter.getVideoCapabilities();
    const modelId = this.resolveModel(input.model, caps.textToVideoModels, adapter.displayName);

    this.validateParametersAgainstCapabilities(caps, input.aspectRatio, input.durationSec);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const submitted = await adapter.submitTextToVideo({
      modelId,
      prompt: input.compositePrompt,
      aspectRatio: input.aspectRatio,
      durationSec: input.durationSec,
      timeoutMs: this.env.videoRequestTimeoutMs
    });

    const now = new Date().toISOString();
    const generationId = `vg_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const asset = submitted.videoBytes
      ? { buffer: submitted.videoBytes, mimeType: submitted.mimeType || 'video/mp4' }
      : undefined;

    const job = await this.jobStore.saveJob(
      {
        externalJobRef: submitted.externalJobRef,
        dto: {
          generationId,
          userId: user.uid,
          projectId: input.projectId,
          provider: submitted.providerId,
          model: submitted.modelId,
          generationType: 'text_to_video',
          prompt: input.prompt,
          sourceImage: '',
          generatedVideoUri: '',
          thumbnailUri: '',
          aspectRatio: input.aspectRatio,
          quality: input.quality,
          style: input.visualStyle,
          duration: submitted.durationSec,
          resolution: submitted.resolution,
          progressPercent: caps.reportsProgress ? submitted.progressPercent : undefined,
          status: submitted.status,
          supportsCancel: caps.supportsJobCancellation,
          isDemo: false,
          createdAt: now,
          updatedAt: now
        }
      },
      asset
    );

    await this.notifyVideoTerminalStatus(job);
    return { success: true, job };
  }

  async submitImageToVideo(
    input: ValidatedImageToVideoRequest,
    user: AuthenticatedUser
  ): Promise<VideoJobSubmitResponse> {
    const adapter = this.selectCapableAdapter(input.provider, 'image_to_video');
    const caps = adapter.getVideoCapabilities();
    const modelId = this.resolveModel(input.model, caps.imageToVideoModels, adapter.displayName);

    this.validateParametersAgainstCapabilities(caps, input.aspectRatio, input.durationSec);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const submitted = await adapter.submitImageToVideo({
      modelId,
      prompt: input.compositePrompt,
      aspectRatio: input.aspectRatio,
      durationSec: input.durationSec,
      imageBase64: input.image.base64,
      mimeType: input.image.mimeType,
      timeoutMs: this.env.videoRequestTimeoutMs
    });

    const now = new Date().toISOString();
    const generationId = `vg_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const asset = submitted.videoBytes
      ? { buffer: submitted.videoBytes, mimeType: submitted.mimeType || 'video/mp4' }
      : undefined;

    const job = await this.jobStore.saveJob(
      {
        externalJobRef: submitted.externalJobRef,
        dto: {
          generationId,
          userId: user.uid,
          projectId: input.projectId,
          provider: submitted.providerId,
          model: submitted.modelId,
          generationType: 'image_to_video',
          prompt: input.prompt,
          sourceImage: input.sourceImageRef,
          generatedVideoUri: '',
          thumbnailUri: '',
          aspectRatio: input.aspectRatio,
          quality: input.quality,
          style: 'cinematic',
          duration: submitted.durationSec,
          resolution: submitted.resolution,
          progressPercent: caps.reportsProgress ? submitted.progressPercent : undefined,
          status: submitted.status,
          supportsCancel: caps.supportsJobCancellation,
          isDemo: false,
          createdAt: now,
          updatedAt: now
        }
      },
      asset
    );

    await this.notifyVideoTerminalStatus(job);
    return { success: true, job };
  }

  async submitStoryboard(
    input: ValidatedStoryboardRequest,
    user: AuthenticatedUser
  ): Promise<StoryboardSubmitResponse> {
    const adapter = this.selectCapableAdapter(input.provider, 'text_to_video');
    const caps = adapter.getVideoCapabilities();
    this.validateParametersAgainstCapabilities(caps, input.aspectRatio, input.scenes[0]?.durationSec);

    const storyboardId = `sb_${randomUUID().replace(/-/g, '').slice(0, 14)}`;
    const orderedScenes = [...input.scenes].sort((a, b) => a.order - b.order);
    const executionMode: 'native_multi_scene' | 'individual_clips' =
      caps.supportsMultiSceneStoryboard ? 'native_multi_scene' : 'individual_clips';

    const jobs: VideoGenerationJobDto[] = [];
    for (const scene of orderedScenes) {
      const hasImage = Boolean(scene.image);
      const opType = hasImage ? 'image_to_video' : 'text_to_video';
      const candidateModels = hasImage ? caps.imageToVideoModels : caps.textToVideoModels;
      const modelId = this.resolveModel(input.model, candidateModels, adapter.displayName);

      this.usageLimiter.checkAndConsume({
        uid: user.uid,
        tier: user.tier,
        modelCategory: 'advanced',
        taskType: 'general'
      });

      const submitted = hasImage
        ? await adapter.submitImageToVideo({
            modelId,
            prompt: `${scene.prompt}. Visual style: ${input.visualStyle}`,
            aspectRatio: input.aspectRatio,
            durationSec: scene.durationSec,
            imageBase64: scene.image!.base64,
            mimeType: scene.image!.mimeType,
            timeoutMs: this.env.videoRequestTimeoutMs
          })
        : await adapter.submitTextToVideo({
            modelId,
            prompt: `${scene.prompt}. Visual style: ${input.visualStyle}`,
            aspectRatio: input.aspectRatio,
            durationSec: scene.durationSec,
            timeoutMs: this.env.videoRequestTimeoutMs
          });

      const now = new Date().toISOString();
      const generationId = `vg_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
      const asset = submitted.videoBytes
        ? { buffer: submitted.videoBytes, mimeType: submitted.mimeType || 'video/mp4' }
        : undefined;

      const saved = await this.jobStore.saveJob(
        {
          externalJobRef: submitted.externalJobRef,
          dto: {
            generationId,
            userId: user.uid,
            projectId: input.projectId,
            storyboardId,
            sceneOrder: scene.order,
            provider: submitted.providerId,
            model: submitted.modelId,
            generationType: opType === 'image_to_video' ? 'storyboard' : 'storyboard',
            prompt: scene.prompt,
            sourceImage: scene.sourceImageRef,
            generatedVideoUri: '',
            thumbnailUri: '',
            aspectRatio: input.aspectRatio,
            quality: input.quality,
            style: input.visualStyle,
            duration: submitted.durationSec,
            resolution: submitted.resolution,
            progressPercent: caps.reportsProgress ? submitted.progressPercent : undefined,
            status: submitted.status,
            supportsCancel: caps.supportsJobCancellation,
            isDemo: false,
            createdAt: now,
            updatedAt: now
          }
        },
        asset
      );
      jobs.push(saved);
    }

    return {
      success: true,
      storyboardId,
      executionMode,
      jobs
    };
  }

  async pollJob(userId: string, generationId: string): Promise<VideoGenerationJobDto> {
    const existing = await this.jobStore.getJob(userId, generationId);
    if (!existing) {
      throw new AppHttpError(404, 'VIDEO_JOB_NOT_FOUND', 'Video generation job not found.');
    }

    const terminalStates = new Set(['completed', 'failed', 'cancelled']);
    if (terminalStates.has(existing.dto.status)) {
      return existing.dto;
    }

    const adapter = this.videoAdapters.find((a) => a.providerId === existing.dto.provider);
    if (!adapter || !adapter.isConfigured()) {
      return existing.dto;
    }

    const caps = adapter.getVideoCapabilities();
    const poll = await adapter.pollJobStatus(
      existing.externalJobRef,
      this.env.videoRequestTimeoutMs
    );

    const asset = poll.videoBytes
      ? { buffer: poll.videoBytes, mimeType: poll.mimeType || 'video/mp4' }
      : undefined;

    const updated = await this.jobStore.updateJob(
      userId,
      generationId,
      (prev) => ({
        ...prev,
        dto: {
          ...prev.dto,
          status: poll.status,
          duration: poll.durationSec ?? prev.dto.duration,
          resolution: poll.resolution ?? prev.dto.resolution,
          progressPercent:
            caps.reportsProgress && typeof poll.progressPercent === 'number'
              ? poll.progressPercent
              : poll.status === 'completed'
                ? 100
                : prev.dto.progressPercent,
          errorMessage: poll.errorMessage ?? prev.dto.errorMessage
        }
      }),
      asset
    );

    await this.notifyVideoTerminalStatus(updated.dto);
    return updated.dto;
  }

  async cancelJob(userId: string, generationId: string): Promise<VideoGenerationJobDto> {
    const existing = await this.jobStore.getJob(userId, generationId);
    if (!existing) {
      throw new AppHttpError(404, 'VIDEO_JOB_NOT_FOUND', 'Video generation job not found.');
    }
    if (existing.dto.status === 'completed') {
      throw new AppHttpError(400, 'JOB_ALREADY_COMPLETED', 'Completed video jobs cannot be cancelled.');
    }
    if (existing.dto.status === 'cancelled') {
      return existing.dto;
    }

    const adapter = this.videoAdapters.find((a) => a.providerId === existing.dto.provider);
    const caps = adapter?.getVideoCapabilities();
    if (!adapter || !caps?.supportsJobCancellation) {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_CAPABILITY',
        'Active cancellation is not supported by this video provider.'
      );
    }

    await adapter.cancelJob(existing.externalJobRef, this.env.videoRequestTimeoutMs);
    const updated = await this.jobStore.updateJob(userId, generationId, (prev) => ({
      ...prev,
      dto: {
        ...prev.dto,
        status: 'cancelled',
        errorMessage: 'Cancelled by user.'
      }
    }));

    return updated.dto;
  }

  async listHistory(
    userId: string,
    projectId: string | undefined,
    limit: number
  ): Promise<VideoGenerationJobDto[]> {
    return this.jobStore.listHistory(userId, { projectId, limit });
  }

  async deleteHistory(userId: string, generationId: string): Promise<void> {
    await this.jobStore.deleteEntry(userId, generationId);
  }

  async getAsset(userId: string, generationId: string): Promise<StoredVideoBinaryAsset | null> {
    return this.jobStore.getAsset(userId, generationId);
  }

  async enhancePrompt(
    input: ValidatedPromptEnhanceRequest,
    user: AuthenticatedUser
  ): Promise<VideoPromptEnhanceResponse> {
    const provider = this.selectPromptProvider(input.provider);
    const models = provider.getSupportedModels();
    const targetModel =
      input.model && models.some((m) => m.id === input.model)
        ? input.model
        : models.find((m) => m.categoryId === 'fast')?.id ?? models[0]?.id;

    if (!targetModel) {
      throw new AppHttpError(
        503,
        'PROVIDER_NOT_CONFIGURED',
        'No LLM model is configured to enhance video prompts.'
      );
    }

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'fast',
      taskType: 'general'
    });

    const modeDirective = (() => {
      switch (input.mode) {
        case 'simplify':
          return 'Rewrite the video prompt into a clear, concise, single-sentence visual scene without unnecessary fluff.';
        case 'cinematic':
          return 'Enrich the video prompt with dramatic cinematography, lighting, lens framing, and smooth camera motion.';
        case 'realistic':
          return 'Enrich the video prompt with natural documentary-grade lighting, lifelike textures, and realistic motion.';
        case 'translate': {
          const lang = input.targetLanguage || 'English';
          return `Translate and polish this video generation prompt into clear, vivid ${lang} suitable for AI video models.`;
        }
        case 'enhance':
        default:
          return 'Enhance the video prompt with clear subject detail, environment, lighting, and camera movement while staying faithful to the user idea.';
      }
    })();

    const systemPrompt = [
      'You are an expert AI Video Prompt Assistant for AI Super Hub.',
      modeDirective,
      'Return ONLY the rewritten prompt text with no quotes, markdown, explanations, or preamble.'
    ].join(' ');

    const completion = await provider.generateChatCompletion({
      modelId: targetModel,
      userMessage: input.prompt,
      systemPrompt,
      context: [],
      timeoutMs: this.env.requestTimeoutMs
    });

    return {
      success: true,
      originalPrompt: input.prompt,
      enhancedPrompt: completion.text.trim() || input.prompt,
      mode: input.mode,
      provider: completion.providerId,
      model: completion.modelId
    };
  }

  private selectCapableAdapter(
    requested: RequestedVideoProviderId,
    operation: 'text_to_video' | 'image_to_video'
  ): VideoGenerationProviderAdapter {
    const supports = (adapter: VideoGenerationProviderAdapter): boolean => {
      const caps = adapter.getVideoCapabilities();
      return operation === 'text_to_video'
        ? caps.supportsTextToVideo
        : caps.supportsImageToVideo;
    };

    if (requested !== 'auto') {
      const exact = this.videoAdapters.find((a) => a.providerId === requested);
      if (!exact) {
        throw new AppHttpError(
          400,
          'UNSUPPORTED_CAPABILITY',
          `Video generation is not supported by provider "${requested}".`
        );
      }
      if (!supports(exact)) {
        throw new AppHttpError(
          400,
          'UNSUPPORTED_CAPABILITY',
          `${exact.displayName} does not support ${operation.replace(/_/g, ' ')}.`
        );
      }
      if (!exact.isConfigured()) {
        throw new AppHttpError(
          503,
          'PROVIDER_NOT_CONFIGURED',
          `${exact.displayName} is not configured on the backend server.`
        );
      }
      return exact;
    }

    const configured = this.videoAdapters.find((a) => supports(a) && a.isConfigured());
    if (!configured) {
      throw new AppHttpError(
        503,
        'PROVIDER_NOT_CONFIGURED',
        `No configured AI video provider supports ${operation.replace(/_/g, ' ')}.`
      );
    }
    return configured;
  }

  private resolveModel(
    requestedModel: string | undefined,
    allowedModels: string[],
    providerName: string
  ): string {
    if (!requestedModel) {
      const fallback = allowedModels[0];
      if (!fallback) {
        throw new AppHttpError(
          400,
          'UNSUPPORTED_CAPABILITY',
          `${providerName} has no models available for this video operation.`
        );
      }
      return fallback;
    }
    if (allowedModels.length > 0 && !allowedModels.includes(requestedModel)) {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_MODEL',
        `Model "${requestedModel}" is not available on ${providerName}.`
      );
    }
    return requestedModel;
  }

  private validateParametersAgainstCapabilities(
    caps: ReturnType<VideoGenerationProviderAdapter['getVideoCapabilities']>,
    aspectRatio: string,
    durationSec?: number
  ): void {
    if (!caps.supportedAspectRatios.includes(aspectRatio as never)) {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_ASPECT_RATIO',
        `${caps.displayName} supports aspect ratios: ${caps.supportedAspectRatios.join(', ')}.`
      );
    }
    if (
      durationSec !== undefined &&
      caps.supportedDurationsSec.length > 0 &&
      !caps.supportedDurationsSec.includes(durationSec)
    ) {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_DURATION',
        `${caps.displayName} supports durations (seconds): ${caps.supportedDurationsSec.join(', ')}.`
      );
    }
  }

  private selectPromptProvider(requested: RequestedVideoProviderId): AIProvider {
    if (requested !== 'auto' && requested !== 'custom_video') {
      const match = this.chatProviders.find((p) => p.providerId === requested);
      if (match && match.isConfigured()) return match;
    }
    const order: ProviderId[] = ['gemini', 'openai', 'claude', 'deepseek', 'other'];
    for (const id of order) {
      const candidate = this.chatProviders.find((p) => p.providerId === id);
      if (candidate && candidate.isConfigured()) return candidate;
    }
    throw new AppHttpError(
      503,
      'PROVIDER_NOT_CONFIGURED',
      'No AI text provider is configured on the backend for Prompt Assistant.'
    );
  }
}
