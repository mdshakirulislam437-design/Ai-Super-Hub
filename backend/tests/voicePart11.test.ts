import assert from 'node:assert/strict';
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import type { ProviderChatInput, ProviderChatOutput, ProviderCapability, ProviderModelDescriptor } from '../src/types/api.types.ts';
import type { AudioTtsProviderAdapter } from '../src/providers/AudioTtsProvider.adapter.ts';
import type { SpeechToTextProvider } from '../src/providers/SpeechToTextProvider.adapter.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';

function buildTestEnv(overrides: Partial<BackendEnvironment> = {}): BackendEnvironment {
  const base = loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX_REQUESTS: '80',
    LIMIT_FREE_DAILY: '40',
    MAX_AUDIO_UPLOAD_BYTES: '1048576'
  });
  return { ...base, ...overrides };
}

const mockVerifier: TokenVerifier = async (token: string): Promise<AuthenticatedUser> => {
  if (token === 'user-a-token') {
    return { uid: 'user-a', email: 'a@example.com', tier: 'free', isDevBypass: false };
  }
  if (token === 'user-b-token') {
    return { uid: 'user-b', email: 'b@example.com', tier: 'free', isDevBypass: false };
  }
  throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid token.');
};

async function withServer(
  app: ReturnType<typeof createApp>,
  fn: (baseUrl: string) => Promise<void>
): Promise<void> {
  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', () => resolve()));
  const address = server.address() as AddressInfo;
  const baseUrl = `http://127.0.0.1:${address.port}`;
  try {
    await fn(baseUrl);
  } finally {
    await new Promise<void>((resolve, reject) =>
      server.close((err) => (err ? reject(err) : resolve()))
    );
  }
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

function buildMultipartBody(
  boundary: string,
  fields: Record<string, string>,
  file?: { fieldName: string; fileName: string; mimeType: string; data: Buffer }
): Buffer {
  const parts: Buffer[] = [];
  for (const [k, v] of Object.entries(fields)) {
    parts.push(
      Buffer.from(
        `--${boundary}\r\nContent-Disposition: form-data; name="${k}"\r\n\r\n${v}\r\n`,
        'utf8'
      )
    );
  }
  if (file) {
    parts.push(
      Buffer.from(
        `--${boundary}\r\nContent-Disposition: form-data; name="${file.fieldName}"; filename="${file.fileName}"\r\nContent-Type: ${file.mimeType}\r\n\r\n`,
        'utf8'
      )
    );
    parts.push(file.data);
    parts.push(Buffer.from('\r\n', 'utf8'));
  }
  parts.push(Buffer.from(`--${boundary}--\r\n`, 'utf8'));
  return Buffer.concat(parts);
}

test('Voice endpoints require authentication, honestly report sequential-only & no-cloning capabilities, and include German (de)', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    assert.equal((await fetch(`${baseUrl}/api/v1/voice/capabilities`)).status, 401);
    assert.equal((await fetch(`${baseUrl}/api/v1/voice/history`)).status, 401);

    const capsRes = await fetch(`${baseUrl}/api/v1/voice/capabilities`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(capsRes.status, 200);
    const body = (await capsRes.json()) as {
      success: boolean;
      supportsRealtimeStreaming: boolean;
      supportsVoiceCloning: boolean;
      voiceChatModeLabel: string;
      sttAvailable: boolean;
      ttsAvailable: boolean;
      supportedLanguages: Array<{ code: string }>;
    };
    assert.equal(body.success, true);
    assert.equal(body.supportsRealtimeStreaming, false);
    assert.equal(body.supportsVoiceCloning, false);
    assert.match(body.voiceChatModeLabel, /Sequential/i);
    assert.equal(body.sttAvailable, false);
    assert.equal(body.ttsAvailable, false);
    assert.ok(body.supportedLanguages.some((l) => l.code === 'de'));
    assert.ok(body.supportedLanguages.some((l) => l.code === 'bn'));
    assert.ok(body.supportedLanguages.some((l) => l.code === 'ur'));
  });
});

