import { randomUUID } from 'node:crypto';
import type {
  SttProviderCapabilityDto,
  SubtitleLanguageCode,
  SubtitleSegmentDto,
  SubtitleWordTimingDto
} from '../types/subtitle.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface TranscribeAudioInput {
  audioBuffer: Buffer;
  fileName: string;
  mimeType: string;
  language: SubtitleLanguageCode;
  requestWordTimestamps: boolean;
  timeoutMs: number;
}

export interface TranscribeAudioOutput {
  providerId: string;
  detectedLanguage: string;
  supportsWordTimestamps: boolean;
  hasWordTimestamps: boolean;
  segments: SubtitleSegmentDto[];
  text?: string;
}

export interface SpeechToTextProvider {
  readonly providerId: string;
  readonly displayName: string;
  isConfigured(): boolean;
  supportsWordTimestamps(): boolean;
  getSupportedLanguages(): string[];
  getCapabilities(maxUploadBytes: number): SttProviderCapabilityDto;
  transcribe(input: TranscribeAudioInput, signal?: AbortSignal): Promise<TranscribeAudioOutput>;
}

const WHISPER_SUPPORTED_LANGUAGES = ['bn', 'en', 'hi', 'ar', 'ur', 'fa', 'es', 'fr', 'de'];

const LANGUAGE_NAME_TO_CODE: Record<string, string> = {
  bengali: 'bn',
  bangla: 'bn',
  bn: 'bn',
  english: 'en',
  en: 'en',
  hindi: 'hi',
  hi: 'hi',
  arabic: 'ar',
  ar: 'ar',
  urdu: 'ur',
  ur: 'ur',
  persian: 'fa',
  farsi: 'fa',
  fa: 'fa',
  spanish: 'es',
  es: 'es',
  french: 'fr',
  fr: 'fr',
  german: 'de',
  deutsch: 'de',
  de: 'de'
};

export function normalizeWhisperLanguage(raw: unknown, fallback: SubtitleLanguageCode): string {
  if (typeof raw === 'string' && raw.trim()) {
    const key = raw.trim().toLowerCase();
    return LANGUAGE_NAME_TO_CODE[key] ?? key.slice(0, 8);
  }
  return fallback === 'auto' ? 'en' : fallback;
}

interface WhisperWordPayload {
  word?: string;
  start?: number;
  end?: number;
}

interface WhisperSegmentPayload {
  id?: number | string;
  start?: number;
  end?: number;
  text?: string;
  avg_logprob?: number;
}

interface WhisperVerboseJsonPayload {
  text?: string;
  language?: string;
  duration?: number;
  segments?: WhisperSegmentPayload[];
  words?: WhisperWordPayload[];
}

export function mapWhisperPayloadToSegments(
  payload: WhisperVerboseJsonPayload,
  requestedLanguage: SubtitleLanguageCode
): {
  detectedLanguage: string;
  hasWordTimestamps: boolean;
  segments: SubtitleSegmentDto[];
} {
  const detectedLanguage = normalizeWhisperLanguage(payload.language, requestedLanguage);
  const rawWords: SubtitleWordTimingDto[] = Array.isArray(payload.words)
    ? payload.words
        .map((w) => {
          const text = typeof w.word === 'string' ? w.word.trim() : '';
          const s = typeof w.start === 'number' && Number.isFinite(w.start) ? Math.max(0, Math.round(w.start * 1000)) : 0;
          const eRaw = typeof w.end === 'number' && Number.isFinite(w.end) ? Math.round(w.end * 1000) : s + 120;
          const e = Math.max(s + 20, eRaw);
          return text ? { word: text, startTimeMs: s, endTimeMs: e } : null;
        })
        .filter((w): w is SubtitleWordTimingDto => w !== null)
    : [];

  const segments: SubtitleSegmentDto[] = [];
  if (Array.isArray(payload.segments) && payload.segments.length > 0) {
    for (const seg of payload.segments) {
      const text = typeof seg.text === 'string' ? seg.text.trim() : '';
      if (!text) continue;
      const startTimeMs =
        typeof seg.start === 'number' && Number.isFinite(seg.start)
          ? Math.max(0, Math.round(seg.start * 1000))
          : 0;
      const rawEndMs =
        typeof seg.end === 'number' && Number.isFinite(seg.end)
          ? Math.round(seg.end * 1000)
          : startTimeMs + 1500;
      const endTimeMs = Math.max(startTimeMs + 100, rawEndMs);
      const matchingWords = rawWords.filter(
        (w) => w.startTimeMs >= startTimeMs - 60 && w.endTimeMs <= endTimeMs + 60
      );
      const confidence =
        typeof seg.avg_logprob === 'number' && Number.isFinite(seg.avg_logprob)
          ? Number(Math.max(0.05, Math.min(0.99, Math.exp(seg.avg_logprob))).toFixed(2))
          : undefined;

      segments.push({
        segmentId: `seg_${randomUUID().replace(/-/g, '').slice(0, 12)}`,
        startTimeMs,
        endTimeMs,
        durationMs: endTimeMs - startTimeMs,
        text,
        language: detectedLanguage,
        confidence,
        ...(matchingWords.length > 0 ? { wordTimings: matchingWords } : {})
      });
    }
  } else if (typeof payload.text === 'string' && payload.text.trim()) {
    const durationMs =
      typeof payload.duration === 'number' && Number.isFinite(payload.duration) && payload.duration > 0.2
        ? Math.round(payload.duration * 1000)
        : 3000;
    segments.push({
      segmentId: `seg_${randomUUID().replace(/-/g, '').slice(0, 12)}`,
      startTimeMs: 0,
      endTimeMs: durationMs,
      durationMs,
      text: payload.text.trim(),
      language: detectedLanguage,
      ...(rawWords.length > 0 ? { wordTimings: rawWords } : {})
    });
  }

  segments.sort((a, b) => a.startTimeMs - b.startTimeMs);
  const hasWordTimestamps = segments.some((s) => Array.isArray(s.wordTimings) && s.wordTimings.length > 0);
  return { detectedLanguage, hasWordTimestamps, segments };
}

