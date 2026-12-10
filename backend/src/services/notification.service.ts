import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type {
  AnnouncementBroadcastResult,
  DeliveryChannelStatus,
  DispatchNotificationInput,
  DispatchNotificationResult,
  NotificationAuditLogEntry,
  NotificationCategory,
  NotificationDeliveryLogEntry,
  NotificationInboxResponseDto,
  NotificationLanguageCode,
  NotificationProviderStatusDto,
  NotificationRecord,
  PushDeviceRecord,
  UserNotificationPreferences
} from '../types/notification.types.ts';
import type { PlanId, UserSubscriptionRecord } from '../types/subscription.types.ts';
import {
  normalizeNotificationLanguage,
  renderLocalizedNotification,
  sanitizeNotificationText
} from '../utils/notificationCatalog.ts';
import { AppHttpError } from '../utils/validation.ts';
import type { ValidatedPreferencePatch } from '../utils/notificationValidation.ts';
import type { LocalizationService } from './localization.service.ts';
import type { NotificationStore } from './notification.store.ts';
import {
  DisabledEmailProviderAdapter,
  DisabledPushProviderAdapter,
  FcmHttpV1ProviderAdapter,
  ResendEmailProviderAdapter,
  WebhookEmailProviderAdapter,
  type EmailProviderAdapter,
  type PushProviderAdapter
} from './notificationProvider.adapter.ts';

export function buildDefaultPushProvider(env: BackendEnvironment): PushProviderAdapter {
  const cfg = env.notifications;
  if (!cfg || (!cfg.fcmServiceAccountEmail && !cfg.fcmServiceAccountPrivateKey && !cfg.pushEnabled)) {
    return new DisabledPushProviderAdapter('fcm_v1');
  }
  return new FcmHttpV1ProviderAdapter({
    enabled: cfg.pushEnabled,
    projectId: cfg.fcmProjectId,
    serviceAccountEmail: cfg.fcmServiceAccountEmail,
    privateKeyPem: cfg.fcmServiceAccountPrivateKey
  });
}

export function buildDefaultEmailProvider(env: BackendEnvironment): EmailProviderAdapter {
  const cfg = env.notifications;
  if (!cfg || !cfg.emailEnabled || cfg.emailProviderId === 'unconfigured') {
    return new DisabledEmailProviderAdapter();
  }
  if (cfg.emailProviderId === 'resend') {
    return new ResendEmailProviderAdapter({
      enabled: cfg.emailEnabled,
      apiKey: cfg.emailApiKey,
      fromAddress: cfg.emailFromAddress,
      baseUrl: cfg.emailApiBaseUrl || undefined
    });
  }
  if (cfg.emailProviderId === 'webhook') {
    return new WebhookEmailProviderAdapter({
      enabled: cfg.emailEnabled,
      webhookUrl: cfg.emailApiBaseUrl,
      apiKey: cfg.emailApiKey,
      fromAddress: cfg.emailFromAddress
    });
  }
  return new DisabledEmailProviderAdapter();
}

export class NotificationService {
  readonly store: NotificationStore;
  private readonly pushProvider: PushProviderAdapter;
  private readonly emailProvider: EmailProviderAdapter;
  private localizationService?: LocalizationService;
  private readonly rateWindowByUid = new Map<string, number[]>();

  constructor(
    store: NotificationStore,
    pushProvider: PushProviderAdapter = new DisabledPushProviderAdapter(),
    emailProvider: EmailProviderAdapter = new DisabledEmailProviderAdapter(),
    localizationService?: LocalizationService
  ) {
    this.store = store;
    this.pushProvider = pushProvider;
    this.emailProvider = emailProvider;
    this.localizationService = localizationService;
  }

  setLocalizationService(localizationService: LocalizationService): void {
    this.localizationService = localizationService;
  }

