package com.example.network

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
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
import retrofit2.http.Streaming
import java.util.concurrent.TimeUnit

interface ChatApiService {
    @GET("health")
    suspend fun getHealth(): Response<BackendHealthResponse>

    @POST("api/v1/chat")
    suspend fun sendChat(@Body request: ChatApiRequest): Response<ChatApiResponse>

    @Streaming
    @POST("api/v1/chat/stream")
    suspend fun streamChat(@Body request: ChatApiRequest): Response<ResponseBody>

    @GET("api/v1/providers")
    suspend fun getProviders(): Response<ProvidersHealthResponse>

    @POST("api/v1/providers/health")
    suspend fun probeProviders(): Response<ProvidersHealthResponse> = getProviders()
}

object ChatApiFactory {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): ChatApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val isStreamRequest = original.url.encodedPath.endsWith("/stream")
            val builder = original.newBuilder()
                .header("Accept", if (isStreamRequest) "text/event-stream, application/json" else "application/json")
                .header("Content-Type", "application/json")
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            // Never log headers, prompts, or full credentials/tokens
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
            .writeTimeout(config.writeTimeoutSeconds, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ChatApiService::class.java)
    }
}
