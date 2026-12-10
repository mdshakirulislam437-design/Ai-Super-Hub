import { STUDIO_SUBTITLE_LANGUAGES } from './subtitleValidation.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

export interface ValidatedVoiceTranslateRequest {
  text: string;
  sourceLanguage: string;
  targetLanguage: string;
  provider: string;
  projectId: string;
}

const TRANSLATION_LANG_SET = new Set<string>([
  ...STUDIO_SUBTITLE_LANGUAGES.map((l) => l.code),
  ...SUPPORTED_LANGUAGES.map((l) => l.code.toLowerCase())
]);

export function assertValidVoiceId(raw: unknown): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_VOICE_ID', 'Voice job or history ID must be a string.');
  }
  const clean = raw.trim();
  if (!/^[a-zA-Z0-9_-]{3,128}$/.test(clean)) {
    throw new AppHttpError(400, 'INVALID_VOICE_ID', 'Invalid voice job or history identifier format.');
  }
  return clean;
}

export function assertNoVoiceCloningRequested(rawBody: unknown): void {
  if (!rawBody || typeof rawBody !== 'object') return;
  const body = rawBody as Record<string, unknown>;
  if (
    body.cloneVoice === true ||
    body.voiceCloning === true ||
    typeof body.voiceCloneSample === 'string' ||
    typeof body.impersonateSpeaker === 'string'
  ) {
    throw new AppHttpError(
      400,
      'VOICE_CLONING_UNSUPPORTED',
      'Voice cloning and speaker impersonation are disabled for safety and provider compliance.'
    );
  }
}

export function validateVoiceTranslateRequest(rawBody: unknown): ValidatedVoiceTranslateRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST_BODY', 'Request body must be a JSON object.');
  }
  assertNoVoiceCloningRequested(rawBody);
  const body = rawBody as Record<string, unknown>;

  const text = typeof body.text === 'string' ? body.text.trim() : '';
  if (!text) {
    throw new AppHttpError(400, 'EMPTY_TEXT', 'Transcript or text to translate is required.');
  }
  if (text.length > 8000) {
    throw new AppHttpError(
      400,
      'TEXT_TOO_LONG',
      'Translation text exceeds the maximum limit of 8000 characters.'
    );
  }

  const rawSource =
    typeof body.sourceLanguage === 'string' && body.sourceLanguage.trim()
      ? body.sourceLanguage.trim().toLowerCase()
      : 'auto';
  const rawTarget =
    typeof body.targetLanguage === 'string' ? body.targetLanguage.trim().toLowerCase() : '';
  if (!rawTarget) {
    throw new AppHttpError(400, 'TARGET_LANGUAGE_REQUIRED', 'targetLanguage is required.');
  }
  if (rawTarget === 'auto' || !TRANSLATION_LANG_SET.has(rawTarget)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_TARGET_LANGUAGE',
      `Target language "${rawTarget}" is not supported.`
    );
  }
  if (rawSource !== 'auto' && !TRANSLATION_LANG_SET.has(rawSource)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_SOURCE_LANGUAGE',
      `Source language "${rawSource}" is not supported.`
    );
  }

  const rawProvider =
    typeof body.provider === 'string' && body.provider.trim()
      ? body.provider.trim().toLowerCase()
      : 'auto';
  const allowedProviders = new Set(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
  if (!allowedProviders.has(rawProvider)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_PROVIDER',
      `Unsupported translation provider "${rawProvider}".`
    );
  }

  const projectId =
    typeof body.projectId === 'string' && body.projectId.trim()
      ? body.projectId.trim().slice(0, 128)
      : 'default';

  return {
    text,
    sourceLanguage: rawSource,
    targetLanguage: rawTarget,
    provider: rawProvider,
    projectId
  };
}
