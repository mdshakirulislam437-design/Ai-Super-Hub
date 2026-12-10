import type {
  MultilingualCapabilityInfo,
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderHealthStatus,
  ProviderId,
  ProviderImageCapabilities,
  ProviderModelDescriptor,
  ProviderStatusDto,
  ImageAspectRatioId,
  ImageQualityId,
  ImageStyleId,
  ImageAnalysisFollowUpTurn
} from '../types/api.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from '../utils/validation.ts';

export const PROVIDER_NOT_CONFIGURED_MESSAGE = 'Provider credentials are not configured.';

export interface ProviderImageGenerateInput {
  modelId: string;
  prompt: string;
  negativePrompt?: string;
  style: ImageStyleId;
  aspectRatio: ImageAspectRatioId;
  size?: string;
  quality: ImageQualityId;
  count?: number;
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface ProviderImageOutput {
  imageBase64: string;
  mimeType: string;
  modelId: string;
  providerId: ProviderId;
  revisedPrompt?: string;
  hasTransparency?: boolean;
}

export interface ProviderImageBatchOutput {
  items: ProviderImageOutput[];
  modelId: string;
  providerId: ProviderId;
}

export interface ProviderImageAnalyzeInput {
  modelId: string;
  prompt: string;
  imageBase64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  systemPrompt: string;
  followUpContext: ImageAnalysisFollowUpTurn[];
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface ProviderImageAnalyzeOutput {
  analysis: string;
  modelId: string;
  providerId: ProviderId;
}

export interface ProviderImageEditInput {
  modelId: string;
  prompt: string;
  imageBase64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  mode: 'edit' | 'image_to_image';
  editMode?: string;
  style?: ImageStyleId;
  aspectRatio: ImageAspectRatioId;
  strength?: number;
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface ProviderImageVariationsInput {
  modelId: string;
  imageBase64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  variationType: 'creative' | 'style' | 'composition' | 'lighting' | 'background';
  prompt?: string;
  style?: ImageStyleId;
  count: number;
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface ProviderImageBackgroundRemoveInput {
  modelId: string;
  imageBase64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  outputFormat: 'png' | 'webp';
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface ProviderImageUpscaleInput {
  modelId: string;
  imageBase64: string;
  mimeType: 'image/png' | 'image/jpeg' | 'image/webp';
  scaleFactor: 2 | 4;
  detailEnhancement: number;
  noiseReduction: number;
  sharpening: number;
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface AIProvider {
  readonly providerId: ProviderId;
  readonly displayName: string;
  readonly capabilities: ProviderCapability[];

  isConfigured(): boolean;
  getConfigurationStatus(): string;
  getHealthStatus(): ProviderHealthStatus;
  getSupportedModels(): ProviderModelDescriptor[];
  getMultilingualInfo(): MultilingualCapabilityInfo;
  getStatusSnapshot(): ProviderStatusDto;
  getImageCapabilities(): ProviderImageCapabilities;
  probeConnection(timeoutMs?: number): Promise<ProviderHealthStatus>;
  generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput>;
  generateChatStream(
    input: ProviderChatInput,
    onDelta: (delta: string) => void
  ): Promise<ProviderChatOutput>;
  generateImage(input: ProviderImageGenerateInput): Promise<ProviderImageOutput>;
  generateImagesBatch?(input: ProviderImageGenerateInput): Promise<ProviderImageBatchOutput>;
  analyzeImage(input: ProviderImageAnalyzeInput): Promise<ProviderImageAnalyzeOutput>;
  editImage(input: ProviderImageEditInput): Promise<ProviderImageOutput>;
  generateVariations(input: ProviderImageVariationsInput): Promise<ProviderImageBatchOutput>;
  removeBackground(input: ProviderImageBackgroundRemoveInput): Promise<ProviderImageOutput>;
  upscaleImage(input: ProviderImageUpscaleInput): Promise<ProviderImageOutput>;
}

export abstract class BaseAIProvider implements AIProvider {
  abstract readonly providerId: ProviderId;
  abstract readonly displayName: string;
  abstract readonly capabilities: ProviderCapability[];
  protected abstract readonly catalogModels: ProviderModelDescriptor[];

  protected readonly apiKey: string;
  protected readonly fetchFn: typeof fetch;
  protected lastCheckedAt?: string;
  private liveHealthStatus: ProviderHealthStatus | null = null;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey;
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return typeof this.apiKey === 'string' && this.apiKey.trim().length > 0;
  }

  getConfigurationStatus(): string {
    if (!this.isConfigured()) {
      return PROVIDER_NOT_CONFIGURED_MESSAGE;
    }
    switch (this.getHealthStatus()) {
      case 'CONNECTED':
        return 'Connected';
      case 'RATE_LIMITED':
        return 'Rate Limited';
      case 'TEMPORARILY_UNAVAILABLE':
        return 'Temporarily Unavailable';
      case 'AVAILABLE':
        return 'Available (Configured)';
      case 'CONFIGURATION_REQUIRED':
        return PROVIDER_NOT_CONFIGURED_MESSAGE;
    }
  }

  getHealthStatus(): ProviderHealthStatus {
    if (!this.isConfigured()) {
      return 'CONFIGURATION_REQUIRED';
    }
    return this.liveHealthStatus ?? 'AVAILABLE';
  }

  protected recordHealthStatus(status: ProviderHealthStatus): void {
    this.liveHealthStatus = status;
    this.lastCheckedAt = new Date().toISOString();
  }

  getSupportedModels(): ProviderModelDescriptor[] {
    return this.isConfigured() ? this.catalogModels : [];
  }

  getMultilingualInfo(): MultilingualCapabilityInfo {
    return {
      supportsAutoDetect: true,
      supportedLanguagesCount: SUPPORTED_LANGUAGES.length - 1,
      note: 'Language coverage and quality vary by model and script.'
    };
  }

  getStatusSnapshot(): ProviderStatusDto {
    const available = this.isConfigured();
    const models = available ? this.catalogModels : [];
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available,
      healthStatus: this.getHealthStatus(),
      configurationStatus: this.getConfigurationStatus(),
      supportsStreaming: models.some((m) => m.supportsStreaming),
      lastCheckedAt: this.lastCheckedAt,
      capabilities: this.capabilities,
      multilingual: this.getMultilingualInfo(),
      models
    };
  }

  async probeConnection(_timeoutMs = 8000): Promise<ProviderHealthStatus> {
    if (!this.isConfigured()) {
      this.liveHealthStatus = 'CONFIGURATION_REQUIRED';
      return 'CONFIGURATION_REQUIRED';
    }
    return this.getHealthStatus();
  }

  getImageCapabilities(): ProviderImageCapabilities {
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: this.isConfigured(),
      configurationStatus: this.getConfigurationStatus(),
      supportsGeneration: false,
      supportsAnalysis: false,
      supportsEditing: false,
      supportsImageToImage: false,
      supportsVariations: false,
      supportsBackgroundRemove: false,
      supportsUpscale: false,
      supportsNegativePrompt: false,
      maxBatchSize: 1,
      generationModels: [],
      analysisModels: [],
      editingModels: [],
      supportedStyles: [],
      supportedAspectRatios: [],
      supportedQualities: [],
      supportedSizes: [],
      supportedEditModes: [],
      supportedVisionTasks: []
    };
  }

  async generateImage(_input: ProviderImageGenerateInput): Promise<ProviderImageOutput> {
    this.ensureConfigured();
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CAPABILITY',
      `${this.displayName} does not support image generation.`
    );
  }

