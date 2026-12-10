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
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface NotificationApiService {
    @GET("api/v1/notifications")
    suspend fun listNotifications(
        @Query("category") category: String? = null,
        @Query("unreadOnly") unreadOnly: Boolean? = null,
        @Query("limit") limit: Int = 50
    ): Response<NotificationInboxApiResponse>

    @GET("api/v1/notifications/unread-count")
    suspend fun getUnreadCount(): Response<UnreadCountApiResponse>

    @GET("api/v1/notifications/{id}")
    suspend fun getNotificationDetails(
        @Path("id") id: String
    ): Response<NotificationDetailsApiResponse>

    @PATCH("api/v1/notifications/{id}/read")
    suspend fun markAsRead(
        @Path("id") id: String
    ): Response<NotificationMarkReadApiResponse>

    @POST("api/v1/notifications/read-all")
    suspend fun markAllAsRead(
        @Body request: MarkAllReadApiRequest = MarkAllReadApiRequest()
    ): Response<NotificationMarkAllReadApiResponse>

    @DELETE("api/v1/notifications/{id}")
    suspend fun deleteNotification(
        @Path("id") id: String
    ): Response<NotificationDeleteApiResponse>

    @GET("api/v1/notifications/preferences")
    suspend fun getPreferences(): Response<NotificationPreferencesApiResponse>

    @PATCH("api/v1/notifications/preferences")
    suspend fun updatePreferences(
        @Body request: UpdateNotificationPreferencesApiRequest
    ): Response<NotificationPreferencesApiResponse>

    @GET("api/v1/notifications/devices")
    suspend fun listDevices(): Response<PushDevicesListApiResponse>

    @POST("api/v1/notifications/devices/register")
    suspend fun registerDeviceToken(
        @Body request: PushDeviceRegisterApiRequest
    ): Response<PushDeviceRegisterApiResponse>

    @DELETE("api/v1/notifications/devices/{deviceId}")
    suspend fun unregisterDeviceToken(
        @Path("deviceId") deviceId: String
    ): Response<PushDeviceUnregisterApiResponse>
}

object NotificationApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): NotificationApiService? {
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
            .readTimeout(30L, TimeUnit.SECONDS)
            .writeTimeout(30L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(NotificationApiService::class.java)
    }
}
