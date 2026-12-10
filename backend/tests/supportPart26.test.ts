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
import { InMemorySupportStore } from '../src/services/support.store.ts';
import type {
  AuthenticatedUser,
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';

class StubSupportAiProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'Google Gemini';
  readonly capabilities: ProviderCapability[] = ['CHAT', 'FAST'];
  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Fast help model',
      categoryId: 'fast',
      capabilities: ['CHAT', 'FAST'],
      supportsStreaming: false
    }
  ];

  constructor() {
    super('test-support-key');
  }

  override isConfigured(): boolean {
    return true;
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    return {
      text: `Automated AI Guide (${input.responseLanguage || 'en'}): Use Settings -> Subscription to inspect plans and credit rules.`,
      modelId: 'gemini-2.5-flash',
      providerId: 'gemini'
    };
  }
}

function createTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Part 26 Support Test',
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
      paymentWebhookSecret: 'webhook_secret_part26',
      paymentCheckoutBaseUrl: 'https://sandbox.example.com/pay',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    admin: {
      passcode: '',
      sessionSecret: 'part26_test_admin_secret_key_value',
      sessionTtlMinutes: 30,
      appVersion: '1.26.0',
      perplexityApiKey: ''
    },
    ...overrides
  };
}

const USERS: Record<string, AuthenticatedUser> = {
  user_a_tok: {
    uid: 'user_a_26',
    email: 'user.a@example.com',
    tier: 'free',
    isDevBypass: false
  },
  user_b_tok: {
    uid: 'user_b_26',
    email: 'user.b@example.com',
    tier: 'basic',
    isDevBypass: false
  },
  staff_tok: {
    uid: 'staff_support_26',
    email: 'agent@example.com',
    tier: 'premium',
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
  const gemini = new StubSupportAiProvider();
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
  const supportStore = new InMemorySupportStore();
  const paymentAdapter = new MutablePaymentProviderAdapter(
    new HmacPaymentProviderAdapter({
      providerId: 'sandbox_pay',
      displayName: 'Sandbox Gateway',
      webhookSecret: 'webhook_secret_part26',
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
    supportStore,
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
    supportStore,
    adminStore,
    close: () => new Promise<void>((resolve) => server.close(() => resolve()))
  };
}

async function bootstrapOwnerSession(baseUrl: string): Promise<string> {
  const res = await fetch(`${baseUrl}/api/v1/admin/auth/bootstrap`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: 'Bearer admin_tok'
    },
    body: JSON.stringify({ passcode: 'OwnerPass26#' })
  });
  assert.equal(res.status, 201);
  const json = (await res.json()) as { session: { sessionToken: string } };
  return json.session.sessionToken;
}

const VALID_PNG_BASE64 = Buffer.from([
  0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
  0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52
]).toString('base64');

const FAKE_EXE_BASE64 = Buffer.from('MZ\x90\x00binary-executable', 'utf8').toString('base64');

test('PART 26: 16-category Help Center, NFC multilingual search, fallback indicator, and honest channel status', async () => {
  const ctx = await startServer();
  try {
    const enRes = await fetch(`${ctx.baseUrl}/api/v1/support/help-center?lang=en`);
    assert.equal(enRes.status, 200);
    const enJson = (await enRes.json()) as {
      language: string;
      isFallbackLanguage: boolean;
      categories: Array<{ id: string; title: string }>;
      articles: Array<{ id: string; category: string; title: string }>;
      channelStatus: {
        humanSupportConfigured: boolean;
        configuredResponseSlaText: string | null;
        honestStatusNote: string;
      };
    };
    assert.equal(enJson.language, 'en');
    assert.equal(enJson.isFallbackLanguage, false);
    assert.equal(enJson.categories.length, 16);
    assert.ok(enJson.articles.length >= 16);
    assert.equal(enJson.channelStatus.configuredResponseSlaText, null);
    assert.match(enJson.channelStatus.honestStatusNote, /no automated response-time SLA/i);

    const bnRes = await fetch(`${ctx.baseUrl}/api/v1/support/help-center?lang=bn&q=ক্রেডিট`);
    assert.equal(bnRes.status, 200);
    const bnJson = (await bnRes.json()) as {
      isFallbackLanguage: boolean;
      articles: Array<{ id: string; category: string }>;
    };
    assert.equal(bnJson.isFallbackLanguage, false);
    assert.ok(bnJson.articles.some((a) => a.category === 'payment_credit'));

    const esRes = await fetch(`${ctx.baseUrl}/api/v1/support/help-center?lang=es`);
    assert.equal(esRes.status, 200);
    const esJson = (await esRes.json()) as { isFallbackLanguage: boolean };
    assert.equal(esJson.isFallbackLanguage, true);
  } finally {
    await ctx.close();
  }
});

test('PART 26: Ticket lifecycle, strict cross-user ownership isolation, attachment magic-byte guard, and read receipts', async () => {
  const ctx = await startServer();
  try {
    const adminToken = await bootstrapOwnerSession(ctx.baseUrl);

    // Block dangerous executable / polyglot attachment
    const badAttachRes = await fetch(`${ctx.baseUrl}/api/v1/support/tickets`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        subject: 'Upload test',
        category: 'file_analysis',
        description: 'Trying to upload disguised file',
        attachments: [
          {
            fileName: 'exploit.png.exe',
            mimeType: 'image/png',
            contentBase64: FAKE_EXE_BASE64
          }
        ]
      })
    });
    assert.equal(badAttachRes.status, 400);

    // Also reject path-traversal attachment filename
    const traversalRes = await fetch(`${ctx.baseUrl}/api/v1/support/tickets`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        subject: 'Path traversal check',
        category: 'file_analysis',
        description: 'Testing path traversal guard.',
        attachments: [
          {
            fileName: '../screenshot.png',
            mimeType: 'image/png',
            contentBase64: VALID_PNG_BASE64
          }
        ]
      })
    });
    assert.equal(traversalRes.status, 400);

    // Create ticket with valid PNG magic-byte screenshot
    const createRes = await fetch(`${ctx.baseUrl}/api/v1/support/tickets`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        subject: 'Image studio job stalled',
        category: 'image_studio',
        description: 'My generated PNG failed with error.',
        priority: 'high',
        escalate: true,
        escalationReason: 'account_security_incident',
        languageCode: 'en',
        attachments: [
          {
            fileName: 'screenshot.png',
            mimeType: 'image/png',
            contentBase64: VALID_PNG_BASE64
          }
        ]
      })
    });
    assert.equal(createRes.status, 201);
    const createJson = (await createRes.json()) as {
      ticket: { ticketId: string; priority: string; escalated: boolean; status: string };
      messages: Array<{ attachments: Array<{ attachmentId: string; originalName: string }> }>;
    };
    const ticketId = createJson.ticket.ticketId;
    const attachmentId = createJson.messages[0].attachments[0].attachmentId;
    assert.equal(createJson.ticket.priority, 'urgent'); // auto-escalated security incident
    assert.equal(createJson.ticket.escalated, true);
    assert.equal(createJson.ticket.status, 'open');
    assert.equal(createJson.messages[0].attachments[0].originalName, 'screenshot.png');

    // Cross-user isolation: User B cannot view User A ticket or attachment
    const forbiddenTicket = await fetch(`${ctx.baseUrl}/api/v1/support/tickets/${ticketId}`, {
      headers: { Authorization: 'Bearer user_b_tok' }
    });
    assert.equal(forbiddenTicket.status, 403);

    const forbiddenMsg = await fetch(`${ctx.baseUrl}/api/v1/support/tickets/${ticketId}/messages`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_b_tok'
      },
      body: JSON.stringify({ body: 'Snooping reply' })
    });
    assert.equal(forbiddenMsg.status, 403);

    const forbiddenAtt = await fetch(`${ctx.baseUrl}/api/v1/support/attachments/${attachmentId}`, {
      headers: { Authorization: 'Bearer user_b_tok' }
    });
    assert.equal(forbiddenAtt.status, 403);

    // Owner downloads attachment cleanly with nosniff
    const okAtt = await fetch(`${ctx.baseUrl}/api/v1/support/attachments/${attachmentId}`, {
      headers: { Authorization: 'Bearer user_a_tok' }
    });
    assert.equal(okAtt.status, 200);
    assert.equal(okAtt.headers.get('x-content-type-options'), 'nosniff');

    // Non-admin user blocked from Admin Support Queue
    const blockedQueue = await fetch(`${ctx.baseUrl}/api/v1/admin/support/tickets`, {
      headers: { Authorization: 'Bearer user_b_tok' }
    });
    assert.equal(blockedQueue.status, 403);

    // Admin assigns, adds internal note, and replies
    const assignRes = await fetch(`${ctx.baseUrl}/api/v1/admin/support/tickets/${ticketId}/assign`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': adminToken
      },
      body: JSON.stringify({})
    });
    assert.equal(assignRes.status, 200);

    const noteRes = await fetch(`${ctx.baseUrl}/api/v1/admin/support/tickets/${ticketId}/notes`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': adminToken
      },
      body: JSON.stringify({ note: 'Internal triage: checked account audit logs, clean.' })
    });
    assert.equal(noteRes.status, 201);

    // Staff opens admin ticket detail -> marks user messages readByStaffAt & exposes internalNotes
    const adminGetRes = await fetch(`${ctx.baseUrl}/api/v1/admin/support/tickets/${ticketId}`, {
      headers: {
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': adminToken
      }
    });
    assert.equal(adminGetRes.status, 200);

    const replyRes = await fetch(`${ctx.baseUrl}/api/v1/admin/support/tickets/${ticketId}/reply`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': adminToken
      },
      body: JSON.stringify({
        message: 'We reviewed your incident and secured your session.',
        nextStatus: 'waiting_for_user'
      })
    });
    assert.equal(replyRes.status, 200);
    const adminDetailJson = (await replyRes.json()) as {
      ticket: { status: string };
      internalNotes: Array<{ body: string }>;
      messages: Array<{ senderType: string; readByStaffAt: string | null }>;
    };
    assert.equal(adminDetailJson.ticket.status, 'waiting_for_user');
    assert.equal(adminDetailJson.internalNotes.length, 1);
    assert.ok(adminDetailJson.messages[0].readByStaffAt !== null);

    // End user opens detail -> readByUserAt populated AND internalNotes NEVER exposed
    const userDetailRes = await fetch(`${ctx.baseUrl}/api/v1/support/tickets/${ticketId}`, {
      headers: { Authorization: 'Bearer user_a_tok' }
    });
    assert.equal(userDetailRes.status, 200);
    const userDetailJson = (await userDetailRes.json()) as Record<string, unknown> & {
      messages: Array<{ senderType: string; readByUserAt: string | null }>;
    };
    assert.equal('internalNotes' in userDetailJson, false);
    const staffMsg = userDetailJson.messages.find((m) => m.senderType === 'support_staff');
    assert.ok(staffMsg && staffMsg.readByUserAt !== null);
  } finally {
    await ctx.close();
  }
});

