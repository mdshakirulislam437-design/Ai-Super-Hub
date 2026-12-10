import assert from 'node:assert/strict';
import http from 'node:http';
import test from 'node:test';
import type { AddressInfo } from 'node:net';
import { createLocalJWKSet, exportJWK, generateKeyPair, jwtVerify, SignJWT } from 'jose';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { PROVIDER_NOT_CONFIGURED_MESSAGE } from '../src/providers/AIProvider.interface.ts';
import { ClaudeProvider } from '../src/providers/ClaudeProvider.ts';
import { DeepSeekProvider } from '../src/providers/DeepSeekProvider.ts';
import { GeminiProvider } from '../src/providers/GeminiProvider.ts';
import { OpenAICompatibleProvider } from '../src/providers/OpenAICompatibleProvider.ts';
import { OpenAIProvider } from '../src/providers/OpenAIProvider.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';

function buildTestEnv(overrides: Partial<BackendEnvironment> = {}): BackendEnvironment {
  const base = loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    MAX_MESSAGE_LENGTH: '200',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX_REQUESTS: '30',
    LIMIT_FREE_DAILY: '5'
  });
  return { ...base, ...overrides };
}

const mockValidVerifier: TokenVerifier = async (token: string): Promise<AuthenticatedUser> => {
  if (token === 'valid-free-token') {
    return { uid: 'user-1', email: 'test@example.com', tier: 'free', isDevBypass: false };
  }
  if (token === 'valid-monthly-token') {
    return { uid: 'user-2', email: 'pro@example.com', tier: 'premium_monthly', isDevBypass: false };
  }
  if (token === 'expired-token') {
    throw new AppHttpError(401, 'TOKEN_EXPIRED', 'Authentication token has expired.');
  }
  throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid authentication token.');
};

async function withServer(
  app: ReturnType<typeof createApp>,
  fn: (baseUrl: string) => Promise<void>
): Promise<void> {
  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', () => resolve()));
  const address = server.address() as AddressInfo;
  const baseUrl = `http://127.0.0.1:${address.port}`;
  try {
    await fn(baseUrl);
  } finally {
    await new Promise<void>((resolve, reject) =>
      server.close((err) => (err ? reject(err) : resolve()))
    );
  }
}

test('GET /health returns ok status and exposes no secrets', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    const res = await fetch(`${baseUrl}/health`);
    assert.equal(res.status, 200);
    const json = (await res.json()) as Record<string, unknown>;
    assert.equal(json.status, 'ok');
    assert.equal(json.service, 'AI Super Hub Backend');
    assert.equal(typeof json.timestamp, 'string');
    assert.ok(!JSON.stringify(json).includes('API_KEY'));
  });
});

test('GET /api/v1/providers reports unconfigured providers cleanly without inventing credentials', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    const res = await fetch(`${baseUrl}/api/v1/providers`);
    assert.equal(res.status, 200);
    const json = (await res.json()) as {
      success: boolean;
      providers: Array<{
        providerId: string;
        available: boolean;
        configurationStatus: string;
        models: unknown[];
      }>;
    };
    assert.equal(json.success, true);
    assert.equal(json.providers.length, 4);
    for (const p of json.providers) {
      assert.equal(p.available, false);
      assert.equal(p.configurationStatus, PROVIDER_NOT_CONFIGURED_MESSAGE);
      assert.equal(p.models.length, 0);
    }
  });
});

test('POST /api/v1/chat enforces authentication and distinguishes expired/invalid tokens', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    // Missing auth header
    const noAuth = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: 'Hello' })
    });
    assert.equal(noAuth.status, 401);
    const noAuthBody = (await noAuth.json()) as { success: boolean; error: { code: string } };
    assert.equal(noAuthBody.success, false);
    assert.equal(noAuthBody.error.code, 'AUTH_REQUIRED');

    // Expired token
    const expired = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer expired-token'
      },
      body: JSON.stringify({ message: 'Hello' })
    });
    assert.equal(expired.status, 401);
    const expiredBody = (await expired.json()) as { success: boolean; error: { code: string } };
    assert.equal(expiredBody.error.code, 'TOKEN_EXPIRED');
  });
});

test('POST /api/v1/chat validates empty, oversized, malformed, and invalid provider/model requests', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    const headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };

    // Empty message
    const emptyRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: '   ' })
    });
    assert.equal(emptyRes.status, 400);
    assert.equal(((await emptyRes.json()) as { error: { code: string } }).error.code, 'EMPTY_MESSAGE');

    // Invalid JSON
    const badJsonRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: '{not-valid-json'
    });
    assert.equal(badJsonRes.status, 400);
    assert.equal(((await badJsonRes.json()) as { error: { code: string } }).error.code, 'INVALID_JSON');

    // Too long message (> 200 chars in test env)
    const longRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: 'a'.repeat(205) })
    });
    assert.equal(longRes.status, 400);
    assert.equal(((await longRes.json()) as { error: { code: string } }).error.code, 'MESSAGE_TOO_LONG');

    // Unsupported provider
    const badProviderRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: 'Hello', provider: 'unknown_ai' })
    });
    assert.equal(badProviderRes.status, 400);
    assert.equal(
      ((await badProviderRes.json()) as { error: { code: string } }).error.code,
      'UNSUPPORTED_PROVIDER'
    );

    // Invalid model
    const badModelRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: 'Hello', model: 'made-up-model-99' })
    });
    assert.equal(badModelRes.status, 400);
    assert.equal(((await badModelRes.json()) as { error: { code: string } }).error.code, 'INVALID_MODEL');
  });
});

