import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type { SupportTicketStatus } from '../types/admin.types.ts';
import type {
  AdminSupportOverviewDto,
  AiSupportAssistantResponseDto,
  BugReportCategory,
  BugReportDiagnostics,
  BugReportRecord,
  FeedbackSubmissionRecord,
  FeedbackType,
  HelpCenterCategoryId,
  SupportAttachmentPublicDto,
  SupportAttachmentRecord,
  SupportChannelAvailabilityDto,
  SupportEscalationReason,
  SupportHelpCenterResponseDto,
  SupportInternalNoteRecord,
  SupportMessageRecord,
  SupportTicketDetailForStaffDto,
  SupportTicketDetailForUserDto,
  SupportTicketPriority,
  SupportTicketRecord
} from '../types/support.types.ts';
import { ALL_HELP_CENTER_CATEGORIES } from '../types/support.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { InMemoryAdminStore, maskUid, redactEmail, sanitizeLogText } from './admin.store.ts';
import type { LocalizationService } from './localization.service.ts';
import type { NotificationService } from './notification.service.ts';
import type { SecurityService } from './security.service.ts';
import { InMemorySupportStore } from './support.store.ts';
import {
  listLocalizedHelpArticles,
  suggestHelpArticlesForText
} from './supportHelpCatalog.ts';
import type { SubscriptionService } from './subscription.service.ts';

const ALLOWED_TICKET_STATUSES = new Set<SupportTicketStatus>([
  'open',
  'in_progress',
  'waiting_for_user',
  'resolved',
  'closed'
]);

const ALLOWED_PRIORITIES = new Set<SupportTicketPriority>(['low', 'normal', 'high', 'urgent']);

const ALLOWED_ESCALATIONS = new Set<SupportEscalationReason>([
  'account_security_incident',
  'verified_payment_dispute',
  'account_access_problem',
  'major_app_outage',
  'user_requested_human_help'
]);

const ALLOWED_BUG_CATEGORIES = new Set<BugReportCategory>([
  'app_crash',
  'login_problem',
  'ai_response_error',
  'image_generation_error',
  'video_generation_error',
  'voice_error',
  'upload_failure',
  'payment_issue',
  'other_technical'
]);

const ALLOWED_FEEDBACK_TYPES = new Set<FeedbackType>([
  'general_feedback',
  'feature_suggestion',
  'bug_report',
  'studio_rating',
  'support_satisfaction'
]);

const ALLOWED_ATTACHMENT_EXTENSIONS = new Set(['png', 'jpg', 'jpeg', 'webp', 'pdf', 'txt', 'log']);
const DANGEROUS_EXTENSIONS = new Set([
  'exe', 'dll', 'bat', 'cmd', 'sh', 'ps1', 'js', 'mjs', 'cjs', 'html', 'htm',
  'svg', 'apk', 'dex', 'jar', 'msi', 'vbs', 'php', 'py', 'rb'
]);
const ALLOWED_ATTACHMENT_MIME_BY_EXT: Record<string, Set<string>> = {
  png: new Set(['image/png']),
  jpg: new Set(['image/jpeg', 'image/jpg']),
  jpeg: new Set(['image/jpeg', 'image/jpg']),
  webp: new Set(['image/webp']),
  pdf: new Set(['application/pdf']),
  txt: new Set(['text/plain']),
  log: new Set(['text/plain', 'text/x-log', 'application/octet-stream'])
};
const MAX_ATTACHMENT_BYTES = 2 * 1024 * 1024; // 2 MB
const MAX_ATTACHMENTS_PER_MESSAGE = 3;
const TICKET_RETENTION_DAYS = 180;
const ATTACHMENT_RETENTION_DAYS = 30;

export interface RawSupportAttachmentInput {
  fileName: string;
  mimeType: string;
  contentBase64: string;
}

export interface SupportServiceDeps {
  store: InMemorySupportStore;
  adminStore: InMemoryAdminStore;
  localizationService: LocalizationService;
  notificationService: NotificationService;
  subscriptionService: SubscriptionService;
  providers: AIProvider[];
  env: BackendEnvironment;
  securityService?: SecurityService;
}

export function scrubSensitiveText(raw: string): { sanitized: string; strippedCount: number } {
  let strippedCount = 0;
  let text = raw
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, ' ')
    .replace(/<script[\s\S]*?>[\s\S]*?<\/script>/gi, '[removed-script]')
    .trim();

  const rules: Array<{ pattern: RegExp; replacement: string }> = [
    { pattern: /\bAIza[0-9A-Za-z\-_]{20,}\b/g, replacement: '[REDACTED_API_KEY]' },
    { pattern: /\bsk-[0-9A-Za-z\-_]{16,}\b/g, replacement: '[REDACTED_API_KEY]' },
    { pattern: /\bghp_[0-9A-Za-z]{20,}\b/g, replacement: '[REDACTED_TOKEN]' },
    { pattern: /\bBearer\s+[A-Za-z0-9\-._~+/]+=*\b/gi, replacement: 'Bearer [REDACTED_TOKEN]' },
    {
      pattern: /\b(password|passcode|pin|otp|secret|private_key)\s*[:=]\s*[^\s,;]+/gi,
      replacement: '$1=[REDACTED]'
    },
    { pattern: /\b(?:\d[ -]*?){13,19}\b/g, replacement: '[REDACTED_CARD_NUMBER]' }
  ];

  for (const rule of rules) {
    const matches = text.match(rule.pattern);
    if (matches && matches.length > 0) {
      strippedCount += matches.length;
      text = text.replace(rule.pattern, rule.replacement);
    }
  }

  return {
    sanitized: sanitizeLogText(text).slice(0, 2500),
    strippedCount
  };
}

export class SupportService {
  readonly store: InMemorySupportStore;
  private readonly adminStore: InMemoryAdminStore;
  private readonly localizationService: LocalizationService;
  private readonly notificationService: NotificationService;
  private readonly subscriptionService: SubscriptionService;
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private securityService?: SecurityService;

  constructor(deps: SupportServiceDeps) {
    this.store = deps.store;
    this.adminStore = deps.adminStore;
    this.localizationService = deps.localizationService;
    this.notificationService = deps.notificationService;
    this.subscriptionService = deps.subscriptionService;
    this.providers = deps.providers;
    this.env = deps.env;
    this.securityService = deps.securityService;
  }

  setSecurityService(securityService: SecurityService): void {
    this.securityService = securityService;
  }

  private resolveLanguage(rawLang?: string | null): {
    languageCode: string;
    fallbackLanguage: string;
    isFallbackLanguage: boolean;
  } {
    const fallbackLanguage = this.localizationService.store.getFallbackLanguageCode();
    const normalized = this.localizationService.store.normalizeLanguageCode(rawLang ?? 'en');
    const pack = this.localizationService.store.getPack(normalized);
    const usable = pack && pack.enabled ? pack.code : fallbackLanguage;
    return {
      languageCode: usable,
      fallbackLanguage,
      isFallbackLanguage: usable !== 'en' && usable !== 'bn'
    };
  }

