package com.example.network

import com.example.notifications.AppNotificationItem
import com.example.notifications.DeliveryChannelStatus
import com.example.notifications.NotificationAuditLogItem
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationChannelProviderInfo
import com.example.notifications.NotificationDeliveryLogItem
import com.example.notifications.NotificationInboxSnapshot
import com.example.notifications.NotificationPreferencesSnapshot
import com.example.notifications.NotificationPreferencesState
import com.example.notifications.NotificationProviderStatusBundle
import com.example.notifications.NotificationSeverity
import com.example.notifications.PushDeviceItem
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class NotificationChannelProviderDto(
    val providerId: String = "unconfigured",
    val enabled: Boolean = false,
    val configured: Boolean = false,
    val status: String = "unconfigured",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class NotificationProviderStatusDto(
    val push: NotificationChannelProviderDto = NotificationChannelProviderDto(providerId = "fcm_v1"),
    val email: NotificationChannelProviderDto = NotificationChannelProviderDto(providerId = "unconfigured")
)

@JsonClass(generateAdapter = true)
data class NotificationItemDto(
    val id: String = "",
    val uid: String = "",
    val eventKey: String = "",
    val category: String = "system",
    val severity: String = "info",
    val localizedKey: String = "",
    val language: String = "en",
    val title: String = "",
    val message: String = "",
    val actionRoute: String? = null,
    val resourceId: String? = null,
    val read: Boolean = false,
    val readAt: String? = null,
    val pushStatus: String = "not_attempted",
    val emailStatus: String = "not_attempted",
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class NotificationInboxApiResponse(
    val success: Boolean = false,
    val notifications: List<NotificationItemDto> = emptyList(),
    val unreadCount: Int = 0,
    val totalCount: Int = 0,
    val providerStatus: NotificationProviderStatusDto = NotificationProviderStatusDto()
)

@JsonClass(generateAdapter = true)
data class UnreadCountApiResponse(
    val success: Boolean = false,
    val unreadCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class NotificationDetailsApiResponse(
    val success: Boolean = false,
    val notification: NotificationItemDto? = null
)

@JsonClass(generateAdapter = true)
data class NotificationMarkReadApiResponse(
    val success: Boolean = false,
    val notification: NotificationItemDto? = null,
    val unreadCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class NotificationMarkAllReadApiResponse(
    val success: Boolean = false,
    val updatedCount: Int = 0,
    val unreadCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class NotificationDeleteApiResponse(
    val success: Boolean = false,
    val deleted: Boolean = false,
    val unreadCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class NotificationPreferencesDto(
    val uid: String = "",
    val pushEnabled: Boolean = true,
    val inAppEnabled: Boolean = true,
    val aiTaskUpdates: Boolean = true,
    val subscriptionUpdates: Boolean = true,
    val productAnnouncements: Boolean = true,
    val emailEnabled: Boolean = false,
    val securityAlerts: Boolean = true,
    val preferredLanguage: String = "en",
    val osPermissionStatus: String = "unknown",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class NotificationPreferencesApiResponse(
    val success: Boolean = false,
    val preferences: NotificationPreferencesDto = NotificationPreferencesDto(),
    val providerStatus: NotificationProviderStatusDto = NotificationProviderStatusDto()
)

@JsonClass(generateAdapter = true)
data class UpdateNotificationPreferencesApiRequest(
    val pushEnabled: Boolean? = null,
    val inAppEnabled: Boolean? = null,
    val aiTaskUpdates: Boolean? = null,
    val subscriptionUpdates: Boolean? = null,
    val productAnnouncements: Boolean? = null,
    val emailEnabled: Boolean? = null,
    val preferredLanguage: String? = null,
    val osPermissionStatus: String? = null
)

@JsonClass(generateAdapter = true)
data class MarkAllReadApiRequest(
    val category: String? = null
)

@JsonClass(generateAdapter = true)
data class PushDeviceDto(
    val deviceId: String = "",
    val platform: String = "android",
    val tokenMasked: String = "",
    val appVersion: String = "",
    val locale: String = "en",
    val active: Boolean = true,
    val lastDeliveredAt: String? = null,
    val lastErrorCode: String? = null,
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class PushDeviceRegisterApiRequest(
    val deviceId: String,
    val token: String,
    val platform: String = "android",
    val appVersion: String = "1.0",
    val locale: String = "en"
)

@JsonClass(generateAdapter = true)
data class PushDeviceRegisterApiResponse(
    val success: Boolean = false,
    val device: PushDeviceDto? = null,
    val devicesCount: Int = 0,
    val providerStatus: NotificationProviderStatusDto = NotificationProviderStatusDto()
)

@JsonClass(generateAdapter = true)
data class PushDevicesListApiResponse(
    val success: Boolean = false,
    val devices: List<PushDeviceDto> = emptyList(),
    val providerStatus: NotificationProviderStatusDto = NotificationProviderStatusDto()
)

@JsonClass(generateAdapter = true)
data class PushDeviceUnregisterApiResponse(
    val success: Boolean = false,
    val removed: Boolean = false,
    val devicesCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class NotificationDeliveryLogDto(
    val id: String = "",
    val timestamp: String = "",
    val notificationId: String? = null,
    val channel: String = "in_app",
    val providerId: String = "",
    val category: String = "system",
    val status: String = "",
    val errorCode: String? = null,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class NotificationAuditLogDto(
    val id: String = "",
    val timestamp: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetUid: String? = null,
    val details: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminNotificationHistoryApiResponse(
    val success: Boolean = false,
    val deliveryLogs: List<NotificationDeliveryLogDto> = emptyList(),
    val auditLogs: List<NotificationAuditLogDto> = emptyList()
)

fun NotificationChannelProviderDto.toDomain() = NotificationChannelProviderInfo(
    providerId = providerId,
    enabled = enabled,
    configured = configured,
    status = status,
    message = message
)

fun NotificationProviderStatusDto.toDomain() = NotificationProviderStatusBundle(
    push = push.toDomain(),
    email = email.toDomain()
)

fun NotificationItemDto.toDomain() = AppNotificationItem(
    id = id,
    uid = uid,
    eventKey = eventKey,
    category = NotificationCategory.fromWire(category),
    severity = NotificationSeverity.fromWire(severity),
    localizedKey = localizedKey,
    language = language,
    title = title,
    message = message,
    actionRoute = actionRoute,
    resourceId = resourceId,
    read = read,
    readAt = readAt,
    pushStatus = DeliveryChannelStatus.fromWire(pushStatus),
    emailStatus = DeliveryChannelStatus.fromWire(emailStatus),
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun NotificationInboxApiResponse.toDomain() = NotificationInboxSnapshot(
    notifications = notifications.map { it.toDomain() },
    unreadCount = unreadCount,
    totalCount = totalCount,
    providerStatus = providerStatus.toDomain()
)

fun NotificationPreferencesDto.toDomain() = NotificationPreferencesState(
    uid = uid,
    pushEnabled = pushEnabled,
    inAppEnabled = inAppEnabled,
    aiTaskUpdates = aiTaskUpdates,
    subscriptionUpdates = subscriptionUpdates,
    productAnnouncements = productAnnouncements,
    emailEnabled = emailEnabled,
    securityAlerts = securityAlerts,
    preferredLanguage = preferredLanguage,
    osPermissionStatus = osPermissionStatus,
    updatedAt = updatedAt
)

fun NotificationPreferencesApiResponse.toDomain() = NotificationPreferencesSnapshot(
    preferences = preferences.toDomain(),
    providerStatus = providerStatus.toDomain()
)

fun PushDeviceDto.toDomain() = PushDeviceItem(
    deviceId = deviceId,
    platform = platform,
    tokenMasked = tokenMasked,
    appVersion = appVersion,
    locale = locale,
    active = active,
    lastDeliveredAt = lastDeliveredAt,
    lastErrorCode = lastErrorCode,
    updatedAt = updatedAt
)

fun NotificationDeliveryLogDto.toDomain() = NotificationDeliveryLogItem(
    id = id,
    timestamp = timestamp,
    notificationId = notificationId,
    channel = channel,
    providerId = providerId,
    category = category,
    status = status,
    errorCode = errorCode,
    message = message
)

fun NotificationAuditLogDto.toDomain() = NotificationAuditLogItem(
    id = id,
    timestamp = timestamp,
    actorUid = actorUid,
    action = action,
    targetUid = targetUid,
    details = details
)
