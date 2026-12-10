package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.admin.AdminActivityLog
import com.example.admin.AdminAnalyticsReport
import com.example.admin.AdminAppSettings
import com.example.admin.AdminAuthStatus
import com.example.admin.AdminBackendGateway
import com.example.admin.AdminLocalizationOverview
import com.example.admin.AdminOverview
import com.example.admin.AdminPaymentsBundle
import com.example.admin.AdminProviderItem
import com.example.admin.AdminSection
import com.example.admin.AdminServiceException
import com.example.admin.AdminSessionInfo
import com.example.admin.AdminSupportOverview
import com.example.admin.AdminSupportTicketDetail
import com.example.admin.AdminSystemHealth
import com.example.admin.AdminUserDetail
import com.example.admin.AdminUserSummary
import com.example.admin.BackendAdminGateway
import com.example.admin.CmsContentState
import com.example.admin.SanitizedSystemLog
import com.example.admin.StudioModuleConfig
import com.example.admin.SupportRequestItem
import com.example.support.BugReportItem
import com.example.support.FeedbackRecordItem
import com.example.support.SupportTicketSummary
import com.example.notifications.AdminNotificationHistoryBundle
import com.example.security.AdminSecurityDashboardState
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.SubscriptionPlanItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AdminDashboardUiState(
    val isBackendConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val activeSection: AdminSection = AdminSection.OVERVIEW,
    val authStatus: AdminAuthStatus? = null,
    val activeSession: AdminSessionInfo? = null,
    val overview: AdminOverview? = null,
    val users: List<AdminUserSummary> = emptyList(),
    val userSearchQuery: String = "",
    val userStatusFilter: String? = null,
    val userPlanFilter: String? = null,
    val selectedUserDetail: AdminUserDetail? = null,
    val supportRequests: List<SupportRequestItem> = emptyList(),
    val providers: List<AdminProviderItem> = emptyList(),
    val plans: List<SubscriptionPlanItem> = emptyList(),
    val creditCosts: Map<String, Int> = emptyMap(),
    val paymentsBundle: AdminPaymentsBundle = AdminPaymentsBundle(),
    val paymentStateFilter: PaymentLifecycleState? = null,
    val paymentSearchQuery: String = "",
    val modules: List<StudioModuleConfig> = emptyList(),
    val cmsContent: CmsContentState = CmsContentState(),
    val notificationHistory: AdminNotificationHistoryBundle = AdminNotificationHistoryBundle(),
    val analytics: AdminAnalyticsReport? = null,
    val analyticsFromDate: String = "",
    val analyticsToDate: String = "",
    val exportedCsv: String? = null,
    val systemHealth: AdminSystemHealth? = null,
    val systemLogs: List<SanitizedSystemLog> = emptyList(),
    val logLevelFilter: String? = null,
    val settings: AdminAppSettings? = null,
    val auditLogs: List<AdminActivityLog> = emptyList(),
    val securityDashboard: AdminSecurityDashboardState? = null,
    val localizationOverview: AdminLocalizationOverview? = null,
    val supportQueueOverview: AdminSupportOverview? = null,
    val adminSupportTickets: List<SupportTicketSummary> = emptyList(),
    val selectedAdminTicketDetail: AdminSupportTicketDetail? = null,
    val adminBugReports: List<BugReportItem> = emptyList(),
    val adminFeedbackItems: List<FeedbackRecordItem> = emptyList(),
    val supportFilterStatus: String? = null,
    val supportFilterPriority: String? = null,
    val supportFilterEscalatedOnly: Boolean = false,
    val supportFilterQuery: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val isAuthenticatedSession: Boolean
        get() = activeSession != null || authStatus?.hasActiveSession == true
}

