package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.admin.AdminActivityLog
import com.example.admin.AdminAnalyticsReport
import com.example.admin.AdminAppSettings
import com.example.admin.AdminAuthStatus
import com.example.admin.AdminBackendGateway
import com.example.admin.AdminOverview
import com.example.admin.AdminPaymentsBundle
import com.example.admin.AdminProviderItem
import com.example.admin.AdminProviderUsageSlice
import com.example.admin.AdminSection
import com.example.admin.AdminServiceException
import com.example.admin.AdminSessionInfo
import com.example.admin.AdminSubscriptionsBundle
import com.example.admin.AdminSystemHealth
import com.example.admin.AdminUserDetail
import com.example.admin.AdminUserSummary
import com.example.admin.CmsAnnouncement
import com.example.admin.CmsContentState
import com.example.admin.SanitizedSystemLog
import com.example.admin.StudioModuleConfig
import com.example.admin.SupportRequestItem
import com.example.subscription.CreditAccountState
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionPlanItem
import com.example.subscription.UserSubscriptionState
import com.example.viewmodel.AdminDashboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminPart22UnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun nonAdminUserIsBlockedWithoutLoadingDashboardData() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeAdminGateway(isAllowedAdmin = false, bootstrapAllowed = false)
        val vm = AdminDashboardViewModel(app, gateway, testDispatcher)

        vm.checkAuthStatus()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNotNull(state.authStatus)
        assertFalse(state.authStatus!!.isAllowedAdmin)
        assertFalse(state.isAuthenticatedSession)
        assertNull(state.overview)
    }

    @Test
    fun ownerBootstrapValidatesPasscodeLengthAndUnlocksOverview() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = true)
        val vm = AdminDashboardViewModel(app, gateway, testDispatcher)

        vm.checkAuthStatus()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.authStatus!!.bootstrapAllowed)

        vm.bootstrapOwner("short")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errorMessage?.contains("8") == true)
        assertFalse(vm.uiState.value.isAuthenticatedSession)

        vm.bootstrapOwner("OwnerPass#2026")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isAuthenticatedSession)
        assertNotNull(state.activeSession)
        assertNotNull(state.overview)
        assertEquals(3, state.overview!!.totalTrackedUsers)
        assertTrue(state.overview!!.unavailableMetrics.any { it.contains("Auth directory", ignoreCase = true) })
    }

    @Test
    fun expiredAdminSessionClearsLocalSessionStateGracefully() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false)
        val vm = AdminDashboardViewModel(app, gateway, testDispatcher)

        vm.loginAdmin("ValidAdminPass99")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isAuthenticatedSession)

        gateway.simulateSessionExpired = true
        vm.selectSection(AdminSection.PROVIDERS)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.activeSession)
        assertFalse(state.isAuthenticatedSession)
        assertNull(gateway.getActiveSessionToken())
        assertTrue(state.errorMessage?.contains("expired", ignoreCase = true) == true)
    }

    @Test
    fun logoutRevokesSessionAndClearsToken() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false)
        val vm = AdminDashboardViewModel(app, gateway, testDispatcher)

        vm.loginAdmin("ValidAdminPass99")
        advanceUntilIdle()
        assertNotNull(gateway.getActiveSessionToken())

        vm.logoutAdmin()
        advanceUntilIdle()

        assertNull(gateway.getActiveSessionToken())
        assertNull(vm.uiState.value.activeSession)
        assertFalse(vm.uiState.value.isAuthenticatedSession)
    }

    @Test
    fun creditAdjustmentRequiresNonZeroDeltaAndMandatoryReason() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false)
        val vm = AdminDashboardViewModel(app, gateway, testDispatcher)

        vm.loginAdmin("ValidAdminPass99")
        advanceUntilIdle()

        vm.adjustCredits("user_1", CreditCategory.AI_CHAT, 0, "bonus")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errorMessage?.contains("mandatory reason", ignoreCase = true) == true)

        vm.adjustCredits("user_1", CreditCategory.AI_CHAT, 25, "Verified support top-up")
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)
        assertTrue(vm.uiState.value.statusMessage?.contains("Adjusted AI Chat for user_1") == true)
        assertEquals(1, gateway.creditAdjustCalls)
    }

    @Test
    fun announcementPreviewPublishAndSanitizedCsvExportWork() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false)
        val vm = AdminDashboardViewModel(app, gateway, testDispatcher)

        vm.loginAdmin("ValidAdminPass99")
        advanceUntilIdle()

        vm.createAnnouncement(
            title = "Planned Maintenance Window",
            body = "Brief upgrade at 02:00 UTC.",
            severity = "info",
            publish = true,
            previewConfirmed = true
        )
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.cmsContent.announcements.size)
        assertEquals("published", vm.uiState.value.cmsContent.announcements.first().status)

        vm.exportAnalyticsCsv()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.exportedCsv)
        assertTrue(vm.uiState.value.exportedCsv!!.contains("date,newTrackedUsers,activeRequests"))
    }
}

