import crypto from 'node:crypto';
import type { RequestedProviderId } from '../types/api.types.ts';
import type {
  AnalyzeFileRequest,
  AnalyzeImageFileRequest,
  CompareFilesRequest,
  FileAnalysisTask,
  FileCategory,
  FileChatRequest,
  RegisterFileRequest,
  SupportedFileFormat
} from '../types/fileAnalysis.types.ts';
import { AppHttpError } from './validation.ts';

export const MAX_FILE_ANALYSIS_UPLOAD_BYTES = 12 * 1024 * 1024;
export const MAX_FILE_ANALYSIS_EXTRACTED_CHARS = 60_000;
export const FILE_ANALYSIS_STORAGE_QUOTA_BYTES = 50 * 1024 * 1024;
export const FILE_ANALYSIS_RETENTION_DAYS = 7;

export const ALLOWED_FILE_EXTENSIONS = new Set<SupportedFileFormat>([
  'pdf',
  'docx',
  'txt',
  'md',
  'xlsx',
  'csv',
  'pptx',
  'jpg',
  'jpeg',
  'png',
  'webp'
]);

const EXECUTABLE_BLOCKED_EXTENSIONS = new Set<string>([
  'exe', 'bat', 'cmd', 'sh', 'bash', 'zsh', 'ps1', 'vbs', 'vbe', 'jse', 'js', 'mjs', 'cjs',
  'apk', 'aab', 'jar', 'war', 'so', 'dll', 'dylib', 'msi', 'com', 'scr', 'php', 'phtml',
  'py', 'rb', 'pl', 'cgi', 'asp', 'aspx', 'jsp', 'html', 'htm', 'xhtml', 'svg', 'hta'
]);

const ALLOWED_MIME_BY_EXTENSION: Record<SupportedFileFormat, ReadonlySet<string>> = {
  pdf: new Set(['application/pdf']),
  docx: new Set([
    'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'application/zip'
  ]),
  txt: new Set(['text/plain']),
  md: new Set(['text/markdown', 'text/x-markdown', 'text/plain']),
  xlsx: new Set([
    'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    'application/zip'
  ]),
  csv: new Set(['text/csv', 'application/csv', 'text/plain']),
  pptx: new Set([
    'application/vnd.openxmlformats-officedocument.presentationml.presentation',
    'application/zip'
  ]),
  jpg: new Set(['image/jpeg', 'image/jpg']),
  jpeg: new Set(['image/jpeg', 'image/jpg']),
  png: new Set(['image/png']),
  webp: new Set(['image/webp'])
};

const BLOCKED_MIME_PREFIXES_OR_VALUES = [
  'application/x-msdownload',
  'application/x-dosexec',
  'application/x-executable',
  'application/x-sharedlib',
  'application/x-sh',
  'application/x-csh',
  'application/javascript',
  'text/javascript',
  'application/x-httpd-php',
  'text/html',
  'application/xhtml+xml',
  'image/svg+xml'
];

const CATEGORY_SET = new Set<FileCategory>(['document', 'spreadsheet', 'presentation', 'image']);
const PROVIDER_SET = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const TASK_SET = new Set<FileAnalysisTask>([
  'summary',
  'explain',
  'important_info',
  'key_topics',
  'bullets',
  'qa_set',
  'entities',
  'compare_sections',
  'spreadsheet_explain',
  'spreadsheet_anomalies',
  'presentation_summary',
  'slide_breakdown',
  'image_ocr',
  'image_summary',
  'image_diagram',
  'custom'
]);

function asObj(raw: unknown): Record<string, unknown> {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  return raw as Record<string, unknown>;
}

export function sanitizeUploadFileName(rawName: unknown): string {
  const cleaned = typeof rawName === 'string'
    ? rawName.replace(/\0/g, '').replace(/[/\\]/g, '_').replace(/\.\.+/g, '.').trim()
    : '';
  if (!cleaned || cleaned.length > 220) {
    throw new AppHttpError(400, 'INVALID_FILE_NAME', 'A valid filename (1-220 chars) is required.');
  }
  return cleaned;
}

export function buildSafeServerFileName(extension: SupportedFileFormat): string {
  return `srv_${crypto.randomBytes(12).toString('hex')}.${extension}`;
}