  getProviderStatus(): NotificationProviderStatusDto {
    const pushStatus: 'active' | 'disabled' | 'unconfigured' = this.pushProvider.enabled
      ? 'active'
      : this.pushProvider.configured
        ? 'disabled'
        : 'unconfigured';
    const emailStatus: 'active' | 'disabled' | 'unconfigured' = this.emailProvider.enabled
      ? 'active'
      : this.emailProvider.configured
        ? 'disabled'
        : 'unconfigured';

    return {
      push: {
        providerId: this.pushProvider.providerId,
        enabled: this.pushProvider.enabled,
        configured: this.pushProvider.configured,
        status: pushStatus,
        message: this.pushProvider.statusMessage
      },
      email: {
        providerId: this.emailProvider.providerId,
        enabled: this.emailProvider.enabled,
        configured: this.emailProvider.configured,
        status: emailStatus,
        message: this.emailProvider.statusMessage
      }
    };
  }

  listInbox(
    uid: string,
    filters?: { category?: NotificationCategory; unreadOnly?: boolean; limit?: number }
  ): NotificationInboxResponseDto {
    const all = this.store.listNotificationsForUser(uid);
    const unreadCount = all.filter((n) => !n.read).length;
    const filtered = all.filter((item) => {
      if (filters?.category && item.category !== filters.category) return false;
      if (filters?.unreadOnly && item.read) return false;
      return true;
    });
    const limit = Math.max(1, Math.min(200, filters?.limit ?? 50));
    return {
      notifications: filtered.slice(0, limit),
      unreadCount,
      totalCount: all.length,
      providerStatus: this.getProviderStatus()
    };
  }

  getUnreadCount(uid: string): number {
    return this.store.listNotificationsForUser(uid).filter((n) => !n.read).length;
  }

  getNotificationDetails(uid: string, notificationId: string): NotificationRecord {
    const existing = this.store.getNotificationById(notificationId);
    if (!existing) {
      throw new AppHttpError(404, 'NOTIFICATION_NOT_FOUND', 'Notification not found.');
    }
    if (existing.uid !== uid) {
      throw new AppHttpError(
        403,
        'FORBIDDEN',
        'You do not have permission to access another user’s notification.'
      );
    }
    return existing;
  }

  markAsRead(uid: string, notificationId: string, nowMs = Date.now()): NotificationRecord {
    const existing = this.getNotificationDetails(uid, notificationId);
    if (existing.read) return existing;
    const nowIso = new Date(nowMs).toISOString();
    const updated = this.store.saveNotification({
      ...existing,
      read: true,
      readAt: nowIso,
      updatedAt: nowIso
    });
    this.store.appendAuditLog({
      actorUid: uid,
      action: 'mark_read',
      targetUid: uid,
      details: `notificationId=${notificationId}`
    });
    return updated;
  }

  markAllAsRead(
    uid: string,
    category?: NotificationCategory,
    nowMs = Date.now()
  ): { updatedCount: number; unreadCount: number } {
    const nowIso = new Date(nowMs).toISOString();
    const all = this.store.listNotificationsForUser(uid);
    let updatedCount = 0;
    for (const item of all) {
      if (!item.read && (!category || item.category === category)) {
        this.store.saveNotification({
          ...item,
          read: true,
          readAt: nowIso,
          updatedAt: nowIso
        });
        updatedCount += 1;
      }
    }
    this.store.appendAuditLog({
      actorUid: uid,
      action: 'mark_all_read',
      targetUid: uid,
      details: `updatedCount=${updatedCount}${category ? ` category=${category}` : ''}`
    });
    return {
      updatedCount,
      unreadCount: this.getUnreadCount(uid)
    };
  }

  deleteNotification(uid: string, notificationId: string): { deleted: boolean; unreadCount: number } {
    // Verifies ownership before deletion (throws 404 or 403 cleanly)
    this.getNotificationDetails(uid, notificationId);
    const deleted = this.store.deleteNotification(uid, notificationId);
    this.store.appendAuditLog({
      actorUid: uid,
      action: 'delete_notification',
      targetUid: uid,
      details: `notificationId=${notificationId}`
    });
    return {
      deleted,
      unreadCount: this.getUnreadCount(uid)
    };
  }

  getPreferences(uid: string, acceptLanguageHeader?: string | string[]): UserNotificationPreferences {
    const prefs = this.store.getPreferences(uid);
    if (prefs.preferredLanguage === 'en' && acceptLanguageHeader) {
      const normalized = Array.isArray(acceptLanguageHeader)
        ? acceptLanguageHeader[0]
        : acceptLanguageHeader;
      if (normalized && !normalized.toLowerCase().startsWith('en')) {
        return {
          ...prefs,
          preferredLanguage: normalizeNotificationLanguage(normalized)
        };
      }
    }
    return prefs;
  }