test('POST /api/v1/chat returns NO_AI_PROVIDER when no providers are configured', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    const res = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer valid-free-token'
      },
      body: JSON.stringify({ message: 'Hello AI', provider: 'auto', model: 'auto' })
    });
    assert.equal(res.status, 503);
    const body = (await res.json()) as { success: boolean; error: { code: string; message: string } };
    assert.equal(body.success, false);
    assert.equal(body.error.code, 'NO_AI_PROVIDER');
    assert.equal(body.error.message, 'No AI provider is currently configured.');
  });
});

test('Provider adapters normalize mock API responses and handle timeout & invalid credentials safely', async () => {
  // 1. Mock Gemini success + verifies API key sent in header, not URL
  let capturedUrl = '';
  let capturedHeaders: HeadersInit | undefined;
  const mockGemini = new GeminiProvider('mock-secret-gemini-key', async (url, init) => {
    capturedUrl = String(url);
    capturedHeaders = init?.headers;
    return new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: 'Mocked Gemini reply in Bengali' }] } }]
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  });

  // 2. Mock OpenAI invalid credentials (401)
  const mockOpenAi401 = new OpenAIProvider('bad-openai-secret-key', async () => {
    return new Response(JSON.stringify({ error: { message: 'Invalid API key bad-openai-secret-key' } }), {
      status: 401
    });
  });

  // 3. Mock Claude timeout (AbortError)
  const mockClaudeTimeout = new ClaudeProvider('mock-claude-key', async () => {
    const err = new Error('The operation was aborted');
    err.name = 'AbortError';
    throw err;
  });

  // 4. Mock DeepSeek unconfigured
  const unconfiguredDeepSeek = new DeepSeekProvider('');

  const app = createApp({
    env: buildTestEnv(),
    providers: [mockGemini, mockOpenAi401, mockClaudeTimeout, unconfiguredDeepSeek],
    tokenVerifier: mockValidVerifier
  });

  await withServer(app, async (baseUrl) => {
    const headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };

    // Auto routing picks configured Gemini
    const okRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        message: 'হ্যালো',
        provider: 'auto',
        model: 'fast',
        responseLanguage: 'bn'
      })
    });
    assert.equal(okRes.status, 200);
    const okJson = (await okRes.json()) as {
      success: boolean;
      provider: string;
      model: string;
      message: string;
      detectedLanguage: string;
    };
    assert.equal(okJson.success, true);
    assert.equal(okJson.provider, 'gemini');
    assert.equal(okJson.model, 'gemini-2.5-flash');
    assert.equal(okJson.message, 'Mocked Gemini reply in Bengali');
    assert.equal(okJson.detectedLanguage, 'bn');
    assert.ok(!capturedUrl.includes('mock-secret-gemini-key'));
    assert.equal((capturedHeaders as Record<string, string>)['x-goog-api-key'], 'mock-secret-gemini-key');

    // Explicit OpenAI 401 -> INVALID_CREDENTIALS without leaking secret
    const authErrRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: 'Hello', provider: 'openai', model: 'fast' })
    });
    assert.equal(authErrRes.status, 502);
    const authErrText = await authErrRes.text();
    assert.ok(!authErrText.includes('bad-openai-secret-key'));
    assert.equal((JSON.parse(authErrText) as { error: { code: string } }).error.code, 'INVALID_CREDENTIALS');

    // Explicit Claude timeout -> 504 REQUEST_TIMEOUT
    const timeoutRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: 'Hello', provider: 'claude', model: 'fast' })
    });
    assert.equal(timeoutRes.status, 504);
    assert.equal(((await timeoutRes.json()) as { error: { code: string } }).error.code, 'REQUEST_TIMEOUT');

    // Explicit unconfigured DeepSeek -> 503 PROVIDER_NOT_CONFIGURED
    const unconfRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: 'Hello', provider: 'deepseek', model: 'auto' })
    });
    assert.equal(unconfRes.status, 503);
    assert.equal(
      ((await unconfRes.json()) as { error: { code: string } }).error.code,
      'PROVIDER_NOT_CONFIGURED'
    );
  });
});

test('Rate limiting middleware and UsageLimitTracker enforce caps without wallet/credits', async () => {
  const mockGemini = new GeminiProvider('mock-key', async () =>
    new Response(
      JSON.stringify({ candidates: [{ content: { parts: [{ text: 'OK' }] } }] }),
      { status: 200 }
    )
  );
  const app = createApp({
    env: buildTestEnv({ rateLimitMaxRequests: 2 }),
    providers: [mockGemini],
    tokenVerifier: mockValidVerifier
  });

  await withServer(app, async (baseUrl) => {
    const headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };

    const r1 = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: '1' })
    });
    const r2 = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: '2' })
    });
    const r3 = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message: '3' })
    });

    assert.equal(r1.status, 200);
    assert.equal(r2.status, 200);
    assert.equal(r3.status, 429);
    assert.equal(((await r3.json()) as { error: { code: string } }).error.code, 'RATE_LIMITED');
  });

  // UsageLimitTracker unit test
  const tracker = new UsageLimitTracker({
    freeDaily: 2,
    monthlyDaily: 10,
    sixMonthDaily: 20,
    perModelDaily: { advanced: 1, reasoning: 1, research: 1 },
    perTaskDaily: { reasoning: 1, research: 1 }
  });
  tracker.checkAndConsume({ uid: 'u1', tier: 'free', modelCategory: 'fast', taskType: 'general' });
  tracker.checkAndConsume({ uid: 'u1', tier: 'free', modelCategory: 'fast', taskType: 'general' });
  assert.throws(
    () => tracker.checkAndConsume({ uid: 'u1', tier: 'free', modelCategory: 'fast', taskType: 'general' }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'USAGE_LIMIT_EXCEEDED'
  );
});

