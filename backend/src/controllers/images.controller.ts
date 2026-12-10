import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { ImageService } from '../services/image.service.ts';
import {
  validateAnalyzeImageRequest,
  validateBackgroundRemoveRequest,
  validateEditImageRequest,
  validateGenerateImageRequest,
  validateUpscaleRequest,
  validateVariationsRequest
} from '../utils/imageValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

function assertValidImageId(raw: unknown, label = 'image ID'): string {
  if (typeof raw !== 'string' || raw.trim().length === 0 || raw.trim().length > 128) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Invalid ${label}.`);
  }
  return raw.trim();
}

export class ImagesController {
  private readonly imageService: ImageService;
  private readonly env: BackendEnvironment;

  constructor(imageService: ImageService, env: BackendEnvironment) {
    this.imageService = imageService;
    this.env = env;
  }

  handleCapabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json({
        success: true,
        maxUploadBytes: this.env.maxImageUploadBytes,
        providers: this.imageService.getCapabilities()
      });
    } catch (err) {
      next(err);
    }
  };

  handleGenerate = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateGenerateImageRequest(req.body);
      const result = await this.imageService.generateImage(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleAnalyze = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateAnalyzeImageRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.imageService.analyzeImage(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleEdit = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateEditImageRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.imageService.editImage(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleVariations = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateVariationsRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.imageService.generateVariations(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleBackgroundRemove = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateBackgroundRemoveRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.imageService.removeBackground(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleUpscale = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateUpscaleRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.imageService.upscaleImage(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidImageId(req.params.jobId, 'job ID');
      const job = await this.imageService.getJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidImageId(req.params.jobId, 'job ID');
      const job = await this.imageService.cancelJob(user.uid, jobId);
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
      const favoritesOnly = String(req.query.favoritesOnly ?? 'false').toLowerCase() === 'true';
      const projectId =
        typeof req.query.projectId === 'string' && req.query.projectId.trim().length > 0
          ? req.query.projectId.trim().slice(0, 128)
          : undefined;

      const items = await this.imageService.listHistory(user.uid, limit, favoritesOnly, projectId);
      res.status(200).json({
        success: true,
        items
      });
    } catch (err) {
      next(err);
    }
  };

  handleToggleFavorite = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const imageId = assertValidImageId(req.params.id);
      const body = req.body as Record<string, unknown> | undefined;
      if (!body || typeof body.isFavorite !== 'boolean') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "isFavorite" must be a boolean.');
      }
      const updated = await this.imageService.setFavorite(user.uid, imageId, body.isFavorite);
      res.status(200).json({ success: true, item: updated });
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

      const imageId = assertValidImageId(req.params.id);
      await this.imageService.deleteHistoryItem(user.uid, imageId);
      res.status(200).json({ success: true, deletedId: imageId });
    } catch (err) {
      next(err);
    }
  };

  handleGetAsset = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const imageId = assertValidImageId(req.params.id);
      const asset = await this.imageService.getAsset(user.uid, imageId);
      if (!asset) {
        throw new AppHttpError(404, 'IMAGE_NOT_FOUND', 'Image binary asset not found.');
      }
      res.setHeader('Content-Type', asset.mimeType);
      res.setHeader('X-Content-Type-Options', 'nosniff');
      res.setHeader('Cache-Control', 'private, no-store');
      res.status(200).send(asset.buffer);
    } catch (err) {
      next(err);
    }
  };
}
