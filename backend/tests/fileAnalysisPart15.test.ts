import assert from 'node:assert/strict';
import test from 'node:test';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { FileAnalysisService } from '../src/services/fileAnalysis.service.ts';
import { InMemoryFileAnalysisStore } from '../src/services/fileAnalysis.store.ts';
import {
  MAX_FILE_ANALYSIS_UPLOAD_BYTES,
  sanitizeUploadFileName,
  validateAnalyzeFileRequest,
  validateAnalyzeImageFileRequest,
  validateCompareFilesRequest,
  validateFileChatRequest,
  validateRegisterFileRequest
} from '../src/utils/fileAnalysisValidation.ts';

const testEnv = {
  nodeEnv: 'test',
  isProduction: false,
  port: 8080,
  serviceName: 'AI Super Hub Test',
  allowedOrigins: [],
  firebaseProjectId: '',
  firestoreDatabaseId: '(default)',
  allowDevAuthBypass: false,
  enableStreaming: true,
  requestTimeoutMs: 30_000,
  imageRequestTimeoutMs: 60_000,
  videoRequestTimeoutMs: 90_000,
  audioRequestTimeoutMs: 45_000,
  sttRequestTimeoutMs: 90_000,
  maxImageUploadBytes: 5 * 1024 * 1024,
  maxAudioUploadBytes: 25 * 1024 * 1024,
  maxMessageLength: 8000,
  maxContextMessages: 12,
  rateLimitWindowMs: 60_000,
  rateLimitMaxRequests: 30,
  usageLimits: {
    freeDaily: 20,
    monthlyDaily: 200,
    sixMonthDaily: 500,
    perModelDaily: { advanced: 30, reasoning: 40, research: 25 },
    perTaskDaily: { reasoning: 40, research: 25 }
  },
  providerKeys: { gemini: '', openai: '', anthropic: '', deepseek: '' },
  otherProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  videoProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  audioProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  sttProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  researchSearch: {
    tavilyApiKey: '',
    braveApiKey: '',
    serperApiKey: '',
    semanticScholarApiKey: '',
    enableOpenAcademicSearch: false,
    openAlexMailto: ''
  }
} as unknown as BackendEnvironment;

const userA = {
  uid: 'user_alpha',
  email: 'alpha@example.com',
  emailVerified: true,
  tier: 'free' as const
};

test('validateRegisterFileRequest blocks executables, bad extensions, oversized files, and magic-byte spoofing', () => {
  assert.throws(() => validateRegisterFileRequest({
    fileName: 'payload.exe',
    mimeType: 'application/octet-stream',
    sizeBytes: 1024
  }), (err: any) => err?.code === 'DANGEROUS_FILE_TYPE');

  assert.throws(() => validateRegisterFileRequest({
    fileName: 'script.sh',
    mimeType: 'text/x-shellscript',
    sizeBytes: 256
  }), (err: any) => err?.code === 'DANGEROUS_FILE_TYPE');

  assert.throws(() => validateRegisterFileRequest({
    fileName: 'huge.pdf',
    mimeType: 'application/pdf',
    sizeBytes: MAX_FILE_ANALYSIS_UPLOAD_BYTES + 1
  }), (err: any) => err?.code === 'INVALID_FILE_SIZE');

  // Magic-byte mismatch: .pdf claim with PNG bytes
  assert.throws(() => validateRegisterFileRequest({
    fileName: 'spoof.pdf',
    mimeType: 'application/pdf',
    sizeBytes: 512,
    headerHex: '89504E470D0A1A0A'
  }), (err: any) => err?.code === 'FILE_SIGNATURE_MISMATCH');

  const valid = validateRegisterFileRequest({
    fileName: '../../q3/report.pdf',
    mimeType: 'application/pdf',
    sizeBytes: 4096,
    headerHex: '255044462D312E34',
    extractedText: '[Page 1]\nRevenue rose 14%.'
  });
  assert.equal(valid.extension, 'pdf');
  assert.equal(valid.category, 'document');
  assert.ok(!valid.fileName.includes('..'));
});

test('sanitizeUploadFileName strips path traversal segments and null bytes', () => {
  const safe = sanitizeUploadFileName('..\\..\\etc\\passwd\0.txt');
  assert.ok(!safe.includes('..'));
  assert.ok(!safe.includes('/'));
  assert.ok(!safe.includes('\\'));
});

