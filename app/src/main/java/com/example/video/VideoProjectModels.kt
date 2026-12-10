package com.example.video

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.squareup.moshi.JsonClass

object VideoStudioRoutes {
    const val HOME = "VideoStudioHome"
    const val VIDEO_GENERATION_HOME = "VideoGenerationHome"
    const val TEXT_TO_VIDEO = "TextToVideoScreen"
    const val IMAGE_TO_VIDEO = "ImageToVideoScreen"
    const val STORYBOARD = "StoryboardScreen"
    const val GENERATION_HISTORY = "VideoGenerationHistoryScreen"
    const val GENERATION_PROGRESS_BASE = "VideoGenerationProgressScreen"
    const val GENERATION_ID_ARG = "generationId"
    const val GENERATION_PROGRESS = "$GENERATION_PROGRESS_BASE/{$GENERATION_ID_ARG}"
    const val VIDEO_PREVIEW_BASE = "VideoPreviewScreen"
    const val VIDEO_PREVIEW = "$VIDEO_PREVIEW_BASE/{$GENERATION_ID_ARG}"
    const val SCRIPT_TO_VIDEO = "ScriptToVideoScreen"
    const val VIDEO_EDITOR = "VideoEditorScreen"
    const val PROJECT_ID_ARG = "projectId"
    const val VIDEO_EDITOR_PROJECT_BASE = "VideoEditorProject"
    const val VIDEO_EDITOR_PROJECT = "$VIDEO_EDITOR_PROJECT_BASE/{$PROJECT_ID_ARG}"
    const val TIMELINE_MEDIA_PICKER = "TimelineMediaPickerScreen"
    const val TIMELINE_TEXT_EDITOR = "TimelineTextEditorScreen"
    const val TIMELINE_AUDIO_EDITOR = "TimelineAudioEditorScreen"
    const val TIMELINE_CLIP_SETTINGS = "TimelineClipSettingsScreen"
    const val TIMELINE_EXPORT = "TimelineExportScreen"
    const val PHOTO_SLIDESHOW = "PhotoSlideshowScreen"
    const val AI_VIDEO_ASSISTANT = "AIVideoAssistantScreen"
    const val MY_PROJECTS = "MyVideoProjectsScreen"
    const val PROJECT_DETAILS_BASE = "VideoProjectDetailsScreen"
    const val PROJECT_DETAILS = "$PROJECT_DETAILS_BASE/{$PROJECT_ID_ARG}"

    // Part 9D Music Studio & Audio Mixing routes
    const val MUSIC_STUDIO = "MusicStudio"
    const val MUSIC_LIBRARY = "MusicLibrary"
    const val AUDIO_PICKER = "AudioPicker"
    const val AUDIO_PREVIEW = "AudioPreview"
    const val AUDIO_MIXER = "AudioMixer"
    const val VOICE_RECORDING_STUDIO = "VoiceRecordingStudio"
    const val AI_VOICE_STUDIO = "AIVoiceStudio"
    const val SOUND_EFFECTS_LIBRARY = "SoundEffectsLibrary"

    // Part 9E AI Voice Studio & Multilingual Voiceover routes
    const val VOICE_STUDIO_HOME = "VoiceStudioHome"
    const val VOICE_TEXT_TO_SPEECH = "TextToSpeechVoiceScreen"
    const val VOICE_SCRIPT_TO_VOICE = "ScriptToVoiceScreen"
    const val VOICE_LIBRARY = "VoiceLibraryScreen"
    const val VOICE_PREVIEW = "VoicePreviewScreen"
    const val VOICE_NARRATION_EDITOR = "NarrationEditorScreen"
    const val VOICE_GENERATION_HISTORY = "VoiceGenerationHistoryScreen"

    // Part 11 AI Voice & Speech Studio routes
    const val VOICE_CHAT = "VoiceChatScreen"
    const val VOICE_SPEECH_TO_TEXT = "SpeechToTextScreen"
    const val VOICE_ASSISTANT = "VoiceAssistantScreen"
    const val VOICE_TRANSCRIPTION = "AudioTranscriptionScreen"
    const val VOICE_SETTINGS = "VoiceSettingsScreen"

    // Part 9F Subtitle Studio, Auto Captions & Multilingual Subtitles routes
    const val SUBTITLE_STUDIO_HOME = "SubtitleStudioHomeScreen"
    const val SUBTITLE_AUTO_CAPTION = "AutoCaptionScreen"
    const val SUBTITLE_EDITOR = "SubtitleEditorScreen"
    const val SUBTITLE_TRANSLATION = "SubtitleTranslationScreen"
    const val SUBTITLE_STYLE = "SubtitleStyleScreen"
    const val SUBTITLE_TIMELINE = "SubtitleTimelineScreen"
    const val SUBTITLE_SRT_IMPORT = "SrtImportScreen"
    const val SUBTITLE_SRT_EXPORT = "SrtExportScreen"

