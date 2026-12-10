import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  AccountDeletionReceiptDto,
  BackupSnapshotMetadataDto,
  PrivacyOverviewDto,
  PublicUserSessionDto,
  SecurityDashboardDto,
  SecurityEventType,
  SecurityIncidentRecord,
  SecuritySeverity,
  SystemRole,
  UserDataExportDto
} from '../types/security.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { InMemoryAdminStore, maskUid, redactEmail, sanitizeLogText } from './admin.store.ts';
import type { ConversationStore } from './conversation.store.ts';
import type { FileAnalysisStore } from './fileAnalysis.store.ts';
import type { ImageHistoryStore } from './imageHistory.store.ts';
import type { NotificationService } from './notification.service.ts';
import type { NotificationStore } from './notification.store.ts';
import { InMemorySecurityStore, hashTokenForSession, maskIpAddress, summarizeUserAgent } from './security.store.ts';
import type { InMemorySupportStore } from './support.store.ts';
import type { SubscriptionService } from './subscription.service.ts';
import { InMemorySubscriptionStore } from './subscription.store.ts';

const ROLE_WEIGHT: Record<SystemRole, number> = {
  user: 0,
  support: 1,
  admin: 2,
  owner: 3
};

export interface SecurityServiceDeps {
  securityStore: InMemorySecurityStore;
  adminStore: InMemoryAdminStore;
  subscriptionService: SubscriptionService;
  conversationStore: ConversationStore;
  fileAnalysisStore: FileAnalysisStore;
  imageHistoryStore: ImageHistoryStore;
  notificationStore: NotificationStore;
  notificationService: NotificationService;
  supportStore?: InMemorySupportStore;
  env: BackendEnvironment;
}

export class SecurityService {
  readonly store: InMemorySecurityStore;
  private readonly adminStore: InMemoryAdminStore;
  private readonly subscriptionService: SubscriptionService;
  private readonly conversationStore: ConversationStore;
  private readonly fileAnalysisStore: FileAnalysisStore;
  private readonly imageHistoryStore: ImageHistoryStore;
  private readonly notificationStore: NotificationStore;
  private readonly notificationService: NotificationService;
  private supportStore?: InMemorySupportStore;
  private readonly env: BackendEnvironment;

  constructor(deps: SecurityServiceDeps) {
    this.store = deps.securityStore;
    this.adminStore = deps.adminStore;
    this.subscriptionService = deps.subscriptionService;
    this.conversationStore = deps.conversationStore;
    this.fileAnalysisStore = deps.fileAnalysisStore;
    this.imageHistoryStore = deps.imageHistoryStore;
    this.notificationStore = deps.notificationStore;
    this.notificationService = deps.notificationService;
    this.supportStore = deps.supportStore;
    this.env = deps.env;
  }

  setSupportStore(supportStore: InMemorySupportStore): void {
    this.supportStore = supportStore;
  }

  resolveRole(user: AuthenticatedUser): SystemRole {
    if (user.isDevBypass) return 'user';
    const owner = this.adminStore.getOwnerCredential();
    if (owner && owner.ownerUid === user.uid) {
      return 'owner';
    }
    const adminUids = this.env.subscription?.adminUids ?? [];
    if (adminUids.includes(user.uid)) {
      return 'owner';
    }
    const assigned = this.store.getRoleAssignment(user.uid);
    if (assigned) {
      return assigned.role;
    }
    const adminEmails = this.env.subscription?.adminEmails ?? [];
    if (
      user.isAdmin === true ||
      (user.email && adminEmails.some((e) => e.toLowerCase() === user.email!.toLowerCase()))
    ) {
      return 'admin';
    }
    return 'user';
  }

  hasAdminPortalAccess(user: AuthenticatedUser): boolean {
    const role = this.resolveRole(user);
    return role === 'owner' || role === 'admin' || role === 'support';
  }

  hasRoleAtLeast(user: AuthenticatedUser, minimum: SystemRole): boolean {
    return ROLE_WEIGHT[this.resolveRole(user)] >= ROLE_WEIGHT[minimum];
  }

  requireRole(user: AuthenticatedUser, minimum: SystemRole, endpoint: string, ip?: string): SystemRole {
    const actual = this.resolveRole(user);
    if (ROLE_WEIGHT[actual] < ROLE_WEIGHT[minimum]) {
      this.store.appendSecurityEvent({
        type: actual === 'user' ? 'unauthorized_admin_access' : 'privilege_escalation_blocked',
        severity: 'high',
        uid: user.uid,
        endpoint,
        ipMasked: maskIpAddress(ip),
        summary: `Blocked ${actual} access to ${endpoint} requiring ${minimum}`
      });
      this.adminStore.appendSystemLog({
        level: 'security',
        category: 'security',
        code: minimum === 'owner' ? 'OWNER_ROLE_REQUIRED' : 'INSUFFICIENT_ROLE',
        endpoint,
        statusCode: 403,
        message: `Role "${actual}" denied on ${endpoint} (requires "${minimum}")`
      });
      if (actual !== 'user' || minimum === 'owner') {
        this.store.createOrUpdateIncident({
          title: `Unauthorized ${minimum} escalation blocked`,
          category: actual === 'user' ? 'unauthorized_admin_access' : 'privilege_escalation_blocked',
          severity: 'high',
          summary: `Account ${maskUid(user.uid)} with role "${actual}" attempted ${endpoint} requiring "${minimum}".`,
          affectedUid: user.uid
        });
      }
      throw new AppHttpError(
        403,
        minimum === 'owner' ? 'OWNER_ROLE_REQUIRED' : 'INSUFFICIENT_ROLE',
        `Access denied. Role "${minimum}" or higher is required for this action.`
      );
    }
    return actual;
  }

