import express, { type RequestHandler, type Router } from 'express';
import { ProductivityController } from '../controllers/productivity.controller.ts';

export function createProductivityRoutes(
  controller: ProductivityController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const jsonParser = express.json({ limit: '512kb' });
  const audioJsonParser = express.json({ limit: '6mb' });

  router.get('/api/v1/productivity/capabilities', authMiddleware, rateLimitMiddleware, controller.capabilities);
  router.post('/api/v1/productivity/assistant', authMiddleware, rateLimitMiddleware, jsonParser, controller.assistant);
  router.post('/api/v1/productivity/projects/plan', authMiddleware, rateLimitMiddleware, jsonParser, controller.projectPlan);
  router.post('/api/v1/productivity/meetings/assistant', authMiddleware, rateLimitMiddleware, jsonParser, controller.meetingAssistant);
  router.post('/api/v1/productivity/meetings/transcribe', authMiddleware, rateLimitMiddleware, audioJsonParser, controller.transcribeMeeting);
  router.post('/api/v1/productivity/notes/summarize', authMiddleware, rateLimitMiddleware, jsonParser, controller.summarizeNote);

  router.get('/api/v1/productivity/tasks', authMiddleware, rateLimitMiddleware, controller.listTasks);
  router.post('/api/v1/productivity/tasks', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveTask);
  router.delete('/api/v1/productivity/tasks/:id', authMiddleware, rateLimitMiddleware, controller.deleteTask);

  router.get('/api/v1/productivity/events', authMiddleware, rateLimitMiddleware, controller.listEvents);
  router.post('/api/v1/productivity/events', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveEvent);
  router.delete('/api/v1/productivity/events/:id', authMiddleware, rateLimitMiddleware, controller.deleteEvent);

  router.get('/api/v1/productivity/reminders', authMiddleware, rateLimitMiddleware, controller.listReminders);
  router.post('/api/v1/productivity/reminders', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveReminder);
  router.delete('/api/v1/productivity/reminders/:id', authMiddleware, rateLimitMiddleware, controller.deleteReminder);

  router.get('/api/v1/productivity/goals', authMiddleware, rateLimitMiddleware, controller.listGoals);
  router.post('/api/v1/productivity/goals', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveGoal);
  router.delete('/api/v1/productivity/goals/:id', authMiddleware, rateLimitMiddleware, controller.deleteGoal);

  router.get('/api/v1/productivity/projects', authMiddleware, rateLimitMiddleware, controller.listProjects);
  router.post('/api/v1/productivity/projects', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveProject);
  router.delete('/api/v1/productivity/projects/:id', authMiddleware, rateLimitMiddleware, controller.deleteProject);

  router.get('/api/v1/productivity/notes', authMiddleware, rateLimitMiddleware, controller.listNotes);
  router.post('/api/v1/productivity/notes', authMiddleware, rateLimitMiddleware, jsonParser, controller.saveNote);
  router.delete('/api/v1/productivity/notes/:id', authMiddleware, rateLimitMiddleware, controller.deleteNote);

  router.get('/api/v1/productivity/reports', authMiddleware, rateLimitMiddleware, controller.reports);

  return router;
}
