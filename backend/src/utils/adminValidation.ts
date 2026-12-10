import {
  ALL_MANAGED_PROVIDER_IDS,
  ALL_STUDIO_MODULE_IDS,
  type ManagedProviderId,
  type StudioModuleId,
  type SupportTicketStatus
} from '../types/admin.types.ts';
import type { PlanId, SubscriptionStatus } from '../types/subscription.types.ts';
import { AppHttpError } from './validation.ts';

function asObject(value: unknown, code = 'INVALID_REQUEST_BODY'): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) {
    throw new AppHttpError(400, code, 'Request body must be a JSON object.');
  }
  return value as Record<string, unknown>;
}

function asNonEmptyString(
  value: unknown,
  field: string,
  maxLen = 200,
  minLen = 1
): string {
  if (typeof value !== 'string') {
    throw new AppHttpError(400, 'INVALID_PARAMETER', `${field} must be a string.`);
  }
  const trimmed = value.trim();
  if (trimmed.length < minLen || trimmed.length > maxLen) {
    throw new AppHttpError(
      400,
      'INVALID_PARAMETER',
      `${field} must be between ${minLen} and ${maxLen} characters.`
    );
  }
  return trimmed;
}

function asOptionalString(value: unknown, field: string, maxLen = 500): string | undefined {
  if (value === undefined || value === null) return undefined;
  if (typeof value !== 'string') {
    throw new AppHttpError(400, 'INVALID_PARAMETER', `${field} must be a string.`);
  }
  const trimmed = value.trim();
  if (trimmed.length > maxLen) {
    throw new AppHttpError(400, 'INVALID_PARAMETER', `${field} exceeds ${maxLen} characters.`);
  }
  return trimmed;
}

function asOptionalBoolean(value: unknown, field: string): boolean | undefined {
  if (value === undefined) return undefined;
  if (typeof value !== 'boolean') {
    throw new AppHttpError(400, 'INVALID_PARAMETER', `${field} must be a boolean.`);
  }
  return value;
}

function asPositiveLimit(value: unknown, fallback = 50, max = 200): number {
  if (value === undefined || value === null || value === '') return fallback;
  const parsed = Number.parseInt(String(value), 10);
  if (!Number.isFinite(parsed) || parsed < 1 || parsed > max) {
    throw new AppHttpError(400, 'INVALID_PARAMETER', `limit must be between 1 and ${max}.`);
  }
  return parsed;
}

function assertSafeHttpUrl(urlValue: string, field: string): string {
  if (!urlValue) return '';
  let parsed: URL;
  try {
    parsed = new URL(urlValue);
  } catch {
    throw new AppHttpError(400, 'INVALID_URL', `${field} must be a valid HTTP/HTTPS URL.`);
  }
  if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
    throw new AppHttpError(400, 'INVALID_URL', `${field} must use https:// or http://.`);
  }
  return parsed.toString();
}

export function validateAdminPasscodeBody(body: unknown): { passcode: string } {
  const obj = asObject(body);
  const passcode = asNonEmptyString(obj.passcode, 'passcode', 128, 8);
  return { passcode };
}

export function validateUserStatusUpdateBody(body: unknown): {
  status: 'active' | 'suspended';
  reason: string;
} {
  const obj = asObject(body);
  const rawStatus = typeof obj.status === 'string' ? obj.status.trim().toLowerCase() : '';
  if (rawStatus !== 'active' && rawStatus !== 'suspended') {
    throw new AppHttpError(400, 'INVALID_STATUS', 'status must be active or suspended.');
  }
  const reason = asNonEmptyString(obj.reason, 'reason', 300, 3);
  return { status: rawStatus, reason };
}

export function validateSupportTicketCreateBody(body: unknown): {
  subject: string;
  category: string;
  message: string;
} {
  const obj = asObject(body);
  return {
    subject: asNonEmptyString(obj.subject, 'subject', 140, 3),
    category: asOptionalString(obj.category, 'category', 60) || 'account',
    message: asNonEmptyString(obj.message, 'message', 1500, 5)
  };
}

