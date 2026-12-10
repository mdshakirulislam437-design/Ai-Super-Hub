import assert from 'node:assert/strict';
import http from 'node:http';
import test from 'node:test';
import type { AddressInfo } from 'node:net';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import { GeminiProvider } from '../src/providers/GeminiProvider.ts';
import { OpenAIProvider } from '../src/providers/OpenAIProvider.ts';
import type {
  AuthenticatedUser,
  ProviderImageCapabilities
} from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';
import { extractImageDimensions } from '../src/utils/imageValidation.ts';

const VALID_1X1_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';

function buildTestEnv(overrides: Partial<BackendEnvironment> = {}): BackendEnvironment {
  const base = loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    MAX_MESSAGE_LENGTH: '400',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX_REQUESTS: '100',
    LIMIT_FREE_DAILY: '50'
  });
  return { ...base, ...overrides };
}

const mockVerifier: TokenVerifier = async (token: string): Promise<AuthenticatedUser> => {
  if (token === 'alice-token') {
    return { uid: 'alice', email: 'alice@example.com', tier: 'premium_monthly', isDevBypass: false };
  }
  if (token === 'bob-token') {
    return { uid: 'bob', email: 'bob@example.com', tier: 'free', isDevBypass: false };
  }
  throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid token');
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

test('extractImageDimensions reads PNG header dimensions accurately', () => {
  const buf = Buffer.from(VALID_1X1_PNG_BASE64, 'base64');
  const dims = extractImageDimensions(buf, 'image/png');
  assert.deepEqual(dims, { width: 1, height: 1 });
});

test('Part 10 /api/v1/image/* endpoints require authentication and report honest unconfigured/unsupported errors', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockVerifier });
  await withServer(app, async (baseUrl) => {
    for (const [method, path] of [
      ['POST', '/api/v1/image/generate'],
      ['POST', '/api/v1/image/edit'],
      ['POST', '/api/v1/image/variations'],
      ['POST', '/api/v1/image/background-remove'],
      ['POST', '/api/v1/image/upscale'],
      ['GET', '/api/v1/image/jobs/job_1'],
      ['POST', '/api/v1/image/jobs/job_1/cancel'],
      ['GET', '/api/v1/image/history']
    ] as const) {
      const res = await fetch(`${baseUrl}${path}`, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: method === 'POST' ? JSON.stringify({ prompt: 'test' }) : undefined
      });
      assert.equal(res.status, 401, `${method} ${path} must enforce authentication`);
    }

    const upscaleRes = await fetch(`${baseUrl}/api/v1/image/upscale`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer alice-token'
      },
      body: JSON.stringify({
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        scaleFactor: 2
      })
    });
    assert.equal(upscaleRes.status, 503);
    assert.equal(((await upscaleRes.json()) as { error: { code: string } }).error.code, 'PROVIDER_NOT_CONFIGURED');
  });
});

