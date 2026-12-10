import express, { Router, type RequestHandler } from 'express';
import type { FileAnalysisController } from '../controllers/fileAnalysis.controller.ts';

export function createFileAnalysisRoutes(
  controller: FileAnalysisController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler,
  maxImageUploadBytes: number
): Router {
  const router = Router();
  const fileTextJsonParser = express.json({ limit: '512kb' });
  const imageUploadLimit = Math.ceil(maxImageUploadBytes * 1.45) + 65_536;
  const fileImageJsonParser = express.json({ limit: imageUploadLimit });

  router.get(
    '/api/v1/files/capabilities',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleCapabilities
  );
  router.get(
    '/api/v1/files',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListFiles
  );
  router.post(
    '/api/v1/files/register',
    authMiddleware,
    rateLimitMiddleware,
    fileTextJsonParser,
    controller.handleRegisterFile
  );
  router.patch(
    '/api/v1/files/:id',
    authMiddleware,
    rateLimitMiddleware,
    fileTextJsonParser,
    controller.handleRenameFile
  );
  router.get(
    '/api/v1/files/:id/download',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDownloadFile
  );
  router.delete(
    '/api/v1/files/:id',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteFile
  );
  router.post(
    '/api/v1/files/analyze',
    authMiddleware,
    rateLimitMiddleware,
    fileTextJsonParser,
    controller.handleAnalyzeFile
  );
  router.post(
    '/api/v1/files/chat',
    authMiddleware,
    rateLimitMiddleware,
    fileTextJsonParser,
    controller.handleChatWithFiles
  );
  router.post(
    '/api/v1/files/compare',
    authMiddleware,
    rateLimitMiddleware,
    fileTextJsonParser,
    controller.handleCompareFiles
  );
  router.post(
    '/api/v1/files/image/analyze',
    authMiddleware,
    rateLimitMiddleware,
    fileImageJsonParser,
    controller.handleAnalyzeImage
  );
  router.get(
    '/api/v1/files/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleListHistory
  );
  router.patch(
    '/api/v1/files/history/:id/save',
    authMiddleware,
    rateLimitMiddleware,
    fileTextJsonParser,
    controller.handleToggleSavedHistory
  );
  router.delete(
    '/api/v1/files/history/:id',
    authMiddleware,
    rateLimitMiddleware,
    controller.handleDeleteHistory
  );

  return router;
}
