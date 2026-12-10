import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import { AdminService } from '../src/services/admin.service.ts';
import { InMemoryAdminStore } from '../src/services/admin.store.ts';
import { NotificationService } from '../src/services/notification.service.ts';
import { InMemoryNotificationStore } from '../src/services/notification.store.ts';
import type {
  EmailDispatchPayload,
  EmailProviderAdapter,
  EmailSendResult,
  PushDispatchPayload,
  PushProviderAdapter,
  PushSendResult
} from '../src/services/notificationProvider.adapter.ts';
import {
  HmacPaymentProviderAdapter,
  MutablePaymentProviderAdapter
} from '../src/services/paymentProvider.adapter.ts';
import { SubscriptionService } from '../src/services/subscription.service.ts';
import { InMemorySubscriptionStore } from '../src/services/subscription.store.ts';
import type {
  AuthenticatedUser,
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderImageCapabilities,
  ProviderImageGenerateInput,
  ProviderImageOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';

class StubImageProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'Google Gemini';
  readonly capabilities: ProviderCapability[] = ['CHAT', 'FAST'];
  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Test model',
      categoryId: 'fast',
      capabilities: ['CHAT', 'FAST'],
      supportsStreaming: false
    }
  ];
  failNextImage = false;

  constructor() {
    super('test-key');
  }

  override isConfigured(): boolean {
    return true;
  }

  override getImageCapabilities(): ProviderImageCapabilities {
    return {
      ...super.getImageCapabilities(),
      available: true,
      supportsGeneration: true,
      generationModels: ['imagen-3.0-generate-002'],
      supportedStyles: ['none', 'realistic'],
      supportedAspectRatios: ['square', 'landscape'],
      supportedSizes: ['1024x1024'],
      supportedQualities: ['standard'],
      maxBatchSize: 1
    };
  }

  override async generateImage(input: ProviderImageGenerateInput): Promise<ProviderImageOutput> {
    if (this.failNextImage) {
      throw new AppHttpError(502, 'PROVIDER_ERROR', 'Simulated image provider outage');
    }
    const pngBase64 = Buffer.from(
      '89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4890000000a49444154789c63000100000500010d0a2db40000000049454e44ae426082',
      'hex'
    ).toString('base64');
    return {
      imageBase64: pngBase64,
      mimeType: 'image/png',
      providerId: 'gemini',
      modelId: input.modelId || 'imagen-3.0-generate-002'
    };
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    return {
      text: `Stub response: ${input.userMessage}`,
      modelId: input.modelId || 'gemini-2.5-flash',
      providerId: 'gemini'
    };
  }
}

class SpyPushProvider implements PushProviderAdapter {
  readonly providerId = 'fcm_spy';
  enabled = true;
  configured = true;
  statusMessage = 'Spy push provider active';
  sentPayloads: PushDispatchPayload[] = [];
  invalidTokens = new Set<string>();
  failAll = false;

  async sendToToken(payload: PushDispatchPayload): Promise<PushSendResult> {
    this.sentPayloads.push(payload);
    if (this.invalidTokens.has(payload.token)) {
      return {
        delivered: false,
        status: 'failed',
        providerId: this.providerId,
        errorCode: 'UNREGISTERED',
        errorMessage: 'FCM token unregistered',
        invalidToken: true
      };
    }
    if (this.failAll) {
      return {
        delivered: false,
        status: 'failed',
        providerId: this.providerId,
        errorCode: 'UNAVAILABLE',
        errorMessage: 'Temporary FCM outage',
        invalidToken: false
      };
    }
    return {
      delivered: true,
      status: 'delivered',
      providerId: this.providerId,
      providerMessageId: `msg_${this.sentPayloads.length}`
    };
  }
}

class SpyEmailProvider implements EmailProviderAdapter {
  readonly providerId = 'resend_spy';
  enabled = true;
  configured = true;
  statusMessage = 'Spy email provider active';
  sentEmails: EmailDispatchPayload[] = [];

  async sendEmail(payload: EmailDispatchPayload): Promise<EmailSendResult> {
    this.sentEmails.push(payload);
    return {
      delivered: true,
      status: 'delivered',
      providerId: this.providerId,
      messageId: `email_${this.sentEmails.length}`
    };
  }
}

function createTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Notification Part 23 Test',
    allowedOrigins: [],
    firebaseProjectId: '',
    firestoreDatabaseId: '(default)',
    allowDevAuthBypass: false,
    enableStreaming: false,
    requestTimeoutMs: 5000,
    imageRequestTimeoutMs: 5000,
    videoRequestTimeoutMs: 5000,
    audioRequestTimeoutMs: 5000,
    sttRequestTimeoutMs: 5000,
    maxImageUploadBytes: 2 * 1024 * 1024,
    maxAudioUploadBytes: 2 * 1024 * 1024,
    maxMessageLength: 4000,
    maxContextMessages: 8,
    rateLimitWindowMs: 60_000,
    rateLimitMaxRequests: 300,
    usageLimits: {
      freeDaily: 100,
      monthlyDaily: 500,
      sixMonthDaily: 1000,
      perModelDaily: { advanced: 100, reasoning: 100, research: 100 },
      perTaskDaily: { reasoning: 100, research: 100 }
    },
    providerKeys: { gemini: 'test-key', openai: '', anthropic: '', deepseek: '' },
    otherProvider: { apiKey: '', baseUrl: '', modelId: 'custom', displayName: 'Custom' },
    videoProvider: { apiKey: '', baseUrl: '', modelId: 'custom', displayName: 'Video' },
    audioProvider: { apiKey: '', baseUrl: '', modelId: 'tts-1', displayName: 'Audio' },
    sttProvider: { apiKey: '', baseUrl: '', modelId: 'whisper-1', displayName: 'STT' },
    researchSearch: {
      tavilyApiKey: '',
      braveApiKey: '',
      serperApiKey: '',
      semanticScholarApiKey: '',
      enableOpenAcademicSearch: false,
      openAlexMailto: ''
    },
    subscription: {
      adminUids: ['admin-uid-1'],
      adminEmails: ['admin@example.com'],
      paymentProviderEnabled: true,
      paymentProviderId: 'test_hmac_gw',
      paymentProviderName: 'Test HMAC Gateway',
      paymentProviderMode: 'sandbox_test',
      paymentWebhookSecret: 'notif-webhook-secret-123',
      paymentCheckoutBaseUrl: 'https://sandbox-pay.example.test/checkout',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    admin: {
      passcode: 'AdminNotifPass#23',
      sessionSecret: 'notif-admin-secret-xyz',
      sessionTtlMinutes: 30,
      appVersion: '1.23.0',
      perplexityApiKey: ''
    },
    notifications: {
      pushEnabled: false,
      fcmProjectId: '',
      fcmServiceAccountEmail: '',
      fcmServiceAccountPrivateKey: '',
      emailEnabled: false,
      emailProviderId: 'unconfigured',
      emailApiKey: '',
      emailFromAddress: '',
      emailApiBaseUrl: ''
    },
    ...overrides
  };
}

function makeUsers() {
  const users: Record<string, AuthenticatedUser> = {
    'admin-token': { uid: 'admin-uid-1', email: 'admin@example.com', tier: 'free', isDevBypass: false },
    'alice-token': { uid: 'alice-uid', email: 'alice@example.com', tier: 'free', isDevBypass: false },
    'bob-token': { uid: 'bob-uid', email: 'bob@example.com', tier: 'free', isDevBypass: false }
  };
  return async (token: string): Promise<AuthenticatedUser> => {
    const found = users[token];
    if (!found) throw new Error('Invalid token');
    return found;
  };
}

async function startServer(app: ReturnType<typeof createApp>): Promise<{ server: Server; baseUrl: string }> {
  return new Promise((resolve) => {
    const server = app.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      if (!addr || typeof addr === 'string') throw new Error('Failed to bind');
      resolve({ server, baseUrl: `http://127.0.0.1:${addr.port}` });
    });
  });
}

function stopServer(server: Server): Promise<void> {
  return new Promise((resolve, reject) => server.close((err) => (err ? reject(err) : resolve())));
}

function signWebhookBody(body: string, secret: string): string {
  const hex = crypto.createHmac('sha256', secret).update(body).digest('hex');
  return `sha256=${hex}`;
}