  assignRole(
    actor: AuthenticatedUser,
    targetUid: string,
    targetRole: SystemRole,
    reason: string,
    ip?: string,
    nowMs = Date.now()
  ) {
    this.requireRole(actor, 'owner', '/api/v1/admin/security/roles', ip);
    if (actor.uid === targetUid && targetRole !== 'owner') {
      throw new AppHttpError(
        400,
        'SELF_DEMOTION_FORBIDDEN',
        'Owner cannot demote their own active owner role.'
      );
    }
    const cleanUid = targetUid.trim();
    if (!cleanUid) {
      throw new AppHttpError(400, 'INVALID_UID', 'Target uid is required.');
    }
    const nowIso = new Date(nowMs).toISOString();
    const record = this.store.setRoleAssignment({
      uid: cleanUid,
      role: targetRole,
      assignedByUid: actor.uid,
      reason: sanitizeLogText(reason || `Assigned role ${targetRole}`),
      updatedAt: nowIso
    });
    this.store.appendSecurityEvent({
      type: 'role_changed',
      severity: 'info',
      uid: cleanUid,
      endpoint: '/api/v1/admin/security/roles',
      ipMasked: maskIpAddress(ip),
      summary: `Owner ${maskUid(actor.uid)} updated role for ${maskUid(cleanUid)} -> ${targetRole}`,
      timestamp: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'RBAC_ROLE_ASSIGNED',
      targetType: 'rbac_role',
      targetId: cleanUid,
      details: `role=${targetRole} reason=${record.reason}`
    });
    return {
      uid: cleanUid,
      uidMasked: maskUid(cleanUid),
      role: targetRole,
      updatedAt: nowIso
    };
  }

  async validateAndTrackUserSession(params: {
    user: AuthenticatedUser;
    rawToken: string;
    ip?: string;
    userAgent?: string;
    tokenIatMs?: number;
    nowMs?: number;
  }): Promise<void> {
    const nowMs = params.nowMs ?? Date.now();
    if (!params.rawToken || params.user.isDevBypass) {
      return;
    }

    const tokenHash = hashTokenForSession(params.rawToken);
    const ipMasked = maskIpAddress(params.ip);
    const userAgentSummary = summarizeUserAgent(params.userAgent);
    const fingerprintHash = crypto
      .createHash('sha256')
      .update(`${ipMasked}|${userAgentSummary}`)
      .digest('hex')
      .slice(0, 16);

    if (this.store.isTokenHashRevoked(tokenHash)) {
      this.store.appendSecurityEvent({
        type: 'session_revoked',
        severity: 'warning',
        uid: params.user.uid,
        endpoint: '/api/v1/auth',
        ipMasked,
        summary: `Rejected explicitly revoked session token for ${maskUid(params.user.uid)}`
      });
      throw new AppHttpError(
        401,
        'SESSION_REVOKED',
        'This session has been signed out. Please sign in again.'
      );
    }

    const revokedBefore = this.store.getRevokedBeforeMs(params.user.uid);
    if (
      revokedBefore > 0 &&
      typeof params.tokenIatMs === 'number' &&
      Number.isFinite(params.tokenIatMs) &&
      params.tokenIatMs < revokedBefore
    ) {
      this.store.appendSecurityEvent({
        type: 'session_revoked',
        severity: 'warning',
        uid: params.user.uid,
        endpoint: '/api/v1/auth',
        ipMasked,
        summary: `Rejected pre-revocation JWT issued before logout-all for ${maskUid(params.user.uid)}`
      });
      throw new AppHttpError(
        401,
        'SESSION_REVOKED',
        'All prior sessions were signed out. Please re-authenticate.'
      );
    }

    const existing = this.store.getSessionByTokenHash(tokenHash);
    if (existing) {
      if (existing.revokedAt) {
        throw new AppHttpError(401, 'SESSION_REVOKED', 'Session has been revoked.');
      }
      const expMs = Date.parse(existing.expiresAt);
      if (Number.isFinite(expMs) && nowMs > expMs) {
        this.store.appendSecurityEvent({
          type: 'session_expired',
          severity: 'info',
          uid: params.user.uid,
          endpoint: '/api/v1/auth',
          ipMasked,
          summary: `Session expired for ${maskUid(params.user.uid)}`
        });
        throw new AppHttpError(401, 'SESSION_EXPIRED', 'Your session has expired. Please sign in again.');
      }
    }

    this.store.clearFailedAuthAttempts(params.ip || params.user.uid);

    const upsert = this.store.upsertUserSession({
      uid: params.user.uid,
      tokenHash,
      ipMasked,
      userAgentSummary,
      fingerprintHash,
      nowMs
    });

    if (upsert.isNewSession) {
      this.store.appendAccountActivity({
        uid: params.user.uid,
        action: upsert.isNewDeviceFingerprint ? 'suspicious_login_detected' : 'session_started',
        ipMasked,
        deviceLabel: userAgentSummary,
        details: upsert.isNewDeviceFingerprint
          ? 'Sign-in from a new device or network fingerprint.'
          : 'Authenticated session verified.',
        timestamp: new Date(nowMs).toISOString()
      });

      if (upsert.isNewDeviceFingerprint) {
        this.store.appendSecurityEvent({
          type: 'suspicious_login',
          severity: 'warning',
          uid: params.user.uid,
          endpoint: '/api/v1/auth',
          ipMasked,
          summary: `New device or IP fingerprint detected for ${maskUid(params.user.uid)} (${userAgentSummary})`,
          timestamp: new Date(nowMs).toISOString()
        });
        await this.notificationService.dispatchToUser(
          {
            uid: params.user.uid,
            eventKey: `suspicious_login:${upsert.session.sessionId}`,
            category: 'security',
            severity: 'critical',
            localizedKey: 'security.alert',
            localizedParams: {
              summary: `New sign-in detected from ${ipMasked} (${userAgentSummary}). Use Logout All Devices if this was not you.`
            },
            actionRoute: 'privacy_center',
            forceCriticalSecurity: true
          },
          nowMs
        );
      }
    }
  }

