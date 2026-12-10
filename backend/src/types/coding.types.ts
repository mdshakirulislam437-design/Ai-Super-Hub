import type { ProviderId, RequestedProviderId } from './api.types.ts';

export type CodingTaskMode =
  | 'generate'
  | 'explain'
  | 'debug'
  | 'review'
  | 'refactor'
  | 'convert'
  | 'sql'
  | 'regex'
  | 'api'
  | 'project_plan';

export type CodingExplainStyle =
  | 'simple'
  | 'detailed'
  | 'line_by_line'
  | 'function_by_function'
  | 'variables_state'
  | 'architecture';

export type CodingSeverity = 'Critical' | 'High' | 'Medium' | 'Low' | 'Suggestion';

export interface CodingReviewFindingDto {
  severity: CodingSeverity;
  category: string;
  title: string;
  explanation: string;
  whyItMatters: string;
  lineHint?: string;
  suggestedFix?: string;
  isSpeculative: boolean;
}

export interface CodingCapabilitiesResponse {
  success: boolean;
  aiCodingAvailable: boolean;
  executionSandboxAvailable: boolean;
  executionSafetyNote: string;
  supportedLanguages: string[];
  limitationsNote: string;
}

export interface CodingGenerateResponse {
  success: boolean;
  historyId: string;
  title: string;
  language: string;
  framework: string;
  platform: string;
  generatedCode: string;
  explanation: string;
  frameworkDisclaimer: string;
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  isAiGenerated: true;
  createdAt: string;
}

export interface CodingExplainResponse {
  success: boolean;
  historyId: string;
  language: string;
  explainStyle: CodingExplainStyle;
  responseLanguage: string;
  originalCode: string;
  summary: string;
  explanation: string;
  lineBreakdown: string[];
  functionBreakdown: string[];
  variableNotes: string[];
  architectureNotes: string[];
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingDebugResponse {
  success: boolean;
  historyId: string;
  language: string;
  originalCode: string;
  likelyCauses: string[];
  problemExplanation: string;
  correctedCode: string;
  changeSummary: string[];
  stillRequiresTesting: string[];
  fixedClaimDisclaimer: string;
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingReviewResponse {
  success: boolean;
  historyId: string;
  language: string;
  originalCode: string;
  overallSummary: string;
  findings: CodingReviewFindingDto[];
  speculativeNote: string;
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingRefactorResponse {
  success: boolean;
  historyId: string;
  language: string;
  originalCode: string;
  refactoredCode: string;
  changeSummary: string[];
  potentialBehaviorChanges: string[];
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingConvertResponse {
  success: boolean;
  historyId: string;
  sourceLanguage: string;
  targetLanguage: string;
  sourceFramework: string;
  targetFramework: string;
  originalCode: string;
  convertedCode: string;
  incompatibleFeatures: string[];
  manualChangesRequired: string[];
  conversionDisclaimer: string;
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingSqlResponse {
  success: boolean;
  historyId: string;
  dialect: string;
  taskKind: string;
  sqlOutput: string;
  explanation: string;
  indexSuggestions: string[];
  safetyWarnings: string[];
  destructiveExecutionBlocked: true;
  executionStatus: 'not_executed';
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingRegexExampleDto {
  sample: string;
  shouldMatch: boolean;
  note: string;
}

export interface CodingRegexResponse {
  success: boolean;
  historyId: string;
  flavor: string;
  pattern: string;
  flags: string;
  explanation: string;
  testExamples: CodingRegexExampleDto[];
  edgeCases: string[];
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingApiAssistantResponse {
  success: boolean;
  historyId: string;
  taskKind: string;
  language: string;
  endpointSummary: string;
  codeOrSpec: string;
  requestExample: string;
  responseExample: string;
  authNotes: string;
  secretPlaceholderNotice: string;
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingProjectFileDto {
  path: string;
  content?: string;
}

export interface CodingProjectPlanResponse {
  success: boolean;
  historyId: string;
  projectTitle: string;
  architectureSummary: string;
  fileTree: string[];
  modulesPlan: string[];
  generatedFilePath?: string;
  generatedFileContent?: string;
  dependencyNotes: string[];
  setupInstructions: string[];
  implementationChecklist: string[];
  inspectedFilesCount: number;
  inspectionScopeNote: string;
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface CodingHistoryItemDto {
  id: string;
  userId: string;
  title: string;
  mode: CodingTaskMode;
  prompt: string;
  language: string;
  framework: string;
  codeSnippet: string;
  explanation: string;
  reviewSummary?: string;
  projectReference?: string;
  isFavorite: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CodingBaseRequest {
  provider?: RequestedProviderId;
  model?: string;
  responseLanguage?: string;
  projectReference?: string;
}
