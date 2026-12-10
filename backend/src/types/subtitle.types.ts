export type SubtitleLanguageCode = 'auto' | 'bn' | 'en' | 'hi' | 'ar' | 'ur' | 'fa' | 'es' | 'fr' | 'de';

export interface SubtitleWordTimingDto {
  word: string;
  startTimeMs: number;
  endTimeMs: number;
  confidence?: number;
}

export interface SubtitleSegmentDto {
  segmentId: string;
  startTimeMs: number;
  endTimeMs: number;
  durationMs: number;
  text: string;
  language: string;
  confidence?: number;
  wordTimings?: SubtitleWordTimingDto[];
}

export type SubtitleTranscriptionJobStatus =
  | 'queued'
  | 'processing'
  | 'completed'
  | 'failed'
  | 'cancelled';

export interface SubtitleTranscriptionJobDto {
  jobId: string;
  userId: string;
  projectId?: string;
  provider: string;
  status: SubtitleTranscriptionJobStatus;
  sourceFileName: string;
  sourceMimeType: string;
  sourceBytes: number;
  requestedLanguage: string;
  detectedLanguage?: string;
  supportsCancel: boolean;
  supportsWordTimestamps: boolean;
  hasWordTimestamps: boolean;
  segments: SubtitleSegmentDto[];
  errorMessage?: string;
  createdAt: string;
  updatedAt: string;
}

export interface SubtitleLanguageDto {
  code: Exclude<SubtitleLanguageCode, 'auto'>;
  displayName: string;
  nativeName: string;
  isRtl: boolean;
  supportedByProviders: string[];
}

export interface SttProviderCapabilityDto {
  providerId: string;
  displayName: string;
  available: boolean;
  supportsWordTimestamps: boolean;
  supportsLanguageAutoDetect: boolean;
  supportedLanguages: string[];
  maxUploadBytes: number;
  unavailableReason?: string;
}

export interface SubtitleLanguagesResponse {
  success: true;
  hasConfiguredProvider: boolean;
  maxUploadBytes: number;
  providers: SttProviderCapabilityDto[];
  supportedLanguages: SubtitleLanguageDto[];
  manualLanguages: SubtitleLanguageDto[];
}

export interface SubtitleJobResponse {
  success: true;
  job: SubtitleTranscriptionJobDto;
}
