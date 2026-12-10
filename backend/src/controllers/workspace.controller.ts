import crypto from 'node:crypto';
import type { NextFunction, Request, Response } from 'express';
import { WorkspaceService } from '../services/workspace.service.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  validateLinkProjectItem,
  validateProjectCollaboratorInvite,
  validateSaveFolder,
  validateSaveProject,
  validateSaveSavedItem,
  validateSaveWorkspace,
  validateWorkspaceAssistantRequest,
  validateWorkspaceSettings
} from '../utils/workspaceValidation.ts';

function requireUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required.');
  }
  return req.authUser;
}

function requireParam(value: string | string[] | undefined, name: string): string {
  const raw = Array.isArray(value) ? value[0] : value;
  const normalized = typeof raw === 'string' ? raw.trim() : '';
  if (!normalized) {
    throw new AppHttpError(400, 'INVALID_PARAM', `Missing required parameter: ${name}.`);
  }
  return normalized;
}

export class WorkspaceController {
  private readonly service: WorkspaceService;

  constructor(service: WorkspaceService) {
    this.service = service;
  }

  capabilities = (_req: Request, res: Response) => {
    res.json(this.service.getCapabilities());
  };

  assistant = async (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const parsed = validateWorkspaceAssistantRequest(req.body);
      const result = await this.service.runProjectAssistant(user, parsed);
      res.json(result);
    } catch (err) {
      next(err);
    }
  };

  listWorkspaces = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      res.json({ success: true, workspaces: this.service.store.listWorkspaces(user.uid) });
    } catch (err) {
      next(err);
    }
  };

  saveWorkspace = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const payload = validateSaveWorkspace(req.body);
      const now = new Date().toISOString();
      const id = payload.id || `ws_${crypto.randomBytes(6).toString('hex')}`;
      const existing = this.service.store.listWorkspaces(user.uid).find((w) => w.id === id);
      const saved = this.service.store.saveWorkspace(user.uid, {
        id,
        ownerId: user.uid,
        name: payload.name,
        kind: payload.kind,
        description: payload.description,
        defaultView: payload.defaultView,
        defaultSort: payload.defaultSort,
        isArchived: payload.isArchived,
        privacyMode: 'private',
        createdAt: existing?.createdAt ?? now,
        updatedAt: now
      });
      res.json({ success: true, workspace: saved });
    } catch (err) {
      next(err);
    }
  };

  deleteWorkspace = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      this.service.store.deleteWorkspace(user.uid, requireParam(req.params.id, 'workspaceId'));
      res.json({ success: true });
    } catch (err) {
      next(err);
    }
  };

  listFolders = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const workspaceId = typeof req.query.workspaceId === 'string' ? req.query.workspaceId : undefined;
      res.json({ success: true, folders: this.service.store.listFolders(user.uid, workspaceId) });
    } catch (err) {
      next(err);
    }
  };

  saveFolder = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const payload = validateSaveFolder(req.body);
      const folder = this.service.buildFolder(user.uid, payload);
      const saved = this.service.store.saveFolder(user.uid, folder);
      res.json({ success: true, folder: saved });
    } catch (err) {
      next(err);
    }
  };

  deleteFolder = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      this.service.store.deleteFolder(user.uid, requireParam(req.params.id, 'folderId'));
      res.json({ success: true });
    } catch (err) {
      next(err);
    }
  };

  listProjects = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      res.json({ success: true, projects: this.service.store.listProjectsForUser(user.uid, user.email) });
    } catch (err) {
      next(err);
    }
  };

  getProject = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const project = this.service.store.getProjectAuthorized(requireParam(req.params.id, 'projectId'), user.uid, user.email, 'read');
      res.json({ success: true, project });
    } catch (err) {
      next(err);
    }
  };

  saveProject = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const payload = validateSaveProject(req.body);
      const now = new Date().toISOString();
      const id = payload.id || `wproj_${crypto.randomBytes(6).toString('hex')}`;
      let existing;
      try {
        existing = this.service.store.getProjectAuthorized(id, user.uid, user.email, 'write');
      } catch (e) {
        if (e instanceof AppHttpError && e.code === 'FORBIDDEN') throw e;
      }
      const saved = this.service.store.saveProject(user.uid, user.email, {
        id,
        workspaceId: payload.workspaceId,
        ownerId: existing?.ownerId ?? user.uid,
        folderId: payload.folderId,
        name: payload.name,
        description: payload.description,
        category: payload.category,
        coverImageRef: payload.coverImageRef,
        isArchived: payload.isArchived,
        isFavorite: payload.isFavorite,
        visibility: existing?.visibility ?? 'private',
        collaborators: existing?.collaborators ?? [],
        linkedItems: existing?.linkedItems ?? [],
        notes: existing?.notes ?? [],
        tasks: existing?.tasks ?? [],
        createdAt: existing?.createdAt ?? now,
        updatedAt: now
      });
      this.service.store.recordActivity(
        user.uid,
        this.service.buildActivity(user.uid, 'project_opened', 'project', saved.id, `Saved project "${saved.name}"`)
      );
      res.json({ success: true, project: saved });
    } catch (err) {
      next(err);
    }
  };

  deleteProject = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      this.service.store.deleteProject(user.uid, requireParam(req.params.id, 'projectId'));
      res.json({ success: true });
    } catch (err) {
      next(err);
    }
  };

  linkItemToProject = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const payload = validateLinkProjectItem(req.body);
      const updated = this.service.linkItemToProject(user, requireParam(req.params.id, 'projectId'), payload);
      res.json({ success: true, project: updated });
    } catch (err) {
      next(err);
    }
  };

  inviteCollaborator = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const { email, role } = validateProjectCollaboratorInvite(req.body);
      const updated = this.service.store.inviteCollaborator(user.uid, requireParam(req.params.id, 'projectId'), email, role);
      res.json({ success: true, project: updated });
    } catch (err) {
      next(err);
    }
  };

  revokeCollaborator = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const updated = this.service.store.revokeCollaborator(
        user.uid,
        requireParam(req.params.id, 'projectId'),
        requireParam(req.params.collaboratorId, 'collaboratorId')
      );
      res.json({ success: true, project: updated });
    } catch (err) {
      next(err);
    }
  };

  updateVisibility = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const body = (req.body && typeof req.body === 'object' ? req.body : {}) as Record<string, unknown>;
      const visibility = body.visibility === 'collaborators' ? 'collaborators' : 'private';
      const explicitConfirm = Boolean(body.explicitConfirm);
      const updated = this.service.store.updateProjectVisibility(
        user.uid,
        requireParam(req.params.id, 'projectId'),
        visibility,
        explicitConfirm
      );
      res.json({ success: true, project: updated });
    } catch (err) {
      next(err);
    }
  };

  listSavedItems = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      res.json({ success: true, items: this.service.store.listSavedItems(user.uid) });
    } catch (err) {
      next(err);
    }
  };

  saveSavedItem = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const payload = validateSaveSavedItem(req.body);
      const item = this.service.buildSavedItem(user.uid, payload);
      const saved = this.service.store.saveSavedItem(user.uid, item);
      this.service.store.recordActivity(
        user.uid,
        this.service.buildActivity(user.uid, 'item_saved', saved.itemType, saved.id, `Saved "${saved.title}"`)
      );
      res.json({ success: true, item: saved });
    } catch (err) {
      next(err);
    }
  };

  deleteSavedItem = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      this.service.store.deleteSavedItem(user.uid, requireParam(req.params.id, 'savedItemId'));
      res.json({ success: true });
    } catch (err) {
      next(err);
    }
  };

  search = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const query = typeof req.query.q === 'string' ? req.query.q : '';
      const itemType = typeof req.query.type === 'string' ? req.query.type : undefined;
      const projectId = typeof req.query.projectId === 'string' ? req.query.projectId : undefined;
      const results = this.service.searchUserContent(user, query, itemType, projectId);
      res.json({ success: true, results });
    } catch (err) {
      next(err);
    }
  };

  listActivity = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      res.json({ success: true, activities: this.service.store.listActivities(user.uid) });
    } catch (err) {
      next(err);
    }
  };

  getSettings = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      res.json({ success: true, settings: this.service.store.getSettings(user.uid) });
    } catch (err) {
      next(err);
    }
  };

  saveSettings = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      const payload = validateWorkspaceSettings(req.body);
      const saved = this.service.store.saveSettings(user.uid, {
        ...payload,
        ownerId: user.uid,
        updatedAt: new Date().toISOString()
      });
      res.json({ success: true, settings: saved });
    } catch (err) {
      next(err);
    }
  };

  exportBackup = (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = requireUser(req);
      res.json({ success: true, backup: this.service.store.exportBackup(user.uid) });
    } catch (err) {
      next(err);
    }
  };
}
