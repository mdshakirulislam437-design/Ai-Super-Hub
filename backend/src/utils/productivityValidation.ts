import type { ChatContextMessage, RequestedProviderId } from '../types/api.types.ts';
import type {
  MeetingAssistantMode,
  PlannerCategory,
  ProductivityAssistantMode,
  ProductivityNoteCategory,
  TaskPriority,
  TaskStatus
} from '../types/productivity.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

const VALID_PROVIDERS = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const VALID_LANG_CODES = new Set<string>(SUPPORTED_LANGUAGES.map((l) => l.code));

function validateProviderAndModel(provider: string, model: string): {
  requestedProvider: RequestedProviderId;
  requestedModel: string;
} {
  const norm = provider.trim().toLowerCase();
  const requestedProvider = (VALID_PROVIDERS.has(norm) ? norm : 'auto') as RequestedProviderId;
  const requestedModel = model.trim() || 'auto';
  return { requestedProvider, requestedModel };
}

function validateResponseLanguage(language: string): string {
  const norm = language.trim();
  return VALID_LANG_CODES.has(norm) ? norm : 'en';
}

const VALID_PRIORITIES = new Set<TaskPriority>(['low', 'medium', 'high', 'urgent']);
const VALID_STATUSES = new Set<TaskStatus>(['pending', 'in_progress', 'completed']);
const VALID_CATEGORIES = new Set<PlannerCategory>(['work', 'study', 'personal', 'meeting', 'health']);
const VALID_NOTE_CATEGORIES = new Set<ProductivityNoteCategory>(['quick', 'meeting', 'idea', 'task_linked']);
const VALID_ASSISTANT_MODES = new Set<ProductivityAssistantMode>([
  'organize_tasks',
  'daily_plan',
  'break_down',
  'prioritize',
  'summarize_tasks',
  'schedule',
  'project_help',
  'qa'
]);
const VALID_MEETING_MODES = new Set<MeetingAssistantMode>([
  'agenda',
  'prep_notes',
  'summary_from_text',
  'action_items'
]);

function requireBodyObject(body: unknown): Record<string, unknown> {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new AppHttpError(400, 'INVALID_BODY', 'Request body must be a JSON object.');
  }
  return body as Record<string, unknown>;
}

function readOptionalString(obj: Record<string, unknown>, key: string, maxLen = 4000): string {
  const raw = obj[key];
  if (raw === undefined || raw === null) return '';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_FIELD', `${key} must be a string.`);
  }
  return raw.trim().slice(0, maxLen);
}

function readRequiredString(obj: Record<string, unknown>, key: string, maxLen = 4000): string {
  const value = readOptionalString(obj, key, maxLen);
  if (!value) {
    throw new AppHttpError(400, 'MISSING_FIELD', `${key} is required.`);
  }
  return value;
}

function readStringArray(obj: Record<string, unknown>, key: string, maxItems = 40): string[] {
  const raw = obj[key];
  if (raw === undefined || raw === null) return [];
  if (!Array.isArray(raw)) {
    throw new AppHttpError(400, 'INVALID_FIELD', `${key} must be an array.`);
  }
  return raw
    .filter((v): v is string => typeof v === 'string')
    .map((v) => v.trim())
    .filter(Boolean)
    .slice(0, maxItems);
}

export function normalizePriority(raw: unknown, fallback: TaskPriority = 'medium'): TaskPriority {
  const str = typeof raw === 'string' ? raw.trim().toLowerCase() as TaskPriority : fallback;
  return VALID_PRIORITIES.has(str) ? str : fallback;
}

export function normalizeStatus(raw: unknown, fallback: TaskStatus = 'pending'): TaskStatus {
  const str = typeof raw === 'string' ? raw.trim().toLowerCase() as TaskStatus : fallback;
  return VALID_STATUSES.has(str) ? str : fallback;
}