export function validateSupportTicketUpdateBody(body: unknown): {
  status: SupportTicketStatus;
  adminResponse?: string;
} {
  const obj = asObject(body);
  const raw = typeof obj.status === 'string' ? obj.status.trim().toLowerCase() : '';
  if (raw !== 'open' && raw !== 'in_progress' && raw !== 'resolved' && raw !== 'closed') {
    throw new AppHttpError(
      400,
      'INVALID_TICKET_STATUS',
      'status must be open, in_progress, resolved, or closed.'
    );
  }
  return {
    status: raw,
    adminResponse: asOptionalString(obj.adminResponse, 'adminResponse', 1200)
  };
}

export function validateProviderIdParam(raw: unknown): ManagedProviderId {
  const val = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
  if ((ALL_MANAGED_PROVIDER_IDS as readonly string[]).includes(val)) {
    return val as ManagedProviderId;
  }
  throw new AppHttpError(
    400,
    'INVALID_PROVIDER_ID',
    `providerId must be one of: ${ALL_MANAGED_PROVIDER_IDS.join(', ')}.`
  );
}

export function validateProviderUpdateBody(body: unknown): {
  enabled?: boolean;
  defaultModelId?: string;
  displayName?: string;
} {
  const obj = asObject(body);
  // Reject attempts to pass secrets from frontend UI into provider config
  if ('apiKey' in obj || 'secret' in obj || 'token' in obj) {
    throw new AppHttpError(
      400,
      'CLIENT_API_KEY_FORBIDDEN',
      'Provider API keys must only be set in server environment variables, never submitted by clients.'
    );
  }
  const enabled = asOptionalBoolean(obj.enabled, 'enabled');
  const defaultModelId = asOptionalString(obj.defaultModelId, 'defaultModelId', 120);
  const displayName = asOptionalString(obj.displayName, 'displayName', 80);
  if (enabled === undefined && defaultModelId === undefined && displayName === undefined) {
    throw new AppHttpError(400, 'EMPTY_UPDATE', 'Provide at least one provider setting to update.');
  }
  return { enabled, defaultModelId, displayName };
}

export function validateStudioModuleIdParam(raw: unknown): StudioModuleId {
  const val = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
  if ((ALL_STUDIO_MODULE_IDS as readonly string[]).includes(val)) {
    return val as StudioModuleId;
  }
  throw new AppHttpError(
    400,
    'INVALID_MODULE_ID',
    `moduleId must be one of: ${ALL_STUDIO_MODULE_IDS.join(', ')}.`
  );
}

export function validateStudioModuleUpdateBody(body: unknown): {
  enabled?: boolean;
  maintenanceMode?: boolean;
  maintenanceMessage?: string;
} {
  const obj = asObject(body);
  const enabled = asOptionalBoolean(obj.enabled, 'enabled');
  const maintenanceMode = asOptionalBoolean(obj.maintenanceMode, 'maintenanceMode');
  const maintenanceMessage = asOptionalString(obj.maintenanceMessage, 'maintenanceMessage', 300);
  if (enabled === undefined && maintenanceMode === undefined && maintenanceMessage === undefined) {
    throw new AppHttpError(400, 'EMPTY_UPDATE', 'Provide enabled, maintenanceMode, or maintenanceMessage.');
  }
  return { enabled, maintenanceMode, maintenanceMessage };
}

function parseAnnouncementCategory(
  raw: unknown
): 'announcement' | 'maintenance' | 'subscription' | 'security' | 'system' {
  const val = typeof raw === 'string' ? raw.trim().toLowerCase() : 'announcement';
  if (
    val === 'announcement' ||
    val === 'maintenance' ||
    val === 'subscription' ||
    val === 'security' ||
    val === 'system'
  ) {
    return val;
  }
  throw new AppHttpError(
    400,
    'INVALID_ANNOUNCEMENT_CATEGORY',
    'category must be announcement, maintenance, subscription, security, or system.'
  );
}

function parseTargetAudience(raw: unknown): 'all' | 'free' | 'basic' | 'premium' {
  const val = typeof raw === 'string' ? raw.trim().toLowerCase() : 'all';
  if (val === 'all' || val === 'free' || val === 'basic' || val === 'premium') {
    return val;
  }
  throw new AppHttpError(
    400,
    'INVALID_TARGET_AUDIENCE',
    'targetAudience must be all, free, basic, or premium.'
  );
}