  async generateImagesBatch(input: ProviderImageGenerateInput): Promise<ProviderImageBatchOutput> {
    const single = await this.generateImage(input);
    return {
      items: [single],
      modelId: single.modelId,
      providerId: single.providerId
    };
  }

  async analyzeImage(_input: ProviderImageAnalyzeInput): Promise<ProviderImageAnalyzeOutput> {
    this.ensureConfigured();
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CAPABILITY',
      `${this.displayName} does not support image analysis.`
    );
  }

  async editImage(_input: ProviderImageEditInput): Promise<ProviderImageOutput> {
    this.ensureConfigured();
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CAPABILITY',
      `${this.displayName} does not support image editing or image-to-image.`
    );
  }

  async generateVariations(_input: ProviderImageVariationsInput): Promise<ProviderImageBatchOutput> {
    this.ensureConfigured();
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CAPABILITY',
      `${this.displayName} does not support AI image variations.`
    );
  }

  async removeBackground(_input: ProviderImageBackgroundRemoveInput): Promise<ProviderImageOutput> {
    this.ensureConfigured();
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CAPABILITY',
      `${this.displayName} does not support AI transparent background removal.`
    );
  }

  async upscaleImage(_input: ProviderImageUpscaleInput): Promise<ProviderImageOutput> {
    this.ensureConfigured();
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CAPABILITY',
      `${this.displayName} does not support AI super-resolution upscaling.`
    );
  }

  abstract generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput>;

  async generateChatStream(
    input: ProviderChatInput,
    onDelta: (delta: string) => void
  ): Promise<ProviderChatOutput> {
    const completion = await this.generateChatCompletion(input);
    if (completion.text) {
      onDelta(completion.text);
    }
    return completion;
  }

  protected ensureConfigured(): void {
    if (!this.isConfigured()) {
      throw new AppHttpError(503, 'PROVIDER_NOT_CONFIGURED', PROVIDER_NOT_CONFIGURED_MESSAGE);
    }
  }

  protected async fetchWithTimeout(
    url: string,
    init: RequestInit,
    timeoutMs: number,
    externalSignal?: AbortSignal
  ): Promise<Response> {
    const controller = new AbortController();
    let timedOut = false;
    const onExternalAbort = (): void => controller.abort();
    if (externalSignal) {
      if (externalSignal.aborted) {
        controller.abort();
      } else {
        externalSignal.addEventListener('abort', onExternalAbort, { once: true });
      }
    }
    const timer = setTimeout(() => {
      timedOut = true;
      controller.abort();
    }, timeoutMs);

    try {
      return await this.fetchFn(url, {
        ...init,
        signal: controller.signal
      });
    } catch (err) {
      if (externalSignal?.aborted && !timedOut) {
        throw new AppHttpError(499, 'STREAM_CANCELLED', 'Streaming request was cancelled.');
      }
      if (err instanceof Error && err.name === 'AbortError') {
        this.recordHealthStatus('TEMPORARILY_UNAVAILABLE');
        throw new AppHttpError(
          504,
          'REQUEST_TIMEOUT',
          `${this.displayName} request timed out after ${timeoutMs}ms.`
        );
      }
      this.recordHealthStatus('TEMPORARILY_UNAVAILABLE');
      throw new AppHttpError(
        503,
        'PROVIDER_UNAVAILABLE',
        `${this.displayName} service could not be reached.`
      );
    } finally {
      clearTimeout(timer);
      externalSignal?.removeEventListener('abort', onExternalAbort);
    }
  }

  protected async readSseStream(
    response: Response,
    parsePayload: (jsonPayload: string) => string | null,
    onDelta: (delta: string) => void
  ): Promise<string> {
    if (!response.body) {
      throw new AppHttpError(
        502,
        'STREAMING_INTERRUPTED',
        `${this.displayName} stream body was empty.`
      );
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    let accumulated = '';
    let dataLines: string[] = [];

    const flushEvent = (): void => {
      if (dataLines.length === 0) return;
      const rawData = dataLines.join('\n').trim();
      dataLines = [];
      if (!rawData || rawData === '[DONE]') return;
      const delta = parsePayload(rawData);
      if (delta && delta.length > 0) {
        accumulated += delta;
        onDelta(delta);
      }
    };

    try {
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });

        let newlineIndex: number;
        while ((newlineIndex = buffer.indexOf('\n')) !== -1) {
          const line = buffer.slice(0, newlineIndex).replace(/\r$/, '');
          buffer = buffer.slice(newlineIndex + 1);
          if (line === '') {
            flushEvent();
          } else if (line.startsWith('data:')) {
            dataLines.push(line.slice(5).trimStart());
          }
        }
      }

      if (buffer.trim().length > 0) {
        const tailLine = buffer.replace(/\r$/, '');
        if (tailLine.startsWith('data:')) {
          dataLines.push(tailLine.slice(5).trimStart());
        }
      }
      flushEvent();
    } catch (err) {
      if (err instanceof AppHttpError) throw err;
      throw new AppHttpError(
        502,
        'STREAMING_INTERRUPTED',
        `${this.displayName} streaming connection was interrupted.`
      );
    } finally {
      reader.releaseLock();
    }

    const trimmed = accumulated.trim();
    if (!trimmed) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', `${this.displayName} returned an empty response.`);
    }
    this.recordHealthStatus('CONNECTED');
    return trimmed;
  }

  protected mapUpstreamHttpError(status: number): AppHttpError {
    if (status === 401 || status === 403) {
      this.recordHealthStatus('CONFIGURATION_REQUIRED');
      return new AppHttpError(
        502,
        'INVALID_CREDENTIALS',
        `${this.displayName} rejected the configured server credentials.`
      );
    }
    if (status === 404) {
      return new AppHttpError(
        400,
        'UNSUPPORTED_MODEL',
        `Requested model is unavailable on ${this.displayName}.`
      );
    }
    if (status === 429) {
      this.recordHealthStatus('RATE_LIMITED');
      return new AppHttpError(
        429,
        'RATE_LIMITED',
        `${this.displayName} rate limit reached. Please retry shortly.`
      );
    }
    if (status === 400 || status === 422) {
      return new AppHttpError(
        400,
        'PROVIDER_BAD_REQUEST',
        `${this.displayName} rejected the request parameters.`
      );
    }
    this.recordHealthStatus('TEMPORARILY_UNAVAILABLE');
    return new AppHttpError(
      503,
      'PROVIDER_UNAVAILABLE',
      `${this.displayName} returned upstream status ${status}.`
    );
  }
}