export function resolveFileCategory(ext: SupportedFileFormat): FileCategory {
  switch (ext) {
    case 'xlsx':
    case 'csv':
      return 'spreadsheet';
    case 'pptx':
      return 'presentation';
    case 'jpg':
    case 'jpeg':
    case 'png':
    case 'webp':
      return 'image';
    default:
      return 'document';
  }
}

export function assertNoDangerousMultiExtension(fileName: string): SupportedFileFormat {
  const parts = fileName.toLowerCase().split('.').filter(Boolean);
  if (parts.length < 2) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_FILE_TYPE',
      'File must include a supported extension (PDF, DOCX, TXT, MD, XLSX, CSV, PPTX, JPG, JPEG, PNG, WEBP).'
    );
  }
  // Reject executable or script extensions anywhere in multi-dot filenames (e.g., report.pdf.exe or shell.php.png)
  for (let i = 1; i < parts.length; i++) {
    const seg = parts[i]!;
    if (EXECUTABLE_BLOCKED_EXTENSIONS.has(seg)) {
      throw new AppHttpError(
        400,
        'DANGEROUS_FILE_TYPE',
        'Executable, HTML/SVG, or script extensions (including dual extensions) are blocked and never executed.'
      );
    }
  }
  const extRaw = parts[parts.length - 1]!;
  if (!ALLOWED_FILE_EXTENSIONS.has(extRaw as SupportedFileFormat)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_FILE_TYPE',
      `Unsupported file format (.${extRaw}). Supported: PDF, DOCX, TXT, MD, XLSX, CSV, PPTX, JPG, JPEG, PNG, WEBP.`
    );
  }
  return extRaw as SupportedFileFormat;
}

export function validateMagicHeaderHex(ext: SupportedFileFormat, headerHex: string): void {
  const hex = headerHex.trim().toUpperCase().replace(/[^0-9A-F]/g, '');
  if (!hex) return;
  if (
    hex.startsWith('4D5A') || // Windows PE / MZ executable
    hex.startsWith('7F454C46') || // Linux ELF binary
    hex.startsWith('CAFEBABE') ||
    hex.startsWith('FEEDFACE') ||
    hex.startsWith('FEEDFACF') || // Mach-O binary
    hex.startsWith('2321') // Shebang '#!' script
  ) {
    throw new AppHttpError(
      400,
      'DANGEROUS_BINARY_SIGNATURE',
      'Binary executable or script header signature detected and rejected.'
    );
  }
  if (ext === 'pdf' && !hex.startsWith('25504446')) {
    throw new AppHttpError(400, 'FILE_SIGNATURE_MISMATCH', 'File extension is .pdf but binary header does not match PDF signature.');
  }
  if ((ext === 'docx' || ext === 'xlsx' || ext === 'pptx') && !hex.startsWith('504B0304')) {
    throw new AppHttpError(400, 'FILE_SIGNATURE_MISMATCH', `File extension is .${ext} but archive signature is not a valid OpenXML ZIP container.`);
  }
  if (ext === 'png' && !hex.startsWith('89504E47')) {
    throw new AppHttpError(400, 'FILE_SIGNATURE_MISMATCH', 'File extension is .png but binary header does not match PNG signature.');
  }
  if ((ext === 'jpg' || ext === 'jpeg') && !hex.startsWith('FFD8FF')) {
    throw new AppHttpError(400, 'FILE_SIGNATURE_MISMATCH', `File extension is .${ext} but binary header does not match JPEG signature.`);
  }
  if (ext === 'webp' && !hex.startsWith('52494646')) {
    throw new AppHttpError(400, 'FILE_SIGNATURE_MISMATCH', 'File extension is .webp but binary header does not match WEBP RIFF signature.');
  }
}

