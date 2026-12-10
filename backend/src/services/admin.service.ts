import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  AdminActivityLogEntry,
  AdminAnalyticsReportDto,
  AdminAppSettingsDto,
  AdminAuthStatusDto,
  AdminDashboardOverviewDto,
  AdminManagedUserSubscriptionResult,
  AdminPaymentSummaryBundle,
  AdminProviderItemDto,
  AdminSessionLoginResult,
  AdminSessionTokenPayload,
  AdminSystemHealthDto,
  AdminUserCreditAdjustmentRequest,
  AdminUserDetailDto,
  AdminUserSummaryDto,
  AnalyticsDailyBucket,
  CmsAnnouncementRecord,
  CmsContentStateDto,
  CmsFaqRecord,
  CmsHelpArticleRecord,
  CmsLegalLinksRecord,
  CmsNotificationRecord,
  ManagedProviderId,
  PublicAppStatusDto,
  SanitizedSystemLogEntry,
  StudioModuleConfigDto,
  StudioModuleId,
  SupportRequestRecord,
  SupportTicketStatus
} from '../types/admin.types.ts';
import {
  ALL_CREDIT_CATEGORIES,
  type CreditCategory,
  type CreditTransactionRecord,
  type PaymentLifecycleState,
  type PaymentPurpose,
  type PaymentTransactionRecord,
  type PlanId,
  type SubscriptionPlanConfig,
  type SubscriptionStatus
} from '../types/subscription.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  InMemoryAdminStore,
  hashOwnerPasscode,
  maskUid,
  redactEmail,
  sanitizeLogText,
  timingSafeSecretCompare,
  verifyOwnerPasscode
} from './admin.store.ts';
import type { SubscriptionService } from './subscription.service.ts';
import type { NotificationService } from './notification.service.ts';
import type { NotificationCategory } from '../types/notification.types.ts';
import type { SecurityService } from './security.service.ts';
import type { SystemRole } from '../types/security.types.ts';

