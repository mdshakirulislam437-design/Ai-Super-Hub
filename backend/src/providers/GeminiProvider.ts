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
  type ProviderImageBatchOutput,
  type ProviderImageEditInput,
  type ProviderImageGenerateInput,
  type ProviderImageOutput,
  type ProviderImageVariationsInput
} from './AIProvider.interface.ts';

interface GeminiCandidatePart {
  text?: string;
  inlineData?: {
    mimeType?: string;
    data?: string;
  };
}

interface GeminiGenerateContentResponse {
  candidates?: Array<{
    content?: {
      parts?: GeminiCandidatePart[];
    };
  }>;
}

interface GeminiImagenPredictResponse {
  predictions?: Array<{
    bytesBase64Encoded?: string;
    mimeType?: string;
  }>;
}

export class GeminiProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'Gemini';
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
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Low-latency multimodal model ideal for everyday chat, translation, and quick answers.',
      categoryId: 'fast',
      capabilities: ['CHAT', 'FAST', 'CODING', 'MULTILINGUAL', 'IMAGE_INPUT', 'STREAMING'],
      supportsStreaming: true
    },
    {
      id: 'gemini-2.5-pro',
      displayName: 'Gemini 2.5 Pro',
      description: 'High-capability reasoning, coding, and deep research model for complex tasks.',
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
        'https://generativelanguage.googleapis.com/v1beta/models',
        {
          method: 'GET',
          headers: {
            'x-goog-api-key': this.apiKey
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

  private buildPayload(input: ProviderChatInput) {
    return {
      systemInstruction: {
        parts: [{ text: input.systemPrompt }]
      },
      contents: [
        ...input.context.map((msg) => ({
          role: msg.role === 'assistant' ? 'model' : 'user',
          parts: [{ text: msg.content }]
        })),
        {
          role: 'user',
          parts: [{ text: input.userMessage }]
        }
      ]
    };
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    this.ensureConfigured();

    const modelId = input.modelId || 'gemini-2.5-flash';
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:generateContent`;

    const response = await this.fetchWithTimeout(
      endpoint,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': this.apiKey
        },
        body: JSON.stringify(this.buildPayload(input))
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: GeminiGenerateContentResponse;
    try {
      data = (await response.json()) as GeminiGenerateContentResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini returned unreadable JSON.');
    }

    const parts = data.candidates?.[0]?.content?.parts ?? [];
    const text = parts
      .map((p) => p.text ?? '')
      .join('')
      .trim();

    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Gemini returned an empty response.');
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

    const modelId = input.modelId || 'gemini-2.5-flash';
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:streamGenerateContent?alt=sse`;

    const response = await this.fetchWithTimeout(
      endpoint,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': this.apiKey
        },
        body: JSON.stringify(this.buildPayload(input))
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
          const parsed = JSON.parse(payloadJson) as GeminiGenerateContentResponse;
          const parts = parsed.candidates?.[0]?.content?.parts ?? [];
          return parts.map((p) => p.text ?? '').join('');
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
      supportsBackgroundRemove: false,
      supportsUpscale: false,
      supportsNegativePrompt: true,
      maxBatchSize: 4,
      generationModels: ['imagen-3.0-generate-002', 'gemini-2.5-flash-image'],
      analysisModels: ['gemini-2.5-flash', 'gemini-2.5-pro'],
      editingModels: ['gemini-2.5-flash-image'],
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
      supportedSizes: ['auto', '1024x1024', '1344x768', '768x1344', '1024x1344', '1280x896'],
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

  private mapGeminiAspectRatio(ratio: ImageAspectRatioId): string {
    switch (ratio) {
      case 'portrait':
      case '9:16':
        return '9:16';
      case '4:5':
        return '3:4';
      case 'landscape':
      case '16:9':
        return '16:9';
      case '3:2':
        return '4:3';
      case 'original':
      case 'square':
      case '1:1':
      default:
        return '1:1';
    }
  }

  override async generateImage(input: ProviderImageGenerateInput): Promise<ProviderImageOutput> {
    const batch = await this.generateImagesBatch({ ...input, count: 1 });
    return batch.items[0]!;
  }

  override async generateImagesBatch(input: ProviderImageGenerateInput): Promise<ProviderImageBatchOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'imagen-3.0-generate-002';
    const aspectRatio = this.mapGeminiAspectRatio(input.aspectRatio);
    const count = Math.min(4, Math.max(1, input.count ?? 1));
    const negClause = input.negativePrompt ? ` Avoid: ${input.negativePrompt}.` : '';
    const sizeClause = input.size ? ` Target framing/resolution: ${input.size}.` : '';
    const styledPrompt = `${input.prompt}. Style: ${input.style.replace(/_/g, ' ')}. Quality: ${input.quality}.${sizeClause}${negClause}`;

    if (modelId.startsWith('imagen-')) {
      const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:predict`;
      const response = await this.fetchWithTimeout(
        endpoint,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'x-goog-api-key': this.apiKey
          },
          body: JSON.stringify({
            instances: [{ prompt: styledPrompt }],
            parameters: {
              sampleCount: count,
              aspectRatio,
              ...(input.negativePrompt ? { negativePrompt: input.negativePrompt } : {})
            }
          })
        },
        input.timeoutMs,
        input.abortSignal
      );
      if (!response.ok) {
        throw this.mapUpstreamHttpError(response.status);
      }
      let data: GeminiImagenPredictResponse;
      try {
        data = (await response.json()) as GeminiImagenPredictResponse;
      } catch {
        throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini Imagen returned unreadable JSON.');
      }
      const predictions = (data.predictions ?? []).filter((p) => Boolean(p?.bytesBase64Encoded));
      if (predictions.length === 0) {
        throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Gemini Imagen returned no image output.');
      }
      this.recordHealthStatus('CONNECTED');
      return {
        providerId: this.providerId,
        modelId,
        items: predictions.map((prediction) => ({
          imageBase64: prediction.bytesBase64Encoded!,
          mimeType: prediction.mimeType || 'image/png',
          modelId,
          providerId: this.providerId
        }))
      };
    }

    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:generateContent`;
    const items: ProviderImageOutput[] = [];
    for (let i = 0; i < count; i++) {
      const response = await this.fetchWithTimeout(
        endpoint,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'x-goog-api-key': this.apiKey
          },
          body: JSON.stringify({
            contents: [{ role: 'user', parts: [{ text: styledPrompt }] }],
            generationConfig: {
              responseModalities: ['TEXT', 'IMAGE'],
              imageConfig: { aspectRatio }
            }
          })
        },
        input.timeoutMs,
        input.abortSignal
      );
      if (!response.ok) {
        throw this.mapUpstreamHttpError(response.status);
      }
      let data: GeminiGenerateContentResponse;
      try {
        data = (await response.json()) as GeminiGenerateContentResponse;
      } catch {
        throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini returned unreadable JSON.');
      }
      const imagePart = (data.candidates?.[0]?.content?.parts ?? []).find(
        (part) => part.inlineData?.data
      );
      if (!imagePart?.inlineData?.data) {
        throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Gemini returned no generated image data.');
      }
      items.push({
        imageBase64: imagePart.inlineData.data,
        mimeType: imagePart.inlineData.mimeType || 'image/png',
        modelId,
        providerId: this.providerId
      });
    }
    this.recordHealthStatus('CONNECTED');
    return { providerId: this.providerId, modelId, items };
  }

  override async analyzeImage(input: ProviderImageAnalyzeInput): Promise<ProviderImageAnalyzeOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gemini-2.5-flash';
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:generateContent`;

    const contents: Array<{ role: string; parts: Array<Record<string, unknown>> }> = [];
    if (input.followUpContext.length === 0) {
      contents.push({
        role: 'user',
        parts: [
          {
            inline_data: {
              mime_type: input.mimeType,
              data: input.imageBase64
            }
          },
          { text: input.prompt }
        ]
      });
    } else {
      const firstTurn = input.followUpContext[0]!;
      contents.push({
        role: 'user',
        parts: [
          {
            inline_data: {
              mime_type: input.mimeType,
              data: input.imageBase64
            }
          },
          { text: firstTurn.question }
        ]
      });
      contents.push({ role: 'model', parts: [{ text: firstTurn.answer }] });
      for (const turn of input.followUpContext.slice(1)) {
        contents.push({ role: 'user', parts: [{ text: turn.question }] });
        contents.push({ role: 'model', parts: [{ text: turn.answer }] });
      }
      contents.push({ role: 'user', parts: [{ text: input.prompt }] });
    }

    const response = await this.fetchWithTimeout(
      endpoint,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': this.apiKey
        },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: input.systemPrompt }] },
          contents
        })
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: GeminiGenerateContentResponse;
    try {
      data = (await response.json()) as GeminiGenerateContentResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini returned unreadable JSON.');
    }

    const text = (data.candidates?.[0]?.content?.parts ?? [])
      .map((p) => p.text ?? '')
      .join('')
      .trim();
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Gemini returned an empty vision analysis.');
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
    const modelId = input.modelId || 'gemini-2.5-flash-image';
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelId)}:generateContent`;
    const aspectRatio = this.mapGeminiAspectRatio(input.aspectRatio);
    const modePrefix =
      input.mode === 'image_to_image'
        ? 'Generate a creative image-to-image transformation preserving core composition.'
        : 'Edit the provided image according to these instructions.';
    const strengthClause =
      input.strength !== undefined
        ? ` Transformation intensity: ${Math.round(input.strength * 100)}%.`
        : '';
    const styleClause = input.style ? ` Target style: ${input.style.replace(/_/g, ' ')}.` : '';
    const editModeClause = input.editMode ? ` Operation: ${input.editMode.replace(/_/g, ' ')}.` : '';
    const fullPrompt = `${modePrefix}${editModeClause} ${input.prompt}${styleClause}${strengthClause}`;

    const response = await this.fetchWithTimeout(
      endpoint,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': this.apiKey
        },
        body: JSON.stringify({
          contents: [
            {
              role: 'user',
              parts: [
                {
                  inline_data: {
                    mime_type: input.mimeType,
                    data: input.imageBase64
                  }
                },
                { text: fullPrompt }
              ]
            }
          ],
          generationConfig: {
            responseModalities: ['TEXT', 'IMAGE'],
            imageConfig: { aspectRatio }
          }
        })
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!response.ok) {
      throw this.mapUpstreamHttpError(response.status);
    }

    let data: GeminiGenerateContentResponse;
    try {
      data = (await response.json()) as GeminiGenerateContentResponse;
    } catch {
      throw new AppHttpError(502, 'INVALID_PROVIDER_RESPONSE', 'Gemini returned unreadable JSON.');
    }

    const imagePart = (data.candidates?.[0]?.content?.parts ?? []).find(
      (part) => part.inlineData?.data
    );
    if (!imagePart?.inlineData?.data) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'Gemini returned no edited image data.');
    }

    this.recordHealthStatus('CONNECTED');
    return {
      imageBase64: imagePart.inlineData.data,
      mimeType: imagePart.inlineData.mimeType || 'image/png',
      modelId,
      providerId: this.providerId
    };
  }

  override async generateVariations(
    input: ProviderImageVariationsInput
  ): Promise<ProviderImageBatchOutput> {
    this.ensureConfigured();
    const modelId = input.modelId || 'gemini-2.5-flash-image';
    const items: ProviderImageOutput[] = [];
    const baseInstruction =
      input.prompt ||
      `Create a distinct ${input.variationType} variation of this image while preserving the primary visual concept.`;
    const styleClause = input.style ? ` Style: ${input.style.replace(/_/g, ' ')}.` : '';

    for (let i = 0; i < input.count; i++) {
      const variant = await this.editImage({
        modelId,
        prompt: `${baseInstruction}${styleClause} Variation #${i + 1}.`,
        imageBase64: input.imageBase64,
        mimeType: input.mimeType,
        mode: 'image_to_image',
        editMode: `variation_${input.variationType}`,
        style: input.style,
        aspectRatio: 'square',
        timeoutMs: input.timeoutMs,
        abortSignal: input.abortSignal
      });
      items.push(variant);
    }

    return {
      providerId: this.providerId,
      modelId,
      items
    };
  }
}
