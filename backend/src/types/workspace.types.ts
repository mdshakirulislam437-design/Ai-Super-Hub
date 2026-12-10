import type { ProviderId } from './api.types.ts';

export type WorkspaceKind = 'personal' | 'project';
export type WorkspaceViewMode = 'grid' | 'list';
export type WorkspaceSortBy = 'date' | 'name' | 'type';
export type ProjectVisibility = 'private' | 'collaborators';
export type CollaboratorRole = 'owner' | 'editor' | 'viewer';
export type CollaboratorStatus = 'invited' | 'active' | 'revoked';

export type WorkspaceItemType =
  | 'chat'
  | 'project'
  | 'document'
  | 'writing'
  | 'research'
  | 'image'
  | 'video'
  | 'coding'
  | 'translation'
  | 'note';

export type WorkspaceAssistantMode =
  | 'summarize_activity'
  | 'explain_documents'
  | 'qa_content'
  | 'suggest_tasks'
  | 'organize_notes'
  | 'find_related'
  | 'next_steps';

export interface WorkspaceContainerDto {
  id: string;
  ownerId: string;
  name: string;
  kind: WorkspaceKind;
  description: string;
  defaultView: WorkspaceViewMode;
  defaultSort: WorkspaceSortBy;
  isArchived: boolean;
  privacyMode: 'private' | 'invited_only';
  createdAt: string;
  updatedAt: string;
}

export interface WorkspaceFolderDto {
  id: string;
  workspaceId: string;
  ownerId: string;
  parentFolderId: string | null;
  name: string;
  sortOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface WorkspaceCollaboratorDto {
  id: string;
  projectId: string;
  userId?: string;
  email: string;
  role: CollaboratorRole;
  status: CollaboratorStatus;
  invitedBy: string;
  invitedAt: string;
  updatedAt: string;
}

export interface WorkspaceLinkedItemDto {
  id: string;
  projectId: string;
  workspaceId: string;
  folderId: string | null;
  ownerId: string;
  itemType: WorkspaceItemType;
  sourceId: string;
  title: string;
  preview: string;
  secureRef: string;
  sizeBytes: number;
  isFavorite: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface WorkspaceProjectNoteDto {
  id: string;
  title: string;
  content: string;
  folderName: string;
  updatedAt: string;
}

export interface WorkspaceProjectTaskDto {
  id: string;
  title: string;
  completed: boolean;
  priority: 'low' | 'medium' | 'high';
  dueDate: string;
}

export interface WorkspaceProjectDto {
  id: string;
  workspaceId: string;
  ownerId: string;
  folderId: string | null;
  name: string;
  description: string;
  category: string;
  coverImageRef: string | null;
  isArchived: boolean;
  isFavorite: boolean;
  visibility: ProjectVisibility;
  collaborators: WorkspaceCollaboratorDto[];
  linkedItems: WorkspaceLinkedItemDto[];
  notes: WorkspaceProjectNoteDto[];
  tasks: WorkspaceProjectTaskDto[];
  createdAt: string;
  updatedAt: string;
}

export interface WorkspaceSavedItemDto {
  id: string;
  ownerId: string;
  category: string;
  itemType: WorkspaceItemType;
  sourceId: string;
  title: string;
  contentPreview: string;
  secureRef: string;
  sizeBytes: number;
  isFavorite: boolean;
  projectId: string | null;
  folderId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface WorkspaceActivityDto {
  id: string;
  ownerId: string;
  actionType: 'project_opened' | 'studio_used' | 'document_edited' | 'ai_generated' | 'item_saved' | 'item_transferred';
  targetType: string;
  targetId: string;
  title: string;
  studioId: string;
  timestamp: string;
}

export interface WorkspaceSettingsDto {
  ownerId: string;
  workspaceName: string;
  defaultView: WorkspaceViewMode;
  defaultSort: WorkspaceSortBy;
  showArchivedByDefault: boolean;
  autoTrackActivity: boolean;
  privateByDefault: boolean;
  allowPublicSharing: boolean;
  updatedAt: string;
}

export interface WorkspaceCapabilitiesResponse {
  success: true;
  aiAssistantAvailable: boolean;
  availableProviders: Array<{
    providerId: ProviderId;
    displayName: string;
    available: boolean;
  }>;
  collaborationReady: boolean;
  publicSharingDefault: false;
  limitationsNote: string;
}

export interface WorkspaceAssistantRequest {
  projectId?: string;
  mode: WorkspaceAssistantMode;
  prompt: string;
  language: string;
  provider?: string;
  model?: string;
  accessibleProjectName?: string;
  accessibleSummary?: string;
  accessibleDocuments?: Array<{ title: string; excerpt: string }>;
  accessibleNotes?: Array<{ title: string; content: string }>;
  accessibleTasks?: Array<{ title: string; completed: boolean }>;
  accessibleSavedItems?: Array<{ title: string; itemType: string }>;
  recentActivityTitles?: string[];
}

export interface WorkspaceAssistantResponse {
  success: true;
  mode: WorkspaceAssistantMode;
  provider: ProviderId;
  model: string;
  answer: string;
  suggestedTasks: Array<{ title: string; priority: 'low' | 'medium' | 'high'; rationale: string }>;
  organizedNoteFolders: Array<{ folderName: string; noteTitles: string[] }>;
  nextSteps: string[];
  groundedSourceCount: number;
  requiresConfirmationForTasks: true;
  disclaimer: string;
}

export interface WorkspaceBackupSnapshot {
  schemaVersion: 1;
  exportedAt: string;
  ownerId: string;
  workspaces: WorkspaceContainerDto[];
  folders: WorkspaceFolderDto[];
  projects: WorkspaceProjectDto[];
  savedItems: WorkspaceSavedItemDto[];
  activities: WorkspaceActivityDto[];
  settings: WorkspaceSettingsDto;
}