function csvEscape(value: string | number | null | undefined): string {
  const str = value === null || value === undefined ? '' : String(value);
  const formulaSafe = /^[=+\-@\t\r]/.test(str) ? `'${str}` : str;
  const escaped = formulaSafe.replace(/"/g, '""');
  return `"${escaped}"`;
}

export class AdminService {
  readonly store: InMemoryAdminStore;
  private readonly subscriptionService: SubscriptionService;
  private readonly env: BackendEnvironment;
  private readonly providers: AIProvider[];
  private readonly notificationService?: NotificationService;
  private securityService?: SecurityService;
  private readonly signingSecret: string;
  private readonly jobCountsProvider: () => {
    videoJobs: number;
    audioJobs: number;
    subtitleJobs: number;
    researchJobs: number;
  };

  constructor(params: {
    store: InMemoryAdminStore;
    subscriptionService: SubscriptionService;
    env: BackendEnvironment;
    providers: AIProvider[];
    notificationService?: NotificationService;
    jobCountsProvider?: () => {
      videoJobs: number;
      audioJobs: number;
      subtitleJobs: number;
      researchJobs: number;
    };
  }) {
    this.store = params.store;
    this.subscriptionService = params.subscriptionService;
    this.env = params.env;
    this.providers = params.providers;
    this.notificationService = params.notificationService;
    // Use env ADMIN_SESSION_SECRET if provided, otherwise ephemeral strong CSPRNG per runtime
    this.signingSecret =
      params.env.admin?.sessionSecret || crypto.randomBytes(32).toString('hex');
    this.jobCountsProvider =
      params.jobCountsProvider ??
      (() => ({ videoJobs: 0, audioJobs: 0, subtitleJobs: 0, researchJobs: 0 }));
  }

  private getProviderMap(): Map<string, AIProvider> {
    const map = new Map<string, AIProvider>();
    for (const p of this.providers) {
      map.set(p.providerId, p);
    }
    return map;
  }

  private signPayload(payloadB64: string): string {
    return crypto
      .createHmac('sha256', this.signingSecret)
      .update(payloadB64)
      .digest('base64url');
  }

  private createSignedSessionToken(payload: AdminSessionTokenPayload): string {
    const payloadB64 = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
    const sig = this.signPayload(payloadB64);
    return `admin_sess_${payloadB64}.${sig}`;
  }

  private parseSignedSessionToken(token: string): AdminSessionTokenPayload {
    const trimmed = token.trim();
    if (!trimmed.startsWith('admin_sess_')) {
      throw new AppHttpError(401, 'ADMIN_SESSION_INVALID', 'Invalid admin session token format.');
    }
    const raw = trimmed.slice('admin_sess_'.length);
    const dotIdx = raw.indexOf('.');
    if (dotIdx <= 0) {
      throw new AppHttpError(401, 'ADMIN_SESSION_INVALID', 'Malformed admin session token.');
    }
    const payloadB64 = raw.slice(0, dotIdx);
    const sig = raw.slice(dotIdx + 1);
    const expectedSig = this.signPayload(payloadB64);

    const a = Buffer.from(sig, 'utf8');
    const b = Buffer.from(expectedSig, 'utf8');
    if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
      throw new AppHttpError(401, 'ADMIN_SESSION_INVALID', 'Admin session signature verification failed.');
    }

    try {
      const parsed = JSON.parse(Buffer.from(payloadB64, 'base64url').toString('utf8'));
      if (
        !parsed ||
        typeof parsed.sid !== 'string' ||
        typeof parsed.uid !== 'string' ||
        typeof parsed.iat !== 'number' ||
        typeof parsed.exp !== 'number'
      ) {
        throw new Error('Missing fields');
      }
      return parsed as AdminSessionTokenPayload;
    } catch {
      throw new AppHttpError(401, 'ADMIN_SESSION_INVALID', 'Corrupted admin session payload.');
    }
  }

  setSecurityService(securityService: SecurityService): void {
    this.securityService = securityService;
  }

  resolveRole(user: AuthenticatedUser): SystemRole {
    if (this.securityService) {
      return this.securityService.resolveRole(user);
    }
    if (user.isDevBypass) return 'user';
    const owner = this.store.getOwnerCredential();
    if (owner && owner.ownerUid === user.uid) return 'owner';
    if (this.subscriptionService.isUserAdmin(user)) return 'admin';
    return 'user';
  }

  requireMinimumRole(user: AuthenticatedUser, minimum: SystemRole, endpoint: string, ip?: string): SystemRole {
    if (this.securityService) {
      return this.securityService.requireRole(user, minimum, endpoint, ip);
    }
    if (!this.isAllowedAdmin(user)) {
      throw new AppHttpError(403, 'ADMIN_REQUIRED', 'Administrator permissions are required.');
    }
    return this.resolveRole(user);
  }

  /**
   * Server-side admin eligibility check:
   * - Never permits dev auth bypass.
   * - Checks env ADMIN_UIDS / ADMIN_EMAILS allowlist, verified Firebase admin claim, claimed ownerUid, OR server RBAC role (owner/admin/support).
   */
  isAllowedAdmin(user: AuthenticatedUser): boolean {
    if (user.isDevBypass) return false;
    const owner = this.store.getOwnerCredential();
    if (owner && owner.ownerUid === user.uid) return true;
    if (this.securityService?.hasAdminPortalAccess(user)) return true;
    return this.subscriptionService.isUserAdmin(user);
  }

  private hasEnvAllowlistConfigured(): boolean {
    const adminUids = this.env.subscription?.adminUids ?? [];
    const adminEmails = this.env.subscription?.adminEmails ?? [];
    return adminUids.length > 0 || adminEmails.length > 0;
  }

  getAuthStatus(
    user: AuthenticatedUser,
    sessionHeader?: string,
    nowMs = Date.now()
  ): AdminAuthStatusDto {
    const owner = this.store.getOwnerCredential();
    const envPasscode = Boolean(this.env.admin?.passcode);
    const isAllowed = this.isAllowedAdmin(user);
    const bootstrapAllowed =
      !user.isDevBypass &&
      !owner &&
      !envPasscode &&
      this.subscriptionService.isUserAdmin(user);

    let hasActiveSession = false;
    let sessionExpiresAt: string | null = null;
    if (sessionHeader && sessionHeader.trim() && isAllowed) {
      try {
        const verified = this.verifyAdminSession(user, sessionHeader, nowMs);
        hasActiveSession = true;
        sessionExpiresAt = verified.expiresAt;
      } catch {
        hasActiveSession = false;
      }
    }

    return {
      authenticatedUid: user.uid,
      emailRedacted: redactEmail(user.email),
      isAllowedAdmin: isAllowed,
      hasOwnerCredentialConfigured: Boolean(owner || envPasscode),
      envPasscodeConfigured: envPasscode,
      bootstrapAllowed,
      hasActiveSession,
      sessionExpiresAt,
      ownerUidMasked: maskUid(owner?.ownerUid),
      securityNote:
        'Admin privileges are verified exclusively on the backend using authenticated identity, server-side role allowlists, and expiring HMAC-signed admin sessions.'
    };
  }

  bootstrapOwnerAdmin(
    user: AuthenticatedUser,
    passcode: string,
    nowMs = Date.now()
  ): AdminSessionLoginResult {
    if (user.isDevBypass) {
      throw new AppHttpError(
        403,
        'ADMIN_DEV_BYPASS_FORBIDDEN',
        'Admin setup is blocked under development auth bypass.'
      );
    }

    if (this.env.admin?.passcode) {
      throw new AppHttpError(
        409,
        'OWNER_ALREADY_CONFIGURED',
        'Server ADMIN_PASSCODE is already configured in environment variables; sign in via /admin/auth/login.'
      );
    }

    if (this.store.getOwnerCredential()) {
      throw new AppHttpError(
        409,
        'OWNER_ALREADY_CONFIGURED',
        'An owner administrator credential has already been claimed on this server.'
      );
    }

    // Only an authorized owner identified by server config (ADMIN_UIDS/ADMIN_EMAILS or Firebase admin claim)
    // may claim initial owner admin credentials — never ordinary users.
    if (!this.subscriptionService.isUserAdmin(user)) {
      this.store.appendSystemLog({
        level: 'security',
        category: 'security',
        code: 'ADMIN_BOOTSTRAP_DENIED',
        method: 'POST',
        endpoint: '/api/v1/admin/auth/bootstrap',
        statusCode: 403,
        message: `Unauthorized owner setup attempt rejected for uid=${maskUid(user.uid)}`
      });
      throw new AppHttpError(
        403,
        'ADMIN_REQUIRED',
        'Only the authorized application owner (configured via server ADMIN_UIDS/ADMIN_EMAILS) can complete Owner Admin setup.'
      );
    }

    const nowIso = new Date(nowMs).toISOString();
    const { saltHex, derivedKeyHex } = hashOwnerPasscode(passcode);
    this.store.setOwnerCredential({
      ownerUid: user.uid,
      saltHex,
      derivedKeyHex,
      createdAt: nowIso
    });

    this.store.appendSystemLog({
      level: 'security',
      category: 'security',
      code: 'ADMIN_OWNER_BOOTSTRAPPED',
      method: 'POST',
      endpoint: '/api/v1/admin/auth/bootstrap',
      statusCode: 201,
      message: `Owner admin credential configured by ${maskUid(user.uid)}`
    });

    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: user.uid,
      actorRole: 'admin',
      action: 'ADMIN_OWNER_BOOTSTRAP',
      targetType: 'admin_auth',
      targetId: maskUid(user.uid),
      details: 'Owner completed first-run admin credential setup.'
    });

    return this.issueAdminSession(user.uid, nowMs);
  }

  loginAdminSession(
    user: AuthenticatedUser,
    passcode: string,
    nowMs = Date.now()
  ): AdminSessionLoginResult {
    if (user.isDevBypass) {
      throw new AppHttpError(
        403,
        'ADMIN_DEV_BYPASS_FORBIDDEN',
        'Admin login is disabled under development auth bypass.'
      );
    }

    if (!this.isAllowedAdmin(user)) {
      this.store.appendSystemLog({
        level: 'security',
        category: 'security',
        code: 'ADMIN_LOGIN_DENIED_UNPRIVILEGED',
        method: 'POST',
        endpoint: '/api/v1/admin/auth/login',
        statusCode: 403,
        message: `Non-admin account ${maskUid(user.uid)} attempted admin login`
      });
      throw new AppHttpError(
        403,
        'ADMIN_REQUIRED',
        'Your account does not have administrator permissions.'
      );
    }

    const envPasscode = this.env.admin?.passcode ?? '';
    const ownerCred = this.store.getOwnerCredential();

    if (!envPasscode && !ownerCred) {
      throw new AppHttpError(
        409,
        'ADMIN_BOOTSTRAP_REQUIRED',
        'Admin owner credential has not been configured yet. Complete setup first.'
      );
    }

    const envMatches = envPasscode ? timingSafeSecretCompare(passcode, envPasscode) : false;
    const ownerMatches = ownerCred ? verifyOwnerPasscode(passcode, ownerCred) : false;

    if (!envMatches && !ownerMatches) {
      this.store.appendSystemLog({
        level: 'security',
        category: 'security',
        code: 'ADMIN_LOGIN_BAD_PASSCODE',
        method: 'POST',
        endpoint: '/api/v1/admin/auth/login',
        statusCode: 401,
        message: `Invalid admin passcode submitted by ${maskUid(user.uid)}`
      });
      throw new AppHttpError(401, 'INVALID_ADMIN_CREDENTIALS', 'Invalid admin credentials.');
    }

    const session = this.issueAdminSession(user.uid, nowMs);
    this.store.appendActivityLog({
      timestamp: session.issuedAt,
      actorUid: user.uid,
      actorRole: 'admin',
      action: 'ADMIN_LOGIN',
      targetType: 'admin_session',
      targetId: session.sid,
      details: `Issued admin session valid until ${session.expiresAt}`
    });
    this.store.appendSystemLog({
      level: 'security',
      category: 'admin',
      code: 'ADMIN_SESSION_ISSUED',
      method: 'POST',
      endpoint: '/api/v1/admin/auth/login',
      statusCode: 200,
      message: `Admin session issued for ${maskUid(user.uid)}`
    });
    return session;
  }

  private issueAdminSession(uid: string, nowMs: number): AdminSessionLoginResult {
    const ttlMinutes = this.store.getAppSettings().sessionTtlMinutes || 30;
    const expMs = nowMs + ttlMinutes * 60_000;
    const issuedAt = new Date(nowMs).toISOString();
    const expiresAt = new Date(expMs).toISOString();
    const sid = `asid_${crypto.randomBytes(8).toString('hex')}`;

    this.store.saveAdminSession({
      sid,
      uid,
      createdAt: issuedAt,
      expiresAt,
      revokedAt: null
    });

    const payload: AdminSessionTokenPayload = {
      sid,
      uid,
      iat: nowMs,
      exp: expMs
    };
    const sessionToken = this.createSignedSessionToken(payload);

    return {
      sessionToken,
      sid,
      uid,
      issuedAt,
      expiresAt,
      ttlMinutes
    };
  }

  verifyAdminSession(
    user: AuthenticatedUser,
    sessionHeader: string | undefined,
    nowMs = Date.now()
  ): { sid: string; uid: string; expiresAt: string } {
    if (user.isDevBypass) {
      throw new AppHttpError(403, 'ADMIN_DEV_BYPASS_FORBIDDEN', 'Admin routes require real authentication.');
    }
    if (!this.isAllowedAdmin(user)) {
      this.store.appendSystemLog({
        level: 'security',
        category: 'security',
        code: 'ADMIN_UNAUTHORIZED_ACCESS',
        statusCode: 403,
        message: `Unauthorized admin route access blocked for ${maskUid(user.uid)}`
      });
      throw new AppHttpError(
        403,
        'ADMIN_REQUIRED',
        'Administrator permissions are required for this resource.'
      );
    }

    if (!sessionHeader || !sessionHeader.trim()) {
      throw new AppHttpError(
        401,
        'ADMIN_SESSION_REQUIRED',
        'Active admin session header (X-Admin-Session) is required.'
      );
    }

    const parsed = this.parseSignedSessionToken(sessionHeader);
    if (parsed.uid !== user.uid) {
      this.store.appendSystemLog({
        level: 'security',
        category: 'security',
        code: 'ADMIN_SESSION_UID_MISMATCH',
        statusCode: 403,
        message: `Admin session uid mismatch blocked for ${maskUid(user.uid)}`
      });
      throw new AppHttpError(
        403,
        'ADMIN_SESSION_MISMATCH',
        'Admin session token does not belong to the authenticated administrator.'
      );
    }

    const stored = this.store.getAdminSession(parsed.sid);
    if (!stored || stored.revokedAt) {
      throw new AppHttpError(
        401,
        'ADMIN_SESSION_REVOKED',
        'Admin session has been revoked or does not exist. Please sign in again.'
      );
    }

    const expMs = Math.min(parsed.exp, Date.parse(stored.expiresAt));
    if (!Number.isFinite(expMs) || nowMs > expMs) {
      this.store.appendSystemLog({
        level: 'security',
        category: 'security',
        code: 'ADMIN_SESSION_EXPIRED',
        statusCode: 401,
        message: `Expired admin session rejected for ${maskUid(user.uid)}`
      });
      throw new AppHttpError(
        401,
        'ADMIN_SESSION_EXPIRED',
        'Admin session has expired. Please re-authenticate.'
      );
    }

    return {
      sid: stored.sid,
      uid: stored.uid,
      expiresAt: stored.expiresAt
    };
  }

  logoutAdminSession(user: AuthenticatedUser, sessionHeader: string | undefined): { revoked: boolean } {
    const verified = this.verifyAdminSession(user, sessionHeader);
    const revoked = this.store.revokeAdminSession(verified.sid);
    this.store.appendActivityLog({
      actorUid: user.uid,
      actorRole: 'admin',
      action: 'ADMIN_LOGOUT',
      targetType: 'admin_session',
      targetId: verified.sid,
      details: 'Administrator ended session cleanly.'
    });
    return { revoked };
  }

  private getEffectiveAdminUser(user: AuthenticatedUser): AuthenticatedUser {
    // Pass isAdmin=true down to SubscriptionService once verifyAdminSession succeeded (includes ownerUid)
    return { ...user, isAdmin: true };
  }

  async getOverview(nowMs = Date.now()): Promise<AdminDashboardOverviewDto> {
    const users = await this.buildUserSummaries(nowMs);
    const subStats = this.subscriptionService.store.getAdminStats();
    const paymentReport = this.subscriptionService.store.getAdminPaymentReport();
    const paymentStatus = this.subscriptionService.getPaymentProviderStatus();
    const providers = this.listProviders();

    const dayAgoMs = nowMs - 86_400_000;
    const weekAgoMs = nowMs - 7 * 86_400_000;
    const activeUsers24h = users.filter((u) => Date.parse(u.lastActiveAt) >= dayAgoMs).length;
    const newRegistrations7d = users.filter((u) => Date.parse(u.createdAt) >= weekAgoMs).length;
    const suspendedUsers = users.filter((u) => u.status === 'suspended').length;

    const totalRequests = providers.reduce((sum, p) => sum + p.requestsCount, 0);
    const failedRequests = providers.reduce((sum, p) => sum + p.failuresCount, 0);

    const activePaidSubscriptions =
      (subStats.subscriptionsByPlan.basic ?? 0) + (subStats.subscriptionsByPlan.premium ?? 0);

    const unavailableMetrics: string[] = [];
    if (!this.env.firebaseProjectId) {
      unavailableMetrics.push(
        'Total Firebase Auth registered directory count (FIREBASE_PROJECT_ID / Firebase Admin SDK not connected; showing tracked runtime users).'
      );
    } else {
      unavailableMetrics.push(
        'Full historical Firebase Auth user directory requires Firebase Admin SDK service credentials; showing runtime tracked users.'
      );
    }
    if (!paymentStatus.enabled) {
      unavailableMetrics.push(
        'Live payment gateway processing is disabled until merchant credentials and webhook secret are configured.'
      );
    }

    return {
      generatedAt: new Date(nowMs).toISOString(),
      users: {
        totalRegisteredUsers: null,
        totalTrackedUsers: users.length,
        activeUsers24h,
        newRegistrations7d,
        suspendedUsers,
        directoryStatus:
          'Tracked active/subscription runtime store (external Firebase Auth directory unavailable)'
      },
      subscriptions: {
        activePaidSubscriptions,
        totalTrackedSubscriptions: subStats.totalTrackedUsers,
        distribution: subStats.subscriptionsByPlan,
        byStatus: subStats.subscriptionsByStatus
      },
      aiUsage: {
        totalRequests,
        failedRequests,
        byProvider: providers.map((p) => ({
          providerId: p.providerId,
          displayName: p.displayName,
          requestsCount: p.requestsCount,
          failuresCount: p.failuresCount,
          avgLatencyMs: p.avgLatencyMs,
          healthStatus: p.healthStatus
        }))
      },
      credits: {
        totalRemainingAcrossUsers: subStats.totalCreditsRemainingAcrossUsers,
        totalSpentAcrossUsers: subStats.totalCreditsSpentAcrossUsers,
        recentAdjustmentsCount: subStats.recentAuditLogs.filter((l) =>
          l.action.includes('CREDIT')
        ).length
      },
      payments: {
        totalTransactions: paymentReport.totalTransactions,
        verifiedCount: paymentReport.byLifecycleState.SUCCESS,
        pendingCount:
          paymentReport.byLifecycleState.PENDING + paymentReport.byLifecycleState.CREATED,
        failedCount: paymentReport.byLifecycleState.FAILED,
        cancelledCount: paymentReport.byLifecycleState.CANCELLED,
        refundedCount: paymentReport.byLifecycleState.REFUNDED,
        verifiedRevenueByCurrency: paymentReport.verifiedRevenueByCurrency,
        refundedByCurrency: paymentReport.refundedAmountByCurrency,
        providerEnabled: paymentStatus.enabled,
        providerMode: paymentStatus.mode
      },
      unavailableMetrics,
      recentActivity: this.store.listActivityLogs(25)
    };
  }

  private async buildUserSummaries(nowMs = Date.now()): Promise<AdminUserSummaryDto[]> {
    const trackedMap = new Map(this.store.listTrackedUsers().map((u) => [u.uid, u]));
    const subUids = this.subscriptionService.store.listTrackedUids?.() ?? [];
    const uidSet = new Set<string>([...trackedMap.keys(), ...subUids]);

    const summaries: AdminUserSummaryDto[] = [];
    for (const uid of uidSet) {
      const tracked = trackedMap.get(uid);
      const existingSub = this.subscriptionService.store.getSubscription(uid);
      const existingCredits = this.subscriptionService.store.getCreditAccount(uid);
      const sub = existingSub ?? (await this.subscriptionService.ensureInitializedUser(uid, nowMs)).subscription;
      const credits =
        existingCredits ?? (await this.subscriptionService.ensureInitializedUser(uid, nowMs)).credits;

      summaries.push({
        uid,
        emailRedacted: tracked?.emailRedacted ?? null,
        status: tracked?.status ?? 'active',
        suspensionReason: tracked?.suspensionReason ?? null,
        planId: sub.planId,
        subscriptionStatus: sub.status,
        creditBalance: credits.totalRemaining,
        requestCount: tracked?.requestCount ?? 0,
        createdAt: tracked?.createdAt ?? sub.createdAt,
        lastActiveAt: tracked?.lastActiveAt ?? sub.updatedAt
      });
    }

    return summaries.sort((a, b) => Date.parse(b.lastActiveAt) - Date.parse(a.lastActiveAt));
  }

  async searchUsers(filters: {
    query?: string;
    status?: 'active' | 'suspended';
    planId?: PlanId;
    limit?: number;
  }): Promise<AdminUserSummaryDto[]> {
    const all = await this.buildUserSummaries();
    const q = filters.query?.trim().toLowerCase() ?? '';
    const limit = Math.max(1, Math.min(200, filters.limit ?? 50));
    return all
      .filter((u) => {
        if (filters.status && u.status !== filters.status) return false;
        if (filters.planId && u.planId !== filters.planId) return false;
        if (q) {
          const hay = `${u.uid} ${u.emailRedacted ?? ''} ${u.planId} ${u.status}`.toLowerCase();
          if (!hay.includes(q)) return false;
        }
        return true;
      })
      .slice(0, limit);
  }

  async getUserDetail(uid: string): Promise<AdminUserDetailDto> {
    const all = await this.buildUserSummaries();
    const summary = all.find((u) => u.uid === uid);
    const ensured = await this.subscriptionService.ensureInitializedUser(uid);
    const resolvedSummary: AdminUserSummaryDto = summary ?? {
      uid,
      emailRedacted: this.store.getTrackedUser(uid)?.emailRedacted ?? null,
      status: this.store.getTrackedUser(uid)?.status ?? 'active',
      suspensionReason: this.store.getTrackedUser(uid)?.suspensionReason ?? null,
      planId: ensured.subscription.planId,
      subscriptionStatus: ensured.subscription.status,
      creditBalance: ensured.credits.totalRemaining,
      requestCount: this.store.getTrackedUser(uid)?.requestCount ?? 0,
      createdAt: ensured.subscription.createdAt,
      lastActiveAt: ensured.subscription.updatedAt
    };

    const recentActivity = this.store
      .listActivityLogs(200)
      .filter((a) => a.actorUid === uid || a.targetId === uid)
      .slice(0, 20);

    return {
      user: resolvedSummary,
      subscription: ensured.subscription,
      credits: ensured.credits,
      recentCreditTransactions: this.subscriptionService.store
        .listCreditTransactions(uid)
        .slice(0, 20),
      recentPayments: this.subscriptionService.store.listUserPayments(uid).slice(0, 20),
      recentActivity,
      supportRequests: this.store.listSupportRequests(uid).slice(0, 20)
    };
  }

  async updateUserStatus(
    actor: AuthenticatedUser,
    targetUid: string,
    status: 'active' | 'suspended',
    reason: string,
    nowMs = Date.now()
  ): Promise<AdminUserSummaryDto> {
    if (actor.uid === targetUid && status === 'suspended') {
      throw new AppHttpError(
        400,
        'SELF_SUSPENSION_FORBIDDEN',
        'Administrators cannot suspend their own active account.'
      );
    }

    const nowIso = new Date(nowMs).toISOString();
    const existing = this.store.getTrackedUser(targetUid) ?? {
      uid: targetUid,
      emailRedacted: null,
      status: 'active' as const,
      suspensionReason: null,
      suspendedAt: null,
      suspendedBy: null,
      requestCount: 0,
      lastEndpoint: null,
      createdAt: nowIso,
      lastActiveAt: nowIso
    };

    this.store.saveTrackedUser({
      ...existing,
      status,
      suspensionReason: status === 'suspended' ? reason : null,
      suspendedAt: status === 'suspended' ? nowIso : null,
      suspendedBy: status === 'suspended' ? actor.uid : null
    });

    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: status === 'suspended' ? 'USER_SUSPENDED' : 'USER_RESTORED',
      targetType: 'user',
      targetId: targetUid,
      details: reason
    });
    this.store.appendSystemLog({
      timestamp: nowIso,
      level: 'security',
      category: 'admin',
      code: status === 'suspended' ? 'ACCOUNT_SUSPENDED' : 'ACCOUNT_RESTORED',
      message: `User ${maskUid(targetUid)} marked ${status} by admin ${maskUid(actor.uid)}`
    });

    if (this.notificationService) {
      await this.notificationService.dispatchToUser(
        {
          uid: targetUid,
          eventKey: `security_status:${targetUid}:${status}:${nowIso}`,
          category: 'security',
          severity: status === 'suspended' ? 'critical' : 'info',
          localizedKey: 'security.alert',
          localizedParams: {
            summary:
              status === 'suspended'
                ? `Account access suspended: ${reason}`
                : `Account access restored by administrator.`
          },
          actionRoute: 'notifications',
          forceCriticalSecurity: true
        },
        nowMs
      );
    }

    const detail = await this.getUserDetail(targetUid);
    return detail.user;
  }

  listSupportRequests(uid?: string): SupportRequestRecord[] {
    return this.store.listSupportRequests(uid);
  }

  createUserSupportRequest(
    user: AuthenticatedUser,
    input: { subject: string; category: string; message: string },
    nowMs = Date.now()
  ): SupportRequestRecord {
    const nowIso = new Date(nowMs).toISOString();
    const ticket = this.store.createSupportRequest({
      ticketId: `sup_${crypto.randomBytes(6).toString('hex')}`,
      uid: user.uid,
      subject: sanitizeLogText(input.subject),
      category: sanitizeLogText(input.category),
      message: sanitizeLogText(input.message),
      status: 'open',
      adminResponse: null,
      handledBy: null,
      createdAt: nowIso,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: user.uid,
      actorRole: 'user',
      action: 'SUPPORT_REQUEST_CREATED',
      targetType: 'support_ticket',
      targetId: ticket.ticketId,
      details: `category=${ticket.category}`
    });
    return ticket;
  }

  updateSupportRequest(
    actor: AuthenticatedUser,
    ticketId: string,
    input: { status: SupportTicketStatus; adminResponse?: string },
    nowMs = Date.now()
  ): SupportRequestRecord {
    const existing = this.store.getSupportRequest(ticketId);
    if (!existing) {
      throw new AppHttpError(404, 'SUPPORT_TICKET_NOT_FOUND', 'Support request not found.');
    }
    const nowIso = new Date(nowMs).toISOString();
    const updated = this.store.saveSupportRequest({
      ...existing,
      status: input.status,
      adminResponse:
        input.adminResponse !== undefined ? sanitizeLogText(input.adminResponse) : existing.adminResponse,
      handledBy: actor.uid,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SUPPORT_REQUEST_UPDATED',
      targetType: 'support_ticket',
      targetId: ticketId,
      details: `status=${updated.status} targetUser=${maskUid(updated.uid)}`
    });
    return updated;
  }

  listProviders(): AdminProviderItemDto[] {
    const adapterMap = this.getProviderMap();
    return this.store.listProviderStates().map((state) => {
      const adapter = adapterMap.get(state.providerId);
      const hasApiKey =
        state.providerId === 'perplexity'
          ? Boolean(this.env.admin?.perplexityApiKey)
          : Boolean(adapter?.isConfigured());
      const snapshot = adapter?.getStatusSnapshot();
      const healthStatus = !state.enabled
        ? 'DISABLED'
        : !hasApiKey
        ? 'UNCONFIGURED'
        : snapshot?.healthStatus ?? 'AVAILABLE';
      const configurationStatus = !state.enabled
        ? 'Disabled by administrator'
        : !hasApiKey
        ? 'Not configured on server environment'
        : snapshot?.configurationStatus ?? 'Available (Configured)';

      return {
        providerId: state.providerId,
        displayName: state.displayName,
        enabled: state.enabled,
        hasApiKey,
        keyStatusLabel: hasApiKey
          ? 'Configured on server (masked)'
          : 'Not configured (no server API key)',
        healthStatus,
        configurationStatus,
        defaultModelId: state.defaultModelId,
        availableModels:
          snapshot && snapshot.models.length > 0
            ? snapshot.models.map((m) => m.id)
            : state.availableModels,
        requestsCount: state.requestsCount,
        failuresCount: state.failuresCount,
        avgLatencyMs:
          state.requestsCount > 0 ? Math.round(state.totalLatencyMs / state.requestsCount) : 0,
        lastCheckedAt: snapshot?.lastCheckedAt ?? null,
        lastErrorCode: state.lastErrorCode
      };
    });
  }

  updateProvider(
    actor: AuthenticatedUser,
    providerId: ManagedProviderId,
    updates: { enabled?: boolean; defaultModelId?: string; displayName?: string },
    nowMs = Date.now()
  ): AdminProviderItemDto {
    const existing = this.store.getProviderState(providerId);
    if (!existing) {
      throw new AppHttpError(404, 'PROVIDER_NOT_FOUND', `Provider "${providerId}" not found.`);
    }
    const nowIso = new Date(nowMs).toISOString();
    const nextModels =
      updates.defaultModelId && !existing.availableModels.includes(updates.defaultModelId)
        ? [updates.defaultModelId, ...existing.availableModels]
        : existing.availableModels;

    this.store.saveProviderState({
      ...existing,
      enabled: updates.enabled ?? existing.enabled,
      defaultModelId: updates.defaultModelId ?? existing.defaultModelId,
      displayName: updates.displayName ?? existing.displayName,
      availableModels: nextModels,
      updatedAt: nowIso
    });

    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_PROVIDER',
      targetType: 'ai_provider',
      targetId: providerId,
      details: `enabled=${updates.enabled ?? existing.enabled} defaultModel=${updates.defaultModelId ?? existing.defaultModelId}`
    });

    return this.listProviders().find((p) => p.providerId === providerId)!;
  }

  async probeProviders(actor: AuthenticatedUser): Promise<AdminProviderItemDto[]> {
    for (const provider of this.providers) {
      try {
        await provider.probeConnection(5000);
      } catch {
        // Provider records its own real failure state cleanly; never fake CONNECTED
      }
    }
    this.store.appendActivityLog({
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_PROBE_PROVIDERS',
      targetType: 'ai_provider',
      targetId: 'all',
      details: 'Executed live health probe across configured AI providers.'
    });
    return this.listProviders();
  }

  getSubscriptionsOverview(actor: AuthenticatedUser) {
    const adminActor = this.getEffectiveAdminUser(actor);
    return {
      plans: this.subscriptionService.listAdminPlans(adminActor),
      creditCosts: this.subscriptionService.store.getCreditCosts(),
      stats: this.subscriptionService.adminGetStats(adminActor)
    };
  }

  updatePlanConfig(
    actor: AuthenticatedUser,
    planId: PlanId,
    updates: Partial<
      Pick<
        SubscriptionPlanConfig,
        | 'name'
        | 'description'
        | 'price'
        | 'currency'
        | 'isProposedPrice'
        | 'durationDays'
        | 'gracePeriodDays'
        | 'dailyLimit'
        | 'monthlyLimit'
        | 'creditAllocation'
        | 'includedFeatures'
        | 'allowedCategories'
        | 'isActive'
        | 'isAvailable'
      >
    >
  ): SubscriptionPlanConfig {
    const saved = this.subscriptionService.adminUpdatePlan(
      this.getEffectiveAdminUser(actor),
      planId,
      updates
    );
    this.store.appendActivityLog({
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_SUBSCRIPTION_PLAN',
      targetType: 'subscription_plan',
      targetId: planId,
      details: `price=${saved.price} ${saved.currency} durationDays=${saved.durationDays} active=${saved.isActive}`
    });
    return saved;
  }

  async manageUserSubscription(
    actor: AuthenticatedUser,
    targetUid: string,
    updates: {
      status?: SubscriptionStatus;
      expirationDate?: string | null;
      reason: string;
    },
    nowMs = Date.now()
  ): Promise<AdminManagedUserSubscriptionResult> {
    const ensured = await this.subscriptionService.ensureInitializedUser(targetUid, nowMs);
    const currentSub = ensured.subscription;
    const nowIso = new Date(nowMs).toISOString();

    const nextSub = await this.subscriptionService.store.withUserLock(targetUid, () => {
      const updated = this.subscriptionService.store.saveSubscription({
        ...currentSub,
        status: updates.status ?? currentSub.status,
        expirationDate:
          updates.expirationDate !== undefined
            ? updates.expirationDate
            : currentSub.expirationDate,
        updatedAt: nowIso
      });
      this.subscriptionService.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: targetUid,
        planId: updated.planId,
        planName:
          this.subscriptionService.store.getPlan(updated.planId)?.name ?? updated.planId,
        action: updated.status === 'expired' ? 'expired' : 'activated',
        paymentStatus: updated.paymentStatus,
        amount: 0,
        currency: 'BDT',
        startDate: updated.startDate,
        endDate: updated.expirationDate,
        creditsDeltaSummary: 'Subscription status/expiration updated by admin',
        note: updates.reason,
        createdAt: nowIso
      });
      this.subscriptionService.store.appendAuditLog({
        id: `aud_${crypto.randomBytes(6).toString('hex')}`,
        actorUid: actor.uid,
        actorRole: 'admin',
        action: 'ADMIN_MANAGE_USER_SUBSCRIPTION',
        targetUid,
        details: `status=${updated.status} exp=${updated.expirationDate ?? 'none'} reason=${updates.reason}`,
        createdAt: nowIso
      });
      return updated;
    });

    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_MANAGE_USER_SUBSCRIPTION',
      targetType: 'user_subscription',
      targetId: targetUid,
      details: `status=${nextSub.status} reason=${updates.reason}`
    });

    const plan =
      this.subscriptionService.store.getPlan(nextSub.planId) ??
      this.subscriptionService.store.getPlan('free')!;

    if (this.notificationService) {
      await this.notificationService.dispatchToUser(
        {
          uid: targetUid,
          eventKey: `admin_sub_update:${targetUid}:${nowIso}`,
          category: 'subscription',
          severity: nextSub.status === 'expired' ? 'warning' : 'info',
          localizedKey:
            nextSub.status === 'expired'
              ? 'subscription.expired'
              : 'subscription.plan_changed',
          localizedParams: {
            planName: `${plan.name} (${nextSub.status})`
          },
          actionRoute: 'subscription',
          resourceId: nextSub.subscriptionId
        },
        nowMs
      );
    }

    return {
      subscription: nextSub,
      credits: ensured.credits,
      plan
    };
  }

  getPaymentsSummary(
    actor: AuthenticatedUser,
    filters?: {
      uid?: string;
      lifecycleState?: PaymentLifecycleState;
      purpose?: PaymentPurpose;
      query?: string;
      limit?: number;
    }
  ): AdminPaymentSummaryBundle {
    const adminActor = this.getEffectiveAdminUser(actor);
    const transactions = this.subscriptionService.adminSearchPayments(adminActor, filters);
    const report = this.subscriptionService.adminGetPaymentReport(adminActor);

    const creditTxs: CreditTransactionRecord[] = [];
    if (filters?.uid) {
      creditTxs.push(...this.subscriptionService.store.listCreditTransactions(filters.uid).slice(0, 40));
    } else {
      const uids = this.subscriptionService.store.listTrackedUids?.() ?? [];
      for (const uid of uids.slice(0, 25)) {
        creditTxs.push(...this.subscriptionService.store.listCreditTransactions(uid).slice(0, 5));
      }
      creditTxs.sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt));
    }

    return {
      transactions,
      countsByState: report.byLifecycleState,
      recentCreditTransactions: creditTxs.slice(0, 50)
    };
  }

  reviewPayment(
    actor: AuthenticatedUser,
    paymentId: string,
    notes: string
  ): PaymentTransactionRecord {
    const updated = this.subscriptionService.adminReviewPayment(
      this.getEffectiveAdminUser(actor),
      paymentId,
      notes
    );
    this.store.appendActivityLog({
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_REVIEW_PAYMENT',
      targetType: 'payment',
      targetId: paymentId,
      details: notes
    });
    return updated;
  }

  async refundPayment(
    actor: AuthenticatedUser,
    paymentId: string,
    reason: string
  ): Promise<PaymentTransactionRecord> {
    const updated = await this.subscriptionService.adminRefundPayment(
      this.getEffectiveAdminUser(actor),
      paymentId,
      reason
    );
    this.store.appendActivityLog({
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_REFUND_PAYMENT',
      targetType: 'payment',
      targetId: paymentId,
      details: reason
    });
    return updated;
  }

  async adjustCredits(actor: AuthenticatedUser, req: AdminUserCreditAdjustmentRequest) {
    const result = await this.subscriptionService.adminAdjustUserCredits(
      this.getEffectiveAdminUser(actor),
      req
    );
    if (!result.duplicatePrevented) {
      this.store.appendActivityLog({
        actorUid: actor.uid,
        actorRole: 'admin',
        action: 'ADMIN_CREDIT_ADJUSTMENT',
        targetType: 'user_credits',
        targetId: req.targetUid,
        details: `category=${req.category} delta=${req.delta} reason=${req.reason}`
      });
    }
    return result;
  }

  listModules(): StudioModuleConfigDto[] {
    return this.store.listStudioModules();
  }

  updateModule(
    actor: AuthenticatedUser,
    moduleId: StudioModuleId,
    updates: { enabled?: boolean; maintenanceMode?: boolean; maintenanceMessage?: string },
    nowMs = Date.now()
  ): StudioModuleConfigDto {
    const existing = this.store.getStudioModule(moduleId);
    if (!existing) {
      throw new AppHttpError(404, 'MODULE_NOT_FOUND', `Studio module "${moduleId}" not found.`);
    }
    const nowIso = new Date(nowMs).toISOString();
    const saved = this.store.saveStudioModule({
      ...existing,
      enabled: updates.enabled ?? existing.enabled,
      maintenanceMode: updates.maintenanceMode ?? existing.maintenanceMode,
      maintenanceMessage:
        updates.maintenanceMessage !== undefined
          ? sanitizeLogText(updates.maintenanceMessage)
          : existing.maintenanceMessage,
      updatedAt: nowIso,
      updatedBy: actor.uid
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_STUDIO_MODULE',
      targetType: 'studio_module',
      targetId: moduleId,
      details: `enabled=${saved.enabled} maintenanceMode=${saved.maintenanceMode}`
    });
    return saved;
  }

  private mapAnnouncementCategoryToNotification(
    cat: CmsAnnouncementRecord['category']
  ): NotificationCategory {
    if (cat === 'subscription') return 'subscription';
    if (cat === 'security') return 'security';
    if (cat === 'maintenance' || cat === 'system') return 'system';
    return 'announcement';
  }

  private collectAudienceRecipients(): Array<{ uid: string; planId: PlanId }> {
    const uidSet = new Set<string>();
    for (const u of this.store.listTrackedUsers()) {
      uidSet.add(u.uid);
    }
    for (const uid of this.subscriptionService.store.listTrackedUids?.() ?? []) {
      uidSet.add(uid);
    }
    if (this.notificationService) {
      for (const pref of this.notificationService.store.listAllPreferenceRecords()) {
        uidSet.add(pref.uid);
      }
    }
    return Array.from(uidSet).map((uid) => ({
      uid,
      planId: this.subscriptionService.store.getSubscription(uid)?.planId ?? 'free'
    }));
  }

  private async broadcastAnnouncementIfNeeded(
    actorUid: string,
    record: CmsAnnouncementRecord,
    nowMs: number
  ): Promise<CmsAnnouncementRecord> {
    if (record.status !== 'published' || !this.notificationService) {
      return record;
    }
    const recipients = this.collectAudienceRecipients();
    const summary = await this.notificationService.dispatchAnnouncementBroadcast({
      actorUid,
      announcementId: record.id,
      title: record.title,
      message: record.body,
      category: this.mapAnnouncementCategoryToNotification(record.category),
      severity: record.severity,
      targetAudience: record.targetAudience,
      recipients,
      nowMs
    });
    return this.store.saveAnnouncement({
      ...record,
      broadcastSummary: summary
    });
  }

  async processDueScheduledAnnouncements(nowMs = Date.now()): Promise<number> {
    const settings = this.store.getAppSettings();
    const cms = this.store.getCmsState();
    let promoted = 0;
    for (const ann of cms.announcements) {
      if (ann.status === 'scheduled' && ann.scheduledAt) {
        const scheduledMs = Date.parse(ann.scheduledAt);
        if (
          Number.isFinite(scheduledMs) &&
          scheduledMs <= nowMs &&
          (!settings.requirePreviewBeforeAnnouncementPublish || ann.previewConfirmed)
        ) {
          const nowIso = new Date(nowMs).toISOString();
          const published = this.store.saveAnnouncement({
            ...ann,
            status: 'published',
            publishedAt: nowIso,
            updatedAt: nowIso
          });
          await this.broadcastAnnouncementIfNeeded(ann.authorUid, published, nowMs);
          this.store.appendActivityLog({
            timestamp: nowIso,
            actorUid: ann.authorUid,
            actorRole: 'system',
            action: 'CMS_SCHEDULED_ANNOUNCEMENT_PUBLISHED',
            targetType: 'cms_announcement',
            targetId: ann.id,
            details: `${ann.title} (audience=${ann.targetAudience})`
          });
          promoted += 1;
        }
      }
    }
    return promoted;
  }

  async getCmsContent(nowMs = Date.now()): Promise<CmsContentStateDto> {
    await this.processDueScheduledAnnouncements(nowMs);
    return this.store.getCmsState();
  }

  async createAnnouncement(
    actor: AuthenticatedUser,
    input: {
      title: string;
      body: string;
      severity: 'info' | 'warning' | 'critical';
      category?: 'announcement' | 'maintenance' | 'subscription' | 'security' | 'system';
      targetAudience?: 'all' | 'free' | 'basic' | 'premium';
      scheduledAt?: string | null;
      publish: boolean;
      previewConfirmed: boolean;
    },
    nowMs = Date.now()
  ): Promise<CmsAnnouncementRecord> {
    const settings = this.store.getAppSettings();
    const scheduledMs = input.scheduledAt ? Date.parse(input.scheduledAt) : Number.NaN;
    const isFutureSchedule =
      Boolean(input.scheduledAt) && Number.isFinite(scheduledMs) && scheduledMs > nowMs;

    if (
      (input.publish || isFutureSchedule) &&
      settings.requirePreviewBeforeAnnouncementPublish &&
      !input.previewConfirmed
    ) {
      throw new AppHttpError(
        400,
        'ANNOUNCEMENT_PREVIEW_REQUIRED',
        'Announcements must be previewed and confirmed (previewConfirmed=true) before publishing or scheduling.'
      );
    }

    const nowIso = new Date(nowMs).toISOString();
    const initialStatus: CmsAnnouncementRecord['status'] = isFutureSchedule
      ? 'scheduled'
      : input.publish
        ? 'published'
        : 'draft';

    let saved = this.store.saveAnnouncement({
      id: `ann_${crypto.randomBytes(6).toString('hex')}`,
      title: sanitizeLogText(input.title),
      body: sanitizeLogText(input.body),
      severity: input.severity,
      category: input.category ?? 'announcement',
      targetAudience: input.targetAudience ?? 'all',
      status: initialStatus,
      previewConfirmed: input.previewConfirmed,
      authorUid: actor.uid,
      scheduledAt: input.scheduledAt ?? null,
      publishedAt: initialStatus === 'published' ? nowIso : null,
      cancelledAt: null,
      broadcastSummary: null,
      createdAt: nowIso,
      updatedAt: nowIso
    });

    if (saved.status === 'published') {
      saved = await this.broadcastAnnouncementIfNeeded(actor.uid, saved, nowMs);
    }

    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action:
        saved.status === 'published'
          ? 'CMS_ANNOUNCEMENT_PUBLISHED'
          : saved.status === 'scheduled'
            ? 'CMS_ANNOUNCEMENT_SCHEDULED'
            : 'CMS_ANNOUNCEMENT_DRAFTED',
      targetType: 'cms_announcement',
      targetId: saved.id,
      details: `${saved.title} [audience=${saved.targetAudience}, category=${saved.category}]`
    });
    return saved;
  }

  async editAnnouncement(
    actor: AuthenticatedUser,
    id: string,
    updates: {
      title?: string;
      body?: string;
      severity?: 'info' | 'warning' | 'critical';
      category?: 'announcement' | 'maintenance' | 'subscription' | 'security' | 'system';
      targetAudience?: 'all' | 'free' | 'basic' | 'premium';
      scheduledAt?: string | null;
    },
    nowMs = Date.now()
  ): Promise<CmsAnnouncementRecord> {
    const existing = this.store.getAnnouncement(id);
    if (!existing) {
      throw new AppHttpError(404, 'ANNOUNCEMENT_NOT_FOUND', 'Announcement not found.');
    }
    const nowIso = new Date(nowMs).toISOString();
    const saved = this.store.saveAnnouncement({
      ...existing,
      title: updates.title !== undefined ? sanitizeLogText(updates.title) : existing.title,
      body: updates.body !== undefined ? sanitizeLogText(updates.body) : existing.body,
      severity: updates.severity ?? existing.severity,
      category: updates.category ?? existing.category,
      targetAudience: updates.targetAudience ?? existing.targetAudience,
      scheduledAt: updates.scheduledAt !== undefined ? updates.scheduledAt : existing.scheduledAt,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_ANNOUNCEMENT_EDITED',
      targetType: 'cms_announcement',
      targetId: id,
      details: `${saved.title} [audience=${saved.targetAudience}]`
    });
    return saved;
  }

  async updateAnnouncementStatus(
    actor: AuthenticatedUser,
    id: string,
    input: {
      status: 'draft' | 'scheduled' | 'published' | 'cancelled';
      previewConfirmed: boolean;
      scheduledAt?: string | null;
    },
    nowMs = Date.now()
  ): Promise<CmsAnnouncementRecord> {
    const existing = this.store.getAnnouncement(id);
    if (!existing) {
      throw new AppHttpError(404, 'ANNOUNCEMENT_NOT_FOUND', 'Announcement not found.');
    }
    const settings = this.store.getAppSettings();
    const effectivePreviewConfirmed = input.previewConfirmed || existing.previewConfirmed;
    if (
      (input.status === 'published' || input.status === 'scheduled') &&
      settings.requirePreviewBeforeAnnouncementPublish &&
      !effectivePreviewConfirmed
    ) {
      throw new AppHttpError(
        400,
        'ANNOUNCEMENT_PREVIEW_REQUIRED',
        'Preview confirmation is required before publishing or scheduling this announcement.'
      );
    }
    if (input.status === 'scheduled') {
      const targetSched = input.scheduledAt ?? existing.scheduledAt;
      if (!targetSched || !Number.isFinite(Date.parse(targetSched))) {
        throw new AppHttpError(
          400,
          'SCHEDULED_AT_REQUIRED',
          'A valid scheduledAt ISO timestamp is required to schedule an announcement.'
        );
      }
    }
    const nowIso = new Date(nowMs).toISOString();
    let saved = this.store.saveAnnouncement({
      ...existing,
      status: input.status,
      previewConfirmed: effectivePreviewConfirmed,
      scheduledAt:
        input.scheduledAt !== undefined
          ? input.scheduledAt
          : input.status === 'published' || input.status === 'draft'
            ? existing.scheduledAt
            : existing.scheduledAt,
      publishedAt: input.status === 'published' ? existing.publishedAt ?? nowIso : null,
      cancelledAt: input.status === 'cancelled' ? nowIso : null,
      updatedAt: nowIso
    });
    if (saved.status === 'published') {
      saved = await this.broadcastAnnouncementIfNeeded(actor.uid, saved, nowMs);
    }
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_ANNOUNCEMENT_STATUS_UPDATED',
      targetType: 'cms_announcement',
      targetId: id,
      details: `status=${saved.status}`
    });
    return saved;
  }

  updateMaintenanceNotice(
    actor: AuthenticatedUser,
    input: { enabled: boolean; title: string; message: string; estimatedEndAt: string | null },
    nowMs = Date.now()
  ) {
    const nowIso = new Date(nowMs).toISOString();
    const saved = this.store.setMaintenanceNotice({
      enabled: input.enabled,
      title: sanitizeLogText(input.title),
      message: sanitizeLogText(input.message),
      estimatedEndAt: input.estimatedEndAt,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_MAINTENANCE_NOTICE_UPDATED',
      targetType: 'cms_maintenance',
      targetId: 'notice',
      details: `enabled=${saved.enabled}`
    });
    return saved;
  }

  upsertFaq(
    actor: AuthenticatedUser,
    input: { id?: string; question: string; answer: string; category: string; published: boolean },
    nowMs = Date.now()
  ): CmsFaqRecord {
    const nowIso = new Date(nowMs).toISOString();
    const saved = this.store.upsertFaq({
      id: input.id || `faq_${crypto.randomBytes(5).toString('hex')}`,
      question: sanitizeLogText(input.question),
      answer: sanitizeLogText(input.answer),
      category: sanitizeLogText(input.category),
      published: input.published,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_FAQ_SAVED',
      targetType: 'cms_faq',
      targetId: saved.id,
      details: saved.question
    });
    return saved;
  }

  upsertHelpArticle(
    actor: AuthenticatedUser,
    input: { id?: string; title: string; category: string; summary: string; published: boolean },
    nowMs = Date.now()
  ): CmsHelpArticleRecord {
    const nowIso = new Date(nowMs).toISOString();
    const saved = this.store.upsertHelpArticle({
      id: input.id || `help_${crypto.randomBytes(5).toString('hex')}`,
      title: sanitizeLogText(input.title),
      category: sanitizeLogText(input.category),
      summary: sanitizeLogText(input.summary),
      published: input.published,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_HELP_ARTICLE_SAVED',
      targetType: 'cms_help',
      targetId: saved.id,
      details: saved.title
    });
    return saved;
  }

  updateLegalLinks(
    actor: AuthenticatedUser,
    input: { termsUrl?: string; privacyPolicyUrl?: string; supportEmail?: string },
    nowMs = Date.now()
  ): CmsLegalLinksRecord {
    const existing = this.store.getCmsState().legalLinks;
    const nowIso = new Date(nowMs).toISOString();
    const updated = this.store.updateLegalLinks({
      termsUrl: input.termsUrl ?? existing.termsUrl,
      privacyPolicyUrl: input.privacyPolicyUrl ?? existing.privacyPolicyUrl,
      supportEmail: input.supportEmail ?? existing.supportEmail,
      updatedAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_LEGAL_LINKS_UPDATED',
      targetType: 'cms_legal',
      targetId: 'links',
      details: `termsConfigured=${Boolean(updated.termsUrl)} privacyConfigured=${Boolean(updated.privacyPolicyUrl)}`
    });
    return updated;
  }

  createNotification(
    actor: AuthenticatedUser,
    input: { title: string; message: string; targetSegment: 'all' | 'free' | 'paid'; active: boolean },
    nowMs = Date.now()
  ): CmsNotificationRecord {
    const nowIso = new Date(nowMs).toISOString();
    const created = this.store.createNotification({
      id: `notif_${crypto.randomBytes(5).toString('hex')}`,
      title: sanitizeLogText(input.title),
      message: sanitizeLogText(input.message),
      targetSegment: input.targetSegment,
      active: input.active,
      createdAt: nowIso
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'CMS_NOTIFICATION_CREATED',
      targetType: 'cms_notification',
      targetId: created.id,
      details: `segment=${created.targetSegment}`
    });
    return created;
  }

  async getAnalyticsReport(fromDate: string, toDate: string): Promise<AdminAnalyticsReportDto> {
    const users = await this.buildUserSummaries();
    const startMs = Date.parse(`${fromDate}T00:00:00Z`);
    const endMs = Date.parse(`${toDate}T23:59:59.999Z`);

    const subStats = this.subscriptionService.store.getAdminStats();
    const payments = this.subscriptionService.store.searchPayments({ limit: 200 });
    const providers = this.listProviders();
    const telemetryBuckets = this.store.getDailyTelemetryRange(fromDate, toDate);
    const systemErrorsInRange = this.store
      .listSystemLogs({ limit: 200 })
      .filter((l) => {
        const ts = Date.parse(l.timestamp);
        return l.level === 'error' && ts >= startMs && ts <= endMs;
      }).length;

    const dailySeries: AnalyticsDailyBucket[] = telemetryBuckets.map((bucket) => {
      const dayUsers = users.filter((u) => u.createdAt.slice(0, 10) === bucket.date).length;
      const dayVerifiedPayments = payments.filter(
        (p) => p.lifecycleState === 'SUCCESS' && (p.verifiedAt ?? p.updatedAt).slice(0, 10) === bucket.date
      );
      const dayRevenueBdt = dayVerifiedPayments
        .filter((p) => p.currency === 'BDT')
        .reduce((acc, p) => acc + p.amount, 0);

      return {
        date: bucket.date,
        newTrackedUsers: dayUsers,
        activeRequests: bucket.totalRequests,
        aiRequests: bucket.aiRequests,
        failedRequests: bucket.failedRequests,
        verifiedPayments: dayVerifiedPayments.length,
        verifiedRevenueBdt: dayRevenueBdt
      };
    });

    const verifiedPaymentsInRange = payments.filter((p) => {
      const ts = Date.parse(p.verifiedAt ?? p.updatedAt);
      return p.lifecycleState === 'SUCCESS' && ts >= startMs && ts <= endMs;
    });
    const failedPaymentsInRange = payments.filter((p) => {
      const ts = Date.parse(p.updatedAt);
      return p.lifecycleState === 'FAILED' && ts >= startMs && ts <= endMs;
    });

    const revenueByCurrency: Record<string, number> = {};
    for (const p of verifiedPaymentsInRange) {
      revenueByCurrency[p.currency] = (revenueByCurrency[p.currency] ?? 0) + p.amount;
    }

    return {
      fromDate,
      toDate,
      summary: {
        totalTrackedUsers: users.length,
        activeUsersInRange: users.filter((u) => {
          const ts = Date.parse(u.lastActiveAt);
          return ts >= startMs && ts <= endMs;
        }).length,
        totalAiRequests: dailySeries.reduce((acc, d) => acc + d.aiRequests, 0),
        totalFailedRequests: dailySeries.reduce((acc, d) => acc + d.failedRequests, 0),
        totalSystemErrors: systemErrorsInRange,
        totalCreditsRemaining: subStats.totalCreditsRemainingAcrossUsers,
        totalCreditsSpent: subStats.totalCreditsSpentAcrossUsers,
        verifiedPaymentsCount: verifiedPaymentsInRange.length,
        verifiedRevenueByCurrency: revenueByCurrency,
        failedPaymentsCount: failedPaymentsInRange.length
      },
      providerBreakdown: providers.map((p) => ({
        providerId: p.providerId,
        displayName: p.displayName,
        requestsCount: p.requestsCount,
        failuresCount: p.failuresCount,
        avgLatencyMs: p.avgLatencyMs
      })),
      subscriptionDistribution: subStats.subscriptionsByPlan,
      dailySeries
    };
  }

  async exportAnalyticsCsv(
    actor: AuthenticatedUser,
    fromDate: string,
    toDate: string
  ): Promise<string> {
    const report = await this.getAnalyticsReport(fromDate, toDate);
    this.store.appendActivityLog({
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_EXPORT_ANALYTICS_CSV',
      targetType: 'analytics',
      targetId: `${fromDate}:${toDate}`,
      details: 'Exported sanitized analytics summary CSV without user prompts or PII.'
    });

    const rows: string[] = [
      [
        'section',
        'date_or_key',
        'new_tracked_users',
        'active_requests',
        'ai_requests',
        'failed_requests',
        'verified_payments',
        'verified_revenue_bdt'
      ]
        .map(csvEscape)
        .join(',')
    ];

    for (const day of report.dailySeries) {
      rows.push(
        [
          'daily',
          day.date,
          day.newTrackedUsers,
          day.activeRequests,
          day.aiRequests,
          day.failedRequests,
          day.verifiedPayments,
          day.verifiedRevenueBdt
        ]
          .map(csvEscape)
          .join(',')
      );
    }

    for (const prov of report.providerBreakdown) {
      rows.push(
        [
          'provider',
          prov.providerId,
          '',
          '',
          prov.requestsCount,
          prov.failuresCount,
          '',
          ''
        ]
          .map(csvEscape)
          .join(',')
      );
    }

    for (const planId of ['free', 'basic', 'premium'] as const) {
      rows.push(
        [
          'subscription_plan',
          planId,
          report.subscriptionDistribution[planId] ?? 0,
          '',
          '',
          '',
          '',
          ''
        ]
          .map(csvEscape)
          .join(',')
      );
    }

    return `${rows.join('\n')}\n`;
  }

  getSystemHealth(nowMs = Date.now()): AdminSystemHealthDto {
    const providers = this.listProviders();
    const configured = providers.filter((p) => p.hasApiKey).length;
    const enabled = providers.filter((p) => p.enabled).length;
    const jobs = this.jobCountsProvider();
    const security24hCutoff = nowMs - 86_400_000;
    const securityEvents24h = this.store
      .listSystemLogs({ level: 'security', limit: 200 })
      .filter((e) => Date.parse(e.timestamp) >= security24hCutoff).length;

    return {
      timestamp: new Date(nowMs).toISOString(),
      backendStatus: 'ok',
      serviceName: this.env.serviceName,
      appVersion: this.env.admin?.appVersion ?? '1.22.0',
      nodeVersion: process.version,
      environment: this.env.nodeEnv,
      uptimeSeconds: Math.round(process.uptime()),
      database: {
        firestoreConfigured: Boolean(this.env.firebaseProjectId),
        firestoreProjectIdMasked: maskUid(this.env.firebaseProjectId),
        storageMode: 'in_memory_runtime',
        connectivityStatus: this.env.firebaseProjectId
          ? 'configured_unverified'
          : 'in_memory_active',
        note: this.env.firebaseProjectId
          ? 'FIREBASE_PROJECT_ID is configured; runtime backend stores remain in-memory unless an external DB adapter is attached.'
          : 'Running on validated in-memory runtime stores; persistent external DB not attached.'
      },
      providersSummary: {
        total: providers.length,
        configured,
        enabled,
        unconfigured: providers.length - configured
      },
      backgroundJobs: {
        ...jobs,
        unavailableExternalQueues: [
          'Distributed persistent job queue (Redis/Cloud Tasks) is not attached; job counts reflect active in-memory worker stores.'
        ]
      },
      securitySummary: {
        activeAdminSessions: this.store.countActiveSessions(nowMs),
        suspendedUsersCount: this.store
          .listTrackedUsers()
          .filter((u) => u.status === 'suspended').length,
        securityEvents24h
      }
    };
  }

  getSystemLogs(filters?: { level?: SanitizedSystemLogEntry['level']; limit?: number }) {
    return this.store.listSystemLogs(filters);
  }

  getSettings(): AdminAppSettingsDto {
    return this.store.getAppSettings();
  }

  updateSettings(
    actor: AuthenticatedUser,
    updates: Partial<Omit<AdminAppSettingsDto, 'updatedAt' | 'updatedBy'>>,
    nowMs = Date.now()
  ): AdminAppSettingsDto {
    const existing = this.store.getAppSettings();
    const nowIso = new Date(nowMs).toISOString();
    const saved = this.store.saveAppSettings({
      ...existing,
      ...updates,
      enabledLanguages: updates.enabledLanguages ?? existing.enabledLanguages,
      updatedAt: nowIso,
      updatedBy: actor.uid
    });
    this.store.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_APP_SETTINGS',
      targetType: 'app_settings',
      targetId: 'global',
      details: `appName="${saved.appName}" maintenance=${saved.globalMaintenanceMode} lang=${saved.defaultLanguage}`
    });
    return saved;
  }

  getNotificationHistory(limit = 100) {
    if (!this.notificationService) {
      return {
        providerStatus: {
          push: {
            providerId: 'fcm_v1',
            enabled: false,
            configured: false,
            status: 'unconfigured',
            message: 'Push notification service not attached.'
          },
          email: {
            providerId: 'unconfigured',
            enabled: false,
            configured: false,
            status: 'unconfigured',
            message: 'Email notification service not attached.'
          }
        },
        deliveryLogs: [],
        auditLogs: [],
        announcements: this.store.getCmsState().announcements
      };
    }
    const history = this.notificationService.getAdminNotificationHistory(limit);
    return {
      ...history,
      announcements: this.store.getCmsState().announcements
    };
  }

  getAuditLogs(limit = 100): AdminActivityLogEntry[] {
    return this.store.listActivityLogs(limit);
  }

  getPublicAppStatus(): PublicAppStatusDto {
    const settings = this.store.getAppSettings();
    const cms = this.store.getCmsState();
    const modules = this.store.listStudioModules();
    const disabledModules = modules.filter((m) => !m.enabled).map((m) => m.id);
    const maintenanceModules = modules.filter((m) => m.maintenanceMode).map((m) => m.id);

    const maintenanceMode = settings.globalMaintenanceMode || cms.maintenanceNotice.enabled;
    const maintenanceMessage = cms.maintenanceNotice.enabled
      ? cms.maintenanceNotice.message
      : settings.maintenanceBanner;

    return {
      appName: settings.appName,
      tagline: settings.tagline,
      defaultLanguage: settings.defaultLanguage,
      enabledLanguages: settings.enabledLanguages,
      maintenanceMode,
      maintenanceMessage,
      disabledModules,
      maintenanceModules,
      publishedAnnouncements: cms.announcements.filter((a) => a.status === 'published'),
      activeNotifications: settings.notificationsEnabled
        ? cms.inAppNotifications.filter((n) => n.active)
        : [],
      legalLinks: cms.legalLinks,
      faqs: cms.faqs.filter((f) => f.published),
      helpArticles: cms.helpArticles.filter((h) => h.published)
    };
  }
}

