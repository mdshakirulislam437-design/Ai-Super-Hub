import type { ProviderId } from './api.types.ts';

export type SearchProviderCategory =
  | 'general_web'
  | 'news'
  | 'academic'
  | 'official_government'
  | 'scientific_educational';

export type SearchProviderId =
  | 'tavily'
  | 'brave'
  | 'serper'
  | 'semantic_scholar'
  | 'openalex'
  | 'arxiv';

export type SourceType =
  | 'official'
  | 'academic'
  | 'news'
  | 'educational'
  | 'other';

export type ResearchReportStyle =
  | 'short'
  | 'standard'
  | 'detailed'
  | 'academic'
  | 'business'
  | 'educational';

export type ResearchModeId =
  | 'quick'
  | 'deep'
  | 'web_search'
  | 'topic_analysis'
  | 'source_verification'
  | 'comparison'
  | 'report_generator';

export type ResearchJobStatusId =
  | 'queued'
  | 'running'
  | 'paused'
  | 'completed'
  | 'failed'
  | 'cancelled';

export type ResearchStepStatusId =
  | 'pending'
  | 'running'
  | 'completed'
  | 'paused'
  | 'failed'
  | 'cancelled'
  | 'skipped';

export interface ResearchSourceDto {
  id: string;
  citationKey: string;
  title: string;
  publisher: string;
  url: string;
  publishedAt: string | null;
  retrievedAt: string;
  excerpt: string;
  researchTopic: string;
  sourceType: SourceType;
  providerId: SearchProviderId;
  providerCategory: SearchProviderCategory;
  reliabilityNote: string;
  queryUsed?: string;
}

export interface ResearchUploadedDocumentInput {
  id?: string;
  name: string;
  mimeType: string;
  sizeBytes: number;
  extractedText?: string;
  extractionStatus?: 'extracted' | 'partial' | 'unreadable' | 'unsupported';
  extractionNote?: string;
}

export interface ResearchDocumentFindingDto {
  documentId: string;
  citationKey: string;
  name: string;
  mimeType: string;
  extractionStatus: 'extracted' | 'partial' | 'unreadable' | 'unsupported';
  extractionNote: string;
  summary: string;
  keyFindings: string[];
}

export interface ResearchPlanStepDto {
  stepNumber: number;
  stepId: string;
  title: string;
  description: string;
  status: ResearchStepStatusId;
  outputSummary?: string;
  errorMessage?: string;
}

export interface ResearchPlanDto {
  planId: string;
  question: string;
  clarifiedObjective: string;
  language: string;
  subtopics: string[];
  recommendedCategories: SearchProviderCategory[];
  searchQueries: string[];
  steps: ResearchPlanStepDto[];
  generatedBy: 'ai_provider' | 'structural_fallback';
  providerUsed?: ProviderId;
  modelUsed?: string;
}

export interface ClaimAttributionDto {
  claim: string;
  supportingCitations: string[];
  conflictingCitations: string[];
  certainty: 'supported' | 'contested' | 'limited' | 'uncertain';
}

export interface SourceComparisonResultDto {
  commonFindings: string[];
  differentClaims: string[];
  conflictingInformation: string[];
  publicationDatesSummary: string[];
  evidenceQualityNotes: string[];
  missingInformation: string[];
  limitations: string[];
  claimAttributions: ClaimAttributionDto[];
  comparedCitationKeys: string[];
  generatedBy: 'ai_provider' | 'heuristic_comparison';
  providerUsed?: ProviderId;
  modelUsed?: string;
}

export interface ResearchAnalysisResultDto {
  summary: string;
  verifiedWebFindings: string[];
  uploadedDocumentFindings: string[];
  aiAnalysisAndSynthesis: string[];
  missingOrUncertainInformation: string[];
  verifiedCitationKeys: string[];
  unverifiedCitationKeys: string[];
  liveWebSearchAvailable: boolean;
  aiKnowledgeFallback: string | null;
  providerUsed?: ProviderId;
  modelUsed?: string;
}

export interface ResearchReportSectionDto {
  sectionNumber: number;
  key: string;
  title: string;
  content: string;
}

export interface ResearchReportDto {
  reportId: string;
  title: string;
  style: ResearchReportStyle;
  language: string;
  createdAt: string;
  generatedBy: 'ai_provider' | 'structured_compilation';
  providerUsed?: ProviderId;
  modelUsed?: string;
  sections: ResearchReportSectionDto[];
  references: ResearchSourceDto[];
  documentReferences: ResearchDocumentFindingDto[];
  limitationsNote: string;
}

export interface SearchProviderStatusDto {
  providerId: SearchProviderId;
  displayName: string;
  available: boolean;
  requiresApiKey: boolean;
  configurationStatus: string;
  categories: SearchProviderCategory[];
  note: string;
}

export interface ResearchCapabilitiesResponse {
  success: true;
  liveWebSearchAvailable: boolean;
  academicSearchAvailable: boolean;
  newsSearchAvailable: boolean;
  aiSynthesisAvailable: boolean;
  searchProviders: SearchProviderStatusDto[];
  supportedReportStyles: ResearchReportStyle[];
  limitationsNote: string;
}

export interface ResearchJobDto {
  jobId: string;
  userId: string;
  mode: 'quick' | 'deep';
  question: string;
  language: string;
  status: ResearchJobStatusId;
  progressPercent: number;
  currentStepIndex: number;
  steps: ResearchPlanStepDto[];
  plan?: ResearchPlanDto;
  sources: ResearchSourceDto[];
  documentFindings: ResearchDocumentFindingDto[];
  comparison?: SourceComparisonResultDto;
  analysis?: ResearchAnalysisResultDto;
  report?: ResearchReportDto;
  liveWebSearchAvailable: boolean;
  searchStatusMessage: string;
  errorMessage?: string;
  createdAt: string;
  updatedAt: string;
}

export interface ResearchHistoryItemDto {
  id: string;
  userId: string;
  title: string;
  originalQuestion: string;
  mode: 'quick' | 'deep';
  language: string;
  status: ResearchJobStatusId;
  liveWebSearchAvailable: boolean;
  plan?: ResearchPlanDto;
  sources: ResearchSourceDto[];
  documentFindings: ResearchDocumentFindingDto[];
  comparison?: SourceComparisonResultDto;
  analysis?: ResearchAnalysisResultDto;
  report?: ResearchReportDto;
  createdAt: string;
  updatedAt: string;
}

export interface ResearchChatMessageDto {
  role: 'user' | 'assistant';
  content: string;
}
