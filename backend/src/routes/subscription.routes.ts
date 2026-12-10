import express, { type RequestHandler, type Router } from 'express';
import { SubscriptionController } from '../controllers/subscription.controller.ts';

export function createSubscriptionRoutes(
  controller: SubscriptionController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const jsonParser = express.json({ limit: '128kb' });
  const rawWebhookParser = express.text({ type: '*/*', limit: '128kb' });

  // Public plan catalog (no user-private data)
  router.get('/api/v1/subscription/plans', rateLimitMiddleware, controller.listPlans);

  // Payment gateway webhook (verified strictly via HMAC signature on raw payload)
  router.post(
    '/api/v1/subscription/payments/webhook/:providerId',
    rateLimitMiddleware,
    rawWebhookParser,
    controller.handleWebhook
  );

  // Authenticated user endpoints (strictly scoped to req.authUser.uid)
  router.get('/api/v1/subscription/dashboard', authMiddleware, rateLimitMiddleware, controller.getDashboard);
  router.get('/api/v1/subscription/credits', authMiddleware, rateLimitMiddleware, controller.getCredits);
  router.get('/api/v1/subscription/history', authMiddleware, rateLimitMiddleware, controller.getHistory);

  router.post(
    '/api/v1/subscription/activate-free',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.activateFree
  );
  router.post(
    '/api/v1/subscription/cancel',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.cancel
  );
  router.post(
    '/api/v1/subscription/checkout',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.initiateCheckout
  );
  router.post(
    '/api/v1/subscription/entitlements/check',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.checkEntitlement
  );
  router.post(
    '/api/v1/subscription/credits/consume',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.consumeCredits
  );

  // Explicit tamper-protection guards (users cannot self-grant credits or modify balances)
  router.post(
    '/api/v1/subscription/credits/grant',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.rejectSelfCreditTampering
  );
  router.patch(
    '/api/v1/subscription/credits',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.rejectSelfCreditTampering
  );

  // Admin-only routes (server-side RBAC checked inside SubscriptionService)
  router.get(
    '/api/v1/subscription/admin/plans',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminListPlans
  );
  router.patch(
    '/api/v1/subscription/admin/plans/:planId',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminUpdatePlan
  );
  router.post(
    '/api/v1/subscription/admin/plans/:planId/status',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminSetPlanStatus
  );
  router.patch(
    '/api/v1/subscription/admin/credit-costs',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminUpdateCreditCosts
  );
  router.get(
    '/api/v1/subscription/admin/stats',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminGetStats
  );

  // PART 21 Payment & Credit Transaction routes
  router.get('/api/v1/payments/methods', rateLimitMiddleware, controller.listPaymentMethods);
  router.get('/api/v1/payments/packs', rateLimitMiddleware, controller.listCreditPacks);

  router.post(
    '/api/v1/payments/webhook/:providerId',
    rateLimitMiddleware,
    rawWebhookParser,
    controller.handleWebhook
  );

  router.post(
    '/api/v1/payments/intents',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.createPaymentIntent
  );
  router.post(
    '/api/v1/payments/:paymentId/confirm',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.confirmPaymentIntent
  );
  router.post(
    '/api/v1/payments/:paymentId/cancel',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.cancelPaymentTransaction
  );
  router.post(
    '/api/v1/payments/:paymentId/verify',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.verifyPaymentStatus
  );
  router.get(
    '/api/v1/payments/transactions',
    authMiddleware,
    rateLimitMiddleware,
    controller.listUserPayments
  );
  router.get(
    '/api/v1/payments/:paymentId/receipt',
    authMiddleware,
    rateLimitMiddleware,
    controller.getPaymentReceipt
  );

  // Admin payment & credit management routes (server-side RBAC checked in service)
  router.get(
    '/api/v1/payments/admin/transactions',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminSearchPayments
  );
  router.post(
    '/api/v1/payments/admin/transactions/:paymentId/review',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminReviewPayment
  );
  router.post(
    '/api/v1/payments/admin/transactions/:paymentId/refund',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminRefundPayment
  );
  router.post(
    '/api/v1/payments/admin/credits/adjust',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminAdjustUserCredits
  );
  router.get(
    '/api/v1/payments/admin/provider',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminGetProviderConfig
  );
  router.patch(
    '/api/v1/payments/admin/provider',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.adminUpdateProviderConfig
  );
  router.get(
    '/api/v1/payments/admin/reports',
    authMiddleware,
    rateLimitMiddleware,
    controller.adminGetPaymentReport
  );

  return router;
}
