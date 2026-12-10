import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { TranslationService } from '../services/translation.service.ts';
import {
  validateDictionaryLookupRequest,
  validateTranslateDocumentRequest,
  validateTranslateImageRequest,
  validateTranslateTextRequest
} from '../utils/translationValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export class TranslationController {
  private readonly service: TranslationService;
  private readonly env: BackendEnvironment;

  constructor(service: TranslationService, env: BackendEnvironment) {
    this.service = service;
    this.env = env;
  }

  private requireUser(req: Request) {
    if (!req.authUser) {
      throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required.');
    }
    return req.authUser;
  }

  handleCapabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.service.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  handleTranslateText = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateTranslateTextRequest(req.body);
      const result = await this.service.translateText(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleTranslateDocument = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateTranslateDocumentRequest(req.body);
      const result = await this.service.translateDocument(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleTranslateImage = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateTranslateImageRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.service.translateImage(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleDictionaryLookup = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateDictionaryLookupRequest(req.body);
      const result = await this.service.lookupDictionary(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleListHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const items = await this.service.listHistory(user.uid);
      res.status(200).json({ success: true, items });
    } catch (err) {
      next(err);
    }
  };

  handleToggleFavoriteHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) throw new AppHttpError(400, 'INVALID_ID', 'Translation ID is required.');
      const item = await this.service.toggleFavoriteHistory(user.uid, id);
      res.status(200).json({ success: true, item });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) throw new AppHttpError(400, 'INVALID_ID', 'Translation ID is required.');
      await this.service.deleteHistory(user.uid, id);
      res.status(200).json({ success: true, deletedId: id });
    } catch (err) {
      next(err);
    }
  };

  handleClearHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const deletedCount = await this.service.clearHistory(user.uid);
      res.status(200).json({ success: true, deletedCount });
    } catch (err) {
      next(err);
    }
  };

  handleListVocabulary = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const items = await this.service.listVocabulary(user.uid);
      res.status(200).json({ success: true, items });
    } catch (err) {
      next(err);
    }
  };

  handleSaveVocabulary = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const item = await this.service.saveVocabulary(user.uid, req.body);
      res.status(201).json({ success: true, item });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteVocabulary = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) throw new AppHttpError(400, 'INVALID_ID', 'Vocabulary ID is required.');
      await this.service.deleteVocabulary(user.uid, id);
      res.status(200).json({ success: true, deletedId: id });
    } catch (err) {
      next(err);
    }
  };
}
