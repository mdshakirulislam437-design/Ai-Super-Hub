import express, { Router, type RequestHandler } from 'express';
import type { SecurityController } from '../controllers/security.controller.ts';

export function createSecurityRoutes(
  controller: SecurityController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = Router();
  const jsonParser = express.json({ limit: '32kb' });

  // Account Session & Activity Routes
  router.get('/api/v1/security/sessions', authMiddleware, rateLimitMiddleware, controller.listSessions);
  router.post(
    '/api/v1/security/logout-current',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.logoutCurrent
  );
  router.post(
    '/api/v1/security/logout-all',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.logoutAll
  );
  router.get('/api/v1/security/activity', authMiddleware, rateLimitMiddleware, controller.listActivity);

  // User Privacy Center Routes
  router.get('/api/v1/privacy/overview', authMiddleware, rateLimitMiddleware, controller.getPrivacyOverview);
  router.get('/api/v1/privacy/export', authMiddleware, rateLimitMiddleware, controller.exportPrivacyData);
  router.delete('/api/v1/privacy/chats', authMiddleware, rateLimitMiddleware, controller.deleteChats);
  router.delete('/api/v1/privacy/files', authMiddleware, rateLimitMiddleware, controller.deleteFiles);
  router.post(
    '/api/v1/privacy/account/delete',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.deleteAccount
  );

  // Admin Security Monitoring, RBAC & Backup Routes
  router.get(
    '/api/v1/admin/security/dashboard',
    authMiddleware,
    rateLimitMiddleware,
    controller.getAdminSecurityDashboard
  );
  router.post(
    '/api/v1/admin/security/roles',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.assignRole
  );
  router.post(
    '/api/v1/admin/security/incidents/:id/resolve',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.resolveIncident
  );
  router.post(
    '/api/v1/admin/security/backups',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.createBackup
  );
  router.post(
    '/api/v1/admin/security/backups/:id/verify-restore',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.verifyBackupRestore
  );

  return router;
}
