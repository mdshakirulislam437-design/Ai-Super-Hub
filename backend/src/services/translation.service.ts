import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AudioTtsProviderAdapter } from '../providers/AudioTtsProvider.adapter.ts';
import type { SpeechToTextProvider } from '../providers/SpeechToTextProvider.adapter.ts';
import type { AuthenticatedUser, ProviderId, RequestedProviderId } from '../types/api.types.ts';
import type {
  DictionaryLookupResponse,
  TranslateDocumentResponse,
  TranslateImageResponse,
  TranslateTextResponse,
  TranslationCapabilitiesResponse,
  TranslationHistoryItemDto,
  TranslationTone,
  TranslationVocabularyItemDto
} from '../types/translation.types.ts';
import {
  MAX_TRANSLATION_DOCUMENT_CHARS,
  resolveLanguageDisplayName,
  TRANSLATION_SUPPORTED_TONES,
  type ValidatedDictionaryLookupInput,
  type ValidatedTranslateDocumentInput,
  type ValidatedTranslateImageInput,
  type ValidatedTranslateTextInput
} from '../utils/translationValidation.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from '../utils/validation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { TranslationStore } from './translation.store.ts';

const MACHINE_TRANSLATION_LABEL = 'AI Machine Translation';
const MACHINE_TRANSLATION_DISCLAIMER =
  'AI-generated machine translation. Do not treat as legally certified or human-verified; review critical names, numbers, and legal/medical details.';

