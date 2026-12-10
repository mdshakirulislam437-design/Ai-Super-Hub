import { Router, type RequestHandler } from 'express';
import type { VideoEditController } from '../controllers/videoEdit.controller.ts';

export function createVideoEditRoutes(
  controller: VideoEditController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();

  router.get(
    '/api/v1/video-edit/capabilities',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCapabilities
  );

  router.post(
    '/api/v1/video-edit/plan',
    authMiddleware,
    rateLimitMiddleware,
    controller.handlePlan
  );

  router.post(
    '/api/v1/video-edit/validate',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleValidate
  );

  router.post(
    '/api/v1/video-edit/apply',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleApply
  );

  router.get(
    '/api/v1/video-edit/jobs/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetJob
  );

  router.post(
    '/api/v1/video-edit/jobs/:jobId/cancel',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCancelJob
  );

  router.get(
    '/api/v1/video-edit/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListHistory
  );

  router.delete(
    '/api/v1/video-edit/history/:historyId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteHistory
  );

  return router;
}
