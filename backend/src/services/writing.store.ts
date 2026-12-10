import type { WritingDocumentDto, WritingToolType } from '../types/writing.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { countWordsAndChars } from '../utils/writingValidation.ts';

export interface ListWritingDocumentsOptions {
  q?: string;
  draftsOnly?: boolean;
  favoritesOnly?: boolean;
  toolType?: WritingToolType;
  limit?: number;
}

export interface WritingDocumentPatch {
  title?: string;
  content?: string;
  language?: string;
  tone?: string;
  isDraft?: boolean;
  isFavorite?: boolean;
}

export interface WritingDocumentStore {
  saveDocument(doc: WritingDocumentDto): Promise<WritingDocumentDto>;
  listDocuments(userId: string, options?: ListWritingDocumentsOptions): Promise<WritingDocumentDto[]>;
  getDocument(id: string, userId: string): Promise<WritingDocumentDto | null>;
  updateDocument(id: string, userId: string, patch: WritingDocumentPatch): Promise<WritingDocumentDto>;
  deleteDocument(id: string, userId: string): Promise<boolean>;
}

export class InMemoryWritingDocumentStore implements WritingDocumentStore {
  private readonly items = new Map<string, WritingDocumentDto>();

  async saveDocument(doc: WritingDocumentDto): Promise<WritingDocumentDto> {
    const counts = countWordsAndChars(doc.content);
    const saved: WritingDocumentDto = {
      ...doc,
      wordCount: counts.wordCount,
      charCount: counts.charCount
    };
    this.items.set(saved.id, saved);
    return saved;
  }

  async listDocuments(
    userId: string,
    options: ListWritingDocumentsOptions = {}
  ): Promise<WritingDocumentDto[]> {
    const q = (options.q ?? '').trim().toLowerCase();
    const limit = Math.max(1, Math.min(options.limit ?? 50, 100));

    return [...this.items.values()]
      .filter((item) => item.userId === userId)
      .filter((item) => (options.draftsOnly ? item.isDraft : true))
      .filter((item) => (options.favoritesOnly ? item.isFavorite : true))
      .filter((item) => (options.toolType ? item.toolType === options.toolType : true))
      .filter((item) =>
        q.length === 0
          ? true
          : item.title.toLowerCase().includes(q) || item.content.toLowerCase().includes(q)
      )
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .slice(0, limit);
  }

  async getDocument(id: string, userId: string): Promise<WritingDocumentDto | null> {
    const existing = this.items.get(id);
    if (!existing) return null;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to access this writing document.');
    }
    return existing;
  }

  async updateDocument(
    id: string,
    userId: string,
    patch: WritingDocumentPatch
  ): Promise<WritingDocumentDto> {
    const existing = this.items.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'WRITING_DOCUMENT_NOT_FOUND', 'Writing document was not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this writing document.');
    }
    const nextContent = patch.content !== undefined ? patch.content : existing.content;
    const counts = countWordsAndChars(nextContent);
    const updated: WritingDocumentDto = {
      ...existing,
      title: patch.title !== undefined ? patch.title : existing.title,
      content: nextContent,
      language: patch.language !== undefined ? patch.language : existing.language,
      tone: patch.tone !== undefined ? patch.tone : existing.tone,
      isDraft: patch.isDraft !== undefined ? patch.isDraft : existing.isDraft,
      isFavorite: patch.isFavorite !== undefined ? patch.isFavorite : existing.isFavorite,
      wordCount: counts.wordCount,
      charCount: counts.charCount,
      updatedAt: new Date().toISOString()
    };
    this.items.set(id, updated);
    return updated;
  }

  async deleteDocument(id: string, userId: string): Promise<boolean> {
    const existing = this.items.get(id);
    if (!existing) return false;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this writing document.');
    }
    return this.items.delete(id);
  }
}
