import type {
  AudioTtsLanguageId,
  AudioTtsProviderCapabilityDto,
  AudioVoiceOptionDto,
  AudioVoiceStyleId
} from '../types/audio.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface TtsSynthesisInput {
  text: string;
  language: AudioTtsLanguageId;
  voiceId: string;
  style: AudioVoiceStyleId;
  speed: number;
  pitch?: number;
  pronunciationHint?: string;
  timeoutMs: number;
}

export interface TtsSynthesisOutput {
  providerId: string;
  voiceId: string;
  audioBuffer: Buffer;
  mimeType: string;
  estimatedDurationMs: number;
}

export interface AudioTtsProviderAdapter {
  readonly providerId: string;
  readonly displayName: string;
  isConfigured(): boolean;
  getCapabilities(): AudioTtsProviderCapabilityDto;
  getCatalogVoices(): AudioVoiceOptionDto[];
  synthesizeSpeech(input: TtsSynthesisInput): Promise<TtsSynthesisOutput>;
}

export type TTSProvider = AudioTtsProviderAdapter;

const PRIORITY_LANGUAGES: AudioTtsLanguageId[] = ['bn', 'en', 'hi', 'ar', 'ur', 'fa', 'es', 'fr', 'de'];
const SUPPORTED_STYLES: AudioVoiceStyleId[] = [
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

export class VoiceCatalogProvider {
  static buildCatalog(
    adapters: AudioTtsProviderAdapter[],
    filter?: { language?: string; style?: string }
  ): AudioVoiceOptionDto[] {
    const langFilter = filter?.language?.trim().toLowerCase();
    const styleFilter = filter?.style?.trim().toLowerCase();

    return adapters
      .flatMap((adapter) => adapter.getCatalogVoices())
      .filter((voice) => {
        if (langFilter && langFilter !== 'all' && langFilter !== 'auto') {
          if (!voice.supportedLanguages.includes(langFilter as AudioTtsLanguageId)) {
            return false;
          }
        }
        if (styleFilter && styleFilter !== 'all') {
          const matchesStyle =
            voice.voiceStyle === styleFilter ||
            voice.supportedStyles.includes(styleFilter as AudioVoiceStyleId);
          if (!matchesStyle) return false;
        }
        return true;
      });
  }
}

export class OpenAIAudioTtsAdapter implements AudioTtsProviderAdapter {
  readonly providerId = 'openai';
  readonly displayName = 'OpenAI Speech (gpt-4o-mini-tts)';
  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey;
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return typeof this.apiKey === 'string' && this.apiKey.trim().length > 0;
  }

  getCatalogVoices(): AudioVoiceOptionDto[] {
    const available = this.isConfigured();
    return [
      {
        voiceId: 'alloy',
        displayName: 'Alloy (Balanced)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'neutral',
        voiceDescription: 'Versatile balanced studio narrator suitable for tutorials and explainers.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'natural',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'balanced' }
      },
      {
        voiceId: 'nova',
        displayName: 'Nova (Warm Narration)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'female',
        voiceDescription: 'Warm expressive narrator crafted for storytelling and multilingual scripts.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'narration',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'warm' }
      },
      {
        voiceId: 'onyx',
        displayName: 'Onyx (Deep Documentary)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'male',
        voiceDescription: 'Authoritative deep timbre ideal for documentary and news commentary.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'documentary',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'deep' }
      },
      {
        voiceId: 'shimmer',
        displayName: 'Shimmer (Calm Educational)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'female',
        voiceDescription: 'Clear gentle voice tuned for educational lessons and calm narration.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'educational',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'gentle' }
      },
      {
        voiceId: 'ash',
        displayName: 'Ash (News & Clarity)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'male',
        voiceDescription: 'Crisp studio broadcast voice with clear pacing for news and briefings.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'news',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'crisp' }
      },
      {
        voiceId: 'coral',
        displayName: 'Coral (Conversational)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'female',
        voiceDescription: 'Friendly conversational delivery for vlogs, promos, and dialogue.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'conversational',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'friendly' }
      },
      {
        voiceId: 'sage',
        displayName: 'Sage (Calm & Mindful)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'neutral',
        voiceDescription: 'Measured calm pacing designed for reflection, guides, and meditation.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'calm',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'calm' }
      },
      {
        voiceId: 'fable',
        displayName: 'Fable (Storytelling)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'neutral',
        voiceDescription: 'Dynamic narrative phrasing suited for dramatic stories and audiobooks.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'storytelling',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'expressive' }
      },
      {
        voiceId: 'echo',
        displayName: 'Echo (Energetic Presenter)',
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'male',
        voiceDescription: 'Upbeat energetic presenter voice for product intros and short-form hooks.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'energetic',
        providerMetadata: { model: 'gpt-4o-mini-tts', timbre: 'bright' }
      }
    ];
  }

  getCapabilities(): AudioTtsProviderCapabilityDto {
    const available = this.isConfigured();
    const voices = available ? this.getCatalogVoices() : [];

    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      configurationStatus: available
        ? 'Available (Configured)'
        : 'OpenAI TTS credentials are not configured on this server.',
      supportsPreview: available,
      supportsCancellation: true,
      supportsPitch: false,
      supportsPronunciation: available,
      supportsWordTimings: false,
      maxCharactersPerSegment: 2500,
      supportsVoiceCloning: false,
      voiceCloningNote: 'Voice cloning is disabled until a consented cloning provider is configured.',
      supportedLanguages: PRIORITY_LANGUAGES,
      supportedStyles: SUPPORTED_STYLES,
      voices
    };
  }

  async synthesizeSpeech(input: TtsSynthesisInput): Promise<TtsSynthesisOutput> {
    if (!this.isConfigured()) {
      throw new AppHttpError(
        503,
        'PROVIDER_NOT_CONFIGURED',
        `${this.displayName} is not configured on the server.`
      );
    }

    const allowedVoices = new Set(['alloy', 'ash', 'coral', 'echo', 'fable', 'nova', 'onyx', 'sage', 'shimmer']);
    const resolvedVoice = allowedVoices.has(input.voiceId) ? input.voiceId : 'alloy';
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), input.timeoutMs);

    try {
      const pronNote = input.pronunciationHint
        ? ` Pronunciation guidance: ${input.pronunciationHint}.`
        : '';
      const styleInstruction = `Speak in ${input.language} using a ${input.style} tone with clear pronunciation.${pronNote}`;
      const res = await this.fetchFn('https://api.openai.com/v1/audio/speech', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.apiKey}`
        },
        body: JSON.stringify({
          model: 'gpt-4o-mini-tts',
          voice: resolvedVoice,
          input: input.text,
          instructions: styleInstruction,
          response_format: 'mp3',
          speed: input.speed
        }),
        signal: controller.signal
      });

      if (!res.ok) {
        const bodyText = (await res.text().catch(() => '')).slice(0, 280);
        throw new AppHttpError(
          res.status === 429 ? 429 : 502,
          res.status === 429 ? 'PROVIDER_RATE_LIMITED' : 'UPSTREAM_TTS_FAILED',
          `Speech synthesis failed (${res.status}). ${bodyText}`.trim()
        );
      }

      const arrayBuf = await res.arrayBuffer();
      const audioBuffer = Buffer.from(arrayBuf);
      if (audioBuffer.length === 0) {
        throw new AppHttpError(502, 'EMPTY_AUDIO_RESPONSE', 'Provider returned empty audio payload.');
      }

      const words = input.text.split(/\s+/).filter(Boolean).length;
      const estMs = Math.max(1200, Math.round((words / 2.2) * 1000 / Math.max(0.5, input.speed)));
      return {
        providerId: this.providerId,
        voiceId: resolvedVoice,
        audioBuffer,
        mimeType: 'audio/mpeg',
        estimatedDurationMs: estMs
      };
    } catch (err) {
      if (err instanceof AppHttpError) throw err;
      if (err instanceof Error && err.name === 'AbortError') {
        throw new AppHttpError(504, 'UPSTREAM_TIMEOUT', 'Speech synthesis timed out.');
      }
      throw new AppHttpError(502, 'UPSTREAM_TTS_FAILED', 'Unable to reach AI Voice provider.');
    } finally {
      clearTimeout(timer);
    }
  }
}

export class CustomAudioTtsAdapter implements AudioTtsProviderAdapter {
  readonly providerId = 'custom_tts';
  readonly displayName: string;
  private readonly apiKey: string;
  private readonly baseUrl: string;
  private readonly modelId: string;
  private readonly fetchFn: typeof fetch;

  constructor(
    opts: { apiKey: string; baseUrl: string; modelId: string; displayName: string },
    fetchFn: typeof fetch = fetch
  ) {
    this.apiKey = opts.apiKey;
    this.baseUrl = opts.baseUrl.replace(/\/+$/, '');
    this.modelId = opts.modelId;
    this.displayName = opts.displayName || 'Custom TTS Provider';
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.apiKey.trim().length > 0 && this.baseUrl.trim().length > 0;
  }

  getCatalogVoices(): AudioVoiceOptionDto[] {
    const available = this.isConfigured();
    return [
      {
        voiceId: 'default_narrator',
        displayName: `${this.displayName} Narrator`,
        providerId: this.providerId,
        supportedLanguages: PRIORITY_LANGUAGES,
        supportedStyles: SUPPORTED_STYLES,
        genderLabel: 'neutral',
        voiceDescription: 'Custom endpoint voice configured via AUDIO_TTS_PROVIDER_BASE_URL.',
        sampleAudioUri: '',
        available,
        voiceStyle: 'narration',
        providerMetadata: { model: this.modelId }
      }
    ];
  }

  getCapabilities(): AudioTtsProviderCapabilityDto {
    const available = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      configurationStatus: available
        ? 'Available (Configured)'
        : 'Custom TTS endpoint/key not configured.',
      supportsPreview: available,
      supportsCancellation: true,
      supportsPitch: false,
      supportsPronunciation: false,
      supportsWordTimings: false,
      maxCharactersPerSegment: 2500,
      supportsVoiceCloning: false,
      voiceCloningNote: 'Voice cloning requires explicit consent workflow and is disabled.',
      supportedLanguages: PRIORITY_LANGUAGES,
      supportedStyles: SUPPORTED_STYLES,
      voices: available ? this.getCatalogVoices() : []
    };
  }

  async synthesizeSpeech(input: TtsSynthesisInput): Promise<TtsSynthesisOutput> {
    if (!this.isConfigured()) {
      throw new AppHttpError(
        503,
        'PROVIDER_NOT_CONFIGURED',
        `${this.displayName} is not configured on the server.`
      );
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), input.timeoutMs);

    try {
      const res = await this.fetchFn(`${this.baseUrl}/v1/audio/speech`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.apiKey}`
        },
        body: JSON.stringify({
          model: this.modelId,
          voice: input.voiceId,
          input: input.text,
          language: input.language,
          style: input.style,
          speed: input.speed,
          response_format: 'mp3'
        }),
        signal: controller.signal
      });

      if (!res.ok) {
        throw new AppHttpError(
          res.status === 429 ? 429 : 502,
          'UPSTREAM_TTS_FAILED',
          `Custom TTS provider returned HTTP ${res.status}.`
        );
      }

      const audioBuffer = Buffer.from(await res.arrayBuffer());
      if (audioBuffer.length === 0) {
        throw new AppHttpError(502, 'EMPTY_AUDIO_RESPONSE', 'Provider returned empty audio data.');
      }
      const words = input.text.split(/\s+/).filter(Boolean).length;
      return {
        providerId: this.providerId,
        voiceId: input.voiceId,
        audioBuffer,
        mimeType: 'audio/mpeg',
        estimatedDurationMs: Math.max(1200, Math.round((words / 2.2) * 1000 / Math.max(0.5, input.speed)))
      };
    } catch (err) {
      if (err instanceof AppHttpError) throw err;
      if (err instanceof Error && err.name === 'AbortError') {
        throw new AppHttpError(504, 'UPSTREAM_TIMEOUT', 'Speech synthesis timed out.');
      }
      throw new AppHttpError(502, 'UPSTREAM_TTS_FAILED', 'Unable to reach Custom TTS provider.');
    } finally {
      clearTimeout(timer);
    }
  }
}
