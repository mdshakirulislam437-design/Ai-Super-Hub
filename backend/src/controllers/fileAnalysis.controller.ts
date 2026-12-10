import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { FileAnalysisService } from '../services/fileAnalysis.service.ts';
import {
  sanitizeUploadFileName,
  validateAnalyzeFileRequest,
  validateAnalyzeImageFileRequest,
  validateCompareFilesRequest,
  validateFileChatRequest,
  validateRegisterFileRequest
} from '../utils/fileAnalysisValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export class FileAnalysisController {
  private readonly service: FileAnalysisService;
  private readonly env: BackendEnvironment;
  private readonly onUploadBlocked?: (uid: string, fileName: string, code: string, ip?: string) => void;

  constructor(
    service: FileAnalysisService,
    env: BackendEnvironment,
    onUploadBlocked?: (uid: string, fileName: string, code: string, ip?: string) => void
  ) {
    this.service = service;
    this.env = env;
    this.onUploadBlocked = onUploadBlocked;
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

  handleRegisterFile = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    let userUid = '';
    try {
      const user = this.requireUser(req);
      userUid = user.uid;
      const input = validateRegisterFileRequest(req.body);
      const file = await this.service.registerFile(input, user);
      res.status(201).json({ success: true, file });
    } catch (err) {
      if (userUid && err instanceof AppHttpError && this.onUploadBlocked) {
        const rawName =
          typeof (req.body as { fileName?: unknown })?.fileName === 'string'
            ? (req.body as { fileName: string }).fileName
            : 'unknown';
        this.onUploadBlocked(userUid, rawName, err.code, req.ip);
      }
      next(err);
    }
  };

  handleListFiles = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const data = await this.service.listFiles(user.uid);
      res.status(200).json({ success: true, ...data });
    } catch (err) {
      next(err);
    }
  };

  handleRenameFile = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const fileId = String(req.params.id ?? '').trim();
      if (!fileId) throw new AppHttpError(400, 'INVALID_ID', 'File ID is required.');
      const displayLabel = sanitizeUploadFileName((req.body as { displayLabel?: unknown })?.displayLabel);
      const file = await this.service.renameFile(user.uid, fileId, displayLabel);
      res.status(200).json({ success: true, file });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteFile = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const fileId = String(req.params.id ?? '').trim();
      if (!fileId) throw new AppHttpError(400, 'INVALID_ID', 'File ID is required.');
      await this.service.deleteFile(user.uid, fileId);
      res.status(200).json({ success: true, deletedId: fileId });
    } catch (err) {
      next(err);
    }
  };

  handleDownloadFile = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const fileId = String(req.params.id ?? '').trim();
      if (!fileId) throw new AppHttpError(400, 'INVALID_ID', 'File ID is required.');
      const file = await this.service.getFileForDownload(user.uid, fileId);
      res.setHeader('X-Content-Type-Options', 'nosniff');
      res.setHeader('Cache-Control', 'private, no-store');
      res.setHeader(
        'Content-Disposition',
        `attachment; filename="${file.serverFileName}"`
      );
      res.setHeader('Content-Type', 'text/plain; charset=utf-8');
      res.status(200).send(file.extractedText || '');
    } catch (err) {
      next(err);
    }
  };

  handleAnalyzeFile = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateAnalyzeFileRequest(req.body);
      const result = await this.service.analyzeFile(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleChatWithFiles = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateFileChatRequest(req.body);
      const result = await this.service.chatWithFiles(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleCompareFiles = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateCompareFilesRequest(req.body);
      const result = await this.service.compareFiles(input, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleAnalyzeImage = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const input = validateAnalyzeImageFileRequest(req.body, this.env.maxImageUploadBytes);
      const result = await this.service.analyzeImageFile(input, user);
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

  handleToggleSavedHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const historyId = String(req.params.id ?? '').trim();
      if (!historyId) throw new AppHttpError(400, 'INVALID_ID', 'History ID is required.');
      const item = await this.service.toggleSavedHistory(user.uid, historyId);
      res.status(200).json({ success: true, item });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteHistory = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = this.requireUser(req);
      const historyId = String(req.params.id ?? '').trim();
      if (!historyId) throw new AppHttpError(400, 'INVALID_ID', 'History ID is required.');
      await this.service.deleteHistory(user.uid, historyId);
      res.status(200).json({ success: true, deletedId: historyId });
    } catch (err) {
      next(err);
    }
  };
}
