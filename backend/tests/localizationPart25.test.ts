import assert from 'node:assert/strict';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import { InMemoryAdminStore } from '../src/services/admin.store.ts';
import { InMemoryLocalizationStore } from '../src/services/localization.store.ts';
import { LocalizationService } from '../src/services/localization.service.ts';
import { NotificationService } from '../src/services/notification.service.ts';
import { InMemoryNotificationStore } from '../src/services/notification.store.ts';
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

class StubLocalizedChatProvider extends BaseAIProvider {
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
  lastInput: ProviderChatInput | null = null;

  constructor() {
    super('test-key');
  }

  override isConfigured(): boolean {
    return true;
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    this.lastInput = input;
    return {
      text: `Reply(${input.responseLanguage || 'auto'}): ${input.userMessage}`,
      modelId: input.modelId || 'gemini-2.5-flash',
      providerId: 'gemini'
    };
  }
}

function createTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Part 25 Localization Test',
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
      paymentProviderEnabled: true,
      paymentProviderId: 'sandbox_pay',
      paymentProviderName: 'Sandbox Gateway',
      paymentProviderMode: 'sandbox_test',
      paymentWebhookSecret: 'webhook_secret_part25',
      paymentCheckoutBaseUrl: 'https://sandbox.example.com/pay',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    admin: {
      passcode: '',
      sessionSecret: 'part25_test_admin_secret_key_value',
      sessionTtlMinutes: 30,
      appVersion: '1.25.0',
      perplexityApiKey: ''
    },
    ...overrides
  };
}

const USERS: Record<string, AuthenticatedUser> = {
  user_tok: {
    uid: 'user_part25_1',
    email: 'learner@example.com',
    tier: 'free',
    isDevBypass: false
  },
  admin_tok: {
    uid: 'admin_owner',
    email: 'owner@example.com',
    tier: 'premium',
    isDevBypass: false,
    isAdmin: true
  }
};

async function startServer(envOverrides?: Partial<BackendEnvironment>) {
  const env = createTestEnv(envOverrides);
  const gemini = new StubLocalizedChatProvider();
  const adminStore = new InMemoryAdminStore(env, [gemini]);
  const subStore = new InMemorySubscriptionStore({ basicPriceBdt: 10, premiumPriceBdt: 20 });
  const localizationStore = new InMemoryLocalizationStore();
  const localizationService = new LocalizationService(localizationStore);
  const notificationStore = new InMemoryNotificationStore();
  const notificationService = new NotificationService(
    notificationStore,
    undefined,
    undefined,
    localizationService
  );
  const paymentAdapter = new MutablePaymentProviderAdapter(
    new HmacPaymentProviderAdapter({
      providerId: 'sandbox_pay',
      displayName: 'Sandbox Gateway',
      webhookSecret: 'webhook_secret_part25',
      checkoutBaseUrl: 'https://sandbox.example.com/pay',
      mode: 'sandbox_test'
    })
  );

  const app = createApp({
    env,
    providers: [gemini],
    adminStore,
    subscriptionStore: subStore,
    localizationService,
    notificationService,
    paymentProvider: paymentAdapter,
    tokenVerifier: async (token) => {
      const u = USERS[token];
      if (!u) throw new Error('Invalid token');
      return u;
    }
  });

  const server = await new Promise<Server>((resolve) => {
    const s = app.listen(0, () => resolve(s));
  });
  const addr = server.address();
  assert(addr && typeof addr === 'object');
  return {
    baseUrl: `http://127.0.0.1:${addr.port}`,
    gemini,
    localizationService,
    notificationService,
    close: () => new Promise<void>((resolve) => server.close(() => resolve()))
  };
}

test('PART 25: 22 initial packs catalog, lazy bundle fetch with alias normalization, fallback chain, and missing key telemetry', async () => {
  const ctx = await startServer();
  try {
    const catRes = await fetch(`${ctx.baseUrl}/api/v1/localization/catalog`);
    assert.equal(catRes.status, 200);
    const catJson = (await catRes.json()) as {
      fallbackLanguageCode: string;
      packs: Array<{ code: string; status: string; reviewed: boolean; isRtl: boolean }>;
    };
    assert.equal(catJson.fallbackLanguageCode, 'en');
    assert.equal(catJson.packs.length, 22);

    const reviewedCodes = catJson.packs.filter((p) => p.status === 'reviewed').map((p) => p.code);
    assert.deepEqual(reviewedCodes.sort(), ['bn', 'en']);

    const rtlCodes = catJson.packs.filter((p) => p.isRtl).map((p) => p.code).sort();
    assert.deepEqual(rtlCodes, ['ar', 'fa', 'ur']);

    // Fetch Simplified Chinese via zh-Hans alias -> zh-CN lazy bundle
    const zhRes = await fetch(`${ctx.baseUrl}/api/v1/localization/packs/zh-Hans`);
    assert.equal(zhRes.status, 200);
    const zhJson = (await zhRes.json()) as {
      pack: { code: string; status: string };
      fallbackChain: string[];
      resolvedTranslations: Record<string, string>;
    };
    assert.equal(zhJson.pack.code, 'zh-CN');
    assert.equal(zhJson.pack.status, 'partial');
    assert.ok(zhJson.fallbackChain.includes('en'));
    assert.ok(Object.keys(zhJson.resolvedTranslations).length > 5);

    // Client telemetry missing-key ingestion
    const missRes = await fetch(`${ctx.baseUrl}/api/v1/localization/missing-keys`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        source: 'android',
        entries: [{ key: 'settings.custom_banner', languageCode: 'fr', fallbackUsed: 'en' }]
      })
    });
    assert.equal(missRes.status, 202);
    const missJson = (await missRes.json()) as { recorded: number };
    assert.equal(missJson.recorded, 1);
  } finally {
    await ctx.close();
  }
});

