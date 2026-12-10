import assert from 'node:assert/strict';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { InMemorySubscriptionStore } from '../src/services/subscription.store.ts';
import { SubscriptionService } from '../src/services/subscription.service.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { PerformanceTracker, sanitizeRoutePath } from '../src/utils/performance.ts';

function createTestEnv(): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Part 27 Performance Test',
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
    providerKeys: { gemini: 'test-key', openai: '', anthropic: '', deepseek: '' },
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
      adminUids: ['admin_owner'],
      adminEmails: ['owner@example.com'],
      paymentProviderEnabled: false,
      paymentProviderId: 'unconfigured',
      paymentProviderName: 'Disabled',
      paymentProviderMode: 'disabled',
      paymentWebhookSecret: '',
      paymentCheckoutBaseUrl: '',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    admin: {
      passcode: '',
      sessionSecret: 'part27_test_admin_secret_key_value',
      sessionTtlMinutes: 30,
      appVersion: '1.27.0',
      perplexityApiKey: ''
    }
  };
}

const TEST_USER: AuthenticatedUser = {
  uid: 'perf_user_27',
  email: 'perf27@example.com',
  tier: 'free',
  isDevBypass: false
};

async function startTestServer() {
  const tracker = new PerformanceTracker({ slowThresholdMs: 50 });
  const app = createApp({
    env: createTestEnv(),
    performanceTracker: tracker,
    tokenVerifier: async (token: string) => {
      if (token === 'perf_tok') return TEST_USER;
      return null;
    }
  });

  const server = await new Promise<Server>((resolve) => {
    const s = app.listen(0, '127.0.0.1', () => resolve(s));
  });
  const addr = server.address();
  assert(addr && typeof addr === 'object');
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  return { server, baseUrl, tracker };
}

test('Part 27: ETag & Cache-Control returns 304 Not Modified on Help Center and Localization catalogs', async () => {
  const { server, baseUrl } = await startTestServer();
  try {
    const helpRes1 = await fetch(`${baseUrl}/api/v1/support/help-center?lang=en`);
    assert.equal(helpRes1.status, 200);
    const helpEtag = helpRes1.headers.get('etag');
    const helpCacheControl = helpRes1.headers.get('cache-control') ?? '';
    assert(helpEtag && helpEtag.startsWith('W/"'), 'Expected weak ETag on help center');
    assert(helpCacheControl.includes('max-age='), 'Expected Cache-Control max-age');

    const helpRes304 = await fetch(`${baseUrl}/api/v1/support/help-center?lang=en`, {
      headers: { 'If-None-Match': helpEtag }
    });
    assert.equal(helpRes304.status, 304);
    const emptyBody = await helpRes304.text();
    assert.equal(emptyBody, '');

    const locRes1 = await fetch(`${baseUrl}/api/v1/localization/catalog`);
    assert.equal(locRes1.status, 200);
    const locEtag = locRes1.headers.get('etag');
    assert(locEtag, 'Expected ETag on localization catalog');

    const locRes304 = await fetch(`${baseUrl}/api/v1/localization/catalog`, {
      headers: { 'If-None-Match': locEtag }
    });
    assert.equal(locRes304.status, 304);
  } finally {
    server.close();
  }
});

