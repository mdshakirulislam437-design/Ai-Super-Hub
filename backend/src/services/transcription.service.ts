import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { SpeechToTextProvider } from '../providers/SpeechToTextProvider.adapter.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  SubtitleJobResponse,
  SubtitleLanguageDto,
  SubtitleLanguagesResponse,
  SubtitleTranscriptionJobDto
} from '../types/subtitle.types.ts';
import {
  STUDIO_SUBTITLE_LANGUAGES,
  type ValidatedTranscribeRequest
} from '../utils/subtitleValidation.ts';
import { AppHttpError } from '../utils/validation.ts';
import type { SubtitleJobStore } from './subtitleJob.store.ts';

export class TranscriptionService {
  private readonly providers: SpeechToTextProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly jobStore: SubtitleJobStore;
  private readonly activeControllers = new Map<string, AbortController>();

  constructor(
    providers: SpeechToTextProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    jobStore: SubtitleJobStore
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.jobStore = jobStore;
  }

  getLanguagesAndCapabilities(): SubtitleLanguagesResponse {
    const capabilities = this.providers.map((p) => p.getCapabilities(this.env.maxAudioUploadBytes));
    const configured = capabilities.filter((c) => c.available);

    const supportedLanguages: SubtitleLanguageDto[] = STUDIO_SUBTITLE_LANGUAGES.map((lang) => {
      const providersForLang = configured
        .filter((p) => p.supportedLanguages.includes(lang.code))
        .map((p) => p.providerId);
      return {
        ...lang,
        supportedByProviders: providersForLang
      };
    }).filter((lang) => lang.supportedByProviders.length > 0);

    const manualLanguages: SubtitleLanguageDto[] = STUDIO_SUBTITLE_LANGUAGES.map((lang) => ({
      ...lang,
      supportedByProviders: []
    }));

    return {
      success: true,
      hasConfiguredProvider: configured.length > 0,
      maxUploadBytes: this.env.maxAudioUploadBytes,
      providers: capabilities,
      supportedLanguages,
      manualLanguages
    };
  }

  async startTranscription(
    input: ValidatedTranscribeRequest,
    user: AuthenticatedUser
  ): Promise<SubtitleJobResponse> {
    const provider = this.selectProvider(input.provider);

    if (
      input.language !== 'auto' &&
      !provider.getSupportedLanguages().includes(input.language)
    ) {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_LANGUAGE',
        `Language "${input.language}" is not supported by ${provider.displayName}.`
      );
    }

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'fast',
      taskType: 'general'
    });

    const jobId = `sub_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();
    const initialJob: SubtitleTranscriptionJobDto = {
      jobId,
      userId: user.uid,
      projectId: input.projectId,
      provider: provider.providerId,
      status: 'processing',
      sourceFileName: input.fileName,
      sourceMimeType: input.mimeType,
      sourceBytes: input.audioBuffer.length,
      requestedLanguage: input.language,
      supportsCancel: true,
      supportsWordTimestamps: provider.supportsWordTimestamps(),
      hasWordTimestamps: false,
      segments: [],
      createdAt: now,
      updatedAt: now
    };

    await this.jobStore.saveJob(initialJob);
    const controller = new AbortController();
    this.activeControllers.set(jobId, controller);

    void this.executeAsyncTranscription(jobId, user.uid, provider, input, controller);

    return { success: true, job: initialJob };
  }

  async getJob(userId: string, jobId: string): Promise<SubtitleTranscriptionJobDto> {
    const job = await this.jobStore.getJob(userId, jobId);
    if (!job) {
      throw new AppHttpError(404, 'SUBTITLE_JOB_NOT_FOUND', 'Subtitle transcription job not found.');
    }
    return job;
  }

  async cancelJob(userId: string, jobId: string): Promise<SubtitleTranscriptionJobDto> {
    const existing = await this.jobStore.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'SUBTITLE_JOB_NOT_FOUND', 'Subtitle transcription job not found.');
    }
    if (existing.status === 'completed') {
      throw new AppHttpError(
        400,
        'JOB_ALREADY_COMPLETED',
        'Completed transcription jobs cannot be cancelled.'
      );
    }
    if (existing.status === 'cancelled') {
      return existing;
    }

    const controller = this.activeControllers.get(jobId);
    if (controller) {
      controller.abort();
      this.activeControllers.delete(jobId);
    }

    return this.jobStore.updateJob(userId, jobId, (prev) => ({
      ...prev,
      status: 'cancelled',
      supportsCancel: false,
      errorMessage: 'Cancelled by user.',
      updatedAt: new Date().toISOString()
    }));
  }

  private async executeAsyncTranscription(
    jobId: string,
    userId: string,
    provider: SpeechToTextProvider,
    input: ValidatedTranscribeRequest,
    controller: AbortController
  ): Promise<void> {
    try {
      const output = await provider.transcribe(
        {
          audioBuffer: input.audioBuffer,
          fileName: input.fileName,
          mimeType: input.mimeType,
          language: input.language,
          requestWordTimestamps: input.requestWordTimestamps,
          timeoutMs: this.env.sttRequestTimeoutMs
        },
        controller.signal
      );

      if (controller.signal.aborted) return;

      await this.jobStore.updateJob(userId, jobId, (prev) => {
        if (prev.status === 'cancelled') return prev;
        return {
          ...prev,
          status: 'completed',
          supportsCancel: false,
          detectedLanguage: output.detectedLanguage,
          supportsWordTimestamps: output.supportsWordTimestamps,
          hasWordTimestamps: output.hasWordTimestamps,
          segments: output.segments,
          errorMessage: undefined,
          updatedAt: new Date().toISOString()
        };
      });
    } catch (err) {
      if (controller.signal.aborted) {
        await this.jobStore.updateJob(userId, jobId, (prev) => ({
          ...prev,
          status: 'cancelled',
          supportsCancel: false,
          errorMessage: prev.errorMessage ?? 'Cancelled by user.',
          updatedAt: new Date().toISOString()
        }));
      } else {
        const message = err instanceof Error ? err.message : 'Transcription failed.';
        await this.jobStore.updateJob(userId, jobId, (prev) => ({
          ...prev,
          status: 'failed',
          supportsCancel: false,
          errorMessage: message,
          updatedAt: new Date().toISOString()
        }));
      }
    } finally {
      this.activeControllers.delete(jobId);
    }
  }

  private selectProvider(requestedId?: string): SpeechToTextProvider {
    if (requestedId) {
      const explicit = this.providers.find(
        (p) => p.providerId.toLowerCase() === requestedId.toLowerCase()
      );
      if (!explicit) {
        throw new AppHttpError(400, 'INVALID_PROVIDER', `Unknown STT provider "${requestedId}".`);
      }
      if (!explicit.isConfigured()) {
        throw new AppHttpError(
          503,
          'STT_PROVIDER_NOT_CONFIGURED',
          `${explicit.displayName} is not configured on the backend.`
        );
      }
      return explicit;
    }

    const active = this.providers.find((p) => p.isConfigured());
    if (!active) {
      throw new AppHttpError(
        503,
        'STT_PROVIDER_NOT_CONFIGURED',
        'No speech-to-text provider API key is configured on the backend. Configure OPENAI_API_KEY or STT_PROVIDER_API_KEY in backend/.env, or use Manual Subtitles / Import SRT.'
      );
    }
    return active;
  }
}
