import { randomUUID } from 'node:crypto';
import type {
  TranslationHistoryItemDto,
  TranslationVocabularyItemDto
} from '../types/translation.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface TranslationStore {
  listHistory(userId: string): Promise<TranslationHistoryItemDto[]>;
  saveHistory(item: Omit<TranslationHistoryItemDto, 'id' | 'createdAt' | 'updatedAt'>): Promise<TranslationHistoryItemDto>;
  toggleFavoriteHistory(userId: string, id: string): Promise<TranslationHistoryItemDto>;
  deleteHistory(userId: string, id: string): Promise<void>;
  clearHistory(userId: string): Promise<number>;

  listVocabulary(userId: string): Promise<TranslationVocabularyItemDto[]>;
  saveVocabulary(item: Omit<TranslationVocabularyItemDto, 'id' | 'createdAt'>): Promise<TranslationVocabularyItemDto>;
  deleteVocabulary(userId: string, id: string): Promise<void>;
}

export class InMemoryTranslationStore implements TranslationStore {
  private readonly historyById = new Map<string, TranslationHistoryItemDto>();
  private readonly vocabById = new Map<string, TranslationVocabularyItemDto>();

  async listHistory(userId: string): Promise<TranslationHistoryItemDto[]> {
    return [...this.historyById.values()]
      .filter((item) => item.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async saveHistory(
    item: Omit<TranslationHistoryItemDto, 'id' | 'createdAt' | 'updatedAt'>
  ): Promise<TranslationHistoryItemDto> {
    const now = new Date().toISOString();
    const record: TranslationHistoryItemDto = {
      ...item,
      id: `tr_${randomUUID().slice(0, 12)}`,
      createdAt: now,
      updatedAt: now
    };
    this.historyById.set(record.id, record);
    return record;
  }

  async toggleFavoriteHistory(userId: string, id: string): Promise<TranslationHistoryItemDto> {
    const existing = this.historyById.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'TRANSLATION_NOT_FOUND', 'Translation record not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this record.');
    }
    const updated: TranslationHistoryItemDto = {
      ...existing,
      isFavorite: !existing.isFavorite,
      updatedAt: new Date().toISOString()
    };
    this.historyById.set(id, updated);
    return updated;
  }

  async deleteHistory(userId: string, id: string): Promise<void> {
    const existing = this.historyById.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'TRANSLATION_NOT_FOUND', 'Translation record not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this record.');
    }
    this.historyById.delete(id);
  }

  async clearHistory(userId: string): Promise<number> {
    let deleted = 0;
    for (const [id, item] of this.historyById.entries()) {
      if (item.userId === userId) {
        this.historyById.delete(id);
        deleted++;
      }
    }
    return deleted;
  }

  async listVocabulary(userId: string): Promise<TranslationVocabularyItemDto[]> {
    return [...this.vocabById.values()]
      .filter((item) => item.userId === userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  async saveVocabulary(
    item: Omit<TranslationVocabularyItemDto, 'id' | 'createdAt'>
  ): Promise<TranslationVocabularyItemDto> {
    const record: TranslationVocabularyItemDto = {
      ...item,
      id: `voc_${randomUUID().slice(0, 12)}`,
      createdAt: new Date().toISOString()
    };
    this.vocabById.set(record.id, record);
    return record;
  }

  async deleteVocabulary(userId: string, id: string): Promise<void> {
    const existing = this.vocabById.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'VOCAB_NOT_FOUND', 'Vocabulary entry not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this entry.');
    }
    this.vocabById.delete(id);
  }
}
