import type { RequestedProviderId } from '../types/api.types.ts';
import type {
  CollaboratorRole,
  ProjectVisibility,
  WorkspaceAssistantMode,
  WorkspaceAssistantRequest,
  WorkspaceItemType,
  WorkspaceKind,
  WorkspaceSortBy,
  WorkspaceViewMode
} from '../types/workspace.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

const VALID_PROVIDERS = new Set(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const VALID_LANG_CODES = new Set(SUPPORTED_LANGUAGES.map((l) => l.code));
const VALID_KINDS = new Set<WorkspaceKind>(['personal', 'project']);
const VALID_VIEWS = new Set<WorkspaceViewMode>(['grid', 'list']);
const VALID_SORTS = new Set<WorkspaceSortBy>(['date', 'name', 'type']);
const VALID_ITEM_TYPES = new Set<WorkspaceItemType>([
  'chat',
  'project',
  'document',
  'writing',
  'research',
  'image',
  'video',
  'coding',
  'translation',
  'note'
]);
const VALID_ROLES = new Set<CollaboratorRole>(['owner', 'editor', 'viewer']);
const VALID_ASSISTANT_MODES = new Set<WorkspaceAssistantMode>([
  'summarize_activity',
  'explain_documents',
  'qa_content',
  'suggest_tasks',
  'organize_notes',
  'find_related',
  'next_steps'
]);

function requireBody(body: unknown): Record<string, unknown> {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new AppHttpError(400, 'INVALID_BODY', 'Request body must be a JSON object.');
  }
  return body as Record<string, unknown>;
}

function readOptionalStr(obj: Record<string, unknown>, key: string, maxLen = 2000): string {
  const val = obj[key];
  if (val === undefined || val === null) return '';
  if (typeof val !== 'string') {
    throw new AppHttpError(400, 'INVALID_FIELD', `${key} must be a string.`);
  }
  return val.trim().slice(0, maxLen);
}

function readRequiredStr(obj: Record<string, unknown>, key: string, maxLen = 2000): string {
  const s = readOptionalStr(obj, key, maxLen);
  if (!s) {
    throw new AppHttpError(400, 'MISSING_FIELD', `${key} is required.`);
  }
  return s;
}

export function sanitizeSecureRef(raw: string): string {
  const trimmed = raw.trim().slice(0, 500);
  if (!trimmed) return '';
  // Reject potential embedded secrets, query tokens, or raw credentials in URLs
  if (/(api_key|apikey|token|secret|password|authorization)=/i.test(trimmed)) {
    throw new AppHttpError(400, 'UNSAFE_REFERENCE', 'Reference must not embed secret tokens or credentials.');
  }
  return trimmed;
}

export function validateSaveWorkspace(body: unknown) {
  const obj = requireBody(body);
  const name = readRequiredStr(obj, 'name', 120);
  const kindRaw = readOptionalStr(obj, 'kind', 30).toLowerCase() as WorkspaceKind;
  const kind: WorkspaceKind = VALID_KINDS.has(kindRaw) ? kindRaw : 'personal';
  const defaultViewRaw = readOptionalStr(obj, 'defaultView', 20).toLowerCase() as WorkspaceViewMode;
  const defaultView: WorkspaceViewMode = VALID_VIEWS.has(defaultViewRaw) ? defaultViewRaw : 'grid';
  const defaultSortRaw = readOptionalStr(obj, 'defaultSort', 20).toLowerCase() as WorkspaceSortBy;
  const defaultSort: WorkspaceSortBy = VALID_SORTS.has(defaultSortRaw) ? defaultSortRaw : 'date';
  return {
    id: readOptionalStr(obj, 'id', 80) || undefined,
    name,
    kind,
    description: readOptionalStr(obj, 'description', 600),
    defaultView,
    defaultSort,
    isArchived: Boolean(obj.isArchived)
  };
}

export function validateSaveFolder(body: unknown) {
  const obj = requireBody(body);
  return {
    id: readOptionalStr(obj, 'id', 80) || undefined,
    workspaceId: readRequiredStr(obj, 'workspaceId', 80),
    parentFolderId: readOptionalStr(obj, 'parentFolderId', 80) || null,
    name: readRequiredStr(obj, 'name', 100),
    sortOrder: typeof obj.sortOrder === 'number' && Number.isFinite(obj.sortOrder) ? Math.floor(obj.sortOrder) : 0
  };
}