test('Part 27: Support ticket listing supports bounded pagination with accurate metadata', async () => {
  const { server, baseUrl } = await startTestServer();
  try {
    for (let i = 1; i <= 5; i++) {
      const createRes = await fetch(`${baseUrl}/api/v1/support/tickets`, {
        method: 'POST',
        headers: {
          Authorization: 'Bearer perf_tok',
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          subject: `Perf ticket #${i}`,
          category: 'faq',
          description: `Testing ticket pagination number ${i} details.`,
          priority: 'normal'
        })
      });
      assert.equal(createRes.status, 201);
    }

    const page1Res = await fetch(`${baseUrl}/api/v1/support/tickets?limit=2&offset=0`, {
      headers: { Authorization: 'Bearer perf_tok' }
    });
    assert.equal(page1Res.status, 200);
    const page1Json = (await page1Res.json()) as {
      tickets: unknown[];
      pagination: { total: number; limit: number; offset: number; hasMore: boolean };
    };
    assert.equal(page1Json.tickets.length, 2);
    assert.equal(page1Json.pagination.total, 5);
    assert.equal(page1Json.pagination.limit, 2);
    assert.equal(page1Json.pagination.offset, 0);
    assert.equal(page1Json.pagination.hasMore, true);

    const page3Res = await fetch(`${baseUrl}/api/v1/support/tickets?limit=2&offset=4`, {
      headers: { Authorization: 'Bearer perf_tok' }
    });
    assert.equal(page3Res.status, 200);
    const page3Json = (await page3Res.json()) as {
      tickets: unknown[];
      pagination: { total: number; limit: number; offset: number; hasMore: boolean };
    };
    assert.equal(page3Json.tickets.length, 1);
    assert.equal(page3Json.pagination.hasMore, false);
  } finally {
    server.close();
  }
});

test('Part 27: InFlightIdempotencyGuard prevents duplicate concurrent credit deduction', async () => {
  const store = new InMemorySubscriptionStore({ basicPriceBdt: 10, premiumPriceBdt: 20 });
  const service = new SubscriptionService(store, createTestEnv());
  const initial = await service.ensureInitializedUser('idem_user_27');
  const startChatCredits = initial.credits.balances.ai_chat;

  const results = await Promise.all([
    service.recordBillableOperation({
      uid: 'idem_user_27',
      category: 'ai_chat',
      operationId: 'op_double_tap_1',
      idempotencyKey: 'idem_key_same_99',
      succeeded: true
    }),
    service.recordBillableOperation({
      uid: 'idem_user_27',
      category: 'ai_chat',
      operationId: 'op_double_tap_1',
      idempotencyKey: 'idem_key_same_99',
      succeeded: true
    }),
    service.recordBillableOperation({
      uid: 'idem_user_27',
      category: 'ai_chat',
      operationId: 'op_double_tap_1',
      idempotencyKey: 'idem_key_same_99',
      succeeded: true
    })
  ]);

  const nonDuplicate = results.filter((r) => !r.duplicatePrevented);
  const duplicates = results.filter((r) => r.duplicatePrevented);
  assert.equal(nonDuplicate.length, 1);
  assert.equal(duplicates.length, 2);

  const after = await service.ensureInitializedUser('idem_user_27');
  const expectedCost = store.getCreditCosts().costs.ai_chat;
  assert.equal(after.credits.balances.ai_chat, startChatCredits - expectedCost);
});

test('Part 27: Privacy-conscious PerformanceTracker sanitizes route templates and exposes /api/v1/performance/summary', async () => {
  assert.equal(
    sanitizeRoutePath('/api/v1/support/tickets/tkt_abc123def/alice@example.com?secret=xyz'),
    '/api/v1/support/tickets/:id/:email'
  );

  const { server, baseUrl } = await startTestServer();
  try {
    await fetch(`${baseUrl}/health`);
    await fetch(`${baseUrl}/api/v1/localization/catalog`);

    const summaryRes = await fetch(`${baseUrl}/api/v1/performance/summary`);
    assert.equal(summaryRes.status, 200);
    const bodyText = await summaryRes.text();
    const parsed = JSON.parse(bodyText) as {
      success: boolean;
      performance: { totalRequests: number; p50Ms: number; p95Ms: number; topSlowRoutes: unknown[] };
    };
    assert.equal(parsed.success, true);
    assert(parsed.performance.totalRequests >= 2);
    assert(typeof parsed.performance.p50Ms === 'number');
    assert(typeof parsed.performance.p95Ms === 'number');
    assert(!bodyText.includes('test-key'));
    assert(!bodyText.includes('perf_tok'));
    assert(!bodyText.includes('perf27@example.com'));
  } finally {
    server.close();
  }
});
