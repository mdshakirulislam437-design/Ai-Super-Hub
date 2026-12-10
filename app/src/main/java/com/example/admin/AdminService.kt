package com.example.admin

import android.content.Context
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.AdminAnnouncementCreateApiRequest
import com.example.network.AdminAnnouncementEditApiRequest
import com.example.network.AdminAnnouncementPublishApiRequest
import com.example.network.AdminApiFactory
import com.example.network.AdminApiService
import com.example.network.AdminCreditAdjustmentApiRequest
import com.example.network.AdminFaqApiRequest
import com.example.network.AdminHelpArticleApiRequest
import com.example.network.AdminLegalLinksApiRequest
import com.example.network.AdminMaintenanceNoticeApiRequest
import com.example.network.AdminModuleUpdateApiRequest
import com.example.network.AdminNotificationApiRequest
import com.example.network.AdminPasscodeApiRequest
import com.example.network.AdminProviderUpdateApiRequest
import com.example.network.AdminRefundPaymentApiRequest
import com.example.network.AdminReviewPaymentApiRequest
import com.example.network.AdminSettingsUpdateApiRequest
import com.example.network.AdminSupportUpdateApiRequest
import com.example.network.AdminUpdatePlanApiRequest
import com.example.network.AdminUserStatusApiRequest
import com.example.network.AdminUserSubManageApiRequest
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.toAdminTicketDetailDomain
import com.example.network.toDomain
import com.example.network.toSupportDomain
import com.example.network.toSupportSummaryDomain
import com.example.notifications.AdminNotificationHistoryBundle
import com.example.subscription.CreditAccountState
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.SubscriptionPlanItem
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicReference

class AdminServiceException(
    val errorCode: String?,
    message: String
) : Exception(message)

interface AdminBackendGateway {
    val isConfigured: Boolean
    fun getActiveSessionToken(): String?
    fun clearLocalSession()

    suspend fun getAuthStatus(): Result<AdminAuthStatus>
    suspend fun bootstrapOwner(passcode: String): Result<AdminSessionInfo>
    suspend fun login(passcode: String): Result<AdminSessionInfo>
    suspend fun logout(): Result<Unit>

    suspend fun getOverview(): Result<AdminOverview>
    suspend fun searchUsers(query: String? = null, status: String? = null, planId: String? = null): Result<List<AdminUserSummary>>
    suspend fun getUserDetail(uid: String): Result<AdminUserDetail>
    suspend fun updateUserStatus(uid: String, status: String, reason: String): Result<AdminUserSummary>
    suspend fun listSupportRequests(uid: String? = null): Result<List<SupportRequestItem>>
    suspend fun updateSupportRequest(ticketId: String, status: String, adminResponse: String?): Result<SupportRequestItem>

    suspend fun listProviders(): Result<List<AdminProviderItem>>
    suspend fun updateProvider(providerId: String, enabled: Boolean? = null, defaultModelId: String? = null): Result<AdminProviderItem>
    suspend fun probeProviders(): Result<List<AdminProviderItem>>

    suspend fun getSubscriptionsOverview(): Result<AdminSubscriptionsBundle>
    suspend fun updatePlan(
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ): Result<SubscriptionPlanItem>

    suspend fun manageUserSubscription(uid: String, status: String?, expirationDate: String?, reason: String): Result<Unit>

    suspend fun getPaymentsSummary(state: PaymentLifecycleState? = null, query: String? = null): Result<AdminPaymentsBundle>
    suspend fun reviewPayment(paymentId: String, notes: String): Result<PaymentTransactionItem>
    suspend fun refundPayment(paymentId: String, reason: String): Result<PaymentTransactionItem>
    suspend fun adjustCredits(
        targetUid: String,
        category: CreditCategory,
        delta: Int,
        reason: String,
        idempotencyKey: String
    ): Result<CreditAccountState>

    suspend fun listModules(): Result<List<StudioModuleConfig>>
    suspend fun updateModule(
        moduleId: String,
        enabled: Boolean? = null,
        maintenanceMode: Boolean? = null,
        maintenanceMessage: String? = null
    ): Result<StudioModuleConfig>

    suspend fun getCmsContent(): Result<CmsContentState>
    suspend fun createAnnouncement(title: String, body: String, severity: String, publish: Boolean, previewConfirmed: Boolean): Result<CmsContentState>
    suspend fun createAnnouncementTargeted(
        title: String,
        body: String,
        severity: String,
        category: String = "announcement",
        targetAudience: String = "all",
        scheduledAt: String? = null,
        publish: Boolean,
        previewConfirmed: Boolean
    ): Result<CmsContentState> = createAnnouncement(title, body, severity, publish, previewConfirmed)

