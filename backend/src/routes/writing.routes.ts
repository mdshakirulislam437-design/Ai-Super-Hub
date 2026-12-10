import express, { type RequestHandler, type Router } from 'express';
import { WritingController } from '../controllers/writing.controller.ts';

export function createWritingRoutes(
  controller: WritingController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const writingJsonParser = express.json({ limit: '512kb' });

  router.get('/api/v1/writing/capabilities', authMiddleware, rateLimitMiddleware, controller.capabilities);
  router.post('/api/v1/writing/article', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.article);
  router.post('/api/v1/writing/blog', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.blog);
  router.post('/api/v1/writing/email', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.email);
  router.post('/api/v1/writing/social', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.social);
  router.post('/api/v1/writing/story', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.story);
  router.post('/api/v1/writing/cv', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.cv);
  router.post('/api/v1/writing/document', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.document);
  router.post('/api/v1/writing/rewrite', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.rewrite);

  router.get('/api/v1/writing/documents', authMiddleware, rateLimitMiddleware, controller.listDocuments);
  router.post('/api/v1/writing/documents', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.saveDocument);
  router.patch('/api/v1/writing/documents/:id', authMiddleware, rateLimitMiddleware, writingJsonParser, controller.updateDocument);
  router.delete('/api/v1/writing/documents/:id', authMiddleware, rateLimitMiddleware, controller.deleteDocument);

  return router;
}
