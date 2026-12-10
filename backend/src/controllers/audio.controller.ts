import type { NextFunction, Request, Response } from 'express';
import type { AudioService } from '../services/audio.service.ts';
import {
  assertValidAudioId,
  validateBatchTtsRequest,
  validateTtsRequest
} from '../utils/audioValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export class AudioController {
  private readonly audioService: AudioService;

  constructor(audioService: AudioService) {
    this.audioService = audioService;
  }

  handleVoices = (req: Request, res: Response, next: NextFunction): void => {
    try {
      const language = typeof req.query.language === 'string' ? req.query.language : undefined;
      const style = typeof req.query.style === 'string' ? req.query.style : undefined;
      res.status(200).json(this.audioService.getVoicesAndCapabilities({ language, style }));
    } catch (err) {
      next(err);
    }
  };

  handleSynthesizeTts = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateTtsRequest(req.body, false);
      const result = await this.audioService.synthesize(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleSynthesizeBatchTts = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateBatchTtsRequest(req.body);
      const result = await this.audioService.synthesizeBatch(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handlePreviewTts = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateTtsRequest(req.body, true);
      const result = await this.audioService.synthesize(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidAudioId(req.params.jobId);
      const job = await this.audioService.getJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidAudioId(req.params.jobId);
      const job = await this.audioService.cancelJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleGetHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const projectId =
        typeof req.query.projectId === 'string' && req.query.projectId.trim()
          ? req.query.projectId.trim().slice(0, 128)
          : undefined;
      const rawLimit = typeof req.query.limit === 'string' ? Number.parseInt(req.query.limit, 10) : 40;
      const limit = Number.isFinite(rawLimit) ? Math.max(1, Math.min(100, rawLimit)) : 40;
      const result = await this.audioService.getHistory(user.uid, projectId, limit);
      res.status(200).json(result);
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

      const generationId = assertValidAudioId(req.params.generationId);
      const result = await this.audioService.deleteHistory(user.uid, generationId);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetAsset = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidAudioId(req.params.jobId);
      const asset = await this.audioService.getAsset(user.uid, jobId);
      if (!asset) {
        throw new AppHttpError(404, 'AUDIO_ASSET_NOT_FOUND', 'Synthesized audio asset not found.');
      }
      res.setHeader('Content-Type', asset.mimeType);
      res.setHeader('Cache-Control', 'private, max-age=3600');
      res.status(200).send(asset.buffer);
    } catch (err) {
      next(err);
    }
  };
}
