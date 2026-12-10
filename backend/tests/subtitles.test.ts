import assert from 'node:assert/strict';
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import {
  CustomSttProvider,
  OpenAIWhisperSttProvider
} from '../src/providers/SpeechToTextProvider.adapter.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';

function buildTestEnv(overrides: Partial<BackendEnvironment> = {}): BackendEnvironment {
  const base = loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX_REQUESTS: '50',
    LIMIT_FREE_DAILY: '20'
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

function buildMinimalWavBuffer(): Buffer {
  const buf = Buffer.alloc(44);
  buf.write('RIFF', 0, 'ascii');
  buf.writeUInt32LE(36, 4);
  buf.write('WAVE', 8, 'ascii');
  buf.write('fmt ', 12, 'ascii');
  buf.writeUInt32LE(16, 16);
  buf.writeUInt16LE(1, 20);
  buf.writeUInt16LE(1, 22);
  buf.writeUInt32LE(16000, 24);
  buf.writeUInt32LE(32000, 28);
  buf.writeUInt16LE(2, 32);
  buf.writeUInt16LE(16, 34);
  buf.write('data', 36, 'ascii');
  buf.writeUInt32LE(0, 40);
  return buf;
}

test('GET /api/v1/subtitles/languages enforces auth and honestly reports unconfigured STT providers', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    const unauth = await fetch(`${baseUrl}/api/v1/subtitles/languages`);
    assert.equal(unauth.status, 401);

    const res = await fetch(`${baseUrl}/api/v1/subtitles/languages`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(res.status, 200);
    const body = (await res.json()) as {
      success: boolean;
      hasConfiguredProvider: boolean;
      supportedLanguages: unknown[];
      manualLanguages: Array<{ code: string; isRtl: boolean }>;
      providers: Array<{ providerId: string; available: boolean; unavailableReason?: string }>;
    };
    assert.equal(body.success, true);
    assert.equal(body.hasConfiguredProvider, false);
    assert.equal(body.supportedLanguages.length, 0);
    assert.equal(body.manualLanguages.length, 9);
    assert.ok(body.manualLanguages.some((l) => l.code === 'de'));
    assert.equal(body.providers[0]?.available, false);
    assert.ok(body.providers[0]?.unavailableReason);

    const form = new FormData();
    form.append('file', new Blob([new Uint8Array(buildMinimalWavBuffer())], { type: 'audio/wav' }), 'sample.wav');
    form.append('language', 'en');
    const transcribeRes = await fetch(`${baseUrl}/api/v1/subtitles/transcribe`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user-a-token' },
      body: form
    });
    assert.equal(transcribeRes.status, 503);
  });
});

