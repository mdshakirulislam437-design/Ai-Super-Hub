import type { ProviderId } from './api.types.ts';
import type { SupportedLanguageEntry } from '../utils/validation.ts';

export type WritingToolType =
  | 'article'
  | 'blog'
  | 'email'
  | 'social'
  | 'story'
  | 'cv'
  | 'document'
  | 'rewrite';

export type WritingLength = 'short' | 'medium' | 'long';

export type SocialPlatform =
  | 'facebook'
  | 'instagram'
  | 'youtube'
  | 'linkedin'
  | 'x'
  | 'tiktok';

export type WritingArticleAction =
  | 'title_ideas'
  | 'outline'
  | 'complete_article'
  | 'intro_conclusion'
  | 'rewrite_improve'
  | 'grammar_spelling';

export type WritingBlogAction =
  | 'title_ideas'
  | 'outline'
  | 'complete_blog'
  | 'meta_keywords'
  | 'intro_conclusion'
  | 'edit_rewrite';

export type WritingEmailCategory =
  | 'professional'
  | 'business'
  | 'formal'
  | 'friendly'
  | 'followup'
  | 'request'
  | 'response';

export type WritingEmailAction =
  | 'draft_email'
  | 'subject_suggestions'
  | 'improve_email'
  | 'shorten_email';

export type WritingSocialAction =
  | 'caption'
  | 'post_description'
  | 'video_description'
  | 'hashtags'
  | 'content_ideas'
  | 'promotional'
  | 'variations';

export type WritingStorySubMode =
  | 'short_story'
  | 'fiction'
  | 'children_story'
  | 'dialogue'
  | 'character'
  | 'outline'
  | 'chapter_plan'
  | 'creative_assist';

export type WritingCvTask =
  | 'cv_draft'
  | 'resume_improve'
  | 'professional_summary'
  | 'skills_section'
  | 'work_experience'
  | 'education_section'
  | 'cover_letter';

export type WritingDocumentKind =
  | 'report'
  | 'proposal'
  | 'business_plan'
  | 'meeting_summary'
  | 'project_description'
  | 'official_letter'
  | 'application'
  | 'general';

export type WritingRewriteAction =
  | 'rewrite'
  | 'improve_clarity'
  | 'fix_grammar'
  | 'fix_spelling'
  | 'shorten'
  | 'expand'
  | 'change_tone'
  | 'simplify'
  | 'to_bullets'
  | 'to_paragraphs';

export interface WritingCapabilitiesResponse {
  success: true;
  aiWritingAvailable: boolean;
  supportedLanguages: SupportedLanguageEntry[];
  supportedSocialPlatforms: SocialPlatform[];
  supportedTones: string[];
  supportedLengths: WritingLength[];
  limitationsNote: string;
  honestyNotices: {
    seoDisclaimer: string;
    cvTruthfulnessNotice: string;
    storyCopyrightNotice: string;
  };
}

export interface WritingDocumentDto {
  id: string;
  userId: string;
  title: string;
  toolType: WritingToolType;
  content: string;
  language: string;
  tone: string;
  isFavorite: boolean;
  isDraft: boolean;
  wordCount: number;
  charCount: number;
  provider?: ProviderId;
  model?: string;
  createdAt: string;
  updatedAt: string;
}

export interface WritingGenerationBaseResponse {
  success: true;
  toolType: WritingToolType;
  title: string;
  content: string;
  language: string;
  wordCount: number;
  charCount: number;
  provider: ProviderId;
  model: string;
  savedDocumentId?: string;
  createdAt: string;
}

export interface WritingArticleResponse extends WritingGenerationBaseResponse {
  action: WritingArticleAction;
  titleSuggestions: string[];
  outline: string[];
  headings: string[];
  grammarNotes: string[];
}

export interface WritingBlogResponse extends WritingGenerationBaseResponse {
  action: WritingBlogAction;
  titleIdeas: string[];
  outline: string[];
  metaDescription: string;
  keywordSuggestions: string[];
  seoDisclaimer: string;
}

export interface WritingEmailResponse extends WritingGenerationBaseResponse {
  category: WritingEmailCategory;
  action: WritingEmailAction;
  subjectSuggestions: string[];
}

export interface WritingSocialResponse extends WritingGenerationBaseResponse {
  platform: SocialPlatform;
  action: WritingSocialAction;
  hashtags: string[];
  variations: string[];
  contentIdeas: string[];
}

export interface WritingStoryResponse extends WritingGenerationBaseResponse {
  subMode: WritingStorySubMode;
  outline: string[];
  characterProfiles: string[];
  copyrightNotice: string;
}

export interface WritingCvResponse extends WritingGenerationBaseResponse {
  task: WritingCvTask;
  missingDetailsChecklist: string[];
  truthfulnessNotice: string;
}

export interface WritingDocumentResponse extends WritingGenerationBaseResponse {
  docType: WritingDocumentKind;
  sections: string[];
}

export interface WritingRewriteResponse extends WritingGenerationBaseResponse {
  action: WritingRewriteAction;
  originalText: string;
  changesSummary: string[];
  meaningPreservedNote: string;
}
