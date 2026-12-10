import assert from 'node:assert/strict';
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import { GeminiProvider } from '../src/providers/GeminiProvider.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';

function buildTestEnv(): BackendEnvironment {
  return loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX_REQUESTS: '50',
    LIMIT_FREE_DAILY: '20'
  });
}

const mockVerifier: TokenVerifier = async (token: string): Promise<AuthenticatedUser> => {
  if (token === 'user-a-token') {
    return { uid: 'user-a', email: 'a@example.com', tier: 'free', isDevBypass: false };
  }
  if (token === 'user-b-token') {
    return { uid: 'user-b', email: 'b@example.com', tier: 'free', isDevBypass: false };
  }
  throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid token.');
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

test('Video Edit AI endpoints enforce auth, project ownership, approval gate, and history scoping', async () => {
  const geminiPlanMockFetch: typeof fetch = async () => {
    const planPayload = {
      editingGoal: 'Convert project to 9:16 vertical Shorts and add cinematic preset',
      detectedLanguage: 'bn',
      targetAspectRatio: '9:16',
      proposedTitles: ['আগাম সতর্কতা টিপস'],
      subtitleChangesSummary: 'Use existing or manual captions',
      audioChangesSummary: 'Add gentle background music at 25%',
      effectsSummary: 'Warm Golden preset',
      transitionsSummary: 'Cross dissolve',
      animationSummary: 'Gentle zoom in',
      unsupportedOperations: [],
      warnings: [],
      requiredUserInputs: [],
      actions: [
        {
          actionId: 'act_1',
          category: 'video',
          operation: 'resize',
          title: 'Set 9:16 Aspect Ratio',
          description: 'Resize canvas to 9:16 for Shorts',
          supported: true,
          parameters: { aspectRatio: '9:16' }
        },
        {
          actionId: 'act_2',
          category: 'text',
          operation: 'add_title',
          title: 'Add Intro Title',
          description: 'Add opening title overlay',
          startTimeMs: 0,
          endTimeMs: 3000,
          supported: true,
          parameters: { text: 'আগাম সতর্কতা টিপস' }
        }
      ]
    };
    return new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: JSON.stringify(planPayload) }] } }]
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const app = createApp({
    env: buildTestEnv(),
    tokenVerifier: mockVerifier,
    providers: [new GeminiProvider('secret-key-test', geminiPlanMockFetch)]
  });

  await withServer(app, async (baseUrl) => {
    const unauth = await fetch(`${baseUrl}/api/v1/video-edit/capabilities`);
    assert.equal(unauth.status, 401);

    const capsRes = await fetch(`${baseUrl}/api/v1/video-edit/capabilities`, {
      headers: { Authorization: 'Bearer user-a-token' }
    });
    assert.equal(capsRes.status, 200);
    const capsJson = (await capsRes.json()) as {
      aiPlanningAvailable: boolean;
      mediaContentAnalysisAvailable: boolean;
    };
    assert.equal(capsJson.aiPlanningAvailable, true);
    assert.equal(capsJson.mediaContentAnalysisAvailable, false);

    // Cross-user project ownership check
    const crossOwnerPlan = await fetch(`${baseUrl}/api/v1/video-edit/plan`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-b-token'
      },
      body: JSON.stringify({
        projectId: 'proj-owned-by-a',
        instruction: 'Add title',
        projectContext: {
          projectId: 'proj-owned-by-a',
          ownerId: 'user-a',
          title: 'Owner A Video',
          aspectRatio: '16:9',
          totalDurationMs: 10000,
          clips: [],
          tracks: []
        }
      })
    });
    assert.equal(crossOwnerPlan.status, 403);

    // Generate valid plan for owner A
    const planRes = await fetch(`${baseUrl}/api/v1/video-edit/plan`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-1',
        instruction: 'ভিডিওটা ৩০ সেকেন্ডের Shorts বানাও',
        mode: 'social_media',
        socialTarget: 'youtube_shorts',
        projectContext: {
          projectId: 'proj-1',
          ownerId: 'user-a',
          title: 'My Clip',
          aspectRatio: '16:9',
          totalDurationMs: 12000,
          clips: [
            {
              clipId: 'c1',
              clipType: 'video',
              trackId: 't1',
              trackType: 'main_video',
              title: 'Main',
              startTimeMs: 0,
              endTimeMs: 12000,
              durationMs: 12000
            }
          ],
          tracks: [
            { trackId: 't1', trackType: 'main_video', name: 'Main Video', isLocked: false }
          ]
        }
      })
    });
    assert.equal(planRes.status, 200);
    const planJson = (await planRes.json()) as {
      plan: { planId: string; actions: Array<{ actionId: string }>; mediaAnalysisAvailable: boolean };
    };
    assert.equal(planJson.plan.mediaAnalysisAvailable, false);
    assert.equal(planJson.plan.actions.length, 2);

    // Apply requires approved=true
    const unapprovedApply = await fetch(`${baseUrl}/api/v1/video-edit/apply`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-1',
        plan: planJson.plan,
        approved: false,
        selectedActionIds: ['act_1']
      })
    });
    assert.equal(unapprovedApply.status, 400);

    // Apply approved
    const approvedApply = await fetch(`${baseUrl}/api/v1/video-edit/apply`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer user-a-token'
      },
      body: JSON.stringify({
        projectId: 'proj-1',
        plan: planJson.plan,
        approved: true,
        selectedActionIds: ['act_1', 'act_2'],
        appliedActionIds: ['act_1', 'act_2'],
        failedActions: []
      })
    });
    assert.equal(approvedApply.status, 200);

    // User B cannot see User A history
    const userBHistory = await fetch(`${baseUrl}/api/v1/video-edit/history`, {
      headers: { Authorization: 'Bearer user-b-token' }
    });
    assert.equal(userBHistory.status, 200);
    const userBJson = (await userBHistory.json()) as { items: unknown[] };
    assert.equal(userBJson.items.length, 0);
  });
});
