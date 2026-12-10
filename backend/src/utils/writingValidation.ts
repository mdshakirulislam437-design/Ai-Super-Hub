import type { RequestedProviderId } from '../types/api.types.ts';
import type {
  SocialPlatform,
  WritingArticleAction,
  WritingBlogAction,
  WritingCvTask,
  WritingDocumentKind,
  WritingEmailAction,
  WritingEmailCategory,
  WritingLength,
  WritingRewriteAction,
  WritingSocialAction,
  WritingStorySubMode,
  WritingToolType
} from '../types/writing.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

const VALID_PROVIDERS = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const VALID_LENGTHS = new Set<WritingLength>(['short', 'medium', 'long']);
const VALID_SOCIAL_PLATFORMS = new Set<SocialPlatform>([
  'facebook',
  'instagram',
  'youtube',
  'linkedin',
  'x',
  'tiktok'
]);
const VALID_ARTICLE_ACTIONS = new Set<WritingArticleAction>([
  'title_ideas',
  'outline',
  'complete_article',
  'intro_conclusion',
  'rewrite_improve',
  'grammar_spelling'
]);
const VALID_BLOG_ACTIONS = new Set<WritingBlogAction>([
  'title_ideas',
  'outline',
  'complete_blog',
  'meta_keywords',
  'intro_conclusion',
  'edit_rewrite'
]);
const VALID_EMAIL_CATEGORIES = new Set<WritingEmailCategory>([
  'professional',
  'business',
  'formal',
  'friendly',
  'followup',
  'request',
  'response'
]);
const VALID_EMAIL_ACTIONS = new Set<WritingEmailAction>([
  'draft_email',
  'subject_suggestions',
  'improve_email',
  'shorten_email'
]);
const VALID_SOCIAL_ACTIONS = new Set<WritingSocialAction>([
  'caption',
  'post_description',
  'video_description',
  'hashtags',
  'content_ideas',
  'promotional',
  'variations'
]);
const VALID_STORY_MODES = new Set<WritingStorySubMode>([
  'short_story',
  'fiction',
  'children_story',
  'dialogue',
  'character',
  'outline',
  'chapter_plan',
  'creative_assist'
]);
const VALID_CV_TASKS = new Set<WritingCvTask>([
  'cv_draft',
  'resume_improve',
  'professional_summary',
  'skills_section',
  'work_experience',
  'education_section',
  'cover_letter'
]);
const VALID_DOC_KINDS = new Set<WritingDocumentKind>([
  'report',
  'proposal',
  'business_plan',
  'meeting_summary',
  'project_description',
  'official_letter',
  'application',
  'general'
]);
const VALID_REWRITE_ACTIONS = new Set<WritingRewriteAction>([
  'rewrite',
  'improve_clarity',
  'fix_grammar',
  'fix_spelling',
  'shorten',
  'expand',
  'change_tone',
  'simplify',
  'to_bullets',
  'to_paragraphs'
]);
const VALID_TOOL_TYPES = new Set<WritingToolType>([
  'article',
  'blog',
  'email',
  'social',
  'story',
  'cv',
  'document',
  'rewrite'
]);

const MAX_PROMPT_LENGTH = 8_000;
const MAX_DRAFT_LENGTH = 30_000;
const MAX_DOCUMENT_CONTENT_LENGTH = 60_000;

export const SUPPORTED_WRITING_TONES = [
  'Professional',
  'Clear & Informative',
  'Conversational',
  'Formal',
  'Friendly',
  'Persuasive',
  'Storytelling',
  'Academic',
  'Concise'
] as const;

export function countWordsAndChars(text: string): { wordCount: number; charCount: number } {
  const charCount = text.length;
  const trimmed = text.trim();
  if (!trimmed) {
    return { wordCount: 0, charCount };
  }
  const wordCount = trimmed.split(/\s+/).filter(Boolean).length;
  return { wordCount, charCount };
}

function assertObject(rawBody: unknown): Record<string, unknown> {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  return rawBody as Record<string, unknown>;
}

