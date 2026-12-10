import type { RequestedProviderId } from '../types/api.types.ts';
import type {
  DictionaryLookupRequest,
  TranslateDocumentRequest,
  TranslateImageRequest,
  TranslateTextRequest,
  TranslationKind,
  TranslationTone
} from '../types/translation.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

export const TRANSLATION_SUPPORTED_TONES: readonly TranslationTone[] = [
  'neutral',
  'formal',
  'casual',
  'professional'
];

export const TRANSLATION_SUPPORTED_DOC_EXTENSIONS = new Set<string>(['pdf', 'docx', 'txt']);
export const TRANSLATION_SUPPORTED_DOC_MIMES = new Set<string>([
  'application/pdf',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  'text/plain'
]);

export const MAX_TRANSLATION_TEXT_CHARS = 12_000;
export const MAX_TRANSLATION_DOCUMENT_BYTES = 12 * 1024 * 1024;
export const MAX_TRANSLATION_DOCUMENT_CHARS = 30_000;

const SUPPORTED_LANGUAGE_CODE_SET = new Set<string>(SUPPORTED_LANGUAGES.map((l) => l.code));
const TARGET_LANGUAGE_CODE_SET = new Set<string>(
  SUPPORTED_LANGUAGES.filter((l) => l.code !== 'auto').map((l) => l.code)
);
const PROVIDER_SET = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const TONE_SET = new Set<string>(TRANSLATION_SUPPORTED_TONES);
const KIND_SET = new Set<string>(['text', 'document', 'image', 'voice', 'conversation']);

export interface ValidatedTranslateTextInput {
  text: string;
  sourceLanguage: string;
  targetLanguage: string;
  tone: TranslationTone;
  provider: RequestedProviderId;
  model: string;
  kind: TranslationKind;
}

export interface ValidatedTranslateDocumentInput {
  fileName: string;
  mimeType: string;
  fileSizeBytes: number;
  extractedText: string;
  sourceLanguage: string;
  targetLanguage: string;
  tone: TranslationTone;
  provider: RequestedProviderId;
  model: string;
}

export interface ValidatedTranslateImageInput {
  imageBase64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  fileName: string;
  sourceLanguageHint: string;
  targetLanguage: string;
  tone: TranslationTone;
  provider: RequestedProviderId;
  model: string;
}

export interface ValidatedDictionaryLookupInput {
  term: string;
  sourceLanguage: string;
  targetLanguage: string;
  provider: RequestedProviderId;
  model: string;
}

function asObj(raw: unknown): Record<string, unknown> {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  return raw as Record<string, unknown>;
}

