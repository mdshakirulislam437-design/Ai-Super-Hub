import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type {
  AuthenticatedUser,
  ImageAnalyzeResponse,
  ImageBackgroundRemoveResponse,
  ImageEditResponse,
  ImageGeneratedVariantDto,
  ImageGenerateResponse,
  ImageHistoryItemDto,
  ImageJobDto,
  ImageUpscaleResponse,
  ImageVariationsResponse,
  ProviderId,
  ProviderImageCapabilities,
  RequestedProviderId
} from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  extractImageDimensions,
  type ValidatedAnalyzeImageRequest,
  type ValidatedBackgroundRemoveRequest,
  type ValidatedEditImageRequest,
  type ValidatedGeneratedImageRequest,
  type ValidatedUpscaleRequest,
  type ValidatedVariationsRequest
} from '../utils/imageValidation.ts';
import type { ImageHistoryStore } from './imageHistory.store.ts';
import { InMemoryImageJobStore, type ImageJobStore } from './imageJob.store.ts';
import type { NotificationService } from './notification.service.ts';

type ImageCapabilityKey =
  | 'generate'
  | 'analyze'
  | 'edit'
  | 'image_to_image'
  | 'variations'
  | 'background_remove'
  | 'upscale';

export class ImageService {
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly historyStore: ImageHistoryStore;
  private readonly jobStore: ImageJobStore;
  private readonly notificationService?: NotificationService;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    historyStore: ImageHistoryStore,
    jobStore: ImageJobStore = new InMemoryImageJobStore(),
    notificationService?: NotificationService
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.historyStore = historyStore;
    this.jobStore = jobStore;
    this.notificationService = notificationService;
  }

  getCapabilities(): ProviderImageCapabilities[] {
    return this.providers.map((p) => p.getImageCapabilities());
  }

  async generateImage(
    input: ValidatedGeneratedImageRequest,
    user: AuthenticatedUser
  ): Promise<ImageGenerateResponse> {
    const provider = this.selectCapableProvider(input.provider, 'generate');
    const caps = provider.getImageCapabilities();
    const modelId = this.resolveModel(input.model, caps.generationModels, provider.displayName);

    const maxBatch = Math.max(1, caps.maxBatchSize ?? 1);
    const effectiveCount =
      modelId === 'dall-e-3' ? 1 : Math.min(input.count, maxBatch);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const job = await this.jobStore.createJob({
      userId: user.uid,
      operation: 'generate',
      provider: provider.providerId,
      model: modelId,
      projectId: input.projectId
    });
    const abortController = new AbortController();
    this.jobStore.registerAbortController(job.jobId, abortController);

    try {
      const batchResult = provider.generateImagesBatch
        ? await provider.generateImagesBatch({
            modelId,
            prompt: input.prompt,
            negativePrompt: input.negativePrompt,
            style: input.style,
            aspectRatio: input.aspectRatio,
            size: input.size,
            quality: input.quality,
            count: effectiveCount,
            timeoutMs: this.env.imageRequestTimeoutMs,
            abortSignal: abortController.signal
          })
        : {
            providerId: provider.providerId,
            modelId,
            items: [
              await provider.generateImage({
                modelId,
                prompt: input.prompt,
                negativePrompt: input.negativePrompt,
                style: input.style,
                aspectRatio: input.aspectRatio,
                size: input.size,
                quality: input.quality,
                count: 1,
                timeoutMs: this.env.imageRequestTimeoutMs,
                abortSignal: abortController.signal
              })
            ]
          };

      const variants: ImageGeneratedVariantDto[] = [];
      for (const output of batchResult.items) {
        const binary = Buffer.from(output.imageBase64, 'base64');
        const dims = this.safeDimensions(binary, output.mimeType);
        const historyItem = await this.historyStore.saveEntry(
          {
            userId: user.uid,
            prompt: input.prompt,
            provider: output.providerId,
            model: output.modelId,
            storageRef: '',
            imageType: 'generate',
            isFavorite: false,
            style: input.style,
            aspectRatio: input.aspectRatio,
            mimeType: output.mimeType,
            width: dims?.width,
            height: dims?.height,
            projectId: input.projectId,
            processingMethod: 'provider_ai'
          },
          { buffer: binary, mimeType: output.mimeType }
        );
        variants.push({
          id: historyItem.id,
          imageBase64: output.imageBase64,
          mimeType: output.mimeType,
          storageRef: historyItem.storageRef,
          revisedPrompt: output.revisedPrompt,
          historyItem
        });
      }

      await this.jobStore.updateJob(user.uid, job.jobId, (prev) => ({
        ...prev,
        status: 'completed',
        progressPercent: 100,
        resultIds: variants.map((v) => v.id)
      }));

      if (this.notificationService) {
        await this.notificationService.dispatchToUser({
          uid: user.uid,
          eventKey: `ai_image_done:${job.jobId}`,
          category: 'ai_studio',
          severity: 'success',
          localizedKey: 'ai.image.completed',
          localizedParams: { summary: input.prompt.slice(0, 60) },
          actionRoute: 'image',
          resourceId: job.jobId
        });
      }

      const primary = variants[0]!;
      return {
        success: true,
        id: primary.id,
        jobId: job.jobId,
        provider: primary.historyItem.provider,
        model: primary.historyItem.model,
        prompt: input.prompt,
        imageBase64: primary.imageBase64,
        mimeType: primary.mimeType,
        storageRef: primary.storageRef,
        createdAt: primary.historyItem.createdAt,
        revisedPrompt: primary.revisedPrompt,
        historyItem: primary.historyItem,
        variants
      };
    } catch (err) {
      await this.markJobFailed(user.uid, job.jobId, err);
      throw err;
    } finally {
      this.jobStore.clearAbortController(job.jobId);
    }
  }

  async analyzeImage(
    input: ValidatedAnalyzeImageRequest,
    user: AuthenticatedUser
  ): Promise<ImageAnalyzeResponse> {
    const provider = this.selectCapableProvider(input.provider, 'analyze');
    const caps = provider.getImageCapabilities();
    const modelId = this.resolveModel(input.model, caps.analysisModels, provider.displayName);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'general',
      taskType: 'image_input'
    });

    const systemPrompt =
      'You are AI Super Hub Vision Assistant. Analyze the provided image accurately and clearly. Answer strictly from visual evidence, extract readable text accurately when asked, and support follow-up questions in the user language.';

    const output = await provider.analyzeImage({
      modelId,
      prompt: input.prompt,
      imageBase64: input.image.base64,
      mimeType: input.image.mimeType,
      systemPrompt,
      followUpContext: input.followUpContext,
      timeoutMs: this.env.imageRequestTimeoutMs
    });

    const historyItem = await this.historyStore.saveEntry({
      userId: user.uid,
      prompt: input.prompt,
      provider: output.providerId,
      model: output.modelId,
      storageRef: `local://analysis/${Date.now()}`,
      imageType: 'analyze',
      isFavorite: false,
      mimeType: input.image.mimeType,
      width: input.image.width,
      height: input.image.height
    });

    return {
      success: true,
      id: historyItem.id,
      provider: output.providerId,
      model: output.modelId,
      prompt: input.prompt,
      analysis: output.analysis,
      mimeType: input.image.mimeType,
      createdAt: historyItem.createdAt,
      historyItem
    };
  }

  async editImage(
    input: ValidatedEditImageRequest,
    user: AuthenticatedUser
  ): Promise<ImageEditResponse> {
    const modeKey = input.mode === 'image_to_image' ? 'image_to_image' : 'edit';
    const provider = this.selectCapableProvider(input.provider, modeKey);
    const caps = provider.getImageCapabilities();
    const modelId = this.resolveModel(input.model, caps.editingModels, provider.displayName);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const job = await this.jobStore.createJob({
      userId: user.uid,
      operation: input.mode,
      provider: provider.providerId,
      model: modelId,
      projectId: input.projectId
    });
    const abortController = new AbortController();
    this.jobStore.registerAbortController(job.jobId, abortController);

    try {
      const output = await provider.editImage({
        modelId,
        prompt: input.prompt,
        imageBase64: input.image.base64,
        mimeType: input.image.mimeType,
        mode: input.mode,
        editMode: input.editMode,
        style: input.style,
        aspectRatio: input.aspectRatio,
        strength: input.strength,
        timeoutMs: this.env.imageRequestTimeoutMs,
        abortSignal: abortController.signal
      });

      const binary = Buffer.from(output.imageBase64, 'base64');
      const dims = this.safeDimensions(binary, output.mimeType);
      const historyItem = await this.historyStore.saveEntry(
        {
          userId: user.uid,
          prompt: input.prompt,
          provider: output.providerId,
          model: output.modelId,
          storageRef: '',
          imageType: input.mode,
          isFavorite: false,
          style: input.style,
          aspectRatio: input.aspectRatio,
          mimeType: output.mimeType,
          width: dims?.width,
          height: dims?.height,
          projectId: input.projectId,
          parentImageId: input.parentImageId,
          processingMethod: 'provider_ai'
        },
        { buffer: binary, mimeType: output.mimeType }
      );

      await this.jobStore.updateJob(user.uid, job.jobId, (prev) => ({
        ...prev,
        status: 'completed',
        progressPercent: 100,
        resultIds: [historyItem.id]
      }));

      return {
        success: true,
        id: historyItem.id,
        jobId: job.jobId,
        provider: output.providerId,
        model: output.modelId,
        prompt: input.prompt,
        imageType: input.mode,
        imageBase64: output.imageBase64,
        mimeType: output.mimeType,
        storageRef: historyItem.storageRef,
        createdAt: historyItem.createdAt,
        historyItem
      };
    } catch (err) {
      await this.markJobFailed(user.uid, job.jobId, err);
      throw err;
    } finally {
      this.jobStore.clearAbortController(job.jobId);
    }
  }

  async generateVariations(
    input: ValidatedVariationsRequest,
    user: AuthenticatedUser
  ): Promise<ImageVariationsResponse> {
    const provider = this.selectCapableProvider(input.provider, 'variations');
    const caps = provider.getImageCapabilities();
    const candidateModels = caps.editingModels.length > 0 ? caps.editingModels : caps.generationModels;
    const modelId = this.resolveModel(input.model, candidateModels, provider.displayName);
    const count = Math.min(input.count, Math.max(1, caps.maxBatchSize ?? 4));

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const job = await this.jobStore.createJob({
      userId: user.uid,
      operation: 'variations',
      provider: provider.providerId,
      model: modelId,
      projectId: input.projectId
    });
    const abortController = new AbortController();
    this.jobStore.registerAbortController(job.jobId, abortController);

    try {
      const batch = await provider.generateVariations({
        modelId,
        imageBase64: input.image.base64,
        mimeType: input.image.mimeType,
        variationType: input.variationType,
        prompt: input.prompt,
        style: input.style,
        count,
        timeoutMs: this.env.imageRequestTimeoutMs,
        abortSignal: abortController.signal
      });

      const variants: ImageGeneratedVariantDto[] = [];
      for (const output of batch.items) {
        const binary = Buffer.from(output.imageBase64, 'base64');
        const dims = this.safeDimensions(binary, output.mimeType);
        const promptLabel =
          input.prompt || `Variation (${input.variationType})`;
        const historyItem = await this.historyStore.saveEntry(
          {
            userId: user.uid,
            prompt: promptLabel,
            provider: output.providerId,
            model: output.modelId,
            storageRef: '',
            imageType: 'variations',
            isFavorite: false,
            style: input.style,
            mimeType: output.mimeType,
            width: dims?.width,
            height: dims?.height,
            projectId: input.projectId,
            parentImageId: input.parentImageId,
            processingMethod: 'provider_ai'
          },
          { buffer: binary, mimeType: output.mimeType }
        );
        variants.push({
          id: historyItem.id,
          imageBase64: output.imageBase64,
          mimeType: output.mimeType,
          storageRef: historyItem.storageRef,
          revisedPrompt: output.revisedPrompt,
          historyItem
        });
      }

      const doneJob = await this.jobStore.updateJob(user.uid, job.jobId, (prev) => ({
        ...prev,
        status: 'completed',
        progressPercent: 100,
        resultIds: variants.map((v) => v.id)
      }));

      return {
        success: true,
        jobId: doneJob.jobId,
        provider: batch.providerId,
        model: batch.modelId,
        variationType: input.variationType,
        variants,
        createdAt: doneJob.updatedAt
      };
    } catch (err) {
      await this.markJobFailed(user.uid, job.jobId, err);
      throw err;
    } finally {
      this.jobStore.clearAbortController(job.jobId);
    }
  }

  async removeBackground(
    input: ValidatedBackgroundRemoveRequest,
    user: AuthenticatedUser
  ): Promise<ImageBackgroundRemoveResponse> {
    const provider = this.selectCapableProvider(input.provider, 'background_remove');
    const caps = provider.getImageCapabilities();
    const candidateModels = caps.editingModels.length > 0 ? caps.editingModels : caps.generationModels;
    const modelId = this.resolveModel(input.model, candidateModels, provider.displayName);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const job = await this.jobStore.createJob({
      userId: user.uid,
      operation: 'background_remove',
      provider: provider.providerId,
      model: modelId,
      projectId: input.projectId
    });
    const abortController = new AbortController();
    this.jobStore.registerAbortController(job.jobId, abortController);

    try {
      const output = await provider.removeBackground({
        modelId,
        imageBase64: input.image.base64,
        mimeType: input.image.mimeType,
        outputFormat: input.outputFormat,
        timeoutMs: this.env.imageRequestTimeoutMs,
        abortSignal: abortController.signal
      });

      const binary = Buffer.from(output.imageBase64, 'base64');
      const dims = this.safeDimensions(binary, output.mimeType);
      const historyItem = await this.historyStore.saveEntry(
        {
          userId: user.uid,
          prompt: 'Background removed (transparent PNG)',
          provider: output.providerId,
          model: output.modelId,
          storageRef: '',
          imageType: 'background_remove',
          isFavorite: false,
          mimeType: output.mimeType,
          width: dims?.width,
          height: dims?.height,
          projectId: input.projectId,
          parentImageId: input.parentImageId,
          processingMethod: 'provider_ai_alpha'
        },
        { buffer: binary, mimeType: output.mimeType }
      );

      await this.jobStore.updateJob(user.uid, job.jobId, (prev) => ({
        ...prev,
        status: 'completed',
        progressPercent: 100,
        resultIds: [historyItem.id]
      }));

      return {
        success: true,
        id: historyItem.id,
        jobId: job.jobId,
        provider: output.providerId,
        model: output.modelId,
        imageBase64: output.imageBase64,
        mimeType: output.mimeType,
        hasTransparency: output.hasTransparency ?? output.mimeType === 'image/png',
        storageRef: historyItem.storageRef,
        createdAt: historyItem.createdAt,
        historyItem
      };
    } catch (err) {
      await this.markJobFailed(user.uid, job.jobId, err);
      throw err;
    } finally {
      this.jobStore.clearAbortController(job.jobId);
    }
  }

  async upscaleImage(
    input: ValidatedUpscaleRequest,
    user: AuthenticatedUser
  ): Promise<ImageUpscaleResponse> {
    const provider = this.selectCapableProvider(input.provider, 'upscale');
    const caps = provider.getImageCapabilities();
    const candidateModels = caps.editingModels.length > 0 ? caps.editingModels : caps.generationModels;
    const modelId = this.resolveModel(input.model, candidateModels, provider.displayName);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'advanced',
      taskType: 'general'
    });

    const job = await this.jobStore.createJob({
      userId: user.uid,
      operation: 'upscale',
      provider: provider.providerId,
      model: modelId,
      projectId: input.projectId
    });
    const abortController = new AbortController();
    this.jobStore.registerAbortController(job.jobId, abortController);

    try {
      const output = await provider.upscaleImage({
        modelId,
        imageBase64: input.image.base64,
        mimeType: input.image.mimeType,
        scaleFactor: input.scaleFactor,
        detailEnhancement: input.detailEnhancement,
        noiseReduction: input.noiseReduction,
        sharpening: input.sharpening,
        timeoutMs: this.env.imageRequestTimeoutMs,
        abortSignal: abortController.signal
      });

      const binary = Buffer.from(output.imageBase64, 'base64');
      const dims = this.safeDimensions(binary, output.mimeType);
      const outW = dims?.width ?? (input.image.width ? input.image.width * input.scaleFactor : undefined);
      const outH = dims?.height ?? (input.image.height ? input.image.height * input.scaleFactor : undefined);

      const historyItem = await this.historyStore.saveEntry(
        {
          userId: user.uid,
          prompt: `AI Upscale ${input.scaleFactor}x`,
          provider: output.providerId,
          model: output.modelId,
          storageRef: '',
          imageType: 'upscale',
          isFavorite: false,
          mimeType: output.mimeType,
          width: outW,
          height: outH,
          projectId: input.projectId,
          parentImageId: input.parentImageId,
          processingMethod: 'provider_ai_upscale'
        },
        { buffer: binary, mimeType: output.mimeType }
      );

      await this.jobStore.updateJob(user.uid, job.jobId, (prev) => ({
        ...prev,
        status: 'completed',
        progressPercent: 100,
        resultIds: [historyItem.id]
      }));

      return {
        success: true,
        id: historyItem.id,
        jobId: job.jobId,
        provider: output.providerId,
        model: output.modelId,
        scaleFactor: input.scaleFactor,
        width: outW,
        height: outH,
        processingMethod: 'provider_ai_upscale',
        imageBase64: output.imageBase64,
        mimeType: output.mimeType,
        storageRef: historyItem.storageRef,
        createdAt: historyItem.createdAt,
        historyItem
      };
    } catch (err) {
      await this.markJobFailed(user.uid, job.jobId, err);
      throw err;
    } finally {
      this.jobStore.clearAbortController(job.jobId);
    }
  }

  async getJob(userId: string, jobId: string): Promise<ImageJobDto> {
    const job = await this.jobStore.getJob(userId, jobId);
    if (!job) {
      throw new AppHttpError(404, 'IMAGE_JOB_NOT_FOUND', 'Image job not found.');
    }
    return job;
  }

  async cancelJob(userId: string, jobId: string): Promise<ImageJobDto> {
    return this.jobStore.cancelJob(userId, jobId);
  }

  async listHistory(
    userId: string,
    limit: number,
    favoritesOnly: boolean,
    projectId?: string
  ): Promise<ImageHistoryItemDto[]> {
    const items = await this.historyStore.listEntries(userId, { limit, favoritesOnly });
    if (projectId) {
      return items.filter((item) => item.projectId === projectId);
    }
    return items;
  }

  async setFavorite(
    userId: string,
    imageId: string,
    isFavorite: boolean
  ): Promise<ImageHistoryItemDto> {
    return this.historyStore.toggleFavorite(userId, imageId, isFavorite);
  }

  async deleteHistoryItem(userId: string, imageId: string): Promise<void> {
    await this.historyStore.deleteEntry(userId, imageId);
  }

  async getAsset(userId: string, imageId: string) {
    return this.historyStore.getAsset(userId, imageId);
  }

  private safeDimensions(
    binary: Buffer,
    mimeType: string
  ): { width: number; height: number } | null {
    if (mimeType === 'image/png' || mimeType === 'image/jpeg' || mimeType === 'image/webp') {
      return extractImageDimensions(binary, mimeType);
    }
    return null;
  }

  private async markJobFailed(userId: string, jobId: string, err: unknown): Promise<void> {
    const message = err instanceof Error ? err.message : 'Image job failed.';
    const isCancelled = err instanceof AppHttpError && err.code === 'STREAM_CANCELLED';
    await this.jobStore
      .updateJob(userId, jobId, (prev) =>
        prev.status === 'cancelled'
          ? prev
          : {
              ...prev,
              status: isCancelled ? 'cancelled' : 'failed',
              errorMessage: message
            }
      )
      .catch(() => undefined);
    if (!isCancelled && this.notificationService) {
      await this.notificationService
        .dispatchToUser({
          uid: userId,
          eventKey: `ai_image_failed:${jobId}`,
          category: 'ai_studio',
          severity: 'warning',
          localizedKey: 'ai.task.failed',
          localizedParams: { studioName: 'Image Studio', reason: message.slice(0, 120) },
          actionRoute: 'image',
          resourceId: jobId
        })
        .catch(() => undefined);
    }
  }

  private selectCapableProvider(
    requested: RequestedProviderId,
    capability: ImageCapabilityKey
  ): AIProvider {
    const supportsOp = (provider: AIProvider): boolean => {
      const caps = provider.getImageCapabilities();
      switch (capability) {
        case 'generate':
          return caps.supportsGeneration;
        case 'analyze':
          return caps.supportsAnalysis;
        case 'edit':
          return caps.supportsEditing;
        case 'image_to_image':
          return caps.supportsImageToImage;
        case 'variations':
          return caps.supportsVariations === true;
        case 'background_remove':
          return caps.supportsBackgroundRemove === true;
        case 'upscale':
          return caps.supportsUpscale === true;
      }
    };

    if (requested !== 'auto') {
      const target = this.providers.find((p) => p.providerId === requested);
      if (!target) {
        throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unknown AI provider "${requested}".`);
      }
      if (!supportsOp(target)) {
        throw new AppHttpError(
          400,
          'UNSUPPORTED_CAPABILITY',
          `${target.displayName} does not support ${capability.replace(/_/g, ' ')}.`
        );
      }
      if (!target.isConfigured()) {
        throw new AppHttpError(
          503,
          'PROVIDER_NOT_CONFIGURED',
          `${target.displayName} is not configured on the backend server.`
        );
      }
      return target;
    }

    const preferredOrder: ProviderId[] = ['gemini', 'openai', 'claude', 'other', 'deepseek'];
    for (const id of preferredOrder) {
      const candidate = this.providers.find((p) => p.providerId === id);
      if (candidate && supportsOp(candidate) && candidate.isConfigured()) {
        return candidate;
      }
    }

    throw new AppHttpError(
      503,
      'PROVIDER_NOT_CONFIGURED',
      `No configured AI provider currently supports ${capability.replace(/_/g, ' ')}.`
    );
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
          `${providerName} has no image models available for this operation.`
        );
      }
      return fallback;
    }
    if (allowedModels.length > 0 && !allowedModels.includes(requestedModel)) {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_MODEL',
        `Model "${requestedModel}" is not supported for this image operation on ${providerName}.`
      );
    }
    return requestedModel;
  }
}
