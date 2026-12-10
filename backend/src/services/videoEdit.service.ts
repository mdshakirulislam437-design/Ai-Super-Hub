import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  AiActionCategory,
  EditingPlanDto,
  PlanValidationIssueDto,
  PlanValidationReportDto,
  ProposedEditActionDto,
  VideoEditCapabilitiesResponse,
  VideoEditHistoryEntryDto,
  VideoEditPlanJobDto,
  VideoEditProjectContextDto
} from '../types/videoEdit.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import type {
  ValidatedApplyRequest,
  ValidatedPlanRequest,
  ValidatedValidateRequest
} from '../utils/videoEditValidation.ts';
import { SMART_EDIT_MODES } from '../utils/videoEditValidation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { VideoEditJobStore } from './videoEditJob.store.ts';

const VISUAL_CLIP_TYPES = new Set(['video', 'image', 'logo', 'sticker', 'video_overlay']);
const TEXT_CLIP_TYPES = new Set(['text', 'title', 'subtitle']);
const AUDIO_CLIP_TYPES = new Set(['audio', 'voiceover', 'ai_voice', 'sfx']);

export class VideoEditService {
  private readonly router: AiRouterService;
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: VideoEditJobStore;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: VideoEditJobStore
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): VideoEditCapabilitiesResponse {
    const configured = this.providers.filter((p) => p.isConfigured()).map((p) => p.providerId);
    return {
      success: true,
      aiPlanningAvailable: configured.length > 0,
      mediaContentAnalysisAvailable: false,
      mediaContentAnalysisNotice:
        'Video pixel/frame content understanding is not configured on the backend. Plans are grounded in project metadata, clip timings, and user instructions.',
      configuredProviders: configured,
      supportedModes: [...SMART_EDIT_MODES]
    };
  }

  private assertProjectOwnership(context: VideoEditProjectContextDto | undefined, user: AuthenticatedUser): void {
    if (context?.ownerId && context.ownerId !== user.uid) {
      throw new AppHttpError(403, 'FORBIDDEN_PROJECT', 'You do not have permission to edit this video project.');
    }
  }

  async generatePlan(
    input: ValidatedPlanRequest,
    user: AuthenticatedUser
  ): Promise<{ success: true; job: VideoEditPlanJobDto; plan: EditingPlanDto }> {
    this.assertProjectOwnership(input.projectContext, user);

    const selection = this.router.selectProviderAndModel({
      requestedProvider: input.provider,
      requestedModel: input.model,
      message: input.instruction,
      responseLanguage: input.responseLanguage,
      userTier: user.tier,
      attachments: []
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'reasoning'
    });

    const now = new Date().toISOString();
    const jobId = `ved_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    let job: VideoEditPlanJobDto = {
      jobId,
      userId: user.uid,
      projectId: input.projectId,
      status: 'processing',
      instruction: input.instruction,
      mode: input.mode,
      createdAt: now,
      updatedAt: now
    };
    await this.store.saveJob(job);

    const systemPrompt = this.buildPlannerSystemPrompt(input.responseLanguage);
    const userPrompt = this.buildPlannerUserPrompt(input);

    const completion = await selection.provider.generateChatCompletion({
      modelId: selection.model.id,
      userMessage: userPrompt,
      systemPrompt,
      context: [],
      timeoutMs: this.env.requestTimeoutMs
    });

    // Respect user cancellation if job was cancelled while provider was responding
    const latestJob = await this.store.getJob(jobId);
    if (latestJob?.status === 'cancelled') {
      return { success: true, job: latestJob, plan: latestJob.plan! };
    }

    const plan = this.parseAndSanitizePlan(
      completion.text,
      input,
      user.uid,
      completion.providerId,
      completion.modelId
    );
    const validationReport = this.validatePlanInternal(plan, input.projectContext);

    const historyId = `vedh_${randomUUID().replace(/-/g, '').slice(0, 14)}`;
    const updatedJob: VideoEditPlanJobDto = {
      ...job,
      status: 'completed',
      plan,
      validationReport,
      historyId,
      updatedAt: new Date().toISOString()
    };
    await this.store.saveJob(updatedJob);

    await this.store.saveHistory({
      historyId,
      userId: user.uid,
      projectId: input.projectId,
      projectTitle: input.projectContext.title,
      instruction: input.instruction,
      mode: input.mode,
      plan,
      approvalStatus: 'pending',
      appliedActionIds: [],
      failedActions: [],
      timestamp: updatedJob.updatedAt,
      undoAvailable: false,
      isUndone: false
    });

    return { success: true, job: updatedJob, plan };
  }

  validatePlan(
    input: ValidatedValidateRequest,
    user: AuthenticatedUser
  ): { success: true; report: PlanValidationReportDto } {
    this.assertProjectOwnership(input.projectContext, user);
    if (input.plan.userId && input.plan.userId !== user.uid) {
      throw new AppHttpError(403, 'FORBIDDEN_PLAN', 'You do not have access to this editing plan.');
    }
    const report = this.validatePlanInternal(input.plan, input.projectContext);
    return { success: true, report };
  }

  async applyApprovedPlan(
    input: ValidatedApplyRequest,
    user: AuthenticatedUser
  ): Promise<{ success: true; job: VideoEditPlanJobDto; historyEntry: VideoEditHistoryEntryDto }> {
    this.assertProjectOwnership(input.projectContext, user);
    if (input.plan.userId && input.plan.userId !== user.uid) {
      throw new AppHttpError(403, 'FORBIDDEN_PLAN', 'You do not have access to this editing plan.');
    }

    const validationReport = input.projectContext
      ? this.validatePlanInternal(input.plan, input.projectContext)
      : undefined;

    const now = new Date().toISOString();
    const jobId = `ved_apply_${randomUUID().replace(/-/g, '').slice(0, 14)}`;
    const historyId = `vedh_${randomUUID().replace(/-/g, '').slice(0, 14)}`;

    const appliedIds =
      input.appliedActionIds.length > 0 ? input.appliedActionIds : input.selectedActionIds;
    const allSelectedSucceeded = input.failedActions.length === 0;
    const partial = appliedIds.length > 0 && input.failedActions.length > 0;

    const historyEntry: VideoEditHistoryEntryDto = {
      historyId,
      userId: user.uid,
      projectId: input.projectId,
      projectTitle: input.projectContext?.title ?? 'Video Project',
      instruction: input.plan.instruction,
      mode: input.plan.mode,
      plan: input.plan,
      approvalStatus: allSelectedSucceeded ? 'applied' : partial ? 'partially_approved' : 'failed',
      appliedActionIds: appliedIds,
      failedActions: input.failedActions,
      timestamp: now,
      undoAvailable: appliedIds.length > 0,
      isUndone: false
    };
    await this.store.saveHistory(historyEntry);

    const job: VideoEditPlanJobDto = {
      jobId,
      userId: user.uid,
      projectId: input.projectId,
      status: 'completed',
      instruction: input.plan.instruction,
      mode: input.plan.mode,
      plan: input.plan,
      validationReport,
      historyId,
      updatedAt: now,
      createdAt: now
    };
    await this.store.saveJob(job);

    return { success: true, job, historyEntry };
  }

  async getJob(userId: string, jobId: string): Promise<VideoEditPlanJobDto> {
    const job = await this.store.getJob(jobId);
    if (!job || job.userId !== userId) {
      throw new AppHttpError(404, 'JOB_NOT_FOUND', 'Video editing assistant job was not found.');
    }
    return job;
  }

  async cancelJob(userId: string, jobId: string): Promise<VideoEditPlanJobDto> {
    const job = await this.store.getJob(jobId);
    if (!job || job.userId !== userId) {
      throw new AppHttpError(404, 'JOB_NOT_FOUND', 'Video editing assistant job was not found.');
    }
    if (job.status === 'completed' || job.status === 'failed' || job.status === 'cancelled') {
      return job;
    }
    const cancelled: VideoEditPlanJobDto = {
      ...job,
      status: 'cancelled',
      updatedAt: new Date().toISOString()
    };
    return this.store.saveJob(cancelled);
  }

  async listHistory(
    userId: string,
    projectId?: string,
    limit = 50
  ): Promise<VideoEditHistoryEntryDto[]> {
    return this.store.listHistory(userId, projectId, limit);
  }

  async deleteHistory(userId: string, historyId: string): Promise<void> {
    const deleted = await this.store.deleteHistoryEntry(userId, historyId);
    if (!deleted) {
      throw new AppHttpError(404, 'HISTORY_NOT_FOUND', 'AI editing history item was not found.');
    }
  }

  private validatePlanInternal(
    plan: EditingPlanDto,
    context: VideoEditProjectContextDto
  ): PlanValidationReportDto {
    const clipMap = new Map(context.clips.map((c) => [c.clipId, c]));
    const trackMap = new Map(context.tracks.map((t) => [t.trackId, t]));
    const validActionIds: string[] = [];
    const invalidActions: PlanValidationIssueDto[] = [];
    const warnings = [...(plan.warnings ?? [])];

    for (const action of plan.actions) {
      if (!action.supported) {
        invalidActions.push({
          actionId: action.actionId,
          code: 'UNSUPPORTED_ACTION',
          message: action.unsupportedReason ?? 'This requested operation is not supported.'
        });
        continue;
      }

      if (action.targetClipId) {
        const clip = clipMap.get(action.targetClipId);
        if (!clip) {
          invalidActions.push({
            actionId: action.actionId,
            code: 'CLIP_NOT_FOUND',
            message: `Referenced clip "${action.targetClipId}" does not exist in timeline.`
          });
          continue;
        }
        const track = trackMap.get(clip.trackId);
        if (track?.isLocked) {
          invalidActions.push({
            actionId: action.actionId,
            code: 'TRACK_LOCKED',
            message: `Track "${track.name}" is locked.`
          });
          continue;
        }
        if (
          (action.category === 'animation' || action.category === 'visual_effects') &&
          AUDIO_CLIP_TYPES.has(clip.clipType.toLowerCase())
        ) {
          invalidActions.push({
            actionId: action.actionId,
            code: 'AUDIO_VISUAL_MISMATCH',
            message: 'Visual effects and animations cannot be applied to audio-only clips.'
          });
          continue;
        }
        if (action.operation === 'apply_transition' && clip.durationMs < 350) {
          invalidActions.push({
            actionId: action.actionId,
            code: 'CLIP_TOO_SHORT_FOR_TRANSITION',
            message: `Clip "${clip.title}" is shorter than 350ms.`
          });
          continue;
        }
        if (action.operation === 'apply_transition' && !VISUAL_CLIP_TYPES.has(clip.clipType.toLowerCase()) && !TEXT_CLIP_TYPES.has(clip.clipType.toLowerCase())) {
          invalidActions.push({
            actionId: action.actionId,
            code: 'TRANSITION_TYPE_MISMATCH',
            message: 'Transitions apply only to visual or text clips.'
          });
          continue;
        }
      }

      if (action.startTimeMs !== undefined && action.startTimeMs < 0) {
        invalidActions.push({
          actionId: action.actionId,
          code: 'INVALID_START_TIME',
          message: 'Action start time cannot be negative.'
        });
        continue;
      }
      if (
        action.startTimeMs !== undefined &&
        action.endTimeMs !== undefined &&
        action.endTimeMs <= action.startTimeMs
      ) {
        invalidActions.push({
          actionId: action.actionId,
          code: 'INVALID_TIME_RANGE',
          message: 'Action end time must exceed start time.'
        });
        continue;
      }

      if (action.operation === 'generate_subtitles' && !context.sttAvailable && (context.subtitleCount ?? 0) === 0) {
        warnings.push(
          'Speech-to-text transcription provider is not configured; Auto Captions requires an STT provider or manual/SRT subtitles.'
        );
      }

      validActionIds.push(action.actionId);
    }

    const estimatedOutputDurationMs =
      context.clips.length > 0 && context.totalDurationMs > 0 ? context.totalDurationMs : null;

    return {
      valid: invalidActions.length === 0,
      validActionIds,
      invalidActions,
      warnings: Array.from(new Set(warnings)),
      estimatedOutputDurationMs
    };
  }

  private buildPlannerSystemPrompt(responseLanguage: string): string {
    return [
      'You are the AI Video Editing Planner inside AI Super Hub.',
      'Return ONLY valid raw JSON (no markdown fences) describing a structured non-destructive EditingPlan.',
      'STRICT TRUTHFULNESS & TIMECODE SAFETY RULES:',
      '1. mediaAnalysisAvailable is FALSE. You have NOT watched or inspected video frames or audio content.',
      '2. NEVER invent timestamps, scene descriptions, or pretend to know what appears inside the video.',
      '3. Only reference clipIds, trackIds, musicIds, filterIds, and presetIds present in projectContext.',
      '4. If the user selects Agriculture mode, provide ONLY structural editing steps (intro, problem slide, explanation, solution, captions, music); NEVER invent crop advice or pesticide/treatment facts.',
      '5. If the user asks for automatic scene/highlight detection, mark that operation supported=false and explain that video content analysis is unavailable.',
      `6. Write human-readable descriptions, titles, and summaries in language code "${responseLanguage === 'auto' ? 'matching user instruction' : responseLanguage}".`
    ].join('\n');
  }

  private buildPlannerUserPrompt(input: ValidatedPlanRequest): string {
    return JSON.stringify({
      instruction: input.instruction,
      mode: input.mode,
      socialTarget: input.socialTarget,
      selectedClipId: input.selectedClipId ?? null,
      manualRangeMs:
        input.manualStartMs !== undefined && input.manualEndMs !== undefined
          ? { startTimeMs: input.manualStartMs, endTimeMs: input.manualEndMs }
          : null,
      projectContext: input.projectContext,
      requiredSchema: {
        editingGoal: 'string',
        detectedLanguage: 'bn|en|hi|ur|ar|fa|es|fr',
        targetAspectRatio: '9:16|16:9|1:1|4:5|null',
        proposedTitles: ['string'],
        subtitleChangesSummary: 'string',
        audioChangesSummary: 'string',
        effectsSummary: 'string',
        transitionsSummary: 'string',
        animationSummary: 'string',
        unsupportedOperations: ['string'],
        warnings: ['string'],
        requiredUserInputs: ['string'],
        actions: [
          {
            actionId: 'act_1',
            category: 'video|text|audio|subtitles|visual_effects|transitions|animation',
            operation:
              'trim|split|reorder|duplicate|crop|resize|rotate|adjust_duration|change_speed|create_sequence|add_title|add_intro|add_outro|add_caption|add_lower_third|change_text_style|change_text_placement|add_music|add_voiceover|adjust_volume|fade_in|fade_out|duck_music|sync_audio|generate_subtitles|translate_subtitles|apply_subtitle_style|change_subtitle_placement|use_existing_subtitles|color_correction|apply_filter|apply_preset|brightness|contrast|saturation|temperature|vignette|visual_effect|apply_transition|apply_animation|adjust_keyframe',
            title: 'string',
            description: 'string',
            targetClipId: 'clipId or null',
            startTimeMs: 'number or null',
            endTimeMs: 'number or null',
            durationMs: 'number or null',
            parameters: {},
            supported: true,
            unsupportedReason: 'string or null',
            requiresUserInput: false,
            userInputHint: 'string or null'
          }
        ]
      }
    });
  }

  private parseAndSanitizePlan(
    rawText: string,
    input: ValidatedPlanRequest,
    userId: string,
    providerId: string,
    modelId: string
  ): EditingPlanDto {
    const cleaned = rawText
      .trim()
      .replace(/^```(?:json)?/i, '')
      .replace(/```$/i, '')
      .trim();

    let parsed: Record<string, unknown> = {};
    try {
      const start = cleaned.indexOf('{');
      const end = cleaned.lastIndexOf('}');
      if (start >= 0 && end > start) {
        parsed = JSON.parse(cleaned.slice(start, end + 1)) as Record<string, unknown>;
      }
    } catch {
      parsed = {};
    }

    const clipSet = new Set(input.projectContext.clips.map((c) => c.clipId));
    const rawActions = Array.isArray(parsed.actions) ? parsed.actions : [];
    const actions: ProposedEditActionDto[] = rawActions.slice(0, 25).map((item, idx) => {
      const obj = (item && typeof item === 'object' ? item : {}) as Record<string, unknown>;
      const rawCat = String(obj.category ?? 'video').toLowerCase();
      const catSet = new Set<AiActionCategory>([
        'video',
        'text',
        'audio',
        'subtitles',
        'visual_effects',
        'transitions',
        'animation'
      ]);
      const category: AiActionCategory = catSet.has(rawCat as AiActionCategory)
        ? (rawCat as AiActionCategory)
        : 'video';
      const targetClipId =
        typeof obj.targetClipId === 'string' && clipSet.has(obj.targetClipId)
          ? obj.targetClipId
          : input.selectedClipId && clipSet.has(input.selectedClipId)
            ? input.selectedClipId
            : undefined;
      const params: Record<string, string | number | boolean> = {};
      if (obj.parameters && typeof obj.parameters === 'object') {
        for (const [k, v] of Object.entries(obj.parameters as Record<string, unknown>)) {
          if (typeof v === 'string' || typeof v === 'number' || typeof v === 'boolean') {
            params[k.slice(0, 64)] = typeof v === 'string' ? v.slice(0, 300) : v;
          }
        }
      }
      return {
        actionId:
          typeof obj.actionId === 'string' && obj.actionId.trim()
            ? obj.actionId.trim().slice(0, 64)
            : `act_${idx + 1}`,
        category,
        operation: String(obj.operation ?? 'unsupported').slice(0, 64),
        title: String(obj.title ?? `Step ${idx + 1}`).slice(0, 120),
        description: String(obj.description ?? '').slice(0, 400),
        targetClipId,
        targetTrackType: typeof obj.targetTrackType === 'string' ? obj.targetTrackType : undefined,
        startTimeMs:
          obj.startTimeMs !== undefined && Number.isFinite(Number(obj.startTimeMs))
            ? Math.max(0, Number(obj.startTimeMs))
            : undefined,
        endTimeMs:
          obj.endTimeMs !== undefined && Number.isFinite(Number(obj.endTimeMs))
            ? Math.max(0, Number(obj.endTimeMs))
            : undefined,
        durationMs:
          obj.durationMs !== undefined && Number.isFinite(Number(obj.durationMs))
            ? Math.max(0, Number(obj.durationMs))
            : undefined,
        parameters: params,
        supported: obj.supported !== false,
        unsupportedReason: typeof obj.unsupportedReason === 'string' ? obj.unsupportedReason : undefined,
        requiresUserInput: Boolean(obj.requiresUserInput),
        userInputHint: typeof obj.userInputHint === 'string' ? obj.userInputHint : undefined,
        destructive: Boolean(obj.destructive),
        previewOnly: Boolean(obj.previewOnly)
      };
    });

    const affectedTracks = Array.from(
      new Set(actions.map((a) => a.targetTrackType || a.category))
    );
    const mediaNotice =
      'Video content analysis is not available; timestamps and actions are anchored strictly to project metadata and user inputs.';
    const warnings = Array.isArray(parsed.warnings)
      ? parsed.warnings.filter((s): s is string => typeof s === 'string').slice(0, 10)
      : [];

    return {
      planId: `plan_${randomUUID().replace(/-/g, '').slice(0, 14)}`,
      projectId: input.projectId,
      userId,
      instruction: input.instruction,
      detectedLanguage: String(parsed.detectedLanguage ?? input.responseLanguage ?? 'en').slice(0, 16),
      responseLanguage: input.responseLanguage,
      mode: input.mode,
      socialTarget: input.socialTarget,
      editingGoal: String(parsed.editingGoal ?? input.instruction).slice(0, 220),
      projectSummary: `${input.projectContext.title} · ${input.projectContext.clips.length} clips · ${input.projectContext.aspectRatio}`,
      involvedClipIds: input.projectContext.clips.map((c) => c.clipId),
      actions,
      proposedTitles: Array.isArray(parsed.proposedTitles)
        ? parsed.proposedTitles.filter((s): s is string => typeof s === 'string').slice(0, 8)
        : [],
      subtitleChangesSummary: String(parsed.subtitleChangesSummary ?? ''),
      audioChangesSummary: String(parsed.audioChangesSummary ?? ''),
      effectsSummary: String(parsed.effectsSummary ?? ''),
      transitionsSummary: String(parsed.transitionsSummary ?? ''),
      animationSummary: String(parsed.animationSummary ?? ''),
      targetAspectRatio:
        typeof parsed.targetAspectRatio === 'string' && parsed.targetAspectRatio.trim()
          ? parsed.targetAspectRatio.trim()
          : undefined,
      estimatedOutputDurationMs:
        input.projectContext.clips.length > 0 && input.projectContext.totalDurationMs > 0
          ? input.projectContext.totalDurationMs
          : null,
      unsupportedOperations: Array.isArray(parsed.unsupportedOperations)
        ? parsed.unsupportedOperations.filter((s): s is string => typeof s === 'string').slice(0, 10)
        : [],
      warnings: Array.from(new Set([mediaNotice, ...warnings])),
      requiredUserInputs: Array.isArray(parsed.requiredUserInputs)
        ? parsed.requiredUserInputs.filter((s): s is string => typeof s === 'string').slice(0, 8)
        : [],
      affectedTracks,
      mediaAnalysisAvailable: false,
      mediaAnalysisNotice: mediaNotice,
      isDemo: false,
      provider: providerId,
      model: modelId,
      createdAt: new Date().toISOString()
    };
  }
}
