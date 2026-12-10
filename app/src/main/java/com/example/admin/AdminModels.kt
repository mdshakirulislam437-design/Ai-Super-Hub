package com.example.admin

import com.example.subscription.CreditAccountState
import com.example.subscription.CreditTransactionItem
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.SubscriptionPlanItem
import com.example.subscription.UserSubscriptionState

enum class AdminSection(val title: String) {
    OVERVIEW("Overview"),
    USERS("Users & Support"),
    SUPPORT("Support Queue"),
    PROVIDERS("AI Providers"),
    SUBSCRIPTIONS("Subscriptions"),
    PAYMENTS_CREDITS("Payments & Credits"),
    MODULES("AI Modules"),
    CONTENT("Content & Notices"),
    LOCALIZATION("Localization"),
    ANALYTICS("Analytics & Export"),
    HEALTH_LOGS("System Health & Logs"),
    SETTINGS("Admin Settings"),
    AUDIT_LOGS("Audit Logs"),
    SECURITY("Security & Backups")
}

data class AdminAuthStatus(
    val authenticatedUid: String = "",
    val emailRedacted: String? = null,
    val isAllowedAdmin: Boolean = false,
    val hasOwnerCredentialConfigured: Boolean = false,
    val envPasscodeConfigured: Boolean = false,
    val bootstrapAllowed: Boolean = false,
    val hasActiveSession: Boolean = false,
    val sessionExpiresAt: String? = null,
    val ownerUidMasked: String? = null,
    val securityNote: String = ""
)

data class AdminSessionInfo(
    val sessionToken: String,
    val sid: String,
    val uid: String,
    val issuedAt: String,
    val expiresAt: String,
    val ttlMinutes: Int
)

data class AdminProviderUsageSlice(
    val providerId: String,
    val displayName: String,
    val requestsCount: Int,
    val failuresCount: Int,
    val avgLatencyMs: Int,
    val healthStatus: String = "UNCONFIGURED"
)

data class AdminOverview(
    val generatedAt: String = "",
    val totalRegisteredUsers: Int? = null,
    val totalTrackedUsers: Int = 0,
    val activeUsers24h: Int = 0,
    val newRegistrations7d: Int = 0,
    val suspendedUsers: Int = 0,
    val directoryStatus: String = "",
    val activePaidSubscriptions: Int = 0,
    val totalTrackedSubscriptions: Int = 0,
    val planDistribution: Map<String, Int> = emptyMap(),
    val statusDistribution: Map<String, Int> = emptyMap(),
    val totalAiRequests: Int = 0,
    val failedAiRequests: Int = 0,
    val providerUsage: List<AdminProviderUsageSlice> = emptyList(),
    val totalCreditsRemaining: Int = 0,
    val totalCreditsSpent: Int = 0,
    val recentCreditAdjustments: Int = 0,
    val totalPaymentTransactions: Int = 0,
    val verifiedPaymentsCount: Int = 0,
    val pendingPaymentsCount: Int = 0,
    val failedPaymentsCount: Int = 0,
    val cancelledPaymentsCount: Int = 0,
    val refundedPaymentsCount: Int = 0,
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val refundedByCurrency: Map<String, Double> = emptyMap(),
    val paymentProviderEnabled: Boolean = false,
    val paymentProviderMode: String = "disabled",
    val unavailableMetrics: List<String> = emptyList(),
    val recentActivity: List<AdminActivityLog> = emptyList()
)

data class AdminUserSummary(
    val uid: String,
    val emailRedacted: String? = null,
    val status: String = "active",
    val suspensionReason: String? = null,
    val planId: String = "free",
    val subscriptionStatus: String = "active",
    val creditBalance: Int = 0,
    val requestCount: Int = 0,
    val createdAt: String = "",
    val lastActiveAt: String = ""
)