test('POST /api/v1/subtitles/transcribe validates media, runs OpenAIWhisperSttProvider, supports job polling, and enforces per-user isolation', async () => {
  const secretKey = 'TEST_WHISPER_KEY';
  const mockFetch: typeof fetch = async (input, init) => {
    assert.equal(String(input), 'https://api.openai.com/v1/audio/transcriptions');
    const headers = init?.headers as Record<string, string>;
    assert.equal(headers.Authorization, `Bearer ${secretKey}`);
    return new Response(
      JSON.stringify({
        language: 'bengali',
        duration: 4.5,
        segments: [
          { id: 0, start: 0.0, end: 2.2, text: 'হ্যালো বিশ্ব', avg_logprob: -0.15 },
          { id: 1, start: 2.3, end: 4.5, text: 'AI সুপার হাব', avg_logprob: -0.12 }
        ],
        words: [
          { word: 'হ্যালো', start: 0.0, end: 1.0 },
          { word: 'বিশ্ব', start: 1.05, end: 2.15 }
        ]
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    sttProviders: [new OpenAIWhisperSttProvider(secretKey, mockFetch)]
  });

  await withServer(app, async (baseUrl) => {
    const langRes = await fetch(`${baseUrl}/api/v1/subtitles/languages`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(langRes.status, 200);
    const langBody = (await langRes.json()) as {
      hasConfiguredProvider: boolean;
      supportedLanguages: Array<{ code: string }>;
    };
    assert.equal(langBody.hasConfiguredProvider, true);
    assert.ok(langBody.supportedLanguages.some((l) => l.code === 'bn'));

    // Reject invalid file magic bytes
    const badForm = new FormData();
    badForm.append('file', new Blob(['not audio'], { type: 'audio/wav' }), 'bad.wav');
    const badRes = await fetch(`${baseUrl}/api/v1/subtitles/transcribe`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user-a-token' },
      body: badForm
    });
    assert.equal(badRes.status, 400);

    // Valid upload
    const form = new FormData();
    form.append('file', new Blob([new Uint8Array(buildMinimalWavBuffer())], { type: 'audio/wav' }), 'voice.wav');
    form.append('language', 'bn');
    form.append('projectId', 'proj_123');
    const startRes = await fetch(`${baseUrl}/api/v1/subtitles/transcribe`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user-a-token' },
      body: form
    });
    assert.equal(startRes.status, 202);
    const startBody = (await startRes.json()) as { success: boolean; job: { jobId: string } };
    const jobId = startBody.job.jobId;
    assert.ok(jobId.startsWith('sub_'));

    // Poll until completed
    let completedJob: {
      status: string;
      detectedLanguage?: string;
      hasWordTimestamps: boolean;
      segments: Array<{ text: string; startTimeMs: number; endTimeMs: number; wordTimings?: unknown[] }>;
    } | null = null;
    for (let i = 0; i < 20; i++) {
      await new Promise((r) => setTimeout(r, 15));
      const pollRes = await fetch(`${baseUrl}/api/v1/subtitles/jobs/${jobId}`, {
        headers: { Authorization: 'Bearer user-a-token' }
      });
      assert.equal(pollRes.status, 200);
      const pollBody = (await pollRes.json()) as { job: typeof completedJob };
      if (pollBody.job && pollBody.job.status === 'completed') {
        completedJob = pollBody.job;
        break;
      }
    }
    assert.ok(completedJob);
    assert.equal(completedJob.detectedLanguage, 'bn');
    assert.equal(completedJob.hasWordTimestamps, true);
    assert.equal(completedJob.segments.length, 2);
    assert.equal(completedJob.segments[0]?.text, 'হ্যালো বিশ্ব');
    assert.equal(completedJob.segments[0]?.wordTimings?.length, 2);

    // Cross-user isolation check
    const otherUserRes = await fetch(`${baseUrl}/api/v1/subtitles/jobs/${jobId}`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(otherUserRes.status, 404);
  });
});

test('POST /api/v1/subtitles/jobs/:jobId/cancel aborts in-flight transcription job', async () => {
  const slowFetch: typeof fetch = (_input, init) =>
    new Promise((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => {
        reject(new DOMException('Aborted', 'AbortError'));
      });
    });

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    sttProviders: [
      new CustomSttProvider({
        apiKey: 'TEST_CUSTOM_KEY',
        baseUrl: 'https://stt.example.com/v1',
        modelId: 'whisper-large',
        displayName: 'Custom Whisper',
        fetchFn: slowFetch
      })
    ]
  });

  await withServer(app, async (baseUrl) => {
    const form = new FormData();
    form.append('file', new Blob([new Uint8Array(buildMinimalWavBuffer())], { type: 'audio/wav' }), 'slow.wav');
    form.append('language', 'en');
    const startRes = await fetch(`${baseUrl}/api/v1/subtitles/transcribe`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user-a-token' },
      body: form
    });
    assert.equal(startRes.status, 202);
    const { job } = (await startRes.json()) as { job: { jobId: string } };

    const cancelRes = await fetch(`${baseUrl}/api/v1/subtitles/jobs/${job.jobId}/cancel`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(cancelRes.status, 200);
    const cancelBody = (await cancelRes.json()) as { job: { status: string } };
    assert.equal(cancelBody.job.status, 'cancelled');
  });
});