  recordAuthFailure(ip: string | undefined, endpoint: string, code: string, nowMs = Date.now()): void {
    const ipMasked = maskIpAddress(ip);
    const key = ip || 'anonymous';
    const count = this.store.recordFailedAuthAttempt(key, nowMs);
    this.store.appendSecurityEvent({
      type: 'auth_failed',
      severity: count >= 5 ? 'high' : 'warning',
      uid: null,
      endpoint,
      ipMasked,
      summary: `Authentication failed (${code}) on ${endpoint} [attempt #${count}]`,
      timestamp: new Date(nowMs).toISOString()
    });
    if (count === 5) {
      this.store.createOrUpdateIncident({
        title: 'Repeated authentication failures detected',
        category: 'auth_failed',
        severity: 'high',
        summary: `5 consecutive authentication failures from subnet ${ipMasked} targeting ${endpoint}.`,
        nowIso: new Date(nowMs).toISOString()
      });
    }
  }

  recordRateLimitAbuse(uid: string | undefined, ip: string | undefined, endpoint: string, nowMs = Date.now()): void {
    this.store.appendSecurityEvent({
      type: 'rate_limit_abuse',
      severity: 'warning',
      uid: uid ?? null,
      endpoint,
      ipMasked: maskIpAddress(ip),
      summary: `Rate limit triggered on ${endpoint}`,
      timestamp: new Date(nowMs).toISOString()
    });
  }

  recordUploadBlocked(uid: string, fileName: string, code: string, ip?: string): void {
    this.store.appendSecurityEvent({
      type: 'upload_blocked',
      severity: 'warning',
      uid,
      endpoint: '/api/v1/files/register',
      ipMasked: maskIpAddress(ip),
      summary: `Blocked unsafe upload "${sanitizeLogText(fileName).slice(0, 60)}" (${code})`
    });
  }

  recordWebhookSecurityFailure(providerId: string, endpoint: string, code: string, ip?: string): void {
    this.store.appendSecurityEvent({
      type: 'webhook_signature_failed',
      severity: 'high',
      uid: null,
      endpoint,
      ipMasked: maskIpAddress(ip),
      summary: `Webhook verification failure (${code}) for provider=${providerId}`
    });
    this.store.createOrUpdateIncident({
      title: 'Payment webhook signature verification failed',
      category: 'webhook_signature_failed',
      severity: 'high',
      summary: `Rejected unverified webhook payload for provider "${providerId}" with code ${code}.`
    });
  }

  listUserSessions(user: AuthenticatedUser, currentRawToken: string, nowMs = Date.now()): PublicUserSessionDto[] {
    const currentHash = currentRawToken ? hashTokenForSession(currentRawToken) : '';
    return this.store.listSessionsForUser(user.uid).map((s) => {
      const expMs = Date.parse(s.expiresAt);
      const status: PublicUserSessionDto['status'] = s.revokedAt
        ? 'revoked'
        : Number.isFinite(expMs) && nowMs > expMs
          ? 'expired'
          : 'active';
      return {
        sessionId: s.sessionId,
        deviceLabel: s.deviceLabel,
        ipMasked: s.ipMasked,
        isCurrent: Boolean(currentHash && s.tokenHash === currentHash && status === 'active'),
        createdAt: s.createdAt,
        lastActiveAt: s.lastActiveAt,
        expiresAt: s.expiresAt,
        status
      };
    });
  }

  logoutCurrentDevice(
    user: AuthenticatedUser,
    rawToken: string,
    ip?: string,
    userAgent?: string,
    nowMs = Date.now()
  ): { revoked: boolean } {
    if (!rawToken) {
      return { revoked: false };
    }
    const tokenHash = hashTokenForSession(rawToken);
    const revoked = this.store.revokeSessionByTokenHash(user.uid, tokenHash, 'Signed out from current device', nowMs);
    this.store.appendAccountActivity({
      uid: user.uid,
      action: 'logout_current',
      ipMasked: maskIpAddress(ip),
      deviceLabel: summarizeUserAgent(userAgent),
      details: 'Signed out current session token cleanly.',
      timestamp: new Date(nowMs).toISOString()
    });
    this.store.appendSecurityEvent({
      type: 'session_revoked',
      severity: 'info',
      uid: user.uid,
      endpoint: '/api/v1/security/logout-current',
      ipMasked: maskIpAddress(ip),
      summary: `User ${maskUid(user.uid)} signed out current device`,
      timestamp: new Date(nowMs).toISOString()
    });
    return { revoked };
  }

  async logoutAllDevices(
    user: AuthenticatedUser,
    ip?: string,
    userAgent?: string,
    nowMs = Date.now()
  ): Promise<{ revokedSessionsCount: number; revokedBeforeIso: string }> {
    const revokedSessionsCount = this.store.revokeAllSessionsForUser(
      user.uid,
      'User triggered Logout All Devices',
      nowMs
    );
    const nowIso = new Date(nowMs).toISOString();
    this.store.appendAccountActivity({
      uid: user.uid,
      action: 'logout_all',
      ipMasked: maskIpAddress(ip),
      deviceLabel: summarizeUserAgent(userAgent),
      details: `Revoked ${revokedSessionsCount} tracked session(s) and invalidated older tokens.`,
      timestamp: nowIso
    });
    this.store.appendSecurityEvent({
      type: 'session_revoked',
      severity: 'info',
      uid: user.uid,
      endpoint: '/api/v1/security/logout-all',
      ipMasked: maskIpAddress(ip),
      summary: `Logout All Devices executed by ${maskUid(user.uid)}`,
      timestamp: nowIso
    });
    await this.notificationService.dispatchToUser(
      {
        uid: user.uid,
        eventKey: `logout_all:${user.uid}:${nowMs}`,
        category: 'security',
        severity: 'warning',
        localizedKey: 'security.alert',
        localizedParams: {
          summary: 'All active sessions were signed out across your devices.'
        },
        actionRoute: 'privacy_center',
        forceCriticalSecurity: true
      },
      nowMs
    );
    return { revokedSessionsCount, revokedBeforeIso: nowIso };
  }