test('PART 25: Unicode NFC localized help FAQ search and fallback reporting', async () => {
  const ctx = await startServer();
  try {
    // Bengali script query should find Bengali FAQ even without diacritic issues
    const bnRes = await fetch(
      `${ctx.baseUrl}/api/v1/localization/help?lang=bn&q=${encodeURIComponent('সাবস্ক্রিপশন')}`
    );
    assert.equal(bnRes.status, 200);
    const bnJson = (await bnRes.json()) as {
      language: string;
      articles: Array<{ id: string; isFallback: boolean; title: string }>;
    };
    assert.equal(bnJson.language, 'bn');
    assert.ok(bnJson.articles.length >= 1);

    // Accented Latin NFD decomposed query ("Sécurité" -> NFD) normalized via NFC
    const nfdQuery = 'Sécurité'.normalize('NFD');
    const frRes = await fetch(
      `${ctx.baseUrl}/api/v1/localization/help?lang=fr&q=${encodeURIComponent(nfdQuery)}`
    );
    assert.equal(frRes.status, 200);
    const frJson = (await frRes.json()) as {
      articles: Array<{ id: string; isFallback: boolean }>;
    };
    assert.ok(frJson.articles.length >= 1);
    assert.equal(frJson.articles[0].isFallback, true);
  } finally {
    await ctx.close();
  }
});

test('PART 25: Notifications resolve preferred language, dynamic localized packs, and fallback language', async () => {
  const ctx = await startServer();
  try {
    // 1. User prefers Bengali -> subscription expiry notification resolves reviewed Bengali copy
    await ctx.notificationService.updatePreferences('user_part25_1', {
      preferredLanguage: 'bn'
    });
    const bnDispatch = await ctx.notificationService.dispatchToUser({
      uid: 'user_part25_1',
      eventKey: 'test_sub_bn_1',
      category: 'subscription',
      localizedKey: 'subscription.expiring_soon',
      localizedParams: { planName: 'Basic', hoursRemaining: 48, expiresAt: '2026-12-10' },
      fallbackTitle: 'Subscription expiring soon',
      fallbackMessage: 'Your Basic plan expires in 48 hours.'
    });
    assert.ok(bnDispatch.notification);
    assert.equal(bnDispatch.notification.language, 'bn');
    assert.match(bnDispatch.notification.title, /সাবস্ক্রিপশন/);

    // 2. Admin customization via localization pack overrides takes precedence cleanly
    ctx.localizationService.updateTranslationKeys(
      'bn',
      {
        'notif.subscription_expiring.title': 'অ্যাডমিন বিজ্ঞপ্তি',
        'notif.subscription_expiring.message': 'আপনার {planName} প্ল্যান আর {daysLeft} দিন বাকি।'
      },
      true,
      { uid: 'admin_owner', tier: 'premium', isDevBypass: false, isAdmin: true }
    );
    const overrideDispatch = await ctx.notificationService.dispatchToUser({
      uid: 'user_part25_1',
      eventKey: 'test_sub_bn_override',
      category: 'subscription',
      localizedKey: 'subscription_expiring',
      localizedParams: { planName: 'Basic', daysLeft: 2 },
      fallbackTitle: 'Subscription expiring soon',
      fallbackMessage: 'Your Basic plan expires in 2 day(s).'
    });
    assert.ok(overrideDispatch.notification);
    assert.equal(overrideDispatch.notification.title, 'অ্যাডমিন বিজ্ঞপ্তি');
    assert.equal(overrideDispatch.notification.language, 'bn');

    // 3. Unsupported notification template falls back cleanly to configured global fallback language ('en')
    await ctx.notificationService.updatePreferences('user_part25_1', {
      preferredLanguage: 'ja'
    });
    const fbDispatch = await ctx.notificationService.dispatchToUser({
      uid: 'user_part25_1',
      eventKey: 'test_sub_ja_fallback',
      category: 'subscription',
      localizedKey: 'subscription.plan_changed',
      localizedParams: { planName: 'Premium' },
      fallbackTitle: 'Subscription Plan Updated',
      fallbackMessage: 'Your plan has been updated to Premium.'
    });
    assert.ok(fbDispatch.notification);
    assert.equal(fbDispatch.notification.language, 'en');
    assert.match(fbDispatch.notification.title, /Subscription/i);
  } finally {
    await ctx.close();
  }
});