  getChannelAvailability(): SupportChannelAvailabilityDto {
    const cms = this.adminStore.getCmsState();
    const supportEmail = (cms.legalLinks.supportEmail ?? '').trim();
    const supportEmailConfigured =
      Boolean(supportEmail) && !supportEmail.endsWith('@example.com');
    const ownerConfigured = Boolean(this.adminStore.getOwnerCredential()) ||
      Boolean(this.env.admin?.passcode) ||
      (this.env.subscription?.adminUids?.length ?? 0) > 0 ||
      (this.env.subscription?.adminEmails?.length ?? 0) > 0;
    const humanSupportConfigured = supportEmailConfigured || ownerConfigured;

    return {
      humanSupportConfigured,
      supportEmailConfigured,
      supportEmail: supportEmailConfigured ? supportEmail : null,
      configuredResponseSlaText: null, // Never invent response-time SLA when none is configured
      honestStatusNote: humanSupportConfigured
        ? 'Automated AI Support responds immediately from verified Help Center articles. Tickets escalated to human support enter the authorized admin queue; no automated response-time SLA is configured.'
        : 'Automated AI Support is active using verified Help Center articles. Live human support email or external helpdesk channels are not yet configured in this environment; tickets remain stored in your support history.'
    };
  }

  getHelpCenter(params: {
    lang?: string;
    category?: string;
    query?: string;
  }): SupportHelpCenterResponseDto {
    const resolved = this.resolveLanguage(params.lang);
    const { categories, articles, anyFallback } = listLocalizedHelpArticles({
      languageCode: resolved.languageCode,
      fallbackLanguageCode: resolved.fallbackLanguage,
      category: params.category,
      query: params.query
    });
    return {
      language: resolved.languageCode,
      fallbackLanguage: resolved.fallbackLanguage,
      isFallbackLanguage: anyFallback || resolved.isFallbackLanguage,
      categories,
      articles,
      channelStatus: this.getChannelAvailability()
    };
  }

  private validateAndStoreAttachments(params: {
    uid: string;
    ticketId: string;
    messageId: string;
    rawAttachments?: RawSupportAttachmentInput[];
    nowMs: number;
    ip?: string;
  }): SupportAttachmentPublicDto[] {
    const rawList = params.rawAttachments ?? [];
    if (rawList.length === 0) return [];
    if (rawList.length > MAX_ATTACHMENTS_PER_MESSAGE) {
      throw new AppHttpError(
        400,
        'TOO_MANY_ATTACHMENTS',
        `A maximum of ${MAX_ATTACHMENTS_PER_MESSAGE} attachments may be included per message.`
      );
    }

    const nowIso = new Date(params.nowMs).toISOString();
    const expiresIso = new Date(params.nowMs + ATTACHMENT_RETENTION_DAYS * 86_400_000).toISOString();
    const savedDtos: SupportAttachmentPublicDto[] = [];

    for (const item of rawList) {
      const originalNameRaw = typeof item.fileName === 'string' ? item.fileName.trim() : '';
      if (
        !originalNameRaw ||
        originalNameRaw.includes('\u0000') ||
        originalNameRaw.includes('..') ||
        originalNameRaw.includes('/') ||
        originalNameRaw.includes('\\')
      ) {
        this.securityService?.recordUploadBlocked(params.uid, originalNameRaw || 'invalid', 'INVALID_ATTACHMENT_NAME', params.ip);
        throw new AppHttpError(400, 'INVALID_ATTACHMENT_NAME', 'Attachment filename contains illegal characters or path separators.');
      }

      const parts = originalNameRaw.toLowerCase().split('.').filter(Boolean);
      if (parts.length < 2) {
        this.securityService?.recordUploadBlocked(params.uid, originalNameRaw, 'MISSING_ATTACHMENT_EXTENSION', params.ip);
        throw new AppHttpError(400, 'MISSING_ATTACHMENT_EXTENSION', 'Attachment must include an explicit allowed extension (.png, .jpg, .webp, .pdf, .txt, .log).');
      }

      // Block dual/hidden executable extensions (e.g. screenshot.png.exe or log.apk.txt)
      for (const segment of parts.slice(1)) {
        if (DANGEROUS_EXTENSIONS.has(segment)) {
          this.securityService?.recordUploadBlocked(params.uid, originalNameRaw, 'DANGEROUS_ATTACHMENT_BLOCKED', params.ip);
          throw new AppHttpError(
            400,
            'DANGEROUS_ATTACHMENT_BLOCKED',
            `Blocked executable or active attachment type (.${segment}).`
          );
        }
      }

      const ext = parts[parts.length - 1]!;
      if (!ALLOWED_ATTACHMENT_EXTENSIONS.has(ext)) {
        this.securityService?.recordUploadBlocked(params.uid, originalNameRaw, 'UNSUPPORTED_ATTACHMENT_TYPE', params.ip);
        throw new AppHttpError(
          400,
          'UNSUPPORTED_ATTACHMENT_TYPE',
          `Unsupported attachment extension ".${ext}". Allowed: png, jpg, jpeg, webp, pdf, txt, log.`
        );
      }

      const mime = (typeof item.mimeType === 'string' ? item.mimeType : '').trim().toLowerCase();
      const allowedMimes = ALLOWED_ATTACHMENT_MIME_BY_EXT[ext]!;
      if (!allowedMimes.has(mime)) {
        this.securityService?.recordUploadBlocked(params.uid, originalNameRaw, 'ATTACHMENT_MIME_MISMATCH', params.ip);
        throw new AppHttpError(
          400,
          'ATTACHMENT_MIME_MISMATCH',
          `MIME type "${mime || 'unknown'}" is not valid for ".${ext}" support attachments.`
        );
      }

      const b64 = typeof item.contentBase64 === 'string' ? item.contentBase64.trim() : '';
      if (!b64 || !/^[A-Za-z0-9+/=]+$/.test(b64)) {
        throw new AppHttpError(400, 'INVALID_ATTACHMENT_ENCODING', 'Attachment content must be valid base64.');
      }

      const buffer = Buffer.from(b64, 'base64');
      if (buffer.byteLength === 0 || buffer.byteLength > MAX_ATTACHMENT_BYTES) {
        throw new AppHttpError(
          400,
          'ATTACHMENT_SIZE_EXCEEDED',
          `Attachment size must be between 1 byte and ${MAX_ATTACHMENT_BYTES / (1024 * 1024)} MB.`
        );
      }

      if (!this.verifyMagicHeader(ext, buffer)) {
        this.securityService?.recordUploadBlocked(params.uid, originalNameRaw, 'ATTACHMENT_SIGNATURE_MISMATCH', params.ip);
        throw new AppHttpError(
          400,
          'ATTACHMENT_SIGNATURE_MISMATCH',
          `Attachment file bytes do not match expected format ".${ext}".`
        );
      }

      const attachmentId = `att_${crypto.randomBytes(8).toString('hex')}`;
      const safeOriginal = originalNameRaw.replace(/[^A-Za-z0-9._-]/g, '_').slice(0, 80);
      const serverFileName = `supatt_${crypto.randomBytes(10).toString('hex')}.${ext}`;
      const sha256 = crypto.createHash('sha256').update(buffer).digest('hex');

      const stored: SupportAttachmentRecord = {
        attachmentId,
        ticketId: params.ticketId,
        messageId: params.messageId,
        uid: params.uid,
        originalName: safeOriginal,
        serverFileName,
        extension: ext,
        mimeType: mime,
        sizeBytes: buffer.byteLength,
        sha256,
        contentBase64: buffer.toString('base64'),
        createdAt: nowIso,
        expiresAt: expiresIso
      };
      this.store.saveAttachment(stored);
      savedDtos.push({
        attachmentId,
        ticketId: params.ticketId,
        messageId: params.messageId,
        originalName: safeOriginal,
        extension: ext,
        mimeType: mime,
        sizeBytes: buffer.byteLength,
        createdAt: nowIso,
        expiresAt: expiresIso
      });
    }

    return savedDtos;
  }

