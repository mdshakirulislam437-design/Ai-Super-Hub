import { randomUUID } from 'node:crypto';
import type { ImageJobDto, ImageJobStatusId, ImageOperationType, ProviderId } from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface ImageJobStore {
  createJob(params: {
    userId: string;
    operation: ImageOperationType;
    provider?: ProviderId;
    model?: string;
    projectId?: string;
  }): Promise<ImageJobDto>;
  getJob(userId: string, jobId: string): Promise<ImageJobDto | null>;
  updateJob(
    userId: string,
    jobId: string,
    updater: (prev: ImageJobDto) => ImageJobDto
  ): Promise<ImageJobDto>;
  cancelJob(userId: string, jobId: string): Promise<ImageJobDto>;
  registerAbortController(jobId: string, controller: AbortController): void;
  clearAbortController(jobId: string): void;
}

export class InMemoryImageJobStore implements ImageJobStore {
  private readonly jobsById = new Map<string, ImageJobDto>();
  private readonly abortControllers = new Map<string, AbortController>();

  async createJob(params: {
    userId: string;
    operation: ImageOperationType;
    provider?: ProviderId;
    model?: string;
    projectId?: string;
  }): Promise<ImageJobDto> {
    const jobId = `imgjob_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();
    const job: ImageJobDto = {
      jobId,
      userId: params.userId,
      operation: params.operation,
      status: 'processing',
      progressPercent: 10,
      provider: params.provider,
      model: params.model,
      projectId: params.projectId,
      resultIds: [],
      createdAt: now,
      updatedAt: now
    };
    this.jobsById.set(jobId, job);
    return job;
  }

  async getJob(userId: string, jobId: string): Promise<ImageJobDto | null> {
    const job = this.jobsById.get(jobId);
    if (!job) return null;
    if (job.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have access to this image job.');
    }
    return job;
  }

  async updateJob(
    userId: string,
    jobId: string,
    updater: (prev: ImageJobDto) => ImageJobDto
  ): Promise<ImageJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'IMAGE_JOB_NOT_FOUND', 'Image job not found.');
    }
    const next: ImageJobDto = {
      ...updater(existing),
      jobId,
      userId,
      updatedAt: new Date().toISOString()
    };
    this.jobsById.set(jobId, next);
    return next;
  }

  async cancelJob(userId: string, jobId: string): Promise<ImageJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'IMAGE_JOB_NOT_FOUND', 'Image job not found.');
    }
    if (existing.status === 'completed' || existing.status === 'failed') {
      throw new AppHttpError(
        409,
        'JOB_ALREADY_FINISHED',
        `Cannot cancel image job that already ${existing.status}.`
      );
    }
    if (existing.status === 'cancelled') {
      return existing;
    }
    const controller = this.abortControllers.get(jobId);
    if (controller) {
      controller.abort();
      this.abortControllers.delete(jobId);
    }
    const nextStatus: ImageJobStatusId = 'cancelled';
    const updated: ImageJobDto = {
      ...existing,
      status: nextStatus,
      updatedAt: new Date().toISOString()
    };
    this.jobsById.set(jobId, updated);
    return updated;
  }

  registerAbortController(jobId: string, controller: AbortController): void {
    this.abortControllers.set(jobId, controller);
  }

  clearAbortController(jobId: string): void {
    this.abortControllers.delete(jobId);
  }
}