test('PART 23: Notification creation, details, read/unread, mark-all-read, delete & strict user isolation', async () => {
  const env = createTestEnv();
  const notificationStore = new InMemoryNotificationStore();
  const app = createApp({
    env,
    tokenVerifier: makeUsers(),
    providers: [new StubImageProvider()],
    notificationStore
  });
  const { server, baseUrl } = await startServer(app);

  try {
    // Seed notifications via verified Free Plan activation & image generation
    const freeRes = await fetch(`${baseUrl}/api/v1/subscription/activate-free`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ planId: 'free' })
    });
    assert.equal(freeRes.status, 200);

    const imgRes = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ prompt: 'A glowing solar nebula in blue and gold', provider: 'gemini' })
    });
    assert.equal(imgRes.status, 200);

    // Alice lists inbox -> sees 2 unread notifications + honest unconfigured push/email status
    const inboxRes = await fetch(`${baseUrl}/api/v1/notifications`, {
      headers: { Authorization: 'Bearer alice-token' }
    });
    assert.equal(inboxRes.status, 200);
    const inboxJson = (await inboxRes.json()) as {
      unreadCount: number;
      totalCount: number;
      notifications: Array<{ id: string; read: boolean; category: string; pushStatus: string }>;
      providerStatus: { push: { status: string }; email: { status: string } };
    };
    assert.equal(inboxJson.unreadCount, 2);
    assert.equal(inboxJson.totalCount, 2);
    assert.equal(inboxJson.providerStatus.push.status, 'unconfigured');
    assert.equal(inboxJson.providerStatus.email.status, 'unconfigured');
    assert.ok(inboxJson.notifications.some((n) => n.category === 'subscription'));
    assert.ok(inboxJson.notifications.some((n) => n.category === 'ai_studio'));

    const firstId = inboxJson.notifications[0]!.id;

    // Cross-user isolation: Bob CANNOT inspect, mark read, or delete Alice's notification
    const bobReadRes = await fetch(`${baseUrl}/api/v1/notifications/${firstId}`, {
      headers: { Authorization: 'Bearer bob-token' }
    });
    assert.equal(bobReadRes.status, 403);

    const bobMarkRes = await fetch(`${baseUrl}/api/v1/notifications/${firstId}/read`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer bob-token' }
    });
    assert.equal(bobMarkRes.status, 403);

    const bobDeleteRes = await fetch(`${baseUrl}/api/v1/notifications/${firstId}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer bob-token' }
    });
    assert.equal(bobDeleteRes.status, 403);

    // Bob's inbox remains isolated & empty
    const bobInboxRes = await fetch(`${baseUrl}/api/v1/notifications`, {
      headers: { Authorization: 'Bearer bob-token' }
    });
    const bobInbox = (await bobInboxRes.json()) as { unreadCount: number; totalCount: number };
    assert.equal(bobInbox.unreadCount, 0);
    assert.equal(bobInbox.totalCount, 0);

    // Alice marks one read
    const markOneRes = await fetch(`${baseUrl}/api/v1/notifications/${firstId}/read`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer alice-token' }
    });
    assert.equal(markOneRes.status, 200);
    const markOneJson = (await markOneRes.json()) as { unreadCount: number; notification: { read: boolean } };
    assert.equal(markOneJson.notification.read, true);
    assert.equal(markOneJson.unreadCount, 1);

    // Alice marks all remaining as read
    const markAllRes = await fetch(`${baseUrl}/api/v1/notifications/read-all`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({})
    });
    assert.equal(markAllRes.status, 200);
    const markAllJson = (await markAllRes.json()) as { updatedCount: number; unreadCount: number };
    assert.equal(markAllJson.updatedCount, 1);
    assert.equal(markAllJson.unreadCount, 0);

    // Alice deletes notification
    const delRes = await fetch(`${baseUrl}/api/v1/notifications/${firstId}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer alice-token' }
    });
    assert.equal(delRes.status, 200);

    const afterInbox = (await (
      await fetch(`${baseUrl}/api/v1/notifications`, { headers: { Authorization: 'Bearer alice-token' } })
    ).json()) as { totalCount: number };
    assert.equal(afterInbox.totalCount, 1);
  } finally {
    await stopServer(server);
  }
});

