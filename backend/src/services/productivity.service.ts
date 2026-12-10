import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { SpeechToTextProvider } from '../providers/SpeechToTextProvider.adapter.ts';
import type {
  AuthenticatedUser,
  ChatContextMessage,
  ProviderId,
  RequestedProviderId
} from '../types/api.types.ts';
import type { SubtitleLanguageCode } from '../types/subtitle.types.ts';
import type {
  CalendarEventDto,
  HabitGoalDto,
  MeetingAssistantResponse,
  MeetingAudioTranscribeResponse,
  MeetingRecordDto,
  NoteSummarizeResponse,
  PlannerCategory,
  ProductivityAssistantResponse,
  ProductivityCapabilitiesResponse,
  ProductivityNoteDto,
  ProductivityReportResponse,
  ProductivityTaskDto,
  ProjectDto,
  ProjectPlanResponse,
  ProposedTaskDraftDto,
  SmartReminderDto,
  TaskPriority
} from '../types/productivity.types.ts';
import {
  normalizeCategory,
  normalizePriority,
  type ValidatedAssistantRequest,
  type ValidatedMeetingAssistantRequest,
  type ValidatedProjectPlanRequest
} from '../utils/productivityValidation.ts';
import { AppHttpError, buildMultilingualSystemInstruction } from '../utils/validation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { ProductivityStore } from './productivity.store.ts';

const PRODUCTIVITY_BASE_RULES = [
  'CRITICAL AI PRODUCTIVITY STUDIO RULES:',
  '1. Return ONLY valid JSON matching the requested schema.',
  '2. Never invent completed tasks, false metrics, fake meeting attendees, or external calendar sync claims.',
  '3. Propose realistic, actionable task breakdowns and time blocks for the user to review and confirm.'
].join('\n');

export class ProductivityService {
  private readonly providers: AIProvider[];
  private readonly sttProviders: SpeechToTextProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: ProductivityStore;
  private readonly router: AiRouterService;

  constructor(
    providers: AIProvider[],
    sttProviders: SpeechToTextProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: ProductivityStore
  ) {
    this.providers = providers;
    this.sttProviders = sttProviders;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): ProductivityCapabilitiesResponse {
    const aiProductivityAvailable = this.providers.some((p) => p.isConfigured());
    const sttAvailable = this.sttProviders.some((p) => p.isConfigured());
    return {
      success: true,
      aiProductivityAvailable,
      sttAvailable,
      externalCalendarSyncConfigured: false,
      limitationsNote: aiProductivityAvailable
        ? 'Backend AI Productivity assistant, project planner, meeting summarizer, and note summarizer are active.'
        : 'No backend AI provider key is configured. Task Manager, Planners, In-App Calendar, Reminders, Goals/Habits, Projects, Notes, and Reports work locally; AI features require a backend key.',
      honestyNotices: {
        aiAssistantNotice:
          'AI suggestions and schedule proposals always require your explicit confirmation before creating or modifying tasks.',
        calendarNotice:
          'Uses the in-app Productivity Calendar stored locally/per-account. External Google Calendar / third-party calendar OAuth sync is not configured.',
        notificationNotice:
          'Smart reminders require Android POST_NOTIFICATIONS runtime permission on Android 13+ before notifications can appear.',
        meetingAudioNotice: sttAvailable
          ? 'Meeting audio recording requires explicit microphone permission and visible recording indicator; transcription runs via configured STT.'
          : 'Meeting audio transcription requires a configured backend Speech-to-Text provider (OpenAI Whisper or custom STT). Text-based meeting notes & summaries work normally.',
        reportsNotice:
          'Productivity reports reflect only the tasks, goals, habits, events, and projects actually recorded in AI Super Hub.'
      }
    };
  }

