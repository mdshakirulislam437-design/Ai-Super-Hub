import assert from 'node:assert/strict';
import test from 'node:test';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import type { ProviderChatInput, ProviderChatOutput, ProviderCapability, ProviderModelDescriptor } from '../src/types/api.types.ts';
import { OpenAIAudioTtsAdapter, VoiceCatalogProvider, type AudioTtsProviderAdapter } from '../src/providers/AudioTtsProvider.adapter.ts';
import { OpenAIWhisperSttProvider, type SpeechToTextProvider } from '../src/providers/SpeechToTextProvider.adapter.ts';
import { AudioService } from '../src/services/audio.service.ts';
import { InMemoryAudioJobStore } from '../src/services/audioJob.store.ts';
import { ChatService } from '../src/services/chat.service.ts';
import { InMemorySubtitleJobStore } from '../src/services/subtitleJob.store.ts';
import { TranscriptionService } from '../src/services/transcription.service.ts';
import { VoiceService } from '../src/services/voice.service.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { validateTtsRequest } from '../src/utils/audioValidation.ts';
import { parseMultipartFormData, validateTranscribePayload } from '../src/utils/subtitleValidation.ts';
import {
  assertNoVoiceCloningRequested,
  assertValidVoiceId,
  validateVoiceTranslateRequest
} from '../src/utils/voiceValidation.ts';

function buildPureEnv(): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 8080,
    serviceName: 'AI Super Hub Backend',
    allowedOrigins: [],
    firebaseProjectId: '',
    firestoreDatabaseId: '(default)',
    allowDevAuthBypass: false,
    enableStreaming: false,
    requestTimeoutMs: 10_000,
    imageRequestTimeoutMs: 10_000,
    videoRequestTimeoutMs: 10_000,
    audioRequestTimeoutMs: 10_000,
    sttRequestTimeoutMs: 10_000,
    maxImageUploadBytes: 5 * 1024 * 1024,
    maxAudioUploadBytes: 1024 * 1024,
    maxMessageLength: 8000,
    maxContextMessages: 12,
    rateLimitWindowMs: 60_000,
    rateLimitMaxRequests: 60,
    usageLimits: {
      freeDaily: 100,
      monthlyDaily: 500,
      sixMonthDaily: 1000,
      perModelDaily: { advanced: 50, reasoning: 50, research: 50 },
      perTaskDaily: { reasoning: 50, research: 50 }
    },
    providerKeys: { gemini: '', openai: '', anthropic: '', deepseek: '' },
    otherProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: 'Other' },
    videoProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: 'Video' },
    audioProvider: { apiKey: '', baseUrl: '', modelId: 'tts-1', displayName: 'TTS' },
    sttProvider: { apiKey: '', baseUrl: '', modelId: 'whisper-1', displayName: 'STT' }
  };
}

function buildValidWavBuffer(): Buffer {
  const header = Buffer.alloc(44);
  header.write('RIFF', 0, 'ascii');
  header.writeUInt32LE(36, 4);
  header.write('WAVE', 8, 'ascii');
  header.write('fmt ', 12, 'ascii');
  header.writeUInt32LE(16, 16);
  header.writeUInt16LE(1, 20);
  header.writeUInt16LE(1, 22);
  header.writeUInt32LE(16000, 24);
  header.writeUInt32LE(32000, 28);
  header.writeUInt16LE(2, 32);
  header.writeUInt16LE(16, 34);
  header.write('data', 36, 'ascii');
  header.writeUInt32LE(0, 40);
  return header;
}

