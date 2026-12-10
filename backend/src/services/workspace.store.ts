import crypto from 'node:crypto';
import type {
  CollaboratorRole,
  ProjectVisibility,
  WorkspaceActivityDto,
  WorkspaceBackupSnapshot,
  WorkspaceCollaboratorDto,
  WorkspaceContainerDto,
  WorkspaceFolderDto,
  WorkspaceLinkedItemDto,
  WorkspaceProjectDto,
  WorkspaceSavedItemDto,
  WorkspaceSettingsDto
} from '../types/workspace.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export type ProjectAccessLevel = 'read' | 'write' | 'admin';

export interface WorkspaceStore {
  listWorkspaces(ownerId: string): WorkspaceContainerDto[];
  saveWorkspace(ownerId: string, item: WorkspaceContainerDto): WorkspaceContainerDto;
  deleteWorkspace(ownerId: string, workspaceId: string): void;

  listFolders(ownerId: string, workspaceId?: string): WorkspaceFolderDto[];
  saveFolder(ownerId: string, folder: WorkspaceFolderDto): WorkspaceFolderDto;
  deleteFolder(ownerId: string, folderId: string): void;

  listProjectsForUser(userId: string, userEmail?: string): WorkspaceProjectDto[];
  getProjectAuthorized(projectId: string, userId: string, userEmail: string | undefined, level: ProjectAccessLevel): WorkspaceProjectDto;
  saveProject(ownerId: string, userEmail: string | undefined, project: WorkspaceProjectDto): WorkspaceProjectDto;
  deleteProject(ownerId: string, projectId: string): void;
  inviteCollaborator(ownerId: string, projectId: string, email: string, role: CollaboratorRole): WorkspaceProjectDto;
  revokeCollaborator(ownerId: string, projectId: string, collaboratorId: string): WorkspaceProjectDto;
  updateProjectVisibility(ownerId: string, projectId: string, visibility: ProjectVisibility, explicitConfirm: boolean): WorkspaceProjectDto;

  listSavedItems(ownerId: string): WorkspaceSavedItemDto[];
  saveSavedItem(ownerId: string, item: WorkspaceSavedItemDto): WorkspaceSavedItemDto;
  deleteSavedItem(ownerId: string, itemId: string): void;

  listActivities(ownerId: string): WorkspaceActivityDto[];
  recordActivity(ownerId: string, activity: WorkspaceActivityDto): WorkspaceActivityDto;

  getSettings(ownerId: string): WorkspaceSettingsDto;
  saveSettings(ownerId: string, settings: WorkspaceSettingsDto): WorkspaceSettingsDto;

  exportBackup(ownerId: string): WorkspaceBackupSnapshot;
}

export class InMemoryWorkspaceStore implements WorkspaceStore {
  private readonly workspaces = new Map<string, WorkspaceContainerDto>();
  private readonly folders = new Map<string, WorkspaceFolderDto>();
  private readonly projects = new Map<string, WorkspaceProjectDto>();
  private readonly savedItems = new Map<string, WorkspaceSavedItemDto>();
  private readonly activities = new Map<string, WorkspaceActivityDto[]>();
  private readonly settings = new Map<string, WorkspaceSettingsDto>();

  private assertOwner(entityOwnerId: string, requesterId: string): void {
    if (entityOwnerId !== requesterId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission to access this private workspace resource.');
    }
  }

  private resolveProjectAccess(
    project: WorkspaceProjectDto,
    userId: string,
    userEmail: string | undefined,
    required: ProjectAccessLevel
  ): boolean {
    if (project.ownerId === userId) return true;
    // Private projects are NEVER exposed to other users
    if (project.visibility !== 'collaborators') return false;
    if (required === 'admin') return false;

    const normEmail = (userEmail ?? '').trim().toLowerCase();
    const member = project.collaborators.find(
      (c) =>
        c.status !== 'revoked' &&
        ((c.userId && c.userId === userId) || (normEmail && c.email.toLowerCase() === normEmail))
    );
    if (!member) return false;
    if (required === 'read') return member.role === 'viewer' || member.role === 'editor' || member.role === 'owner';
    if (required === 'write') return member.role === 'editor' || member.role === 'owner';
    return false;
  }

