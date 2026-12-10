import type {
  AudioTtsLanguageId,
  AudioVoiceStyleId
} from '../types/audio.types.ts';
import { AppHttpError } from './validation.ts';

export const SUPPORTED_AUDIO_LANGUAGES: readonly AudioTtsLanguageId[] = [
  'bn',
  'en',
  'hi',
  'ar',
  'ur',
  'fa',
  'es',
  'fr',
  'de'
];

export const SUPPORTED_AUDIO_STYLES: readonly AudioVoiceStyleId[] = [
  'natural',
  'narration',
  'documentary',
  'educational',
  'calm',
  'energetic',
  'storytelling',
  'news',
  'conversational'
];

const LANGUAGE_SET = new Set<string>(SUPPORTED_AUDIO_LANGUAGES);
const STYLE_SET = new Set<string>(SUPPORTED_AUDIO_STYLES);
const PROVIDER_SET = new Set<string>(['auto', 'openai', 'custom_tts']);

export interface ValidatedTtsRequest {
  projectId: string;
  text: string;
  language: AudioTtsLanguageId;
  voiceId: string;
  style: AudioVoiceStyleId;
  provider: string;
  speed: number;
  pitch: number;
  pronunciationHint: string;
  isPreview: boolean;
}

export interface ValidatedBatchSegmentInput {
  segmentId: string;
  order: number;
  text: string;
  language: AudioTtsLanguageId;
  voiceId: string;
  style: AudioVoiceStyleId;
  provider: string;
  speed: number;
  pitch: number;
  pronunciationHint: string;
  pauseBeforeMs: number;
}

export interface ValidatedBatchTtsRequest {
  projectId: string;
  segments: ValidatedBatchSegmentInput[];
}

export function assertValidAudioId(raw: unknown): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_AUDIO_ID', 'Audio job ID must be a string.');
  }
  const clean = raw.trim();
  if (!/^[a-zA-Z0-9_-]{3,80}$/.test(clean)) {
    throw new AppHttpError(400, 'INVALID_AUDIO_ID', 'Invalid audio identifier format.');
  }
  return clean;
}

export function validateTtsRequest(rawBody: unknown, isPreview: boolean): ValidatedTtsRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST_BODY', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  return validateSegmentFields(body, isPreview);
}

export function validateBatchTtsRequest(rawBody: unknown): ValidatedBatchTtsRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST_BODY', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;

  if (body.cloneVoice === true || typeof body.voiceCloneSample === 'string') {
    throw new AppHttpError(
      400,
      'VOICE_CLONING_UNSUPPORTED',
      'Voice cloning is not enabled on this server because no consented cloning provider is configured.'
    );
  }

  const rawSegments = body.segments;
  if (!Array.isArray(rawSegments) || rawSegments.length === 0) {
    throw new AppHttpError(400, 'EMPTY_SEGMENTS', 'At least one narration segment is required.');
  }
  if (rawSegments.length > 25) {
    throw new AppHttpError(
      400,
      'TOO_MANY_SEGMENTS',
      'Batch TTS supports at most 25 narration segments per request.'
    );
  }

  const projectId =
    typeof body.projectId === 'string' && body.projectId.trim()
      ? body.projectId.trim().slice(0, 128)
      : 'default';

  const segments: ValidatedBatchSegmentInput[] = rawSegments.map((item, idx) => {
    if (!item || typeof item !== 'object' || Array.isArray(item)) {
      throw new AppHttpError(400, 'INVALID_SEGMENT', `Segment ${idx + 1} must be an object.`);
    }
    const segObj = item as Record<string, unknown>;
    const validated = validateSegmentFields(segObj, false);
    const rawSegId =
      typeof segObj.segmentId === 'string' && /^[a-zA-Z0-9_-]{1,64}$/.test(segObj.segmentId.trim())
        ? segObj.segmentId.trim()
        : `seg_${idx + 1}`;
    const rawOrder =
      typeof segObj.order === 'number' && Number.isFinite(segObj.order)
        ? Math.max(0, Math.round(segObj.order))
        : idx;
    const rawPause =
      typeof segObj.pauseBeforeMs === 'number' && Number.isFinite(segObj.pauseBeforeMs)
        ? Math.max(0, Math.min(10_000, Math.round(segObj.pauseBeforeMs)))
        : 0;

    return {
      segmentId: rawSegId,
      order: rawOrder,
      text: validated.text,
      language: validated.language,
      voiceId: validated.voiceId,
      style: validated.style,
      provider: validated.provider,
      speed: validated.speed,
      pitch: validated.pitch,
      pronunciationHint: validated.pronunciationHint,
      pauseBeforeMs: rawPause
    };
  });

  return { projectId, segments };
}

