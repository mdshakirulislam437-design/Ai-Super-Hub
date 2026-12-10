import type {
  ImageAspectRatioId,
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
  type ProviderImageAnalyzeOutput,
  type ProviderImageBackgroundRemoveInput,
  type ProviderImageBatchOutput,
  type ProviderImageEditInput,
  type ProviderImageGenerateInput,
  type ProviderImageOutput,
  type ProviderImageVariationsInput
} from './AIProvider.interface.ts';

interface OpenAIChatCompletionResponse {
  choices?: Array<{
    message?: {
      content?: string | null;
    };
  }>;
}

interface OpenAIChatStreamChunk {
  choices?: Array<{
    delta?: {
      content?: string | null;
    };
  }>;
}

interface OpenAIImageApiResponse {
  data?: Array<{
    b64_json?: string;
    revised_prompt?: string;
  }>;
}

export class OpenAIProvider extends BaseAIProvider {
  readonly providerId = 'openai' as const;
  readonly displayName = 'OpenAI';
  readonly capabilities: ProviderCapability[] = [
    'CHAT',
    'FAST',
    'ADVANCED',
    'REASONING',
    'CODING',
    'MULTILINGUAL',
    'IMAGE_INPUT',
    'STREAMING'
  ];

  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gpt-4o-mini',
      displayName: 'GPT-4o mini',
      description: 'Fast, cost-efficient GPT model for everyday chat, coding helpers, and translation.',
      categoryId: 'fast',
      capabilities: ['CHAT', 'FAST', 'CODING', 'MULTILINGUAL', 'IMAGE_INPUT', 'STREAMING'],
      supportsStreaming: true
    },
    {
      id: 'gpt-4o',
      displayName: 'GPT-4o',
      description: 'Flagship multimodal OpenAI model for complex synthesis, coding, and vision tasks.',
      categoryId: 'advanced',
      capabilities: ['CHAT', 'ADVANCED', 'CODING', 'MULTILINGUAL', 'IMAGE_INPUT', 'STREAMING'],
      supportsStreaming: true
    },
    {
      id: 'o3-mini',
      displayName: 'o3-mini',
      description: 'Structured step-by-step reasoning model optimized for math, science, and engineering.',
      categoryId: 'reasoning',
      capabilities: ['CHAT', 'REASONING', 'CODING', 'MULTILINGUAL'],
      supportsStreaming: false
    }
  ];

  override async probeConnection(timeoutMs = 8000): Promise<ProviderHealthStatus> {
    if (!this.isConfigured()) {
      this.recordHealthStatus('CONFIGURATION_REQUIRED');
      return 'CONFIGURATION_REQUIRED';
    }
    try {
      const response = await this.fetchWithTimeout(
        'https://api.openai.com/v1/models',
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

    const modelId = input.modelId || 'gpt-4o-mini';
    const messages = [
      { role: 'system', content: input.systemPrompt },
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/chat/completions',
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

    let data: OpenAIChatCompletionResponse;
    try {
      data = (await response.json()) as OpenAIChatCompletionResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'OpenAI returned unreadable JSON.');
    }

    const text = data.choices?.[0]?.message?.content?.trim() ?? '';
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'OpenAI returned an empty response.');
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
    const modelId = input.modelId || 'gpt-4o-mini';
    const modelMeta = this.catalogModels.find((m) => m.id === modelId);
    if (modelMeta && !modelMeta.supportsStreaming) {
      return super.generateChatStream(input, onDelta);
    }

    const messages = [
      { role: 'system', content: input.systemPrompt },
      ...input.context.map((m) => ({ role: m.role, content: m.content })),
      { role: 'user', content: input.userMessage }
    ];

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/chat/completions',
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
          const parsed = JSON.parse(payloadJson) as OpenAIChatStreamChunk;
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

  override getImageCapabilities(): ProviderImageCapabilities {
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: this.isConfigured(),
      configurationStatus: this.getConfigurationStatus(),
      supportsGeneration: true,
      supportsAnalysis: true,
      supportsEditing: true,
      supportsImageToImage: true,
      supportsVariations: true,
      supportsBackgroundRemove: true,
      supportsUpscale: false,
      supportsNegativePrompt: false,
      maxBatchSize: 4,
      generationModels: ['gpt-image-1', 'dall-e-3'],
      analysisModels: ['gpt-4o-mini', 'gpt-4o'],
      editingModels: ['gpt-image-1'],
      supportedStyles: [
        'realistic',
        'cinematic',
        'photography',
        'illustration',
        'anime',
        'watercolor',
        'oil_painting',
        'digital_art',
        '3d',
        'minimalist',
        'cartoon',
        'poster',
        'logo_concept',
        'product_photography',
        'nature',
        'documentary',
        'artistic'
      ],
      supportedAspectRatios: ['square', 'portrait', 'landscape', '1:1', '16:9', '9:16', '4:5', '3:2', 'original'],
      supportedQualities: ['standard', 'high'],
      supportedSizes: ['auto', '1024x1024', '1024x1536', '1536x1024', '1024x1792', '1792x1024'],
      supportedEditModes: [
        'change_background',
        'improve_lighting',
        'convert_illustration',
        'painting_style',
        'remove_replace_objects',
        'remove_object',
        'inpaint_replace',
        'outpaint_extend',
        'change_style',
        'enhance',
        'modify_colors',
        'creative_variation'
      ],
      supportedVisionTasks: ['describe', 'objects', 'text_ocr', 'vqa']
    };
  }

  private mapOpenAIImageSize(
    modelId: string,
    ratio: ImageAspectRatioId,
    explicitSize?: string
  ): string {
    if (explicitSize && explicitSize !== 'auto') {
      if (modelId === 'dall-e-3') {
        if (explicitSize === '1024x1792' || explicitSize === '1792x1024' || explicitSize === '1024x1024') {
          return explicitSize;
        }
      } else if (explicitSize === '1024x1536' || explicitSize === '1536x1024' || explicitSize === '1024x1024') {
        return explicitSize;
      }
    }
    const isPortrait = ratio === 'portrait' || ratio === '9:16' || ratio === '4:5';
    const isLandscape = ratio === 'landscape' || ratio === '16:9' || ratio === '3:2';
    if (modelId === 'dall-e-3') {
      return isPortrait ? '1024x1792' : isLandscape ? '1792x1024' : '1024x1024';
    }
    return isPortrait ? '1024x1536' : isLandscape ? '1536x1024' : '1024x1024';
  }

  override async generateImage(input: ProviderImageGenerateInput): Promise<ProviderImageOutput> {
    const batch = await this.generateImagesBatch({ ...input, count: 1 });
    return batch.items[0]!;
  }

  override async generateImagesBatch(input: ProviderImageGenerateInput): Promise<ProviderImageBatchOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gpt-image-1';
    const count = modelId === 'dall-e-3' ? 1 : Math.min(4, Math.max(1, input.count ?? 1));
    const size = this.mapOpenAIImageSize(modelId, input.aspectRatio, input.size);
    const styledPrompt = `${input.prompt}. Visual style: ${input.style.replace(/_/g, ' ')}.`;

    const payload: Record<string, unknown> = {
      model: modelId,
      prompt: styledPrompt,
      n: count,
      size
    };

    if (modelId === 'dall-e-3') {
      payload.response_format = 'b64_json';
      payload.quality = input.quality === 'high' ? 'hd' : 'standard';
    } else {
      payload.quality = input.quality === 'high' ? 'high' : 'medium';
    }

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/images/generations',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.apiKey}`
        },
        body: JSON.stringify(payload)
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: OpenAIImageApiResponse;
    try {
      data = (await response.json()) as OpenAIImageApiResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'OpenAI returned unreadable JSON.');
    }

    const items = (data.data ?? []).filter((d) => Boolean(d?.b64_json));
    if (items.length === 0) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'OpenAI returned no generated image data.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      providerId: this.providerId,
      modelId,
      items: items.map((item) => ({
        imageBase64: item.b64_json!,
        mimeType: 'image/png',
        modelId,
        providerId: this.providerId,
        revisedPrompt: item.revised_prompt
      }))
    };
  }

  override async analyzeImage(input: ProviderImageAnalyzeInput): Promise<ProviderImageAnalyzeOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gpt-4o-mini';
    const imageUrl = `data:${input.mimeType};base64,${input.imageBase64}`;

    const messages: Array<{ role: string; content: unknown }> = [
      { role: 'system', content: input.systemPrompt }
    ];

    if (input.followUpContext.length === 0) {
      messages.push({
        role: 'user',
        content: [
          { type: 'text', text: input.prompt },
          { type: 'image_url', image_url: { url: imageUrl } }
        ]
      });
    } else {
      const first = input.followUpContext[0]!;
      messages.push({
        role: 'user',
        content: [
          { type: 'text', text: first.question },
          { type: 'image_url', image_url: { url: imageUrl } }
        ]
      });
      messages.push({ role: 'assistant', content: first.answer });
      for (const turn of input.followUpContext.slice(1)) {
        messages.push({ role: 'user', content: turn.question });
        messages.push({ role: 'assistant', content: turn.answer });
      }
      messages.push({ role: 'user', content: input.prompt });
    }

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/chat/completions',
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

    let data: OpenAIChatCompletionResponse;
    try {
      data = (await response.json()) as OpenAIChatCompletionResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'OpenAI returned unreadable JSON.');
    }

    const text = data.choices?.[0]?.message?.content?.trim() ?? '';
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'OpenAI returned an empty vision analysis.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      analysis: text,
      modelId,
      providerId: this.providerId
    };
  }

  override async editImage(input: ProviderImageEditInput): Promise<ProviderImageOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gpt-image-1';
    if (modelId === 'dall-e-3') {
      throw new AppHttpError(
        400,
        'UNSUPPORTED_CAPABILITY',
        'DALL-E 3 does not support image editing. Use gpt-image-1 instead.'
      );
    }

    const size = this.mapOpenAIImageSize(modelId, input.aspectRatio);
    const ext = input.mimeType === 'image/png' ? 'png' : input.mimeType === 'image/webp' ? 'webp' : 'jpg';
    const binary = Buffer.from(input.imageBase64, 'base64');
    const styleClause = input.style ? ` Style: ${input.style.replace(/_/g, ' ')}.` : '';
    const strengthClause =
      input.strength !== undefined ? ` Strength: ${Math.round(input.strength * 100)}%.` : '';
    const fullPrompt = `${input.prompt}${styleClause}${strengthClause}`;

    const form = new FormData();
    form.append('model', modelId);
    form.append('prompt', fullPrompt);
    form.append('size', size);
    form.append('image', new Blob([binary], { type: input.mimeType }), `source.${ext}`);

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/images/edits',
      {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.apiKey}`
        },
        body: form
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: OpenAIImageApiResponse;
    try {
      data = (await response.json()) as OpenAIImageApiResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'OpenAI returned unreadable JSON.');
    }

    const item = data.data?.[0];
    if (!item?.b64_json) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'OpenAI returned no edited image data.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      imageBase64: item.b64_json,
      mimeType: 'image/png',
      modelId,
      providerId: this.providerId,
      revisedPrompt: item.revised_prompt
    };
  }

  override async generateVariations(
    input: ProviderImageVariationsInput
  ): Promise<ProviderImageBatchOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gpt-image-1';
    const ext = input.mimeType === 'image/png' ? 'png' : input.mimeType === 'image/webp' ? 'webp' : 'jpg';
    const binary = Buffer.from(input.imageBase64, 'base64');
    const styleClause = input.style ? ` Style: ${input.style.replace(/_/g, ' ')}.` : '';
    const prompt =
      input.prompt ||
      `Generate ${input.variationType} variations of this image keeping the core idea recognizable.${styleClause}`;

    const form = new FormData();
    form.append('model', modelId);
    form.append('prompt', prompt);
    form.append('n', String(input.count));
    form.append('image', new Blob([binary], { type: input.mimeType }), `source.${ext}`);

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/images/edits',
      {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.apiKey}`
        },
        body: form
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: OpenAIImageApiResponse;
    try {
      data = (await response.json()) as OpenAIImageApiResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'OpenAI returned unreadable JSON.');
    }

    const items = (data.data ?? []).filter((d) => Boolean(d?.b64_json));
    if (items.length === 0) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'OpenAI returned no variation images.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      providerId: this.providerId,
      modelId,
      items: items.map((item) => ({
        imageBase64: item.b64_json!,
        mimeType: 'image/png',
        modelId,
        providerId: this.providerId,
        revisedPrompt: item.revised_prompt
      }))
    };
  }

  override async removeBackground(
    input: ProviderImageBackgroundRemoveInput
  ): Promise<ProviderImageOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gpt-image-1';
    if (modelId === 'dall-e-3') {
      throw new AppHttpError(400, 'UNSUPPORTED_CAPABILITY', 'DALL-E 3 does not support background removal.');
    }
    const ext = input.mimeType === 'image/png' ? 'png' : input.mimeType === 'image/webp' ? 'webp' : 'jpg';
    const binary = Buffer.from(input.imageBase64, 'base64');

    const form = new FormData();
    form.append('model', modelId);
    form.append(
      'prompt',
      'Isolate the foreground subject cleanly and remove the entire background to pure alpha transparency.'
    );
    form.append('background', 'transparent');
    form.append('output_format', input.outputFormat);
    form.append('image', new Blob([binary], { type: input.mimeType }), `source.${ext}`);

    const response = await this.fetchWithTimeout(
      'https://api.openai.com/v1/images/edits',
      {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.apiKey}`
        },
        body: form
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: OpenAIImageApiResponse;
    try {
      data = (await response.json()) as OpenAIImageApiResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'OpenAI returned unreadable JSON.');
    }

    const item = data.data?.[0];
    if (!item?.b64_json) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'OpenAI returned no transparent image output.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      imageBase64: item.b64_json,
      mimeType: input.outputFormat === 'webp' ? 'image/webp' : 'image/png',
      modelId,
      providerId: this.providerId,
      hasTransparency: true
    };
  }
}
