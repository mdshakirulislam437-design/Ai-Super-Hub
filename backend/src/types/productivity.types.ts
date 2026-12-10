import type { ChatContextMessage, ProviderId } from './api.types.ts';

export type TaskPriority = 'low' | 'medium' | 'high' | 'urgent';
export type TaskStatus = 'pending' | 'in_progress' | 'completed';
export type PlannerCategory = 'work' | 'study' | 'personal' | 'meeting' | 'health';
export type ProductivityNoteCategory = 'quick' | 'meeting' | 'idea' | 'task_linked';
export type ProductivityAssistantMode =
  | 'organize_tasks'
  | 'daily_plan'
  | 'break_down'
  | 'prioritize'
  | 'summarize_tasks'
  | 'schedule'
  | 'project_help'
  | 'qa';
export type MeetingAssistantMode = 'agenda' | 'prep_notes' | 'summary_from_text' | 'action_items';

export interface ProductivitySubtaskDto {
  id: string;
  title: string;
  completed: boolean;
}

export interface ProductivityTaskDto {
  id: string;
  userId: string;
  title: string;
  description: string;
  priority: TaskPriority;
  status: TaskStatus;
  dueDate: string; // YYYY-MM-DD or ''
  dueTime: string; // HH:mm or ''
  category: PlannerCategory;
  labels: string[];
  projectId?: string;
  dependsOnTaskIds: string[];
  subtasks: ProductivitySubtaskDto[];
  plannedBlockStart?: string;
  plannedBlockEnd?: string;
  reminderAt?: string;
  createdAt: string;
  updatedAt: string;
  completedAt?: string;
}

export interface CalendarEventDto {
  id: string;
  userId: string;
  title: string;
  description: string;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime: string; // HH:mm
  category: PlannerCategory;
  location: string;
  reminderMinutesBefore?: number;
  createdAt: string;
  updatedAt: string;
}

export interface SmartReminderDto {
  id: string;
  userId: string;
  title: string;
  message: string;
  targetType: 'task' | 'event' | 'goal' | 'custom';
  targetId?: string;
  triggerAtIso: string;
  enabled: boolean;
  permissionStateAtSchedule: 'granted' | 'denied' | 'unknown';
  status: 'scheduled' | 'sent' | 'cancelled' | 'permission_denied';
  createdAt: string;
  updatedAt: string;
}

export interface HabitGoalDto {
  id: string;
  userId: string;
  title: string;
  description: string;
  timeframe: 'daily' | 'weekly';
  targetPerPeriod: number;
  category: PlannerCategory;
  reminderTime?: string; // HH:mm
  completedDates: string[]; // YYYY-MM-DD strictly recorded
  createdAt: string;
  updatedAt: string;
}

export interface ProjectDto {
  id: string;
  userId: string;
  title: string;
  description: string;
  priority: TaskPriority;
  deadline: string; // YYYY-MM-DD or ''
  status: 'active' | 'completed' | 'archived';
  aiSummary?: string;
  createdAt: string;
  updatedAt: string;
}

export interface MeetingRecordDto {
  id: string;
  userId: string;
  title: string;
  date: string;
  participants: string[];
  notesOrTranscript: string;
  agendaItems: string[];
  prepNotes: string;
  summary: string;
  actionItems: Array<{ title: string; priority: TaskPriority; dueDate: string }>;
  transcriptSource: 'user_text' | 'audio_stt' | 'none';
  createdAt: string;
  updatedAt: string;
}

export interface ProductivityNoteDto {
  id: string;
  userId: string;
  title: string;
  content: string;
  category: ProductivityNoteCategory;
  linkedTaskId?: string;
  linkedMeetingId?: string;
  isFavorite: boolean;
  aiSummary?: string;
  createdAt: string;
  updatedAt: string;
}

export interface ProposedTaskDraftDto {
  title: string;
  description: string;
  priority: TaskPriority;
  category: PlannerCategory;
  dueDate: string;
  plannedBlockStart?: string;
  plannedBlockEnd?: string;
  subtasks: string[];
  targetTaskId?: string;
}

export interface ProductivityCapabilitiesResponse {
  success: true;
  aiProductivityAvailable: boolean;
  sttAvailable: boolean;
  externalCalendarSyncConfigured: false;
  limitationsNote: string;
  honestyNotices: {
    aiAssistantNotice: string;
    calendarNotice: string;
    notificationNotice: string;
    meetingAudioNotice: string;
    reportsNotice: string;
  };
}

export interface ProductivityAssistantRequestBody {
  mode?: ProductivityAssistantMode;
  prompt?: string;
  provider?: string;
  model?: string;
  language?: string;
  tasksContext?: Array<{
    id?: string;
    title?: string;
    priority?: string;
    status?: string;
    dueDate?: string;
    category?: string;
  }>;
  conversationContext?: ChatContextMessage[];
}

export interface ProductivityAssistantResponse {
  success: true;
  mode: ProductivityAssistantMode;
  requiresConfirmation: true;
  confirmationPrompt: string;
  title: string;
  answer: string;
  recommendations: string[];
  proposedTasks: ProposedTaskDraftDto[];
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface ProjectPlanRequestBody {
  projectTitle?: string;
  projectDescription?: string;
  deadline?: string;
  priority?: TaskPriority;
  provider?: string;
  model?: string;
  language?: string;
  existingTasks?: string[];
}

export interface ProjectPlanResponse {
  success: true;
  requiresConfirmation: true;
  confirmationPrompt: string;
  summary: string;
  milestones: string[];
  proposedTasks: ProposedTaskDraftDto[];
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface MeetingAssistantRequestBody {
  mode?: MeetingAssistantMode;
  meetingTitle?: string;
  meetingDate?: string;
  participants?: string[];
  notesOrTranscript?: string;
  provider?: string;
  model?: string;
  language?: string;
}

export interface MeetingAssistantResponse {
  success: true;
  mode: MeetingAssistantMode;
  requiresConfirmation: true;
  agendaItems: string[];
  prepNotes: string;
  summary: string;
  decisions: string[];
  actionItems: Array<{ title: string; priority: TaskPriority; dueDate: string }>;
  followUpMessage: string;
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface MeetingAudioTranscribeRequestBody {
  audioBase64?: string;
  mimeType?: string;
  fileName?: string;
  language?: string;
}

export interface MeetingAudioTranscribeResponse {
  success: true;
  transcript: string;
  sttProvider: string;
  language: string;
}

export interface NoteSummarizeRequestBody {
  title?: string;
  content?: string;
  provider?: string;
  model?: string;
  language?: string;
}

export interface NoteSummarizeResponse {
  success: true;
  summary: string;
  keyPoints: string[];
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface ProductivityReportResponse {
  success: true;
  generatedAt: string;
  tasksTotal: number;
  tasksCompleted: number;
  tasksPending: number;
  tasksInProgress: number;
  completionRatePercent: number;
  goalsTotal: number;
  goalCheckInsTotal: number;
  projectsTotal: number;
  projectsCompleted: number;
  upcomingEventsCount: number;
  meetingsRecordedCount: number;
  notesCount: number;
  trendSummary: string;
  disclaimer: string;
}
