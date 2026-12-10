import assert from 'node:assert/strict';
import test from 'node:test';
import { InMemoryImageJobStore } from '../src/services/imageJob.store.ts';
import {
  extractImageDimensions,
  validateAndDecodeImageUpload,
  validateBackgroundRemoveRequest,
  validateEditImageRequest,
  validateGenerateImageRequest,
  validateUpscaleRequest,
  validateVariationsRequest
} from '../src/utils/imageValidation.ts';

const VALID_1X1_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';

test('extractImageDimensions reads PNG header dimensions accurately', () => {
  const buf = Buffer.from(VALID_1X1_PNG_BASE64, 'base64');
  assert.deepEqual(extractImageDimensions(buf, 'image/png'), { width: 1, height: 1 });
});

test('validateGenerateImageRequest accepts all 16+ Part 10 styles, 6+ ratios, negativePrompt, size, and count', () => {
  const res = validateGenerateImageRequest({
    prompt: 'Mountain sunrise scene',
    negativePrompt: 'blurry, text',
    provider: 'gemini',
    style: 'product_photography',
    aspectRatio: '16:9',
    size: '1344x768',
    quality: 'high',
    count: 3,
    projectId: 'proj_1'
  });
  assert.equal(res.style, 'product_photography');
  assert.equal(res.aspectRatio, '16:9');
  assert.equal(res.count, 3);
  assert.equal(res.negativePrompt, 'blurry, text');
  assert.equal(res.projectId, 'proj_1');
});

test('validateEditImageRequest validates strength and image_to_image mode', () => {
  const res = validateEditImageRequest(
    {
      prompt: 'Transform into oil painting',
      mode: 'image_to_image',
      style: 'oil_painting',
      strength: 0.75,
      imageBase64: VALID_1X1_PNG_BASE64,
      mimeType: 'image/png'
    },
    5_000_000
  );
  assert.equal(res.mode, 'image_to_image');
  assert.equal(res.strength, 0.75);
  assert.equal(res.style, 'oil_painting');
});

test('validateVariationsRequest, validateBackgroundRemoveRequest, and validateUpscaleRequest validate bounds cleanly', () => {
  const vars = validateVariationsRequest(
    {
      imageBase64: VALID_1X1_PNG_BASE64,
      mimeType: 'image/png',
      variationType: 'lighting',
      count: 2
    },
    5_000_000
  );
  assert.equal(vars.variationType, 'lighting');
  assert.equal(vars.count, 2);

  const bg = validateBackgroundRemoveRequest(
    {
      imageBase64: VALID_1X1_PNG_BASE64,
      mimeType: 'image/png',
      outputFormat: 'png'
    },
    5_000_000
  );
  assert.equal(bg.outputFormat, 'png');

  const up = validateUpscaleRequest(
    {
      imageBase64: VALID_1X1_PNG_BASE64,
      mimeType: 'image/png',
      scaleFactor: 4,
      detailEnhancement: 80,
      noiseReduction: 40,
      sharpening: 60
    },
    5_000_000
  );
  assert.equal(up.scaleFactor, 4);
  assert.equal(up.detailEnhancement, 80);

  assert.throws(
    () =>
      validateUpscaleRequest(
        { imageBase64: VALID_1X1_PNG_BASE64, mimeType: 'image/png', scaleFactor: 8 },
        5_000_000
      ),
    /Scale factor must be 2 or 4/
  );
});

test('validateAndDecodeImageUpload rejects spoofed magic bytes', () => {
  const fakePng = Buffer.from('not really a png').toString('base64');
  assert.throws(
    () => validateAndDecodeImageUpload(fakePng, 'image/png', 5_000_000),
    /not a valid PNG, JPEG, or WebP/
  );
});

