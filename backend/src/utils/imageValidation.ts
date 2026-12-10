import type {
  ImageAnalysisFollowUpTurn,
  ImageAspectRatioId,
  ImageQualityId,
  ImageStyleId,
  ImageVariationTypeId,
  RequestedProviderId
} from '../types/api.types.ts';
import { AppHttpError } from './validation.ts';

export const ALLOWED_IMAGE_MIME_TYPES = new Set<string>([
  'image/png',
  'image/jpeg',
  'image/jpg',
  'image/webp'
]);

export const SUPPORTED_IMAGE_STYLES: readonly ImageStyleId[] = [
  'realistic',
  'artistic',
  'illustration',
  'cartoon',
  'anime',
  'cinematic',
  '3d',
  'minimalist',
  'watercolor',
  'digital_art',
  'photography',
  'oil_painting',
  'poster',
  'logo_concept',
  'product_photography',
  'nature',
  'documentary'
];

export const SUPPORTED_ASPECT_RATIOS: readonly ImageAspectRatioId[] = [
  'square',
  'portrait',
  'landscape',
  '1:1',
  '16:9',
  '9:16',
  '4:5',
  '3:2',
  'original'
];

export const SUPPORTED_QUALITIES: readonly ImageQualityId[] = ['standard', 'high'];

export const SUPPORTED_VARIATION_TYPES: readonly ImageVariationTypeId[] = [
  'creative',
  'style',
  'composition',
  'lighting',
  'background'
];

export const SUPPORTED_IMAGE_SIZES = [
  'auto',
  '512x512',
  '1024x1024',
  '1024x1344',
  '1024x1536',
  '1536x1024',
  '1344x768',
  '768x1344',
  '1280x896',
  '1024x1792',
  '1792x1024'
] as const;

export const MAX_IMAGE_INPUT_DIMENSION = 4096;
export const MAX_UPSCALE_OUTPUT_DIMENSION = 8192;

const STYLE_SET = new Set<string>(SUPPORTED_IMAGE_STYLES);
const ASPECT_RATIO_SET = new Set<string>(SUPPORTED_ASPECT_RATIOS);
const QUALITY_SET = new Set<string>(SUPPORTED_QUALITIES);
const VARIATION_TYPE_SET = new Set<string>(SUPPORTED_VARIATION_TYPES);
const SIZE_SET = new Set<string>(SUPPORTED_IMAGE_SIZES);
const PROVIDER_SET = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);

export interface ValidatedGeneratedImageRequest {
  prompt: string;
  negativePrompt?: string;
  provider: RequestedProviderId;
  model?: string;
  style: ImageStyleId;
  aspectRatio: ImageAspectRatioId;
  size?: string;
  quality: ImageQualityId;
  count: number;
  projectId?: string;
}

export interface DecodedImagePayload {
  buffer: Buffer;
  base64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  sizeBytes: number;
  width?: number;
  height?: number;
}

export interface ValidatedAnalyzeImageRequest {
  prompt: string;
  provider: RequestedProviderId;
  model?: string;
  image: DecodedImagePayload;
  taskType?: string;
  followUpContext: ImageAnalysisFollowUpTurn[];
}

export interface ValidatedEditImageRequest {
  prompt: string;
  provider: RequestedProviderId;
  model?: string;
  image: DecodedImagePayload;
  mode: 'edit' | 'image_to_image';
  editMode?: string;
  aspectRatio: ImageAspectRatioId;
  style?: ImageStyleId;
  strength?: number;
  projectId?: string;
  parentImageId?: string;
}

export interface ValidatedVariationsRequest {
  provider: RequestedProviderId;
  model?: string;
  image: DecodedImagePayload;
  variationType: ImageVariationTypeId;
  prompt?: string;
  style?: ImageStyleId;
  count: number;
  projectId?: string;
  parentImageId?: string;
}

export interface ValidatedBackgroundRemoveRequest {
  provider: RequestedProviderId;
  model?: string;
  image: DecodedImagePayload;
  outputFormat: 'png' | 'webp';
  projectId?: string;
  parentImageId?: string;
}