export function validateAnnouncementBody(body: unknown): {
  title: string;
  body: string;
  severity: 'info' | 'warning' | 'critical';
  category: 'announcement' | 'maintenance' | 'subscription' | 'security' | 'system';
  targetAudience: 'all' | 'free' | 'basic' | 'premium';
  scheduledAt: string | null;
  publish: boolean;
  previewConfirmed: boolean;
} {
  const obj = asObject(body);
  const title = asNonEmptyString(obj.title, 'title', 140, 3);
  const message = asNonEmptyString(obj.body, 'body', 1500, 3);
  const rawSeverity = typeof obj.severity === 'string' ? obj.severity.trim().toLowerCase() : 'info';
  if (rawSeverity !== 'info' && rawSeverity !== 'warning' && rawSeverity !== 'critical') {
    throw new AppHttpError(400, 'INVALID_SEVERITY', 'severity must be info, warning, or critical.');
  }
  const category = parseAnnouncementCategory(obj.category);
  const targetAudience = parseTargetAudience(obj.targetAudience);
  const rawScheduled = asOptionalString(obj.scheduledAt, 'scheduledAt', 60) || null;
  if (rawScheduled && !Number.isFinite(Date.parse(rawScheduled))) {
    throw new AppHttpError(400, 'INVALID_DATE', 'scheduledAt must be a valid ISO timestamp.');
  }
  const publish = asOptionalBoolean(obj.publish, 'publish') ?? false;
  const previewConfirmed = asOptionalBoolean(obj.previewConfirmed, 'previewConfirmed') ?? false;
  return {
    title,
    body: message,
    severity: rawSeverity,
    category,
    targetAudience,
    scheduledAt: rawScheduled,
    publish,
    previewConfirmed
  };
}

export function validateAnnouncementEditBody(body: unknown): {
  title?: string;
  body?: string;
  severity?: 'info' | 'warning' | 'critical';
  category?: 'announcement' | 'maintenance' | 'subscription' | 'security' | 'system';
  targetAudience?: 'all' | 'free' | 'basic' | 'premium';
  scheduledAt?: string | null;
} {
  const obj = asObject(body);
  const title = obj.title !== undefined ? asNonEmptyString(obj.title, 'title', 140, 3) : undefined;
  const message = obj.body !== undefined ? asNonEmptyString(obj.body, 'body', 1500, 3) : undefined;
  let severity: 'info' | 'warning' | 'critical' | undefined;
  if (obj.severity !== undefined) {
    const rawSeverity = typeof obj.severity === 'string' ? obj.severity.trim().toLowerCase() : '';
    if (rawSeverity !== 'info' && rawSeverity !== 'warning' && rawSeverity !== 'critical') {
      throw new AppHttpError(400, 'INVALID_SEVERITY', 'severity must be info, warning, or critical.');
    }
    severity = rawSeverity;
  }
  const category = obj.category !== undefined ? parseAnnouncementCategory(obj.category) : undefined;
  const targetAudience =
    obj.targetAudience !== undefined ? parseTargetAudience(obj.targetAudience) : undefined;
  let scheduledAt: string | null | undefined;
  if (obj.scheduledAt !== undefined) {
    if (obj.scheduledAt === null || obj.scheduledAt === '') {
      scheduledAt = null;
    } else {
      const raw = asNonEmptyString(obj.scheduledAt, 'scheduledAt', 60, 4);
      if (!Number.isFinite(Date.parse(raw))) {
        throw new AppHttpError(400, 'INVALID_DATE', 'scheduledAt must be a valid ISO timestamp.');
      }
      scheduledAt = raw;
    }
  }
  if (
    title === undefined &&
    message === undefined &&
    severity === undefined &&
    category === undefined &&
    targetAudience === undefined &&
    scheduledAt === undefined
  ) {
    throw new AppHttpError(400, 'EMPTY_UPDATE', 'Provide at least one announcement field to update.');
  }
  return { title, body: message, severity, category, targetAudience, scheduledAt };
}

