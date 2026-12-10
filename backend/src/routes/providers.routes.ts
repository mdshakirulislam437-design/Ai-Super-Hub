import { Router, type RequestHandler } from 'express';
import type { ChatController } from '../controllers/chat.controller.ts';

export function createProvidersRoutes(
  controller: ChatController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();

  router.get('/api/v1/providers', rateLimitMiddleware, controller.handleGetProviders);
  router.post(
    '/api/v1/providers/health',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleProbeProviders
  );

  return router;
}