export function normalizeCategory(raw: unknown, fallback: PlannerCategory = 'personal'): PlannerCategory {
  const str = typeof raw === 'string' ? raw.trim().toLowerCase() as PlannerCategory : fallback;
  return VALID_CATEGORIES.has(str) ? str : fallback;
}

export function normalizeNoteCategory(raw: unknown): ProductivityNoteCategory {
  const str = typeof raw === 'string' ? raw.trim().toLowerCase() as ProductivityNoteCategory : 'quick';
  return VALID_NOTE_CATEGORIES.has(str) ? str : 'quick';
}

export interface ValidatedAssistantRequest {
  mode: ProductivityAssistantMode;
  prompt: string;
  provider: RequestedProviderId;
  model: string;
  language: string;
  tasksSummary: string;
  conversationContext: ChatContextMessage[];
}

export function validateProductivityAssistantRequest(body: unknown): ValidatedAssistantRequest {
  const obj = requireBodyObject(body);
  const rawMode = readOptionalString(obj, 'mode', 40) as ProductivityAssistantMode;
  const mode: ProductivityAssistantMode = VALID_ASSISTANT_MODES.has(rawMode) ? rawMode : 'qa';
  const prompt = readRequiredString(obj, 'prompt', 4000);
  const { requestedProvider, requestedModel } = validateProviderAndModel(
    readOptionalString(obj, 'provider', 40) || 'auto',
    readOptionalString(obj, 'model', 100) || 'auto'
  );
  const language = validateResponseLanguage(readOptionalString(obj, 'language', 20) || 'en');

  const rawTasks = Array.isArray(obj.tasksContext) ? obj.tasksContext.slice(0, 40) : [];
  const tasksSummary = rawTasks
    .map((t) => {
      if (!t || typeof t !== 'object') return '';
      const r = t as Record<string, unknown>;
      const title = typeof r.title === 'string' ? r.title.trim() : '';
      if (!title) return '';
      const status = typeof r.status === 'string' ? r.status : 'pending';
      const priority = typeof r.priority === 'string' ? r.priority : 'medium';
      const due = typeof r.dueDate === 'string' && r.dueDate.trim() ? ` due ${r.dueDate.trim()}` : '';
      return `- [${status} | ${priority}] ${title}${due}`;
    })
    .filter(Boolean)
    .join('\n');

  const rawCtx = Array.isArray(obj.conversationContext) ? obj.conversationContext.slice(-8) : [];
  const conversationContext: ChatContextMessage[] = rawCtx
    .filter((c): c is ChatContextMessage =>
      Boolean(
        c &&
          typeof c === 'object' &&
          ((c as ChatContextMessage).role === 'user' || (c as ChatContextMessage).role === 'assistant') &&
          typeof (c as ChatContextMessage).content === 'string'
      )
    )
    .map((c) => ({ role: c.role, content: c.content.slice(0, 1500) }));

  return {
    mode,
    prompt,
    provider: requestedProvider,
    model: requestedModel,
    language,
    tasksSummary,
    conversationContext
  };
}

export interface ValidatedProjectPlanRequest {
  projectTitle: string;
  projectDescription: string;
  deadline: string;
  priority: TaskPriority;
  provider: RequestedProviderId;
  model: string;
  language: string;
  existingTasks: string[];
}

export function validateProjectPlanRequest(body: unknown): ValidatedProjectPlanRequest {
  const obj = requireBodyObject(body);
  const projectTitle = readRequiredString(obj, 'projectTitle', 200);
  const projectDescription = readOptionalString(obj, 'projectDescription', 3000);
  const deadline = readOptionalString(obj, 'deadline', 30);
  const priority = normalizePriority(obj.priority, 'medium');
  const { requestedProvider, requestedModel } = validateProviderAndModel(
    readOptionalString(obj, 'provider', 40) || 'auto',
    readOptionalString(obj, 'model', 100) || 'auto'
  );
  const language = validateResponseLanguage(readOptionalString(obj, 'language', 20) || 'en');
  const existingTasks = readStringArray(obj, 'existingTasks', 30);

  return {
    projectTitle,
    projectDescription,
    deadline,
    priority,
    provider: requestedProvider,
    model: requestedModel,
    language,
    existingTasks
  };
}

