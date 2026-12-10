package com.example.video.export

import com.example.video.timeline.TimelineExportPreset
import com.squareup.moshi.JsonClass

enum class ExportQualityTier(val wireId: String) {
    LOW("low"),
    STANDARD("standard"),
    HIGH("high"),
    BEST("best");

    companion object {
        fun fromWire(value: String?): ExportQualityTier =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: HIGH
    }
}

enum class ExportAspectFitMode(val wireId: String) {
    FIT("fit"),
    FILL_CROP("fill_crop"),
    CROP("crop");

    val usesCropLayout: Boolean
        get() = this == FILL_CROP || this == CROP

    companion object {
        fun fromWire(value: String?): ExportAspectFitMode =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: FIT
    }
}

enum class ExportSubtitleMode(val wireId: String) {
    BURN_IN("burn_in"),
    SEPARATE_SRT("separate_srt"),
    BURN_IN_AND_SRT("burn_in_and_srt"),
    NONE("none");

    val burnsSubtitlesIntoVideo: Boolean
        get() = this == BURN_IN || this == BURN_IN_AND_SRT

    val exportsSidecarSrt: Boolean
        get() = this == SEPARATE_SRT || this == BURN_IN_AND_SRT

    companion object {
        fun fromPreset(preset: TimelineExportPreset): ExportSubtitleMode {
            val burn = !preset.subtitleRenderMode.equals("none", ignoreCase = true)
            val srt = preset.exportCompanionSrt
            return when {
                burn && srt -> BURN_IN_AND_SRT
                burn -> BURN_IN
                srt -> SEPARATE_SRT
                else -> NONE
            }
        }

        fun fromWire(value: String?): ExportSubtitleMode =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: BURN_IN
    }
}

enum class ExportPresetId(val wireId: String) {
    YOUTUBE_1080P("youtube_1080p"),
    YOUTUBE_SHORTS("youtube_shorts"),
    FACEBOOK_REELS("facebook_reels"),
    INSTAGRAM_REELS("instagram_reels"),
    TIKTOK("tiktok"),
    WHATSAPP_COMPRESSED("whatsapp_compressed"),
    HIGH_QUALITY("high_quality"),
    CUSTOM("custom");

