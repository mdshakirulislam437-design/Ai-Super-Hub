import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import {
  ALL_MANAGED_PROVIDER_IDS,
  ALL_STUDIO_MODULE_IDS,
  type AdminActivityLogEntry,
  type AdminAppSettingsDto,
  type AdminSessionRecord,
  type CmsAnnouncementRecord,
  type CmsContentStateDto,
  type CmsFaqRecord,
  type CmsHelpArticleRecord,
  type CmsLegalLinksRecord,
  type CmsNotificationRecord,
  type ManagedProviderId,
  type ProviderAdminStateRecord,
  type SanitizedSystemLogEntry,
  type StudioModuleConfigDto,
  type StudioModuleId,
  type SupportRequestRecord,
  type TrackedUserRecord
} from '../types/admin.types.ts';

export interface OwnerCredentialHash {
  ownerUid: string;
  saltHex: string;
  derivedKeyHex: string;
  createdAt: string;
}

export interface DailyTelemetryCounter {
  date: string;
  totalRequests: number;
  aiRequests: number;
  failedRequests: number;
}

export function redactEmail(email?: string | null): string | null {
  if (!email) return null;
  const trimmed = email.trim();
  const atIndex = trimmed.indexOf('@');
  if (atIndex <= 0) return null;
  const local = trimmed.slice(0, atIndex);
  const domain = trimmed.slice(atIndex + 1);
  if (local.length <= 2) {
    return `${local[0]}***@${domain}`;
  }
  return `${local.slice(0, 2)}***${local.slice(-1)}@${domain}`;
}

export function maskUid(uid?: string | null): string | null {
  if (!uid) return null;
  const trimmed = uid.trim();
  if (trimmed.length <= 6) return '***';
  return `${trimmed.slice(0, 3)}***${trimmed.slice(-3)}`;
}

export function sanitizeLogText(input: string): string {
  return input
    .replace(/Bearer\s+[A-Za-z0-9._~+/-]+=*/gi, 'Bearer [REDACTED]')
    .replace(/\b(AIza[0-9A-Za-z_-]{16,}|sk-[A-Za-z0-9_-]{16,}|sk-ant-[A-Za-z0-9_-]{16,}|pplx-[A-Za-z0-9_-]{16,}|admin_sess_[A-Za-z0-9._-]+)\b/g, '[REDACTED_SECRET]')
    .replace(/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g, '[REDACTED_EMAIL]')
    .slice(0, 320);
}

const STUDIO_MODULE_LABELS: Record<StudioModuleId, string> = {
  ai_chat: 'AI Chat Studio',
  image_studio: 'AI Image Studio',
  advanced_image_studio: 'Advanced Image Studio',
  video_studio: 'AI Video & Edit Studio',
  voice_studio: 'AI Voice & Audio Studio',
  research_studio: 'Deep Research Studio',
  coding_studio: 'AI Coding Studio',
  translation_studio: 'AI Translation Studio',
  file_analysis_studio: 'File Analysis Studio',
  writing_studio: 'AI Writing Studio',
  study_studio: 'AI Study & Learning Studio',
  productivity_studio: 'AI Productivity Studio',
  workspace_projects: 'AI Workspace & Projects'
};

export function hashOwnerPasscode(passcode: string, saltHex?: string): {
  saltHex: string;
  derivedKeyHex: string;
} {
  const salt = saltHex ?? crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(passcode, salt, 64).toString('hex');
  return { saltHex: salt, derivedKeyHex: derived };
}

