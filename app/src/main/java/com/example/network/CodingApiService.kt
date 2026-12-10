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

interface CodingApiService {
    @GET("api/v1/coding/capabilities")
    suspend fun getCapabilities(): Response<CodingCapabilitiesResponse>

    @POST("api/v1/coding/generate")
    suspend fun generateCode(@Body request: CodingGenerateRequest): Response<CodingGenerateResponse>

    @POST("api/v1/coding/explain")
    suspend fun explainCode(@Body request: CodingExplainRequest): Response<CodingExplainResponse>

    @POST("api/v1/coding/debug")
    suspend fun debugCode(@Body request: CodingDebugRequest): Response<CodingDebugResponse>

    @POST("api/v1/coding/review")
    suspend fun reviewCode(@Body request: CodingReviewRequest): Response<CodingReviewResponse>

    @POST("api/v1/coding/refactor")
    suspend fun refactorCode(@Body request: CodingRefactorRequest): Response<CodingRefactorResponse>

    @POST("api/v1/coding/convert")
    suspend fun convertCode(@Body request: CodingConvertRequest): Response<CodingConvertResponse>

    @POST("api/v1/coding/sql")
    suspend fun sqlAssistant(@Body request: CodingSqlRequest): Response<CodingSqlResponse>

    @POST("api/v1/coding/regex")
    suspend fun regexAssistant(@Body request: CodingRegexRequest): Response<CodingRegexResponse>

    @POST("api/v1/coding/api")
    suspend fun apiAssistant(@Body request: CodingApiRequest): Response<CodingApiResponse>

    @POST("api/v1/coding/project-plan")
    suspend fun projectPlan(@Body request: CodingProjectPlanRequest): Response<CodingProjectPlanResponse>

    @GET("api/v1/coding/history")
    suspend fun getHistory(@Query("limit") limit: Int = 50): Response<CodingHistoryListResponse>

    @DELETE("api/v1/coding/history/{id}")
    suspend fun deleteHistory(@Path("id") id: String): Response<CodingHistoryDeleteResponse>
}

object CodingApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): CodingApiService? {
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
            .create(CodingApiService::class.java)
    }
}
