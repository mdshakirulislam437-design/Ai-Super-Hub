package com.example.video.timeline

import com.example.audio.AudioDuckingSettings
import com.example.network.ChatApiFactory
import com.example.video.VideoAspectRatio
import com.example.video.effects.ClipAnimationSpec
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterSpec
import com.example.video.effects.TimedVisualEffect
import com.example.video.effects.TimelineKeyframe
import com.squareup.moshi.JsonClass

enum class TimelineTrackType(
    val wireId: String,
    val isVisualTrack: Boolean,
    val isAudioTrack: Boolean
) {
    MAIN_VIDEO("main_video", isVisualTrack = true, isAudioTrack = true),
    ADDITIONAL_VIDEO("additional_video", isVisualTrack = true, isAudioTrack = true),
    IMAGE_OVERLAY("image_overlay", isVisualTrack = true, isAudioTrack = false),
    TEXT("text", isVisualTrack = true, isAudioTrack = false),
    SUBTITLE("subtitle", isVisualTrack = true, isAudioTrack = false),
    EFFECTS("effects", isVisualTrack = true, isAudioTrack = false),
    ORIGINAL_VIDEO_AUDIO("original_video_audio", isVisualTrack = false, isAudioTrack = true),
    VOICEOVER("voiceover", isVisualTrack = false, isAudioTrack = true),
    AI_VOICE("ai_voice", isVisualTrack = false, isAudioTrack = true),
    BACKGROUND_MUSIC("background_music", isVisualTrack = false, isAudioTrack = true),
    SOUND_EFFECTS("sound_effects", isVisualTrack = false, isAudioTrack = true),
    ADDITIONAL_AUDIO("additional_audio", isVisualTrack = false, isAudioTrack = true);

    fun accepts(clipType: TimelineClipType): Boolean = when (this) {
        MAIN_VIDEO -> clipType == TimelineClipType.VIDEO || clipType == TimelineClipType.IMAGE
        ADDITIONAL_VIDEO -> clipType == TimelineClipType.VIDEO ||
            clipType == TimelineClipType.VIDEO_OVERLAY ||
            clipType == TimelineClipType.IMAGE
        IMAGE_OVERLAY -> clipType == TimelineClipType.IMAGE ||
            clipType == TimelineClipType.LOGO ||
            clipType == TimelineClipType.STICKER ||
            clipType == TimelineClipType.VIDEO_OVERLAY
        TEXT -> clipType == TimelineClipType.TEXT || clipType == TimelineClipType.TITLE
        SUBTITLE -> clipType == TimelineClipType.SUBTITLE || clipType == TimelineClipType.TEXT
        EFFECTS -> clipType == TimelineClipType.EFFECT
        ORIGINAL_VIDEO_AUDIO -> clipType == TimelineClipType.AUDIO
        VOICEOVER -> clipType == TimelineClipType.VOICEOVER || clipType == TimelineClipType.AUDIO
        AI_VOICE -> clipType == TimelineClipType.AI_VOICE || clipType == TimelineClipType.VOICEOVER || clipType == TimelineClipType.AUDIO
        BACKGROUND_MUSIC -> clipType == TimelineClipType.AUDIO
        SOUND_EFFECTS -> clipType == TimelineClipType.SFX || clipType == TimelineClipType.AUDIO
        ADDITIONAL_AUDIO -> clipType == TimelineClipType.AUDIO || clipType == TimelineClipType.SFX || clipType == TimelineClipType.VOICEOVER || clipType == TimelineClipType.AI_VOICE
    }

    companion object {
        fun fromWire(value: String?): TimelineTrackType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: MAIN_VIDEO
    }
}

enum class TimelineClipType(val wireId: String) {
    VIDEO("video"),
    IMAGE("image"),
    LOGO("logo"),
    STICKER("sticker"),
    VIDEO_OVERLAY("video_overlay"),
    TEXT("text"),
    TITLE("title"),
    SUBTITLE("subtitle"),
    EFFECT("effect"),
    AUDIO("audio"),
    VOICEOVER("voiceover"),
    AI_VOICE("ai_voice"),
    SFX("sfx");

    val isVisual: Boolean
        get() = this == VIDEO || this == IMAGE || this == LOGO || this == STICKER || this == VIDEO_OVERLAY

    val isTextual: Boolean
        get() = this == TEXT || this == TITLE || this == SUBTITLE

    val isAudioOnly: Boolean
        get() = this == AUDIO || this == VOICEOVER || this == AI_VOICE || this == SFX

    val supportsVisualEffects: Boolean
        get() = isVisual || isTextual

    val supportsAnimations: Boolean
        get() = isVisual || isTextual

