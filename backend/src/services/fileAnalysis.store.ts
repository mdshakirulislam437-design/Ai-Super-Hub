import { randomUUID } from 'node:crypto';
import type {
  FileAnalysisHistoryItemDto,
  StoredUploadedFileDto
} from '../types/fileAnalysis.types.ts';
import {
  FILE_ANALYSIS_RETENTION_DAYS,
  FILE_ANALYSIS_STORAGE_QUOTA_BYTES
} from '../utils/fileAnalysisValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface FileAnalysisStore {
  listFiles(userId: string): Promise<StoredUploadedFileDto[]>;
  getFile(userId: string, fileId: string): Promise<StoredUploadedFileDto>;
  saveFile(
    input: Omit<
      StoredUploadedFileDto,
      'id' | 'downloadPath' | 'scanStatus' | 'retentionDays' | 'createdAt' | 'expiresAt'
    >
  ): Promise<StoredUploadedFileDto>;
  renameFile(userId: string, fileId: string, displayLabel: string): Promise<StoredUploadedFileDto>;
  deleteFile(userId: string, fileId: string): Promise<void>;
  deleteAllFilesForUser?(userId: string): Promise<number>;
  getStorageUsage(userId: string): Promise<{ usedBytes: number; quotaBytes: number; fileCount: number }>;
  listHistory(userId: string): Promise<FileAnalysisHistoryItemDto[]>;
  saveHistory(input: Omit<FileAnalysisHistoryItemDto, 'id' | 'createdAt'>): Promise<FileAnalysisHistoryItemDto>;
  toggleSavedHistory(userId: string, historyId: string): Promise<FileAnalysisHistoryItemDto>;
  deleteHistory(userId: string, historyId: string): Promise<void>;
  deleteAllHistoryForUser?(userId: string): Promise<number>;
  pruneExpired(nowMs?: number): Promise<number>;
}

export class InMemoryFileAnalysisStore implements FileAnalysisStore {
  private readonly files = new Map<string, StoredUploadedFileDto>();
  private readonly history = new Map<string, FileAnalysisHistoryItemDto>();

  async pruneExpired(nowMs = Date.now()): Promise<number> {
    let removed = 0;
    for (const [id, file] of this.files.entries()) {
      const exp = Date.parse(file.expiresAt);
      if (Number.isFinite(exp) && exp <= nowMs) {
        this.files.delete(id);
        removed++;
      }
    }
    return removed;
  }

  async getStorageUsage(userId: string): Promise<{ usedBytes: number; quotaBytes: number; fileCount: number }> {
    await this.pruneExpired();
    let usedBytes = 0;
    let fileCount = 0;
    for (const file of this.files.values()) {
      if (file.userId === userId) {
        usedBytes += file.sizeBytes;
        fileCount++;
      }
    }
    return { usedBytes, quotaBytes: FILE_ANALYSIS_STORAGE_QUOTA_BYTES, fileCount };
  }

  async listFiles(userId: string): Promise<StoredUploadedFileDto[]> {
    await this.pruneExpired();
    return Array.from(this.files.values())
      .filter((f) => f.userId === userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  async getFile(userId: string, fileId: string): Promise<StoredUploadedFileDto> {
    await this.pruneExpired();
    const item = this.files.get(fileId);
    if (!item) {
      throw new AppHttpError(404, 'FILE_NOT_FOUND', 'Uploaded file was not found or has expired.');
    }
    if (item.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to access this file.');
    }
    return item;
  }

  async saveFile(
    input: Omit<
      StoredUploadedFileDto,
      'id' | 'downloadPath' | 'scanStatus' | 'retentionDays' | 'createdAt' | 'expiresAt'
    >
  ): Promise<StoredUploadedFileDto> {
    await this.pruneExpired();
    const usage = await this.getStorageUsage(input.userId);
    if (usage.usedBytes + input.sizeBytes > FILE_ANALYSIS_STORAGE_QUOTA_BYTES) {
      throw new AppHttpError(
        400,
        'STORAGE_QUOTA_EXCEEDED',
        'Per-user file storage quota (50 MB) exceeded. Delete older files before uploading more.'
      );
    }
    const now = Date.now();
    const id = `fa_file_${randomUUID()}`;
    const expiresAt = new Date(now + FILE_ANALYSIS_RETENTION_DAYS * 86_400_000).toISOString();
    const record: StoredUploadedFileDto = {
      ...input,
      id,
      scanStatus: 'validated_clean',
      retentionDays: FILE_ANALYSIS_RETENTION_DAYS,
      downloadPath: `/api/v1/files/${id}/download`,
      createdAt: new Date(now).toISOString(),
      expiresAt
    };
    this.files.set(record.id, record);
    return record;
  }

  async renameFile(userId: string, fileId: string, displayLabel: string): Promise<StoredUploadedFileDto> {
    const existing = await this.getFile(userId, fileId);
    const updated: StoredUploadedFileDto = {
      ...existing,
      displayLabel: displayLabel.trim().slice(0, 140) || existing.fileName
    };
    this.files.set(fileId, updated);
    return updated;
  }

  async deleteFile(userId: string, fileId: string): Promise<void> {
    await this.getFile(userId, fileId);
    this.files.delete(fileId);
  }

  async deleteAllFilesForUser(userId: string): Promise<number> {
    let count = 0;
    for (const [id, item] of this.files.entries()) {
      if (item.userId === userId) {
        this.files.delete(id);
        count++;
      }
    }
    return count;
  }

  async listHistory(userId: string): Promise<FileAnalysisHistoryItemDto[]> {
    return Array.from(this.history.values())
      .filter((h) => h.userId === userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  async saveHistory(
    input: Omit<FileAnalysisHistoryItemDto, 'id' | 'createdAt'>
  ): Promise<FileAnalysisHistoryItemDto> {
    const item: FileAnalysisHistoryItemDto = {
      ...input,
      id: `fa_hist_${randomUUID()}`,
      createdAt: new Date().toISOString()
    };
    this.history.set(item.id, item);
    return item;
  }

  async toggleSavedHistory(userId: string, historyId: string): Promise<FileAnalysisHistoryItemDto> {
    const item = this.history.get(historyId);
    if (!item) {
      throw new AppHttpError(404, 'HISTORY_NOT_FOUND', 'Analysis history entry was not found.');
    }
    if (item.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this analysis entry.');
    }
    const updated = { ...item, isSaved: !item.isSaved };
    this.history.set(historyId, updated);
    return updated;
  }

  async deleteHistory(userId: string, historyId: string): Promise<void> {
    const item = this.history.get(historyId);
    if (!item) {
      throw new AppHttpError(404, 'HISTORY_NOT_FOUND', 'Analysis history entry was not found.');
    }
    if (item.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this analysis entry.');
    }
    this.history.delete(historyId);
  }

  async deleteAllHistoryForUser(userId: string): Promise<number> {
    let count = 0;
    for (const [id, item] of this.history.entries()) {
      if (item.userId === userId) {
        this.history.delete(id);
        count++;
      }
    }
    return count;
  }
}
