import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import { InMemoryAdminStore } from '../src/services/admin.store.ts';
import {
  HmacPaymentProviderAdapter,
  MutablePaymentProviderAdapter
} from '../src/services/paymentProvider.adapter.ts';
import { InMemorySubscriptionStore } from '../src/services/subscription.store.ts';
import type {
  AuthenticatedUser,
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';

class StubGeminiProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'Google Gemini';
  readonly capabilities: ProviderCapability[] = ['CHAT', 'FAST'];
  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Fast model',
      categoryId: 'fast',
      capabilities: ['CHAT', 'FAST'],
      supportsStreaming: false
    }
  ];

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    return {
      text: `Echo for test: ${input.userMessage}`,
      modelId: input.modelId || 'gemini-2.5-flash',
      providerId: 'gemini'
    };
  }

  async probeConnection(): Promise<'CONNECTED'> {
    this.recordHealthStatus('CONNECTED');
    return 'CONNECTED';
  }
}

function createTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Admin Part 22 Test',
    allowedOrigins: [],
    firebaseProjectId: '',
    firestoreDatabaseId: '(default)',
    allowDevAuthBypass: false,
    enableStreaming: false,
    requestTimeoutMs: 15_000,
    imageRequestTimeoutMs: 15_000,
    videoRequestTimeoutMs: 15_000,
    audioRequestTimeoutMs: 15_000,
    sttRequestTimeoutMs: 15_000,
    maxImageUploadBytes: 5 * 1024 * 1024,
    maxAudioUploadBytes: 10 * 1024 * 1024,
    maxMessageLength: 8000,
    maxContextMessages: 12,
    rateLimitWindowMs: 60_000,
    rateLimitMaxRequests: 500,
    usageLimits: {
      freeDaily: 20,
      monthlyDaily: 150,
      sixMonthDaily: 400,
      perModelDaily: { advanced: 30, reasoning: 40, research: 25 },
      perTaskDaily: { reasoning: 40, research: 25 }
    },
    providerKeys: { gemini: 'test-fake-gemini-placeholder', openai: '', anthropic: '', deepseek: '' },
    otherProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
    videoProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
    audioProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
    sttProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
    researchSearch: {
      tavilyApiKey: '',
      braveApiKey: '',
      serperApiKey: '',
      semanticScholarApiKey: '',
      enableOpenAcademicSearch: false,
      openAlexMailto: ''
    },
    subscription: {
      adminUids: ['admin_1', 'admin_2'],
      adminEmails: ['owner@example.com'],
      paymentProviderEnabled: true,
      paymentProviderId: 'sandbox_pay',
      paymentProviderName: 'Sandbox Gateway',
      paymentProviderMode: 'sandbox_test',
      paymentWebhookSecret: 'webhook_secret_part22',
      paymentCheckoutBaseUrl: 'https://sandbox.example.com/pay',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    admin: {
      passcode: '',
      sessionSecret: 'unit_test_admin_signing_secret_value',
      sessionTtlMinutes: 30,
      appVersion: '1.22.0',
      perplexityApiKey: ''
    },
    ...overrides
  };
}

const USERS: Record<string, AuthenticatedUser> = {
  user_tok: {
    uid: 'user_regular_22',
    email: 'alice.student@example.com',
    tier: 'free',
    isDevBypass: false
  },
  admin_tok: {
    uid: 'admin_1',
    email: 'owner@example.com',
    tier: 'premium',
    isDevBypass: false,
    isAdmin: true
  },
  admin2_tok: {
    uid: 'admin_2',
    email: 'coowner@example.com',
    tier: 'free',
    isDevBypass: false,
    isAdmin: true
  }
};

async function startServer(envOverrides?: Partial<BackendEnvironment>) {
  const env = createTestEnv(envOverrides);
  const gemini = new StubGeminiProvider('stub_server_key_do_not_leak');
  const adminStore = new InMemoryAdminStore(env, [gemini]);
  const subStore = new InMemorySubscriptionStore({ basicPriceBdt: 10, premiumPriceBdt: 20 });
  const paymentAdapter = new MutablePaymentProviderAdapter(
    new HmacPaymentProviderAdapter({
      providerId: 'sandbox_pay',
      displayName: 'Sandbox Gateway',
      webhookSecret: 'webhook_secret_part22',
      checkoutBaseUrl: 'https://sandbox.example.com/pay',
      mode: 'sandbox_test'
    })
  );

  const app = createApp({
    env,
    providers: [gemini],
    adminStore,
    subscriptionStore: subStore,
    paymentProvider: paymentAdapter,
    tokenVerifier: async (token) => {
      const user = USERS[token];
      if (!user) throw new Error('Invalid token');
      return user;
    }
  });

  const server = await new Promise<Server>((resolve) => {
    const s = app.listen(0, () => resolve(s));
  });
  const addr = server.address();
  assert(addr && typeof addr === 'object');
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  return {
    baseUrl,
    adminStore,
    subStore,
    close: () => new Promise<void>((resolve) => server.close(() => resolve()))
  };
}

