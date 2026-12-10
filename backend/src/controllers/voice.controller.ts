import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { VoiceService } from '../services/voice.service.ts';
import { validateTtsRequest } from '../utils/audioValidation.ts';
import {
  parseMultipartFormData,
  validateTranscribePayload
} from '../utils/subtitleValidation.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  assertNoVoiceCloningRequested,
  assertValidVoiceId,
  validateVoiceTranslateRequest
} from '../utils/voiceValidation.ts';

export class VoiceController {
  private readonly voiceService: VoiceService;
  private readonly env: BackendEnvironment;

  constructor(voiceService: VoiceService, env: BackendEnvironment) {
    this.voiceService = voiceService;
    this.env = env;
  }

  handleCapabilities = (req: Request, res: Response, next: NextFunction): void => {
    try {
      const language = typeof req.query.language === 'string' ? req.query.language : undefined;
      const style = typeof req.query.style === 'string' ? req.query.style : undefined;
      res.status(200).json(this.voiceService.getCapabilities({ language, style }));
    } catch (err) {
      next(err);
    }
  };

  handleTranscribe = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const contentType = req.headers['content-type'] ?? '';
      if (!contentType.toLowerCase().includes('multipart/form-data')) {
        throw new AppHttpError(
          415,
          'UNSUPPORTED_MEDIA_TYPE',
          'Transcription upload requires multipart/form-data.'
        );
      }
      if (!Buffer.isBuffer(req.body)) {
        throw new AppHttpError(
          400,
          'INVALID_MULTIPART',
          'Audio upload payload could not be parsed.'
        );
      }

      const parsed = parseMultipartFormData(req.body, contentType);
      const validated = validateTranscribePayload(parsed, this.env.maxAudioUploadBytes);
      const result = await this.voiceService.transcribeVoice(validated, user);
      res.status(202).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleSynthesize = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      assertNoVoiceCloningRequested(req.body);
      const validated = validateTtsRequest(req.body, Boolean((req.body as { isPreview?: boolean } | undefined)?.isPreview));
      const result = await this.voiceService.synthesizeVoice(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleTranslate = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const validated = validateVoiceTranslateRequest(req.body);
      const result = await this.voiceService.translateTranscript(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidVoiceId(req.params.jobId);
      const result = await this.voiceService.getJob(user.uid, jobId);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleCancelJob = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidVoiceId(req.params.jobId);
      const result = await this.voiceService.cancelJob(user.uid, jobId);
      res.status(200).json(result);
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
      const kind = typeof req.query.kind === 'string' ? req.query.kind : undefined;
      const rawLimit = typeof req.query.limit === 'string' ? Number.parseInt(req.query.limit, 10) : 40;
      const limit = Number.isFinite(rawLimit) ? Math.max(1, Math.min(100, rawLimit)) : 40;

      const result = await this.voiceService.getHistory(user.uid, projectId, kind, limit);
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

      const historyId = assertValidVoiceId(req.params.historyId);
      const result = await this.voiceService.deleteHistory(user.uid, historyId);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleGetAsset = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const jobId = assertValidVoiceId(req.params.jobId);
      const asset = await this.voiceService.getAsset(user.uid, jobId);
      if (!asset) {
        throw new AppHttpError(404, 'AUDIO_ASSET_NOT_FOUND', 'Synthesized voice audio not found.');
      }
      res.setHeader('Content-Type', asset.mimeType);
      res.setHeader('Cache-Control', 'private, max-age=3600');
      res.status(200).send(asset.buffer);
    } catch (err) {
      next(err);
    }
  };
}
