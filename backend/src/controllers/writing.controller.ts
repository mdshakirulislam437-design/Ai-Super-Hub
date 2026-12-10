import type { NextFunction, Request, Response } from 'express';
import { WritingService } from '../services/writing.service.ts';
import type { WritingToolType } from '../types/writing.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  validateSaveDocumentRequest,
  validateUpdateDocumentRequest,
  validateWritingArticleRequest,
  validateWritingBlogRequest,
  validateWritingCvRequest,
  validateWritingDocumentRequest,
  validateWritingEmailRequest,
  validateWritingRewriteRequest,
  validateWritingSocialRequest,
  validateWritingStoryRequest
} from '../utils/writingValidation.ts';

function requireAuthUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required for AI Writing Studio.');
  }
  return req.authUser;
}

export class WritingController {
  private readonly service: WritingService;

  constructor(service: WritingService) {
    this.service = service;
  }

  capabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.service.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  article = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingArticleRequest(req.body);
      res.status(200).json(await this.service.generateArticle(input, user));
    } catch (err) {
      next(err);
    }
  };

  blog = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingBlogRequest(req.body);
      res.status(200).json(await this.service.generateBlog(input, user));
    } catch (err) {
      next(err);
    }
  };

  email = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingEmailRequest(req.body);
      res.status(200).json(await this.service.generateEmail(input, user));
    } catch (err) {
      next(err);
    }
  };

  social = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingSocialRequest(req.body);
      res.status(200).json(await this.service.generateSocial(input, user));
    } catch (err) {
      next(err);
    }
  };

  story = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingStoryRequest(req.body);
      res.status(200).json(await this.service.generateStory(input, user));
    } catch (err) {
      next(err);
    }
  };

  cv = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingCvRequest(req.body);
      res.status(200).json(await this.service.generateCv(input, user));
    } catch (err) {
      next(err);
    }
  };

  document = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingDocumentRequest(req.body);
      res.status(200).json(await this.service.generateDocument(input, user));
    } catch (err) {
      next(err);
    }
  };

  rewrite = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateWritingRewriteRequest(req.body);
      res.status(200).json(await this.service.rewriteText(input, user));
    } catch (err) {
      next(err);
    }
  };

  listDocuments = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const q = typeof req.query.q === 'string' ? req.query.q : undefined;
      const draftsOnly = req.query.draftsOnly === 'true';
      const favoritesOnly = req.query.favoritesOnly === 'true';
      const toolType = typeof req.query.toolType === 'string' ? (req.query.toolType as WritingToolType) : undefined;
      const limit = Number(req.query.limit ?? 50) || 50;
      const documents = await this.service.listDocuments(user, {
        q,
        draftsOnly,
        favoritesOnly,
        toolType,
        limit
      });
      res.status(200).json({ success: true, documents });
    } catch (err) {
      next(err);
    }
  };

  saveDocument = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateSaveDocumentRequest(req.body);
      const document = await this.service.saveUserDocument(input, user);
      res.status(201).json({ success: true, document });
    } catch (err) {
      next(err);
    }
  };

  updateDocument = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const patch = validateUpdateDocumentRequest(req.body);
      const document = await this.service.updateUserDocument(id, user, patch);
      res.status(200).json({ success: true, document });
    } catch (err) {
      next(err);
    }
  };

  deleteDocument = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const deleted = await this.service.deleteUserDocument(id, user);
      res.status(200).json({ success: true, deletedId: id, deleted });
    } catch (err) {
      next(err);
    }
  };
}