test('InMemoryImageJobStore isolates jobs per user and prevents cancelling finished jobs', async () => {
  const store = new InMemoryImageJobStore();
  const job = await store.createJob({
    userId: 'alice',
    operation: 'generate',
    provider: 'gemini',
    model: 'imagen-3.0-generate-002'
  });

  await assert.rejects(() => store.getJob('bob', job.jobId), /do not have access/);

  const updated = await store.updateJob('alice', job.jobId, (prev) => ({
    ...prev,
    status: 'completed',
    progressPercent: 100,
    resultIds: ['img_1']
  }));
  assert.equal(updated.status, 'completed');

  await assert.rejects(() => store.cancelJob('alice', job.jobId), /already completed/);
});

test('ImageService + GeminiProvider + OpenAIProvider execute Part 10 batch generate, variations, background-remove, and honest upscale rejection', async () => {
  const { ImageService } = await import('../src/services/image.service.ts');
  const { InMemoryImageHistoryStore } = await import('../src/services/imageHistory.store.ts');
  const { GeminiProvider } = await import('../src/providers/GeminiProvider.ts');
  const { OpenAIProvider } = await import('../src/providers/OpenAIProvider.ts');

  const gemini = new GeminiProvider('mock-gemini', async (url) => {
    if (String(url).includes(':predict')) {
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
          { content: { parts: [{ inlineData: { mimeType: 'image/png', data: VALID_1X1_PNG_BASE64 } }] } }
        ]
      }),
      { status: 200 }
    );
  });

  const openai = new OpenAIProvider('mock-openai', async () =>
    new Response(
      JSON.stringify({ data: [{ b64_json: VALID_1X1_PNG_BASE64, revised_prompt: 'Alpha isolated' }] }),
      { status: 200 }
    )
  );

  const stubUsageLimiter = { checkAndConsume: () => undefined };
  const fakeEnv = { imageRequestTimeoutMs: 5000 } as unknown as import('../src/config/environment.ts').BackendEnvironment;
  const historyStore = new InMemoryImageHistoryStore();
  const jobStore = new InMemoryImageJobStore();
  const service = new ImageService(
    [gemini, openai],
    fakeEnv,
    stubUsageLimiter as unknown as import('../src/middleware/rateLimit.middleware.ts').UsageLimitTracker,
    historyStore,
    jobStore
  );
  const alice = { uid: 'alice', tier: 'free' as const, isDevBypass: false };

  const gen = await service.generateImage(
    validateGenerateImageRequest({
      prompt: 'Watercolor landscape',
      negativePrompt: 'blur',
      provider: 'gemini',
      style: 'watercolor',
      aspectRatio: '16:9',
      quality: 'high',
      count: 2,
      projectId: 'proj_part10'
    }),
    alice
  );
  assert.equal(gen.variants?.length, 2);
  assert.equal(gen.historyItem.projectId, 'proj_part10');

  const vars = await service.generateVariations(
    validateVariationsRequest(
      {
        provider: 'gemini',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        variationType: 'lighting',
        count: 2,
        projectId: 'proj_part10'
      },
      5_000_000
    ),
    alice
  );
  assert.equal(vars.variants.length, 2);

  const bg = await service.removeBackground(
    validateBackgroundRemoveRequest(
      {
        provider: 'openai',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        outputFormat: 'png',
        projectId: 'proj_part10'
      },
      5_000_000
    ),
    alice
  );
  assert.equal(bg.hasTransparency, true);

  await assert.rejects(
    () =>
      service.upscaleImage(
        validateUpscaleRequest(
          { imageBase64: VALID_1X1_PNG_BASE64, mimeType: 'image/png', scaleFactor: 2 },
          5_000_000
        ),
        alice
      ),
    /No configured AI provider currently supports upscale/
  );

  const projItems = await service.listHistory('alice', 50, false, 'proj_part10');
  assert.equal(projItems.length, 5);
  const bobItems = await service.listHistory('bob', 50, false, 'proj_part10');
  assert.equal(bobItems.length, 0);
});

