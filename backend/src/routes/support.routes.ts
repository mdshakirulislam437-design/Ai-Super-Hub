import express, { type RequestHandler, type Router } from 'express';
import { SupportController } from '../controllers/support.controller.ts';

export function createSupportRoutes(
  controller: SupportController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const standardJsonParser = express.json({ limit: '128kb' });
  const attachmentJsonParser = express.json({ limit: '6mb' });

  // Help Center is accessible to users on login-help as well as signed-in users
  router.get('/api/v1/support/help-center', rateLimitMiddleware, controller.getHelpCenter);

  // User ticket lifecycle & messaging (strict uid ownership enforced)
  router.get('/api/v1/support/tickets', authMiddleware, rateLimitMiddleware, controller.listMyTickets);
  router.post(
    '/api/v1/support/tickets',
    authMiddleware,
    rateLimitMiddleware,
    attachmentJsonParser,
    controller.createTicket
  );
  router.get(
    '/api/v1/support/tickets/:ticketId',
    authMiddleware,
    rateLimitMiddleware,
    controller.getMyTicketDetail
  );
  router.post(
    '/api/v1/support/tickets/:ticketId/messages',
    authMiddleware,
    rateLimitMiddleware,
    attachmentJsonParser,
    controller.postMyTicketMessage
  );
  router.get(
    '/api/v1/support/attachments/:attachmentId',
    authMiddleware,
    rateLimitMiddleware,
    controller.downloadAttachment
  );

  // Automated AI Support Assistant (read-only Help Center grounded, clearly labeled)
  router.post(
    '/api/v1/support/assistant',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.askAssistant
  );

  // Bug reports & Feedback
  router.post(
    '/api/v1/support/bug-reports',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.submitBugReport
  );
  router.get(
    '/api/v1/support/bug-reports',
    authMiddleware,
    rateLimitMiddleware,
    controller.listMyBugReports
  );
  router.post(
    '/api/v1/support/feedback',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.submitFeedback
  );
  router.get(
    '/api/v1/support/feedback',
    authMiddleware,
    rateLimitMiddleware,
    controller.listMyFeedback
  );

  // Admin & Support Staff Queue routes (require support/admin/owner role + active admin session)
  router.get(
    '/api/v1/admin/support/overview',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminGetOverview
  );
  router.get(
    '/api/v1/admin/support/tickets',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminListTickets
  );
  router.get(
    '/api/v1/admin/support/tickets/:ticketId',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminGetTicketDetail
  );
  router.post(
    '/api/v1/admin/support/tickets/:ticketId/assign',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.adminAssignTicket
  );
  router.post(
    '/api/v1/admin/support/tickets/:ticketId/reply',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.adminReplyToTicket
  );
  router.patch(
    '/api/v1/admin/support/tickets/:ticketId/status',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.adminUpdateTicketStatus
  );
  router.post(
    '/api/v1/admin/support/tickets/:ticketId/notes',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.adminAddInternalNote
  );
  router.get(
    '/api/v1/admin/support/feedback',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminListFeedback
  );
  router.get(
    '/api/v1/admin/support/bug-reports',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminListBugReports
  );
  router.post(
    '/api/v1/admin/support/retention/purge',
    authMiddleware,
    rateLimitMiddleware,
    standardJsonParser,
    controller.adminPurgeExpiredAttachments
  );

  return router;
}
