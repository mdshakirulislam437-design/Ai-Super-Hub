import express, { Router, type RequestHandler } from 'express';
import type { TranslationController } from '../controllers/translation.controller.ts';

export function createTranslationRoutes(
  controller: TranslationController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler,
  maxImageUploadBytes: number
): Router {
  const router = Router();
  const translationTextJsonParser = express.json({ limit: '256kb' });
  const imageUploadLimit = Math.ceil(maxImageUploadBytes * 1.45) + 65_536;
  const translationImageJsonParser = express.json({ limit: imageUploadLimit });

  router.get(
    '/api/v1/translation/capabilities',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCapabilities
  );
  router.post(
    '/api/v1/translation/text',
    authMiddleware,
    rateLimitMiddleware,
    translationTextJsonParser,
    controller.handleTranslateText
  );
  router.post(
    '/api/v1/translation/document',
    authMiddleware,
    rateLimitMiddleware,
    translationTextJsonParser,
    controller.handleTranslateDocument
  );
  router.post(
    '/api/v1/translation/image',
    authMiddleware,
    rateLimitMiddleware,
    translationImageJsonParser,
    controller.handleTranslateImage
  );
  router.post(
    '/api/v1/translation/dictionary',
    authMiddleware,
    rateLimitMiddleware,
    translationTextJsonParser,
    controller.handleDictionaryLookup
  );
  router.get(
    '/api/v1/translation/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListHistory
  );
  router.patch(
    '/api/v1/translation/history/:id',
    authMiddleware,
    rateLimitMiddleware,
    translationTextJsonParser,
    controller.handleToggleFavoriteHistory
  );
  router.delete(
    '/api/v1/translation/history/:id',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteHistory
  );
  router.delete(
    '/api/v1/translation/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleClearHistory
  );
  router.get(
    '/api/v1/translation/vocabulary',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListVocabulary
  );
  router.post(
    '/api/v1/translation/vocabulary',
    authMiddleware,
    rateLimitMiddleware,
    translationTextJsonParser,
    controller.handleSaveVocabulary
  );
  router.delete(
    '/api/v1/translation/vocabulary/:id',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteVocabulary
  );

  return router;
}