function normalizeProvider(raw: unknown): RequestedProviderId {
  const val = typeof raw === 'string' && raw.trim() ? raw.trim().toLowerCase() : 'auto';
  if (!PROVIDER_SET.has(val)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported AI provider: ${val}.`);
  }
  return val as RequestedProviderId;
}

function normalizeModel(raw: unknown): string {
  if (typeof raw !== 'string' || !raw.trim()) return 'general';
  return raw.trim().slice(0, 80);
}

export function normalizeTranslationSourceLanguage(raw: unknown): string {
  const code = typeof raw === 'string' && raw.trim() ? raw.trim() : 'auto';
  if (!SUPPORTED_LANGUAGE_CODE_SET.has(code)) {
    throw new AppHttpError(400, 'UNSUPPORTED_LANGUAGE', `Unsupported source language code: ${code}.`);
  }
  return code;
}

export function normalizeTranslationTargetLanguage(raw: unknown): string {
  const code = typeof raw === 'string' ? raw.trim() : '';
  if (!code || !TARGET_LANGUAGE_CODE_SET.has(code)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_TARGET_LANGUAGE',
      `Target language is required and must be a supported language code (received "${code || 'empty'}").`
    );
  }
  return code;
}

function normalizeTone(raw: unknown): TranslationTone {
  const tone = typeof raw === 'string' && raw.trim() ? raw.trim().toLowerCase() : 'neutral';
  if (!TONE_SET.has(tone)) {
    throw new AppHttpError(400, 'INVALID_TONE', `Unsupported translation tone: ${tone}.`);
  }
  return tone as TranslationTone;
}

function normalizeKind(raw: unknown): TranslationKind {
  const kind = typeof raw === 'string' && raw.trim() ? raw.trim().toLowerCase() : 'text';
  if (!KIND_SET.has(kind)) return 'text';
  return kind as TranslationKind;
}

export function resolveLanguageDisplayName(code: string): string {
  return SUPPORTED_LANGUAGES.find((l) => l.code === code)?.englishName ?? code;
}

export function validateTranslateTextRequest(raw: unknown): ValidatedTranslateTextInput {
  const obj = asObj(raw) as Partial<TranslateTextRequest>;
  const text = typeof obj.text === 'string' ? obj.text.trim() : '';
  if (!text) {
    throw new AppHttpError(400, 'EMPTY_TEXT', 'Enter text to translate.');
  }
  if (text.length > MAX_TRANSLATION_TEXT_CHARS) {
    throw new AppHttpError(
      400,
      'TEXT_TOO_LONG',
      `Text cannot exceed ${MAX_TRANSLATION_TEXT_CHARS} characters.`
    );
  }
  return {
    text,
    sourceLanguage: normalizeTranslationSourceLanguage(obj.sourceLanguage),
    targetLanguage: normalizeTranslationTargetLanguage(obj.targetLanguage),
    tone: normalizeTone(obj.tone),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model),
    kind: normalizeKind(obj.kind)
  };
}

export function validateTranslateDocumentRequest(raw: unknown): ValidatedTranslateDocumentInput {
  const obj = asObj(raw) as Partial<TranslateDocumentRequest>;
  const fileName = typeof obj.fileName === 'string' ? obj.fileName.trim() : '';
  if (!fileName || fileName.length > 220) {
    throw new AppHttpError(400, 'INVALID_FILE_NAME', 'A valid document filename is required.');
  }
  const ext = fileName.split('.').pop()?.toLowerCase() ?? '';
  const mimeType = typeof obj.mimeType === 'string' ? obj.mimeType.trim().toLowerCase() : '';
  const validExt = TRANSLATION_SUPPORTED_DOC_EXTENSIONS.has(ext);
  const validMime = TRANSLATION_SUPPORTED_DOC_MIMES.has(mimeType);
  if (!validExt && !validMime) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_DOCUMENT_TYPE',
      'Only PDF, DOCX, and TXT documents are supported for translation.'
    );
  }

  const fileSizeBytes = typeof obj.fileSizeBytes === 'number' ? obj.fileSizeBytes : 0;
  if (fileSizeBytes < 0 || fileSizeBytes > MAX_TRANSLATION_DOCUMENT_BYTES) {
    throw new AppHttpError(
      400,
      'DOCUMENT_TOO_LARGE',
      `Document exceeds maximum allowed size (${MAX_TRANSLATION_DOCUMENT_BYTES / (1024 * 1024)} MB).`
    );
  }

  const extractedText = typeof obj.extractedText === 'string' ? obj.extractedText.trim() : '';
  if (!extractedText) {
    throw new AppHttpError(
      400,
      'EMPTY_DOCUMENT_TEXT',
      'No readable text could be extracted from this document.'
    );
  }
  if (extractedText.length > MAX_TRANSLATION_DOCUMENT_CHARS) {
    throw new AppHttpError(
      400,
      'DOCUMENT_TEXT_TOO_LONG',
      `Extracted document text exceeds ${MAX_TRANSLATION_DOCUMENT_CHARS} characters.`
    );
  }

  return {
    fileName,
    mimeType: mimeType || (ext === 'pdf' ? 'application/pdf' : ext === 'docx'
      ? 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
      : 'text/plain'),
    fileSizeBytes,
    extractedText,
    sourceLanguage: normalizeTranslationSourceLanguage(obj.sourceLanguage),
    targetLanguage: normalizeTranslationTargetLanguage(obj.targetLanguage),
    tone: normalizeTone(obj.tone),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}

export function validateTranslateImageRequest(
  raw: unknown,
  maxImageUploadBytes: number
): ValidatedTranslateImageInput {
  const obj = asObj(raw) as Partial<TranslateImageRequest>;
  const rawBase64 = typeof obj.imageBase64 === 'string' ? obj.imageBase64.trim() : '';
  if (!rawBase64) {
    throw new AppHttpError(400, 'EMPTY_IMAGE', 'Upload an image to recognize and translate text.');
  }
  const cleanBase64 = rawBase64.replace(/^data:image\/[a-zA-Z0-9+.-]+;base64,/, '').replace(/\s+/g, '');
  if (!/^[A-Za-z0-9+/=]+$/.test(cleanBase64)) {
    throw new AppHttpError(400, 'INVALID_IMAGE_BASE64', 'Invalid base64 image payload.');
  }
  const byteLen = Buffer.from(cleanBase64, 'base64').byteLength;
  if (byteLen === 0 || byteLen > maxImageUploadBytes) {
    throw new AppHttpError(
      400,
      'IMAGE_TOO_LARGE',
      `Image must be non-empty and at most ${Math.round(maxImageUploadBytes / (1024 * 1024))} MB.`
    );
  }

  const rawMime = typeof obj.mimeType === 'string' ? obj.mimeType.trim().toLowerCase() : 'image/jpeg';
  const normalizedMime = rawMime === 'image/jpg' ? 'image/jpeg' : rawMime;
  if (
    normalizedMime !== 'image/png' &&
    normalizedMime !== 'image/jpeg' &&
    normalizedMime !== 'image/webp'
  ) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_IMAGE_MIME',
      'Only PNG, JPEG, and WEBP images are supported for OCR translation.'
    );
  }

  return {
    imageBase64: cleanBase64,
    mimeType: normalizedMime,
    fileName: typeof obj.fileName === 'string' && obj.fileName.trim() ? obj.fileName.trim().slice(0, 120) : 'image',
    sourceLanguageHint: normalizeTranslationSourceLanguage(obj.sourceLanguageHint),
    targetLanguage: normalizeTranslationTargetLanguage(obj.targetLanguage),
    tone: normalizeTone(obj.tone),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}

export function validateDictionaryLookupRequest(raw: unknown): ValidatedDictionaryLookupInput {
  const obj = asObj(raw) as Partial<DictionaryLookupRequest>;
  const term = typeof obj.term === 'string' ? obj.term.trim() : '';
  if (!term) {
    throw new AppHttpError(400, 'EMPTY_TERM', 'Enter a word or phrase to look up.');
  }
  if (term.length > 160) {
    throw new AppHttpError(400, 'TERM_TOO_LONG', 'Dictionary lookup query cannot exceed 160 characters.');
  }
  return {
    term,
    sourceLanguage: normalizeTranslationSourceLanguage(obj.sourceLanguage),
    targetLanguage: normalizeTranslationTargetLanguage(obj.targetLanguage),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}