data class SupportRequestItem(
    val ticketId: String,
    val uid: String,
    val subject: String,
    val category: String,
    val message: String,
    val status: String,
    val adminResponse: String? = null,
    val handledBy: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class AdminUserDetail(
    val user: AdminUserSummary,
    val subscription: UserSubscriptionState,
    val credits: CreditAccountState,
    val recentCreditTransactions: List<CreditTransactionItem>,
    val recentPayments: List<PaymentTransactionItem>,
    val recentActivity: List<AdminActivityLog>,
    val supportRequests: List<SupportRequestItem>
)

data class AdminProviderItem(
    val providerId: String,
    val displayName: String,
    val enabled: Boolean,
    val hasApiKey: Boolean,
    val keyStatusLabel: String,
    val healthStatus: String,
    val configurationStatus: String,
    val defaultModelId: String,
    val availableModels: List<String>,
    val requestsCount: Int,
    val failuresCount: Int,
    val avgLatencyMs: Int,
    val lastCheckedAt: String? = null,
    val lastErrorCode: String? = null
)

data class StudioModuleConfig(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val maintenanceMode: Boolean,
    val maintenanceMessage: String = "",
    val updatedAt: String = "",
    val updatedBy: String = ""
)

data class CmsAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val severity: String = "info",
    val category: String = "announcement",
    val targetAudience: String = "all",
    val status: String = "draft",
    val previewConfirmed: Boolean = false,
    val authorUid: String = "",
    val scheduledAt: String? = null,
    val publishedAt: String? = null,
    val cancelledAt: String? = null,
    val updatedAt: String = ""
)

data class CmsHelpArticle(
    val id: String,
    val title: String,
    val category: String,
    val summary: String,
    val published: Boolean = true,
    val updatedAt: String = ""
)

data class CmsFaqItem(
    val id: String,
    val question: String,
    val answer: String,
    val category: String,
    val published: Boolean = true,
    val updatedAt: String = ""
)

data class CmsLegalLinks(
    val termsUrl: String = "",
    val privacyPolicyUrl: String = "",
    val supportEmail: String = "",
    val updatedAt: String = ""
)

data class CmsNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val targetSegment: String = "all",
    val active: Boolean = true,
    val createdAt: String = ""
)

data class CmsContentState(
    val announcements: List<CmsAnnouncement> = emptyList(),
    val maintenanceEnabled: Boolean = false,
    val maintenanceTitle: String = "",
    val maintenanceMessage: String = "",
    val maintenanceEstimatedEndAt: String? = null,
    val helpArticles: List<CmsHelpArticle> = emptyList(),
    val faqs: List<CmsFaqItem> = emptyList(),
    val legalLinks: CmsLegalLinks = CmsLegalLinks(),
    val inAppNotifications: List<CmsNotificationItem> = emptyList()
)

data class AnalyticsDailyPoint(
    val date: String,
    val newTrackedUsers: Int,
    val activeRequests: Int,
    val aiRequests: Int,
    val failedRequests: Int,
    val verifiedPayments: Int,
    val verifiedRevenueBdt: Double
)

data class AdminAnalyticsReport(
    val fromDate: String = "",
    val toDate: String = "",
    val totalTrackedUsers: Int = 0,
    val activeUsersInRange: Int = 0,
    val totalAiRequests: Int = 0,
    val totalFailedRequests: Int = 0,
    val totalSystemErrors: Int = 0,
    val totalCreditsRemaining: Int = 0,
    val totalCreditsSpent: Int = 0,
    val verifiedPaymentsCount: Int = 0,
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val failedPaymentsCount: Int = 0,
    val providerBreakdown: List<AdminProviderUsageSlice> = emptyList(),
    val subscriptionDistribution: Map<String, Int> = emptyMap(),
    val dailySeries: List<AnalyticsDailyPoint> = emptyList()
)

data class AdminSystemHealth(
    val timestamp: String = "",
    val backendStatus: String = "unknown",
    val serviceName: String = "",
    val appVersion: String = "",
    val nodeVersion: String = "",
    val environment: String = "",
    val uptimeSeconds: Long = 0L,
    val firestoreConfigured: Boolean = false,
    val firestoreProjectIdMasked: String? = null,
    val databaseStorageMode: String = "",
    val databaseConnectivityStatus: String = "",
    val databaseNote: String = "",
    val providersTotal: Int = 0,
    val providersConfigured: Int = 0,
    val providersEnabled: Int = 0,
    val providersUnconfigured: Int = 0,
    val videoJobs: Int = 0,
    val audioJobs: Int = 0,
    val subtitleJobs: Int = 0,
    val researchJobs: Int = 0,
    val unavailableExternalQueues: List<String> = emptyList(),
    val activeAdminSessions: Int = 0,
    val suspendedUsersCount: Int = 0,
    val securityEvents24h: Int = 0
)

