package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface SubtitleApiService {

    @GET("api/v1/subtitles/languages")
    suspend fun getSupportedLanguages(): Response<SubtitleLanguagesApiResponse>

    @Multipart
    @POST("api/v1/subtitles/transcribe")
    suspend fun transcribeMedia(
        @Part file: MultipartBody.Part,
        @Part("language") language: RequestBody,
        @Part("projectId") projectId: RequestBody? = null,
        @Part("wordTimestamps") wordTimestamps: RequestBody? = null
    ): Response<SubtitleJobApiResponse>

    @GET("api/v1/subtitles/jobs/{jobId}")
    suspend fun getJobStatus(
        @Path("jobId") jobId: String
    ): Response<SubtitleJobApiResponse>

    @POST("api/v1/subtitles/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String
    ): Response<SubtitleJobApiResponse>
}

object SubtitleApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): SubtitleApiService? {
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
            .create(SubtitleApiService::class.java)
    }
}