    // Part 9G Video Effects, Filters, Transitions & Animation Studio routes
    const val EFFECTS_STUDIO_HOME = "EffectsStudioHomeScreen"
    const val EFFECTS_COLOR_CORRECTION = "ColorCorrectionScreen"
    const val EFFECTS_FILTERS = "FilterLibraryScreen"
    const val EFFECTS_VISUAL = "VisualEffectsScreen"
    const val EFFECTS_TRANSITIONS = "TransitionLibraryScreen"
    const val EFFECTS_ANIMATION = "AnimationScreen"
    const val EFFECTS_KEYFRAMES = "KeyframeEditorScreen"
    const val EFFECTS_PREVIEW = "EffectPreviewScreen"
    const val EFFECTS_PRESETS = "PresetManagerScreen"

    // Part 9H AI Video Editing Assistant & Natural Language Editing routes
    const val AI_EDIT_PROMPT_INPUT = "AiEditPromptInputScreen"
    const val AI_EDIT_PLAN = "AiEditPlanScreen"
    const val AI_EDIT_PLAN_PREVIEW = "AiEditPlanPreviewScreen"
    const val AI_EDIT_APPROVE_CHANGES = "AiEditApproveChangesScreen"
    const val AI_EDIT_APPLYING_CHANGES = "AiEditApplyingChangesScreen"
    const val AI_EDIT_RESULTS = "AiEditResultsScreen"
    const val AI_EDIT_HISTORY = "AiEditHistoryScreen"
    const val AI_EDIT_ERROR = "AiEditErrorScreen"

    // Part 9I Video Export & Final Rendering Studio routes
    const val VIDEO_EXPORT_PROGRESS = "VideoExportProgressScreen"
    const val VIDEO_EXPORT_HISTORY = "VideoExportHistoryScreen"
    const val VIDEO_EXPORT_PLAYER = "ExportedVideoPlayerScreen"

    fun projectDetails(projectId: String): String = "$PROJECT_DETAILS_BASE/$projectId"
    fun generationProgress(generationId: String): String = "$GENERATION_PROGRESS_BASE/$generationId"
    fun videoPreview(generationId: String): String = "$VIDEO_PREVIEW_BASE/$generationId"
    fun timelineEditor(projectId: String): String = "$VIDEO_EDITOR_PROJECT_BASE/$projectId"

    val allRoutes: Set<String> = setOf(
        HOME,
        VIDEO_GENERATION_HOME,
        TEXT_TO_VIDEO,
        IMAGE_TO_VIDEO,
        STORYBOARD,
        GENERATION_HISTORY,
        GENERATION_PROGRESS,
        VIDEO_PREVIEW,
        SCRIPT_TO_VIDEO,
        VIDEO_EDITOR,
        VIDEO_EDITOR_PROJECT,
        TIMELINE_MEDIA_PICKER,
        TIMELINE_TEXT_EDITOR,
        TIMELINE_AUDIO_EDITOR,
        TIMELINE_CLIP_SETTINGS,
        TIMELINE_EXPORT,
        PHOTO_SLIDESHOW,
        AI_VIDEO_ASSISTANT,
        MY_PROJECTS,
        PROJECT_DETAILS,
        MUSIC_STUDIO,
        MUSIC_LIBRARY,
        AUDIO_PICKER,
        AUDIO_PREVIEW,
        AUDIO_MIXER,
        VOICE_RECORDING_STUDIO,
        AI_VOICE_STUDIO,
        SOUND_EFFECTS_LIBRARY,
        VOICE_STUDIO_HOME,
        VOICE_TEXT_TO_SPEECH,
        VOICE_SCRIPT_TO_VOICE,
        VOICE_LIBRARY,
        VOICE_PREVIEW,
        VOICE_NARRATION_EDITOR,
        VOICE_GENERATION_HISTORY,
        VOICE_CHAT,
        VOICE_SPEECH_TO_TEXT,
        VOICE_ASSISTANT,
        VOICE_TRANSCRIPTION,
        VOICE_SETTINGS,
        SUBTITLE_STUDIO_HOME,
        SUBTITLE_AUTO_CAPTION,
        SUBTITLE_EDITOR,
        SUBTITLE_TRANSLATION,
        SUBTITLE_STYLE,
        SUBTITLE_TIMELINE,
        SUBTITLE_SRT_IMPORT,
        SUBTITLE_SRT_EXPORT,
        EFFECTS_STUDIO_HOME,
        EFFECTS_COLOR_CORRECTION,
        EFFECTS_FILTERS,
        EFFECTS_VISUAL,
        EFFECTS_TRANSITIONS,
        EFFECTS_ANIMATION,
        EFFECTS_KEYFRAMES,
        EFFECTS_PREVIEW,
        EFFECTS_PRESETS,
        AI_EDIT_PROMPT_INPUT,
        AI_EDIT_PLAN,
        AI_EDIT_PLAN_PREVIEW,
        AI_EDIT_APPROVE_CHANGES,
        AI_EDIT_APPLYING_CHANGES,
        AI_EDIT_RESULTS,
        AI_EDIT_HISTORY,
        AI_EDIT_ERROR,
        VIDEO_EXPORT_PROGRESS,
        VIDEO_EXPORT_HISTORY,
        VIDEO_EXPORT_PLAYER
    )

