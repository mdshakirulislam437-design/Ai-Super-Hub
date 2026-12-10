import type { NextFunction, Request, Response } from 'express';
import type { AdminService } from '../services/admin.service.ts';
import type { RawSupportAttachmentInput, SupportService } from '../services/support.service.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type { SupportTicketStatus } from '../types/admin.types.ts';
import type { SupportTicketPriority } from '../types/support.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { parsePaginationQuery, sendJsonWithEtag } from '../utils/performance.ts';

function requireUser(req: Request): AuthenticatedUser {
  if (!req.authUser) {
    throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required.');
  }
  return req.authUser;
}

export class SupportController {
  private readonly supportService: SupportService;
  private readonly adminService: AdminService;

  constructor(supportService: SupportService, adminService: AdminService) {
    this.supportService = supportService;
    this.adminService = adminService;
  }

  private requireStaffWithSession(req: Request): AuthenticatedUser {
    const user = requireUser(req);
    if (!this.adminService.isAllowedAdmin(user)) {
      throw new AppHttpError(403, 'ADMIN_ACCESS_DENIED', 'Support or admin privileges are required.');
    }
    this.adminService.verifyAdminSession(user, req.header('x-admin-session') ?? undefined);
    return user;
  }

  getHelpCenter = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const lang = typeof req.query.lang === 'string' ? req.query.lang : req.header('accept-language');
      const category = typeof req.query.category === 'string' ? req.query.category : undefined;
      const query = typeof req.query.q === 'string' ? req.query.q : undefined;
      const payload = this.supportService.getHelpCenter({
        lang: lang ?? undefined,
        category,
        query
      });
      sendJsonWithEtag(
        req,
        res,
        { success: true, ...payload },
        { maxAgeSeconds: 90, staleWhileRevalidateSeconds: 240 }
      );
    } catch (err) {
      next(err);
    }
  };

  listMyTickets = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const allTickets = this.supportService.listUserTickets(user.uid);
      const { requestedPagination, limit, offset } = parsePaginationQuery(req, 50, 100);
      const sliced = requestedPagination ? allTickets.slice(offset, offset + limit) : allTickets;
      res.status(200).json({
        success: true,
        tickets: sliced,
        pagination: {
          total: allTickets.length,
          limit: requestedPagination ? limit : allTickets.length,
          offset: requestedPagination ? offset : 0,
          hasMore: requestedPagination && offset + sliced.length < allTickets.length
        }
      });
    } catch (err) {
      next(err);
    }
  };

  createTicket = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const body = (req.body ?? {}) as {
        subject?: string;
        category?: string;
        description?: string;
        priority?: string;
        escalate?: boolean;
        escalationReason?: string | null;
        languageCode?: string;
        source?: 'ticket_form' | 'ai_escalation' | 'bug_report';
        attachments?: RawSupportAttachmentInput[];
      };
      const detail = await this.supportService.createTicket(
        user,
        {
          subject: String(body.subject ?? ''),
          category: String(body.category ?? 'faq'),
          description: String(body.description ?? ''),
          priority: body.priority,
          escalate: Boolean(body.escalate),
          escalationReason: body.escalationReason ?? null,
          languageCode: body.languageCode,
          source: body.source,
          attachments: Array.isArray(body.attachments) ? body.attachments : undefined
        },
        req.ip
      );
      res.status(201).json({ success: true, ...detail });
    } catch (err) {
      next(err);
    }
  };

  getMyTicketDetail = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      if (!ticketId) {
        throw new AppHttpError(400, 'INVALID_TICKET_ID', 'ticketId is required.');
      }
      const detail = this.supportService.getUserTicketDetail(user, ticketId, req.ip);
      res.status(200).json({ success: true, ...detail });
    } catch (err) {
      next(err);
    }
  };

  postMyTicketMessage = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      if (!ticketId) {
        throw new AppHttpError(400, 'INVALID_TICKET_ID', 'ticketId is required.');
      }
      const body = (req.body ?? {}) as {
        body?: string;
        attachments?: RawSupportAttachmentInput[];
      };
      const detail = await this.supportService.postUserMessage(
        user,
        ticketId,
        String(body.body ?? ''),
        Array.isArray(body.attachments) ? body.attachments : undefined,
        req.ip
      );
      res.status(201).json({ success: true, ...detail });
    } catch (err) {
      next(err);
    }
  };

  downloadAttachment = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const attachmentId = String(req.params.attachmentId ?? '').trim();
      if (!attachmentId) {
        throw new AppHttpError(400, 'INVALID_ATTACHMENT_ID', 'attachmentId is required.');
      }
      let isStaffSession = false;
      if (this.adminService.isAllowedAdmin(user) && req.header('x-admin-session')) {
        try {
          this.adminService.verifyAdminSession(user, req.header('x-admin-session') ?? undefined);
          isStaffSession = true;
        } catch {
          isStaffSession = false;
        }
      }
      const att = this.supportService.getAuthorizedAttachmentForDownload(user, attachmentId, isStaffSession);
      res.setHeader('X-Content-Type-Options', 'nosniff');
      res.setHeader('Cache-Control', 'private, no-store');
      res.setHeader('Content-Disposition', `attachment; filename="${att.serverFileName}"`);
      res.setHeader('Content-Type', att.mimeType);
      res.status(200).send(Buffer.from(att.contentBase64, 'base64'));
    } catch (err) {
      next(err);
    }
  };

  askAssistant = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const body = (req.body ?? {}) as { question?: string; languageCode?: string };
      const reply = await this.supportService.askSupportAssistant(user, {
        question: String(body.question ?? ''),
        languageCode: body.languageCode
      });
      res.status(200).json({ success: true, assistant: reply });
    } catch (err) {
      next(err);
    }
  };

  submitBugReport = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const body = (req.body ?? {}) as {
        category?: string;
        title?: string;
        description?: string;
        userConsentDiagnostics?: boolean;
        diagnostics?: Record<string, string | null>;
        createTicket?: boolean;
        languageCode?: string;
      };
      const result = await this.supportService.submitBugReport(
        user,
        {
          category: String(body.category ?? 'other_technical'),
          title: String(body.title ?? ''),
          description: String(body.description ?? ''),
          userConsentDiagnostics: Boolean(body.userConsentDiagnostics),
          diagnostics: body.diagnostics as never,
          createTicket: Boolean(body.createTicket),
          languageCode: body.languageCode
        },
        req.ip
      );
      res.status(201).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };

  listMyBugReports = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      res.status(200).json({
        success: true,
        reports: this.supportService.listUserBugReports(user.uid)
      });
    } catch (err) {
      next(err);
    }
  };

  submitFeedback = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const body = (req.body ?? {}) as {
        feedbackType?: string;
        rating?: number | null;
        studioId?: string | null;
        ticketId?: string | null;
        comment?: string;
        languageCode?: string;
      };
      const item = await this.supportService.submitFeedback(user, {
        feedbackType: String(body.feedbackType ?? 'general_feedback'),
        rating: body.rating,
        studioId: body.studioId,
        ticketId: body.ticketId,
        comment: body.comment,
        languageCode: body.languageCode
      });
      res.status(201).json({ success: true, feedback: item });
    } catch (err) {
      next(err);
    }
  };

  listMyFeedback = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      res.status(200).json({
        success: true,
        feedback: this.supportService.listUserFeedback(user.uid)
      });
    } catch (err) {
      next(err);
    }
  };

  // ---------- ADMIN / STAFF ROUTES ----------

  adminGetOverview = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      res.status(200).json({
        success: true,
        overview: this.supportService.getAdminSupportOverview(actor, req.ip)
      });
    } catch (err) {
      next(err);
    }
  };

  adminListTickets = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const allTickets = this.supportService.adminListTickets(
        actor,
        {
          status: typeof req.query.status === 'string' ? req.query.status : undefined,
          category: typeof req.query.category === 'string' ? req.query.category : undefined,
          priority: typeof req.query.priority === 'string' ? req.query.priority : undefined,
          escalatedOnly: req.query.escalated === 'true',
          query: typeof req.query.q === 'string' ? req.query.q : undefined
        },
        req.ip
      );
      const { requestedPagination, limit, offset } = parsePaginationQuery(req, 50, 100);
      const tickets = requestedPagination ? allTickets.slice(offset, offset + limit) : allTickets;
      res.status(200).json({
        success: true,
        tickets,
        pagination: {
          total: allTickets.length,
          limit: requestedPagination ? limit : allTickets.length,
          offset: requestedPagination ? offset : 0,
          hasMore: requestedPagination && offset + tickets.length < allTickets.length
        }
      });
    } catch (err) {
      next(err);
    }
  };

  adminGetTicketDetail = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      const detail = this.supportService.adminGetTicketDetail(actor, ticketId, req.ip);
      res.status(200).json({ success: true, ...detail });
    } catch (err) {
      next(err);
    }
  };

  adminAssignTicket = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      const body = (req.body ?? {}) as { assigneeUid?: string };
      const ticket = this.supportService.adminAssignTicket(actor, ticketId, body.assigneeUid, req.ip);
      res.status(200).json({ success: true, ticket });
    } catch (err) {
      next(err);
    }
  };

  adminReplyToTicket = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      const body = (req.body ?? {}) as { message?: string; nextStatus?: SupportTicketStatus };
      const detail = await this.supportService.adminReplyToTicket(
        actor,
        ticketId,
        {
          message: String(body.message ?? ''),
          nextStatus: body.nextStatus
        },
        req.ip
      );
      res.status(200).json({ success: true, ...detail });
    } catch (err) {
      next(err);
    }
  };

  adminUpdateTicketStatus = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      const body = (req.body ?? {}) as {
        status?: SupportTicketStatus;
        priority?: SupportTicketPriority;
        resolutionNote?: string;
      };
      if (!body.status) {
        throw new AppHttpError(400, 'STATUS_REQUIRED', 'status is required.');
      }
      const ticket = await this.supportService.adminUpdateTicketStatus(
        actor,
        ticketId,
        {
          status: body.status,
          priority: body.priority,
          resolutionNote: body.resolutionNote
        },
        req.ip
      );
      res.status(200).json({ success: true, ticket });
    } catch (err) {
      next(err);
    }
  };

  adminAddInternalNote = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const ticketId = String(req.params.ticketId ?? '').trim();
      const body = (req.body ?? {}) as { note?: string };
      const note = this.supportService.adminAddInternalNote(
        actor,
        ticketId,
        String(body.note ?? ''),
        req.ip
      );
      res.status(201).json({ success: true, note });
    } catch (err) {
      next(err);
    }
  };

  adminListFeedback = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      res.status(200).json({
        success: true,
        feedback: this.supportService.adminListFeedback(actor, req.ip)
      });
    } catch (err) {
      next(err);
    }
  };

  adminListBugReports = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      res.status(200).json({
        success: true,
        reports: this.supportService.adminListBugReports(actor, req.ip)
      });
    } catch (err) {
      next(err);
    }
  };

  adminPurgeExpiredAttachments = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireStaffWithSession(req);
      const result = this.supportService.adminPurgeExpiredAttachments(actor, req.ip);
      res.status(200).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };
}
