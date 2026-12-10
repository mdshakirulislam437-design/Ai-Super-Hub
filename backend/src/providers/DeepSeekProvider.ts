import type {
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderHealthStatus,
  ProviderModelDescriptor
} from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { BaseAIProvider } from './AIProvider.interface.ts';

interface DeepSeekChatResponse {
  choices?: Array<{
    message?: {
      content?: string | null;
    };
  }>;
}

interface DeepSeekStreamChunk {
  choices?: Array<{
    delta?: {
      content?: string | null;
    };
  }>;
}

export class DeepSeekProvider extends BaseAIProvider {
  readonly providerId = 'deepseek' as const;
  readonly displayName = 'DeepSeek';
  readonly capabilities: ProviderCapability[] = [
    'CHAT',
    'FAST',
    'REASONING',
    'CODING',
    'MULTILINGUAL',
    'STREAMING'
  ];

  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'deepseek-chat',
      displayName: 'DeepSeek Chat',
      description: 'General-purpose conversational and coding model with strong multilingual fluency.',
      categoryId: 'general',
      capabilities: ['CHAT', 'FAST', 'CODING', 'MULTILINGUAL', 'STREAMING'],
      supportsStreaming: true
    },
    {
      id: 'deepseek-reasoner',
      displayName: 'DeepSeek Reasoner',
      description: 'Dedicated chain-of-thought reasoning model for algorithms, math, and debugging.',
      categoryId: 'reasoning',
      capabilities: ['CHAT', 'REASONING', 'CODING', 'MULTILINGUAL', 'STREAMING'],
      supportsStreaming: true
    }
  ];

  override async probeConnection(timeoutMs = 8000): Promise<ProviderHealthStatus> {
    if (!this.isConfigured()) {
      this.recordHealthStatus('CONFIGURATION_REQUIRED');
      return 'CONFIGURATION_REQUIRED';
    }
    try {
      const response = await this.fetchWithTimeout(
        'https://api.deepseek.com/models',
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

    const modelId = input.modelId || 'deepseek-chat';
    const messages = [
      { role: 'system', content: input.systemPrompt },
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      'https://api.deepseek.com/chat/completions',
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

    let data: DeepSeekChatResponse;
    try {
      data = (await response.json()) as DeepSeekChatResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'DeepSeek returned unreadable JSON.');
    }

    const text = data.choices?.[0]?.message?.content?.trim() ?? '';
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'DeepSeek returned an empty response.');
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

    const modelId = input.modelId || 'deepseek-chat';
    const messages = [
      { role: 'system', content: input.systemPrompt },
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      'https://api.deepseek.com/chat/completions',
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
          const parsed = JSON.parse(payloadJson) as DeepSeekStreamChunk;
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