export interface ValidatedUpscaleRequest {
  provider: RequestedProviderId;
  model?: string;
  image: DecodedImagePayload;
  scaleFactor: 2 | 4;
  detailEnhancement: number;
  noiseReduction: number;
  sharpening: number;
  projectId?: string;
  parentImageId?: string;
}

function normalizeProvider(raw: unknown): RequestedProviderId {
  if (raw === undefined || raw === null || raw === '') return 'auto';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', 'Provider identifier must be a string.');
  }
  const normalized = raw.trim().toLowerCase();
  if (!PROVIDER_SET.has(normalized)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported provider: "${raw}".`);
  }
  return normalized as RequestedProviderId;
}

function normalizeOptionalModel(raw: unknown): string | undefined {
  if (raw === undefined || raw === null) return undefined;
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_MODEL', 'Model identifier must be a string.');
  }
  const trimmed = raw.trim();
  if (!trimmed || trimmed.toLowerCase() === 'auto') return undefined;
  if (trimmed.length > 100) {
    throw new AppHttpError(400, 'INVALID_MODEL', 'Model identifier is too long.');
  }
  return trimmed;
}

function normalizeOptionalId(raw: unknown, fieldName: string): string | undefined {
  if (raw === undefined || raw === null || raw === '') return undefined;
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${fieldName}" must be a string.`);
  }
  const trimmed = raw.trim();
  if (trimmed.length > 128 || !/^[a-zA-Z0-9_.:-]+$/.test(trimmed)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${fieldName}" contains invalid characters.`);
  }
  return trimmed;
}

function normalizeStyle(raw: unknown): ImageStyleId {
  if (raw === undefined || raw === null || raw === '') return 'realistic';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_STYLE', 'Image style must be a string.');
  }
  const normalized = raw.trim().toLowerCase().replace(/[\s-]+/g, '_');
  const mapped = normalized === '3d_render' ? '3d' : normalized;
  if (!STYLE_SET.has(mapped)) {
    throw new AppHttpError(400, 'INVALID_STYLE', `Unsupported image style: "${raw}".`);
  }
  return mapped as ImageStyleId;
}

function normalizeAspectRatio(raw: unknown): ImageAspectRatioId {
  if (raw === undefined || raw === null || raw === '') return 'square';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_ASPECT_RATIO', 'Aspect ratio must be a string.');
  }
  const normalized = raw.trim().toLowerCase();
  if (normalized === '3:4') return 'portrait';
  if (normalized === '4:3') return 'landscape';
  if (!ASPECT_RATIO_SET.has(normalized)) {
    throw new AppHttpError(400, 'INVALID_ASPECT_RATIO', `Unsupported aspect ratio: "${raw}".`);
  }
  return normalized as ImageAspectRatioId;
}

function normalizeQuality(raw: unknown): ImageQualityId {
  if (raw === undefined || raw === null || raw === '') return 'standard';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_QUALITY', 'Image quality must be a string.');
  }
  const normalized = raw.trim().toLowerCase();
  if (normalized === 'hd') return 'high';
  if (!QUALITY_SET.has(normalized)) {
    throw new AppHttpError(400, 'INVALID_QUALITY', `Unsupported image quality: "${raw}".`);
  }
  return normalized as ImageQualityId;
}

function normalizeSize(raw: unknown): string | undefined {
  if (raw === undefined || raw === null || raw === '') return undefined;
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_SIZE', 'Image size must be a string.');
  }
  const trimmed = raw.trim().toLowerCase();
  if (trimmed === 'auto') return undefined;
  if (!SIZE_SET.has(trimmed)) {
    throw new AppHttpError(400, 'INVALID_SIZE', `Unsupported image output size: "${raw}".`);
  }
  return trimmed;
}

function normalizeCount(raw: unknown, max = 4): number {
  if (raw === undefined || raw === null) return 1;
  if (typeof raw !== 'number' || !Number.isInteger(raw) || raw < 1 || raw > max) {
    throw new AppHttpError(400, 'INVALID_COUNT', `Image count must be an integer between 1 and ${max}.`);
  }
  return raw;
}

