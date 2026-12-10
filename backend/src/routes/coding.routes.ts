import express, { type RequestHandler, type Router } from 'express';
import { CodingController } from '../controllers/coding.controller.ts';

export function createCodingRoutes(
  controller: CodingController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const codingJsonParser = express.json({ limit: '512kb' });

  router.get('/api/v1/coding/capabilities', authMiddleware, rateLimitMiddleware, controller.capabilities);
  router.post('/api/v1/coding/generate', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.generate);
  router.post('/api/v1/coding/explain', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.explain);
  router.post('/api/v1/coding/debug', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.debug);
  router.post('/api/v1/coding/review', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.review);
  router.post('/api/v1/coding/refactor', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.refactor);
  router.post('/api/v1/coding/convert', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.convert);
  router.post('/api/v1/coding/sql', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.sql);
  router.post('/api/v1/coding/regex', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.regex);
  router.post('/api/v1/coding/api', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.apiAssistant);
  router.post('/api/v1/coding/project-plan', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.projectPlan);
  router.get('/api/v1/coding/history', authMiddleware, rateLimitMiddleware, controller.history);
  router.patch('/api/v1/coding/history/:id', authMiddleware, rateLimitMiddleware, codingJsonParser, controller.updateHistory);
  router.delete('/api/v1/coding/history/:id', authMiddleware, rateLimitMiddleware, controller.deleteHistory);

  return router;
}
