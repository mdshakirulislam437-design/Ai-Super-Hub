import type { ProviderId, RequestedProviderId } from './api.types.ts';

export type SmartEditMode =
  | 'quick'
  | 'cinematic'
  | 'social_media'
  | 'educational'
  | 'agriculture'
  | 'vlog'
  | 'documentary';

export type SocialEditTarget =
  | 'general'
  | 'youtube_shorts'
  | 'youtube'
  | 'facebook_reels'
  | 'instagram_reels'
  | 'tiktok'
  | 'square';

export type AiActionCategory =
  | 'video'
  | 'text'
  | 'audio'
  | 'subtitles'
  | 'visual_effects'
  | 'transitions'
  | 'animation';

export type VideoEditJobStatus = 'queued' | 'processing' | 'completed' | 'failed' | 'cancelled';

export type ApprovalStatus =
  | 'pending'
  | 'approved'
  | 'partially_approved'
  | 'applied'
  | 'failed'
  | 'cancelled'
  | 'rolled_back';

export interface VideoEditClipSummaryDto {
  clipId: string;
  clipType: string;
  trackId: string;
  trackType: string;
  title: string;
  startTimeMs: number;
  endTimeMs: number;
  durationMs: number;
  hasAudio?: boolean;
  hasSubtitles?: boolean;
  hasTransition?: boolean;
  hasColorFilter?: boolean;
  hasVisualEffects?: boolean;
}

export interface VideoEditTrackSummaryDto {
  trackId: string;
  trackType: string;
  name: string;
  isLocked: boolean;
  isHidden?: boolean;
  isMuted?: boolean;
}

export interface VideoEditProjectContextDto {
  projectId: string;
  ownerId?: string;
  title: string;
  aspectRatio: string;
  resolution?: string;
  fps?: number;
  totalDurationMs: number;
  clips: VideoEditClipSummaryDto[];
  tracks: VideoEditTrackSummaryDto[];
  subtitleCount?: number;
  audioTrackCount?: number;
  hasNarration?: boolean;
  hasBackgroundMusic?: boolean;
  mediaAnalysisAvailable?: boolean;
  sttAvailable?: boolean;
  availableMusicIds?: string[];
  availableFilterIds?: string[];
  availablePresetIds?: string[];
}

export interface ProposedEditActionDto {
  actionId: string;
  category: AiActionCategory;
  operation: string;
  title: string;
  description: string;
  targetClipId?: string;
  targetTrackType?: string;
  startTimeMs?: number;
  endTimeMs?: number;
  durationMs?: number;
  parameters: Record<string, string | number | boolean>;
  supported: boolean;
  unsupportedReason?: string;
  requiresUserInput?: boolean;
  userInputHint?: string;
  destructive?: boolean;
  previewOnly?: boolean;
}

export interface EditingPlanDto {
  planId: string;
  projectId: string;
  userId: string;
  instruction: string;
  detectedLanguage: string;
  responseLanguage: string;
  mode: SmartEditMode;
  socialTarget?: SocialEditTarget;
  editingGoal: string;
  projectSummary: string;
  involvedClipIds: string[];
  actions: ProposedEditActionDto[];
  proposedTitles: string[];
  subtitleChangesSummary: string;
  audioChangesSummary: string;
  effectsSummary: string;
  transitionsSummary: string;
  animationSummary: string;
  targetAspectRatio?: string;
  estimatedOutputDurationMs?: number | null;
  unsupportedOperations: string[];
  warnings: string[];
  requiredUserInputs: string[];
  affectedTracks: string[];
  mediaAnalysisAvailable: false;
  mediaAnalysisNotice: string;
  isDemo: boolean;
  provider: ProviderId | string;
  model: string;
  createdAt: string;
}

export interface PlanValidationIssueDto {
  actionId: string;
  code: string;
  message: string;
}

export interface PlanValidationReportDto {
  valid: boolean;
  validActionIds: string[];
  invalidActions: PlanValidationIssueDto[];
  warnings: string[];
  estimatedOutputDurationMs?: number | null;
}

export interface VideoEditPlanJobDto {
  jobId: string;
  userId: string;
  projectId: string;
  status: VideoEditJobStatus;
  instruction: string;
  mode: SmartEditMode;
  plan?: EditingPlanDto;
  validationReport?: PlanValidationReportDto;
  historyId?: string;
  errorMessage?: string;
  createdAt: string;
  updatedAt: string;
}

export interface VideoEditHistoryEntryDto {
  historyId: string;
  userId: string;
  projectId: string;
  projectTitle: string;
  instruction: string;
  mode: SmartEditMode;
  plan: EditingPlanDto;
  approvalStatus: ApprovalStatus;
  appliedActionIds: string[];
  failedActions: Array<{ actionId: string; reason: string }>;
  timestamp: string;
  undoAvailable: boolean;
  isUndone: boolean;
}

export interface VideoEditCapabilitiesResponse {
  success: true;
  aiPlanningAvailable: boolean;
  mediaContentAnalysisAvailable: false;
  mediaContentAnalysisNotice: string;
  configuredProviders: string[];
  supportedModes: SmartEditMode[];
}

export interface VideoEditPlanRequestBody {
  projectId?: string;
  instruction?: string;
  mode?: string;
  socialTarget?: string;
  responseLanguage?: string;
  provider?: RequestedProviderId | string;
  model?: string;
  selectedClipId?: string;
  manualStartMs?: number;
  manualEndMs?: number;
  projectContext?: VideoEditProjectContextDto;
}

export interface VideoEditValidateRequestBody {
  projectId?: string;
  plan?: EditingPlanDto;
  projectContext?: VideoEditProjectContextDto;
}

export interface VideoEditApplyRequestBody {
  projectId?: string;
  plan?: EditingPlanDto;
  approved?: boolean;
  selectedActionIds?: string[];
  appliedActionIds?: string[];
  failedActions?: Array<{ actionId: string; reason: string }>;
  projectContext?: VideoEditProjectContextDto;
}
