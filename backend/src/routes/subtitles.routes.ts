import express, { Router, type RequestHandler } from 'express';
import type { SubtitlesController } from '../controllers/subtitles.controller.ts';

export function createSubtitlesRoutes(
  controller: SubtitlesController,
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
    '/api/v1/subtitles/languages',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleLanguages
  );

  router.post(
    '/api/v1/subtitles/transcribe',
    authMiddleware,
    rateLimitMiddleware,
    multipartRawParser,
    controller.handleTranscribe
  );

  router.get(
    '/api/v1/subtitles/jobs/:jobId',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleGetJob
  );

  router.post(
    '/api/v1/subtitles/jobs/:jobId/cancel',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCancelJob
  );

  return router;
}
