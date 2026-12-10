import { randomUUID } from 'node:crypto';
import type {
  ResearchHistoryItemDto,
  ResearchJobDto,
  ResearchPlanStepDto
} from '../types/research.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface ResearchStore {
  createJob(params: {
    userId: string;
    mode: 'quick' | 'deep';
    question: string;
    language: string;
    steps: ResearchPlanStepDto[];
  }): Promise<ResearchJobDto>;
  getJob(userId: string, jobId: string): Promise<ResearchJobDto | null>;
  updateJob(
    userId: string,
    jobId: string,
    updater: (prev: ResearchJobDto) => ResearchJobDto
  ): Promise<ResearchJobDto>;
  cancelJob(userId: string, jobId: string): Promise<ResearchJobDto>;
  pauseJob(userId: string, jobId: string): Promise<ResearchJobDto>;
  registerAbortController(jobId: string, controller: AbortController): void;
  clearAbortController(jobId: string): void;
  isPauseRequested(jobId: string): boolean;

  saveHistoryItem(item: ResearchHistoryItemDto): Promise<ResearchHistoryItemDto>;
  listHistory(userId: string, limit?: number): Promise<ResearchHistoryItemDto[]>;
  getHistoryItem(userId: string, id: string): Promise<ResearchHistoryItemDto | null>;
  deleteHistoryItem(userId: string, id: string): Promise<void>;
}

export class InMemoryResearchStore implements ResearchStore {
  private readonly jobsById = new Map<string, ResearchJobDto>();
  private readonly historyById = new Map<string, ResearchHistoryItemDto>();
  private readonly abortControllers = new Map<string, AbortController>();
  private readonly pauseFlags = new Set<string>();

  async createJob(params: {
    userId: string;
    mode: 'quick' | 'deep';
    question: string;
    language: string;
    steps: ResearchPlanStepDto[];
  }): Promise<ResearchJobDto> {
    const jobId = `rjob_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();
    const job: ResearchJobDto = {
      jobId,
      userId: params.userId,
      mode: params.mode,
      question: params.question,
      language: params.language,
      status: 'running',
      progressPercent: 0,
      currentStepIndex: 0,
      steps: params.steps,
      sources: [],
      documentFindings: [],
      liveWebSearchAvailable: false,
      searchStatusMessage: 'Initializing research workflow...',
      createdAt: now,
      updatedAt: now
    };
    this.jobsById.set(jobId, job);
    return job;
  }

  async getJob(userId: string, jobId: string): Promise<ResearchJobDto | null> {
    const job = this.jobsById.get(jobId);
    if (!job) return null;
    if (job.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have access to this research job.');
    }
    return job;
  }

  async updateJob(
    userId: string,
    jobId: string,
    updater: (prev: ResearchJobDto) => ResearchJobDto
  ): Promise<ResearchJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'RESEARCH_JOB_NOT_FOUND', 'Research job not found.');
    }
    const next: ResearchJobDto = {
      ...updater(existing),
      jobId,
      userId,
      updatedAt: new Date().toISOString()
    };
    this.jobsById.set(jobId, next);
    return next;
  }

  async cancelJob(userId: string, jobId: string): Promise<ResearchJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'RESEARCH_JOB_NOT_FOUND', 'Research job not found.');
    }
    if (existing.status === 'completed' || existing.status === 'failed') {
      throw new AppHttpError(
        409,
        'JOB_ALREADY_FINISHED',
        `Cannot cancel research job that already ${existing.status}.`
      );
    }
    if (existing.status === 'cancelled') return existing;

    this.pauseFlags.delete(jobId);
    const controller = this.abortControllers.get(jobId);
    if (controller) {
      controller.abort();
      this.abortControllers.delete(jobId);
    }

    return this.updateJob(userId, jobId, (prev) => ({
      ...prev,
      status: 'cancelled',
      steps: prev.steps.map((s) =>
        s.status === 'running' || s.status === 'pending' || s.status === 'paused'
          ? { ...s, status: 'cancelled' }
          : s
      ),
      errorMessage: 'Research cancelled by user.'
    }));
  }

  async pauseJob(userId: string, jobId: string): Promise<ResearchJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'RESEARCH_JOB_NOT_FOUND', 'Research job not found.');
    }
    if (existing.status === 'completed' || existing.status === 'failed' || existing.status === 'cancelled') {
      throw new AppHttpError(
        409,
        'JOB_ALREADY_FINISHED',
        `Cannot pause research job in state ${existing.status}.`
      );
    }
    this.pauseFlags.add(jobId);
    return this.updateJob(userId, jobId, (prev) => ({
      ...prev,
      status: 'paused',
      steps: prev.steps.map((s) => (s.status === 'running' ? { ...s, status: 'paused' } : s))
    }));
  }

  registerAbortController(jobId: string, controller: AbortController): void {
    this.abortControllers.set(jobId, controller);
  }

  clearAbortController(jobId: string): void {
    this.abortControllers.delete(jobId);
    this.pauseFlags.delete(jobId);
  }

  isPauseRequested(jobId: string): boolean {
    return this.pauseFlags.has(jobId);
  }

  async saveHistoryItem(item: ResearchHistoryItemDto): Promise<ResearchHistoryItemDto> {
    this.historyById.set(item.id, item);
    return item;
  }

  async listHistory(userId: string, limit = 50): Promise<ResearchHistoryItemDto[]> {
    const items = [...this.historyById.values()]
      .filter((item) => item.userId === userId)
      .sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt));
    return items.slice(0, limit);
  }

  async getHistoryItem(userId: string, id: string): Promise<ResearchHistoryItemDto | null> {
    const item = this.historyById.get(id);
    if (!item) return null;
    if (item.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have access to this research record.');
    }
    return item;
  }

  async deleteHistoryItem(userId: string, id: string): Promise<void> {
    const existing = await this.getHistoryItem(userId, id);
    if (!existing) {
      throw new AppHttpError(404, 'RESEARCH_NOT_FOUND', 'Research history item not found.');
    }
    this.historyById.delete(id);
  }
}
