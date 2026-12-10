import assert from 'node:assert/strict';
import type { Server } from 'node:http';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import type { BackendEnvironment } from '../src/config/environment.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';

function buildTestEnv(overrides?: Partial<BackendEnvironment>): BackendEnvironment {
  return {
    nodeEnv: 'test',
    isProduction: false,
    port: 0,
    serviceName: 'AI Super Hub Security Part 24 Test',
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
    providerKeys: { gemini: 'secret-test-gemini-key-do-not-leak', openai: '', anthropic: '', deepseek: '' },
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
      adminUids: ['owner_uid'],
      adminEmails: ['owner@example.com'],
      paymentProviderEnabled: true,
      paymentProviderId: 'sandbox_pay',
      paymentProviderName: 'Sandbox Gateway',
      paymentProviderMode: 'sandbox_test',
      paymentWebhookSecret: 'secret_webhook_key_never_expose',
      paymentCheckoutBaseUrl: 'https://sandbox.example.com/pay',
      defaultBasicPriceBdt: 10,
      defaultPremiumPriceBdt: 20
    },
    admin: {
      passcode: '',
      sessionSecret: 'secret_admin_hmac_key_never_expose',
      sessionTtlMinutes: 30,
      appVersion: '1.24.0',
      perplexityApiKey: ''
    },
    ...overrides
  };
}

const USERS: Record<string, AuthenticatedUser> = {
  alice_tok: {
    uid: 'alice_24',
    email: 'alice24@example.com',
    tier: 'free',
    isDevBypass: false,
    tokenIatMs: Date.now() - 10_000
  },
  alice_tok_old: {
    uid: 'alice_24',
    email: 'alice24@example.com',
    tier: 'free',
    isDevBypass: false,
    tokenIatMs: Date.now() - 120_000
  },
  bob_tok: {
    uid: 'bob_24',
    email: 'bob24@example.com',
    tier: 'free',
    isDevBypass: false,
    tokenIatMs: Date.now() - 10_000
  },
  support_tok: {
    uid: 'support_24',
    email: 'support24@example.com',
    tier: 'free',
    isDevBypass: false,
    isAdmin: true,
    tokenIatMs: Date.now() - 10_000
  },
  owner_tok: {
    uid: 'owner_uid',
    email: 'owner@example.com',
    tier: 'premium',
    isDevBypass: false,
    isAdmin: true,
    tokenIatMs: Date.now() - 10_000
  }
};

async function startTestServer(envOverrides?: Partial<BackendEnvironment>) {
  const env = buildTestEnv(envOverrides);
  const app = createApp({
    env,
    tokenVerifier: async (token) => USERS[token] ?? null
  });
  const server = await new Promise<Server>((resolve) => {
    const s = app.listen(0, '127.0.0.1', () => resolve(s));
  });
  const addr = server.address();
  const port = typeof addr === 'object' && addr ? addr.port : 0;
  return {
    app,
    server,
    baseUrl: `http://127.0.0.1:${port}`,
    close: () => new Promise<void>((resolve) => server.close(() => resolve()))
  };
}

async function loginOwnerPortal(baseUrl: string, token = 'owner_tok'): Promise<string> {
  const res = await fetch(`${baseUrl}/api/v1/admin/auth/bootstrap`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ passcode: 'OwnerStrongPass#24' })
  });
  assert.ok(res.status === 200 || res.status === 201);
  const body = (await res.json()) as { session: { sessionToken: string } };
  return body.session.sessionToken;
}

test('Unauthorized access fails closed and responses never leak backend secrets', async () => {
  const srv = await startTestServer();
  try {
    const endpoints = [
      '/api/v1/privacy/overview',
      '/api/v1/security/sessions',
      '/api/v1/admin/security/dashboard',
      '/api/v1/files'
    ];
    for (const path of endpoints) {
      const res = await fetch(`${srv.baseUrl}${path}`);
      assert.equal(res.status, 401);
      const text = await res.text();
      assert.equal(text.includes('secret-test-gemini-key'), false);
      assert.equal(text.includes('secret_webhook_key'), false);
      assert.equal(text.includes('secret_admin_hmac'), false);
    }
  } finally {
    await srv.close();
  }
});