class AdminDashboardViewModel @JvmOverloads constructor(
    application: Application,
    private val gateway: AdminBackendGateway = BackendAdminGateway.fromContext(application),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        AdminDashboardUiState(isBackendConfigured = gateway.isConfigured)
    )
    val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

    fun clearBanners() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun checkAuthStatus() {
        if (!gateway.isConfigured) {
            _uiState.update {
                it.copy(
                    isBackendConfigured = false,
                    errorMessage = "Backend server URL is not configured for Admin Dashboard."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBackendConfigured = true, isLoading = true, errorMessage = null) }
            val result = withContext(ioDispatcher) { gateway.getAuthStatus() }
            result.fold(
                onSuccess = { auth ->
                    _uiState.update { state ->
                        val nextSession = if (auth.hasActiveSession) state.activeSession else null
                        state.copy(
                            isLoading = false,
                            authStatus = auth,
                            activeSession = nextSession
                        )
                    }
                    if (auth.hasActiveSession) {
                        loadOverview()
                    }
                },
                onFailure = { err -> handleFailure(err, "Unable to verify admin access.") }
            )
        }
    }

    fun bootstrapOwner(passcode: String) {
        if (passcode.trim().length < 8) {
            _uiState.update { it.copy(errorMessage = "Owner passcode must be at least 8 characters.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val result = withContext(ioDispatcher) { gateway.bootstrapOwner(passcode.trim()) }
            result.fold(
                onSuccess = { session ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            activeSession = session,
                            statusMessage = "Owner Admin configured cleanly. Session expires ${session.expiresAt}."
                        )
                    }
                    checkAuthStatus()
                    loadOverview()
                },
                onFailure = { err -> handleFailure(err, "Owner setup failed.") }
            )
        }
    }

    fun loginAdmin(passcode: String) {
        if (passcode.trim().length < 8) {
            _uiState.update { it.copy(errorMessage = "Enter your admin passcode (8+ characters).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val result = withContext(ioDispatcher) { gateway.login(passcode.trim()) }
            result.fold(
                onSuccess = { session ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            activeSession = session,
                            statusMessage = "Admin session verified (expires ${session.expiresAt})."
                        )
                    }
                    checkAuthStatus()
                    refreshActiveSection()
                },
                onFailure = { err -> handleFailure(err, "Admin authentication failed.") }
            )
        }
    }

    fun logoutAdmin() {
        viewModelScope.launch {
            withContext(ioDispatcher) { gateway.logout() }
            gateway.clearLocalSession()
            _uiState.update {
                it.copy(
                    activeSession = null,
                    authStatus = it.authStatus?.copy(hasActiveSession = false, sessionExpiresAt = null),
                    statusMessage = "Admin session ended securely."
                )
            }
        }
    }

    fun selectSection(section: AdminSection) {
        _uiState.update { it.copy(activeSection = section, errorMessage = null) }
        if (_uiState.value.isAuthenticatedSession) {
            refreshSection(section)
        }
    }

    fun refreshActiveSection() {
        refreshSection(_uiState.value.activeSection)
    }

    private fun refreshSection(section: AdminSection) {
        when (section) {
            AdminSection.OVERVIEW -> loadOverview()
            AdminSection.USERS -> searchUsers()
            AdminSection.SUPPORT -> loadSupportQueue()
            AdminSection.PROVIDERS -> loadProviders()
            AdminSection.SUBSCRIPTIONS -> loadSubscriptions()
            AdminSection.PAYMENTS_CREDITS -> loadPayments()
            AdminSection.MODULES -> loadModules()
            AdminSection.CONTENT -> loadCmsContent()
            AdminSection.LOCALIZATION -> loadLocalizationOverview()
            AdminSection.ANALYTICS -> loadAnalytics()
            AdminSection.HEALTH_LOGS -> loadHealthAndLogs()
            AdminSection.SETTINGS -> loadSettings()
            AdminSection.AUDIT_LOGS -> loadAuditLogs()
            AdminSection.SECURITY -> loadSecurityDashboard()
        }
    }

    fun loadOverview() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getOverview() }
            res.fold(
                onSuccess = { ov -> _uiState.update { it.copy(isLoading = false, overview = ov) } },
                onFailure = { err -> handleFailure(err, "Failed to load Admin overview.") }
            )
        }
    }

    fun searchUsers(
        query: String = _uiState.value.userSearchQuery,
        status: String? = _uiState.value.userStatusFilter,
        planId: String? = _uiState.value.userPlanFilter
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    userSearchQuery = query,
                    userStatusFilter = status,
                    userPlanFilter = planId,
                    errorMessage = null
                )
            }
            val usersRes = withContext(ioDispatcher) {
                gateway.searchUsers(query.takeIf { it.isNotBlank() }, status, planId)
            }
            val ticketsRes = withContext(ioDispatcher) { gateway.listSupportRequests(null) }
            usersRes.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            users = list,
                            supportRequests = ticketsRes.getOrElse { emptyList() }
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to load users.") }
            )
        }
    }

    fun openUserDetail(uid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getUserDetail(uid) }
            res.fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isActionRunning = false, selectedUserDetail = detail) }
                },
                onFailure = { err -> handleFailure(err, "Unable to load user profile.") }
            )
        }
    }

    fun closeUserDetail() {
        _uiState.update { it.copy(selectedUserDetail = null) }
    }

    fun updateUserStatus(uid: String, status: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.updateUserStatus(uid, status, reason) }
            res.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            selectedUserDetail = null,
                            statusMessage = "User ${updated.uid} marked ${updated.status}."
                        )
                    }
                    searchUsers()
                },
                onFailure = { err -> handleFailure(err, "Failed to update user status.") }
            )
        }
    }

    fun updateSupportRequest(ticketId: String, status: String, adminResponse: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.updateSupportRequest(ticketId, status, adminResponse) }
            res.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Ticket ${updated.ticketId} updated to ${updated.status}."
                        )
                    }
                    searchUsers()
                },
                onFailure = { err -> handleFailure(err, "Failed to update support ticket.") }
            )
        }
    }

    fun loadProviders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.listProviders() }
            res.fold(
                onSuccess = { list -> _uiState.update { it.copy(isLoading = false, providers = list) } },
                onFailure = { err -> handleFailure(err, "Failed to load AI providers.") }
            )
        }
    }

    fun updateProvider(providerId: String, enabled: Boolean?, defaultModelId: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.updateProvider(providerId, enabled, defaultModelId) }
            res.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            providers = it.providers.map { p -> if (p.providerId == updated.providerId) updated else p },
                            statusMessage = "Updated ${updated.displayName} settings."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to update provider.") }
            )
        }
    }

    fun probeProviders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.probeProviders() }
            res.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            providers = list,
                            statusMessage = "Live health probe completed across configured providers."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Provider probe failed.") }
            )
        }
    }

    fun loadSubscriptions() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getSubscriptionsOverview() }
            res.fold(
                onSuccess = { bundle ->
                    _uiState.update {
                        it.copy(isLoading = false, plans = bundle.plans, creditCosts = bundle.creditCosts)
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to load subscription config.") }
            )
        }
    }

    fun updatePlan(
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.updatePlan(planId, price, durationDays, gracePeriodDays, dailyLimit, monthlyLimit, isProposedPrice, isActive)
            }
            res.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            plans = it.plans.map { p -> if (p.id == updated.id) updated else p },
                            statusMessage = "Saved ${updated.name} configuration."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to save plan config.") }
            )
        }
    }

    fun manageUserSubscription(uid: String, status: String?, expirationDate: String?, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.manageUserSubscription(uid, status, expirationDate, reason) }
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Updated subscription status for $uid."
                        )
                    }
                    searchUsers()
                },
                onFailure = { err -> handleFailure(err, "Failed to manage user subscription.") }
            )
        }
    }

    fun loadPayments(
        stateFilter: PaymentLifecycleState? = _uiState.value.paymentStateFilter,
        query: String = _uiState.value.paymentSearchQuery
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    paymentStateFilter = stateFilter,
                    paymentSearchQuery = query,
                    errorMessage = null
                )
            }
            val res = withContext(ioDispatcher) {
                gateway.getPaymentsSummary(stateFilter, query.takeIf { it.isNotBlank() })
            }
            res.fold(
                onSuccess = { bundle -> _uiState.update { it.copy(isLoading = false, paymentsBundle = bundle) } },
                onFailure = { err -> handleFailure(err, "Failed to load payments ledger.") }
            )
        }
    }

    fun reviewPayment(paymentId: String, notes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.reviewPayment(paymentId, notes) }
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(isActionRunning = false, statusMessage = "Recorded review note for $paymentId.") }
                    loadPayments()
                },
                onFailure = { err -> handleFailure(err, "Failed to review payment.") }
            )
        }
    }

    fun refundPayment(paymentId: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.refundPayment(paymentId, reason) }
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(isActionRunning = false, statusMessage = "Payment $paymentId marked refunded.") }
                    loadPayments()
                },
                onFailure = { err -> handleFailure(err, "Refund request failed.") }
            )
        }
    }

    fun adjustCredits(targetUid: String, category: CreditCategory, delta: Int, reason: String) {
        if (targetUid.isBlank() || delta == 0 || reason.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Provide user UID, non-zero delta, and mandatory reason.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.adjustCredits(targetUid.trim(), category, delta, reason.trim(), UUID.randomUUID().toString())
            }
            res.fold(
                onSuccess = { acc ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Adjusted ${category.displayLabel} for ${acc.uid} (balance: ${acc.totalRemaining})."
                        )
                    }
                    loadPayments()
                },
                onFailure = { err -> handleFailure(err, "Credit adjustment failed.") }
            )
        }
    }

    fun loadModules() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.listModules() }
            res.fold(
                onSuccess = { list -> _uiState.update { it.copy(isLoading = false, modules = list) } },
                onFailure = { err -> handleFailure(err, "Failed to load studio modules.") }
            )
        }
    }

    fun updateModule(moduleId: String, enabled: Boolean?, maintenanceMode: Boolean?, maintenanceMessage: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.updateModule(moduleId, enabled, maintenanceMode, maintenanceMessage)
            }
            res.fold(
                onSuccess = { mod ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            modules = it.modules.map { m -> if (m.id == mod.id) mod else m },
                            statusMessage = "Updated ${mod.name} (existing user data preserved)."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to update studio module.") }
            )
        }
    }

    fun loadCmsContent() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getCmsContent() }
            val historyRes = withContext(ioDispatcher) { gateway.getNotificationHistory(80) }
            res.fold(
                onSuccess = { cms ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            cmsContent = cms,
                            notificationHistory = historyRes.getOrElse { state.notificationHistory }
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to load CMS content.") }
            )
        }
    }

    fun createAnnouncement(
        title: String,
        body: String,
        severity: String,
        publish: Boolean,
        previewConfirmed: Boolean,
        category: String = "announcement",
        targetAudience: String = "all",
        scheduledAt: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.createAnnouncementTargeted(
                    title = title,
                    body = body,
                    severity = severity,
                    category = category,
                    targetAudience = targetAudience,
                    scheduledAt = scheduledAt,
                    publish = publish,
                    previewConfirmed = previewConfirmed
                )
            }
            val historyRes = withContext(ioDispatcher) { gateway.getNotificationHistory(80) }
            res.fold(
                onSuccess = { cms ->
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            cmsContent = cms,
                            notificationHistory = historyRes.getOrElse { state.notificationHistory },
                            statusMessage = when {
                                !scheduledAt.isNullOrBlank() -> "Announcement scheduled cleanly."
                                publish -> "Announcement published and dispatched."
                                else -> "Announcement draft saved."
                            }
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Unable to save announcement.") }
            )
        }
    }

    fun editAnnouncement(
        id: String,
        title: String? = null,
        body: String? = null,
        severity: String? = null,
        category: String? = null,
        targetAudience: String? = null,
        scheduledAt: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.editAnnouncement(id, title, body, severity, category, targetAudience, scheduledAt)
            }
            res.fold(
                onSuccess = { cms ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            cmsContent = cms,
                            statusMessage = "Announcement updated."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Unable to edit announcement.") }
            )
        }
    }

    fun updateAnnouncementStatus(id: String, status: String, previewConfirmed: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.updateAnnouncementStatus(id, status, previewConfirmed) }
            val historyRes = withContext(ioDispatcher) { gateway.getNotificationHistory(80) }
            res.fold(
                onSuccess = { cms ->
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            cmsContent = cms,
                            notificationHistory = historyRes.getOrElse { state.notificationHistory },
                            statusMessage = "Announcement updated to $status."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Unable to update announcement.") }
            )
        }
    }

    fun updateMaintenanceNotice(enabled: Boolean, title: String, message: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.updateMaintenanceNotice(enabled, title, message, null) }
            res.fold(
                onSuccess = { cms ->
                    _uiState.update { it.copy(isActionRunning = false, cmsContent = cms, statusMessage = "Maintenance notice updated.") }
                },
                onFailure = { err -> handleFailure(err, "Failed to update maintenance notice.") }
            )
        }
    }

    fun upsertFaq(question: String, answer: String, category: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.upsertFaq(question, answer, category, true) }
            res.fold(
                onSuccess = { cms -> _uiState.update { it.copy(isActionRunning = false, cmsContent = cms, statusMessage = "FAQ saved.") } },
                onFailure = { err -> handleFailure(err, "Failed to save FAQ.") }
            )
        }
    }

    fun upsertHelpArticle(title: String, category: String, summary: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.upsertHelpArticle(title, category, summary, true) }
            res.fold(
                onSuccess = { cms -> _uiState.update { it.copy(isActionRunning = false, cmsContent = cms, statusMessage = "Help article saved.") } },
                onFailure = { err -> handleFailure(err, "Failed to save help article.") }
            )
        }
    }

    fun updateLegalLinks(termsUrl: String, privacyUrl: String, supportEmail: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.updateLegalLinks(
                    termsUrl.takeIf { it.isNotBlank() },
                    privacyUrl.takeIf { it.isNotBlank() },
                    supportEmail.takeIf { it.isNotBlank() }
                )
            }
            res.fold(
                onSuccess = { cms -> _uiState.update { it.copy(isActionRunning = false, cmsContent = cms, statusMessage = "Legal & support links updated.") } },
                onFailure = { err -> handleFailure(err, "Failed to update legal links.") }
            )
        }
    }

    fun createNotification(title: String, message: String, targetSegment: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.createNotification(title, message, targetSegment) }
            res.fold(
                onSuccess = { cms -> _uiState.update { it.copy(isActionRunning = false, cmsContent = cms, statusMessage = "In-app notice published.") } },
                onFailure = { err -> handleFailure(err, "Failed to create notice.") }
            )
        }
    }

    fun loadAnalytics(
        fromDate: String? = _uiState.value.analyticsFromDate.takeIf { it.isNotBlank() },
        toDate: String? = _uiState.value.analyticsToDate.takeIf { it.isNotBlank() }
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getAnalytics(fromDate, toDate) }
            res.fold(
                onSuccess = { rep ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            analytics = rep,
                            analyticsFromDate = rep.fromDate,
                            analyticsToDate = rep.toDate
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to load analytics.") }
            )
        }
    }

    fun exportAnalyticsCsv() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.exportAnalyticsCsv(
                    state.analyticsFromDate.takeIf { it.isNotBlank() },
                    state.analyticsToDate.takeIf { it.isNotBlank() }
                )
            }
            res.fold(
                onSuccess = { csv ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            exportedCsv = csv,
                            statusMessage = "Sanitized analytics CSV generated safely."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "CSV export failed.") }
            )
        }
    }

    fun dismissExportedCsv() {
        _uiState.update { it.copy(exportedCsv = null) }
    }

    fun loadHealthAndLogs(levelFilter: String? = _uiState.value.logLevelFilter) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, logLevelFilter = levelFilter, errorMessage = null) }
            val healthRes = withContext(ioDispatcher) { gateway.getSystemHealth() }
            val logsRes = withContext(ioDispatcher) { gateway.getSystemLogs(levelFilter, 80) }
            healthRes.fold(
                onSuccess = { health ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            systemHealth = health,
                            systemLogs = logsRes.getOrElse { emptyList() }
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to load system health.") }
            )
        }
    }

    fun loadSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getSettings() }
            res.fold(
                onSuccess = { cfg -> _uiState.update { it.copy(isLoading = false, settings = cfg) } },
                onFailure = { err -> handleFailure(err, "Failed to load admin settings.") }
            )
        }
    }

    fun saveSettings(
        appName: String,
        tagline: String,
        defaultLanguage: String,
        globalMaintenanceMode: Boolean,
        maintenanceBanner: String,
        notificationsEnabled: Boolean,
        requirePreviewBeforePublish: Boolean,
        privacyRetentionDays: Int,
        sessionTtlMinutes: Int
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.updateSettings(
                    appName,
                    tagline,
                    defaultLanguage,
                    globalMaintenanceMode,
                    maintenanceBanner,
                    notificationsEnabled,
                    requirePreviewBeforePublish,
                    privacyRetentionDays,
                    sessionTtlMinutes
                )
            }
            res.fold(
                onSuccess = { cfg ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            settings = cfg,
                            statusMessage = "Admin settings saved on server."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to save settings.") }
            )
        }
    }

    fun loadAuditLogs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getAuditLogs(100) }
            res.fold(
                onSuccess = { list -> _uiState.update { it.copy(isLoading = false, auditLogs = list) } },
                onFailure = { err -> handleFailure(err, "Failed to load audit logs.") }
            )
        }
    }

    fun loadSecurityDashboard() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getSecurityDashboard() }
            res.fold(
                onSuccess = { dash -> _uiState.update { it.copy(isLoading = false, securityDashboard = dash) } },
                onFailure = { err -> handleFailure(err, "Failed to load security dashboard.") }
            )
        }
    }

    fun assignUserRole(targetUid: String, role: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.assignRole(targetUid, role, reason) }
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isActionRunning = false, statusMessage = "Updated role for $targetUid to $role.")
                    }
                    loadSecurityDashboard()
                },
                onFailure = { err -> handleFailure(err, "Failed to assign role.") }
            )
        }
    }

    fun resolveSecurityIncident(incidentId: String, resolutionNotes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.resolveIncident(incidentId, resolutionNotes) }
            res.fold(
                onSuccess = { inc ->
                    _uiState.update {
                        it.copy(isActionRunning = false, statusMessage = "Resolved incident ${inc.id}.")
                    }
                    loadSecurityDashboard()
                },
                onFailure = { err -> handleFailure(err, "Failed to resolve security incident.") }
            )
        }
    }

    fun createSecurityBackup() {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.createBackup() }
            res.fold(
                onSuccess = { meta ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Created snapshot ${meta.backupId} (restore currently ${meta.restoreVerificationStatus})."
                        )
                    }
                    loadSecurityDashboard()
                },
                onFailure = { err -> handleFailure(err, "Failed to create backup snapshot.") }
            )
        }
    }

    fun verifySecurityBackupRestore(backupId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.verifyBackupRestore(backupId) }
            res.fold(
                onSuccess = { meta ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Backup $backupId restore check: ${meta.restoreVerificationStatus.uppercase()}."
                        )
                    }
                    loadSecurityDashboard()
                },
                onFailure = { err -> handleFailure(err, "Backup restore verification failed.") }
            )
        }
    }

    fun loadLocalizationOverview() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getLocalizationOverview() }
            res.fold(
                onSuccess = { loc -> _uiState.update { it.copy(isLoading = false, localizationOverview = loc) } },
                onFailure = { err -> handleFailure(err, "Failed to load localization overview.") }
            )
        }
    }

    fun setLocalizationFallback(languageCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.setLocalizationFallback(languageCode) }
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isActionRunning = false, statusMessage = "Global fallback language updated to $languageCode.")
                    }
                    loadLocalizationOverview()
                },
                onFailure = { err -> handleFailure(err, "Failed to update fallback language.") }
            )
        }
    }

    fun upsertLocalizationPack(
        code: String,
        nativeName: String,
        englishName: String,
        direction: String,
        script: String,
        reviewStatus: String = "partial"
    ) {
        if (code.isBlank() || nativeName.isBlank() || englishName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Language code, native name, and English name are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val req = com.example.network.AdminLocalizationUpsertPackRequest(
                code = code.trim(),
                nativeName = nativeName.trim(),
                englishName = englishName.trim(),
                script = script.ifBlank { "Latin" },
                isRtl = direction.equals("rtl", ignoreCase = true)
            )
            val res = withContext(ioDispatcher) { gateway.upsertLocalizationPack(req) }
            res.fold(
                onSuccess = { pack ->
                    _uiState.update {
                        it.copy(isActionRunning = false, statusMessage = "Saved language pack ${pack.code}.")
                    }
                    loadLocalizationOverview()
                },
                onFailure = { err -> handleFailure(err, "Failed to save language pack.") }
            )
        }
    }

    fun updateLocalizationPackKeys(code: String, keys: Map<String, String>, markReviewed: Boolean? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.updateLocalizationPackKeys(code, keys, markReviewed) }
            res.fold(
                onSuccess = { pack ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Updated ${pack.code} (${pack.completionPercent}% coverage · ${pack.reviewStatus})."
                        )
                    }
                    loadLocalizationOverview()
                },
                onFailure = { err -> handleFailure(err, "Failed to update language pack keys.") }
            )
        }
    }

    fun publishLocalizationPack(code: String, published: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.publishLocalizationPack(code, published) }
            res.fold(
                onSuccess = { pack ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "${pack.code} ${if (pack.published) "published" else "unpublished"}."
                        )
                    }
                    loadLocalizationOverview()
                },
                onFailure = { err -> handleFailure(err, "Failed to update publish status.") }
            )
        }
    }

    fun enableLocalizationPack(code: String, enabled: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.enableLocalizationPack(code, enabled) }
            res.fold(
                onSuccess = { pack ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "${pack.code} ${if (pack.enabled) "enabled" else "disabled"}."
                        )
                    }
                    loadLocalizationOverview()
                },
                onFailure = { err -> handleFailure(err, "Failed to toggle language pack.") }
            )
        }
    }

    fun loadSupportQueue(
        status: String? = _uiState.value.supportFilterStatus,
        priority: String? = _uiState.value.supportFilterPriority,
        escalatedOnly: Boolean = _uiState.value.supportFilterEscalatedOnly,
        query: String = _uiState.value.supportFilterQuery
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    supportFilterStatus = status,
                    supportFilterPriority = priority,
                    supportFilterEscalatedOnly = escalatedOnly,
                    supportFilterQuery = query,
                    errorMessage = null
                )
            }
            val overviewRes = withContext(ioDispatcher) { gateway.getSupportQueueOverview() }
            val ticketsRes = withContext(ioDispatcher) {
                gateway.listAdminSupportTickets(
                    status = status,
                    priority = priority,
                    escalatedOnly = escalatedOnly,
                    query = query
                )
            }
            val bugsRes = withContext(ioDispatcher) { gateway.listAdminSupportBugReports() }
            val feedbackRes = withContext(ioDispatcher) { gateway.listAdminSupportFeedback() }
            ticketsRes.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            supportQueueOverview = overviewRes.getOrNull() ?: it.supportQueueOverview,
                            adminSupportTickets = list,
                            adminBugReports = bugsRes.getOrElse { emptyList() },
                            adminFeedbackItems = feedbackRes.getOrElse { emptyList() }
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to load Support Queue.") }
            )
        }
    }

    fun openAdminTicketDetail(ticketId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.getAdminSupportTicketDetail(ticketId) }
            res.fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isLoading = false, selectedAdminTicketDetail = detail) }
                },
                onFailure = { err -> handleFailure(err, "Failed to load ticket detail.") }
            )
        }
    }

    fun closeAdminTicketDetail() {
        _uiState.update { it.copy(selectedAdminTicketDetail = null) }
    }

    fun assignAdminTicket(ticketId: String, assigneeUid: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.assignAdminSupportTicket(ticketId, assigneeUid) }
            res.fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            adminSupportTickets = state.adminSupportTickets.map {
                                if (it.ticketId == updated.ticketId) updated else it
                            },
                            selectedAdminTicketDetail = state.selectedAdminTicketDetail?.takeIf {
                                it.ticket.ticketId == updated.ticketId
                            }?.copy(ticket = updated),
                            statusMessage = "Ticket ${updated.ticketId} assigned (${updated.assignedStaffLabel ?: "Staff"})."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to assign ticket.") }
            )
        }
    }

    fun replyToAdminTicket(ticketId: String, message: String, nextStatus: String? = null) {
        if (message.trim().isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Reply message is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.replyToAdminSupportTicket(ticketId, message.trim(), nextStatus)
            }
            res.fold(
                onSuccess = { detail ->
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            selectedAdminTicketDetail = detail,
                            adminSupportTickets = state.adminSupportTickets.map {
                                if (it.ticketId == detail.ticket.ticketId) detail.ticket else it
                            },
                            statusMessage = "Reply sent on ${detail.ticket.ticketId}."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to send staff reply.") }
            )
        }
    }

    fun updateAdminTicketStatus(
        ticketId: String,
        status: String,
        priority: String? = null,
        resolutionNote: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.updateAdminSupportTicketStatus(ticketId, status, priority, resolutionNote)
            }
            res.fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            adminSupportTickets = state.adminSupportTickets.map {
                                if (it.ticketId == updated.ticketId) updated else it
                            },
                            selectedAdminTicketDetail = state.selectedAdminTicketDetail?.takeIf {
                                it.ticket.ticketId == updated.ticketId
                            }?.copy(ticket = updated),
                            statusMessage = "Ticket ${updated.ticketId} -> ${updated.status.displayLabel}."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to update ticket status.") }
            )
        }
    }

    fun addAdminTicketInternalNote(ticketId: String, note: String) {
        if (note.trim().isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Internal note cannot be empty.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.addAdminSupportInternalNote(ticketId, note.trim()) }
            res.fold(
                onSuccess = { savedNote ->
                    _uiState.update { state ->
                        val cur = state.selectedAdminTicketDetail
                        state.copy(
                            isActionRunning = false,
                            selectedAdminTicketDetail = if (cur != null && cur.ticket.ticketId == ticketId) {
                                cur.copy(internalNotes = cur.internalNotes + savedNote)
                            } else cur,
                            statusMessage = "Staff-only internal note recorded."
                        )
                    }
                },
                onFailure = { err -> handleFailure(err, "Failed to save internal note.") }
            )
        }
    }

    fun purgeExpiredSupportAttachments() {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.purgeExpiredSupportAttachments() }
            res.fold(
                onSuccess = { (purgedCount, days) ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Retention check complete: purged $purgedCount expired attachments (>$days days)."
                        )
                    }
                    loadSupportQueue()
                },
                onFailure = { err -> handleFailure(err, "Failed to run attachment retention purge.") }
            )
        }
    }

    private fun handleFailure(err: Throwable, fallback: String) {
        val code = (err as? AdminServiceException)?.errorCode
        val sessionLost = code == "ADMIN_SESSION_EXPIRED" || code == "ADMIN_SESSION_REVOKED" || code == "ADMIN_SESSION_REQUIRED"
        if (sessionLost) {
            gateway.clearLocalSession()
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isActionRunning = false,
                activeSession = if (sessionLost) null else it.activeSession,
                authStatus = if (sessionLost) it.authStatus?.copy(hasActiveSession = false) else it.authStatus,
                errorMessage = err.message ?: fallback
            )
        }
    }
}
