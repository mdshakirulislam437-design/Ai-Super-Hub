import type { RequestedProviderId } from '../types/api.types.ts';
import type {
  AiActionCategory,
  EditingPlanDto,
  ProposedEditActionDto,
  SmartEditMode,
  SocialEditTarget,
  VideoEditApplyRequestBody,
  VideoEditClipSummaryDto,
  VideoEditPlanRequestBody,
  VideoEditProjectContextDto,
  VideoEditTrackSummaryDto,
  VideoEditValidateRequestBody
} from '../types/videoEdit.types.ts';
import { AppHttpError } from './validation.ts';

export const SMART_EDIT_MODES: readonly SmartEditMode[] = [
  'quick',
  'cinematic',
  'social_media',
  'educational',
  'agriculture',
  'vlog',
  'documentary'
];

export const SOCIAL_EDIT_TARGETS: readonly SocialEditTarget[] = [
  'general',
  'youtube_shorts',
  'youtube',
  'facebook_reels',
  'instagram_reels',
  'tiktok',
  'square'
];

const MODE_SET = new Set<string>(SMART_EDIT_MODES);
const SOCIAL_SET = new Set<string>(SOCIAL_EDIT_TARGETS);
const PROVIDER_SET = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const ACTION_CATEGORIES = new Set<string>([
  'video',
  'text',
  'audio',
  'subtitles',
  'visual_effects',
  'transitions',
  'animation'
]);

export interface ValidatedPlanRequest {
  projectId: string;
  instruction: string;
  mode: SmartEditMode;
  socialTarget: SocialEditTarget;
  responseLanguage: string;
  provider: RequestedProviderId;
  model: string;
  selectedClipId?: string;
  manualStartMs?: number;
  manualEndMs?: number;
  projectContext: VideoEditProjectContextDto;
}

export interface ValidatedValidateRequest {
  projectId: string;
  plan: EditingPlanDto;
  projectContext: VideoEditProjectContextDto;
}

export interface ValidatedApplyRequest {
  projectId: string;
  plan: EditingPlanDto;
  approved: true;
  selectedActionIds: string[];
  appliedActionIds: string[];
  failedActions: Array<{ actionId: string; reason: string }>;
  projectContext?: VideoEditProjectContextDto;
}

export function assertValidVideoEditId(raw: unknown, field = 'id'): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_ID', `Valid ${field} is required.`);
  }
  const trimmed = raw.trim();
  if (!/^[a-zA-Z0-9_-]{3,80}$/.test(trimmed)) {
    throw new AppHttpError(400, 'INVALID_ID', `Malformed ${field}.`);
  }
  return trimmed;
}