    fun isVideoStudioRoute(route: String?): Boolean {
        if (route == null) return false
        return route in allRoutes ||
            route.startsWith("$PROJECT_DETAILS_BASE/") ||
            route.startsWith("$GENERATION_PROGRESS_BASE/") ||
            route.startsWith("$VIDEO_PREVIEW_BASE/") ||
            route.startsWith("$VIDEO_EDITOR_PROJECT_BASE/")
    }
}

enum class VideoProjectType(val wireId: String) {
    TEXT_TO_VIDEO("text_to_video"),
    IMAGE_TO_VIDEO("image_to_video"),
    SCRIPT_TO_VIDEO("script_to_video"),
    VIDEO_EDITOR("video_editor"),
    PHOTO_SLIDESHOW("photo_slideshow"),
    AI_VIDEO_ASSISTANT("ai_video_assistant");

    companion object {
        fun fromWire(value: String?): VideoProjectType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: TEXT_TO_VIDEO
    }
}

enum class VideoAspectRatio(val wireId: String, val ratioFloat: Float) {
    PORTRAIT_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    SQUARE_1_1("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    CINEMA_21_9("21:9", 21f / 9f);

    companion object {
        fun fromWire(value: String?): VideoAspectRatio =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: LANDSCAPE_16_9
    }
}

enum class VideoProjectStatus(val wireId: String) {
    DRAFT("draft"),
    PROCESSING("processing"),
    COMPLETED("completed"),
    FAILED("failed");