function normalizePercentInt(raw: unknown, fieldName: string, fallback: number): number {
  if (raw === undefined || raw === null) return fallback;
  if (typeof raw !== 'number' || !Number.isFinite(raw) || raw < 0 || raw > 100) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${fieldName}" must be between 0 and 100.`);
  }
  return Math.round(raw);
}

function detectMimeFromMagicBytes(buf: Buffer): 'image/png' | 'image/jpeg' | 'image/webp' | null {
  if (buf.length < 12) return null;
  if (
    buf[0] === 0x89 &&
    buf[1] === 0x50 &&
    buf[2] === 0x4e &&
    buf[3] === 0x47 &&
    buf[4] === 0x0d &&
    buf[5] === 0x0a &&
    buf[6] === 0x1a &&
    buf[7] === 0x0a
  ) {
    return 'image/png';
  }
  if (buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff) {
    return 'image/jpeg';
  }
  if (
    buf.subarray(0, 4).toString('ascii') === 'RIFF' &&
    buf.subarray(8, 12).toString('ascii') === 'WEBP'
  ) {
    return 'image/webp';
  }
  return null;
}

export function extractImageDimensions(
  buf: Buffer,
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp'
): { width: number; height: number } | null {
  try {
    if (mimeType === 'image/png' && buf.length >= 24) {
      const width = buf.readUInt32BE(16);
      const height = buf.readUInt32BE(20);
      if (width > 0 && height > 0) return { width, height };
      return null;
    }
    if (mimeType === 'image/jpeg' && buf.length >= 4) {
      let offset = 2;
      while (offset + 4 <= buf.length) {
        if (buf[offset] !== 0xff) {
          offset++;
          continue;
        }
        const marker = buf[offset + 1]!;
        if (marker === 0xd8 || marker === 0xd9 || marker === 0x00) {
          offset += 2;
          continue;
        }
        if (offset + 4 > buf.length) break;
        const segmentLength = buf.readUInt16BE(offset + 2);
        if (segmentLength < 2) break;
        const isSof =
          (marker >= 0xc0 && marker <= 0xc3) ||
          (marker >= 0xc5 && marker <= 0xc7) ||
          (marker >= 0xc9 && marker <= 0xcb) ||
          (marker >= 0xcd && marker <= 0xcf);
        if (isSof && offset + 9 <= buf.length) {
          const height = buf.readUInt16BE(offset + 5);
          const width = buf.readUInt16BE(offset + 7);
          if (width > 0 && height > 0) return { width, height };
        }
        offset += 2 + segmentLength;
      }
      return null;
    }
    if (mimeType === 'image/webp' && buf.length >= 30) {
      const chunkHeader = buf.subarray(12, 16).toString('ascii');
      if (chunkHeader === 'VP8X' && buf.length >= 30) {
        const width = 1 + (buf[24]! | (buf[25]! << 8) | (buf[26]! << 16));
        const height = 1 + (buf[27]! | (buf[28]! << 8) | (buf[29]! << 16));
        return { width, height };
      }
      if (chunkHeader === 'VP8 ' && buf.length >= 30) {
        const width = buf.readUInt16LE(26) & 0x3fff;
        const height = buf.readUInt16LE(28) & 0x3fff;
        if (width > 0 && height > 0) return { width, height };
      }
      if (chunkHeader === 'VP8L' && buf.length >= 25) {
        const b1 = buf[21]!;
        const b2 = buf[22]!;
        const b3 = buf[23]!;
        const b4 = buf[24]!;
        const width = 1 + (((b2 & 0x3f) << 8) | b1);
        const height = 1 + (((b4 & 0x0f) << 10) | (b3 << 2) | ((b2 & 0xc0) >> 6));
        return { width, height };
      }
    }
  } catch {
    return null;
  }
  return null;
}

