import assert from 'node:assert/strict';
import test from 'node:test';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import { WritingService } from '../src/services/writing.service.ts';
import { InMemoryWritingDocumentStore } from '../src/services/writing.store.ts';
import type {
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';
import {
  countWordsAndChars,
  validateSaveDocumentRequest,
  validateUpdateDocumentRequest,
  validateWritingArticleRequest,
  validateWritingBlogRequest,
  validateWritingCvRequest,
  validateWritingDocumentRequest,
  validateWritingEmailRequest,
  validateWritingRewriteRequest,
  validateWritingSocialRequest,
  validateWritingStoryRequest
} from '../src/utils/writingValidation.ts';

const testEnv = {
  nodeEnv: 'test',
  isProduction: false,
  port: 8080,
  serviceName: 'AI Super Hub Writing Test',
  allowedOrigins: [],
  firebaseProjectId: '',
  firestoreDatabaseId: '(default)',
  allowDevAuthBypass: false,
  enableStreaming: true,
  requestTimeoutMs: 30_000,
  imageRequestTimeoutMs: 60_000,
  videoRequestTimeoutMs: 90_000,
  audioRequestTimeoutMs: 45_000,
  sttRequestTimeoutMs: 90_000,
  maxImageUploadBytes: 5 * 1024 * 1024,
  maxAudioUploadBytes: 25 * 1024 * 1024,
  maxMessageLength: 8000,
  maxContextMessages: 12,
  rateLimitWindowMs: 60_000,
  rateLimitMaxRequests: 30,
  usageLimits: {
    freeDaily: 20,
    monthlyDaily: 200,
    sixMonthDaily: 500,
    perModelDaily: { advanced: 30, reasoning: 40, research: 25 },
    perTaskDaily: { reasoning: 40, research: 25 }
  },
  providerKeys: { gemini: '', openai: '', anthropic: '', deepseek: '' },
  otherProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  videoProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  audioProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  sttProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  researchSearch: {
    tavilyApiKey: '',
    braveApiKey: '',
    serperApiKey: '',
    semanticScholarApiKey: '',
    enableOpenAcademicSearch: false,
    openAlexMailto: ''
  }
} as unknown as BackendEnvironment;

const userA = {
  uid: 'writer_user_a',
  email: 'writer_a@example.com',
  tier: 'free' as const,
  isDevBypass: false
};

const userB = {
  uid: 'writer_user_b',
  email: 'writer_b@example.com',
  tier: 'free' as const,
  isDevBypass: false
};

class StubWritingProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'StubGemini';
  readonly capabilities: ProviderCapability[] = ['CHAT', 'FAST', 'ADVANCED', 'MULTILINGUAL'];
  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Test writing model',
      categoryId: 'general',
      capabilities: ['CHAT', 'FAST', 'MULTILINGUAL'],
      supportsStreaming: false
    }
  ];

  lastSystemPrompt = '';
  lastUserMessage = '';
  private readonly stubResponseJson: Record<string, unknown>;

  constructor(stubResponseJson: Record<string, unknown>) {
    super('test-configured-key');
    this.stubResponseJson = stubResponseJson;
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    this.lastSystemPrompt = input.systemPrompt;
    this.lastUserMessage = input.userMessage;
    return {
      text: JSON.stringify(this.stubResponseJson),
      modelId: input.modelId,
      providerId: this.providerId
    };
  }
}

test('Writing validators reject empty payloads and validate all 8 studio tools cleanly', () => {
  assert.throws(
    () => validateWritingArticleRequest({ action: 'complete_article' }),
    (err: any) => err?.code === 'INVALID_REQUEST'
  );
  assert.throws(
    () => validateWritingSocialRequest({ platform: 'unknown_net', topic: 'Launch' }),
    (err: any) => err?.code === 'INVALID_REQUEST'
  );
  assert.throws(
    () => validateWritingRewriteRequest({ text: ' ', action: 'shorten' }),
    (err: any) => err?.code === 'INVALID_REQUEST'
  );
  assert.throws(
    () => validateSaveDocumentRequest({ title: '', content: 'hello', toolType: 'article' }),
    (err: any) => err?.code === 'INVALID_REQUEST'
  );

  const article = validateWritingArticleRequest({
    topic: 'Solar microgrids for rural clinics',
    action: 'complete_article',
    length: 'long',
    targetLanguage: 'bn',
    tone: 'Informative'
  });
  assert.equal(article.length, 'long');
  assert.equal(article.targetLanguage, 'bn');

  const blog = validateWritingBlogRequest({
    topic: 'Mobile accessibility checklist',
    action: 'meta_keywords',
    keywords: 'android, compose, talkback'
  });
  assert.equal(blog.action, 'meta_keywords');

  const email = validateWritingEmailRequest({
    category: 'followup',
    action: 'subject_suggestions',
    recipient: 'Procurement Team',
    goalOrContext: 'Checking contract review timeline'
  });
  assert.equal(email.category, 'followup');

  const social = validateWritingSocialRequest({
    platform: 'linkedin',
    action: 'hashtags',
    topic: 'Engineering culture'
  });
  assert.equal(social.platform, 'linkedin');

  const story = validateWritingStoryRequest({
    subMode: 'children_story',
    premise: 'A lighthouse keeper adopts a cloud-watching fox',
    ageGroup: '6-8'
  });
  assert.equal(story.subMode, 'children_story');

  const cv = validateWritingCvRequest({
    task: 'cv_draft',
    targetRole: 'Android Engineer',
    providedExperience: '3 years building Compose apps'
  });
  assert.equal(cv.targetRole, 'Android Engineer');

  const doc = validateWritingDocumentRequest({
    docType: 'proposal',
    promptOrNotes: 'Q3 customer onboarding revamp'
  });
  assert.equal(doc.docType, 'proposal');

  const patch = validateUpdateDocumentRequest({ title: 'Updated Title', isFavorite: true });
  assert.equal(patch.title, 'Updated Title');
  assert.equal(patch.isFavorite, true);
});

