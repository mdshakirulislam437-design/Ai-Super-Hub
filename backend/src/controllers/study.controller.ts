import type { NextFunction, Request, Response } from 'express';
import { StudyService } from '../services/study.service.ts';
import type { StudyMaterialType, StudySubjectId } from '../types/study.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  validatePracticeCheckRequest,
  validateSaveFlashcardDeckRequest,
  validateSaveMaterialRequest,
  validateSavePlanRequest,
  validateSaveQuizAttemptRequest,
  validateStudyAssistantRequest,
  validateStudyExplainRequest,
  validateStudyFlashcardsRequest,
  validateStudyLanguageRequest,
  validateStudyNotesRequest,
  validateStudyPracticeRequest,
  validateStudyQuizRequest,
  validateUpdateFlashcardDeckRequest,
  validateUpdateMaterialRequest,
  validateUpdatePlanRequest
} from '../utils/studyValidation.ts';

function requireAuthUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required for AI Study & Learning Studio.');
  }
  return req.authUser;
}

export class StudyController {
  private readonly service: StudyService;

  constructor(service: StudyService) {
    this.service = service;
  }

  capabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.service.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  assistant = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyAssistantRequest(req.body);
      res.status(200).json(await this.service.askAssistant(input, user));
    } catch (err) {
      next(err);
    }
  };

  explain = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyExplainRequest(req.body);
      res.status(200).json(await this.service.explainTopic(input, user));
    } catch (err) {
      next(err);
    }
  };

  notes = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyNotesRequest(req.body);
      res.status(200).json(await this.service.generateNotes(input, user));
    } catch (err) {
      next(err);
    }
  };

  quiz = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyQuizRequest(req.body);
      res.status(200).json(await this.service.generateQuiz(input, user));
    } catch (err) {
      next(err);
    }
  };

  flashcards = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyFlashcardsRequest(req.body);
      res.status(200).json(await this.service.generateFlashcards(input, user));
    } catch (err) {
      next(err);
    }
  };

  practice = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyPracticeRequest(req.body);
      res.status(200).json(await this.service.generatePracticeQuestions(input, user));
    } catch (err) {
      next(err);
    }
  };

  practiceCheck = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validatePracticeCheckRequest(req.body);
      res.status(200).json(await this.service.checkPracticeAnswer(input, user));
    } catch (err) {
      next(err);
    }
  };

  language = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateStudyLanguageRequest(req.body);
      res.status(200).json(await this.service.runLanguageLearning(input, user));
    } catch (err) {
      next(err);
    }
  };

  listMaterials = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const q = typeof req.query.q === 'string' ? req.query.q : undefined;
      const materialType =
        typeof req.query.materialType === 'string' ? (req.query.materialType as StudyMaterialType) : undefined;
      const subject = typeof req.query.subject === 'string' ? (req.query.subject as StudySubjectId) : undefined;
      const bookmarkedOnly = req.query.bookmarkedOnly === 'true';
      const limit = Number(req.query.limit ?? 80) || 80;
      const materials = await this.service.listMaterials(user, {
        q,
        materialType,
        subject,
        bookmarkedOnly,
        limit
      });
      res.status(200).json({ success: true, materials });
    } catch (err) {
      next(err);
    }
  };

  saveMaterial = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveMaterialRequest(req.body);
      const material = await this.service.saveMaterial(input, user);
      res.status(201).json({ success: true, material });
    } catch (err) {
      next(err);
    }
  };

  updateMaterial = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const patch = validateUpdateMaterialRequest(req.body);
      const material = await this.service.updateMaterial(id, user, patch);
      res.status(200).json({ success: true, material });
    } catch (err) {
      next(err);
    }
  };

  deleteMaterial = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const deleted = await this.service.deleteMaterial(id, user);
      res.status(200).json({ success: true, deletedId: id, deleted });
    } catch (err) {
      next(err);
    }
  };

  listDecks = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const decks = await this.service.listDecks(user);
      res.status(200).json({ success: true, decks });
    } catch (err) {
      next(err);
    }
  };

  saveDeck = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveFlashcardDeckRequest(req.body);
      const deck = await this.service.saveDeck(input, user);
      res.status(201).json({ success: true, deck });
    } catch (err) {
      next(err);
    }
  };

  updateDeck = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const patch = validateUpdateFlashcardDeckRequest(req.body);
      const deck = await this.service.updateDeck(id, user, patch);
      res.status(200).json({ success: true, deck });
    } catch (err) {
      next(err);
    }
  };

  deleteDeck = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const deleted = await this.service.deleteDeck(id, user);
      res.status(200).json({ success: true, deletedId: id, deleted });
    } catch (err) {
      next(err);
    }
  };

  listQuizAttempts = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const attempts = await this.service.listQuizAttempts(user);
      res.status(200).json({ success: true, attempts });
    } catch (err) {
      next(err);
    }
  };

  saveQuizAttempt = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveQuizAttemptRequest(req.body);
      const attempt = await this.service.saveQuizAttempt(input, user);
      res.status(201).json({ success: true, attempt });
    } catch (err) {
      next(err);
    }
  };

  deleteQuizAttempt = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const deleted = await this.service.deleteQuizAttempt(id, user);
      res.status(200).json({ success: true, deletedId: id, deleted });
    } catch (err) {
      next(err);
    }
  };

  listPlans = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const plans = await this.service.listPlans(user);
      res.status(200).json({ success: true, plans });
    } catch (err) {
      next(err);
    }
  };

  savePlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSavePlanRequest(req.body);
      const plan = await this.service.savePlan(input, user);
      res.status(201).json({ success: true, plan });
    } catch (err) {
      next(err);
    }
  };

  updatePlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const patch = validateUpdatePlanRequest(req.body);
      const plan = await this.service.updatePlan(id, user, patch);
      res.status(200).json({ success: true, plan });
    } catch (err) {
      next(err);
    }
  };

  deletePlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const deleted = await this.service.deletePlan(id, user);
      res.status(200).json({ success: true, deletedId: id, deleted });
    } catch (err) {
      next(err);
    }
  };
}
