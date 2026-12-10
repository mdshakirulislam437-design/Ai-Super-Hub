import type {
  VideoAspectRatioId,
  VideoJobStatus,
  VideoProviderCapabilitiesDto
} from '../types/video.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface ProviderVideoSubmitInput {
  modelId: string;
  prompt: string;
  aspectRatio: VideoAspectRatioId;
  durationSec?: number;
  imageBase64?: string;
  mimeType?: 'image/png' | 'image/jpeg' | 'image/webp';
  timeoutMs: number;
}

export interface ProviderVideoSubmitResult {
  externalJobRef: string;
  status: VideoJobStatus;
  providerId: string;
  modelId: string;
  progressPercent?: number;
  durationSec: number;
  resolution?: string;
  videoBytes?: Buffer;
  mimeType?: string;
  upstreamDownloadUrl?: string;
}

export interface ProviderVideoPollResult {
  status: VideoJobStatus;
  progressPercent?: number;
  durationSec?: number;
  resolution?: string;
  videoBytes?: Buffer;
  mimeType?: string;
  errorMessage?: string;
}

export interface VideoGenerationProviderAdapter {
  readonly providerId: string;
  readonly displayName: string;
  isConfigured(): boolean;
  getVideoCapabilities(): VideoProviderCapabilitiesDto;
  submitTextToVideo(input: ProviderVideoSubmitInput): Promise<ProviderVideoSubmitResult>;
  submitImageToVideo(input: ProviderVideoSubmitInput): Promise<ProviderVideoSubmitResult>;
  pollJobStatus(externalJobRef: string, timeoutMs: number): Promise<ProviderVideoPollResult>;
  cancelJob(externalJobRef: string, timeoutMs: number): Promise<boolean>;
}

interface GeminiLongRunningOperation {
  name?: string;
  done?: boolean;
  error?: {
    code?: number;
    message?: string;
  };
  metadata?: {
    progressPercentage?: number;
  };
  response?: {
    generateVideoResponse?: {
      generatedSamples?: Array<{
        video?: {
          uri?: string;
          bytesBase64Encoded?: string;
          mimeType?: string;
        };
      }>;
    };
  };
}

