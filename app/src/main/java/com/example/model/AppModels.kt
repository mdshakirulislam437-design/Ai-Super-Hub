package com.example.model

import androidx.compose.ui.graphics.vector.ImageVector

enum class AppRoute(val route: String) {
    HOME("home"),
    CHAT("chat"),
    TOOLS("tools"),
    HISTORY("history"),
    PROFILE("profile"),
    IMAGE_GEN("image_gen"),
    VIDEO_GEN("video_gen"),
    VOICE("voice"),
    MUSIC("music"),
    RESEARCH("research"),
    CODING("coding"),
    WRITING("writing"),
    STUDY("study"),
    PRODUCTIVITY("productivity"),
    WORKSPACE("workspace"),
    FILE_ANALYSIS("file_analysis"),
    TRANSLATOR("translator"),
    SUBSCRIPTION("subscription"),
    SETTINGS("settings"),
    HELP_SUPPORT("help_support"),
    ADMIN_DASHBOARD("admin_dashboard"),
    NOTIFICATIONS("notifications"),
    NOTIFICATION_SETTINGS("notification_settings"),
    PRIVACY_CENTER("privacy_center"),
    LANGUAGE_SETTINGS("language_settings")
}

enum class ThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM
}

enum class MessageSyncStatus(val wireValue: String) {
    SENT("sent"),
    PENDING("pending"),
    FAILED("failed"),
    STOPPED("stopped");

    companion object {
        fun fromWire(value: String?): MessageSyncStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: SENT
    }
}

enum class HistoryDateGroup {
    TODAY,
    YESTERDAY,
    PREVIOUS_7_DAYS,
    OLDER
}

enum class AttachmentType {
    CAMERA,
    PHOTO,
    IMAGE,
    FILE,
    PDF,
    DOCUMENT
}

data class AttachmentItem(
    val id: String,
    val name: String,
    val type: AttachmentType,
    val mimeType: String,
    val uriString: String? = null,
    val sizeBytes: Long = 0L,
    val textSnippet: String? = null
)

data class ChatMessage(
    val id: Long = 0L,
    val conversationId: Long,
    val role: MessageRole,
    val content: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val modelCategoryName: String = "Auto",
    val isDemoResponse: Boolean = true,
    val attachments: List<AttachmentItem> = emptyList(),
    val isError: Boolean = false,
    val cloudId: String = "",
    val status: MessageSyncStatus = MessageSyncStatus.SENT
)

data class Conversation(
    val id: Long = 0L,
    val title: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val modelCategoryId: String = "auto",
    val lastMessagePreview: String = "",
    val cloudId: String = "",
    val userId: String = "",
    val messageCount: Int = 0,
    val selectedProvider: String = "auto",
    val language: String = "auto",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val syncPending: Boolean = false
)

data class SyncStatusState(
    val isOffline: Boolean = false,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncError: String? = null,
    val isCloudConfigured: Boolean = false
)

data class AiModelCategory(
    val id: String,
    val name: String,
    val subtitle: String,
    val badge: String,
    val requiresBackendNotice: String = "Backend provider routing configured in Phase 2"
)

enum class ToolCategory(val title: String) {
    AI_CHAT("AI & Chat"),
    IMAGE("Image"),
    VIDEO("Video"),
    AUDIO("Audio"),
    RESEARCH("Research"),
    CODING("Coding"),
    WRITING("Writing"),
    STUDY("Study & Learning"),
    PRODUCTIVITY("Productivity"),
    WORKSPACE("Workspace"),
    DOCUMENTS("Documents")
}

data class AiTool(
    val id: String,
    val name: String,
    val description: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val targetRoute: AppRoute,
    val initialSubMode: String? = null
)

enum class SubscriptionTier(val id: String) {
    FREE("free"),
    BASIC("basic"),
    PREMIUM("premium"),
    PREMIUM_MONTHLY("premium_monthly"),
    PREMIUM_6_MONTHS("premium_6_months");

    fun toPlanId(): String = when (this) {
        FREE -> "free"
        BASIC, PREMIUM_MONTHLY -> "basic"
        PREMIUM, PREMIUM_6_MONTHS -> "premium"
    }

    companion object {
        fun fromId(id: String?): SubscriptionTier = when (id?.trim()?.lowercase()) {
            "basic", "premium_monthly" -> BASIC
            "premium", "premium_6_months" -> PREMIUM
            else -> FREE
        }
    }
}

data class SubscriptionPlan(
    val tier: SubscriptionTier,
    val name: String,
    val priceDisplay: String,
    val durationLabel: String,
    val durationDays: Int,
    val highlightTag: String?,
    val features: List<String>,
    val isProposedPrice: Boolean = false
)

data class AppSettings(
    val appLanguageCode: String = "en",
    val fallbackLanguageCode: String = "en",
    val recentLanguageCodes: List<String> = emptyList(),
    val aiResponseLanguageCode: String = "auto",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val selectedModelId: String = "auto",
    val selectedProviderId: String = "auto",
    val subscriptionTier: SubscriptionTier = SubscriptionTier.FREE,
    val subscriptionExpiresAtMillis: Long? = null,
    val freeDailyLimit: Int = 20,
    val freeDailyUsed: Int = 0,
    val notificationsEnabled: Boolean = true,
    val streamTypingEnabled: Boolean = true,
    val saveChatHistory: Boolean = true
)
