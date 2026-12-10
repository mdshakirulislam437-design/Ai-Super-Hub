package com.example.network

import com.example.admin.AdminActivityLog
import com.example.admin.AdminAnalyticsReport
import com.example.admin.AdminAppSettings
import com.example.admin.AdminAuthStatus
import com.example.admin.AdminOverview
import com.example.admin.AdminPaymentsBundle
import com.example.admin.AdminProviderItem
import com.example.admin.AdminProviderUsageSlice
import com.example.admin.AdminSessionInfo
import com.example.admin.AdminSubscriptionsBundle
import com.example.admin.AdminSystemHealth
import com.example.admin.AdminUserDetail
import com.example.admin.AdminUserSummary
import com.example.admin.AnalyticsDailyPoint
import com.example.admin.CmsAnnouncement
import com.example.admin.CmsContentState
import com.example.admin.CmsFaqItem
import com.example.admin.CmsHelpArticle
import com.example.admin.CmsLegalLinks
import com.example.admin.CmsNotificationItem
import com.example.admin.SanitizedSystemLog
import com.example.admin.StudioModuleConfig
import com.example.admin.SupportRequestItem
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AdminPasscodeApiRequest(val passcode: String)

@JsonClass(generateAdapter = true)
data class AdminUserStatusApiRequest(val status: String, val reason: String)

@JsonClass(generateAdapter = true)
data class AdminSupportUpdateApiRequest(val status: String, val adminResponse: String? = null)

