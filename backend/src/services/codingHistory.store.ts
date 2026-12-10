import type { CodingHistoryItemDto } from '../types/coding.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface CodingHistoryStore {
  saveItem(item: CodingHistoryItemDto): Promise<void>;
  listItems(userId: string, limit: number): Promise<CodingHistoryItemDto[]>;
  getItem(id: string): Promise<CodingHistoryItemDto | null>;
  updateItem(id: string, userId: string, patch: { title?: string; isFavorite?: boolean }): Promise<CodingHistoryItemDto>;
  deleteItem(id: string, userId: string): Promise<boolean>;
}

export class InMemoryCodingHistoryStore implements CodingHistoryStore {
  private readonly items = new Map<string, CodingHistoryItemDto>();

  async saveItem(item: CodingHistoryItemDto): Promise<void> {
    this.items.set(item.id, item);
  }

  async listItems(userId: string, limit: number): Promise<CodingHistoryItemDto[]> {
    return [...this.items.values()]
      .filter((item) => item.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .slice(0, Math.max(1, Math.min(limit, 100)));
  }

  async getItem(id: string): Promise<CodingHistoryItemDto | null> {
    return this.items.get(id) ?? null;
  }

  async updateItem(
    id: string,
    userId: string,
    patch: { title?: string; isFavorite?: boolean }
  ): Promise<CodingHistoryItemDto> {
    const existing = this.items.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'CODING_HISTORY_NOT_FOUND', 'Coding history item was not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this coding history item.');
    }
    const updated: CodingHistoryItemDto = {
      ...existing,
      title: patch.title !== undefined ? patch.title.trim().slice(0, 120) || existing.title : existing.title,
      isFavorite: patch.isFavorite !== undefined ? patch.isFavorite : existing.isFavorite,
      updatedAt: new Date().toISOString()
    };
    this.items.set(id, updated);
    return updated;
  }

  async deleteItem(id: string, userId: string): Promise<boolean> {
    const existing = this.items.get(id);
    if (!existing) return false;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this coding history item.');
    }
    return this.items.delete(id);
  }
}