    companion object {
        fun fromWire(value: String?): ExportPresetId =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

enum class ExportPipelineStage(val orderIndex: Int, val wireId: String) {
    PREPARING_PROJECT(0, "preparing_project"),
    VALIDATING_TIMELINE(1, "validating_timeline"),
    PREPARING_VIDEO_TRACKS(2, "preparing_video_tracks"),
    PROCESSING_VISUAL_EFFECTS(3, "processing_visual_effects"),
    PROCESSING_AUDIO(4, "processing_audio"),
    RENDERING_VIDEO(5, "rendering_video"),
    FINALIZING_MP4(6, "finalizing_mp4"),
    SAVING_OUTPUT_FILE(7, "saving_output_file"),
    VERIFYING_EXPORTED_FILE(8, "verifying_exported_file");

    companion object {
        val ordered: List<ExportPipelineStage> = entries.sortedBy { it.orderIndex }
    }
}

enum class ExportRecordStatus(val wireId: String) {
    VERIFIED("verified"),
    FAILED("failed"),
    CANCELLED("cancelled"),
    FILE_MISSING("file_missing");

    companion object {
        fun fromWire(value: String?): ExportRecordStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: VERIFIED
    }
}

data class DeviceEncoderProfile(
    val supportsH264: Boolean = true,
    val supportsH265: Boolean = false,
    val supportsAacAudio: Boolean = true,
    val maxSupportedWidth: Int = 1920,
    val maxSupportedHeight: Int = 1080,
    val supportedResolutions: List<String> = listOf("480p", "720p", "1080p"),
    val supportedFps: List<Int> = listOf(24, 25, 30),
    val availableStorageBytes: Long = 2_000_000_000L
)

data class SourceClipMediaInfo(
    val clipId: String,
    val uriString: String,
    val width: Int,
    val height: Int,
    val fps: Float? = null,
    val accessible: Boolean = true,
    val isImage: Boolean = false
)

data class SourceMediaInspection(
    val mainVisualClips: List<SourceClipMediaInfo> = emptyList(),
    val minSourceShortEdge: Int = 0,
    val maxSourceShortEdge: Int = 0,
    val distinctSourceAspectRatios: List<Float> = emptyList(),
    val detectedSourceFps: List<Int> = emptyList(),
    val hasMixedFps: Boolean = false,
    val inaccessibleClipsCount: Int = 0
)

data class ExportSizeEstimate(
    val minBytes: Long,
    val maxBytes: Long,
    val targetBitrateMbps: Int,
    val audioBitrateKbps: Int
)

enum class ExportBlockingReason {
    EMPTY_TIMELINE,
    MISSING_SOURCE_MEDIA,
    INSUFFICIENT_STORAGE,
    UNSUPPORTED_CODEC,
    UNSUPPORTED_RESOLUTION,
    UNSUPPORTED_FPS
}

data class ExportPreflightReport(
    val isValidToExport: Boolean,
    val blockingReasons: Set<ExportBlockingReason>,
    val blockingMessages: List<String>,
    val warnings: List<String>,
    val previewOnlyNotices: List<String>,
    val exportedCapabilities: List<String>,
    val outputWidth: Int,
    val outputHeight: Int,
    val effectiveAspectRatio: String,
    val hasEnabledAudioTracks: Boolean,
    val activeAudioTracksCount: Int,
    val subtitleCueCount: Int,
    val gradedClipsCount: Int,
    val visualEffectsCount: Int,
    val transitionsCount: Int,
    val animatedClipsCount: Int,
    val sizeEstimate: ExportSizeEstimate,
    val lowerQualityFallback: TimelineExportPreset?
)

sealed interface ExportPhaseStatus {
    data object Idle : ExportPhaseStatus
    data object Running : ExportPhaseStatus
    data class Completed(val result: VerifiedExportResult) : ExportPhaseStatus
    data class Failed(
        val errorMessage: String,
        val blockingReason: ExportBlockingReason? = null,
        val suggestedFallback: TimelineExportPreset? = null
    ) : ExportPhaseStatus
    data object Cancelled : ExportPhaseStatus
}

data class VerifiedExportResult(
    val historyEntryId: String,
    val projectId: String,
    val projectTitle: String,
    val fileName: String,
    val localFilePath: String,
    val companionSrtPath: String? = null,
    val mediaStoreUriString: String? = null,
    val galleryDisplayPath: String? = null,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fps: Int,
    val aspectRatio: String,
    val codec: String,
    val completedAt: Long
)

data class ExportProgressUiState(
    val phase: ExportPhaseStatus = ExportPhaseStatus.Idle,
    val projectId: String = "",
    val projectTitle: String = "",
    val activePreset: TimelineExportPreset = TimelineExportPreset(),
    val currentStage: ExportPipelineStage = ExportPipelineStage.PREPARING_PROJECT,
    val completedStages: Set<ExportPipelineStage> = emptySet(),
    val progressPercent: Int? = null,
    val elapsedMs: Long = 0L,
    val etaMs: Long? = null,
    val saveToGalleryInProgress: Boolean = false
)

data class ExportPlayerTarget(
    val title: String,
    val uriString: String,
    val localFilePath: String? = null,
    val mediaStoreUriString: String? = null,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val codec: String = "h264"
)

@JsonClass(generateAdapter = true)
data class ExportHistoryEntry(
    val exportId: String,
    val userId: String,
    val projectId: String,
    val projectName: String,
    val outputFileName: String,
    val localFilePath: String,
    val companionSrtPath: String? = null,
    val mediaStoreUriString: String? = null,
    val galleryDisplayPath: String? = null,
    val resolution: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val aspectRatio: String,
    val codec: String,
    val qualityTier: String,
    val bitrateMbps: Int,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val status: String = ExportRecordStatus.VERIFIED.wireId,
    val errorMessage: String? = null,
    val exportedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class ExportHistoryStorageSnapshot(
    val userId: String = "",
    val entries: List<ExportHistoryEntry> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)