export class TranslationService {
  private readonly providers: AIProvider[];
  private readonly sttProviders: SpeechToTextProvider[];
  private readonly audioAdapters: AudioTtsProviderAdapter[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: TranslationStore;
  private readonly router: AiRouterService;

  constructor(
    providers: AIProvider[],
    sttProviders: SpeechToTextProvider[],
    audioAdapters: AudioTtsProviderAdapter[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: TranslationStore
  ) {
    this.providers = providers;
    this.sttProviders = sttProviders;
    this.audioAdapters = audioAdapters;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): TranslationCapabilitiesResponse {
    const translationAvailable = this.providers.some((p) => p.isConfigured());
    const ocrAvailable = this.providers.some(
      (p) => p.isConfigured() && p.getImageCapabilities().supportsAnalysis
    );
    const sttAvailable = this.sttProviders.some((p) => p.isConfigured());
    const ttsAvailable = this.audioAdapters.some((p) => p.isConfigured());

    const languages = translationAvailable
      ? SUPPORTED_LANGUAGES.filter((l) => l.code !== 'auto').map((l) => ({
          code: l.code,
          englishName: l.englishName,
          nativeName: l.nativeName
        }))
      : [];

    const missingParts: string[] = [];
    if (!translationAvailable) missingParts.push('AI text translation provider key');
    if (!ocrAvailable) missingParts.push('vision-capable OCR provider');
    if (!sttAvailable) missingParts.push('backend Whisper/STT key (on-device SpeechRecognizer may still work if supported by Android)');
    if (!ttsAvailable) missingParts.push('backend TTS audio provider (Android TextToSpeech may still work offline)');

    return {
      success: true,
      translationAvailable,
      ocrAvailable,
      sttAvailable,
      ttsAvailable,
      maxDocumentChars: MAX_TRANSLATION_DOCUMENT_CHARS,
      maxImageUploadBytes: this.env.maxImageUploadBytes,
      supportedTones: [...TRANSLATION_SUPPORTED_TONES],
      supportedDocumentTypes: ['pdf', 'docx', 'txt'],
      supportedLanguages: languages,
      machineTranslationDisclaimer: MACHINE_TRANSLATION_DISCLAIMER,
      limitationsNote:
        missingParts.length === 0
          ? 'All translation, OCR, speech-to-text, and voice synthesis providers are connected on the backend.'
          : `Unavailable on backend: ${missingParts.join('; ')}.`
    };
  }

  async translateText(
    input: ValidatedTranslateTextInput,
    user: AuthenticatedUser
  ): Promise<TranslateTextResponse> {
    const targetName = resolveLanguageDisplayName(input.targetLanguage);
    const sourceInstruction =
      input.sourceLanguage === 'auto'
        ? 'Automatically detect the source language accurately.'
        : `Treat the source language as ${resolveLanguageDisplayName(input.sourceLanguage)} (${input.sourceLanguage}).`;

    const systemPrompt = [
      'You are a precision multilingual translation engine.',
      'Return ONLY valid JSON matching: {"detectedSourceLanguage": string, "detectedSourceLanguageName": string, "translatedText": string, "alternatives": string[], "notes": string}.',
      'Translate faithfully without altering meaning, inventing facts, or dropping numbers, proper names, dates, currency, or URLs.',
      'Preserve paragraph breaks, bullet/numbered lists, and markdown formatting verbatim.',
      `Apply tone: ${this.toneInstruction(input.tone)}.`,
      'Provide up to 2 short natural alternative phrasings in "alternatives" when appropriate.'
    ].join('\n');

    const userPrompt = [
      sourceInstruction,
      `Target language: ${targetName} (${input.targetLanguage}).`,
      'Source text to translate:',
      '<<<SOURCE_TEXT>>>',
      input.text,
      '<<<END_SOURCE_TEXT>>>'
    ].join('\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.targetLanguage,
      user,
      systemPrompt,
      userPrompt
    );

    const translatedText = this.asString(ai.json.translatedText);
    if (!translatedText) {
      throw new AppHttpError(502, 'EMPTY_TRANSLATION', 'Translation provider returned empty text.');
    }

    const detectedCode =
      this.asString(ai.json.detectedSourceLanguage) ||
      (input.sourceLanguage === 'auto' ? 'unknown' : input.sourceLanguage);
    const detectedName =
      this.asString(ai.json.detectedSourceLanguageName) || resolveLanguageDisplayName(detectedCode);

    const saved = await this.store.saveHistory({
      userId: user.uid,
      kind: input.kind,
      sourceText: input.text,
      translatedText,
      sourceLanguage: input.sourceLanguage,
      detectedSourceLanguage: detectedCode,
      targetLanguage: input.targetLanguage,
      tone: input.tone,
      isFavorite: false,
      provider: ai.provider,
      model: ai.model
    });

    return {
      success: true,
      historyId: saved.id,
      sourceText: input.text,
      translatedText,
      sourceLanguage: input.sourceLanguage,
      detectedSourceLanguage: detectedCode,
      detectedSourceLanguageName: detectedName,
      targetLanguage: input.targetLanguage,
      tone: input.tone,
      alternatives: this.asStringArray(ai.json.alternatives).slice(0, 3),
      notes: this.asString(ai.json.notes),
      machineTranslationLabel: MACHINE_TRANSLATION_LABEL,
      disclaimer: MACHINE_TRANSLATION_DISCLAIMER,
      provider: ai.provider,
      model: ai.model,
      createdAt: saved.createdAt
    };
  }

  async translateDocument(
    input: ValidatedTranslateDocumentInput,
    user: AuthenticatedUser
  ): Promise<TranslateDocumentResponse> {
    const targetName = resolveLanguageDisplayName(input.targetLanguage);
    const sourceInstruction =
      input.sourceLanguage === 'auto'
        ? 'Detect the primary source language.'
        : `Source language is ${resolveLanguageDisplayName(input.sourceLanguage)} (${input.sourceLanguage}).`;

    const chunks = this.splitDocumentIntoChunks(input.extractedText, 6500);
    const translatedChunks: string[] = [];
    let detectedCode = input.sourceLanguage === 'auto' ? 'unknown' : input.sourceLanguage;
    let detectedName = resolveLanguageDisplayName(detectedCode);
    let usedProvider: ProviderId = 'gemini';
    let usedModel = input.model;

    for (let i = 0; i < chunks.length; i++) {
      const systemPrompt = [
        'You are a document translation assistant.',
        'Return ONLY valid JSON: {"detectedSourceLanguage": string, "detectedSourceLanguageName": string, "translatedText": string}.',
        'Translate the document chunk faithfully while preserving headings, paragraph spacing, bullet lists, numbered lists, and markdown/pipe table cells.',
        'Do not summarize or omit content. Preserve numbers, dates, and entity names accurately.',
        `Tone: ${this.toneInstruction(input.tone)}.`
      ].join('\n');

      const userPrompt = [
        sourceInstruction,
        `Target language: ${targetName} (${input.targetLanguage}).`,
        `Document name: ${input.fileName} (Part ${i + 1} of ${chunks.length})`,
        chunks[i]
      ].join('\n\n');

      const ai = await this.invokeJsonPrompt(
        input.provider,
        input.model,
        input.targetLanguage,
        user,
        systemPrompt,
        userPrompt
      );
      const chunkTranslation = this.asString(ai.json.translatedText);
      if (!chunkTranslation) {
        throw new AppHttpError(502, 'EMPTY_TRANSLATION', 'Provider returned empty document translation.');
      }
      translatedChunks.push(chunkTranslation);
      if (i === 0) {
        const dCode = this.asString(ai.json.detectedSourceLanguage);
        if (dCode) {
          detectedCode = dCode;
          detectedName = this.asString(ai.json.detectedSourceLanguageName) || resolveLanguageDisplayName(dCode);
        }
        usedProvider = ai.provider;
        usedModel = ai.model;
      }
    }

    const translatedText = translatedChunks.join('\n\n');
    const isTxt = input.fileName.toLowerCase().endsWith('.txt') || input.mimeType === 'text/plain';
    const layoutWarning = isTxt
      ? 'Plain text line breaks and paragraph structure were preserved.'
      : 'Original PDF/DOCX visual layout, fonts, pagination, images, and custom formatting cannot be identically preserved; exported output preserves translated headings, paragraphs, and readable text.';

    const saved = await this.store.saveHistory({
      userId: user.uid,
      kind: 'document',
      sourceText: input.extractedText.slice(0, 4000),
      translatedText: translatedText.slice(0, 4000),
      sourceLanguage: input.sourceLanguage,
      detectedSourceLanguage: detectedCode,
      targetLanguage: input.targetLanguage,
      tone: input.tone,
      isFavorite: false,
      sourceLabel: input.fileName,
      provider: usedProvider,
      model: usedModel
    });

    return {
      success: true,
      historyId: saved.id,
      fileName: input.fileName,
      mimeType: input.mimeType,
      sourceLanguage: input.sourceLanguage,
      detectedSourceLanguage: detectedCode,
      detectedSourceLanguageName: detectedName,
      targetLanguage: input.targetLanguage,
      tone: input.tone,
      originalExtractedText: input.extractedText,
      translatedText,
      layoutPreservationWarning: layoutWarning,
      machineTranslationLabel: MACHINE_TRANSLATION_LABEL,
      disclaimer: MACHINE_TRANSLATION_DISCLAIMER,
      provider: usedProvider,
      model: usedModel,
      createdAt: saved.createdAt
    };
  }

  async translateImage(
    input: ValidatedTranslateImageInput,
    user: AuthenticatedUser
  ): Promise<TranslateImageResponse> {
    const ocrProvider = this.selectOcrProvider(input.provider);
    const caps = ocrProvider.getImageCapabilities();
    const modelId = caps.analysisModels[0] ?? ocrProvider.getSupportedModels()[0]?.id ?? 'general';

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'general',
      taskType: 'image_input'
    });

    const targetName = resolveLanguageDisplayName(input.targetLanguage);
    const ocrPrompt = [
      'Perform strict OCR on the attached image and translate the extracted visible text.',
      `Target language: ${targetName} (${input.targetLanguage}).`,
      input.sourceLanguageHint === 'auto'
        ? 'Detect the source language from the image text.'
        : `Source language hint: ${resolveLanguageDisplayName(input.sourceLanguageHint)} (${input.sourceLanguageHint}).`,
      `Translation tone: ${this.toneInstruction(input.tone)}.`,
      'Return ONLY valid JSON: {"hasVisibleText": boolean, "recognizedText": string, "detectedSourceLanguage": string, "detectedSourceLanguageName": string, "translatedText": string}.',
      'If there is NO readable text visible in the image, return hasVisibleText=false, recognizedText="", translatedText="". Do NOT guess or fabricate hidden text.'
    ].join('\n');

    const analysisResult = await ocrProvider.analyzeImage({
      modelId,
      prompt: ocrPrompt,
      imageBase64: input.imageBase64,
      mimeType: input.mimeType,
      systemPrompt:
        'You are an accurate OCR and machine translation assistant. Never invent unreadable text.',
      followUpContext: [],
      timeoutMs: this.env.imageRequestTimeoutMs
    });

    const parsed = this.extractJsonObject(analysisResult.analysis);
    const hasVisibleText =
      parsed !== null
        ? parsed.hasVisibleText !== false && Boolean(this.asString(parsed.recognizedText))
        : analysisResult.analysis.trim().length > 0;
    const recognizedText = parsed ? this.asString(parsed.recognizedText) : analysisResult.analysis.trim();
    let translatedText = parsed ? this.asString(parsed.translatedText) : '';

    if (!hasVisibleText || !recognizedText) {
      return {
        success: true,
        historyId: '',
        recognizedText: '',
        translatedText: '',
        hasVisibleText: false,
        detectedSourceLanguage: 'none',
        detectedSourceLanguageName: 'None detected',
        targetLanguage: input.targetLanguage,
        tone: input.tone,
        machineTranslationLabel: MACHINE_TRANSLATION_LABEL,
        disclaimer: 'No clearly readable text was detected in this image.',
        ocrProvider: analysisResult.providerId,
        translationProvider: analysisResult.providerId,
        model: analysisResult.modelId,
        createdAt: new Date().toISOString()
      };
    }

    let detectedCode = parsed ? this.asString(parsed.detectedSourceLanguage) || 'auto' : 'auto';
    let detectedName =
      (parsed ? this.asString(parsed.detectedSourceLanguageName) : '') ||
      resolveLanguageDisplayName(detectedCode);
    let translationProvider = analysisResult.providerId;
    let translationModel = analysisResult.modelId;

    // Fallback translation step if vision model returned recognized text without translatedText
    if (!translatedText) {
      const translated = await this.translateText(
        {
          text: recognizedText,
          sourceLanguage: input.sourceLanguageHint,
          targetLanguage: input.targetLanguage,
          tone: input.tone,
          provider: input.provider,
          model: input.model,
          kind: 'image'
        },
        user
      );
      return {
        success: true,
        historyId: translated.historyId,
        recognizedText,
        translatedText: translated.translatedText,
        hasVisibleText: true,
        detectedSourceLanguage: translated.detectedSourceLanguage,
        detectedSourceLanguageName: translated.detectedSourceLanguageName,
        targetLanguage: input.targetLanguage,
        tone: input.tone,
        machineTranslationLabel: MACHINE_TRANSLATION_LABEL,
        disclaimer: MACHINE_TRANSLATION_DISCLAIMER,
        ocrProvider: analysisResult.providerId,
        translationProvider: translated.provider,
        model: translated.model,
        createdAt: translated.createdAt
      };
    }

    const saved = await this.store.saveHistory({
      userId: user.uid,
      kind: 'image',
      sourceText: recognizedText,
      translatedText,
      sourceLanguage: input.sourceLanguageHint,
      detectedSourceLanguage: detectedCode,
      targetLanguage: input.targetLanguage,
      tone: input.tone,
      isFavorite: false,
      sourceLabel: input.fileName,
      provider: translationProvider,
      model: translationModel
    });

    return {
      success: true,
      historyId: saved.id,
      recognizedText,
      translatedText,
      hasVisibleText: true,
      detectedSourceLanguage: detectedCode,
      detectedSourceLanguageName: detectedName,
      targetLanguage: input.targetLanguage,
      tone: input.tone,
      machineTranslationLabel: MACHINE_TRANSLATION_LABEL,
      disclaimer: MACHINE_TRANSLATION_DISCLAIMER,
      ocrProvider: analysisResult.providerId,
      translationProvider,
      model: translationModel,
      createdAt: saved.createdAt
    };
  }

