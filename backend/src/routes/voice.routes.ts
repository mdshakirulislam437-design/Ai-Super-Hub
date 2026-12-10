import express, { Router, type RequestHandler } from 'express';
import type { VoiceController } from '../controllers/voice.controller.ts';

export function createVoiceRoutes(
  controller: VoiceController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler,
  maxAudioUploadBytes: number
): Router {
  const router = Router();
  const multipartRawParser = express.raw({
    type: 'multipart/form-data',
    limit: maxAudioUploadBytes + 524_288
  });

  router.get(
    '/api/v1/voice/capabilities',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCapabilities
  );

  router.post(
    '/api/v1/voice/transcribe',
    authMiddleware,
    rateLimitMiddleware,
    multipartRawParser,
    controller.handleTranscribe
  );

  router.post(
    '/api/v1/voice/synthesize',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleSynthesize
  );

  router.post(
    '/api/v1/voice/translate',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleTranslate
  );

  router.get(
    '/api/v1/voice/jobs/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetJob
  );

  router.post(
    '/api/v1/voice/jobs/:jobId/cancel',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCancelJob
  );

  router.get(
    '/api/v1/voice/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetHistory
  );

  router.delete(
    '/api/v1/voice/history/:historyId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteHistory
  );

  router.get(
    '/api/v1/voice/assets/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetAsset
  );

  return router;
}