test('PART 26: AI Support Assistant clear automation disclosure, Bug Reports diagnostic consent & scrubbing, and Feedback duplicate guard', async () => {
  const ctx = await startServer();
  try {
    // AI Assistant question recommending escalation on payment dispute
    const aiRes = await fetch(`${ctx.baseUrl}/api/v1/support/assistant`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        question: 'My payment failed and credits are missing, please talk to human agent.',
        languageCode: 'en'
      })
    });
    assert.equal(aiRes.status, 200);
    const aiJson = (await aiRes.json()) as {
      assistant: {
        isAutomatedAi: boolean;
        automatedLabel: string;
        escalationRecommended: boolean;
        suggestedEscalationReason: string | null;
        disclaimer: string;
      };
    };
    assert.equal(aiJson.assistant.isAutomatedAi, true);
    assert.match(aiJson.assistant.automatedLabel, /Automated AI Support/i);
    assert.equal(aiJson.assistant.escalationRecommended, true);
    assert.equal(aiJson.assistant.suggestedEscalationReason, 'verified_payment_dispute');
    assert.match(aiJson.assistant.disclaimer, /cannot confirm payments/i);

    // Bug report WITHOUT diagnostic consent and WITH sensitive credentials in description
    const bugNoConsentRes = await fetch(`${ctx.baseUrl}/api/v1/support/bug-reports`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        category: 'ai_response_error',
        title: 'AI error with token',
        description: 'Header had Bearer eyJabcdefgh1234567890 and key sk-secretTokenValue999999 failed.',
        userConsentDiagnostics: false,
        diagnostics: {
          appVersion: '1.26.0',
          deviceOs: 'Android 16',
          routeOrFeature: 'ai_chat',
          errorCode: 'ERR_500',
          languageCode: 'en'
        }
      })
    });
    assert.equal(bugNoConsentRes.status, 201);
    const bugNoConsentJson = (await bugNoConsentRes.json()) as {
      report: {
        diagnostics: unknown;
        description: string;
        sensitiveDataStrippedCount: number;
      };
    };
    assert.equal(bugNoConsentJson.report.diagnostics, null);
    assert.ok(bugNoConsentJson.report.sensitiveDataStrippedCount >= 2);
    assert.equal(bugNoConsentJson.report.description.includes('sk-secretTokenValue999999'), false);
    assert.match(bugNoConsentJson.report.description, /REDACTED/);

    // Bug report WITH explicit diagnostic consent
    const bugWithConsentRes = await fetch(`${ctx.baseUrl}/api/v1/support/bug-reports`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        category: 'app_crash',
        title: 'Crash on export',
        description: 'Crashed after exporting video.',
        userConsentDiagnostics: true,
        diagnostics: {
          appVersion: '1.26.0',
          deviceOs: 'Android 16',
          routeOrFeature: 'video_export',
          errorCode: 'OOM',
          languageCode: 'en'
        },
        createTicket: true
      })
    });
    assert.equal(bugWithConsentRes.status, 201);
    const bugWithConsentJson = (await bugWithConsentRes.json()) as {
      report: { diagnostics: { routeOrFeature: string } | null; linkedTicketId: string | null };
      linkedTicket: { ticketId: string } | null;
    };
    assert.equal(bugWithConsentJson.report.diagnostics?.routeOrFeature, 'video_export');
    assert.ok(bugWithConsentJson.linkedTicket?.ticketId);

    // Feedback duplicate rejection
    const fbBody = JSON.stringify({
      feedbackType: 'studio_rating',
      rating: 5,
      studioId: 'image_studio',
      comment: 'Great editing quality!',
      languageCode: 'en'
    });
    const fb1 = await fetch(`${ctx.baseUrl}/api/v1/support/feedback`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer user_a_tok' },
      body: fbBody
    });
    assert.equal(fb1.status, 201);

    const fbDup = await fetch(`${ctx.baseUrl}/api/v1/support/feedback`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer user_a_tok' },
      body: fbBody
    });
    assert.equal(fbDup.status, 409);
  } finally {
    await ctx.close();
  }
});