export class GeminiVideoProviderAdapter implements VideoGenerationProviderAdapter {
  readonly providerId = 'gemini';
  readonly displayName = 'Google Gemini (Veo)';
  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey;
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return typeof this.apiKey === 'string' && this.apiKey.trim().length > 0;
  }

  getVideoCapabilities(): VideoProviderCapabilitiesDto {
    const available = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      configurationStatus: available
        ? 'Available (Configured)'
        : 'Provider credentials are not configured.',
      supportsTextToVideo: true,
      supportsImageToVideo: true,
      supportsMultiSceneStoryboard: false,
      supportsJobCancellation: false,
      supportsPromptEnhance: available,
      reportsProgress: false,
      textToVideoModels: available ? ['veo-2.0-generate-001'] : [],
      imageToVideoModels: available ? ['veo-2.0-generate-001'] : [],
      supportedAspectRatios: ['16:9', '9:16'],
      supportedDurationsSec: [5, 6, 8],
      supportedQualities: ['standard', 'high'],
      supportedStyles: [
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
      ],
      pricingNote: 'Usage depends on active Google Gemini API tier and quota.'
    };
  }

  async submitTextToVideo(input: ProviderVideoSubmitInput): Promise<ProviderVideoSubmitResult> {
    this.ensureConfigured();
    return this.submitVeoOperation(input, false);
  }

  async submitImageToVideo(input: ProviderVideoSubmitInput): Promise<ProviderVideoSubmitResult> {
    this.ensureConfigured();
    return this.submitVeoOperation(input, true);
  }

  private async submitVeoOperation(
    input: ProviderVideoSubmitInput,
    withImage: boolean
  ): Promise<ProviderVideoSubmitResult> {
    const modelId = input.modelId || 'veo-2.0-generate-001';
    const durationSec = input.durationSec && [5, 6, 8].includes(input.durationSec)
      ? input.durationSec
      : 5;
    const aspectRatio = input.aspectRatio === '9:16' ? '9:16' : '16:9';

    const instance: Record<string, unknown> = {
      prompt: input.prompt
    };
    if (withImage && input.imageBase64 && input.mimeType) {
      instance.image = {
        bytesBase64Encoded: input.imageBase64,
        mimeType: input.mimeType
      };
    }

    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:predictLongRunning`;
    const response = await this.fetchWithTimeout(
      endpoint,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': this.apiKey
        },
        body: JSON.stringify({
          instances: [instance],
          parameters: {
            aspectRatio,
            durationSeconds: durationSec
          }
        })
      },
      input.timeoutMs
    );

    if (!response.ok) {
      throw this.mapUpstreamError(response.status);
    }

    let op: GeminiLongRunningOperation;
    try {
      op = (await response.json()) as GeminiLongRunningOperation;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini Video returned unreadable JSON.');
    }

    const opName = op.name?.trim();
    if (!opName) {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini Video did not return a job operation ID.');
    }

    return {
      externalJobRef: opName,
      status: op.done ? 'completed' : 'processing',
      providerId: this.providerId,
      modelId,
      durationSec,
      resolution: aspectRatio === '9:16' ? '720x1280' : '1280x720'
    };
  }

  async pollJobStatus(externalJobRef: string, timeoutMs: number): Promise<ProviderVideoPollResult> {
    this.ensureConfigured();
    const cleanRef = externalJobRef.replace(/^\/+/, '');
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/${cleanRef}`;
    const response = await this.fetchWithTimeout(
      endpoint,
      {
        method: 'GET',
        headers: {
          'x-goog-api-key': this.apiKey
        }
      },
      timeoutMs
    );

    if (!response.ok) {
      throw this.mapUpstreamError(response.status);
    }

    let op: GeminiLongRunningOperation;
    try {
      op = (await response.json()) as GeminiLongRunningOperation;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini Video returned unreadable status JSON.');
    }

    if (op.error) {
      return {
        status: 'failed',
        errorMessage: op.error.message || 'Video generation failed on Gemini.'
      };
    }

    const rawProgress = typeof op.metadata?.progressPercentage === 'number'
      ? Math.max(0, Math.min(100, Math.round(op.metadata.progressPercentage)))
      : undefined;

    if (!op.done) {
      return {
        status: 'processing',
        progressPercent: rawProgress
      };
    }

    const sample = op.response?.generateVideoResponse?.generatedSamples?.[0]?.video;
    if (sample?.bytesBase64Encoded) {
      return {
        status: 'completed',
        progressPercent: 100,
        videoBytes: Buffer.from(sample.bytesBase64Encoded, 'base64'),
        mimeType: sample.mimeType || 'video/mp4'
      };
    }

    if (sample?.uri) {
      // Download upstream bytes server-side using the secret API key so keys/signed URLs never leak to clients
      const dlRes = await this.fetchWithTimeout(
        sample.uri,
        {
          method: 'GET',
          headers: {
            'x-goog-api-key': this.apiKey
          }
        },
        timeoutMs
      );
      if (!dlRes.ok) {
        return {
          status: 'failed',
          errorMessage: 'Generated video could not be retrieved from Gemini.'
        };
      }
      const arrayBuf = await dlRes.arrayBuffer();
      return {
        status: 'completed',
        progressPercent: 100,
        videoBytes: Buffer.from(arrayBuf),
        mimeType: dlRes.headers.get('content-type') || 'video/mp4'
      };
    }

    return {
      status: 'failed',
      errorMessage: 'Gemini finished the job without returning a video output.'
    };
  }

  async cancelJob(_externalJobRef: string, _timeoutMs: number): Promise<boolean> {
    // Gemini Veo predictLongRunning operations do not guarantee active task abort across all tiers
    return false;
  }

  private ensureConfigured(): void {
    if (!this.isConfigured()) {
      throw new AppHttpError(
        503,
        'PROVIDER_NOT_CONFIGURED',
        'Google Gemini video credentials are not configured on the backend.'
      );
    }
  }

  private async fetchWithTimeout(
    url: string,
    init: RequestInit,
    timeoutMs: number
  ): Promise<Response> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      return await this.fetchFn(url, { ...init, signal: controller.signal });
    } catch (err) {
      if (err instanceof Error && err.name === 'AbortError') {
        throw new AppHttpError(504, 'REQUEST_TIMEOUT', 'Video provider request timed out.');
      }
      throw new AppHttpError(503, 'PROVIDER_UNAVAILABLE', 'Video provider could not be reached.');
    } finally {
      clearTimeout(timer);
    }
  }

  private mapUpstreamError(status: number): AppHttpError {
    if (status === 401 || status === 403) {
      return new AppHttpError(502, 'INVALID_CREDENTIALS', 'Video provider rejected server credentials.');
    }
    if (status === 429) {
      return new AppHttpError(429, 'RATE_LIMITED', 'Video provider rate limit reached. Please retry later.');
    }
    if (status === 400 || status === 422) {
      return new AppHttpError(400, 'PROVIDER_BAD_REQUEST', 'Video provider rejected the generation parameters.');
    }
    return new AppHttpError(503, 'PROVIDER_UNAVAILABLE', `Video provider returned status ${status}.`);
  }
}

export interface CustomVideoAdapterConfig {
  apiKey: string;
  baseUrl: string;
  displayName: string;
  modelId: string;
}

export class CustomVideoProviderAdapter implements VideoGenerationProviderAdapter {
  readonly providerId = 'custom_video';
  readonly displayName: string;
  private readonly config: CustomVideoAdapterConfig;
  private readonly fetchFn: typeof fetch;

  constructor(config: CustomVideoAdapterConfig, fetchFn: typeof fetch = fetch) {
    this.config = config;
    this.displayName = config.displayName || 'Custom Video Provider';
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.config.apiKey.trim().length > 0 && this.config.baseUrl.trim().length > 0;
  }