  updatePreferences(
    uid: string,
    patch: ValidatedPreferencePatch,
    nowMs = Date.now()
  ): UserNotificationPreferences {
    const existing = this.store.getPreferences(uid);
    const nowIso = new Date(nowMs).toISOString();
    const updated = this.store.savePreferences({
      ...existing,
      pushEnabled: patch.pushEnabled ?? existing.pushEnabled,
      inAppEnabled: patch.inAppEnabled ?? existing.inAppEnabled,
      aiTaskUpdates: patch.aiTaskUpdates ?? existing.aiTaskUpdates,
      subscriptionUpdates: patch.subscriptionUpdates ?? existing.subscriptionUpdates,
      productAnnouncements: patch.productAnnouncements ?? existing.productAnnouncements,
      emailEnabled: patch.emailEnabled ?? existing.emailEnabled,
      securityAlerts: true,
      preferredLanguage: patch.preferredLanguage ?? existing.preferredLanguage,
      osPermissionStatus: patch.osPermissionStatus ?? existing.osPermissionStatus,
      updatedAt: nowIso
    });
    this.store.appendAuditLog({
      timestamp: nowIso,
      actorUid: uid,
      action: 'update_preferences',
      targetUid: uid,
      details: `push=${updated.pushEnabled} inApp=${updated.inAppEnabled} lang=${updated.preferredLanguage}`
    });
    return updated;
  }

  registerDeviceToken(params: {
    uid: string;
    deviceId: string;
    token: string;
    platform: 'android' | 'web' | 'ios';
    appVersion: string;
    locale: string;
  }): { device: PushDeviceRecord; devicesCount: number } {
    const { record, action } = this.store.upsertDeviceToken({
      uid: params.uid,
      deviceId: params.deviceId,
      platform: params.platform,
      rawToken: params.token,
      appVersion: params.appVersion,
      locale: params.locale
    });
    this.store.appendAuditLog({
      actorUid: params.uid,
      action,
      targetUid: params.uid,
      details: `deviceId=${record.deviceId} platform=${record.platform} token=${record.tokenMasked}`
    });
    return {
      device: record,
      devicesCount: this.store.getActiveDevicesForUser(params.uid).length
    };
  }

  unregisterDeviceToken(uid: string, deviceId: string): { removed: boolean; devicesCount: number } {
    const removed = this.store.removeDeviceToken(uid, deviceId);
    this.store.appendAuditLog({
      actorUid: uid,
      action: 'unregister_token',
      targetUid: uid,
      details: `deviceId=${deviceId} removed=${removed}`
    });
    return {
      removed,
      devicesCount: this.store.getActiveDevicesForUser(uid).length
    };
  }

  listUserDevices(uid: string): PushDeviceRecord[] {
    return this.store.getActiveDevicesForUser(uid);
  }

  private isDispatchRateLimited(uid: string, nowMs: number): boolean {
    const windowMs = 60_000;
    const maxPerMinute = 120;
    const prev = this.rateWindowByUid.get(uid) ?? [];
    const active = prev.filter((ts) => nowMs - ts < windowMs);
    if (active.length >= maxPerMinute) {
      this.rateWindowByUid.set(uid, active);
      return true;
    }
    active.push(nowMs);
    this.rateWindowByUid.set(uid, active);
    return false;
  }

  private isCategoryAllowedByPreferences(
    category: NotificationCategory,
    prefs: UserNotificationPreferences,
    forceCriticalSecurity?: boolean
  ): boolean {
    if (category === 'security' || forceCriticalSecurity) {
      return true;
    }
    if (category === 'ai_studio') return prefs.aiTaskUpdates;
    if (category === 'subscription' || category === 'payment') return prefs.subscriptionUpdates;
    if (category === 'announcement') return prefs.productAnnouncements;
    return true;
  }