  listWorkspaces(ownerId: string): WorkspaceContainerDto[] {
    return Array.from(this.workspaces.values())
      .filter((w) => w.ownerId === ownerId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  saveWorkspace(ownerId: string, item: WorkspaceContainerDto): WorkspaceContainerDto {
    const existing = this.workspaces.get(item.id);
    if (existing) this.assertOwner(existing.ownerId, ownerId);
    const saved: WorkspaceContainerDto = { ...item, ownerId };
    this.workspaces.set(saved.id, saved);
    return saved;
  }

  deleteWorkspace(ownerId: string, workspaceId: string): void {
    const existing = this.workspaces.get(workspaceId);
    if (!existing) throw new AppHttpError(404, 'NOT_FOUND', 'Workspace not found.');
    this.assertOwner(existing.ownerId, ownerId);
    this.workspaces.delete(workspaceId);
  }

  listFolders(ownerId: string, workspaceId?: string): WorkspaceFolderDto[] {
    return Array.from(this.folders.values())
      .filter((f) => f.ownerId === ownerId && (!workspaceId || f.workspaceId === workspaceId))
      .sort((a, b) => a.sortOrder - b.sortOrder || a.name.localeCompare(b.name));
  }

  saveFolder(ownerId: string, folder: WorkspaceFolderDto): WorkspaceFolderDto {
    const existing = this.folders.get(folder.id);
    if (existing) this.assertOwner(existing.ownerId, ownerId);
    if (folder.parentFolderId) {
      if (folder.parentFolderId === folder.id) {
        throw new AppHttpError(400, 'FOLDER_CYCLE', 'A folder cannot be its own parent.');
      }
      let cursor: string | null = folder.parentFolderId;
      const visited = new Set<string>([folder.id]);
      while (cursor) {
        if (visited.has(cursor)) {
          throw new AppHttpError(400, 'FOLDER_CYCLE', 'Circular folder hierarchy detected.');
        }
        visited.add(cursor);
        const parent = this.folders.get(cursor);
        if (!parent) break;
        this.assertOwner(parent.ownerId, ownerId);
        cursor = parent.parentFolderId;
      }
    }
    const saved: WorkspaceFolderDto = { ...folder, ownerId };
    this.folders.set(saved.id, saved);
    return saved;
  }

  deleteFolder(ownerId: string, folderId: string): void {
    const existing = this.folders.get(folderId);
    if (!existing) throw new AppHttpError(404, 'NOT_FOUND', 'Folder not found.');
    this.assertOwner(existing.ownerId, ownerId);
    this.folders.delete(folderId);
    // Detach folderId from projects and saved items safely without deleting items
    for (const p of this.projects.values()) {
      if (p.ownerId === ownerId && p.folderId === folderId) {
        this.projects.set(p.id, { ...p, folderId: null });
      }
    }
    for (const s of this.savedItems.values()) {
      if (s.ownerId === ownerId && s.folderId === folderId) {
        this.savedItems.set(s.id, { ...s, folderId: null });
      }
    }
  }

  listProjectsForUser(userId: string, userEmail?: string): WorkspaceProjectDto[] {
    return Array.from(this.projects.values())
      .filter((p) => this.resolveProjectAccess(p, userId, userEmail, 'read'))
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  getProjectAuthorized(
    projectId: string,
    userId: string,
    userEmail: string | undefined,
    level: ProjectAccessLevel
  ): WorkspaceProjectDto {
    const proj = this.projects.get(projectId);
    if (!proj) throw new AppHttpError(404, 'NOT_FOUND', 'Project not found.');
    if (!this.resolveProjectAccess(proj, userId, userEmail, level)) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have permission for this project operation.');
    }
    return proj;
  }

  saveProject(ownerId: string, userEmail: string | undefined, project: WorkspaceProjectDto): WorkspaceProjectDto {
    const existing = this.projects.get(project.id);
    if (existing) {
      if (!this.resolveProjectAccess(existing, ownerId, userEmail, 'write')) {
        throw new AppHttpError(403, 'FORBIDDEN', 'You do not have edit permission on this project.');
      }
      const updated: WorkspaceProjectDto = {
        ...existing,
        ...project,
        ownerId: existing.ownerId,
        collaborators: existing.collaborators
      };
      this.projects.set(updated.id, updated);
      return updated;
    }
    const created: WorkspaceProjectDto = {
      ...project,
      ownerId,
      visibility: 'private'
    };
    this.projects.set(created.id, created);
    return created;
  }

  deleteProject(ownerId: string, projectId: string): void {
    const existing = this.projects.get(projectId);
    if (!existing) throw new AppHttpError(404, 'NOT_FOUND', 'Project not found.');
    this.assertOwner(existing.ownerId, ownerId);
    this.projects.delete(projectId);
  }

  inviteCollaborator(ownerId: string, projectId: string, email: string, role: CollaboratorRole): WorkspaceProjectDto {
    const proj = this.getProjectAuthorized(projectId, ownerId, undefined, 'admin');
    const now = new Date().toISOString();
    const normEmail = email.trim().toLowerCase();
    const existingIdx = proj.collaborators.findIndex((c) => c.email.toLowerCase() === normEmail);
    const existingCollab = existingIdx >= 0 ? proj.collaborators[existingIdx] : undefined;
    const updatedCollab: WorkspaceCollaboratorDto = {
      id: existingCollab?.id ?? `col_${crypto.randomBytes(6).toString('hex')}`,
      projectId,
      email: normEmail,
      role,
      status: 'invited',
      invitedBy: ownerId,
      invitedAt: existingCollab?.invitedAt ?? now,
      updatedAt: now
    };
    const nextCollabs = [...proj.collaborators];
    if (existingIdx >= 0) nextCollabs[existingIdx] = updatedCollab;
    else nextCollabs.push(updatedCollab);

    const updated: WorkspaceProjectDto = {
      ...proj,
      visibility: 'collaborators',
      collaborators: nextCollabs,
      updatedAt: now
    };
    this.projects.set(projectId, updated);
    return updated;
  }

  revokeCollaborator(ownerId: string, projectId: string, collaboratorId: string): WorkspaceProjectDto {
    const proj = this.getProjectAuthorized(projectId, ownerId, undefined, 'admin');
    const now = new Date().toISOString();
    const nextCollabs = proj.collaborators.map((c) =>
      c.id === collaboratorId ? { ...c, status: 'revoked' as const, updatedAt: now } : c
    );
    const hasActive = nextCollabs.some((c) => c.status !== 'revoked');
    const updated: WorkspaceProjectDto = {
      ...proj,
      visibility: hasActive ? proj.visibility : 'private',
      collaborators: nextCollabs,
      updatedAt: now
    };
    this.projects.set(projectId, updated);
    return updated;
  }

  updateProjectVisibility(
    ownerId: string,
    projectId: string,
    visibility: ProjectVisibility,
    explicitConfirm: boolean
  ): WorkspaceProjectDto {
    const proj = this.getProjectAuthorized(projectId, ownerId, undefined, 'admin');
    if (visibility === 'collaborators' && !explicitConfirm) {
      throw new AppHttpError(400, 'CONFIRMATION_REQUIRED', 'Explicit user confirmation is required to enable project sharing.');
    }
    const updated: WorkspaceProjectDto = {
      ...proj,
      visibility,
      updatedAt: new Date().toISOString()
    };
    this.projects.set(projectId, updated);
    return updated;
  }

  listSavedItems(ownerId: string): WorkspaceSavedItemDto[] {
    return Array.from(this.savedItems.values())
      .filter((s) => s.ownerId === ownerId)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
  }

  saveSavedItem(ownerId: string, item: WorkspaceSavedItemDto): WorkspaceSavedItemDto {
    const existing = this.savedItems.get(item.id);
    if (existing) this.assertOwner(existing.ownerId, ownerId);
    const saved: WorkspaceSavedItemDto = { ...item, ownerId };
    this.savedItems.set(saved.id, saved);
    return saved;
  }

  deleteSavedItem(ownerId: string, itemId: string): void {
    const existing = this.savedItems.get(itemId);
    if (!existing) throw new AppHttpError(404, 'NOT_FOUND', 'Saved item not found.');
    this.assertOwner(existing.ownerId, ownerId);
    this.savedItems.delete(itemId);
  }

  listActivities(ownerId: string): WorkspaceActivityDto[] {
    return [...(this.activities.get(ownerId) ?? [])];
  }

  recordActivity(ownerId: string, activity: WorkspaceActivityDto): WorkspaceActivityDto {
    const list = this.activities.get(ownerId) ?? [];
    const entry: WorkspaceActivityDto = { ...activity, ownerId };
    this.activities.set(ownerId, [entry, ...list].slice(0, 120));
    return entry;
  }

  getSettings(ownerId: string): WorkspaceSettingsDto {
    return (
      this.settings.get(ownerId) ?? {
        ownerId,
        workspaceName: 'My AI Workspace',
        defaultView: 'grid',
        defaultSort: 'date',
        showArchivedByDefault: false,
        autoTrackActivity: true,
        privateByDefault: true,
        allowPublicSharing: false,
        updatedAt: new Date().toISOString()
      }
    );
  }

  saveSettings(ownerId: string, next: WorkspaceSettingsDto): WorkspaceSettingsDto {
    const saved: WorkspaceSettingsDto = { ...next, ownerId };
    this.settings.set(ownerId, saved);
    return saved;
  }

  exportBackup(ownerId: string): WorkspaceBackupSnapshot {
    return {
      schemaVersion: 1,
      exportedAt: new Date().toISOString(),
      ownerId,
      workspaces: this.listWorkspaces(ownerId),
      folders: this.listFolders(ownerId),
      projects: Array.from(this.projects.values()).filter((p) => p.ownerId === ownerId),
      savedItems: this.listSavedItems(ownerId),
      activities: this.listActivities(ownerId),
      settings: this.getSettings(ownerId)
    };
  }
}