function normalizeProjectContext(raw: unknown, fallbackProjectId?: string): VideoEditProjectContextDto {
  const obj = (raw && typeof raw === 'object' ? raw : {}) as Partial<VideoEditProjectContextDto>;
  const projectId =
    typeof obj.projectId === 'string' && obj.projectId.trim()
      ? obj.projectId.trim().slice(0, 128)
      : (fallbackProjectId ?? '').trim().slice(0, 128);

  if (!projectId) {
    throw new AppHttpError(400, 'INVALID_PROJECT', 'A valid projectId is required.');
  }

  const clips: VideoEditClipSummaryDto[] = Array.isArray(obj.clips)
    ? obj.clips.slice(0, 120).map((c, idx) => ({
        clipId: typeof c?.clipId === 'string' && c.clipId.trim() ? c.clipId.trim().slice(0, 80) : `clip_${idx}`,
        clipType: typeof c?.clipType === 'string' ? c.clipType.trim().slice(0, 32) : 'video',
        trackId: typeof c?.trackId === 'string' ? c.trackId.trim().slice(0, 80) : 'track_main_video',
        trackType: typeof c?.trackType === 'string' ? c.trackType.trim().slice(0, 32) : 'main_video',
        title: typeof c?.title === 'string' ? c.title.trim().slice(0, 80) : `Clip ${idx + 1}`,
        startTimeMs: Math.max(0, Number(c?.startTimeMs) || 0),
        endTimeMs: Math.max(0, Number(c?.endTimeMs) || 0),
        durationMs: Math.max(0, Number(c?.durationMs) || 0),
        hasAudio: Boolean(c?.hasAudio),
        hasSubtitles: Boolean(c?.hasSubtitles),
        hasTransition: Boolean(c?.hasTransition),
        hasColorFilter: Boolean(c?.hasColorFilter),
        hasVisualEffects: Boolean(c?.hasVisualEffects)
      }))
    : [];

  const tracks: VideoEditTrackSummaryDto[] = Array.isArray(obj.tracks)
    ? obj.tracks.slice(0, 32).map((t, idx) => ({
        trackId: typeof t?.trackId === 'string' && t.trackId.trim() ? t.trackId.trim().slice(0, 80) : `trk_${idx}`,
        trackType: typeof t?.trackType === 'string' ? t.trackType.trim().slice(0, 32) : 'main_video',
        name: typeof t?.name === 'string' ? t.name.trim().slice(0, 60) : `Track ${idx + 1}`,
        isLocked: Boolean(t?.isLocked),
        isHidden: Boolean(t?.isHidden),
        isMuted: Boolean(t?.isMuted)
      }))
    : [];

  return {
    projectId,
    ownerId: typeof obj.ownerId === 'string' && obj.ownerId.trim() ? obj.ownerId.trim().slice(0, 128) : undefined,
    title: typeof obj.title === 'string' && obj.title.trim() ? obj.title.trim().slice(0, 120) : 'Untitled Video Project',
    aspectRatio: typeof obj.aspectRatio === 'string' && obj.aspectRatio.trim() ? obj.aspectRatio.trim().slice(0, 16) : '16:9',
    resolution: typeof obj.resolution === 'string' ? obj.resolution.trim().slice(0, 16) : '1080p',
    fps: Number.isFinite(Number(obj.fps)) ? Number(obj.fps) : 30,
    totalDurationMs: Math.max(0, Number(obj.totalDurationMs) || 0),
    clips,
    tracks,
    subtitleCount: Math.max(0, Number(obj.subtitleCount) || 0),
    audioTrackCount: Math.max(0, Number(obj.audioTrackCount) || 0),
    hasNarration: Boolean(obj.hasNarration),
    hasBackgroundMusic: Boolean(obj.hasBackgroundMusic),
    mediaAnalysisAvailable: false,
    sttAvailable: Boolean(obj.sttAvailable),
    availableMusicIds: Array.isArray(obj.availableMusicIds)
      ? obj.availableMusicIds.filter((s): s is string => typeof s === 'string').slice(0, 40)
      : [],
    availableFilterIds: Array.isArray(obj.availableFilterIds)
      ? obj.availableFilterIds.filter((s): s is string => typeof s === 'string').slice(0, 40)
      : [],
    availablePresetIds: Array.isArray(obj.availablePresetIds)
      ? obj.availablePresetIds.filter((s): s is string => typeof s === 'string').slice(0, 20)
      : []
  };
}

