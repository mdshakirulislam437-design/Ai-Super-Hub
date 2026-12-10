package com.example.video.aiassistant

import com.squareup.moshi.JsonClass

enum class SmartEditMode(val wireId: String) {
    QUICK("quick"),
    CINEMATIC("cinematic"),
    SOCIAL_MEDIA("social_media"),
    EDUCATIONAL("educational"),
    AGRICULTURE("agriculture"),
    VLOG("vlog"),
    DOCUMENTARY("documentary");

    companion object {
        fun fromWire(value: String?): SmartEditMode =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: QUICK
    }
}

enum class SocialEditTarget(
    val wireId: String,
    val aspectRatio: String,
    val recommendedMaxDurationMs: Long?
) {
    GENERAL("general", "16:9", null),
    YOUTUBE_SHORTS("youtube_shorts", "9:16", 60_000L),
    YOUTUBE("youtube", "16:9", null),
    FACEBOOK_REELS("facebook_reels", "9:16", 60_000L),
    INSTAGRAM_REELS("instagram_reels", "9:16", 90_000L),
    TIKTOK("tiktok", "9:16", 60_000L),
    SQUARE("square", "1:1", 60_000L);

    companion object {
        fun fromWire(value: String?): SocialEditTarget =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: GENERAL
    }
}

enum class AiActionCategory(val wireId: String) {
    VIDEO("video"),
    TEXT("text"),
    AUDIO("audio"),
    SUBTITLES("subtitles"),
    VISUAL_EFFECTS("visual_effects"),
    TRANSITIONS("transitions"),
    ANIMATION("animation");

    companion object {
        fun fromWire(value: String?): AiActionCategory =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: VIDEO
    }
}

enum class AiEditOperationType(
    val wireId: String,
    val defaultCategory: AiActionCategory,
    val isDestructive: Boolean = false
) {
    // Video & Timeline
    TRIM("trim", AiActionCategory.VIDEO, isDestructive = true),
    SPLIT("split", AiActionCategory.VIDEO),
    REORDER("reorder", AiActionCategory.VIDEO),
    DUPLICATE("duplicate", AiActionCategory.VIDEO),
    DELETE_CLIP("delete_clip", AiActionCategory.VIDEO, isDestructive = true),
    CROP("crop", AiActionCategory.VIDEO),
    RESIZE("resize", AiActionCategory.VIDEO),
    ROTATE("rotate", AiActionCategory.VIDEO),
    ADJUST_DURATION("adjust_duration", AiActionCategory.VIDEO),
    CHANGE_SPEED("change_speed", AiActionCategory.VIDEO),
    CREATE_SEQUENCE("create_sequence", AiActionCategory.VIDEO),

    // Text & Titles
    ADD_TITLE("add_title", AiActionCategory.TEXT),
    ADD_INTRO("add_intro", AiActionCategory.TEXT),
    ADD_OUTRO("add_outro", AiActionCategory.TEXT),
    ADD_CAPTION("add_caption", AiActionCategory.TEXT),
    ADD_LOWER_THIRD("add_lower_third", AiActionCategory.TEXT),
    CHANGE_TEXT_STYLE("change_text_style", AiActionCategory.TEXT),
    CHANGE_TEXT_PLACEMENT("change_text_placement", AiActionCategory.TEXT),

    // Audio & Music
    ADD_MUSIC("add_music", AiActionCategory.AUDIO),
    ADD_VOICEOVER("add_voiceover", AiActionCategory.AUDIO),
    ADJUST_VOLUME("adjust_volume", AiActionCategory.AUDIO),
    FADE_IN("fade_in", AiActionCategory.AUDIO),
    FADE_OUT("fade_out", AiActionCategory.AUDIO),
    DUCK_MUSIC("duck_music", AiActionCategory.AUDIO),
    SYNC_AUDIO("sync_audio", AiActionCategory.AUDIO),

    // Subtitles
    GENERATE_SUBTITLES("generate_subtitles", AiActionCategory.SUBTITLES),
    TRANSLATE_SUBTITLES("translate_subtitles", AiActionCategory.SUBTITLES),
    APPLY_SUBTITLE_STYLE("apply_subtitle_style", AiActionCategory.SUBTITLES),
    CHANGE_SUBTITLE_PLACEMENT("change_subtitle_placement", AiActionCategory.SUBTITLES),
    USE_EXISTING_SUBTITLES("use_existing_subtitles", AiActionCategory.SUBTITLES),

    // Effects & Color
    COLOR_CORRECTION("color_correction", AiActionCategory.VISUAL_EFFECTS),
    APPLY_FILTER("apply_filter", AiActionCategory.VISUAL_EFFECTS),
    APPLY_PRESET("apply_preset", AiActionCategory.VISUAL_EFFECTS),
    BRIGHTNESS("brightness", AiActionCategory.VISUAL_EFFECTS),
    CONTRAST("contrast", AiActionCategory.VISUAL_EFFECTS),
    SATURATION("saturation", AiActionCategory.VISUAL_EFFECTS),
    TEMPERATURE("temperature", AiActionCategory.VISUAL_EFFECTS),
    VIGNETTE("vignette", AiActionCategory.VISUAL_EFFECTS),
    VISUAL_EFFECT("visual_effect", AiActionCategory.VISUAL_EFFECTS),

    // Transitions & Animation
    APPLY_TRANSITION("apply_transition", AiActionCategory.TRANSITIONS),
    APPLY_ANIMATION("apply_animation", AiActionCategory.ANIMATION),
    ADJUST_KEYFRAME("adjust_keyframe", AiActionCategory.ANIMATION),

    // Explicitly unsupported operation
    UNSUPPORTED("unsupported", AiActionCategory.VIDEO);

    companion object {
        fun fromWire(value: String?): AiEditOperationType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: UNSUPPORTED
    }
}

