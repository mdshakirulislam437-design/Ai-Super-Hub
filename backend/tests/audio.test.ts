import assert from 'node:assert/strict';
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import {
  CustomAudioTtsAdapter,
  OpenAIAudioTtsAdapter
} from '../src/providers/AudioTtsProvider.adapter.ts';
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

test('Audio TTS endpoints enforce auth and report unconfigured providers and disabled voice cloning honestly', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    const unauth = await fetch(`${baseUrl}/api/v1/audio/voices`);
    assert.equal(unauth.status, 401);

    const voicesRes = await fetch(`${baseUrl}/api/v1/audio/voices`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(voicesRes.status, 200);
    const body = (await voicesRes.json()) as {
      success: boolean;
      supportsVoiceCloning: boolean;
      providers: Array<{ providerId: string; available: boolean; supportsVoiceCloning: boolean }>;
    };
    assert.equal(body.success, true);
    assert.equal(body.supportsVoiceCloning, false);
    assert.equal(body.providers[0]?.available, false);
    assert.equal(body.providers[0]?.supportsVoiceCloning, false);

    const ttsRes = await fetch(`${baseUrl}/api/v1/audio/tts`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({ text: 'Hello world', language: 'en' })
    });
    assert.equal(ttsRes.status, 503);
  });
});

test('POST /api/v1/audio/tts synthesizes audio via OpenAIAudioTtsAdapter, enforces validation, and protects assets per user', async () => {
  const secretKey = 'TEST_OPENAI_TTS_SECRET';
  const fakeMp3 = Buffer.from('ID3FAKE_MP3_PAYLOAD_DATA', 'ascii');
  let seenAuth = '';

  const mockFetch: typeof fetch = async (input, init) => {
    const url = String(input);
    const headers = init?.headers as Record<string, string> | undefined;
    seenAuth = headers?.Authorization ?? '';
    assert.equal(url, 'https://api.openai.com/v1/audio/speech');
    return new Response(fakeMp3, {
      status: 200,
      headers: { 'Content-Type': 'audio/mpeg' }
    });
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    audioAdapters: [new OpenAIAudioTtsAdapter(secretKey, mockFetch)]
  });

  await withServer(app, async (baseUrl) => {
    // Voice cloning attempt explicitly blocked
    const cloneAttempt = await fetch(`${baseUrl}/api/v1/audio/tts`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({ text: 'Test', language: 'en', cloneVoice: true })
    });
    assert.equal(cloneAttempt.status, 400);

    // Unsupported language rejected
    const badLang = await fetch(`${baseUrl}/api/v1/audio/tts`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({ text: 'Test', language: 'xx' })
    });
    assert.equal(badLang.status, 400);

    // Preview length cap rejected if > 180 chars
    const longPreview = await fetch(`${baseUrl}/api/v1/audio/preview`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({ text: 'A'.repeat(200), language: 'bn' })
    });
    assert.equal(longPreview.status, 400);

    // Valid Bangla synthesis
    const res = await fetch(`${baseUrl}/api/v1/audio/tts`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-audio-1',
        text: 'স্বাগতম এআই সুপার হাব মিউজিক স্টুডিওতে।',
        language: 'bn',
        voiceId: 'nova',
        style: 'narration',
        speed: 1.0
      })
    });
    assert.equal(res.status, 200);
    assert.equal(seenAuth, `Bearer ${secretKey}`);

    const json = (await res.json()) as {
      success: boolean;
      job: { jobId: string; status: string; audioUri: string; language: string; style: string };
    };
    assert.equal(json.success, true);
    assert.equal(json.job.status, 'completed');
    assert.equal(json.job.language, 'bn');
    assert.equal(json.job.style, 'narration');
    assert.ok(!JSON.stringify(json).includes(secretKey));

    // Fetch job status
    const statusRes = await fetch(`${baseUrl}/api/v1/audio/tts/jobs/${json.job.jobId}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(statusRes.status, 200);

    // Owner fetches asset
    const assetRes = await fetch(`${baseUrl}${json.job.audioUri}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(assetRes.status, 200);
    assert.equal(assetRes.headers.get('content-type'), 'audio/mpeg');
    const downloaded = Buffer.from(await assetRes.arrayBuffer());
    assert.deepEqual(downloaded, fakeMp3);

    // Cross-user access denied
    const crossAsset = await fetch(`${baseUrl}${json.job.audioUri}`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(crossAsset.status, 403);
  });
});