test('Production environment rejects ALLOW_DEV_AUTH_BYPASS and wildcard CORS', () => {
  assert.throws(() =>
    loadEnvironment({
      NODE_ENV: 'production',
      ALLOW_DEV_AUTH_BYPASS: 'true',
      ALLOWED_ORIGINS: 'https://app.example.com'
    })
  );
  assert.throws(() =>
    loadEnvironment({
      NODE_ENV: 'production',
      ALLOWED_ORIGINS: '*'
    })
  );
});

test('Firebase-compatible RS256 ID tokens verify issuer, audience, subject, and expiration', async () => {
  const { publicKey, privateKey } = await generateKeyPair('RS256');
  const publicJwk = await exportJWK(publicKey);
  publicJwk.kid = 'firebase-test-kid';
  publicJwk.alg = 'RS256';
  publicJwk.use = 'sig';
  const jwks = createLocalJWKSet({ keys: [publicJwk] });

  const projectId = 'gen-lang-client-0844213910';
  const expectedIssuer = `https://securetoken.google.com/${projectId}`;

  const validJwt = await new SignJWT({
    email: 'alice@example.com',
    email_verified: true,
    subscriptionTier: 'free'
  })
    .setProtectedHeader({ alg: 'RS256', kid: 'firebase-test-kid' })
    .setIssuer(expectedIssuer)
    .setAudience(projectId)
    .setSubject('firebase_uid_alice')
    .setIssuedAt()
    .setExpirationTime('1h')
    .sign(privateKey);

  const expiredJwt = await new SignJWT({ email: 'alice@example.com' })
    .setProtectedHeader({ alg: 'RS256', kid: 'firebase-test-kid' })
    .setIssuer(expectedIssuer)
    .setAudience(projectId)
    .setSubject('firebase_uid_alice')
    .setIssuedAt(Math.floor(Date.now() / 1000) - 7200)
    .setExpirationTime(Math.floor(Date.now() / 1000) - 3600)
    .sign(privateKey);

  const verifier = async (token: string): Promise<AuthenticatedUser> => {
    try {
      const { payload } = await jwtVerify(token, jwks, {
        issuer: expectedIssuer,
        audience: projectId
      });
      if (typeof payload.sub !== 'string' || !payload.sub) {
        throw new AppHttpError(401, 'INVALID_TOKEN', 'Missing subject.');
      }
      return {
        uid: payload.sub,
        email: typeof payload.email === 'string' ? payload.email : undefined,
        tier: 'free',
        isDevBypass: false
      };
    } catch {
      throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid token.');
    }
  };

  const mockGemini = new GeminiProvider('mock-key', async () =>
    new Response(
      JSON.stringify({ candidates: [{ content: { parts: [{ text: 'Verified reply' }] } }] }),
      { status: 200 }
    )
  );
  const app = createApp({
    env: buildTestEnv({ firebaseProjectId: projectId }),
    providers: [mockGemini],
    tokenVerifier: verifier
  });

  await withServer(app, async (baseUrl) => {
    const okRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${validJwt}`
      },
      body: JSON.stringify({ message: 'Hi', provider: 'gemini', model: 'fast' })
    });
    assert.equal(okRes.status, 200);

    const expRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${expiredJwt}`
      },
      body: JSON.stringify({ message: 'Hi', provider: 'gemini', model: 'fast' })
    });
    assert.equal(expRes.status, 401);
  });
});

