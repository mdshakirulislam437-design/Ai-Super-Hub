import express, { type RequestHandler, type Router } from 'express';
import { LocalizationController } from '../controllers/localization.controller.ts';

export function createLocalizationRoutes(
  controller: LocalizationController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const jsonParser = express.json({ limit: '256kb' });

  // Public runtime localization catalog, lazy per-pack bundles & localized help search
  router.get('/api/v1/localization/catalog', rateLimitMiddleware, controller.getPublicCatalog);
  router.get('/api/v1/localization/packs/:code', rateLimitMiddleware, controller.getPublicPackBundle);
  router.get('/api/v1/localization/help', rateLimitMiddleware, controller.searchLocalizedHelp);
  router.post(
    '/api/v1/localization/missing-keys',
    rateLimitMiddleware,
    jsonParser,
    controller.reportMissingKeys
  );

  // Admin Language & Localization Management (RBAC + active admin session enforced)
  router.get(
    '/api/v1/admin/localization/overview',
    authMiddleware,
    rateLimitMiddleware,
    controller.getAdminOverview
  );
  router.post(
    '/api/v1/admin/localization/packs',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.upsertAdminPack
  );
  router.patch(
    '/api/v1/admin/localization/packs/:code/keys',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateAdminPackKeys
  );
  router.post(
    '/api/v1/admin/localization/packs/:code/publish',
    authMiddleware,
    rateLimitMiddleware,
    controller.publishAdminPack
  );
  router.patch(
    '/api/v1/admin/localization/packs/:code/status',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateAdminPackStatus
  );
  router.patch(
    '/api/v1/admin/localization/fallback',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.setAdminFallbackLanguage
  );

  return router;
}
