package com.example.notifications

import android.content.Context
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.MarkAllReadApiRequest
import com.example.network.NotificationApiFactory
import com.example.network.NotificationApiService
import com.example.network.PushDeviceRegisterApiRequest
import com.example.network.UpdateNotificationPreferencesApiRequest
import com.example.network.toDomain
import org.json.JSONObject

class NotificationServiceException(
    val errorCode: String?,
    message: String
) : Exception(message)

interface NotificationBackendGateway {
    val isConfigured: Boolean

    suspend fun listNotifications(
        category: NotificationCategory? = null,
        unreadOnly: Boolean = false,
        limit: Int = 60
    ): Result<NotificationInboxSnapshot>

    suspend fun getUnreadCount(): Result<Int>
    suspend fun getNotificationDetails(id: String): Result<AppNotificationItem>
    suspend fun markAsRead(id: String): Result<Pair<AppNotificationItem, Int>>
    suspend fun markAllAsRead(category: NotificationCategory? = null): Result<Pair<Int, Int>>
    suspend fun deleteNotification(id: String): Result<Int>
    suspend fun getPreferences(): Result<NotificationPreferencesSnapshot>
    suspend fun updatePreferences(request: UpdateNotificationPreferencesApiRequest): Result<NotificationPreferencesSnapshot>
    suspend fun listDevices(): Result<List<PushDeviceItem>>
    suspend fun registerDeviceToken(
        deviceId: String,
        token: String,
        appVersion: String,
        locale: String
    ): Result<PushDeviceItem>

    suspend fun unregisterDeviceToken(deviceId: String): Result<Int>
}

class BackendNotificationGateway(
    private val configuration: BackendConfiguration,
    authProvider: BackendAuthProvider,
    apiOverride: NotificationApiService? = null
) : NotificationBackendGateway {

    private val api: NotificationApiService? =
        apiOverride ?: NotificationApiFactory.create(configuration, authProvider)

    override val isConfigured: Boolean
        get() = configuration.isConfigured && api != null

    override suspend fun listNotifications(
        category: NotificationCategory?,
        unreadOnly: Boolean,
        limit: Int
    ): Result<NotificationInboxSnapshot> = callApi { service ->
        val response = service.listNotifications(
            category = category?.wireValue,
            unreadOnly = if (unreadOnly) true else null,
            limit = limit
        )
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        val body = response.body() ?: throw NotificationServiceException(null, "Empty notification inbox response.")
        body.toDomain()
    }

    override suspend fun getUnreadCount(): Result<Int> = callApi { service ->
        val response = service.getUnreadCount()
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        response.body()?.unreadCount ?: 0
    }

    override suspend fun getNotificationDetails(id: String): Result<AppNotificationItem> = callApi { service ->
        val response = service.getNotificationDetails(id)
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        response.body()?.notification?.toDomain()
            ?: throw NotificationServiceException("NOTIFICATION_NOT_FOUND", "Notification not found.")
    }

    override suspend fun markAsRead(id: String): Result<Pair<AppNotificationItem, Int>> = callApi { service ->
        val response = service.markAsRead(id)
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        val body = response.body() ?: throw NotificationServiceException(null, "Empty mark-read response.")
        val item = body.notification?.toDomain()
            ?: throw NotificationServiceException(null, "Missing notification in mark-read response.")
        item to body.unreadCount
    }

    override suspend fun markAllAsRead(category: NotificationCategory?): Result<Pair<Int, Int>> = callApi { service ->
        val response = service.markAllAsRead(MarkAllReadApiRequest(category = category?.wireValue))
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        val body = response.body() ?: throw NotificationServiceException(null, "Empty mark-all response.")
        body.updatedCount to body.unreadCount
    }

    override suspend fun deleteNotification(id: String): Result<Int> = callApi { service ->
        val response = service.deleteNotification(id)
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        response.body()?.unreadCount ?: 0
    }

    override suspend fun getPreferences(): Result<NotificationPreferencesSnapshot> = callApi { service ->
        val response = service.getPreferences()
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        val body = response.body() ?: throw NotificationPreferencesException()
        body.toDomain()
    }

    override suspend fun updatePreferences(
        request: UpdateNotificationPreferencesApiRequest
    ): Result<NotificationPreferencesSnapshot> = callApi { service ->
        val response = service.updatePreferences(request)
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        val body = response.body() ?: throw NotificationPreferencesException()
        body.toDomain()
    }

    override suspend fun listDevices(): Result<List<PushDeviceItem>> = callApi { service ->
        val response = service.listDevices()
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        response.body()?.devices?.map { it.toDomain() } ?: emptyList()
    }

    override suspend fun registerDeviceToken(
        deviceId: String,
        token: String,
        appVersion: String,
        locale: String
    ): Result<PushDeviceItem> = callApi { service ->
        val response = service.registerDeviceToken(
            PushDeviceRegisterApiRequest(
                deviceId = deviceId,
                token = token,
                platform = "android",
                appVersion = appVersion,
                locale = locale
            )
        )
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        response.body()?.device?.toDomain()
            ?: throw NotificationServiceException(null, "Empty device registration response.")
    }

    override suspend fun unregisterDeviceToken(deviceId: String): Result<Int> = callApi { service ->
        val response = service.unregisterDeviceToken(deviceId)
        if (!response.isSuccessful) throw parseHttpError(response.errorBody()?.string(), response.code())
        response.body()?.devicesCount ?: 0
    }

    private suspend fun <T> callApi(block: suspend (NotificationApiService) -> T): Result<T> {
        val service = api
        if (!configuration.isConfigured || service == null) {
            return Result.failure(
                NotificationServiceException(
                    "BACKEND_UNCONFIGURED",
                    "Backend server URL is not configured."
                )
            )
        }
        return runCatching { block(service) }
    }

    private fun NotificationPreferencesException() =
        NotificationServiceException(null, "Empty notification preferences response.")

    private fun parseHttpError(rawError: String?, statusCode: Int): NotificationServiceException {
        if (!rawError.isNullOrBlank()) {
            val parsed = runCatching { JSONObject(rawError) }.getOrNull()
            val errorObj = parsed?.optJSONObject("error")
            val code = errorObj?.optString("code")?.takeIf { it.isNotBlank() }
            val message = errorObj?.optString("message")?.takeIf { it.isNotBlank() }
            if (!message.isNullOrBlank()) {
                return NotificationServiceException(code, message)
            }
        }
        return NotificationServiceException("HTTP_$statusCode", "Notification request failed (HTTP $statusCode).")
    }

    companion object {
        fun fromContext(context: Context): BackendNotificationGateway {
            return BackendNotificationGateway(
                configuration = BackendConfiguration(),
                authProvider = FirebaseBackendAuthProvider()
            )
        }
    }
}
