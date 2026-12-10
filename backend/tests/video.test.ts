import assert from 'node:assert/strict';
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import { GeminiProvider } from '../src/providers/GeminiProvider.ts';
import {
  CustomVideoProviderAdapter,
  GeminiVideoProviderAdapter
} from '../src/providers/VideoProvider.adapter.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';

function buildTestEnv(overrides: Partial<BackendEnvironment> = {}): BackendEnvironment {
  const base = loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    MAX_IMAGE_UPLOAD_BYTES: '4096',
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

// 1x1 PNG tiny base64 fixture
const TINY_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ip1sAAAAASUVORK5CYII=';

test('Video endpoints enforce authentication and report unconfigured capabilities honestly', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    const unauth = await fetch(`${baseUrl}/api/v1/videos/capabilities`);
    assert.equal(unauth.status, 401);

    const capsRes = await fetch(`${baseUrl}/api/v1/videos/capabilities`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(capsRes.status, 200);
    const capsBody = (await capsRes.json()) as {
      success: boolean;
      promptEnhanceAvailable: boolean;
      providers: Array<{ providerId: string; available: boolean; textToVideoModels: string[] }>;
    };
    assert.equal(capsBody.success, true);
    assert.equal(capsBody.promptEnhanceAvailable, false);
    assert.equal(capsBody.providers[0]?.providerId, 'gemini');
    assert.equal(capsBody.providers[0]?.available, false);
    assert.equal(capsBody.providers[0]?.textToVideoModels.length, 0);

    const genRes = await fetch(`${baseUrl}/api/v1/videos/generate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({ prompt: 'Sunrise over a calm village river' })
    });
    assert.equal(genRes.status, 503);
    const errBody = (await genRes.json()) as { success: boolean; error: { code: string } };
    assert.equal(errBody.error.code, 'PROVIDER_NOT_CONFIGURED');
  });
});

test('POST /api/v1/videos/generate validates prompt, submits Gemini Veo job, polls completion, and proxies bytes without leaking API key', async () => {
  const secretKey = 'FAKE_TEST_GEMINI_SECRET_999';
  const fakeMp4 = Buffer.from('00000018ftypmp4200000000mp42isom', 'ascii');
  let pollCalls = 0;

  const mockFetch: typeof fetch = async (input, init) => {
    const url = String(input);
    const headers = init?.headers as Record<string, string> | undefined;
    assert.equal(headers?.['x-goog-api-key'], secretKey);

    if (url.includes(':predictLongRunning')) {
      return new Response(JSON.stringify({ name: 'operations/veo-op-123', done: false }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' }
      });
    }
    if (url.endsWith('/operations/veo-op-123')) {
      pollCalls += 1;
      if (pollCalls === 1) {
        return new Response(
          JSON.stringify({ name: 'operations/veo-op-123', done: false }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      return new Response(
        JSON.stringify({
          name: 'operations/veo-op-123',
          done: true,
          response: {
            generateVideoResponse: {
              generatedSamples: [
                {
                  video: {
                    uri: 'https://upstream.example.invalid/files/video-secret.mp4',
                    mimeType: 'video/mp4'
                  }
                }
              ]
            }
          }
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    }
    if (url === 'https://upstream.example.invalid/files/video-secret.mp4') {
      return new Response(fakeMp4, {
        status: 200,
        headers: { 'Content-Type': 'video/mp4' }
      });
    }
    throw new Error(`Unexpected upstream URL: ${url}`);
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    videoAdapters: [new GeminiVideoProviderAdapter(secretKey, mockFetch)]
  });

  await withServer(app, async (baseUrl) => {
    // Empty prompt fails validation
    const emptyRes = await fetch(`${baseUrl}/api/v1/videos/generate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({ prompt: '   ' })
    });
    assert.equal(emptyRes.status, 400);

    // Valid submit
    const submitRes = await fetch(`${baseUrl}/api/v1/videos/generate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-1',
        prompt: 'A wooden boat drifting on a misty village river at dawn',
        visualStyle: 'cinematic',
        aspectRatio: '16:9',
        durationSec: 5
      })
    });
    assert.equal(submitRes.status, 202);
    const submitJson = (await submitRes.json()) as {
      success: boolean;
      job: { generationId: string; status: string; isDemo: boolean; progressPercent?: number };
    };
    assert.equal(submitJson.success, true);
    assert.equal(submitJson.job.status, 'processing');
    assert.equal(submitJson.job.isDemo, false);
    assert.equal(submitJson.job.progressPercent, undefined);
    assert.ok(!JSON.stringify(submitJson).includes(secretKey));

    // Poll 1 -> still processing
    const poll1 = await fetch(`${baseUrl}/api/v1/videos/jobs/${submitJson.job.generationId}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(poll1.status, 200);
    const poll1Json = (await poll1.json()) as { job: { status: string } };
    assert.equal(poll1Json.job.status, 'processing');

    // Poll 2 -> completed with local authenticated proxy asset URI
    const poll2 = await fetch(`${baseUrl}/api/v1/videos/jobs/${submitJson.job.generationId}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(poll2.status, 200);
    const poll2Json = (await poll2.json()) as {
      job: { status: string; generatedVideoUri: string };
    };
    assert.equal(poll2Json.job.status, 'completed');
    assert.equal(
      poll2Json.job.generatedVideoUri,
      `/api/v1/videos/assets/${submitJson.job.generationId}`
    );

    // Owner can stream video bytes
    const assetRes = await fetch(`${baseUrl}${poll2Json.job.generatedVideoUri}`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(assetRes.status, 200);
    assert.equal(assetRes.headers.get('content-type'), 'video/mp4');
    const downloaded = Buffer.from(await assetRes.arrayBuffer());
    assert.deepEqual(downloaded, fakeMp4);

    // Other user blocked with 403
    const crossUserAsset = await fetch(`${baseUrl}${poll2Json.job.generatedVideoUri}`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(crossUserAsset.status, 403);
  });
});

test('Image-to-Video & Storyboard endpoints handle uploads, individual_clips fallback, and bounds checks', async () => {
  const mockFetch: typeof fetch = async (input) => {
    const url = String(input);
    if (url.includes(':predictLongRunning')) {
      return new Response(JSON.stringify({ name: `operations/op-${Math.random()}`, done: false }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' }
      });
    }
    return new Response(JSON.stringify({ done: false }), { status: 200 });
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    videoAdapters: [new GeminiVideoProviderAdapter('key-123', mockFetch)]
  });

  await withServer(app, async (baseUrl) => {
    // Reject bad base64 image
    const badImg = await fetch(`${baseUrl}/api/v1/videos/image-to-video`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        imageBase64: 'not-an-image',
        mimeType: 'image/png',
        motionInstructions: 'Gentle camera zoom in'
      })
    });
    assert.equal(badImg.status, 400);

    // Valid image-to-video submission
    const i2vRes = await fetch(`${baseUrl}/api/v1/videos/image-to-video`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-i2v',
        imageBase64: TINY_PNG_BASE64,
        mimeType: 'image/png',
        motionInstructions: 'Slow camera pan right as clouds drift',
        aspectRatio: '9:16',
        durationSec: 5
      })
    });
    assert.equal(i2vRes.status, 202);
    const i2vJson = (await i2vRes.json()) as { job: { generationType: string } };
    assert.equal(i2vJson.job.generationType, 'image_to_video');

    // Storyboard > 8 scenes rejected
    const tooMany = await fetch(`${baseUrl}/api/v1/videos/storyboard`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        scenes: Array.from({ length: 9 }, (_, i) => ({ prompt: `Scene ${i + 1}` }))
      })
    });
    assert.equal(tooMany.status, 400);

    // Valid 2-scene storyboard creates individual clips cleanly
    const sbRes = await fetch(`${baseUrl}/api/v1/videos/storyboard`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-sb',
        aspectRatio: '16:9',
        visualStyle: 'cinematic',
        scenes: [
          { order: 0, prompt: 'Morning mist rising above green hills' },
          {
            order: 1,
            prompt: 'Fisherman casting net on golden lake',
            imageBase64: TINY_PNG_BASE64,
            mimeType: 'image/png'
          }
        ]
      })
    });
    assert.equal(sbRes.status, 202);
    const sbJson = (await sbRes.json()) as {
      executionMode: string;
      jobs: Array<{ sceneOrder: number }>;
    };
    assert.equal(sbJson.executionMode, 'individual_clips');
    assert.equal(sbJson.jobs.length, 2);
    assert.equal(sbJson.jobs[0]?.sceneOrder, 0);
    assert.equal(sbJson.jobs[1]?.sceneOrder, 1);
  });
});

test('Prompt enhancement preserves originalPrompt and CustomVideoProviderAdapter supports cancel & delete history', async () => {
  const customFetch: typeof fetch = async (input, init) => {
    const url = String(input);
    if (url === 'https://video.example.invalid/videos/jobs' && init?.method === 'POST') {
      return new Response(
        JSON.stringify({ jobId: 'cust-job-1', status: 'queued', progressPercent: 10 }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    }
    if (url.endsWith('/videos/jobs/cust-job-1/cancel')) {
      return new Response(JSON.stringify({ cancelled: true }), { status: 200 });
    }
    throw new Error(`Unexpected custom URL: ${url}`);
  };

  const geminiChatMockFetch: typeof fetch = async () => {
    return new Response(
      JSON.stringify({
        candidates: [
          {
            content: {
              parts: [
                {
                  text: 'Golden sunrise over a serene Bengal village river, soft mist gliding across bamboo groves, slow aerial drone push-in.'
                }
              ]
            }
          }
        ]
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    providers: [new GeminiProvider('chat-secret', geminiChatMockFetch)],
    videoAdapters: [
      new CustomVideoProviderAdapter(
        {
          apiKey: 'video-secret',
          baseUrl: 'https://video.example.invalid',
          modelId: 'custom-v1',
          displayName: 'Custom Studio Video'
        },
        customFetch
      )
    ]
  });

  await withServer(app, async (baseUrl) => {
    // Prompt enhancement keeps original prompt intact alongside enhanced prompt
    const enhanceRes = await fetch(`${baseUrl}/api/v1/videos/prompt-enhance`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        prompt: 'একটি গ্রামের সুন্দর দৃশ্য তৈরি করো।',
        mode: 'translate',
        targetLanguage: 'English'
      })
    });
    assert.equal(enhanceRes.status, 200);
    const enhanceJson = (await enhanceRes.json()) as {
      originalPrompt: string;
      enhancedPrompt: string;
      mode: string;
    };
    assert.equal(enhanceJson.originalPrompt, 'একটি গ্রামের সুন্দর দৃশ্য তৈরি করো।');
    assert.ok(enhanceJson.enhancedPrompt.includes('village river'));
    assert.equal(enhanceJson.mode, 'translate');

    // Submit custom job -> cancel -> list history -> delete
    const submitRes = await fetch(`${baseUrl}/api/v1/videos/generate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        provider: 'custom_video',
        projectId: 'proj-c',
        prompt: 'Snow falling softly onto pine trees',
        aspectRatio: '4:5',
        durationSec: 4
      })
    });
    assert.equal(submitRes.status, 202);
    const submitJson = (await submitRes.json()) as {
      job: { generationId: string; supportsCancel: boolean };
    };
    assert.equal(submitJson.job.supportsCancel, true);

    const cancelRes = await fetch(
      `${baseUrl}/api/v1/videos/jobs/${submitJson.job.generationId}/cancel`,
      {
        method: 'POST',
        headers: { Authorization: 'Bearer user-a-token' }
      }
    );
    assert.equal(cancelRes.status, 200);
    const cancelJson = (await cancelRes.json()) as { job: { status: string } };
    assert.equal(cancelJson.job.status, 'cancelled');

    const historyRes = await fetch(`${baseUrl}/api/v1/videos/history?projectId=proj-c`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(historyRes.status, 200);
    const historyJson = (await historyRes.json()) as { items: Array<{ generationId: string }> };
    assert.equal(historyJson.items.length, 1);

    const delRes = await fetch(
      `${baseUrl}/api/v1/videos/history/${submitJson.job.generationId}`,
      {
        method: 'DELETE',
        headers: { Authorization: 'Bearer user-a-token' }
      }
    );
    assert.equal(delRes.status, 200);
  });
});
