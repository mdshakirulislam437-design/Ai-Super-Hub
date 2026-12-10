import assert from 'node:assert/strict';
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import test from 'node:test';
import { createApp } from '../src/app.ts';
import { loadEnvironment, type BackendEnvironment } from '../src/config/environment.ts';
import type { TokenVerifier } from '../src/middleware/auth.middleware.ts';
import { GeminiProvider } from '../src/providers/GeminiProvider.ts';
import { OpenAlexAcademicAdapter, TavilySearchAdapter } from '../src/providers/SearchProvider.adapter.ts';
import { AppHttpError } from '../src/utils/validation.ts';
import type { AuthenticatedUser } from '../src/types/api.types.ts';

function buildTestEnv(overrides: Partial<BackendEnvironment> = {}): BackendEnvironment {
  const base = loadEnvironment({
    NODE_ENV: 'test',
    PORT: '8080',
    ALLOWED_ORIGINS: 'https://trusted.example.com',
    MAX_MESSAGE_LENGTH: '4000',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX_REQUESTS: '100',
    LIMIT_FREE_DAILY: '50'
  });
  return { ...base, ...overrides };
}

const mockVerifier: TokenVerifier = async (token: string): Promise<AuthenticatedUser> => {
  if (token === 'alice-token') {
    return { uid: 'alice', email: 'alice@example.com', tier: 'premium_monthly', isDevBypass: false };
  }
  if (token === 'bob-token') {
    return { uid: 'bob', email: 'bob@example.com', tier: 'free', isDevBypass: false };
  }
  throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid token');
};

async function withServer(app: ReturnType<typeof createApp>, fn: (baseUrl: string) => Promise<void>) {
  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', () => resolve()));
  const address = server.address() as AddressInfo;
  const baseUrl = `http://127.0.0.1:${address.port}`;
  try {
    await fn(baseUrl);
  } finally {
    await new Promise<void>((resolve, reject) => server.close((err) => (err ? reject(err) : resolve())));
  }
}

test('Part 12 endpoints require authentication and report honest unconfigured search state', async () => {
  const mockGemini = new GeminiProvider('mock-gemini', async () => {
    return new Response(
      JSON.stringify({
        candidates: [
          {
            content: {
              parts: [{ text: 'AI Knowledge Fallback (Unverified): Solar expansion requires grid investment.' }]
            }
          }
        ]
      }),
      { status: 200 }
    );
  });

  const app = createApp({
    env: buildTestEnv(),
    providers: [mockGemini],
    searchAdapters: [new TavilySearchAdapter(''), new OpenAlexAcademicAdapter(false)],
    tokenVerifier: mockVerifier
  });

  await withServer(app, async (baseUrl) => {
    for (const [method, path] of [
      ['POST', '/api/v1/research/quick'],
      ['POST', '/api/v1/research/deep'],
      ['POST', '/api/v1/research/plan'],
      ['POST', '/api/v1/research/search'],
      ['POST', '/api/v1/research/analyze'],
      ['POST', '/api/v1/research/compare'],
      ['POST', '/api/v1/research/report'],
      ['GET', '/api/v1/research/history']
    ] as const) {
      const res = await fetch(`${baseUrl}${path}`, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: method === 'POST' ? JSON.stringify({ question: 'test question' }) : undefined
      });
      assert.equal(res.status, 401);
    }

    const caps = await fetch(`${baseUrl}/api/v1/research/capabilities`, {
      headers: { Authorization: 'Bearer alice-token' }
    });
    assert.equal(caps.status, 200);
    const capsJson = (await caps.json()) as { liveWebSearchAvailable: boolean };
    assert.equal(capsJson.liveWebSearchAvailable, false);

    const quickRes = await fetch(`${baseUrl}/api/v1/research/quick`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer alice-token' },
      body: JSON.stringify({
        question: 'বাংলাদেশের নবায়নযোগ্য জ্বালানির সম্ভাবনা কী?',
        language: 'bn'
      })
    });
    assert.equal(quickRes.status, 200);
    const quickJson = (await quickRes.json()) as {
      liveWebSearchAvailable: boolean;
      sources: unknown[];
      analysis: { aiKnowledgeFallback: string | null };
    };
    assert.equal(quickJson.liveWebSearchAvailable, false);
    assert.equal(quickJson.sources.length, 0);
    assert.ok(quickJson.analysis.aiKnowledgeFallback);
  });
});