function validateProviderId(raw: unknown): RequestedProviderId {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'auto';
  const norm = raw.trim().toLowerCase();
  if (!VALID_PROVIDERS.has(norm)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported provider: "${raw}".`);
  }
  return norm as RequestedProviderId;
}

function validateModelId(raw: unknown): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'general';
  return raw.trim().slice(0, 80);
}

function validateWritingLanguage(raw: unknown): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'en';
  const trimmed = raw.trim().slice(0, 32);
  const found = SUPPORTED_LANGUAGES.find((l) => l.code.toLowerCase() === trimmed.toLowerCase());
  return found ? found.code : trimmed;
}

function requireText(raw: unknown, field: string, minLen: number, maxLen: number): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be a string.`);
  }
  const trimmed = raw.trim();
  if (trimmed.length < minLen) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be at least ${minLen} characters.`);
  }
  if (trimmed.length > maxLen) {
    throw new AppHttpError(400, 'PAYLOAD_TOO_LARGE', `Field "${field}" exceeds ${maxLen} characters.`);
  }
  return trimmed;
}

function optionalText(raw: unknown, maxLen: number): string {
  if (typeof raw !== 'string') return '';
  return raw.trim().slice(0, maxLen);
}

function parseLength(raw: unknown): WritingLength {
  if (typeof raw === 'string') {
    const norm = raw.trim().toLowerCase() as WritingLength;
    if (VALID_LENGTHS.has(norm)) return norm;
  }
  return 'medium';
}

function parseEnum<T extends string>(raw: unknown, allowed: Set<T>, field: string, fallback: T): T {
  if (raw === undefined || raw === null || raw === '') return fallback;
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be a string.`);
  }
  const norm = raw.trim().toLowerCase() as T;
  if (!allowed.has(norm)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported ${field}: "${raw}".`);
  }
  return norm;
}

export interface ValidatedWritingCommon {
  provider: RequestedProviderId;
  model: string;
  targetLanguage: string;
  translateFromLanguage: string;
  tone: string;
  saveToHistory: boolean;
}

function parseCommon(body: Record<string, unknown>): ValidatedWritingCommon {
  return {
    provider: validateProviderId(body.provider),
    model: validateModelId(body.model),
    targetLanguage: validateWritingLanguage(body.targetLanguage ?? body.responseLanguage),
    translateFromLanguage: optionalText(body.translateFromLanguage, 32),
    tone: optionalText(body.tone, 60) || 'Professional',
    saveToHistory: body.saveToHistory !== false
  };
}

export interface ValidatedWritingArticleInput extends ValidatedWritingCommon {
  topic: string;
  action: WritingArticleAction;
  length: WritingLength;
  audience: string;
  keywords: string;
  includeHeadings: boolean;
  existingDraft: string;
}

export function validateWritingArticleRequest(rawBody: unknown): ValidatedWritingArticleInput {
  const body = assertObject(rawBody);
  const action = parseEnum(body.action, VALID_ARTICLE_ACTIONS, 'action', 'complete_article');
  const existingDraft = optionalText(body.existingDraft, MAX_DRAFT_LENGTH);
  const topic = optionalText(body.topic, MAX_PROMPT_LENGTH);
  if (!topic && !existingDraft) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide an article topic or existing draft text.');
  }
  return {
    ...parseCommon(body),
    topic: topic || 'Review or improve the supplied article draft',
    action,
    length: parseLength(body.length),
    audience: optionalText(body.audience, 160),
    keywords: optionalText(body.keywords, 400),
    includeHeadings: body.includeHeadings !== false,
    existingDraft
  };
}

export interface ValidatedWritingBlogInput extends ValidatedWritingCommon {
  topic: string;
  action: WritingBlogAction;
  length: WritingLength;
  audience: string;
  keywords: string;
  existingDraft: string;
}

export function validateWritingBlogRequest(rawBody: unknown): ValidatedWritingBlogInput {
  const body = assertObject(rawBody);
  const action = parseEnum(body.action, VALID_BLOG_ACTIONS, 'action', 'complete_blog');
  const existingDraft = optionalText(body.existingDraft, MAX_DRAFT_LENGTH);
  const topic = optionalText(body.topic, MAX_PROMPT_LENGTH);
  if (!topic && !existingDraft) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide a blog topic or existing blog draft.');
  }
  return {
    ...parseCommon(body),
    topic: topic || 'Edit or optimize the supplied blog draft',
    action,
    length: parseLength(body.length),
    audience: optionalText(body.audience, 160),
    keywords: optionalText(body.keywords, 400),
    existingDraft
  };
}

export interface ValidatedWritingEmailInput extends ValidatedWritingCommon {
  category: WritingEmailCategory;
  action: WritingEmailAction;
  recipient: string;
  subject: string;
  goalOrContext: string;
  existingEmail: string;
}

export function validateWritingEmailRequest(rawBody: unknown): ValidatedWritingEmailInput {
  const body = assertObject(rawBody);
  const category = parseEnum(body.category, VALID_EMAIL_CATEGORIES, 'category', 'professional');
  const action = parseEnum(body.action, VALID_EMAIL_ACTIONS, 'action', 'draft_email');
  const existingEmail = optionalText(body.existingEmail, MAX_DRAFT_LENGTH);
  const goalOrContext = optionalText(body.goalOrContext, MAX_PROMPT_LENGTH);
  if (!goalOrContext && !existingEmail) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide email purpose/context or existing email text.');
  }
  return {
    ...parseCommon(body),
    category,
    action,
    recipient: optionalText(body.recipient, 160),
    subject: optionalText(body.subject, 240),
    goalOrContext: goalOrContext || 'Improve the provided email',
    existingEmail
  };
}

export interface ValidatedWritingSocialInput extends ValidatedWritingCommon {
  platform: SocialPlatform;
  action: WritingSocialAction;
  topic: string;
  callToAction: string;
  existingText: string;
  variationCount: number;
}

export function validateWritingSocialRequest(rawBody: unknown): ValidatedWritingSocialInput {
  const body = assertObject(rawBody);
  const platform = parseEnum(body.platform, VALID_SOCIAL_PLATFORMS, 'platform', 'instagram');
  const action = parseEnum(body.action, VALID_SOCIAL_ACTIONS, 'action', 'caption');
  const variationRaw = Number(body.variationCount ?? 3);
  const variationCount = Number.isFinite(variationRaw) ? Math.max(1, Math.min(5, Math.round(variationRaw))) : 3;
  return {
    ...parseCommon(body),
    platform,
    action,
    topic: requireText(body.topic, 'topic', 2, MAX_PROMPT_LENGTH),
    callToAction: optionalText(body.callToAction, 240),
    existingText: optionalText(body.existingText, MAX_DRAFT_LENGTH),
    variationCount
  };
}

export interface ValidatedWritingStoryInput extends ValidatedWritingCommon {
  subMode: WritingStorySubMode;
  premise: string;
  genre: string;
  ageGroup: string;
  charactersHint: string;
  existingStory: string;
  length: WritingLength;
}

export function validateWritingStoryRequest(rawBody: unknown): ValidatedWritingStoryInput {
  const body = assertObject(rawBody);
  const subMode = parseEnum(body.subMode, VALID_STORY_MODES, 'subMode', 'short_story');
  const existingStory = optionalText(body.existingStory, MAX_DRAFT_LENGTH);
  const premise = optionalText(body.premise, MAX_PROMPT_LENGTH);
  if (!premise && !existingStory) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide a story premise or existing creative draft.');
  }
  return {
    ...parseCommon(body),
    subMode,
    premise: premise || 'Continue or assist with the creative draft',
    genre: optionalText(body.genre, 80) || 'General Fiction',
    ageGroup: optionalText(body.ageGroup, 60),
    charactersHint: optionalText(body.charactersHint, 600),
    existingStory,
    length: parseLength(body.length)
  };
}

export interface ValidatedWritingCvInput extends ValidatedWritingCommon {
  task: WritingCvTask;
  fullName: string;
  targetRole: string;
  providedExperience: string;
  providedEducation: string;
  providedSkills: string;
  existingResume: string;
  targetCompany: string;
}

export function validateWritingCvRequest(rawBody: unknown): ValidatedWritingCvInput {
  const body = assertObject(rawBody);
  const task = parseEnum(body.task, VALID_CV_TASKS, 'task', 'cv_draft');
  const targetRole = optionalText(body.targetRole, 180);
  const providedExperience = optionalText(body.providedExperience, MAX_DRAFT_LENGTH);
  const providedEducation = optionalText(body.providedEducation, 4000);
  const providedSkills = optionalText(body.providedSkills, 2000);
  const existingResume = optionalText(body.existingResume, MAX_DRAFT_LENGTH);
  if (!targetRole && !providedExperience && !existingResume && !providedSkills && !providedEducation) {
    throw new AppHttpError(
      400,
      'INVALID_REQUEST',
      'Provide your target role, experience, education, skills, or an existing resume to refine.'
    );
  }
  return {
    ...parseCommon(body),
    task,
    fullName: optionalText(body.fullName, 120),
    targetRole: targetRole || 'Target Role',
    providedExperience,
    providedEducation,
    providedSkills,
    existingResume,
    targetCompany: optionalText(body.targetCompany, 160)
  };
}

export interface ValidatedWritingDocumentInput extends ValidatedWritingCommon {
  docType: WritingDocumentKind;
  title: string;
  promptOrNotes: string;
  existingText: string;
  length: WritingLength;
}

export function validateWritingDocumentRequest(rawBody: unknown): ValidatedWritingDocumentInput {
  const body = assertObject(rawBody);
  const docType = parseEnum(body.docType, VALID_DOC_KINDS, 'docType', 'report');
  const promptOrNotes = optionalText(body.promptOrNotes, MAX_PROMPT_LENGTH);
  const existingText = optionalText(body.existingText, MAX_DRAFT_LENGTH);
  if (!promptOrNotes && !existingText) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide document instructions/notes or existing text.');
  }
  return {
    ...parseCommon(body),
    docType,
    title: optionalText(body.title, 180),
    promptOrNotes: promptOrNotes || 'Refine the provided document',
    existingText,
    length: parseLength(body.length)
  };
}

export interface ValidatedWritingRewriteInput extends ValidatedWritingCommon {
  text: string;
  action: WritingRewriteAction;
  targetTone: string;
  preserveMeaning: boolean;
}

export function validateWritingRewriteRequest(rawBody: unknown): ValidatedWritingRewriteInput {
  const body = assertObject(rawBody);
  const action = parseEnum(body.action, VALID_REWRITE_ACTIONS, 'action', 'rewrite');
  const text = requireText(body.text, 'text', 2, MAX_DRAFT_LENGTH);
  return {
    ...parseCommon(body),
    text,
    action,
    targetTone: optionalText(body.targetTone, 60) || optionalText(body.tone, 60) || 'Clear & Professional',
    preserveMeaning: body.preserveMeaning !== false
  };
}

export interface ValidatedSaveDocumentInput {
  title: string;
  toolType: WritingToolType;
  content: string;
  language: string;
  tone: string;
  isDraft: boolean;
  isFavorite: boolean;
}

export function validateSaveDocumentRequest(rawBody: unknown): ValidatedSaveDocumentInput {
  const body = assertObject(rawBody);
  const title = requireText(body.title, 'title', 1, 160);
  const content = typeof body.content === 'string' ? body.content.slice(0, MAX_DOCUMENT_CONTENT_LENGTH) : '';
  const toolType = parseEnum(body.toolType, VALID_TOOL_TYPES, 'toolType', 'document');
  return {
    title,
    toolType,
    content,
    language: validateWritingLanguage(body.language),
    tone: optionalText(body.tone, 60) || 'Professional',
    isDraft: body.isDraft !== false,
    isFavorite: body.isFavorite === true
  };
}

export interface ValidatedUpdateDocumentInput {
  title?: string;
  content?: string;
  language?: string;
  tone?: string;
  isDraft?: boolean;
  isFavorite?: boolean;
}

export function validateUpdateDocumentRequest(rawBody: unknown): ValidatedUpdateDocumentInput {
  const body = assertObject(rawBody);
  const patch: ValidatedUpdateDocumentInput = {};
  if (typeof body.title === 'string') {
    const trimmed = body.title.trim().slice(0, 160);
    if (!trimmed) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Document title cannot be empty.');
    }
    patch.title = trimmed;
  }
  if (typeof body.content === 'string') {
    if (body.content.length > MAX_DOCUMENT_CONTENT_LENGTH) {
      throw new AppHttpError(400, 'PAYLOAD_TOO_LARGE', `Document content exceeds ${MAX_DOCUMENT_CONTENT_LENGTH} chars.`);
    }
    patch.content = body.content;
  }
  if (typeof body.language === 'string' && body.language.trim()) {
    patch.language = validateWritingLanguage(body.language);
  }
  if (typeof body.tone === 'string' && body.tone.trim()) {
    patch.tone = body.tone.trim().slice(0, 60);
  }
  if (typeof body.isDraft === 'boolean') {
    patch.isDraft = body.isDraft;
  }
  if (typeof body.isFavorite === 'boolean') {
    patch.isFavorite = body.isFavorite;
  }
  return patch;
}