@JsonClass(generateAdapter = true)
data class AdminProviderUpdateApiRequest(
    val enabled: Boolean? = null,
    val defaultModelId: String? = null,
    val displayName: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminModuleUpdateApiRequest(
    val enabled: Boolean? = null,
    val maintenanceMode: Boolean? = null,
    val maintenanceMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminAnnouncementCreateApiRequest(
    val title: String,
    val body: String,
    val severity: String,
    val category: String = "announcement",
    val targetAudience: String = "all",
    val scheduledAt: String? = null,
    val publish: Boolean,
    val previewConfirmed: Boolean
)

@JsonClass(generateAdapter = true)
data class AdminAnnouncementEditApiRequest(
    val title: String? = null,
    val body: String? = null,
    val severity: String? = null,
    val category: String? = null,
    val targetAudience: String? = null,
    val scheduledAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminAnnouncementPublishApiRequest(
    val status: String,
    val previewConfirmed: Boolean,
    val scheduledAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminMaintenanceNoticeApiRequest(
    val enabled: Boolean,
    val title: String,
    val message: String,
    val estimatedEndAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminFaqApiRequest(
    val id: String? = null,
    val question: String,
    val answer: String,
    val category: String,
    val published: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AdminHelpArticleApiRequest(
    val id: String? = null,
    val title: String,
    val category: String,
    val summary: String,
    val published: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AdminLegalLinksApiRequest(
    val termsUrl: String? = null,
    val privacyPolicyUrl: String? = null,
    val supportEmail: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminNotificationApiRequest(
    val title: String,
    val message: String,
    val targetSegment: String,
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AdminSettingsUpdateApiRequest(
    val appName: String? = null,
    val tagline: String? = null,
    val defaultLanguage: String? = null,
    val enabledLanguages: List<String>? = null,
    val globalMaintenanceMode: Boolean? = null,
    val maintenanceBanner: String? = null,
    val notificationsEnabled: Boolean? = null,
    val requirePreviewBeforeAnnouncementPublish: Boolean? = null,
    val privacyRetentionDays: Int? = null,
    val sessionTtlMinutes: Int? = null
)

@JsonClass(generateAdapter = true)
data class AdminUserSubManageApiRequest(
    val status: String? = null,
    val expirationDate: String? = null,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class AdminAuthStatusDto(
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

@JsonClass(generateAdapter = true)
data class AdminAuthStatusApiResponse(
    val success: Boolean = false,
    val auth: AdminAuthStatusDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminSessionDto(
    val sessionToken: String = "",
    val sid: String = "",
    val uid: String = "",
    val issuedAt: String = "",
    val expiresAt: String = "",
    val ttlMinutes: Int = 30
)

@JsonClass(generateAdapter = true)
data class AdminSessionApiResponse(
    val success: Boolean = false,
    val session: AdminSessionDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminActivityLogDto(
    val id: String = "",
    val timestamp: String = "",
    val actorUid: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String? = null,
    val details: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminOverviewUsersDto(
    val totalRegisteredUsers: Int? = null,
    val totalTrackedUsers: Int = 0,
    val activeUsers24h: Int = 0,
    val newRegistrations7d: Int = 0,
    val suspendedUsers: Int = 0,
    val directoryStatus: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminOverviewSubsDto(
    val activePaidSubscriptions: Int = 0,
    val totalTrackedSubscriptions: Int = 0,
    val distribution: Map<String, Int> = emptyMap(),
    val byStatus: Map<String, Int> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class AdminProviderUsageSliceDto(
    val providerId: String = "",
    val displayName: String = "",
    val requestsCount: Int = 0,
    val failuresCount: Int = 0,
    val avgLatencyMs: Int = 0,
    val healthStatus: String = "UNCONFIGURED"
)

@JsonClass(generateAdapter = true)
data class AdminOverviewAiDto(
    val totalRequests: Int = 0,
    val failedRequests: Int = 0,
    val byProvider: List<AdminProviderUsageSliceDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminOverviewCreditsDto(
    val totalRemainingAcrossUsers: Int = 0,
    val totalSpentAcrossUsers: Int = 0,
    val recentAdjustmentsCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class AdminOverviewPaymentsDto(
    val totalTransactions: Int = 0,
    val verifiedCount: Int = 0,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val cancelledCount: Int = 0,
    val refundedCount: Int = 0,
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val refundedByCurrency: Map<String, Double> = emptyMap(),
    val providerEnabled: Boolean = false,
    val providerMode: String = "disabled"
)

@JsonClass(generateAdapter = true)
data class AdminOverviewDto(
    val generatedAt: String = "",
    val users: AdminOverviewUsersDto = AdminOverviewUsersDto(),
    val subscriptions: AdminOverviewSubsDto = AdminOverviewSubsDto(),
    val aiUsage: AdminOverviewAiDto = AdminOverviewAiDto(),
    val credits: AdminOverviewCreditsDto = AdminOverviewCreditsDto(),
    val payments: AdminOverviewPaymentsDto = AdminOverviewPaymentsDto(),
    val unavailableMetrics: List<String> = emptyList(),
    val recentActivity: List<AdminActivityLogDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminOverviewApiResponse(
    val success: Boolean = false,
    val overview: AdminOverviewDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminUserSummaryDto(
    val uid: String = "",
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

@JsonClass(generateAdapter = true)
data class AdminUsersListApiResponse(
    val success: Boolean = false,
    val users: List<AdminUserSummaryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminUserStatusApiResponse(
    val success: Boolean = false,
    val user: AdminUserSummaryDto? = null
)

@JsonClass(generateAdapter = true)
data class SupportRequestDto(
    val ticketId: String = "",
    val uid: String = "",
    val subject: String = "",
    val category: String = "",
    val message: String = "",
    val status: String = "open",
    val adminResponse: String? = null,
    val handledBy: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminUserDetailDto(
    val user: AdminUserSummaryDto = AdminUserSummaryDto(),
    val subscription: UserSubscriptionApiDto = UserSubscriptionApiDto(),
    val credits: UserCreditAccountApiDto = UserCreditAccountApiDto(),
    val recentCreditTransactions: List<CreditTransactionApiDto> = emptyList(),
    val recentPayments: List<PaymentTransactionFullApiDto> = emptyList(),
    val recentActivity: List<AdminActivityLogDto> = emptyList(),
    val supportRequests: List<SupportRequestDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminUserDetailApiResponse(
    val success: Boolean = false,
    val detail: AdminUserDetailDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportListApiResponse(
    val success: Boolean = false,
    val requests: List<SupportRequestDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminSupportMutationApiResponse(
    val success: Boolean = false,
    val request: SupportRequestDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminProviderItemDto(
    val providerId: String = "",
    val displayName: String = "",
    val enabled: Boolean = true,
    val hasApiKey: Boolean = false,
    val keyStatusLabel: String = "",
    val healthStatus: String = "UNCONFIGURED",
    val configurationStatus: String = "",
    val defaultModelId: String = "",
    val availableModels: List<String> = emptyList(),
    val requestsCount: Int = 0,
    val failuresCount: Int = 0,
    val avgLatencyMs: Int = 0,
    val lastCheckedAt: String? = null,
    val lastErrorCode: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminProvidersListApiResponse(
    val success: Boolean = false,
    val providers: List<AdminProviderItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminProviderMutationApiResponse(
    val success: Boolean = false,
    val provider: AdminProviderItemDto? = null
)

@JsonClass(generateAdapter = true)
data class StudioModuleConfigDto(
    val id: String = "",
    val name: String = "",
    val enabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val updatedAt: String = "",
    val updatedBy: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminModulesListApiResponse(
    val success: Boolean = false,
    val modules: List<StudioModuleConfigDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminModuleMutationApiResponse(
    val success: Boolean = false,
    val module: StudioModuleConfigDto? = null
)

@JsonClass(generateAdapter = true)
data class CmsAnnouncementDto(
    val id: String = "",
    val title: String = "",
    val body: String = "",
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

@JsonClass(generateAdapter = true)
data class CmsMaintenanceDto(
    val enabled: Boolean = false,
    val title: String = "",
    val message: String = "",
    val estimatedEndAt: String? = null,
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CmsHelpArticleDto(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val summary: String = "",
    val published: Boolean = true,
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CmsFaqDto(
    val id: String = "",
    val question: String = "",
    val answer: String = "",
    val category: String = "",
    val published: Boolean = true,
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CmsLegalLinksDto(
    val termsUrl: String = "",
    val privacyPolicyUrl: String = "",
    val supportEmail: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CmsNotificationDto(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val targetSegment: String = "all",
    val active: Boolean = true,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CmsContentDto(
    val announcements: List<CmsAnnouncementDto> = emptyList(),
    val maintenanceNotice: CmsMaintenanceDto = CmsMaintenanceDto(),
    val helpArticles: List<CmsHelpArticleDto> = emptyList(),
    val faqs: List<CmsFaqDto> = emptyList(),
    val legalLinks: CmsLegalLinksDto = CmsLegalLinksDto(),
    val inAppNotifications: List<CmsNotificationDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminCmsContentApiResponse(
    val success: Boolean = false,
    val content: CmsContentDto? = null
)

@JsonClass(generateAdapter = true)
data class AnalyticsDailyBucketDto(
    val date: String = "",
    val newTrackedUsers: Int = 0,
    val activeRequests: Int = 0,
    val aiRequests: Int = 0,
    val failedRequests: Int = 0,
    val verifiedPayments: Int = 0,
    val verifiedRevenueBdt: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class AnalyticsSummaryDto(
    val totalTrackedUsers: Int = 0,
    val activeUsersInRange: Int = 0,
    val totalAiRequests: Int = 0,
    val totalFailedRequests: Int = 0,
    val totalSystemErrors: Int = 0,
    val totalCreditsRemaining: Int = 0,
    val totalCreditsSpent: Int = 0,
    val verifiedPaymentsCount: Int = 0,
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val failedPaymentsCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class AdminAnalyticsDto(
    val fromDate: String = "",
    val toDate: String = "",
    val summary: AnalyticsSummaryDto = AnalyticsSummaryDto(),
    val providerBreakdown: List<AdminProviderUsageSliceDto> = emptyList(),
    val subscriptionDistribution: Map<String, Int> = emptyMap(),
    val dailySeries: List<AnalyticsDailyBucketDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminAnalyticsApiResponse(
    val success: Boolean = false,
    val report: AdminAnalyticsDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminSystemDatabaseDto(
    val firestoreConfigured: Boolean = false,
    val firestoreProjectIdMasked: String? = null,
    val storageMode: String = "",
    val connectivityStatus: String = "",
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminSystemProvidersSummaryDto(
    val total: Int = 0,
    val configured: Int = 0,
    val enabled: Int = 0,
    val unconfigured: Int = 0
)

@JsonClass(generateAdapter = true)
data class AdminSystemJobsDto(
    val videoJobs: Int = 0,
    val audioJobs: Int = 0,
    val subtitleJobs: Int = 0,
    val researchJobs: Int = 0,
    val unavailableExternalQueues: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminSystemSecuritySummaryDto(
    val activeAdminSessions: Int = 0,
    val suspendedUsersCount: Int = 0,
    val securityEvents24h: Int = 0
)

@JsonClass(generateAdapter = true)
data class AdminSystemHealthDto(
    val timestamp: String = "",
    val backendStatus: String = "",
    val serviceName: String = "",
    val appVersion: String = "",
    val nodeVersion: String = "",
    val environment: String = "",
    val uptimeSeconds: Long = 0L,
    val database: AdminSystemDatabaseDto = AdminSystemDatabaseDto(),
    val providersSummary: AdminSystemProvidersSummaryDto = AdminSystemProvidersSummaryDto(),
    val backgroundJobs: AdminSystemJobsDto = AdminSystemJobsDto(),
    val securitySummary: AdminSystemSecuritySummaryDto = AdminSystemSecuritySummaryDto()
)

@JsonClass(generateAdapter = true)
data class AdminSystemHealthApiResponse(
    val success: Boolean = false,
    val health: AdminSystemHealthDto? = null
)

@JsonClass(generateAdapter = true)
data class SanitizedSystemLogDto(
    val id: String = "",
    val timestamp: String = "",
    val level: String = "",
    val category: String = "",
    val code: String = "",
    val method: String? = null,
    val endpoint: String? = null,
    val statusCode: Int? = null,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminSystemLogsApiResponse(
    val success: Boolean = false,
    val logs: List<SanitizedSystemLogDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminAppSettingsDto(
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

@JsonClass(generateAdapter = true)
data class AdminAppSettingsApiResponse(
    val success: Boolean = false,
    val settings: AdminAppSettingsDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminAuditLogsApiResponse(
    val success: Boolean = false,
    val auditLogs: List<AdminActivityLogDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminPaymentsBundleApiResponse(
    val success: Boolean = false,
    val transactions: List<PaymentTransactionFullApiDto> = emptyList(),
    val countsByState: Map<String, Int> = emptyMap(),
    val recentCreditTransactions: List<CreditTransactionApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminSubscriptionsBundleApiResponse(
    val success: Boolean = false,
    val plans: List<SubscriptionPlanApiDto> = emptyList(),
    val creditCosts: CreditCostConfigApiDto = CreditCostConfigApiDto()
)

fun AdminAuthStatusDto.toDomain() = AdminAuthStatus(
    authenticatedUid = authenticatedUid,
    emailRedacted = emailRedacted,
    isAllowedAdmin = isAllowedAdmin,
    hasOwnerCredentialConfigured = hasOwnerCredentialConfigured,
    envPasscodeConfigured = envPasscodeConfigured,
    bootstrapAllowed = bootstrapAllowed,
    hasActiveSession = hasActiveSession,
    sessionExpiresAt = sessionExpiresAt,
    ownerUidMasked = ownerUidMasked,
    securityNote = securityNote
)

fun AdminSessionDto.toDomain() = AdminSessionInfo(
    sessionToken = sessionToken,
    sid = sid,
    uid = uid,
    issuedAt = issuedAt,
    expiresAt = expiresAt,
    ttlMinutes = ttlMinutes
)

fun AdminActivityLogDto.toDomain() = AdminActivityLog(
    id = id,
    timestamp = timestamp,
    actorUid = actorUid,
    actorRole = actorRole,
    action = action,
    targetType = targetType,
    targetId = targetId,
    details = details
)

fun AdminOverviewDto.toDomain() = AdminOverview(
    generatedAt = generatedAt,
    totalRegisteredUsers = users.totalRegisteredUsers,
    totalTrackedUsers = users.totalTrackedUsers,
    activeUsers24h = users.activeUsers24h,
    newRegistrations7d = users.newRegistrations7d,
    suspendedUsers = users.suspendedUsers,
    directoryStatus = users.directoryStatus,
    activePaidSubscriptions = subscriptions.activePaidSubscriptions,
    totalTrackedSubscriptions = subscriptions.totalTrackedSubscriptions,
    planDistribution = subscriptions.distribution,
    statusDistribution = subscriptions.byStatus,
    totalAiRequests = aiUsage.totalRequests,
    failedAiRequests = aiUsage.failedRequests,
    providerUsage = aiUsage.byProvider.map {
        AdminProviderUsageSlice(
            providerId = it.providerId,
            displayName = it.displayName,
            requestsCount = it.requestsCount,
            failuresCount = it.failuresCount,
            avgLatencyMs = it.avgLatencyMs,
            healthStatus = it.healthStatus
        )
    },
    totalCreditsRemaining = credits.totalRemainingAcrossUsers,
    totalCreditsSpent = credits.totalSpentAcrossUsers,
    recentCreditAdjustments = credits.recentAdjustmentsCount,
    totalPaymentTransactions = payments.totalTransactions,
    verifiedPaymentsCount = payments.verifiedCount,
    pendingPaymentsCount = payments.pendingCount,
    failedPaymentsCount = payments.failedCount,
    cancelledPaymentsCount = payments.cancelledCount,
    refundedPaymentsCount = payments.refundedCount,
    verifiedRevenueByCurrency = payments.verifiedRevenueByCurrency,
    refundedByCurrency = payments.refundedByCurrency,
    paymentProviderEnabled = payments.providerEnabled,
    paymentProviderMode = payments.providerMode,
    unavailableMetrics = unavailableMetrics,
    recentActivity = recentActivity.map { it.toDomain() }
)

fun AdminUserSummaryDto.toDomain() = AdminUserSummary(
    uid = uid,
    emailRedacted = emailRedacted,
    status = status,
    suspensionReason = suspensionReason,
    planId = planId,
    subscriptionStatus = subscriptionStatus,
    creditBalance = creditBalance,
    requestCount = requestCount,
    createdAt = createdAt,
    lastActiveAt = lastActiveAt
)

fun SupportRequestDto.toDomain() = SupportRequestItem(
    ticketId = ticketId,
    uid = uid,
    subject = subject,
    category = category,
    message = message,
    status = status,
    adminResponse = adminResponse,
    handledBy = handledBy,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun AdminUserDetailDto.toDomain() = AdminUserDetail(
    user = user.toDomain(),
    subscription = subscription.toDomain(),
    credits = credits.toDomain(),
    recentCreditTransactions = recentCreditTransactions.map { it.toDomain() },
    recentPayments = recentPayments.map { it.toDomain() },
    recentActivity = recentActivity.map { it.toDomain() },
    supportRequests = supportRequests.map { it.toDomain() }
)

fun AdminProviderItemDto.toDomain() = AdminProviderItem(
    providerId = providerId,
    displayName = displayName,
    enabled = enabled,
    hasApiKey = hasApiKey,
    keyStatusLabel = keyStatusLabel,
    healthStatus = healthStatus,
    configurationStatus = configurationStatus,
    defaultModelId = defaultModelId,
    availableModels = availableModels,
    requestsCount = requestsCount,
    failuresCount = failuresCount,
    avgLatencyMs = avgLatencyMs,
    lastCheckedAt = lastCheckedAt,
    lastErrorCode = lastErrorCode
)

fun StudioModuleConfigDto.toDomain() = StudioModuleConfig(
    id = id,
    name = name,
    enabled = enabled,
    maintenanceMode = maintenanceMode,
    maintenanceMessage = maintenanceMessage,
    updatedAt = updatedAt,
    updatedBy = updatedBy
)

fun CmsContentDto.toDomain() = CmsContentState(
    announcements = announcements.map {
        CmsAnnouncement(
            id = it.id,
            title = it.title,
            body = it.body,
            severity = it.severity,
            category = it.category,
            targetAudience = it.targetAudience,
            status = it.status,
            previewConfirmed = it.previewConfirmed,
            authorUid = it.authorUid,
            scheduledAt = it.scheduledAt,
            publishedAt = it.publishedAt,
            cancelledAt = it.cancelledAt,
            updatedAt = it.updatedAt
        )
    },
    maintenanceEnabled = maintenanceNotice.enabled,
    maintenanceTitle = maintenanceNotice.title,
    maintenanceMessage = maintenanceNotice.message,
    maintenanceEstimatedEndAt = maintenanceNotice.estimatedEndAt,
    helpArticles = helpArticles.map {
        CmsHelpArticle(
            id = it.id,
            title = it.title,
            category = it.category,
            summary = it.summary,
            published = it.published,
            updatedAt = it.updatedAt
        )
    },
    faqs = faqs.map {
        CmsFaqItem(
            id = it.id,
            question = it.question,
            answer = it.answer,
            category = it.category,
            published = it.published,
            updatedAt = it.updatedAt
        )
    },
    legalLinks = CmsLegalLinks(
        termsUrl = legalLinks.termsUrl,
        privacyPolicyUrl = legalLinks.privacyPolicyUrl,
        supportEmail = legalLinks.supportEmail,
        updatedAt = legalLinks.updatedAt
    ),
    inAppNotifications = inAppNotifications.map {
        CmsNotificationItem(
            id = it.id,
            title = it.title,
            message = it.message,
            targetSegment = it.targetSegment,
            active = it.active,
            createdAt = it.createdAt
        )
    }
)

fun AdminAnalyticsDto.toDomain() = AdminAnalyticsReport(
    fromDate = fromDate,
    toDate = toDate,
    totalTrackedUsers = summary.totalTrackedUsers,
    activeUsersInRange = summary.activeUsersInRange,
    totalAiRequests = summary.totalAiRequests,
    totalFailedRequests = summary.totalFailedRequests,
    totalSystemErrors = summary.totalSystemErrors,
    totalCreditsRemaining = summary.totalCreditsRemaining,
    totalCreditsSpent = summary.totalCreditsSpent,
    verifiedPaymentsCount = summary.verifiedPaymentsCount,
    verifiedRevenueByCurrency = summary.verifiedRevenueByCurrency,
    failedPaymentsCount = summary.failedPaymentsCount,
    providerBreakdown = providerBreakdown.map {
        AdminProviderUsageSlice(
            providerId = it.providerId,
            displayName = it.displayName,
            requestsCount = it.requestsCount,
            failuresCount = it.failuresCount,
            avgLatencyMs = it.avgLatencyMs,
            healthStatus = it.healthStatus
        )
    },
    subscriptionDistribution = subscriptionDistribution,
    dailySeries = dailySeries.map {
        AnalyticsDailyPoint(
            date = it.date,
            newTrackedUsers = it.newTrackedUsers,
            activeRequests = it.activeRequests,
            aiRequests = it.aiRequests,
            failedRequests = it.failedRequests,
            verifiedPayments = it.verifiedPayments,
            verifiedRevenueBdt = it.verifiedRevenueBdt
        )
    }
)

fun AdminSystemHealthDto.toDomain() = AdminSystemHealth(
    timestamp = timestamp,
    backendStatus = backendStatus,
    serviceName = serviceName,
    appVersion = appVersion,
    nodeVersion = nodeVersion,
    environment = environment,
    uptimeSeconds = uptimeSeconds,
    firestoreConfigured = database.firestoreConfigured,
    firestoreProjectIdMasked = database.firestoreProjectIdMasked,
    databaseStorageMode = database.storageMode,
    databaseConnectivityStatus = database.connectivityStatus,
    databaseNote = database.note,
    providersTotal = providersSummary.total,
    providersConfigured = providersSummary.configured,
    providersEnabled = providersSummary.enabled,
    providersUnconfigured = providersSummary.unconfigured,
    videoJobs = backgroundJobs.videoJobs,
    audioJobs = backgroundJobs.audioJobs,
    subtitleJobs = backgroundJobs.subtitleJobs,
    researchJobs = backgroundJobs.researchJobs,
    unavailableExternalQueues = backgroundJobs.unavailableExternalQueues,
    activeAdminSessions = securitySummary.activeAdminSessions,
    suspendedUsersCount = securitySummary.suspendedUsersCount,
    securityEvents24h = securitySummary.securityEvents24h
)

fun SanitizedSystemLogDto.toDomain() = SanitizedSystemLog(
    id = id,
    timestamp = timestamp,
    level = level,
    category = category,
    code = code,
    method = method,
    endpoint = endpoint,
    statusCode = statusCode,
    message = message
)

fun AdminAppSettingsDto.toDomain() = AdminAppSettings(
    appName = appName,
    tagline = tagline,
    defaultLanguage = defaultLanguage,
    enabledLanguages = enabledLanguages,
    globalMaintenanceMode = globalMaintenanceMode,
    maintenanceBanner = maintenanceBanner,
    notificationsEnabled = notificationsEnabled,
    requirePreviewBeforeAnnouncementPublish = requirePreviewBeforeAnnouncementPublish,
    privacyRetentionDays = privacyRetentionDays,
    sessionTtlMinutes = sessionTtlMinutes,
    updatedAt = updatedAt,
    updatedBy = updatedBy
)

fun AdminPaymentsBundleApiResponse.toDomain() = AdminPaymentsBundle(
    transactions = transactions.map { it.toDomain() },
    countsByState = countsByState,
    recentCreditTransactions = recentCreditTransactions.map { it.toDomain() }
)

fun AdminSubscriptionsBundleApiResponse.toDomain() = AdminSubscriptionsBundle(
    plans = plans.map { it.toDomain() },
    creditCosts = creditCosts.costs
)

@JsonClass(generateAdapter = true)
data class AdminLocalizationSetFallbackRequest(val fallbackLanguageCode: String)

@JsonClass(generateAdapter = true)
data class AdminLocalizationUpsertPackRequest(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val script: String = "Latin",
    val isRtl: Boolean = false,
    val isRecommended: Boolean = false,
    val translations: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class AdminLocalizationUpdateKeysRequest(
    val translations: Map<String, String>,
    val markReviewed: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class AdminLocalizationEnableRequest(val enabled: Boolean)

@JsonClass(generateAdapter = true)
data class AdminLanguagePackDto(
    val code: String = "",
    val nativeName: String = "",
    val englishName: String = "",
    val script: String = "Latin",
    val isRtl: Boolean = false,
    val isRecommended: Boolean = false,
    val enabled: Boolean = true,
    val reviewed: Boolean = false,
    val published: Boolean = false,
    val status: String = "partial",
    val totalKeysCount: Int = 0,
    val translatedKeysCount: Int = 0,
    val completionPercent: Int = 0,
    val translations: Map<String, String> = emptyMap(),
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminMissingTranslationKeyDto(
    val key: String = "",
    val languageCode: String = "",
    val fallbackUsed: String = "en",
    val count: Int = 1,
    val lastSeenAt: String = "",
    val source: String = "android"
)

@JsonClass(generateAdapter = true)
data class AdminLocalizationOverviewDto(
    val fallbackLanguageCode: String = "en",
    val totalBaseKeys: Int = 0,
    val reviewedPacksCount: Int = 0,
    val partialPacksCount: Int = 0,
    val disabledPacksCount: Int = 0,
    val packs: List<AdminLanguagePackDto> = emptyList(),
    val missingKeys: List<AdminMissingTranslationKeyDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminLocalizationOverviewApiResponse(
    val success: Boolean = false,
    val overview: AdminLocalizationOverviewDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminLanguagePackMutationApiResponse(
    val success: Boolean = false,
    val pack: AdminLanguagePackDto? = null
)

fun AdminLanguagePackDto.toDomain() = com.example.admin.AdminLanguagePackItem(
    code = code,
    nativeName = nativeName,
    englishName = englishName,
    direction = if (isRtl) "rtl" else "ltr",
    script = script,
    enabled = enabled,
    published = published,
    reviewStatus = status,
    completionPercent = completionPercent,
    totalKeys = totalKeysCount,
    coveredKeys = translatedKeysCount,
    isRecommended = isRecommended,
    keys = translations,
    updatedAt = updatedAt
)

fun AdminLocalizationOverviewDto.toDomain() = com.example.admin.AdminLocalizationOverview(
    defaultLanguage = fallbackLanguageCode,
    fallbackLanguage = fallbackLanguageCode,
    totalPacks = packs.size,
    reviewedCount = reviewedPacksCount,
    partialCount = partialPacksCount,
    disabledCount = disabledPacksCount,
    packs = packs.map { it.toDomain() },
    missingKeys = missingKeys.map {
        com.example.admin.AdminMissingTranslationKeyItem(
            id = "${it.languageCode}:${it.key}",
            languageCode = it.languageCode,
            key = it.key,
            fallbackUsed = it.fallbackUsed,
            source = it.source,
            occurrences = it.count,
            lastSeenAt = it.lastSeenAt
        )
    }
)

@JsonClass(generateAdapter = true)
data class AdminSupportOverviewDto(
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

@JsonClass(generateAdapter = true)
data class AdminSupportOverviewApiResponse(
    val success: Boolean = false,
    val overview: AdminSupportOverviewDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportAssignApiRequest(
    val assigneeUid: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportReplyApiRequest(
    val message: String,
    val nextStatus: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportStatusApiRequest(
    val status: String,
    val priority: String? = null,
    val resolutionNote: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportInternalNoteApiRequest(
    val note: String
)

@JsonClass(generateAdapter = true)
data class AdminSupportTicketMutationApiResponse(
    val success: Boolean = false,
    val ticket: SupportTicketDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportInternalNoteMutationApiResponse(
    val success: Boolean = false,
    val note: SupportInternalNoteDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminSupportPurgeAttachmentsApiResponse(
    val success: Boolean = false,
    val purgedCount: Int = 0,
    val retentionDays: Int = 30
)

fun AdminSupportOverviewDto.toDomain() = com.example.admin.AdminSupportOverview(
    totalTickets = totalTickets,
    openTickets = openTickets,
    inProgressTickets = inProgressTickets,
    waitingForUserTickets = waitingForUserTickets,
    resolvedTickets = resolvedTickets,
    closedTickets = closedTickets,
    urgentEscalatedTickets = urgentEscalatedTickets,
    totalBugReports = totalBugReports,
    totalFeedbackItems = totalFeedbackItems,
    averageRating = averageRating,
    activeAttachmentsCount = activeAttachmentsCount,
    humanSupportConfigured = humanSupportConfigured,
    honestStaffNote = honestStaffNote
)

fun SupportTicketDto.toSupportSummaryDomain() = com.example.support.SupportTicketSummary(
    ticketId = ticketId,
    uid = uid,
    subject = subject,
    category = category,
    description = description,
    priority = com.example.support.SupportPriorityLevel.fromWire(priority),
    status = com.example.support.SupportTicketStatusValue.fromWire(status),
    escalated = escalated,
    escalationReason = escalationReason,
    assignedStaffLabel = assignedStaffLabel,
    languageCode = languageCode,
    unreadForUserCount = unreadForUserCount,
    satisfactionRating = satisfactionRating,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun SupportInternalNoteDto.toDomain() = com.example.admin.AdminInternalNoteItem(
    noteId = noteId,
    ticketId = ticketId,
    authorUidMasked = authorUidMasked,
    authorRole = authorRole,
    body = body,
    createdAt = createdAt
)

fun SupportTicketDetailApiResponse.toAdminTicketDetailDomain(): com.example.admin.AdminSupportTicketDetail {
    val t = ticket ?: throw IllegalStateException("Ticket payload missing")
    return com.example.admin.AdminSupportTicketDetail(
        ticket = t.toSupportSummaryDomain(),
        userEmailRedacted = t.userEmailRedacted,
        assignedStaffUid = t.assignedStaffUid,
        unreadForStaffCount = t.unreadForStaffCount,
        messages = messages.map { m ->
            com.example.support.SupportMessageItem(
                messageId = m.messageId,
                ticketId = m.ticketId,
                senderType = m.senderType,
                senderDisplayLabel = m.senderDisplayLabel,
                isAutomatedAi = m.isAutomatedAi,
                body = m.body,
                attachments = m.attachments.map { a ->
                    com.example.support.SupportAttachmentMeta(
                        attachmentId = a.attachmentId,
                        originalName = a.originalName,
                        extension = a.extension,
                        mimeType = a.mimeType,
                        sizeBytes = a.sizeBytes,
                        createdAt = a.createdAt,
                        expiresAt = a.expiresAt
                    )
                },
                readByUserAt = m.readByUserAt,
                readByStaffAt = m.readByStaffAt,
                createdAt = m.createdAt
            )
        },
        internalNotes = internalNotes.map { it.toDomain() },
        activity = activity.map { a ->
            com.example.support.SupportActivityItem(
                id = a.id,
                actorType = a.actorType,
                action = a.action,
                details = a.details,
                timestamp = a.timestamp
            )
        }
    )
}

fun BugReportDto.toSupportDomain() = com.example.support.BugReportItem(
    reportId = reportId,
    category = category,
    title = title,
    description = description,
    priority = priority,
    linkedTicketId = linkedTicketId,
    userConsentDiagnostics = userConsentDiagnostics,
    status = status,
    createdAt = createdAt
)

fun FeedbackItemDto.toSupportDomain() = com.example.support.FeedbackRecordItem(
    feedbackId = feedbackId,
    feedbackType = feedbackType,
    rating = rating,
    studioId = studioId,
    ticketId = ticketId,
    comment = comment,
    createdAt = createdAt
)
