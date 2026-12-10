import type {
  CalendarEventDto,
  HabitGoalDto,
  MeetingRecordDto,
  ProductivityNoteDto,
  ProductivityTaskDto,
  ProjectDto,
  SmartReminderDto
} from '../types/productivity.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface ProductivityStore {
  listTasks(userId: string): Promise<ProductivityTaskDto[]>;
  saveTask(task: ProductivityTaskDto): Promise<ProductivityTaskDto>;
  deleteTask(id: string, userId: string): Promise<boolean>;

  listEvents(userId: string): Promise<CalendarEventDto[]>;
  saveEvent(event: CalendarEventDto): Promise<CalendarEventDto>;
  deleteEvent(id: string, userId: string): Promise<boolean>;

  listReminders(userId: string): Promise<SmartReminderDto[]>;
  saveReminder(reminder: SmartReminderDto): Promise<SmartReminderDto>;
  deleteReminder(id: string, userId: string): Promise<boolean>;

  listGoals(userId: string): Promise<HabitGoalDto[]>;
  saveGoal(goal: HabitGoalDto): Promise<HabitGoalDto>;
  deleteGoal(id: string, userId: string): Promise<boolean>;

  listProjects(userId: string): Promise<ProjectDto[]>;
  saveProject(project: ProjectDto): Promise<ProjectDto>;
  deleteProject(id: string, userId: string): Promise<boolean>;

  listMeetings(userId: string): Promise<MeetingRecordDto[]>;
  saveMeeting(meeting: MeetingRecordDto): Promise<MeetingRecordDto>;
  deleteMeeting(id: string, userId: string): Promise<boolean>;

  listNotes(userId: string): Promise<ProductivityNoteDto[]>;
  saveNote(note: ProductivityNoteDto): Promise<ProductivityNoteDto>;
  deleteNote(id: string, userId: string): Promise<boolean>;
}

function assertOwner(ownerId: string, requesterId: string): void {
  if (ownerId !== requesterId) {
    throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to access this productivity record.');
  }
}

export class InMemoryProductivityStore implements ProductivityStore {
  private readonly tasks = new Map<string, ProductivityTaskDto>();
  private readonly events = new Map<string, CalendarEventDto>();
  private readonly reminders = new Map<string, SmartReminderDto>();
  private readonly goals = new Map<string, HabitGoalDto>();
  private readonly projects = new Map<string, ProjectDto>();
  private readonly meetings = new Map<string, MeetingRecordDto>();
  private readonly notes = new Map<string, ProductivityNoteDto>();

  async listTasks(userId: string): Promise<ProductivityTaskDto[]> {
    return Array.from(this.tasks.values())
      .filter((t) => t.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async saveTask(task: ProductivityTaskDto): Promise<ProductivityTaskDto> {
    const existing = this.tasks.get(task.id);
    if (existing) assertOwner(existing.userId, task.userId);
    if (task.dependsOnTaskIds.includes(task.id)) {
      throw new AppHttpError(400, 'INVALID_DEPENDENCY', 'A task cannot depend on itself.');
    }
    this.tasks.set(task.id, task);
    return task;
  }

  async deleteTask(id: string, userId: string): Promise<boolean> {
    const existing = this.tasks.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.tasks.delete(id);
  }

  async listEvents(userId: string): Promise<CalendarEventDto[]> {
    return Array.from(this.events.values())
      .filter((e) => e.userId === userId)
      .sort((a, b) => `${a.date}T${a.startTime}`.localeCompare(`${b.date}T${b.startTime}`));
  }

  async saveEvent(event: CalendarEventDto): Promise<CalendarEventDto> {
    const existing = this.events.get(event.id);
    if (existing) assertOwner(existing.userId, event.userId);
    this.events.set(event.id, event);
    return event;
  }

  async deleteEvent(id: string, userId: string): Promise<boolean> {
    const existing = this.events.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.events.delete(id);
  }

  async listReminders(userId: string): Promise<SmartReminderDto[]> {
    return Array.from(this.reminders.values())
      .filter((r) => r.userId === userId)
      .sort((a, b) => a.triggerAtIso.localeCompare(b.triggerAtIso));
  }

  async saveReminder(reminder: SmartReminderDto): Promise<SmartReminderDto> {
    const existing = this.reminders.get(reminder.id);
    if (existing) assertOwner(existing.userId, reminder.userId);
    this.reminders.set(reminder.id, reminder);
    return reminder;
  }

  async deleteReminder(id: string, userId: string): Promise<boolean> {
    const existing = this.reminders.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.reminders.delete(id);
  }

  async listGoals(userId: string): Promise<HabitGoalDto[]> {
    return Array.from(this.goals.values())
      .filter((g) => g.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async saveGoal(goal: HabitGoalDto): Promise<HabitGoalDto> {
    const existing = this.goals.get(goal.id);
    if (existing) assertOwner(existing.userId, goal.userId);
    this.goals.set(goal.id, goal);
    return goal;
  }

  async deleteGoal(id: string, userId: string): Promise<boolean> {
    const existing = this.goals.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.goals.delete(id);
  }

  async listProjects(userId: string): Promise<ProjectDto[]> {
    return Array.from(this.projects.values())
      .filter((p) => p.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async saveProject(project: ProjectDto): Promise<ProjectDto> {
    const existing = this.projects.get(project.id);
    if (existing) assertOwner(existing.userId, project.userId);
    this.projects.set(project.id, project);
    return project;
  }

  async deleteProject(id: string, userId: string): Promise<boolean> {
    const existing = this.projects.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.projects.delete(id);
  }

  async listMeetings(userId: string): Promise<MeetingRecordDto[]> {
    return Array.from(this.meetings.values())
      .filter((m) => m.userId === userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  async saveMeeting(meeting: MeetingRecordDto): Promise<MeetingRecordDto> {
    const existing = this.meetings.get(meeting.id);
    if (existing) assertOwner(existing.userId, meeting.userId);
    this.meetings.set(meeting.id, meeting);
    return meeting;
  }

  async deleteMeeting(id: string, userId: string): Promise<boolean> {
    const existing = this.meetings.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.meetings.delete(id);
  }

  async listNotes(userId: string): Promise<ProductivityNoteDto[]> {
    return Array.from(this.notes.values())
      .filter((n) => n.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async saveNote(note: ProductivityNoteDto): Promise<ProductivityNoteDto> {
    const existing = this.notes.get(note.id);
    if (existing) assertOwner(existing.userId, note.userId);
    this.notes.set(note.id, note);
    return note;
  }

  async deleteNote(id: string, userId: string): Promise<boolean> {
    const existing = this.notes.get(id);
    if (!existing) return false;
    assertOwner(existing.userId, userId);
    return this.notes.delete(id);
  }
}