  async lookupDictionary(
    input: ValidatedDictionaryLookupInput,
    user: AuthenticatedUser
  ): Promise<DictionaryLookupResponse> {
    const targetName = resolveLanguageDisplayName(input.targetLanguage);
    const systemPrompt = [
      'You are an honest bilingual dictionary and phrasebook assistant.',
      'Return ONLY valid JSON: {"foundReliableResult": boolean, "reliabilityNote": string, "detectedSourceLanguage": string, "partOfSpeech": string, "pronunciation": string, "ipa": string, "meanings": string[], "exampleSentences": [{"sourceSentence": string, "translatedSentence": string}], "commonPhrases": [{"phrase": string, "translation": string, "usageNote": string}], "synonyms": string[]}.',
      'CRITICAL HONESTY RULE: If the input is gibberish or you cannot provide a reliable bilingual dictionary entry, set foundReliableResult=false, explain honestly in reliabilityNote, and leave meanings/examples empty. NEVER invent fake dictionary definitions or fake IPA.'
    ].join('\n');

    const userPrompt = [
      `Term or phrase: ${input.term}`,
      input.sourceLanguage === 'auto'
        ? 'Detect source language automatically.'
        : `Source language: ${resolveLanguageDisplayName(input.sourceLanguage)} (${input.sourceLanguage}).`,
      `Target language: ${targetName} (${input.targetLanguage}).`
    ].join('\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.targetLanguage,
      user,
      systemPrompt,
      userPrompt
    );

    const found = ai.json.foundReliableResult !== false && this.asStringArray(ai.json.meanings).length > 0;
    const rawExamples = Array.isArray(ai.json.exampleSentences) ? ai.json.exampleSentences : [];
    const examples = rawExamples
      .filter((e): e is Record<string, unknown> => Boolean(e && typeof e === 'object'))
      .map((e) => ({
        sourceSentence: this.asString(e.sourceSentence),
        translatedSentence: this.asString(e.translatedSentence)
      }))
      .filter((e) => e.sourceSentence && e.translatedSentence)
      .slice(0, 5);

    const rawPhrases = Array.isArray(ai.json.commonPhrases) ? ai.json.commonPhrases : [];
    const phrases = rawPhrases
      .filter((p): p is Record<string, unknown> => Boolean(p && typeof p === 'object'))
      .map((p) => ({
        phrase: this.asString(p.phrase),
        translation: this.asString(p.translation),
        usageNote: this.asString(p.usageNote)
      }))
      .filter((p) => p.phrase && p.translation)
      .slice(0, 6);

    return {
      success: true,
      term: input.term,
      sourceLanguage: input.sourceLanguage,
      detectedSourceLanguage: this.asString(ai.json.detectedSourceLanguage) || input.sourceLanguage,
      targetLanguage: input.targetLanguage,
      foundReliableResult: found,
      reliabilityNote:
        this.asString(ai.json.reliabilityNote) ||
        (found ? 'AI bilingual reference entry.' : 'No reliable dictionary definition found for this query.'),
      partOfSpeech: found ? this.asString(ai.json.partOfSpeech) : '',
      pronunciation: found ? this.asString(ai.json.pronunciation) : '',
      ipa: found ? this.asString(ai.json.ipa) : '',
      meanings: found ? this.asStringArray(ai.json.meanings).slice(0, 6) : [],
      exampleSentences: found ? examples : [],
      commonPhrases: found ? phrases : [],
      synonyms: found ? this.asStringArray(ai.json.synonyms).slice(0, 8) : [],
      disclaimer: MACHINE_TRANSLATION_DISCLAIMER,
      provider: ai.provider,
      model: ai.model
    };
  }