class FakeAdminGateway(
    private val isAllowedAdmin: Boolean,
    private var bootstrapAllowed: Boolean
) : AdminBackendGateway {
    override val isConfigured: Boolean = true
    private var sessionToken: String? = null
    var simulateSessionExpired: Boolean = false
    var creditAdjustCalls: Int = 0

    private val cmsAnnouncements = mutableListOf<CmsAnnouncement>()
    private val modules = mutableListOf(
        StudioModuleConfig("ai_chat", "AI Chat", enabled = true, maintenanceMode = false),
        StudioModuleConfig("image_studio", "AI Image Studio", enabled = true, maintenanceMode = false),
        StudioModuleConfig("advanced_image_studio", "Advanced Image Studio", enabled = true, maintenanceMode = false),
        StudioModuleConfig("workspace_projects", "Workspace & Projects", enabled = true, maintenanceMode = false)
    )
    private val providers = mutableListOf(
        AdminProviderItem(
            providerId = "gemini",
            displayName = "Gemini",
            enabled = true,
            hasApiKey = true,
            keyStatusLabel = "Configured (backend secret)",
            healthStatus = "CONNECTED",
            configurationStatus = "configured",
            defaultModelId = "gemini-2.5-flash",
            availableModels = listOf("gemini-2.5-flash", "gemini-2.5-pro"),
            requestsCount = 12,
            failuresCount = 0,
            avgLatencyMs = 210
        ),
        AdminProviderItem(
            providerId = "perplexity",
            displayName = "Perplexity",
            enabled = false,
            hasApiKey = false,
            keyStatusLabel = "Not Configured",
            healthStatus = "UNCONFIGURED",
            configurationStatus = "missing_key",
            defaultModelId = "sonar",
            availableModels = listOf("sonar"),
            requestsCount = 0,
            failuresCount = 0,
            avgLatencyMs = 0
        )
    )

    override fun getActiveSessionToken(): String? = sessionToken
    override fun clearLocalSession() {
        sessionToken = null
    }

    private fun checkSessionError(): AdminServiceException? {
        if (simulateSessionExpired) {
            sessionToken = null
            return AdminServiceException("ADMIN_SESSION_EXPIRED", "Admin session expired.")
        }
        return null
    }

    override suspend fun getAuthStatus(): Result<AdminAuthStatus> = Result.success(
        AdminAuthStatus(
            authenticatedUid = "uid_test",
            emailRedacted = "ad***n@example.com",
            isAllowedAdmin = isAllowedAdmin,
            hasOwnerCredentialConfigured = !bootstrapAllowed,
            envPasscodeConfigured = false,
            bootstrapAllowed = isAllowedAdmin && bootstrapAllowed,
            hasActiveSession = sessionToken != null,
            securityNote = "Test Admin Auth Gate"
        )
    )

    override suspend fun bootstrapOwner(passcode: String): Result<AdminSessionInfo> {
        bootstrapAllowed = false
        sessionToken = "fake_session_owner"
        return Result.success(
            AdminSessionInfo("fake_session_owner", "sid_1", "uid_test", "2026-12-07T00:00:00Z", "2026-12-07T00:30:00Z", 30)
        )
    }

    override suspend fun login(passcode: String): Result<AdminSessionInfo> {
        sessionToken = "fake_session_login"
        return Result.success(
            AdminSessionInfo("fake_session_login", "sid_2", "uid_test", "2026-12-07T00:00:00Z", "2026-12-07T00:30:00Z", 30)
        )
    }

    override suspend fun logout(): Result<Unit> {
        sessionToken = null
        return Result.success(Unit)
    }

    override suspend fun getOverview(): Result<AdminOverview> {
        checkSessionError()?.let { return Result.failure(it) }
        return Result.success(
            AdminOverview(
                generatedAt = "2026-12-07T00:00:00Z",
                totalRegisteredUsers = null,
                totalTrackedUsers = 3,
                activeUsers24h = 2,
                newRegistrations7d = 3,
                suspendedUsers = 0,
                activePaidSubscriptions = 1,
                totalTrackedSubscriptions = 3,
                planDistribution = mapOf("free" to 2, "basic" to 1, "premium" to 0),
                totalAiRequests = 24,
                failedAiRequests = 1,
                providerUsage = listOf(
                    AdminProviderUsageSlice("gemini", "Gemini", 24, 1, 210, "CONNECTED"),
                    AdminProviderUsageSlice("perplexity", "Perplexity", 0, 0, 0, "UNCONFIGURED")
                ),
                totalCreditsRemaining = 180,
                totalCreditsSpent = 24,
                unavailableMetrics = listOf("Firebase Auth directory count unavailable without Admin SDK.")
            )
        )
    }

    override suspend fun searchUsers(query: String?, status: String?, planId: String?): Result<List<AdminUserSummary>> {
        checkSessionError()?.let { return Result.failure(it) }
        return Result.success(
            listOf(
                AdminUserSummary("user_1", "al***e@example.com", "active", null, "free", "active", 50, 12)
            )
        )
    }

    override suspend fun getUserDetail(uid: String): Result<AdminUserDetail> = Result.success(
        AdminUserDetail(
            user = AdminUserSummary(uid, "al***e@example.com", "active"),
            subscription = UserSubscriptionState(uid = uid, planId = "free"),
            credits = CreditAccountState(uid = uid, totalRemaining = 50),
            recentCreditTransactions = emptyList(),
            recentPayments = emptyList(),
            recentActivity = emptyList(),
            supportRequests = emptyList()
        )
    )

    override suspend fun updateUserStatus(uid: String, status: String, reason: String): Result<AdminUserSummary> =
        Result.success(AdminUserSummary(uid, "al***e@example.com", status, reason))

    override suspend fun listSupportRequests(uid: String?): Result<List<SupportRequestItem>> = Result.success(emptyList())
    override suspend fun updateSupportRequest(ticketId: String, status: String, adminResponse: String?): Result<SupportRequestItem> =
        Result.failure(UnsupportedOperationException())

    override suspend fun listProviders(): Result<List<AdminProviderItem>> {
        checkSessionError()?.let { return Result.failure(it) }
        return Result.success(providers.toList())
    }

    override suspend fun updateProvider(providerId: String, enabled: Boolean?, defaultModelId: String?): Result<AdminProviderItem> {
        val idx = providers.indexOfFirst { it.providerId == providerId }
        val updated = providers[idx].copy(
            enabled = enabled ?: providers[idx].enabled,
            defaultModelId = defaultModelId ?: providers[idx].defaultModelId
        )
        providers[idx] = updated
        return Result.success(updated)
    }

    override suspend fun probeProviders(): Result<List<AdminProviderItem>> = Result.success(providers.toList())

    override suspend fun getSubscriptionsOverview(): Result<AdminSubscriptionsBundle> = Result.success(
        AdminSubscriptionsBundle(SubscriptionDomainHelpers.defaultFallbackCatalog(), SubscriptionDomainHelpers.defaultCreditCosts())
    )

    override suspend fun updatePlan(
        planId: String, price: Double, durationDays: Int, gracePeriodDays: Int,
        dailyLimit: Int, monthlyLimit: Int, isProposedPrice: Boolean, isActive: Boolean
    ): Result<SubscriptionPlanItem> =
        Result.success(SubscriptionDomainHelpers.defaultFallbackCatalog().first { it.id == planId }.copy(price = price))

    override suspend fun manageUserSubscription(uid: String, status: String?, expirationDate: String?, reason: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun getPaymentsSummary(state: PaymentLifecycleState?, query: String?): Result<AdminPaymentsBundle> =
        Result.success(AdminPaymentsBundle())

    override suspend fun reviewPayment(paymentId: String, notes: String): Result<PaymentTransactionItem> =
        Result.failure(UnsupportedOperationException())

    override suspend fun refundPayment(paymentId: String, reason: String): Result<PaymentTransactionItem> =
        Result.failure(UnsupportedOperationException())

    override suspend fun adjustCredits(
        targetUid: String, category: CreditCategory, delta: Int, reason: String, idempotencyKey: String
    ): Result<CreditAccountState> {
        creditAdjustCalls += 1
        return Result.success(CreditAccountState(uid = targetUid, totalRemaining = 100 + delta))
    }

    override suspend fun listModules(): Result<List<StudioModuleConfig>> = Result.success(modules.toList())

    override suspend fun updateModule(
        moduleId: String, enabled: Boolean?, maintenanceMode: Boolean?, maintenanceMessage: String?
    ): Result<StudioModuleConfig> {
        val idx = modules.indexOfFirst { it.id == moduleId }
        val updated = modules[idx].copy(
            enabled = enabled ?: modules[idx].enabled,
            maintenanceMode = maintenanceMode ?: modules[idx].maintenanceMode,
            maintenanceMessage = maintenanceMessage ?: modules[idx].maintenanceMessage
        )
        modules[idx] = updated
        return Result.success(updated)
    }

    override suspend fun getCmsContent(): Result<CmsContentState> =
        Result.success(CmsContentState(announcements = cmsAnnouncements.toList()))

    override suspend fun createAnnouncement(
        title: String, body: String, severity: String, publish: Boolean, previewConfirmed: Boolean
    ): Result<CmsContentState> {
        if (publish && !previewConfirmed) {
            return Result.failure(AdminServiceException("ANNOUNCEMENT_PREVIEW_REQUIRED", "Preview confirmation required."))
        }
        cmsAnnouncements.add(
            CmsAnnouncement(
                id = "ann_${cmsAnnouncements.size + 1}",
                title = title,
                body = body,
                severity = severity,
                status = if (publish) "published" else "draft",
                previewConfirmed = previewConfirmed
            )
        )
        return getCmsContent()
    }

    override suspend fun updateAnnouncementStatus(id: String, status: String, previewConfirmed: Boolean): Result<CmsContentState> =
        getCmsContent()

    override suspend fun updateMaintenanceNotice(enabled: Boolean, title: String, message: String, estimatedEndAt: String?): Result<CmsContentState> =
        getCmsContent()

    override suspend fun upsertFaq(question: String, answer: String, category: String, published: Boolean): Result<CmsContentState> =
        getCmsContent()

    override suspend fun upsertHelpArticle(title: String, category: String, summary: String, published: Boolean): Result<CmsContentState> =
        getCmsContent()

    override suspend fun updateLegalLinks(termsUrl: String?, privacyPolicyUrl: String?, supportEmail: String?): Result<CmsContentState> =
        getCmsContent()

    override suspend fun createNotification(title: String, message: String, targetSegment: String): Result<CmsContentState> =
        getCmsContent()

    override suspend fun getAnalytics(fromDate: String?, toDate: String?): Result<AdminAnalyticsReport> =
        Result.success(AdminAnalyticsReport(fromDate = "2026-12-01", toDate = "2026-12-07", totalTrackedUsers = 3))

    override suspend fun exportAnalyticsCsv(fromDate: String?, toDate: String?): Result<String> =
        Result.success("date,newTrackedUsers,activeRequests,aiRequests,failedRequests,verifiedPayments,verifiedRevenueBdt\n2026-12-07,3,2,24,1,0,0")

    override suspend fun getSystemHealth(): Result<AdminSystemHealth> =
        Result.success(AdminSystemHealth(backendStatus = "ok", serviceName = "ai-super-hub-backend", appVersion = "1.22.0"))

    override suspend fun getSystemLogs(level: String?, limit: Int): Result<List<SanitizedSystemLog>> =
        Result.success(emptyList())

    override suspend fun getSettings(): Result<AdminAppSettings> = Result.success(AdminAppSettings())

    override suspend fun updateSettings(
        appName: String, tagline: String, defaultLanguage: String, globalMaintenanceMode: Boolean,
        maintenanceBanner: String, notificationsEnabled: Boolean, requirePreviewBeforePublish: Boolean,
        privacyRetentionDays: Int, sessionTtlMinutes: Int
    ): Result<AdminAppSettings> = Result.success(AdminAppSettings(appName = appName))

    override suspend fun getAuditLogs(limit: Int): Result<List<AdminActivityLog>> = Result.success(emptyList())
}