export function validateVideoEditPlanRequest(raw: unknown): ValidatedPlanRequest {
  if (!raw || typeof raw !== 'object') {
    throw new AppHttpError(400, 'INVALID_BODY', 'Request body must be a JSON object.');
  }
  const body = raw as VideoEditPlanRequestBody;
  const instruction = typeof body.instruction === 'string' ? body.instruction.trim() : '';
  if (!instruction) {
    throw new AppHttpError(400, 'EMPTY_INSTRUCTION', 'Editing instruction cannot be empty.');
  }
  if (instruction.length > 2000) {
    throw new AppHttpError(400, 'INSTRUCTION_TOO_LONG', 'Editing instruction exceeds 2000 characters.');
  }

  const rawMode = typeof body.mode === 'string' ? body.mode.trim().toLowerCase() : 'quick';
  const mode: SmartEditMode = MODE_SET.has(rawMode) ? (rawMode as SmartEditMode) : 'quick';

  const rawSocial = typeof body.socialTarget === 'string' ? body.socialTarget.trim().toLowerCase() : 'general';
  const socialTarget: SocialEditTarget = SOCIAL_SET.has(rawSocial) ? (rawSocial as SocialEditTarget) : 'general';

  const rawProvider = typeof body.provider === 'string' ? body.provider.trim().toLowerCase() : 'auto';
  const provider: RequestedProviderId = PROVIDER_SET.has(rawProvider)
    ? (rawProvider as RequestedProviderId)
    : 'auto';

  const model = typeof body.model === 'string' && body.model.trim() ? body.model.trim().slice(0, 100) : 'auto';
  const responseLanguage =
    typeof body.responseLanguage === 'string' && body.responseLanguage.trim()
      ? body.responseLanguage.trim().slice(0, 16)
      : 'auto';

  const context = normalizeProjectContext(body.projectContext, body.projectId);

  const manualStartMs =
    body.manualStartMs !== undefined && Number.isFinite(Number(body.manualStartMs))
      ? Math.max(0, Number(body.manualStartMs))
      : undefined;
  const manualEndMs =
    body.manualEndMs !== undefined && Number.isFinite(Number(body.manualEndMs))
      ? Math.max(0, Number(body.manualEndMs))
      : undefined;

  if (manualStartMs !== undefined && manualEndMs !== undefined && manualEndMs <= manualStartMs) {
    throw new AppHttpError(
      400,
      'INVALID_TIME_RANGE',
      'Manual end time must be strictly greater than start time.'
    );
  }

  return {
    projectId: context.projectId,
    instruction,
    mode,
    socialTarget,
    responseLanguage,
    provider,
    model,
    selectedClipId:
      typeof body.selectedClipId === 'string' && body.selectedClipId.trim()
        ? body.selectedClipId.trim().slice(0, 80)
        : undefined,
    manualStartMs,
    manualEndMs,
    projectContext: context
  };
}

function normalizeAction(raw: unknown, idx: number): ProposedEditActionDto {
  const obj = (raw && typeof raw === 'object' ? raw : {}) as Partial<ProposedEditActionDto>;
  const rawCat = typeof obj.category === 'string' ? obj.category.trim().toLowerCase() : 'video';
  const category: AiActionCategory = ACTION_CATEGORIES.has(rawCat)
    ? (rawCat as AiActionCategory)
    : 'video';
  const safeParams: Record<string, string | number | boolean> = {};
  if (obj.parameters && typeof obj.parameters === 'object') {
    for (const [k, v] of Object.entries(obj.parameters)) {
      if (typeof v === 'string' || typeof v === 'number' || typeof v === 'boolean') {
        safeParams[k.slice(0, 64)] = typeof v === 'string' ? v.slice(0, 300) : v;
      }
    }
  }
  return {
    actionId:
      typeof obj.actionId === 'string' && obj.actionId.trim()
        ? obj.actionId.trim().slice(0, 80)
        : `act_${idx + 1}`,
    category,
    operation: typeof obj.operation === 'string' && obj.operation.trim() ? obj.operation.trim().slice(0, 64) : 'unsupported',
    title: typeof obj.title === 'string' ? obj.title.trim().slice(0, 120) : `Action ${idx + 1}`,
    description: typeof obj.description === 'string' ? obj.description.trim().slice(0, 400) : '',
    targetClipId: typeof obj.targetClipId === 'string' && obj.targetClipId.trim() ? obj.targetClipId.trim() : undefined,
    targetTrackType:
      typeof obj.targetTrackType === 'string' && obj.targetTrackType.trim() ? obj.targetTrackType.trim() : undefined,
    startTimeMs: obj.startTimeMs !== undefined && Number.isFinite(Number(obj.startTimeMs)) ? Number(obj.startTimeMs) : undefined,
    endTimeMs: obj.endTimeMs !== undefined && Number.isFinite(Number(obj.endTimeMs)) ? Number(obj.endTimeMs) : undefined,
    durationMs: obj.durationMs !== undefined && Number.isFinite(Number(obj.durationMs)) ? Number(obj.durationMs) : undefined,
    parameters: safeParams,
    supported: obj.supported !== false,
    unsupportedReason: typeof obj.unsupportedReason === 'string' ? obj.unsupportedReason.slice(0, 200) : undefined,
    requiresUserInput: Boolean(obj.requiresUserInput),
    userInputHint: typeof obj.userInputHint === 'string' ? obj.userInputHint.slice(0, 200) : undefined,
    destructive: Boolean(obj.destructive),
    previewOnly: Boolean(obj.previewOnly)
  };
}

