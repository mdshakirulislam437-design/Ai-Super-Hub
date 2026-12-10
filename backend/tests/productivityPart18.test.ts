import assert from 'node:assert/strict';
import test from 'node:test';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { BaseAIProvider, type AIProvider } from '../src/providers/AIProvider.interface.ts';
import type { SpeechToTextProvider } from '../src/providers/SpeechToTextProvider.adapter.ts';
import { ProductivityService } from '../src/services/productivity.service.ts';
import { InMemoryProductivityStore } from '../src/services/productivity.store.ts';
import type {
  AuthenticatedUser,
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';
import {
  validateMeetingAssistantRequest,
  validateProductivityAssistantRequest,
  validateSaveTaskRequest
} from '../src/utils/productivityValidation.ts';
import { AppHttpError } from '../src/utils/validation.ts';

const testEnv = {
  nodeEnv: 'test',
  isProduction: false,
  port: 8080,
  serviceName: 'AI Super Hub Productivity Test',
  allowedOrigins: [],
  firebaseProjectId: '',
  firestoreDatabaseId: '(default)',
  allowDevAuthBypass: false,
  enableStreaming: true,
  requestTimeoutMs: 30_000,
  imageRequestTimeoutMs: 60_000,
  videoRequestTimeoutMs: 90_000,
  audioRequestTimeoutMs: 45_000,
  sttRequestTimeoutMs: 90_000,
  maxImageUploadBytes: 5 * 1024 * 1024,
  maxAudioUploadBytes: 25 * 1024 * 1024,
  maxMessageLength: 8000,
  maxContextMessages: 12,
  rateLimitWindowMs: 60_000,
  rateLimitMaxRequests: 30,
  usageLimits: {
    freeDaily: 20,
    monthlyDaily: 200,
    sixMonthDaily: 500,
    perModelDaily: { advanced: 30, reasoning: 40, research: 25 },
    perTaskDaily: { reasoning: 40, research: 25 }
  }
} as unknown as BackendEnvironment;

class StubProductivityProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'Stub Gemini';
  readonly capabilities: ProviderCapability[] = ['CHAT', 'FAST', 'ADVANCED', 'MULTILINGUAL'];
  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Fast',
      categoryId: 'general',
      capabilities: ['CHAT', 'FAST', 'MULTILINGUAL'],
      supportsStreaming: false
    }
  ];

  private readonly payload: Record<string, unknown>;

  constructor(configured: boolean, jsonPayload: Record<string, unknown> = {}) {
    super(configured ? 'configured-key' : '');
    this.payload = jsonPayload;
  }

  async generateChatCompletion(_input: ProviderChatInput): Promise<ProviderChatOutput> {
    if (!this.isConfigured()) throw new Error('Not configured');
    return {
      text: JSON.stringify(this.payload),
      modelId: 'gemini-2.5-flash',
      providerId: 'gemini'
    };
  }
}

function createStubProvider(configured: boolean, jsonPayload: Record<string, unknown> = {}): AIProvider {
  return new StubProductivityProvider(configured, jsonPayload);
}

function createStubStt(configured: boolean): SpeechToTextProvider {
  return {
    providerId: 'openai-whisper',
    displayName: 'Whisper STT',
    isConfigured: () => configured,
    supportsWordTimestamps: () => false,
    getSupportedLanguages: () => (configured ? ['en'] : []),
    getCapabilities: (maxUploadBytes: number) => ({
      providerId: 'openai-whisper',
      displayName: 'Whisper STT',
      available: configured,
      supportsWordTimestamps: false,
      supportsLanguageAutoDetect: configured,
      supportedLanguages: configured ? ['en'] : [],
      maxUploadBytes
    }),
    async transcribe() {
      if (!configured) throw new Error('STT not configured');
      return {
        providerId: 'openai-whisper',
        detectedLanguage: 'en',
        supportsWordTimestamps: false,
        hasWordTimestamps: false,
        segments: [
          {
            segmentId: 'seg_1',
            startTimeMs: 0,
            endTimeMs: 2500,
            durationMs: 2500,
            text: 'Discussed Q3 launch timeline and assigned design review.',
            language: 'en'
          }
        ]
      };
    }
  };
}

const userA: AuthenticatedUser = { uid: 'user_a', email: 'a@example.com', tier: 'free', isDevBypass: true };
const userB: AuthenticatedUser = { uid: 'user_b', email: 'b@example.com', tier: 'free', isDevBypass: true };

