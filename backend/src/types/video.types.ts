import type { ProviderId, RequestedProviderId } from './api.types.ts';

export type VideoGenerationType = 'text_to_video' | 'image_to_video' | 'storyboard';

export type VideoJobStatus =
  | 'draft'
  | 'queued'
  | 'submitting'
  | 'processing'
  | 'completed'
  | 'failed'
  | 'cancelled';

export type VideoAspectRatioId = '9:16' | '16:9' | '1:1' | '4:5';
export type VideoQualityId = 'standard' | 'high';

export type VideoStyleId =
  | 'cinematic'
  | 'realistic'
  | 'documentary'
  | 'animation'
  | 'cartoon'
  | 'nature'
  | 'commercial'
  | 'travel'
  | 'educational'
  | 'fantasy'
  | 'custom';

export type PromptEnhanceMode =
  | 'enhance'
  | 'simplify'
  | 'cinematic'
  | 'realistic'
  | 'translate';

export interface VideoProviderCapabilitiesDto {
  providerId: string;
  displayName: string;
  available: boolean;
  configurationStatus: string;
  supportsTextToVideo: boolean;
  supportsImageToVideo: boolean;
  supportsMultiSceneStoryboard: boolean;
  supportsJobCancellation: boolean;
  supportsPromptEnhance: boolean;
  reportsProgress: boolean;
  textToVideoModels: string[];
  imageToVideoModels: string[];
  supportedAspectRatios: VideoAspectRatioId[];
  supportedDurationsSec: number[];
  supportedQualities: VideoQualityId[];
  supportedStyles: VideoStyleId[];
  pricingNote?: string;
}

export interface VideoGenerateRequestBody {
  projectId?: string;
  prompt?: string;
  sceneDescription?: string;
  subject?: string;
  environment?: string;
  lighting?: string;
  cameraMovement?: string;
  visualStyle?: string;
  customStyle?: string;
  motionDescription?: string;
  durationSec?: number;
  aspectRatio?: string;
  quality?: string;
  provider?: string;
  model?: string;
}

export interface ImageToVideoRequestBody {
  projectId?: string;
  prompt?: string;
  motionInstructions?: string;
  cameraMovement?: string;
  imageBase64?: string;
  mimeType?: string;
  sourceImageRef?: string;
  durationSec?: number;
  aspectRatio?: string;
  quality?: string;
  provider?: string;
  model?: string;
}

export interface StoryboardSceneRequestItem {
  sceneId?: string;
  order?: number;
  prompt?: string;
  motionInstructions?: string;
  imageBase64?: string;
  mimeType?: string;
  sourceImageRef?: string;
  durationSec?: number;
}

export interface StoryboardRequestBody {
  projectId?: string;
  aspectRatio?: string;
  quality?: string;
  visualStyle?: string;
  provider?: string;
  model?: string;
  scenes?: StoryboardSceneRequestItem[];
}

export interface PromptEnhanceRequestBody {
  prompt?: string;
  mode?: string;
  targetLanguage?: string;
  provider?: string;
  model?: string;
}

export interface VideoGenerationJobDto {
  generationId: string;
  userId: string;
  projectId: string;
  storyboardId?: string;
  sceneOrder?: number;
  provider: string;
  model: string;
  generationType: VideoGenerationType;
  prompt: string;
  sourceImage: string;
  generatedVideoUri: string;
  thumbnailUri: string;
  aspectRatio: VideoAspectRatioId;
  quality: VideoQualityId;
  style: VideoStyleId;
  duration: number;
  resolution?: string;
  progressPercent?: number;
  status: VideoJobStatus;
  supportsCancel: boolean;
  isDemo: boolean;
  errorMessage?: string;
  createdAt: string;
  updatedAt: string;
}

export interface VideoPromptEnhanceResponse {
  success: true;
  originalPrompt: string;
  enhancedPrompt: string;
  mode: PromptEnhanceMode;
  provider: ProviderId | string;
  model: string;
}

export interface VideoCapabilitiesResponse {
  success: true;
  maxUploadBytes: number;
  promptEnhanceAvailable: boolean;
  providers: VideoProviderCapabilitiesDto[];
}

export interface VideoJobSubmitResponse {
  success: true;
  job: VideoGenerationJobDto;
}

export interface StoryboardSubmitResponse {
  success: true;
  storyboardId: string;
  executionMode: 'native_multi_scene' | 'individual_clips';
  jobs: VideoGenerationJobDto[];
}

export interface VideoHistoryListResponse {
  success: true;
  items: VideoGenerationJobDto[];
}

export type RequestedVideoProviderId = RequestedProviderId | 'custom_video';
