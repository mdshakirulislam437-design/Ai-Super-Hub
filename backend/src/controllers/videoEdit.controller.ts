import type { NextFunction, Request, Response } from 'express';
import type { VideoEditService } from '../services/videoEdit.service.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  assertValidVideoEditId,
  validateVideoEditApplyRequest,
  validateVideoEditPlanRequest,
  validateVideoEditValidateRequest
} from '../utils/videoEditValidation.ts';

export class VideoEditController {
  private readonly service: VideoEditService;

  constructor(service: VideoEditService) {
    this.service = service;
  }

  handleCapabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.service.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  handlePlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateVideoEditPlanRequest(req.body);
      const result = await this.service.generatePlan(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleValidate = (req: Request, res: Response, next: NextFunction): void => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateVideoEditValidateRequest(req.body);
      const result = this.service.validatePlan(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleApply = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateVideoEditApplyRequest(req.body);
      const result = await this.service.applyApprovedPlan(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const jobId = assertValidVideoEditId(req.params.jobId, 'jobId');
      const job = await this.service.getJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const jobId = assertValidVideoEditId(req.params.jobId, 'jobId');
      const job = await this.service.cancelJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleListHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const rawLimit = req.query.limit ? Number.parseInt(String(req.query.limit), 10) : 50;
      const limit = Number.isFinite(rawLimit) ? Math.min(100, Math.max(1, rawLimit)) : 50;
      const projectId =
        typeof req.query.projectId === 'string' && req.query.projectId.trim()
          ? req.query.projectId.trim().slice(0, 128)
          : undefined;
      const items = await this.service.listHistory(user.uid, projectId, limit);
      res.status(200).json({ success: true, items });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const historyId = assertValidVideoEditId(req.params.historyId, 'historyId');
      await this.service.deleteHistory(user.uid, historyId);
      res.status(200).json({ success: true, deletedId: historyId });
    } catch (err) {
      next(err);
    }
  };
}
