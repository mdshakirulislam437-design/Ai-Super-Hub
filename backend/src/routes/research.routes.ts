import express, { Router, type RequestHandler } from 'express';
import type { ResearchController } from '../controllers/research.controller.ts';

export function createResearchRoutes(
  controller: ResearchController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();
  const researchJsonParser = express.json({ limit: '1mb' });

  router.get('/api/v1/research/capabilities', authMiddleware, rateLimitMiddleware, controller.handleCapabilities);
  router.post('/api/v1/research/quick', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleQuick);
  router.post('/api/v1/research/deep', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleDeep);
  router.post('/api/v1/research/plan', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handlePlan);
  router.post('/api/v1/research/search', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleSearch);
  router.post('/api/v1/research/analyze', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleAnalyze);
  router.post('/api/v1/research/compare', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleCompare);
  router.post('/api/v1/research/report', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleReport);
  router.post('/api/v1/research/chat', authMiddleware, rateLimitMiddleware, researchJsonParser, controller.handleChat);
  router.get('/api/v1/research/jobs/:jobId', authMiddleware, rateLimitMiddleware, controller.handleGetJob);
  router.post('/api/v1/research/jobs/:jobId/cancel', authMiddleware, rateLimitMiddleware, controller.handleCancelJob);
  router.post('/api/v1/research/jobs/:jobId/pause', authMiddleware, rateLimitMiddleware, controller.handlePauseJob);
  router.get('/api/v1/research/history', authMiddleware, rateLimitMiddleware, controller.handleListHistory);
  router.delete('/api/v1/research/history/:id', authMiddleware, rateLimitMiddleware, controller.handleDeleteHistory);

  return router;
}