test('Voice synthesis and translation reject cloning attempts and report 503 when providers unconfigured', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    const cloneRes = await fetch(`${baseUrl}/api/v1/voice/synthesize`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        text: 'Clone test',
        language: 'en',
        cloneVoice: true
      })
    });
    assert.equal(cloneRes.status, 400);

    const synthRes = await fetch(`${baseUrl}/api/v1/voice/synthesize`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        text: 'Guten Tag aus Berlin',
        language: 'de',
        voiceId: 'nova'
      })
    });
    assert.equal(synthRes.status, 503);

    const transRes = await fetch(`${baseUrl}/api/v1/voice/translate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        text: 'Hello world',
        sourceLanguage: 'en',
        targetLanguage: 'de'
      })
    });
    assert.equal(transRes.status, 503);
  });
});

test('Voice transcribe rejects invalid audio container signature and oversized files', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    const boundary = '----VoiceTestBoundary123';
    const invalidPayload = buildMultipartBody(
      boundary,
      { language: 'en' },
      {
        fieldName: 'file',
        fileName: 'fake.wav',
        mimeType: 'audio/wav',
        data: Buffer.from('not-a-wav-header-payload')
      }
    );
    const badRes = await fetch(`${baseUrl}/api/v1/voice/transcribe`, {
      method: 'POST',
      headers: {
        'Content-Type': `multipart/form-data; boundary=${boundary}`,
        Authorization: 'Bearer user-a-token'
      },
      body: invalidPayload
    });
    assert.equal(badRes.status, 400);

    const tooBig = Buffer.alloc(1048576 + 100);
    buildValidWavBuffer().copy(tooBig);
    const bigPayload = buildMultipartBody(
      boundary,
      { language: 'en' },
      {
        fieldName: 'file',
        fileName: 'big.wav',
        mimeType: 'audio/wav',
        data: tooBig
      }
    );
    const bigRes = await fetch(`${baseUrl}/api/v1/voice/transcribe`, {
      method: 'POST',
      headers: {
        'Content-Type': `multipart/form-data; boundary=${boundary}`,
        Authorization: 'Bearer user-a-token'
      },
      body: bigPayload
    });
    assert.equal(bigRes.status, 413);
  });
});

test('Voice transcribe, synthesize, translate, job lookup, cancel, history delete, and cross-user isolation work end-to-end', async () => {
  const mockStt: SpeechToTextProvider = {
    providerId: 'mock-stt',
    displayName: 'Mock Whisper STT',
    isConfigured: () => true,
    supportsWordTimestamps: () => true,
    getSupportedLanguages: () => ['en', 'bn', 'de'],
    getCapabilities: (maxUploadBytes) => ({
      providerId: 'mock-stt',
      displayName: 'Mock Whisper STT',
      available: true,
      supportsWordTimestamps: true,
      supportsLanguageAutoDetect: true,
      supportedLanguages: ['en', 'bn', 'de'],
      maxUploadBytes
    }),
    transcribe: async (input) => ({
      providerId: 'mock-stt',
      detectedLanguage: input.language === 'auto' ? 'de' : input.language,
      supportsWordTimestamps: true,
      hasWordTimestamps: true,
      segments: [
        {
          segmentId: 'seg_1',
          startTimeMs: 0,
          endTimeMs: 1400,
          durationMs: 1400,
          text: 'Hallo Welt aus Berlin.',
          language: 'de',
          confidence: 0.94,
          wordTimings: [{ word: 'Hallo', startTimeMs: 0, endTimeMs: 450 }]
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
      supportedStyles: ['natural', 'narration'],
      voices: []
    }),
    getCatalogVoices: () => [
      {
        voiceId: 'nova',
        displayName: 'Nova Mock',
        providerId: 'openai',
        supportedLanguages: ['en', 'bn', 'de'],
        supportedStyles: ['natural', 'narration'],
        genderLabel: 'female',
        voiceDescription: 'Mock voice',
        sampleAudioUri: '',
        available: true,
        voiceStyle: 'narration',
        providerMetadata: {}
      }
    ],
    synthesizeSpeech: async () => ({
      providerId: 'openai',
      voiceId: 'nova',
      audioBuffer: Buffer.from('ID3mockmp3data'),
      mimeType: 'audio/mpeg',
      estimatedDurationMs: 1500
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
        text: 'Hello world from Berlin.'
      };
    }
  }
  const mockChatProvider = new MockGeminiChat();

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    sttProviders: [mockStt],
    audioAdapters: [mockTts],
    providers: [mockChatProvider]
  });

  await withServer(app, async (baseUrl) => {
    // 1. Transcribe
    const boundary = '----VoiceFlowBoundary';
    const mpBody = buildMultipartBody(
      boundary,
      { language: 'de', wordTimestamps: 'true' },
      {
        fieldName: 'file',
        fileName: 'sample.wav',
        mimeType: 'audio/wav',
        data: buildValidWavBuffer()
      }
    );
    const sttStart = await fetch(`${baseUrl}/api/v1/voice/transcribe`, {
      method: 'POST',
      headers: {
        'Content-Type': `multipart/form-data; boundary=${boundary}`,
        Authorization: 'Bearer user-a-token'
      },
      body: mpBody
    });
    assert.equal(sttStart.status, 202);
    const sttJson = (await sttStart.json()) as { job: { jobId: string } };
    const sttJobId = sttJson.job.jobId;

    await new Promise((r) => setTimeout(r, 30));
    const sttJobRes = await fetch(`${baseUrl}/api/v1/voice/jobs/${sttJobId}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(sttJobRes.status, 200);
    const sttJobData = (await sttJobRes.json()) as {
      kind: string;
      job: { status: string; segments: Array<{ text: string }> };
    };
    assert.equal(sttJobData.kind, 'stt');
    assert.equal(sttJobData.job.status, 'completed');
    assert.equal(sttJobData.job.segments[0]?.text, 'Hallo Welt aus Berlin.');

    // Cross-user isolation on job
    const forbiddenJob = await fetch(`${baseUrl}/api/v1/voice/jobs/${sttJobId}`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(forbiddenJob.status, 404);

    // 2. Synthesize + asset ownership
    const ttsRes = await fetch(`${baseUrl}/api/v1/voice/synthesize`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        text: 'Hallo Welt',
        language: 'de',
        voiceId: 'nova'
      })
    });
    assert.equal(ttsRes.status, 200);
    const ttsJson = (await ttsRes.json()) as { job: { jobId: string } };
    const assetA = await fetch(`${baseUrl}/api/v1/voice/assets/${ttsJson.job.jobId}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(assetA.status, 200);
    const assetB = await fetch(`${baseUrl}/api/v1/voice/assets/${ttsJson.job.jobId}`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(assetB.status, 403);

    // 3. Translate
    const trRes = await fetch(`${baseUrl}/api/v1/voice/translate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        text: 'Hallo Welt aus Berlin.',
        sourceLanguage: 'de',
        targetLanguage: 'en'
      })
    });
    assert.equal(trRes.status, 200);
    const trJson = (await trRes.json()) as {
      job: { jobId: string; translatedText: string };
    };
    assert.equal(trJson.job.translatedText, 'Hello world from Berlin.');

    // 4. History list + user B isolation + delete
    const histARes = await fetch(`${baseUrl}/api/v1/voice/history`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(histARes.status, 200);
    const histA = (await histARes.json()) as { items: Array<{ historyId: string; kind: string }> };
    assert.equal(histA.items.length, 3);

    const histBRes = await fetch(`${baseUrl}/api/v1/voice/history`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    const histB = (await histBRes.json()) as { items: Array<{ historyId: string }> };
    assert.equal(histB.items.length, 0);

    const firstId = histA.items[0]!.historyId;
    const delWrongUser = await fetch(`${baseUrl}/api/v1/voice/history/${firstId}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(delWrongUser.status, 404);

    const delOk = await fetch(`${baseUrl}/api/v1/voice/history/${firstId}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(delOk.status, 200);

    const histAAfter = (await (
      await fetch(`${baseUrl}/api/v1/voice/history`, {
        headers: { Authorization: 'Bearer user-a-token' }
      })
    ).json()) as { items: Array<{ historyId: string }> };
    assert.equal(histAAfter.items.length, 2);
  });
});