    suspend fun editAnnouncement(
        id: String,
        title: String? = null,
        body: String? = null,
        severity: String? = null,
        category: String? = null,
        targetAudience: String? = null,
        scheduledAt: String? = null
    ): Result<CmsContentState> = getCmsContent()

    suspend fun updateAnnouncementStatus(id: String, status: String, previewConfirmed: Boolean): Result<CmsContentState>
    suspend fun getNotificationHistory(limit: Int = 100): Result<AdminNotificationHistoryBundle> =
        Result.success(AdminNotificationHistoryBundle())

    suspend fun updateMaintenanceNotice(enabled: Boolean, title: String, message: String, estimatedEndAt: String?): Result<CmsContentState>
    suspend fun upsertFaq(question: String, answer: String, category: String, published: Boolean = true): Result<CmsContentState>
    suspend fun upsertHelpArticle(title: String, category: String, summary: String, published: Boolean = true): Result<CmsContentState>
    suspend fun updateLegalLinks(termsUrl: String?, privacyPolicyUrl: String?, supportEmail: String?): Result<CmsContentState>
    suspend fun createNotification(title: String, message: String, targetSegment: String): Result<CmsContentState>

    suspend fun getAnalytics(fromDate: String? = null, toDate: String? = null): Result<AdminAnalyticsReport>
    suspend fun exportAnalyticsCsv(fromDate: String? = null, toDate: String? = null): Result<String>

    suspend fun getSystemHealth(): Result<AdminSystemHealth>
    suspend fun getSystemLogs(level: String? = null, limit: Int = 60): Result<List<SanitizedSystemLog>>

    suspend fun getSettings(): Result<AdminAppSettings>
    suspend fun updateSettings(
        appName: String,
        tagline: String,
        defaultLanguage: String,
        globalMaintenanceMode: Boolean,
        maintenanceBanner: String,
        notificationsEnabled: Boolean,
        requirePreviewBeforePublish: Boolean,
        privacyRetentionDays: Int,
        sessionTtlMinutes: Int
    ): Result<AdminAppSettings>

    suspend fun getAuditLogs(limit: Int = 100): Result<List<AdminActivityLog>>

    suspend fun getSecurityDashboard(): Result<com.example.security.AdminSecurityDashboardState> =
        Result.success(com.example.security.AdminSecurityDashboardState())

    suspend fun assignRole(targetUid: String, role: String, reason: String): Result<Unit> =
        Result.success(Unit)

    suspend fun resolveIncident(incidentId: String, resolutionNotes: String): Result<com.example.security.SecurityIncidentItem> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun createBackup(): Result<com.example.security.BackupSnapshotMetadata> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun verifyBackupRestore(backupId: String): Result<com.example.security.BackupSnapshotMetadata> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun getLocalizationOverview(): Result<AdminLocalizationOverview> =
        Result.success(AdminLocalizationOverview())

    suspend fun setLocalizationFallback(fallbackLanguage: String): Result<Unit> =
        Result.success(Unit)

    suspend fun upsertLocalizationPack(
        request: com.example.network.AdminLocalizationUpsertPackRequest
    ): Result<AdminLanguagePackItem> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun updateLocalizationPackKeys(
        code: String,
        keys: Map<String, String>,
        markReviewed: Boolean? = null
    ): Result<AdminLanguagePackItem> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun publishLocalizationPack(code: String, published: Boolean): Result<AdminLanguagePackItem> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun enableLocalizationPack(code: String, enabled: Boolean): Result<AdminLanguagePackItem> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun getSupportQueueOverview(): Result<AdminSupportOverview> =
        Result.success(AdminSupportOverview())

    suspend fun listAdminSupportTickets(
        status: String? = null,
        category: String? = null,
        priority: String? = null,
        escalatedOnly: Boolean = false,
        query: String? = null
    ): Result<List<com.example.support.SupportTicketSummary>> =
        Result.success(emptyList())

    suspend fun getAdminSupportTicketDetail(ticketId: String): Result<AdminSupportTicketDetail> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun assignAdminSupportTicket(
        ticketId: String,
        assigneeUid: String? = null
    ): Result<com.example.support.SupportTicketSummary> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun replyToAdminSupportTicket(
        ticketId: String,
        message: String,
        nextStatus: String? = null
    ): Result<AdminSupportTicketDetail> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun updateAdminSupportTicketStatus(
        ticketId: String,
        status: String,
        priority: String? = null,
        resolutionNote: String? = null
    ): Result<com.example.support.SupportTicketSummary> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun addAdminSupportInternalNote(
        ticketId: String,
        note: String
    ): Result<AdminInternalNoteItem> =
        Result.failure(AdminServiceException("UNSUPPORTED", "Not implemented on gateway."))