test('analyze, chat, compare, and image validators reject empty content or unsupported mime types', () => {
  assert.throws(() => validateAnalyzeFileRequest({
    fileName: 'scan.pdf',
    category: 'document',
    extractedText: '   ',
    task: 'summary'
  }), (err: any) => err?.code === 'UNREADABLE_FILE_CONTENT');

  assert.throws(() => validateFileChatRequest({
    files: [{ fileName: 'empty.txt', category: 'document', extractedText: '' }],
    question: 'What does this say?'
  }), (err: any) => err?.code === 'UNREADABLE_FILE_CONTENT');

  assert.throws(() => validateCompareFilesRequest({
    files: [{ fileName: 'only_one.txt', category: 'document', extractedText: 'abc' }]
  }), (err: any) => err?.code === 'INVALID_COMPARE_COUNT');

  assert.throws(() => validateAnalyzeImageFileRequest({
    fileName: 'photo.gif',
    mimeType: 'image/gif',
    imageBase64: 'ZmFrZQ==',
    task: 'image_ocr'
  }, 5 * 1024 * 1024), (err: any) => err?.code === 'UNSUPPORTED_IMAGE_MIME');
});

test('InMemoryFileAnalysisStore enforces per-user ownership, storage quota, and expiration pruning', async () => {
  const store = new InMemoryFileAnalysisStore();
  const saved = await store.saveFile({
    userId: 'user_a',
    fileName: 'budget.xlsx',
    displayLabel: 'budget.xlsx',
    extension: 'xlsx',
    category: 'spreadsheet',
    mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    sizeBytes: 1024,
    extractedText: '[Sheet: Summary]\nQ1 | 1200',
    extractionStatus: 'extracted',
    extractionNote: 'Extracted 1 sheet',
    sheetNames: ['Summary'],
    rowCount: 2,
    columnCount: 2
  });

  assert.equal((await store.listFiles('user_a')).length, 1);
  assert.equal((await store.listFiles('user_b')).length, 0);

  await assert.rejects(() => store.getFile('user_b', saved.id), (err: any) => err?.statusCode === 403);
  await assert.rejects(() => store.renameFile('user_b', saved.id, 'hack'), (err: any) => err?.statusCode === 403);
  await assert.rejects(() => store.deleteFile('user_b', saved.id), (err: any) => err?.statusCode === 403);

  const renamed = await store.renameFile('user_a', saved.id, 'Q1 Operating Budget');
  assert.equal(renamed.displayLabel, 'Q1 Operating Budget');

  const futureMs = Date.now() + 8 * 86_400_000;
  const pruned = await store.pruneExpired(futureMs);
  assert.equal(pruned, 1);
  assert.equal((await store.listFiles('user_a')).length, 0);
});

test('FileAnalysisService reports missing AI/vision keys honestly and refuses unreadable file comparison', async () => {
  const store = new InMemoryFileAnalysisStore();
  const service = new FileAnalysisService([], testEnv, new UsageLimitTracker(testEnv.usageLimits), store);

  const caps = service.getCapabilities();
  assert.equal(caps.aiAnalysisAvailable, false);
  assert.equal(caps.visionOcrAvailable, false);
  assert.deepEqual(caps.supportedFormats.spreadsheets, ['xlsx', 'csv']);

  const compare = await service.compareFiles({
    files: [
      { fileName: 'v1.pdf', category: 'document', extractedText: 'Clause 1: Net 30' },
      { fileName: 'v2_scan.pdf', category: 'document', extractedText: '' }
    ],
    focus: 'payment terms',
    responseLanguage: 'en',
    provider: 'auto',
    model: 'general'
  }, userA);

  assert.equal(compare.comparable, false);
  assert.deepEqual(compare.unreadableFiles, ['v2_scan.pdf']);

  await assert.rejects(
    () => service.analyzeImageFile({
      fileName: 'chart.png',
      mimeType: 'image/png',
      imageBase64: 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
      task: 'image_ocr',
      question: '',
      responseLanguage: 'en',
      provider: 'auto',
      model: 'general'
    }, userA),
    (err: any) => err?.code === 'VISION_OCR_UNAVAILABLE'
  );
});
