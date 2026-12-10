import type { NextFunction, Request, Response } from 'express';
import { AdminService } from '../services/admin.service.ts';
import {
  validateAdminPasscodeBody,
  validateAdminSettingsUpdateBody,
  validateAdminUserSubscriptionManageBody,
  validateAnalyticsDateRangeQuery,
  validateAnnouncementBody,
  validateAnnouncementEditBody,
  validateAnnouncementPublishBody,
  validateFaqBody,
  validateHelpArticleBody,
  validateLegalLinksBody,
  validateLogsQuery,
  validateMaintenanceNoticeBody,
  validateNotificationCreateBody,
  validateProviderIdParam,
  validateProviderUpdateBody,
  validateStudioModuleIdParam,
  validateStudioModuleUpdateBody,
  validateSupportTicketCreateBody,
  validateSupportTicketUpdateBody,
  validateUserSearchQuery,
  validateUserStatusUpdateBody
} from '../utils/adminValidation.ts';
import {
  validateAdminCreditAdjustmentBody,
  validateAdminPaymentSearchQuery,
  validateAdminRefundPaymentBody,
  validateAdminReviewPaymentBody,
  validateAdminUpdatePlanBody,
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

export class AdminController {
  private readonly adminService: AdminService;

  constructor(adminService: AdminService) {
    this.adminService = adminService;
  }

  private requireActiveAdmin(req: Request, minimumRole: 'support' | 'admin' | 'owner' = 'admin') {
    const user = requireUser(req);
    const sessionHeader = req.header('x-admin-session') ?? undefined;
    this.adminService.verifyAdminSession(user, sessionHeader);
    this.adminService.requireMinimumRole(user, minimumRole, req.path, req.ip);
    return user;
  }

  getPublicAppStatus = async (_req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      res.status(200).json({
        success: true,
        status: this.adminService.getPublicAppStatus()
      });
    } catch (err) {
      next(err);
    }
  };

  listUserSupportRequests = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      res.status(200).json({
        success: true,
        requests: this.adminService.listSupportRequests(user.uid)
      });
    } catch (err) {
      next(err);
    }
  };

  createUserSupportRequest = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const payload = validateSupportTicketCreateBody(req.body);
      const ticket = this.adminService.createUserSupportRequest(user, payload);
      res.status(201).json({
        success: true,
        request: ticket
      });
    } catch (err) {
      next(err);
    }
  };

  getAuthStatus = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const status = this.adminService.getAuthStatus(
        user,
        req.header('x-admin-session') ?? undefined
      );
      res.status(200).json({
        success: true,
        auth: status
      });
    } catch (err) {
      next(err);
    }
  };

  bootstrapOwner = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { passcode } = validateAdminPasscodeBody(req.body);
      const session = this.adminService.bootstrapOwnerAdmin(user, passcode);
      res.status(201).json({
        success: true,
        session
      });
    } catch (err) {
      next(err);
    }
  };

  login = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const { passcode } = validateAdminPasscodeBody(req.body);
      const session = this.adminService.loginAdminSession(user, passcode);
      res.status(200).json({
        success: true,
        session
      });
    } catch (err) {
      next(err);
    }
  };

  logout = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const result = this.adminService.logoutAdminSession(
        user,
        req.header('x-admin-session') ?? undefined
      );
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  getOverview = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req, 'support');
      const overview = await this.adminService.getOverview();
      res.status(200).json({
        success: true,
        overview
      });
    } catch (err) {
      next(err);
    }
  };

  searchUsers = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req, 'support');
      const filters = validateUserSearchQuery(req.query as Record<string, unknown>);
      const users = await this.adminService.searchUsers(filters);
      res.status(200).json({
        success: true,
        users
      });
    } catch (err) {
      next(err);
    }
  };

  getUserDetail = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req, 'support');
      const uid = String(req.params.uid ?? '').trim();
      if (!uid) {
        throw new AppHttpError(400, 'INVALID_UID', 'User uid parameter is required.');
      }
      const detail = await this.adminService.getUserDetail(uid);
      res.status(200).json({
        success: true,
        detail
      });
    } catch (err) {
      next(err);
    }
  };

  updateUserStatus = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const uid = String(req.params.uid ?? '').trim();
      if (!uid) {
        throw new AppHttpError(400, 'INVALID_UID', 'User uid parameter is required.');
      }
      const payload = validateUserStatusUpdateBody(req.body);
      const user = await this.adminService.updateUserStatus(
        actor,
        uid,
        payload.status,
        payload.reason
      );
      res.status(200).json({
        success: true,
        user
      });
    } catch (err) {
      next(err);
    }
  };

  listSupportRequests = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req, 'support');
      const uidFilter =
        typeof req.query.uid === 'string' && req.query.uid.trim()
          ? req.query.uid.trim()
          : undefined;
      res.status(200).json({
        success: true,
        requests: this.adminService.listSupportRequests(uidFilter)
      });
    } catch (err) {
      next(err);
    }
  };

  updateSupportRequest = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req, 'support');
      const ticketId = String(req.params.ticketId ?? '').trim();
      if (!ticketId) {
        throw new AppHttpError(400, 'INVALID_TICKET_ID', 'ticketId is required.');
      }
      const payload = validateSupportTicketUpdateBody(req.body);
      const updated = this.adminService.updateSupportRequest(actor, ticketId, payload);
      res.status(200).json({
        success: true,
        request: updated
      });
    } catch (err) {
      next(err);
    }
  };

  listProviders = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      res.status(200).json({
        success: true,
        providers: this.adminService.listProviders()
      });
    } catch (err) {
      next(err);
    }
  };

  updateProvider = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const providerId = validateProviderIdParam(req.params.providerId);
      const payload = validateProviderUpdateBody(req.body);
      const provider = this.adminService.updateProvider(actor, providerId, payload);
      res.status(200).json({
        success: true,
        provider
      });
    } catch (err) {
      next(err);
    }
  };

  probeProviders = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const providers = await this.adminService.probeProviders(actor);
      res.status(200).json({
        success: true,
        providers
      });
    } catch (err) {
      next(err);
    }
  };

  getSubscriptionsOverview = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      res.status(200).json({
        success: true,
        ...this.adminService.getSubscriptionsOverview(actor)
      });
    } catch (err) {
      next(err);
    }
  };

  updatePlanConfig = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const planId = validatePlanIdParam(req.params.planId);
      const updates = validateAdminUpdatePlanBody(req.body);
      const plan = this.adminService.updatePlanConfig(actor, planId, updates);
      res.status(200).json({
        success: true,
        plan
      });
    } catch (err) {
      next(err);
    }
  };

  manageUserSubscription = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const uid = String(req.params.uid ?? '').trim();
      if (!uid) {
        throw new AppHttpError(400, 'INVALID_UID', 'User uid is required.');
      }
      const payload = validateAdminUserSubscriptionManageBody(req.body);
      const result = await this.adminService.manageUserSubscription(actor, uid, payload);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  getPaymentsSummary = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const filters = validateAdminPaymentSearchQuery(req.query as Record<string, unknown>);
      const bundle = this.adminService.getPaymentsSummary(actor, filters);
      res.status(200).json({
        success: true,
        ...bundle
      });
    } catch (err) {
      next(err);
    }
  };

  reviewPayment = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const { notes } = validateAdminReviewPaymentBody(req.body);
      const payment = this.adminService.reviewPayment(actor, paymentId, notes);
      res.status(200).json({
        success: true,
        payment
      });
    } catch (err) {
      next(err);
    }
  };

  refundPayment = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const paymentId = validatePaymentIdParam(req.params.paymentId);
      const { reason } = validateAdminRefundPaymentBody(req.body);
      const payment = await this.adminService.refundPayment(actor, paymentId, reason);
      res.status(200).json({
        success: true,
        payment
      });
    } catch (err) {
      next(err);
    }
  };

  adjustCredits = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateAdminCreditAdjustmentBody(req.body);
      const result = await this.adminService.adjustCredits(actor, payload);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  listModules = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      res.status(200).json({
        success: true,
        modules: this.adminService.listModules()
      });
    } catch (err) {
      next(err);
    }
  };

  updateModule = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const moduleId = validateStudioModuleIdParam(req.params.moduleId);
      const payload = validateStudioModuleUpdateBody(req.body);
      const module = this.adminService.updateModule(actor, moduleId, payload);
      res.status(200).json({
        success: true,
        module
      });
    } catch (err) {
      next(err);
    }
  };

  getCmsContent = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      const content = await this.adminService.getCmsContent();
      res.status(200).json({
        success: true,
        content
      });
    } catch (err) {
      next(err);
    }
  };

  createAnnouncement = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateAnnouncementBody(req.body);
      const announcement = await this.adminService.createAnnouncement(actor, payload);
      res.status(201).json({
        success: true,
        announcement
      });
    } catch (err) {
      next(err);
    }
  };

  editAnnouncement = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) {
        throw new AppHttpError(400, 'INVALID_ID', 'Announcement id is required.');
      }
      const payload = validateAnnouncementEditBody(req.body);
      const announcement = await this.adminService.editAnnouncement(actor, id, payload);
      res.status(200).json({
        success: true,
        announcement
      });
    } catch (err) {
      next(err);
    }
  };

  updateAnnouncementStatus = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) {
        throw new AppHttpError(400, 'INVALID_ID', 'Announcement id is required.');
      }
      const payload = validateAnnouncementPublishBody(req.body);
      const announcement = await this.adminService.updateAnnouncementStatus(actor, id, payload);
      res.status(200).json({
        success: true,
        announcement
      });
    } catch (err) {
      next(err);
    }
  };

  updateMaintenanceNotice = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateMaintenanceNoticeBody(req.body);
      const maintenanceNotice = this.adminService.updateMaintenanceNotice(actor, payload);
      res.status(200).json({
        success: true,
        maintenanceNotice
      });
    } catch (err) {
      next(err);
    }
  };

  upsertFaq = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateFaqBody(req.body);
      const faq = this.adminService.upsertFaq(actor, payload);
      res.status(200).json({
        success: true,
        faq
      });
    } catch (err) {
      next(err);
    }
  };

  upsertHelpArticle = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateHelpArticleBody(req.body);
      const article = this.adminService.upsertHelpArticle(actor, payload);
      res.status(200).json({
        success: true,
        article
      });
    } catch (err) {
      next(err);
    }
  };

  updateLegalLinks = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateLegalLinksBody(req.body);
      const legalLinks = this.adminService.updateLegalLinks(actor, payload);
      res.status(200).json({
        success: true,
        legalLinks
      });
    } catch (err) {
      next(err);
    }
  };

  createNotification = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateNotificationCreateBody(req.body);
      const notification = this.adminService.createNotification(actor, payload);
      res.status(201).json({
        success: true,
        notification
      });
    } catch (err) {
      next(err);
    }
  };

  getAnalytics = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      const { fromDate, toDate } = validateAnalyticsDateRangeQuery(
        req.query as Record<string, unknown>
      );
      const report = await this.adminService.getAnalyticsReport(fromDate, toDate);
      res.status(200).json({
        success: true,
        report
      });
    } catch (err) {
      next(err);
    }
  };

  exportAnalyticsCsv = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const { fromDate, toDate } = validateAnalyticsDateRangeQuery(
        req.query as Record<string, unknown>
      );
      const csv = await this.adminService.exportAnalyticsCsv(actor, fromDate, toDate);
      res.status(200);
      res.setHeader('Content-Type', 'text/csv; charset=utf-8');
      res.setHeader(
        'Content-Disposition',
        `attachment; filename="ai-super-hub-analytics-${fromDate}-to-${toDate}.csv"`
      );
      res.send(csv);
    } catch (err) {
      next(err);
    }
  };

  getSystemHealth = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      res.status(200).json({
        success: true,
        health: this.adminService.getSystemHealth()
      });
    } catch (err) {
      next(err);
    }
  };

  getSystemLogs = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      const filters = validateLogsQuery(req.query as Record<string, unknown>);
      res.status(200).json({
        success: true,
        logs: this.adminService.getSystemLogs(filters)
      });
    } catch (err) {
      next(err);
    }
  };

  getSettings = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      res.status(200).json({
        success: true,
        settings: this.adminService.getSettings()
      });
    } catch (err) {
      next(err);
    }
  };

  updateSettings = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const payload = validateAdminSettingsUpdateBody(req.body);
      const settings = this.adminService.updateSettings(actor, payload);
      res.status(200).json({
        success: true,
        settings
      });
    } catch (err) {
      next(err);
    }
  };

  getAuditLogs = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      const rawLimit = Number.parseInt(String(req.query.limit ?? '100'), 10);
      const limit = Number.isFinite(rawLimit) ? Math.max(1, Math.min(300, rawLimit)) : 100;
      res.status(200).json({
        success: true,
        auditLogs: this.adminService.getAuditLogs(limit)
      });
    } catch (err) {
      next(err);
    }
  };

  getNotificationHistory = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      const rawLimit = Number.parseInt(String(req.query.limit ?? '100'), 10);
      const limit = Number.isFinite(rawLimit) ? Math.max(1, Math.min(200, rawLimit)) : 100;
      res.status(200).json({
        success: true,
        ...this.adminService.getNotificationHistory(limit)
      });
    } catch (err) {
      next(err);
    }
  };
}
