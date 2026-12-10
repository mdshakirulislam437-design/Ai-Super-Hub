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
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import java.util.concurrent.TimeUnit

interface VideoApiService {
    @GET("api/v1/videos/capabilities")
    suspend fun getCapabilities(): Response<VideoCapabilitiesApiResponse>

    @POST("api/v1/videos/generate")
    suspend fun submitTextToVideo(
        @Body request: VideoGenerateApiRequest
    ): Response<VideoJobApiResponse>

    @POST("api/v1/videos/image-to-video")
    suspend fun submitImageToVideo(
        @Body request: ImageToVideoApiRequest
    ): Response<VideoJobApiResponse>

    @POST("api/v1/videos/storyboard")
    suspend fun submitStoryboard(
        @Body request: StoryboardApiRequest
    ): Response<StoryboardSubmitApiResponse>

    @GET("api/v1/videos/jobs/{jobId}")
    suspend fun pollJob(
        @Path("jobId") jobId: String
    ): Response<VideoJobApiResponse>

    @POST("api/v1/videos/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String
    ): Response<VideoJobApiResponse>

    @GET("api/v1/videos/history")
    suspend fun listHistory(
        @Query("projectId") projectId: String? = null,
        @Query("limit") limit: Int = 50
    ): Response<VideoHistoryListApiResponse>

    @DELETE("api/v1/videos/history/{generationId}")
    suspend fun deleteHistory(
        @Path("generationId") generationId: String
    ): Response<VideoDeleteApiResponse>

    @POST("api/v1/videos/prompt-enhance")
    suspend fun enhancePrompt(
        @Body request: VideoPromptEnhanceApiRequest
    ): Response<VideoPromptEnhanceApiResponse>

    @Streaming
    @GET("api/v1/videos/assets/{generationId}")
    suspend fun downloadAsset(
        @Path("generationId") generationId: String
    ): Response<ResponseBody>
}

object VideoApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): VideoApiService? {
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
            .readTimeout(95L, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(VideoApiService::class.java)
    }
}