test('Part 11 validation supports German (de), enforces cloning guard, and validates audio uploads', () => {
  const ttsDe = validateTtsRequest({ text: 'Guten Morgen', language: 'de', voiceId: 'nova', speed: 1.1 }, false);
  assert.equal(ttsDe.language, 'de');
  assert.equal(ttsDe.voiceId, 'nova');

  const trDe = validateVoiceTranslateRequest({
    text: 'Hello friend',
    sourceLanguage: 'en',
    targetLanguage: 'de'
  });
  assert.equal(trDe.targetLanguage, 'de');

  assert.throws(
    () => assertNoVoiceCloningRequested({ cloneVoice: true }),
    /Voice cloning and speaker impersonation are disabled/
  );
  assert.throws(
    () => assertNoVoiceCloningRequested({ impersonateSpeaker: 'celebrity' }),
    /Voice cloning and speaker impersonation are disabled/
  );
  assert.throws(() => assertValidVoiceId('../etc/passwd'), /Invalid voice job/);

  const boundary = '----VoiceBoundary';
  const badBuf = Buffer.from(
    `--${boundary}\r\nContent-Disposition: form-data; name="language"\r\n\r\nde\r\n` +
      `--${boundary}\r\nContent-Disposition: form-data; name="file"; filename="bad.wav"\r\nContent-Type: audio/wav\r\n\r\n` +
      `not-wav-data\r\n--${boundary}--\r\n`,
    'utf8'
  );
  const parsedBad = parseMultipartFormData(badBuf, `multipart/form-data; boundary=${boundary}`);
  assert.throws(() => validateTranscribePayload(parsedBad, 1024 * 1024), /valid audio or video container/);
});

test('Voice catalog includes German (de) and unconfigured capabilities honestly report unavailable & sequential-only', () => {
  const env = buildPureEnv();
  const tracker = new UsageLimitTracker(env.usageLimits);
  const audioService = new AudioService([new OpenAIAudioTtsAdapter('')], env, tracker, new InMemoryAudioJobStore());
  const sttService = new TranscriptionService(
    [new OpenAIWhisperSttProvider('')],
    env,
    tracker,
    new InMemorySubtitleJobStore()
  );
  const chatService = new ChatService([], env, tracker);
  const voiceService = new VoiceService(audioService, sttService, chatService, env);

  const caps = voiceService.getCapabilities();
  assert.equal(caps.supportsRealtimeStreaming, false);
  assert.equal(caps.supportsVoiceCloning, false);
  assert.equal(caps.sttAvailable, false);
  assert.equal(caps.ttsAvailable, false);
  assert.equal(caps.translationAvailable, false);
  assert.ok(caps.supportedLanguages.some((l) => l.code === 'de'));
  const deVoices = VoiceCatalogProvider.buildCatalog([new OpenAIAudioTtsAdapter('')], { language: 'de' });
  assert.ok(deVoices.length > 0);
  assert.equal(deVoices[0]?.available, false);
});

