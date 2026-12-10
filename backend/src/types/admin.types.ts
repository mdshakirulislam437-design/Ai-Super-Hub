import type { ProviderHealthStatus } from './api.types.ts';
import type {
  CreditCategory,
  CreditTransactionRecord,
  PaymentLifecycleState,
  PaymentTransactionRecord,
  PlanId,
  SubscriptionPlanConfig,
  SubscriptionStatus,
  UserCreditAccount,
  UserSubscriptionRecord
} from './subscription.types.ts';

export type StudioModuleId =
  | 'ai_chat'
  | 'image_studio'
  | 'advanced_image_studio'
  | 'video_studio'
  | 'voice_studio'
  | 'research_studio'
  | 'coding_studio'
  | 'translation_studio'
  | 'file_analysis_studio'
  | 'writing_studio'
  | 'study_studio'
  | 'productivity_studio'
  | 'workspace_projects';

export const ALL_STUDIO_MODULE_IDS: readonly StudioModuleId[] = [
  'ai_chat',
  'image_studio',
  'advanced_image_studio',
  'video_studio',
  'voice_studio',
  'research_studio',
  'coding_studio',
  'translation_studio',
  'file_analysis_studio',
  'writing_studio',
  'study_studio',
  'productivity_studio',
  'workspace_projects'
] as const;

export type ManagedProviderId =
  | 'gemini'
  | 'openai'
  | 'claude'
  | 'deepseek'
  | 'perplexity'
  | 'other';

export const ALL_MANAGED_PROVIDER_IDS: readonly ManagedProviderId[] = [
  'gemini',
  'openai',
  'claude',
  'deepseek',
  'perplexity',
  'other'
] as const;

export interface AdminAuthStatusDto {
  authenticatedUid: string;
  emailRedacted: string | null;
  isAllowedAdmin: boolean;
  hasOwnerCredentialConfigured: boolean;
  envPasscodeConfigured: boolean;
  bootstrapAllowed: boolean;
  hasActiveSession: boolean;
  sessionExpiresAt: string | null;
  ownerUidMasked: string | null;
  securityNote: string;
}

export interface AdminSessionTokenPayload {
  sid: string;
  uid: string;
  iat: number;
  exp: number;
}

export interface AdminSessionRecord {
  sid: string;
  uid: string;
  createdAt: string;
  expiresAt: string;
  revokedAt: string | null;
}

export interface AdminSessionLoginResult {
  sessionToken: string;
  sid: string;
  uid: string;
  issuedAt: string;
  expiresAt: string;
  ttlMinutes: number;
}

export interface TrackedUserRecord {
  uid: string;
  emailRedacted: string | null;
  status: 'active' | 'suspended';
  suspensionReason: string | null;
  suspendedAt: string | null;
  suspendedBy: string | null;
  requestCount: number;
  lastEndpoint: string | null;
  createdAt: string;
  lastActiveAt: string;
}

export interface AdminUserSummaryDto {
  uid: string;
  emailRedacted: string | null;
  status: 'active' | 'suspended';
  suspensionReason: string | null;
  planId: PlanId;
  subscriptionStatus: SubscriptionStatus;
  creditBalance: number;
  requestCount: number;
  createdAt: string;
  lastActiveAt: string;
}

export interface AdminUserDetailDto {
  user: AdminUserSummaryDto;
  subscription: UserSubscriptionRecord;
  credits: UserCreditAccount;
  recentCreditTransactions: CreditTransactionRecord[];
  recentPayments: PaymentTransactionRecord[];
  recentActivity: AdminActivityLogEntry[];
  supportRequests: SupportRequestRecord[];
}

export type SupportTicketStatus =
  | 'open'
  | 'in_progress'
  | 'waiting_for_user'
  | 'resolved'
  | 'closed';

