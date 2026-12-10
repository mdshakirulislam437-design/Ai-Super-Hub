import type { PlanId } from './subscription.types.ts';

export type SystemRole = 'owner' | 'admin' | 'support' | 'user';

export type SecurityEventType =
  | 'auth_failed'
  | 'session_revoked'
  | 'session_expired'
  | 'suspicious_login'
  | 'unauthorized_admin_access'
  | 'privilege_escalation_blocked'
  | 'rate_limit_abuse'
  | 'upload_blocked'
  | 'webhook_signature_failed'
  | 'credit_tamper_blocked'
  | 'backup_created'
  | 'backup_restore_verified'
  | 'backup_restore_failed'
  | 'account_deleted'
  | 'role_changed';

export type SecuritySeverity = 'info' | 'warning' | 'high' | 'critical';

export interface UserSessionRecord {
  sessionId: string;
  uid: string;
  tokenHash: string;
  deviceLabel: string;
  ipMasked: string;
  userAgentSummary: string;
  fingerprintHash: string;
  createdAt: string;
  lastActiveAt: string;
  expiresAt: string;
  revokedAt: string | null;
  revokeReason: string | null;
}

export interface PublicUserSessionDto {
  sessionId: string;
  deviceLabel: string;
  ipMasked: string;
  isCurrent: boolean;
  createdAt: string;
  lastActiveAt: string;
  expiresAt: string;
  status: 'active' | 'expired' | 'revoked';
}

export interface AccountActivityRecord {
  id: string;
  uid: string;
  action: string;
  ipMasked: string;
  deviceLabel: string;
  details: string;
  timestamp: string;
}

export interface RoleAssignmentRecord {
  uid: string;
  role: SystemRole;
  assignedByUid: string;
  reason: string;
  updatedAt: string;
}

export interface SecurityEventRecord {
  id: string;
  type: SecurityEventType;
  severity: SecuritySeverity;
  uidMasked: string | null;
  endpoint: string | null;
  ipMasked: string | null;
  summary: string;
  timestamp: string;
}

export interface SecurityIncidentRecord {
  id: string;
  title: string;
  category: SecurityEventType;
  severity: SecuritySeverity;
  status: 'open' | 'investigating' | 'resolved';
  summary: string;
  affectedUidMasked: string | null;
  resolutionNotes: string | null;
  resolvedByUidMasked: string | null;
  createdAt: string;
  updatedAt: string;
  resolvedAt: string | null;
}

export interface BackupSnapshotMetadataDto {
  backupId: string;
  createdByUidMasked: string;
  createdAt: string;
  storageBackend: 'in_memory_snapshot';
  checksumSha256: string;
  payloadSizeBytes: number;
  includedScopes: string[];
  recordCounts: {
    plans: number;
    subscriptions: number;
    creditAccounts: number;
    payments: number;
    studioModules: number;
    announcements: number;
    supportTickets: number;
    trackedUsers: number;
  };
  restoreVerificationStatus: 'unverified' | 'verified' | 'failed';
  lastVerifiedAt: string | null;
  lastVerificationMessage: string | null;
}

export interface BackupSnapshotRecord {
  metadata: BackupSnapshotMetadataDto;
  payloadJson: string;
}

export interface SecurityDashboardDto {
  generatedAt: string;
  actorRole: SystemRole;
  summary: {
    eventsLast24h: number;
    failedLoginsLast24h: number;
    suspiciousLoginsLast24h: number;
    unauthorizedAttemptsLast24h: number;
    rateLimitAbuseHitsLast24h: number;
    uploadBlocksLast24h: number;
    webhookFailuresLast24h: number;
    openIncidentsCount: number;
    activeUserSessionsCount: number;
  };
  encryptionBoundaries: {
    inTransitNote: string;
    atRestBackendNote: string;
    atRestAndroidNote: string;
    secretsNote: string;
  };
  databaseSecurity: {
    storageMode: 'in_memory_runtime';
    firestoreConfigured: boolean;
    firestoreRulesStatus: string;
    firestoreLiveVerificationNote: string;
  };
  roleAssignments: Array<{
    uid: string;
    uidMasked: string;
    role: SystemRole;
    source: 'owner_claim' | 'env_allowlist' | 'explicit_rbac' | 'default';
    updatedAt: string | null;
  }>;
  recentEvents: SecurityEventRecord[];
  incidents: SecurityIncidentRecord[];
  backups: BackupSnapshotMetadataDto[];
}

export interface PrivacyOverviewDto {
  uid: string;
  email: string | null;
  role: SystemRole;
  accountCreatedAt: string;
  dataRetentionDays: {
    uploadedFilesDays: number;
    privacyAccountDataDays: number;
    deletedAccountLedgerHandling: string;
  };
  collectedCategories: Array<{
    category: string;
    purpose: string;
    storageLocation: string;
    userControllable: boolean;
  }>;
  externalProcessors: Array<{
    name: string;
    purpose: string;
    status: string;
  }>;
  encryptionStatus: {
    transport: string;
    backendStorage: string;
    androidLocalStorage: string;
    secretsProtection: string;
  };
  userDataCounts: {
    conversations: number;
    uploadedFiles: number;
    fileAnalyses: number;
    generatedImages: number;
    notifications: number;
    activeSessions: number;
    paymentRecords: number;
  };
  currentPlanId: PlanId;
}

export interface UserDataExportDto {
  exportedAt: string;
  uid: string;
  email: string | null;
  role: SystemRole;
  subscription: unknown;
  credits: unknown;
  conversations: unknown[];
  uploadedFiles: unknown[];
  fileAnalysisHistory: unknown[];
  generatedImages: unknown[];
  notifications: unknown[];
  paymentsSummary: unknown[];
  recentAccountActivity: AccountActivityRecord[];
  supportData?: unknown;
  disclosures: string[];
}

export interface AccountDeletionReceiptDto {
  deletedAt: string;
  uid: string;
  anonymizedReferenceId: string;
  deletedConversations: number;
  deletedMessages: number;
  deletedFiles: number;
  deletedFileAnalyses: number;
  deletedImages: number;
  deletedNotifications: number;
  removedSubscription: boolean;
  removedCreditAccount: boolean;
  anonymizedPaymentRecords: number;
  anonymizedSupportTickets: number;
  revokedSessionsCount: number;
  retainedForLegalAuditNote: string;
}
