import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { VideoService } from '../services/video.service.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  assertValidVideoId,
  validateImageToVideoRequest,
  validatePromptEnhanceRequest,
  validateStoryboardRequest,
  validateTextToVideoRequest
} from '../utils/videoValidation.ts';

export class VideosController {
  private readonly videoService: VideoService;
  private readonly env: BackendEnvironment;

  constructor(videoService: VideoService, env: BackendEnvironment) {
    this.videoService = videoService;
    this.env = env;
  }

  handleCapabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.videoService.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  handleGenerate = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateTextToVideoRequest(req.body);
      const result = await this.videoService.submitTextToVideo(validated, user);
      res.status(202).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleImageToVideo = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateImageToVideoRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.videoService.submitImageToVideo(validated, user);
      res.status(202).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleStoryboard = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateStoryboardRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.videoService.submitStoryboard(validated, user);
      res.status(202).json(result);
    } catch (err) {
      next(err);
    }
  };

  handlePollJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidVideoId(req.params.jobId);
      const job = await this.videoService.pollJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidVideoId(req.params.jobId);
      const job = await this.videoService.cancelJob(user.uid, jobId);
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

      const items = await this.videoService.listHistory(user.uid, projectId, limit);
      res.status(200).json({ success: true, items });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteHistory = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const generationId = assertValidVideoId(req.params.generationId);
      await this.videoService.deleteHistory(user.uid, generationId);
      res.status(200).json({ success: true, deletedId: generationId });
    } catch (err) {
      next(err);
    }
  };

  handlePromptEnhance = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validatePromptEnhanceRequest(req.body);
      const result = await this.videoService.enhancePrompt(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetAsset = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const generationId = assertValidVideoId(req.params.generationId);
      const asset = await this.videoService.getAsset(user.uid, generationId);
      if (!asset) {
        throw new AppHttpError(404, 'VIDEO_NOT_FOUND', 'Generated video asset not found.');
      }
      res.setHeader('Content-Type', asset.mimeType);
      res.setHeader('Cache-Control', 'private, max-age=3600');
      res.status(200).send(asset.buffer);
    } catch (err) {
      next(err);
    }
  };
}