export function validateUploadMimeForExtension(
  ext: SupportedFileFormat,
  rawMime: unknown,
  hasValidatedBinaryHeader: boolean
): string {
  const normalized = typeof rawMime === 'string' && rawMime.trim()
    ? rawMime.split(';')[0]!.trim().toLowerCase().slice(0, 120)
    : '';
  if (!normalized) {
    throw new AppHttpError(400, 'MIME_REQUIRED', 'A valid MIME type is required for file uploads.');
  }
  if (BLOCKED_MIME_PREFIXES_OR_VALUES.some((blocked) => normalized === blocked || normalized.startsWith(blocked))) {
    throw new AppHttpError(400, 'DANGEROUS_MIME_TYPE', `Blocked executable/script MIME type: ${normalized}.`);
  }
  const allowedMimes = ALLOWED_MIME_BY_EXTENSION[ext];
  if (allowedMimes.has(normalized)) {
    return normalized;
  }
  if (normalized === 'application/octet-stream' && hasValidatedBinaryHeader) {
    return normalized;
  }
  throw new AppHttpError(
    400,
    'MIME_EXTENSION_MISMATCH',
    `MIME type "${normalized}" does not match allowed file format .${ext}.`
  );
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

function normalizeLang(raw: unknown): string {
  if (typeof raw !== 'string' || !raw.trim()) return 'en';
  return raw.trim().slice(0, 24);
}

export interface ValidatedRegisterFileInput {
  fileName: string;
  serverFileName: string;
  displayLabel: string;
  extension: SupportedFileFormat;
  category: FileCategory;
  mimeType: string;
  sizeBytes: number;
  extractedText: string;
  extractionStatus: 'extracted' | 'partial' | 'unreadable';
  extractionNote: string;
  pageCount?: number;
  slideCount?: number;
  sheetNames: string[];
  rowCount?: number;
  columnCount?: number;
}

export function validateRegisterFileRequest(raw: unknown): ValidatedRegisterFileInput {
  const obj = asObj(raw) as Partial<RegisterFileRequest>;
  const fileName = sanitizeUploadFileName(obj.fileName);
  const extension = assertNoDangerousMultiExtension(fileName);
  const sizeBytes = typeof obj.sizeBytes === 'number' && Number.isFinite(obj.sizeBytes) ? obj.sizeBytes : -1;
  if (sizeBytes <= 0 || sizeBytes > MAX_FILE_ANALYSIS_UPLOAD_BYTES) {
    throw new AppHttpError(
      400,
      'INVALID_FILE_SIZE',
      `File size must be between 1 byte and ${MAX_FILE_ANALYSIS_UPLOAD_BYTES / (1024 * 1024)} MB.`
    );
  }

  const headerHex = typeof obj.headerHex === 'string' ? obj.headerHex.trim() : '';
  if (headerHex) {
    validateMagicHeaderHex(extension, headerHex);
  }

  const mimeType = validateUploadMimeForExtension(extension, obj.mimeType, Boolean(headerHex));

  const extractedText = typeof obj.extractedText === 'string'
    ? obj.extractedText.replace(/\0/g, '').slice(0, MAX_FILE_ANALYSIS_EXTRACTED_CHARS)
    : '';
  if (/^\s*#!\s*\/|^\s*<\?php\b|<script\b[^>]*>[\s\S]*<\/script>/i.test(extractedText)) {
    throw new AppHttpError(
      400,
      'DANGEROUS_FILE_CONTENT',
      'Active script or shell payload markers are not allowed inside uploaded files.'
    );
  }
  const status =
    obj.extractionStatus === 'extracted' || obj.extractionStatus === 'partial' || obj.extractionStatus === 'unreadable'
      ? obj.extractionStatus
      : extractedText.trim().length > 0
        ? 'extracted'
        : 'unreadable';

  const displayLabel = typeof obj.displayLabel === 'string' && obj.displayLabel.trim()
    ? sanitizeUploadFileName(obj.displayLabel).slice(0, 140)
    : fileName;

  const sheetNames = Array.isArray(obj.sheetNames)
    ? obj.sheetNames.filter((s): s is string => typeof s === 'string' && s.trim().length > 0).slice(0, 25)
    : [];

  return {
    fileName,
    serverFileName: buildSafeServerFileName(extension),
    displayLabel,
    extension,
    category: resolveFileCategory(extension),
    mimeType,
    sizeBytes,
    extractedText,
    extractionStatus: status,
    extractionNote: typeof obj.extractionNote === 'string' ? obj.extractionNote.trim().slice(0, 400) : '',
    pageCount: typeof obj.pageCount === 'number' && obj.pageCount > 0 ? Math.min(2000, Math.floor(obj.pageCount)) : undefined,
    slideCount: typeof obj.slideCount === 'number' && obj.slideCount > 0 ? Math.min(1000, Math.floor(obj.slideCount)) : undefined,
    sheetNames,
    rowCount: typeof obj.rowCount === 'number' && obj.rowCount >= 0 ? Math.floor(obj.rowCount) : undefined,
    columnCount: typeof obj.columnCount === 'number' && obj.columnCount >= 0 ? Math.floor(obj.columnCount) : undefined
  };
}

export interface ValidatedAnalyzeFileInput {
  fileId?: string;
  fileName: string;
  category: FileCategory;
  extractedText: string;
  extractionNote: string;
  task: FileAnalysisTask;
  question: string;
  responseLanguage: string;
  provider: RequestedProviderId;
  model: string;
}

export function validateAnalyzeFileRequest(raw: unknown): ValidatedAnalyzeFileInput {
  const obj = asObj(raw) as Partial<AnalyzeFileRequest>;
  const fileName = sanitizeUploadFileName(obj.fileName);
  const category = CATEGORY_SET.has(obj.category as FileCategory) ? (obj.category as FileCategory) : 'document';
  const extractedText = typeof obj.extractedText === 'string' ? obj.extractedText.trim() : '';
  if (!extractedText) {
    throw new AppHttpError(
      400,
      'UNREADABLE_FILE_CONTENT',
      'No readable text or tabular content was extracted from this file. Run OCR on scanned images/PDFs when available.'
    );
  }
  const task = TASK_SET.has(obj.task as FileAnalysisTask) ? (obj.task as FileAnalysisTask) : 'summary';
  return {
    fileId: typeof obj.fileId === 'string' && obj.fileId.trim() ? obj.fileId.trim().slice(0, 80) : undefined,
    fileName,
    category,
    extractedText: extractedText.slice(0, MAX_FILE_ANALYSIS_EXTRACTED_CHARS),
    extractionNote: typeof obj.extractionNote === 'string' ? obj.extractionNote.trim().slice(0, 300) : '',
    task,
    question: typeof obj.question === 'string' ? obj.question.trim().slice(0, 2000) : '',
    responseLanguage: normalizeLang(obj.responseLanguage),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}

export interface ValidatedFileChatInput {
  fileIds: string[];
  files: Array<{
    fileId?: string;
    fileName: string;
    category: FileCategory;
    extractedText: string;
  }>;
  question: string;
  history: Array<{ role: 'user' | 'assistant'; content: string }>;
  responseLanguage: string;
  provider: RequestedProviderId;
  model: string;
}

export function validateFileChatRequest(raw: unknown): ValidatedFileChatInput {
  const obj = asObj(raw) as Partial<FileChatRequest>;
  const question = typeof obj.question === 'string' ? obj.question.trim() : '';
  if (!question || question.length > 2000) {
    throw new AppHttpError(400, 'INVALID_QUESTION', 'Enter a question between 1 and 2000 characters.');
  }
  const rawFiles = Array.isArray(obj.files) ? obj.files : [];
  if (rawFiles.length === 0 || rawFiles.length > 4) {
    throw new AppHttpError(400, 'INVALID_FILE_COUNT', 'Select 1 to 4 uploaded files for Chat With Files.');
  }
  const files = rawFiles.map((f) => {
    const fn = sanitizeUploadFileName(f?.fileName);
    const txt = typeof f?.extractedText === 'string' ? f.extractedText.trim() : '';
    if (!txt) {
      throw new AppHttpError(
        400,
        'UNREADABLE_FILE_CONTENT',
        `File "${fn}" has no extracted text content available for grounded Q&A.`
      );
    }
    return {
      fileId: typeof f?.fileId === 'string' ? f.fileId.trim().slice(0, 80) : undefined,
      fileName: fn,
      category: CATEGORY_SET.has(f?.category as FileCategory) ? (f.category as FileCategory) : 'document',
      extractedText: txt.slice(0, Math.floor(MAX_FILE_ANALYSIS_EXTRACTED_CHARS / rawFiles.length))
    };
  });

  const history = Array.isArray(obj.history)
    ? obj.history
        .filter(
          (h): h is { role: 'user' | 'assistant'; content: string } =>
            Boolean(h) &&
            (h.role === 'user' || h.role === 'assistant') &&
            typeof h.content === 'string' &&
            h.content.trim().length > 0
        )
        .slice(-10)
        .map((h) => ({ role: h.role, content: h.content.trim().slice(0, 2000) }))
    : [];

  return {
    fileIds: files.map((f) => f.fileId).filter((id): id is string => Boolean(id)),
    files,
    question,
    history,
    responseLanguage: normalizeLang(obj.responseLanguage),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}

export interface ValidatedCompareFilesInput {
  files: Array<{
    fileId?: string;
    fileName: string;
    category: FileCategory;
    extractedText: string;
  }>;
  focus: string;
  responseLanguage: string;
  provider: RequestedProviderId;
  model: string;
}

export function validateCompareFilesRequest(raw: unknown): ValidatedCompareFilesInput {
  const obj = asObj(raw) as Partial<CompareFilesRequest>;
  const rawFiles = Array.isArray(obj.files) ? obj.files : [];
  if (rawFiles.length < 2 || rawFiles.length > 4) {
    throw new AppHttpError(400, 'INVALID_COMPARE_COUNT', 'Select 2 to 4 files to compare.');
  }
  const files = rawFiles.map((f) => ({
    fileId: typeof f?.fileId === 'string' ? f.fileId.trim().slice(0, 80) : undefined,
    fileName: sanitizeUploadFileName(f?.fileName),
    category: CATEGORY_SET.has(f?.category as FileCategory) ? (f.category as FileCategory) : 'document',
    extractedText: typeof f?.extractedText === 'string' ? f.extractedText.trim().slice(0, 20_000) : ''
  }));
  return {
    files,
    focus: typeof obj.focus === 'string' ? obj.focus.trim().slice(0, 500) : '',
    responseLanguage: normalizeLang(obj.responseLanguage),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}

export interface ValidatedAnalyzeImageFileInput {
  fileName: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  imageBase64: string;
  task: 'image_ocr' | 'image_summary' | 'image_diagram' | 'custom';
  question: string;
  responseLanguage: string;
  provider: RequestedProviderId;
  model: string;
}

export function validateAnalyzeImageFileRequest(
  raw: unknown,
  maxImageUploadBytes: number
): ValidatedAnalyzeImageFileInput {
  const obj = asObj(raw) as Partial<AnalyzeImageFileRequest>;
  const fileName = sanitizeUploadFileName(obj.fileName || 'image.png');
  const rawBase64 = typeof obj.imageBase64 === 'string' ? obj.imageBase64.trim() : '';
  if (!rawBase64) {
    throw new AppHttpError(400, 'EMPTY_IMAGE', 'Upload an image (PNG, JPG, JPEG, WEBP) to analyze.');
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
      `Image must be between 1 byte and ${Math.round(maxImageUploadBytes / (1024 * 1024))} MB.`
    );
  }
  const rawMime = typeof obj.mimeType === 'string' ? obj.mimeType.trim().toLowerCase() : 'image/jpeg';
  const normalizedMime = rawMime === 'image/jpg' ? 'image/jpeg' : rawMime;
  if (normalizedMime !== 'image/png' && normalizedMime !== 'image/jpeg' && normalizedMime !== 'image/webp') {
    throw new AppHttpError(400, 'UNSUPPORTED_IMAGE_MIME', 'Only PNG, JPG, JPEG, and WEBP images are supported.');
  }
  const task =
    obj.task === 'image_ocr' || obj.task === 'image_summary' || obj.task === 'image_diagram' || obj.task === 'custom'
      ? obj.task
      : 'image_summary';
  return {
    fileName,
    mimeType: normalizedMime,
    imageBase64: cleanBase64,
    task,
    question: typeof obj.question === 'string' ? obj.question.trim().slice(0, 1200) : '',
    responseLanguage: normalizeLang(obj.responseLanguage),
    provider: normalizeProvider(obj.provider),
    model: normalizeModel(obj.model)
  };
}