test('WritingService reports missing AI keys honestly and never returns fake drafts', async () => {
  const store = new InMemoryWritingDocumentStore();
  const service = new WritingService([], testEnv, new UsageLimitTracker(testEnv.usageLimits), store);

  const caps = service.getCapabilities();
  assert.equal(caps.aiWritingAvailable, false);
  assert.ok(caps.supportedLanguages.some((l) => l.code === 'bn'));
  assert.ok(caps.honestyNotices.seoDisclaimer.toLowerCase().includes('never guaranteed'));
  assert.ok(caps.honestyNotices.cvTruthfulnessNotice.toLowerCase().includes('only facts you supplied'));

  await assert.rejects(
    () =>
      service.generateArticle(
        validateWritingArticleRequest({ topic: 'Clean energy', action: 'complete_article' }),
        userA
      ),
    (err: any) => err?.code === 'NO_AI_PROVIDER' && err?.statusCode === 503
  );
});

test('WritingService generates structured outputs, enforces honesty/safety prompts, and saves documents per user', async () => {
  const store = new InMemoryWritingDocumentStore();
  const provider = new StubWritingProvider({
    title: 'Android Accessibility Guide',
    content: 'Structured draft content for accessibility.',
    titleIdeas: ['Title One', 'Title Two'],
    metaDescription: 'Practical accessibility checklist for teams.',
    keywordSuggestions: ['android accessibility', 'talkback'],
    missingDetailsChecklist: ['Add university graduation year']
  });
  const service = new WritingService([provider], testEnv, new UsageLimitTracker(testEnv.usageLimits), store);

  const blogRes = await service.generateBlog(
    validateWritingBlogRequest({
      topic: 'Android Accessibility',
      action: 'complete_blog',
      targetLanguage: 'bn',
      translateFromLanguage: 'en'
    }),
    userA
  );
  assert.equal(blogRes.toolType, 'blog');
  assert.equal(blogRes.language, 'bn');
  assert.ok(blogRes.seoDisclaimer.toLowerCase().includes('never guaranteed'));
  assert.ok(provider.lastSystemPrompt.includes('translation-assisted writing'));
  assert.ok(blogRes.savedDocumentId);

  const cvRes = await service.generateCv(
    validateWritingCvRequest({
      task: 'cv_draft',
      targetRole: 'Product Designer'
    }),
    userA
  );
  assert.ok(provider.lastSystemPrompt.includes('NEVER invent degrees'));
  assert.ok(cvRes.truthfulnessNotice.includes('Only facts you supplied'));
  assert.deepEqual(cvRes.missingDetailsChecklist, ['Add university graduation year']);

  const storyRes = await service.generateStory(
    validateWritingStoryRequest({
      subMode: 'short_story',
      premise: 'Midnight train to Sylhet'
    }),
    userA
  );
  assert.ok(storyRes.copyrightNotice.toLowerCase().includes('never reproduced'));

  // Cross-user isolation on saved documents
  const userADocs = await service.listDocuments(userA, {});
  assert.equal(userADocs.length, 3);
  const userBDocs = await service.listDocuments(userB, {});
  assert.equal(userBDocs.length, 0);

  const targetId = userADocs[0]!.id;
  await assert.rejects(
    () => service.updateUserDocument(targetId, userB, { title: 'Tampered' }),
    (err: any) => err?.statusCode === 403 && err?.code === 'FORBIDDEN'
  );
  await assert.rejects(
    () => service.deleteUserDocument(targetId, userB),
    (err: any) => err?.statusCode === 403 && err?.code === 'FORBIDDEN'
  );

  // Search, favorite toggle, and word/char count accuracy
  const updated = await service.updateUserDocument(targetId, userA, {
    title: 'Renamed Draft',
    content: 'One two three four',
    isFavorite: true
  });
  assert.equal(updated.wordCount, 4);
  assert.equal(updated.charCount, 18);
  assert.equal(updated.isFavorite, true);

  const favOnly = await service.listDocuments(userA, { favoritesOnly: true, q: 'renamed' });
  assert.equal(favOnly.length, 1);
  assert.equal(favOnly[0]!.id, targetId);

  assert.deepEqual(countWordsAndChars('   '), { wordCount: 0, charCount: 3 });
  assert.equal(await service.deleteUserDocument(targetId, userA), true);
});