    suspend fun listAdminSupportFeedback(): Result<List<com.example.support.FeedbackRecordItem>> =
        Result.success(emptyList())

    suspend fun listAdminSupportBugReports(): Result<List<com.example.support.BugReportItem>> =
        Result.success(emptyList())

    suspend fun purgeExpiredSupportAttachments(): Result<Pair<Int, Int>> =
        Result.success(0 to 30)
}

class BackendAdminGateway(
    config: BackendConfiguration = BackendConfiguration(allowCleartextLocalDev = false),
    authProvider: BackendAuthProvider = FirebaseBackendAuthProvider(),
    private val injectedApi: AdminApiService? = null
) : AdminBackendGateway {

    // Admin session token kept strictly in volatile memory — never written to disk preferences
    private val inMemorySessionToken = AtomicReference<String?>(null)

    private val api: AdminApiService? by lazy {
        injectedApi ?: AdminApiFactory.create(config, authProvider) { inMemorySessionToken.get() }
    }

    override val isConfigured: Boolean
        get() = api != null

    override fun getActiveSessionToken(): String? = inMemorySessionToken.get()

    override fun clearLocalSession() {
        inMemorySessionToken.set(null)
    }

    private fun requireApi(): AdminApiService =
        api ?: throw AdminServiceException(
            "BACKEND_UNCONFIGURED",
            "Backend server URL is not configured; Admin Dashboard requires verified server connectivity."
        )

    private fun parseError(rawBody: String?, fallback: String): AdminServiceException {
        if (!rawBody.isNullOrBlank()) {
            try {
                val err = JSONObject(rawBody).optJSONObject("error")
                val code = err?.optString("code")?.takeIf { it.isNotBlank() }
                val message = err?.optString("message")?.takeIf { it.isNotBlank() } ?: fallback
                if (code == "ADMIN_SESSION_EXPIRED" || code == "ADMIN_SESSION_REVOKED") {
                    inMemorySessionToken.set(null)
                }
                return AdminServiceException(code, message)
            } catch (_: Exception) {
            }
        }
        return AdminServiceException(null, fallback)
    }

    private fun <T, R> unwrap(
        response: retrofit2.Response<T>,
        fallbackError: String,
        transform: (T) -> R
    ): Result<R> {
        return try {
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return Result.failure(AdminServiceException("EMPTY_RESPONSE", fallbackError))
                Result.success(transform(body))
            } else {
                Result.failure(parseError(response.errorBody()?.string(), "$fallbackError (${response.code()})"))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun getAuthStatus(): Result<AdminAuthStatus> = runCatching {
        val res = requireApi().getAuthStatus()
        unwrap(res, "Unable to verify admin authorization status.") { body ->
            (body.auth ?: throw AdminServiceException("INVALID_RESPONSE", "Missing auth status."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun bootstrapOwner(passcode: String): Result<AdminSessionInfo> = runCatching {
        val res = requireApi().bootstrapOwner(AdminPasscodeApiRequest(passcode))
        unwrap(res, "Owner admin setup failed.") { body ->
            val session = (body.session ?: throw AdminServiceException("INVALID_RESPONSE", "Missing session."))
                .toDomain()
            inMemorySessionToken.set(session.sessionToken)
            session
        }.getOrThrow()
    }

    override suspend fun login(passcode: String): Result<AdminSessionInfo> = runCatching {
        val res = requireApi().login(AdminPasscodeApiRequest(passcode))
        unwrap(res, "Admin sign-in failed.") { body ->
            val session = (body.session ?: throw AdminServiceException("INVALID_RESPONSE", "Missing session."))
                .toDomain()
            inMemorySessionToken.set(session.sessionToken)
            session
        }.getOrThrow()
    }

    override suspend fun logout(): Result<Unit> = runCatching {
        val token = inMemorySessionToken.get()
        if (!token.isNullOrBlank() && api != null) {
            runCatching { requireApi().logout() }
        }
        inMemorySessionToken.set(null)
    }

    override suspend fun getOverview(): Result<AdminOverview> = runCatching {
        val res = requireApi().getOverview()
        unwrap(res, "Unable to load admin overview.") { body ->
            (body.overview ?: throw AdminServiceException("INVALID_RESPONSE", "Missing overview."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun searchUsers(
        query: String?,
        status: String?,
        planId: String?
    ): Result<List<AdminUserSummary>> = runCatching {
        val res = requireApi().searchUsers(query = query, status = status, planId = planId)
        unwrap(res, "Unable to load users.") { body ->
            body.users.map { it.toDomain() }
        }.getOrThrow()
    }

    override suspend fun getUserDetail(uid: String): Result<AdminUserDetail> = runCatching {
        val res = requireApi().getUserDetail(uid)
        unwrap(res, "Unable to load user details.") { body ->
            (body.detail ?: throw AdminServiceException("INVALID_RESPONSE", "Missing user details."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun updateUserStatus(
        uid: String,
        status: String,
        reason: String
    ): Result<AdminUserSummary> = runCatching {
        val res = requireApi().updateUserStatus(uid, AdminUserStatusApiRequest(status, reason))
        unwrap(res, "Unable to update user status.") { body ->
            (body.user ?: throw AdminServiceException("INVALID_RESPONSE", "Missing updated user."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun listSupportRequests(uid: String?): Result<List<SupportRequestItem>> = runCatching {
        val res = requireApi().listSupportRequests(uid)
        unwrap(res, "Unable to load support requests.") { body ->
            body.requests.map { it.toDomain() }
        }.getOrThrow()
    }

    override suspend fun updateSupportRequest(
        ticketId: String,
        status: String,
        adminResponse: String?
    ): Result<SupportRequestItem> = runCatching {
        val res = requireApi().updateSupportRequest(
            ticketId,
            AdminSupportUpdateApiRequest(status = status, adminResponse = adminResponse)
        )
        unwrap(res, "Unable to update support request.") { body ->
            (body.request ?: throw AdminServiceException("INVALID_RESPONSE", "Missing ticket."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun listProviders(): Result<List<AdminProviderItem>> = runCatching {
        val res = requireApi().listProviders()
        unwrap(res, "Unable to load AI providers.") { body ->
            body.providers.map { it.toDomain() }
        }.getOrThrow()
    }

    override suspend fun updateProvider(
        providerId: String,
        enabled: Boolean?,
        defaultModelId: String?
    ): Result<AdminProviderItem> = runCatching {
        val res = requireApi().updateProvider(
            providerId,
            AdminProviderUpdateApiRequest(enabled = enabled, defaultModelId = defaultModelId)
        )
        unwrap(res, "Unable to update provider settings.") { body ->
            (body.provider ?: throw AdminServiceException("INVALID_RESPONSE", "Missing provider."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun probeProviders(): Result<List<AdminProviderItem>> = runCatching {
        val res = requireApi().probeProviders()
        unwrap(res, "Provider health probe failed.") { body ->
            body.providers.map { it.toDomain() }
        }.getOrThrow()
    }

    override suspend fun getSubscriptionsOverview(): Result<AdminSubscriptionsBundle> = runCatching {
        val res = requireApi().getSubscriptionsOverview()
        unwrap(res, "Unable to load subscription settings.") { it.toDomain() }.getOrThrow()
    }

    override suspend fun updatePlan(
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ): Result<SubscriptionPlanItem> = runCatching {
        val res = requireApi().updatePlan(
            planId,
            AdminUpdatePlanApiRequest(
                price = price,
                durationDays = durationDays,
                gracePeriodDays = gracePeriodDays,
                dailyLimit = dailyLimit,
                monthlyLimit = monthlyLimit,
                isProposedPrice = isProposedPrice,
                isActive = isActive
            )
        )
        unwrap(res, "Unable to update subscription plan.") { body ->
            (body.plan ?: throw AdminServiceException("INVALID_RESPONSE", "Missing plan."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun manageUserSubscription(
        uid: String,
        status: String?,
        expirationDate: String?,
        reason: String
    ): Result<Unit> = runCatching {
        val res = requireApi().manageUserSubscription(
            uid,
            AdminUserSubManageApiRequest(status = status, expirationDate = expirationDate, reason = reason)
        )
        unwrap(res, "Unable to update user subscription.") { Unit }.getOrThrow()
    }

    override suspend fun getPaymentsSummary(
        state: PaymentLifecycleState?,
        query: String?
    ): Result<AdminPaymentsBundle> = runCatching {
        val res = requireApi().getPaymentsSummary(state = state?.wireId, query = query)
        unwrap(res, "Unable to load payments & credits ledger.") { it.toDomain() }.getOrThrow()
    }

    override suspend fun reviewPayment(
        paymentId: String,
        notes: String
    ): Result<PaymentTransactionItem> = runCatching {
        val res = requireApi().reviewPayment(paymentId, AdminReviewPaymentApiRequest(notes))
        unwrap(res, "Unable to review payment.") { body ->
            (body.payment ?: throw AdminServiceException("INVALID_RESPONSE", "Missing payment."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun refundPayment(
        paymentId: String,
        reason: String
    ): Result<PaymentTransactionItem> = runCatching {
        val res = requireApi().refundPayment(paymentId, AdminRefundPaymentApiRequest(reason))
        unwrap(res, "Unable to refund payment.") { body ->
            (body.payment ?: throw AdminServiceException("INVALID_RESPONSE", "Missing payment."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun adjustCredits(
        targetUid: String,
        category: CreditCategory,
        delta: Int,
        reason: String,
        idempotencyKey: String
    ): Result<CreditAccountState> = runCatching {
        val res = requireApi().adjustCredits(
            AdminCreditAdjustmentApiRequest(
                uid = targetUid,
                category = category.wireId,
                delta = delta,
                reason = reason,
                idempotencyKey = idempotencyKey
            )
        )
        unwrap(res, "Unable to adjust credits.") { body ->
            (body.account ?: throw AdminServiceException("INVALID_RESPONSE", "Missing account."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun listModules(): Result<List<StudioModuleConfig>> = runCatching {
        val res = requireApi().listModules()
        unwrap(res, "Unable to load studio modules.") { body ->
            body.modules.map { it.toDomain() }
        }.getOrThrow()
    }

    override suspend fun updateModule(
        moduleId: String,
        enabled: Boolean?,
        maintenanceMode: Boolean?,
        maintenanceMessage: String?
    ): Result<StudioModuleConfig> = runCatching {
        val res = requireApi().updateModule(
            moduleId,
            AdminModuleUpdateApiRequest(
                enabled = enabled,
                maintenanceMode = maintenanceMode,
                maintenanceMessage = maintenanceMessage
            )
        )
        unwrap(res, "Unable to update module availability.") { body ->
            (body.module ?: throw AdminServiceException("INVALID_RESPONSE", "Missing module."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun getCmsContent(): Result<CmsContentState> = runCatching {
        val res = requireApi().getCmsContent()
        unwrap(res, "Unable to load CMS content.") { body ->
            (body.content ?: throw AdminServiceException("INVALID_RESPONSE", "Missing content."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun createAnnouncement(
        title: String,
        body: String,
        severity: String,
        publish: Boolean,
        previewConfirmed: Boolean
    ): Result<CmsContentState> = createAnnouncementTargeted(
        title = title,
        body = body,
        severity = severity,
        category = "announcement",
        targetAudience = "all",
        scheduledAt = null,
        publish = publish,
        previewConfirmed = previewConfirmed
    )

    override suspend fun createAnnouncementTargeted(
        title: String,
        body: String,
        severity: String,
        category: String,
        targetAudience: String,
        scheduledAt: String?,
        publish: Boolean,
        previewConfirmed: Boolean
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().createAnnouncement(
            AdminAnnouncementCreateApiRequest(
                title = title,
                body = body,
                severity = severity,
                category = category,
                targetAudience = targetAudience,
                scheduledAt = scheduledAt,
                publish = publish,
                previewConfirmed = previewConfirmed
            )
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to save announcement.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun editAnnouncement(
        id: String,
        title: String?,
        body: String?,
        severity: String?,
        category: String?,
        targetAudience: String?,
        scheduledAt: String?
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().editAnnouncement(
            id,
            AdminAnnouncementEditApiRequest(
                title = title,
                body = body,
                severity = severity,
                category = category,
                targetAudience = targetAudience,
                scheduledAt = scheduledAt
            )
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to edit announcement.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun updateAnnouncementStatus(
        id: String,
        status: String,
        previewConfirmed: Boolean
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().updateAnnouncementStatus(
            id,
            AdminAnnouncementPublishApiRequest(status, previewConfirmed)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to update announcement.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun getNotificationHistory(limit: Int): Result<AdminNotificationHistoryBundle> = runCatching {
        val res = requireApi().getNotificationHistory(limit)
        unwrap(res, "Unable to load notification delivery history.") { body ->
            AdminNotificationHistoryBundle(
                deliveryLogs = body.deliveryLogs.map { it.toDomain() },
                auditLogs = body.auditLogs.map { it.toDomain() }
            )
        }.getOrThrow()
    }

    override suspend fun updateMaintenanceNotice(
        enabled: Boolean,
        title: String,
        message: String,
        estimatedEndAt: String?
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().updateMaintenanceNotice(
            AdminMaintenanceNoticeApiRequest(enabled, title, message, estimatedEndAt)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to update maintenance notice.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun upsertFaq(
        question: String,
        answer: String,
        category: String,
        published: Boolean
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().upsertFaq(
            AdminFaqApiRequest(question = question, answer = answer, category = category, published = published)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to save FAQ.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun upsertHelpArticle(
        title: String,
        category: String,
        summary: String,
        published: Boolean
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().upsertHelpArticle(
            AdminHelpArticleApiRequest(title = title, category = category, summary = summary, published = published)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to save help article.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun updateLegalLinks(
        termsUrl: String?,
        privacyPolicyUrl: String?,
        supportEmail: String?
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().updateLegalLinks(
            AdminLegalLinksApiRequest(termsUrl, privacyPolicyUrl, supportEmail)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to update legal links.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun createNotification(
        title: String,
        message: String,
        targetSegment: String
    ): Result<CmsContentState> = runCatching {
        val res = requireApi().createNotification(
            AdminNotificationApiRequest(title = title, message = message, targetSegment = targetSegment)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to publish notification.")
        }
        getCmsContent().getOrThrow()
    }

    override suspend fun getAnalytics(fromDate: String?, toDate: String?): Result<AdminAnalyticsReport> =
        runCatching {
            val res = requireApi().getAnalytics(fromDate, toDate)
            unwrap(res, "Unable to load analytics.") { body ->
                (body.report ?: throw AdminServiceException("INVALID_RESPONSE", "Missing report."))
                    .toDomain()
            }.getOrThrow()
        }

    override suspend fun exportAnalyticsCsv(fromDate: String?, toDate: String?): Result<String> =
        runCatching {
            val res = requireApi().exportAnalyticsCsv(fromDate, toDate)
            if (res.isSuccessful) {
                res.body()?.string() ?: ""
            } else {
                throw parseError(res.errorBody()?.string(), "Unable to export analytics CSV.")
            }
        }

    override suspend fun getSystemHealth(): Result<AdminSystemHealth> = runCatching {
        val res = requireApi().getSystemHealth()
        unwrap(res, "Unable to load system health.") { body ->
            (body.health ?: throw AdminServiceException("INVALID_RESPONSE", "Missing health."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun getSystemLogs(level: String?, limit: Int): Result<List<SanitizedSystemLog>> =
        runCatching {
            val res = requireApi().getSystemLogs(level = level, limit = limit)
            unwrap(res, "Unable to load system logs.") { body ->
                body.logs.map { it.toDomain() }
            }.getOrThrow()
        }

    override suspend fun getSettings(): Result<AdminAppSettings> = runCatching {
        val res = requireApi().getSettings()
        unwrap(res, "Unable to load admin settings.") { body ->
            (body.settings ?: throw AdminServiceException("INVALID_RESPONSE", "Missing settings."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun updateSettings(
        appName: String,
        tagline: String,
        defaultLanguage: String,
        globalMaintenanceMode: Boolean,
        maintenanceBanner: String,
        notificationsEnabled: Boolean,
        requirePreviewBeforePublish: Boolean,
        privacyRetentionDays: Int,
        sessionTtlMinutes: Int
    ): Result<AdminAppSettings> = runCatching {
        val res = requireApi().updateSettings(
            AdminSettingsUpdateApiRequest(
                appName = appName,
                tagline = tagline,
                defaultLanguage = defaultLanguage,
                globalMaintenanceMode = globalMaintenanceMode,
                maintenanceBanner = maintenanceBanner,
                notificationsEnabled = notificationsEnabled,
                requirePreviewBeforeAnnouncementPublish = requirePreviewBeforePublish,
                privacyRetentionDays = privacyRetentionDays,
                sessionTtlMinutes = sessionTtlMinutes
            )
        )
        unwrap(res, "Unable to save admin settings.") { body ->
            (body.settings ?: throw AdminServiceException("INVALID_RESPONSE", "Missing settings."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun getAuditLogs(limit: Int): Result<List<AdminActivityLog>> = runCatching {
        val res = requireApi().getAuditLogs(limit)
        unwrap(res, "Unable to load audit logs.") { body ->
            body.auditLogs.map { it.toDomain() }
        }.getOrThrow()
    }

    override suspend fun getSecurityDashboard(): Result<com.example.security.AdminSecurityDashboardState> =
        runCatching {
            val res = requireApi().getSecurityDashboard()
            unwrap(res, "Unable to load security dashboard.") { body ->
                (body.dashboard ?: throw AdminServiceException("INVALID_RESPONSE", "Missing security dashboard."))
                    .toDomain()
            }.getOrThrow()
        }

    override suspend fun assignRole(targetUid: String, role: String, reason: String): Result<Unit> =
        runCatching {
            val res = requireApi().assignRole(
                com.example.network.AdminAssignRoleApiRequest(
                    targetUid = targetUid,
                    role = role,
                    reason = reason
                )
            )
            if (!res.isSuccessful) {
                throw parseError(res.errorBody()?.string(), "Unable to update RBAC role.")
            }
        }

    override suspend fun resolveIncident(
        incidentId: String,
        resolutionNotes: String
    ): Result<com.example.security.SecurityIncidentItem> = runCatching {
        val res = requireApi().resolveIncident(
            incidentId = incidentId,
            request = com.example.network.AdminResolveIncidentApiRequest(resolutionNotes)
        )
        unwrap(res, "Unable to resolve security incident.") { body ->
            (body.incident ?: throw AdminServiceException("INVALID_RESPONSE", "Missing incident."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun createBackup(): Result<com.example.security.BackupSnapshotMetadata> =
        runCatching {
            val res = requireApi().createBackup()
            unwrap(res, "Unable to create backup snapshot.") { body ->
                (body.backup ?: throw AdminServiceException("INVALID_RESPONSE", "Missing backup metadata."))
                    .toDomain()
            }.getOrThrow()
        }

    override suspend fun verifyBackupRestore(
        backupId: String
    ): Result<com.example.security.BackupSnapshotMetadata> = runCatching {
        val res = requireApi().verifyBackupRestore(backupId)
        unwrap(res, "Unable to verify backup restore.") { body ->
            (body.backup ?: throw AdminServiceException("INVALID_RESPONSE", "Missing backup verification result."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun getLocalizationOverview(): Result<AdminLocalizationOverview> = runCatching {
        val res = requireApi().getLocalizationOverview()
        unwrap(res, "Unable to load localization overview.") { body ->
            (body.overview ?: throw AdminServiceException("INVALID_RESPONSE", "Missing localization overview."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun setLocalizationFallback(fallbackLanguage: String): Result<Unit> = runCatching {
        val res = requireApi().setLocalizationFallback(
            com.example.network.AdminLocalizationSetFallbackRequest(fallbackLanguageCode = fallbackLanguage)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to update global fallback language.")
        }
    }

    override suspend fun upsertLocalizationPack(
        request: com.example.network.AdminLocalizationUpsertPackRequest
    ): Result<AdminLanguagePackItem> = runCatching {
        val res = requireApi().upsertLocalizationPack(request)
        unwrap(res, "Unable to save language pack.") { body ->
            (body.pack ?: throw AdminServiceException("INVALID_RESPONSE", "Missing language pack."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun updateLocalizationPackKeys(
        code: String,
        keys: Map<String, String>,
        markReviewed: Boolean?
    ): Result<AdminLanguagePackItem> = runCatching {
        val res = requireApi().updateLocalizationPackKeys(
            code = code,
            request = com.example.network.AdminLocalizationUpdateKeysRequest(
                translations = keys,
                markReviewed = markReviewed
            )
        )
        unwrap(res, "Unable to update translation keys.") { body ->
            (body.pack ?: throw AdminServiceException("INVALID_RESPONSE", "Missing language pack."))
                .toDomain()
        }.getOrThrow()
    }

    override suspend fun publishLocalizationPack(code: String, published: Boolean): Result<AdminLanguagePackItem> =
        runCatching {
            val res = requireApi().publishLocalizationPack(code = code)
            unwrap(res, "Unable to publish language pack.") { body ->
                (body.pack ?: throw AdminServiceException("INVALID_RESPONSE", "Missing language pack."))
                    .toDomain()
            }.getOrThrow()
        }

    override suspend fun enableLocalizationPack(code: String, enabled: Boolean): Result<AdminLanguagePackItem> =
        runCatching {
            val res = requireApi().enableLocalizationPack(
                code = code,
                request = com.example.network.AdminLocalizationEnableRequest(enabled = enabled)
            )
            unwrap(res, "Unable to update language availability.") { body ->
                (body.pack ?: throw AdminServiceException("INVALID_RESPONSE", "Missing language pack."))
                    .toDomain()
            }.getOrThrow()
        }

    override suspend fun getSupportQueueOverview(): Result<AdminSupportOverview> = runCatching {
        val res = requireApi().getSupportOverview()
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to load support overview.")
        }
        val body = res.body()
        (body?.overview ?: throw AdminServiceException("INVALID_RESPONSE", "Missing support overview."))
            .toDomain()
    }

    override suspend fun listAdminSupportTickets(
        status: String?,
        category: String?,
        priority: String?,
        escalatedOnly: Boolean,
        query: String?
    ): Result<List<com.example.support.SupportTicketSummary>> = runCatching {
        val res = requireApi().listAdminSupportTickets(
            status = status?.takeIf { it.isNotBlank() },
            category = category?.takeIf { it.isNotBlank() },
            priority = priority?.takeIf { it.isNotBlank() },
            escalated = if (escalatedOnly) "true" else null,
            query = query?.takeIf { it.isNotBlank() }
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to load support tickets.")
        }
        val body = res.body() ?: throw AdminServiceException("INVALID_RESPONSE", "Empty tickets response.")
        body.tickets.map { it.toSupportSummaryDomain() }
    }

    override suspend fun getAdminSupportTicketDetail(ticketId: String): Result<AdminSupportTicketDetail> =
        runCatching {
            val res = requireApi().getAdminSupportTicketDetail(ticketId)
            if (!res.isSuccessful) {
                throw parseError(res.errorBody()?.string(), "Unable to load support ticket detail.")
            }
            val body = res.body() ?: throw AdminServiceException("INVALID_RESPONSE", "Missing ticket detail.")
            body.toAdminTicketDetailDomain()
        }

    override suspend fun assignAdminSupportTicket(
        ticketId: String,
        assigneeUid: String?
    ): Result<com.example.support.SupportTicketSummary> = runCatching {
        val res = requireApi().assignAdminSupportTicket(
            ticketId = ticketId,
            request = com.example.network.AdminSupportAssignApiRequest(assigneeUid = assigneeUid)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to assign support ticket.")
        }
        val ticket = res.body()?.ticket ?: throw AdminServiceException("INVALID_RESPONSE", "Missing ticket.")
        ticket.toSupportSummaryDomain()
    }

    override suspend fun replyToAdminSupportTicket(
        ticketId: String,
        message: String,
        nextStatus: String?
    ): Result<AdminSupportTicketDetail> = runCatching {
        val res = requireApi().replyToAdminSupportTicket(
            ticketId = ticketId,
            request = com.example.network.AdminSupportReplyApiRequest(message = message, nextStatus = nextStatus)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to send staff reply.")
        }
        val body = res.body() ?: throw AdminServiceException("INVALID_RESPONSE", "Missing ticket detail.")
        body.toAdminTicketDetailDomain()
    }

    override suspend fun updateAdminSupportTicketStatus(
        ticketId: String,
        status: String,
        priority: String?,
        resolutionNote: String?
    ): Result<com.example.support.SupportTicketSummary> = runCatching {
        val res = requireApi().updateAdminSupportTicketStatus(
            ticketId = ticketId,
            request = com.example.network.AdminSupportStatusApiRequest(
                status = status,
                priority = priority,
                resolutionNote = resolutionNote
            )
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to update ticket status.")
        }
        val ticket = res.body()?.ticket ?: throw AdminServiceException("INVALID_RESPONSE", "Missing ticket.")
        ticket.toSupportSummaryDomain()
    }

    override suspend fun addAdminSupportInternalNote(
        ticketId: String,
        note: String
    ): Result<AdminInternalNoteItem> = runCatching {
        val res = requireApi().addAdminSupportInternalNote(
            ticketId = ticketId,
            request = com.example.network.AdminSupportInternalNoteApiRequest(note = note)
        )
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to save internal note.")
        }
        val dto = res.body()?.note ?: throw AdminServiceException("INVALID_RESPONSE", "Missing note.")
        dto.toDomain()
    }

    override suspend fun listAdminSupportFeedback(): Result<List<com.example.support.FeedbackRecordItem>> =
        runCatching {
            val res = requireApi().listAdminSupportFeedback()
            if (!res.isSuccessful) {
                throw parseError(res.errorBody()?.string(), "Unable to load feedback queue.")
            }
            val body = res.body() ?: throw AdminServiceException("INVALID_RESPONSE", "Missing feedback list.")
            body.feedback.map { it.toSupportDomain() }
        }

    override suspend fun listAdminSupportBugReports(): Result<List<com.example.support.BugReportItem>> =
        runCatching {
            val res = requireApi().listAdminSupportBugReports()
            if (!res.isSuccessful) {
                throw parseError(res.errorBody()?.string(), "Unable to load bug reports queue.")
            }
            val body = res.body() ?: throw AdminServiceException("INVALID_RESPONSE", "Missing bug reports list.")
            body.reports.map { it.toSupportDomain() }
        }

    override suspend fun purgeExpiredSupportAttachments(): Result<Pair<Int, Int>> = runCatching {
        val res = requireApi().purgeExpiredSupportAttachments()
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to purge expired attachments.")
        }
        val body = res.body() ?: throw AdminServiceException("INVALID_RESPONSE", "Missing purge result.")
        body.purgedCount to body.retentionDays
    }

    companion object {
        fun fromContext(context: Context): BackendAdminGateway {
            val config = BackendConfiguration()
            return BackendAdminGateway(config = config)
        }
    }
}
