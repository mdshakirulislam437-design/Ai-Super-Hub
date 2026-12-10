import { randomUUID } from 'node:crypto';
import type {
  ChatAttachmentMeta,
  ConversationDto,
  ConversationMessageDto
} from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface CreateConversationInput {
  id?: string;
  title?: string;
  selectedModel?: string;
  selectedProvider?: string;
  language?: string;
  isPinned?: boolean;
  isArchived?: boolean;
}

export interface UpdateConversationInput {
  title?: string;
  isPinned?: boolean;
  isArchived?: boolean;
  selectedModel?: string;
  selectedProvider?: string;
  language?: string;
}

export interface AddMessageInput {
  clientMessageId?: string;
  role: 'user' | 'assistant' | 'system';
  content: string;
  model?: string;
  attachments?: ChatAttachmentMeta[];
  status?: 'pending' | 'sent' | 'error';
}

export interface ListConversationsOptions {
  limit: number;
  cursor?: string;
  includeArchived?: boolean;
}

export interface ListMessagesOptions {
  limit: number;
  cursor?: string;
}

export interface ConversationStore {
  createConversation(userId: string, input: CreateConversationInput): Promise<ConversationDto>;
  listConversations(
    userId: string,
    options: ListConversationsOptions
  ): Promise<{ items: ConversationDto[]; nextCursor: string | null; hasMore: boolean }>;
  getConversation(userId: string, conversationId: string): Promise<ConversationDto>;
  updateConversation(
    userId: string,
    conversationId: string,
    input: UpdateConversationInput
  ): Promise<ConversationDto>;
  deleteConversation(userId: string, conversationId: string): Promise<void>;
  addMessage(
    userId: string,
    conversationId: string,
    input: AddMessageInput
  ): Promise<ConversationMessageDto>;
  listMessages(
    userId: string,
    conversationId: string,
    options: ListMessagesOptions
  ): Promise<{ items: ConversationMessageDto[]; nextCursor: string | null; hasMore: boolean }>;
  searchConversations(
    userId: string,
    query: string,
    limit: number
  ): Promise<ConversationDto[]>;
  deleteAllForUser?(userId: string): Promise<{ deletedConversations: number; deletedMessages: number }>;
  listAllForExport?(userId: string): Promise<Array<{ conversation: ConversationDto; messages: ConversationMessageDto[] }>>;
}

export function generateTitleFromFirstMessage(firstMessage: string, maxLength = 46): string {
  const normalized = firstMessage.replace(/\s+/g, ' ').trim();
  if (!normalized) return 'New Chat';
  if (normalized.length <= maxLength) return normalized;
  const clipped = normalized.slice(0, maxLength);
  const lastSpace = clipped.lastIndexOf(' ');
  const cleanPrefix = lastSpace >= Math.floor(maxLength / 2) ? clipped.slice(0, lastSpace) : clipped;
  return `${cleanPrefix}…`;
}

export class InMemoryConversationStore implements ConversationStore {
  private readonly conversations = new Map<string, ConversationDto>();
  private readonly messagesByConversation = new Map<string, ConversationMessageDto[]>();
  private clockCounter = 0;

  private nextIsoTimestamp(): string {
    const ms = Date.now() + this.clockCounter++;
    return new Date(ms).toISOString();
  }

