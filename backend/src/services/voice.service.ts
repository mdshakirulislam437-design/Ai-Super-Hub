import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  AudioTtsJobResponse,
  AudioPreviewResponse
} from '../types/audio.types.ts';
import type { SubtitleJobResponse } from '../types/subtitle.types.ts';
import type {
  VoiceCapabilitiesResponse,
  VoiceDeleteHistoryResponse,
  VoiceHistoryItemDto,
  VoiceHistoryResponse,
  VoiceJobLookupResponse,
  VoiceTranslateResponse,
  VoiceTranslationJobDto
} from '../types/voice.types.ts';
import type { ValidatedTtsRequest } from '../utils/audioValidation.ts';
import type { ValidatedTranscribeRequest } from '../utils/subtitleValidation.ts';
import { STUDIO_SUBTITLE_LANGUAGES } from '../utils/subtitleValidation.ts';
import { AppHttpError, SUPPORTED_LANGUAGES, validateChatRequest } from '../utils/validation.ts';
import type { ValidatedVoiceTranslateRequest } from '../utils/voiceValidation.ts';
import type { AudioService } from './audio.service.ts';
import type { StoredAudioBinaryAsset } from './audioJob.store.ts';
import type { ChatService } from './chat.service.ts';
import type { TranscriptionService } from './transcription.service.ts';
import type { NotificationService } from './notification.service.ts';

export class VoiceService {
  private readonly audioService: AudioService;
  private readonly transcriptionService: TranscriptionService;
  private readonly chatService: ChatService;
  private readonly env: BackendEnvironment;
  private readonly notificationService?: NotificationService;
  private readonly translationJobs = new Map<string, VoiceTranslationJobDto>();
  private readonly historyByUser = new Map<string, VoiceHistoryItemDto[]>();

  constructor(
    audioService: AudioService,
    transcriptionService: TranscriptionService,
    chatService: ChatService,
    env: BackendEnvironment,
    notificationService?: NotificationService
  ) {
    this.audioService = audioService;
    this.transcriptionService = transcriptionService;
    this.chatService = chatService;
    this.env = env;
    this.notificationService = notificationService;
  }

  getCapabilities(filter?: { language?: string; style?: string }): VoiceCapabilitiesResponse {
    const audioCaps = this.audioService.getVoicesAndCapabilities(filter);
    const sttCaps = this.transcriptionService.getLanguagesAndCapabilities();
    const chatProviders = this.chatService.getProvidersStatus();

    return {
      success: true,
      supportsRealtimeStreaming: false,
      voiceChatModeLabel: 'Sequential Voice Chat (Speech -> AI -> Speech)',
      realtimeStreamingNote:
        'Full-duplex low-latency WebRTC/WebSocket streaming is not active with current providers; voice chat runs sequentially (record/transcribe -> LLM -> synthesize/speak).',
      supportsVoiceCloning: false,
      voiceCloningMessage: audioCaps.voiceCloningMessage,
      sttAvailable: sttCaps.hasConfiguredProvider,
      ttsAvailable: audioCaps.providers.some((p) => p.available),
      translationAvailable: chatProviders.some((p) => p.available),
      maxAudioUploadBytes: sttCaps.maxUploadBytes,
      sttProviders: sttCaps.providers,
      ttsProviders: audioCaps.providers,
      voices: audioCaps.voices,
      supportedLanguages: STUDIO_SUBTITLE_LANGUAGES.map((lang) => ({
        ...lang,
        supportedByProviders: sttCaps.providers
          .filter((p) => p.available && p.supportedLanguages.includes(lang.code))
          .map((p) => p.providerId)
      }))
    };
  }

  async transcribeVoice(
    input: ValidatedTranscribeRequest,
    user: AuthenticatedUser
  ): Promise<SubtitleJobResponse> {
    const res = await this.transcriptionService.startTranscription(input, user);
    this.upsertHistory(user.uid, {
      historyId: `vh_${res.job.jobId}`,
      jobId: res.job.jobId,
      userId: user.uid,
      projectId: input.projectId ?? 'default',
      kind: 'stt',
      title: input.fileName,
      text: '',
      language: input.language,
      voiceId: '',
      provider: res.job.provider,
      durationMs: 0,
      hasTimestamps: res.job.supportsWordTimestamps,
      audioUri: '',
      createdAt: res.job.createdAt
    });
    return res;
  }

