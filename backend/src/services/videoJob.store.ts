import { randomUUID } from 'node:crypto';
import type { VideoGenerationJobDto } from '../types/video.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface StoredVideoJobRecord {
  dto: VideoGenerationJobDto;
  externalJobRef: string;
}

export interface StoredVideoBinaryAsset {
  buffer: Buffer;
  mimeType: string;
}

export interface VideoJobStore {
  saveJob(record: StoredVideoJobRecord, asset?: StoredVideoBinaryAsset): Promise<VideoGenerationJobDto>;
  getJob(userId: string, generationId: string): Promise<StoredVideoJobRecord | null>;
  updateJob(userId: string, generationId: string, updater: (prev: StoredVideoJobRecord) => StoredVideoJobRecord, asset?: StoredVideoBinaryAsset): Promise<StoredVideoJobRecord>;
  listHistory(userId: string, options: { projectId?: string; limit: number }): Promise<VideoGenerationJobDto[]>;
  deleteEntry(userId: string, generationId: string): Promise<void>;
  getAsset(userId: string, generationId: string): Promise<StoredVideoBinaryAsset | null>;
}

export class InMemoryVideoJobStore implements VideoJobStore {
  private readonly jobsById = new Map<string, StoredVideoJobRecord>();
  private readonly assetsById = new Map<string, StoredVideoBinaryAsset>();

  async saveJob(
    record: StoredVideoJobRecord,
    asset?: StoredVideoBinaryAsset
  ): Promise<VideoGenerationJobDto> {
    const id = record.dto.generationId || `vg_${randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = new Date().toISOString();
    const dto: VideoGenerationJobDto = {
      ...record.dto,
      generationId: id,
      generatedVideoUri: asset ? `/api/v1/videos/assets/${id}` : record.dto.generatedVideoUri,
      createdAt: record.dto.createdAt || now,
      updatedAt: now
    };
    this.jobsById.set(id, { dto, externalJobRef: record.externalJobRef });
    if (asset) {
      this.assetsById.set(id, asset);
    }
    return dto;
  }

  async getJob(userId: string, generationId: string): Promise<StoredVideoJobRecord | null> {
    const rec = this.jobsById.get(generationId);
    if (!rec) return null;
    if (rec.dto.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have access to this video job.');
    }
    return rec;
  }

  async updateJob(
    userId: string,
    generationId: string,
    updater: (prev: StoredVideoJobRecord) => StoredVideoJobRecord,
    asset?: StoredVideoBinaryAsset
  ): Promise<StoredVideoJobRecord> {
    const existing = await this.getJob(userId, generationId);
    if (!existing) {
      throw new AppHttpError(404, 'VIDEO_JOB_NOT_FOUND', 'Video generation job not found.');
    }
    const next = updater(existing);
    const updatedDto: VideoGenerationJobDto = {
      ...next.dto,
      generationId,
      userId,
      generatedVideoUri: asset ? `/api/v1/videos/assets/${generationId}` : next.dto.generatedVideoUri,
      updatedAt: new Date().toISOString()
    };
    const finalRecord: StoredVideoJobRecord = {
      dto: updatedDto,
      externalJobRef: next.externalJobRef
    };
    this.jobsById.set(generationId, finalRecord);
    if (asset) {
      this.assetsById.set(generationId, asset);
    }
    return finalRecord;
  }

  async listHistory(
    userId: string,
    options: { projectId?: string; limit: number }
  ): Promise<VideoGenerationJobDto[]> {
    const all = Array.from(this.jobsById.values())
      .map((r) => r.dto)
      .filter((item) => item.userId === userId)
      .filter((item) => !options.projectId || item.projectId === options.projectId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    return all.slice(0, options.limit);
  }

  async deleteEntry(userId: string, generationId: string): Promise<void> {
    const existing = await this.getJob(userId, generationId);
    if (!existing) {
      throw new AppHttpError(404, 'VIDEO_JOB_NOT_FOUND', 'Video generation history item not found.');
    }
    this.jobsById.delete(generationId);
    this.assetsById.delete(generationId);
  }

  async getAsset(userId: string, generationId: string): Promise<StoredVideoBinaryAsset | null> {
    const existing = await this.getJob(userId, generationId);
    if (!existing) return null;
    return this.assetsById.get(generationId) ?? null;
  }
}
