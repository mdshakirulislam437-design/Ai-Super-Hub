import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  WorkspaceActivityDto,
  WorkspaceAssistantRequest,
  WorkspaceAssistantResponse,
  WorkspaceCapabilitiesResponse,
  WorkspaceFolderDto,
  WorkspaceLinkedItemDto,
  WorkspaceProjectDto,
  WorkspaceSavedItemDto
} from '../types/workspace.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { WorkspaceStore } from './workspace.store.ts';

function extractJsonObject(raw: string): Record<string, unknown> {
  const cleaned = raw.replace(/```json\s*/gi, '').replace(/```\s*/g, '').trim();
  const start = cleaned.indexOf('{');
  const end = cleaned.lastIndexOf('}');
  if (start >= 0 && end > start) {
    try {
      const parsed = JSON.parse(cleaned.slice(start, end + 1));
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
        return parsed as Record<string, unknown>;
      }
    } catch {
      // fall through
    }
  }
  return {};
}

export class WorkspaceService {
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageTracker: UsageLimitTracker;
  readonly store: WorkspaceStore;
  private readonly router: AiRouterService;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageTracker: UsageLimitTracker,
    store: WorkspaceStore
  ) {
    this.providers = providers;
    this.env = env;
    this.usageTracker = usageTracker;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): WorkspaceCapabilitiesResponse {
    const availableProviders = this.providers.map((p) => ({
      providerId: p.providerId,
      displayName: p.displayName,
      available: p.isConfigured()
    }));
    const anyAi = availableProviders.some((p) => p.available);
    return {
      success: true,
      aiAssistantAvailable: anyAi,
      availableProviders,
      collaborationReady: true,
      publicSharingDefault: false,
      limitationsNote: anyAi
        ? 'Workspaces & Projects store secure references per authenticated user. Collaboration is private by default until explicitly enabled.'
        : 'Workspaces, folders, search, favorites, and cross-studio links work locally/per-user; AI Project Assistant requires a configured backend AI provider.'
    };
  }

  async runProjectAssistant(
    user: AuthenticatedUser,
    req: WorkspaceAssistantRequest & { requestedProvider: 'auto' | 'gemini' | 'openai' | 'claude' | 'deepseek' | 'other'; requestedModel: string }
  ): Promise<WorkspaceAssistantResponse> {
    let projectRecord: WorkspaceProjectDto | null = null;
    if (req.projectId) {
      // Check authorization if the project exists on the backend store
      try {
        projectRecord = this.store.getProjectAuthorized(req.projectId, user.uid, user.email, 'read');
      } catch (err) {
        if (err instanceof AppHttpError && err.code === 'FORBIDDEN') {
          throw err;
        }
        // If project is local-only (not yet synced to in-memory store), use caller-supplied accessible context safely
      }
    }

    const docs = req.accessibleDocuments ?? [];
    const notes = req.accessibleNotes ?? [];
    const tasks = req.accessibleTasks ?? [];
    const saved = req.accessibleSavedItems ?? [];
    const activities = req.recentActivityTitles ?? [];
    const linked = projectRecord?.linkedItems ?? [];

    const groundedSourceCount =
      docs.length +
      notes.length +
      tasks.length +
      saved.length +
      activities.length +
      linked.length +
      (req.accessibleSummary ? 1 : 0);

    const selection = this.router.selectProviderAndModel({
      requestedProvider: req.requestedProvider,
      requestedModel: req.requestedModel,
      message: req.prompt,
      responseLanguage: req.language,
      userTier: user.tier,
      attachments: []
    });

    this.usageTracker.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'workspace'
    });

    const contextText = [
      `Project: ${projectRecord?.name ?? req.accessibleProjectName ?? 'Active Project'}`,
      projectRecord?.description || req.accessibleSummary ? `Description: ${projectRecord?.description || req.accessibleSummary}` : '',
      docs.length > 0 ? `Accessible Documents (${docs.length}):\n${docs.map((d) => `- ${d.title}: ${d.excerpt}`).join('\n')}` : 'Accessible Documents: NONE supplied.',
      notes.length > 0 ? `Accessible Notes (${notes.length}):\n${notes.map((n) => `- ${n.title}: ${n.content}`).join('\n')}` : 'Accessible Notes: NONE.',
      tasks.length > 0 ? `Accessible Tasks (${tasks.length}):\n${tasks.map((t) => `- [${t.completed ? 'x' : ' '}] ${t.title}`).join('\n')}` : 'Accessible Tasks: NONE.',
      saved.length > 0 || linked.length > 0
        ? `Linked/Saved Materials:\n${[...linked.map((l) => `- [${l.itemType}] ${l.title}`), ...saved.map((s) => `- [${s.itemType}] ${s.title}`)].join('\n')}`
        : 'Linked/Saved Materials: NONE.',
      activities.length > 0 ? `Recent Activity:\n${activities.map((a) => `- ${a}`).join('\n')}` : 'Recent Activity: NONE.'
    ]
      .filter(Boolean)
      .join('\n\n');

    const systemPrompt = [
      'You are the AI Project Assistant inside AI Super Hub.',
      'STRICT TRUTH RULES:',
      '1. Use ONLY the accessible project content explicitly supplied in the prompt.',
      '2. NEVER claim you read or analyzed files, chats, or activities that are missing or marked NONE.',
      '3. Respond in JSON with keys: "answer" (string), "suggestedTasks" (array of {title, priority, rationale}), "organizedNoteFolders" (array of {folderName, noteTitles}), "nextSteps" (array of strings).',
      `4. Write natural text in language code: ${req.language}.`
    ].join('\n');

    const candidates = [{ provider: selection.provider, model: selection.model }, ...selection.fallbackCandidates];
    let output: Awaited<ReturnType<AIProvider['generateChatCompletion']>> | null = null;
    let lastError: unknown;
    for (const candidate of candidates) {
      try {
        output = await candidate.provider.generateChatCompletion({
          modelId: candidate.model.id,
          userMessage: `Mode: ${req.mode}\nUser Question/Goal: ${req.prompt}\n\n${contextText}`,
          systemPrompt,
          context: [],
          timeoutMs: this.env.requestTimeoutMs
        });
        break;
      } catch (err) {
        lastError = err;
      }
    }
    if (!output) {
      if (lastError instanceof AppHttpError) throw lastError;
      throw new AppHttpError(
        503,
        'PROVIDER_UNAVAILABLE',
        lastError instanceof Error ? lastError.message : 'All configured AI workspace assistant providers failed.'
      );
    }

    const parsed = extractJsonObject(output.text);
    const answer =
      typeof parsed.answer === 'string' && parsed.answer.trim()
        ? parsed.answer.trim()
        : output.text.trim();

    const suggestedTasks = Array.isArray(parsed.suggestedTasks)
      ? parsed.suggestedTasks.slice(0, 10).map((t) => {
          const rec = (t && typeof t === 'object' ? t : {}) as Record<string, unknown>;
          const prioRaw = typeof rec.priority === 'string' ? rec.priority.toLowerCase() : 'medium';
          const priority = prioRaw === 'high' || prioRaw === 'low' ? prioRaw : 'medium';
          return {
            title: typeof rec.title === 'string' ? rec.title.trim().slice(0, 180) : 'Follow-up task',
            priority: priority as 'low' | 'medium' | 'high',
            rationale: typeof rec.rationale === 'string' ? rec.rationale.trim().slice(0, 300) : ''
          };
        })
      : [];

    const organizedNoteFolders = Array.isArray(parsed.organizedNoteFolders)
      ? parsed.organizedNoteFolders.slice(0, 8).map((f) => {
          const rec = (f && typeof f === 'object' ? f : {}) as Record<string, unknown>;
          return {
            folderName: typeof rec.folderName === 'string' ? rec.folderName.trim().slice(0, 80) : 'General',
            noteTitles: Array.isArray(rec.noteTitles)
              ? rec.noteTitles.filter((x): x is string => typeof x === 'string').slice(0, 20)
              : []
          };
        })
      : [];

    const nextSteps = Array.isArray(parsed.nextSteps)
      ? parsed.nextSteps.filter((x): x is string => typeof x === 'string').slice(0, 8)
      : [];

    return {
      success: true,
      mode: req.mode,
      provider: output.providerId,
      model: output.modelId,
      answer,
      suggestedTasks,
      organizedNoteFolders,
      nextSteps,
      groundedSourceCount,
      requiresConfirmationForTasks: true,
      disclaimer:
        groundedSourceCount > 0
          ? `Grounded strictly in ${groundedSourceCount} accessible project record(s). Confirm before applying suggested tasks.`
          : 'No project documents or notes were attached; suggestions are based only on your prompt.'
    };
  }

  linkItemToProject(
    user: AuthenticatedUser,
    projectId: string,
    payload: {
      id?: string;
      workspaceId: string;
      folderId: string | null;
      itemType: WorkspaceLinkedItemDto['itemType'];
      sourceId: string;
      title: string;
      preview: string;
      secureRef: string;
      sizeBytes: number;
      isFavorite: boolean;
    }
  ): WorkspaceProjectDto {
    const project = this.store.getProjectAuthorized(projectId, user.uid, user.email, 'write');
    const now = new Date().toISOString();
    const itemId = payload.id || `lnk_${crypto.randomBytes(6).toString('hex')}`;
    const nextItem: WorkspaceLinkedItemDto = {
      id: itemId,
      projectId,
      workspaceId: payload.workspaceId || project.workspaceId,
      folderId: payload.folderId,
      ownerId: user.uid,
      itemType: payload.itemType,
      sourceId: payload.sourceId,
      title: payload.title,
      preview: payload.preview,
      secureRef: payload.secureRef,
      sizeBytes: payload.sizeBytes,
      isFavorite: payload.isFavorite,
      createdAt: now,
      updatedAt: now
    };
    const rest = project.linkedItems.filter((i) => i.id !== itemId && i.sourceId !== payload.sourceId);
    const updated = this.store.saveProject(user.uid, user.email, {
      ...project,
      linkedItems: [nextItem, ...rest],
      updatedAt: now
    });
    this.store.recordActivity(user.uid, {
      id: `act_${crypto.randomBytes(6).toString('hex')}`,
      ownerId: user.uid,
      actionType: 'item_transferred',
      targetType: payload.itemType,
      targetId: payload.sourceId,
      title: `Linked "${payload.title}" to ${project.name}`,
      studioId: 'workspace',
      timestamp: now
    });
    return updated;
  }

  searchUserContent(user: AuthenticatedUser, query: string, typeFilter?: string, projectIdFilter?: string) {
    const q = query.trim().toLowerCase();
    const projects = this.store.listProjectsForUser(user.uid, user.email);
    const saved = this.store.listSavedItems(user.uid);
    const results: Array<{
      id: string;
      itemType: string;
      title: string;
      snippet: string;
      projectId: string | null;
      createdAt: string;
    }> = [];

    for (const p of projects) {
      if (projectIdFilter && p.id !== projectIdFilter) continue;
      if ((!typeFilter || typeFilter === 'project') && (!q || p.name.toLowerCase().includes(q) || p.description.toLowerCase().includes(q))) {
        results.push({
          id: p.id,
          itemType: 'project',
          title: p.name,
          snippet: p.description,
          projectId: p.id,
          createdAt: p.updatedAt
        });
      }
      for (const l of p.linkedItems) {
        if (typeFilter && l.itemType !== typeFilter) continue;
        if (!q || l.title.toLowerCase().includes(q) || l.preview.toLowerCase().includes(q)) {
          results.push({
            id: l.id,
            itemType: l.itemType,
            title: l.title,
            snippet: l.preview,
            projectId: p.id,
            createdAt: l.updatedAt
          });
        }
      }
    }

    for (const s of saved) {
      if (projectIdFilter && s.projectId !== projectIdFilter) continue;
      if (typeFilter && s.itemType !== typeFilter) continue;
      if (!q || s.title.toLowerCase().includes(q) || s.contentPreview.toLowerCase().includes(q)) {
        results.push({
          id: s.id,
          itemType: s.itemType,
          title: s.title,
          snippet: s.contentPreview,
          projectId: s.projectId,
          createdAt: s.updatedAt
        });
      }
    }

    return results.sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  buildFolder(
    ownerId: string,
    payload: { id?: string; workspaceId: string; parentFolderId: string | null; name: string; sortOrder: number }
  ): WorkspaceFolderDto {
    const now = new Date().toISOString();
    return {
      id: payload.id || `fld_${crypto.randomBytes(6).toString('hex')}`,
      workspaceId: payload.workspaceId,
      ownerId,
      parentFolderId: payload.parentFolderId,
      name: payload.name,
      sortOrder: payload.sortOrder,
      createdAt: now,
      updatedAt: now
    };
  }

  buildSavedItem(
    ownerId: string,
    payload: {
      id?: string;
      category: string;
      itemType: WorkspaceSavedItemDto['itemType'];
      sourceId: string;
      title: string;
      contentPreview: string;
      secureRef: string;
      sizeBytes: number;
      isFavorite: boolean;
      projectId: string | null;
      folderId: string | null;
    }
  ): WorkspaceSavedItemDto {
    const now = new Date().toISOString();
    return {
      id: payload.id || `sav_${crypto.randomBytes(6).toString('hex')}`,
      ownerId,
      category: payload.category,
      itemType: payload.itemType,
      sourceId: payload.sourceId,
      title: payload.title,
      contentPreview: payload.contentPreview,
      secureRef: payload.secureRef,
      sizeBytes: payload.sizeBytes,
      isFavorite: payload.isFavorite,
      projectId: payload.projectId,
      folderId: payload.folderId,
      createdAt: now,
      updatedAt: now
    };
  }

  buildActivity(
    ownerId: string,
    actionType: WorkspaceActivityDto['actionType'],
    targetType: string,
    targetId: string,
    title: string,
    studioId = 'workspace'
  ): WorkspaceActivityDto {
    return {
      id: `act_${crypto.randomBytes(6).toString('hex')}`,
      ownerId,
      actionType,
      targetType,
      targetId,
      title,
      studioId,
      timestamp: new Date().toISOString()
    };
  }
}