  async dispatchToUser(
    input: DispatchNotificationInput,
    nowMs = Date.now()
  ): Promise<DispatchNotificationResult> {
    const existing = this.store.findByUidAndEventKey(input.uid, input.eventKey);
    if (existing) {
      return {
        deduplicated: true,
        notification: existing,
        inAppStatus: 'skipped_disabled',
        pushStatus: existing.pushStatus,
        emailStatus: existing.emailStatus,
        pushDeliveredCount: 0,
        invalidTokensRemoved: 0
      };
    }

    const isCritical = input.category === 'security' || Boolean(input.forceCriticalSecurity);
    if (!isCritical && this.isDispatchRateLimited(input.uid, nowMs)) {
      this.store.appendAuditLog({
        actorUid: 'system',
        action: 'rate_limited',
        targetUid: input.uid,
        details: `Skipped excess notification dispatch for category=${input.category}`
      });
      return {
        deduplicated: false,
        notification: null,
        inAppStatus: 'skipped_disabled',
        pushStatus: 'not_attempted',
        emailStatus: 'not_attempted',
        pushDeliveredCount: 0,
        invalidTokensRemoved: 0
      };
    }

    const prefs = this.store.getPreferences(input.uid);
    const categoryAllowed = this.isCategoryAllowedByPreferences(
      input.category,
      prefs,
      input.forceCriticalSecurity
    );
    const allowInApp = isCritical || (prefs.inAppEnabled && categoryAllowed);
    const allowPush = isCritical || (prefs.pushEnabled && categoryAllowed);

    const requestedLanguage = normalizeNotificationLanguage(
      input.languageOverride ?? prefs.preferredLanguage ?? 'en'
    );
    const dynamicOverride =
      input.localizedKey !== 'admin.announcement'
        ? this.localizationService?.resolveDynamicNotificationText(
            input.localizedKey,
            requestedLanguage,
            input.localizedParams ?? {}
          )
        : null;
    const configuredFallback = normalizeNotificationLanguage(
      this.localizationService?.store.getFallbackLanguageCode() ?? 'en'
    );
    const rendered = dynamicOverride
      ? {
          language: normalizeNotificationLanguage(dynamicOverride.language),
          title: sanitizeNotificationText(dynamicOverride.title, 140) || 'Notification',
          message: sanitizeNotificationText(dynamicOverride.message, 800)
        }
      : renderLocalizedNotification({
          localizedKey: input.localizedKey,
          language: requestedLanguage,
          fallbackLanguage: configuredFallback,
          localizedParams: input.localizedParams,
          fallbackTitle: input.fallbackTitle,
          fallbackMessage: input.fallbackMessage
        });

    const nowIso = new Date(nowMs).toISOString();
    const notificationId = `notif_${crypto.randomBytes(8).toString('hex')}`;

    let pushStatus: DeliveryChannelStatus = 'not_attempted';
    let pushDeliveredCount = 0;
    let invalidTokensRemoved = 0;

    if (!allowPush) {
      pushStatus = 'skipped_disabled';
    } else if (!this.pushProvider.enabled) {
      pushStatus = 'skipped_unconfigured';
      this.store.appendDeliveryLog({
        timestamp: nowIso,
        notificationId: allowInApp ? notificationId : null,
        uid: input.uid,
        channel: 'push',
        providerId: this.pushProvider.providerId,
        category: input.category,
        status: 'skipped_unconfigured',
        deviceId: null,
        errorCode: 'PUSH_PROVIDER_UNCONFIGURED',
        message: this.pushProvider.statusMessage
      });
    } else {
      const devices = this.store.getActiveDevicesForUser(input.uid);
      if (devices.length === 0) {
        pushStatus = 'skipped_no_device';
      } else {
        let anyFailed = false;
        for (const device of devices) {
          const rawToken = this.store.getDeliveryToken(input.uid, device.deviceId);
          if (!rawToken) continue;
          const result = await this.pushProvider.sendToToken({
            token: rawToken,
            title: rendered.title,
            body: rendered.message,
            category: input.category,
            notificationId,
            actionRoute: input.actionRoute ?? null,
            language: rendered.language
          });

          if (result.delivered) {
            pushDeliveredCount += 1;
            this.store.markDeviceDelivered(input.uid, device.deviceId, nowIso);
            this.store.appendDeliveryLog({
              timestamp: nowIso,
              notificationId: allowInApp ? notificationId : null,
              uid: input.uid,
              channel: 'push',
              providerId: result.providerId,
              category: input.category,
              status: 'delivered',
              deviceId: device.deviceId,
              errorCode: null,
              message: `Delivered to ${device.platform} (${device.tokenMasked})`
            });
          } else {
            anyFailed = true;
            const errorCode = result.errorCode ?? 'PUSH_DELIVERY_FAILED';
            if (result.invalidToken) {
              const removed = this.store.markDeviceInvalidAndRemove(
                input.uid,
                device.deviceId,
                errorCode
              );
              if (removed) {
                invalidTokensRemoved += 1;
                this.store.appendAuditLog({
                  timestamp: nowIso,
                  actorUid: 'system',
                  action: 'invalid_token_cleaned',
                  targetUid: input.uid,
                  details: `Removed invalid push token deviceId=${device.deviceId} (${device.tokenMasked}) error=${errorCode}`
                });
              }
            }
            this.store.appendDeliveryLog({
              timestamp: nowIso,
              notificationId: allowInApp ? notificationId : null,
              uid: input.uid,
              channel: 'push',
              providerId: result.providerId,
              category: input.category,
              status: 'failed',
              deviceId: device.deviceId,
              errorCode,
              message: sanitizeNotificationText(
                result.errorMessage ?? `Push delivery failed for ${device.tokenMasked}`,
                240
              )
            });
          }
        }
        pushStatus = pushDeliveredCount > 0 ? 'delivered' : anyFailed ? 'failed' : 'skipped_no_device';
      }
    }

    let emailStatus: DeliveryChannelStatus = 'not_attempted';
    if (input.emailType) {
      if (!input.recipientEmail) {
        emailStatus = 'skipped_no_recipient';
      } else if (!isCritical && !prefs.emailEnabled) {
        emailStatus = 'skipped_disabled';
      } else if (!this.emailProvider.enabled) {
        emailStatus = 'skipped_unconfigured';
        this.store.appendDeliveryLog({
          timestamp: nowIso,
          notificationId: allowInApp ? notificationId : null,
          uid: input.uid,
          channel: 'email',
          providerId: this.emailProvider.providerId,
          category: input.category,
          status: 'skipped_unconfigured',
          deviceId: null,
          errorCode: 'EMAIL_PROVIDER_UNCONFIGURED',
          message: this.emailProvider.statusMessage
        });
      } else {
        const emailResult = await this.emailProvider.sendEmail({
          toEmail: input.recipientEmail,
          subject: rendered.title,
          textBody: rendered.message,
          emailType: input.emailType,
          notificationId,
          language: rendered.language
        });
        emailStatus = emailResult.delivered ? 'delivered' : 'failed';
        this.store.appendDeliveryLog({
          timestamp: nowIso,
          notificationId: allowInApp ? notificationId : null,
          uid: input.uid,
          channel: 'email',
          providerId: emailResult.providerId,
          category: input.category,
          status: emailStatus,
          deviceId: null,
          errorCode: emailResult.errorCode ?? null,
          message: emailResult.delivered
            ? `Email (${input.emailType}) sent via ${emailResult.providerId}`
            : sanitizeNotificationText(emailResult.errorMessage ?? 'Email send failed', 240)
        });
      }
    }

    let savedRecord: NotificationRecord | null = null;
    const inAppStatus: DeliveryChannelStatus = allowInApp ? 'delivered' : 'skipped_disabled';

    if (allowInApp) {
      savedRecord = this.store.saveNotification({
        id: notificationId,
        uid: input.uid,
        eventKey: input.eventKey,
        category: input.category,
        severity: input.severity ?? 'info',
        localizedKey: input.localizedKey,
        localizedParams: input.localizedParams ?? {},
        language: rendered.language,
        title: rendered.title,
        message: rendered.message,
        actionRoute: input.actionRoute ?? null,
        resourceId: input.resourceId ?? null,
        metadata: input.metadata ?? {},
        read: false,
        readAt: null,
        pushStatus,
        emailStatus,
        createdAt: nowIso,
        updatedAt: nowIso
      });
      this.store.appendDeliveryLog({
        timestamp: nowIso,
        notificationId: savedRecord.id,
        uid: input.uid,
        channel: 'in_app',
        providerId: 'internal_inbox',
        category: input.category,
        status: 'delivered',
        deviceId: null,
        errorCode: null,
        message: `Stored localized (${rendered.language}) in-app notification.`
      });
    }

    return {
      deduplicated: false,
      notification: savedRecord,
      inAppStatus,
      pushStatus,
      emailStatus,
      pushDeliveredCount,
      invalidTokensRemoved
    };
  }