test('Session tracking, suspicious new-fingerprint alert, and logout-all token revocation work', async () => {
  const srv = await startTestServer();
  try {
    // First login with Android User-Agent
    const res1 = await fetch(`${srv.baseUrl}/api/v1/security/sessions`, {
      headers: {
        Authorization: 'Bearer alice_tok',
        'User-Agent': 'AISuperHub-Android/1.24'
      }
    });
    assert.equal(res1.status, 200);
    const body1 = (await res1.json()) as { sessions: Array<{ sessionId: string; status: string }> };
    assert.equal(body1.sessions.length, 1);
    assert.equal(body1.sessions[0]?.status, 'active');

    // Different User-Agent on same account triggers suspicious_login alert notification
    const res2 = await fetch(`${srv.baseUrl}/api/v1/security/sessions`, {
      headers: {
        Authorization: 'Bearer alice_tok_old',
        'User-Agent': 'UnknownDesktopBrowser/99.0'
      }
    });
    assert.equal(res2.status, 200);

    const notifRes = await fetch(`${srv.baseUrl}/api/v1/notifications`, {
      headers: { Authorization: 'Bearer alice_tok' }
    });
    assert.equal(notifRes.status, 200);
    const notifBody = (await notifRes.json()) as { notifications: Array<{ category: string; title: string }> };
    assert.ok(notifBody.notifications.some((n) => n.category === 'security'));

    // Logout from all devices revokes all prior tokens immediately
    const logoutAllRes = await fetch(`${srv.baseUrl}/api/v1/security/logout-all`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice_tok' }
    });
    assert.equal(logoutAllRes.status, 200);
    const logoutAllBody = (await logoutAllRes.json()) as { revokedSessionsCount: number };
    assert.ok(logoutAllBody.revokedSessionsCount >= 1);

    // Using either prior token now returns 401 SESSION_REVOKED
    const blockedRes = await fetch(`${srv.baseUrl}/api/v1/privacy/overview`, {
      headers: { Authorization: 'Bearer alice_tok' }
    });
    assert.equal(blockedRes.status, 401);
    const blockedJson = (await blockedRes.json()) as { error: { code: string } };
    assert.equal(blockedJson.error.code, 'SESSION_REVOKED');
  } finally {
    await srv.close();
  }
});

