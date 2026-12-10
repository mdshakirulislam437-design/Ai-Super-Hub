import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import {
  VoiceCatalogProvider,
  type AudioTtsProviderAdapter
} from '../providers/AudioTtsProvider.adapter.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  AudioBatchSegmentResultDto,
  AudioBatchTtsResponse,
  AudioDeleteHistoryResponse,
  AudioHistoryResponse,
  AudioPreviewResponse,
  AudioTtsJobDto,
  AudioTtsJobResponse,
  AudioVoicesResponse
} from '../types/audio.types.ts';
import type {
  ValidatedBatchTtsRequest,
  ValidatedTtsRequest
} from '../utils/audioValidation.ts';
import { AppHttpError } from '../utils/validation.ts';
import type { AudioJobStore, StoredAudioBinaryAsset } from './audioJob.store.ts';

export class AudioGenerationJobManager {
  private readonly jobStore: AudioJobStore;

  constructor(jobStore: AudioJobStore) {
    this.jobStore = jobStore;
  }

  saveJob(job: AudioTtsJobDto, asset?: StoredAudioBinaryAsset): Promise<AudioTtsJobDto> {
    return this.jobStore.saveJob(job, asset);
  }

  async getJob(userId: string, jobId: string): Promise<AudioTtsJobDto> {
    const job = await this.jobStore.getJob(userId, jobId);
    if (!job) {
      throw new AppHttpError(404, 'AUDIO_JOB_NOT_FOUND', 'Audio synthesis job not found.');
    }
    return job;
  }

  async cancelJob(userId: string, jobId: string): Promise<AudioTtsJobDto> {
    const existing = await this.jobStore.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'AUDIO_JOB_NOT_FOUND', 'Audio synthesis job not found.');
    }
    if (existing.status === 'completed') {
      throw new AppHttpError(
        400,
        'JOB_ALREADY_COMPLETED',
        'Completed audio synthesis jobs cannot be cancelled.'
      );
    }
    if (existing.status === 'cancelled') {
      return existing;
    }
    return this.jobStore.updateJob(userId, jobId, (prev) => ({
      ...prev,
      status: 'cancelled',
      errorMessage: 'Cancelled by user.'
    }));
  }

  listHistory(userId: string, projectId?: string, limit = 40): Promise<AudioTtsJobDto[]> {
    return this.jobStore.listJobs(userId, projectId, limit);
  }

  async deleteHistory(userId: string, generationId: string): Promise<AudioDeleteHistoryResponse> {
    const deleted = await this.jobStore.deleteJob(userId, generationId);
    if (!deleted) {
      throw new AppHttpError(404, 'AUDIO_JOB_NOT_FOUND', 'Audio generation history item not found.');
    }
    return { success: true, deletedId: generationId };
  }

  getAsset(userId: string, jobId: string): Promise<StoredAudioBinaryAsset | null> {
    return this.jobStore.getAsset(userId, jobId);
  }
}

