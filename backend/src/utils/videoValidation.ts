import type {
  PromptEnhanceMode,
  RequestedVideoProviderId,
  VideoAspectRatioId,
  VideoQualityId,
  VideoStyleId
} from '../types/video.types.ts';
import { validateAndDecodeImageUpload, type DecodedImagePayload } from './imageValidation.ts';
import { AppHttpError } from './validation.ts';

export const SUPPORTED_VIDEO_STYLES: readonly VideoStyleId[] = [
  'cinematic',
  'realistic',
  'documentary',
  'animation',
  'cartoon',
  'nature',
  'commercial',
  'travel',
  'educational',
  'fantasy',
  'custom'
];

export const SUPPORTED_VIDEO_ASPECT_RATIOS: readonly VideoAspectRatioId[] = [
  '9:16',
  '16:9',
  '1:1',
  '4:5'
];

export const SUPPORTED_VIDEO_QUALITIES: readonly VideoQualityId[] = ['standard', 'high'];

export const SUPPORTED_PROMPT_ENHANCE_MODES: readonly PromptEnhanceMode[] = [
  'enhance',
  'simplify',
  'cinematic',
  'realistic',
  'translate'
];

const STYLE_SET = new Set<string>(SUPPORTED_VIDEO_STYLES);
const RATIO_SET = new Set<string>(SUPPORTED_VIDEO_ASPECT_RATIOS);
const QUALITY_SET = new Set<string>(SUPPORTED_VIDEO_QUALITIES);
const ENHANCE_SET = new Set<string>(SUPPORTED_PROMPT_ENHANCE_MODES);
const PROVIDER_SET = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other', 'custom_video']);

export interface ValidatedTextToVideoRequest {
  projectId: string;
  prompt: string;
  compositePrompt: string;
  provider: RequestedVideoProviderId;
  model?: string;
  aspectRatio: VideoAspectRatioId;
  durationSec?: number;
  quality: VideoQualityId;
  visualStyle: VideoStyleId;
  customStyle?: string;
}

export interface ValidatedImageToVideoRequest {
  projectId: string;
  prompt: string;
  motionInstructions?: string;
  cameraMovement?: string;
  compositePrompt: string;
  image: DecodedImagePayload;
  sourceImageRef: string;
  provider: RequestedVideoProviderId;
  model?: string;
  aspectRatio: VideoAspectRatioId;
  durationSec?: number;
  quality: VideoQualityId;
}

export interface ValidatedStoryboardSceneInput {
  sceneId: string;
  order: number;
  prompt: string;
  motionInstructions?: string;
  image?: DecodedImagePayload;
  sourceImageRef: string;
  durationSec?: number;
}

export interface ValidatedStoryboardRequest {
  projectId: string;
  provider: RequestedVideoProviderId;
  model?: string;
  aspectRatio: VideoAspectRatioId;
  quality: VideoQualityId;
  visualStyle: VideoStyleId;
  scenes: ValidatedStoryboardSceneInput[];
}

export interface ValidatedPromptEnhanceRequest {
  prompt: string;
  mode: PromptEnhanceMode;
  targetLanguage?: string;
  provider: RequestedVideoProviderId;
  model?: string;
}