    companion object {
        fun fromWire(value: String?): VideoProjectStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: DRAFT
    }
}

@JsonClass(generateAdapter = true)
data class VideoClipRef(
    val clipId: String,
    val sourceRef: String,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class ImageClipRef(
    val clipId: String,
    val sourceRef: String,
    val durationMs: Long = 3000L,
    val caption: String = ""
)

@JsonClass(generateAdapter = true)
data class AudioTrackRef(
    val trackId: String,
    val sourceRef: String,
    val title: String = "",
    val volume: Float = 1.0f,
    val startOffsetMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class TextLayerSpec(
    val layerId: String,
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.8f,
    val fontSizeSp: Float = 18f
)

@JsonClass(generateAdapter = true)
data class TransitionSpec(
    val transitionId: String,
    val type: String = "fade",
    val durationMs: Long = 500L,
    val afterClipIndex: Int = 0
)

@JsonClass(generateAdapter = true)
data class EffectSpec(
    val effectId: String,
    val name: String,
    val intensity: Float = 0.5f
)

@JsonClass(generateAdapter = true)
data class VideoExportSettings(
    val resolution: String = "1080p",
    val fps: Int = 30,
    val format: String = "mp4",
    val bitrateMbps: Int = 10
)

data class VideoProject(
    val projectId: String,
    val ownerId: String,
    val title: String,
    val projectType: VideoProjectType = VideoProjectType.TEXT_TO_VIDEO,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val thumbnailUri: String = "",
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    val projectStatus: VideoProjectStatus = VideoProjectStatus.DRAFT,
    val videoClips: List<VideoClipRef> = emptyList(),
    val imageClips: List<ImageClipRef> = emptyList(),
    val audioTracks: List<AudioTrackRef> = emptyList(),
    val textLayers: List<TextLayerSpec> = emptyList(),
    val transitions: List<TransitionSpec> = emptyList(),
    val effects: List<EffectSpec> = emptyList(),
    val exportSettings: VideoExportSettings = VideoExportSettings(),
    val duration: Long = 0L,
    val hasUnsavedChanges: Boolean = false,
    val syncPending: Boolean = false,
    val timelineEditorJson: String = ""
)

data class VideoSyncStatus(
    val isCloudConfigured: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncError: String? = null
)

data class VideoStudioPreferences(
    val defaultAspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    val defaultResolution: String = "1080p",
    val defaultFps: Int = 30
)

@Keep
@IgnoreExtraProperties
data class CloudVideoProjectDoc(
    @DocumentId val projectId: String = "",
    val ownerId: String = "",
    val title: String = "",
    val projectType: String = "text_to_video",
    val thumbnailUri: String = "",
    val aspectRatio: String = "16:9",
    val projectStatus: String = "draft",
    val videoClips: List<Map<String, Any>> = emptyList(),
    val imageClips: List<Map<String, Any>> = emptyList(),
    val audioTracks: List<Map<String, Any>> = emptyList(),
    val textLayers: List<Map<String, Any>> = emptyList(),
    val transitions: List<Map<String, Any>> = emptyList(),
    val effects: List<Map<String, Any>> = emptyList(),
    val exportSettings: Map<String, Any> = emptyMap(),
    val duration: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(expectedOwnerId: String): Map<String, Any> = mapOf(
        "ownerId" to expectedOwnerId,
        "title" to title.trim().ifBlank { "Untitled Video" }.take(120),
        "projectType" to VideoProjectType.fromWire(projectType).wireId,
        "thumbnailUri" to thumbnailUri.take(500),
        "aspectRatio" to VideoAspectRatio.fromWire(aspectRatio).wireId,
        "projectStatus" to VideoProjectStatus.fromWire(projectStatus).wireId,
        "videoClips" to videoClips.take(30),
        "imageClips" to imageClips.take(50),
        "audioTracks" to audioTracks.take(15),
        "textLayers" to textLayers.take(50),
        "transitions" to transitions.take(30),
        "effects" to effects.take(30),
        "exportSettings" to exportSettings,
        "duration" to duration.coerceIn(0L, 86_400_000L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(expectedOwnerId: String): Map<String, Any> = mapOf(
        "ownerId" to expectedOwnerId,
        "title" to title.trim().ifBlank { "Untitled Video" }.take(120),
        "projectType" to VideoProjectType.fromWire(projectType).wireId,
        "thumbnailUri" to thumbnailUri.take(500),
        "aspectRatio" to VideoAspectRatio.fromWire(aspectRatio).wireId,
        "projectStatus" to VideoProjectStatus.fromWire(projectStatus).wireId,
        "videoClips" to videoClips.take(30),
        "imageClips" to imageClips.take(50),
        "audioTracks" to audioTracks.take(15),
        "textLayers" to textLayers.take(50),
        "transitions" to transitions.take(30),
        "effects" to effects.take(30),
        "exportSettings" to exportSettings,
        "duration" to duration.coerceIn(0L, 86_400_000L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun fromDomain(project: VideoProject): CloudVideoProjectDoc = CloudVideoProjectDoc(
            projectId = project.projectId,
            ownerId = project.ownerId,
            title = project.title.trim().ifBlank { "Untitled Video" }.take(120),
            projectType = project.projectType.wireId,
            thumbnailUri = project.thumbnailUri.take(500),
            aspectRatio = project.aspectRatio.wireId,
            projectStatus = project.projectStatus.wireId,
            videoClips = project.videoClips.take(30).map {
                mapOf(
                    "clipId" to it.clipId,
                    "sourceRef" to it.sourceRef.take(300),
                    "trimStartMs" to it.trimStartMs,
                    "trimEndMs" to it.trimEndMs,
                    "speed" to it.speed,
                    "volume" to it.volume
                )
            },
            imageClips = project.imageClips.take(50).map {
                mapOf(
                    "clipId" to it.clipId,
                    "sourceRef" to it.sourceRef.take(300),
                    "durationMs" to it.durationMs,
                    "caption" to it.caption.take(200)
                )
            },
            audioTracks = project.audioTracks.take(15).map {
                mapOf(
                    "trackId" to it.trackId,
                    "sourceRef" to it.sourceRef.take(300),
                    "title" to it.title.take(100),
                    "volume" to it.volume,
                    "startOffsetMs" to it.startOffsetMs
                )
            },
            textLayers = project.textLayers.take(50).map {
                mapOf(
                    "layerId" to it.layerId,
                    "text" to it.text.take(300),
                    "startMs" to it.startMs,
                    "endMs" to it.endMs,
                    "positionX" to it.positionX,
                    "positionY" to it.positionY,
                    "fontSizeSp" to it.fontSizeSp
                )
            },
            transitions = project.transitions.take(30).map {
                mapOf(
                    "transitionId" to it.transitionId,
                    "type" to it.type.take(40),
                    "durationMs" to it.durationMs,
                    "afterClipIndex" to it.afterClipIndex
                )
            },
            effects = project.effects.take(30).map {
                mapOf(
                    "effectId" to it.effectId,
                    "name" to it.name.take(60),
                    "intensity" to it.intensity
                )
            },
            exportSettings = mapOf(
                "resolution" to project.exportSettings.resolution,
                "fps" to project.exportSettings.fps,
                "format" to project.exportSettings.format,
                "bitrateMbps" to project.exportSettings.bitrateMbps
            ),
            duration = project.duration.coerceIn(0L, 86_400_000L)
        )
    }
}
