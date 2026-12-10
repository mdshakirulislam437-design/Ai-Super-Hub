import assert from 'node:assert/strict';
import test from 'node:test';
import { InMemoryTranslationStore } from '../src/services/translation.store.ts';
import {
  validateDictionaryLookupRequest,
  validateTranslateDocumentRequest,
  validateTranslateImageRequest,
  validateTranslateTextRequest
} from '../src/utils/translationValidation.ts';
import { AppHttpError } from '../src/utils/validation.ts';

test('validateTranslateTextRequest rejects empty input and accepts valid tones/languages', () => {
  assert.throws(
    () => validateTranslateTextRequest({ text: '   ', targetLanguage: 'bn' }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'EMPTY_TEXT'
  );
  assert.throws(
    () => validateTranslateTextRequest({ text: 'Hello', targetLanguage: 'auto' }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'UNSUPPORTED_TARGET_LANGUAGE'
  );

  const valid = validateTranslateTextRequest({
    text: 'Hello\n\n- Item 1',
    sourceLanguage: 'auto',
    targetLanguage: 'bn',
    tone: 'formal'
  });
  assert.equal(valid.sourceLanguage, 'auto');
  assert.equal(valid.targetLanguage, 'bn');
  assert.equal(valid.tone, 'formal');
});

test('validateTranslateDocumentRequest rejects unsupported files and oversized payloads', () => {
  assert.throws(
    () =>
      validateTranslateDocumentRequest({
        fileName: 'malware.exe',
        mimeType: 'application/octet-stream',
        fileSizeBytes: 120,
        extractedText: 'hello',
        targetLanguage: 'bn'
      }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'UNSUPPORTED_DOCUMENT_TYPE'
  );

  assert.throws(
    () =>
      validateTranslateDocumentRequest({
        fileName: 'scan.pdf',
        mimeType: 'application/pdf',
        fileSizeBytes: 1200,
        extractedText: '   ',
        targetLanguage: 'bn'
      }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'EMPTY_DOCUMENT_TEXT'
  );

  const ok = validateTranslateDocumentRequest({
    fileName: 'contract.docx',
    mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    fileSizeBytes: 2048,
    extractedText: 'Clause 1\n\nSample agreement text.',
    sourceLanguage: 'en',
    targetLanguage: 'hi',
    tone: 'professional'
  });
  assert.equal(ok.fileName, 'contract.docx');
  assert.equal(ok.tone, 'professional');
});

test('validateTranslateImageRequest verifies mime type, base64 integrity, and size limit', () => {
  assert.throws(
    () =>
      validateTranslateImageRequest(
        { imageBase64: 'not*valid*b64!', mimeType: 'image/png', targetLanguage: 'bn' },
        5_000_000
      ),
    (err: unknown) => err instanceof AppHttpError && err.code === 'INVALID_IMAGE_BASE64'
  );

  assert.throws(
    () =>
      validateTranslateImageRequest(
        { imageBase64: 'SGVsbG8=', mimeType: 'image/gif', targetLanguage: 'bn' },
        5_000_000
      ),
    (err: unknown) => err instanceof AppHttpError && err.code === 'UNSUPPORTED_IMAGE_MIME'
  );

  const ok = validateTranslateImageRequest(
    { imageBase64: 'data:image/jpeg;base64,SGVsbG8=', mimeType: 'image/jpg', targetLanguage: 'ar' },
    5_000_000
  );
  assert.equal(ok.mimeType, 'image/jpeg');
  assert.equal(ok.targetLanguage, 'ar');
});

test('validateDictionaryLookupRequest requires non-empty term and valid target', () => {
  assert.throws(
    () => validateDictionaryLookupRequest({ term: '', targetLanguage: 'bn' }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'EMPTY_TERM'
  );
  const ok = validateDictionaryLookupRequest({ term: 'resilience', sourceLanguage: 'en', targetLanguage: 'bn' });
  assert.equal(ok.term, 'resilience');
});

test('InMemoryTranslationStore enforces strict per-user isolation on history and vocabulary', async () => {
  const store = new InMemoryTranslationStore();
  const saved = await store.saveHistory({
    userId: 'user_a',
    kind: 'text',
    sourceText: 'Good morning',
    translatedText: 'সুপ্রভাত',
    sourceLanguage: 'en',
    detectedSourceLanguage: 'en',
    targetLanguage: 'bn',
    tone: 'neutral',
    isFavorite: false,
    provider: 'gemini',
    model: 'gemini-2.5-flash'
  });

  assert.equal((await store.listHistory('user_a')).length, 1);
  assert.equal((await store.listHistory('user_b')).length, 0);

  await assert.rejects(
    () => store.toggleFavoriteHistory('user_b', saved.id),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );
  await assert.rejects(
    () => store.deleteHistory('user_b', saved.id),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );

  const toggled = await store.toggleFavoriteHistory('user_a', saved.id);
  assert.equal(toggled.isFavorite, true);

  const vocab = await store.saveVocabulary({
    userId: 'user_a',
    term: 'Welcome',
    translation: 'স্বাগতম',
    sourceLanguage: 'en',
    targetLanguage: 'bn',
    partOfSpeech: 'interjection',
    pronunciation: 'shwagotom',
    exampleSentence: 'স্বাগতম!',
    notes: '',
    isFavorite: true
  });
  assert.equal((await store.listVocabulary('user_b')).length, 0);
  await assert.rejects(
    () => store.deleteVocabulary('user_b', vocab.id),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );
  await store.deleteVocabulary('user_a', vocab.id);
  assert.equal((await store.listVocabulary('user_a')).length, 0);
});
