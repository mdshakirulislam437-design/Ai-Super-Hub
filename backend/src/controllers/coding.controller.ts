import type { NextFunction, Request, Response } from 'express';
import { CodingService } from '../services/coding.service.ts';
import {
  validateCodingApiRequest,
  validateCodingConvertRequest,
  validateCodingDebugRequest,
  validateCodingExplainRequest,
  validateCodingGenerateRequest,
  validateCodingProjectPlanRequest,
  validateCodingRefactorRequest,
  validateCodingRegexRequest,
  validateCodingReviewRequest,
  validateCodingSqlRequest
} from '../utils/codingValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

function requireAuthUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication is required for AI Coding Studio.');
  }
  return req.authUser;
}

export class CodingController {
  private readonly service: CodingService;

  constructor(service: CodingService) {
    this.service = service;
  }

  capabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.service.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  generate = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingGenerateRequest(req.body);
      res.status(200).json(await this.service.generateCode(input, user));
    } catch (err) {
      next(err);
    }
  };

  explain = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingExplainRequest(req.body);
      res.status(200).json(await this.service.explainCode(input, user));
    } catch (err) {
      next(err);
    }
  };

  debug = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingDebugRequest(req.body);
      res.status(200).json(await this.service.debugCode(input, user));
    } catch (err) {
      next(err);
    }
  };

  review = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingReviewRequest(req.body);
      res.status(200).json(await this.service.reviewCode(input, user));
    } catch (err) {
      next(err);
    }
  };

  refactor = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingRefactorRequest(req.body);
      res.status(200).json(await this.service.refactorCode(input, user));
    } catch (err) {
      next(err);
    }
  };

  convert = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingConvertRequest(req.body);
      res.status(200).json(await this.service.convertCode(input, user));
    } catch (err) {
      next(err);
    }
  };

  sql = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingSqlRequest(req.body);
      res.status(200).json(await this.service.sqlAssistant(input, user));
    } catch (err) {
      next(err);
    }
  };

  regex = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingRegexRequest(req.body);
      res.status(200).json(await this.service.regexAssistant(input, user));
    } catch (err) {
      next(err);
    }
  };

  apiAssistant = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingApiRequest(req.body);
      res.status(200).json(await this.service.apiAssistant(input, user));
    } catch (err) {
      next(err);
    }
  };

  projectPlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const input = validateCodingProjectPlanRequest(req.body);
      res.status(200).json(await this.service.projectPlan(input, user));
    } catch (err) {
      next(err);
    }
  };

  history = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const limit = Number(req.query.limit ?? 50) || 50;
      const items = await this.service.listHistory(user, limit);
      res.status(200).json({ success: true, items });
    } catch (err) {
      next(err);
    }
  };

  updateHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const body = (req.body ?? {}) as { title?: string; isFavorite?: boolean };
      const updated = await this.service.updateHistory(id, user, {
        title: typeof body.title === 'string' ? body.title : undefined,
        isFavorite: typeof body.isFavorite === 'boolean' ? body.isFavorite : undefined
      });
      res.status(200).json({ success: true, item: updated });
    } catch (err) {
      next(err);
    }
  };

  deleteHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireAuthUser(req);
      const id = String(req.params.id ?? '');
      const deleted = await this.service.deleteHistory(id, user);
      res.status(200).json({ success: true, deletedId: id, deleted });
    } catch (err) {
      next(err);
    }
  };
}
