import crypto from 'node:crypto';
import type {
  EmailMessageType,
  NotificationCategory
} from '../types/notification.types.ts';

export interface PushDispatchPayload {
  token: string;
  title: string;
  body: string;
  category: NotificationCategory;
  notificationId: string;
  actionRoute?: string | null;
  language: string;
}

export interface PushSendResult {
  delivered: boolean;
  status: 'delivered' | 'failed' | 'skipped_unconfigured';
  providerId: string;
  providerMessageId?: string;
  errorCode?: string;
  errorMessage?: string;
  invalidToken?: boolean;
}

export interface PushProviderAdapter {
  readonly providerId: string;
  readonly enabled: boolean;
  readonly configured: boolean;
  readonly statusMessage: string;
  sendToToken(payload: PushDispatchPayload): Promise<PushSendResult>;
}

export class DisabledPushProviderAdapter implements PushProviderAdapter {
  readonly providerId: string;
  readonly enabled = false;
  readonly configured = false;
  readonly statusMessage: string;

  constructor(
    providerId = 'fcm',
    statusMessage = 'Push notifications are disabled or FCM credentials are not configured on backend.'
  ) {
    this.providerId = providerId;
    this.statusMessage = statusMessage;
  }

  async sendToToken(): Promise<PushSendResult> {
    return {
      delivered: false,
      status: 'skipped_unconfigured',
      providerId: this.providerId,
      errorCode: 'PUSH_PROVIDER_UNCONFIGURED',
      errorMessage: this.statusMessage
    };
  }
}

