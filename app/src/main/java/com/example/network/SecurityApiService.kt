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
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface SecurityApiService {
    @GET("api/v1/security/sessions")
    suspend fun listSessions(): Response<SecuritySessionsApiResponse>

    @POST("api/v1/security/logout-current")
    suspend fun logoutCurrent(): Response<ResponseBody>

    @POST("api/v1/security/logout-all")
    suspend fun logoutAll(): Response<LogoutAllApiResponse>

    @GET("api/v1/security/activity")
    suspend fun listActivity(
        @Query("limit") limit: Int = 40
    ): Response<AccountActivityListApiResponse>

    @GET("api/v1/privacy/overview")
    suspend fun getPrivacyOverview(): Response<PrivacyOverviewApiResponse>

    @GET("api/v1/privacy/export")
    suspend fun exportPrivacyData(): Response<ResponseBody>

    @DELETE("api/v1/privacy/chats")
    suspend fun deleteChats(): Response<DeleteChatsApiResponse>

    @DELETE("api/v1/privacy/files")
    suspend fun deleteFiles(): Response<DeleteFilesApiResponse>

    @POST("api/v1/privacy/account/delete")
    suspend fun deleteAccount(
        @Body request: AccountDeletionApiRequest
    ): Response<AccountDeletionApiResponse>
}

object SecurityApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): SecurityApiService? {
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
            .create(SecurityApiService::class.java)
    }
}
