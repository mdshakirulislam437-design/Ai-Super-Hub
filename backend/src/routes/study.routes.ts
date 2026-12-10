import express, { type RequestHandler, type Router } from 'express';
import { StudyController } from '../controllers/study.controller.ts';

export function createStudyRoutes(
  controller: StudyController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const studyJsonParser = express.json({ limit: '512kb' });

  router.get('/api/v1/study/capabilities', authMiddleware, rateLimitMiddleware, controller.capabilities);
  router.post('/api/v1/study/assistant', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.assistant);
  router.post('/api/v1/study/explain', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.explain);
  router.post('/api/v1/study/notes', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.notes);
  router.post('/api/v1/study/quiz', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.quiz);
  router.post('/api/v1/study/flashcards', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.flashcards);
  router.post('/api/v1/study/practice', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.practice);
  router.post('/api/v1/study/practice/check', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.practiceCheck);
  router.post('/api/v1/study/language', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.language);

  router.get('/api/v1/study/materials', authMiddleware, rateLimitMiddleware, controller.listMaterials);
  router.post('/api/v1/study/materials', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.saveMaterial);
  router.patch('/api/v1/study/materials/:id', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.updateMaterial);
  router.delete('/api/v1/study/materials/:id', authMiddleware, rateLimitMiddleware, controller.deleteMaterial);

  router.get('/api/v1/study/flashcard-decks', authMiddleware, rateLimitMiddleware, controller.listDecks);
  router.post('/api/v1/study/flashcard-decks', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.saveDeck);
  router.patch('/api/v1/study/flashcard-decks/:id', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.updateDeck);
  router.delete('/api/v1/study/flashcard-decks/:id', authMiddleware, rateLimitMiddleware, controller.deleteDeck);

  router.get('/api/v1/study/quiz-attempts', authMiddleware, rateLimitMiddleware, controller.listQuizAttempts);
  router.post('/api/v1/study/quiz-attempts', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.saveQuizAttempt);
  router.delete('/api/v1/study/quiz-attempts/:id', authMiddleware, rateLimitMiddleware, controller.deleteQuizAttempt);

  router.get('/api/v1/study/plans', authMiddleware, rateLimitMiddleware, controller.listPlans);
  router.post('/api/v1/study/plans', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.savePlan);
  router.patch('/api/v1/study/plans/:id', authMiddleware, rateLimitMiddleware, studyJsonParser, controller.updatePlan);
  router.delete('/api/v1/study/plans/:id', authMiddleware, rateLimitMiddleware, controller.deletePlan);

  return router;
}