  private verifyMagicHeader(ext: string, buffer: Buffer): boolean {
    if (ext === 'pdf') {
      return buffer.byteLength >= 4 && buffer.subarray(0, 4).toString('ascii') === '%PDF';
    }
    if (ext === 'png') {
      return (
        buffer.byteLength >= 8 &&
        buffer[0] === 0x89 &&
        buffer[1] === 0x50 &&
        buffer[2] === 0x4e &&
        buffer[3] === 0x47
      );
    }
    if (ext === 'jpg' || ext === 'jpeg') {
      return buffer.byteLength >= 3 && buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff;
    }
    if (ext === 'webp') {
      return (
        buffer.byteLength >= 12 &&
        buffer.subarray(0, 4).toString('ascii') === 'RIFF' &&
        buffer.subarray(8, 12).toString('ascii') === 'WEBP'
      );
    }
    // txt / log: block null bytes & executable MZ/ELF magic headers
    if (buffer.includes(0x00)) return false;
    if (buffer.byteLength >= 2 && buffer[0] === 0x4d && buffer[1] === 0x5a) return false; // MZ
    if (buffer.byteLength >= 4 && buffer[0] === 0x7f && buffer.subarray(1, 4).toString('ascii') === 'ELF') return false;
    return true;
  }

  private enforceUserTicketRateLimit(uid: string, nowMs: number): void {
    const allowed = this.store.checkAndRecordRateWindow(`ticket:${uid}`, 8, 60_000, nowMs);
    if (!allowed) {
      throw new AppHttpError(
        429,
        'SUPPORT_RATE_LIMITED',
        'Too many support requests submitted recently. Please wait a minute before opening another.'
      );
    }
  }

