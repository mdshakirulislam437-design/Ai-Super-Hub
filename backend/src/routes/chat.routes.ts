import { Router, type RequestHandler } from 'express';
import type { ChatController } from '../controllers/chat.controller.ts';

export function createChatRoutes(
  controller: ChatController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();

  router.post(
    '/api/v1/chat',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleChat
  );

  router.post(
    '/api/v1/chat/stream',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleChatStream
  );

  return router;
}
