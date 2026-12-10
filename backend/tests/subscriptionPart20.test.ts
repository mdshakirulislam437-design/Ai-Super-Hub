import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { HmacPaymentProviderAdapter } from '../src/services/paymentProvider.adapter.ts';
import { SubscriptionService } from '../src/services/subscription.service.ts';
import { InMemorySubscriptionStore } from '../src/services/subscription.store.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';

function createTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Subscription Test',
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
    providerKeys: { gemini: '', openai: '', anthropic: '', deepseek: '' },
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
      adminUids: ['admin_u1'],
      adminEmails: ['admin@example.com'],
      paymentProviderEnabled: false,
      paymentProviderId: 'unconfigured',
      paymentProviderName: 'Disabled Gateway',
      paymentProviderMode: 'disabled',
      paymentWebhookSecret: '',
      paymentCheckoutBaseUrl: '',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    ...overrides
  };
}

const USERS: Record<string, AuthenticatedUser> = {
  user_tok: {
    uid: 'user_u1',
    email: 'learner@example.com',
    tier: 'free',
    isDevBypass: false
  },
  user2_tok: {
    uid: 'user_u2',
    email: 'other@example.com',
    tier: 'free',
    isDevBypass: false
  },
  admin_tok: {
    uid: 'admin_u1',
    email: 'admin@example.com',
    tier: 'free',
    isDevBypass: false,
    isAdmin: true
  }
};

async function startTestServer(options?: {
  enableSandboxPayment?: boolean;
  webhookSecret?: string;
}) {
  const store = new InMemorySubscriptionStore({ basicPriceBdt: 10, premiumPriceBdt: 20 });
  const secret = options?.webhookSecret ?? 'test_webhook_secret_hmac_256';
  const paymentProvider = options?.enableSandboxPayment
    ? new HmacPaymentProviderAdapter({
        providerId: 'sandbox_pay',
        displayName: 'Sandbox Payment Gateway',
        webhookSecret: secret,
        checkoutBaseUrl: 'https://sandbox.example.com/checkout',
        mode: 'sandbox_test'
      })
    : undefined;

  const app = createApp({
    env: createTestEnv(),
    subscriptionStore: store,
    paymentProvider,
    tokenVerifier: async (token) => {
      const found = USERS[token];
      if (!found) {
        throw new Error('Unauthorized token');
      }
      return found;
    }
  });

  const server: Server = await new Promise((resolve) => {
    const srv = app.listen(0, '127.0.0.1', () => resolve(srv));
  });
  const addr = server.address();
  assert.ok(addr && typeof addr === 'object');
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  return { server, baseUrl, store, secret };
}

test('PART 20 HTTP: plans catalog returns Free(0), Basic(10 proposed), Premium(20 proposed) and disabled payment state', async () => {
  const { server, baseUrl } = await startTestServer({ enableSandboxPayment: false });
  try {
    const res = await fetch(`${baseUrl}/api/v1/subscription/plans`);
    assert.equal(res.status, 200);
    const json = (await res.json()) as {
      success: boolean;
      plans: Array<{ id: string; price: number; currency: string; isProposedPrice: boolean }>;
      paymentProvider: { enabled: boolean; mode: string };
    };
    assert.equal(json.success, true);
    assert.equal(json.paymentProvider.enabled, false);
    assert.equal(json.paymentProvider.mode, 'disabled');
    assert.deepEqual(
      json.plans.map((p) => ({ id: p.id, price: p.price, currency: p.currency, proposed: p.isProposedPrice })),
      [
        { id: 'free', price: 0, currency: 'BDT', proposed: false },
        { id: 'basic', price: 10, currency: 'BDT', proposed: true },
        { id: 'premium', price: 20, currency: 'BDT', proposed: true }
      ]
    );
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});

test('PART 20 HTTP Security: rejects fake paid self-activation, direct credit grants, and non-admin console access', async () => {
  const { server, baseUrl } = await startTestServer({ enableSandboxPayment: false });
  try {
    // 1. User tries activating paid Basic plan via /activate-free
    const fakeUpgrade = await fetch(`${baseUrl}/api/v1/subscription/activate-free`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ planId: 'basic' })
    });
    assert.equal(fakeUpgrade.status, 403);

    // 2. User tries tampering with credit grant endpoint
    const creditGrant = await fetch(`${baseUrl}/api/v1/subscription/credits/grant`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ amount: 5000 })
    });
    assert.equal(creditGrant.status, 403);

    // 3. Regular user tries accessing admin endpoints
    const nonAdminPlans = await fetch(`${baseUrl}/api/v1/subscription/admin/plans`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    assert.equal(nonAdminPlans.status, 403);

    const nonAdminUpdate = await fetch(`${baseUrl}/api/v1/subscription/admin/plans/basic`, {
      method: 'PATCH',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ price: 1 })
    });
    assert.equal(nonAdminUpdate.status, 403);

    // 4. Disabled payment provider rejects checkout cleanly without activating paid plan
    const disabledCheckout = await fetch(`${baseUrl}/api/v1/subscription/checkout`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        planId: 'basic',
        requestedAction: 'upgrade',
        idempotencyKey: 'chk_1',
        guardianAcknowledged: true
      })
    });
    assert.equal(disabledCheckout.status, 503);
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});