export function validateAndDecodeImageUpload(
  rawBase64: unknown,
  rawMimeType: unknown,
  maxBytes: number
): DecodedImagePayload {
  if (typeof rawBase64 !== 'string' || rawBase64.trim().length === 0) {
    throw new AppHttpError(400, 'IMAGE_REQUIRED', 'An image payload is required.');
  }

  let cleanBase64 = rawBase64.trim();
  let declaredMime = typeof rawMimeType === 'string' ? rawMimeType.trim().toLowerCase() : '';

  const dataUrlMatch = /^data:([^;]+);base64,(.*)$/is.exec(cleanBase64);
  if (dataUrlMatch) {
    declaredMime = (declaredMime || dataUrlMatch[1] || '').trim().toLowerCase();
    cleanBase64 = (dataUrlMatch[2] || '').trim();
  }

  if (declaredMime === 'image/jpg') {
    declaredMime = 'image/jpeg';
  }

  if (declaredMime && !ALLOWED_IMAGE_MIME_TYPES.has(declaredMime)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_IMAGE_TYPE',
      `Unsupported image MIME type "${declaredMime}". Allowed types: PNG, JPEG, WEBP.`
    );
  }

  cleanBase64 = cleanBase64.replace(/\s+/g, '');
  if (!/^[A-Za-z0-9+/]+={0,2}$/.test(cleanBase64) || cleanBase64.length % 4 !== 0) {
    throw new AppHttpError(400, 'INVALID_IMAGE_FILE', 'Image payload is not valid base64 data.');
  }

  const estimatedBytes = Math.floor((cleanBase64.length * 3) / 4);
  if (estimatedBytes > maxBytes) {
    throw new AppHttpError(
      413,
      'IMAGE_TOO_LARGE',
      `Uploaded image exceeds the maximum allowed size of ${Math.round(maxBytes / (1024 * 1024))} MB.`
    );
  }

  const buffer = Buffer.from(cleanBase64, 'base64');
  if (buffer.length === 0 || buffer.length > maxBytes) {
    throw new AppHttpError(
      413,
      'IMAGE_TOO_LARGE',
      `Uploaded image size must be between 1 byte and ${maxBytes} bytes.`
    );
  }

  const actualMime = detectMimeFromMagicBytes(buffer);
  if (!actualMime) {
    throw new AppHttpError(
      400,
      'INVALID_IMAGE_FILE',
      'Uploaded file is not a valid PNG, JPEG, or WebP image.'
    );
  }

  if (declaredMime && declaredMime !== actualMime) {
    throw new AppHttpError(
      400,
      'INVALID_IMAGE_FILE',
      `Declared MIME type (${declaredMime}) does not match actual image format (${actualMime}).`
    );
  }

  const dims = extractImageDimensions(buffer, actualMime);
  if (dims) {
    if (dims.width > MAX_IMAGE_INPUT_DIMENSION || dims.height > MAX_IMAGE_INPUT_DIMENSION) {
      throw new AppHttpError(
        400,
        'INVALID_IMAGE_DIMENSIONS',
        `Image dimensions ${dims.width}x${dims.height} exceed maximum supported ${MAX_IMAGE_INPUT_DIMENSION}px limit.`
      );
    }
  }

  return {
    buffer,
    base64: buffer.toString('base64'),
    mimeType: actualMime,
    sizeBytes: buffer.length,
    width: dims?.width,
    height: dims?.height
  };
}

export function validateGenerateImageRequest(
  rawBody: unknown,
  maxPromptLength = 2000
): ValidatedGeneratedImageRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  if (typeof body.prompt !== 'string' || body.prompt.trim().length === 0) {
    throw new AppHttpError(400, 'EMPTY_PROMPT', 'Image generation prompt cannot be empty.');
  }
  const prompt = body.prompt.trim();
  if (prompt.length > maxPromptLength) {
    throw new AppHttpError(
      400,
      'PROMPT_TOO_LONG',
      `Image prompt cannot exceed ${maxPromptLength} characters.`
    );
  }

  let negativePrompt: string | undefined;
  if (body.negativePrompt !== undefined && body.negativePrompt !== null && body.negativePrompt !== '') {
    if (typeof body.negativePrompt !== 'string') {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "negativePrompt" must be a string.');
    }
    const trimmedNeg = body.negativePrompt.trim();
    if (trimmedNeg.length > 1000) {
      throw new AppHttpError(400, 'PROMPT_TOO_LONG', 'Negative prompt cannot exceed 1000 characters.');
    }
    if (trimmedNeg) negativePrompt = trimmedNeg;
  }

  return {
    prompt,
    negativePrompt,
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    style: normalizeStyle(body.style),
    aspectRatio: normalizeAspectRatio(body.aspectRatio),
    size: normalizeSize(body.size),
    quality: normalizeQuality(body.quality),
    count: normalizeCount(body.count, 4),
    projectId: normalizeOptionalId(body.projectId, 'projectId')
  };
}

