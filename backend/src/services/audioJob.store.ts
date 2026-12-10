import { randomUUID } from 'node:crypto';
import type { AudioTtsJobDto } from '../types/audio.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface StoredAudioBinaryAsset {
  buffer: Buffer;
  mimeType: string;
}

export interface AudioJobStore {
  saveJob(job: AudioTtsJobDto, asset?: StoredAudioBinaryAsset): Promise<AudioTtsJobDto>;
  getJob(userId: string, jobId: string): Promise<AudioTtsJobDto | null>;
  updateJob(
    userId: string,
    jobId: string,
    updater: (prev: AudioTtsJobDto) => AudioTtsJobDto,
    asset?: StoredAudioBinaryAsset
  ): Promise<AudioTtsJobDto>;
  listJobs(userId: string, projectId?: string, limit?: number): Promise<AudioTtsJobDto[]>;
  deleteJob(userId: string, jobId: string): Promise<boolean>;
  getAsset(userId: string, jobId: string): Promise<StoredAudioBinaryAsset | null>;
}

const MAX_STORED_JOBS = 250;

export class InMemoryAudioJobStore implements AudioJobStore {
  private readonly jobsById = new Map<string, AudioTtsJobDto>();
  private readonly assetsById = new Map<string, StoredAudioBinaryAsset>();
  private readonly insertionOrder: string[] = [];

  async saveJob(
    job: AudioTtsJobDto,
    asset?: StoredAudioBinaryAsset
  ): Promise<AudioTtsJobDto> {
    const id = job.jobId || `aud_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();
    const dto: AudioTtsJobDto = {
      ...job,
      jobId: id,
      audioUri: asset ? `/api/v1/audio/assets/${id}` : job.audioUri,
      createdAt: job.createdAt || now,
      updatedAt: now
    };
    this.jobsById.set(id, dto);
    if (!this.insertionOrder.includes(id)) {
      this.insertionOrder.push(id);
    }
    if (asset) {
      this.assetsById.set(id, asset);
    }
    while (this.insertionOrder.length > MAX_STORED_JOBS) {
      const oldest = this.insertionOrder.shift();
      if (oldest) {
        this.jobsById.delete(oldest);
        this.assetsById.delete(oldest);
      }
    }
    return dto;
  }

  async getJob(userId: string, jobId: string): Promise<AudioTtsJobDto | null> {
    const rec = this.jobsById.get(jobId);
    if (!rec) return null;
    if (rec.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have access to this audio job.');
    }
    return rec;
  }

  async updateJob(
    userId: string,
    jobId: string,
    updater: (prev: AudioTtsJobDto) => AudioTtsJobDto,
    asset?: StoredAudioBinaryAsset
  ): Promise<AudioTtsJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new AppHttpError(404, 'AUDIO_JOB_NOT_FOUND', 'Audio synthesis job not found.');
    }
    const next = updater(existing);
    const updated: AudioTtsJobDto = {
      ...next,
      jobId,
      userId,
      audioUri: asset ? `/api/v1/audio/assets/${jobId}` : next.audioUri,
      updatedAt: new Date().toISOString()
    };
    this.jobsById.set(jobId, updated);
    if (asset) {
      this.assetsById.set(jobId, asset);
    }
    return updated;
  }

  async listJobs(userId: string, projectId?: string, limit = 40): Promise<AudioTtsJobDto[]> {
    const clampedLimit = Math.max(1, Math.min(100, limit));
    return Array.from(this.jobsById.values())
      .filter((item) => item.userId === userId)
      .filter((item) => !projectId || item.projectId === projectId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      .slice(0, clampedLimit);
  }

  async deleteJob(userId: string, jobId: string): Promise<boolean> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      return false;
    }
    this.jobsById.delete(jobId);
    this.assetsById.delete(jobId);
    const idx = this.insertionOrder.indexOf(jobId);
    if (idx >= 0) this.insertionOrder.splice(idx, 1);
    return true;
  }

  async getAsset(userId: string, jobId: string): Promise<StoredAudioBinaryAsset | null> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) return null;
    return this.assetsById.get(jobId) ?? null;
  }
}
