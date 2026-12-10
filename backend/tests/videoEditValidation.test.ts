import assert from 'node:assert/strict';
import test from 'node:test';
import {
  assertValidVideoEditId,
  validateVideoEditApplyRequest,
  validateVideoEditPlanRequest,
  validateVideoEditValidateRequest
} from '../src/utils/videoEditValidation.ts';
import { AppHttpError } from '../src/utils/validation.ts';

const SAMPLE_CONTEXT = {
  projectId: 'proj_101',
  ownerId: 'user-a',
  title: 'Village Farming Tips',
  aspectRatio: '16:9',
  totalDurationMs: 12000,
  clips: [
    {
      clipId: 'clip_1',
      clipType: 'video',
      trackId: 'trk_main',
      trackType: 'main_video',
      title: 'Intro Clip',
      startTimeMs: 0,
      endTimeMs: 12000,
      durationMs: 12000
    }
  ],
  tracks: [
    {
      trackId: 'trk_main',
      trackType: 'main_video',
      name: 'Main Video',
      isLocked: false
    }
  ]
};

test('validateVideoEditPlanRequest rejects empty instruction and invalid time ranges', () => {
  assert.throws(
    () => validateVideoEditPlanRequest({ projectId: 'proj_1', instruction: '   ', projectContext: SAMPLE_CONTEXT }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'EMPTY_INSTRUCTION'
  );

  assert.throws(
    () =>
      validateVideoEditPlanRequest({
        projectId: 'proj_101',
        instruction: 'ভিডিওটা ৩০ সেকেন্ডের Shorts বানাও',
        mode: 'social_media',
        socialTarget: 'youtube_shorts',
        manualStartMs: 5000,
        manualEndMs: 3000,
        projectContext: SAMPLE_CONTEXT
      }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'INVALID_TIME_RANGE'
  );

  const valid = validateVideoEditPlanRequest({
    projectId: 'proj_101',
    instruction: 'ভিডিওতে বাংলা সাবটাইটেল যোগ করো',
    mode: 'agriculture',
    projectContext: SAMPLE_CONTEXT
  });
  assert.equal(valid.projectId, 'proj_101');
  assert.equal(valid.mode, 'agriculture');
  assert.equal(valid.projectContext.mediaAnalysisAvailable, false);
});

test('validateVideoEditApplyRequest enforces user approval and selectedActionIds', () => {
  const samplePlan = {
    planId: 'plan_1',
    projectId: 'proj_101',
    userId: 'user-a',
    instruction: 'Add title',
    detectedLanguage: 'en',
    responseLanguage: 'en',
    mode: 'quick' as const,
    editingGoal: 'Add intro title',
    projectSummary: 'Village Farming Tips',
    involvedClipIds: ['clip_1'],
    actions: [
      {
        actionId: 'act_1',
        category: 'text' as const,
        operation: 'add_title',
        title: 'Add Intro Title',
        description: 'Add opening title',
        parameters: { text: 'Welcome' },
        supported: true
      }
    ],
    proposedTitles: ['Welcome'],
    subtitleChangesSummary: '',
    audioChangesSummary: '',
    effectsSummary: '',
    transitionsSummary: '',
    animationSummary: '',
    unsupportedOperations: [],
    warnings: [],
    requiredUserInputs: [],
    affectedTracks: ['text'],
    mediaAnalysisAvailable: false as const,
    mediaAnalysisNotice: 'Unavailable',
    isDemo: false,
    provider: 'gemini',
    model: 'gemini-2.5-flash',
    createdAt: new Date().toISOString()
  };

  assert.throws(
    () =>
      validateVideoEditApplyRequest({
        projectId: 'proj_101',
        plan: samplePlan,
        approved: false,
        selectedActionIds: ['act_1']
      }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'APPROVAL_REQUIRED'
  );

  assert.throws(
    () =>
      validateVideoEditApplyRequest({
        projectId: 'proj_101',
        plan: samplePlan,
        approved: true,
        selectedActionIds: []
      }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'NO_ACTIONS_SELECTED'
  );

  const ok = validateVideoEditApplyRequest({
    projectId: 'proj_101',
    plan: samplePlan,
    approved: true,
    selectedActionIds: ['act_1'],
    appliedActionIds: ['act_1']
  });
  assert.equal(ok.approved, true);
  assert.deepEqual(ok.selectedActionIds, ['act_1']);
});

test('validateVideoEditValidateRequest forces mediaAnalysisAvailable=false and assertValidVideoEditId validates IDs', () => {
  const req = validateVideoEditValidateRequest({
    projectId: 'proj_101',
    projectContext: SAMPLE_CONTEXT,
    plan: {
      planId: 'plan_2',
      projectId: 'proj_101',
      userId: 'user-a',
      instruction: 'Test',
      detectedLanguage: 'en',
      responseLanguage: 'en',
      mode: 'quick',
      editingGoal: 'Goal',
      projectSummary: 'Summary',
      involvedClipIds: [],
      actions: [],
      proposedTitles: [],
      subtitleChangesSummary: '',
      audioChangesSummary: '',
      effectsSummary: '',
      transitionsSummary: '',
      animationSummary: '',
      unsupportedOperations: [],
      warnings: [],
      requiredUserInputs: [],
      affectedTracks: [],
      mediaAnalysisAvailable: false,
      mediaAnalysisNotice: 'Unavailable',
      isDemo: false,
      provider: 'gemini',
      model: 'gemini-2.5-flash',
      createdAt: new Date().toISOString()
    }
  });
  assert.equal(req.plan.mediaAnalysisAvailable, false);
  assert.equal(assertValidVideoEditId('ved_abc123', 'jobId'), 'ved_abc123');
  assert.throws(
    () => assertValidVideoEditId('bad id with spaces!', 'jobId'),
    (err: unknown) => err instanceof AppHttpError && err.code === 'INVALID_ID'
  );
});
