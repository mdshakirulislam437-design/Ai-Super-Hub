import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser, ProviderId, RequestedProviderId } from '../types/api.types.ts';
import type {
  WritingArticleResponse,
  WritingBlogResponse,
  WritingCapabilitiesResponse,
  WritingCvResponse,
  WritingDocumentDto,
  WritingDocumentResponse,
  WritingEmailResponse,
  WritingRewriteResponse,
  WritingSocialResponse,
  WritingStoryResponse,
  WritingToolType
} from '../types/writing.types.ts';
import { AppHttpError, buildMultilingualSystemInstruction, SUPPORTED_LANGUAGES } from '../utils/validation.ts';
import {
  countWordsAndChars,
  SUPPORTED_WRITING_TONES,
  type ValidatedSaveDocumentInput,
  type ValidatedUpdateDocumentInput,
  type ValidatedWritingArticleInput,
  type ValidatedWritingBlogInput,
  type ValidatedWritingCvInput,
  type ValidatedWritingDocumentInput,
  type ValidatedWritingEmailInput,
  type ValidatedWritingRewriteInput,
  type ValidatedWritingSocialInput,
  type ValidatedWritingStoryInput
} from '../utils/writingValidation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { ListWritingDocumentsOptions, WritingDocumentStore } from './writing.store.ts';

const SEO_DISCLAIMER =
  'SEO titles, outlines, keywords, and meta descriptions are AI editorial suggestions only. Search engine rankings are never guaranteed.';
const CV_TRUTHFULNESS_NOTICE =
  'Only facts you supplied are included. Unprovided details use bracketed placeholders — review carefully and never submit unverified claims.';
const STORY_COPYRIGHT_NOTICE =
  'Original AI creative writing assistance only. Copyrighted works and protected passages are never reproduced.';

const WRITING_BASE_SYSTEM_RULES = [
  'CRITICAL AI WRITING STUDIO RULES:',
  '1. Return ONLY valid JSON matching the requested schema. Do not add markdown fences or commentary outside JSON.',
  '2. Write naturally, clearly, and idiomatically in the requested target language.',
  '3. Never fabricate citations, guarantees, or user-specific credentials/work history not supplied in the prompt.',
  '4. Never reproduce copyrighted books, song lyrics, scripts, or substantial protected passages.'
].join('\n');