export function resolveModuleIdForPath(reqPath: string): StudioModuleId | null {
  if (reqPath.startsWith('/api/v1/chat') || reqPath.startsWith('/api/v1/conversations')) {
    return 'ai_chat';
  }
  if (
    reqPath === '/api/v1/images/edit' ||
    reqPath === '/api/v1/images/variations' ||
    reqPath === '/api/v1/images/background-remove' ||
    reqPath === '/api/v1/images/upscale' ||
    reqPath === '/api/v1/image/edit' ||
    reqPath === '/api/v1/image/variations' ||
    reqPath === '/api/v1/image/background-remove' ||
    reqPath === '/api/v1/image/upscale'
  ) {
    return 'advanced_image_studio';
  }
  if (reqPath.startsWith('/api/v1/images') || reqPath.startsWith('/api/v1/image/')) {
    return 'image_studio';
  }
  if (reqPath.startsWith('/api/v1/videos') || reqPath.startsWith('/api/v1/video-edit')) {
    return 'video_studio';
  }
  if (
    reqPath.startsWith('/api/v1/audio') ||
    reqPath.startsWith('/api/v1/voice') ||
    reqPath.startsWith('/api/v1/subtitles')
  ) {
    return 'voice_studio';
  }
  if (reqPath.startsWith('/api/v1/research')) return 'research_studio';
  if (reqPath.startsWith('/api/v1/coding')) return 'coding_studio';
  if (reqPath.startsWith('/api/v1/translation')) return 'translation_studio';
  if (reqPath.startsWith('/api/v1/files')) return 'file_analysis_studio';
  if (reqPath.startsWith('/api/v1/writing')) return 'writing_studio';
  if (reqPath.startsWith('/api/v1/study')) return 'study_studio';
  if (reqPath.startsWith('/api/v1/productivity')) return 'productivity_studio';
  if (reqPath.startsWith('/api/v1/workspace')) return 'workspace_projects';
  return null;
}
