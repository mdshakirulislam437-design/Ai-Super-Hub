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

interface VideoEditApiService {
    @GET("api/v1/video-edit/capabilities")
    suspend fun getCapabilities(): Response<VideoEditCapabilitiesApiResponse>

    @POST("api/v1/video-edit/plan")
    suspend fun generatePlan(
        @Body request: VideoEditPlanApiRequest
    ): Response<VideoEditPlanApiResponse>

    @POST("api/v1/video-edit/validate")
    suspend fun validatePlan(
        @Body request: VideoEditValidateApiRequest
    ): Response<VideoEditValidateApiResponse>

    @POST("api/v1/video-edit/apply")
    suspend fun applyPlan(
        @Body request: VideoEditApplyApiRequest
    ): Response<VideoEditApplyApiResponse>

    @GET("api/v1/video-edit/jobs/{jobId}")
    suspend fun getJob(
        @Path("jobId") jobId: String
    ): Response<VideoEditJobApiResponse>

    @POST("api/v1/video-edit/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String
    ): Response<VideoEditJobApiResponse>

    @GET("api/v1/video-edit/history")
    suspend fun listHistory(
        @Query("projectId") projectId: String? = null,
        @Query("limit") limit: Int = 50
    ): Response<VideoEditHistoryListApiResponse>

    @DELETE("api/v1/video-edit/history/{historyId}")
    suspend fun deleteHistory(
        @Path("historyId") historyId: String
    ): Response<VideoEditDeleteApiResponse>
}

object VideoEditApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): VideoEditApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val builder = original.newBuilder()
                .header("Accept", "application/json")
            if (original.body != null) {
                builder.header("Content-Type", "application/json")
            }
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
            .readTimeout(config.readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(VideoEditApiService::class.java)
    }
}
