import {
  ALL_NOTIFICATION_CATEGORIES,
  SUPPORTED_NOTIFICATION_LANGUAGES,
  type NotificationCategory,
  type NotificationLanguageCode,
  type OsPermissionState
} from '../types/notification.types.ts';
import { tryParseNotificationLanguage } from './notificationCatalog.ts';
import { AppHttpError } from './validation.ts';

function ensureObject(body: unknown, message = 'Request body must be a JSON object.'): Record<string, unknown> {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new AppHttpError(400, 'INVALID_REQUEST_BODY', message);
  }
  return body as Record<string, unknown>;
}

export function validateNotificationListQuery(query: Record<string, unknown>): {
  category?: NotificationCategory;
  unreadOnly: boolean;
  limit: number;
} {
  let category: NotificationCategory | undefined;
  if (query.category !== undefined && String(query.category).trim() !== '' && String(query.category).trim() !== 'all') {
    const rawCat = String(query.category).trim();
    if (!(ALL_NOTIFICATION_CATEGORIES as readonly string[]).includes(rawCat)) {
      throw new AppHttpError(400, 'INVALID_NOTIFICATION_CATEGORY', `Unsupported notification category "${rawCat}".`);
    }
    category = rawCat as NotificationCategory;
  }

  const unreadOnly = String(query.unreadOnly ?? 'false').trim().toLowerCase() === 'true';
  let limit = 50;
  if (query.limit !== undefined) {
    const parsed = Number.parseInt(String(query.limit), 10);
    if (!Number.isFinite(parsed) || parsed < 1 || parsed > 200) {
      throw new AppHttpError(400, 'INVALID_LIMIT', 'limit must be between 1 and 200.');
    }
    limit = parsed;
  }
  return { category, unreadOnly, limit };
}

export function validateDeviceTokenRegistrationBody(body: unknown): {
  deviceId: string;
  token: string;
  platform: 'android' | 'web' | 'ios';
  appVersion: string;
  locale: string;
} {
  const obj = ensureObject(body);
  const deviceId = typeof obj.deviceId === 'string' ? obj.deviceId.trim() : '';
  if (!deviceId || deviceId.length < 3 || deviceId.length > 128 || !/^[A-Za-z0-9._:-]+$/.test(deviceId)) {
    throw new AppHttpError(400, 'INVALID_DEVICE_ID', 'deviceId must be 3-128 safe identifier characters.');
  }

  const token = typeof obj.token === 'string' ? obj.token.trim() : '';
  if (!token || token.length < 16 || token.length > 4096 || /[\s\u0000-\u001F]/.test(token)) {
    throw new AppHttpError(400, 'INVALID_PUSH_TOKEN', 'Push device token must be 16-4096 non-whitespace characters.');
  }

  const rawPlatform = typeof obj.platform === 'string' ? obj.platform.trim().toLowerCase() : 'android';
  if (rawPlatform !== 'android' && rawPlatform !== 'web' && rawPlatform !== 'ios') {
    throw new AppHttpError(400, 'INVALID_PLATFORM', 'platform must be android, web, or ios.');
  }

  const appVersion =
    typeof obj.appVersion === 'string' && obj.appVersion.trim()
      ? obj.appVersion.trim().slice(0, 32)
      : '1.23.0';
  const locale =
    typeof obj.locale === 'string' && obj.locale.trim()
      ? obj.locale.trim().slice(0, 16)
      : 'en';

  return {
    deviceId,
    token,
    platform: rawPlatform,
    appVersion,
    locale
  };
}

export interface ValidatedPreferencePatch {
  pushEnabled?: boolean;
  inAppEnabled?: boolean;
  aiTaskUpdates?: boolean;
  subscriptionUpdates?: boolean;
  productAnnouncements?: boolean;
  emailEnabled?: boolean;
  preferredLanguage?: NotificationLanguageCode;
  osPermissionStatus?: OsPermissionState;
}

export function validateNotificationPreferencesPatch(body: unknown): ValidatedPreferencePatch {
  const obj = ensureObject(body);
  if (obj.securityAlerts === false) {
    throw new AppHttpError(
      400,
      'SECURITY_ALERTS_REQUIRED',
      'Critical security alerts cannot be disabled.'
    );
  }

  const patch: ValidatedPreferencePatch = {};
  const boolFields: Array<
    'pushEnabled' | 'inAppEnabled' | 'aiTaskUpdates' | 'subscriptionUpdates' | 'productAnnouncements' | 'emailEnabled'
  > = [
    'pushEnabled',
    'inAppEnabled',
    'aiTaskUpdates',
    'subscriptionUpdates',
    'productAnnouncements',
    'emailEnabled'
  ];

  for (const field of boolFields) {
    if (obj[field] !== undefined) {
      if (typeof obj[field] !== 'boolean') {
        throw new AppHttpError(400, 'INVALID_PREFERENCE_VALUE', `${field} must be a boolean.`);
      }
      patch[field] = obj[field] as boolean;
    }
  }

  if (obj.preferredLanguage !== undefined) {
    const rawLang = typeof obj.preferredLanguage === 'string' ? obj.preferredLanguage : '';
    const parsedLang = tryParseNotificationLanguage(rawLang);
    if (!parsedLang) {
      throw new AppHttpError(
        400,
        'INVALID_LANGUAGE',
        `preferredLanguage must be one of: ${SUPPORTED_NOTIFICATION_LANGUAGES.join(', ')}.`
      );
    }
    patch.preferredLanguage = parsedLang;
  }

  if (obj.osPermissionStatus !== undefined) {
    const osState = typeof obj.osPermissionStatus === 'string' ? obj.osPermissionStatus.trim().toLowerCase() : '';
    if (osState !== 'unknown' && osState !== 'granted' && osState !== 'denied' && osState !== 'not_determined') {
      throw new AppHttpError(
        400,
        'INVALID_OS_PERMISSION_STATUS',
        'osPermissionStatus must be unknown, granted, denied, or not_determined.'
      );
    }
    patch.osPermissionStatus = osState as OsPermissionState;
  }

  return patch;
}