test('PART 22: Admin RBAC blocks unauthenticated, regular user, and unsigned/mismatched sessions', async () => {
  const ctx = await startServer();
  try {
    // 1. Unauthenticated access rejected
    const unauth = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`);
    assert.equal(unauth.status, 401);

    // 2. Non-admin regular user blocked from admin login & bootstrap even if claiming admin role in body
    const userLogin = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'StrongPass123!', role: 'admin', isAdmin: true })
    });
    assert.equal(userLogin.status, 403);

    const userBootstrap = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/bootstrap`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'StrongPass123!' })
    });
    assert.equal(userBootstrap.status, 403);

    // 3. Admin cannot call protected overview without active X-Admin-Session
    const noSession = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, {
      headers: { Authorization: 'Bearer admin_tok' }
    });
    assert.equal(noSession.status, 401);

    // 4. Owner bootstraps admin credential once and gets signed session token
    const bootRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/bootstrap`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'OwnerSecurePass#2026' })
    });
    assert.equal(bootRes.status, 201);
    const bootJson = (await bootRes.json()) as {
      session: { sessionToken: string; sid: string; uid: string };
    };
    assert.match(bootJson.session.sessionToken, /^admin_sess_/);

    // Second bootstrap attempt is permanently rejected
    const secondBoot = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/bootstrap`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin2_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'HijackAttempt!1' })
    });
    assert.equal(secondBoot.status, 409);

    // 5. Cross-admin token mismatch blocked (admin_1 session cannot be used with admin_2 Bearer token)
    const mismatchRes = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, {
      headers: {
        Authorization: 'Bearer admin2_tok',
        'X-Admin-Session': bootJson.session.sessionToken
      }
    });
    assert.equal(mismatchRes.status, 403);

    // 6. Regular user still blocked even if stealing an admin session token
    const stolenByUser = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, {
      headers: {
        Authorization: 'Bearer user_tok',
        'X-Admin-Session': bootJson.session.sessionToken
      }
    });
    assert.equal(stolenByUser.status, 403);

    // 7. Admin login fails on wrong passcode
    const wrongPass = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'WrongPass123!' })
    });
    assert.equal(wrongPass.status, 401);

    // 8. Logout invalidates the admin session immediately
    const logoutRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/logout`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': bootJson.session.sessionToken
      }
    });
    assert.equal(logoutRes.status, 200);

    const afterLogout = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, {
      headers: {
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': bootJson.session.sessionToken
      }
    });
    assert.equal(afterLogout.status, 401);

    // 9. Expired session is rejected with ADMIN_SESSION_EXPIRED
    const loginRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'OwnerSecurePass#2026' })
    });
    assert.equal(loginRes.status, 200);
    const loginJson = (await loginRes.json()) as { session: { sid: string; sessionToken: string } };
    ctx.adminStore.saveAdminSession({
      sid: loginJson.session.sid,
      uid: 'admin_1',
      createdAt: new Date(Date.now() - 120_000).toISOString(),
      expiresAt: new Date(Date.now() - 10_000).toISOString(),
      revokedAt: null
    });
    const expiredRes = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, {
      headers: {
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': loginJson.session.sessionToken
      }
    });
    assert.equal(expiredRes.status, 401);
  } finally {
    await ctx.close();
  }
});

test('PART 22: User search, suspension enforcement, support tickets, providers & secret masking', async () => {
  const ctx = await startServer({
    admin: {
      passcode: 'ServerAdminPass#22',
      sessionSecret: 'unit_test_admin_signing_secret_value',
      sessionTtlMinutes: 30,
      appVersion: '1.22.0',
      perplexityApiKey: ''
    }
  });
  try {
    // Generate regular user activity & support request first
    await fetch(`${ctx.baseUrl}/api/v1/subscription/dashboard`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    const supportCreate = await fetch(`${ctx.baseUrl}/api/v1/support/requests`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        subject: 'Question on billing',
        category: 'billing',
        message: 'Can you confirm my plan limits?'
      })
    });
    assert.equal(supportCreate.status, 201);
    const createdTicket = ((await supportCreate.json()) as { request: { ticketId: string } }).request;

    // Admin login
    const loginRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'ServerAdminPass#22' })
    });
    assert.equal(loginRes.status, 200);
    const { sessionToken } = ((await loginRes.json()) as { session: { sessionToken: string } }).session;
    const adminHeaders = {
      Authorization: 'Bearer admin_tok',
      'X-Admin-Session': sessionToken,
      'Content-Type': 'application/json'
    };

    // Search users & confirm email PII is redacted
    const usersRes = await fetch(`${ctx.baseUrl}/api/v1/admin/users?q=user_regular`, {
      headers: adminHeaders
    });
    assert.equal(usersRes.status, 200);
    const usersJson = (await usersRes.json()) as {
      users: Array<{ uid: string; emailRedacted: string | null; status: string }>;
    };
    assert.equal(usersJson.users.length, 1);
    assert.equal(usersJson.users[0].uid, 'user_regular_22');
    assert.notEqual(usersJson.users[0].emailRedacted, 'alice.student@example.com');
    assert(
      usersJson.users[0].emailRedacted?.includes('***') &&
        usersJson.users[0].emailRedacted.endsWith('@example.com')
    );

    // Suspend user and verify runtime access is blocked with 403 ACCOUNT_SUSPENDED
    const suspendRes = await fetch(`${ctx.baseUrl}/api/v1/admin/users/user_regular_22/status`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({ status: 'suspended', reason: 'Abuse policy review' })
    });
    assert.equal(suspendRes.status, 200);

    const blockedCall = await fetch(`${ctx.baseUrl}/api/v1/subscription/dashboard`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    assert.equal(blockedCall.status, 403);
    const blockedErr = (await blockedCall.json()) as { error: { code: string } };
    assert.equal(blockedErr.error.code, 'ACCOUNT_SUSPENDED');

    // Resolve user support ticket as admin
    const ticketRes = await fetch(
      `${ctx.baseUrl}/api/v1/admin/support-requests/${createdTicket.ticketId}`,
      {
        method: 'PATCH',
        headers: adminHeaders,
        body: JSON.stringify({ status: 'resolved', adminResponse: 'Reviewed and documented.' })
      }
    );
    assert.equal(ticketRes.status, 200);

    // Restore user and verify access works again
    const restoreRes = await fetch(`${ctx.baseUrl}/api/v1/admin/users/user_regular_22/status`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({ status: 'active', reason: 'Review cleared' })
    });
    assert.equal(restoreRes.status, 200);
    const restoredCall = await fetch(`${ctx.baseUrl}/api/v1/subscription/dashboard`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    assert.equal(restoredCall.status, 200);

    // AI Providers: verify secrets never leak, client key submission rejected, and probe works honestly
    const provListRes = await fetch(`${ctx.baseUrl}/api/v1/admin/providers`, {
      headers: adminHeaders
    });
    assert.equal(provListRes.status, 200);
    const provRawText = await provListRes.text();
    assert.equal(provRawText.includes('stub_server_key_do_not_leak'), false);
    const provJson = JSON.parse(provRawText) as {
      providers: Array<{ providerId: string; hasApiKey: boolean; healthStatus: string }>;
    };
    const perplexity = provJson.providers.find((p) => p.providerId === 'perplexity');
    assert(perplexity);
    assert.equal(perplexity.hasApiKey, false);
    assert.equal(perplexity.healthStatus, 'UNCONFIGURED');

    const badClientKey = await fetch(`${ctx.baseUrl}/api/v1/admin/providers/openai`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ apiKey: 'sk-attempted-client-key' })
    });
    assert.equal(badClientKey.status, 400);

    const probeRes = await fetch(`${ctx.baseUrl}/api/v1/admin/providers/probe`, {
      method: 'POST',
      headers: adminHeaders
    });
    assert.equal(probeRes.status, 200);
    const probeJson = (await probeRes.json()) as {
      providers: Array<{ providerId: string; healthStatus: string }>;
    };
    assert.equal(probeJson.providers.find((p) => p.providerId === 'gemini')?.healthStatus, 'CONNECTED');
    assert.equal(probeJson.providers.find((p) => p.providerId === 'openai')?.healthStatus, 'UNCONFIGURED');
  } finally {
    await ctx.close();
  }
});

test('PART 22: Subscriptions, payment protection, credit adjustment audit, studio module toggles, CMS preview gate & CSV export', async () => {
  const ctx = await startServer({
    admin: {
      passcode: 'ServerAdminPass#22',
      sessionSecret: 'unit_test_admin_signing_secret_value',
      sessionTtlMinutes: 30,
      appVersion: '1.22.0',
      perplexityApiKey: ''
    }
  });
  try {
    // Trigger an AI chat telemetry event & a payment intent
    await fetch(`${ctx.baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ message: 'Explain photosynthesis briefly' })
    });

    const intentRes = await fetch(`${ctx.baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        purpose: 'credit_pack',
        packId: 'pack_starter_60',
        requestedAction: 'credit_pack',
        paymentMethodId: 'sandbox_gateway',
        idempotencyKey: 'p22_intent_1',
        guardianAcknowledged: true
      })
    });
    assert.equal(intentRes.status, 201);
    const paymentId = ((await intentRes.json()) as { payment: { paymentId: string } }).payment.paymentId;

    // Login as admin
    const loginRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'ServerAdminPass#22' })
    });
    const { sessionToken } = ((await loginRes.json()) as { session: { sessionToken: string } }).session;
    const adminHeaders = {
      Authorization: 'Bearer admin_tok',
      'X-Admin-Session': sessionToken,
      'Content-Type': 'application/json'
    };

    // Overview reflects real AI request count and unavailable external auth directory notice
    const ovRes = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, { headers: adminHeaders });
    assert.equal(ovRes.status, 200);
    const ovJson = (await ovRes.json()) as {
      overview: {
        aiUsage: { totalRequests: number };
        payments: { pendingCount: number; verifiedCount: number };
        unavailableMetrics: string[];
      };
    };
    assert(ovJson.overview.aiUsage.totalRequests >= 1);
    assert.equal(ovJson.overview.payments.pendingCount, 1);
    assert.equal(ovJson.overview.payments.verifiedCount, 0);
    assert(ovJson.overview.unavailableMetrics.length >= 1);

    // Payment protection: refunding an unverified CREATED payment must fail cleanly with 409
    const invalidRefund = await fetch(
      `${ctx.baseUrl}/api/v1/admin/payments/${paymentId}/refund`,
      {
        method: 'POST',
        headers: adminHeaders,
        body: JSON.stringify({ reason: 'Cannot refund unverified' })
      }
    );
    assert.equal(invalidRefund.status, 409);

    // Subscription plan update & credit adjustment audit trail
    const planPatch = await fetch(`${ctx.baseUrl}/api/v1/admin/subscriptions/plans/basic`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ price: 15, durationDays: 30 })
    });
    assert.equal(planPatch.status, 200);

    const creditAdj = await fetch(`${ctx.baseUrl}/api/v1/admin/credits/adjust`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({
        targetUid: 'user_regular_22',
        category: 'ai_chat',
        delta: 25,
        reason: 'Community beta reward',
        idempotencyKey: 'adj_22_1'
      })
    });
    assert.equal(creditAdj.status, 200);
    const adjJson = (await creditAdj.json()) as {
      transaction: { amount: number; reason: string };
    };
    assert.equal(adjJson.transaction.amount, 25);

    // Module disable blocks studio routes without deleting user data
    const modDisable = await fetch(`${ctx.baseUrl}/api/v1/admin/modules/study_studio`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ enabled: false, maintenanceMessage: 'Upgrading study prompts' })
    });
    assert.equal(modDisable.status, 200);

    const studyBlocked = await fetch(`${ctx.baseUrl}/api/v1/study/dashboard`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    assert.equal(studyBlocked.status, 503);
    const studyErr = (await studyBlocked.json()) as { error: { code: string } };
    assert.equal(studyErr.error.code, 'MODULE_DISABLED');

    const advImgMod = await fetch(`${ctx.baseUrl}/api/v1/admin/modules/advanced_image_studio`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ maintenanceMode: true, maintenanceMessage: 'GPU upscale maintenance' })
    });
    assert.equal(advImgMod.status, 200);
    const advImgBlocked = await fetch(`${ctx.baseUrl}/api/v1/images/edit`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({})
    });
    assert.equal(advImgBlocked.status, 503);

    // CMS announcement cannot be published unless previewConfirmed is true
    const publishNoPreview = await fetch(`${ctx.baseUrl}/api/v1/admin/content/announcements`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({
        title: 'Maintenance Window',
        body: 'Scheduled update tonight.',
        severity: 'info',
        publish: true,
        previewConfirmed: false
      })
    });
    assert.equal(publishNoPreview.status, 400);

    const publishWithPreview = await fetch(`${ctx.baseUrl}/api/v1/admin/content/announcements`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({
        title: 'Study Studio Notice',
        body: 'Study Studio is temporarily offline.',
        severity: 'warning',
        publish: true,
        previewConfirmed: true
      })
    });
    assert.equal(publishWithPreview.status, 201);

    // Regular user denied analytics CSV export (403); admin gets CSV without PII/secrets
    const userCsv = await fetch(`${ctx.baseUrl}/api/v1/admin/analytics/export`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    assert.equal(userCsv.status, 403);

    const adminCsv = await fetch(`${ctx.baseUrl}/api/v1/admin/analytics/export`, {
      headers: adminHeaders
    });
    assert.equal(adminCsv.status, 200);
    const csvText = await adminCsv.text();
    assert(csvText.includes('"section","date_or_key"'));
    assert.equal(csvText.includes('alice.student@example.com'), false);
    assert.equal(csvText.includes('stub_server_key_do_not_leak'), false);

    // Audit logs recorded all sensitive admin operations
    const auditRes = await fetch(`${ctx.baseUrl}/api/v1/admin/audit-logs`, {
      headers: adminHeaders
    });
    assert.equal(auditRes.status, 200);
    const auditJson = (await auditRes.json()) as {
      auditLogs: Array<{ action: string }>;
    };
    const actions = new Set(auditJson.auditLogs.map((a) => a.action));
    assert(actions.has('ADMIN_UPDATE_SUBSCRIPTION_PLAN'));
    assert(actions.has('ADMIN_CREDIT_ADJUSTMENT'));
    assert(actions.has('ADMIN_UPDATE_STUDIO_MODULE'));
    assert(actions.has('CMS_ANNOUNCEMENT_PUBLISHED'));
    assert(actions.has('ADMIN_EXPORT_ANALYTICS_CSV'));

    // Public app status exposes disabled module + published announcement cleanly
    const publicStatus = await fetch(`${ctx.baseUrl}/api/v1/app/status`);
    assert.equal(publicStatus.status, 200);
    const publicJson = (await publicStatus.json()) as {
      status: { disabledModules: string[]; publishedAnnouncements: Array<{ title: string }> };
    };
    assert(publicJson.status.disabledModules.includes('study_studio'));
    assert(publicJson.status.publishedAnnouncements.some((a) => a.title === 'Study Studio Notice'));
  } finally {
    await ctx.close();
  }
});

test('PART 22: Signed webhook still transitions verified payment cleanly and updates admin overview', async () => {
  const ctx = await startServer({
    admin: {
      passcode: 'ServerAdminPass#22',
      sessionSecret: 'unit_test_admin_signing_secret_value',
      sessionTtlMinutes: 30,
      appVersion: '1.22.0',
      perplexityApiKey: ''
    }
  });
  try {
    const intentRes = await fetch(`${ctx.baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        purpose: 'credit_pack',
        packId: 'pack_starter_60',
        requestedAction: 'credit_pack',
        paymentMethodId: 'sandbox_gateway',
        idempotencyKey: 'p22_webhook_test',
        guardianAcknowledged: true
      })
    });
    const paymentId = ((await intentRes.json()) as { payment: { paymentId: string } }).payment.paymentId;

    const webhookPayload = JSON.stringify({
      notificationId: 'notif_p22_1',
      paymentId,
      externalReference: 'ext_p22_1',
      status: 'succeeded',
      amount: 5,
      currency: 'BDT'
    });
    const sig = crypto
      .createHmac('sha256', 'webhook_secret_part22')
      .update(webhookPayload)
      .digest('hex');

    const hookRes = await fetch(`${ctx.baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Payment-Signature': sig
      },
      body: webhookPayload
    });
    assert.equal(hookRes.status, 200);

    const loginRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'ServerAdminPass#22' })
    });
    const { sessionToken } = ((await loginRes.json()) as { session: { sessionToken: string } }).session;
    const ovRes = await fetch(`${ctx.baseUrl}/api/v1/admin/overview`, {
      headers: {
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': sessionToken
      }
    });
    const ovJson = (await ovRes.json()) as {
      overview: { payments: { verifiedCount: number; verifiedRevenueByCurrency: Record<string, number> } };
    };
    assert.equal(ovJson.overview.payments.verifiedCount, 1);
    assert.equal(ovJson.overview.payments.verifiedRevenueByCurrency.BDT, 5);
  } finally {
    await ctx.close();
  }
});