  async getPrivacyOverview(user: AuthenticatedUser, nowMs = Date.now()): Promise<PrivacyOverviewDto> {
    const { subscription } = await this.subscriptionService.ensureInitializedUser(user.uid, nowMs);
    const convPage = await this.conversationStore.listConversations(user.uid, { limit: 200, includeArchived: true });
    const files = await this.fileAnalysisStore.listFiles(user.uid);
    const analyses = await this.fileAnalysisStore.listHistory(user.uid);
    const images = await this.imageHistoryStore.listEntries(user.uid, { limit: 200 });
    const notifications = this.notificationStore.listNotificationsForUser(user.uid);
    const payments = this.subscriptionService.store.listUserPayments(user.uid);
    const activeSessions = this.store
      .listSessionsForUser(user.uid)
      .filter((s) => !s.revokedAt && Date.parse(s.expiresAt) > nowMs).length;

    const appSettings = this.adminStore.getAppSettings();
    const aiConfigured = this.env.providerKeys.gemini || this.env.providerKeys.openai || this.env.providerKeys.anthropic || this.env.providerKeys.deepseek;
    const paymentStatus = this.subscriptionService.getPaymentProviderStatus();

    return {
      uid: user.uid,
      email: user.email ?? null,
      role: this.resolveRole(user),
      accountCreatedAt: subscription.createdAt,
      dataRetentionDays: {
        uploadedFilesDays: 7,
        privacyAccountDataDays: appSettings.privacyRetentionDays,
        deletedAccountLedgerHandling:
          'When you delete your account, chats, uploaded files, images, notifications, and profile records are permanently erased. Any historical financial payment records retain an anonymized reference ID (no email/uid) for accounting compliance.'
      },
      collectedCategories: [
        {
          category: 'Account Identity (Firebase UID, Email)',
          purpose: 'Authenticate requests and isolate your private workspace per user.',
          storageLocation: 'Firebase Authentication & Firestore profile',
          userControllable: true
        },
        {
          category: 'AI Chat Conversations & Prompts',
          purpose: 'Provide multi-turn AI responses and sync conversation history across screens.',
          storageLocation: 'Device local Room database & per-user Firestore/backend conversation store',
          userControllable: true
        },
        {
          category: 'Uploaded Files & Analysis History',
          purpose: 'Extract grounded text/tables for Document Q&A and summaries.',
          storageLocation: 'Authenticated per-user store (7-day auto-expiry, downloadable only by owner)',
          userControllable: true
        },
        {
          category: 'Subscription & Payment Metadata',
          purpose: 'Enforce plan limits, credit balances, and verified receipt history.',
          storageLocation: 'Backend transactional ledger (never stores raw card numbers, CVV, or PINs)',
          userControllable: false
        }
      ],
      externalProcessors: [
        {
          name: 'Configured AI Providers (Gemini / OpenAI / Claude / DeepSeek)',
          purpose: 'Process prompts, translations, code, image/file analysis requests',
          status: aiConfigured ? 'Active on backend when invoked' : 'Not configured on server'
        },
        {
          name: 'Firebase Auth, Firestore & FCM',
          purpose: 'User sign-in verification, cloud sync, push notification delivery',
          status: this.env.firebaseProjectId ? 'Configured' : 'Not configured'
        },
        {
          name: paymentStatus.providerName,
          purpose: 'Authorized checkout & server-side webhook verification',
          status: paymentStatus.enabled ? `Enabled (${paymentStatus.mode})` : 'Disabled'
        }
      ],
      encryptionStatus: {
        transport: 'TLS/HTTPS required on mobile client builds (cleartext traffic restricted strictly to localhost dev/emulator testing).',
        backendStorage: 'Backend operates on volatile in-memory stores encrypted by host OS memory; external persistent database encryption depends on Cloud Firestore/KMS configuration.',
        androidLocalStorage: 'Android device backup (allowBackup=false) and cloud backup of local Room DB & DataStore preferences are explicitly disabled. Local Room cache uses standard app-sandbox storage (not SQLCipher-encrypted).',
        secretsProtection: 'All AI API keys, webhook HMAC secrets, and admin signing keys remain strictly on the backend environment.'
      },
      userDataCounts: {
        conversations: convPage.items.length,
        uploadedFiles: files.length,
        fileAnalyses: analyses.length,
        generatedImages: images.length,
        notifications: notifications.length,
        activeSessions,
        paymentRecords: payments.length
      },
      currentPlanId: subscription.planId
    };
  }

