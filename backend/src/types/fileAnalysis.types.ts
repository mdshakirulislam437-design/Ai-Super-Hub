import type { ProviderId, RequestedProviderId } from './api.types.ts';

export type SupportedFileFormat =
  | 'pdf'
  | 'docx'
  | 'txt'
  | 'md'
  | 'xlsx'
  | 'csv'
  | 'pptx'
  | 'jpg'
  | 'jpeg'
  | 'png'
  | 'webp';

export type FileCategory = 'document' | 'spreadsheet' | 'presentation' | 'image';

export type FileAnalysisTask =
  | 'summary'
  | 'explain'
  | 'important_info'
  | 'key_topics'
  | 'bullets'
  | 'qa_set'
  | 'entities'
  | 'compare_sections'
  | 'spreadsheet_explain'
  | 'spreadsheet_anomalies'
  | 'presentation_summary'
  | 'slide_breakdown'
  | 'image_ocr'
  | 'image_summary'
  | 'image_diagram'
  | 'custom';

export interface StoredUploadedFileDto {
  id: string;
  userId: string;
  fileName: string;
  serverFileName: string;
  displayLabel: string;
  extension: SupportedFileFormat;
  category: FileCategory;
  mimeType: string;
  sizeBytes: number;
  scanStatus: 'validated_clean';
  retentionDays: number;
  downloadPath: string;
  extractedText: string;
  extractionStatus: 'extracted' | 'partial' | 'unreadable';
  extractionNote: string;
  pageCount?: number;
  slideCount?: number;
  sheetNames: string[];
  rowCount?: number;
  columnCount?: number;
  createdAt: string;
  expiresAt: string;
}

export interface FileAnalysisHistoryItemDto {
  id: string;
  userId: string;
  fileIds: string[];
  fileNames: string[];
  task: string;
  title: string;
  resultText: string;
  references: string[];
  isSaved: boolean;
  provider?: ProviderId;
  model?: string;
  createdAt: string;
}

export interface FileAnalysisCapabilitiesResponse {
  success: true;
  aiAnalysisAvailable: boolean;
  visionOcrAvailable: boolean;
  supportedFormats: {
    documents: string[];
    spreadsheets: string[];
    presentations: string[];
    images: string[];
  };
  maxFileSizeBytes: number;
  maxImageUploadBytes: number;
  maxExtractedChars: number;
  storageQuotaBytes: number;
  retentionDays: number;
  limitationsNote: string;
}

export interface RegisterFileRequest {
  fileName: string;
  displayLabel?: string;
  mimeType: string;
  sizeBytes: number;
  extractedText?: string;
  extractionStatus?: 'extracted' | 'partial' | 'unreadable';
  extractionNote?: string;
  headerHex?: string;
  pageCount?: number;
  slideCount?: number;
  sheetNames?: string[];
  rowCount?: number;
  columnCount?: number;
}

export interface AnalyzeFileRequest {
  fileId?: string;
  fileName: string;
  category: FileCategory;
  extractedText: string;
  extractionNote?: string;
  task: FileAnalysisTask;
  question?: string;
  responseLanguage?: string;
  provider?: RequestedProviderId;
  model?: string;
}

export interface AnalyzeFileResponse {
  success: true;
  historyItem: FileAnalysisHistoryItemDto;
  answerPresentInSource: boolean;
  references: string[];
  resultText: string;
  provider: ProviderId;
  model: string;
}

export interface FileChatTurnDto {
  role: 'user' | 'assistant';
  content: string;
}

export interface FileChatRequest {
  fileIds?: string[];
  files: Array<{
    fileId?: string;
    fileName: string;
    category: FileCategory;
    extractedText: string;
  }>;
  question: string;
  history?: FileChatTurnDto[];
  responseLanguage?: string;
  provider?: RequestedProviderId;
  model?: string;
}

export interface FileChatResponse {
  success: true;
  answer: string;
  answerFoundInFiles: boolean;
  references: string[];
  provider: ProviderId;
  model: string;
  historyItemId: string;
}

export interface CompareFilesRequest {
  files: Array<{
    fileId?: string;
    fileName: string;
    category: FileCategory;
    extractedText: string;
    extractionStatus?: string;
  }>;
  focus?: string;
  responseLanguage?: string;
  provider?: RequestedProviderId;
  model?: string;
}

export interface CompareFilesResponse {
  success: true;
  comparable: boolean;
  unreadableFiles: string[];
  comparisonSummary: string;
  commonPoints: string[];
  differences: string[];
  references: string[];
  provider?: ProviderId;
  model?: string;
  historyItem?: FileAnalysisHistoryItemDto;
}

export interface AnalyzeImageFileRequest {
  fileName: string;
  mimeType: string;
  imageBase64: string;
  task: 'image_ocr' | 'image_summary' | 'image_diagram' | 'custom';
  question?: string;
  responseLanguage?: string;
  provider?: RequestedProviderId;
  model?: string;
}

export interface AnalyzeImageFileResponse {
  success: true;
  fileName: string;
  observations: string;
  extractedText: string;
  uncertainInterpretations: string;
  answer: string;
  provider: ProviderId;
  model: string;
  historyItem: FileAnalysisHistoryItemDto;
}