export function validateAnalyzeImageRequest(
  rawBody: unknown,
  maxImageBytes: number,
  maxPromptLength = 2000
): ValidatedAnalyzeImageRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const rawPrompt = typeof body.prompt === 'string' ? body.prompt.trim() : '';
  const taskType = typeof body.taskType === 'string' ? body.taskType.trim().slice(0, 60) : undefined;
  const prompt =
    rawPrompt ||
    'Describe this image in clear detail, identify key objects, and extract any readable text.';

  if (prompt.length > maxPromptLength) {
    throw new AppHttpError(
      400,
      'PROMPT_TOO_LONG',
      `Analysis prompt cannot exceed ${maxPromptLength} characters.`
    );
  }

  const image = validateAndDecodeImageUpload(body.imageBase64, body.mimeType, maxImageBytes);

  const followUpContext: ImageAnalysisFollowUpTurn[] = [];
  if (body.followUpContext !== undefined) {
    if (!Array.isArray(body.followUpContext)) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "followUpContext" must be an array.');
    }
    for (const turn of body.followUpContext.slice(-8)) {
      if (
        !turn ||
        typeof turn !== 'object' ||
        typeof (turn as ImageAnalysisFollowUpTurn).question !== 'string' ||
        typeof (turn as ImageAnalysisFollowUpTurn).answer !== 'string'
      ) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid follow-up conversation entry.');
      }
      const q = (turn as ImageAnalysisFollowUpTurn).question.trim().slice(0, maxPromptLength);
      const a = (turn as ImageAnalysisFollowUpTurn).answer.trim().slice(0, 4000);
      if (q && a) {
        followUpContext.push({ question: q, answer: a });
      }
    }
  }

  return {
    prompt,
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    image,
    taskType,
    followUpContext
  };
}

export function validateEditImageRequest(
  rawBody: unknown,
  maxImageBytes: number,
  maxPromptLength = 2000
): ValidatedEditImageRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  if (typeof body.prompt !== 'string' || body.prompt.trim().length === 0) {
    throw new AppHttpError(400, 'EMPTY_PROMPT', 'Editing instructions cannot be empty.');
  }
  const prompt = body.prompt.trim();
  if (prompt.length > maxPromptLength) {
    throw new AppHttpError(
      400,
      'PROMPT_TOO_LONG',
      `Editing prompt cannot exceed ${maxPromptLength} characters.`
    );
  }

  const rawMode = typeof body.mode === 'string' ? body.mode.trim().toLowerCase() : 'edit';
  if (rawMode !== 'edit' && rawMode !== 'image_to_image') {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "mode" must be "edit" or "image_to_image".');
  }

  let strength: number | undefined;
  if (body.strength !== undefined && body.strength !== null) {
    if (typeof body.strength !== 'number' || !Number.isFinite(body.strength) || body.strength < 0.05 || body.strength > 1.0) {
      throw new AppHttpError(400, 'INVALID_STRENGTH', 'Field "strength" must be a number between 0.05 and 1.0.');
    }
    strength = Math.round(body.strength * 100) / 100;
  }

  const image = validateAndDecodeImageUpload(body.imageBase64, body.mimeType, maxImageBytes);

  return {
    prompt,
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    image,
    mode: rawMode,
    editMode: typeof body.editMode === 'string' ? body.editMode.trim().slice(0, 80) : undefined,
    aspectRatio: normalizeAspectRatio(body.aspectRatio),
    style: body.style !== undefined && body.style !== '' ? normalizeStyle(body.style) : undefined,
    strength,
    projectId: normalizeOptionalId(body.projectId, 'projectId'),
    parentImageId: normalizeOptionalId(body.parentImageId, 'parentImageId')
  };
}

