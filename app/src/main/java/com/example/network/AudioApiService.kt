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

interface AudioApiService {
    @GET("api/v1/audio/voices")
    suspend fun getVoices(
        @Query("language") language: String? = null,
        @Query("style") style: String? = null
    ): Response<AudioVoicesApiResponse>

    @POST("api/v1/audio/tts")
    suspend fun synthesizeSpeech(
        @Body request: AudioTtsRequest
    ): Response<AudioTtsJobApiResponse>

    @POST("api/v1/audio/tts/batch")
    suspend fun synthesizeBatch(
        @Body request: AudioBatchTtsRequest
    ): Response<AudioTtsJobApiResponse>

    @POST("api/v1/audio/preview")
    suspend fun previewSpeech(
        @Body request: AudioTtsRequest
    ): Response<AudioTtsJobApiResponse>

    @GET("api/v1/audio/tts/jobs/{jobId}")
    suspend fun getJob(
        @Path("jobId") jobId: String
    ): Response<AudioTtsJobApiResponse>

    @POST("api/v1/audio/tts/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String
    ): Response<AudioTtsJobApiResponse>

    @GET("api/v1/audio/tts/history")
    suspend fun getHistory(
        @Query("projectId") projectId: String? = null,
        @Query("limit") limit: Int = 40
    ): Response<AudioHistoryApiResponse>

    @DELETE("api/v1/audio/tts/history/{generationId}")
    suspend fun deleteHistory(
        @Path("generationId") generationId: String
    ): Response<AudioDeleteHistoryApiResponse>

    @Streaming
    @GET("api/v1/audio/assets/{jobId}")
    suspend fun downloadAsset(
        @Path("jobId") jobId: String
    ): Response<ResponseBody>
}

object AudioApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): AudioApiService? {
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
            .readTimeout(65L, TimeUnit.SECONDS)
            .writeTimeout(30L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(AudioApiService::class.java)
    }
}
