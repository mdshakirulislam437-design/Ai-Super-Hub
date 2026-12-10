import { randomUUID } from 'node:crypto';
import type { ImageHistoryItemDto } from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface StoredImageAsset {
  buffer: Buffer;
  mimeType: string;
}

export interface ImageHistoryStore {
  saveEntry(entry: Omit<ImageHistoryItemDto, 'id' | 'createdAt'>, asset?: StoredImageAsset): Promise<ImageHistoryItemDto>;
  listEntries(userId: string, options: { limit: number; favoritesOnly?: boolean }): Promise<ImageHistoryItemDto[]>;
  getEntry(userId: string, imageId: string): Promise<ImageHistoryItemDto>;
  toggleFavorite(userId: string, imageId: string, isFavorite: boolean): Promise<ImageHistoryItemDto>;
  deleteEntry(userId: string, imageId: string): Promise<void>;
  deleteAllForUser?(userId: string): Promise<number>;
  getAsset(userId: string, imageId: string): Promise<StoredImageAsset | null>;
}

/**
 * In-memory user-isolated metadata + bounded binary asset store.
 * Keeps large binary data out of Firestore/NoSQL documents while supporting
 * authenticated asset retrieval and history management.
 */
export class InMemoryImageHistoryStore implements ImageHistoryStore {
  private readonly entriesByUser = new Map<string, Map<string, ImageHistoryItemDto>>();
  private readonly assetsByUser = new Map<string, Map<string, StoredImageAsset>>();
  private readonly maxAssetsPerUser: number;

  constructor(maxAssetsPerUser = 40) {
    this.maxAssetsPerUser = maxAssetsPerUser;
  }

  async saveEntry(
    entry: Omit<ImageHistoryItemDto, 'id' | 'createdAt'>,
    asset?: StoredImageAsset
  ): Promise<ImageHistoryItemDto> {
    const id = `img_${randomUUID()}`;
    const createdAt = new Date().toISOString();
    const record: ImageHistoryItemDto = {
      ...entry,
      id,
      createdAt,
      storageRef: entry.storageRef || `/api/v1/images/assets/${id}`
    };

    const userMap = this.entriesByUser.get(entry.userId) ?? new Map<string, ImageHistoryItemDto>();
    userMap.set(id, record);
    this.entriesByUser.set(entry.userId, userMap);

    if (asset) {
      const assetMap = this.assetsByUser.get(entry.userId) ?? new Map<string, StoredImageAsset>();
      assetMap.set(id, asset);
      while (assetMap.size > this.maxAssetsPerUser) {
        const oldestKey = assetMap.keys().next().value;
        if (!oldestKey) break;
        assetMap.delete(oldestKey);
      }
      this.assetsByUser.set(entry.userId, assetMap);
    }

    return record;
  }

  async listEntries(
    userId: string,
    options: { limit: number; favoritesOnly?: boolean }
  ): Promise<ImageHistoryItemDto[]> {
    const userMap = this.entriesByUser.get(userId);
    if (!userMap) return [];
    let items = Array.from(userMap.values()).sort((a, b) =>
      b.createdAt.localeCompare(a.createdAt)
    );
    if (options.favoritesOnly) {
      items = items.filter((item) => item.isFavorite);
    }
    return items.slice(0, options.limit);
  }

  async getEntry(userId: string, imageId: string): Promise<ImageHistoryItemDto> {
    const entry = this.entriesByUser.get(userId)?.get(imageId);
    if (!entry) {
      throw new AppHttpError(404, 'IMAGE_NOT_FOUND', 'Image history record not found.');
    }
    return entry;
  }

  async toggleFavorite(
    userId: string,
    imageId: string,
    isFavorite: boolean
  ): Promise<ImageHistoryItemDto> {
    const userMap = this.entriesByUser.get(userId);
    const existing = userMap?.get(imageId);
    if (!userMap || !existing) {
      throw new AppHttpError(404, 'IMAGE_NOT_FOUND', 'Image history record not found.');
    }
    const updated: ImageHistoryItemDto = {
      ...existing,
      isFavorite
    };
    userMap.set(imageId, updated);
    return updated;
  }

  async deleteEntry(userId: string, imageId: string): Promise<void> {
    const userMap = this.entriesByUser.get(userId);
    if (!userMap || !userMap.has(imageId)) {
      throw new AppHttpError(404, 'IMAGE_NOT_FOUND', 'Image history record not found.');
    }
    userMap.delete(imageId);
    this.assetsByUser.get(userId)?.delete(imageId);
  }

  async getAsset(userId: string, imageId: string): Promise<StoredImageAsset | null> {
    return this.assetsByUser.get(userId)?.get(imageId) ?? null;
  }

  async deleteAllForUser(userId: string): Promise<number> {
    const count = this.entriesByUser.get(userId)?.size ?? 0;
    this.entriesByUser.delete(userId);
    this.assetsByUser.delete(userId);
    return count;
  }
}