export class TTSGenerationService {
  private readonly adapters: AudioTtsProviderAdapter[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly jobManager: AudioGenerationJobManager;

  constructor(
    adapters: AudioTtsProviderAdapter[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    jobStore: AudioJobStore
  ) {
    this.adapters = adapters;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.jobManager = new AudioGenerationJobManager(jobStore);
  }

  getVoicesAndCapabilities(filter?: { language?: string; style?: string }): AudioVoicesResponse {
    const providers = this.adapters.map((a) => a.getCapabilities());
    const voices = VoiceCatalogProvider.buildCatalog(this.adapters, filter);
    return {
      success: true,
      supportsVoiceCloning: false,
      voiceCloningMessage:
        'Voice cloning is disabled until a consented, verified cloning provider is configured.',
      providers,
      voices
    };
  }

  async synthesize(
    input: ValidatedTtsRequest,
    user: AuthenticatedUser
  ): Promise<AudioTtsJobResponse | AudioPreviewResponse> {
    const adapter = this.selectAdapter(input.provider);

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'fast',
      taskType: 'general'
    });

    const jobId = `aud_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();

    try {
      const output = await adapter.synthesizeSpeech({
        text: input.text,
        language: input.language,
        voiceId: input.voiceId,
        style: input.style,
        speed: input.speed,
        pitch: input.pitch,
        pronunciationHint: input.pronunciationHint,
        timeoutMs: this.env.audioRequestTimeoutMs
      });

      const saved = await this.jobManager.saveJob(
        {
          jobId,
          userId: user.uid,
          projectId: input.projectId,
          provider: output.providerId,
          voiceId: output.voiceId,
          language: input.language,
          style: input.style,
          text: input.text,
          speed: input.speed,
          pitch: input.pitch,
          pronunciationHint: input.pronunciationHint || undefined,
          status: 'completed',
          supportsCancel: false,
          isPreview: input.isPreview,
          audioUri: '',
          mimeType: output.mimeType,
          durationMs: output.estimatedDurationMs,
          createdAt: now,
          updatedAt: now
        },
        {
          buffer: output.audioBuffer,
          mimeType: output.mimeType
        }
      );

      return { success: true, job: saved };
    } catch (err) {
      if (err instanceof AppHttpError && err.statusCode === 503) {
        throw err;
      }
      const message =
        err instanceof AppHttpError
          ? err.message
          : 'AI Voice synthesis failed unexpectedly.';
      await this.jobManager.saveJob({
        jobId,
        userId: user.uid,
        projectId: input.projectId,
        provider: adapter.providerId,
        voiceId: input.voiceId,
        language: input.language,
        style: input.style,
        text: input.text,
        speed: input.speed,
        pitch: input.pitch,
        pronunciationHint: input.pronunciationHint || undefined,
        status: 'failed',
        supportsCancel: false,
        isPreview: input.isPreview,
        audioUri: '',
        mimeType: 'audio/mpeg',
        durationMs: 0,
        errorMessage: message,
        createdAt: now,
        updatedAt: now
      });
      throw err;
    }
  }

  async synthesizeBatch(
    input: ValidatedBatchTtsRequest,
    user: AuthenticatedUser
  ): Promise<AudioBatchTtsResponse> {
    const firstAdapter = this.selectAdapter(input.segments[0]?.provider ?? 'auto');

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'fast',
      taskType: 'general'
    });

    const batchJobId = `bat_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();
    const combinedText = input.segments.map((s) => s.text).join('\n\n').slice(0, 2500);

    await this.jobManager.saveJob({
      jobId: batchJobId,
      userId: user.uid,
      projectId: input.projectId,
      provider: firstAdapter.providerId,
      voiceId: input.segments[0]?.voiceId ?? 'alloy',
      language: input.segments[0]?.language ?? 'en',
      style: input.segments[0]?.style ?? 'narration',
      text: combinedText,
      speed: input.segments[0]?.speed ?? 1.0,
      status: 'processing',
      supportsCancel: true,
      isPreview: false,
      audioUri: '',
      mimeType: 'audio/mpeg',
      durationMs: 0,
      segmentResults: [],
      createdAt: now,
      updatedAt: now
    });

    const segmentResults: AudioBatchSegmentResultDto[] = [];
    let totalDurationMs = 0;

    for (const seg of input.segments) {
      const latestBatch = await this.jobManager.getJob(user.uid, batchJobId);
      if (latestBatch.status === 'cancelled') {
        segmentResults.push({
          segmentId: seg.segmentId,
          order: seg.order,
          status: 'cancelled',
          jobId: '',
          audioUri: '',
          mimeType: 'audio/mpeg',
          durationMs: 0,
          pauseBeforeMs: seg.pauseBeforeMs,
          voiceId: seg.voiceId,
          language: seg.language,
          style: seg.style,
          errorMessage: 'Cancelled by user.'
        });
        continue;
      }

      const adapter = this.selectAdapter(seg.provider);
      const segJobId = `aud_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
      try {
        const out = await adapter.synthesizeSpeech({
          text: seg.text,
          language: seg.language,
          voiceId: seg.voiceId,
          style: seg.style,
          speed: seg.speed,
          pitch: seg.pitch,
          pronunciationHint: seg.pronunciationHint,
          timeoutMs: this.env.audioRequestTimeoutMs
        });

        const savedSeg = await this.jobManager.saveJob(
          {
            jobId: segJobId,
            userId: user.uid,
            projectId: input.projectId,
            provider: out.providerId,
            voiceId: out.voiceId,
            language: seg.language,
            style: seg.style,
            text: seg.text,
            speed: seg.speed,
            pitch: seg.pitch,
            pronunciationHint: seg.pronunciationHint || undefined,
            status: 'completed',
            supportsCancel: false,
            isPreview: false,
            audioUri: '',
            mimeType: out.mimeType,
            durationMs: out.estimatedDurationMs,
            batchJobId,
            segmentOrder: seg.order,
            pauseBeforeMs: seg.pauseBeforeMs,
            createdAt: new Date().toISOString(),
            updatedAt: new Date().toISOString()
          },
          { buffer: out.audioBuffer, mimeType: out.mimeType }
        );

        totalDurationMs += savedSeg.durationMs + seg.pauseBeforeMs;
        segmentResults.push({
          segmentId: seg.segmentId,
          order: seg.order,
          status: 'completed',
          jobId: savedSeg.jobId,
          audioUri: savedSeg.audioUri,
          mimeType: savedSeg.mimeType,
          durationMs: savedSeg.durationMs,
          pauseBeforeMs: seg.pauseBeforeMs,
          voiceId: savedSeg.voiceId,
          language: seg.language,
          style: seg.style
        });
      } catch (err) {
        const message =
          err instanceof AppHttpError ? err.message : 'Segment synthesis failed.';
        segmentResults.push({
          segmentId: seg.segmentId,
          order: seg.order,
          status: 'failed',
          jobId: segJobId,
          audioUri: '',
          mimeType: 'audio/mpeg',
          durationMs: 0,
          pauseBeforeMs: seg.pauseBeforeMs,
          voiceId: seg.voiceId,
          language: seg.language,
          style: seg.style,
          errorMessage: message
        });
      }
    }

    const completedCount = segmentResults.filter((s) => s.status === 'completed').length;
    const cancelledCount = segmentResults.filter((s) => s.status === 'cancelled').length;
    const finalStatus =
      cancelledCount > 0 && completedCount === 0
        ? 'cancelled'
        : completedCount === 0
          ? 'failed'
          : 'completed';

    const finalJob = await this.jobManager.saveJob({
      jobId: batchJobId,
      userId: user.uid,
      projectId: input.projectId,
      provider: firstAdapter.providerId,
      voiceId: input.segments[0]?.voiceId ?? 'alloy',
      language: input.segments[0]?.language ?? 'en',
      style: input.segments[0]?.style ?? 'narration',
      text: combinedText,
      speed: input.segments[0]?.speed ?? 1.0,
      status: finalStatus,
      supportsCancel: false,
      isPreview: false,
      audioUri: segmentResults.find((s) => s.audioUri)?.audioUri ?? '',
      mimeType: 'audio/mpeg',
      durationMs: totalDurationMs,
      errorMessage:
        finalStatus === 'failed' ? 'All narration segments failed to synthesize.' : undefined,
      segmentResults,
      createdAt: now,
      updatedAt: new Date().toISOString()
    });

    return { success: true, job: finalJob };
  }

  getJob(userId: string, jobId: string): Promise<AudioTtsJobDto> {
    return this.jobManager.getJob(userId, jobId);
  }

  cancelJob(userId: string, jobId: string): Promise<AudioTtsJobDto> {
    return this.jobManager.cancelJob(userId, jobId);
  }

  async getHistory(userId: string, projectId?: string, limit = 40): Promise<AudioHistoryResponse> {
    const items = await this.jobManager.listHistory(userId, projectId, limit);
    return { success: true, items };
  }

  deleteHistory(userId: string, generationId: string): Promise<AudioDeleteHistoryResponse> {
    return this.jobManager.deleteHistory(userId, generationId);
  }

  getAsset(userId: string, jobId: string): Promise<StoredAudioBinaryAsset | null> {
    return this.jobManager.getAsset(userId, jobId);
  }

  private selectAdapter(requestedProvider: string): AudioTtsProviderAdapter {
    if (requestedProvider !== 'auto') {
      const exact = this.adapters.find((a) => a.providerId === requestedProvider);
      if (!exact) {
        throw new AppHttpError(
          400,
          'UNSUPPORTED_PROVIDER',
          `TTS provider "${requestedProvider}" is not registered.`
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

    const configured = this.adapters.find((a) => a.isConfigured());
    if (!configured) {
      throw new AppHttpError(
        503,
        'PROVIDER_NOT_CONFIGURED',
        'No AI Voice TTS provider is configured on the backend server.'
      );
    }
    return configured;
  }
}

export { TTSGenerationService as AudioService };
