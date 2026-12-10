import type {
  AudioTtsJobDto,
  AudioTtsProviderCapabilityDto,
  AudioVoiceOptionDto
} from './audio.types.ts';
import type {
  SttProviderCapabilityDto,
  SubtitleLanguageDto,
  SubtitleTranscriptionJobDto
} from './subtitle.types.ts';

export type VoiceHistoryKind = 'tts' | 'stt' | 'translation' | 'voice_chat';

export interface VoiceTranslationJobDto {
  jobId: string;
  userId: string;
  projectId: string;
  provider: string;
  model: string;
  sourceLanguage: string;
  targetLanguage: string;
  sourceText: string;
  translatedText: string;
  status: 'completed' | 'failed' | 'cancelled';
  errorMessage?: string;
  createdAt: string;
  updatedAt: string;
}

export interface VoiceHistoryItemDto {
  historyId: string;
  jobId: string;
  userId: string;
  projectId: string;
  kind: VoiceHistoryKind;
  title: string;
  text: string;
  translatedText?: string;
  language: string;
  targetLanguage?: string;
  voiceId: string;
  provider: string;
  durationMs: number;
  hasTimestamps: boolean;
  audioUri: string;
  createdAt: string;
}

export interface VoiceCapabilitiesResponse {
  success: true;
  supportsRealtimeStreaming: false;
  voiceChatModeLabel: string;
  realtimeStreamingNote: string;
  supportsVoiceCloning: false;
  voiceCloningMessage: string;
  sttAvailable: boolean;
  ttsAvailable: boolean;
  translationAvailable: boolean;
  maxAudioUploadBytes: number;
  sttProviders: SttProviderCapabilityDto[];
  ttsProviders: AudioTtsProviderCapabilityDto[];
  voices: AudioVoiceOptionDto[];
  supportedLanguages: SubtitleLanguageDto[];
}

export interface VoiceTranslateResponse {
  success: true;
  job: VoiceTranslationJobDto;
}

export interface VoiceJobLookupResponse {
  success: true;
  kind: 'stt' | 'tts' | 'translation';
  job: SubtitleTranscriptionJobDto | AudioTtsJobDto | VoiceTranslationJobDto;
}

export interface VoiceHistoryResponse {
  success: true;
  items: VoiceHistoryItemDto[];
}

export interface VoiceDeleteHistoryResponse {
  success: true;
  deletedId: string;
}