export interface ValidatedMeetingAssistantRequest {
  mode: MeetingAssistantMode;
  meetingTitle: string;
  meetingDate: string;
  participants: string[];
  notesOrTranscript: string;
  provider: RequestedProviderId;
  model: string;
  language: string;
}

export function validateMeetingAssistantRequest(body: unknown): ValidatedMeetingAssistantRequest {
  const obj = requireBodyObject(body);
  const rawMode = readOptionalString(obj, 'mode', 40) as MeetingAssistantMode;
  const mode: MeetingAssistantMode = VALID_MEETING_MODES.has(rawMode) ? rawMode : 'summary_from_text';
  const meetingTitle = readRequiredString(obj, 'meetingTitle', 200);
  const meetingDate = readOptionalString(obj, 'meetingDate', 30);
  const participants = readStringArray(obj, 'participants', 30);
  const notesOrTranscript = readOptionalString(obj, 'notesOrTranscript', 20000);
  if ((mode === 'summary_from_text' || mode === 'action_items') && !notesOrTranscript) {
    throw new AppHttpError(
      400,
      'MISSING_MEETING_TEXT',
      'Provide meeting notes or transcript before generating a summary or extracting action items.'
    );
  }
  const { requestedProvider, requestedModel } = validateProviderAndModel(
    readOptionalString(obj, 'provider', 40) || 'auto',
    readOptionalString(obj, 'model', 100) || 'auto'
  );
  const language = validateResponseLanguage(readOptionalString(obj, 'language', 20) || 'en');

  return {
    mode,
    meetingTitle,
    meetingDate,
    participants,
    notesOrTranscript,
    provider: requestedProvider,
    model: requestedModel,
    language
  };
}

export function validateNoteSummarizeRequest(body: unknown) {
  const obj = requireBodyObject(body);
  const title = readOptionalString(obj, 'title', 200) || 'Note';
  const content = readRequiredString(obj, 'content', 20000);
  const { requestedProvider, requestedModel } = validateProviderAndModel(
    readOptionalString(obj, 'provider', 40) || 'auto',
    readOptionalString(obj, 'model', 100) || 'auto'
  );
  const language = validateResponseLanguage(readOptionalString(obj, 'language', 20) || 'en');
  return { title, content, provider: requestedProvider, model: requestedModel, language };
}

export function validateSaveTaskRequest(body: unknown) {
  const obj = requireBodyObject(body);
  return {
    id: readOptionalString(obj, 'id', 80),
    title: readRequiredString(obj, 'title', 240),
    description: readOptionalString(obj, 'description', 4000),
    priority: normalizePriority(obj.priority, 'medium'),
    status: normalizeStatus(obj.status, 'pending'),
    dueDate: readOptionalString(obj, 'dueDate', 30),
    dueTime: readOptionalString(obj, 'dueTime', 16),
    category: normalizeCategory(obj.category, 'personal'),
    labels: readStringArray(obj, 'labels', 15),
    projectId: readOptionalString(obj, 'projectId', 80) || undefined,
    dependsOnTaskIds: readStringArray(obj, 'dependsOnTaskIds', 20),
    plannedBlockStart: readOptionalString(obj, 'plannedBlockStart', 16) || undefined,
    plannedBlockEnd: readOptionalString(obj, 'plannedBlockEnd', 16) || undefined,
    reminderAt: readOptionalString(obj, 'reminderAt', 40) || undefined
  };
}

export function validateSaveEventRequest(body: unknown) {
  const obj = requireBodyObject(body);
  return {
    id: readOptionalString(obj, 'id', 80),
    title: readRequiredString(obj, 'title', 200),
    description: readOptionalString(obj, 'description', 2000),
    date: readRequiredString(obj, 'date', 30),
    startTime: readOptionalString(obj, 'startTime', 16) || '09:00',
    endTime: readOptionalString(obj, 'endTime', 16) || '10:00',
    category: normalizeCategory(obj.category, 'meeting'),
    location: readOptionalString(obj, 'location', 200)
  };
}

