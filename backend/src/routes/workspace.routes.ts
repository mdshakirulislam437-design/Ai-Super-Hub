import express, { type RequestHandler, type Router } from 'express';
import { WorkspaceController } from '../controllers/workspace.controller.ts';

export function createWorkspaceRoutes(
  controller: WorkspaceController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const jsonParser = express.json({ limit: '512kb' });

  router.get('/api/v1/workspace/capabilities', authMiddleware, rateLimitMiddleware, controller.capabilities);
  router.post('/api/v1/workspace/assistant', authMiddleware, rateLimitMiddleware, jsonParser, controller.assistant);

  router.get('/api/v1/workspace/workspaces', authMiddleware, rateLimitMiddleware, controller.listWorkspaces);
  router.post('/api/v1/workspace/workspaces', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveWorkspace);
  router.delete('/api/v1/workspace/workspaces/:id', authMiddleware, rateLimitMiddleware, controller.deleteWorkspace);

  router.get('/api/v1/workspace/folders', authMiddleware, rateLimitMiddleware, controller.listFolders);
  router.post('/api/v1/workspace/folders', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveFolder);
  router.delete('/api/v1/workspace/folders/:id', authMiddleware, rateLimitMiddleware, controller.deleteFolder);

  router.get('/api/v1/workspace/projects', authMiddleware, rateLimitMiddleware, controller.listProjects);
  router.get('/api/v1/workspace/projects/:id', authMiddleware, rateLimitMiddleware, controller.getProject);
  router.post('/api/v1/workspace/projects', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveProject);
  router.delete('/api/v1/workspace/projects/:id', authMiddleware, rateLimitMiddleware, controller.deleteProject);
  router.post('/api/v1/workspace/projects/:id/link', authMiddleware, rateLimitMiddleware, jsonParser, controller.linkItemToProject);
  router.post('/api/v1/workspace/projects/:id/collaborators', authMiddleware, rateLimitMiddleware, jsonParser, controller.inviteCollaborator);
  router.delete('/api/v1/workspace/projects/:id/collaborators/:collaboratorId', authMiddleware, rateLimitMiddleware, controller.revokeCollaborator);
  router.post('/api/v1/workspace/projects/:id/visibility', authMiddleware, rateLimitMiddleware, jsonParser, controller.updateVisibility);

  router.get('/api/v1/workspace/saved', authMiddleware, rateLimitMiddleware, controller.listSavedItems);
  router.post('/api/v1/workspace/saved', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveSavedItem);
  router.delete('/api/v1/workspace/saved/:id', authMiddleware, rateLimitMiddleware, controller.deleteSavedItem);

  router.get('/api/v1/workspace/search', authMiddleware, rateLimitMiddleware, controller.search);
  router.get('/api/v1/workspace/activity', authMiddleware, rateLimitMiddleware, controller.listActivity);
  router.get('/api/v1/workspace/settings', authMiddleware, rateLimitMiddleware, controller.getSettings);
  router.post('/api/v1/workspace/settings', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveSettings);
  router.get('/api/v1/workspace/backup', authMiddleware, rateLimitMiddleware, controller.exportBackup);

  return router;
}
