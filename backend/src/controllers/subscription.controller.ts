import type { NextFunction, Request, Response } from 'express';
import { SubscriptionService } from '../services/subscription.service.ts';
import {
  assertNoSensitiveCardData,
  validateActivateFreeBody,
  validateAdminCreditAdjustmentBody,
  validateAdminCreditCostsBody,
  validateAdminPaymentSearchQuery,
  validateAdminPlanStatusBody,
  validateAdminProviderConfigBody,
  validateAdminRefundPaymentBody,
  validateAdminReviewPaymentBody,
  validateAdminUpdatePlanBody,
  validateCancelBody,
  validateCheckoutBody,
  validateConfirmPaymentBody,
  validateConsumeCreditsBody,
  validateCreatePaymentIntentBody,
  validateEntitlementCheckBody,
  validatePaymentIdParam,
  validatePlanIdParam
} from '../utils/subscriptionValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

function requireUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
  }
  return req.authUser;
}

export class SubscriptionController {
  private readonly subscriptionService: SubscriptionService;

  constructor(subscriptionService: SubscriptionService) {
    this.subscriptionService = subscriptionService;
  }

  listPlans = async (_req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const plans = this.subscriptionService.listPublicPlans();
      const creditCosts = this.subscriptionService.store.getCreditCosts();
      res.status(200).json({
        success: true,
        plans,
        creditCosts,
        paymentProvider: this.subscriptionService['paymentProvider'].getStatus()
      });
    } catch (err) {
      next(err);
    }
  };

  getDashboard = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const dashboard = await this.subscriptionService.getUserDashboard(user);
      res.status(200).json({
        success: true,
        dashboard
      });
    } catch (err) {
      next(err);
    }
  };

  getCredits = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { credits } = await this.subscriptionService.ensureInitializedUser(user.uid);
      const creditCosts = this.subscriptionService.store.getCreditCosts();
      const transactions = this.subscriptionService.store.listCreditTransactions(user.uid);
      res.status(200).json({
        success: true,
        credits,
        creditCosts,
        transactions
      });
    } catch (err) {
      next(err);
    }
  };

  getHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { subscription, credits } = await this.subscriptionService.ensureInitializedUser(user.uid);
      const subscriptionHistory = this.subscriptionService.store.listSubscriptionHistory(user.uid);
      const creditTransactions = this.subscriptionService.store.listCreditTransactions(user.uid);
      res.status(200).json({
        success: true,
        subscription,
        credits,
        subscriptionHistory,
        creditTransactions
      });
    } catch (err) {
      next(err);
    }
  };

  activateFree = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { planId } = validateActivateFreeBody(req.body);
      const result = await this.subscriptionService.activateFreePlan(user, planId);
      const dashboard = await this.subscriptionService.getUserDashboard(user);
      res.status(200).json({
        success: true,
        ...result,
        dashboard
      });
    } catch (err) {
      next(err);
    }
  };

  cancel = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { reason } = validateCancelBody(req.body);
      const subscription = await this.subscriptionService.cancelSubscription(user, reason);
      const dashboard = await this.subscriptionService.getUserDashboard(user);
      res.status(200).json({
        success: true,
        subscription,
        dashboard
      });
    } catch (err) {
      next(err);
    }
  };

  initiateCheckout = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      assertNoSensitiveCardData(req.body);
      const payload = validateCheckoutBody(req.body);
      const result = await this.subscriptionService.initiatePaidCheckout({
        user,
        planId: payload.planId,
        requestedAction: payload.requestedAction,
        idempotencyKey: payload.idempotencyKey,
        guardianAcknowledged: payload.guardianAcknowledged
      });
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  handleWebhook = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const providerId = String(req.params.providerId ?? '').trim();
      const rawBody =
        typeof req.body === 'string'
          ? req.body
          : Buffer.isBuffer(req.body)
          ? req.body.toString('utf8')
          : JSON.stringify(req.body ?? {});
      const signatureHeader =
        req.header('x-payment-signature') ??
        req.header('x-webhook-signature') ??
        '';
      const result = await this.subscriptionService.processVerifiedPaymentWebhook({
        providerId,
        rawBody,
        signatureHeader
      });
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  checkEntitlement = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { category } = validateEntitlementCheckBody(req.body);
      const entitlement = await this.subscriptionService.checkEntitlement(user.uid, category);
      res.status(200).json({
        success: true,
        entitlement
      });
    } catch (err) {
      next(err);
    }
  };

  consumeCredits = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const payload = validateConsumeCreditsBody(req.body);
      const result = await this.subscriptionService.recordBillableOperation({
        uid: user.uid,
        category: payload.category,
        operationId: payload.operationId,
        idempotencyKey: payload.idempotencyKey,
        succeeded: payload.succeeded,
        cancelled: payload.cancelled,
        reason: payload.reason
      });
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  rejectSelfCreditTampering = async (req: Request, _res: Response, next: NextFunction): Promise<void> => {
    try {
      requireUser(req);
      throw new AppHttpError(
        403,
        'CREDIT_TAMPERING_FORBIDDEN',
        'Users cannot grant or modify their own credit balances or paid subscriptions.'
      );
    } catch (err) {
      next(err);
    }
  };

  adminListPlans = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const plans = this.subscriptionService.listAdminPlans(user);
      const creditCosts = this.subscriptionService.store.getCreditCosts();
      res.status(200).json({
        success: true,
        plans,
        creditCosts
      });
    } catch (err) {
      next(err);
    }
  };

  adminUpdatePlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const planId = validatePlanIdParam(req.params.planId);
      const updates = validateAdminUpdatePlanBody(req.body);
      const plan = this.subscriptionService.adminUpdatePlan(user, planId, updates);
      res.status(200).json({
        success: true,
        plan
      });
    } catch (err) {
      next(err);
    }
  };

  adminSetPlanStatus = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const planId = validatePlanIdParam(req.params.planId);
      const { isActive, isAvailable } = validateAdminPlanStatusBody(req.body);
      const plan = this.subscriptionService.adminSetPlanActive(user, planId, isActive, isAvailable);
      res.status(200).json({
        success: true,
        plan
      });
    } catch (err) {
      next(err);
    }
  };

  adminUpdateCreditCosts = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const costs = validateAdminCreditCostsBody(req.body);
      const creditCosts = this.subscriptionService.adminUpdateCreditCosts(user, costs);
      res.status(200).json({
        success: true,
        creditCosts
      });
    } catch (err) {
      next(err);
    }
  };

  adminGetStats = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const stats = this.subscriptionService.adminGetStats(user);
      res.status(200).json({
        success: true,
        stats
      });
    } catch (err) {
      next(err);
    }
  };

  listPaymentMethods = async (_req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      res.status(200).json({
        success: true,
        paymentProvider: this.subscriptionService.getPaymentProviderStatus(),
        methods: this.subscriptionService.getPaymentMethods()
      });
    } catch (err) {
      next(err);
    }
  };

  listCreditPacks = async (_req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      res.status(200).json({
        success: true,
        creditPacks: this.subscriptionService.listPublicCreditPacks(),
        paymentProvider: this.subscriptionService.getPaymentProviderStatus()
      });
    } catch (err) {
      next(err);
    }
  };

  createPaymentIntent = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const payload = validateCreatePaymentIntentBody(req.body);
      const result = await this.subscriptionService.createPaymentIntent({
        user,
        purpose: payload.purpose,
        planId: payload.planId,
        packId: payload.packId,
        requestedAction: payload.requestedAction,
        paymentMethodId: payload.paymentMethodId,
        idempotencyKey: payload.idempotencyKey,
        guardianAcknowledged: payload.guardianAcknowledged
      });
      res.status(201).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  confirmPaymentIntent = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const payload = validateConfirmPaymentBody(req.body);
      const result = await this.subscriptionService.confirmPaymentIntent({
        user,
        paymentId,
        paymentMethodId: payload.paymentMethodId
      });
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  cancelPaymentTransaction = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const { reason } = validateCancelBody(req.body);
      const payment = await this.subscriptionService.cancelPaymentTransaction({
        user,
        paymentId,
        reason
      });
      res.status(200).json({
        success: true,
        payment
      });
    } catch (err) {
      next(err);
    }
  };

  verifyPaymentStatus = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const result = await this.subscriptionService.verifyPaymentStatus({
        user,
        paymentId
      });
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  listUserPayments = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const transactions = this.subscriptionService.getUserPayments(user);
      res.status(200).json({
        success: true,
        transactions
      });
    } catch (err) {
      next(err);
    }
  };

  getPaymentReceipt = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const receipt = this.subscriptionService.getUserPaymentReceipt(user, paymentId);
      res.status(200).json({
        success: true,
        receipt
      });
    } catch (err) {
      next(err);
    }
  };

  adminSearchPayments = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const filters = validateAdminPaymentSearchQuery(req.query as Record<string, unknown>);
      const transactions = this.subscriptionService.adminSearchPayments(user, filters);
      res.status(200).json({
        success: true,
        transactions
      });
    } catch (err) {
      next(err);
    }
  };

  adminReviewPayment = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const { notes } = validateAdminReviewPaymentBody(req.body);
      const payment = this.subscriptionService.adminReviewPayment(user, paymentId, notes);
      res.status(200).json({
        success: true,
        payment
      });
    } catch (err) {
      next(err);
    }
  };

  adminRefundPayment = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const { reason } = validateAdminRefundPaymentBody(req.body);
      const payment = await this.subscriptionService.adminRefundPayment(user, paymentId, reason);
      res.status(200).json({
        success: true,
        payment
      });
    } catch (err) {
      next(err);
    }
  };

  adminAdjustUserCredits = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const payload = validateAdminCreditAdjustmentBody(req.body);
      const result = await this.subscriptionService.adminAdjustUserCredits(user, payload);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  adminGetProviderConfig = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const paymentProvider = this.subscriptionService.adminGetProviderConfig(user);
      res.status(200).json({
        success: true,
        paymentProvider
      });
    } catch (err) {
      next(err);
    }
  };

  adminUpdateProviderConfig = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const payload = validateAdminProviderConfigBody(req.body);
      const paymentProvider = this.subscriptionService.adminUpdateProviderConfig(user, payload);
      res.status(200).json({
        success: true,
        paymentProvider
      });
    } catch (err) {
      next(err);
    }
  };

  adminGetPaymentReport = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const report = this.subscriptionService.adminGetPaymentReport(user);
      res.status(200).json({
        success: true,
        report
      });
    } catch (err) {
      next(err);
    }
  };
}
