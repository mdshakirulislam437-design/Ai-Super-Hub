export type ProviderId = 'gemini' | 'openai' | 'claude' | 'deepseek' | 'other';
export type RequestedProviderId = 'auto' | ProviderId;

export type ProviderHealthStatus =
  | 'CONNECTED'
  | 'AVAILABLE'
  | 'CONFIGURATION_REQUIRED'
  | 'TEMPORARILY_UNAVAILABLE'
  | 'RATE_LIMITED';

export type ModelCategoryId =
  | 'auto'
  | 'general'
  | 'fast'
  | 'advanced'
  | 'reasoning'
  | 'research';

export type ProviderCapability =
  | 'CHAT'
  | 'FAST'
  | 'ADVANCED'
  | 'REASONING'
  | 'RESEARCH'
  | 'CODING'
  | 'MULTILINGUAL'
  | 'IMAGE_INPUT'
  | 'STREAMING';

export type SubscriptionPlanTier = 'free' | 'basic' | 'premium' | 'premium_monthly' | 'premium_6_months';

export type TaskType =
  | 'general'
  | 'fast'
  | 'advanced'
  | 'reasoning'
  | 'research'
  | 'coding'
  | 'translation'
  | 'writing'
  | 'study'
  | 'productivity'
  | 'workspace'
  | 'image_input';

export interface ChatContextMessage {
  role: 'user' | 'assistant';
  content: string;
}

export interface ChatAttachmentMeta {
  name: string;
  mimeType: string;
  sizeBytes: number;
}

export interface ChatRequestBody {
  conversationId?: string;
  message?: string;
  messages?: ChatContextMessage[];
  provider?: string;
  selectedProvider?: string;
  model?: string;
  selectedModel?: string;
  responseLanguage?: string;
  context?: ChatContextMessage[];
  attachments?: ChatAttachmentMeta[];
  stream?: boolean;
}

export interface ChatSuccessResponse {
  success: true;
  conversationId: string;
  provider: ProviderId;
  model: string;
  message: string;
  detectedLanguage?: string;
  fallbackUsed?: boolean;
  routingNotice?: string;
  streamingSupported?: boolean;
}

export interface ApiErrorDetail {
  code: string;
  message: string;
}

export interface ApiErrorResponse {
  success: false;
  error: ApiErrorDetail;
}

export interface ChatStreamChunkDto {
  delta?: string;
  conversationId?: string;
  provider?: ProviderId;
  model?: string;
  detectedLanguage?: string;
  fallbackUsed?: boolean;
  routingNotice?: string;
  done: boolean;
  error?: ApiErrorDetail;
}

export interface ProviderModelDescriptor {
  id: string;
  displayName: string;
  description: string;
  categoryId: Exclude<ModelCategoryId, 'auto'>;
  capabilities: ProviderCapability[];
  supportsStreaming: boolean;
}

export interface MultilingualCapabilityInfo {
  supportsAutoDetect: boolean;
  supportedLanguagesCount: number;
  note: string;
}

export interface ProviderStatusDto {
  providerId: ProviderId;
  displayName: string;
  available: boolean;
  healthStatus: ProviderHealthStatus;
  configurationStatus: string;
  supportsStreaming: boolean;
  lastCheckedAt?: string;
  capabilities: ProviderCapability[];
  multilingual: MultilingualCapabilityInfo;
  models: ProviderModelDescriptor[];
}

export interface ProvidersResponse {
  success: true;
  streamingEnabled: boolean;
  providers: ProviderStatusDto[];
}

export interface HealthResponse {
  status: 'ok';
  service: string;
  timestamp: string;
}

export interface AuthenticatedUser {
  uid: string;
  email?: string;
  tier: SubscriptionPlanTier;
  isDevBypass: boolean;
  isAdmin?: boolean;
  tokenIatMs?: number;
}