  async evaluateSubscriptionRemindersForUser(
    uid: string,
    subscription: UserSubscriptionRecord,
    planName: string,
    nowMs = Date.now()
  ): Promise<DispatchNotificationResult | null> {
    if (subscription.planId === 'free' || !subscription.expirationDate || subscription.status !== 'active') {
      return null;
    }
    const expMs = Date.parse(subscription.expirationDate);
    if (!Number.isFinite(expMs) || expMs <= nowMs) {
      return null;
    }
    const remainingMs = expMs - nowMs;
    const reminderWindowMs = 72 * 3_600_000;
    if (remainingMs > reminderWindowMs) {
      return null;
    }
    const hoursRemaining = Math.max(1, Math.ceil(remainingMs / 3_600_000));
    return this.dispatchToUser(
      {
        uid,
        eventKey: `sub_expiring:${subscription.subscriptionId}:${subscription.expirationDate}`,
        category: 'subscription',
        severity: 'warning',
        localizedKey: 'subscription.expiring_soon',
        localizedParams: {
          planName,
          hoursRemaining,
          expiresAt: subscription.expirationDate.slice(0, 10)
        },
        actionRoute: 'subscription',
        resourceId: subscription.subscriptionId
      },
      nowMs
    );
  }

  async dispatchAnnouncementBroadcast(params: {
    actorUid: string;
    announcementId: string;
    title: string;
    message: string;
    category: NotificationCategory;
    severity: 'info' | 'warning' | 'critical';
    targetAudience: 'all' | 'free' | 'basic' | 'premium';
    recipients: Array<{ uid: string; planId: PlanId }>;
    nowMs?: number;
  }): Promise<AnnouncementBroadcastResult> {
    const nowMs = params.nowMs ?? Date.now();
    const eligible = params.recipients.filter((r) => {
      if (params.targetAudience === 'all') return true;
      return r.planId === params.targetAudience;
    });

    let createdInAppCount = 0;
    let pushAttemptedCount = 0;
    let pushDeliveredCount = 0;
    let skippedCount = 0;

    for (const recipient of eligible) {
      const result = await this.dispatchToUser(
        {
          uid: recipient.uid,
          eventKey: `admin_ann:${params.announcementId}:${recipient.uid}`,
          category: params.category,
          severity: params.severity === 'critical' ? 'critical' : params.severity === 'warning' ? 'warning' : 'info',
          localizedKey: 'admin.announcement',
          localizedParams: {
            title: params.title,
            message: params.message
          },
          actionRoute: 'notifications',
          resourceId: params.announcementId,
          forceCriticalSecurity: params.category === 'security' || params.severity === 'critical'
        },
        nowMs
      );
      if (result.inAppStatus === 'delivered' && !result.deduplicated) {
        createdInAppCount += 1;
      } else {
        skippedCount += 1;
      }
      if (result.pushStatus === 'delivered' || result.pushStatus === 'failed') {
        pushAttemptedCount += 1;
      }
      pushDeliveredCount += result.pushDeliveredCount;
    }

    const executedAt = new Date(nowMs).toISOString();
    this.store.appendAuditLog({
      timestamp: executedAt,
      actorUid: params.actorUid,
      action: 'admin_announcement_broadcast',
      targetUid: null,
      details: `announcementId=${params.announcementId} audience=${params.targetAudience} eligible=${eligible.length} inApp=${createdInAppCount}`
    });

    return {
      announcementId: params.announcementId,
      targetAudience: params.targetAudience,
      eligibleUsersCount: eligible.length,
      createdInAppCount,
      pushAttemptedCount,
      pushDeliveredCount,
      skippedCount,
      executedAt
    };
  }

  getAdminNotificationHistory(limit = 100): {
    providerStatus: NotificationProviderStatusDto;
    deliveryLogs: NotificationDeliveryLogEntry[];
    auditLogs: NotificationAuditLogEntry[];
  } {
    return {
      providerStatus: this.getProviderStatus(),
      deliveryLogs: this.store.listDeliveryLogs(limit),
      auditLogs: this.store.listAuditLogs(limit)
    };
  }
}