export function validateAnnouncementPublishBody(body: unknown): {
  status: 'draft' | 'scheduled' | 'published' | 'cancelled';
  previewConfirmed: boolean;
  scheduledAt?: string | null;
} {
  const obj = asObject(body);
  const rawStatus = typeof obj.status === 'string' ? obj.status.trim().toLowerCase() : '';
  if (
    rawStatus !== 'draft' &&
    rawStatus !== 'scheduled' &&
    rawStatus !== 'published' &&
    rawStatus !== 'cancelled'
  ) {
    throw new AppHttpError(
      400,
      'INVALID_STATUS',
      'status must be draft, scheduled, published, or cancelled.'
    );
  }
  let scheduledAt: string | null | undefined;
  if (obj.scheduledAt !== undefined && obj.scheduledAt !== null && obj.scheduledAt !== '') {
    const raw = asNonEmptyString(obj.scheduledAt, 'scheduledAt', 60, 4);
    if (!Number.isFinite(Date.parse(raw))) {
      throw new AppHttpError(400, 'INVALID_DATE', 'scheduledAt must be a valid ISO timestamp.');
    }
    scheduledAt = raw;
  }
  return {
    status: rawStatus,
    previewConfirmed: asOptionalBoolean(obj.previewConfirmed, 'previewConfirmed') ?? false,
    scheduledAt
  };
}

export function validateMaintenanceNoticeBody(body: unknown): {
  enabled: boolean;
  title: string;
  message: string;
  estimatedEndAt: string | null;
} {
  const obj = asObject(body);
  const enabled = asOptionalBoolean(obj.enabled, 'enabled');
  if (enabled === undefined) {
    throw new AppHttpError(400, 'INVALID_PARAMETER', 'enabled must be a boolean.');
  }
  const title = asNonEmptyString(obj.title, 'title', 140, 2);
  const message = asNonEmptyString(obj.message, 'message', 1000, 2);
  const rawEnd = asOptionalString(obj.estimatedEndAt, 'estimatedEndAt', 60) || null;
  if (rawEnd && !Number.isFinite(Date.parse(rawEnd))) {
    throw new AppHttpError(400, 'INVALID_DATE', 'estimatedEndAt must be a valid ISO timestamp.');
  }
  return { enabled, title, message, estimatedEndAt: rawEnd };
}

export function validateFaqBody(body: unknown): {
  id?: string;
  question: string;
  answer: string;
  category: string;
  published: boolean;
} {
  const obj = asObject(body);
  return {
    id: asOptionalString(obj.id, 'id', 80),
    question: asNonEmptyString(obj.question, 'question', 300, 3),
    answer: asNonEmptyString(obj.answer, 'answer', 2000, 3),
    category: asOptionalString(obj.category, 'category', 60) || 'general',
    published: asOptionalBoolean(obj.published, 'published') ?? true
  };
}

export function validateHelpArticleBody(body: unknown): {
  id?: string;
  title: string;
  category: string;
  summary: string;
  published: boolean;
} {
  const obj = asObject(body);
  return {
    id: asOptionalString(obj.id, 'id', 80),
    title: asNonEmptyString(obj.title, 'title', 160, 3),
    category: asOptionalString(obj.category, 'category', 60) || 'getting_started',
    summary: asNonEmptyString(obj.summary, 'summary', 2000, 3),
    published: asOptionalBoolean(obj.published, 'published') ?? true
  };
}

export function validateLegalLinksBody(body: unknown): {
  termsUrl?: string;
  privacyPolicyUrl?: string;
  supportEmail?: string;
} {
  const obj = asObject(body);
  const termsUrlRaw = asOptionalString(obj.termsUrl, 'termsUrl', 300);
  const privacyRaw = asOptionalString(obj.privacyPolicyUrl, 'privacyPolicyUrl', 300);
  const supportEmail = asOptionalString(obj.supportEmail, 'supportEmail', 120);
  if (supportEmail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(supportEmail)) {
    throw new AppHttpError(400, 'INVALID_EMAIL', 'supportEmail must be a valid email address.');
  }
  return {
    termsUrl: termsUrlRaw !== undefined ? assertSafeHttpUrl(termsUrlRaw, 'termsUrl') : undefined,
    privacyPolicyUrl:
      privacyRaw !== undefined ? assertSafeHttpUrl(privacyRaw, 'privacyPolicyUrl') : undefined,
    supportEmail
  };
}