export function verifyOwnerPasscode(passcode: string, record: OwnerCredentialHash): boolean {
  const candidateHex = crypto.scryptSync(passcode, record.saltHex, 64).toString('hex');
  const a = Buffer.from(candidateHex, 'hex');
  const b = Buffer.from(record.derivedKeyHex, 'hex');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

export function timingSafeSecretCompare(provided: string, expected: string): boolean {
  const digestA = crypto.createHash('sha256').update(provided).digest();
  const digestB = crypto.createHash('sha256').update(expected).digest();
  return crypto.timingSafeEqual(digestA, digestB);
}

export class InMemoryAdminStore {
  private ownerCredential: OwnerCredentialHash | null = null;
  private readonly adminSessions = new Map<string, AdminSessionRecord>();
  private readonly trackedUsers = new Map<string, TrackedUserRecord>();
  private readonly supportRequests = new Map<string, SupportRequestRecord>();
  private readonly providerStates = new Map<ManagedProviderId, ProviderAdminStateRecord>();
  private readonly studioModules = new Map<StudioModuleId, StudioModuleConfigDto>();
  private readonly dailyTelemetry = new Map<string, DailyTelemetryCounter>();
  private readonly activityLogs: AdminActivityLogEntry[] = [];
  private readonly systemLogs: SanitizedSystemLogEntry[] = [];
  private cmsState: CmsContentStateDto;
  private appSettings: AdminAppSettingsDto;

  constructor(env: BackendEnvironment, providers: AIProvider[] = []) {
    const now = new Date().toISOString();

    for (const moduleId of ALL_STUDIO_MODULE_IDS) {
      this.studioModules.set(moduleId, {
        id: moduleId,
        name: STUDIO_MODULE_LABELS[moduleId],
        enabled: true,
        maintenanceMode: false,
        maintenanceMessage: '',
        updatedAt: now,
        updatedBy: 'system'
      });
    }

    const providerMap = new Map<string, AIProvider>();
    for (const p of providers) {
      providerMap.set(p.providerId, p);
    }

    const defaultProviderModels: Record<ManagedProviderId, { name: string; defaultModel: string; models: string[] }> = {
      gemini: {
        name: 'Google Gemini',
        defaultModel: 'gemini-2.5-flash',
        models: ['gemini-2.5-flash', 'gemini-2.5-pro']
      },
      openai: {
        name: 'OpenAI',
        defaultModel: 'gpt-4o-mini',
        models: ['gpt-4o-mini', 'gpt-4o', 'o3-mini']
      },
      claude: {
        name: 'Anthropic Claude',
        defaultModel: 'claude-sonnet-4-20250514',
        models: ['claude-sonnet-4-20250514', 'claude-3-5-haiku-latest']
      },
      deepseek: {
        name: 'DeepSeek',
        defaultModel: 'deepseek-chat',
        models: ['deepseek-chat', 'deepseek-reasoner']
      },
      perplexity: {
        name: 'Perplexity',
        defaultModel: 'sonar',
        models: ['sonar', 'sonar-pro']
      },
      other: {
        name: env.otherProvider.displayName || 'Other Compatible Provider',
        defaultModel: env.otherProvider.modelId || 'custom-compatible-model',
        models: [env.otherProvider.modelId || 'custom-compatible-model']
      }
    };

    for (const id of ALL_MANAGED_PROVIDER_IDS) {
      const adapter = providerMap.get(id);
      const adapterModels = adapter?.getSupportedModels().map((m) => m.id) ?? [];
      const fallback = defaultProviderModels[id];
      const availableModels = adapterModels.length > 0 ? adapterModels : fallback.models;
      this.providerStates.set(id, {
        providerId: id,
        displayName: adapter?.displayName ?? fallback.name,
        enabled: true,
        defaultModelId: availableModels[0] ?? fallback.defaultModel,
        availableModels,
        requestsCount: 0,
        failuresCount: 0,
        totalLatencyMs: 0,
        lastErrorCode: null,
        lastErrorAt: null,
        updatedAt: now
      });
    }

    this.cmsState = {
      announcements: [],
      maintenanceNotice: {
        enabled: false,
        title: 'Scheduled Maintenance',
        message: 'No active maintenance scheduled.',
        estimatedEndAt: null,
        updatedAt: now
      },
      helpArticles: [
        {
          id: 'help_getting_started',
          title: 'Getting Started with AI Super Hub',
          category: 'getting_started',
          summary:
            'Sign in with Google, choose your preferred AI Studio, and monitor your daily allowance and credits cleanly in Subscription & Credits.',
          published: true,
          updatedAt: now
        }
      ],
      faqs: [
        {
          id: 'faq_credits_policy',
          question: 'When are AI credits deducted?',
          answer:
            'Credits are deducted only after successful AI operations. Failed or cancelled requests are never billed.',
          category: 'billing',
          published: true,
          updatedAt: now
        }
      ],
      legalLinks: {
        termsUrl: '',
        privacyPolicyUrl: '',
        supportEmail: 'support@example.com',
        updatedAt: now
      },
      supportedLanguages: [
        { code: 'en', name: 'English', enabled: true },
        { code: 'bn', name: 'Bengali (Bangla)', enabled: true },
        { code: 'es', name: 'Spanish', enabled: true },
        { code: 'fr', name: 'French', enabled: true },
        { code: 'ar', name: 'Arabic', enabled: true }
      ],
      inAppNotifications: []
    };

    this.appSettings = {
      appName: 'AI Super Hub',
      tagline: 'Multi-studio AI Workspace, Study, Research & Productivity',
      defaultLanguage: 'en',
      enabledLanguages: ['en', 'bn', 'es', 'fr', 'ar'],
      globalMaintenanceMode: false,
      maintenanceBanner: '',
      notificationsEnabled: true,
      requirePreviewBeforeAnnouncementPublish: true,
      privacyRetentionDays: 90,
      sessionTtlMinutes: env.admin?.sessionTtlMinutes ?? 30,
      updatedAt: now,
      updatedBy: 'system'
    };
  }

  getOwnerCredential(): OwnerCredentialHash | null {
    return this.ownerCredential ? { ...this.ownerCredential } : null;
  }

  setOwnerCredential(cred: OwnerCredentialHash): OwnerCredentialHash {
    this.ownerCredential = { ...cred };
    return { ...this.ownerCredential };
  }

  saveAdminSession(session: AdminSessionRecord): AdminSessionRecord {
    this.adminSessions.set(session.sid, { ...session });
    return { ...session };
  }

  getAdminSession(sid: string): AdminSessionRecord | undefined {
    const found = this.adminSessions.get(sid);
    return found ? { ...found } : undefined;
  }

  revokeAdminSession(sid: string): boolean {
    const found = this.adminSessions.get(sid);
    if (!found) return false;
    found.revokedAt = new Date().toISOString();
    this.adminSessions.set(sid, found);
    return true;
  }

  countActiveSessions(nowMs = Date.now()): number {
    let count = 0;
    for (const s of this.adminSessions.values()) {
      if (!s.revokedAt && Date.parse(s.expiresAt) > nowMs) {
        count += 1;
      }
    }
    return count;
  }

  recordUserActivity(params: {
    uid: string;
    email?: string;
    endpoint: string;
    nowMs?: number;
  }): TrackedUserRecord {
    const nowIso = new Date(params.nowMs ?? Date.now()).toISOString();
    const existing = this.trackedUsers.get(params.uid);
    if (existing) {
      const updated: TrackedUserRecord = {
        ...existing,
        emailRedacted: existing.emailRedacted ?? redactEmail(params.email),
        requestCount: existing.requestCount + 1,
        lastEndpoint: params.endpoint,
        lastActiveAt: nowIso
      };
      this.trackedUsers.set(params.uid, updated);
      return { ...updated };
    }
    const created: TrackedUserRecord = {
      uid: params.uid,
      emailRedacted: redactEmail(params.email),
      status: 'active',
      suspensionReason: null,
      suspendedAt: null,
      suspendedBy: null,
      requestCount: 1,
      lastEndpoint: params.endpoint,
      createdAt: nowIso,
      lastActiveAt: nowIso
    };
    this.trackedUsers.set(params.uid, created);
    return { ...created };
  }

  getTrackedUser(uid: string): TrackedUserRecord | undefined {
    const found = this.trackedUsers.get(uid);
    return found ? { ...found } : undefined;
  }

  saveTrackedUser(user: TrackedUserRecord): TrackedUserRecord {
    const copy = { ...user };
    this.trackedUsers.set(user.uid, copy);
    return { ...copy };
  }

  listTrackedUsers(): TrackedUserRecord[] {
    return Array.from(this.trackedUsers.values()).map((u) => ({ ...u }));
  }

  isUserSuspended(uid: string): TrackedUserRecord | null {
    const found = this.trackedUsers.get(uid);
    if (found && found.status === 'suspended') {
      return { ...found };
    }
    return null;
  }

  createSupportRequest(ticket: SupportRequestRecord): SupportRequestRecord {
    const copy = { ...ticket };
    this.supportRequests.set(ticket.ticketId, copy);
    return { ...copy };
  }

  getSupportRequest(ticketId: string): SupportRequestRecord | undefined {
    const found = this.supportRequests.get(ticketId);
    return found ? { ...found } : undefined;
  }

  saveSupportRequest(ticket: SupportRequestRecord): SupportRequestRecord {
    const copy = { ...ticket };
    this.supportRequests.set(ticket.ticketId, copy);
    return { ...copy };
  }

  listSupportRequests(uid?: string): SupportRequestRecord[] {
    return Array.from(this.supportRequests.values())
      .filter((t) => !uid || t.uid === uid)
      .sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt))
      .map((t) => ({ ...t }));
  }

  listProviderStates(): ProviderAdminStateRecord[] {
    return ALL_MANAGED_PROVIDER_IDS.map((id) => {
      const p = this.providerStates.get(id)!;
      return { ...p, availableModels: [...p.availableModels] };
    });
  }

  getProviderState(id: ManagedProviderId): ProviderAdminStateRecord | undefined {
    const found = this.providerStates.get(id);
    return found ? { ...found, availableModels: [...found.availableModels] } : undefined;
  }

  saveProviderState(record: ProviderAdminStateRecord): ProviderAdminStateRecord {
    const copy = { ...record, availableModels: [...record.availableModels] };
    this.providerStates.set(record.providerId, copy);
    return { ...copy, availableModels: [...copy.availableModels] };
  }

  recordProviderCallMetric(params: {
    providerId: ManagedProviderId;
    latencyMs: number;
    succeeded: boolean;
    errorCode?: string;
    nowMs?: number;
  }): void {
    const state = this.providerStates.get(params.providerId);
    const nowIso = new Date(params.nowMs ?? Date.now()).toISOString();
    if (state) {
      state.requestsCount += 1;
      state.totalLatencyMs += Math.max(0, params.latencyMs);
      if (!params.succeeded) {
        state.failuresCount += 1;
        state.lastErrorCode = params.errorCode ?? 'PROVIDER_ERROR';
        state.lastErrorAt = nowIso;
      }
      state.updatedAt = nowIso;
    }
    this.incrementDailyTelemetry({
      date: nowIso.slice(0, 10),
      isAiRequest: true,
      isFailure: !params.succeeded
    });
  }

  incrementDailyTelemetry(params: {
    date?: string;
    isAiRequest?: boolean;
    isFailure?: boolean;
  }): void {
    const date = params.date ?? new Date().toISOString().slice(0, 10);
    const existing = this.dailyTelemetry.get(date) ?? {
      date,
      totalRequests: 0,
      aiRequests: 0,
      failedRequests: 0
    };
    existing.totalRequests += 1;
    if (params.isAiRequest) existing.aiRequests += 1;
    if (params.isFailure) existing.failedRequests += 1;
    this.dailyTelemetry.set(date, existing);
  }

  getDailyTelemetryRange(fromDate: string, toDate: string): DailyTelemetryCounter[] {
    const results: DailyTelemetryCounter[] = [];
    const startMs = Date.parse(`${fromDate}T00:00:00Z`);
    const endMs = Date.parse(`${toDate}T00:00:00Z`);
    for (let t = startMs; t <= endMs; t += 86_400_000) {
      const dateKey = new Date(t).toISOString().slice(0, 10);
      const found = this.dailyTelemetry.get(dateKey);
      results.push(
        found
          ? { ...found }
          : { date: dateKey, totalRequests: 0, aiRequests: 0, failedRequests: 0 }
      );
    }
    return results;
  }

  listStudioModules(): StudioModuleConfigDto[] {
    return ALL_STUDIO_MODULE_IDS.map((id) => ({ ...this.studioModules.get(id)! }));
  }

  getStudioModule(id: StudioModuleId): StudioModuleConfigDto | undefined {
    const found = this.studioModules.get(id);
    return found ? { ...found } : undefined;
  }

  saveStudioModule(cfg: StudioModuleConfigDto): StudioModuleConfigDto {
    const copy = { ...cfg };
    this.studioModules.set(cfg.id, copy);
    return { ...copy };
  }

  getCmsState(): CmsContentStateDto {
    return {
      announcements: this.cmsState.announcements.map((a) => ({ ...a })),
      maintenanceNotice: { ...this.cmsState.maintenanceNotice },
      helpArticles: this.cmsState.helpArticles.map((h) => ({ ...h })),
      faqs: this.cmsState.faqs.map((f) => ({ ...f })),
      legalLinks: { ...this.cmsState.legalLinks },
      supportedLanguages: this.cmsState.supportedLanguages.map((l) => ({ ...l })),
      inAppNotifications: this.cmsState.inAppNotifications.map((n) => ({ ...n }))
    };
  }

  saveAnnouncement(item: CmsAnnouncementRecord): CmsAnnouncementRecord {
    const idx = this.cmsState.announcements.findIndex((a) => a.id === item.id);
    const copy = { ...item };
    if (idx >= 0) {
      this.cmsState.announcements[idx] = copy;
    } else {
      this.cmsState.announcements.unshift(copy);
    }
    return { ...copy };
  }

  getAnnouncement(id: string): CmsAnnouncementRecord | undefined {
    const found = this.cmsState.announcements.find((a) => a.id === id);
    return found ? { ...found } : undefined;
  }

  setMaintenanceNotice(notice: CmsContentStateDto['maintenanceNotice']): CmsContentStateDto['maintenanceNotice'] {
    this.cmsState.maintenanceNotice = { ...notice };
    return { ...this.cmsState.maintenanceNotice };
  }

  upsertHelpArticle(article: CmsHelpArticleRecord): CmsHelpArticleRecord {
    const idx = this.cmsState.helpArticles.findIndex((a) => a.id === article.id);
    const copy = { ...article };
    if (idx >= 0) {
      this.cmsState.helpArticles[idx] = copy;
    } else {
      this.cmsState.helpArticles.unshift(copy);
    }
    return { ...copy };
  }

  upsertFaq(faq: CmsFaqRecord): CmsFaqRecord {
    const idx = this.cmsState.faqs.findIndex((f) => f.id === faq.id);
    const copy = { ...faq };
    if (idx >= 0) {
      this.cmsState.faqs[idx] = copy;
    } else {
      this.cmsState.faqs.unshift(copy);
    }
    return { ...copy };
  }

  updateLegalLinks(links: CmsLegalLinksRecord): CmsLegalLinksRecord {
    this.cmsState.legalLinks = { ...links };
    return { ...this.cmsState.legalLinks };
  }

  createNotification(item: CmsNotificationRecord): CmsNotificationRecord {
    const copy = { ...item };
    this.cmsState.inAppNotifications.unshift(copy);
    if (this.cmsState.inAppNotifications.length > 50) {
      this.cmsState.inAppNotifications.length = 50;
    }
    return { ...copy };
  }

  getAppSettings(): AdminAppSettingsDto {
    return {
      ...this.appSettings,
      enabledLanguages: [...this.appSettings.enabledLanguages]
    };
  }

  saveAppSettings(next: AdminAppSettingsDto): AdminAppSettingsDto {
    this.appSettings = {
      ...next,
      enabledLanguages: [...next.enabledLanguages]
    };
    return this.getAppSettings();
  }

  appendActivityLog(entry: Omit<AdminActivityLogEntry, 'id' | 'timestamp'> & { timestamp?: string }): AdminActivityLogEntry {
    const full: AdminActivityLogEntry = {
      id: `act_${crypto.randomBytes(6).toString('hex')}`,
      timestamp: entry.timestamp ?? new Date().toISOString(),
      actorUid: entry.actorUid,
      actorRole: entry.actorRole,
      action: entry.action,
      targetType: entry.targetType,
      targetId: entry.targetId,
      details: sanitizeLogText(entry.details)
    };
    this.activityLogs.unshift(full);
    if (this.activityLogs.length > 1000) this.activityLogs.length = 1000;
    return { ...full };
  }

  listActivityLogs(limit = 100): AdminActivityLogEntry[] {
    return this.activityLogs.slice(0, limit).map((l) => ({ ...l }));
  }

  appendSystemLog(entry: Omit<SanitizedSystemLogEntry, 'id' | 'timestamp'> & { timestamp?: string }): SanitizedSystemLogEntry {
    const full: SanitizedSystemLogEntry = {
      id: `log_${crypto.randomBytes(6).toString('hex')}`,
      timestamp: entry.timestamp ?? new Date().toISOString(),
      level: entry.level,
      category: entry.category,
      code: entry.code,
      method: entry.method,
      endpoint: entry.endpoint,
      statusCode: entry.statusCode,
      message: sanitizeLogText(entry.message)
    };
    this.systemLogs.unshift(full);
    if (this.systemLogs.length > 1000) this.systemLogs.length = 1000;
    return { ...full };
  }

  listSystemLogs(filters?: { level?: SanitizedSystemLogEntry['level']; limit?: number }): SanitizedSystemLogEntry[] {
    const limit = Math.max(1, Math.min(200, filters?.limit ?? 60));
    return this.systemLogs
      .filter((l) => !filters?.level || l.level === filters.level)
      .slice(0, limit)
      .map((l) => ({ ...l }));
  }

  purgeUserForDeletion(uid: string, anonymizedUid: string): {
    removedTrackedUser: boolean;
    anonymizedSupportTickets: number;
  } {
    const removedTrackedUser = this.trackedUsers.delete(uid);
    for (const [sid, session] of this.adminSessions.entries()) {
      if (session.uid === uid) {
        this.adminSessions.set(sid, {
          ...session,
          revokedAt: session.revokedAt ?? new Date().toISOString()
        });
      }
    }
    let anonymizedSupportTickets = 0;
    for (const [tid, ticket] of this.supportRequests.entries()) {
      if (ticket.uid === uid) {
        this.supportRequests.set(tid, {
          ...ticket,
          uid: anonymizedUid
        });
        anonymizedSupportTickets += 1;
      }
    }
    for (const entry of this.activityLogs) {
      if (entry.actorUid === uid) entry.actorUid = anonymizedUid;
      if (entry.targetId === uid) entry.targetId = anonymizedUid;
    }
    return { removedTrackedUser, anonymizedSupportTickets };
  }
}