  async exportUserData(
    user: AuthenticatedUser,
    ip?: string,
    userAgent?: string,
    nowMs = Date.now()
  ): Promise<UserDataExportDto> {
    const { subscription, credits } = await this.subscriptionService.ensureInitializedUser(user.uid, nowMs);
    const conversations = this.conversationStore.listAllForExport
      ? await this.conversationStore.listAllForExport(user.uid)
      : (await this.conversationStore.listConversations(user.uid, { limit: 200, includeArchived: true })).items;
    const uploadedFiles = await this.fileAnalysisStore.listFiles(user.uid);
    const fileAnalysisHistory = await this.fileAnalysisStore.listHistory(user.uid);
    const generatedImages = await this.imageHistoryStore.listEntries(user.uid, { limit: 200 });
    const notifications = this.notificationStore.listNotificationsForUser(user.uid);
    const paymentsSummary = this.subscriptionService.store.listUserPayments(user.uid);
    const recentAccountActivity = this.store.listAccountActivity(user.uid, 50);
    const supportData = this.supportStore ? this.supportStore.exportUserData(user.uid) : undefined;

    this.store.appendAccountActivity({
      uid: user.uid,
      action: 'privacy_data_export',
      ipMasked: maskIpAddress(ip),
      deviceLabel: summarizeUserAgent(userAgent),
      details: `Exported ${conversations.length} conversation(s), ${uploadedFiles.length} file(s), ${generatedImages.length} image(s).`,
      timestamp: new Date(nowMs).toISOString()
    });

    return {
      exportedAt: new Date(nowMs).toISOString(),
      uid: user.uid,
      email: user.email ?? null,
      role: this.resolveRole(user),
      subscription,
      credits,
      conversations,
      uploadedFiles: uploadedFiles.map((f) => ({
        id: f.id,
        fileName: f.fileName,
        displayLabel: f.displayLabel,
        extension: f.extension,
        mimeType: f.mimeType,
        sizeBytes: f.sizeBytes,
        createdAt: f.createdAt,
        expiresAt: f.expiresAt
      })),
      fileAnalysisHistory,
      generatedImages,
      notifications,
      paymentsSummary,
      recentAccountActivity,
      supportData,
      disclosures: [
        'This export reflects your backend runtime data and metadata as of the timestamp above.',
        'Local device Room caches should also be cleared inside the app Settings or Privacy Center if you switch devices.'
      ]
    };
  }

  async deleteUserChats(
    user: AuthenticatedUser,
    ip?: string,
    userAgent?: string,
    nowMs = Date.now()
  ): Promise<{ deletedConversations: number; deletedMessages: number }> {
    const result = this.conversationStore.deleteAllForUser
      ? await this.conversationStore.deleteAllForUser(user.uid)
      : { deletedConversations: 0, deletedMessages: 0 };
    this.store.appendAccountActivity({
      uid: user.uid,
      action: 'chats_deleted',
      ipMasked: maskIpAddress(ip),
      deviceLabel: summarizeUserAgent(userAgent),
      details: `Deleted ${result.deletedConversations} conversation(s) and ${result.deletedMessages} message(s).`,
      timestamp: new Date(nowMs).toISOString()
    });
    return result;
  }

  async deleteUserFiles(
    user: AuthenticatedUser,
    ip?: string,
    userAgent?: string,
    nowMs = Date.now()
  ): Promise<{ deletedFiles: number; deletedFileAnalyses: number }> {
    const deletedFiles = this.fileAnalysisStore.deleteAllFilesForUser
      ? await this.fileAnalysisStore.deleteAllFilesForUser(user.uid)
      : 0;
    const deletedFileAnalyses = this.fileAnalysisStore.deleteAllHistoryForUser
      ? await this.fileAnalysisStore.deleteAllHistoryForUser(user.uid)
      : 0;
    this.store.appendAccountActivity({
      uid: user.uid,
      action: 'files_deleted',
      ipMasked: maskIpAddress(ip),
      deviceLabel: summarizeUserAgent(userAgent),
      details: `Deleted ${deletedFiles} uploaded file(s) and ${deletedFileAnalyses} file analysis item(s).`,
      timestamp: new Date(nowMs).toISOString()
    });
    return { deletedFiles, deletedFileAnalyses };
  }