export function validateSaveProject(body: unknown) {
  const obj = requireBody(body);
  const visibilityRaw = readOptionalStr(obj, 'visibility', 30).toLowerCase() as ProjectVisibility;
  const visibility: ProjectVisibility = visibilityRaw === 'collaborators' ? 'collaborators' : 'private';
  const coverImageRef = sanitizeSecureRef(readOptionalStr(obj, 'coverImageRef', 500)) || null;
  return {
    id: readOptionalStr(obj, 'id', 80) || undefined,
    workspaceId: readOptionalStr(obj, 'workspaceId', 80) || 'ws_default',
    folderId: readOptionalStr(obj, 'folderId', 80) || null,
    name: readRequiredStr(obj, 'name', 140),
    description: readOptionalStr(obj, 'description', 2000),
    category: readOptionalStr(obj, 'category', 60) || 'General',
    coverImageRef,
    isArchived: Boolean(obj.isArchived),
    isFavorite: Boolean(obj.isFavorite),
    visibility
  };
}

export function validateLinkProjectItem(body: unknown) {
  const obj = requireBody(body);
  const typeRaw = readRequiredStr(obj, 'itemType', 40).toLowerCase() as WorkspaceItemType;
  if (!VALID_ITEM_TYPES.has(typeRaw)) {
    throw new AppHttpError(400, 'INVALID_ITEM_TYPE', `Unsupported itemType: ${typeRaw}`);
  }
  const sizeBytes =
    typeof obj.sizeBytes === 'number' && Number.isFinite(obj.sizeBytes) && obj.sizeBytes >= 0
      ? Math.min(Math.floor(obj.sizeBytes), 10 * 1024 * 1024 * 1024)
      : 0;
  return {
    id: readOptionalStr(obj, 'id', 80) || undefined,
    workspaceId: readOptionalStr(obj, 'workspaceId', 80) || 'ws_default',
    folderId: readOptionalStr(obj, 'folderId', 80) || null,
    itemType: typeRaw,
    sourceId: readRequiredStr(obj, 'sourceId', 160),
    title: readRequiredStr(obj, 'title', 200),
    preview: readOptionalStr(obj, 'preview', 1000),
    secureRef: sanitizeSecureRef(readOptionalStr(obj, 'secureRef', 500)),
    sizeBytes,
    isFavorite: Boolean(obj.isFavorite)
  };
}

export function validateProjectCollaboratorInvite(body: unknown) {
  const obj = requireBody(body);
  const email = readRequiredStr(obj, 'email', 180).toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    throw new AppHttpError(400, 'INVALID_EMAIL', 'A valid collaborator email address is required.');
  }
  const roleRaw = readOptionalStr(obj, 'role', 20).toLowerCase() as CollaboratorRole;
  if (roleRaw === 'owner') {
    throw new AppHttpError(400, 'INVALID_ROLE', 'Cannot invite another user with owner role.');
  }
  const role: CollaboratorRole = VALID_ROLES.has(roleRaw) ? roleRaw : 'viewer';
  return { email, role };
}

export function validateSaveSavedItem(body: unknown) {
  const obj = requireBody(body);
  const typeRaw = readRequiredStr(obj, 'itemType', 40).toLowerCase() as WorkspaceItemType;
  if (!VALID_ITEM_TYPES.has(typeRaw)) {
    throw new AppHttpError(400, 'INVALID_ITEM_TYPE', `Unsupported itemType: ${typeRaw}`);
  }
  const sizeBytes =
    typeof obj.sizeBytes === 'number' && Number.isFinite(obj.sizeBytes) && obj.sizeBytes >= 0
      ? Math.floor(obj.sizeBytes)
      : 0;
  return {
    id: readOptionalStr(obj, 'id', 80) || undefined,
    category: readOptionalStr(obj, 'category', 60) || 'General',
    itemType: typeRaw,
    sourceId: readRequiredStr(obj, 'sourceId', 160),
    title: readRequiredStr(obj, 'title', 200),
    contentPreview: readOptionalStr(obj, 'contentPreview', 2000),
    secureRef: sanitizeSecureRef(readOptionalStr(obj, 'secureRef', 500)),
    sizeBytes,
    isFavorite: obj.isFavorite === undefined ? true : Boolean(obj.isFavorite),
    projectId: readOptionalStr(obj, 'projectId', 80) || null,
    folderId: readOptionalStr(obj, 'folderId', 80) || null
  };
}