test('VoiceService executes transcribe, synthesize, translate, job lookup, history delete, and cross-user isolation', async () => {
  const env = buildPureEnv();
  const tracker = new UsageLimitTracker(env.usageLimits);
  const userA: AuthenticatedUser = { uid: 'user-a', email: 'a@example.com', tier: 'free', isDevBypass: false };
  const userB: AuthenticatedUser = { uid: 'user-b', email: 'b@example.com', tier: 'free', isDevBypass: false };

  const mockStt: SpeechToTextProvider = {
    providerId: 'mock-stt',
    displayName: 'Mock STT',
    isConfigured: () => true,
    supportsWordTimestamps: () => true,
    getSupportedLanguages: () => ['en', 'bn', 'de'],
    getCapabilities: (maxBytes) => ({
      providerId: 'mock-stt',
      displayName: 'Mock STT',
      available: true,
      supportsWordTimestamps: true,
      supportsLanguageAutoDetect: true,
      supportedLanguages: ['en', 'bn', 'de'],
      maxUploadBytes: maxBytes
    }),
    transcribe: async () => ({
      providerId: 'mock-stt',
      detectedLanguage: 'de',
      supportsWordTimestamps: true,
      hasWordTimestamps: true,
      segments: [
        {
          segmentId: 'seg_1',
          startTimeMs: 0,
          endTimeMs: 1200,
          durationMs: 1200,
          text: 'Hallo aus Berlin.',
          language: 'de',
          confidence: 0.96
        }
      ]
    })
  };

  const mockTts: AudioTtsProviderAdapter = {
    providerId: 'openai',
    displayName: 'Mock TTS',
    isConfigured: () => true,
    getCapabilities: () => ({
      providerId: 'openai',
      displayName: 'Mock TTS',
      available: true,
      configurationStatus: 'Configured',
      supportsPreview: true,
      supportsCancellation: true,
      supportsPitch: false,
      supportsPronunciation: true,
      supportsWordTimings: false,
      maxCharactersPerSegment: 2500,
      supportsVoiceCloning: false,
      voiceCloningNote: 'Disabled',
      supportedLanguages: ['en', 'bn', 'de'],
      supportedStyles: ['narration'],
      voices: []
    }),
    getCatalogVoices: () => [],
    synthesizeSpeech: async () => ({
      providerId: 'openai',
      voiceId: 'nova',
      audioBuffer: Buffer.from('ID3audio'),
      mimeType: 'audio/mpeg',
      estimatedDurationMs: 1400
    })
  };

  class MockGeminiChat extends BaseAIProvider {
    readonly providerId = 'gemini' as const;
    readonly displayName = 'Mock Gemini';
    readonly capabilities: ProviderCapability[] = ['CHAT', 'MULTILINGUAL', 'FAST'];
    protected readonly catalogModels: ProviderModelDescriptor[] = [
      {
        id: 'gemini-2.5-flash',
        displayName: 'Gemini 2.5 Flash',
        description: 'Mock chat model',
        categoryId: 'fast',
        capabilities: ['CHAT', 'FAST', 'MULTILINGUAL'],
        supportsStreaming: false
      }
    ];
    constructor() {
      super('test-key');
    }
    override async generateChatCompletion(_input: ProviderChatInput): Promise<ProviderChatOutput> {
      return {
        providerId: 'gemini',
        modelId: 'gemini-2.5-flash',
        text: 'Hello from Berlin.'
      };
    }
  }
  const mockChat = new MockGeminiChat();

  const voiceService = new VoiceService(
    new AudioService([mockTts], env, tracker, new InMemoryAudioJobStore()),
    new TranscriptionService([mockStt], env, tracker, new InMemorySubtitleJobStore()),
    new ChatService([mockChat], env, tracker),
    env
  );

  const sttStart = await voiceService.transcribeVoice(
    {
      fileName: 'sample.wav',
      mimeType: 'audio/wav',
      audioBuffer: buildValidWavBuffer(),
      language: 'de',
      requestWordTimestamps: true
    },
    userA
  );
  await new Promise((r) => setTimeout(r, 25));

  const jobA = await voiceService.getJob(userA.uid, sttStart.job.jobId);
  assert.equal(jobA.kind, 'stt');
  assert.equal(jobA.job.status, 'completed');
  await assert.rejects(() => voiceService.getJob(userB.uid, sttStart.job.jobId), /not found/i);

  const ttsRes = await voiceService.synthesizeVoice(
    validateTtsRequest({ text: 'Hallo aus Berlin', language: 'de', voiceId: 'nova' }, false),
    userA
  );
  assert.equal(ttsRes.job.language, 'de');
  assert.ok(await voiceService.getAsset(userA.uid, ttsRes.job.jobId));
  await assert.rejects(() => voiceService.getAsset(userB.uid, ttsRes.job.jobId), /do not have access/i);

  const trRes = await voiceService.translateTranscript(
    validateVoiceTranslateRequest({ text: 'Hallo aus Berlin.', sourceLanguage: 'de', targetLanguage: 'en' }),
    userA
  );
  assert.equal(trRes.job.translatedText, 'Hello from Berlin.');

  const histA = await voiceService.getHistory(userA.uid);
  const histB = await voiceService.getHistory(userB.uid);
  assert.equal(histA.items.length, 3);
  assert.equal(histB.items.length, 0);

  const firstId = histA.items[0]!.historyId;
  await assert.rejects(() => voiceService.deleteHistory(userB.uid, firstId), /not found/i);
  await voiceService.deleteHistory(userA.uid, firstId);
  assert.equal((await voiceService.getHistory(userA.uid)).items.length, 2);
});
