package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ResearchApiService {
    @GET("api/v1/research/capabilities")
    suspend fun getCapabilities(): Response<ResearchCapabilitiesResponse>

    @POST("api/v1/research/quick")
    suspend fun quickResearch(@Body request: QuickResearchRequest): Response<QuickResearchResponse>

    @POST("api/v1/research/deep")
    suspend fun deepResearch(@Body request: DeepResearchRequest): Response<DeepResearchResponse>

    @POST("api/v1/research/plan")
    suspend fun generatePlan(@Body request: ResearchPlanRequest): Response<ResearchPlanResponse>

    @POST("api/v1/research/search")
    suspend fun searchSources(@Body request: ResearchSearchRequest): Response<ResearchSearchResponse>

    @POST("api/v1/research/analyze")
    suspend fun analyzeFindings(@Body request: ResearchAnalyzeRequest): Response<ResearchAnalyzeResponse>

    @POST("api/v1/research/compare")
    suspend fun compareSources(@Body request: ResearchCompareRequest): Response<ResearchCompareResponse>

    @POST("api/v1/research/report")
    suspend fun generateReport(@Body request: ResearchReportRequest): Response<ResearchReportResponse>

    @POST("api/v1/research/chat")
    suspend fun researchChat(@Body request: ResearchChatRequest): Response<ResearchChatResponse>

    @GET("api/v1/research/jobs/{jobId}")
    suspend fun getJob(@Path("jobId") jobId: String): Response<ResearchJobResponse>

    @POST("api/v1/research/jobs/{jobId}/cancel")
    suspend fun cancelJob(@Path("jobId") jobId: String): Response<ResearchJobResponse>

    @POST("api/v1/research/jobs/{jobId}/pause")
    suspend fun pauseJob(@Path("jobId") jobId: String): Response<ResearchJobResponse>

    @GET("api/v1/research/history")
    suspend fun getHistory(@Query("limit") limit: Int = 50): Response<ResearchHistoryListResponse>

    @DELETE("api/v1/research/history/{id}")
    suspend fun deleteHistory(@Path("id") id: String): Response<ResearchDeleteResponse>
}

object ResearchApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): ResearchApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val builder = original.newBuilder()
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            redactHeader("X-API-Key")
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        val client = NetworkClientPool.newBuilder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(120L, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(ResearchApiService::class.java)
    }
}
