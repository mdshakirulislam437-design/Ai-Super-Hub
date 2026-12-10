import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import {
  DisabledPaymentProviderAdapter,
  HmacPaymentProviderAdapter,
  MutablePaymentProviderAdapter
} from '../src/services/paymentProvider.adapter.ts';
import { InMemorySubscriptionStore } from '../src/services/subscription.store.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';

function createTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Payment Part 21 Test',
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
      paymentWebhookSecret: 'secret_part21_server_only',
      paymentCheckoutBaseUrl: 'https://sandbox.example.com/pay',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    ...overrides
  };
}

const USERS: Record<string, AuthenticatedUser> = {
  user1_tok: {
    uid: 'user_p21_1',
    email: 'buyer1@example.com',
    tier: 'free',
    isDevBypass: false
  },
  user2_tok: {
    uid: 'user_p21_2',
    email: 'buyer2@example.com',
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

async function startTestServer(options?: { enableSandbox?: boolean }) {
  const store = new InMemorySubscriptionStore({ basicPriceBdt: 10, premiumPriceBdt: 20 });
  const secret = 'secret_part21_server_only';
  const adapter = new MutablePaymentProviderAdapter(
    options?.enableSandbox
      ? new HmacPaymentProviderAdapter({
          providerId: 'sandbox_pay',
          displayName: 'Sandbox Payment Gateway',
          webhookSecret: secret,
          checkoutBaseUrl: 'https://sandbox.example.com/checkout',
          mode: 'sandbox_test'
        })
      : new DisabledPaymentProviderAdapter()
  );

  const app = createApp({
    env: createTestEnv(),
    subscriptionStore: store,
    paymentProvider: adapter,
    tokenVerifier: async (token) => {
      const found = USERS[token];
      if (!found) throw new Error('Unauthorized');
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

function signWebhook(secret: string, body: string): string {
  return `sha256=${crypto.createHmac('sha256', secret).update(body, 'utf8').digest('hex')}`;
}

test('PART 21 Security & Default Disabled State: gateway disabled by default, card PII rejected, secrets never exposed', async () => {
  const { server, baseUrl } = await startTestServer({ enableSandbox: false });
  try {
    // 1. Methods & packs return honest disabled status
    const methodsRes = await fetch(`${baseUrl}/api/v1/payments/methods`);
    assert.equal(methodsRes.status, 200);
    const methodsJson = (await methodsRes.json()) as {
      paymentProvider: { enabled: boolean; mode: string; hasWebhookSecret: boolean };
      methods: Array<{ id: string; enabled: boolean }>;
    };
    assert.equal(methodsJson.paymentProvider.enabled, false);
    assert.equal(methodsJson.paymentProvider.mode, 'disabled');
    assert.ok(methodsJson.methods.every((m) => m.enabled === false));
    assert.equal(JSON.stringify(methodsJson).includes('secret_part21_server_only'), false);

    // 2. Reject sensitive card numbers / CVV / PIN in request body
    const cardPiiRes = await fetch(`${baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        purpose: 'credit_pack',
        packId: 'pack_starter_60',
        idempotencyKey: 'pii_test_1',
        guardianAcknowledged: true,
        cardNumber: '4111111111111111',
        cvv: '123'
      })
    });
    assert.equal(cardPiiRes.status, 400);
    const piiJson = (await cardPiiRes.json()) as { error?: { code?: string }; code?: string };
    assert.equal(piiJson.error?.code ?? piiJson.code, 'SENSITIVE_CARD_DATA_FORBIDDEN');

    // 3. Create intent cleanly (CREATED), confirm returns 503 while disabled, cancel transitions CREATED -> CANCELLED
    const intentRes = await fetch(`${baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        purpose: 'credit_pack',
        packId: 'pack_starter_60',
        paymentMethodId: 'sandbox_gateway',
        idempotencyKey: 'intent_disabled_1',
        guardianAcknowledged: true
      })
    });
    assert.equal(intentRes.status, 201);
    const intentJson = (await intentRes.json()) as {
      payment: { paymentId: string; lifecycleState: string };
      providerEnabled: boolean;
    };
    assert.equal(intentJson.payment.lifecycleState, 'CREATED');
    assert.equal(intentJson.providerEnabled, false);

    const confirmDisabledRes = await fetch(
      `${baseUrl}/api/v1/payments/${intentJson.payment.paymentId}/confirm`,
      {
        method: 'POST',
        headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
        body: JSON.stringify({})
      }
    );
    assert.equal(confirmDisabledRes.status, 503);

    // Cancel intent CREATED -> CANCELLED cleanly
    const cancelRes = await fetch(
      `${baseUrl}/api/v1/payments/${intentJson.payment.paymentId}/cancel`,
      {
        method: 'POST',
        headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'Provider not active' })
      }
    );
    assert.equal(cancelRes.status, 200);
    const cancelJson = (await cancelRes.json()) as {
      payment: { lifecycleState: string; status: string };
    };
    assert.equal(cancelJson.payment.lifecycleState, 'CANCELLED');
    assert.equal(cancelJson.payment.status, 'cancelled');

    // Verify credits remain default Free allocation (40 ai_chat)
    const creditsRes = await fetch(`${baseUrl}/api/v1/subscription/credits`, {
      headers: { Authorization: 'Bearer user1_tok' }
    });
    const creditsJson = (await creditsRes.json()) as {
      credits: { balances: Record<string, number>; totalRemaining: number };
    };
    assert.equal(creditsJson.credits.balances.ai_chat, 40);
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});

test('PART 21 Credit Pack & Subscription 6-State Lifecycle, Duplicate/Signature/Transition Guards, Receipt & Refund Clawback', async () => {
  const { server, baseUrl, secret } = await startTestServer({ enableSandbox: true });
  try {
    // 1. Create and confirm credit pack payment intent -> CREATED -> PENDING
    const createPackRes = await fetch(`${baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        purpose: 'credit_pack',
        packId: 'pack_starter_60',
        paymentMethodId: 'sandbox_gateway',
        idempotencyKey: 'pack_buy_1',
        guardianAcknowledged: true
      })
    });
    assert.equal(createPackRes.status, 201);
    const createPackJson = (await createPackRes.json()) as {
      payment: { paymentId: string; lifecycleState: string; amount: number; purpose: string };
    };
    assert.equal(createPackJson.payment.lifecycleState, 'CREATED');
    assert.equal(createPackJson.payment.purpose, 'credit_pack');
    assert.equal(createPackJson.payment.amount, 5);
    const packPayId = createPackJson.payment.paymentId;

    const confirmPackRes = await fetch(`${baseUrl}/api/v1/payments/${packPayId}/confirm`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ paymentMethodId: 'sandbox_gateway' })
    });
    assert.equal(confirmPackRes.status, 200);
    const confirmPackJson = (await confirmPackRes.json()) as {
      payment: { lifecycleState: string; status: string };
      checkoutUrl: string;
    };
    assert.equal(confirmPackJson.payment.lifecycleState, 'PENDING');
    assert.ok(confirmPackJson.checkoutUrl.includes(packPayId));

    // Verify endpoint reports PENDING and verified: false (never fabricates success)
    const verifyPendingRes = await fetch(`${baseUrl}/api/v1/payments/${packPayId}/verify`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({})
    });
    assert.equal(verifyPendingRes.status, 200);
    const verifyPendingJson = (await verifyPendingRes.json()) as {
      verified: boolean;
      payment: { lifecycleState: string };
    };
    assert.equal(verifyPendingJson.verified, false);
    assert.equal(verifyPendingJson.payment.lifecycleState, 'PENDING');

    // Invalid webhook signature rejected with 401
    const badSigPayload = JSON.stringify({
      notificationId: 'notif_bad_sig',
      paymentId: packPayId,
      externalReference: `ext_sandbox_pay_${packPayId}`,
      status: 'success',
      amount: 5,
      currency: 'BDT'
    });
    const badSigRes = await fetch(`${baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-payment-signature': 'sha256=bad' },
      body: badSigPayload
    });
    assert.equal(badSigRes.status, 401);

    // Mismatched amount rejected with 400
    const shortPayPayload = JSON.stringify({
      notificationId: 'notif_short_amt',
      paymentId: packPayId,
      externalReference: `ext_sandbox_pay_${packPayId}`,
      status: 'success',
      amount: 1,
      currency: 'BDT'
    });
    const shortPayRes = await fetch(`${baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': signWebhook(secret, shortPayPayload)
      },
      body: shortPayPayload
    });
    assert.equal(shortPayRes.status, 400);

    // Valid signed webhook transitions PENDING -> SUCCESS and adds +60 pack credits
    const successPayload = JSON.stringify({
      notificationId: 'notif_pack_success_1',
      paymentId: packPayId,
      externalReference: `ext_sandbox_pay_${packPayId}`,
      status: 'success',
      amount: 5,
      currency: 'BDT'
    });
    const okRes = await fetch(`${baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': signWebhook(secret, successPayload)
      },
      body: successPayload
    });
    assert.equal(okRes.status, 200);
    const okJson = (await okRes.json()) as {
      verified: boolean;
      payment: { lifecycleState: string; status: string };
    };
    assert.equal(okJson.verified, true);
    assert.equal(okJson.payment.lifecycleState, 'SUCCESS');

    // Duplicate webhook even with a NEW notificationId must NOT add duplicate credits!
    const dupPayloadNewNotif = JSON.stringify({
      notificationId: 'notif_pack_success_dup_2',
      paymentId: packPayId,
      externalReference: `ext_sandbox_pay_${packPayId}`,
      status: 'success',
      amount: 5,
      currency: 'BDT'
    });
    const dupRes = await fetch(`${baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': signWebhook(secret, dupPayloadNewNotif)
      },
      body: dupPayloadNewNotif
    });
    assert.equal(dupRes.status, 200);
    const dupJson = (await dupRes.json()) as { deduplicated: boolean };
    assert.equal(dupJson.deduplicated, true);

    // Confirm credits: starter free (75) + starter pack (60) = 135 total; ai_chat 40 + 35 = 75
    const creditsAfterPackRes = await fetch(`${baseUrl}/api/v1/subscription/credits`, {
      headers: { Authorization: 'Bearer user1_tok' }
    });
    const creditsAfterPack = (await creditsAfterPackRes.json()) as {
      credits: { totalRemaining: number; balances: Record<string, number> };
    };
    assert.equal(creditsAfterPack.credits.totalRemaining, 135);
    assert.equal(creditsAfterPack.credits.balances.ai_chat, 75);

    // Receipt check: owner can read, user2 gets 403
    const receiptRes = await fetch(`${baseUrl}/api/v1/payments/${packPayId}/receipt`, {
      headers: { Authorization: 'Bearer user1_tok' }
    });
    assert.equal(receiptRes.status, 200);
    const receiptJson = (await receiptRes.json()) as {
      receipt: { itemName: string; providerMode: string; creditsSummary: string };
    };
    assert.equal(receiptJson.receipt.itemName, 'Starter Credit Pack');
    assert.equal(receiptJson.receipt.providerMode, 'sandbox_test');
    assert.ok(receiptJson.receipt.creditsSummary.includes('60'));

    const otherReceiptRes = await fetch(`${baseUrl}/api/v1/payments/${packPayId}/receipt`, {
      headers: { Authorization: 'Bearer user2_tok' }
    });
    assert.equal(otherReceiptRes.status, 403);

    // Invalid state transition: cannot CANCEL an already SUCCESS payment (409)
    const cancelSuccessRes = await fetch(`${baseUrl}/api/v1/payments/${packPayId}/cancel`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user1_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({})
    });
    assert.equal(cancelSuccessRes.status, 409);

    // Admin refunds the credit pack -> SUCCESS -> REFUNDED & claws back 60 pack credits cleanly
    const adminRefundRes = await fetch(
      `${baseUrl}/api/v1/payments/admin/transactions/${packPayId}/refund`,
      {
        method: 'POST',
        headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'User requested pack refund' })
      }
    );
    assert.equal(adminRefundRes.status, 200);
    const refundJson = (await adminRefundRes.json()) as {
      payment: { lifecycleState: string; status: string };
    };
    assert.equal(refundJson.payment.lifecycleState, 'REFUNDED');

    const creditsAfterRefundRes = await fetch(`${baseUrl}/api/v1/subscription/credits`, {
      headers: { Authorization: 'Bearer user1_tok' }
    });
    const creditsAfterRefund = (await creditsAfterRefundRes.json()) as {
      credits: { totalRemaining: number; balances: Record<string, number> };
    };
    assert.equal(creditsAfterRefund.credits.totalRemaining, 75);
    assert.equal(creditsAfterRefund.credits.balances.ai_chat, 40);

    // Invalid state transition: REFUNDED cannot go back to SUCCESS via webhook (409)
    const replayAfterRefundPayload = JSON.stringify({
      notificationId: 'notif_replay_after_refund',
      paymentId: packPayId,
      externalReference: `ext_sandbox_pay_${packPayId}`,
      status: 'success',
      amount: 5,
      currency: 'BDT'
    });
    const replayRes = await fetch(`${baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': signWebhook(secret, replayAfterRefundPayload)
      },
      body: replayAfterRefundPayload
    });
    assert.equal(replayRes.status, 409);
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});

test('PART 21 Failed Payment, Subscription Flow & Admin Operations (Search, Review, Atomic Credit Adjust, Reports, RBAC)', async () => {
  const { server, baseUrl, secret } = await startTestServer({ enableSandbox: true });
  try {
    // 1. User2 creates & confirms a subscription intent, webhook marks FAILED -> no upgrade & no credits
    const subIntentRes = await fetch(`${baseUrl}/api/v1/payments/intents`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user2_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        purpose: 'subscription',
        planId: 'basic',
        requestedAction: 'upgrade',
        paymentMethodId: 'hosted_mobile_wallet',
        idempotencyKey: 'u2_fail_intent',
        guardianAcknowledged: true
      })
    });
    assert.equal(subIntentRes.status, 201);
    const subIntentJson = (await subIntentRes.json()) as { payment: { paymentId: string } };
    const failPayId = subIntentJson.payment.paymentId;

    await fetch(`${baseUrl}/api/v1/payments/${failPayId}/confirm`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user2_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({})
    });

    const failPayload = JSON.stringify({
      notificationId: 'notif_u2_fail',
      paymentId: failPayId,
      externalReference: `ext_sandbox_pay_${failPayId}`,
      status: 'failed',
      amount: 10,
      currency: 'BDT',
      failureReason: 'Authorization declined'
    });
    const failRes = await fetch(`${baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-payment-signature': signWebhook(secret, failPayload)
      },
      body: failPayload
    });
    assert.equal(failRes.status, 200);
    const failJson = (await failRes.json()) as {
      payment: { lifecycleState: string; failureReason: string };
    };
    assert.equal(failJson.payment.lifecycleState, 'FAILED');
    assert.equal(failJson.payment.failureReason, 'Authorization declined');

    // User2 stays on Free plan
    const u2DashRes = await fetch(`${baseUrl}/api/v1/subscription/dashboard`, {
      headers: { Authorization: 'Bearer user2_tok' }
    });
    const u2DashJson = (await u2DashRes.json()) as {
      dashboard: { subscription: { planId: string }; credits: { totalRemaining: number } };
    };
    assert.equal(u2DashJson.dashboard.subscription.planId, 'free');
    assert.equal(u2DashJson.dashboard.credits.totalRemaining, 75);

    // 2. Non-admin cannot call admin search, credit adjust, provider config, or reports
    const nonAdminAdjust = await fetch(`${baseUrl}/api/v1/payments/admin/credits/adjust`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user2_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        uid: 'user_p21_2',
        category: 'ai_chat',
        delta: 100,
        reason: 'Self hack',
        idempotencyKey: 'hack_1'
      })
    });
    assert.equal(nonAdminAdjust.status, 403);

    // 3. Admin search & review transaction
    const searchRes = await fetch(
      `${baseUrl}/api/v1/payments/admin/transactions?state=FAILED&purpose=subscription`,
      { headers: { Authorization: 'Bearer admin_tok' } }
    );
    assert.equal(searchRes.status, 200);
    const searchJson = (await searchRes.json()) as {
      transactions: Array<{ paymentId: string; lifecycleState: string }>;
    };
    assert.equal(searchJson.transactions.length, 1);
    assert.equal(searchJson.transactions[0].paymentId, failPayId);

    const reviewRes = await fetch(
      `${baseUrl}/api/v1/payments/admin/transactions/${failPayId}/review`,
      {
        method: 'POST',
        headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
        body: JSON.stringify({ notes: 'Verified declined attempt in gateway log.' })
      }
    );
    assert.equal(reviewRes.status, 200);
    const reviewJson = (await reviewRes.json()) as {
      payment: { reviewedBy: string; reviewNotes: string };
    };
    assert.equal(reviewJson.payment.reviewedBy, 'admin_u1');

    // 4. Atomic idempotent admin credit adjustment + negative-balance guard
    const adjOk = await fetch(`${baseUrl}/api/v1/payments/admin/credits/adjust`, {
      method: 'POST',
      headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        uid: 'user_p21_2',
        category: 'ai_chat',
        delta: 25,
        reason: 'Support goodwill compensation',
        idempotencyKey: 'adj_u2_goodwill_1'
      })
    });
    assert.equal(adjOk.status, 200);
    const adjJson = (await adjOk.json()) as {
      duplicatePrevented: boolean;
      account: { balances: Record<string, number>; totalRemaining: number };
    };
    assert.equal(adjJson.duplicatePrevented, false);
    assert.equal(adjJson.account.balances.ai_chat, 65);
    assert.equal(adjJson.account.totalRemaining, 100);

    // Duplicate idempotencyKey does NOT adjust twice
    const adjDup = await fetch(`${baseUrl}/api/v1/payments/admin/credits/adjust`, {
      method: 'POST',
      headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        uid: 'user_p21_2',
        category: 'ai_chat',
        delta: 25,
        reason: 'Support goodwill compensation',
        idempotencyKey: 'adj_u2_goodwill_1'
      })
    });
    const adjDupJson = (await adjDup.json()) as { duplicatePrevented: boolean };
    assert.equal(adjDupJson.duplicatePrevented, true);

    // Negative balance adjustment rejected cleanly with 400
    const negAdj = await fetch(`${baseUrl}/api/v1/payments/admin/credits/adjust`, {
      method: 'POST',
      headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        uid: 'user_p21_2',
        category: 'ai_chat',
        delta: -500,
        reason: 'Over-deduction test',
        idempotencyKey: 'adj_neg_1'
      })
    });
    assert.equal(negAdj.status, 400);

    // 5. Admin payment reports & sanitized provider config
    const reportRes = await fetch(`${baseUrl}/api/v1/payments/admin/reports`, {
      headers: { Authorization: 'Bearer admin_tok' }
    });
    assert.equal(reportRes.status, 200);
    const reportJson = (await reportRes.json()) as {
      report: { totalTransactions: number; byLifecycleState: Record<string, number> };
    };
    assert.equal(reportJson.report.totalTransactions, 1);
    assert.equal(reportJson.report.byLifecycleState.FAILED, 1);

    // Admin toggles provider to disabled cleanly without ever leaking webhook secrets
    const disableRes = await fetch(`${baseUrl}/api/v1/payments/admin/provider`, {
      method: 'PATCH',
      headers: { Authorization: 'Bearer admin_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ mode: 'disabled' })
    });
    assert.equal(disableRes.status, 200);
    const disableJson = (await disableRes.json()) as {
      paymentProvider: { enabled: boolean; mode: string; hasWebhookSecret: boolean };
    };
    assert.equal(disableJson.paymentProvider.enabled, false);
    assert.equal(disableJson.paymentProvider.mode, 'disabled');
    assert.equal(JSON.stringify(disableJson).includes(secret), false);
  } finally {
    await new Promise<void>((r) => server.close(() => r()));
  }
});