export function validateVariationsRequest(
  rawBody: unknown,
  maxImageBytes: number,
  maxPromptLength = 1000
): ValidatedVariationsRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const image = validateAndDecodeImageUpload(body.imageBase64, body.mimeType, maxImageBytes);

  const rawType = typeof body.variationType === 'string' ? body.variationType.trim().toLowerCase() : 'creative';
  if (!VARIATION_TYPE_SET.has(rawType)) {
    throw new AppHttpError(
      400,
      'INVALID_VARIATION_TYPE',
      `Unsupported variation type: "${rawType}".`
    );
  }

  let prompt: string | undefined;
  if (body.prompt !== undefined && body.prompt !== null && body.prompt !== '') {
    if (typeof body.prompt !== 'string') {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "prompt" must be a string.');
    }
    const trimmed = body.prompt.trim();
    if (trimmed.length > maxPromptLength) {
      throw new AppHttpError(400, 'PROMPT_TOO_LONG', `Variation prompt cannot exceed ${maxPromptLength} characters.`);
    }
    if (trimmed) prompt = trimmed;
  }

  return {
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    image,
    variationType: rawType as ImageVariationTypeId,
    prompt,
    style: body.style !== undefined && body.style !== '' ? normalizeStyle(body.style) : undefined,
    count: normalizeCount(body.count, 4),
    projectId: normalizeOptionalId(body.projectId, 'projectId'),
    parentImageId: normalizeOptionalId(body.parentImageId, 'parentImageId')
  };
}

export function validateBackgroundRemoveRequest(
  rawBody: unknown,
  maxImageBytes: number
): ValidatedBackgroundRemoveRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const image = validateAndDecodeImageUpload(body.imageBase64, body.mimeType, maxImageBytes);
  const rawFormat = typeof body.outputFormat === 'string' ? body.outputFormat.trim().toLowerCase() : 'png';
  if (rawFormat !== 'png' && rawFormat !== 'webp') {
    throw new AppHttpError(400, 'INVALID_OUTPUT_FORMAT', 'Background removal output format must be "png" or "webp".');
  }
  return {
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    image,
    outputFormat: rawFormat,
    projectId: normalizeOptionalId(body.projectId, 'projectId'),
    parentImageId: normalizeOptionalId(body.parentImageId, 'parentImageId')
  };
}

export function validateUpscaleRequest(
  rawBody: unknown,
  maxImageBytes: number
): ValidatedUpscaleRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const scaleFactor = body.scaleFactor ?? 2;
  if (scaleFactor !== 2 && scaleFactor !== 4) {
    throw new AppHttpError(400, 'INVALID_SCALE_FACTOR', 'Scale factor must be 2 or 4.');
  }
  const image = validateAndDecodeImageUpload(body.imageBase64, body.mimeType, maxImageBytes);
  if (image.width && image.height) {
    const outW = image.width * scaleFactor;
    const outH = image.height * scaleFactor;
    if (outW > MAX_UPSCALE_OUTPUT_DIMENSION || outH > MAX_UPSCALE_OUTPUT_DIMENSION) {
      throw new AppHttpError(
        400,
        'INVALID_IMAGE_DIMENSIONS',
        `Upscaled dimensions ${outW}x${outH} exceed maximum allowed output ${MAX_UPSCALE_OUTPUT_DIMENSION}px.`
      );
    }
  }

  return {
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    image,
    scaleFactor,
    detailEnhancement: normalizePercentInt(body.detailEnhancement, 'detailEnhancement', 50),
    noiseReduction: normalizePercentInt(body.noiseReduction, 'noiseReduction', 25),
    sharpening: normalizePercentInt(body.sharpening, 'sharpening', 35),
    projectId: normalizeOptionalId(body.projectId, 'projectId'),
    parentImageId: normalizeOptionalId(body.parentImageId, 'parentImageId')
  };
}