function normalizeProvider(raw: unknown): RequestedVideoProviderId {
  if (raw === undefined || raw === null || raw === '') return 'auto';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', 'Provider identifier must be a string.');
  }
  const normalized = raw.trim().toLowerCase();
  if (!PROVIDER_SET.has(normalized)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported video provider: "${raw}".`);
  }
  return normalized as RequestedVideoProviderId;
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

function normalizeAspectRatio(raw: unknown): VideoAspectRatioId {
  if (raw === undefined || raw === null || raw === '') return '16:9';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_ASPECT_RATIO', 'Aspect ratio must be a string.');
  }
  const normalized = raw.trim();
  if (normalized === 'portrait') return '9:16';
  if (normalized === 'landscape') return '16:9';
  if (normalized === 'square') return '1:1';
  if (!RATIO_SET.has(normalized)) {
    throw new AppHttpError(400, 'INVALID_ASPECT_RATIO', `Unsupported video aspect ratio: "${raw}".`);
  }
  return normalized as VideoAspectRatioId;
}

function normalizeStyle(raw: unknown): VideoStyleId {
  if (raw === undefined || raw === null || raw === '') return 'cinematic';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_STYLE', 'Video style must be a string.');
  }
  const normalized = raw.trim().toLowerCase().replace(/[\s-]+/g, '_');
  if (!STYLE_SET.has(normalized)) {
    throw new AppHttpError(400, 'INVALID_STYLE', `Unsupported video style: "${raw}".`);
  }
  return normalized as VideoStyleId;
}

function normalizeQuality(raw: unknown): VideoQualityId {
  if (raw === undefined || raw === null || raw === '') return 'standard';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_QUALITY', 'Video quality must be a string.');
  }
  const normalized = raw.trim().toLowerCase();
  if (!QUALITY_SET.has(normalized)) {
    throw new AppHttpError(400, 'INVALID_QUALITY', `Unsupported video quality: "${raw}".`);
  }
  return normalized as VideoQualityId;
}

function normalizeOptionalDuration(raw: unknown): number | undefined {
  if (raw === undefined || raw === null) return undefined;
  if (typeof raw !== 'number' || !Number.isFinite(raw) || raw < 1 || raw > 60) {
    throw new AppHttpError(400, 'INVALID_DURATION', 'Duration must be between 1 and 60 seconds.');
  }
  return Math.round(raw);
}

function optionalText(raw: unknown, maxLen: number): string | undefined {
  if (raw === undefined || raw === null) return undefined;
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Optional text parameter must be a string.');
  }
  const trimmed = raw.trim();
  if (!trimmed) return undefined;
  return trimmed.slice(0, maxLen);
}

function normalizeProjectId(raw: unknown): string {
  if (typeof raw !== 'string') return '';
  return raw.trim().slice(0, 128);
}

export function assertValidVideoId(raw: unknown): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid video job or generation ID.');
  }
  const clean = raw.trim();
  if (!clean || clean.length > 128 || !/^[a-zA-Z0-9_-]+$/.test(clean)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid video job or generation ID.');
  }
  return clean;
}

export function validateTextToVideoRequest(
  rawBody: unknown,
  maxPromptLength = 4000
): ValidatedTextToVideoRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const mainPrompt = optionalText(body.prompt, maxPromptLength) ?? '';
  const sceneDescription = optionalText(body.sceneDescription, 1000);
  const subject = optionalText(body.subject, 400);
  const environment = optionalText(body.environment, 400);
  const lighting = optionalText(body.lighting, 300);
  const cameraMovement = optionalText(body.cameraMovement, 300);
  const motionDescription = optionalText(body.motionDescription, 500);
  const visualStyle = normalizeStyle(body.visualStyle);
  const customStyle = optionalText(body.customStyle, 120);

  if (!mainPrompt && !sceneDescription) {
    throw new AppHttpError(400, 'EMPTY_PROMPT', 'A video prompt or scene description is required.');
  }

  const basePrompt = mainPrompt || sceneDescription || '';
  const details: string[] = [basePrompt];
  if (sceneDescription && sceneDescription !== basePrompt) details.push(`Scene: ${sceneDescription}`);
  if (subject) details.push(`Subject: ${subject}`);
  if (environment) details.push(`Environment: ${environment}`);
  if (lighting) details.push(`Lighting: ${lighting}`);
  if (cameraMovement) details.push(`Camera movement: ${cameraMovement}`);
  if (motionDescription) details.push(`Motion: ${motionDescription}`);
  const styleLabel = visualStyle === 'custom' && customStyle ? customStyle : visualStyle;
  details.push(`Visual style: ${styleLabel}`);

  return {
    projectId: normalizeProjectId(body.projectId),
    prompt: basePrompt,
    compositePrompt: details.join('. ').slice(0, maxPromptLength),
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    aspectRatio: normalizeAspectRatio(body.aspectRatio),
    durationSec: normalizeOptionalDuration(body.durationSec),
    quality: normalizeQuality(body.quality),
    visualStyle,
    customStyle
  };
}

export function validateImageToVideoRequest(
  rawBody: unknown,
  maxImageUploadBytes: number,
  maxPromptLength = 4000
): ValidatedImageToVideoRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const image = validateAndDecodeImageUpload(body.imageBase64, body.mimeType, maxImageUploadBytes);

  const prompt = optionalText(body.prompt, maxPromptLength);
  const motionInstructions = optionalText(body.motionInstructions, 1000);
  const cameraMovement = optionalText(body.cameraMovement, 300);

  if (!prompt && !motionInstructions && !cameraMovement) {
    throw new AppHttpError(
      400,
      'EMPTY_PROMPT',
      'Motion instructions, camera movement, or a prompt is required for Image-to-Video.'
    );
  }

  const primary = prompt ?? motionInstructions ?? cameraMovement ?? '';
  const parts: string[] = [primary];
  if (motionInstructions && motionInstructions !== primary) {
    parts.push(`Motion: ${motionInstructions}`);
  }
  if (cameraMovement && cameraMovement !== primary) {
    parts.push(`Camera: ${cameraMovement}`);
  }

  return {
    projectId: normalizeProjectId(body.projectId),
    prompt: primary,
    motionInstructions,
    cameraMovement,
    compositePrompt: parts.join('. ').slice(0, maxPromptLength),
    image,
    sourceImageRef: (optionalText(body.sourceImageRef, 500) ?? 'uploaded-reference').slice(0, 500),
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    aspectRatio: normalizeAspectRatio(body.aspectRatio),
    durationSec: normalizeOptionalDuration(body.durationSec),
    quality: normalizeQuality(body.quality)
  };
}

export function validateStoryboardRequest(
  rawBody: unknown,
  maxImageUploadBytes: number,
  maxPromptLength = 4000
): ValidatedStoryboardRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  if (!Array.isArray(body.scenes) || body.scenes.length === 0) {
    throw new AppHttpError(400, 'EMPTY_STORYBOARD', 'At least one storyboard scene is required.');
  }
  if (body.scenes.length > 8) {
    throw new AppHttpError(
      400,
      'TOO_MANY_SCENES',
      'Storyboard submission is limited to at most 8 scenes per request.'
    );
  }

  const scenes: ValidatedStoryboardSceneInput[] = body.scenes.map((rawScene, index) => {
    if (!rawScene || typeof rawScene !== 'object' || Array.isArray(rawScene)) {
      throw new AppHttpError(400, 'INVALID_SCENE', `Scene ${index + 1} must be an object.`);
    }
    const item = rawScene as Record<string, unknown>;
    const prompt = optionalText(item.prompt, maxPromptLength);
    if (!prompt) {
      throw new AppHttpError(400, 'EMPTY_PROMPT', `Scene ${index + 1} prompt cannot be empty.`);
    }
    const motion = optionalText(item.motionInstructions, 600);
    const hasImage = typeof item.imageBase64 === 'string' && item.imageBase64.trim().length > 0;
    const image = hasImage
      ? validateAndDecodeImageUpload(item.imageBase64, item.mimeType, maxImageUploadBytes)
      : undefined;

    const rawOrder = typeof item.order === 'number' && Number.isFinite(item.order)
      ? Math.max(0, Math.round(item.order))
      : index;

    return {
      sceneId: optionalText(item.sceneId, 80) ?? `scene_${index + 1}`,
      order: rawOrder,
      prompt: motion ? `${prompt}. Motion: ${motion}`.slice(0, maxPromptLength) : prompt,
      motionInstructions: motion,
      image,
      sourceImageRef: (optionalText(item.sourceImageRef, 500) ?? '').slice(0, 500),
      durationSec: normalizeOptionalDuration(item.durationSec)
    };
  });

  return {
    projectId: normalizeProjectId(body.projectId),
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model),
    aspectRatio: normalizeAspectRatio(body.aspectRatio),
    quality: normalizeQuality(body.quality),
    visualStyle: normalizeStyle(body.visualStyle),
    scenes
  };
}

export function validatePromptEnhanceRequest(
  rawBody: unknown,
  maxPromptLength = 4000
): ValidatedPromptEnhanceRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const prompt = optionalText(body.prompt, maxPromptLength);
  if (!prompt) {
    throw new AppHttpError(400, 'EMPTY_PROMPT', 'Please enter a prompt to enhance.');
  }
  const rawMode = typeof body.mode === 'string' ? body.mode.trim().toLowerCase() : 'enhance';
  if (!ENHANCE_SET.has(rawMode)) {
    throw new AppHttpError(400, 'INVALID_MODE', `Unsupported prompt enhancement mode: "${rawMode}".`);
  }
  return {
    prompt,
    mode: rawMode as PromptEnhanceMode,
    targetLanguage: optionalText(body.targetLanguage, 40),
    provider: normalizeProvider(body.provider),
    model: normalizeOptionalModel(body.model)
  };
}
