import { Router, type RequestHandler } from 'express';
import type { ConversationsController } from '../controllers/conversations.controller.ts';

export function createConversationsRoutes(
  controller: ConversationsController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();

  router.post(
    '/api/v1/conversations',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCreateConversation
  );

  router.get(
    '/api/v1/conversations',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListConversations
  );

  // IMPORTANT: /search must be registered before /:conversationId
  router.get(
    '/api/v1/conversations/search',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleSearchConversations
  );

  router.get(
    '/api/v1/conversations/:conversationId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetConversation
  );

  router.patch(
    '/api/v1/conversations/:conversationId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleUpdateConversation
  );

  router.delete(
    '/api/v1/conversations/:conversationId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteConversation
  );

  router.post(
    '/api/v1/conversations/:conversationId/messages',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleAddMessage
  );

  router.get(
    '/api/v1/conversations/:conversationId/messages',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListMessages
  );

  return router;
}
