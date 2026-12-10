import type {
  StudyFlashcardDeckDto,
  StudyMaterialDto,
  StudyMaterialType,
  StudyPlanDto,
  StudyQuizAttemptDto,
  StudySubjectId
} from '../types/study.types.ts';
import type {
  ValidatedUpdateFlashcardDeckInput,
  ValidatedUpdateMaterialInput,
  ValidatedUpdatePlanInput
} from '../utils/studyValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface ListStudyMaterialsOptions {
  q?: string;
  materialType?: StudyMaterialType;
  subject?: StudySubjectId;
  bookmarkedOnly?: boolean;
  limit?: number;
}

export interface StudyStore {
  saveMaterial(item: StudyMaterialDto): Promise<StudyMaterialDto>;
  listMaterials(userId: string, options?: ListStudyMaterialsOptions): Promise<StudyMaterialDto[]>;
  updateMaterial(id: string, userId: string, patch: ValidatedUpdateMaterialInput): Promise<StudyMaterialDto>;
  deleteMaterial(id: string, userId: string): Promise<boolean>;

  saveDeck(deck: StudyFlashcardDeckDto): Promise<StudyFlashcardDeckDto>;
  listDecks(userId: string): Promise<StudyFlashcardDeckDto[]>;
  updateDeck(id: string, userId: string, patch: ValidatedUpdateFlashcardDeckInput): Promise<StudyFlashcardDeckDto>;
  deleteDeck(id: string, userId: string): Promise<boolean>;

  saveQuizAttempt(attempt: StudyQuizAttemptDto): Promise<StudyQuizAttemptDto>;
  listQuizAttempts(userId: string): Promise<StudyQuizAttemptDto[]>;
  deleteQuizAttempt(id: string, userId: string): Promise<boolean>;

  savePlan(plan: StudyPlanDto): Promise<StudyPlanDto>;
  listPlans(userId: string): Promise<StudyPlanDto[]>;
  updatePlan(id: string, userId: string, patch: ValidatedUpdatePlanInput): Promise<StudyPlanDto>;
  deletePlan(id: string, userId: string): Promise<boolean>;
}

export class InMemoryStudyStore implements StudyStore {
  private readonly materials = new Map<string, StudyMaterialDto>();
  private readonly decks = new Map<string, StudyFlashcardDeckDto>();
  private readonly quizAttempts = new Map<string, StudyQuizAttemptDto>();
  private readonly plans = new Map<string, StudyPlanDto>();

  async saveMaterial(item: StudyMaterialDto): Promise<StudyMaterialDto> {
    this.materials.set(item.id, item);
    return item;
  }

  async listMaterials(
    userId: string,
    options: ListStudyMaterialsOptions = {}
  ): Promise<StudyMaterialDto[]> {
    const q = (options.q ?? '').trim().toLowerCase();
    const limit = Math.max(1, Math.min(options.limit ?? 80, 200));
    return [...this.materials.values()]
      .filter((m) => m.userId === userId)
      .filter((m) => (options.materialType ? m.materialType === options.materialType : true))
      .filter((m) => (options.subject ? m.subject === options.subject : true))
      .filter((m) => (options.bookmarkedOnly ? m.isBookmarked : true))
      .filter((m) =>
        q.length === 0
          ? true
          : m.title.toLowerCase().includes(q) ||
            m.content.toLowerCase().includes(q) ||
            m.subject.toLowerCase().includes(q)
      )
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .slice(0, limit);
  }

  async updateMaterial(
    id: string,
    userId: string,
    patch: ValidatedUpdateMaterialInput
  ): Promise<StudyMaterialDto> {
    const existing = this.materials.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'STUDY_MATERIAL_NOT_FOUND', 'Study material was not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this study material.');
    }
    const updated: StudyMaterialDto = {
      ...existing,
      title: patch.title ?? existing.title,
      content: patch.content ?? existing.content,
      subject: patch.subject ?? existing.subject,
      isBookmarked: patch.isBookmarked ?? existing.isBookmarked,
      updatedAt: new Date().toISOString()
    };
    this.materials.set(id, updated);
    return updated;
  }

  async deleteMaterial(id: string, userId: string): Promise<boolean> {
    const existing = this.materials.get(id);
    if (!existing) return false;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this study material.');
    }
    return this.materials.delete(id);
  }

  async saveDeck(deck: StudyFlashcardDeckDto): Promise<StudyFlashcardDeckDto> {
    this.decks.set(deck.id, deck);
    return deck;
  }

  async listDecks(userId: string): Promise<StudyFlashcardDeckDto[]> {
    return [...this.decks.values()]
      .filter((d) => d.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async updateDeck(
    id: string,
    userId: string,
    patch: ValidatedUpdateFlashcardDeckInput
  ): Promise<StudyFlashcardDeckDto> {
    const existing = this.decks.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'FLASHCARD_DECK_NOT_FOUND', 'Flashcard deck was not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this flashcard deck.');
    }
    const updated: StudyFlashcardDeckDto = {
      ...existing,
      title: patch.title ?? existing.title,
      cards: patch.cards ?? existing.cards,
      updatedAt: new Date().toISOString()
    };
    this.decks.set(id, updated);
    return updated;
  }

  async deleteDeck(id: string, userId: string): Promise<boolean> {
    const existing = this.decks.get(id);
    if (!existing) return false;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this flashcard deck.');
    }
    return this.decks.delete(id);
  }

  async saveQuizAttempt(attempt: StudyQuizAttemptDto): Promise<StudyQuizAttemptDto> {
    this.quizAttempts.set(attempt.id, attempt);
    return attempt;
  }

  async listQuizAttempts(userId: string): Promise<StudyQuizAttemptDto[]> {
    return [...this.quizAttempts.values()]
      .filter((a) => a.userId === userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  async deleteQuizAttempt(id: string, userId: string): Promise<boolean> {
    const existing = this.quizAttempts.get(id);
    if (!existing) return false;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this quiz attempt.');
    }
    return this.quizAttempts.delete(id);
  }

  async savePlan(plan: StudyPlanDto): Promise<StudyPlanDto> {
    this.plans.set(plan.id, plan);
    return plan;
  }

  async listPlans(userId: string): Promise<StudyPlanDto[]> {
    return [...this.plans.values()]
      .filter((p) => p.userId === userId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  async updatePlan(id: string, userId: string, patch: ValidatedUpdatePlanInput): Promise<StudyPlanDto> {
    const existing = this.plans.get(id);
    if (!existing) {
      throw new AppHttpError(404, 'STUDY_PLAN_NOT_FOUND', 'Study plan was not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to modify this study plan.');
    }
    const updated: StudyPlanDto = {
      ...existing,
      goalTitle: patch.goalTitle ?? existing.goalTitle,
      subject: patch.subject ?? existing.subject,
      timeframe: patch.timeframe ?? existing.timeframe,
      targetDate: patch.targetDate ?? existing.targetDate,
      notes: patch.notes ?? existing.notes,
      tasks: patch.tasks ?? existing.tasks,
      updatedAt: new Date().toISOString()
    };
    this.plans.set(id, updated);
    return updated;
  }

  async deletePlan(id: string, userId: string): Promise<boolean> {
    const existing = this.plans.get(id);
    if (!existing) return false;
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to delete this study plan.');
    }
    return this.plans.delete(id);
  }
}
