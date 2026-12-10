import assert from 'node:assert/strict';
import test from 'node:test';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { BaseAIProvider, type AIProvider } from '../src/providers/AIProvider.interface.ts';
import { WorkspaceService } from '../src/services/workspace.service.ts';
import { InMemoryWorkspaceStore } from '../src/services/workspace.store.ts';
import type {
  AuthenticatedUser,
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';
import { AppHttpError } from '../src/utils/validation.ts';
import {
  sanitizeSecureRef,
  validateProjectCollaboratorInvite,
  validateSaveProject,
  validateWorkspaceAssistantRequest
} from '../src/utils/workspaceValidation.ts';

const testEnv = {
  nodeEnv: 'test',
  isProduction: false,
  port: 8080,
  serviceName: 'AI Super Hub Workspace Test',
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

class StubWorkspaceProvider extends BaseAIProvider {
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

const ownerUser: AuthenticatedUser = {
  uid: 'owner_u1',
  email: 'owner@example.com',
  tier: 'free',
  isDevBypass: false
};

const viewerUser: AuthenticatedUser = {
  uid: 'viewer_u2',
  email: 'viewer@example.com',
  tier: 'free',
  isDevBypass: false
};

const outsiderUser: AuthenticatedUser = {
  uid: 'outsider_u3',
  email: 'outsider@example.com',
  tier: 'free',
  isDevBypass: false
};

test('Private projects enforce strict user isolation and collaboration permissions', () => {
  const store = new InMemoryWorkspaceStore();
  const now = new Date().toISOString();
  const proj = store.saveProject(ownerUser.uid, ownerUser.email, {
    id: 'wproj_1',
    workspaceId: 'ws_1',
    ownerId: ownerUser.uid,
    folderId: null,
    name: 'Confidential Launch',
    description: 'Private strategy',
    category: 'Product',
    coverImageRef: null,
    isArchived: false,
    isFavorite: false,
    visibility: 'private',
    collaborators: [],
    linkedItems: [],
    notes: [],
    tasks: [],
    createdAt: now,
    updatedAt: now
  });

  // Private by default: viewer & outsider cannot read or list
  assert.equal(proj.visibility, 'private');
  assert.equal(store.listProjectsForUser(viewerUser.uid, viewerUser.email).length, 0);
  assert.throws(
    () => store.getProjectAuthorized('wproj_1', viewerUser.uid, viewerUser.email, 'read'),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );

  // Explicit sharing without explicit confirmation fails
  assert.throws(
    () => store.updateProjectVisibility(ownerUser.uid, 'wproj_1', 'collaborators', false),
    (err: unknown) => err instanceof AppHttpError && err.code === 'CONFIRMATION_REQUIRED'
  );

  // Invite viewer -> viewer can read, CANNOT write or delete
  const invited = store.inviteCollaborator(ownerUser.uid, 'wproj_1', viewerUser.email!, 'viewer');
  assert.equal(invited.visibility, 'collaborators');
  assert.equal(store.listProjectsForUser(viewerUser.uid, viewerUser.email).length, 1);
  assert.throws(
    () => store.getProjectAuthorized('wproj_1', viewerUser.uid, viewerUser.email, 'write'),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );
  assert.throws(
    () => store.deleteProject(viewerUser.uid, 'wproj_1'),
    (err: unknown) => err instanceof AppHttpError && err.statusCode === 403
  );

  // Outsider still blocked
  assert.equal(store.listProjectsForUser(outsiderUser.uid, outsiderUser.email).length, 0);

  // Revoke viewer -> access immediately removed
  const colId = invited.collaborators[0].id;
  const revoked = store.revokeCollaborator(ownerUser.uid, 'wproj_1', colId);
  assert.equal(revoked.visibility, 'private');
  assert.equal(store.listProjectsForUser(viewerUser.uid, viewerUser.email).length, 0);
});

test('Folder cycle prevention, secure ref sanitization, and backup isolation work', () => {
  const store = new InMemoryWorkspaceStore();
  const provider: AIProvider = new StubWorkspaceProvider(false);
  const service = new WorkspaceService([provider], testEnv, new UsageLimitTracker(testEnv.usageLimits), store);

  const f1 = store.saveFolder(ownerUser.uid, service.buildFolder(ownerUser.uid, { id: 'f1', workspaceId: 'ws_1', parentFolderId: null, name: 'Root', sortOrder: 0 }));
  const f2 = store.saveFolder(ownerUser.uid, service.buildFolder(ownerUser.uid, { id: 'f2', workspaceId: 'ws_1', parentFolderId: f1.id, name: 'Sub', sortOrder: 1 }));

  assert.throws(
    () => store.saveFolder(ownerUser.uid, { ...f1, parentFolderId: f2.id }),
    (err: unknown) => err instanceof AppHttpError && err.code === 'FOLDER_CYCLE'
  );

  assert.throws(
    () => sanitizeSecureRef('https://storage.local/file?token=secret123'),
    (err: unknown) => err instanceof AppHttpError && err.code === 'UNSAFE_REFERENCE'
  );

  const backupOwner = store.exportBackup(ownerUser.uid);
  const backupViewer = store.exportBackup(viewerUser.uid);
  assert.equal(backupOwner.folders.length, 2);
  assert.equal(backupViewer.folders.length, 0);
});

test('AI Project Assistant reports missing provider honestly and uses only accessible content when configured', async () => {
  const store = new InMemoryWorkspaceStore();
  const unconfigured = new WorkspaceService(
    [new StubWorkspaceProvider(false)],
    testEnv,
    new UsageLimitTracker(testEnv.usageLimits),
    store
  );
  assert.equal(unconfigured.getCapabilities().aiAssistantAvailable, false);
  await assert.rejects(
    () => unconfigured.runProjectAssistant(ownerUser, validateWorkspaceAssistantRequest({ mode: 'qa_content', prompt: 'Summarize', language: 'en' })),
    (err: unknown) => err instanceof AppHttpError && err.code === 'NO_AI_PROVIDER'
  );

  const configured = new WorkspaceService(
    [
      new StubWorkspaceProvider(true, {
        answer: 'Based on the attached spec, phase 1 is ready.',
        suggestedTasks: [{ title: 'Finalize API tests', priority: 'high', rationale: 'Needed before launch' }],
        organizedNoteFolders: [{ folderName: 'Architecture', noteTitles: ['API Spec'] }],
        nextSteps: ['Run regression suite']
      })
    ],
    testEnv,
    new UsageLimitTracker(testEnv.usageLimits),
    store
  );
  const res = await configured.runProjectAssistant(
    ownerUser,
    validateWorkspaceAssistantRequest({
      mode: 'suggest_tasks',
      prompt: 'Suggest next tasks from my accessible notes',
      language: 'en',
      accessibleProjectName: 'Launch Q4',
      accessibleNotes: [{ title: 'API Spec', content: 'Auth + Workspace routes complete' }]
    })
  );
  assert.equal(res.requiresConfirmationForTasks, true);
  assert.equal(res.groundedSourceCount, 1);
  assert.equal(res.suggestedTasks.length, 1);
  assert.equal(res.nextSteps[0], 'Run regression suite');
});

test('Validation guards reject invalid invites and project names while cross-user search stays isolated', () => {
  assert.throws(() => validateSaveProject({ name: '   ' }), (e: unknown) => e instanceof AppHttpError);
  assert.throws(
    () => validateProjectCollaboratorInvite({ email: 'not-an-email', role: 'viewer' }),
    (e: unknown) => e instanceof AppHttpError && e.code === 'INVALID_EMAIL'
  );
  assert.throws(
    () => validateProjectCollaboratorInvite({ email: 'a@b.com', role: 'owner' }),
    (e: unknown) => e instanceof AppHttpError && e.code === 'INVALID_ROLE'
  );

  const store = new InMemoryWorkspaceStore();
  const service = new WorkspaceService([new StubWorkspaceProvider(false)], testEnv, new UsageLimitTracker(testEnv.usageLimits), store);
  const now = new Date().toISOString();
  store.saveProject(ownerUser.uid, ownerUser.email, {
    id: 'wproj_search',
    workspaceId: 'ws_1',
    ownerId: ownerUser.uid,
    folderId: null,
    name: 'Quantum Notes',
    description: 'Research notes',
    category: 'Research',
    coverImageRef: null,
    isArchived: false,
    isFavorite: true,
    visibility: 'private',
    collaborators: [],
    linkedItems: [],
    notes: [],
    tasks: [],
    createdAt: now,
    updatedAt: now
  });
  service.linkItemToProject(ownerUser, 'wproj_search', {
    workspaceId: 'ws_1',
    folderId: null,
    itemType: 'research',
    sourceId: 'res_99',
    title: 'Quantum Report',
    preview: 'Executive summary',
    secureRef: 'research://res_99',
    sizeBytes: 2048,
    isFavorite: true
  });

  assert.equal(service.searchUserContent(ownerUser, 'Quantum').length, 2);
  assert.equal(service.searchUserContent(outsiderUser, 'Quantum').length, 0);
});