test('PART 26: Staff RBAC support role, notification delivery, attachment retention purge, Privacy export & account deletion anonymization', async () => {
  const ctx = await startServer();
  try {
    const adminToken = await bootstrapOwnerSession(ctx.baseUrl);

    // Owner assigns `support` RBAC role to staff_support_26
    const roleRes = await fetch(`${ctx.baseUrl}/api/v1/admin/security/roles`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer admin_tok',
        'X-Admin-Session': adminToken
      },
      body: JSON.stringify({
        targetUid: 'staff_support_26',
        role: 'support',
        reason: 'Assign dedicated Part 26 support staff'
      })
    });
    assert.equal(roleRes.status, 200);

    // Staff user unlocks admin session & queries /api/v1/admin/support/overview
    const staffLoginRes = await fetch(`${ctx.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer staff_tok'
      },
      body: JSON.stringify({ passcode: 'OwnerPass26#' })
    });
    assert.equal(staffLoginRes.status, 200);
    const staffSession = ((await staffLoginRes.json()) as { session: { sessionToken: string } }).session.sessionToken;

    const staffOv = await fetch(`${ctx.baseUrl}/api/v1/admin/support/overview`, {
      headers: {
        Authorization: 'Bearer staff_tok',
        'X-Admin-Session': staffSession
      }
    });
    assert.equal(staffOv.status, 200);

    // User A creates ticket + attachment + expires attachment for purge test
    const tRes = await fetch(`${ctx.baseUrl}/api/v1/support/tickets`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({
        subject: 'Account deletion & export check',
        category: 'privacy_security',
        description: 'Testing privacy export & deletion.',
        attachments: [
          {
            fileName: 'evidence.png',
            mimeType: 'image/png',
            contentBase64: VALID_PNG_BASE64
          }
        ]
      })
    });
    assert.equal(tRes.status, 201);
    const tJson = (await tRes.json()) as {
      ticket: { ticketId: string };
      messages: Array<{ attachments: Array<{ attachmentId: string }> }>;
    };
    const ticketId = tJson.ticket.ticketId;

    // Verify Part 23 support.ticket_created notification arrived cleanly
    const notifRes = await fetch(`${ctx.baseUrl}/api/v1/notifications`, {
      headers: { Authorization: 'Bearer user_a_tok' }
    });
    assert.equal(notifRes.status, 200);
    const notifJson = (await notifRes.json()) as {
      notifications: Array<{ eventKey: string; resourceId?: string | null }>;
    };
    assert.ok(
      notifJson.notifications.some(
        (n) => n.eventKey.startsWith('support_ticket_created:') && n.resourceId === ticketId
      )
    );

    // Expire attachment manually on store & verify retention purge removes it
    const attId = tJson.messages[0].attachments[0].attachmentId;
    const rawAtt = ctx.supportStore.getAttachment(attId);
    assert.ok(rawAtt);
    ctx.supportStore.saveAttachment({
      ...rawAtt,
      expiresAt: '2020-01-01T00:00:00.000Z'
    });

    const purgeRes = await fetch(`${ctx.baseUrl}/api/v1/admin/support/retention/purge`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer staff_tok',
        'X-Admin-Session': staffSession
      },
      body: JSON.stringify({})
    });
    assert.equal(purgeRes.status, 200);
    const purgeJson = (await purgeRes.json()) as { purgedCount: number };
    assert.equal(purgeJson.purgedCount, 1);

    // Privacy Center Data Export includes user support data & excludes staff notes
    const exportRes = await fetch(`${ctx.baseUrl}/api/v1/privacy/export`, {
      method: 'GET',
      headers: { Authorization: 'Bearer user_a_tok' }
    });
    assert.equal(exportRes.status, 200);
    const exportJson = (await exportRes.json()) as {
      export: {
        supportData?: {
          tickets: Array<{ ticket: { ticketId: string } }>;
          bugReports: unknown[];
          feedback: unknown[];
        };
      };
    };
    assert.ok(exportJson.export.supportData?.tickets.some((t) => t.ticket.ticketId === ticketId));

    // Privacy Center Account Deletion deletes/anonymizes user support data
    const delRes = await fetch(`${ctx.baseUrl}/api/v1/privacy/account/delete`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user_a_tok'
      },
      body: JSON.stringify({ confirmationText: 'DELETE_MY_ACCOUNT' })
    });
    assert.equal(delRes.status, 200);
    const delJson = (await delRes.json()) as {
      receipt: { anonymizedSupportTickets: number };
    };
    assert.ok(delJson.receipt.anonymizedSupportTickets >= 1);
    assert.equal(ctx.supportStore.listTickets('user_a_26').length, 0);
  } finally {
    await ctx.close();
  }
});