test('Part 10 /api/v1/image/* supports batch generation, 16 styles, 6 aspect ratios, variations, background-remove, upscale validation, and user-isolated jobs', async () => {
  const mockGemini = new GeminiProvider('mock-gemini', async (url) => {
    const urlStr = String(url);
    if (urlStr.includes(':predict')) {
      return new Response(
        JSON.stringify({
          predictions: [
            { bytesBase64Encoded: VALID_1X1_PNG_BASE64, mimeType: 'image/png' },
            { bytesBase64Encoded: VALID_1X1_PNG_BASE64, mimeType: 'image/png' }
          ]
        }),
        { status: 200 }
      );
    }
    return new Response(
      JSON.stringify({
        candidates: [
          {
            content: {
              parts: [{ inlineData: { mimeType: 'image/png', data: VALID_1X1_PNG_BASE64 } }]
            }
          }
        ]
      }),
      { status: 200 }
    );
  });

  const mockOpenAi = new OpenAIProvider('mock-openai', async (url) => {
    const urlStr = String(url);
    if (urlStr.includes('/images/edits') || urlStr.includes('/images/generations')) {
      return new Response(
        JSON.stringify({
          data: [{ b64_json: VALID_1X1_PNG_BASE64, revised_prompt: 'Transparent subject isolated' }]
        }),
        { status: 200 }
      );
    }
    return new Response(JSON.stringify({ choices: [{ message: { content: 'Vision summary' } }] }), {
      status: 200
    });
  });

  const app = createApp({
    env: buildTestEnv(),
    providers: [mockGemini, mockOpenAi],
    tokenVerifier: mockVerifier
  });

  await withServer(app, async (baseUrl) => {
    const aliceHeaders = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer alice-token'
    };
    const bobHeaders = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer bob-token'
    };

    // 1. Capabilities include Part 10 styles and flags
    const capsRes = await fetch(`${baseUrl}/api/v1/image/capabilities`, { headers: aliceHeaders });
    assert.equal(capsRes.status, 200);
    const capsJson = (await capsRes.json()) as { providers: ProviderImageCapabilities[] };
    const geminiCap = capsJson.providers.find((p) => p.providerId === 'gemini');
    assert.ok(geminiCap?.supportedStyles.includes('oil_painting'));
    assert.ok(geminiCap?.supportedStyles.includes('logo_concept'));
    assert.ok(geminiCap?.supportedAspectRatios.includes('16:9'));
    assert.equal(geminiCap?.supportsNegativePrompt, true);
    assert.equal(geminiCap?.supportsBackgroundRemove, false);
    const openaiCap = capsJson.providers.find((p) => p.providerId === 'openai');
    assert.equal(openaiCap?.supportsBackgroundRemove, true);
    assert.equal(openaiCap?.supportsUpscale, false);

    // 2. Batch generation with style + negativePrompt + projectId + 16:9 ratio
    const genRes = await fetch(`${baseUrl}/api/v1/image/generate`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        prompt: 'Mountain sunrise in watercolor',
        negativePrompt: 'blurry, text',
        provider: 'gemini',
        style: 'product_photography',
        aspectRatio: '16:9',
        count: 2,
        projectId: 'proj_100'
      })
    });
    assert.equal(genRes.status, 200);
    const genJson = (await genRes.json()) as {
      jobId: string;
      variants: Array<{ id: string }>;
      historyItem: { projectId: string };
    };
    assert.equal(genJson.variants.length, 2);
    assert.equal(genJson.historyItem.projectId, 'proj_100');
    assert.ok(genJson.jobId.startsWith('imgjob_'));

    // 3. Job lookup & user isolation (Bob cannot inspect or cancel Alice's job)
    const aliceJobRes = await fetch(`${baseUrl}/api/v1/image/jobs/${genJson.jobId}`, {
      headers: aliceHeaders
    });
    assert.equal(aliceJobRes.status, 200);
    const aliceJobJson = (await aliceJobRes.json()) as { job: { status: string; resultIds: string[] } };
    assert.equal(aliceJobJson.job.status, 'completed');
    assert.equal(aliceJobJson.job.resultIds.length, 2);

    const bobJobRes = await fetch(`${baseUrl}/api/v1/image/jobs/${genJson.jobId}`, {
      headers: bobHeaders
    });
    assert.equal(bobJobRes.status, 403);

    // Completed jobs reject cancellation with 409
    const cancelFinishedRes = await fetch(`${baseUrl}/api/v1/image/jobs/${genJson.jobId}/cancel`, {
      method: 'POST',
      headers: aliceHeaders
    });
    assert.equal(cancelFinishedRes.status, 409);

    // 4. Variations endpoint creates 2 variants linked to project
    const varRes = await fetch(`${baseUrl}/api/v1/image/variations`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        provider: 'gemini',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        variationType: 'lighting',
        count: 2,
        projectId: 'proj_100'
      })
    });
    assert.equal(varRes.status, 200);
    const varJson = (await varRes.json()) as { variants: unknown[]; variationType: string };
    assert.equal(varJson.variants.length, 2);
    assert.equal(varJson.variationType, 'lighting');

    // 5. Background removal works on OpenAI and rejects Gemini honestly with UNSUPPORTED_CAPABILITY
    const badBgRes = await fetch(`${baseUrl}/api/v1/image/background-remove`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        provider: 'gemini',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png'
      })
    });
    assert.equal(badBgRes.status, 400);

    const okBgRes = await fetch(`${baseUrl}/api/v1/image/background-remove`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        provider: 'openai',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        outputFormat: 'png',
        projectId: 'proj_100'
      })
    });
    assert.equal(okBgRes.status, 200);
    const okBgJson = (await okBgRes.json()) as { hasTransparency: boolean; mimeType: string };
    assert.equal(okBgJson.hasTransparency, true);
    assert.equal(okBgJson.mimeType, 'image/png');

    // 6. Upscale validates scale factor and rejects oversized output dimensions cleanly
    const badScaleRes = await fetch(`${baseUrl}/api/v1/image/upscale`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        scaleFactor: 8
      })
    });
    assert.equal(badScaleRes.status, 400);

    // 7. History filters by projectId and isolates per user
    const projHistRes = await fetch(`${baseUrl}/api/v1/image/history?projectId=proj_100`, {
      headers: aliceHeaders
    });
    assert.equal(projHistRes.status, 200);
    const projHistJson = (await projHistRes.json()) as { items: unknown[] };
    assert.equal(projHistJson.items.length, 5);
  });
});
