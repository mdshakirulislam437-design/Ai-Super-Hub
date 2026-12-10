import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { TranscriptionService } from '../services/transcription.service.ts';
import {
  assertValidSubtitleJobId,
  parseMultipartFormData,
  validateTranscribePayload
} from '../utils/subtitleValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export class SubtitlesController {
  private readonly transcriptionService: TranscriptionService;
  private readonly env: BackendEnvironment;

  constructor(transcriptionService: TranscriptionService, env: BackendEnvironment) {
    this.transcriptionService = transcriptionService;
    this.env = env;
  }

  handleLanguages = (_req: Request, res: Response, next: NextFunction): void => {
    try {
      res.status(200).json(this.transcriptionService.getLanguagesAndCapabilities());
    } catch (err) {
      next(err);
    }
  };

  handleTranscribe = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const contentType = typeof req.headers['content-type'] === 'string'
        ? req.headers['content-type']
        : '';
      if (!contentType.toLowerCase().includes('multipart/form-data')) {
        throw new AppHttpError(
          415,
          'UNSUPPORTED_MEDIA_TYPE',
          'Content-Type must be multipart/form-data for media transcription.'
        );
      }

      const rawBody = Buffer.isBuffer(req.body) ? req.body : Buffer.alloc(0);
      const parsed = parseMultipartFormData(rawBody, contentType);
      const validated = validateTranscribePayload(parsed, this.env.maxAudioUploadBytes);
      const result = await this.transcriptionService.startTranscription(validated, user);
      res.status(202).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidSubtitleJobId(req.params.jobId);
      const job = await this.transcriptionService.getJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidSubtitleJobId(req.params.jobId);
      const job = await this.transcriptionService.cancelJob(user.uid, jobId);
      res.status(200).json({ success: true, job });
    } catch (err) {
      next(err);
    }
  };
}