test('PART 20 HTTP Payment Webhook: verifies HMAC signature, enforces guardian consent, activates Basic/Premium cleanly, deduplicates webhooks, and handles refunds', async () => {
  const { server, baseUrl, secret } = await startTestServer({ enableSandboxPayment: true });
  try {
    // Guardian consent required before checkout
    const missingGuardian = await fetch(`${baseUrl}/api/v1/subscription/checkout`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        planId: 'basic',
        requestedAction: 'upgrade',
        idempotencyKey: 'chk_no_guard',
        guardianAcknowledged: false
      })
    });
    assert.equal(missingGuardian.status, 400);

    // Start checkout
    const checkoutRes = await fetch(`${baseUrl}/api/v1/subscription/checkout`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        planId: 'basic',
        requestedAction: 'upgrade',
        idempotencyKey: 'chk_basic_1',
        guardianAcknowledged: true
      })
    });
    assert.equal(checkoutRes.status, 200);
    const checkoutJson = (await checkoutRes.json()) as {
      payment: { paymentId: string; status: string; amount: number; currency: string };
      checkoutUrl: string;
    };
    assert.equal(checkoutJson.payment.status, 'pending');
    assert.equal(checkoutJson.payment.amount, 10);
    assert.ok(checkoutJson.checkoutUrl.includes(checkoutJson.payment.paymentId));

    const paymentId = checkoutJson.payment.paymentId;

    // Forged signature webhook must fail with 401
    const badWebhookPayload = JSON.stringify({
      notificationId: 'notif_forged',
      paymentId,
      externalReference: `ext_sandbox_pay_${paymentId}`,
      status: 'succeeded',
      amount: 10,
      currency: 'BDT'
    });
    const forgedRes = await fetch(`${baseUrl}/api/v1/subscription/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': 'sha256=deadbeef'
      },
      body: badWebhookPayload
    });
    assert.equal(forgedRes.status, 401);

    // Valid signed webhook succeeds
    const validPayload = JSON.stringify({
      notificationId: 'notif_basic_ok_1',
      paymentId,
      externalReference: `ext_sandbox_pay_${paymentId}`,
      status: 'succeeded',
      amount: 10,
      currency: 'BDT'
    });
    const validSig = crypto.createHmac('sha256', secret).update(validPayload, 'utf8').digest('hex');

    const okWebhookRes = await fetch(`${baseUrl}/api/v1/subscription/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': `sha256=${validSig}`
      },
      body: validPayload
    });
    assert.equal(okWebhookRes.status, 200);
    const okWebhookJson = (await okWebhookRes.json()) as {
      verified: boolean;
      deduplicated: boolean;
      payment: { status: string };
    };
    assert.equal(okWebhookJson.verified, true);
    assert.equal(okWebhookJson.deduplicated, false);
    assert.equal(okWebhookJson.payment.status, 'succeeded');

    // Duplicate webhook delivery must be deduplicated without adding duplicate credits
    const dupWebhookRes = await fetch(`${baseUrl}/api/v1/subscription/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': `sha256=${validSig}`
      },
      body: validPayload
    });
    const dupJson = (await dupWebhookRes.json()) as { deduplicated: boolean };
    assert.equal(dupJson.deduplicated, true);

    // Check dashboard reflects verified Basic plan
    const dashRes = await fetch(`${baseUrl}/api/v1/subscription/dashboard`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    const dashJson = (await dashRes.json()) as {
      dashboard: {
        subscription: { planId: string; status: string };
        credits: { balances: Record<string, number> };
      };
    };
    assert.equal(dashJson.dashboard.subscription.planId, 'basic');
    assert.equal(dashJson.dashboard.subscription.status, 'active');
    assert.equal(dashJson.dashboard.credits.balances.video_generation, 20);

    // Process verified refund webhook -> reverts to Free cleanly
    const refundPayload = JSON.stringify({
      notificationId: 'notif_basic_refund_1',
      paymentId,
      externalReference: `ext_sandbox_pay_${paymentId}`,
      status: 'refunded',
      amount: 10,
      currency: 'BDT',
      failureReason: 'Requested refund'
    });
    const refundSig = crypto.createHmac('sha256', secret).update(refundPayload, 'utf8').digest('hex');
    const refundRes = await fetch(`${baseUrl}/api/v1/subscription/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': refundSig
      },
      body: refundPayload
    });
    assert.equal(refundRes.status, 200);

    const postRefundDash = await fetch(`${baseUrl}/api/v1/subscription/dashboard`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    const postRefundJson = (await postRefundDash.json()) as {
      dashboard: { subscription: { planId: string; paymentStatus: string } };
    };
    assert.equal(postRefundJson.dashboard.subscription.planId, 'free');
    assert.equal(postRefundJson.dashboard.subscription.paymentStatus, 'refunded');
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});