  async synthesizeVoice(
    input: ValidatedTtsRequest,
    user: AuthenticatedUser
  ): Promise<AudioTtsJobResponse | AudioPreviewResponse> {
    try {
      const res = await this.audioService.synthesize(input, user);
      this.upsertHistory(user.uid, {
        historyId: `vh_${res.job.jobId}`,
        jobId: res.job.jobId,
        userId: user.uid,
        projectId: res.job.projectId,
        kind: 'tts',
        title: res.job.text.slice(0, 48) || 'Synthesized Speech',
        text: res.job.text,
        language: res.job.language,
        voiceId: res.job.voiceId,
        provider: res.job.provider,
        durationMs: res.job.durationMs,
        hasTimestamps: false,
        audioUri: `/api/v1/voice/assets/${res.job.jobId}`,
        createdAt: res.job.createdAt
      });
      if (this.notificationService && res.job.status === 'completed') {
        await this.notificationService.dispatchToUser({
          uid: user.uid,
          eventKey: `ai_voice_done:${res.job.jobId}`,
          category: 'ai_studio',
          severity: 'success',
          localizedKey: 'ai.voice.completed',
          localizedParams: { summary: res.job.text.slice(0, 48) },
          actionRoute: 'voice',
          resourceId: res.job.jobId
        });
      }
      return res;
    } catch (err) {
      if (this.notificationService) {
        const msg = err instanceof Error ? err.message : 'Voice generation failed';
        await this.notificationService
          .dispatchToUser({
            uid: user.uid,
            eventKey: `ai_voice_failed:${Date.now()}:${input.text.slice(0, 24)}`,
            category: 'ai_studio',
            severity: 'warning',
            localizedKey: 'ai.task.failed',
            localizedParams: { studioName: 'Voice Studio', reason: msg.slice(0, 120) },
            actionRoute: 'voice'
          })
          .catch(() => undefined);
      }
      throw err;
    }
  }