test('PART 23: Push token registration, masked storage, invalid token cleanup & duplicate prevention', async () => {
  const spyPush = new SpyPushProvider();
  const notificationStore = new InMemoryNotificationStore();
  const notificationService = new NotificationService(notificationStore, spyPush);
  const env = createTestEnv();
  const app = createApp({
    env,
    tokenVerifier: makeUsers(),
    providers: [new StubImageProvider()],
    notificationStore,
    pushProvider: spyPush
  });
  const { server, baseUrl } = await startServer(app);

  try {
    // Register a valid and an invalid/expired token for Alice
    const rawTokenGood = 'fcm_valid_token_secret_1234567890';
    const rawTokenStale = 'fcm_stale_token_secret_0987654321';

    const reg1 = await fetch(`${baseUrl}/api/v1/notifications/devices/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'android_pixel_8',
        token: rawTokenGood,
        platform: 'android',
        appVersion: '1.23.0',
        locale: 'en-US'
      })
    });
    assert.equal(reg1.status, 200);
    const reg1Text = await reg1.text();
    // Raw token MUST NEVER be echoed back in API responses
    assert.ok(!reg1Text.includes(rawTokenGood));
    const reg1Json = JSON.parse(reg1Text) as { device: { tokenMasked: string; tokenHash: string } };
    assert.ok(reg1Json.device.tokenMasked.includes('...'));
    assert.equal(reg1Json.device.tokenHash.length, 64);

    // Refresh existing device token
    const regRefresh = await fetch(`${baseUrl}/api/v1/notifications/devices/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'android_pixel_8',
        token: rawTokenGood,
        platform: 'android'
      })
    });
    assert.equal(regRefresh.status, 200);

    // Register second stale device
    const reg2 = await fetch(`${baseUrl}/api/v1/notifications/devices/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'android_old_tablet',
        token: rawTokenStale,
        platform: 'android'
      })
    });
    assert.equal(reg2.status, 200);

    // Simulate FCM rejecting the stale token as UNREGISTERED
    spyPush.invalidTokens.add(rawTokenStale);

    // Trigger verified image completion -> push dispatches to both, cleans stale token
    const imgRes = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ prompt: 'Crystal cavern illustration', provider: 'gemini' })
    });
    assert.equal(imgRes.status, 200);

    assert.equal(spyPush.sentPayloads.length, 2);

    // Stale token was automatically cleaned up; only 1 active device remains
    const devicesRes = await fetch(`${baseUrl}/api/v1/notifications/devices`, {
      headers: { Authorization: 'Bearer alice-token' }
    });
    const devicesJson = (await devicesRes.json()) as { devices: Array<{ deviceId: string }> };
    assert.equal(devicesJson.devices.length, 1);
    assert.equal(devicesJson.devices[0]!.deviceId, 'android_pixel_8');

    // Verify duplicate eventKey prevention directly on NotificationService
    const first = await notificationService.dispatchToUser({
      uid: 'alice-uid',
      eventKey: 'unique-op-42',
      category: 'subscription',
      localizedKey: 'subscription.activated',
      localizedParams: { planName: 'Basic', credits: 100 }
    });
    const duplicate = await notificationService.dispatchToUser({
      uid: 'alice-uid',
      eventKey: 'unique-op-42',
      category: 'subscription',
      localizedKey: 'subscription.activated',
      localizedParams: { planName: 'Basic', credits: 100 }
    });
    assert.equal(first.deduplicated, false);
    assert.equal(duplicate.deduplicated, true);
  } finally {
    await stopServer(server);
  }
});

test('PART 23: Verified payment/subscription notifications, expiry reminder, AI failures & multilingual rendering', async () => {
  const spyPush = new SpyPushProvider();
  const spyEmail = new SpyEmailProvider();
  const imageProvider = new StubImageProvider();
  const notificationStore = new InMemoryNotificationStore();
  const subStore = new InMemorySubscriptionStore({ basicPriceBdt: 10, premiumPriceBdt: 20 });
  const env = createTestEnv();

  const paymentProvider = new MutablePaymentProviderAdapter(
    new HmacPaymentProviderAdapter({
      providerId: 'test_hmac_gw',
      displayName: 'Test HMAC Gateway',
      webhookSecret: env.subscription!.paymentWebhookSecret,
      checkoutBaseUrl: env.subscription!.paymentCheckoutBaseUrl,
      mode: 'sandbox_test'
    })
  );

  const app = createApp({
    env,
    tokenVerifier: makeUsers(),
    providers: [imageProvider],
    notificationStore,
    subscriptionStore: subStore,
    paymentProvider,
    pushProvider: spyPush,
    emailProvider: spyEmail
  });
  const { server, baseUrl } = await startServer(app);

  try {
    // User selects Bengali language & enables email notifications
    const prefRes = await fetch(`${baseUrl}/api/v1/notifications/preferences`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        preferredLanguage: 'bn',
        emailEnabled: true,
        osPermissionStatus: 'granted'
      })
    });
    assert.equal(prefRes.status, 200);

    // Attempting to disable critical security alerts must be rejected
    const secReject = await fetch(`${baseUrl}/api/v1/notifications/preferences`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ securityAlerts: false })
    });
    assert.equal(secReject.status, 400);

    // 1. Payment CREATED intent -> only creates payment.created (NOT payment success)
    const intentRes = await fetch(`${baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        purpose: 'subscription',
        planId: 'basic',
        requestedAction: 'upgrade',
        paymentMethodId: 'sandbox_gateway',
        idempotencyKey: 'idem_notif_pay_1',
        guardianAcknowledged: true
      })
    });
    assert.equal(intentRes.status, 201);
    const { payment } = (await intentRes.json()) as { payment: { paymentId: string; amount: number } };

    let inbox = (await (
      await fetch(`${baseUrl}/api/v1/notifications`, { headers: { Authorization: 'Bearer alice-token' } })
    ).json()) as { notifications: Array<{ localizedKey: string; language: string; title: string }> };
    assert.ok(inbox.notifications.some((n) => n.localizedKey === 'payment.created'));
    assert.ok(!inbox.notifications.some((n) => n.localizedKey === 'payment.verified'));
    assert.equal(inbox.notifications[0]!.language, 'bn');

    // 2. Verified webhook confirms SUCCESS -> creates payment.verified + subscription.activated
    const webhookBody = JSON.stringify({
      notificationId: 'wh_notif_success_1',
      paymentId: payment.paymentId,
      status: 'succeeded',
      amount: payment.amount,
      currency: 'BDT',
      externalReference: 'gw_ref_100'
    });
    const whRes = await fetch(`${baseUrl}/api/v1/payments/webhook/test_hmac_gw`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Payment-Signature': signWebhookBody(webhookBody, env.subscription!.paymentWebhookSecret)
      },
      body: webhookBody
    });
    assert.equal(whRes.status, 200);

    // Replaying exact webhook notificationId must be deduplicated without duplicate notifications
    const whDupRes = await fetch(`${baseUrl}/api/v1/payments/webhook/test_hmac_gw`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Payment-Signature': signWebhookBody(webhookBody, env.subscription!.paymentWebhookSecret)
      },
      body: webhookBody
    });
    assert.equal(whDupRes.status, 200);

    inbox = (await (
      await fetch(`${baseUrl}/api/v1/notifications`, { headers: { Authorization: 'Bearer alice-token' } })
    ).json()) as { notifications: Array<{ localizedKey: string; language: string; title: string }> };
    assert.equal(inbox.notifications.filter((n) => n.localizedKey === 'payment.verified').length, 1);
    assert.equal(
      inbox.notifications.filter((n) => n.localizedKey === 'subscription.activated').length,
      1
    );

    // 3. Verified AI failure notifies cleanly
    imageProvider.failNextImage = true;
    const failImgRes = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ prompt: 'Will fail intentionally', provider: 'gemini' })
    });
    assert.equal(failImgRes.status, 502);

    inbox = (await (
      await fetch(`${baseUrl}/api/v1/notifications`, { headers: { Authorization: 'Bearer alice-token' } })
    ).json()) as { notifications: Array<{ localizedKey: string; language: string; title: string }> };
    assert.ok(inbox.notifications.some((n) => n.localizedKey === 'ai.task.failed'));

    // 4. Subscription expiration reminder triggered when active subscription expires within 72 hours
    const notifService = new NotificationService(notificationStore, spyPush, spyEmail);
    const subService = new SubscriptionService(subStore, env, paymentProvider, notifService);
    const nowMs = Date.now();
    const aliceSub = subStore.getSubscription('alice-uid')!;
    subStore.saveSubscription({
      ...aliceSub,
      expirationDate: new Date(nowMs + 24 * 3_600_000).toISOString()
    });
    await subService.getUserDashboard({ uid: 'alice-uid', email: 'alice@example.com', tier: 'free', isDevBypass: false }, nowMs);
    const reminders = notificationStore
      .listNotificationsForUser('alice-uid')
      .filter((n) => n.localizedKey === 'subscription.expiring_soon');
    assert.equal(reminders.length, 1);
  } finally {
    await stopServer(server);
  }
});