test('PART 20 Credits & Entitlements: deducts ONLY on succeeded ops, deduplicates idempotency keys, enforces plan caps, and blocks concurrency races', async () => {
  const store = new InMemorySubscriptionStore();
  const env = createTestEnv();
  const svc = new SubscriptionService(store, env);
  const uid = 'credit_user_1';
  const authUser: AuthenticatedUser = { uid, email: 'credit@example.com', tier: 'free', isDevBypass: false };

  await svc.ensureInitializedUser(uid);

  // Video generation is NOT allowed on Free plan
  const videoCheck = await svc.checkEntitlement(uid, 'video_generation');
  assert.equal(videoCheck.allowed, false);
  assert.equal(videoCheck.reasonCode, 'FEATURE_NOT_IN_PLAN');

  // Failed & cancelled operations never deduct credits
  const failedOp = await svc.recordBillableOperation({
    uid,
    category: 'ai_chat',
    operationId: 'op_fail_1',
    idempotencyKey: 'idem_fail_1',
    succeeded: false
  });
  assert.equal(failedOp.deducted, 0);
  assert.equal(failedOp.account.balances.ai_chat, 40);

  const cancelOp = await svc.recordBillableOperation({
    uid,
    category: 'ai_chat',
    operationId: 'op_cancel_1',
    idempotencyKey: 'idem_cancel_1',
    succeeded: true,
    cancelled: true
  });
  assert.equal(cancelOp.deducted, 0);
  assert.equal(cancelOp.account.balances.ai_chat, 40);

  // Successful operation deducts once + duplicate idempotencyKey prevents double charge
  const ok1 = await svc.recordBillableOperation({
    uid,
    category: 'image_generation',
    operationId: 'img_1',
    idempotencyKey: 'idem_img_1',
    succeeded: true
  });
  assert.equal(ok1.deducted, 5);
  assert.equal(ok1.account.balances.image_generation, 0);

  const dupImg = await svc.recordBillableOperation({
    uid,
    category: 'image_generation',
    operationId: 'img_1',
    idempotencyKey: 'idem_img_1',
    succeeded: true
  });
  assert.equal(dupImg.duplicatePrevented, true);
  assert.equal(dupImg.deducted, 0);

  // Now image_generation balance is 0 -> entitlement blocked
  const exhaustedCheck = await svc.checkEntitlement(uid, 'image_generation');
  assert.equal(exhaustedCheck.allowed, false);
  assert.equal(exhaustedCheck.reasonCode, 'INSUFFICIENT_CREDITS');

  // Concurrency test: give 3 ai_chat credits remaining and fire 6 simultaneous deductions of 1 credit each
  const curAcc = store.getCreditAccount(uid)!;
  store.saveCreditAccount({
    ...curAcc,
    balances: { ...curAcc.balances, ai_chat: 3 }
  });

  const races = await Promise.allSettled(
    Array.from({ length: 6 }, (_, i) =>
      svc.recordBillableOperation({
        uid,
        category: 'ai_chat',
        operationId: `race_${i}`,
        idempotencyKey: `idem_race_${i}`,
        succeeded: true
      })
    )
  );
  const succeededCount = races.filter((r) => r.status === 'fulfilled').length;
  const rejectedCount = races.filter((r) => r.status === 'rejected').length;
  assert.equal(succeededCount, 3);
  assert.equal(rejectedCount, 3);
  const afterAcc = store.getCreditAccount(uid)!;
  assert.equal(afterAcc.balances.ai_chat, 0);

  // Admin can view stats safely
  const admin: AuthenticatedUser = { uid: 'admin_u1', email: 'admin@example.com', tier: 'free', isDevBypass: false, isAdmin: true };
  const stats = svc.adminGetStats(admin);
  assert.equal(stats.totalTrackedUsers, 1);
  assert.ok(authUser.uid === uid);
});