function validateSegmentFields(
  body: Record<string, unknown>,
  isPreview: boolean
): ValidatedTtsRequest {
  if (body.cloneVoice === true || typeof body.voiceCloneSample === 'string') {
    throw new AppHttpError(
      400,
      'VOICE_CLONING_UNSUPPORTED',
      'Voice cloning is not enabled on this server because no consented cloning provider is configured.'
    );
  }

  const rawText = typeof body.text === 'string' ? body.text.trim() : '';
  const maxChars = isPreview ? 180 : 2500;
  if (!rawText) {
    throw new AppHttpError(400, 'EMPTY_TEXT', 'Narration text is required.');
  }
  if (rawText.length > maxChars) {
    throw new AppHttpError(
      400,
      'TEXT_TOO_LONG',
      `Narration text exceeds the maximum limit of ${maxChars} characters.`
    );
  }

  const rawLang = typeof body.language === 'string' ? body.language.trim().toLowerCase() : 'en';
  if (!LANGUAGE_SET.has(rawLang)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_LANGUAGE',
      `Language "${rawLang}" is not in supported priority TTS languages (${SUPPORTED_AUDIO_LANGUAGES.join(', ')}).`
    );
  }

  const rawStyle = typeof body.style === 'string' ? body.style.trim().toLowerCase() : 'natural';
  if (!STYLE_SET.has(rawStyle)) {
    throw new AppHttpError(400, 'UNSUPPORTED_VOICE_STYLE', `Unsupported voice style "${rawStyle}".`);
  }

  const rawProvider = typeof body.provider === 'string' ? body.provider.trim().toLowerCase() : 'auto';
  if (!PROVIDER_SET.has(rawProvider)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported TTS provider "${rawProvider}".`);
  }

  const voiceId =
    typeof body.voiceId === 'string' && body.voiceId.trim()
      ? body.voiceId.trim().slice(0, 64)
      : 'alloy';
  if (!/^[a-zA-Z0-9_-]{1,64}$/.test(voiceId)) {
    throw new AppHttpError(400, 'INVALID_VOICE_ID', 'Invalid voice identifier.');
  }

  const rawSpeed = typeof body.speed === 'number' ? body.speed : 1.0;
  if (!Number.isFinite(rawSpeed) || rawSpeed < 0.5 || rawSpeed > 2.0) {
    throw new AppHttpError(400, 'INVALID_SPEED', 'Speech speed must be between 0.5 and 2.0.');
  }

  const rawPitch = typeof body.pitch === 'number' ? body.pitch : 1.0;
  if (!Number.isFinite(rawPitch) || rawPitch < 0.5 || rawPitch > 2.0) {
    throw new AppHttpError(400, 'INVALID_PITCH', 'Speech pitch must be between 0.5 and 2.0.');
  }

  const pronunciationHint =
    typeof body.pronunciationHint === 'string' ? body.pronunciationHint.trim().slice(0, 300) : '';

  const projectId =
    typeof body.projectId === 'string' && body.projectId.trim()
      ? body.projectId.trim().slice(0, 128)
      : 'default';

  return {
    projectId,
    text: rawText,
    language: rawLang as AudioTtsLanguageId,
    voiceId,
    style: rawStyle as AudioVoiceStyleId,
    provider: rawProvider,
    speed: Math.round(rawSpeed * 100) / 100,
    pitch: Math.round(rawPitch * 100) / 100,
    pronunciationHint,
    isPreview
  };
}
