import type { NextFunction, Request, Response } from 'express';
import type { BackendEnvironment } from '../config/environment.ts';
import type { ConversationStore } from '../services/conversation.store.ts';
import type { ChatAttachmentMeta } from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

function parseBoundedInt(raw: unknown, fallback: number, min: number, max: number): number {
  if (raw === undefined || raw === null || raw === '') return fallback;
  const parsed = Number.parseInt(String(raw), 10);
  if (!Number.isFinite(parsed)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Pagination limit must be an integer.');
  }
  return Math.min(max, Math.max(min, parsed));
}

function assertNonEmptyId(raw: unknown, field: string): string {
  if (typeof raw !== 'string' || raw.trim().length === 0 || raw.trim().length > 128) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Invalid ${field}.`);
  }
  return raw.trim();
}

export class ConversationsController {
  private readonly store: ConversationStore;
  private readonly env: BackendEnvironment;

  constructor(store: ConversationStore, env: BackendEnvironment) {
    this.store = store;
    this.env = env;
  }

  handleCreateConversation = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const body =
        req.body && typeof req.body === 'object' && !Array.isArray(req.body)
          ? (req.body as Record<string, unknown>)
          : {};

      if (body.title !== undefined && typeof body.title !== 'string') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "title" must be a string.');
      }
      if (body.selectedModel !== undefined && typeof body.selectedModel !== 'string') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "selectedModel" must be a string.');
      }
      if (body.selectedProvider !== undefined && typeof body.selectedProvider !== 'string') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "selectedProvider" must be a string.');
      }
      if (body.language !== undefined && typeof body.language !== 'string') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "language" must be a string.');
      }

      const created = await this.store.createConversation(user.uid, {
        id: typeof body.id === 'string' ? body.id : undefined,
        title: typeof body.title === 'string' ? body.title : undefined,
        selectedModel: typeof body.selectedModel === 'string' ? body.selectedModel : undefined,
        selectedProvider: typeof body.selectedProvider === 'string' ? body.selectedProvider : undefined,
        language: typeof body.language === 'string' ? body.language : undefined,
        isPinned: typeof body.isPinned === 'boolean' ? body.isPinned : undefined,
        isArchived: typeof body.isArchived === 'boolean' ? body.isArchived : undefined
      });

      res.status(201).json({ success: true, conversation: created });
    } catch (err) {
      next(err);
    }
  };

  handleListConversations = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const limit = parseBoundedInt(req.query.limit, 20, 1, 100);
      const cursor = typeof req.query.cursor === 'string' ? req.query.cursor.trim() : undefined;
      const includeArchived =
        String(req.query.includeArchived ?? 'false').toLowerCase() === 'true';

      const result = await this.store.listConversations(user.uid, {
        limit,
        cursor: cursor || undefined,
        includeArchived
      });

      res.status(200).json({
        success: true,
        conversations: result.items,
        nextCursor: result.nextCursor,
        hasMore: result.hasMore
      });
    } catch (err) {
      next(err);
    }
  };

  handleSearchConversations = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const query = typeof req.query.q === 'string' ? req.query.q.trim() : '';
      if (!query) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Query parameter "q" is required.');
      }
      const limit = parseBoundedInt(req.query.limit, 20, 1, 100);
      const results = await this.store.searchConversations(user.uid, query, limit);

      res.status(200).json({
        success: true,
        query,
        conversations: results
      });
    } catch (err) {
      next(err);
    }
  };

  handleGetConversation = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const conversationId = assertNonEmptyId(req.params.conversationId, 'conversationId');
      const conversation = await this.store.getConversation(user.uid, conversationId);
      res.status(200).json({ success: true, conversation });
    } catch (err) {
      next(err);
    }
  };

  handleUpdateConversation = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const conversationId = assertNonEmptyId(req.params.conversationId, 'conversationId');
      if (!req.body || typeof req.body !== 'object' || Array.isArray(req.body)) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
      }
      const body = req.body as Record<string, unknown>;

      if (body.title !== undefined) {
        if (typeof body.title !== 'string' || body.title.trim().length === 0) {
          throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "title" must be a non-empty string.');
        }
      }
      if (body.isPinned !== undefined && typeof body.isPinned !== 'boolean') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "isPinned" must be a boolean.');
      }
      if (body.isArchived !== undefined && typeof body.isArchived !== 'boolean') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "isArchived" must be a boolean.');
      }

      const updated = await this.store.updateConversation(user.uid, conversationId, {
        title: typeof body.title === 'string' ? body.title : undefined,
        isPinned: typeof body.isPinned === 'boolean' ? body.isPinned : undefined,
        isArchived: typeof body.isArchived === 'boolean' ? body.isArchived : undefined,
        selectedModel: typeof body.selectedModel === 'string' ? body.selectedModel : undefined,
        selectedProvider:
          typeof body.selectedProvider === 'string' ? body.selectedProvider : undefined,
        language: typeof body.language === 'string' ? body.language : undefined
      });

      res.status(200).json({ success: true, conversation: updated });
    } catch (err) {
      next(err);
    }
  };

  handleDeleteConversation = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const conversationId = assertNonEmptyId(req.params.conversationId, 'conversationId');
      await this.store.deleteConversation(user.uid, conversationId);
      res.status(200).json({ success: true, deletedId: conversationId });
    } catch (err) {
      next(err);
    }
  };

  handleAddMessage = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const conversationId = assertNonEmptyId(req.params.conversationId, 'conversationId');
      if (!req.body || typeof req.body !== 'object' || Array.isArray(req.body)) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
      }
      const body = req.body as Record<string, unknown>;

      const role = body.role;
      if (role !== 'user' && role !== 'assistant' && role !== 'system') {
        throw new AppHttpError(
          400,
          'INVALID_REQUEST',
          'Field "role" must be user, assistant, or system.'
        );
      }

      if (typeof body.content !== 'string' || body.content.trim().length === 0) {
        throw new AppHttpError(400, 'EMPTY_MESSAGE', 'Message content cannot be empty.');
      }
      const content = body.content.trim();
      if (content.length > this.env.maxMessageLength) {
        throw new AppHttpError(
          400,
          'MESSAGE_TOO_LONG',
          `Message exceeds maximum length of ${this.env.maxMessageLength} characters.`
        );
      }

      const attachments: ChatAttachmentMeta[] = [];
      if (Array.isArray(body.attachments)) {
        for (const att of body.attachments.slice(0, 10)) {
          if (
            att &&
            typeof att === 'object' &&
            typeof (att as ChatAttachmentMeta).name === 'string' &&
            typeof (att as ChatAttachmentMeta).mimeType === 'string' &&
            typeof (att as ChatAttachmentMeta).sizeBytes === 'number'
          ) {
            attachments.push({
              name: (att as ChatAttachmentMeta).name.slice(0, 200),
              mimeType: (att as ChatAttachmentMeta).mimeType.slice(0, 120),
              sizeBytes: Math.max(0, (att as ChatAttachmentMeta).sizeBytes)
            });
          }
        }
      }

      const saved = await this.store.addMessage(user.uid, conversationId, {
        clientMessageId:
          typeof body.clientMessageId === 'string' ? body.clientMessageId : undefined,
        role,
        content,
        model: typeof body.model === 'string' ? body.model : undefined,
        attachments,
        status:
          body.status === 'pending' || body.status === 'sent' || body.status === 'error'
            ? body.status
            : 'sent'
      });

      res.status(201).json({ success: true, message: saved });
    } catch (err) {
      next(err);
    }
  };

  handleListMessages = async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      const user = req.authUser;
      if (!user) throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');

      const conversationId = assertNonEmptyId(req.params.conversationId, 'conversationId');
      const limit = parseBoundedInt(req.query.limit, 50, 1, 200);
      const cursor = typeof req.query.cursor === 'string' ? req.query.cursor.trim() : undefined;

      const result = await this.store.listMessages(user.uid, conversationId, {
        limit,
        cursor: cursor || undefined
      });

      res.status(200).json({
        success: true,
        conversationId,
        messages: result.items,
        nextCursor: result.nextCursor,
        hasMore: result.hasMore
      });
    } catch (err) {
      next(err);
    }
  };
}