  getVideoCapabilities(): VideoProviderCapabilitiesDto {
    const available = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      configurationStatus: available
        ? 'Available (Configured)'
        : 'Provider credentials are not configured.',
      supportsTextToVideo: true,
      supportsImageToVideo: true,
      supportsMultiSceneStoryboard: false,
      supportsJobCancellation: available,
      supportsPromptEnhance: false,
      reportsProgress: true,
      textToVideoModels: available ? [this.config.modelId] : [],
      imageToVideoModels: available ? [this.config.modelId] : [],
      supportedAspectRatios: ['16:9', '9:16', '1:1', '4:5'],
      supportedDurationsSec: [4, 5, 8, 10],
      supportedQualities: ['standard', 'high'],
      supportedStyles: [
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
      ]
    };
  }

  async submitTextToVideo(input: ProviderVideoSubmitInput): Promise<ProviderVideoSubmitResult> {
    return this.submitCustom(input, 'text_to_video');
  }

  async submitImageToVideo(input: ProviderVideoSubmitInput): Promise<ProviderVideoSubmitResult> {
    return this.submitCustom(input, 'image_to_video');
  }

  private async submitCustom(
    input: ProviderVideoSubmitInput,
    mode: 'text_to_video' | 'image_to_video'
  ): Promise<ProviderVideoSubmitResult> {
    if (!this.isConfigured()) {
      throw new AppHttpError(503, 'PROVIDER_NOT_CONFIGURED', `${this.displayName} is not configured.`);
    }
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), input.timeoutMs);
    try {
      const res = await this.fetchFn(`${this.config.baseUrl}/videos/jobs`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.config.apiKey}`
        },
        body: JSON.stringify({
          mode,
          model: input.modelId || this.config.modelId,
          prompt: input.prompt,
          aspectRatio: input.aspectRatio,
          durationSec: input.durationSec ?? 5,
          imageBase64: input.imageBase64,
          mimeType: input.mimeType
        }),
        signal: controller.signal
      });
      if (!res.ok) {
        throw new AppHttpError(502, 'PROVIDER_UNAVAILABLE', `${this.displayName} returned HTTP ${res.status}.`);
      }
      const data = (await res.json()) as {
        jobId?: string;
        status?: VideoJobStatus;
        progressPercent?: number;
        durationSec?: number;
        resolution?: string;
      };
      if (!data.jobId) {
        throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', `${this.displayName} returned no jobId.`);
      }
      return {
        externalJobRef: data.jobId,
        status: data.status || 'queued',
        providerId: this.providerId,
        modelId: input.modelId || this.config.modelId,
        progressPercent: data.progressPercent,
        durationSec: data.durationSec ?? input.durationSec ?? 5,
        resolution: data.resolution
      };
    } catch (err) {
      if (err instanceof AppHttpError) throw err;
      throw new AppHttpError(503, 'PROVIDER_UNAVAILABLE', `${this.displayName} could not be reached.`);
    } finally {
      clearTimeout(timer);
    }
  }

  async pollJobStatus(externalJobRef: string, timeoutMs: number): Promise<ProviderVideoPollResult> {
    if (!this.isConfigured()) {
      throw new AppHttpError(503, 'PROVIDER_NOT_CONFIGURED', `${this.displayName} is not configured.`);
    }
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const res = await this.fetchFn(
        `${this.config.baseUrl}/videos/jobs/${encodeURIComponent(externalJobRef)}`,
        {
          method: 'GET',
          headers: { Authorization: `Bearer ${this.config.apiKey}` },
          signal: controller.signal
        }
      );
      if (!res.ok) {
        throw new AppHttpError(502, 'PROVIDER_UNAVAILABLE', `${this.displayName} returned HTTP ${res.status}.`);
      }
      const data = (await res.json()) as {
        status?: VideoJobStatus;
        progressPercent?: number;
        durationSec?: number;
        resolution?: string;
        videoBase64?: string;
        mimeType?: string;
        errorMessage?: string;
      };
      return {
        status: data.status || 'processing',
        progressPercent: data.progressPercent,
        durationSec: data.durationSec,
        resolution: data.resolution,
        videoBytes: data.videoBase64 ? Buffer.from(data.videoBase64, 'base64') : undefined,
        mimeType: data.mimeType || 'video/mp4',
        errorMessage: data.errorMessage
      };
    } catch (err) {
      if (err instanceof AppHttpError) throw err;
      throw new AppHttpError(503, 'PROVIDER_UNAVAILABLE', `${this.displayName} polling failed.`);
    } finally {
      clearTimeout(timer);
    }
  }

  async cancelJob(externalJobRef: string, timeoutMs: number): Promise<boolean> {
    if (!this.isConfigured()) return false;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const res = await this.fetchFn(
        `${this.config.baseUrl}/videos/jobs/${encodeURIComponent(externalJobRef)}/cancel`,
        {
          method: 'POST',
          headers: { Authorization: `Bearer ${this.config.apiKey}` },
          signal: controller.signal
        }
      );
      return res.ok;
    } catch {
      return false;
    } finally {
      clearTimeout(timer);
    }
  }
}