export function validateVideoEditValidateRequest(raw: unknown): ValidatedValidateRequest {
  if (!raw || typeof raw !== 'object') {
    throw new AppHttpError(400, 'INVALID_BODY', 'Request body must be a JSON object.');
  }
  const body = raw as VideoEditValidateRequestBody;
  if (!body.plan || typeof body.plan !== 'object') {
    throw new AppHttpError(400, 'MISSING_PLAN', 'Editing plan is required for validation.');
  }
  const context = normalizeProjectContext(body.projectContext, body.projectId ?? body.plan.projectId);
  const actions = Array.isArray(body.plan.actions)
    ? body.plan.actions.slice(0, 40).map((a, idx) => normalizeAction(a, idx))
    : [];
  const plan: EditingPlanDto = {
    ...body.plan,
    projectId: context.projectId,
    actions,
    mediaAnalysisAvailable: false
  };
  return { projectId: context.projectId, plan, projectContext: context };
}

export function validateVideoEditApplyRequest(raw: unknown): ValidatedApplyRequest {
  if (!raw || typeof raw !== 'object') {
    throw new AppHttpError(400, 'INVALID_BODY', 'Request body must be a JSON object.');
  }
  const body = raw as VideoEditApplyRequestBody;
  if (body.approved !== true) {
    throw new AppHttpError(
      400,
      'APPROVAL_REQUIRED',
      'User approval is strictly required before applying any editing plan.'
    );
  }
  if (!body.plan || typeof body.plan !== 'object') {
    throw new AppHttpError(400, 'MISSING_PLAN', 'Approved editing plan payload is required.');
  }
  const selectedActionIds = Array.isArray(body.selectedActionIds)
    ? body.selectedActionIds.filter((s): s is string => typeof s === 'string' && s.trim().length > 0).slice(0, 50)
    : [];
  if (selectedActionIds.length === 0) {
    throw new AppHttpError(
      400,
      'NO_ACTIONS_SELECTED',
      'Select at least one approved action to apply.'
    );
  }
  const projectId = assertValidVideoEditId(body.projectId ?? body.plan.projectId, 'projectId');
  const context = body.projectContext ? normalizeProjectContext(body.projectContext, projectId) : undefined;
  const actions = Array.isArray(body.plan.actions)
    ? body.plan.actions.slice(0, 40).map((a, idx) => normalizeAction(a, idx))
    : [];
  const appliedActionIds = Array.isArray(body.appliedActionIds)
    ? body.appliedActionIds.filter((s): s is string => typeof s === 'string').slice(0, 50)
    : [];
  const failedActions = Array.isArray(body.failedActions)
    ? body.failedActions
        .filter((item): item is { actionId: string; reason: string } => Boolean(item?.actionId))
        .slice(0, 50)
        .map((item) => ({
          actionId: String(item.actionId).slice(0, 80),
          reason: String(item.reason ?? 'Failed').slice(0, 240)
        }))
    : [];

  return {
    projectId,
    plan: {
      ...body.plan,
      projectId,
      actions,
      mediaAnalysisAvailable: false
    },
    approved: true,
    selectedActionIds,
    appliedActionIds,
    failedActions,
    projectContext: context
  };
}