export function validateNotificationCreateBody(body: unknown): {
  title: string;
  message: string;
  targetSegment: 'all' | 'free' | 'paid';
  active: boolean;
} {
  const obj = asObject(body);
  const seg =
    typeof obj.targetSegment === 'string' ? obj.targetSegment.trim().toLowerCase() : 'all';
  if (seg !== 'all' && seg !== 'free' && seg !== 'paid') {
    throw new AppHttpError(400, 'INVALID_SEGMENT', 'targetSegment must be all, free, or paid.');
  }
  return {
    title: asNonEmptyString(obj.title, 'title', 140, 2),
    message: asNonEmptyString(obj.message, 'message', 1000, 2),
    targetSegment: seg,
    active: asOptionalBoolean(obj.active, 'active') ?? true
  };
}

export function validateAdminSettingsUpdateBody(body: unknown): Partial<{
  appName: string;
  tagline: string;
  defaultLanguage: string;
  enabledLanguages: string[];
  globalMaintenanceMode: boolean;
  maintenanceBanner: string;
  notificationsEnabled: boolean;
  requirePreviewBeforeAnnouncementPublish: boolean;
  privacyRetentionDays: number;
  sessionTtlMinutes: number;
}> {
  const obj = asObject(body);
  const out: Partial<{
    appName: string;
    tagline: string;
    defaultLanguage: string;
    enabledLanguages: string[];
    globalMaintenanceMode: boolean;
    maintenanceBanner: string;
    notificationsEnabled: boolean;
    requirePreviewBeforeAnnouncementPublish: boolean;
    privacyRetentionDays: number;
    sessionTtlMinutes: number;
  }> = {};

  if (obj.appName !== undefined) out.appName = asNonEmptyString(obj.appName, 'appName', 60, 2);
  if (obj.tagline !== undefined) out.tagline = asNonEmptyString(obj.tagline, 'tagline', 140, 2);
  if (obj.defaultLanguage !== undefined) {
    out.defaultLanguage = asNonEmptyString(obj.defaultLanguage, 'defaultLanguage', 16, 2);
  }
  if (obj.enabledLanguages !== undefined) {
    if (!Array.isArray(obj.enabledLanguages) || obj.enabledLanguages.length === 0) {
      throw new AppHttpError(
        400,
        'INVALID_LANGUAGES',
        'enabledLanguages must be a non-empty array of language codes.'
      );
    }
    out.enabledLanguages = obj.enabledLanguages
      .map((item) => asNonEmptyString(item, 'enabledLanguages[]', 16, 2))
      .slice(0, 40);
  }
  if (obj.globalMaintenanceMode !== undefined) {
    out.globalMaintenanceMode = asOptionalBoolean(obj.globalMaintenanceMode, 'globalMaintenanceMode');
  }
  if (obj.maintenanceBanner !== undefined) {
    out.maintenanceBanner = asNonEmptyString(obj.maintenanceBanner, 'maintenanceBanner', 300, 0);
  }
  if (obj.notificationsEnabled !== undefined) {
    out.notificationsEnabled = asOptionalBoolean(obj.notificationsEnabled, 'notificationsEnabled');
  }
  if (obj.requirePreviewBeforeAnnouncementPublish !== undefined) {
    out.requirePreviewBeforeAnnouncementPublish = asOptionalBoolean(
      obj.requirePreviewBeforeAnnouncementPublish,
      'requirePreviewBeforeAnnouncementPublish'
    );
  }
  if (obj.privacyRetentionDays !== undefined) {
    const days = Number(obj.privacyRetentionDays);
    if (!Number.isInteger(days) || days < 1 || days > 3650) {
      throw new AppHttpError(
        400,
        'INVALID_PARAMETER',
        'privacyRetentionDays must be an integer between 1 and 3650.'
      );
    }
    out.privacyRetentionDays = days;
  }
  if (obj.sessionTtlMinutes !== undefined) {
    const ttl = Number(obj.sessionTtlMinutes);
    if (!Number.isInteger(ttl) || ttl < 5 || ttl > 1440) {
      throw new AppHttpError(
        400,
        'INVALID_PARAMETER',
        'sessionTtlMinutes must be an integer between 5 and 1440.'
      );
    }
    out.sessionTtlMinutes = ttl;
  }

  return out;
}