test('Conversations API enforces auth, ownership isolation, CRUD, auto-title, duplicate prevention, search, and pagination', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    const user1Headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };
    const user2Headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-monthly-token'
    };

    // 1. Unauthenticated request blocked
    const unauth = await fetch(`${baseUrl}/api/v1/conversations`);
    assert.equal(unauth.status, 401);

    // 2. Create 3 conversations for user-1
    const c1Res = await fetch(`${baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: user1Headers,
      body: JSON.stringify({ title: 'New Chat', selectedModel: 'fast', selectedProvider: 'gemini' })
    });
    assert.equal(c1Res.status, 201);
    const c1 = ((await c1Res.json()) as { conversation: { id: string; title: string } }).conversation;
    assert.equal(c1.title, 'New Chat');

    const c2Res = await fetch(`${baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: user1Headers,
      body: JSON.stringify({ title: 'Python Helper' })
    });
    const c2 = ((await c2Res.json()) as { conversation: { id: string } }).conversation;

    const c3Res = await fetch(`${baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: user1Headers,
      body: JSON.stringify({ title: 'Travel Plan' })
    });
    const c3 = ((await c3Res.json()) as { conversation: { id: string } }).conversation;

    // 3. Add user message to c1 -> auto-titles from first message & prevents duplicate clientMessageId
    const m1Res = await fetch(`${baseUrl}/api/v1/conversations/${c1.id}/messages`, {
      method: 'POST',
      headers: user1Headers,
      body: JSON.stringify({
        clientMessageId: 'msg-client-1',
        role: 'user',
        content: 'Explain Kotlin Coroutines cancellation cleanly'
      })
    });
    assert.equal(m1Res.status, 201);

    // Retry same clientMessageId -> must NOT create duplicate message
    const m1DupRes = await fetch(`${baseUrl}/api/v1/conversations/${c1.id}/messages`, {
      method: 'POST',
      headers: user1Headers,
      body: JSON.stringify({
        clientMessageId: 'msg-client-1',
        role: 'user',
        content: 'Explain Kotlin Coroutines cancellation cleanly'
      })
    });
    assert.equal(m1DupRes.status, 201);

    // Add second message & verify auto-title + message count == 2
    await fetch(`${baseUrl}/api/v1/conversations/${c1.id}/messages`, {
      method: 'POST',
      headers: user1Headers,
      body: JSON.stringify({
        clientMessageId: 'msg-client-2',
        role: 'assistant',
        content: 'CancellationException propagates cleanly across child jobs.'
      })
    });

    const c1Get = await fetch(`${baseUrl}/api/v1/conversations/${c1.id}`, { headers: user1Headers });
    assert.equal(c1Get.status, 200);
    const c1Detail = ((await c1Get.json()) as {
      conversation: { title: string; messageCount: number };
    }).conversation;
    assert.equal(c1Detail.title, 'Explain Kotlin Coroutines cancellation cleanly');
    assert.equal(c1Detail.messageCount, 2);

    // 4. Messages pagination (?limit=1&cursor=...)
    const msgPage1 = (await (
      await fetch(`${baseUrl}/api/v1/conversations/${c1.id}/messages?limit=1`, { headers: user1Headers })
    ).json()) as { messages: Array<{ id: string }>; nextCursor: string | null; hasMore: boolean };
    assert.equal(msgPage1.messages.length, 1);
    assert.equal(msgPage1.hasMore, true);
    assert.ok(msgPage1.nextCursor);

    const msgPage2 = (await (
      await fetch(
        `${baseUrl}/api/v1/conversations/${c1.id}/messages?limit=1&cursor=${msgPage1.nextCursor}`,
        { headers: user1Headers }
      )
    ).json()) as { messages: Array<{ id: string }>; hasMore: boolean };
    assert.equal(msgPage2.messages.length, 1);
    assert.equal(msgPage2.hasMore, false);
    assert.notEqual(msgPage1.messages[0].id, msgPage2.messages[0].id);

    // 5. Ownership isolation: user-2 cannot read, update, message, or delete user-1 conversation
    const crossRead = await fetch(`${baseUrl}/api/v1/conversations/${c1.id}`, { headers: user2Headers });
    assert.equal(crossRead.status, 403);
    const crossPatch = await fetch(`${baseUrl}/api/v1/conversations/${c1.id}`, {
      method: 'PATCH',
      headers: user2Headers,
      body: JSON.stringify({ title: 'Hijacked' })
    });
    assert.equal(crossPatch.status, 403);
    const crossDelete = await fetch(`${baseUrl}/api/v1/conversations/${c1.id}`, {
      method: 'DELETE',
      headers: user2Headers
    });
    assert.equal(crossDelete.status, 403);

    // 6. Rename & Pin c2, Archive c3
    const pinRes = await fetch(`${baseUrl}/api/v1/conversations/${c2.id}`, {
      method: 'PATCH',
      headers: user1Headers,
      body: JSON.stringify({ title: 'Pinned Python Guide', isPinned: true })
    });
    assert.equal(pinRes.status, 200);
    const pinnedConv = ((await pinRes.json()) as {
      conversation: { title: string; isPinned: boolean };
    }).conversation;
    assert.equal(pinnedConv.title, 'Pinned Python Guide');
    assert.equal(pinnedConv.isPinned, true);

    await fetch(`${baseUrl}/api/v1/conversations/${c3.id}`, {
      method: 'PATCH',
      headers: user1Headers,
      body: JSON.stringify({ isArchived: true })
    });

    // 7. Pagination & archived exclusion on list
    const listPage1 = (await (
      await fetch(`${baseUrl}/api/v1/conversations?limit=1`, { headers: user1Headers })
    ).json()) as {
      conversations: Array<{ id: string; isPinned: boolean }>;
      nextCursor: string | null;
      hasMore: boolean;
    };
    assert.equal(listPage1.conversations.length, 1);
    assert.equal(listPage1.conversations[0].id, c2.id); // Pinned first
    assert.equal(listPage1.hasMore, true);

    const listPage2 = (await (
      await fetch(`${baseUrl}/api/v1/conversations?limit=1&cursor=${listPage1.nextCursor}`, {
        headers: user1Headers
      })
    ).json()) as { conversations: Array<{ id: string }>; hasMore: boolean };
    assert.equal(listPage2.conversations.length, 1);
    assert.equal(listPage2.conversations[0].id, c1.id);
    assert.equal(listPage2.hasMore, false); // c3 excluded because archived

    // 8. Search matches message content ("CancellationException") and isolates from user-2
    const searchRes = (await (
      await fetch(`${baseUrl}/api/v1/conversations/search?q=CancellationException`, {
        headers: user1Headers
      })
    ).json()) as { conversations: Array<{ id: string }> };
    assert.equal(searchRes.conversations.length, 1);
    assert.equal(searchRes.conversations[0].id, c1.id);

    const searchUser2 = (await (
      await fetch(`${baseUrl}/api/v1/conversations/search?q=CancellationException`, {
        headers: user2Headers
      })
    ).json()) as { conversations: Array<{ id: string }> };
    assert.equal(searchUser2.conversations.length, 0);

    // 9. Delete c3 & confirm 404
    const delRes = await fetch(`${baseUrl}/api/v1/conversations/${c3.id}`, {
      method: 'DELETE',
      headers: user1Headers
    });
    assert.equal(delRes.status, 200);
    const getDeleted = await fetch(`${baseUrl}/api/v1/conversations/${c3.id}`, {
      headers: user1Headers
    });
    assert.equal(getDeleted.status, 404);
  });
});

function buildSseResponse(events: string[]): Response {
  const payload = events.join('\n\n') + '\n\n';
  return new Response(payload, {
    status: 200,
    headers: { 'Content-Type': 'text/event-stream; charset=utf-8' }
  });
}

function parseBackendSse(raw: string): Array<{
  delta?: string;
  done?: boolean;
  provider?: string;
  model?: string;
  fallbackUsed?: boolean;
  routingNotice?: string;
  error?: { code?: string; message?: string };
}> {
  const results: Array<{
    delta?: string;
    done?: boolean;
    provider?: string;
    model?: string;
    fallbackUsed?: boolean;
    routingNotice?: string;
    error?: { code?: string; message?: string };
  }> = [];
  for (const line of raw.split('\n')) {
    const trimmed = line.trim();
    if (!trimmed.startsWith('data:')) continue;
    const data = trimmed.slice(5).trim();
    if (!data || data === '[DONE]') continue;
    results.push(JSON.parse(data));
  }
  return results;
}

test('SSE streaming works across Gemini, OpenAI, Claude, DeepSeek, and OpenAICompatible providers without duplicate chunks', async () => {
  const geminiStream = new GeminiProvider('mock-gemini', async () =>
    buildSseResponse([
      'data: {"candidates":[{"content":{"parts":[{"text":"Hel"}]}}]}',
      'data: {"candidates":[{"content":{"parts":[{"text":"lo "}]}}]}',
      'data: {"candidates":[{"content":{"parts":[{"text":"Gemini"}]}}]}'
    ])
  );

  const openaiStream = new OpenAIProvider('mock-openai', async (_url, init) => {
    const body = JSON.parse(String(init?.body ?? '{}')) as { model?: string; stream?: boolean };
    if (body.model === 'o3-mini') {
      // Non-streaming fallback model
      return new Response(
        JSON.stringify({ choices: [{ message: { content: 'Reasoned o3-mini output' } }] }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    }
    return buildSseResponse([
      'data: {"choices":[{"delta":{"content":"Hi "}}]}',
      'data: {"choices":[{"delta":{"content":"OpenAI"}}]}',
      'data: [DONE]'
    ]);
  });

  const claudeStream = new ClaudeProvider('mock-claude', async () =>
    buildSseResponse([
      'event: content_block_delta\ndata: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Claude "}}',
      'event: content_block_delta\ndata: {"type":"content_block_delta","delta":{"type":"text_delta","text":"rocks"}}',
      'event: message_stop\ndata: {"type":"message_stop"}'
    ])
  );

  const deepseekStream = new DeepSeekProvider('mock-deepseek', async () =>
    buildSseResponse([
      'data: {"choices":[{"delta":{"content":"Deep"}}]}',
      'data: {"choices":[{"delta":{"content":"Seek"}}]}',
      'data: [DONE]'
    ])
  );

  const otherProvider = new OpenAICompatibleProvider({
    apiKey: 'mock-other-key',
    baseUrl: 'https://compatible.example.com/v1',
    modelId: 'llama-3.3-70b',
    displayName: 'Llama Cloud',
    fetchFn: async () =>
      buildSseResponse([
        'data: {"choices":[{"delta":{"content":"Compat "}}]}',
        'data: {"choices":[{"delta":{"content":"Stream"}}]}',
        'data: [DONE]'
      ])
  });

  const app = createApp({
    env: buildTestEnv(),
    providers: [geminiStream, openaiStream, claudeStream, deepseekStream, otherProvider],
    tokenVerifier: mockValidVerifier
  });

  await withServer(app, async (baseUrl) => {
    const headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-monthly-token'
    };

    // 1. Gemini SSE via POST /api/v1/chat/stream with messages[] & selectedModel/selectedProvider
    const gemRes = await fetch(`${baseUrl}/api/v1/chat/stream`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        selectedProvider: 'gemini',
        selectedModel: 'gemini-2.5-flash',
        messages: [
          { role: 'user', content: 'Previous hello' },
          { role: 'assistant', content: 'Previous hi' },
          { role: 'user', content: 'Say Hello Gemini' }
        ],
        stream: true
      })
    });
    assert.equal(gemRes.status, 200);
    const gemChunks = parseBackendSse(await gemRes.text());
    assert.equal(gemChunks.map((c) => c.delta ?? '').join(''), 'Hello Gemini');
    assert.equal(gemChunks.at(-1)?.done, true);
    assert.equal(gemChunks.at(-1)?.provider, 'gemini');

    // 2. Claude SSE via POST /api/v1/chat with stream: true
    const claudeRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        provider: 'claude',
        model: 'claude-3-5-haiku-latest',
        message: 'Say Claude rocks',
        stream: true
      })
    });
    assert.equal(claudeRes.status, 200);
    assert.ok(claudeRes.headers.get('content-type')?.includes('text/event-stream'));
    const claudeChunks = parseBackendSse(await claudeRes.text());
    assert.equal(claudeChunks.map((c) => c.delta ?? '').join(''), 'Claude rocks');
    assert.equal(claudeChunks.at(-1)?.done, true);

    // 3. DeepSeek & OpenAI-compatible SSE
    const dsRes = await fetch(`${baseUrl}/api/v1/chat/stream`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ provider: 'deepseek', model: 'deepseek-chat', message: 'Hi' })
    });
    assert.equal(parseBackendSse(await dsRes.text()).map((c) => c.delta ?? '').join(''), 'DeepSeek');

    const otherRes = await fetch(`${baseUrl}/api/v1/chat/stream`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ provider: 'other', model: 'llama-3.3-70b', message: 'Hi' })
    });
    assert.equal(parseBackendSse(await otherRes.text()).map((c) => c.delta ?? '').join(''), 'Compat Stream');

    // 4. o3-mini supportsStreaming=false falls back cleanly to non-streaming JSON wrapped into SSE
    const o3Res = await fetch(`${baseUrl}/api/v1/chat/stream`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ provider: 'openai', model: 'o3-mini', message: 'Prove X' })
    });
    assert.equal(o3Res.status, 200);
    const o3Chunks = parseBackendSse(await o3Res.text());
    assert.equal(o3Chunks.map((c) => c.delta ?? '').join(''), 'Reasoned o3-mini output');
    assert.equal(o3Chunks.at(-1)?.done, true);
  });
});

test('Auto router falls back on retryable error before first token and never silently switches explicit provider', async () => {
  const failingGemini = new GeminiProvider('mock-gemini', async () =>
    new Response(JSON.stringify({ error: { message: 'Temporary outage' } }), { status: 503 })
  );
  const healthyOpenAi = new OpenAIProvider('mock-openai', async () =>
    new Response(
      JSON.stringify({ choices: [{ message: { content: 'Fallback Kotlin solution' } }] }),
      { status: 200 }
    )
  );

  const app = createApp({
    env: buildTestEnv(),
    providers: [failingGemini, healthyOpenAi],
    tokenVerifier: mockValidVerifier
  });

  await withServer(app, async (baseUrl) => {
    const headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };

    // 1. Auto mode tries primary coding candidate, falls back transparently with fallbackUsed=true
    const autoRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        message: 'Write a Kotlin function to parse JSON safely',
        provider: 'auto',
        model: 'auto'
      })
    });
    assert.equal(autoRes.status, 200);
    const autoJson = (await autoRes.json()) as {
      success: boolean;
      provider: string;
      message: string;
      fallbackUsed: boolean;
      routingNotice?: string;
    };
    assert.equal(autoJson.success, true);
    assert.equal(autoJson.provider, 'openai');
    assert.equal(autoJson.fallbackUsed, true);
    assert.ok(autoJson.routingNotice?.toLowerCase().includes('switched'));

    // 2. Explicit provider 'gemini' must NOT silently switch to 'openai'
    const explicitRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        message: 'Write Kotlin code',
        provider: 'gemini',
        model: 'gemini-2.5-flash'
      })
    });
    assert.equal(explicitRes.status, 503);
    const explicitErr = (await explicitRes.json()) as { success: boolean; error: { code: string } };
    assert.equal(explicitErr.success, false);
    assert.equal(explicitErr.error.code, 'PROVIDER_UNAVAILABLE');
  });
});

test('POST /api/v1/providers/health requires auth and sets CONNECTED only after live probe succeeds', async () => {
  const okGemini = new GeminiProvider('mock-gemini', async () =>
    new Response(JSON.stringify({ models: [] }), { status: 200 })
  );
  const rateLimitedOpenAi = new OpenAIProvider('mock-openai', async () =>
    new Response(JSON.stringify({ error: { message: 'Rate limit' } }), { status: 429 })
  );
  const downClaude = new ClaudeProvider('mock-claude', async () =>
    new Response(JSON.stringify({ error: { message: 'Overloaded' } }), { status: 503 })
  );
  const unconfiguredDeepSeek = new DeepSeekProvider('');

  const app = createApp({
    env: buildTestEnv(),
    providers: [okGemini, rateLimitedOpenAi, downClaude, unconfiguredDeepSeek],
    tokenVerifier: mockValidVerifier
  });

  await withServer(app, async (baseUrl) => {
    // 1. Before probe: configured providers report AVAILABLE (not CONNECTED), unconfigured reports CONFIGURATION_REQUIRED
    const preRes = await fetch(`${baseUrl}/api/v1/providers`);
    assert.equal(preRes.status, 200);
    const preBody = (await preRes.json()) as {
      providers: Array<{ providerId: string; healthStatus: string; available: boolean }>;
    };
    assert.equal(preBody.providers.find((p) => p.providerId === 'gemini')?.healthStatus, 'AVAILABLE');
    assert.equal(preBody.providers.find((p) => p.providerId === 'deepseek')?.healthStatus, 'CONFIGURATION_REQUIRED');

    // 2. Probe endpoint requires auth
    const unauthProbe = await fetch(`${baseUrl}/api/v1/providers/health`, { method: 'POST' });
    assert.equal(unauthProbe.status, 401);

    // 3. Authenticated probe checks each provider live and updates truthful statuses
    const probeRes = await fetch(`${baseUrl}/api/v1/providers/health`, {
      method: 'POST',
      headers: { Authorization: 'Bearer valid-free-token' }
    });
    assert.equal(probeRes.status, 200);
    const probeBody = (await probeRes.json()) as {
      providers: Array<{ providerId: string; healthStatus: string; available: boolean; lastCheckedAt?: string }>;
    };
    assert.equal(probeBody.providers.find((p) => p.providerId === 'gemini')?.healthStatus, 'CONNECTED');
    assert.ok(probeBody.providers.find((p) => p.providerId === 'gemini')?.lastCheckedAt);
    assert.equal(probeBody.providers.find((p) => p.providerId === 'openai')?.healthStatus, 'RATE_LIMITED');
    assert.equal(probeBody.providers.find((p) => p.providerId === 'claude')?.healthStatus, 'TEMPORARILY_UNAVAILABLE');
    assert.equal(probeBody.providers.find((p) => p.providerId === 'deepseek')?.healthStatus, 'CONFIGURATION_REQUIRED');
  });
});

// Valid 1x1 PNG binary header + IHDR + IEND for testing magic-byte verification
const VALID_1X1_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';

test('Part 8 Image routes require authentication and truthfully reject unconfigured providers', async () => {
  const app = createApp({ env: buildTestEnv(), tokenVerifier: mockValidVerifier });
  await withServer(app, async (baseUrl) => {
    for (const [method, path] of [
      ['GET', '/api/v1/images/capabilities'],
      ['POST', '/api/v1/images/generate'],
      ['POST', '/api/v1/images/analyze'],
      ['POST', '/api/v1/images/edit'],
      ['GET', '/api/v1/images/history'],
      ['DELETE', '/api/v1/images/history/img_1']
    ] as const) {
      const res = await fetch(`${baseUrl}${path}`, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: method === 'POST' ? JSON.stringify({ prompt: 'test' }) : undefined
      });
      assert.equal(res.status, 401, `${method} ${path} should require auth`);
    }

    const genRes = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer valid-free-token'
      },
      body: JSON.stringify({ prompt: 'A sunset over Dhaka' })
    });
    assert.equal(genRes.status, 503);
    const genErr = (await genRes.json()) as { error: { code: string } };
    assert.equal(genErr.error.code, 'PROVIDER_NOT_CONFIGURED');
  });
});

test('Part 8 Image validation rejects spoofed MIME types, non-image payloads, empty prompts, and oversized files', async () => {
  const app = createApp({
    env: buildTestEnv({ maxImageUploadBytes: 120 }),
    tokenVerifier: mockValidVerifier
  });
  await withServer(app, async (baseUrl) => {
    const headers = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };

    // Empty prompt on generate
    const emptyGen = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ prompt: '   ' })
    });
    assert.equal(emptyGen.status, 400);
    assert.equal(((await emptyGen.json()) as { error: { code: string } }).error.code, 'EMPTY_PROMPT');

    // Spoofed text bytes claiming image/png
    const fakePngBase64 = Buffer.from('not really a png image at all').toString('base64');
    const spoofedRes = await fetch(`${baseUrl}/api/v1/images/analyze`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        prompt: 'What is in this file?',
        imageBase64: fakePngBase64,
        mimeType: 'image/png'
      })
    });
    assert.equal(spoofedRes.status, 400);
    assert.equal(((await spoofedRes.json()) as { error: { code: string } }).error.code, 'INVALID_IMAGE_FILE');

    // Oversized upload (> 120 bytes in this test env)
    const bigBuf = Buffer.concat([
      Buffer.from(VALID_1X1_PNG_BASE64, 'base64'),
      Buffer.alloc(200, 0)
    ]);
    const bigRes = await fetch(`${baseUrl}/api/v1/images/analyze`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        prompt: 'Analyze large image',
        imageBase64: bigBuf.toString('base64'),
        mimeType: 'image/png'
      })
    });
    assert.equal(bigRes.status, 413);
    assert.equal(((await bigRes.json()) as { error: { code: string } }).error.code, 'IMAGE_TOO_LARGE');
  });
});

test('Part 8 Image generate, analyze (with follow-up), edit, and user-isolated history work with mocked providers', async () => {
  let lastAnalyzeBody: Record<string, unknown> | null = null;
  const mockGemini = new GeminiProvider('mock-gemini-key', async (url, init) => {
    const urlStr = String(url);
    if (urlStr.includes(':predict')) {
      return new Response(
        JSON.stringify({
          predictions: [{ bytesBase64Encoded: VALID_1X1_PNG_BASE64, mimeType: 'image/png' }]
        }),
        { status: 200 }
      );
    }
    const parsedBody = init?.body ? (JSON.parse(String(init.body)) as Record<string, unknown>) : {};
    if (urlStr.includes('gemini-2.5-flash-image')) {
      return new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  {
                    inlineData: {
                      mimeType: 'image/png',
                      data: VALID_1X1_PNG_BASE64
                    }
                  }
                ]
              }
            }
          ]
        }),
        { status: 200 }
      );
    }
    lastAnalyzeBody = parsedBody;
    return new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: 'A minimal 1x1 dark pixel PNG image.' }] } }]
      }),
      { status: 200 }
    );
  });

  const mockClaude = new ClaudeProvider('mock-claude-key');

  const app = createApp({
    env: buildTestEnv({ LIMIT_FREE_DAILY: 10 }),
    providers: [mockGemini, mockClaude],
    tokenVerifier: mockValidVerifier
  });

  await withServer(app, async (baseUrl) => {
    const aliceHeaders = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-free-token'
    };
    const bobHeaders = {
      'Content-Type': 'application/json',
      Authorization: 'Bearer valid-monthly-token'
    };

    // 1. Capabilities accurately report Claude as analysis-only and Gemini as full-capable
    const capsRes = await fetch(`${baseUrl}/api/v1/images/capabilities`, {
      headers: { Authorization: 'Bearer valid-free-token' }
    });
    assert.equal(capsRes.status, 200);
    const capsJson = (await capsRes.json()) as {
      providers: Array<{
        providerId: string;
        supportsGeneration: boolean;
        supportsAnalysis: boolean;
        supportsEditing: boolean;
      }>;
    };
    const claudeCaps = capsJson.providers.find((p) => p.providerId === 'claude');
    assert.equal(claudeCaps?.supportsGeneration, false);
    assert.equal(claudeCaps?.supportsAnalysis, true);
    assert.equal(claudeCaps?.supportsEditing, false);

    // 2. Requesting generation on Claude fails honestly with UNSUPPORTED_CAPABILITY
    const badProviderGen = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({ prompt: 'Logo', provider: 'claude' })
    });
    assert.equal(badProviderGen.status, 400);
    assert.equal(((await badProviderGen.json()) as { error: { code: string } }).error.code, 'UNSUPPORTED_CAPABILITY');

    // 3. Text-to-Image generation succeeds and creates history entry
    const genRes = await fetch(`${baseUrl}/api/v1/images/generate`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        prompt: 'Futuristic studio desk',
        provider: 'gemini',
        style: 'cinematic',
        aspectRatio: 'landscape',
        quality: 'high'
      })
    });
    assert.equal(genRes.status, 200);
    const genBody = (await genRes.json()) as {
      id: string;
      imageBase64: string;
      storageRef: string;
      provider: string;
    };
    assert.equal(genBody.provider, 'gemini');
    assert.equal(genBody.imageBase64, VALID_1X1_PNG_BASE64);
    assert.ok(genBody.storageRef.startsWith('/api/v1/images/assets/'));

    // 4. Image Analysis with follow-up context
    const analyzeRes = await fetch(`${baseUrl}/api/v1/images/analyze`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        prompt: 'What color is the pixel?',
        provider: 'gemini',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png',
        followUpContext: [{ question: 'Describe this image', answer: 'It is a 1x1 PNG.' }]
      })
    });
    assert.equal(analyzeRes.status, 200);
    const analyzeBody = (await analyzeRes.json()) as { analysis: string };
    assert.ok(analyzeBody.analysis.includes('minimal 1x1'));
    assert.ok(Array.isArray(lastAnalyzeBody?.contents));
    assert.equal((lastAnalyzeBody?.contents as unknown[]).length, 3);

    // 5. Image Editing / Image-to-Image succeeds
    const editRes = await fetch(`${baseUrl}/api/v1/images/edit`, {
      method: 'POST',
      headers: aliceHeaders,
      body: JSON.stringify({
        prompt: 'Convert to watercolor painting',
        provider: 'gemini',
        mode: 'image_to_image',
        style: 'watercolor',
        imageBase64: VALID_1X1_PNG_BASE64,
        mimeType: 'image/png'
      })
    });
    assert.equal(editRes.status, 200);
    const editBody = (await editRes.json()) as { imageType: string; imageBase64: string };
    assert.equal(editBody.imageType, 'image_to_image');
    assert.equal(editBody.imageBase64, VALID_1X1_PNG_BASE64);

    // 6. History listing, favorite toggle, cross-user isolation, and delete
    const aliceHistRes = await fetch(`${baseUrl}/api/v1/images/history`, {
      headers: { Authorization: 'Bearer valid-free-token' }
    });
    assert.equal(aliceHistRes.status, 200);
    const aliceHist = (await aliceHistRes.json()) as { items: Array<{ id: string; isFavorite: boolean }> };
    assert.equal(aliceHist.items.length, 3);

    const favRes = await fetch(`${baseUrl}/api/v1/images/history/${genBody.id}`, {
      method: 'PATCH',
      headers: aliceHeaders,
      body: JSON.stringify({ isFavorite: true })
    });
    assert.equal(favRes.status, 200);
    assert.equal(((await favRes.json()) as { item: { isFavorite: boolean } }).item.isFavorite, true);

    // Bob cannot see or delete Alice's image or asset
    const bobHistRes = await fetch(`${baseUrl}/api/v1/images/history`, {
      headers: bobHeaders
    });
    assert.equal(((await bobHistRes.json()) as { items: unknown[] }).items.length, 0);

    const bobDeleteRes = await fetch(`${baseUrl}/api/v1/images/history/${genBody.id}`, {
      method: 'DELETE',
      headers: bobHeaders
    });
    assert.equal(bobDeleteRes.status, 404);

    const bobAssetRes = await fetch(`${baseUrl}/api/v1/images/assets/${genBody.id}`, {
      headers: bobHeaders
    });
    assert.equal(bobAssetRes.status, 404);

    // Alice can download her own binary asset & delete her item
    const aliceAssetRes = await fetch(`${baseUrl}/api/v1/images/assets/${genBody.id}`, {
      headers: { Authorization: 'Bearer valid-free-token' }
    });
    assert.equal(aliceAssetRes.status, 200);
    assert.equal(aliceAssetRes.headers.get('content-type'), 'image/png');

    const aliceDelRes = await fetch(`${baseUrl}/api/v1/images/history/${genBody.id}`, {
      method: 'DELETE',
      headers: { Authorization: 'Bearer valid-free-token' }
    });
    assert.equal(aliceDelRes.status, 200);
  });
});



