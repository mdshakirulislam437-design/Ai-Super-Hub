import type { NextFunction, Request, Response } from 'express';
import { ProductivityService } from '../services/productivity.service.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  validateMeetingAssistantRequest,
  validateNoteSummarizeRequest,
  validateProductivityAssistantRequest,
  validateProjectPlanRequest,
  validateSaveEventRequest,
  validateSaveGoalRequest,
  validateSaveNoteRequest,
  validateSaveProjectRequest,
  validateSaveReminderRequest,
  validateSaveTaskRequest
} from '../utils/productivityValidation.ts';

function requireAuthUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required for AI Productivity Studio.');
  }
  return req.authUser;
}

export class ProductivityController {
  private readonly service: ProductivityService;

  constructor(service: ProductivityService) {
    this.service = service;
  }

  capabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.service.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  assistant = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateProductivityAssistantRequest(req.body);
      res.status(200).json(await this.service.runAssistant(input, user));
    } catch (err) {
      next(err);
    }
  };

  projectPlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateProjectPlanRequest(req.body);
      res.status(200).json(await this.service.generateProjectPlan(input, user));
    } catch (err) {
      next(err);
    }
  };

  meetingAssistant = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateMeetingAssistantRequest(req.body);
      res.status(200).json(await this.service.runMeetingAssistant(input, user));
    } catch (err) {
      next(err);
    }
  };

  transcribeMeeting = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const body = (req.body ?? {}) as Record<string, unknown>;
      const audioBase64 = typeof body.audioBase64 === 'string' ? body.audioBase64.trim() : '';
      if (!audioBase64) {
        throw new AppHttpError(400, 'MISSING_AUDIO', 'Recorded audio payload is required for transcription.');
      }
      const mimeType = typeof body.mimeType === 'string' && body.mimeType.trim() ? body.mimeType.trim() : 'audio/m4a';
      const fileName = typeof body.fileName === 'string' && body.fileName.trim() ? body.fileName.trim() : 'meeting.m4a';
      const language = typeof body.language === 'string' && body.language.trim() ? body.language.trim() : 'en';
      const audioBuffer = Buffer.from(audioBase64, 'base64');
      res.status(200).json(
        await this.service.transcribeMeetingAudio({ audioBuffer, mimeType, fileName, language }, user)
      );
    } catch (err) {
      next(err);
    }
  };

  summarizeNote = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateNoteSummarizeRequest(req.body);
      res.status(200).json(await this.service.summarizeNote(input, user));
    } catch (err) {
      next(err);
    }
  };

  listTasks = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json({ success: true, tasks: await this.service.listTasks(user) });
    } catch (err) {
      next(err);
    }
  };

  saveTask = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveTaskRequest(req.body);
      res.status(201).json({ success: true, task: await this.service.saveTask(input, user) });
    } catch (err) {
      next(err);
    }
  };

  deleteTask = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      res.status(200).json({ success: true, deleted: await this.service.deleteTask(id, user) });
    } catch (err) {
      next(err);
    }
  };

  listEvents = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json({ success: true, events: await this.service.listEvents(user) });
    } catch (err) {
      next(err);
    }
  };

  saveEvent = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveEventRequest(req.body);
      res.status(201).json({ success: true, event: await this.service.saveEvent(input, user) });
    } catch (err) {
      next(err);
    }
  };

  deleteEvent = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      res.status(200).json({ success: true, deleted: await this.service.deleteEvent(id, user) });
    } catch (err) {
      next(err);
    }
  };

  listReminders = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json({ success: true, reminders: await this.service.listReminders(user) });
    } catch (err) {
      next(err);
    }
  };

  saveReminder = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveReminderRequest(req.body);
      res.status(201).json({ success: true, reminder: await this.service.saveReminder(input, user) });
    } catch (err) {
      next(err);
    }
  };

  deleteReminder = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      res.status(200).json({ success: true, deleted: await this.service.deleteReminder(id, user) });
    } catch (err) {
      next(err);
    }
  };

  listGoals = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json({ success: true, goals: await this.service.listGoals(user) });
    } catch (err) {
      next(err);
    }
  };

  saveGoal = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveGoalRequest(req.body);
      res.status(201).json({ success: true, goal: await this.service.saveGoal(input, user) });
    } catch (err) {
      next(err);
    }
  };

  deleteGoal = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      res.status(200).json({ success: true, deleted: await this.service.deleteGoal(id, user) });
    } catch (err) {
      next(err);
    }
  };

  listProjects = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json({ success: true, projects: await this.service.listProjects(user) });
    } catch (err) {
      next(err);
    }
  };

  saveProject = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveProjectRequest(req.body);
      res.status(201).json({ success: true, project: await this.service.saveProject(input, user) });
    } catch (err) {
      next(err);
    }
  };

  deleteProject = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      res.status(200).json({ success: true, deleted: await this.service.deleteProject(id, user) });
    } catch (err) {
      next(err);
    }
  };

  listNotes = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json({ success: true, notes: await this.service.listNotes(user) });
    } catch (err) {
      next(err);
    }
  };

  saveNote = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveNoteRequest(req.body);
      res.status(201).json({ success: true, note: await this.service.saveNote(input, user) });
    } catch (err) {
      next(err);
    }
  };

  deleteNote = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      res.status(200).json({ success: true, deleted: await this.service.deleteNote(id, user) });
    } catch (err) {
      next(err);
    }
  };

  reports = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      res.status(200).json(await this.service.buildReport(user));
    } catch (err) {
      next(err);
    }
  };
}
