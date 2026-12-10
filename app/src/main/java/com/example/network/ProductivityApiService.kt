package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface ProductivityApiService {
    @GET("api/v1/productivity/capabilities")
    suspend fun getCapabilities(): Response<ProductivityCapabilitiesApiResponse>

    @POST("api/v1/productivity/assistant")
    suspend fun runAssistant(
        @Body request: ProductivityAssistantApiRequest
    ): Response<ProductivityAssistantApiResponse>

    @POST("api/v1/productivity/projects/plan")
    suspend fun generateProjectPlan(
        @Body request: ProjectPlanApiRequest
    ): Response<ProjectPlanApiResponse>

    @POST("api/v1/productivity/meetings/assistant")
    suspend fun runMeetingAssistant(
        @Body request: MeetingAssistantApiRequest
    ): Response<MeetingAssistantApiResponse>

    @POST("api/v1/productivity/meetings/transcribe")
    suspend fun transcribeMeetingAudio(
        @Body request: MeetingAudioTranscribeApiRequest
    ): Response<MeetingAudioTranscribeApiResponse>

    @POST("api/v1/productivity/notes/summarize")
    suspend fun summarizeNote(
        @Body request: NoteSummarizeApiRequest
    ): Response<NoteSummarizeApiResponse>
}

object ProductivityApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): ProductivityApiService? {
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
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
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
            .create(ProductivityApiService::class.java)
    }
}