export class OpenAIWhisperSttProvider implements SpeechToTextProvider {
  readonly providerId = 'openai-whisper';
  readonly displayName = 'OpenAI Whisper STT';
  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey;
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return typeof this.apiKey === 'string' && this.apiKey.trim().length > 0;
  }

  supportsWordTimestamps(): boolean {
    return this.isConfigured();
  }

  getSupportedLanguages(): string[] {
    return this.isConfigured() ? [...WHISPER_SUPPORTED_LANGUAGES] : [];
  }

  getCapabilities(maxUploadBytes: number): SttProviderCapabilityDto {
    const available = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      supportsWordTimestamps: available,
      supportsLanguageAutoDetect: available,
      supportedLanguages: available ? [...WHISPER_SUPPORTED_LANGUAGES] : [],
      maxUploadBytes,
      ...(available
        ? {}
        : {
            unavailableReason:
              'OPENAI_API_KEY is not configured on the backend. Speech-to-text auto-captioning requires a configured STT key.'
          })
    };
  }

  async transcribe(input: TranscribeAudioInput, signal?: AbortSignal): Promise<TranscribeAudioOutput> {
    if (!this.isConfigured()) {
      throw new AppHttpError(
        503,
        'STT_PROVIDER_NOT_CONFIGURED',
        'OpenAI Whisper speech-to-text provider is not configured on the server.'
      );
    }

    const form = new FormData();
    const blob = new Blob([new Uint8Array(input.audioBuffer)], { type: input.mimeType });
    form.append('file', blob, input.fileName);
    form.append('model', 'whisper-1');
    form.append('response_format', 'verbose_json');
    form.append('timestamp_granularities[]', 'segment');
    if (input.requestWordTimestamps) {
      form.append('timestamp_granularities[]', 'word');
    }
    if (input.language !== 'auto') {
      form.append('language', input.language);
    }

    const timeoutController = new AbortController();
    const timer = setTimeout(() => timeoutController.abort(), input.timeoutMs);
    const onExternalAbort = () => timeoutController.abort();
    signal?.addEventListener('abort', onExternalAbort, { once: true });

    try {
      const response = await this.fetchFn('https://api.openai.com/v1/audio/transcriptions', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.apiKey}`
        },
        body: form,
        signal: timeoutController.signal
      });

      if (!response.ok) {
        const errText = await response.text().catch(() => '');
        throw new AppHttpError(
          response.status >= 500 ? 502 : 400,
          'STT_UPSTREAM_ERROR',
          `Speech-to-text transcription failed (${response.status}): ${errText.slice(0, 180) || response.statusText}`
        );
      }

      const payload = (await response.json()) as WhisperVerboseJsonPayload;
      const mapped = mapWhisperPayloadToSegments(payload, input.language);
      return {
        providerId: this.providerId,
        detectedLanguage: mapped.detectedLanguage,
        supportsWordTimestamps: true,
        hasWordTimestamps: mapped.hasWordTimestamps,
        segments: mapped.segments,
        text: mapped.segments.map((s) => s.text.trim()).filter(Boolean).join(' ')
      };
    } catch (err) {
      if (signal?.aborted) {
        throw new AppHttpError(499, 'JOB_CANCELLED', 'Transcription job cancelled by user.');
      }
      if (timeoutController.signal.aborted) {
        throw new AppHttpError(504, 'STT_TIMEOUT', 'Speech-to-text transcription timed out.');
      }
      if (err instanceof AppHttpError) throw err;
      throw new AppHttpError(
        502,
        'STT_REQUEST_FAILED',
        err instanceof Error ? err.message : 'Unable to reach speech-to-text provider.'
      );
    } finally {
      clearTimeout(timer);
      signal?.removeEventListener('abort', onExternalAbort);
    }
  }
}

export interface CustomSttOptions {
  apiKey: string;
  baseUrl: string;
  modelId: string;
  displayName: string;
  fetchFn?: typeof fetch;
}

export class CustomSttProvider implements SpeechToTextProvider {
  readonly providerId = 'custom-stt';
  readonly displayName: string;
  private readonly apiKey: string;
  private readonly baseUrl: string;
  private readonly modelId: string;
  private readonly fetchFn: typeof fetch;

  constructor(options: CustomSttOptions) {
    this.apiKey = options.apiKey;
    this.baseUrl = options.baseUrl.replace(/\/+$/, '');
    this.modelId = options.modelId || 'whisper-1';
    this.displayName = options.displayName || 'Custom STT Provider';
    this.fetchFn = options.fetchFn ?? fetch;
  }

  isConfigured(): boolean {
    return this.apiKey.trim().length > 0 && this.baseUrl.trim().length > 0;
  }

  supportsWordTimestamps(): boolean {
    return false;
  }

  getSupportedLanguages(): string[] {
    return this.isConfigured() ? [...WHISPER_SUPPORTED_LANGUAGES] : [];
  }

  getCapabilities(maxUploadBytes: number): SttProviderCapabilityDto {
    const available = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      supportsWordTimestamps: false,
      supportsLanguageAutoDetect: available,
      supportedLanguages: available ? [...WHISPER_SUPPORTED_LANGUAGES] : [],
      maxUploadBytes,
      ...(available
        ? {}
        : { unavailableReason: 'Custom STT provider base URL or API key is not configured.' })
    };
  }

  async transcribe(input: TranscribeAudioInput, signal?: AbortSignal): Promise<TranscribeAudioOutput> {
    if (!this.isConfigured()) {
      throw new AppHttpError(503, 'STT_PROVIDER_NOT_CONFIGURED', 'Custom STT provider is not configured.');
    }

    const endpoint = this.baseUrl.endsWith('/audio/transcriptions')
      ? this.baseUrl
      : `${this.baseUrl}/audio/transcriptions`;
    const form = new FormData();
    const blob = new Blob([new Uint8Array(input.audioBuffer)], { type: input.mimeType });
    form.append('file', blob, input.fileName);
    form.append('model', this.modelId);
    form.append('response_format', 'verbose_json');
    if (input.language !== 'auto') {
      form.append('language', input.language);
    }

    const timeoutController = new AbortController();
    const timer = setTimeout(() => timeoutController.abort(), input.timeoutMs);
    const onExternalAbort = () => timeoutController.abort();
    signal?.addEventListener('abort', onExternalAbort, { once: true });

    try {
      const response = await this.fetchFn(endpoint, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.apiKey}`
        },
        body: form,
        signal: timeoutController.signal
      });
      if (!response.ok) {
        const errText = await response.text().catch(() => '');
        throw new AppHttpError(
          response.status >= 500 ? 502 : 400,
          'STT_UPSTREAM_ERROR',
          `Custom STT failed (${response.status}): ${errText.slice(0, 180) || response.statusText}`
        );
      }
      const payload = (await response.json()) as WhisperVerboseJsonPayload;
      const mapped = mapWhisperPayloadToSegments(payload, input.language);
      return {
        providerId: this.providerId,
        detectedLanguage: mapped.detectedLanguage,
        supportsWordTimestamps: mapped.hasWordTimestamps,
        hasWordTimestamps: mapped.hasWordTimestamps,
        segments: mapped.segments,
        text: mapped.segments.map((s) => s.text.trim()).filter(Boolean).join(' ')
      };
    } catch (err) {
      if (signal?.aborted) {
        throw new AppHttpError(499, 'JOB_CANCELLED', 'Transcription job cancelled by user.');
      }
      if (timeoutController.signal.aborted) {
        throw new AppHttpError(504, 'STT_TIMEOUT', 'Custom speech-to-text request timed out.');
      }
      if (err instanceof AppHttpError) throw err;
      throw new AppHttpError(
        502,
        'STT_REQUEST_FAILED',
        err instanceof Error ? err.message : 'Unable to reach custom STT provider.'
      );
    } finally {
      clearTimeout(timer);
      signal?.removeEventListener('abort', onExternalAbort);
    }
  }
}
