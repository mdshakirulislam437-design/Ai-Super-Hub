export type AudioTtsLanguageId = 'bn' | 'en' | 'hi' | 'ar' | 'ur' | 'fa' | 'es' | 'fr' | 'de';

export type AudioVoiceStyleId =
  | 'natural'
  | 'narration'
  | 'documentary'
  | 'educational'
  | 'calm'
  | 'energetic'
  | 'storytelling'
  | 'news'
  | 'conversational';

export type AudioTtsJobStatus =
  | 'queued'
  | 'processing'
  | 'completed'
  | 'failed'
  | 'cancelled';

export interface AudioVoiceOptionDto {
  voiceId: string;
  displayName: string;
  providerId: string;
  supportedLanguages: AudioTtsLanguageId[];
  supportedStyles: AudioVoiceStyleId[];
  genderLabel: 'neutral' | 'female' | 'male';
  voiceDescription: string;
  sampleAudioUri: string;
  available: boolean;
  voiceStyle: AudioVoiceStyleId;
  providerMetadata: Record<string, string>;
}

export interface AudioTtsProviderCapabilityDto {
  providerId: string;
  displayName: string;
  available: boolean;
  configurationStatus: string;
  supportsPreview: boolean;
  supportsCancellation: boolean;
  supportsPitch: boolean;
  supportsPronunciation: boolean;
  supportsWordTimings: boolean;
  maxCharactersPerSegment: number;
  supportsVoiceCloning: false;
  voiceCloningNote: string;
  supportedLanguages: AudioTtsLanguageId[];
  supportedStyles: AudioVoiceStyleId[];
  voices: AudioVoiceOptionDto[];
}

export interface AudioVoicesResponse {
  success: true;
  supportsVoiceCloning: false;
  voiceCloningMessage: string;
  providers: AudioTtsProviderCapabilityDto[];
  voices: AudioVoiceOptionDto[];
}

export interface AudioBatchSegmentResultDto {
  segmentId: string;
  order: number;
  status: AudioTtsJobStatus;
  jobId: string;
  audioUri: string;
  mimeType: string;
  durationMs: number;
  pauseBeforeMs: number;
  voiceId: string;
  language: AudioTtsLanguageId;
  style: AudioVoiceStyleId;
  errorMessage?: string;
}

export interface AudioTtsJobDto {
  jobId: string;
  userId: string;
  projectId: string;
  provider: string;
  voiceId: string;
  language: AudioTtsLanguageId;
  style: AudioVoiceStyleId;
  text: string;
  speed: number;
  pitch?: number;
  pronunciationHint?: string;
  status: AudioTtsJobStatus;
  supportsCancel: boolean;
  isPreview: boolean;
  audioUri: string;
  mimeType: string;
  durationMs: number;
  errorMessage?: string;
  batchJobId?: string;
  segmentOrder?: number;
  pauseBeforeMs?: number;
  segmentResults?: AudioBatchSegmentResultDto[];
  createdAt: string;
  updatedAt: string;
}

export interface AudioTtsJobResponse {
  success: true;
  job: AudioTtsJobDto;
}

export interface AudioPreviewResponse {
  success: true;
  job: AudioTtsJobDto;
}

export interface AudioBatchTtsResponse {
  success: true;
  job: AudioTtsJobDto;
}

export interface AudioHistoryResponse {
  success: true;
  items: AudioTtsJobDto[];
}

export interface AudioDeleteHistoryResponse {
  success: true;
  deletedId: string;
}
