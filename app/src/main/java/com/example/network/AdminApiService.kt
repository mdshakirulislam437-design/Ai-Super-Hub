package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface AdminApiService {
    @GET("api/v1/admin/auth/status")
    suspend fun getAuthStatus(): Response<AdminAuthStatusApiResponse>

    @POST("api/v1/admin/auth/bootstrap")
    suspend fun bootstrapOwner(
        @Body request: AdminPasscodeApiRequest
    ): Response<AdminSessionApiResponse>

    @POST("api/v1/admin/auth/login")
    suspend fun login(
        @Body request: AdminPasscodeApiRequest
    ): Response<AdminSessionApiResponse>

    @POST("api/v1/admin/auth/logout")
    suspend fun logout(): Response<ResponseBody>

    @GET("api/v1/admin/overview")
    suspend fun getOverview(): Response<AdminOverviewApiResponse>

    @GET("api/v1/admin/users")
    suspend fun searchUsers(
        @Query("q") query: String? = null,
        @Query("status") status: String? = null,
        @Query("planId") planId: String? = null,
        @Query("limit") limit: Int = 50
    ): Response<AdminUsersListApiResponse>

    @GET("api/v1/admin/users/{uid}")
    suspend fun getUserDetail(
        @Path("uid") uid: String
    ): Response<AdminUserDetailApiResponse>

    @POST("api/v1/admin/users/{uid}/status")
    suspend fun updateUserStatus(
        @Path("uid") uid: String,
        @Body request: AdminUserStatusApiRequest
    ): Response<AdminUserStatusApiResponse>

    @GET("api/v1/admin/support-requests")
    suspend fun listSupportRequests(
        @Query("uid") uid: String? = null
    ): Response<AdminSupportListApiResponse>

    @PATCH("api/v1/admin/support-requests/{ticketId}")
    suspend fun updateSupportRequest(
        @Path("ticketId") ticketId: String,
        @Body request: AdminSupportUpdateApiRequest
    ): Response<AdminSupportMutationApiResponse>

    @GET("api/v1/admin/providers")
    suspend fun listProviders(): Response<AdminProvidersListApiResponse>

    @PATCH("api/v1/admin/providers/{providerId}")
    suspend fun updateProvider(
        @Path("providerId") providerId: String,
        @Body request: AdminProviderUpdateApiRequest
    ): Response<AdminProviderMutationApiResponse>

    @POST("api/v1/admin/providers/probe")
    suspend fun probeProviders(): Response<AdminProvidersListApiResponse>

    @GET("api/v1/admin/subscriptions/overview")
    suspend fun getSubscriptionsOverview(): Response<AdminSubscriptionsBundleApiResponse>

    @PATCH("api/v1/admin/subscriptions/plans/{planId}")
    suspend fun updatePlan(
        @Path("planId") planId: String,
        @Body request: AdminUpdatePlanApiRequest
    ): Response<AdminPlanUpdateApiResponse>

    @POST("api/v1/admin/subscriptions/users/{uid}")
    suspend fun manageUserSubscription(
        @Path("uid") uid: String,
        @Body request: AdminUserSubManageApiRequest
    ): Response<ResponseBody>

    @GET("api/v1/admin/payments")
    suspend fun getPaymentsSummary(
        @Query("state") state: String? = null,
        @Query("q") query: String? = null
    ): Response<AdminPaymentsBundleApiResponse>

    @POST("api/v1/admin/payments/{paymentId}/review")
    suspend fun reviewPayment(
        @Path("paymentId") paymentId: String,
        @Body request: AdminReviewPaymentApiRequest
    ): Response<PaymentMutationApiResponse>

    @POST("api/v1/admin/payments/{paymentId}/refund")
    suspend fun refundPayment(
        @Path("paymentId") paymentId: String,
        @Body request: AdminRefundPaymentApiRequest
    ): Response<PaymentMutationApiResponse>

    @POST("api/v1/admin/credits/adjust")
    suspend fun adjustCredits(
        @Body request: AdminCreditAdjustmentApiRequest
    ): Response<AdminAdjustCreditsApiResponse>

    @GET("api/v1/admin/modules")
    suspend fun listModules(): Response<AdminModulesListApiResponse>

    @PATCH("api/v1/admin/modules/{moduleId}")
    suspend fun updateModule(
        @Path("moduleId") moduleId: String,
        @Body request: AdminModuleUpdateApiRequest
    ): Response<AdminModuleMutationApiResponse>

    @GET("api/v1/admin/content")
    suspend fun getCmsContent(): Response<AdminCmsContentApiResponse>

    @POST("api/v1/admin/content/announcements")
    suspend fun createAnnouncement(
        @Body request: AdminAnnouncementCreateApiRequest
    ): Response<ResponseBody>

    @PATCH("api/v1/admin/content/announcements/{id}")
    suspend fun updateAnnouncementStatus(
        @Path("id") id: String,
        @Body request: AdminAnnouncementPublishApiRequest
    ): Response<ResponseBody>

    @PATCH("api/v1/admin/content/announcements/{id}/edit")
    suspend fun editAnnouncement(
        @Path("id") id: String,
        @Body request: AdminAnnouncementEditApiRequest
    ): Response<ResponseBody>

    @PATCH("api/v1/admin/content/maintenance")
    suspend fun updateMaintenanceNotice(
        @Body request: AdminMaintenanceNoticeApiRequest
    ): Response<ResponseBody>

    @POST("api/v1/admin/content/faqs")
    suspend fun upsertFaq(
        @Body request: AdminFaqApiRequest
    ): Response<ResponseBody>

    @POST("api/v1/admin/content/help-articles")
    suspend fun upsertHelpArticle(
        @Body request: AdminHelpArticleApiRequest
    ): Response<ResponseBody>

    @PATCH("api/v1/admin/content/legal-links")
    suspend fun updateLegalLinks(
        @Body request: AdminLegalLinksApiRequest
    ): Response<ResponseBody>

    @POST("api/v1/admin/content/notifications")
    suspend fun createNotification(
        @Body request: AdminNotificationApiRequest
    ): Response<ResponseBody>

    @GET("api/v1/admin/analytics")
    suspend fun getAnalytics(
        @Query("from") fromDate: String? = null,
        @Query("to") toDate: String? = null
    ): Response<AdminAnalyticsApiResponse>

    @GET("api/v1/admin/analytics/export")
    suspend fun exportAnalyticsCsv(
        @Query("from") fromDate: String? = null,
        @Query("to") toDate: String? = null
    ): Response<ResponseBody>

    @GET("api/v1/admin/system/health")
    suspend fun getSystemHealth(): Response<AdminSystemHealthApiResponse>

    @GET("api/v1/admin/system/logs")
    suspend fun getSystemLogs(
        @Query("level") level: String? = null,
        @Query("limit") limit: Int = 60
    ): Response<AdminSystemLogsApiResponse>

    @GET("api/v1/admin/settings")
    suspend fun getSettings(): Response<AdminAppSettingsApiResponse>

    @PATCH("api/v1/admin/settings")
    suspend fun updateSettings(
        @Body request: AdminSettingsUpdateApiRequest
    ): Response<AdminAppSettingsApiResponse>

    @GET("api/v1/admin/audit-logs")
    suspend fun getAuditLogs(
        @Query("limit") limit: Int = 100
    ): Response<AdminAuditLogsApiResponse>

    @GET("api/v1/admin/notifications/history")
    suspend fun getNotificationHistory(
        @Query("limit") limit: Int = 100
    ): Response<AdminNotificationHistoryApiResponse>

    @GET("api/v1/admin/security/dashboard")
    suspend fun getSecurityDashboard(): Response<AdminSecurityDashboardApiResponse>

    @POST("api/v1/admin/security/roles")
    suspend fun assignRole(
        @Body request: AdminAssignRoleApiRequest
    ): Response<ResponseBody>

    @POST("api/v1/admin/security/incidents/{id}/resolve")
    suspend fun resolveIncident(
        @Path("id") incidentId: String,
        @Body request: AdminResolveIncidentApiRequest
    ): Response<AdminResolveIncidentApiResponse>

    @POST("api/v1/admin/security/backups")
    suspend fun createBackup(): Response<AdminBackupMutationApiResponse>

    @POST("api/v1/admin/security/backups/{id}/verify-restore")
    suspend fun verifyBackupRestore(
        @Path("id") backupId: String
    ): Response<AdminBackupMutationApiResponse>

    @GET("api/v1/admin/localization/overview")
    suspend fun getLocalizationOverview(): Response<AdminLocalizationOverviewApiResponse>

    @PATCH("api/v1/admin/localization/fallback")
    suspend fun setLocalizationFallback(
        @Body request: AdminLocalizationSetFallbackRequest
    ): Response<ResponseBody>

    @POST("api/v1/admin/localization/packs")
    suspend fun upsertLocalizationPack(
        @Body request: AdminLocalizationUpsertPackRequest
    ): Response<AdminLanguagePackMutationApiResponse>

    @PATCH("api/v1/admin/localization/packs/{code}/keys")
    suspend fun updateLocalizationPackKeys(
        @Path("code") code: String,
        @Body request: AdminLocalizationUpdateKeysRequest
    ): Response<AdminLanguagePackMutationApiResponse>

    @POST("api/v1/admin/localization/packs/{code}/publish")
    suspend fun publishLocalizationPack(
        @Path("code") code: String
    ): Response<AdminLanguagePackMutationApiResponse>

    @PATCH("api/v1/admin/localization/packs/{code}/status")
    suspend fun enableLocalizationPack(
        @Path("code") code: String,
        @Body request: AdminLocalizationEnableRequest
    ): Response<AdminLanguagePackMutationApiResponse>

    @GET("api/v1/admin/support/overview")
    suspend fun getSupportOverview(): Response<AdminSupportOverviewApiResponse>

    @GET("api/v1/admin/support/tickets")
    suspend fun listAdminSupportTickets(
        @Query("status") status: String? = null,
        @Query("category") category: String? = null,
        @Query("priority") priority: String? = null,
        @Query("escalated") escalated: String? = null,
        @Query("q") query: String? = null
    ): Response<SupportTicketListApiResponse>

    @GET("api/v1/admin/support/tickets/{ticketId}")
    suspend fun getAdminSupportTicketDetail(
        @Path("ticketId") ticketId: String
    ): Response<SupportTicketDetailApiResponse>

    @POST("api/v1/admin/support/tickets/{ticketId}/assign")
    suspend fun assignAdminSupportTicket(
        @Path("ticketId") ticketId: String,
        @Body request: AdminSupportAssignApiRequest
    ): Response<AdminSupportTicketMutationApiResponse>

    @POST("api/v1/admin/support/tickets/{ticketId}/reply")
    suspend fun replyToAdminSupportTicket(
        @Path("ticketId") ticketId: String,
        @Body request: AdminSupportReplyApiRequest
    ): Response<SupportTicketDetailApiResponse>

    @PATCH("api/v1/admin/support/tickets/{ticketId}/status")
    suspend fun updateAdminSupportTicketStatus(
        @Path("ticketId") ticketId: String,
        @Body request: AdminSupportStatusApiRequest
    ): Response<AdminSupportTicketMutationApiResponse>

    @POST("api/v1/admin/support/tickets/{ticketId}/notes")
    suspend fun addAdminSupportInternalNote(
        @Path("ticketId") ticketId: String,
        @Body request: AdminSupportInternalNoteApiRequest
    ): Response<AdminSupportInternalNoteMutationApiResponse>

    @GET("api/v1/admin/support/feedback")
    suspend fun listAdminSupportFeedback(): Response<FeedbackListApiResponse>

    @GET("api/v1/admin/support/bug-reports")
    suspend fun listAdminSupportBugReports(): Response<BugReportListApiResponse>

    @POST("api/v1/admin/support/retention/purge")
    suspend fun purgeExpiredSupportAttachments(): Response<AdminSupportPurgeAttachmentsApiResponse>
}

object AdminApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider,
        adminSessionTokenProvider: () -> String?
    ): AdminApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val bearer = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val adminSession = adminSessionTokenProvider()
            val builder = original.newBuilder()
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
            if (!bearer.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $bearer")
            }
            if (!adminSession.isNullOrBlank()) {
                builder.header("X-Admin-Session", adminSession)
            }
            chain.proceed(builder.build())
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            redactHeader("X-Admin-Session")
            redactHeader("X-API-Key")
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }

        val client = NetworkClientPool.newBuilder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(45L, TimeUnit.SECONDS)
            .writeTimeout(45L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(AdminApiService::class.java)
    }
}