export class WritingService {
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: WritingDocumentStore;
  private readonly router: AiRouterService;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: WritingDocumentStore
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): WritingCapabilitiesResponse {
    const aiWritingAvailable = this.providers.some((p) => p.isConfigured());
    return {
      success: true,
      aiWritingAvailable,
      supportedLanguages: SUPPORTED_LANGUAGES.filter((l) => l.code !== 'auto'),
      supportedSocialPlatforms: ['facebook', 'instagram', 'youtube', 'linkedin', 'x', 'tiktok'],
      supportedTones: [...SUPPORTED_WRITING_TONES],
      supportedLengths: ['short', 'medium', 'long'],
      limitationsNote: aiWritingAvailable
        ? 'Live AI Writing Studio is connected. Language nuance varies by chosen script and AI provider.'
        : 'No AI provider key is configured on the server. Live AI article, blog, email, social, story, CV, document, and rewrite generation are unavailable until an API key is configured on the backend.',
      honestyNotices: {
        seoDisclaimer: SEO_DISCLAIMER,
        cvTruthfulnessNotice: CV_TRUTHFULNESS_NOTICE,
        storyCopyrightNotice: STORY_COPYRIGHT_NOTICE
      }
    };
  }

  async generateArticle(
    input: ValidatedWritingArticleInput,
    user: AuthenticatedUser
  ): Promise<WritingArticleResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'Respond with JSON: {"title": string, "content": string, "titleSuggestions": string[], "outline": string[], "headings": string[], "grammarNotes": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Article Writer`,
      `Action: ${input.action}`,
      `Topic: ${input.topic}`,
      `Length: ${input.length}`,
      `Tone: ${input.tone}`,
      `Include headings & subheadings: ${input.includeHeadings}`,
      input.audience ? `Target Audience: ${input.audience}` : '',
      input.keywords ? `Keywords to cover naturally: ${input.keywords}` : '',
      input.existingDraft ? `Existing Draft:\n${input.existingDraft}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || input.topic.slice(0, 90);
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'article',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'article',
      action: input.action,
      title,
      content,
      titleSuggestions: this.asStringArray(ai.json.titleSuggestions),
      outline: this.asStringArray(ai.json.outline),
      headings: this.asStringArray(ai.json.headings),
      grammarNotes: this.asStringArray(ai.json.grammarNotes),
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async generateBlog(
    input: ValidatedWritingBlogInput,
    user: AuthenticatedUser
  ): Promise<WritingBlogResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'NEVER promise or guarantee search engine ranking or traffic growth.',
      'Respond with JSON: {"title": string, "content": string, "titleIdeas": string[], "outline": string[], "metaDescription": string, "keywordSuggestions": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Blog Writer`,
      `Action: ${input.action}`,
      `Topic: ${input.topic}`,
      `Length: ${input.length}`,
      `Tone: ${input.tone}`,
      input.audience ? `Reader Persona: ${input.audience}` : '',
      input.keywords ? `Seed Keywords: ${input.keywords}` : '',
      input.existingDraft ? `Existing Blog Draft:\n${input.existingDraft}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || input.topic.slice(0, 90);
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'blog',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'blog',
      action: input.action,
      title,
      content,
      titleIdeas: this.asStringArray(ai.json.titleIdeas),
      outline: this.asStringArray(ai.json.outline),
      metaDescription: this.asString(ai.json.metaDescription),
      keywordSuggestions: this.asStringArray(ai.json.keywordSuggestions),
      seoDisclaimer: SEO_DISCLAIMER,
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async generateEmail(
    input: ValidatedWritingEmailInput,
    user: AuthenticatedUser
  ): Promise<WritingEmailResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'Respond with JSON: {"title": string, "content": string, "subjectSuggestions": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Email Writer`,
      `Category: ${input.category}`,
      `Action: ${input.action}`,
      `Tone: ${input.tone}`,
      input.recipient ? `Recipient: ${input.recipient}` : '',
      input.subject ? `Subject Line Context: ${input.subject}` : '',
      `Purpose / Context: ${input.goalOrContext}`,
      input.existingEmail ? `Existing Email:\n${input.existingEmail}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || input.subject || `${input.category} email`;
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'email',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'email',
      category: input.category,
      action: input.action,
      title,
      content,
      subjectSuggestions: this.asStringArray(ai.json.subjectSuggestions),
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async generateSocial(
    input: ValidatedWritingSocialInput,
    user: AuthenticatedUser
  ): Promise<WritingSocialResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'Respond with JSON: {"title": string, "content": string, "hashtags": string[], "variations": string[], "contentIdeas": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: Social Media Writer`,
      `Platform: ${input.platform}`,
      `Action: ${input.action}`,
      `Tone: ${input.tone}`,
      `Topic: ${input.topic}`,
      `Requested Variations Count: ${input.variationCount}`,
      input.callToAction ? `Call to Action: ${input.callToAction}` : '',
      input.existingText ? `Existing Draft:\n${input.existingText}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || `${input.platform.toUpperCase()}: ${input.topic.slice(0, 60)}`;
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'social',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'social',
      platform: input.platform,
      action: input.action,
      title,
      content,
      hashtags: this.asStringArray(ai.json.hashtags),
      variations: this.asStringArray(ai.json.variations),
      contentIdeas: this.asStringArray(ai.json.contentIdeas),
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async generateStory(
    input: ValidatedWritingStoryInput,
    user: AuthenticatedUser
  ): Promise<WritingStoryResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'Write ONLY original creative material. Refuse or pivot cleanly if asked to copy copyrighted characters or text verbatim.',
      'Respond with JSON: {"title": string, "content": string, "outline": string[], "characterProfiles": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: Story & Creative Writer`,
      `Mode: ${input.subMode}`,
      `Genre: ${input.genre}`,
      `Length: ${input.length}`,
      `Tone: ${input.tone}`,
      input.ageGroup ? `Target Age Group: ${input.ageGroup}` : '',
      input.charactersHint ? `Characters / Setting Notes: ${input.charactersHint}` : '',
      `Premise / Prompt: ${input.premise}`,
      input.existingStory ? `Existing Story Draft:\n${input.existingStory}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || `${input.genre} Story`;
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'story',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'story',
      subMode: input.subMode,
      title,
      content,
      outline: this.asStringArray(ai.json.outline),
      characterProfiles: this.asStringArray(ai.json.characterProfiles),
      copyrightNotice: STORY_COPYRIGHT_NOTICE,
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async generateCv(
    input: ValidatedWritingCvInput,
    user: AuthenticatedUser
  ): Promise<WritingCvResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'STRICT CV HONESTY RULE: NEVER invent degrees, employers, dates, certifications, or quantified metrics that were NOT explicitly provided by the user. Use editable placeholders like [Add University & Year] or [Add measurable outcome] whenever information is missing, and list those missing items in missingDetailsChecklist.',
      'Respond with JSON: {"title": string, "content": string, "missingDetailsChecklist": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: CV & Resume Writer`,
      `Task: ${input.task}`,
      `Tone: ${input.tone}`,
      `Target Role: ${input.targetRole}`,
      input.fullName ? `Applicant Name: ${input.fullName}` : '',
      input.targetCompany ? `Target Company: ${input.targetCompany}` : '',
      input.providedExperience ? `User-Supplied Work Experience:\n${input.providedExperience}` : 'User-Supplied Work Experience: (None provided — use placeholders, do NOT invent employers)',
      input.providedEducation ? `User-Supplied Education:\n${input.providedEducation}` : 'User-Supplied Education: (None provided — use placeholders, do NOT invent degrees)',
      input.providedSkills ? `User-Supplied Skills:\n${input.providedSkills}` : '',
      input.existingResume ? `Existing Resume Text:\n${input.existingResume}` : ''
    ]
      .filter(Boolean)
      .join('\n\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || `${input.targetRole} — ${input.task.replace(/_/g, ' ')}`;
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'cv',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'cv',
      task: input.task,
      title,
      content,
      missingDetailsChecklist: this.asStringArray(ai.json.missingDetailsChecklist),
      truthfulnessNotice: CV_TRUTHFULNESS_NOTICE,
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async generateDocument(
    input: ValidatedWritingDocumentInput,
    user: AuthenticatedUser
  ): Promise<WritingDocumentResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'Format professionally with clear editable sections.',
      'Respond with JSON: {"title": string, "content": string, "sections": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: Document Writer`,
      `Document Type: ${input.docType}`,
      `Length: ${input.length}`,
      `Tone: ${input.tone}`,
      input.title ? `Document Title: ${input.title}` : '',
      `Instructions / Notes: ${input.promptOrNotes}`,
      input.existingText ? `Existing Document Text:\n${input.existingText}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || input.title || `${input.docType.replace(/_/g, ' ')} draft`;
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'document',
          content,
          language: input.targetLanguage,
          tone: input.tone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'document',
      docType: input.docType,
      title,
      content,
      sections: this.asStringArray(ai.json.sections),
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async rewriteText(
    input: ValidatedWritingRewriteInput,
    user: AuthenticatedUser
  ): Promise<WritingRewriteResponse> {
    const systemPrompt = [
      WRITING_BASE_SYSTEM_RULES,
      this.buildLanguageDirective(input.targetLanguage, input.translateFromLanguage),
      'Preserve factual meaning accurately while performing the requested transformation.',
      'Respond with JSON: {"title": string, "content": string, "changesSummary": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: Rewrite & Improve`,
      `Transformation Action: ${input.action}`,
      `Target Tone: ${input.targetTone}`,
      `Preserve Original Meaning Strictly: ${input.preserveMeaning}`,
      `Source Text:\n${input.text}`
    ].join('\n\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.targetLanguage, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || `Rewrite (${input.action.replace(/_/g, ' ')})`;
    const content = this.resolveMainContent(ai.json.content, ai.rawText);
    const counts = countWordsAndChars(content);
    const now = new Date().toISOString();

    const savedDocumentId = input.saveToHistory
      ? await this.persistGeneratedDoc({
          userId: user.uid,
          title,
          toolType: 'rewrite',
          content,
          language: input.targetLanguage,
          tone: input.targetTone,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      toolType: 'rewrite',
      action: input.action,
      title,
      content,
      originalText: input.text,
      changesSummary: this.asStringArray(ai.json.changesSummary),
      meaningPreservedNote: 'Original facts and intent were preserved; review edits in the Writing Editor before final use.',
      language: input.targetLanguage,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: ai.providerId,
      model: ai.modelId,
      savedDocumentId,
      createdAt: now
    };
  }

  async listDocuments(user: AuthenticatedUser, options: ListWritingDocumentsOptions): Promise<WritingDocumentDto[]> {
    return this.store.listDocuments(user.uid, options);
  }

  async saveUserDocument(input: ValidatedSaveDocumentInput, user: AuthenticatedUser): Promise<WritingDocumentDto> {
    const now = new Date().toISOString();
    const counts = countWordsAndChars(input.content);
    const id = `doc_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveDocument({
      id,
      userId: user.uid,
      title: input.title,
      toolType: input.toolType,
      content: input.content,
      language: input.language,
      tone: input.tone,
      isFavorite: input.isFavorite,
      isDraft: input.isDraft,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      createdAt: now,
      updatedAt: now
    });
  }

  async updateUserDocument(
    id: string,
    user: AuthenticatedUser,
    patch: ValidatedUpdateDocumentInput
  ): Promise<WritingDocumentDto> {
    return this.store.updateDocument(id, user.uid, patch);
  }

  async deleteUserDocument(id: string, user: AuthenticatedUser): Promise<boolean> {
    return this.store.deleteDocument(id, user.uid);
  }

  private async persistGeneratedDoc(params: {
    userId: string;
    title: string;
    toolType: WritingToolType;
    content: string;
    language: string;
    tone: string;
    provider: ProviderId;
    model: string;
    now: string;
  }): Promise<string> {
    const id = `wrt_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    const counts = countWordsAndChars(params.content);
    await this.store.saveDocument({
      id,
      userId: params.userId,
      title: params.title.slice(0, 160),
      toolType: params.toolType,
      content: params.content,
      language: params.language,
      tone: params.tone,
      isFavorite: false,
      isDraft: false,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      provider: params.provider,
      model: params.model,
      createdAt: params.now,
      updatedAt: params.now
    });
    return id;
  }

  private buildLanguageDirective(targetLanguage: string, translateFromLanguage: string): string {
    const base = buildMultilingualSystemInstruction(targetLanguage).systemInstruction;
    if (!translateFromLanguage) return base;
    return `${base} Also perform translation-assisted writing from "${translateFromLanguage}" into natural, idiomatic "${targetLanguage}" preserving meaning.`;
  }

  private async invokeJsonPrompt(
    requestedProvider: RequestedProviderId,
    requestedModel: string,
    responseLanguage: string,
    user: AuthenticatedUser,
    systemPrompt: string,
    userPrompt: string
  ): Promise<{ providerId: ProviderId; modelId: string; json: Record<string, unknown>; rawText: string }> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider,
      requestedModel,
      message: userPrompt,
      responseLanguage,
      userTier: user.tier,
      attachments: []
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'writing'
    });

    const candidates = [{ provider: selection.provider, model: selection.model }, ...selection.fallbackCandidates];
    let lastError: unknown;
    for (const candidate of candidates) {
      try {
        const result = await candidate.provider.generateChatCompletion({
          modelId: candidate.model.id,
          systemPrompt,
          userMessage: userPrompt,
          context: [],
          timeoutMs: Math.max(this.env.requestTimeoutMs, 60_000)
        });
        const json = this.extractJsonObject(result.text);
        return {
          providerId: result.providerId,
          modelId: result.modelId,
          json,
          rawText: result.text.trim()
        };
      } catch (err) {
        lastError = err;
      }
    }

    if (lastError instanceof AppHttpError) throw lastError;
    throw new AppHttpError(
      503,
      'PROVIDER_UNAVAILABLE',
      lastError instanceof Error ? lastError.message : 'All configured AI writing providers failed.'
    );
  }

  private extractJsonObject(raw: string): Record<string, unknown> {
    const cleaned = raw
      .trim()
      .replace(/^```(?:json)?\s*/i, '')
      .replace(/```$/i, '')
      .trim();
    const start = cleaned.indexOf('{');
    const end = cleaned.lastIndexOf('}');
    if (start >= 0 && end > start) {
      try {
        const parsed = JSON.parse(cleaned.slice(start, end + 1)) as unknown;
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          return parsed as Record<string, unknown>;
        }
      } catch {
        // Fallback below
      }
    }
    return { content: cleaned };
  }

  private resolveMainContent(jsonContent: unknown, rawText: string): string {
    const text = this.asString(jsonContent) || rawText.trim();
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'AI provider returned empty writing output.');
    }
    return text;
  }

  private asString(val: unknown): string {
    return typeof val === 'string' ? val.trim() : '';
  }

  private asStringArray(val: unknown): string[] {
    if (!Array.isArray(val)) return [];
    return val
      .filter((x): x is string => typeof x === 'string')
      .map((x) => x.trim())
      .filter(Boolean);
  }
}