export function validateWorkspaceAssistantRequest(body: unknown): WorkspaceAssistantRequest & {
  requestedProvider: RequestedProviderId;
  requestedModel: string;
} {
  const obj = requireBody(body);
  const modeRaw = readOptionalStr(obj, 'mode', 40).toLowerCase() as WorkspaceAssistantMode;
  const mode: WorkspaceAssistantMode = VALID_ASSISTANT_MODES.has(modeRaw) ? modeRaw : 'qa_content';
  const prompt = readRequiredStr(obj, 'prompt', 4000);
  const langRaw = readOptionalStr(obj, 'language', 20);
  const language = VALID_LANG_CODES.has(langRaw) ? langRaw : 'en';
  const providerRaw = readOptionalStr(obj, 'provider', 30).toLowerCase();
  const requestedProvider = (VALID_PROVIDERS.has(providerRaw) ? providerRaw : 'auto') as RequestedProviderId;
  const requestedModel = readOptionalStr(obj, 'model', 80) || 'auto';

  const docs = Array.isArray(obj.accessibleDocuments)
    ? obj.accessibleDocuments.slice(0, 12).map((d) => {
        const rec = (d && typeof d === 'object' ? d : {}) as Record<string, unknown>;
        return {
          title: typeof rec.title === 'string' ? rec.title.trim().slice(0, 160) : 'Untitled',
          excerpt: typeof rec.excerpt === 'string' ? rec.excerpt.trim().slice(0, 1500) : ''
        };
      })
    : [];
  const notes = Array.isArray(obj.accessibleNotes)
    ? obj.accessibleNotes.slice(0, 20).map((n) => {
        const rec = (n && typeof n === 'object' ? n : {}) as Record<string, unknown>;
        return {
          title: typeof rec.title === 'string' ? rec.title.trim().slice(0, 160) : 'Note',
          content: typeof rec.content === 'string' ? rec.content.trim().slice(0, 1200) : ''
        };
      })
    : [];
  const tasks = Array.isArray(obj.accessibleTasks)
    ? obj.accessibleTasks.slice(0, 30).map((t) => {
        const rec = (t && typeof t === 'object' ? t : {}) as Record<string, unknown>;
        return {
          title: typeof rec.title === 'string' ? rec.title.trim().slice(0, 200) : 'Task',
          completed: Boolean(rec.completed)
        };
      })
    : [];
  const savedItems = Array.isArray(obj.accessibleSavedItems)
    ? obj.accessibleSavedItems.slice(0, 30).map((s) => {
        const rec = (s && typeof s === 'object' ? s : {}) as Record<string, unknown>;
        return {
          title: typeof rec.title === 'string' ? rec.title.trim().slice(0, 180) : 'Item',
          itemType: typeof rec.itemType === 'string' ? rec.itemType.trim().slice(0, 40) : 'item'
        };
      })
    : [];
  const recentActivityTitles = Array.isArray(obj.recentActivityTitles)
    ? obj.recentActivityTitles.slice(0, 20).filter((x): x is string => typeof x === 'string').map((x) => x.trim().slice(0, 200))
    : [];

  return {
    projectId: readOptionalStr(obj, 'projectId', 80) || undefined,
    mode,
    prompt,
    language,
    provider: requestedProvider,
    model: requestedModel,
    requestedProvider,
    requestedModel,
    accessibleProjectName: readOptionalStr(obj, 'accessibleProjectName', 160) || undefined,
    accessibleSummary: readOptionalStr(obj, 'accessibleSummary', 2000) || undefined,
    accessibleDocuments: docs,
    accessibleNotes: notes,
    accessibleTasks: tasks,
    accessibleSavedItems: savedItems,
    recentActivityTitles
  };
}

export function validateWorkspaceSettings(body: unknown) {
  const obj = requireBody(body);
  const viewRaw = readOptionalStr(obj, 'defaultView', 20).toLowerCase() as WorkspaceViewMode;
  const sortRaw = readOptionalStr(obj, 'defaultSort', 20).toLowerCase() as WorkspaceSortBy;
  return {
    workspaceName: readOptionalStr(obj, 'workspaceName', 120) || 'My AI Workspace',
    defaultView: VALID_VIEWS.has(viewRaw) ? viewRaw : 'grid',
    defaultSort: VALID_SORTS.has(sortRaw) ? sortRaw : 'date',
    showArchivedByDefault: Boolean(obj.showArchivedByDefault),
    autoTrackActivity: obj.autoTrackActivity === undefined ? true : Boolean(obj.autoTrackActivity),
    privateByDefault: obj.privateByDefault === undefined ? true : Boolean(obj.privateByDefault),
    allowPublicSharing: Boolean(obj.allowPublicSharing)
  };
}