  async createTicket(
    user: AuthenticatedUser,
    input: {
      subject: string;
      category: string;
      description: string;
      priority?: string;
      escalate?: boolean;
      escalationReason?: string | null;
      languageCode?: string;
      source?: 'ticket_form' | 'ai_escalation' | 'bug_report';
      attachments?: RawSupportAttachmentInput[];
    },
    ip?: string,
    nowMs = Date.now()
  ): Promise<SupportTicketDetailForUserDto> {
    this.enforceUserTicketRateLimit(user.uid, nowMs);

    const subject = scrubSensitiveText(input.subject ?? '').sanitized.slice(0, 140);
    const description = scrubSensitiveText(input.description ?? '').sanitized;
    if (subject.length < 4) {
      throw new AppHttpError(400, 'INVALID_SUBJECT', 'Support ticket subject must be at least 4 characters.');
    }
    if (description.length < 10) {
      throw new AppHttpError(400, 'INVALID_DESCRIPTION', 'Please describe the issue in at least 10 characters.');
    }

    const rawCat = (input.category ?? 'faq').trim().toLowerCase() as HelpCenterCategoryId;
    const category = ALL_HELP_CENTER_CATEGORIES.includes(rawCat) ? rawCat : input.category.trim().slice(0, 60) || 'faq';

    let priority: SupportTicketPriority = ALLOWED_PRIORITIES.has(input.priority as SupportTicketPriority)
      ? (input.priority as SupportTicketPriority)
      : 'normal';

    let escalationReason: SupportEscalationReason | null = null;
    if (input.escalationReason && ALLOWED_ESCALATIONS.has(input.escalationReason as SupportEscalationReason)) {
      escalationReason = input.escalationReason as SupportEscalationReason;
    }

    // Enforce urgent/high escalation rules for security incidents, outages, payment disputes & account access
    const escalated = Boolean(input.escalate) || escalationReason !== null;
    if (
      escalationReason === 'account_security_incident' ||
      escalationReason === 'major_app_outage'
    ) {
      priority = 'urgent';
    } else if (
      (escalationReason === 'verified_payment_dispute' || escalationReason === 'account_access_problem') &&
      priority === 'low'
    ) {
      priority = 'high';
    }

    const langInfo = this.resolveLanguage(input.languageCode);
    const nowIso = new Date(nowMs).toISOString();
    const retentionExpiresAt = new Date(nowMs + TICKET_RETENTION_DAYS * 86_400_000).toISOString();
    const ticketId = `tkt_${crypto.randomBytes(6).toString('hex')}`;
    const initialMsgId = `msg_${crypto.randomBytes(6).toString('hex')}`;

    const attachments = this.validateAndStoreAttachments({
      uid: user.uid,
      ticketId,
      messageId: initialMsgId,
      rawAttachments: input.attachments,
      nowMs,
      ip
    });

    const ticket: SupportTicketRecord = {
      ticketId,
      uid: user.uid,
      userEmailRedacted: redactEmail(user.email),
      subject,
      category,
      description,
      priority,
      status: 'open',
      escalated,
      escalationReason,
      assignedStaffUid: null,
      assignedStaffLabel: null,
      languageCode: langInfo.languageCode,
      source: input.source ?? 'ticket_form',
      lastMessagePreview: description.slice(0, 140),
      lastMessageAt: nowIso,
      unreadForUserCount: 0,
      unreadForStaffCount: 1,
      satisfactionRating: null,
      createdAt: nowIso,
      updatedAt: nowIso,
      resolvedAt: null,
      closedAt: null,
      retentionExpiresAt
    };

    this.store.saveTicket(ticket);
    const firstMsg: SupportMessageRecord = {
      messageId: initialMsgId,
      ticketId,
      senderType: 'user',
      senderUidMasked: maskUid(user.uid),
      senderDisplayLabel: 'You',
      isAutomatedAi: false,
      body: description,
      attachments,
      readByUserAt: nowIso,
      readByStaffAt: null,
      createdAt: nowIso
    };
    this.store.appendMessage(firstMsg);

    this.store.appendActivity({
      id: `act_${crypto.randomBytes(5).toString('hex')}`,
      ticketId,
      actorType: 'user',
      actorUidMasked: maskUid(user.uid),
      action: escalated ? 'TICKET_CREATED_ESCALATED' : 'TICKET_CREATED',
      details: `priority=${priority} category=${category}${escalationReason ? ` escalation=${escalationReason}` : ''}`,
      timestamp: nowIso
    });

    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: user.uid,
      actorRole: 'user',
      action: 'SUPPORT_TICKET_CREATED',
      targetType: 'support_ticket',
      targetId: ticketId,
      details: `category=${category} priority=${priority} escalated=${escalated}`
    });

    await this.notificationService.dispatchToUser(
      {
        uid: user.uid,
        eventKey: `support_ticket_created:${ticketId}`,
        category: 'system',
        severity: priority === 'urgent' ? 'warning' : 'info',
        localizedKey: 'support.ticket_created',
        localizedParams: { ticketId, subject, priority },
        actionRoute: 'help_support',
        resourceId: ticketId
      },
      nowMs
    );

    return {
      ticket,
      messages: [firstMsg],
      activity: this.store.listActivity(ticketId)
    };
  }

  listUserTickets(uid: string): SupportTicketRecord[] {
    return this.store.listTickets(uid);
  }

  getUserTicketDetail(
    user: AuthenticatedUser,
    ticketId: string,
    ip?: string,
    nowMs = Date.now()
  ): SupportTicketDetailForUserDto {
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }
    if (ticket.uid !== user.uid) {
      this.securityService?.store.appendSecurityEvent({
        type: 'unauthorized_admin_access',
        severity: 'high',
        uid: user.uid,
        endpoint: `/api/v1/support/tickets/${ticketId}`,
        summary: `Blocked cross-user access attempt to ticket ${ticketId} from ${maskUid(user.uid)} (ip=${ip ?? 'unknown'})`,
        timestamp: new Date(nowMs).toISOString()
      });
      throw new AppHttpError(403, 'TICKET_ACCESS_DENIED', 'You can only view your own support tickets.');
    }

    const marked = this.store.markMessagesReadByUser(ticketId, new Date(nowMs).toISOString());
    let freshTicket = ticket;
    if (marked > 0 && ticket.unreadForUserCount > 0) {
      freshTicket = this.store.saveTicket({
        ...ticket,
        unreadForUserCount: 0
      });
    }

    return {
      ticket: freshTicket,
      messages: this.store.listMessages(ticketId),
      activity: this.store.listActivity(ticketId)
    };
  }

  async postUserMessage(
    user: AuthenticatedUser,
    ticketId: string,
    rawBody: string,
    rawAttachments?: RawSupportAttachmentInput[],
    ip?: string,
    nowMs = Date.now()
  ): Promise<SupportTicketDetailForUserDto> {
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }
    if (ticket.uid !== user.uid) {
      throw new AppHttpError(403, 'TICKET_ACCESS_DENIED', 'You cannot message another user’s support ticket.');
    }
    if (ticket.status === 'closed') {
      throw new AppHttpError(409, 'TICKET_CLOSED', 'Closed tickets cannot receive new messages; please open a new ticket.');
    }

    const body = scrubSensitiveText(rawBody ?? '').sanitized;
    if (body.length < 2 && (!rawAttachments || rawAttachments.length === 0)) {
      throw new AppHttpError(400, 'EMPTY_MESSAGE', 'Please enter a reply or attach a valid file.');
    }

    const nowIso = new Date(nowMs).toISOString();
    const messageId = `msg_${crypto.randomBytes(6).toString('hex')}`;
    const attachments = this.validateAndStoreAttachments({
      uid: user.uid,
      ticketId,
      messageId,
      rawAttachments,
      nowMs,
      ip
    });

    const msg: SupportMessageRecord = {
      messageId,
      ticketId,
      senderType: 'user',
      senderUidMasked: maskUid(user.uid),
      senderDisplayLabel: 'You',
      isAutomatedAi: false,
      body: body || '[Attachment uploaded]',
      attachments,
      readByUserAt: nowIso,
      readByStaffAt: null,
      createdAt: nowIso
    };
    this.store.appendMessage(msg);

    const nextStatus: SupportTicketStatus =
      ticket.status === 'waiting_for_user' ? 'open' : ticket.status;
    const updatedTicket = this.store.saveTicket({
      ...ticket,
      status: nextStatus,
      lastMessagePreview: msg.body.slice(0, 140),
      lastMessageAt: nowIso,
      unreadForStaffCount: ticket.unreadForStaffCount + 1,
      updatedAt: nowIso
    });

    this.store.appendActivity({
      id: `act_${crypto.randomBytes(5).toString('hex')}`,
      ticketId,
      actorType: 'user',
      actorUidMasked: maskUid(user.uid),
      action: 'USER_MESSAGE_ADDED',
      details: `attachments=${attachments.length}`,
      timestamp: nowIso
    });

    return {
      ticket: updatedTicket,
      messages: this.store.listMessages(ticketId),
      activity: this.store.listActivity(ticketId)
    };
  }

  getAuthorizedAttachmentForDownload(
    actor: AuthenticatedUser,
    attachmentId: string,
    isStaffAdminSession: boolean
  ): SupportAttachmentRecord {
    const att = this.store.getAttachment(attachmentId);
    if (!att) {
      throw new AppHttpError(404, 'ATTACHMENT_NOT_FOUND', 'Support attachment not found or expired.');
    }
    if (att.uid !== actor.uid && !isStaffAdminSession) {
      throw new AppHttpError(403, 'ATTACHMENT_ACCESS_DENIED', 'You are not authorized to download this attachment.');
    }
    return att;
  }

  async askSupportAssistant(
    user: AuthenticatedUser,
    input: {
      question: string;
      languageCode?: string;
    }
  ): Promise<AiSupportAssistantResponseDto> {
    const cleaned = scrubSensitiveText(input.question ?? '').sanitized.slice(0, 1000);
    if (cleaned.length < 3) {
      throw new AppHttpError(400, 'INVALID_QUESTION', 'Please enter a support question.');
    }

    const langInfo = this.resolveLanguage(input.languageCode);
    const suggestedArticles = suggestHelpArticlesForText(
      cleaned,
      langInfo.languageCode,
      langInfo.fallbackLanguage,
      3
    );

    const lower = cleaned.toLowerCase();
    let suggestedEscalationReason: SupportEscalationReason | null = null;
    if (/hack|unauthorized|stolen|breach|security|suspicious|হ্যাক|নিরাপত্তা|اختراق/.test(lower)) {
      suggestedEscalationReason = 'account_security_incident';
    } else if (/payment|charged|refund|dispute|transaction|billing|পেমেন্ট|টাকা|রিফান্ড|دفع/.test(lower)) {
      suggestedEscalationReason = 'verified_payment_dispute';
    } else if (/cannot login|locked|suspended|signin|login fail|লগইন|সাসপেন্ড|تسجيل/.test(lower)) {
      suggestedEscalationReason = 'account_access_problem';
    } else if (/outage|all broken|every studio down|crash all|সার্ভার বন্ধ/.test(lower)) {
      suggestedEscalationReason = 'major_app_outage';
    }
    const escalationRecommended =
      suggestedEscalationReason !== null ||
      /human|agent|representative|staff|escalate|মানুষ|সাপোর্ট/.test(lower);

    // Inspect ONLY caller's own plan & open ticket count (strict tenant isolation, read-only)
    const { subscription, credits } = await this.subscriptionService.ensureInitializedUser(user.uid);
    const ownTicketsCount = this.store.listTickets(user.uid).length;

    const contextSummary = suggestedArticles
      .map((a) => `- [${a.categoryTitle}] ${a.title}: ${a.body}`)
      .join('\n');

    let providerUsed: string | null = null;
    let aiGeneratedAnswer: string | null = null;

    const configuredProvider = this.providers.find((p) => p.isConfigured());
    if (configuredProvider) {
      try {
        const modelId = configuredProvider.getSupportedModels()[0]?.id ?? 'gemini-2.5-flash';
        const res = await configuredProvider.generateChatCompletion({
          modelId,
          userMessage: cleaned,
          context: [],
          timeoutMs: this.env.requestTimeoutMs ?? 15_000,
          systemPrompt: [
            'You are the Automated AI Support Assistant for AI Super Hub.',
            'STRICT RULES:',
            '1. Rely ONLY on verified Help Center documentation below and the user’s own read-only status.',
            '2. NEVER invent payment confirmations, fake transactions, or change account balances.',
            '3. NEVER claim human response time SLAs or claim to be a human agent.',
            '4. If the question involves account security, verified payment disputes, suspensions, or unresolved crashes, recommend escalating to a human support ticket.',
            `5. Respond in language code: ${langInfo.languageCode}.`,
            `Caller read-only summary: currentPlan=${subscription.planId}, creditBalance=${credits.totalRemaining}, existingSupportTickets=${ownTicketsCount}.`,
            'Help Center References:',
            contextSummary
          ].join('\n')
        });
        if (res.text?.trim()) {
          aiGeneratedAnswer = res.text.trim();
          providerUsed = configuredProvider.providerId;
        }
      } catch {
        // Gracefully fall back to Help Center grounded deterministic answer
      }
    }

    if (!aiGeneratedAnswer) {
      if (langInfo.languageCode === 'bn') {
        const articleBullets = suggestedArticles
          .map((a) => `• ${a.title}: ${a.summary}`)
          .join('\n');
        aiGeneratedAnswer = [
          `[স্বয়ংক্রিয় AI সহায়ক — মানব এজেন্ট নয়]`,
          `আপনার অ্যাকাউন্টের বর্তমান প্ল্যান: ${subscription.planId} (ব্যালেন্স: ${credits.totalRemaining} ক্রেডিট, খোলা/মোট টিকিট: ${ownTicketsCount})।`,
          articleBullets ? `প্রাসঙ্গিক হেল্প সেন্টার নির্দেশিকা:\n${articleBullets}` : '',
          escalationRecommended
            ? 'নিরাপত্তা, পেমেন্ট বা অ্যাকাউন্ট প্রবেশের জটিল সমস্যার জন্য অনুগ্রহ করে "Escalate to Human Support" ব্যবহার করে একটি সাপোর্ট টিকিট তৈরি করুন।'
            : 'এতে সমাধান না হলে যেকোনো সময় মানব সাপোর্ট টিমের জন্য টিকিট খুলতে পারেন।'
        ]
          .filter(Boolean)
          .join('\n\n');
      } else {
        const articleBullets = suggestedArticles
          .map((a) => `• ${a.title}: ${a.summary}`)
          .join('\n');
        aiGeneratedAnswer = [
          `[Automated AI Support Assistant — Not a Human Agent]`,
          `Your read-only account summary: Plan=${subscription.planId}, Balance=${credits.totalRemaining} credits, Support Tickets=${ownTicketsCount}.`,
          articleBullets ? `Relevant Help Center Guides:\n${articleBullets}` : '',
          escalationRecommended
            ? 'Because this looks like a sensitive account, payment, or unresolved issue, please escalate to the Human Support Ticket queue so an authorized team member can review your ticket.'
            : 'If this does not solve your issue, you can open or escalate a ticket for human review.'
        ]
          .filter(Boolean)
          .join('\n\n');
      }
    }

    return {
      isAutomatedAi: true,
      automatedLabel:
        langInfo.languageCode === 'bn'
          ? 'স্বয়ংক্রিয় AI সাপোর্ট সহায়ক (মানব এজেন্ট নয়)'
          : 'Automated AI Support Assistant (Not a human agent)',
      providerUsed,
      languageCode: langInfo.languageCode,
      isFallbackLanguage: langInfo.isFallbackLanguage,
      answer: aiGeneratedAnswer,
      suggestedArticles,
      escalationRecommended,
      suggestedEscalationReason,
      disclaimer:
        langInfo.languageCode === 'bn'
          ? 'AI সহায়ক কখনো পেমেন্ট নিশ্চিত করে না বা ক্রেডিট ব্যালেন্স পরিবর্তন করে না।'
          : 'Automated AI responses cannot confirm payments, alter credit balances, or access other users’ data.'
    };
  }

  async submitBugReport(
    user: AuthenticatedUser,
    input: {
      category: string;
      title: string;
      description: string;
      userConsentDiagnostics: boolean;
      diagnostics?: Partial<BugReportDiagnostics>;
      createTicket?: boolean;
      languageCode?: string;
    },
    ip?: string,
    nowMs = Date.now()
  ): Promise<{ report: BugReportRecord; linkedTicket: SupportTicketRecord | null }> {
    const allowed = this.store.checkAndRecordRateWindow(`bug:${user.uid}`, 6, 60_000, nowMs);
    if (!allowed) {
      throw new AppHttpError(429, 'BUG_REPORT_RATE_LIMITED', 'Too many bug reports submitted. Please wait briefly.');
    }

    const category = ALLOWED_BUG_CATEGORIES.has(input.category as BugReportCategory)
      ? (input.category as BugReportCategory)
      : 'other_technical';

    const titleScrub = scrubSensitiveText(input.title ?? '');
    const descScrub = scrubSensitiveText(input.description ?? '');
    if (titleScrub.sanitized.length < 4 || descScrub.sanitized.length < 10) {
      throw new AppHttpError(400, 'INVALID_BUG_REPORT', 'Bug report title and description are required.');
    }

    let safeDiagnostics: BugReportDiagnostics | null = null;
    if (input.userConsentDiagnostics && input.diagnostics) {
      safeDiagnostics = {
        appVersion: sanitizeLogText(String(input.diagnostics.appVersion ?? '1.0')).slice(0, 32),
        deviceOs: sanitizeLogText(String(input.diagnostics.deviceOs ?? 'Android')).slice(0, 48),
        routeOrFeature: sanitizeLogText(String(input.diagnostics.routeOrFeature ?? 'unknown')).slice(0, 64),
        errorCode: input.diagnostics.errorCode ? sanitizeLogText(String(input.diagnostics.errorCode)).slice(0, 48) : null,
        languageCode: this.resolveLanguage(input.diagnostics.languageCode ?? input.languageCode).languageCode
      };
    }

    const reportId = `bug_${crypto.randomBytes(6).toString('hex')}`;
    const nowIso = new Date(nowMs).toISOString();
    const priority: SupportTicketPriority =
      category === 'app_crash' || category === 'payment_issue' || category === 'login_problem'
        ? 'high'
        : 'normal';

    let linkedTicket: SupportTicketRecord | null = null;
    if (input.createTicket) {
      const escalationReason: SupportEscalationReason | null =
        category === 'login_problem'
          ? 'account_access_problem'
          : category === 'payment_issue'
            ? 'verified_payment_dispute'
            : null;
      const ticketRes = await this.createTicket(
        user,
        {
          subject: `[Bug: ${category}] ${titleScrub.sanitized}`.slice(0, 140),
          category: category === 'payment_issue' ? 'payment_credit' : 'faq',
          description: descScrub.sanitized,
          priority,
          escalate: escalationReason !== null,
          escalationReason,
          languageCode: input.languageCode,
          source: 'bug_report'
        },
        ip,
        nowMs
      );
      linkedTicket = ticketRes.ticket;
    }

    const report: BugReportRecord = {
      reportId,
      uid: user.uid,
      category,
      title: titleScrub.sanitized.slice(0, 140),
      description: descScrub.sanitized,
      priority,
      linkedTicketId: linkedTicket?.ticketId ?? null,
      userConsentDiagnostics: Boolean(input.userConsentDiagnostics),
      diagnostics: safeDiagnostics,
      sensitiveDataStrippedCount: titleScrub.strippedCount + descScrub.strippedCount,
      status: linkedTicket ? 'linked_to_ticket' : 'received',
      createdAt: nowIso
    };
    this.store.saveBugReport(report);

    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: user.uid,
      actorRole: 'user',
      action: 'BUG_REPORT_SUBMITTED',
      targetType: 'bug_report',
      targetId: reportId,
      details: `category=${category} consentDiagnostics=${report.userConsentDiagnostics}`
    });

    return { report, linkedTicket };
  }

  listUserBugReports(uid: string): BugReportRecord[] {
    return this.store.listBugReports(uid);
  }

  async submitFeedback(
    user: AuthenticatedUser,
    input: {
      feedbackType: string;
      rating?: number | null;
      studioId?: string | null;
      ticketId?: string | null;
      comment?: string;
      languageCode?: string;
    },
    nowMs = Date.now()
  ): Promise<FeedbackSubmissionRecord> {
    const allowed = this.store.checkAndRecordRateWindow(`fb:${user.uid}`, 5, 60_000, nowMs);
    if (!allowed) {
      throw new AppHttpError(
        429,
        'FEEDBACK_RATE_LIMITED',
        'Too many feedback submissions in a short period. Please try again shortly.'
      );
    }

    const feedbackType: FeedbackType = ALLOWED_FEEDBACK_TYPES.has(input.feedbackType as FeedbackType)
      ? (input.feedbackType as FeedbackType)
      : 'general_feedback';

    let normalizedRating: number | null = null;
    if (input.rating !== undefined && input.rating !== null) {
      const r = Number(input.rating);
      if (!Number.isInteger(r) || r < 1 || r > 5) {
        throw new AppHttpError(400, 'INVALID_RATING', 'Rating must be an integer from 1 to 5.');
      }
      normalizedRating = r;
    } else if (feedbackType === 'studio_rating' || feedbackType === 'support_satisfaction') {
      throw new AppHttpError(400, 'RATING_REQUIRED', 'Please select a star rating from 1 to 5.');
    }

    const comment = scrubSensitiveText(input.comment ?? '').sanitized.slice(0, 1000);
    if (!comment && normalizedRating === null) {
      throw new AppHttpError(400, 'EMPTY_FEEDBACK', 'Please provide a rating or written feedback comment.');
    }

    const studioId = input.studioId ? sanitizeLogText(input.studioId).slice(0, 48) : null;
    let verifiedTicketId: string | null = null;
    if (input.ticketId) {
      const t = this.store.getTicket(input.ticketId.trim());
      if (!t || t.uid !== user.uid) {
        throw new AppHttpError(403, 'INVALID_FEEDBACK_TICKET', 'You can only rate your own support ticket.');
      }
      verifiedTicketId = t.ticketId;
      // Prevent duplicate satisfaction rating for the same ticket
      const alreadyRatedTicket = this.store
        .listFeedback(user.uid)
        .some((f) => f.feedbackType === 'support_satisfaction' && f.ticketId === verifiedTicketId);
      if (alreadyRatedTicket) {
        throw new AppHttpError(
          409,
          'DUPLICATE_TICKET_RATING',
          'You have already submitted a satisfaction rating for this support ticket.'
        );
      }
    }

    const dedupeHash = crypto
      .createHash('sha256')
      .update(`${user.uid}|${feedbackType}|${studioId ?? ''}|${comment.toLowerCase()}|${normalizedRating ?? ''}`)
      .digest('hex')
      .slice(0, 24);

    // Block identical duplicate spam within 5 minutes
    const duplicateRecent = this.store.listFeedback(user.uid).find((existing) => {
      const ageMs = nowMs - Date.parse(existing.createdAt);
      return existing.dedupeHash === dedupeHash && ageMs < 5 * 60_000;
    });
    if (duplicateRecent) {
      throw new AppHttpError(409, 'DUPLICATE_FEEDBACK_BLOCKED', 'Duplicate feedback submission detected.');
    }

    const langInfo = this.resolveLanguage(input.languageCode);
    const feedbackId = `fb_${crypto.randomBytes(6).toString('hex')}`;
    const nowIso = new Date(nowMs).toISOString();

    const record: FeedbackSubmissionRecord = {
      feedbackId,
      uid: user.uid,
      feedbackType,
      rating: normalizedRating,
      studioId,
      ticketId: verifiedTicketId,
      comment,
      languageCode: langInfo.languageCode,
      dedupeHash,
      createdAt: nowIso,
      reviewedByUidMasked: null,
      reviewedAt: null
    };
    this.store.saveFeedback(record);

    if (verifiedTicketId && normalizedRating !== null) {
      const ticket = this.store.getTicket(verifiedTicketId);
      if (ticket) {
        this.store.saveTicket({
          ...ticket,
          satisfactionRating: normalizedRating,
          updatedAt: nowIso
        });
      }
    }

    await this.notificationService.dispatchToUser(
      {
        uid: user.uid,
        eventKey: `support_feedback_ack:${feedbackId}`,
        category: 'system',
        severity: 'success',
        localizedKey: 'support.feedback_received',
        localizedParams: { feedbackId },
        actionRoute: 'help_support',
        resourceId: feedbackId
      },
      nowMs
    );

    return record;
  }

  listUserFeedback(uid: string): FeedbackSubmissionRecord[] {
    return this.store.listFeedback(uid);
  }

  // ---------- ADMIN / SUPPORT STAFF OPERATIONS ----------

  private assertStaffRole(actor: AuthenticatedUser, endpoint: string, ip?: string): string {
    if (actor.isDevBypass) {
      throw new AppHttpError(403, 'ADMIN_DEV_BYPASS_FORBIDDEN', 'Staff endpoints forbid dev auth bypass.');
    }
    if (this.securityService) {
      return this.securityService.requireRole(actor, 'support', endpoint, ip);
    }
    const isAdmin = this.adminStore.getOwnerCredential()?.ownerUid === actor.uid ||
      this.subscriptionService.isUserAdmin(actor);
    if (!isAdmin) {
      throw new AppHttpError(403, 'INSUFFICIENT_ROLE', 'Authorized support or admin role is required.');
    }
    return 'admin';
  }

  getAdminSupportOverview(actor: AuthenticatedUser, ip?: string): AdminSupportOverviewDto {
    this.assertStaffRole(actor, '/api/v1/admin/support/overview', ip);
    const tickets = this.store.listTickets();
    const feedback = this.store.listFeedback();
    const rated = feedback.filter((f) => f.rating !== null).map((f) => f.rating as number);
    const avgRating =
      rated.length > 0
        ? Math.round((rated.reduce((sum, r) => sum + r, 0) / rated.length) * 10) / 10
        : null;
    const channels = this.getChannelAvailability();

    return {
      totalTickets: tickets.length,
      openTickets: tickets.filter((t) => t.status === 'open').length,
      inProgressTickets: tickets.filter((t) => t.status === 'in_progress').length,
      waitingForUserTickets: tickets.filter((t) => t.status === 'waiting_for_user').length,
      resolvedTickets: tickets.filter((t) => t.status === 'resolved').length,
      closedTickets: tickets.filter((t) => t.status === 'closed').length,
      urgentEscalatedTickets: tickets.filter(
        (t) => (t.priority === 'urgent' || t.escalated) && t.status !== 'resolved' && t.status !== 'closed'
      ).length,
      totalBugReports: this.store.listBugReports().length,
      totalFeedbackItems: feedback.length,
      averageRating: avgRating,
      activeAttachmentsCount: this.store.countActiveAttachments(),
      humanSupportConfigured: channels.humanSupportConfigured,
      honestStaffNote: channels.honestStatusNote
    };
  }

  adminListTickets(
    actor: AuthenticatedUser,
    filters: {
      status?: string;
      category?: string;
      priority?: string;
      escalatedOnly?: boolean;
      query?: string;
    },
    ip?: string
  ): SupportTicketRecord[] {
    this.assertStaffRole(actor, '/api/v1/admin/support/tickets', ip);
    const q = (filters.query ?? '').normalize('NFC').toLowerCase().trim();
    return this.store.listTickets().filter((t) => {
      if (filters.status && t.status !== filters.status) return false;
      if (filters.category && t.category !== filters.category) return false;
      if (filters.priority && t.priority !== filters.priority) return false;
      if (filters.escalatedOnly && !t.escalated) return false;
      if (q) {
        const hay = `${t.ticketId} ${t.subject} ${t.description} ${t.category} ${maskUid(t.uid) ?? ''}`
          .normalize('NFC')
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }

  adminGetTicketDetail(
    actor: AuthenticatedUser,
    ticketId: string,
    ip?: string,
    nowMs = Date.now()
  ): SupportTicketDetailForStaffDto {
    this.assertStaffRole(actor, `/api/v1/admin/support/tickets/${ticketId}`, ip);
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }
    const marked = this.store.markMessagesReadByStaff(ticketId, new Date(nowMs).toISOString());
    let freshTicket = ticket;
    if (marked > 0 && ticket.unreadForStaffCount > 0) {
      freshTicket = this.store.saveTicket({ ...ticket, unreadForStaffCount: 0 });
    }
    return {
      ticket: freshTicket,
      messages: this.store.listMessages(ticketId),
      internalNotes: this.store.listInternalNotes(ticketId),
      activity: this.store.listActivity(ticketId)
    };
  }

  adminAssignTicket(
    actor: AuthenticatedUser,
    ticketId: string,
    assigneeUid?: string,
    ip?: string,
    nowMs = Date.now()
  ): SupportTicketRecord {
    const actorRole = this.assertStaffRole(actor, `/api/v1/admin/support/tickets/${ticketId}/assign`, ip);
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }

    const targetUid = (assigneeUid ?? '').trim() || actor.uid;
    if (targetUid !== actor.uid && this.securityService) {
      const targetAssigned = this.securityService.store.getRoleAssignment(targetUid);
      const isEnvAdmin =
        (this.env.subscription?.adminUids ?? []).includes(targetUid) ||
        this.adminStore.getOwnerCredential()?.ownerUid === targetUid;
      if (!targetAssigned && !isEnvAdmin) {
        throw new AppHttpError(
          400,
          'INVALID_STAFF_ASSIGNEE',
          'Tickets can only be assigned to verified staff users with support/admin/owner roles.'
        );
      }
    }

    const nowIso = new Date(nowMs).toISOString();
    const staffLabel = `Staff (${maskUid(targetUid) ?? 'verified'})`;
    const nextStatus = ticket.status === 'open' ? 'in_progress' : ticket.status;
    const updated = this.store.saveTicket({
      ...ticket,
      assignedStaffUid: targetUid,
      assignedStaffLabel: staffLabel,
      status: nextStatus,
      updatedAt: nowIso
    });

    this.store.appendActivity({
      id: `act_${crypto.randomBytes(5).toString('hex')}`,
      ticketId,
      actorType: 'support_staff',
      actorUidMasked: maskUid(actor.uid),
      action: 'TICKET_ASSIGNED',
      details: `assignedTo=${maskUid(targetUid)} role=${actorRole}`,
      timestamp: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SUPPORT_TICKET_ASSIGNED',
      targetType: 'support_ticket',
      targetId: ticketId,
      details: `assigned=${maskUid(targetUid)} role=${actorRole}`
    });

    return updated;
  }

  async adminReplyToTicket(
    actor: AuthenticatedUser,
    ticketId: string,
    input: {
      message: string;
      nextStatus?: SupportTicketStatus;
    },
    ip?: string,
    nowMs = Date.now()
  ): Promise<SupportTicketDetailForStaffDto> {
    const actorRole = this.assertStaffRole(actor, `/api/v1/admin/support/tickets/${ticketId}/reply`, ip);
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }

    const replyBody = scrubSensitiveText(input.message ?? '').sanitized;
    if (replyBody.length < 2) {
      throw new AppHttpError(400, 'EMPTY_REPLY', 'Support reply message is required.');
    }

    const nextStatus: SupportTicketStatus =
      input.nextStatus && ALLOWED_TICKET_STATUSES.has(input.nextStatus)
        ? input.nextStatus
        : ticket.status === 'open'
          ? 'waiting_for_user'
          : ticket.status;

    const nowIso = new Date(nowMs).toISOString();
    const messageId = `msg_${crypto.randomBytes(6).toString('hex')}`;
    const staffLabel = `Support Staff (${maskUid(actor.uid) ?? 'verified'})`;

    const msg: SupportMessageRecord = {
      messageId,
      ticketId,
      senderType: 'support_staff',
      senderUidMasked: maskUid(actor.uid),
      senderDisplayLabel: staffLabel,
      isAutomatedAi: false,
      body: replyBody,
      attachments: [],
      readByUserAt: null,
      readByStaffAt: nowIso,
      createdAt: nowIso
    };
    this.store.appendMessage(msg);

    const updatedTicket = this.store.saveTicket({
      ...ticket,
      status: nextStatus,
      assignedStaffUid: ticket.assignedStaffUid ?? actor.uid,
      assignedStaffLabel: ticket.assignedStaffLabel ?? staffLabel,
      lastMessagePreview: replyBody.slice(0, 140),
      lastMessageAt: nowIso,
      unreadForUserCount: ticket.unreadForUserCount + 1,
      updatedAt: nowIso,
      resolvedAt: nextStatus === 'resolved' ? nowIso : ticket.resolvedAt,
      closedAt: nextStatus === 'closed' ? nowIso : ticket.closedAt
    });

    this.store.appendActivity({
      id: `act_${crypto.randomBytes(5).toString('hex')}`,
      ticketId,
      actorType: 'support_staff',
      actorUidMasked: maskUid(actor.uid),
      action: 'STAFF_REPLIED',
      details: `status=${nextStatus}`,
      timestamp: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SUPPORT_TICKET_REPLIED',
      targetType: 'support_ticket',
      targetId: ticketId,
      details: `status=${nextStatus} role=${actorRole}`
    });

    await this.notificationService.dispatchToUser(
      {
        uid: ticket.uid,
        eventKey: `support_reply:${ticketId}:${messageId}`,
        category: 'system',
        severity: 'info',
        localizedKey: 'support.staff_reply',
        localizedParams: { ticketId, subject: ticket.subject },
        actionRoute: 'help_support',
        resourceId: ticketId
      },
      nowMs
    );

    return {
      ticket: updatedTicket,
      messages: this.store.listMessages(ticketId),
      internalNotes: this.store.listInternalNotes(ticketId),
      activity: this.store.listActivity(ticketId)
    };
  }

  async adminUpdateTicketStatus(
    actor: AuthenticatedUser,
    ticketId: string,
    input: {
      status: SupportTicketStatus;
      priority?: SupportTicketPriority;
      resolutionNote?: string;
    },
    ip?: string,
    nowMs = Date.now()
  ): Promise<SupportTicketRecord> {
    const actorRole = this.assertStaffRole(actor, `/api/v1/admin/support/tickets/${ticketId}/status`, ip);
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }
    if (!ALLOWED_TICKET_STATUSES.has(input.status)) {
      throw new AppHttpError(400, 'INVALID_TICKET_STATUS', 'Unsupported support ticket status.');
    }

    const nextPriority =
      input.priority && ALLOWED_PRIORITIES.has(input.priority) ? input.priority : ticket.priority;
    const nowIso = new Date(nowMs).toISOString();
    const updated = this.store.saveTicket({
      ...ticket,
      status: input.status,
      priority: nextPriority,
      updatedAt: nowIso,
      resolvedAt: input.status === 'resolved' ? nowIso : ticket.resolvedAt,
      closedAt: input.status === 'closed' ? nowIso : ticket.closedAt
    });

    this.store.appendActivity({
      id: `act_${crypto.randomBytes(5).toString('hex')}`,
      ticketId,
      actorType: 'support_staff',
      actorUidMasked: maskUid(actor.uid),
      action: 'STATUS_UPDATED',
      details: `status=${updated.status} priority=${updated.priority}${input.resolutionNote ? ` note=${scrubSensitiveText(input.resolutionNote).sanitized.slice(0, 120)}` : ''}`,
      timestamp: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SUPPORT_TICKET_STATUS_UPDATED',
      targetType: 'support_ticket',
      targetId: ticketId,
      details: `status=${updated.status} priority=${updated.priority} role=${actorRole}`
    });

    const isResolution = input.status === 'resolved' || input.status === 'closed';
    await this.notificationService.dispatchToUser(
      {
        uid: ticket.uid,
        eventKey: `support_status:${ticketId}:${updated.status}:${nowMs}`,
        category: 'system',
        severity: isResolution ? 'success' : 'info',
        localizedKey: isResolution ? 'support.ticket_resolved' : 'support.status_changed',
        localizedParams: { ticketId, subject: ticket.subject, status: updated.status },
        actionRoute: 'help_support',
        resourceId: ticketId
      },
      nowMs
    );

    return updated;
  }

  adminAddInternalNote(
    actor: AuthenticatedUser,
    ticketId: string,
    noteBody: string,
    ip?: string,
    nowMs = Date.now()
  ): SupportInternalNoteRecord {
    const actorRole = this.assertStaffRole(actor, `/api/v1/admin/support/tickets/${ticketId}/notes`, ip);
    const ticket = this.store.getTicket(ticketId);
    if (!ticket) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support ticket not found.');
    }
    const cleanBody = scrubSensitiveText(noteBody ?? '').sanitized;
    if (cleanBody.length < 2) {
      throw new AppHttpError(400, 'EMPTY_NOTE', 'Internal note text is required.');
    }

    const nowIso = new Date(nowMs).toISOString();
    const note: SupportInternalNoteRecord = {
      noteId: `note_${crypto.randomBytes(6).toString('hex')}`,
      ticketId,
      authorUidMasked: maskUid(actor.uid) ?? '***',
      authorRole: actorRole,
      body: cleanBody,
      createdAt: nowIso
    };
    this.store.appendInternalNote(note);

    this.store.appendActivity({
      id: `act_${crypto.randomBytes(5).toString('hex')}`,
      ticketId,
      actorType: 'support_staff',
      actorUidMasked: maskUid(actor.uid),
      action: 'INTERNAL_NOTE_ADDED',
      details: `Staff-only internal note recorded (hidden from end user)`,
      timestamp: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SUPPORT_INTERNAL_NOTE_ADDED',
      targetType: 'support_ticket',
      targetId: ticketId,
      details: `noteId=${note.noteId} role=${actorRole}`
    });

    return note;
  }

  adminListFeedback(actor: AuthenticatedUser, ip?: string): FeedbackSubmissionRecord[] {
    this.assertStaffRole(actor, '/api/v1/admin/support/feedback', ip);
    return this.store.listFeedback();
  }

  adminListBugReports(actor: AuthenticatedUser, ip?: string): BugReportRecord[] {
    this.assertStaffRole(actor, '/api/v1/admin/support/bug-reports', ip);
    return this.store.listBugReports();
  }

  adminPurgeExpiredAttachments(
    actor: AuthenticatedUser,
    ip?: string,
    nowMs = Date.now()
  ): { purgedCount: number; retentionDays: number } {
    this.assertStaffRole(actor, '/api/v1/admin/support/retention/purge', ip);
    const nowIso = new Date(nowMs).toISOString();
    const purgedCount = this.store.purgeExpiredAttachments(nowIso);
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SUPPORT_RETENTION_PURGE',
      targetType: 'support_attachments',
      targetId: 'expired',
      details: `purged=${purgedCount}`
    });
    return { purgedCount, retentionDays: ATTACHMENT_RETENTION_DAYS };
  }
}