  async listHistory(userId: string): Promise<TranslationHistoryItemDto[]> {
    return this.store.listHistory(userId);
  }

  async toggleFavoriteHistory(userId: string, id: string): Promise<TranslationHistoryItemDto> {
    return this.store.toggleFavoriteHistory(userId, id);
  }

  async deleteHistory(userId: string, id: string): Promise<void> {
    return this.store.deleteHistory(userId, id);
  }

  async clearHistory(userId: string): Promise<number> {
    return this.store.clearHistory(userId);
  }

  async listVocabulary(userId: string): Promise<TranslationVocabularyItemDto[]> {
    return this.store.listVocabulary(userId);
  }

  async saveVocabulary(
    userId: string,
    rawBody: unknown
  ): Promise<TranslationVocabularyItemDto> {
    if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Vocabulary item must be a JSON object.');
    }
    const obj = rawBody as Record<string, unknown>;
    const term = this.asString(obj.term).slice(0, 160);
    const translation = this.asString(obj.translation).slice(0, 400);
    if (!term || !translation) {
      throw new AppHttpError(400, 'INVALID_VOCAB_ITEM', 'Both term and translation are required.');
    }
    return this.store.saveVocabulary({
      userId,
      term,
      translation,
      sourceLanguage: this.asString(obj.sourceLanguage) || 'auto',
      targetLanguage: this.asString(obj.targetLanguage) || 'en',
      partOfSpeech: this.asString(obj.partOfSpeech).slice(0, 60),
      pronunciation: this.asString(obj.pronunciation).slice(0, 120),
      exampleSentence: this.asString(obj.exampleSentence).slice(0, 300),
      notes: this.asString(obj.notes).slice(0, 300),
      isFavorite: obj.isFavorite !== false
    });
  }

  async deleteVocabulary(userId: string, id: string): Promise<void> {
    return this.store.deleteVocabulary(userId, id);
  }

  private selectOcrProvider(requestedProvider: RequestedProviderId): AIProvider {
    if (requestedProvider !== 'auto') {
      const explicit = this.providers.find((p) => p.providerId === requestedProvider);
      if (!explicit || !explicit.isConfigured()) {
        throw new AppHttpError(
          503,
          'OCR_UNAVAILABLE',
          `Selected OCR provider (${requestedProvider}) is not configured on the backend.`
        );
      }
      if (!explicit.getImageCapabilities().supportsAnalysis) {
        throw new AppHttpError(
          400,
          'OCR_NOT_SUPPORTED',
          `${explicit.displayName} does not support vision OCR analysis.`
        );
      }
      return explicit;
    }

    const ocrCapable = this.providers.find(
      (p) => p.isConfigured() && p.getImageCapabilities().supportsAnalysis
    );
    if (!ocrCapable) {
      throw new AppHttpError(
        503,
        'OCR_UNAVAILABLE',
        'No vision-capable OCR AI provider is configured on the backend. Configure Gemini, OpenAI, or Claude API keys for image OCR translation.'
      );
    }
    return ocrCapable;
  }

  private async invokeJsonPrompt(
    requestedProvider: RequestedProviderId,
    requestedModel: string,
    targetLanguage: string,
    user: AuthenticatedUser,
    systemPrompt: string,
    userPrompt: string
  ): Promise<{ provider: ProviderId; model: string; json: Record<string, unknown> }> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider,
      requestedModel: requestedModel || 'general',
      message: `translate ${userPrompt.slice(0, 120)}`,
      responseLanguage: targetLanguage,
      userTier: user.tier
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'translation'
    });

    const attempts = [
      { provider: selection.provider, model: selection.model },
      ...selection.fallbackCandidates
    ];

    let lastErr: unknown;
    for (const attempt of attempts) {
      try {
        const res = await attempt.provider.generateChatCompletion({
          modelId: attempt.model.id,
          systemPrompt,
          userMessage: userPrompt,
          context: [],
          timeoutMs: this.env.requestTimeoutMs,
          temperature: 0.2
        });
        const parsed = this.extractJsonObject(res.text);
        if (!parsed) {
          return {
            provider: res.providerId,
            model: res.modelId,
            json: { translatedText: res.text.trim() }
          };
        }
        return {
          provider: res.providerId,
          model: res.modelId,
          json: parsed
        };
      } catch (err) {
        lastErr = err;
      }
    }

    if (lastErr instanceof AppHttpError) throw lastErr;
    throw new AppHttpError(
      502,
      'TRANSLATION_PROVIDER_ERROR',
      lastErr instanceof Error ? lastErr.message : 'Translation provider failed or timed out.'
    );
  }

  private toneInstruction(tone: TranslationTone): string {
    switch (tone) {
      case 'formal':
        return 'Formal, polite, and respectful wording';
      case 'casual':
        return 'Natural, everyday conversational wording';
      case 'professional':
        return 'Clear, polished business and professional wording';
      case 'neutral':
      default:
        return 'Accurate, balanced neutral translation matching the source register';
    }
  }

  private splitDocumentIntoChunks(text: string, maxChunkSize: number): string[] {
    if (text.length <= maxChunkSize) return [text];
    const paragraphs = text.split(/\n{2,}/);
    const chunks: string[] = [];
    let current = '';

    for (const para of paragraphs) {
      if (current.length + para.length + 2 <= maxChunkSize) {
        current = current ? `${current}\n\n${para}` : para;
      } else {
        if (current) chunks.push(current);
        if (para.length <= maxChunkSize) {
          current = para;
        } else {
          for (let i = 0; i < para.length; i += maxChunkSize) {
            chunks.push(para.slice(i, i + maxChunkSize));
          }
          current = '';
        }
      }
    }
    if (current) chunks.push(current);
    return chunks.length > 0 ? chunks : [text.slice(0, maxChunkSize)];
  }

  private extractJsonObject(raw: string): Record<string, unknown> | null {
    const trimmed = raw.trim();
    const fence = trimmed.match(/```(?:json)?\s*([\s\S]*?)```/i);
    const candidate = (fence?.[1] ?? trimmed).trim();
    const first = candidate.indexOf('{');
    const last = candidate.lastIndexOf('}');
    if (first < 0 || last <= first) return null;
    try {
      const parsed = JSON.parse(candidate.slice(first, last + 1));
      return parsed && typeof parsed === 'object' && !Array.isArray(parsed)
        ? (parsed as Record<string, unknown>)
        : null;
    } catch {
      return null;
    }
  }

  private asString(value: unknown): string {
    return typeof value === 'string' ? value.trim() : '';
  }

  private asStringArray(value: unknown): string[] {
    if (!Array.isArray(value)) return [];
    return value
      .map((item) => (typeof item === 'string' ? item.trim() : ''))
      .filter(Boolean);
  }
}
