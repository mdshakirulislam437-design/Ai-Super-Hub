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
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface SupportApiService {
    @GET("api/v1/support/help-center")
    suspend fun getHelpCenter(
        @Query("lang") languageCode: String? = null,
        @Query("category") category: String? = null,
        @Query("q") query: String? = null
    ): Response<SupportHelpCenterApiResponse>

    @GET("api/v1/support/tickets")
    suspend fun listMyTickets(): Response<SupportTicketListApiResponse>

    @POST("api/v1/support/tickets")
    suspend fun createTicket(
        @Body request: CreateSupportTicketApiRequest
    ): Response<SupportTicketDetailApiResponse>

    @GET("api/v1/support/tickets/{ticketId}")
    suspend fun getMyTicketDetail(
        @Path("ticketId") ticketId: String
    ): Response<SupportTicketDetailApiResponse>

    @POST("api/v1/support/tickets/{ticketId}/messages")
    suspend fun postTicketMessage(
        @Path("ticketId") ticketId: String,
        @Body request: PostTicketMessageApiRequest
    ): Response<SupportTicketDetailApiResponse>

    @GET("api/v1/support/attachments/{attachmentId}")
    suspend fun downloadAttachment(
        @Path("attachmentId") attachmentId: String
    ): Response<ResponseBody>

    @POST("api/v1/support/assistant")
    suspend fun askAssistant(
        @Body request: AskSupportAssistantApiRequest
    ): Response<AskSupportAssistantApiResponse>

    @POST("api/v1/support/bug-reports")
    suspend fun submitBugReport(
        @Body request: SubmitBugReportApiRequest
    ): Response<BugReportSubmitApiResponse>

    @GET("api/v1/support/bug-reports")
    suspend fun listMyBugReports(): Response<BugReportListApiResponse>

    @POST("api/v1/support/feedback")
    suspend fun submitFeedback(
        @Body request: SubmitFeedbackApiRequest
    ): Response<FeedbackSubmitApiResponse>

    @GET("api/v1/support/feedback")
    suspend fun listMyFeedback(): Response<FeedbackListApiResponse>
}

object SupportApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): SupportApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val bearer = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val builder = original.newBuilder()
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
            if (!bearer.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $bearer")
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
            .create(SupportApiService::class.java)
    }
}
