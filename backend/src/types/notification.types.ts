export type NotificationCategory =
  | 'ai_studio'
  | 'subscription'
  | 'payment'
  | 'announcement'
  | 'security'
  | 'system';

export const ALL_NOTIFICATION_CATEGORIES: readonly NotificationCategory[] = [
  'ai_studio',
  'subscription',
  'payment',
  'announcement',
  'security',
  'system'
] as const;

export type NotificationSeverity = 'info' | 'success' | 'warning' | 'critical';

export type NotificationLanguageCode =
  | 'en'
  | 'bn'
  | 'ar'
  | 'hi'
  | 'ur'
  | 'zh-CN'
  | 'zh-TW'
  | 'ja'
  | 'ko'
  | 'fr'
  | 'de'
  | 'es'
  | 'pt'
  | 'it'
  | 'ru'
  | 'tr'
  | 'id'
  | 'ms'
  | 'th'
  | 'vi'
  | 'fa'
  | 'sw';

export const SUPPORTED_NOTIFICATION_LANGUAGES: readonly NotificationLanguageCode[] = [
  'en',
  'bn',
  'ar',
  'hi',
  'ur',
  'zh-CN',
  'zh-TW',
  'ja',
  'ko',
  'fr',
  'de',
  'es',
  'pt',
  'it',
  'ru',
  'tr',
  'id',
  'ms',
  'th',
  'vi',
  'fa',
  'sw'
] as const;

export type DeliveryChannelStatus =
  | 'not_attempted'
  | 'skipped_disabled'
  | 'skipped_no_device'
  | 'skipped_no_recipient'
  | 'skipped_unconfigured'
  | 'delivered'
  | 'failed';

export type OsPermissionState = 'unknown' | 'granted' | 'denied' | 'not_determined';

export type EmailMessageType =
  | 'welcome'
  | 'security_alert'
  | 'account_update'
  | 'subscription_info'
  | 'transaction_receipt';

export interface NotificationRecord {
  id: string;
  uid: string;
  eventKey: string;
  category: NotificationCategory;
  severity: NotificationSeverity;
  localizedKey: string;
  localizedParams: Record<string, string | number>;
  language: NotificationLanguageCode;
  title: string;
  message: string;
  actionRoute: string | null;
  resourceId: string | null;
  metadata: Record<string, string | number | boolean>;
  read: boolean;
  readAt: string | null;
  pushStatus: DeliveryChannelStatus;
  emailStatus: DeliveryChannelStatus;
  createdAt: string;
  updatedAt: string;
}

export interface UserNotificationPreferences {
  uid: string;
  pushEnabled: boolean;
  inAppEnabled: boolean;
  aiTaskUpdates: boolean;
  subscriptionUpdates: boolean;
  productAnnouncements: boolean;
  emailEnabled: boolean;
  /** Critical security alerts remain mandatory and cannot be turned off. */
  securityAlerts: true;
  preferredLanguage: NotificationLanguageCode;
  osPermissionStatus: OsPermissionState;
  updatedAt: string;
}

export interface PushDeviceRecord {
  deviceId: string;
  uid: string;
  platform: 'android' | 'web' | 'ios';
  tokenHash: string;
  tokenMasked: string;
  appVersion: string;
  locale: string;
  status: 'active' | 'invalid_removed';
  lastErrorCode: string | null;
  registeredAt: string;
  lastRefreshedAt: string;
  lastDeliveredAt: string | null;
}

export interface NotificationDeliveryLogEntry {
  id: string;
  timestamp: string;
  notificationId: string | null;
  uid: string;
  channel: 'in_app' | 'push' | 'email';
  providerId: string;
  category: NotificationCategory;
  status: DeliveryChannelStatus;
  deviceId: string | null;
  errorCode: string | null;
  message: string;
}

export interface NotificationAuditLogEntry {
  id: string;
  timestamp: string;
  actorUid: string;
  action:
    | 'register_token'
    | 'refresh_token'
    | 'unregister_token'
    | 'invalid_token_cleaned'
    | 'update_preferences'
    | 'mark_read'
    | 'mark_all_read'
    | 'delete_notification'
    | 'dispatch_notification'
    | 'admin_announcement_broadcast'
    | 'rate_limited';
  targetUid: string | null;
  details: string;
}

export interface NotificationProviderStatusDto {
  push: {
    providerId: string;
    enabled: boolean;
    configured: boolean;
    status: 'active' | 'disabled' | 'unconfigured';
    message: string;
  };
  email: {
    providerId: string;
    enabled: boolean;
    configured: boolean;
    status: 'active' | 'disabled' | 'unconfigured';
    message: string;
  };
}

export interface NotificationInboxResponseDto {
  notifications: NotificationRecord[];
  unreadCount: number;
  totalCount: number;
  providerStatus: NotificationProviderStatusDto;
}

export interface DispatchNotificationInput {
  uid: string;
  eventKey: string;
  category: NotificationCategory;
  severity?: NotificationSeverity;
  localizedKey: string;
  localizedParams?: Record<string, string | number>;
  fallbackTitle?: string;
  fallbackMessage?: string;
  actionRoute?: string | null;
  resourceId?: string | null;
  metadata?: Record<string, string | number | boolean>;
  languageOverride?: NotificationLanguageCode;
  recipientEmail?: string | null;
  emailType?: EmailMessageType | null;
  forceCriticalSecurity?: boolean;
}

export interface DispatchNotificationResult {
  deduplicated: boolean;
  notification: NotificationRecord | null;
  inAppStatus: DeliveryChannelStatus;
  pushStatus: DeliveryChannelStatus;
  emailStatus: DeliveryChannelStatus;
  pushDeliveredCount: number;
  invalidTokensRemoved: number;
}

export interface AnnouncementBroadcastResult {
  announcementId: string;
  targetAudience: 'all' | 'free' | 'basic' | 'premium';
  eligibleUsersCount: number;
  createdInAppCount: number;
  pushAttemptedCount: number;
  pushDeliveredCount: number;
  skippedCount: number;
  executedAt: string;
}
