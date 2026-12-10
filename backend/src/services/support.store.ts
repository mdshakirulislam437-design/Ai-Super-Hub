import type {
  BugReportRecord,
  FeedbackSubmissionRecord,
  SupportAttachmentRecord,
  SupportInternalNoteRecord,
  SupportMessageRecord,
  SupportTicketActivityEntry,
  SupportTicketRecord
} from '../types/support.types.ts';

export class InMemorySupportStore {
  private readonly tickets = new Map<string, SupportTicketRecord>();
  private readonly messagesByTicket = new Map<string, SupportMessageRecord[]>();
  private readonly notesByTicket = new Map<string, SupportInternalNoteRecord[]>();
  private readonly activityByTicket = new Map<string, SupportTicketActivityEntry[]>();
  private readonly attachmentsById = new Map<string, SupportAttachmentRecord>();
  private readonly bugReports = new Map<string, BugReportRecord>();
  private readonly feedbackItems = new Map<string, FeedbackSubmissionRecord>();
  private readonly rateWindowByUid = new Map<string, number[]>();

  saveTicket(ticket: SupportTicketRecord): SupportTicketRecord {
    const copy = { ...ticket };
    this.tickets.set(copy.ticketId, copy);
    return { ...copy };
  }

  getTicket(ticketId: string): SupportTicketRecord | undefined {
    const found = this.tickets.get(ticketId);
    return found ? { ...found } : undefined;
  }

  listTickets(uid?: string): SupportTicketRecord[] {
    return Array.from(this.tickets.values())
      .filter((t) => !uid || t.uid === uid)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .map((t) => ({ ...t }));
  }

  appendMessage(message: SupportMessageRecord): SupportMessageRecord {
    const existing = this.messagesByTicket.get(message.ticketId) ?? [];
    const copy = {
      ...message,
      attachments: message.attachments.map((a) => ({ ...a }))
    };
    existing.push(copy);
    this.messagesByTicket.set(message.ticketId, existing);
    return copy;
  }

  listMessages(ticketId: string): SupportMessageRecord[] {
    return (this.messagesByTicket.get(ticketId) ?? []).map((m) => ({
      ...m,
      attachments: m.attachments.map((a) => ({ ...a }))
    }));
  }

  markMessagesReadByUser(ticketId: string, readAtIso: string): number {
    const existing = this.messagesByTicket.get(ticketId);
    if (!existing) return 0;
    let marked = 0;
    for (const msg of existing) {
      if (msg.senderType !== 'user' && !msg.readByUserAt) {
        msg.readByUserAt = readAtIso;
        marked += 1;
      }
    }
    return marked;
  }

  markMessagesReadByStaff(ticketId: string, readAtIso: string): number {
    const existing = this.messagesByTicket.get(ticketId);
    if (!existing) return 0;
    let marked = 0;
    for (const msg of existing) {
      if (msg.senderType === 'user' && !msg.readByStaffAt) {
        msg.readByStaffAt = readAtIso;
        marked += 1;
      }
    }
    return marked;
  }

  appendInternalNote(note: SupportInternalNoteRecord): SupportInternalNoteRecord {
    const existing = this.notesByTicket.get(note.ticketId) ?? [];
    const copy = { ...note };
    existing.push(copy);
    this.notesByTicket.set(note.ticketId, existing);
    return { ...copy };
  }

  listInternalNotes(ticketId: string): SupportInternalNoteRecord[] {
    return (this.notesByTicket.get(ticketId) ?? []).map((n) => ({ ...n }));
  }

  appendActivity(entry: SupportTicketActivityEntry): SupportTicketActivityEntry {
    const existing = this.activityByTicket.get(entry.ticketId) ?? [];
    const copy = { ...entry };
    existing.push(copy);
    this.activityByTicket.set(entry.ticketId, existing);
    return { ...copy };
  }

  listActivity(ticketId: string): SupportTicketActivityEntry[] {
    return (this.activityByTicket.get(ticketId) ?? []).map((a) => ({ ...a }));
  }

  saveAttachment(record: SupportAttachmentRecord): SupportAttachmentRecord {
    const copy = { ...record };
    this.attachmentsById.set(copy.attachmentId, copy);
    return { ...copy };
  }

  getAttachment(attachmentId: string): SupportAttachmentRecord | undefined {
    const found = this.attachmentsById.get(attachmentId);
    return found ? { ...found } : undefined;
  }