  private assertOwnedConversation(userId: string, conversationId: string): ConversationDto {
    const existing = this.conversations.get(conversationId);
    if (!existing) {
      throw new AppHttpError(404, 'CONVERSATION_NOT_FOUND', 'Conversation not found.');
    }
    if (existing.userId !== userId) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You do not have access to this conversation.');
    }
    return existing;
  }

  async createConversation(userId: string, input: CreateConversationInput): Promise<ConversationDto> {
    const id = input.id?.trim() || randomUUID();
    const existing = this.conversations.get(id);
    if (existing) {
      if (existing.userId !== userId) {
        throw new AppHttpError(403, 'FORBIDDEN', 'Conversation identifier is not accessible.');
      }
      return existing;
    }

    const now = this.nextIsoTimestamp();
    const isArchived = Boolean(input.isArchived);
    const isPinned = isArchived ? false : Boolean(input.isPinned);

    const created: ConversationDto = {
      id,
      userId,
      title: input.title?.trim().slice(0, 80) || 'New Chat',
      lastMessage: '',
      messageCount: 0,
      selectedModel: input.selectedModel?.trim() || 'auto',
      selectedProvider: input.selectedProvider?.trim() || 'auto',
      language: input.language?.trim() || 'auto',
      isPinned,
      isArchived,
      createdAt: now,
      updatedAt: now
    };
    this.conversations.set(id, created);
    this.messagesByConversation.set(id, []);
    return created;
  }

  async listConversations(
    userId: string,
    options: ListConversationsOptions
  ): Promise<{ items: ConversationDto[]; nextCursor: string | null; hasMore: boolean }> {
    const userConvs = [...this.conversations.values()]
      .filter((c) => c.userId === userId && (options.includeArchived ? true : !c.isArchived))
      .sort((a, b) => {
        if (a.isPinned !== b.isPinned) return a.isPinned ? -1 : 1;
        return b.updatedAt.localeCompare(a.updatedAt) || b.id.localeCompare(a.id);
      });

    let startIdx = 0;
    if (options.cursor) {
      const idx = userConvs.findIndex((c) => c.id === options.cursor);
      if (idx >= 0) {
        startIdx = idx + 1;
      }
    }

    const slice = userConvs.slice(startIdx, startIdx + options.limit);
    const hasMore = startIdx + slice.length < userConvs.length;
    const nextCursor = hasMore ? (slice[slice.length - 1]?.id ?? null) : null;

    return { items: slice, nextCursor, hasMore };
  }

  async getConversation(userId: string, conversationId: string): Promise<ConversationDto> {
    return this.assertOwnedConversation(userId, conversationId);
  }

  async updateConversation(
    userId: string,
    conversationId: string,
    input: UpdateConversationInput
  ): Promise<ConversationDto> {
    const current = this.assertOwnedConversation(userId, conversationId);
    const nextArchived = input.isArchived !== undefined ? input.isArchived : current.isArchived;
    const nextPinned = nextArchived
      ? false
      : input.isPinned !== undefined
        ? input.isPinned
        : current.isPinned;

    const updated: ConversationDto = {
      ...current,
      title: input.title !== undefined ? input.title.trim().slice(0, 80) : current.title,
      isPinned: nextPinned,
      isArchived: nextArchived,
      selectedModel:
        input.selectedModel !== undefined ? input.selectedModel.trim() : current.selectedModel,
      selectedProvider:
        input.selectedProvider !== undefined ? input.selectedProvider.trim() : current.selectedProvider,
      language: input.language !== undefined ? input.language.trim() : current.language,
      updatedAt: this.nextIsoTimestamp()
    };
    this.conversations.set(conversationId, updated);
    return updated;
  }

  async deleteConversation(userId: string, conversationId: string): Promise<void> {
    this.assertOwnedConversation(userId, conversationId);
    this.conversations.delete(conversationId);
    this.messagesByConversation.delete(conversationId);
  }

  async addMessage(
    userId: string,
    conversationId: string,
    input: AddMessageInput
  ): Promise<ConversationMessageDto> {
    const conv = this.assertOwnedConversation(userId, conversationId);
    const list = this.messagesByConversation.get(conversationId) ?? [];
    const clientMessageId = input.clientMessageId?.trim() || randomUUID();

    // Duplicate prevention by clientMessageId
    const existing = list.find((m) => m.clientMessageId === clientMessageId);
    if (existing) {
      return existing;
    }

    const now = this.nextIsoTimestamp();
    const message: ConversationMessageDto = {
      id: clientMessageId,
      conversationId,
      clientMessageId,
      role: input.role,
      content: input.content,
      model: input.model?.trim() || conv.selectedModel,
      attachments: input.attachments ?? [],
      status: input.status ?? 'sent',
      timestamp: now
    };
    list.push(message);
    this.messagesByConversation.set(conversationId, list);

    const shouldAutoTitle =
      (conv.title === 'New Chat' || conv.title.trim() === '') &&
      conv.messageCount === 0 &&
      input.role === 'user';

    const updatedConv: ConversationDto = {
      ...conv,
      title: shouldAutoTitle ? generateTitleFromFirstMessage(input.content) : conv.title,
      lastMessage: input.content.slice(0, 300),
      messageCount: list.length,
      updatedAt: now
    };
    this.conversations.set(conversationId, updatedConv);
    return message;
  }

  async listMessages(
    userId: string,
    conversationId: string,
    options: ListMessagesOptions
  ): Promise<{ items: ConversationMessageDto[]; nextCursor: string | null; hasMore: boolean }> {
    this.assertOwnedConversation(userId, conversationId);
    const list = this.messagesByConversation.get(conversationId) ?? [];

    let startIdx = 0;
    if (options.cursor) {
      const idx = list.findIndex((m) => m.id === options.cursor);
      if (idx >= 0) {
        startIdx = idx + 1;
      }
    }

    const slice = list.slice(startIdx, startIdx + options.limit);
    const hasMore = startIdx + slice.length < list.length;
    const nextCursor = hasMore ? (slice[slice.length - 1]?.id ?? null) : null;
    return { items: slice, nextCursor, hasMore };
  }

  async searchConversations(
    userId: string,
    query: string,
    limit: number
  ): Promise<ConversationDto[]> {
    const q = query.trim().toLowerCase();
    if (!q) return [];

    const matched: ConversationDto[] = [];
    for (const conv of this.conversations.values()) {
      if (conv.userId !== userId) continue;
      const matchesMeta =
        conv.title.toLowerCase().includes(q) || conv.lastMessage.toLowerCase().includes(q);
      const msgs = this.messagesByConversation.get(conv.id) ?? [];
      const matchesMessage = msgs.some((m) => m.content.toLowerCase().includes(q));
      if (matchesMeta || matchesMessage) {
        matched.push(conv);
      }
    }

    matched.sort((a, b) => {
      if (a.isPinned !== b.isPinned) return a.isPinned ? -1 : 1;
      return b.updatedAt.localeCompare(a.updatedAt);
    });
    return matched.slice(0, limit);
  }

  async deleteAllForUser(
    userId: string
  ): Promise<{ deletedConversations: number; deletedMessages: number }> {
    let deletedConversations = 0;
    let deletedMessages = 0;
    for (const [id, conv] of this.conversations.entries()) {
      if (conv.userId === userId) {
        const msgs = this.messagesByConversation.get(id) ?? [];
        deletedMessages += msgs.length;
        this.messagesByConversation.delete(id);
        this.conversations.delete(id);
        deletedConversations += 1;
      }
    }
    return { deletedConversations, deletedMessages };
  }

  async listAllForExport(
    userId: string
  ): Promise<Array<{ conversation: ConversationDto; messages: ConversationMessageDto[] }>> {
    const out: Array<{ conversation: ConversationDto; messages: ConversationMessageDto[] }> = [];
    for (const conv of this.conversations.values()) {
      if (conv.userId === userId) {
        const msgs = (this.messagesByConversation.get(conv.id) ?? []).map((m) => ({ ...m }));
        out.push({ conversation: { ...conv }, messages: msgs });
      }
    }
    out.sort((a, b) => b.conversation.updatedAt.localeCompare(a.conversation.updatedAt));
    return out;
  }
}