  async runAssistant(
    input: ValidatedAssistantRequest,
    user: AuthenticatedUser
  ): Promise<ProductivityAssistantResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      PRODUCTIVITY_BASE_RULES,
      langDirective,
      'Respond with JSON: {"title": string, "answer": string, "recommendations": string[], "proposedTasks": [{"title": string, "description": string, "priority": "low"|"medium"|"high"|"urgent", "category": "work"|"study"|"personal"|"meeting"|"health", "dueDate": string, "plannedBlockStart": string, "plannedBlockEnd": string, "subtasks": string[]}]}.'
    ].join('\n\n');

    const userPrompt = [
      `Productivity Assistant Mode: ${input.mode}`,
      `User Request: ${input.prompt}`,
      input.tasksSummary ? `Current User Tasks:\n${input.tasksSummary}` : 'Current User Tasks: (none provided)'
    ].join('\n\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.language,
      user,
      systemPrompt,
      userPrompt,
      input.conversationContext
    );

    const title = this.asString(ai.json.title) || 'AI Productivity Plan Proposal';
    const answer = this.resolveMainText(ai.json.answer ?? ai.json.content, ai.rawText);

    return {
      success: true,
      mode: input.mode,
      requiresConfirmation: true,
      confirmationPrompt: 'Review and confirm before applying these proposed tasks or schedule changes.',
      title,
      answer,
      recommendations: this.asStringArray(ai.json.recommendations),
      proposedTasks: this.parseProposedTasks(ai.json.proposedTasks),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: new Date().toISOString()
    };
  }

  async generateProjectPlan(
    input: ValidatedProjectPlanRequest,
    user: AuthenticatedUser
  ): Promise<ProjectPlanResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      PRODUCTIVITY_BASE_RULES,
      langDirective,
      'Respond with JSON: {"summary": string, "milestones": string[], "proposedTasks": [{"title": string, "description": string, "priority": "low"|"medium"|"high"|"urgent", "category": "work"|"study"|"personal"|"meeting"|"health", "dueDate": string, "subtasks": string[]}]}.'
    ].join('\n\n');

    const userPrompt = [
      `Project Title: ${input.projectTitle}`,
      input.projectDescription ? `Description: ${input.projectDescription}` : '',
      input.deadline ? `Deadline: ${input.deadline}` : '',
      `Priority: ${input.priority}`,
      input.existingTasks.length > 0 ? `Existing Tasks:\n- ${input.existingTasks.join('\n- ')}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);

    return {
      success: true,
      requiresConfirmation: true,
      confirmationPrompt: 'Confirm before adding the proposed project tasks to this project.',
      summary: this.resolveMainText(ai.json.summary ?? ai.json.content, ai.rawText),
      milestones: this.asStringArray(ai.json.milestones),
      proposedTasks: this.parseProposedTasks(ai.json.proposedTasks),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: new Date().toISOString()
    };
  }

  async runMeetingAssistant(
    input: ValidatedMeetingAssistantRequest,
    user: AuthenticatedUser
  ): Promise<MeetingAssistantResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      PRODUCTIVITY_BASE_RULES,
      langDirective,
      'Base summaries and action items strictly on the provided meeting title, participants, and notes/transcript.',
      'Respond with JSON: {"agendaItems": string[], "prepNotes": string, "summary": string, "decisions": string[], "actionItems": [{"title": string, "priority": "low"|"medium"|"high"|"urgent", "dueDate": string}], "followUpMessage": string}.'
    ].join('\n\n');

    const userPrompt = [
      `Meeting Assistant Mode: ${input.mode}`,
      `Meeting Title: ${input.meetingTitle}`,
      input.meetingDate ? `Date: ${input.meetingDate}` : '',
      input.participants.length > 0 ? `Participants: ${input.participants.join(', ')}` : '',
      input.notesOrTranscript ? `Provided Notes / Transcript:\n${input.notesOrTranscript}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);

    const rawActions = Array.isArray(ai.json.actionItems) ? ai.json.actionItems : [];
    const actionItems: Array<{ title: string; priority: TaskPriority; dueDate: string }> = [];
    for (const item of rawActions) {
      if (!item || typeof item !== 'object') continue;
      const rec = item as Record<string, unknown>;
      const title = this.asString(rec.title);
      if (!title) continue;
      actionItems.push({
        title,
        priority: normalizePriority(rec.priority, 'medium'),
        dueDate: this.asString(rec.dueDate)
      });
    }

    return {
      success: true,
      mode: input.mode,
      requiresConfirmation: true,
      agendaItems: this.asStringArray(ai.json.agendaItems),
      prepNotes: this.asString(ai.json.prepNotes),
      summary: this.asString(ai.json.summary) || (input.mode === 'summary_from_text' ? ai.rawText : ''),
      decisions: this.asStringArray(ai.json.decisions),
      actionItems,
      followUpMessage: this.asString(ai.json.followUpMessage),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: new Date().toISOString()
    };
  }

  async transcribeMeetingAudio(
    input: { audioBuffer: Buffer; mimeType: string; fileName: string; language: string },
    user: AuthenticatedUser
  ): Promise<MeetingAudioTranscribeResponse> {
    const configured = this.sttProviders.find((p) => p.isConfigured());
    if (!configured) {
      throw new AppHttpError(
        503,
        'STT_UNAVAILABLE',
        'No Speech-to-Text provider is configured on the backend (OpenAI Whisper or custom STT endpoint required). You can still paste meeting text manually.'
      );
    }

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'fast',
      taskType: 'productivity'
    });

    const allowedLanguages = new Set<SubtitleLanguageCode>([
      'auto', 'bn', 'en', 'hi', 'ar', 'ur', 'fa', 'es', 'fr', 'de'
    ]);
    const sttLanguage: SubtitleLanguageCode = allowedLanguages.has(input.language as SubtitleLanguageCode)
      ? (input.language as SubtitleLanguageCode)
      : 'auto';

    const result = await configured.transcribe({
      audioBuffer: input.audioBuffer,
      mimeType: input.mimeType,
      fileName: input.fileName,
      language: sttLanguage,
      requestWordTimestamps: false,
      timeoutMs: Math.max(this.env.requestTimeoutMs, 60_000)
    });

    const transcript =
      result.text?.trim() ||
      result.segments
        .map((s) => s.text.trim())
        .filter(Boolean)
        .join(' ');

    return {
      success: true,
      transcript,
      sttProvider: configured.displayName,
      language: result.detectedLanguage ?? input.language
    };
  }

  async summarizeNote(
    input: { title: string; content: string; provider: RequestedProviderId; model: string; language: string },
    user: AuthenticatedUser
  ): Promise<NoteSummarizeResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      PRODUCTIVITY_BASE_RULES,
      langDirective,
      'Summarize only facts stated in the provided note.',
      'Respond with JSON: {"summary": string, "keyPoints": string[]}.'
    ].join('\n\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.language,
      user,
      systemPrompt,
      `Title: ${input.title}\n\nNote Content:\n${input.content}`
    );

    return {
      success: true,
      summary: this.resolveMainText(ai.json.summary ?? ai.json.content, ai.rawText),
      keyPoints: this.asStringArray(ai.json.keyPoints),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: new Date().toISOString()
    };
  }

  // Persisted entity operations
  listTasks(user: AuthenticatedUser) {
    return this.store.listTasks(user.uid);
  }

  async saveTask(input: ReturnType<typeof import('../utils/productivityValidation.ts').validateSaveTaskRequest>, user: AuthenticatedUser): Promise<ProductivityTaskDto> {
    const now = new Date().toISOString();
    const id = input.id || `task_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveTask({
      id,
      userId: user.uid,
      title: input.title,
      description: input.description,
      priority: input.priority,
      status: input.status,
      dueDate: input.dueDate,
      dueTime: input.dueTime,
      category: input.category,
      labels: input.labels,
      projectId: input.projectId,
      dependsOnTaskIds: input.dependsOnTaskIds,
      subtasks: [],
      plannedBlockStart: input.plannedBlockStart,
      plannedBlockEnd: input.plannedBlockEnd,
      reminderAt: input.reminderAt,
      createdAt: now,
      updatedAt: now,
      completedAt: input.status === 'completed' ? now : undefined
    });
  }

  deleteTask(id: string, user: AuthenticatedUser) {
    return this.store.deleteTask(id, user.uid);
  }

  listEvents(user: AuthenticatedUser) {
    return this.store.listEvents(user.uid);
  }

  async saveEvent(input: ReturnType<typeof import('../utils/productivityValidation.ts').validateSaveEventRequest>, user: AuthenticatedUser): Promise<CalendarEventDto> {
    const now = new Date().toISOString();
    const id = input.id || `evt_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveEvent({
      id,
      userId: user.uid,
      title: input.title,
      description: input.description,
      date: input.date,
      startTime: input.startTime,
      endTime: input.endTime,
      category: input.category,
      location: input.location,
      createdAt: now,
      updatedAt: now
    });
  }

  deleteEvent(id: string, user: AuthenticatedUser) {
    return this.store.deleteEvent(id, user.uid);
  }

  listReminders(user: AuthenticatedUser) {
    return this.store.listReminders(user.uid);
  }

  async saveReminder(input: ReturnType<typeof import('../utils/productivityValidation.ts').validateSaveReminderRequest>, user: AuthenticatedUser): Promise<SmartReminderDto> {
    const now = new Date().toISOString();
    const id = input.id || `rem_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveReminder({
      id,
      userId: user.uid,
      title: input.title,
      message: input.message,
      targetType: input.targetType,
      targetId: input.targetId,
      triggerAtIso: input.triggerAtIso,
      enabled: input.enabled,
      permissionStateAtSchedule: input.permissionStateAtSchedule,
      status: input.status,
      createdAt: now,
      updatedAt: now
    });
  }

  deleteReminder(id: string, user: AuthenticatedUser) {
    return this.store.deleteReminder(id, user.uid);
  }

  listGoals(user: AuthenticatedUser) {
    return this.store.listGoals(user.uid);
  }

  async saveGoal(input: ReturnType<typeof import('../utils/productivityValidation.ts').validateSaveGoalRequest>, user: AuthenticatedUser): Promise<HabitGoalDto> {
    const now = new Date().toISOString();
    const id = input.id || `goal_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveGoal({
      id,
      userId: user.uid,
      title: input.title,
      description: input.description,
      timeframe: input.timeframe,
      targetPerPeriod: input.targetPerPeriod,
      category: input.category,
      reminderTime: input.reminderTime,
      completedDates: input.completedDates,
      createdAt: now,
      updatedAt: now
    });
  }

  deleteGoal(id: string, user: AuthenticatedUser) {
    return this.store.deleteGoal(id, user.uid);
  }

  listProjects(user: AuthenticatedUser) {
    return this.store.listProjects(user.uid);
  }

  async saveProject(input: ReturnType<typeof import('../utils/productivityValidation.ts').validateSaveProjectRequest>, user: AuthenticatedUser): Promise<ProjectDto> {
    const now = new Date().toISOString();
    const id = input.id || `proj_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveProject({
      id,
      userId: user.uid,
      title: input.title,
      description: input.description,
      priority: input.priority,
      deadline: input.deadline,
      status: input.status,
      aiSummary: input.aiSummary,
      createdAt: now,
      updatedAt: now
    });
  }

  deleteProject(id: string, user: AuthenticatedUser) {
    return this.store.deleteProject(id, user.uid);
  }

  listMeetings(user: AuthenticatedUser) {
    return this.store.listMeetings(user.uid);
  }

  saveMeeting(meeting: MeetingRecordDto) {
    return this.store.saveMeeting(meeting);
  }

  deleteMeeting(id: string, user: AuthenticatedUser) {
    return this.store.deleteMeeting(id, user.uid);
  }

  listNotes(user: AuthenticatedUser) {
    return this.store.listNotes(user.uid);
  }

  async saveNote(input: ReturnType<typeof import('../utils/productivityValidation.ts').validateSaveNoteRequest>, user: AuthenticatedUser): Promise<ProductivityNoteDto> {
    const now = new Date().toISOString();
    const id = input.id || `note_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveNote({
      id,
      userId: user.uid,
      title: input.title,
      content: input.content,
      category: input.category,
      linkedTaskId: input.linkedTaskId,
      linkedMeetingId: input.linkedMeetingId,
      isFavorite: input.isFavorite,
      aiSummary: input.aiSummary,
      createdAt: now,
      updatedAt: now
    });
  }

  deleteNote(id: string, user: AuthenticatedUser) {
    return this.store.deleteNote(id, user.uid);
  }

  async buildReport(user: AuthenticatedUser): Promise<ProductivityReportResponse> {
    const [tasks, goals, projects, events, meetings, notes] = await Promise.all([
      this.store.listTasks(user.uid),
      this.store.listGoals(user.uid),
      this.store.listProjects(user.uid),
      this.store.listEvents(user.uid),
      this.store.listMeetings(user.uid),
      this.store.listNotes(user.uid)
    ]);

    const tasksCompleted = tasks.filter((t) => t.status === 'completed').length;
    const tasksPending = tasks.filter((t) => t.status === 'pending').length;
    const tasksInProgress = tasks.filter((t) => t.status === 'in_progress').length;
    const completionRatePercent = tasks.length > 0 ? Math.round((tasksCompleted * 100) / tasks.length) : 0;
    const goalCheckInsTotal = goals.reduce((sum, g) => sum + g.completedDates.length, 0);
    const projectsCompleted = projects.filter((p) => p.status === 'completed').length;

    const trendSummary =
      tasks.length === 0
        ? 'No recorded tasks yet. Add and complete tasks to measure your completion rate over time.'
        : `Completed ${tasksCompleted} of ${tasks.length} recorded tasks (${completionRatePercent}%), with ${goalCheckInsTotal} logged goal check-ins.`;

    return {
      success: true,
      generatedAt: new Date().toISOString(),
      tasksTotal: tasks.length,
      tasksCompleted,
      tasksPending,
      tasksInProgress,
      completionRatePercent,
      goalsTotal: goals.length,
      goalCheckInsTotal,
      projectsTotal: projects.length,
      projectsCompleted,
      upcomingEventsCount: events.length,
      meetingsRecordedCount: meetings.length,
      notesCount: notes.length,
      trendSummary,
      disclaimer: 'All counts and completion percentages are calculated strictly from recorded workspace data.'
    };
  }

  private async invokeJsonPrompt(
    requestedProvider: RequestedProviderId,
    requestedModel: string,
    responseLanguage: string,
    user: AuthenticatedUser,
    systemPrompt: string,
    userPrompt: string,
    context: ChatContextMessage[] = []
  ): Promise<{ providerId: ProviderId; modelId: string; json: Record<string, unknown>; rawText: string }> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider,
      requestedModel,
      message: userPrompt,
      responseLanguage,
      userTier: user.tier,
      attachments: []
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'productivity'
    });

    const candidates = [{ provider: selection.provider, model: selection.model }, ...selection.fallbackCandidates];
    let lastError: unknown;
    for (const candidate of candidates) {
      try {
        const result = await candidate.provider.generateChatCompletion({
          modelId: candidate.model.id,
          systemPrompt,
          userMessage: userPrompt,
          context,
          timeoutMs: Math.max(this.env.requestTimeoutMs, 60_000)
        });
        return {
          providerId: result.providerId,
          modelId: result.modelId,
          json: this.extractJsonObject(result.text),
          rawText: result.text.trim()
        };
      } catch (err) {
        lastError = err;
      }
    }

    if (lastError instanceof AppHttpError) throw lastError;
    throw new AppHttpError(
      503,
      'PROVIDER_UNAVAILABLE',
      lastError instanceof Error ? lastError.message : 'All configured AI productivity providers failed.'
    );
  }

  private extractJsonObject(raw: string): Record<string, unknown> {
    const cleaned = raw.trim().replace(/^```(?:json)?\s*/i, '').replace(/```$/i, '').trim();
    const start = cleaned.indexOf('{');
    const end = cleaned.lastIndexOf('}');
    if (start >= 0 && end > start) {
      try {
        const parsed = JSON.parse(cleaned.slice(start, end + 1)) as unknown;
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          return parsed as Record<string, unknown>;
        }
      } catch {
        // Fallback below
      }
    }
    return { content: cleaned };
  }

  private parseProposedTasks(raw: unknown): ProposedTaskDraftDto[] {
    if (!Array.isArray(raw)) return [];
    const drafts: ProposedTaskDraftDto[] = [];
    for (const entry of raw) {
      if (!entry || typeof entry !== 'object') continue;
      const rec = entry as Record<string, unknown>;
      const title = this.asString(rec.title);
      if (!title) continue;
      drafts.push({
        title,
        description: this.asString(rec.description),
        priority: normalizePriority(rec.priority, 'medium'),
        category: normalizeCategory(rec.category, 'work') as PlannerCategory,
        dueDate: this.asString(rec.dueDate),
        plannedBlockStart: this.asString(rec.plannedBlockStart) || undefined,
        plannedBlockEnd: this.asString(rec.plannedBlockEnd) || undefined,
        subtasks: this.asStringArray(rec.subtasks),
        targetTaskId: this.asString(rec.targetTaskId) || undefined
      });
    }
    return drafts;
  }

  private resolveMainText(candidate: unknown, rawText: string): string {
    const text = this.asString(candidate) || rawText.trim();
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'AI provider returned empty productivity output.');
    }
    return text;
  }

  private asString(val: unknown): string {
    return typeof val === 'string' ? val.trim() : '';
  }

  private asStringArray(val: unknown): string[] {
    if (!Array.isArray(val)) return [];
    return val.filter((v): v is string => typeof v === 'string').map((v) => v.trim()).filter(Boolean);
  }
}