test('PART 25: ChatService auto language detection & explicit override preserve original prompt', async () => {
  const ctx = await startServer();
  try {
    // 1. Auto-detect Bengali prompt without mutating prompt text
    const bnPrompt = 'বাংলাদেশে কৃত্রিম বুদ্ধিমত্তার ভবিষ্যৎ কী?';
    const autoRes = await fetch(`${ctx.baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        message: bnPrompt,
        responseLanguage: 'auto'
      })
    });
    assert.equal(autoRes.status, 200);
    const autoJson = (await autoRes.json()) as {
      detectedLanguage?: string;
      message: string;
    };
    assert.equal(autoJson.detectedLanguage, 'bn');
    assert.equal(ctx.gemini.lastInput?.userMessage, bnPrompt);

    // 2. Explicit reply language override keeps original English prompt unaltered
    const enPrompt = 'Explain vector databases briefly.';
    const arRes = await fetch(`${ctx.baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        message: enPrompt,
        responseLanguage: 'ar'
      })
    });
    const arJson = (await arRes.json()) as {
      detectedLanguage?: string;
    };
    assert.equal(arRes.status, 200);
    assert.equal(ctx.gemini.lastInput?.userMessage, enPrompt);
    assert.equal(arJson.detectedLanguage, 'ar');
    assert.match(ctx.gemini.lastInput?.systemPrompt ?? '', /Arabic/i);
  } finally {
    await ctx.close();
  }
});

test('PART 25: Admin RBAC blocks non-admins and enforces review-before-publish & fallback protection', async () => {
  const ctx = await startServer();
  try {
    // Non-admin blocked with 403
    const userOverview = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/overview`, {
      headers: { Authorization: 'Bearer user_tok' }
    });
    assert.equal(userOverview.status, 403);

    const userUpsert = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer user_tok',
        'X-Admin-Session': 'forged_token',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ code: 'nl', nativeName: 'Nederlands', englishName: 'Dutch' })
    });
    assert.ok(userUpsert.status === 401 || userUpsert.status === 403);

    // Admin bootstrap & session
    const bootRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/bootstrap`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin_tok',
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ passcode: 'OwnerPass25#Secure' })
    });
    assert.equal(bootRes.status, 201);
    const bootJson = (await bootRes.json()) as { session: { sessionToken: string } };
    const adminHeaders = {
      Authorization: 'Bearer admin_tok',
      'X-Admin-Session': bootJson.session.sessionToken,
      'Content-Type': 'application/json'
    };

    // Overview returns 22 packs
    const ovRes = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/overview`, {
      headers: adminHeaders
    });
    assert.equal(ovRes.status, 200);
    const ovJson = (await ovRes.json()) as {
      overview: { totalBaseKeys: number; reviewedPacksCount: number; packs: unknown[] };
    };
    assert.equal(ovJson.overview.packs.length, 22);
    assert.equal(ovJson.overview.reviewedPacksCount, 2);

    // Upsert Dutch pack -> initially partial/unreviewed -> cannot publish before review
    const upsertRes = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({
        code: 'nl',
        nativeName: 'Nederlands',
        englishName: 'Dutch',
        script: 'Latin',
        isRtl: false,
        translations: { 'nav.chat': 'Chat' }
      })
    });
    assert.equal(upsertRes.status, 200);

    const earlyPub = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs/nl/publish`, {
      method: 'POST',
      headers: adminHeaders
    });
    assert.equal(earlyPub.status, 400);

    // Update keys and mark reviewed -> publish succeeds
    const updateRes = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs/nl/keys`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({
        translations: { 'settings.title': 'Instellingen' },
        markReviewed: true
      })
    });
    assert.equal(updateRes.status, 200);

    const pubRes = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs/nl/publish`, {
      method: 'POST',
      headers: adminHeaders
    });
    assert.equal(pubRes.status, 200);
    const pubJson = (await pubRes.json()) as { pack: { published: boolean; reviewed: boolean } };
    assert.equal(pubJson.pack.published, true);
    assert.equal(pubJson.pack.reviewed, true);

    // Disabling 'nl' works and returns 403 when public fetches it; disabling 'en' fallback fails with 400
    const disableNl = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs/nl/status`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ enabled: false })
    });
    assert.equal(disableNl.status, 200);

    const publicDisabled = await fetch(`${ctx.baseUrl}/api/v1/localization/packs/nl`);
    assert.equal(publicDisabled.status, 403);

    const disableEn = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/packs/en/status`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ enabled: false })
    });
    assert.equal(disableEn.status, 400);

    // Updating global fallback language to bn succeeds
    const fbRes = await fetch(`${ctx.baseUrl}/api/v1/admin/localization/fallback`, {
      method: 'PATCH',
      headers: adminHeaders,
      body: JSON.stringify({ fallbackLanguageCode: 'bn' })
    });
    assert.equal(fbRes.status, 200);
  } finally {
    await ctx.close();
  }
});
