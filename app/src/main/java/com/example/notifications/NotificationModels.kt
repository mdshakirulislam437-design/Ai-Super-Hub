package com.example.notifications

enum class NotificationCategory(val wireValue: String, val displayName: String) {
    AI_STUDIO("ai_studio", "AI Studio"),
    SUBSCRIPTION("subscription", "Subscription"),
    PAYMENT("payment", "Payment"),
    ANNOUNCEMENT("announcement", "Announcements"),
    SECURITY("security", "Security"),
    SYSTEM("system", "System");

    companion object {
        fun fromWire(raw: String?): NotificationCategory =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class NotificationSeverity(val wireValue: String) {
    INFO("info"),
    SUCCESS("success"),
    WARNING("warning"),
    CRITICAL("critical");

    companion object {
        fun fromWire(raw: String?): NotificationSeverity =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: INFO
    }
}

enum class DeliveryChannelStatus(val wireValue: String, val label: String) {
    DELIVERED("delivered", "Delivered"),
    FAILED("failed", "Delivery Failed"),
    SKIPPED_DISABLED("skipped_disabled", "Disabled by Preference"),
    SKIPPED_UNCONFIGURED("skipped_unconfigured", "Provider Not Configured"),
    SKIPPED_NO_DEVICE("skipped_no_device", "No Registered Device"),
    SKIPPED_NO_RECIPIENT("skipped_no_recipient", "No Recipient Email"),
    NOT_ATTEMPTED("not_attempted", "Not Attempted");

    companion object {
        fun fromWire(raw: String?): DeliveryChannelStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: NOT_ATTEMPTED
    }
}

data class AppNotificationItem(
    val id: String,
    val uid: String = "",
    val eventKey: String = "",
    val category: NotificationCategory = NotificationCategory.SYSTEM,
    val severity: NotificationSeverity = NotificationSeverity.INFO,
    val localizedKey: String = "",
    val language: String = "en",
    val title: String,
    val message: String,
    val actionRoute: String? = null,
    val resourceId: String? = null,
    val read: Boolean = false,
    val readAt: String? = null,
    val pushStatus: DeliveryChannelStatus = DeliveryChannelStatus.NOT_ATTEMPTED,
    val emailStatus: DeliveryChannelStatus = DeliveryChannelStatus.NOT_ATTEMPTED,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class NotificationPreferencesState(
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

data class PushDeviceItem(
    val deviceId: String,
    val platform: String = "android",
    val tokenMasked: String = "",
    val appVersion: String = "",
    val locale: String = "en",
    val active: Boolean = true,
    val lastDeliveredAt: String? = null,
    val lastErrorCode: String? = null,
    val updatedAt: String = ""
)

data class NotificationChannelProviderInfo(
    val providerId: String = "unconfigured",
    val enabled: Boolean = false,
    val configured: Boolean = false,
    val status: String = "unconfigured",
    val message: String = "Provider is not configured on backend."
)

data class NotificationProviderStatusBundle(
    val push: NotificationChannelProviderInfo = NotificationChannelProviderInfo(providerId = "fcm_v1"),
    val email: NotificationChannelProviderInfo = NotificationChannelProviderInfo(providerId = "unconfigured")
)

data class NotificationInboxSnapshot(
    val notifications: List<AppNotificationItem> = emptyList(),
    val unreadCount: Int = 0,
    val totalCount: Int = 0,
    val providerStatus: NotificationProviderStatusBundle = NotificationProviderStatusBundle()
)

data class NotificationPreferencesSnapshot(
    val preferences: NotificationPreferencesState = NotificationPreferencesState(),
    val providerStatus: NotificationProviderStatusBundle = NotificationProviderStatusBundle()
)

data class NotificationDeliveryLogItem(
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

data class NotificationAuditLogItem(
    val id: String = "",
    val timestamp: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetUid: String? = null,
    val details: String = ""
)

data class AdminNotificationHistoryBundle(
    val deliveryLogs: List<NotificationDeliveryLogItem> = emptyList(),
    val auditLogs: List<NotificationAuditLogItem> = emptyList()
)