test('Productivity capabilities and unconfigured AI/STT honesty checks', async () => {
  const env = testEnv;
  const service = new ProductivityService(
    [createStubProvider(false)],
    [createStubStt(false)],
    env,
    new UsageLimitTracker(env.usageLimits),
    new InMemoryProductivityStore()
  );

  const caps = service.getCapabilities();
  assert.equal(caps.aiProductivityAvailable, false);
  assert.equal(caps.sttAvailable, false);
  assert.equal(caps.externalCalendarSyncConfigured, false);

  await assert.rejects(
    () =>
      service.runAssistant(
        validateProductivityAssistantRequest({ mode: 'daily_plan', prompt: 'Plan my day' }),
        userA
      ),
    (err: unknown) => err instanceof AppHttpError
  );

  await assert.rejects(
    () =>
      service.transcribeMeetingAudio(
        { audioBuffer: Buffer.from('abc'), mimeType: 'audio/m4a', fileName: 'm.m4a', language: 'en' },
        userA
      ),
    (err: unknown) => err instanceof AppHttpError && err.code === 'STT_UNAVAILABLE'
  );
});

test('AI Personal Assistant proposes tasks with requiresConfirmation=true and does not auto-mutate store', async () => {
  const env = testEnv;
  const store = new InMemoryProductivityStore();
  const service = new ProductivityService(
    [
      createStubProvider(true, {
        title: 'Focus Day Plan',
        answer: 'Prioritize the API review before midday.',
        recommendations: ['Block 2 hours for deep work'],
        proposedTasks: [
          {
            title: 'Finish API Security Audit',
            description: 'Review auth middleware',
            priority: 'high',
            category: 'work',
            dueDate: '2026-12-06',
            plannedBlockStart: '09:00',
            plannedBlockEnd: '11:00',
            subtasks: ['Check token verification', 'Run tests']
          }
        ]
      })
    ],
    [createStubStt(true)],
    env,
    new UsageLimitTracker(env.usageLimits),
    store
  );

  const res = await service.runAssistant(
    validateProductivityAssistantRequest({
      mode: 'daily_plan',
      prompt: 'Build my daily plan around the API audit'
    }),
    userA
  );

  assert.equal(res.requiresConfirmation, true);
  assert.equal(res.proposedTasks.length, 1);
  assert.equal(res.proposedTasks[0].title, 'Finish API Security Audit');
  assert.equal((await service.listTasks(userA)).length, 0);
});

test('Meeting assistant validation and STT transcription behave properly', async () => {
  const env = testEnv;
  const service = new ProductivityService(
    [
      createStubProvider(true, {
        summary: 'Team agreed on Friday release.',
        decisions: ['Ship v1.8 on Friday'],
        actionItems: [{ title: 'Publish release notes', priority: 'high', dueDate: '2026-12-08' }],
        followUpMessage: 'Thanks everyone, release notes due Friday.'
      })
    ],
    [createStubStt(true)],
    env,
    new UsageLimitTracker(env.usageLimits),
    new InMemoryProductivityStore()
  );

  assert.throws(
    () =>
      validateMeetingAssistantRequest({
        mode: 'summary_from_text',
        meetingTitle: 'Sync',
        notesOrTranscript: ''
      }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'MISSING_MEETING_TEXT'
  );

  const meetingRes = await service.runMeetingAssistant(
    validateMeetingAssistantRequest({
      mode: 'summary_from_text',
      meetingTitle: 'Weekly Sync',
      notesOrTranscript: 'We agreed to ship v1.8 on Friday. Alice will publish release notes.'
    }),
    userA
  );
  assert.equal(meetingRes.summary, 'Team agreed on Friday release.');
  assert.equal(meetingRes.actionItems.length, 1);

  const sttRes = await service.transcribeMeetingAudio(
    { audioBuffer: Buffer.from('fakeaudio'), mimeType: 'audio/m4a', fileName: 'sync.m4a', language: 'en' },
    userA
  );
  assert.equal(sttRes.success, true);
  assert.match(sttRes.transcript, /Q3 launch/);
});

test('Per-user store isolation prevents cross-user access and builds accurate reports', async () => {
  const env = testEnv;
  const service = new ProductivityService(
    [createStubProvider(false)],
    [createStubStt(false)],
    env,
    new UsageLimitTracker(env.usageLimits),
    new InMemoryProductivityStore()
  );

  const saved = await service.saveTask(
    validateSaveTaskRequest({
      id: 'task_owned',
      title: 'Prepare board slides',
      status: 'completed',
      priority: 'high'
    }),
    userA
  );
  assert.equal(saved.userId, 'user_a');

  await assert.rejects(
    () => service.deleteTask('task_owned', userB),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );

  const reportA = await service.buildReport(userA);
  assert.equal(reportA.tasksTotal, 1);
  assert.equal(reportA.tasksCompleted, 1);
  assert.equal(reportA.completionRatePercent, 100);

  const reportB = await service.buildReport(userB);
  assert.equal(reportB.tasksTotal, 0);
});
