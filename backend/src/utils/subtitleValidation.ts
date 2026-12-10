import type { SubtitleLanguageCode } from '../types/subtitle.types.ts';
import { AppHttpError } from './validation.ts';

export const STUDIO_SUBTITLE_LANGUAGES: Array<{
  code: Exclude<SubtitleLanguageCode, 'auto'>;
  displayName: string;
  nativeName: string;
  isRtl: boolean;
}> = [
  { code: 'bn', displayName: 'Bengali', nativeName: 'বাংলা', isRtl: false },
  { code: 'en', displayName: 'English', nativeName: 'English', isRtl: false },
  { code: 'hi', displayName: 'Hindi', nativeName: 'हिन्दी', isRtl: false },
  { code: 'ar', displayName: 'Arabic', nativeName: 'العربية', isRtl: true },
  { code: 'ur', displayName: 'Urdu', nativeName: 'اردو', isRtl: true },
  { code: 'fa', displayName: 'Persian', nativeName: 'فارسی', isRtl: true },
  { code: 'es', displayName: 'Spanish', nativeName: 'Español', isRtl: false },
  { code: 'fr', displayName: 'French', nativeName: 'Français', isRtl: false },
  { code: 'de', displayName: 'German', nativeName: 'Deutsch', isRtl: false }
];

const ALLOWED_LANGUAGES = new Set<string>([
  'auto',
  ...STUDIO_SUBTITLE_LANGUAGES.map((l) => l.code)
]);

const ALLOWED_MIME_TYPES = new Set<string>([
  'audio/mpeg',
  'audio/mp3',
  'audio/wav',
  'audio/x-wav',
  'audio/wave',
  'audio/mp4',
  'audio/m4a',
  'audio/x-m4a',
  'audio/aac',
  'audio/ogg',
  'audio/flac',
  'audio/webm',
  'video/mp4',
  'video/webm'
]);

const ALLOWED_EXTENSIONS = new Set<string>([
  '.mp3',
  '.wav',
  '.m4a',
  '.aac',
  '.ogg',
  '.oga',
  '.flac',
  '.webm',
  '.mp4'
]);

export interface ParsedMultipartFile {
  fieldName: string;
  fileName: string;
  mimeType: string;
  buffer: Buffer;
}

export interface ParsedMultipartPayload {
  fields: Record<string, string>;
  file: ParsedMultipartFile | null;
}

export interface ValidatedTranscribeRequest {
  fileName: string;
  mimeType: string;
  audioBuffer: Buffer;
  language: SubtitleLanguageCode;
  projectId?: string;
  provider?: string;
  requestWordTimestamps: boolean;
}

export function assertValidSubtitleJobId(raw: unknown): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_JOB_ID', 'Invalid subtitle job ID.');
  }
  const trimmed = raw.trim();
  if (!/^[a-zA-Z0-9_-]{4,128}$/.test(trimmed)) {
    throw new AppHttpError(400, 'INVALID_JOB_ID', 'Invalid subtitle job ID format.');
  }
  return trimmed;
}

export function sanitizeUploadFileName(raw: string | undefined): string {
  const cleaned = (raw ?? 'audio.m4a')
    .replace(/[/\\]/g, '_')
    .replace(/[^a-zA-Z0-9._-]/g, '_')
    .slice(0, 120);
  return cleaned.length > 0 ? cleaned : 'audio.m4a';
}

function getFileExtension(fileName: string): string {
  const idx = fileName.lastIndexOf('.');
  return idx >= 0 ? fileName.slice(idx).toLowerCase() : '';
}

function hasValidMediaSignature(buf: Buffer): boolean {
  if (buf.length < 12) return false;
  // RIFF....WAVE
  if (
    buf[0] === 0x52 &&
    buf[1] === 0x49 &&
    buf[2] === 0x46 &&
    buf[3] === 0x46 &&
    buf[8] === 0x57 &&
    buf[9] === 0x41 &&
    buf[10] === 0x56 &&
    buf[11] === 0x45
  ) {
    return true;
  }
  // ID3 MP3 tag or MP3/AAC ADTS sync bits
  if (buf[0] === 0x49 && buf[1] === 0x44 && buf[2] === 0x33) return true;
  if (buf[0] === 0xff && ((buf[1] ?? 0) & 0xe0) === 0xe0) return true;
  // ISO BMFF / MP4 / M4A ftyp box at offset 4
  if (buf[4] === 0x66 && buf[5] === 0x74 && buf[6] === 0x79 && buf[7] === 0x70) return true;
  // OggS
  if (buf[0] === 0x4f && buf[1] === 0x67 && buf[2] === 0x67 && buf[3] === 0x53) return true;
  // fLaC
  if (buf[0] === 0x66 && buf[1] === 0x4c && buf[2] === 0x61 && buf[3] === 0x43) return true;
  // EBML (WebM / Matroska)
  if (buf[0] === 0x1a && buf[1] === 0x45 && buf[2] === 0xdf && buf[3] === 0xa3) return true;
  return false;
}

