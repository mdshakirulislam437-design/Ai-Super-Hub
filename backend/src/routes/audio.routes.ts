import { Router, type RequestHandler } from 'express';
import type { AudioController } from '../controllers/audio.controller.ts';

export function createAudioRoutes(
  controller: AudioController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();

  router.get(
    '/api/v1/audio/voices',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleVoices
  );

  router.post(
    '/api/v1/audio/tts',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleSynthesizeTts
  );

  router.post(
    '/api/v1/audio/tts/batch',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleSynthesizeBatchTts
  );

  router.post(
    '/api/v1/audio/preview',
    authMiddleware,
    rateLimitMiddleware,
    controller.handlePreviewTts
  );

  router.get(
    '/api/v1/audio/tts/jobs/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetJob
  );

  router.post(
    '/api/v1/audio/tts/jobs/:jobId/cancel',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCancelJob
  );

  router.get(
    '/api/v1/audio/tts/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetHistory
  );

  router.delete(
    '/api/v1/audio/tts/history/:generationId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteHistory
  );

  router.get(
    '/api/v1/audio/assets/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetAsset
  );

  return router;
}