  async translateTranscript(
    input: ValidatedVoiceTranslateRequest,
    user: AuthenticatedUser
  ): Promise<VoiceTranslateResponse> {
    const targetEntry = SUPPORTED_LANGUAGES.find(
      (l) => l.code.toLowerCase() === input.targetLanguage
    );
    const targetName = targetEntry?.englishName ?? input.targetLanguage.toUpperCase();
    const sourceNote =
      input.sourceLanguage === 'auto'
        ? 'auto-detected source language'
        : input.sourceLanguage.toUpperCase();

    const prompt = [
      `Translate the following spoken transcript from ${sourceNote} into natural ${targetName} (${input.targetLanguage}).`,
      'Preserve meaning, speaker intent, and paragraph breaks.',
      'Return ONLY the translated text with no extra commentary or markdown wrappers.',
      '',
      input.text
    ].join('\n');

    const chatInput = validateChatRequest(
      {
        message: prompt,
        provider: input.provider,
        model: 'auto',
        responseLanguage: input.targetLanguage,
        stream: false
      },
      this.env.maxMessageLength,
      this.env.maxContextMessages,
      this.chatService.getDynamicProviderModelsMap()
    );

    const completion = await this.chatService.processChat(chatInput, user);
    const now = new Date().toISOString();
    const jobId = `trn_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const job: VoiceTranslationJobDto = {
      jobId,
      userId: user.uid,
      projectId: input.projectId,
      provider: completion.provider,
      model: completion.model,
      sourceLanguage: input.sourceLanguage,
      targetLanguage: input.targetLanguage,
      sourceText: input.text,
      translatedText: completion.message.trim(),
      status: 'completed',
      createdAt: now,
      updatedAt: now
    };
    this.translationJobs.set(jobId, job);

    this.upsertHistory(user.uid, {
      historyId: `vh_${jobId}`,
      jobId,
      userId: user.uid,
      projectId: input.projectId,
      kind: 'translation',
      title: `Translation -> ${input.targetLanguage.toUpperCase()}`,
      text: input.text,
      translatedText: job.translatedText,
      language: input.sourceLanguage,
      targetLanguage: input.targetLanguage,
      voiceId: '',
      provider: completion.provider,
      durationMs: 0,
      hasTimestamps: false,
      audioUri: '',
      createdAt: now
    });

    return { success: true, job };
  }

  async getJob(userId: string, jobId: string): Promise<VoiceJobLookupResponse> {
    if (jobId.startsWith('sub_')) {
      const job = await this.transcriptionService.getJob(userId, jobId);
      if (job.status === 'completed') {
        const joinedText = job.segments.map((s) => s.text).join('\n').trim();
        const totalDuration =
          job.segments.length > 0
            ? job.segments[job.segments.length - 1]!.endTimeMs
            : 0;
        this.upsertHistory(userId, {
          historyId: `vh_${job.jobId}`,
          jobId: job.jobId,
          userId,
          projectId: job.projectId ?? 'default',
          kind: 'stt',
          title: job.sourceFileName,
          text: joinedText,
          language: job.detectedLanguage || job.requestedLanguage,
          voiceId: '',
          provider: job.provider,
          durationMs: totalDuration,
          hasTimestamps: job.segments.length > 0 && job.segments.some((s) => s.endTimeMs > s.startTimeMs),
          audioUri: '',
          createdAt: job.createdAt
        });
      }
      return { success: true, kind: 'stt', job };
    }

    if (jobId.startsWith('trn_')) {
      const job = this.translationJobs.get(jobId);
      if (!job || job.userId !== userId) {
        throw new AppHttpError(404, 'VOICE_JOB_NOT_FOUND', 'Voice translation job not found.');
      }
      return { success: true, kind: 'translation', job };
    }

    const ttsJob = await this.audioService.getJob(userId, jobId);
    return { success: true, kind: 'tts', job: ttsJob };
  }

  async cancelJob(userId: string, jobId: string): Promise<VoiceJobLookupResponse> {
    if (jobId.startsWith('sub_')) {
      const job = await this.transcriptionService.cancelJob(userId, jobId);
      return { success: true, kind: 'stt', job };
    }

    if (jobId.startsWith('trn_')) {
      const job = this.translationJobs.get(jobId);
      if (!job || job.userId !== userId) {
        throw new AppHttpError(404, 'VOICE_JOB_NOT_FOUND', 'Voice translation job not found.');
      }
      if (job.status === 'completed') {
        throw new AppHttpError(
          400,
          'JOB_ALREADY_COMPLETED',
          'Completed voice translation jobs cannot be cancelled.'
        );
      }
      const updated: VoiceTranslationJobDto = {
        ...job,
        status: 'cancelled',
        updatedAt: new Date().toISOString()
      };
      this.translationJobs.set(jobId, updated);
      return { success: true, kind: 'translation', job: updated };
    }

    const ttsJob = await this.audioService.cancelJob(userId, jobId);
    return { success: true, kind: 'tts', job: ttsJob };
  }

  async getHistory(
    userId: string,
    projectId?: string,
    kind?: string,
    limit = 40
  ): Promise<VoiceHistoryResponse> {
    const cleanKind = kind?.trim().toLowerCase();
    const directItems = this.historyByUser.get(userId) ?? [];
    const filtered = directItems.filter((item) => {
      if (projectId && item.projectId !== projectId) return false;
      if (cleanKind && cleanKind !== 'all' && item.kind !== cleanKind) return false;
      return true;
    });
    return {
      success: true,
      items: filtered.slice(0, limit)
    };
  }

  async deleteHistory(userId: string, historyId: string): Promise<VoiceDeleteHistoryResponse> {
    const existing = this.historyByUser.get(userId) ?? [];
    const target = existing.find((h) => h.historyId === historyId || h.jobId === historyId);
    if (!target) {
      // Fallback: check if this is an owned audio TTS job directly
      try {
        await this.audioService.deleteHistory(userId, historyId);
        return { success: true, deletedId: historyId };
      } catch {
        throw new AppHttpError(404, 'VOICE_HISTORY_NOT_FOUND', 'Voice history item not found.');
      }
    }

    this.historyByUser.set(
      userId,
      existing.filter((h) => h.historyId !== target.historyId)
    );
    if (target.kind === 'tts') {
      await this.audioService.deleteHistory(userId, target.jobId).catch(() => undefined);
    }
    if (target.kind === 'translation') {
      const tJob = this.translationJobs.get(target.jobId);
      if (tJob && tJob.userId === userId) {
        this.translationJobs.delete(target.jobId);
      }
    }
    return { success: true, deletedId: target.historyId };
  }

  getAsset(userId: string, jobId: string): Promise<StoredAudioBinaryAsset | null> {
    return this.audioService.getAsset(userId, jobId);
  }

  private upsertHistory(userId: string, entry: VoiceHistoryItemDto): void {
    const list = this.historyByUser.get(userId) ?? [];
    const idx = list.findIndex((item) => item.historyId === entry.historyId);
    if (idx >= 0) {
      const next = [...list];
      next[idx] = { ...list[idx]!, ...entry };
      this.historyByUser.set(userId, next);
    } else {
      this.historyByUser.set(userId, [entry, ...list].slice(0, 100));
    }
  }
}
