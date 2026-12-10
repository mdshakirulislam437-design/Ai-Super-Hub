import crypto from 'node:crypto';
import type {
  NotificationAuditLogEntry,
  NotificationDeliveryLogEntry,
  NotificationRecord,
  PushDeviceRecord,
  UserNotificationPreferences
} from '../types/notification.types.ts';

export function hashPushToken(token: string): string {
  return crypto.createHash('sha256').update(token.trim()).digest('hex');
}

export function maskPushToken(token: string): string {
  const trimmed = token.trim();
  if (trimmed.length <= 10) return 'tok_***';
  return `${trimmed.slice(0, 6)}...${trimmed.slice(-4)}`;
}

export interface NotificationStore {
  getNotificationById(id: string): NotificationRecord | undefined;
  findByUidAndEventKey(uid: string, eventKey: string): NotificationRecord | undefined;
  saveNotification(record: NotificationRecord): NotificationRecord;
  listNotificationsForUser(uid: string): NotificationRecord[];
  deleteNotification(uid: string, notificationId: string): boolean;
  getPreferences(uid: string): UserNotificationPreferences;
  savePreferences(prefs: UserNotificationPreferences): UserNotificationPreferences;
  listAllPreferenceRecords(): UserNotificationPreferences[];
  upsertDeviceToken(params: {
    uid: string;
    deviceId: string;
    platform: 'android' | 'web' | 'ios';
    rawToken: string;
    appVersion: string;
    locale: string;
  }): { record: PushDeviceRecord; action: 'register_token' | 'refresh_token' };
  getActiveDevicesForUser(uid: string): PushDeviceRecord[];
  listDevicesForUser(uid: string): PushDeviceRecord[];
  getDeliveryToken(uid: string, deviceId: string): string | null;
  markDeviceDelivered(uid: string, deviceId: string, deliveredAt: string): void;
  markDeviceInvalidAndRemove(uid: string, deviceId: string, errorCode: string): PushDeviceRecord | null;
  removeDeviceToken(uid: string, deviceId: string): boolean;
  appendDeliveryLog(
    entry: Omit<NotificationDeliveryLogEntry, 'id' | 'timestamp'> & { timestamp?: string }
  ): NotificationDeliveryLogEntry;
  listDeliveryLogs(limit?: number): NotificationDeliveryLogEntry[];
  appendAuditLog(
    entry: Omit<NotificationAuditLogEntry, 'id' | 'timestamp'> & { timestamp?: string }
  ): NotificationAuditLogEntry;
  listAuditLogs(limit?: number): NotificationAuditLogEntry[];
  deleteAllForUser?(uid: string): number;
}

export class InMemoryNotificationStore implements NotificationStore {
  private readonly notificationsById = new Map<string, NotificationRecord>();
  private readonly eventKeysByUid = new Map<string, Map<string, string>>();
  private readonly preferencesByUid = new Map<string, UserNotificationPreferences>();
  private readonly devicesByUid = new Map<string, Map<string, PushDeviceRecord>>();
  // Isolated vault for outbound delivery only; never returned by any DTO or log method.
  private readonly rawTokenVault = new Map<string, string>();
  private readonly deliveryLogs: NotificationDeliveryLogEntry[] = [];
  private readonly auditLogs: NotificationAuditLogEntry[] = [];

  private vaultKey(uid: string, deviceId: string): string {
    return `${uid}::${deviceId}`;
  }

  getNotificationById(id: string): NotificationRecord | undefined {
    const found = this.notificationsById.get(id);
    return found
      ? {
          ...found,
          localizedParams: { ...found.localizedParams },
          metadata: { ...found.metadata }
        }
      : undefined;
  }

  findByUidAndEventKey(uid: string, eventKey: string): NotificationRecord | undefined {
    const id = this.eventKeysByUid.get(uid)?.get(eventKey);
    if (!id) return undefined;
    return this.getNotificationById(id);
  }