function base64UrlEncode(input: Buffer | string): string {
  const buf = typeof input === 'string' ? Buffer.from(input, 'utf8') : input;
  return buf.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

export class FcmHttpV1ProviderAdapter implements PushProviderAdapter {
  readonly providerId = 'fcm_v1';
  readonly enabled: boolean;
  readonly configured: boolean;
  readonly statusMessage: string;
  private readonly projectId: string;
  private readonly clientEmail: string;
  private readonly privateKeyPem: string;
  private cachedAccessToken: { token: string; expiresAtMs: number } | null = null;

  constructor(config: {
    enabled: boolean;
    projectId: string;
    serviceAccountEmail: string;
    privateKeyPem: string;
  }) {
    this.projectId = config.projectId.trim();
    this.clientEmail = config.serviceAccountEmail.trim();
    this.privateKeyPem = config.privateKeyPem.replace(/\\n/g, '\n').trim();
    this.configured = Boolean(
      this.projectId &&
        this.clientEmail &&
        this.privateKeyPem.includes('BEGIN') &&
        this.privateKeyPem.includes('PRIVATE KEY')
    );
    this.enabled = config.enabled && this.configured;
    this.statusMessage = this.enabled
      ? `FCM HTTP v1 active for project ${this.projectId}.`
      : this.configured
        ? 'FCM credentials found but PUSH_PROVIDER_ENABLED=false.'
        : 'FCM service account credentials are not configured.';
  }

  private async getOAuthAccessToken(): Promise<string> {
    const nowMs = Date.now();
    if (this.cachedAccessToken && this.cachedAccessToken.expiresAtMs - 60_000 > nowMs) {
      return this.cachedAccessToken.token;
    }

    const iat = Math.floor(nowMs / 1000);
    const exp = iat + 3600;
    const header = base64UrlEncode(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
    const claims = base64UrlEncode(
      JSON.stringify({
        iss: this.clientEmail,
        scope: 'https://www.googleapis.com/auth/firebase.messaging',
        aud: 'https://oauth2.googleapis.com/token',
        iat,
        exp
      })
    );
    const unsigned = `${header}.${claims}`;
    const signer = crypto.createSign('RSA-SHA256');
    signer.update(unsigned);
    signer.end();
    const signature = base64UrlEncode(signer.sign(this.privateKeyPem));
    const assertion = `${unsigned}.${signature}`;

    const tokenRes = await fetch('https://oauth2.googleapis.com/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
        assertion
      })
    });
    if (!tokenRes.ok) {
      throw new Error(`FCM OAuth token exchange failed (${tokenRes.status})`);
    }
    const tokenJson = (await tokenRes.json()) as { access_token?: string; expires_in?: number };
    if (!tokenJson.access_token) {
      throw new Error('FCM OAuth token response omitted access_token');
    }
    const expiresInSec = typeof tokenJson.expires_in === 'number' ? tokenJson.expires_in : 3600;
    this.cachedAccessToken = {
      token: tokenJson.access_token,
      expiresAtMs: nowMs + expiresInSec * 1000
    };
    return tokenJson.access_token;
  }

  async sendToToken(payload: PushDispatchPayload): Promise<PushSendResult> {
    if (!this.enabled) {
      return {
        delivered: false,
        status: 'skipped_unconfigured',
        providerId: this.providerId,
        errorCode: 'PUSH_PROVIDER_UNCONFIGURED',
        errorMessage: this.statusMessage
      };
    }

    try {
      const accessToken = await this.getOAuthAccessToken();
      const endpoint = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(this.projectId)}/messages:send`;
      const response = await fetch(endpoint, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${accessToken}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          message: {
            token: payload.token,
            notification: {
              title: payload.title,
              body: payload.body
            },
            data: {
              notificationId: payload.notificationId,
              category: payload.category,
              actionRoute: payload.actionRoute ?? 'notifications',
              language: payload.language
            },
            android: {
              priority: payload.category === 'security' ? 'HIGH' : 'NORMAL',
              notification: {
                channel_id: `aisuperhub_${payload.category}`
              }
            }
          }
        })
      });

      const rawText = await response.text();
      let parsed: Record<string, unknown> = {};
      try {
        parsed = rawText ? (JSON.parse(rawText) as Record<string, unknown>) : {};
      } catch {
        parsed = {};
      }

      if (response.ok) {
        return {
          delivered: true,
          status: 'delivered',
          providerId: this.providerId,
          providerMessageId: typeof parsed.name === 'string' ? parsed.name : undefined
        };
      }

      const errorObj = (parsed.error ?? {}) as {
        status?: string;
        message?: string;
        details?: Array<{ errorCode?: string }>;
      };
      const fcmDetailCode = errorObj.details?.find((d) => typeof d.errorCode === 'string')?.errorCode;
      const errorCode = fcmDetailCode || errorObj.status || `HTTP_${response.status}`;
      const invalidToken =
        errorCode === 'UNREGISTERED' ||
        errorCode === 'INVALID_ARGUMENT' ||
        errorCode === 'SENDER_ID_MISMATCH' ||
        response.status === 404;

      return {
        delivered: false,
        status: 'failed',
        providerId: this.providerId,
        errorCode,
        errorMessage: errorObj.message || `FCM responded with HTTP ${response.status}`,
        invalidToken
      };
    } catch (err) {
      return {
        delivered: false,
        status: 'failed',
        providerId: this.providerId,
        errorCode: 'FCM_DISPATCH_ERROR',
        errorMessage: err instanceof Error ? err.message : 'Push dispatch failed'
      };
    }
  }
}

export class MutablePushProviderAdapter implements PushProviderAdapter {
  private current: PushProviderAdapter;

  constructor(initial: PushProviderAdapter) {
    this.current = initial;
  }

  setDelegate(next: PushProviderAdapter): void {
    this.current = next;
  }

  get providerId(): string {
    return this.current.providerId;
  }

  get enabled(): boolean {
    return this.current.enabled;
  }

  get configured(): boolean {
    return this.current.configured;
  }

  get statusMessage(): string {
    return this.current.statusMessage;
  }

  sendToToken(payload: PushDispatchPayload): Promise<PushSendResult> {
    return this.current.sendToToken(payload);
  }
}

export interface EmailDispatchPayload {
  toEmail: string;
  subject: string;
  textBody: string;
  emailType: EmailMessageType;
  notificationId: string;
  language: string;
}

export interface EmailSendResult {
  delivered: boolean;
  status: 'delivered' | 'failed' | 'skipped_unconfigured';
  providerId: string;
  messageId?: string;
  errorCode?: string;
  errorMessage?: string;
}

export interface EmailProviderAdapter {
  readonly providerId: string;
  readonly enabled: boolean;
  readonly configured: boolean;
  readonly statusMessage: string;
  sendEmail(payload: EmailDispatchPayload): Promise<EmailSendResult>;
}

export class DisabledEmailProviderAdapter implements EmailProviderAdapter {
  readonly providerId = 'unconfigured';
  readonly enabled = false;
  readonly configured = false;
  readonly statusMessage = 'Email notification provider is not configured.';

  async sendEmail(): Promise<EmailSendResult> {
    return {
      delivered: false,
      status: 'skipped_unconfigured',
      providerId: this.providerId,
      errorCode: 'EMAIL_PROVIDER_UNCONFIGURED',
      errorMessage: this.statusMessage
    };
  }
}

export class ResendEmailProviderAdapter implements EmailProviderAdapter {
  readonly providerId = 'resend';
  readonly enabled: boolean;
  readonly configured: boolean;
  readonly statusMessage: string;
  private readonly apiKey: string;
  private readonly fromAddress: string;
  private readonly baseUrl: string;

  constructor(config: {
    enabled: boolean;
    apiKey: string;
    fromAddress: string;
    baseUrl?: string;
  }) {
    this.apiKey = config.apiKey.trim();
    this.fromAddress = config.fromAddress.trim();
    this.baseUrl = (config.baseUrl || 'https://api.resend.com').replace(/\/+$/, '');
    this.configured = Boolean(this.apiKey && this.fromAddress);
    this.enabled = config.enabled && this.configured;
    this.statusMessage = this.enabled
      ? 'Resend email delivery is active.'
      : 'Resend email credentials are incomplete or disabled.';
  }

  async sendEmail(payload: EmailDispatchPayload): Promise<EmailSendResult> {
    if (!this.enabled) {
      return {
        delivered: false,
        status: 'skipped_unconfigured',
        providerId: this.providerId,
        errorCode: 'EMAIL_PROVIDER_UNCONFIGURED',
        errorMessage: this.statusMessage
      };
    }

    try {
      const response = await fetch(`${this.baseUrl}/emails`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.apiKey}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          from: this.fromAddress,
          to: [payload.toEmail],
          subject: payload.subject,
          text: payload.textBody
        })
      });
      const json = (await response.json().catch(() => ({}))) as { id?: string; message?: string };
      if (!response.ok) {
        return {
          delivered: false,
          status: 'failed',
          providerId: this.providerId,
          errorCode: `HTTP_${response.status}`,
          errorMessage: json.message || `Email provider failed (${response.status})`
        };
      }
      return {
        delivered: true,
        status: 'delivered',
        providerId: this.providerId,
        messageId: json.id
      };
    } catch (err) {
      return {
        delivered: false,
        status: 'failed',
        providerId: this.providerId,
        errorCode: 'EMAIL_DISPATCH_ERROR',
        errorMessage: err instanceof Error ? err.message : 'Email dispatch failed'
      };
    }
  }
}

export class WebhookEmailProviderAdapter implements EmailProviderAdapter {
  readonly providerId = 'webhook_relay';
  readonly enabled: boolean;
  readonly configured: boolean;
  readonly statusMessage: string;
  private readonly webhookUrl: string;
  private readonly apiKey: string;
  private readonly fromAddress: string;

  constructor(config: {
    enabled: boolean;
    webhookUrl: string;
    apiKey: string;
    fromAddress: string;
  }) {
    this.webhookUrl = config.webhookUrl.trim();
    this.apiKey = config.apiKey.trim();
    this.fromAddress = config.fromAddress.trim();
    this.configured = Boolean(this.webhookUrl && this.fromAddress);
    this.enabled = config.enabled && this.configured;
    this.statusMessage = this.enabled
      ? 'Authorized webhook email relay is active.'
      : 'Webhook email relay is incomplete or disabled.';
  }

  async sendEmail(payload: EmailDispatchPayload): Promise<EmailSendResult> {
    if (!this.enabled) {
      return {
        delivered: false,
        status: 'skipped_unconfigured',
        providerId: this.providerId,
        errorCode: 'EMAIL_PROVIDER_UNCONFIGURED',
        errorMessage: this.statusMessage
      };
    }
    try {
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      if (this.apiKey) {
        headers.Authorization = `Bearer ${this.apiKey}`;
      }
      const response = await fetch(this.webhookUrl, {
        method: 'POST',
        headers,
        body: JSON.stringify({
          from: this.fromAddress,
          to: payload.toEmail,
          subject: payload.subject,
          text: payload.textBody,
          emailType: payload.emailType,
          notificationId: payload.notificationId,
          language: payload.language
        })
      });
      if (!response.ok) {
        return {
          delivered: false,
          status: 'failed',
          providerId: this.providerId,
          errorCode: `HTTP_${response.status}`,
          errorMessage: `Webhook email relay responded ${response.status}`
        };
      }
      const json = (await response.json().catch(() => ({}))) as { id?: string };
      return {
        delivered: true,
        status: 'delivered',
        providerId: this.providerId,
        messageId: json.id
      };
    } catch (err) {
      return {
        delivered: false,
        status: 'failed',
        providerId: this.providerId,
        errorCode: 'EMAIL_WEBHOOK_ERROR',
        errorMessage: err instanceof Error ? err.message : 'Email webhook failed'
      };
    }
  }
}

export class MutableEmailProviderAdapter implements EmailProviderAdapter {
  private current: EmailProviderAdapter;

  constructor(initial: EmailProviderAdapter) {
    this.current = initial;
  }

  setDelegate(next: EmailProviderAdapter): void {
    this.current = next;
  }

  get providerId(): string {
    return this.current.providerId;
  }

  get enabled(): boolean {
    return this.current.enabled;
  }

  get configured(): boolean {
    return this.current.configured;
  }

  get statusMessage(): string {
    return this.current.statusMessage;
  }

  sendEmail(payload: EmailDispatchPayload): Promise<EmailSendResult> {
    return this.current.sendEmail(payload);
  }
}