data class SanitizedSystemLog(
    val id: String,
    val timestamp: String,
    val level: String,
    val category: String,
    val code: String,
    val method: String? = null,
    val endpoint: String? = null,
    val statusCode: Int? = null,
    val message: String = ""
)

data class AdminAppSettings(
    val appName: String = "AI Super Hub",
    val tagline: String = "",
    val defaultLanguage: String = "en",
    val enabledLanguages: List<String> = listOf("en"),
    val globalMaintenanceMode: Boolean = false,
    val maintenanceBanner: String = "",
    val notificationsEnabled: Boolean = true,
    val requirePreviewBeforeAnnouncementPublish: Boolean = true,
    val privacyRetentionDays: Int = 90,
    val sessionTtlMinutes: Int = 30,
    val updatedAt: String = "",
    val updatedBy: String = ""
)

data class AdminActivityLog(
    val id: String,
    val timestamp: String,
    val actorUid: String,
    val actorRole: String,
    val action: String,
    val targetType: String,
    val targetId: String? = null,
    val details: String = ""
)

data class AdminPaymentsBundle(
    val transactions: List<PaymentTransactionItem> = emptyList(),
    val countsByState: Map<String, Int> = emptyMap(),
    val recentCreditTransactions: List<CreditTransactionItem> = emptyList()
)

data class AdminSubscriptionsBundle(
    val plans: List<SubscriptionPlanItem> = emptyList(),
    val creditCosts: Map<String, Int> = emptyMap()
)

data class AdminLanguagePackItem(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val direction: String = "ltr",
    val script: String = "Latin",
    val enabled: Boolean = true,
    val published: Boolean = true,
    val reviewStatus: String = "partial",
    val completionPercent: Int = 0,
    val totalKeys: Int = 0,
    val coveredKeys: Int = 0,
    val isRecommended: Boolean = false,
    val keys: Map<String, String> = emptyMap(),
    val updatedAt: String = ""
)

data class AdminMissingTranslationKeyItem(
    val id: String,
    val languageCode: String,
    val key: String,
    val fallbackUsed: String,
    val source: String,
    val occurrences: Int,
    val lastSeenAt: String
)

data class AdminLocalizationOverview(
    val defaultLanguage: String = "en",
    val fallbackLanguage: String = "en",
    val totalPacks: Int = 0,
    val reviewedCount: Int = 0,
    val partialCount: Int = 0,
    val disabledCount: Int = 0,
    val packs: List<AdminLanguagePackItem> = emptyList(),
    val missingKeys: List<AdminMissingTranslationKeyItem> = emptyList()
)

data class AdminSupportOverview(
    val totalTickets: Int = 0,
    val openTickets: Int = 0,
    val inProgressTickets: Int = 0,
    val waitingForUserTickets: Int = 0,
    val resolvedTickets: Int = 0,
    val closedTickets: Int = 0,
    val urgentEscalatedTickets: Int = 0,
    val totalBugReports: Int = 0,
    val totalFeedbackItems: Int = 0,
    val averageRating: Double? = null,
    val activeAttachmentsCount: Int = 0,
    val humanSupportConfigured: Boolean = false,
    val honestStaffNote: String = ""
)

data class AdminInternalNoteItem(
    val noteId: String,
    val ticketId: String,
    val authorUidMasked: String = "",
    val authorRole: String = "support",
    val body: String,
    val createdAt: String = ""
)

data class AdminSupportTicketDetail(
    val ticket: com.example.support.SupportTicketSummary,
    val userEmailRedacted: String? = null,
    val assignedStaffUid: String? = null,
    val unreadForStaffCount: Int = 0,
    val messages: List<com.example.support.SupportMessageItem> = emptyList(),
    val internalNotes: List<AdminInternalNoteItem> = emptyList(),
    val activity: List<com.example.support.SupportActivityItem> = emptyList()
)