export interface ProviderChatInput {
  modelId: string;
  userMessage: string;
  systemPrompt: string;
  context: ChatContextMessage[];
  timeoutMs: number;
  temperature?: number;
  abortSignal?: AbortSignal;
}

export interface ProviderChatOutput {
  text: string;
  modelId: string;
  providerId: ProviderId;
}

export interface ConversationDto {
  id: string;
  userId: string;
  title: string;
  lastMessage: string;
  messageCount: number;
  selectedModel: string;
  selectedProvider: string;
  language: string;
  isPinned: boolean;
  isArchived: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ConversationMessageDto {
  id: string;
  conversationId: string;
  clientMessageId: string;
  role: 'user' | 'assistant' | 'system';
  content: string;
  model: string;
  attachments: ChatAttachmentMeta[];
  status: 'pending' | 'sent' | 'error';
  timestamp: string;
}

export interface PaginatedConversationsResponse {
  success: true;
  conversations: ConversationDto[];
  nextCursor: string | null;
  hasMore: boolean;
}

export interface PaginatedMessagesResponse {
  success: true;
  conversationId: string;
  messages: ConversationMessageDto[];
  nextCursor: string | null;
  hasMore: boolean;
}

export type ImageOperationType =
  | 'generate'
  | 'analyze'
  | 'edit'
  | 'image_to_image'
  | 'variations'
  | 'background_remove'
  | 'upscale';

export type ImageStyleId =
  | 'realistic'
  | 'artistic'
  | 'illustration'
  | 'cartoon'
  | 'anime'
  | 'cinematic'
  | '3d'
  | 'minimalist'
  | 'watercolor'
  | 'digital_art'
  | 'photography'
  | 'oil_painting'
  | 'poster'
  | 'logo_concept'
  | 'product_photography'
  | 'nature'
  | 'documentary';

export type ImageAspectRatioId =
  | 'square'
  | 'portrait'
  | 'landscape'
  | '1:1'
  | '16:9'
  | '9:16'
  | '4:5'
  | '3:2'
  | 'original';

export type ImageQualityId = 'standard' | 'high';
export type ImageVariationTypeId = 'creative' | 'style' | 'composition' | 'lighting' | 'background';
export type ImageJobStatusId = 'queued' | 'processing' | 'completed' | 'failed' | 'cancelled';

export interface ProviderImageCapabilities {
  providerId: ProviderId;
  displayName: string;
  available: boolean;
  configurationStatus: string;
  supportsGeneration: boolean;
  supportsAnalysis: boolean;
  supportsEditing: boolean;
  supportsImageToImage: boolean;
  supportsVariations?: boolean;
  supportsBackgroundRemove?: boolean;
  supportsUpscale?: boolean;
  supportsNegativePrompt?: boolean;
  maxBatchSize?: number;
  generationModels: string[];
  analysisModels: string[];
  editingModels: string[];
  supportedStyles: ImageStyleId[];
  supportedAspectRatios: ImageAspectRatioId[];
  supportedQualities: ImageQualityId[];
  supportedSizes?: string[];
  supportedEditModes: string[];
  supportedVisionTasks: string[];
}

export interface ImageGenerateRequestBody {
  prompt?: string;
  negativePrompt?: string;
  provider?: string;
  model?: string;
  style?: string;
  aspectRatio?: string;
  size?: string;
  quality?: string;
  count?: number;
  projectId?: string;
}

export interface ImageAnalysisFollowUpTurn {
  question: string;
  answer: string;
}

export interface ImageAnalyzeRequestBody {
  prompt?: string;
  provider?: string;
  model?: string;
  imageBase64?: string;
  mimeType?: string;
  taskType?: string;
  followUpContext?: ImageAnalysisFollowUpTurn[];
}

export interface ImageEditRequestBody {
  prompt?: string;
  provider?: string;
  model?: string;
  imageBase64?: string;
  mimeType?: string;
  editMode?: string;
  mode?: 'edit' | 'image_to_image';
  aspectRatio?: string;
  style?: string;
  strength?: number;
  projectId?: string;
  parentImageId?: string;
}

export interface ImageVariationsRequestBody {
  provider?: string;
  model?: string;
  imageBase64?: string;
  mimeType?: string;
  variationType?: string;
  prompt?: string;
  style?: string;
  count?: number;
  projectId?: string;
  parentImageId?: string;
}

export interface ImageBackgroundRemoveRequestBody {
  provider?: string;
  model?: string;
  imageBase64?: string;
  mimeType?: string;
  outputFormat?: string;
  projectId?: string;
  parentImageId?: string;
}

export interface ImageUpscaleRequestBody {
  provider?: string;
  model?: string;
  imageBase64?: string;
  mimeType?: string;
  scaleFactor?: number;
  detailEnhancement?: number;
  noiseReduction?: number;
  sharpening?: number;
  projectId?: string;
  parentImageId?: string;
}

export interface ImageHistoryItemDto {
  id: string;
  userId: string;
  prompt: string;
  provider: ProviderId;
  model: string;
  storageRef: string;
  createdAt: string;
  imageType: ImageOperationType;
  isFavorite: boolean;
  style?: ImageStyleId;
  aspectRatio?: ImageAspectRatioId;
  mimeType: string;
  width?: number;
  height?: number;
  projectId?: string;
  parentImageId?: string;
  processingMethod?: string;
}

export interface ImageGeneratedVariantDto {
  id: string;
  imageBase64: string;
  mimeType: string;
  storageRef: string;
  revisedPrompt?: string;
  historyItem: ImageHistoryItemDto;
}

export interface ImageGenerateResponse {
  success: true;
  id: string;
  jobId?: string;
  provider: ProviderId;
  model: string;
  prompt: string;
  imageBase64: string;
  mimeType: string;
  storageRef: string;
  createdAt: string;
  revisedPrompt?: string;
  historyItem: ImageHistoryItemDto;
  variants?: ImageGeneratedVariantDto[];
}

export interface ImageAnalyzeResponse {
  success: true;
  id: string;
  provider: ProviderId;
  model: string;
  prompt: string;
  analysis: string;
  mimeType: string;
  createdAt: string;
  historyItem: ImageHistoryItemDto;
}

export interface ImageEditResponse {
  success: true;
  id: string;
  jobId?: string;
  provider: ProviderId;
  model: string;
  prompt: string;
  imageType: 'edit' | 'image_to_image';
  imageBase64: string;
  mimeType: string;
  storageRef: string;
  createdAt: string;
  historyItem: ImageHistoryItemDto;
}

export interface ImageVariationsResponse {
  success: true;
  jobId: string;
  provider: ProviderId;
  model: string;
  variationType: ImageVariationTypeId;
  variants: ImageGeneratedVariantDto[];
  createdAt: string;
}

export interface ImageBackgroundRemoveResponse {
  success: true;
  id: string;
  jobId: string;
  provider: ProviderId;
  model: string;
  imageBase64: string;
  mimeType: string;
  hasTransparency: boolean;
  storageRef: string;
  createdAt: string;
  historyItem: ImageHistoryItemDto;
}

export interface ImageUpscaleResponse {
  success: true;
  id: string;
  jobId: string;
  provider: ProviderId;
  model: string;
  scaleFactor: 2 | 4;
  width?: number;
  height?: number;
  processingMethod: 'provider_ai_upscale';
  imageBase64: string;
  mimeType: string;
  storageRef: string;
  createdAt: string;
  historyItem: ImageHistoryItemDto;
}

export interface ImageJobDto {
  jobId: string;
  userId: string;
  operation: ImageOperationType;
  status: ImageJobStatusId;
  progressPercent: number;
  provider?: ProviderId;
  model?: string;
  projectId?: string;
  resultIds: string[];
  errorMessage?: string;
  createdAt: string;
  updatedAt: string;
}


