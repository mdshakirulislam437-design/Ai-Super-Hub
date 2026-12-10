import type { NextFunction, Request, Response } from 'express';
import type { ResearchService } from '../services/research.service.ts';
import {
  validateAnalyzeRequest,
  validateCompareRequest,
  validateDeepResearchRequest,
  validatePlanRequest,
  validateQuickResearchRequest,
  validateReportRequest,
  validateResearchChatRequest,
  validateSearchRequest
} from '../utils/researchValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

function assertId(raw: unknown, label: string): string {
  if (typeof raw !== 'string' || raw.trim().length === 0 || raw.trim().length > 128) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Invalid ${label}.`);
  }
  return raw.trim();
}

export class ResearchController {
  private readonly researchService: ResearchService;

  constructor(researchService: ResearchService) {
    this.researchService = researchService;
  }

  handleCapabilities = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.researchService.getCapabilities());
    } catch (err) {
      next(err);
    }
  };

  handleSearch = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateSearchRequest(req.body);
      const result = await this.researchService.searchSources(validated, user);
      res.status(200).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };

  handlePlan = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validatePlanRequest(req.body);
      const plan = await this.researchService.generatePlan(validated, user);
      res.status(200).json({ success: true, plan });
    } catch (err) {
      next(err);
    }
  };

  handleQuick = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateQuickResearchRequest(req.body);
      const result = await this.researchService.quickResearch(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleDeep = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateDeepResearchRequest(req.body);
      const result = await this.researchService.deepResearch(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleAnalyze = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateAnalyzeRequest(req.body);
      const analysis = await this.researchService.analyzeFindings(validated, user);
      res.status(200).json({ success: true, analysis });
    } catch (err) {
      next(err);
    }
  };

  handleCompare = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateCompareRequest(req.body);
      const comparison = await this.researchService.compareSources(validated, user);
      res.status(200).json({ success: true, comparison });
    } catch (err) {
      next(err);
    }
  };

  handleReport = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateReportRequest(req.body);
      const report = await this.researchService.generateReport(validated, user);
      res.status(200).json({ success: true, report });
    } catch (err) {
      next(err);
    }
  };

  handleChat = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const validated = validateResearchChatRequest(req.body);
      const result = await this.researchService.researchChat(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const jobId = assertId(req.params.jobId, 'job ID');
      const job = await this.researchService.getJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const jobId = assertId(req.params.jobId, 'job ID');
      const job = await this.researchService.cancelJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handlePauseJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const jobId = assertId(req.params.jobId, 'job ID');
      const job = await this.researchService.pauseJob(user.uid, jobId);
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
      const items = await this.researchService.listHistory(user.uid, limit);
      res.status(200).json({ success: true, items });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      const id = assertId(req.params.id, 'research ID');
      await this.researchService.deleteHistoryItem(user.uid, id);
      res.status(200).json({ success: true, deletedId: id });
    } catch (err) {
      next(err);
    }
  };
}
