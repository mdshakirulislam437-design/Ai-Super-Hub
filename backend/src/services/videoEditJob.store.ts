import type { VideoEditHistoryEntryDto, VideoEditPlanJobDto } from '../types/videoEdit.types.ts';

export interface VideoEditJobStore {
  saveJob(job: VideoEditPlanJobDto): Promise<VideoEditPlanJobDto>;
  getJob(jobId: string): Promise<VideoEditPlanJobDto | null>;
  saveHistory(entry: VideoEditHistoryEntryDto): Promise<VideoEditHistoryEntryDto>;
  listHistory(userId: string, projectId?: string, limit?: number): Promise<VideoEditHistoryEntryDto[]>;
  getHistoryEntry(historyId: string): Promise<VideoEditHistoryEntryDto | null>;
  deleteHistoryEntry(userId: string, historyId: string): Promise<boolean>;
}

export class InMemoryVideoEditJobStore implements VideoEditJobStore {
  private readonly jobs = new Map<string, VideoEditPlanJobDto>();
  private readonly history = new Map<string, VideoEditHistoryEntryDto>();

  async saveJob(job: VideoEditPlanJobDto): Promise<VideoEditPlanJobDto> {
    this.jobs.set(job.jobId, job);
    return job;
  }

  async getJob(jobId: string): Promise<VideoEditPlanJobDto | null> {
    return this.jobs.get(jobId) ?? null;
  }

  async saveHistory(entry: VideoEditHistoryEntryDto): Promise<VideoEditHistoryEntryDto> {
    this.history.set(entry.historyId, entry);
    return entry;
  }

  async listHistory(
    userId: string,
    projectId?: string,
    limit = 50
  ): Promise<VideoEditHistoryEntryDto[]> {
    return Array.from(this.history.values())
      .filter((item) => item.userId === userId && (!projectId || item.projectId === projectId))
      .sort((a, b) => b.timestamp.localeCompare(a.timestamp))
      .slice(0, limit);
  }

  async getHistoryEntry(historyId: string): Promise<VideoEditHistoryEntryDto | null> {
    return this.history.get(historyId) ?? null;
  }

  async deleteHistoryEntry(userId: string, historyId: string): Promise<boolean> {
    const existing = this.history.get(historyId);
    if (!existing || existing.userId !== userId) {
      return false;
    }
    return this.history.delete(historyId);
  }
}