test('CustomAudioTtsAdapter works for priority languages ur/ar/hi and preview endpoint', async () => {
  const fakeMp3 = Buffer.from('CUSTOM_TTS_BYTES', 'ascii');
  const mockFetch: typeof fetch = async (input) => {
    assert.equal(String(input), 'https://tts.example.invalid/v1/audio/speech');
    return new Response(fakeMp3, { status: 200 });
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    audioAdapters: [
      new CustomAudioTtsAdapter(
        {
          apiKey: 'custom-secret',
          baseUrl: 'https://tts.example.invalid',
          modelId: 'multilingual-v2',
          displayName: 'Custom Voice'
        },
        mockFetch
      )
    ]
  });

  await withServer(app, async (baseUrl) => {
    const previewRes = await fetch(`${baseUrl}/api/v1/audio/preview`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        provider: 'custom_tts',
        text: 'مرحبا بكم في الاستوديو الصوتي',
        language: 'ar',
        style: 'calm',
        speed: 1.15
      })
    });
    assert.equal(previewRes.status, 200);
    const json = (await previewRes.json()) as { job: { isPreview: boolean; language: string } };
    assert.equal(json.job.isPreview, true);
    assert.equal(json.job.language, 'ar');
  });
});

test('Voice catalog filtering, batch TTS synthesis, and user-scoped history GET/DELETE work cleanly', async () => {
  const fakeMp3 = Buffer.from('BATCH_SEGMENT_MP3_BYTES', 'ascii');
  const mockFetch: typeof fetch = async () => new Response(fakeMp3, { status: 200 });

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    audioAdapters: [new OpenAIAudioTtsAdapter('TEST_KEY', mockFetch)]
  });

  await withServer(app, async (baseUrl) => {
    const filteredVoicesRes = await fetch(`${baseUrl}/api/v1/audio/voices?language=fa&style=storytelling`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(filteredVoicesRes.status, 200);
    const voicesJson = (await filteredVoicesRes.json()) as {
      voices: Array<{ voiceId: string; available: boolean; supportedLanguages: string[] }>;
    };
    assert.ok(voicesJson.voices.length > 0);
    assert.ok(voicesJson.voices.every((v) => v.available && v.supportedLanguages.includes('fa')));

    const batchRes = await fetch(`${baseUrl}/api/v1/audio/tts/batch`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'vid-proj-9e',
        segments: [
          {
            segmentId: 'seg_1',
            order: 0,
            text: 'First narration paragraph.',
            language: 'en',
            voiceId: 'alloy',
            style: 'narration',
            speed: 1.0,
            pauseBeforeMs: 250
          },
          {
            segmentId: 'seg_2',
            order: 1,
            text: 'দ্বিতীয় প্যারাগ্রাফ বাংলায়।',
            language: 'bn',
            voiceId: 'nova',
            style: 'storytelling',
            speed: 1.05,
            pauseBeforeMs: 500
          }
        ]
      })
    });
    assert.equal(batchRes.status, 200);
    const batchJson = (await batchRes.json()) as {
      success: boolean;
      job: {
        jobId: string;
        status: string;
        segmentResults: Array<{ segmentId: string; status: string; jobId: string; pauseBeforeMs: number }>;
      };
    };
    assert.equal(batchJson.success, true);
    assert.equal(batchJson.job.status, 'completed');
    assert.equal(batchJson.job.segmentResults.length, 2);
    assert.equal(batchJson.job.segmentResults[1]?.pauseBeforeMs, 500);

    // User A sees history; User B does not
    const histARes = await fetch(`${baseUrl}/api/v1/audio/tts/history?projectId=vid-proj-9e`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(histARes.status, 200);
    const histA = (await histARes.json()) as { items: Array<{ jobId: string }> };
    assert.ok(histA.items.length >= 3);

    const histBRes = await fetch(`${baseUrl}/api/v1/audio/tts/history`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    const histB = (await histBRes.json()) as { items: Array<{ jobId: string }> };
    assert.equal(histB.items.length, 0);

    // User B cannot delete User A's generation
    const firstId = histA.items[0]!.jobId;
    const crossDelete = await fetch(`${baseUrl}/api/v1/audio/tts/history/${firstId}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(crossDelete.status, 403);

    // User A deletes own generation
    const okDelete = await fetch(`${baseUrl}/api/v1/audio/tts/history/${firstId}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(okDelete.status, 200);
  });
});