export function parseMultipartFormData(rawBody: Buffer, contentTypeHeader: string): ParsedMultipartPayload {
  const boundaryMatch = /boundary=(?:"([^"]+)"|([^;\s]+))/i.exec(contentTypeHeader);
  if (!boundaryMatch) {
    throw new AppHttpError(400, 'INVALID_MULTIPART', 'Missing multipart boundary.');
  }
  const boundaryToken = boundaryMatch[1] ?? boundaryMatch[2];
  if (!boundaryToken) {
    throw new AppHttpError(400, 'INVALID_MULTIPART', 'Invalid multipart boundary.');
  }

  const boundaryMarker = Buffer.from(`--${boundaryToken}`, 'latin1');
  const crlf = Buffer.from('\r\n', 'latin1');
  const headerBreak = Buffer.from('\r\n\r\n', 'latin1');

  const fields: Record<string, string> = {};
  let parsedFile: ParsedMultipartFile | null = null;

  let cursor = rawBody.indexOf(boundaryMarker);
  if (cursor < 0) {
    throw new AppHttpError(400, 'INVALID_MULTIPART', 'Malformed multipart body.');
  }

  while (cursor >= 0) {
    const afterBoundary = cursor + boundaryMarker.length;
    if (
      afterBoundary + 2 <= rawBody.length &&
      rawBody[afterBoundary] === 0x2d &&
      rawBody[afterBoundary + 1] === 0x2d
    ) {
      break;
    }
    let partStart = afterBoundary;
    if (rawBody.subarray(partStart, partStart + 2).equals(crlf)) {
      partStart += 2;
    }
    const headerEnd = rawBody.indexOf(headerBreak, partStart);
    if (headerEnd < 0) break;

    const rawHeaders = rawBody.subarray(partStart, headerEnd).toString('utf8');
    const contentStart = headerEnd + headerBreak.length;
    const nextBoundary = rawBody.indexOf(boundaryMarker, contentStart);
    if (nextBoundary < 0) break;

    let contentEnd = nextBoundary;
    if (contentEnd >= 2 && rawBody.subarray(contentEnd - 2, contentEnd).equals(crlf)) {
      contentEnd -= 2;
    }
    const partData = rawBody.subarray(contentStart, Math.max(contentStart, contentEnd));

    const dispositionLine = rawHeaders
      .split('\r\n')
      .find((line) => line.toLowerCase().startsWith('content-disposition:'));
    const nameMatch = dispositionLine ? /name="([^"]+)"/i.exec(dispositionLine) : null;
    const fileNameMatch = dispositionLine ? /filename="([^"]*)"/i.exec(dispositionLine) : null;
    const typeLine = rawHeaders
      .split('\r\n')
      .find((line) => line.toLowerCase().startsWith('content-type:'));
    const partMime = typeLine
      ? typeLine.slice(typeLine.indexOf(':') + 1).trim().toLowerCase()
      : 'application/octet-stream';

    const fieldName = nameMatch?.[1] ?? '';
    if (fieldName) {
      if (fileNameMatch) {
        if (!parsedFile) {
          parsedFile = {
            fieldName,
            fileName: sanitizeUploadFileName(fileNameMatch[1]),
            mimeType: partMime,
            buffer: Buffer.from(partData)
          };
        }
      } else {
        fields[fieldName] = partData.toString('utf8').trim();
      }
    }
    cursor = nextBoundary;
  }

  return { fields, file: parsedFile };
}

export function validateTranscribePayload(
  parsed: ParsedMultipartPayload,
  maxUploadBytes: number
): ValidatedTranscribeRequest {
  const file = parsed.file;
  if (!file || file.buffer.length === 0) {
    throw new AppHttpError(400, 'MEDIA_FILE_REQUIRED', 'Please attach an audio or video file to transcribe.');
  }
  if (file.buffer.length > maxUploadBytes) {
    throw new AppHttpError(
      413,
      'MEDIA_TOO_LARGE',
      `Uploaded media exceeds the ${(maxUploadBytes / (1024 * 1024)).toFixed(1)} MB transcription limit.`
    );
  }

  const ext = getFileExtension(file.fileName);
  const mimeBase = file.mimeType.split(';')[0]?.trim().toLowerCase() || 'application/octet-stream';
  const mimeAllowed = ALLOWED_MIME_TYPES.has(mimeBase) || mimeBase === 'application/octet-stream';
  const extAllowed = ALLOWED_EXTENSIONS.has(ext);
  if (!mimeAllowed && !extAllowed) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_MEDIA_FORMAT',
      'Unsupported file format. Supported audio/video formats: MP3, WAV, M4A, AAC, OGG, FLAC, WEBM, MP4.'
    );
  }
  if (!hasValidMediaSignature(file.buffer)) {
    throw new AppHttpError(
      400,
      'INVALID_MEDIA_FILE',
      'File signature does not match a valid audio or video container.'
    );
  }

  const rawLang = (parsed.fields.language ?? 'auto').trim().toLowerCase();
  const language = (ALLOWED_LANGUAGES.has(rawLang) ? rawLang : '') as SubtitleLanguageCode;
  if (!language) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_LANGUAGE',
      `Language "${rawLang}" is not supported for Subtitle Studio transcription.`
    );
  }

  const projectId = parsed.fields.projectId?.trim().slice(0, 128) || undefined;
  const provider = parsed.fields.provider?.trim().toLowerCase().slice(0, 64) || undefined;
  const requestWordTimestamps = (parsed.fields.wordTimestamps ?? 'true').toLowerCase() !== 'false';

  return {
    fileName: file.fileName,
    mimeType: mimeBase === 'application/octet-stream' ? inferMimeFromExt(ext) : mimeBase,
    audioBuffer: file.buffer,
    language,
    projectId,
    provider,
    requestWordTimestamps
  };
}

function inferMimeFromExt(ext: string): string {
  switch (ext) {
    case '.wav':
      return 'audio/wav';
    case '.mp3':
      return 'audio/mpeg';
    case '.m4a':
    case '.mp4':
      return 'audio/mp4';
    case '.aac':
      return 'audio/aac';
    case '.ogg':
    case '.oga':
      return 'audio/ogg';
    case '.flac':
      return 'audio/flac';
    case '.webm':
      return 'audio/webm';
    default:
      return 'audio/mp4';
  }
}
