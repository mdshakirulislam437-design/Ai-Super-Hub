import type { SupportTicketStatus } from './admin.types.ts';

export type HelpCenterCategoryId =
  | 'getting_started'
  | 'account_login'
  | 'ai_chat'
  | 'image_studio'
  | 'video_studio'
  | 'voice_studio'
  | 'research_studio'
  | 'coding_studio'
  | 'translation'
  | 'file_analysis'
  | 'writing_studio'
  | 'study_studio'
  | 'subscription_pricing'
  | 'payment_credit'
  | 'privacy_security'
  | 'faq';

export const ALL_HELP_CENTER_CATEGORIES: readonly HelpCenterCategoryId[] = [
  'getting_started',
  'account_login',
  'ai_chat',
  'image_studio',
  'video_studio',
  'voice_studio',
  'research_studio',
  'coding_studio',
  'translation',
  'file_analysis',
  'writing_studio',
  'study_studio',
  'subscription_pricing',
  'payment_credit',
  'privacy_security',
  'faq'
] as const;

export type SupportTicketPriority = 'low' | 'normal' | 'high' | 'urgent';

export type SupportEscalationReason =
  | 'account_security_incident'
  | 'verified_payment_dispute'
  | 'account_access_problem'
  | 'major_app_outage'
  | 'user_requested_human_help';

export type SupportMessageSenderType = 'user' | 'support_staff' | 'ai_assistant' | 'system';

export type BugReportCategory =
  | 'app_crash'
  | 'login_problem'
  | 'ai_response_error'
  | 'image_generation_error'
  | 'video_generation_error'
  | 'voice_error'
  | 'upload_failure'
  | 'payment_issue'
  | 'other_technical';

export type FeedbackType =
  | 'general_feedback'
  | 'feature_suggestion'
  | 'bug_report'
  | 'studio_rating'
  | 'support_satisfaction';

export interface HelpCenterCategoryDto {
  id: HelpCenterCategoryId;
  title: string;
  description: string;
  articleCount: number;
  languageCode: string;
  isFallback: boolean;
}

export interface HelpCenterArticleDto {
  id: string;
  category: HelpCenterCategoryId;
  categoryTitle: string;
  title: string;
  summary: string;
  body: string;
  tags: string[];
  languageCode: string;
  isFallback: boolean;
}

export interface SupportChannelAvailabilityDto {
  humanSupportConfigured: boolean;
  supportEmailConfigured: boolean;
  supportEmail: string | null;
  configuredResponseSlaText: string | null;
  honestStatusNote: string;
}

export interface SupportHelpCenterResponseDto {
  language: string;
  fallbackLanguage: string;
  isFallbackLanguage: boolean;
  categories: HelpCenterCategoryDto[];
  articles: HelpCenterArticleDto[];
  channelStatus: SupportChannelAvailabilityDto;
}

export interface SupportAttachmentRecord {
  attachmentId: string;
  ticketId: string;
  messageId: string;
  uid: string;
  originalName: string;
  serverFileName: string;
  extension: string;
  mimeType: string;
  sizeBytes: number;
  sha256: string;
  contentBase64: string;
  createdAt: string;
  expiresAt: string;
}

export interface SupportAttachmentPublicDto {
  attachmentId: string;
  ticketId: string;
  messageId: string;
  originalName: string;
  extension: string;
  mimeType: string;
  sizeBytes: number;
  createdAt: string;
  expiresAt: string;
}

export interface SupportMessageRecord {
  messageId: string;
  ticketId: string;
  senderType: SupportMessageSenderType;
  senderUidMasked: string | null;
  senderDisplayLabel: string;
  isAutomatedAi: boolean;
  body: string;
  attachments: SupportAttachmentPublicDto[];
  readByUserAt: string | null;
  readByStaffAt: string | null;
  createdAt: string;
}

export interface SupportInternalNoteRecord {
  noteId: string;
  ticketId: string;
  authorUidMasked: string;
  authorRole: string;
  body: string;
  createdAt: string;
}

export interface SupportTicketActivityEntry {
  id: string;
  ticketId: string;
  actorType: 'user' | 'support_staff' | 'system' | 'ai_assistant';
  actorUidMasked: string | null;
  action: string;
  details: string;
  timestamp: string;
}

export interface SupportTicketRecord {
  ticketId: string;
  uid: string;
  userEmailRedacted: string | null;
  subject: string;
  category: HelpCenterCategoryId | string;
  description: string;
  priority: SupportTicketPriority;
  status: SupportTicketStatus;
  escalated: boolean;
  escalationReason: SupportEscalationReason | null;
  assignedStaffUid: string | null;
  assignedStaffLabel: string | null;
  languageCode: string;
  source: 'ticket_form' | 'ai_escalation' | 'bug_report' | 'legacy_request';
  lastMessagePreview: string | null;
  lastMessageAt: string;
  unreadForUserCount: number;
  unreadForStaffCount: number;
  satisfactionRating: number | null;
  createdAt: string;
  updatedAt: string;
  resolvedAt: string | null;
  closedAt: string | null;
  retentionExpiresAt: string;
}

export interface SupportTicketDetailForUserDto {
  ticket: SupportTicketRecord;
  messages: SupportMessageRecord[];
  activity: SupportTicketActivityEntry[];
}

export interface SupportTicketDetailForStaffDto {
  ticket: SupportTicketRecord;
  messages: SupportMessageRecord[];
  internalNotes: SupportInternalNoteRecord[];
  activity: SupportTicketActivityEntry[];
}

export interface BugReportDiagnostics {
  appVersion: string;
  deviceOs: string;
  routeOrFeature: string;
  errorCode: string | null;
  languageCode: string;
}

export interface BugReportRecord {
  reportId: string;
  uid: string;
  category: BugReportCategory;
  title: string;
  description: string;
  priority: SupportTicketPriority;
  linkedTicketId: string | null;
  userConsentDiagnostics: boolean;
  diagnostics: BugReportDiagnostics | null;
  sensitiveDataStrippedCount: number;
  status: 'received' | 'triaged' | 'linked_to_ticket' | 'resolved';
  createdAt: string;
}

export interface FeedbackSubmissionRecord {
  feedbackId: string;
  uid: string;
  feedbackType: FeedbackType;
  rating: number | null;
  studioId: string | null;
  ticketId: string | null;
  comment: string;
  languageCode: string;
  dedupeHash: string;
  createdAt: string;
  reviewedByUidMasked: string | null;
  reviewedAt: string | null;
}

export interface AiSupportAssistantResponseDto {
  isAutomatedAi: true;
  automatedLabel: string;
  providerUsed: string | null;
  languageCode: string;
  isFallbackLanguage: boolean;
  answer: string;
  suggestedArticles: HelpCenterArticleDto[];
  escalationRecommended: boolean;
  suggestedEscalationReason: SupportEscalationReason | null;
  disclaimer: string;
}

export interface AdminSupportOverviewDto {
  totalTickets: number;
  openTickets: number;
  inProgressTickets: number;
  waitingForUserTickets: number;
  resolvedTickets: number;
  closedTickets: number;
  urgentEscalatedTickets: number;
  totalBugReports: number;
  totalFeedbackItems: number;
  averageRating: number | null;
  activeAttachmentsCount: number;
  humanSupportConfigured: boolean;
  honestStaffNote: string;
}