  countActiveAttachments(): number {
    return this.attachmentsById.size;
  }

  purgeExpiredAttachments(nowIso: string): number {
    let removed = 0;
    for (const [id, att] of this.attachmentsById.entries()) {
      if (att.expiresAt <= nowIso) {
        this.attachmentsById.delete(id);
        removed += 1;
      }
    }
    return removed;
  }

  saveBugReport(report: BugReportRecord): BugReportRecord {
    const copy: BugReportRecord = {
      ...report,
      diagnostics: report.diagnostics ? { ...report.diagnostics } : null
    };
    this.bugReports.set(copy.reportId, copy);
    return {
      ...copy,
      diagnostics: copy.diagnostics ? { ...copy.diagnostics } : null
    };
  }

  listBugReports(uid?: string): BugReportRecord[] {
    return Array.from(this.bugReports.values())
      .filter((r) => !uid || r.uid === uid)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      .map((r) => ({
        ...r,
        diagnostics: r.diagnostics ? { ...r.diagnostics } : null
      }));
  }

  saveFeedback(item: FeedbackSubmissionRecord): FeedbackSubmissionRecord {
    const copy = { ...item };
    this.feedbackItems.set(copy.feedbackId, copy);
    return { ...copy };
  }

  listFeedback(uid?: string): FeedbackSubmissionRecord[] {
    return Array.from(this.feedbackItems.values())
      .filter((f) => !uid || f.uid === uid)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      .map((f) => ({ ...f }));
  }

  getFeedback(feedbackId: string): FeedbackSubmissionRecord | undefined {
    const found = this.feedbackItems.get(feedbackId);
    return found ? { ...found } : undefined;
  }

  checkAndRecordRateWindow(key: string, maxRequests: number, windowMs: number, nowMs: number): boolean {
    const entries = (this.rateWindowByUid.get(key) ?? []).filter((ts) => nowMs - ts < windowMs);
    if (entries.length >= maxRequests) {
      this.rateWindowByUid.set(key, entries);
      return false;
    }
    entries.push(nowMs);
    this.rateWindowByUid.set(key, entries);
    return true;
  }

  exportUserData(uid: string): {
    tickets: Array<{
      ticket: SupportTicketRecord;
      messages: SupportMessageRecord[];
      activity: SupportTicketActivityEntry[];
    }>;
    bugReports: BugReportRecord[];
    feedback: FeedbackSubmissionRecord[];
  } {
    const userTickets = this.listTickets(uid);
    return {
      tickets: userTickets.map((ticket) => ({
        ticket,
        messages: this.listMessages(ticket.ticketId),
        activity: this.listActivity(ticket.ticketId)
      })),
      bugReports: this.listBugReports(uid),
      feedback: this.listFeedback(uid)
    };
  }

  purgeUserForDeletion(
    uid: string,
    anonymizedId: string
  ): {
    anonymizedTickets: number;
    deletedAttachments: number;
    deletedBugReports: number;
    anonymizedFeedback: number;
  } {
    let anonymizedTickets = 0;
    let deletedAttachments = 0;
    let deletedBugReports = 0;
    let anonymizedFeedback = 0;

    for (const [id, att] of this.attachmentsById.entries()) {
      if (att.uid === uid) {
        this.attachmentsById.delete(id);
        deletedAttachments += 1;
      }
    }

    for (const [tid, ticket] of this.tickets.entries()) {
      if (ticket.uid === uid) {
        anonymizedTickets += 1;
        this.tickets.set(tid, {
          ...ticket,
          uid: anonymizedId,
          userEmailRedacted: null
        });
        const msgs = this.messagesByTicket.get(tid);
        if (msgs) {
          for (const msg of msgs) {
            if (msg.senderType === 'user') {
              msg.senderUidMasked = anonymizedId;
              msg.senderDisplayLabel = 'Deleted User';
            }
            msg.attachments = [];
          }
        }
      }
    }

    for (const [rid, report] of this.bugReports.entries()) {
      if (report.uid === uid) {
        this.bugReports.delete(rid);
        deletedBugReports += 1;
      }
    }

    for (const [fid, fb] of this.feedbackItems.entries()) {
      if (fb.uid === uid) {
        anonymizedFeedback += 1;
        this.feedbackItems.set(fid, {
          ...fb,
          uid: anonymizedId
        });
      }
    }

    return {
      anonymizedTickets,
      deletedAttachments,
      deletedBugReports,
      anonymizedFeedback
    };
  }
}
