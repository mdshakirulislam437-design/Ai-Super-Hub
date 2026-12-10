import express, { Router, type RequestHandler } from 'express';
import type { ImagesController } from '../controllers/images.controller.ts';

export function createImageRoutes(
  controller: ImagesController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler,
  maxImageUploadBytes: number
): Router {
  const router = Router();
  // Base64 overhead (~1.37x) + JSON metadata wrapper bounded cleanly
  const uploadJsonLimitBytes = Math.ceil(maxImageUploadBytes * 1.45) + 65_536;
  const imageUploadJsonParser = express.json({ limit: uploadJsonLimitBytes });

  const prefixes = ['/api/v1/images', '/api/v1/image'];
  for (const prefix of prefixes) {
    router.get(`${prefix}/capabilities`, authMiddleware, rateLimitMiddleware, controller.handleCapabilities);
    router.post(`${prefix}/generate`, authMiddleware, rateLimitMiddleware, controller.handleGenerate);
    router.post(
      `${prefix}/analyze`,
      authMiddleware,
      rateLimitMiddleware,
      imageUploadJsonParser,
      controller.handleAnalyze
    );
    router.post(
      `${prefix}/edit`,
      authMiddleware,
      rateLimitMiddleware,
      imageUploadJsonParser,
      controller.handleEdit
    );
    router.post(
      `${prefix}/variations`,
      authMiddleware,
      rateLimitMiddleware,
      imageUploadJsonParser,
      controller.handleVariations
    );
    router.post(
      `${prefix}/background-remove`,
      authMiddleware,
      rateLimitMiddleware,
      imageUploadJsonParser,
      controller.handleBackgroundRemove
    );
    router.post(
      `${prefix}/upscale`,
      authMiddleware,
      rateLimitMiddleware,
      imageUploadJsonParser,
      controller.handleUpscale
    );
    router.get(`${prefix}/jobs/:jobId`, authMiddleware, rateLimitMiddleware, controller.handleGetJob);
    router.post(
      `${prefix}/jobs/:jobId/cancel`,
      authMiddleware,
      rateLimitMiddleware,
      controller.handleCancelJob
    );
    router.get(`${prefix}/history`, authMiddleware, rateLimitMiddleware, controller.handleListHistory);
    router.patch(
      `${prefix}/history/:id`,
      authMiddleware,
      rateLimitMiddleware,
      controller.handleToggleFavorite
    );
    router.delete(
      `${prefix}/history/:id`,
      authMiddleware,
      rateLimitMiddleware,
      controller.handleDeleteHistory
    );
    router.get(`${prefix}/assets/:id`, authMiddleware, rateLimitMiddleware, controller.handleGetAsset);
  }

  return router;
}