@JsonClass(generateAdapter = true)
data class ProposedEditAction(
    val actionId: String,
    val category: AiActionCategory,
    val operation: AiEditOperationType,
    val title: String,
    val description: String,
    val targetClipId: String? = null,
    val targetTrackType: String? = null,
    val startTimeMs: Long? = null,
    val endTimeMs: Long? = null,
    val durationMs: Long? = null,
    val parameters: Map<String, String> = emptyMap(),
    val supported: Boolean = true,
    val unsupportedReason: String? = null,
    val requiresUserInput: Boolean = false,
    val userInputHint: String? = null,
    val destructive: Boolean = operation.isDestructive,
    val previewOnly: Boolean = false
)

@JsonClass(generateAdapter = true)
data class EditingPlan(
    val planId: String,
    val projectId: String,
    val userId: String,
    val instruction: String,
    val detectedLanguage: String = "en",
    val responseLanguage: String = "auto",
    val mode: SmartEditMode = SmartEditMode.QUICK,
    val socialTarget: SocialEditTarget = SocialEditTarget.GENERAL,
    val editingGoal: String,
    val projectSummary: String,
    val involvedClipIds: List<String> = emptyList(),
    val actions: List<ProposedEditAction> = emptyList(),
    val proposedTitles: List<String> = emptyList(),
    val subtitleChangesSummary: String = "",
    val audioChangesSummary: String = "",
    val effectsSummary: String = "",
    val transitionsSummary: String = "",
    val animationSummary: String = "",
    val targetAspectRatio: String? = null,
    val estimatedOutputDurationMs: Long? = null,
    val unsupportedOperations: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val requiredUserInputs: List<String> = emptyList(),
    val affectedTracks: List<String> = emptyList(),
    val mediaAnalysisAvailable: Boolean = false,
    val mediaAnalysisNotice: String = "",
    val isDemo: Boolean = false,
    val provider: String = "local_planner",
    val model: String = "rule_based_v1",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PlanValidationIssue(
    val actionId: String,
    val code: String,
    val message: String
)

data class PlanValidationReport(
    val valid: Boolean,
    val validActionIds: List<String>,
    val invalidActions: List<PlanValidationIssue>,
    val warnings: List<String>,
    val estimatedOutputDurationMs: Long? = null
)

enum class ActionExecutionStatus(val wireId: String) {
    APPLIED("applied"),
    FAILED("failed"),
    SKIPPED("skipped"),
    UNSUPPORTED("unsupported")
}

@JsonClass(generateAdapter = true)
data class ActionExecutionResult(
    val actionId: String,
    val title: String,
    val category: AiActionCategory,
    val status: ActionExecutionStatus,
    val detail: String
)

@JsonClass(generateAdapter = true)
data class AiEditCheckpointSnapshot(
    val checkpointId: String,
    val projectId: String,
    val userId: String,
    val label: String,
    val timelineStateJson: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class AiEditApplyReport(
    val planId: String,
    val historyId: String,
    val checkpoint: AiEditCheckpointSnapshot,
    val actionResults: List<ActionExecutionResult>,
    val appliedActionIds: List<String>,
    val failedActionIds: List<String>,
    val skippedActionIds: List<String>,
    val rolledBack: Boolean = false,
    val rollbackReason: String? = null,
    val completedAtMs: Long = System.currentTimeMillis()
)

enum class AiEditApprovalStatus(val wireId: String) {
    PENDING("pending"),
    APPROVED("approved"),
    PARTIALLY_APPROVED("partially_approved"),
    APPLIED("applied"),
    FAILED("failed"),
    CANCELLED("cancelled"),
    ROLLED_BACK("rolled_back");

    companion object {
        fun fromWire(value: String?): AiEditApprovalStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: PENDING
    }
}

@JsonClass(generateAdapter = true)
data class AiEditHistoryEntry(
    val historyId: String,
    val userId: String,
    val projectId: String,
    val projectTitle: String,
    val instruction: String,
    val mode: SmartEditMode,
    val plan: EditingPlan,
    val approvalStatus: AiEditApprovalStatus = AiEditApprovalStatus.PENDING,
    val appliedActionIds: List<String> = emptyList(),
    val failedActionMessages: Map<String, String> = emptyMap(),
    val checkpointBefore: AiEditCheckpointSnapshot? = null,
    val checkpointAfterJson: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val undoAvailable: Boolean = false,
    val isUndone: Boolean = false
)

@JsonClass(generateAdapter = true)
data class AiEditHistoryStorageSnapshot(
    val userId: String = "",
    val entries: List<AiEditHistoryEntry> = emptyList(),
    val recentPrompts: List<String> = emptyList()
)

data class AiEditConversationTurn(
    val turnId: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val planId: String? = null,
    val isError: Boolean = false
)

enum class AiEditTaskPhase {
    IDLE,
    INTERPRETING,
    VALIDATING,
    AWAITING_APPROVAL,
    CREATING_CHECKPOINT,
    APPLYING,
    COMPLETED,
    CANCELLED,
    FAILED
}
