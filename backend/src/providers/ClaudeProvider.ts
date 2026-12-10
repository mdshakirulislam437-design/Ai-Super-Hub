import type {
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderHealthStatus,
  ProviderImageCapabilities,
  ProviderModelDescriptor
} from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  BaseAIProvider,
  type ProviderImageAnalyzeInput,
  type ProviderImageAnalyzeOutput
} from './AIProvider.interface.ts';

interface AnthropicMessagesResponse {
  content?: Array<{
    type?: string;
    text?: string;
  }>;
}

interface AnthropicStreamEvent {
  type?: string;
  delta?: {
    type?: string;
    text?: string;
  };
}

export class ClaudeProvider extends BaseAIProvider {
  readonly providerId = 'claude' as const;
  readonly displayName = 'Claude';
  readonly capabilities: ProviderCapability[] = [
    'CHAT',
    'FAST',
    'ADVANCED',
    'REASONING',
    'RESEARCH',
    'CODING',
    'MULTILINGUAL',
    'IMAGE_INPUT',
    'STREAMING'
  ];

  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'claude-3-5-haiku-latest',
      displayName: 'Claude 3.5 Haiku',
      description: 'Fast, crisp Anthropic model suited for responsive chat and structured drafts.',
      categoryId: 'fast',
      capabilities: ['CHAT', 'FAST', 'CODING', 'MULTILINGUAL', 'STREAMING'],
      supportsStreaming: true
    },
    {
      id: 'claude-sonnet-4-20250514',
      displayName: 'Claude Sonnet 4',
      description: 'Balanced frontier model for architecture, coding, and thorough research writing.',
      categoryId: 'advanced',
      capabilities: ['CHAT', 'ADVANCED', 'REASONING', 'RESEARCH', 'CODING', 'MULTILINGUAL', 'IMAGE_INPUT', 'STREAMING'],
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
        'https://api.anthropic.com/v1/models',
        {
          method: 'GET',
          headers: {
            'x-api-key': this.apiKey,
            'anthropic-version': '2023-06-01'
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

    const modelId = input.modelId || 'claude-3-5-haiku-latest';
    const messages = [
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      'https://api.anthropic.com/v1/messages',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-api-key': this.apiKey,
          'anthropic-version': '2023-06-01'
        },
        body: JSON.stringify({
          model: modelId,
          max_tokens: 2048,
          system: input.systemPrompt,
          messages
        })
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: AnthropicMessagesResponse;
    try {
      data = (await response.json()) as AnthropicMessagesResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Claude returned unreadable JSON.');
    }

    const text = (data.content ?? [])
      .filter((block) => block.type === 'text' && typeof block.text === 'string')
      .map((block) => block.text ?? '')
      .join('')
      .trim();

    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Claude returned an empty response.');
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

    const modelId = input.modelId || 'claude-3-5-haiku-latest';
    const messages = [
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      'https://api.anthropic.com/v1/messages',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-api-key': this.apiKey,
          'anthropic-version': '2023-06-01'
        },
        body: JSON.stringify({
          model: modelId,
          max_tokens: 2048,
          system: input.systemPrompt,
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
          const parsed = JSON.parse(payloadJson) as AnthropicStreamEvent;
          if (parsed.type === 'content_block_delta' && parsed.delta?.type === 'text_delta') {
            return parsed.delta.text ?? null;
          }
          return null;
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

  override getImageCapabilities(): ProviderImageCapabilities {
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: this.isConfigured(),
      configurationStatus: this.getConfigurationStatus(),
      supportsGeneration: false,
      supportsAnalysis: true,
      supportsEditing: false,
      supportsImageToImage: false,
      generationModels: [],
      analysisModels: ['claude-sonnet-4-20250514'],
      editingModels: [],
      supportedStyles: [],
      supportedAspectRatios: [],
      supportedQualities: [],
      supportedEditModes: [],
      supportedVisionTasks: ['describe', 'objects', 'text_ocr', 'vqa']
    };
  }

  override async analyzeImage(input: ProviderImageAnalyzeInput): Promise<ProviderImageAnalyzeOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'claude-sonnet-4-20250514';

    const imageBlock = {
      type: 'image',
      source: {
        type: 'base64',
        media_type: input.mimeType,
        data: input.imageBase64
      }
    };

    const messages: Array<{ role: string; content: unknown }> = [];
    if (input.followUpContext.length === 0) {
      messages.push({
        role: 'user',
        content: [imageBlock, { type: 'text', text: input.prompt }]
      });
    } else {
      const first = input.followUpContext[0]!;
      messages.push({
        role: 'user',
        content: [imageBlock, { type: 'text', text: first.question }]
      });
      messages.push({ role: 'assistant', content: first.answer });
      for (const turn of input.followUpContext.slice(1)) {
        messages.push({ role: 'user', content: turn.question });
        messages.push({ role: 'assistant', content: turn.answer });
      }
      messages.push({ role: 'user', content: input.prompt });
    }

    const response = await this.fetchWithTimeout(
      'https://api.anthropic.com/v1/messages',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-api-key': this.apiKey,
          'anthropic-version': '2023-06-01'
        },
        body: JSON.stringify({
          model: modelId,
          max_tokens: 2048,
          system: input.systemPrompt,
          messages
        })
      },
      input.timeoutMs
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: AnthropicMessagesResponse;
    try {
      data = (await response.json()) as AnthropicMessagesResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Claude returned unreadable JSON.');
    }

    const text = (data.content ?? [])
      .filter((block) => block.type === 'text' && typeof block.text === 'string')
      .map((block) => block.text ?? '')
      .join('')
      .trim();

    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Claude returned an empty vision analysis.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      analysis: text,
      modelId,
      providerId: this.providerId
    };
  }
}