export function validateSaveGoalRequest(body: unknown) {
  const obj = requireBodyObject(body);
  const tf = readOptionalString(obj, 'timeframe', 16);
  const target = typeof obj.targetPerPeriod === 'number' && obj.targetPerPeriod > 0
    ? Math.min(30, Math.round(obj.targetPerPeriod))
    : 1;
  return {
    id: readOptionalString(obj, 'id', 80),
    title: readRequiredString(obj, 'title', 200),
    description: readOptionalString(obj, 'description', 2000),
    timeframe: (tf === 'weekly' ? 'weekly' : 'daily') as 'daily' | 'weekly',
    targetPerPeriod: target,
    category: normalizeCategory(obj.category, 'health'),
    reminderTime: readOptionalString(obj, 'reminderTime', 16) || undefined,
    completedDates: readStringArray(obj, 'completedDates', 366)
  };
}

export function validateSaveProjectRequest(body: unknown) {
  const obj = requireBodyObject(body);
  const rawStatus = readOptionalString(obj, 'status', 20);
  const status: 'active' | 'completed' | 'archived' =
    rawStatus === 'completed' || rawStatus === 'archived' ? rawStatus : 'active';
  return {
    id: readOptionalString(obj, 'id', 80),
    title: readRequiredString(obj, 'title', 200),
    description: readOptionalString(obj, 'description', 4000),
    priority: normalizePriority(obj.priority, 'medium'),
    deadline: readOptionalString(obj, 'deadline', 30),
    status,
    aiSummary: readOptionalString(obj, 'aiSummary', 4000) || undefined
  };
}

export function validateSaveNoteRequest(body: unknown) {
  const obj = requireBodyObject(body);
  return {
    id: readOptionalString(obj, 'id', 80),
    title: readRequiredString(obj, 'title', 200),
    content: readOptionalString(obj, 'content', 20000),
    category: normalizeNoteCategory(obj.category),
    linkedTaskId: readOptionalString(obj, 'linkedTaskId', 80) || undefined,
    linkedMeetingId: readOptionalString(obj, 'linkedMeetingId', 80) || undefined,
    isFavorite: Boolean(obj.isFavorite),
    aiSummary: readOptionalString(obj, 'aiSummary', 4000) || undefined
  };
}

export function validateSaveReminderRequest(body: unknown) {
  const obj = requireBodyObject(body);
  const rawTarget = readOptionalString(obj, 'targetType', 20);
  const targetType: 'task' | 'event' | 'goal' | 'custom' =
    rawTarget === 'task' || rawTarget === 'event' || rawTarget === 'goal' ? rawTarget : 'custom';
  const rawPerm = readOptionalString(obj, 'permissionStateAtSchedule', 20);
  const permissionStateAtSchedule: 'granted' | 'denied' | 'unknown' =
    rawPerm === 'granted' || rawPerm === 'denied' ? rawPerm : 'unknown';
  const rawStatus = readOptionalString(obj, 'status', 30);
  const status: 'scheduled' | 'sent' | 'cancelled' | 'permission_denied' =
    rawStatus === 'sent' || rawStatus === 'cancelled' || rawStatus === 'permission_denied'
      ? rawStatus
      : 'scheduled';

  return {
    id: readOptionalString(obj, 'id', 80),
    title: readRequiredString(obj, 'title', 200),
    message: readOptionalString(obj, 'message', 1000),
    targetType,
    targetId: readOptionalString(obj, 'targetId', 80) || undefined,
    triggerAtIso: readRequiredString(obj, 'triggerAtIso', 50),
    enabled: obj.enabled !== false,
    permissionStateAtSchedule,
    status
  };
}
