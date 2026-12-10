import express, { Router, type RequestHandler } from 'express';
import type { VideosController } from '../controllers/videos.controller.ts';

export function createVideoRoutes(
  controller: VideosController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler,
  maxImageUploadBytes: number
): Router {
  const router = Router();
  // Storyboard may carry multiple reference frames; bound cleanly per upload limit
  const singleUploadJsonParser = express.json({
    limit: Math.ceil(maxImageUploadBytes * 1.45) + 65_536
  });
  const storyboardUploadJsonParser = express.json({
    limit: Math.ceil(maxImageUploadBytes * 1.45) * 4 + 262_144
  });

  router.get(
    '/api/v1/videos/capabilities',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCapabilities
  );

  router.post(
    '/api/v1/videos/generate',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGenerate
  );

  router.post(
    '/api/v1/videos/image-to-video',
    authMiddleware,
    rateLimitMiddleware,
    singleUploadJsonParser,
    controller.handleImageToVideo
  );

  router.post(
    '/api/v1/videos/storyboard',
    authMiddleware,
    rateLimitMiddleware,
    storyboardUploadJsonParser,
    controller.handleStoryboard
  );

  router.get(
    '/api/v1/videos/jobs/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handlePollJob
  );

  router.post(
    '/api/v1/videos/jobs/:jobId/cancel',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCancelJob
  );

  router.get(
    '/api/v1/videos/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListHistory
  );

  router.delete(
    '/api/v1/videos/history/:generationId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteHistory
  );

  router.post(
    '/api/v1/videos/prompt-enhance',
    authMiddleware,
    rateLimitMiddleware,
    controller.handlePromptEnhance
  );

  router.get(
    '/api/v1/videos/assets/:generationId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetAsset
  );

  return router;
}