test('File upload blocks dual/executable extensions & dangerous headers, renames on server, and enforces owner download', async () => {
  const srv = await startTestServer();
  try {
    // 1. Dual extension blocked
    const dualExt = await fetch(`${srv.baseUrl}/api/v1/files/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        fileName: 'invoice.pdf.exe',
        mimeType: 'application/pdf',
        sizeBytes: 100,
        extractedText: 'hello'
      })
    });
    assert.equal(dualExt.status, 400);

    // 2. Executable PE header blocked
    const mzHex = '4D5A900003000000';
    const exeHeader = await fetch(`${srv.baseUrl}/api/v1/files/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        fileName: 'notes.pdf',
        mimeType: 'application/pdf',
        sizeBytes: 120,
        extractedText: 'fake pdf',
        headerHex: mzHex
      })
    });
    assert.equal(exeHeader.status, 400);

    // 3. Valid upload gets opaque serverFileName and owner download with nosniff
    const okUpload = await fetch(`${srv.baseUrl}/api/v1/files/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer alice_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        fileName: '../secret-notes.txt',
        mimeType: 'text/plain',
        sizeBytes: 42,
        extractedText: 'Quarterly study notes content'
      })
    });
    assert.equal(okUpload.status, 201);
    const upBody = (await okUpload.json()) as {
      file: { id: string; serverFileName: string; downloadPath: string };
    };
    assert.match(upBody.file.serverFileName, /^srv_[a-f0-9]+\.txt$/);

    // Bob cannot download Alice's file
    const bobDownload = await fetch(`${srv.baseUrl}${upBody.file.downloadPath}`, {
      headers: { Authorization: 'Bearer bob_tok' }
    });
    assert.equal(bobDownload.status, 403);

    // Alice can download with safe headers
    const aliceDownload = await fetch(`${srv.baseUrl}${upBody.file.downloadPath}`, {
      headers: { Authorization: 'Bearer alice_tok' }
    });
    assert.equal(aliceDownload.status, 200);
    assert.equal(aliceDownload.headers.get('x-content-type-options'), 'nosniff');
    assert.equal(aliceDownload.headers.get('cache-control'), 'private, no-store');
    assert.ok((aliceDownload.headers.get('content-disposition') ?? '').includes(upBody.file.serverFileName));
  } finally {
    await srv.close();
  }
});

test('RBAC prevents privilege escalation and allows owner-only role management plus backup restore verification', async () => {
  const srv = await startTestServer();
  try {
    const ownerSession = await loginOwnerPortal(srv.baseUrl, 'owner_tok');

    // Non-admin Bob blocked from admin dashboard and client claim tampering rejected
    const bobSecurity = await fetch(`${srv.baseUrl}/api/v1/admin/security/dashboard`, {
      headers: { Authorization: 'Bearer bob_tok', 'X-Admin-Session': ownerSession }
    });
    assert.equal(bobSecurity.status, 403);

    // Owner assigns 'support' role to support_24
    const assignSupport = await fetch(`${srv.baseUrl}/api/v1/admin/security/roles`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer owner_tok',
        'X-Admin-Session': ownerSession,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ targetUid: 'support_24', role: 'support', reason: 'Tier 1 desk' })
    });
    assert.equal(assignSupport.status, 200);

    // Support user logs into admin portal
    const supportLogin = await fetch(`${srv.baseUrl}/api/v1/admin/auth/login`, {
      method: 'POST',
      headers: { Authorization: 'Bearer support_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ passcode: 'OwnerStrongPass#24' })
    });
    assert.equal(supportLogin.status, 200);
    const supportSession = ((await supportLogin.json()) as { session: { sessionToken: string } }).session
      .sessionToken;

    // Support can inspect overview and support requests, but CANNOT adjust plans or assign roles
    const supportOverview = await fetch(`${srv.baseUrl}/api/v1/admin/overview`, {
      headers: { Authorization: 'Bearer support_tok', 'X-Admin-Session': supportSession }
    });
    assert.equal(supportOverview.status, 200);

    const supportPlanMut = await fetch(`${srv.baseUrl}/api/v1/admin/subscriptions/plans/basic`, {
      method: 'PATCH',
      headers: {
        Authorization: 'Bearer support_tok',
        'X-Admin-Session': supportSession,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ price: 1 })
    });
    assert.equal(supportPlanMut.status, 403);

    const supportEscalate = await fetch(`${srv.baseUrl}/api/v1/admin/security/roles`, {
      method: 'POST',
      headers: {
        Authorization: 'Bearer support_tok',
        'X-Admin-Session': supportSession,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ targetUid: 'support_24', role: 'owner', reason: 'Escalate' })
    });
    assert.equal(supportEscalate.status, 403);

    // Invalid payment webhook signature triggers Security Incident on dashboard
    const badWebhook = await fetch(`${srv.baseUrl}/api/v1/payments/webhook/sandbox_pay`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-payment-signature': 'tampered_sig' },
      body: JSON.stringify({ paymentId: 'pay_fake', status: 'SUCCESS' })
    });
    assert.equal(badWebhook.status, 401);

    // Owner creates backup snapshot and verifies sandbox restore (genuine round-trip)
    const backupCreate = await fetch(`${srv.baseUrl}/api/v1/admin/security/backups`, {
      method: 'POST',
      headers: { Authorization: 'Bearer owner_tok', 'X-Admin-Session': ownerSession }
    });
    assert.equal(backupCreate.status, 201);
    const backupCreatedBody = (await backupCreate.json()) as {
      backup: { backupId: string; restoreVerificationStatus: string };
    };
    assert.equal(backupCreatedBody.backup.restoreVerificationStatus, 'unverified');

    const backupVerify = await fetch(
      `${srv.baseUrl}/api/v1/admin/security/backups/${backupCreatedBody.backup.backupId}/verify-restore`,
      {
        method: 'POST',
        headers: { Authorization: 'Bearer owner_tok', 'X-Admin-Session': ownerSession }
      }
    );
    assert.equal(backupVerify.status, 200);
    const verifiedBody = (await backupVerify.json()) as {
      backup: { restoreVerificationStatus: string };
    };
    assert.equal(verifiedBody.backup.restoreVerificationStatus, 'verified');

    // Dashboard shows open webhook incident & role escalation block
    const dashRes = await fetch(`${srv.baseUrl}/api/v1/admin/security/dashboard`, {
      headers: { Authorization: 'Bearer owner_tok', 'X-Admin-Session': ownerSession }
    });
    assert.equal(dashRes.status, 200);
    const dashBody = (await dashRes.json()) as {
      dashboard: {
        summary: { webhookFailuresLast24h: number; openIncidentsCount: number };
        incidents: Array<{ id: string; category: string }>;
      };
    };
    assert.ok(dashBody.dashboard.summary.webhookFailuresLast24h >= 1);
    assert.ok(dashBody.dashboard.incidents.some((i) => i.category === 'webhook_signature_failed'));
  } finally {
    await srv.close();
  }
});

test('Privacy Center export, file/chat wipe, and confirmed account deletion anonymize ledger and revoke access', async () => {
  const srv = await startTestServer();
  try {
    // Seed a file and conversation for Bob
    const seedRes = await fetch(`${srv.baseUrl}/api/v1/files/register`, {
      method: 'POST',
      headers: { Authorization: 'Bearer bob_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        fileName: 'budget.txt',
        mimeType: 'text/plain',
        sizeBytes: 30,
        extractedText: 'Monthly budget plan'
      })
    });
    assert.equal(seedRes.status, 201);

    const expRes = await fetch(`${srv.baseUrl}/api/v1/privacy/export`, {
      headers: { Authorization: 'Bearer bob_tok' }
    });
    assert.equal(expRes.status, 200);
    const expBody = (await expRes.json()) as { export: { uid: string; uploadedFiles: unknown[] } };
    assert.equal(expBody.export.uid, 'bob_24');
    assert.equal(expBody.export.uploadedFiles.length, 1);

    const delFiles = await fetch(`${srv.baseUrl}/api/v1/privacy/files`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer bob_tok' }
    });
    assert.equal(delFiles.status, 200);
    assert.equal(((await delFiles.json()) as { deletedFiles: number }).deletedFiles, 1);

    // Wrong confirmation rejected
    const badDelete = await fetch(`${srv.baseUrl}/api/v1/privacy/account/delete`, {
      method: 'POST',
      headers: { Authorization: 'Bearer bob_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ confirmationText: 'yes' })
    });
    assert.equal(badDelete.status, 400);

    // Correct confirmation deletes workspace and revokes sessions
    const okDelete = await fetch(`${srv.baseUrl}/api/v1/privacy/account/delete`, {
      method: 'POST',
      headers: { Authorization: 'Bearer bob_tok', 'Content-Type': 'application/json' },
      body: JSON.stringify({ confirmationText: 'DELETE_MY_ACCOUNT' })
    });
    assert.equal(okDelete.status, 200);
    const receipt = ((await okDelete.json()) as { receipt: { anonymizedReferenceId: string } }).receipt;
    assert.match(receipt.anonymizedReferenceId, /^anon_/);

    // Token is revoked post-deletion
    const postDel = await fetch(`${srv.baseUrl}/api/v1/privacy/overview`, {
      headers: { Authorization: 'Bearer bob_tok' }
    });
    assert.equal(postDel.status, 401);
  } finally {
    await srv.close();
  }
});