  saveNotification(record: NotificationRecord): NotificationRecord {
    const copy: NotificationRecord = {
      ...record,
      localizedParams: { ...record.localizedParams },
      metadata: { ...record.metadata }
    };
    this.notificationsById.set(copy.id, copy);
    let userEventMap = this.eventKeysByUid.get(copy.uid);
    if (!userEventMap) {
      userEventMap = new Map<string, string>();
      this.eventKeysByUid.set(copy.uid, userEventMap);
    }
    userEventMap.set(copy.eventKey, copy.id);
    return {
      ...copy,
      localizedParams: { ...copy.localizedParams },
      metadata: { ...copy.metadata }
    };
  }

  listNotificationsForUser(uid: string): NotificationRecord[] {
    const results: NotificationRecord[] = [];
    for (const item of this.notificationsById.values()) {
      if (item.uid === uid) {
        results.push({
          ...item,
          localizedParams: { ...item.localizedParams },
          metadata: { ...item.metadata }
        });
      }
    }
    results.sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt));
    return results;
  }

  deleteNotification(uid: string, notificationId: string): boolean {
    const existing = this.notificationsById.get(notificationId);
    if (!existing || existing.uid !== uid) {
      return false;
    }
    this.notificationsById.delete(notificationId);
    const userEventMap = this.eventKeysByUid.get(uid);
    if (userEventMap && userEventMap.get(existing.eventKey) === notificationId) {
      userEventMap.delete(existing.eventKey);
    }
    return true;
  }

  getPreferences(uid: string): UserNotificationPreferences {
    const existing = this.preferencesByUid.get(uid);
    if (existing) {
      return { ...existing };
    }
    const defaults: UserNotificationPreferences = {
      uid,
      pushEnabled: true,
      inAppEnabled: true,
      aiTaskUpdates: true,
      subscriptionUpdates: true,
      productAnnouncements: true,
      emailEnabled: false,
      securityAlerts: true,
      preferredLanguage: 'en',
      osPermissionStatus: 'unknown',
      updatedAt: new Date().toISOString()
    };
    this.preferencesByUid.set(uid, defaults);
    return { ...defaults };
  }

  savePreferences(prefs: UserNotificationPreferences): UserNotificationPreferences {
    const copy: UserNotificationPreferences = {
      ...prefs,
      securityAlerts: true
    };
    this.preferencesByUid.set(prefs.uid, copy);
    return { ...copy };
  }

  listAllPreferenceRecords(): UserNotificationPreferences[] {
    return Array.from(this.preferencesByUid.values()).map((p) => ({ ...p }));
  }

  upsertDeviceToken(params: {
    uid: string;
    deviceId: string;
    platform: 'android' | 'web' | 'ios';
    rawToken: string;
    appVersion: string;
    locale: string;
  }): { record: PushDeviceRecord; action: 'register_token' | 'refresh_token' } {
    const now = new Date().toISOString();
    const tokenHash = hashPushToken(params.rawToken);
    const tokenMasked = maskPushToken(params.rawToken);
    let userMap = this.devicesByUid.get(params.uid);
    if (!userMap) {
      userMap = new Map<string, PushDeviceRecord>();
      this.devicesByUid.set(params.uid, userMap);
    }
    const existing = userMap.get(params.deviceId);
    const action: 'register_token' | 'refresh_token' = existing ? 'refresh_token' : 'register_token';
    const record: PushDeviceRecord = {
      deviceId: params.deviceId,
      uid: params.uid,
      platform: params.platform,
      tokenHash,
      tokenMasked,
      appVersion: params.appVersion,
      locale: params.locale,
      status: 'active',
      lastErrorCode: null,
      registeredAt: existing?.registeredAt ?? now,
      lastRefreshedAt: now,
      lastDeliveredAt: existing?.lastDeliveredAt ?? null
    };
    userMap.set(params.deviceId, record);
    this.rawTokenVault.set(this.vaultKey(params.uid, params.deviceId), params.rawToken.trim());
    return { record: { ...record }, action };
  }

  getActiveDevicesForUser(uid: string): PushDeviceRecord[] {
    const userMap = this.devicesByUid.get(uid);
    if (!userMap) return [];
    return Array.from(userMap.values())
      .filter((d) => d.status === 'active')
      .map((d) => ({ ...d }));
  }

  listDevicesForUser(uid: string): PushDeviceRecord[] {
    const userMap = this.devicesByUid.get(uid);
    if (!userMap) return [];
    return Array.from(userMap.values()).map((d) => ({ ...d }));
  }

  getDeliveryToken(uid: string, deviceId: string): string | null {
    return this.rawTokenVault.get(this.vaultKey(uid, deviceId)) ?? null;
  }

  markDeviceDelivered(uid: string, deviceId: string, deliveredAt: string): void {
    const existing = this.devicesByUid.get(uid)?.get(deviceId);
    if (!existing) return;
    existing.lastDeliveredAt = deliveredAt;
    existing.lastErrorCode = null;
  }

  markDeviceInvalidAndRemove(uid: string, deviceId: string, errorCode: string): PushDeviceRecord | null {
    const userMap = this.devicesByUid.get(uid);
    if (!userMap) return null;
    const existing = userMap.get(deviceId);
    if (!existing) return null;
    const removedRecord: PushDeviceRecord = {
      ...existing,
      status: 'invalid_removed',
      lastErrorCode: errorCode
    };
    userMap.delete(deviceId);
    this.rawTokenVault.delete(this.vaultKey(uid, deviceId));
    return removedRecord;
  }

  removeDeviceToken(uid: string, deviceId: string): boolean {
    const userMap = this.devicesByUid.get(uid);
    this.rawTokenVault.delete(this.vaultKey(uid, deviceId));
    if (!userMap) return false;
    return userMap.delete(deviceId);
  }

  appendDeliveryLog(
    entry: Omit<NotificationDeliveryLogEntry, 'id' | 'timestamp'> & { timestamp?: string }
  ): NotificationDeliveryLogEntry {
    const full: NotificationDeliveryLogEntry = {
      id: `ndel_${crypto.randomBytes(6).toString('hex')}`,
      timestamp: entry.timestamp ?? new Date().toISOString(),
      notificationId: entry.notificationId,
      uid: entry.uid,
      channel: entry.channel,
      providerId: entry.providerId,
      category: entry.category,
      status: entry.status,
      deviceId: entry.deviceId,
      errorCode: entry.errorCode,
      message: entry.message
    };
    this.deliveryLogs.unshift(full);
    if (this.deliveryLogs.length > 500) this.deliveryLogs.length = 500;
    return { ...full };
  }

  listDeliveryLogs(limit = 100): NotificationDeliveryLogEntry[] {
    return this.deliveryLogs.slice(0, limit).map((l) => ({ ...l }));
  }

  appendAuditLog(
    entry: Omit<NotificationAuditLogEntry, 'id' | 'timestamp'> & { timestamp?: string }
  ): NotificationAuditLogEntry {
    const full: NotificationAuditLogEntry = {
      id: `naud_${crypto.randomBytes(6).toString('hex')}`,
      timestamp: entry.timestamp ?? new Date().toISOString(),
      actorUid: entry.actorUid,
      action: entry.action,
      targetUid: entry.targetUid,
      details: entry.details
    };
    this.auditLogs.unshift(full);
    if (this.auditLogs.length > 500) this.auditLogs.length = 500;
    return { ...full };
  }

  listAuditLogs(limit = 100): NotificationAuditLogEntry[] {
    return this.auditLogs.slice(0, limit).map((l) => ({ ...l }));
  }

  deleteAllForUser(uid: string): number {
    let removed = 0;
    for (const [id, rec] of this.notificationsById.entries()) {
      if (rec.uid === uid) {
        this.notificationsById.delete(id);
        removed += 1;
      }
    }
    this.eventKeysByUid.delete(uid);
    this.preferencesByUid.delete(uid);
    const devMap = this.devicesByUid.get(uid);
    if (devMap) {
      for (const devId of devMap.keys()) {
        this.rawTokenVault.delete(this.vaultKey(uid, devId));
      }
      this.devicesByUid.delete(uid);
    }
    return removed;
  }
}