test('Part 12 Deep Research searches real adapters, compares claims, builds 11-section report, and isolates history', async () => {
  const mockTavily = new TavilySearchAdapter('mock-tavily-key', async () => {
    return new Response(
      JSON.stringify({
        results: [
          {
            title: 'Bangladesh Renewable Energy Policy Brief',
            url: 'https://www.worldbank.org/en/news/feature/bangladesh-solar',
            content: 'Solar rooftop expansion accelerated across industrial zones in 2024.',
            published_date: '2024-10-12'
          },
          {
            title: 'Grid Constraints Report',
            url: 'https://www.thedailystar.net/business/economy/news/grid-storage-2025',
            content: 'Grid transmission bottlenecks limit utility-scale renewable integration.',
            published_date: '2025-02-01'
          }
        ]
      }),
      { status: 200 }
    );
  });

  const mockGemini = new GeminiProvider('mock-gemini', async (_url, init) => {
    const bodyText = String(init?.body ?? '');
    if (bodyText.includes('clarifiedObjective')) {
      return new Response(
        JSON.stringify({
          candidates: [{ content: { parts: [{ text: JSON.stringify({ clarifiedObjective: 'Assess solar/wind potential', subtopics: ['Policy targets', 'Grid capacity'], searchQueries: ['Bangladesh renewable energy', 'Bangladesh solar grid'], recommendedCategories: ['general_web'] }) }] } }]
        }),
        { status: 200 }
      );
    }
    if (bodyText.includes('commonFindings')) {
      return new Response(
        JSON.stringify({
          candidates: [{ content: { parts: [{ text: JSON.stringify({ commonFindings: ['Both highlight solar growth [S1] [S2]'], differentClaims: ['Industrial adoption vs grid bottlenecks'], conflictingInformation: ['Optimistic deployment pace [S1] vs grid delay warning [S2]'], evidenceQualityNotes: ['Policy brief vs news report'], missingInformation: ['2026 final capacity audit missing'], limitations: ['No field survey conducted'], claimAttributions: [{ claim: 'Grid bottlenecks slow scale-up', supportingCitations: ['S2'], conflictingCitations: [], certainty: 'supported' }] }) }] } }]
        }),
        { status: 200 }
      );
    }
    if (bodyText.includes('executiveSummary')) {
      return new Response(
        JSON.stringify({
          candidates: [{ content: { parts: [{ text: JSON.stringify({ title: 'Bangladesh Renewables Analysis', executiveSummary: 'Overview [S1] [S2]', researchObjectives: 'Assess potential', background: 'Context', methodology: 'Desk synthesis of [S1] [S2]', mainFindings: 'Solar potential high [S1]', detailedAnalysis: 'Grid bottleneck noted [S2]', sourceComparison: 'Consensus on solar; caution on grid', limitations: 'No primary fieldwork', conclusion: 'Prioritize storage & grid' }) }] } }]
        }),
        { status: 200 }
      );
    }
    return new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: JSON.stringify({ summary: 'Solar capacity rising [S1], grid challenged [S2].', verifiedWebFindings: ['Industrial solar expanded [S1]'], uploadedDocumentFindings: [], aiAnalysisAndSynthesis: ['Storage needed'], missingOrUncertainInformation: ['Missing 2026 cost audit'] }) }] } }]
      }),
      { status: 200 }
    );
  });

  const app = createApp({
    env: buildTestEnv(),
    providers: [mockGemini],
    searchAdapters: [mockTavily],
    tokenVerifier: mockVerifier
  });

  await withServer(app, async (baseUrl) => {
    const deepRes = await fetch(`${baseUrl}/api/v1/research/deep`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer alice-token' },
      body: JSON.stringify({
        question: 'বাংলাদেশের নবায়নযোগ্য জ্বালানির সম্ভাবনা কী?',
        language: 'bn',
        reportStyle: 'academic'
      })
    });
    assert.equal(deepRes.status, 200);
    const deepJson = (await deepRes.json()) as {
      job: { jobId: string; status: string; progressPercent: number };
      historyItem: { report: { sections: Array<{ sectionNumber: number }> }; sources: Array<{ citationKey: string }> };
    };
    assert.equal(deepJson.job.status, 'completed');
    assert.equal(deepJson.job.progressPercent, 100);
    assert.equal(deepJson.historyItem.report.sections.length, 11);
    assert.equal(deepJson.historyItem.sources.length, 2);

    const bobJob = await fetch(`${baseUrl}/api/v1/research/jobs/${deepJson.job.jobId}`, {
      headers: { Authorization: 'Bearer bob-token' }
    });
    assert.equal(bobJob.status, 403);
  });
});
