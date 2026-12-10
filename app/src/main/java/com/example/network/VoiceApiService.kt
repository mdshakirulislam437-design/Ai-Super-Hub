package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import java.util.concurrent.TimeUnit

interface VoiceApiService {

    @GET("api/v1/voice/capabilities")
    suspend fun getCapabilities(
        @Query("language") language: String? = null,
        @Query("style") style: String? = null
    ): Response<VoiceCapabilitiesApiResponse>

    @Multipart
    @POST("api/v1/voice/transcribe")
    suspend fun transcribeAudio(
        @Part file: MultipartBody.Part,
        @Part("language") language: RequestBody,
        @Part("projectId") projectId: RequestBody? = null,
        @Part("wordTimestamps") wordTimestamps: RequestBody? = null
    ): Response<SubtitleJobApiResponse>

    @POST("api/v1/voice/synthesize")
    suspend fun synthesizeSpeech(
        @Body request: AudioTtsRequest
    ): Response<AudioTtsJobApiResponse>

    @POST("api/v1/voice/translate")
    suspend fun translateTranscript(
        @Body request: VoiceTranslateApiRequest
    ): Response<VoiceTranslateApiResponse>

    @GET("api/v1/voice/jobs/{jobId}")
    suspend fun getJob(
        @Path("jobId") jobId: String
    ): Response<VoiceJobLookupApiResponse>

    @POST("api/v1/voice/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String
    ): Response<VoiceJobLookupApiResponse>

    @GET("api/v1/voice/history")
    suspend fun getHistory(
        @Query("projectId") projectId: String? = null,
        @Query("kind") kind: String? = null,
        @Query("limit") limit: Int = 40
    ): Response<VoiceHistoryApiResponse>

    @DELETE("api/v1/voice/history/{historyId}")
    suspend fun deleteHistory(
        @Path("historyId") historyId: String
    ): Response<VoiceDeleteHistoryApiResponse>

    @Streaming
    @GET("api/v1/voice/assets/{jobId}")
    suspend fun downloadAsset(
        @Path("jobId") jobId: String
    ): Response<ResponseBody>
}

object VoiceApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): VoiceApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val builder = original.newBuilder()
                .header("Accept", "application/json")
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
            .writeTimeout(95L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(VoiceApiService::class.java)
    }
}