test('PART 23: Admin announcements scheduling, editing, cancellation, targeting, preferences & security alerts', async () => {
  const spyPush = new SpyPushProvider();
  const notificationStore = new InMemoryNotificationStore();
  const subStore = new InMemorySubscriptionStore();
  const env = createTestEnv();
  const adminStore = new InMemoryAdminStore(env, [new StubImageProvider()]);

  const app = createApp({
    env,
    tokenVerifier: makeUsers(),
    providers: [new StubImageProvider()],
    notificationStore,
    subscriptionStore: subStore,
    adminStore,
    pushProvider: spyPush
  });
  const { server, baseUrl } = await startServer(app);

  try {
    // Register Alice & Bob as active tracked users (Alice on Free, Bob upgraded to Basic via store)
    await fetch(`${baseUrl}/api/v1/notifications/preferences`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ productAnnouncements: true, aiTaskUpdates: false })
    });
    await fetch(`${baseUrl}/api/v1/notifications/preferences`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer bob-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ productAnnouncements: false, pushEnabled: false })
    });
    subStore.saveSubscription({
      subscriptionId: 'sub_bob_basic',
      uid: 'bob-uid',
      planId: 'basic',
      status: 'active',
      startDate: new Date().toISOString(),
      expirationDate: new Date(Date.now() + 30 * 86_400_000).toISOString(),
      graceUntilDate: null,
      autoRenew: false,
      paymentStatus: 'succeeded',
      lastPaymentId: null,
      cancelReason: null,
      cancelledAt: null,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString()
    });

    // Non-admin user cannot access admin announcement endpoints
    const nonAdminAnn = await fetch(`${baseUrl}/api/v1/admin/content/announcements`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: 'Hack', body: 'Nope', severity: 'info', publish: true, previewConfirmed: true })
    });
    assert.equal(nonAdminAnn.status, 403);

    // Admin logs in
    const adminLogin = await fetch(`${baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: { Authorization: 'Bearer admin-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ passcode: 'AdminNotifPass#23' })
    });
    assert.equal(adminLogin.status, 200);
    const { session } = (await adminLogin.json()) as { session: { sessionToken: string } };
    const adminHeaders = {
      Authorization: 'Bearer admin-token',
      'X-Admin-Session': session.sessionToken,
      'Content-Type': 'application/json'
    };

    // Create scheduled announcement targeting 'free' users
    const futureIso = new Date(Date.now() + 3_600_000).toISOString();
    const schedCreateRes = await fetch(`${baseUrl}/api/v1/admin/content/announcements`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({
        title: 'Scheduled Free Update',
        body: 'Upgrade options coming soon for free users.',
        severity: 'info',
        category: 'announcement',
        targetAudience: 'free',
        scheduledAt: futureIso,
        publish: false,
        previewConfirmed: true
      })
    });
    assert.equal(schedCreateRes.status, 201);
    const schedJson = (await schedCreateRes.json()) as {
      announcement: { id: string; status: string; targetAudience: string };
    };
    assert.equal(schedJson.announcement.status, 'scheduled');
    assert.equal(schedJson.announcement.targetAudience, 'free');

    // Edit scheduled announcement title
    const editRes = await fetch(
      `${baseUrl}/api/v1/admin/content/announcements/${schedJson.announcement.id}/edit`,
      {
        method: 'PATCH',
        headers: adminHeaders,
        body: JSON.stringify({ title: 'Updated Scheduled Update', severity: 'warning' })
      }
    );
    assert.equal(editRes.status, 200);

    // Cancel scheduled announcement -> remains cancelled and NOT broadcast
    const cancelRes = await fetch(
      `${baseUrl}/api/v1/admin/content/announcements/${schedJson.announcement.id}`,
      {
        method: 'PATCH',
        headers: adminHeaders,
        body: JSON.stringify({ status: 'cancelled', previewConfirmed: true })
      }
    );
    assert.equal(cancelRes.status, 200);
    const cancelledJson = (await cancelRes.json()) as { announcement: { status: string } };
    assert.equal(cancelledJson.announcement.status, 'cancelled');

    // Publish targeted announcement for 'free' audience -> Alice receives it, Bob (basic + opt-out) does not
    const pubFreeRes = await fetch(`${baseUrl}/api/v1/admin/content/announcements`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({
        title: 'Free Tier Bonus',
        body: 'Enjoy updated templates today!',
        severity: 'info',
        category: 'announcement',
        targetAudience: 'free',
        publish: true,
        previewConfirmed: true
      })
    });
    assert.equal(pubFreeRes.status, 201);

    const aliceNotifs = notificationStore.listNotificationsForUser('alice-uid');
    const bobNotifs = notificationStore.listNotificationsForUser('bob-uid');
    assert.ok(aliceNotifs.some((n) => n.title === 'Free Tier Bonus'));
    assert.ok(!bobNotifs.some((n) => n.title === 'Free Tier Bonus'));

    // Alice disabled aiTaskUpdates -> verified image generation does NOT spam her inbox
    const imgRes = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice-token', 'Content-Type': 'application/json' },
      body: JSON.stringify({ prompt: 'Quiet landscape', provider: 'gemini' })
    });
    assert.equal(imgRes.status, 200);
    assert.equal(
      notificationStore.listNotificationsForUser('alice-uid').filter((n) => n.category === 'ai_studio').length,
      0
    );

    // Critical security alert MUST reach Bob even though Bob turned off push & announcements
    const notifService = new NotificationService(notificationStore, spyPush);
    await notifService.dispatchToUser({
      uid: 'bob-uid',
      eventKey: 'sec_alert_test_bob',
      category: 'security',
      severity: 'critical',
      localizedKey: 'security.alert',
      localizedParams: { summary: 'New session detected.' },
      forceCriticalSecurity: true
    });
    assert.ok(
      notificationStore
        .listNotificationsForUser('bob-uid')
        .some((n) => n.eventKey === 'sec_alert_test_bob' && n.category === 'security')
    );

    // Admin notification history endpoint exposes audit & delivery logs cleanly
    const histRes = await fetch(`${baseUrl}/api/v1/admin/notifications/history`, {
      headers: adminHeaders
    });
    assert.equal(histRes.status, 200);
    const histJson = (await histRes.json()) as {
      deliveryLogs: unknown[];
      auditLogs: unknown[];
      announcements: Array<{ id: string }>;
    };
    assert.ok(histJson.deliveryLogs.length >= 1);
    assert.ok(histJson.auditLogs.length >= 1);
    assert.ok(histJson.announcements.length >= 2);

    // Due scheduled announcement promotion when scheduled time passes
    const adminService = new AdminService({
      store: adminStore,
      subscriptionService: new SubscriptionService(subStore, env),
      env,
      providers: [new StubImageProvider()],
      notificationService: notifService
    });
    const pastIso = new Date(Date.now() + 1000).toISOString();
    const sched2 = await adminService.createAnnouncement(
      { uid: 'admin-uid-1', email: 'admin@example.com', tier: 'free', isDevBypass: false },
      {
        title: 'Due Scheduled Maintenance',
        body: 'Maintenance window starts.',
        severity: 'warning',
        category: 'maintenance',
        targetAudience: 'all',
        scheduledAt: pastIso,
        publish: false,
        previewConfirmed: true
      }
    );
    assert.equal(sched2.status, 'scheduled');
    const promotedCount = await adminService.processDueScheduledAnnouncements(Date.now() + 5000);
    assert.equal(promotedCount, 1);
  } finally {
    await stopServer(server);
  }
});