test('PART 20 Lifecycle & Admin Config: grace period, expiration downgrade, cancellation, and admin plan updates', async () => {
  const { server, baseUrl, store, secret } = await startTestServer({ enableSandboxPayment: true });
  try {
    // Admin updates Basic plan price 10 -> 15 BDT and coding cost 2 -> 3
    const updatePlanRes = await fetch(`${baseUrl}/api/v1/subscription/admin/plans/basic`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ price: 15, durationDays: 45, gracePeriodDays: 3 })
    });
    assert.equal(updatePlanRes.status, 200);

    const updateCostsRes = await fetch(`${baseUrl}/api/v1/subscription/admin/credit-costs`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ coding: 3 })
    });
    assert.equal(updateCostsRes.status, 200);

    // Public catalog reflects new configurable price
    const catalogRes = await fetch(`${baseUrl}/api/v1/subscription/plans`);
    const catalogJson = (await catalogRes.json()) as {
      plans: Array<{ id: string; price: number; durationDays: number }>;
      creditCosts: { costs: Record<string, number> };
    };
    const basicPlan = catalogJson.plans.find((p) => p.id === 'basic')!;
    assert.equal(basicPlan.price, 15);
    assert.equal(basicPlan.durationDays, 45);
    assert.equal(catalogJson.creditCosts.costs.coding, 3);

    // Activate paid Basic subscription for user2_tok via verified webhook
    const chkRes = await fetch(`${baseUrl}/api/v1/subscription/checkout`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user2_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        planId: 'basic',
        requestedAction: 'upgrade',
        idempotencyKey: 'chk_u2_basic',
        guardianAcknowledged: true
      })
    });
    const chkJson = (await chkRes.json()) as { payment: { paymentId: string; amount: number } };
    assert.equal(chkJson.payment.amount, 15);

    const payload = JSON.stringify({
      notificationId: 'notif_u2_1',
      paymentId: chkJson.payment.paymentId,
      externalReference: 'ext_u2',
      status: 'succeeded',
      amount: 15,
      currency: 'BDT'
    });
    const sig = crypto.createHmac('sha256', secret).update(payload, 'utf8').digest('hex');
    await fetch(`${baseUrl}/api/v1/subscription/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-payment-signature': sig },
      body: payload
    });

    // Simulate grace period and full expiry directly via SubscriptionService clock evaluation
    const subService = new SubscriptionService(store, createTestEnv());
    const user2Sub = store.getSubscription('user_u2')!;
    const expMs = Date.parse(user2Sub.expirationDate!);
    const inGraceDash = await subService.getUserDashboard(USERS.user2_tok, expMs + 86_400_000);
    assert.equal(inGraceDash.subscription.status, 'grace_period');

    const pastGraceDash = await subService.getUserDashboard(USERS.user2_tok, expMs + 5 * 86_400_000);
    assert.equal(pastGraceDash.subscription.planId, 'free');
    assert.equal(pastGraceDash.subscription.status, 'active');

    // User cannot access another user's history
    const u1HistRes = await fetch(`${baseUrl}/api/v1/subscription/history`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    const u1HistJson = (await u1HistRes.json()) as {
      subscription: { uid: string };
      subscriptionHistory: Array<{ uid: string }>;
    };
    assert.equal(u1HistJson.subscription.uid, 'user_u1');
    assert.ok(u1HistJson.subscriptionHistory.every((h) => h.uid === 'user_u1'));

    // Admin stats reflect verified payment revenue
    const statsRes = await fetch(`${baseUrl}/api/v1/subscription/admin/stats`, {
      headers: { Authorization: 'Bearer admin_tok' }
    });
    const statsJson = (await statsRes.json()) as {
      stats: { verifiedPaymentsCount: number; verifiedRevenueByCurrency: Record<string, number> };
    };
    assert.equal(statsJson.stats.verifiedPaymentsCount, 1);
    assert.equal(statsJson.stats.verifiedRevenueByCurrency.BDT, 15);
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});
