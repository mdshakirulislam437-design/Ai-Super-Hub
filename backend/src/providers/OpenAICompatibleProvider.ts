import type {
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderHealthStatus,
  ProviderModelDescriptor
} from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { BaseAIProvider } from './AIProvider.interface.ts';

interface CompatibleCompletionResponse {
  choices?: Array<{
    message?: {
      content?: string | null;
    };
  }>;
}

interface CompatibleStreamChunk {
  choices?: Array<{
    delta?: {
      content?: string | null;
    };
  }>;
}

export interface OpenAICompatibleOptions {
  apiKey: string;
  baseUrl: string;
  modelId: string;
  displayName?: string;
  fetchFn?: typeof fetch;
}

export class OpenAICompatibleProvider extends BaseAIProvider {
  readonly providerId = 'other' as const;
  readonly displayName: string;
  readonly capabilities: ProviderCapability[] = [
    'CHAT',
    'FAST',
    'CODING',
    'MULTILINGUAL',
    'STREAMING'
  ];

  private readonly baseUrl: string;
  private readonly defaultModelId: string;
  protected readonly catalogModels: ProviderModelDescriptor[];

  constructor(options: OpenAICompatibleOptions) {
    super(options.apiKey, options.fetchFn ?? fetch);
    this.baseUrl = options.baseUrl.replace(/\/+$/, '');
    this.defaultModelId = options.modelId.trim() || 'custom-compatible-model';
    this.displayName = options.displayName?.trim() || 'Other Compatible Provider';
    this.catalogModels = [
      {
        id: this.defaultModelId,
        displayName: this.defaultModelId,
        description: `OpenAI-compatible endpoint served via ${this.displayName}.`,
        categoryId: 'general',
        capabilities: ['CHAT', 'FAST', 'CODING', 'MULTILINGUAL', 'STREAMING'],
        supportsStreaming: true
      }
    ];
  }

  override isConfigured(): boolean {
    return super.isConfigured() && this.baseUrl.length > 0 && this.defaultModelId.length > 0;
  }

  override async probeConnection(timeoutMs = 8000): Promise<ProviderHealthStatus> {
    if (!this.isConfigured()) {
      this.recordHealthStatus('CONFIGURATION_REQUIRED');
      return 'CONFIGURATION_REQUIRED';
    }
    try {
      const response = await this.fetchWithTimeout(
        `${this.baseUrl}/models`,
        {
          method: 'GET',
          headers: {
            Authorization: `Bearer ${this.apiKey}`
          }
        },
        timeoutMs
      );
      if (response.ok) {
        this.recordHealthStatus('CONNECTED');
        return 'CONNECTED';
      }
      if (response.status === 429) {
        this.recordHealthStatus('RATE_LIMITED');
        return 'RATE_LIMITED';
      }
      if (response.status === 401 || response.status === 403) {
        this.recordHealthStatus('CONFIGURATION_REQUIRED');
        return 'CONFIGURATION_REQUIRED';
      }
      this.recordHealthStatus('TEMPORARILY_UNAVAILABLE');
      return 'TEMPORARILY_UNAVAILABLE';
    } catch {
      this.recordHealthStatus('TEMPORARILY_UNAVAILABLE');
      return 'TEMPORARILY_UNAVAILABLE';
    }
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    this.ensureConfigured();

    const modelId = input.modelId || this.defaultModelId;
    const messages = [
      { role: 'system', content: input.systemPrompt },
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      `${this.baseUrl}/chat/completions`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.apiKey}`
        },
        body: JSON.stringify({
          model: modelId,
          messages
        })
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: CompatibleCompletionResponse;
    try {
      data = (await response.json()) as CompatibleCompletionResponse;
    } catch {
      throw new AppHttpError(
        502,
        'INVALID_PROVIDER_RESPONSE',
        `${this.displayName} returned unreadable JSON.`
      );
    }

    const text = data.choices?.[0]?.message?.content?.trim() ?? '';
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', `${this.displayName} returned an empty response.`);
    }

    this.recordHealthStatus('CONNECTED');
    return {
      text,
      modelId,
      providerId: this.providerId
    };
  }

  override async generateChatStream(
    input: ProviderChatInput,
    onDelta: (delta: string) => void
  ): Promise<ProviderChatOutput> {
    this.ensureConfigured();

    const modelId = input.modelId || this.defaultModelId;
    const messages = [
      { role: 'system', content: input.systemPrompt },
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      `${this.baseUrl}/chat/completions`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.apiKey}`
        },
        body: JSON.stringify({
          model: modelId,
          messages,
          stream: true
        })
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    const text = await this.readSseStream(
      response,
      (payloadJson) => {
        try {
          const parsed = JSON.parse(payloadJson) as CompatibleStreamChunk;
          return parsed.choices?.[0]?.delta?.content ?? null;
        } catch {
          return null;
        }
      },
      onDelta
    );

    return {
      text,
      modelId,
      providerId: this.providerId
    };
  }
}