    companion object {
        fun fromWire(value: String?): TimelineClipType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: VIDEO
    }
}

enum class CropPreset(val wireId: String, val targetRatio: Float?) {
    ORIGINAL("original", null),
    FREE("free", null),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_1_1("1:1", 1f),
    RATIO_4_5("4:5", 4f / 5f);

    companion object {
        fun fromWire(value: String?): CropPreset =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: ORIGINAL
    }
}

enum class VideoFilterPreset(val wireId: String) {
    NONE("none"),
    GRAYSCALE("grayscale"),
    SEPIA("sepia"),
    WARM("warm"),
    COOL("cool"),
    VIVID("vivid"),
    DARK_CINEMA("dark_cinema");

    companion object {
        fun fromWire(value: String?): VideoFilterPreset =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class TransitionType(val wireId: String, val isPreviewOnly: Boolean = true) {
    NONE("none", isPreviewOnly = false),
    FADE("fade", isPreviewOnly = false),
    DISSOLVE("dissolve", isPreviewOnly = true),
    CROSSFADE("crossfade", isPreviewOnly = true),
    SLIDE_LEFT("slide_left", isPreviewOnly = false),
    SLIDE_RIGHT("slide_right", isPreviewOnly = false),
    SLIDE_UP("slide_up", isPreviewOnly = false),
    SLIDE_DOWN("slide_down", isPreviewOnly = false),
    ZOOM_IN("zoom_in", isPreviewOnly = false),
    ZOOM_OUT("zoom_out", isPreviewOnly = false),
    ZOOM("zoom", isPreviewOnly = false),
    WIPE("wipe", isPreviewOnly = true),
    BLUR("blur", isPreviewOnly = true),
    ROTATE("rotate", isPreviewOnly = false);

    companion object {
        fun fromWire(value: String?): TransitionType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class TextAlignmentOption(val wireId: String) {
    START("start"),
    CENTER("center"),
    END("end")
}

enum class TextFontOption(val wireId: String) {
    SANS("sans"),
    SERIF("serif"),
    MONO("mono"),
    DISPLAY("display")
}

enum class TextAnimationType(val wireId: String, val isPreviewOnly: Boolean = true) {
    NONE("none", isPreviewOnly = false),
    FADE_IN("fade_in", isPreviewOnly = true),
    SLIDE_UP("slide_up", isPreviewOnly = true),
    POP("pop", isPreviewOnly = true),
    TYPEWRITER("typewriter", isPreviewOnly = true)
}

@JsonClass(generateAdapter = true)
data class TimelineCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val preset: CropPreset = CropPreset.ORIGINAL,
    val lockAspectRatio: Boolean = false
) {
    val isDefault: Boolean
        get() = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f
}

@JsonClass(generateAdapter = true)
data class TimelineEffect(
    val effectId: String,
    val filterPreset: VideoFilterPreset = VideoFilterPreset.NONE,
    val intensity: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class TimelineTransition(
    val transitionId: String,
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 500L
)

@JsonClass(generateAdapter = true)
data class TimelineTextSpec(
    val content: String = "",
    val fontOption: TextFontOption = TextFontOption.SANS,
    val fontSizeSp: Float = 24f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val backgroundColorArgb: Long = 0x66000000L,
    val outlineColorArgb: Long = 0xFF000000L,
    val outlineWidthPx: Float = 2f,
    val hasShadow: Boolean = true,
    val alignment: TextAlignmentOption = TextAlignmentOption.CENTER,
    val opacity: Float = 1f,
    val animation: TextAnimationType = TextAnimationType.NONE,
    val lineSpacingMultiplier: Float = 1.15f,
    val maxLines: Int = 3,
    val paddingHorizontalDp: Float = 12f,
    val paddingVerticalDp: Float = 6f,
    val cornerRadiusDp: Float = 8f,
    val subtitleStyleId: String = "classic"
)

@JsonClass(generateAdapter = true)
data class TimelineTrack(
    val trackId: String,
    val projectId: String,
    val name: String,
    val trackType: TimelineTrackType,
    val order: Int,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val volume: Float = 1.0f,
    val isDeletable: Boolean = true
)

@JsonClass(generateAdapter = true)
data class TimelineClip(
    val clipId: String,
    val projectId: String,
    val sourceUri: String,
    val clipType: TimelineClipType,
    val trackId: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val sourceStartTimeMs: Long = 0L,
    val sourceEndTimeMs: Long = 5000L,
    val sourceTotalDurationMs: Long = 5000L,
    val durationMs: Long = (endTimeMs - startTimeMs).coerceAtLeast(0L),
    val positionX: Float = 0.5f,
    val positionY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val crop: TimelineCropRect = TimelineCropRect(),
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val mute: Boolean = false,
    val fadeInDurationMs: Long = 0L,
    val fadeOutDurationMs: Long = 0L,
    val audioDucking: AudioDuckingSettings? = null,
    val waveformData: List<Float> = emptyList(),
    val isReversed: Boolean = false,
    val effects: List<TimelineEffect> = emptyList(),
    val transition: TimelineTransition? = null,
    val textSpec: TimelineTextSpec? = null,
    val opacity: Float = 1.0f,
    val colorCorrection: ColorCorrectionSettings = ColorCorrectionSettings(),
    val colorFilter: ColorFilterSpec? = null,
    val visualEffects: List<TimedVisualEffect> = emptyList(),
    val animations: List<ClipAnimationSpec> = emptyList(),
    val keyframes: List<TimelineKeyframe> = emptyList(),
    val appliedPresetId: String? = null,
    val metadata: Map<String, String> = emptyMap()
) {
    val label: String
        get() = textSpec?.content?.take(36)?.takeIf { it.isNotBlank() }
            ?: visualEffects.firstOrNull()?.name?.takeIf { clipType == TimelineClipType.EFFECT && it.isNotBlank() }
            ?: metadata["title"]?.takeIf { it.isNotBlank() }
            ?: clipType.wireId.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@JsonClass(generateAdapter = true)
data class TimelineExportPreset(
    val resolution: String = "1080p",
    val fps: Int = 30,
    val aspectRatio: String = "16:9",
    val format: String = "mp4",
    val codec: String = "h264",
    val bitrateMbps: Int = 10,
    val subtitleRenderMode: String = "burn_in",
    val exportCompanionSrt: Boolean = false,
    val qualityTier: String = "high",
    val aspectFitMode: String = "fit",
    val selectedPresetId: String = "custom"
) {
    fun resolveCanvasDimensions(fallbackAspectRatio: String = "16:9"): Pair<Int, Int> {
        val normalizedRatio = if (aspectRatio.equals("original", ignoreCase = true)) {
            fallbackAspectRatio.ifBlank { "16:9" }
        } else {
            aspectRatio
        }
        val ratio = VideoAspectRatio.fromWire(normalizedRatio)
        val shortEdge = when (resolution.uppercase()) {
            "480P" -> 480
            "720P" -> 720
            "2K", "1440P" -> 1440
            "4K", "2160P" -> 2160
            else -> 1080
        }
        return when (ratio) {
            VideoAspectRatio.PORTRAIT_9_16 -> shortEdge to ((shortEdge * 16f) / 9f).toInt().makeEven()
            VideoAspectRatio.SQUARE_1_1 -> shortEdge to shortEdge
            VideoAspectRatio.PORTRAIT_4_5 -> shortEdge to ((shortEdge * 5f) / 4f).toInt().makeEven()
            VideoAspectRatio.CINEMA_21_9 -> ((shortEdge * 21f) / 9f).toInt().makeEven() to shortEdge
            VideoAspectRatio.LANDSCAPE_16_9 -> ((shortEdge * 16f) / 9f).toInt().makeEven() to shortEdge
        }
    }

    private fun Int.makeEven(): Int = if (this % 2 == 0) this else this + 1
}

@JsonClass(generateAdapter = true)
data class TimelineProjectState(
    val projectId: String,
    val userId: String,
    val projectTitle: String,
    val canvasWidth: Int = 1920,
    val canvasHeight: Int = 1080,
    val aspectRatio: String = "16:9",
    val frameRate: Int = 30,
    val totalDurationMs: Long = 0L,
    val tracks: List<TimelineTrack> = emptyList(),
    val clips: List<TimelineClip> = emptyList(),
    val masterVolume: Float = 1.0f,
    val globalDucking: AudioDuckingSettings = AudioDuckingSettings(),
    val exportSettings: TimelineExportPreset = TimelineExportPreset(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object TimelineStateCodec {
    private val adapter = ChatApiFactory.moshi.adapter(TimelineProjectState::class.java)

    fun encode(state: TimelineProjectState): String =
        runCatching { adapter.toJson(state) }.getOrDefault("")

    fun decode(json: String?): TimelineProjectState? {
        if (json.isNullOrBlank()) return null
        return runCatching { adapter.fromJson(json) }.getOrNull()
    }
}

enum class EditorBottomTool {
    TRIM,
    SPLIT,
    CROP,
    ROTATE,
    SPEED,
    VOLUME,
    TEXT,
    AUDIO,
    OVERLAY,
    TRANSITION,
    FILTERS,
    EFFECTS,
    ANIMATION,
    KEYFRAMES,
    DELETE
}
