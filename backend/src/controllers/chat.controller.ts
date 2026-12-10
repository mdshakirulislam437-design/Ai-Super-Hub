import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { ChatService } from '../services/chat.service.ts';
import type { ProvidersResponse } from '../types/api.types.ts';
import { AppHttpError, validateChatRequest } from '../utils/validation.ts';

export class ChatController {
  private readonly chatService: ChatService;
  private readonly env: BackendEnvironment;

  constructor(chatService: ChatService, env: BackendEnvironment) {
    this.chatService = chatService;
    this.env = env;
  }

  handleChat = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) {
        throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      }

      const validated = validateChatRequest(
        req.body,
        this.env.maxMessageLength,
        this.env.maxContextMessages,
        this.chatService.getDynamicProviderModelsMap()
      );

      if (validated.stream && this.env.enableStreaming) {
        await this.streamSseResponse(req, res, validated, user);
        return;
      }

      const result = await this.chatService.processChat(validated, user);
      res.status(200).json(result);
    } catch (err) {
      next(err);
    }
  };

  handleChatStream = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) {
        throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
      }

      const validated = validateChatRequest(
        req.body,
        this.env.maxMessageLength,
        this.env.maxContextMessages,
        this.chatService.getDynamicProviderModelsMap()
      );

      await this.streamSseResponse(req, res, { ...validated, stream: true }, user);
    } catch (err) {
      next(err);
    }
  };

  private async streamSseResponse(
    req: Request,
    res: Response,
    validated: ReturnType<typeof validateChatRequest>,
    user: NonNullable<Request['authUser']>
  ): Promise<void> {
    const abortController = new AbortController();
    const onClose = (): void => {
      if (!res.writableEnded) {
        abortController.abort();
      }
    };
    req.on('aborted', onClose);
    res.on('close', onClose);

    res.status(200);
    res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
    res.setHeader('Cache-Control', 'no-cache, no-transform');
    res.setHeader('Connection', 'keep-alive');
    res.setHeader('X-Accel-Buffering', 'no');
    res.flushHeaders?.();

    const writeSse = (payload: unknown): void => {
      if (!res.writableEnded && !abortController.signal.aborted) {
        res.write(`data: ${JSON.stringify(payload)}\n\n`);
      }
    };

    try {
      await this.chatService.processChatStream(validated, user, {
        abortSignal: abortController.signal,
        onChunk: (chunk) => writeSse(chunk)
      });
    } catch (err) {
      if (abortController.signal.aborted) {
        return;
      }
      const httpErr =
        err instanceof AppHttpError
          ? err
          : new AppHttpError(500, 'INTERNAL_ERROR', 'Streaming failed unexpectedly.');
      res.locals.errorCode = httpErr.code;
      writeSse({
        done: true,
        error: {
          code: httpErr.code,
          message: httpErr.message
        }
      });
    } finally {
      req.off('aborted', onClose);
      res.off('close', onClose);
      if (!res.writableEnded) {
        res.end();
      }
    }
  }

  handleGetProviders = (_req: Request, res: Response): void => {
    const payload: ProvidersResponse = {
      success: true,
      streamingEnabled: this.env.enableStreaming,
      providers: this.chatService.getProvidersStatus()
    };
    res.status(200).json(payload);
  };

  handleProbeProviders = async (_req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const providers = await this.chatService.probeAllProviders();
      const payload: ProvidersResponse = {
        success: true,
        streamingEnabled: this.env.enableStreaming,
        providers
      };
      res.status(200).json(payload);
    } catch (err) {
      next(err);
    }
  };
}