export function validateAdminUserSubscriptionManageBody(body: unknown): {
  status?: SubscriptionStatus;
  expirationDate?: string | null;
  reason: string;
} {
  const obj = asObject(body);
  const reason = asNonEmptyString(obj.reason, 'reason', 300, 3);
  let status: SubscriptionStatus | undefined;
  if (obj.status !== undefined) {
    const raw = typeof obj.status === 'string' ? obj.status.trim().toLowerCase() : '';
    if (
      raw !== 'active' &&
      raw !== 'expired' &&
      raw !== 'cancelled' &&
      raw !== 'grace_period' &&
      raw !== 'pending_payment'
    ) {
      throw new AppHttpError(400, 'INVALID_SUBSCRIPTION_STATUS', 'Unsupported subscription status.');
    }
    status = raw;
  }
  let expirationDate: string | null | undefined;
  if (obj.expirationDate === null) {
    expirationDate = null;
  } else if (obj.expirationDate !== undefined) {
    const str = asNonEmptyString(obj.expirationDate, 'expirationDate', 60, 8);
    if (!Number.isFinite(Date.parse(str))) {
      throw new AppHttpError(400, 'INVALID_DATE', 'expirationDate must be a valid ISO timestamp.');
    }
    expirationDate = new Date(Date.parse(str)).toISOString();
  }
  return { status, expirationDate, reason };
}

export function validateAnalyticsDateRangeQuery(query: Record<string, unknown>): {
  fromDate: string;
  toDate: string;
} {
  const now = new Date();
  const defaultTo = now.toISOString().slice(0, 10);
  const defaultFrom = new Date(now.getTime() - 6 * 86_400_000).toISOString().slice(0, 10);

  const rawFrom = typeof query.from === 'string' && query.from.trim() ? query.from.trim() : defaultFrom;
  const rawTo = typeof query.to === 'string' && query.to.trim() ? query.to.trim() : defaultTo;

  if (!/^\d{4}-\d{2}-\d{2}$/.test(rawFrom) || !/^\d{4}-\d{2}-\d{2}$/.test(rawTo)) {
    throw new AppHttpError(400, 'INVALID_DATE_RANGE', 'from and to must be formatted as YYYY-MM-DD.');
  }
  if (Date.parse(`${rawFrom}T00:00:00Z`) > Date.parse(`${rawTo}T23:59:59Z`)) {
    throw new AppHttpError(400, 'INVALID_DATE_RANGE', 'from date cannot be after to date.');
  }
  return { fromDate: rawFrom, toDate: rawTo };
}

export function validateUserSearchQuery(query: Record<string, unknown>): {
  query?: string;
  status?: 'active' | 'suspended';
  planId?: PlanId;
  limit: number;
} {
  const q = typeof query.q === 'string' ? query.q.trim() : undefined;
  const rawStatus = typeof query.status === 'string' ? query.status.trim().toLowerCase() : '';
  const rawPlan = typeof query.planId === 'string' ? query.planId.trim().toLowerCase() : '';
  const status =
    rawStatus === 'active' || rawStatus === 'suspended' ? rawStatus : undefined;
  const planId =
    rawPlan === 'free' || rawPlan === 'basic' || rawPlan === 'premium' ? rawPlan : undefined;
  return {
    query: q,
    status,
    planId,
    limit: asPositiveLimit(query.limit, 50, 200)
  };
}

export function validateLogsQuery(query: Record<string, unknown>): {
  level?: 'info' | 'warn' | 'error' | 'security';
  limit: number;
} {
  const rawLevel = typeof query.level === 'string' ? query.level.trim().toLowerCase() : '';
  const level =
    rawLevel === 'info' || rawLevel === 'warn' || rawLevel === 'error' || rawLevel === 'security'
      ? rawLevel
      : undefined;
  return {
    level,
    limit: asPositiveLimit(query.limit, 60, 200)
  };
}