  async deleteUserAccount(
    user: AuthenticatedUser,
    confirmationText: string,
    ip?: string,
    userAgent?: string,
    nowMs = Date.now()
  ): Promise<AccountDeletionReceiptDto> {
    if (confirmationText.trim() !== 'DELETE_MY_ACCOUNT') {
      throw new AppHttpError(
        400,
        'DELETION_CONFIRMATION_REQUIRED',
        'Please type "DELETE_MY_ACCOUNT" to confirm irreversible account data deletion.'
      );
    }

    const nowIso = new Date(nowMs).toISOString();
    const anonymizedReferenceId = `anon_${crypto.createHash('sha256').update(user.uid).digest('hex').slice(0, 14)}`;

    const chatsRes = this.conversationStore.deleteAllForUser
      ? await this.conversationStore.deleteAllForUser(user.uid)
      : { deletedConversations: 0, deletedMessages: 0 };
    const deletedFiles = this.fileAnalysisStore.deleteAllFilesForUser
      ? await this.fileAnalysisStore.deleteAllFilesForUser(user.uid)
      : 0;
    const deletedFileAnalyses = this.fileAnalysisStore.deleteAllHistoryForUser
      ? await this.fileAnalysisStore.deleteAllHistoryForUser(user.uid)
      : 0;
    const deletedImages = this.imageHistoryStore.deleteAllForUser
      ? await this.imageHistoryStore.deleteAllForUser(user.uid)
      : 0;
    const deletedNotifications = this.notificationStore.deleteAllForUser
      ? this.notificationStore.deleteAllForUser(user.uid)
      : 0;
    const subPurge = this.subscriptionService.store.purgeOrAnonymizeUser
      ? await this.subscriptionService.store.purgeOrAnonymizeUser(user.uid, anonymizedReferenceId)
      : { removedSubscription: false, removedCreditAccount: false, anonymizedPayments: 0 };
    const adminPurge = this.adminStore.purgeUserForDeletion(user.uid, anonymizedReferenceId);
    const supportPurge = this.supportStore
      ? this.supportStore.purgeUserForDeletion(user.uid, anonymizedReferenceId)
      : { anonymizedTickets: 0, deletedAttachments: 0, deletedBugReports: 0, anonymizedFeedback: 0 };
    const revokedSessionsCount = this.store.purgeUserActivityAndSessions(user.uid);

    this.store.appendSecurityEvent({
      type: 'account_deleted',
      severity: 'info',
      uid: anonymizedReferenceId,
      endpoint: '/api/v1/privacy/account/delete',
      ipMasked: maskIpAddress(ip),
      summary: `User account erased cleanly across backend stores (${chatsRes.deletedConversations} chats, ${deletedFiles} files, ${subPurge.anonymizedPayments} anonymized payments).`,
      timestamp: nowIso
    });

    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: anonymizedReferenceId,
      actorRole: 'user',
      action: 'USER_ACCOUNT_DELETED',
      targetType: 'account',
      targetId: anonymizedReferenceId,
      details: `Purged user workspace; anonymized ${subPurge.anonymizedPayments} payment ledger record(s).`
    });

    return {
      deletedAt: nowIso,
      uid: user.uid,
      anonymizedReferenceId,
      deletedConversations: chatsRes.deletedConversations,
      deletedMessages: chatsRes.deletedMessages,
      deletedFiles,
      deletedFileAnalyses,
      deletedImages,
      deletedNotifications,
      removedSubscription: subPurge.removedSubscription,
      removedCreditAccount: subPurge.removedCreditAccount,
      anonymizedPaymentRecords: subPurge.anonymizedPayments,
      anonymizedSupportTickets: adminPurge.anonymizedSupportTickets + supportPurge.anonymizedTickets,
      revokedSessionsCount,
      retainedForLegalAuditNote:
        'Any historical payment and support ticket ledgers retained for compliance now reference an anonymized ID with no email or device identifiers.'
    };
  }

  getSecurityDashboard(actor: AuthenticatedUser, ip?: string, nowMs = Date.now()): SecurityDashboardDto {
    const actorRole = this.requireRole(actor, 'admin', '/api/v1/admin/security/dashboard', ip);
    const cutoffMs = nowMs - 86_400_000;
    const allEvents = this.store.listSecurityEvents(250);
    const recent24h = allEvents.filter((e) => Date.parse(e.timestamp) >= cutoffMs);
    const incidents = this.store.listIncidents(50);

    const roleAssignments: SecurityDashboardDto['roleAssignments'] = [];
    const seenUids = new Set<string>();

    const ownerCred = this.adminStore.getOwnerCredential();
    if (ownerCred) {
      seenUids.add(ownerCred.ownerUid);
      roleAssignments.push({
        uid: ownerCred.ownerUid,
        uidMasked: maskUid(ownerCred.ownerUid) ?? '***',
        role: 'owner',
        source: 'owner_claim',
        updatedAt: ownerCred.createdAt
      });
    }

    for (const envUid of this.env.subscription?.adminUids ?? []) {
      if (!seenUids.has(envUid)) {
        seenUids.add(envUid);
        roleAssignments.push({
          uid: envUid,
          uidMasked: maskUid(envUid) ?? '***',
          role: 'owner',
          source: 'env_allowlist',
          updatedAt: null
        });
      }
    }

    for (const r of this.store.listRoleAssignments()) {
      if (!seenUids.has(r.uid)) {
        seenUids.add(r.uid);
        roleAssignments.push({
          uid: r.uid,
          uidMasked: maskUid(r.uid) ?? '***',
          role: r.role,
          source: 'explicit_rbac',
          updatedAt: r.updatedAt
        });
      }
    }

    return {
      generatedAt: new Date(nowMs).toISOString(),
      actorRole,
      summary: {
        eventsLast24h: recent24h.length,
        failedLoginsLast24h: recent24h.filter((e) => e.type === 'auth_failed').length,
        suspiciousLoginsLast24h: recent24h.filter((e) => e.type === 'suspicious_login').length,
        unauthorizedAttemptsLast24h: recent24h.filter(
          (e) => e.type === 'unauthorized_admin_access' || e.type === 'privilege_escalation_blocked'
        ).length,
        rateLimitAbuseHitsLast24h: recent24h.filter((e) => e.type === 'rate_limit_abuse').length,
        uploadBlocksLast24h: recent24h.filter((e) => e.type === 'upload_blocked').length,
        webhookFailuresLast24h: recent24h.filter((e) => e.type === 'webhook_signature_failed').length,
        openIncidentsCount: incidents.filter((i) => i.status !== 'resolved').length,
        activeUserSessionsCount: this.store.countAllActiveSessions(nowMs)
      },
      encryptionBoundaries: {
        inTransitNote: 'Backend enforces Helmet security headers & CORS allowlists; Android restricts cleartext HTTP strictly to local loopback/emulator hosts.',
        atRestBackendNote: 'Runtime backend operates on process memory snapshots; production persistent encryption requires managed Firestore / encrypted Cloud Storage.',
        atRestAndroidNote: 'Android Auto-Backup disabled (allowBackup=false); local Room/DataStore excluded from cloud extraction rules. Local DB is standard sandbox storage (unencrypted SQLite).',
        secretsNote: 'AI keys, ADMIN_PASSCODE, and PAYMENT_WEBHOOK_SECRET live solely in server env/scrypt hashes and are never serialized to clients or backups.'
      },
      databaseSecurity: {
        storageMode: 'in_memory_runtime',
        firestoreConfigured: Boolean(this.env.firebaseProjectId),
        firestoreRulesStatus: 'User-isolated rules defined in firestore.rules with strict field allowlists & deny-all defaults',
        firestoreLiveVerificationNote: 'Verify firestore.test.js against Firebase Emulator with @firebase/rules-unit-testing where network/emulator runtime permits.'
      },
      roleAssignments,
      recentEvents: allEvents.slice(0, 60),
      incidents,
      backups: this.store.listBackupsMetadata()
    };
  }

  resolveIncident(
    actor: AuthenticatedUser,
    incidentId: string,
    resolutionNotes: string,
    ip?: string,
    nowMs = Date.now()
  ): SecurityIncidentRecord {
    this.requireRole(actor, 'admin', `/api/v1/admin/security/incidents/${incidentId}/resolve`, ip);
    const existing = this.store.getIncident(incidentId);
    if (!existing) {
      throw new AppHttpError(404, 'INCIDENT_NOT_FOUND', 'Security incident not found.');
    }
    const nowIso = new Date(nowMs).toISOString();
    const updated = this.store.saveIncident({
      ...existing,
      status: 'resolved',
      resolutionNotes: sanitizeLogText(resolutionNotes || 'Reviewed and resolved by administrator'),
      resolvedByUidMasked: maskUid(actor.uid),
      resolvedAt: nowIso,
      updatedAt: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'SECURITY_INCIDENT_RESOLVED',
      targetType: 'security_incident',
      targetId: incidentId,
      details: updated.resolutionNotes ?? 'Resolved'
    });
    return updated;
  }

  createBackupSnapshot(actor: AuthenticatedUser, ip?: string, nowMs = Date.now()): BackupSnapshotMetadataDto {
    this.requireRole(actor, 'admin', '/api/v1/admin/security/backups', ip);
    const nowIso = new Date(nowMs).toISOString();
    const backupId = `bkp_${crypto.randomBytes(8).toString('hex')}`;

    const plans = this.subscriptionService.store.listPlans(true);
    const creditPacks = this.subscriptionService.store.listCreditPacks(true);
    const creditCosts = this.subscriptionService.store.getCreditCosts();
    const trackedUids = this.subscriptionService.store.listTrackedUids?.() ?? [];
    const subscriptions = trackedUids
      .map((uid) => this.subscriptionService.store.getSubscription(uid))
      .filter((s): s is NonNullable<typeof s> => Boolean(s));
    const creditAccounts = trackedUids
      .map((uid) => this.subscriptionService.store.getCreditAccount(uid))
      .filter((c): c is NonNullable<typeof c> => Boolean(c));
    const payments = this.subscriptionService.store.searchPayments({ limit: 500 });
    const studioModules = this.adminStore.listStudioModules();
    const cms = this.adminStore.getCmsState();
    const settings = this.adminStore.getAppSettings();
    const supportTickets = this.adminStore.listSupportRequests();
    const trackedUsers = this.adminStore.listTrackedUsers();

    // Explicitly exclude secrets, passcodes, API keys, and raw session tokens from backup payload!
    const snapshotPayload = {
      schemaVersion: 1,
      backupId,
      createdAt: nowIso,
      plans,
      creditPacks,
      creditCosts,
      subscriptions,
      creditAccounts,
      payments,
      studioModules,
      cmsState: {
        announcements: cms.announcements,
        maintenanceNotice: cms.maintenanceNotice,
        faqs: cms.faqs,
        helpArticles: cms.helpArticles,
        legalLinks: cms.legalLinks
      },
      appSettings: settings,
      supportTickets: supportTickets.map((t) => ({
        ...t,
        uid: maskUid(t.uid) ?? 'masked'
      })),
      trackedUsersCount: trackedUsers.length
    };

    const payloadJson = JSON.stringify(snapshotPayload);
    const checksumSha256 = crypto.createHash('sha256').update(payloadJson, 'utf8').digest('hex');

    const metadata: BackupSnapshotMetadataDto = {
      backupId,
      createdByUidMasked: maskUid(actor.uid) ?? '***',
      createdAt: nowIso,
      storageBackend: 'in_memory_snapshot',
      checksumSha256,
      payloadSizeBytes: Buffer.byteLength(payloadJson, 'utf8'),
      includedScopes: [
        'subscription_plans',
        'user_subscriptions',
        'credit_accounts',
        'payment_ledger',
        'studio_modules',
        'cms_content',
        'app_settings'
      ],
      recordCounts: {
        plans: plans.length,
        subscriptions: subscriptions.length,
        creditAccounts: creditAccounts.length,
        payments: payments.length,
        studioModules: studioModules.length,
        announcements: cms.announcements.length,
        supportTickets: supportTickets.length,
        trackedUsers: trackedUsers.length
      },
      restoreVerificationStatus: 'unverified',
      lastVerifiedAt: null,
      lastVerificationMessage: 'Snapshot created; run Verify Restore to execute checksum and round-trip restore test.'
    };

    const savedMeta = this.store.saveBackup({ metadata, payloadJson }, 10);
    this.store.appendSecurityEvent({
      type: 'backup_created',
      severity: 'info',
      uid: actor.uid,
      endpoint: '/api/v1/admin/security/backups',
      ipMasked: maskIpAddress(ip),
      summary: `Created checksummed backup ${backupId} (${savedMeta.payloadSizeBytes} bytes, sha256=${checksumSha256.slice(0, 12)}...)`,
      timestamp: nowIso
    });
    this.adminStore.appendActivityLog({
      timestamp: nowIso,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'BACKUP_SNAPSHOT_CREATED',
      targetType: 'backup',
      targetId: backupId,
      details: `bytes=${savedMeta.payloadSizeBytes} plans=${plans.length} subs=${subscriptions.length}`
    });
    return savedMeta;
  }

  /**
   * Executes a genuine SHA-256 checksum & isolated sandbox restore test.
   * Marks backup as "verified" ONLY when checksum and deserialized sandbox store parity pass.
   */
  verifyBackupRestore(
    actor: AuthenticatedUser,
    backupId: string,
    ip?: string,
    nowMs = Date.now()
  ): BackupSnapshotMetadataDto {
    this.requireRole(actor, 'admin', `/api/v1/admin/security/backups/${backupId}/verify-restore`, ip);
    const snapshot = this.store.getBackup(backupId);
    if (!snapshot) {
      throw new AppHttpError(404, 'BACKUP_NOT_FOUND', 'Backup snapshot not found.');
    }

    const nowIso = new Date(nowMs).toISOString();
    const recomputedHash = crypto.createHash('sha256').update(snapshot.payloadJson, 'utf8').digest('hex');

    if (recomputedHash !== snapshot.metadata.checksumSha256) {
      const failedMeta: BackupSnapshotMetadataDto = {
        ...snapshot.metadata,
        restoreVerificationStatus: 'failed',
        lastVerifiedAt: nowIso,
        lastVerificationMessage: `Checksum mismatch detected (expected ${snapshot.metadata.checksumSha256.slice(0, 12)}..., got ${recomputedHash.slice(0, 12)}...).`
      };
      this.store.saveBackup({ metadata: failedMeta, payloadJson: snapshot.payloadJson });
      this.store.appendSecurityEvent({
        type: 'backup_restore_failed',
        severity: 'critical',
        uid: actor.uid,
        endpoint: `/api/v1/admin/security/backups/${backupId}/verify-restore`,
        ipMasked: maskIpAddress(ip),
        summary: `Backup ${backupId} failed checksum verification during restore test!`,
        timestamp: nowIso
      });
      this.store.createOrUpdateIncident({
        title: `Backup checksum verification failed (${backupId})`,
        category: 'backup_restore_failed',
        severity: 'critical',
        summary: failedMeta.lastVerificationMessage ?? 'Backup integrity failure.',
        affectedUid: actor.uid,
        nowIso
      });
      return failedMeta;
    }

    try {
      const parsed = JSON.parse(snapshot.payloadJson) as {
        plans?: unknown[];
        subscriptions?: Array<{ uid: string }>;
        creditAccounts?: Array<{ uid: string }>;
        payments?: unknown[];
        studioModules?: unknown[];
      };

      // Perform real round-trip restore into a clean isolated store instance
      const sandboxStore = new InMemorySubscriptionStore();
      if (Array.isArray(parsed.plans)) {
        for (const p of parsed.plans) {
          sandboxStore.upsertPlan(p as Parameters<InMemorySubscriptionStore['upsertPlan']>[0]);
        }
      }
      if (Array.isArray(parsed.subscriptions)) {
        for (const s of parsed.subscriptions) {
          sandboxStore.saveSubscription(s as Parameters<InMemorySubscriptionStore['saveSubscription']>[0]);
        }
      }
      if (Array.isArray(parsed.creditAccounts)) {
        for (const c of parsed.creditAccounts) {
          sandboxStore.saveCreditAccount(c as Parameters<InMemorySubscriptionStore['saveCreditAccount']>[0]);
        }
      }
      if (Array.isArray(parsed.payments)) {
        for (const p of parsed.payments) {
          sandboxStore.savePaymentTransaction(
            p as Parameters<InMemorySubscriptionStore['savePaymentTransaction']>[0]
          );
        }
      }

      const restoredPlans = sandboxStore.listPlans(true).length;
      const restoredPayments = sandboxStore.searchPayments({ limit: 500 }).length;
      const expectedSubs = snapshot.metadata.recordCounts.subscriptions;
      const restoredSubs = sandboxStore.listTrackedUids().length;

      if (
        restoredPlans < snapshot.metadata.recordCounts.plans ||
        restoredPayments !== snapshot.metadata.recordCounts.payments ||
        restoredSubs < expectedSubs
      ) {
        throw new Error(
          `Sandbox restore count mismatch (plans=${restoredPlans}/${snapshot.metadata.recordCounts.plans}, subs=${restoredSubs}/${expectedSubs}, payments=${restoredPayments}/${snapshot.metadata.recordCounts.payments}).`
        );
      }

      const verifiedMeta: BackupSnapshotMetadataDto = {
        ...snapshot.metadata,
        restoreVerificationStatus: 'verified',
        lastVerifiedAt: nowIso,
        lastVerificationMessage: `Verified SHA-256 & isolated sandbox restore (${restoredPlans} plans, ${restoredSubs} tracked user state(s), ${restoredPayments} payment record(s)).`
      };
      this.store.saveBackup({ metadata: verifiedMeta, payloadJson: snapshot.payloadJson });
      this.store.appendSecurityEvent({
        type: 'backup_restore_verified',
        severity: 'info',
        uid: actor.uid,
        endpoint: `/api/v1/admin/security/backups/${backupId}/verify-restore`,
        ipMasked: maskIpAddress(ip),
        summary: `Verified backup ${backupId} round-trip restore cleanly.`,
        timestamp: nowIso
      });
      this.adminStore.appendActivityLog({
        timestamp: nowIso,
        actorUid: actor.uid,
        actorRole: 'admin',
        action: 'BACKUP_RESTORE_VERIFIED',
        targetType: 'backup',
        targetId: backupId,
        details: verifiedMeta.lastVerificationMessage ?? 'Verified'
      });
      return verifiedMeta;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Restore deserialization failure.';
      const failedMeta: BackupSnapshotMetadataDto = {
        ...snapshot.metadata,
        restoreVerificationStatus: 'failed',
        lastVerifiedAt: nowIso,
        lastVerificationMessage: `Restore test failed: ${sanitizeLogText(msg)}`
      };
      this.store.saveBackup({ metadata: failedMeta, payloadJson: snapshot.payloadJson });
      this.store.appendSecurityEvent({
        type: 'backup_restore_failed',
        severity: 'critical',
        uid: actor.uid,
        endpoint: `/api/v1/admin/security/backups/${backupId}/verify-restore`,
        ipMasked: maskIpAddress(ip),
        summary: `Backup ${backupId} failed sandbox restore test: ${msg}`,
        timestamp: nowIso
      });
      return failedMeta;
    }
  }
}
