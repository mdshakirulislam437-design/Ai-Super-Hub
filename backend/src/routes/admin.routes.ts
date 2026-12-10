import express, { type RequestHandler, type Router } from 'express';
import { AdminController } from '../controllers/admin.controller.ts';

export function createAdminRoutes(
  controller: AdminController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const jsonParser = express.json({ limit: '128kb' });

  // Public runtime notices, legal links, disabled studio flags & FAQs
  router.get('/api/v1/app/status', rateLimitMiddleware, controller.getPublicAppStatus);

  // Authenticated user support ticket endpoints (scoped strictly to req.authUser.uid)
  router.get(
    '/api/v1/support/requests',
    authMiddleware,
    rateLimitMiddleware,
    controller.listUserSupportRequests
  );
  router.post(
    '/api/v1/support/requests',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.createUserSupportRequest
  );

  // Admin auth status, first-run owner setup, login, and logout
  router.get(
    '/api/v1/admin/auth/status',
    authMiddleware,
    rateLimitMiddleware,
    controller.getAuthStatus
  );
  router.post(
    '/api/v1/admin/auth/bootstrap',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.bootstrapOwner
  );
  router.post(
    '/api/v1/admin/auth/login',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.login
  );
  router.post(
    '/api/v1/admin/auth/logout',
    authMiddleware,
    rateLimitMiddleware,
    controller.logout
  );

  // Protected Admin Dashboard Home Overview
  router.get(
    '/api/v1/admin/overview',
    authMiddleware,
    rateLimitMiddleware,
    controller.getOverview
  );

  // User Management & Support Requests
  router.get('/api/v1/admin/users', authMiddleware, rateLimitMiddleware, controller.searchUsers);
  router.get(
    '/api/v1/admin/users/:uid',
    authMiddleware,
    rateLimitMiddleware,
    controller.getUserDetail
  );
  router.post(
    '/api/v1/admin/users/:uid/status',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateUserStatus
  );
  router.get(
    '/api/v1/admin/support-requests',
    authMiddleware,
    rateLimitMiddleware,
    controller.listSupportRequests
  );
  router.patch(
    '/api/v1/admin/support-requests/:ticketId',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateSupportRequest
  );

  // AI Provider Management
  router.get(
    '/api/v1/admin/providers',
    authMiddleware,
    rateLimitMiddleware,
    controller.listProviders
  );
  router.patch(
    '/api/v1/admin/providers/:providerId',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateProvider
  );
  router.post(
    '/api/v1/admin/providers/probe',
    authMiddleware,
    rateLimitMiddleware,
    controller.probeProviders
  );

  // Subscription Management
  router.get(
    '/api/v1/admin/subscriptions/overview',
    authMiddleware,
    rateLimitMiddleware,
    controller.getSubscriptionsOverview
  );
  router.patch(
    '/api/v1/admin/subscriptions/plans/:planId',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updatePlanConfig
  );
  router.post(
    '/api/v1/admin/subscriptions/users/:uid',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.manageUserSubscription
  );

  // Payment & Credit Management
  router.get(
    '/api/v1/admin/payments',
    authMiddleware,
    rateLimitMiddleware,
    controller.getPaymentsSummary
  );
  router.post(
    '/api/v1/admin/payments/:paymentId/review',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.reviewPayment
  );
  router.post(
    '/api/v1/admin/payments/:paymentId/refund',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.refundPayment
  );
  router.post(
    '/api/v1/admin/credits/adjust',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adjustCredits
  );

  // Feature & Studio Module Management
  router.get(
    '/api/v1/admin/modules',
    authMiddleware,
    rateLimitMiddleware,
    controller.listModules
  );
  router.patch(
    '/api/v1/admin/modules/:moduleId',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateModule
  );

  // Content Management System (CMS)
  router.get(
    '/api/v1/admin/content',
    authMiddleware,
    rateLimitMiddleware,
    controller.getCmsContent
  );
  router.post(
    '/api/v1/admin/content/announcements',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.createAnnouncement
  );
  router.patch(
    '/api/v1/admin/content/announcements/:id',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateAnnouncementStatus
  );
  router.patch(
    '/api/v1/admin/content/announcements/:id/edit',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.editAnnouncement
  );
  router.patch(
    '/api/v1/admin/content/maintenance',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateMaintenanceNotice
  );
  router.post(
    '/api/v1/admin/content/faqs',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.upsertFaq
  );
  router.post(
    '/api/v1/admin/content/help-articles',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.upsertHelpArticle
  );
  router.patch(
    '/api/v1/admin/content/legal-links',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateLegalLinks
  );
  router.post(
    '/api/v1/admin/content/notifications',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.createNotification
  );

  // Analytics & Protected CSV Export
  router.get(
    '/api/v1/admin/analytics',
    authMiddleware,
    rateLimitMiddleware,
    controller.getAnalytics
  );
  router.get(
    '/api/v1/admin/analytics/export',
    authMiddleware,
    rateLimitMiddleware,
    controller.exportAnalyticsCsv
  );

  // System Health & Sanitized Logs
  router.get(
    '/api/v1/admin/system/health',
    authMiddleware,
    rateLimitMiddleware,
    controller.getSystemHealth
  );
  router.get(
    '/api/v1/admin/system/logs',
    authMiddleware,
    rateLimitMiddleware,
    controller.getSystemLogs
  );

  // Admin Settings & Audit Logs
  router.get(
    '/api/v1/admin/settings',
    authMiddleware,
    rateLimitMiddleware,
    controller.getSettings
  );
  router.patch(
    '/api/v1/admin/settings',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updateSettings
  );
  router.get(
    '/api/v1/admin/audit-logs',
    authMiddleware,
    rateLimitMiddleware,
    controller.getAuditLogs
  );
  router.get(
    '/api/v1/admin/notifications/history',
    authMiddleware,
    rateLimitMiddleware,
    controller.getNotificationHistory
  );

  return router;
}