export interface SupportRequestRecord {
  ticketId: string;
  uid: string;
  subject: string;
  category: string;
  message: string;
  status: SupportTicketStatus;
  adminResponse: string | null;
  handledBy: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ProviderAdminStateRecord {
  providerId: ManagedProviderId;
  displayName: string;
  enabled: boolean;
  defaultModelId: string;
  availableModels: string[];
  requestsCount: number;
  failuresCount: number;
  totalLatencyMs: number;
  lastErrorCode: string | null;
  lastErrorAt: string | null;
  updatedAt: string;
}

export interface AdminProviderItemDto {
  providerId: ManagedProviderId;
  displayName: string;
  enabled: boolean;
  hasApiKey: boolean;
  keyStatusLabel: string;
  healthStatus: ProviderHealthStatus | 'UNCONFIGURED' | 'DISABLED';
  configurationStatus: string;
  defaultModelId: string;
  availableModels: string[];
  requestsCount: number;
  failuresCount: number;
  avgLatencyMs: number;
  lastCheckedAt: string | null;
  lastErrorCode: string | null;
}

export interface StudioModuleConfigDto {
  id: StudioModuleId;
  name: string;
  enabled: boolean;
  maintenanceMode: boolean;
  maintenanceMessage: string;
  updatedAt: string;
  updatedBy: string;
}

export interface CmsAnnouncementRecord {
  id: string;
  title: string;
  body: string;
  severity: 'info' | 'warning' | 'critical';
  category: 'announcement' | 'maintenance' | 'subscription' | 'security' | 'system';
  targetAudience: 'all' | 'free' | 'basic' | 'premium';
  status: 'draft' | 'scheduled' | 'published' | 'cancelled';
  previewConfirmed: boolean;
  authorUid: string;
  scheduledAt: string | null;
  publishedAt: string | null;
  cancelledAt: string | null;
  broadcastSummary: {
    eligibleUsersCount: number;
    createdInAppCount: number;
    pushAttemptedCount: number;
    pushDeliveredCount: number;
    skippedCount: number;
    executedAt: string;
  } | null;
  updatedAt: string;
  createdAt: string;
}

export interface CmsHelpArticleRecord {
  id: string;
  title: string;
  category: string;
  summary: string;
  published: boolean;
  updatedAt: string;
}

export interface CmsFaqRecord {
  id: string;
  question: string;
  answer: string;
  category: string;
  published: boolean;
  updatedAt: string;
}

export interface CmsLegalLinksRecord {
  termsUrl: string;
  privacyPolicyUrl: string;
  supportEmail: string;
  updatedAt: string;
}

export interface CmsLanguageEntry {
  code: string;
  name: string;
  enabled: boolean;
}

export interface CmsNotificationRecord {
  id: string;
  title: string;
  message: string;
  targetSegment: 'all' | 'free' | 'paid';
  active: boolean;
  createdAt: string;
}

export interface CmsContentStateDto {
  announcements: CmsAnnouncementRecord[];
  maintenanceNotice: {
    enabled: boolean;
    title: string;
    message: string;
    estimatedEndAt: string | null;
    updatedAt: string;
  };
  helpArticles: CmsHelpArticleRecord[];
  faqs: CmsFaqRecord[];
  legalLinks: CmsLegalLinksRecord;
  supportedLanguages: CmsLanguageEntry[];
  inAppNotifications: CmsNotificationRecord[];
}

export interface AdminAppSettingsDto {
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
  updatedAt: string;
  updatedBy: string;
}

export interface AdminActivityLogEntry {
  id: string;
  timestamp: string;
  actorUid: string;
  actorRole: 'admin' | 'system' | 'user';
  action: string;
  targetType: string;
  targetId: string | null;
  details: string;
}

export interface SanitizedSystemLogEntry {
  id: string;
  timestamp: string;
  level: 'info' | 'warn' | 'error' | 'security';
  category: 'api' | 'provider' | 'security' | 'payment' | 'admin';
  code: string;
  method?: string;
  endpoint?: string;
  statusCode?: number;
  message: string;
}

export interface AdminDashboardOverviewDto {
  generatedAt: string;
  users: {
    totalRegisteredUsers: number | null;
    totalTrackedUsers: number;
    activeUsers24h: number;
    newRegistrations7d: number;
    suspendedUsers: number;
    directoryStatus: string;
  };
  subscriptions: {
    activePaidSubscriptions: number;
    totalTrackedSubscriptions: number;
    distribution: Record<PlanId, number>;
    byStatus: Record<SubscriptionStatus, number>;
  };
  aiUsage: {
    totalRequests: number;
    failedRequests: number;
    byProvider: Array<{
      providerId: ManagedProviderId;
      displayName: string;
      requestsCount: number;
      failuresCount: number;
      avgLatencyMs: number;
      healthStatus: string;
    }>;
  };
  credits: {
    totalRemainingAcrossUsers: number;
    totalSpentAcrossUsers: number;
    recentAdjustmentsCount: number;
  };
  payments: {
    totalTransactions: number;
    verifiedCount: number;
    pendingCount: number;
    failedCount: number;
    cancelledCount: number;
    refundedCount: number;
    verifiedRevenueByCurrency: Record<string, number>;
    refundedByCurrency: Record<string, number>;
    providerEnabled: boolean;
    providerMode: 'disabled' | 'sandbox_test' | 'live';
  };
  unavailableMetrics: string[];
  recentActivity: AdminActivityLogEntry[];
}

export interface AnalyticsDailyBucket {
  date: string;
  newTrackedUsers: number;
  activeRequests: number;
  aiRequests: number;
  failedRequests: number;
  verifiedPayments: number;
  verifiedRevenueBdt: number;
}

export interface AdminAnalyticsReportDto {
  fromDate: string;
  toDate: string;
  summary: {
    totalTrackedUsers: number;
    activeUsersInRange: number;
    totalAiRequests: number;
    totalFailedRequests: number;
    totalSystemErrors: number;
    totalCreditsRemaining: number;
    totalCreditsSpent: number;
    verifiedPaymentsCount: number;
    verifiedRevenueByCurrency: Record<string, number>;
    failedPaymentsCount: number;
  };
  providerBreakdown: Array<{
    providerId: ManagedProviderId;
    displayName: string;
    requestsCount: number;
    failuresCount: number;
    avgLatencyMs: number;
  }>;
  subscriptionDistribution: Record<PlanId, number>;
  dailySeries: AnalyticsDailyBucket[];
}

export interface AdminSystemHealthDto {
  timestamp: string;
  backendStatus: 'ok';
  serviceName: string;
  appVersion: string;
  nodeVersion: string;
  environment: 'development' | 'test' | 'production';
  uptimeSeconds: number;
  database: {
    firestoreConfigured: boolean;
    firestoreProjectIdMasked: string | null;
    storageMode: 'in_memory_runtime';
    connectivityStatus: 'in_memory_active' | 'configured_unverified';
    note: string;
  };
  providersSummary: {
    total: number;
    configured: number;
    enabled: number;
    unconfigured: number;
  };
  backgroundJobs: {
    videoJobs: number;
    audioJobs: number;
    subtitleJobs: number;
    researchJobs: number;
    unavailableExternalQueues: string[];
  };
  securitySummary: {
    activeAdminSessions: number;
    suspendedUsersCount: number;
    securityEvents24h: number;
  };
}

export interface PublicAppStatusDto {
  appName: string;
  tagline: string;
  defaultLanguage: string;
  enabledLanguages: string[];
  maintenanceMode: boolean;
  maintenanceMessage: string;
  disabledModules: StudioModuleId[];
  maintenanceModules: StudioModuleId[];
  publishedAnnouncements: CmsAnnouncementRecord[];
  activeNotifications: CmsNotificationRecord[];
  legalLinks: CmsLegalLinksRecord;
  faqs: CmsFaqRecord[];
  helpArticles: CmsHelpArticleRecord[];
}

export interface AdminManagedUserSubscriptionResult {
  subscription: UserSubscriptionRecord;
  credits: UserCreditAccount;
  plan: SubscriptionPlanConfig;
}

export interface AdminPaymentSummaryBundle {
  transactions: PaymentTransactionRecord[];
  countsByState: Record<PaymentLifecycleState, number>;
  recentCreditTransactions: CreditTransactionRecord[];
}

export interface AdminUserCreditAdjustmentRequest {
  targetUid: string;
  category: CreditCategory;
  delta: number;
  reason: string;
  idempotencyKey: string;
}
