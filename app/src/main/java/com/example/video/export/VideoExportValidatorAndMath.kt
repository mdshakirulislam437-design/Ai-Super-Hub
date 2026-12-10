package com.example.video.export

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.StatFs
import androidx.media3.common.MimeTypes
import com.example.audio.AudioEnvelopeCalculator
import com.example.video.VideoAspectRatio
import com.example.video.timeline.Media3RenderingPipeline
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineMediaImporter
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineExportPreset
import com.example.video.timeline.TimelineTrackType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object VideoExportValidatorAndMath {

    private const val AUDIO_BITRATE_KBPS = 192
    private const val CONTAINER_OVERHEAD_FACTOR = 1.03
    private const val SAFETY_FREE_SPACE_BUFFER_BYTES = 12L * 1024L * 1024L

    val allResolutionOptions: List<String> = listOf("480p", "720p", "1080p", "2K", "4K")
    val allFpsOptions: List<Int> = listOf(24, 25, 30, 50, 60)
    val allAspectRatioOptions: List<String> = listOf("16:9", "9:16", "1:1", "4:5", "original")

    fun inspectDeviceCapabilities(context: Context): DeviceEncoderProfile = runCatching {
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        val h264Codecs = codecs.filter {
            it.isEncoder && it.supportedTypes.any { type -> type.equals(MimeTypes.VIDEO_H264, ignoreCase = true) }
        }
        val h265Codecs = codecs.filter {
            it.isEncoder && it.supportedTypes.any { type -> type.equals(MimeTypes.VIDEO_H265, ignoreCase = true) }
        }
        val supportsH264 = h264Codecs.isNotEmpty()
        val supportsH265 = h265Codecs.isNotEmpty()
        val supportsAac = codecs.any {
            it.isEncoder && it.supportedTypes.any { type -> type.equals(MimeTypes.AUDIO_AAC, ignoreCase = true) }
        }

        val primaryVideoCaps: MediaCodecInfo.VideoCapabilities? =
            (h264Codecs.firstOrNull() ?: h265Codecs.firstOrNull())
                ?.let { info ->
                    val mime = if (info in h264Codecs) MimeTypes.VIDEO_H264 else MimeTypes.VIDEO_H265
                    runCatching { info.getCapabilitiesForType(mime)?.videoCapabilities }.getOrNull()
                }

        val maxW = primaryVideoCaps?.supportedWidths?.upper ?: 1920
        val maxH = primaryVideoCaps?.supportedHeights?.upper ?: 1080

        val supportedRes = allResolutionOptions.filter { res ->
            val edge = resolutionShortEdge(res)
            val longEdge = ((edge * 16f) / 9f).roundToInt()
            if (primaryVideoCaps == null) {
                edge <= 1080
            } else {
                val fitsLandscape = primaryVideoCaps.isSizeSupported(longEdge.coerceAtMost(maxW), edge.coerceAtMost(maxH))
                val fitsPortrait = primaryVideoCaps.isSizeSupported(edge.coerceAtMost(maxW), longEdge.coerceAtMost(maxH))
                (maxOf(maxW, maxH) >= edge) && (fitsLandscape || fitsPortrait || edge <= 1080)
            }
        }.ifEmpty { listOf("480p", "720p", "1080p") }

        val supportedFps = allFpsOptions.filter { fps ->
            if (primaryVideoCaps == null) {
                fps <= 30
            } else {
                val testW = 1280.coerceAtMost(maxW)
                val testH = 720.coerceAtMost(maxH)
                val frameRates = primaryVideoCaps.supportedFrameRates
                fps <= frameRates.upper &&
                    runCatching { primaryVideoCaps.areSizeAndRateSupported(testW, testH, fps.toDouble()) }
                        .getOrDefault(fps <= 30)
            }
        }.ifEmpty { listOf(24, 25, 30) }

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeBytes = statFs.availableBytes

        DeviceEncoderProfile(
            supportsH264 = supportsH264,
            supportsH265 = supportsH265,
            supportsAacAudio = supportsAac,
            maxSupportedWidth = maxW,
            maxSupportedHeight = maxH,
            supportedResolutions = supportedRes,
            supportedFps = supportedFps,
            availableStorageBytes = freeBytes
        )
    }.getOrDefault(DeviceEncoderProfile())

    fun inspectSourceMedia(context: Context, state: TimelineProjectState): SourceMediaInspection {
        val mainTrackId = state.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }?.trackId
        val mainClips = state.clips
            .filter { it.trackId == mainTrackId && (it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE) }
            .sortedBy { it.startTimeMs }

        val infos = mainClips.map { clip ->
            val accessible = TimelineMediaImporter.isMediaAccessible(context, clip.sourceUri)
            val isImage = clip.clipType == TimelineClipType.IMAGE
            if (!accessible) {
                SourceClipMediaInfo(
                    clipId = clip.clipId,
                    uriString = clip.sourceUri,
                    width = 0,
                    height = 0,
                    fps = null,
                    accessible = false,
                    isImage = isImage
                )
            } else {
                val probed = probeClipDimensionsAndFps(context, clip.sourceUri, isImage)
                SourceClipMediaInfo(
                    clipId = clip.clipId,
                    uriString = clip.sourceUri,
                    width = probed.first,
                    height = probed.second,
                    fps = probed.third,
                    accessible = true,
                    isImage = isImage
                )
            }
        }
        return summarizeSourceInspection(infos)
    }

    fun summarizeSourceInspection(infos: List<SourceClipMediaInfo>): SourceMediaInspection {
        val accessibleDims = infos.filter { it.accessible && it.width > 0 && it.height > 0 }
        val shortEdges = accessibleDims.map { minOf(it.width, it.height) }
        val ratios = accessibleDims.map { it.width.toFloat() / it.height.toFloat() }.distinct()
        val fpsList = infos
            .mapNotNull { it.fps?.roundToInt()?.takeIf { f -> f in 1..240 } }
            .distinct()
            .sorted()
        return SourceMediaInspection(
            mainVisualClips = infos,
            minSourceShortEdge = shortEdges.minOrNull() ?: 0,
            maxSourceShortEdge = shortEdges.maxOrNull() ?: 0,
            distinctSourceAspectRatios = ratios,
            detectedSourceFps = fpsList,
            hasMixedFps = fpsList.size > 1,
            inaccessibleClipsCount = infos.count { !it.accessible }
        )
    }

    private fun probeClipDimensionsAndFps(
        context: Context,
        sourceUri: String,
        isImage: Boolean
    ): Triple<Int, Int, Float?> {
        if (isImage) {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            runCatching {
                val uri = Uri.parse(sourceUri)
                val stream = if (uri.scheme == null || uri.scheme == "file") {
                    File(uri.path ?: sourceUri).inputStream()
                } else {
                    context.contentResolver.openInputStream(uri)
                }
                stream?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            }
            return Triple(opts.outWidth.coerceAtLeast(0), opts.outHeight.coerceAtLeast(0), null)
        }
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(sourceUri)
            if (uri.scheme == null || uri.scheme == "file") {
                retriever.setDataSource(uri.path ?: sourceUri)
            } else {
                retriever.setDataSource(context, uri)
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val w = if (rot == 90 || rot == 270) rawH else rawW
            val h = if (rot == 90 || rot == 270) rawW else rawH
            val fps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                    ?.let { count ->
                        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        if (durMs > 200L && count > 1f) (count * 1000f / durMs) else null
                    }
            Triple(w, h, fps)
        } catch (_: Throwable) {
            Triple(0, 0, null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun resolutionShortEdge(resolution: String): Int = when (resolution.uppercase()) {
        "480P" -> 480
        "720P" -> 720
        "2K", "1440P" -> 1440
        "4K", "2160P" -> 2160
        else -> 1080
    }

    fun recommendedBitrateMbps(
        resolution: String,
        qualityTier: ExportQualityTier,
        fps: Int = 30,
        codec: String = "h264"
    ): Int {
        val base = when (resolution.uppercase()) {
            "480P" -> when (qualityTier) {
                ExportQualityTier.LOW -> 2
                ExportQualityTier.STANDARD -> 3
                ExportQualityTier.HIGH -> 5
                ExportQualityTier.BEST -> 7
            }
            "720P" -> when (qualityTier) {
                ExportQualityTier.LOW -> 3
                ExportQualityTier.STANDARD -> 5
                ExportQualityTier.HIGH -> 8
                ExportQualityTier.BEST -> 12
            }
            "2K", "1440P" -> when (qualityTier) {
                ExportQualityTier.LOW -> 10
                ExportQualityTier.STANDARD -> 14
                ExportQualityTier.HIGH -> 20
                ExportQualityTier.BEST -> 28
            }
            "4K", "2160P" -> when (qualityTier) {
                ExportQualityTier.LOW -> 18
                ExportQualityTier.STANDARD -> 24
                ExportQualityTier.HIGH -> 35
                ExportQualityTier.BEST -> 48
            }
            else -> when (qualityTier) { // 1080p
                ExportQualityTier.LOW -> 5
                ExportQualityTier.STANDARD -> 8
                ExportQualityTier.HIGH -> 12
                ExportQualityTier.BEST -> 18
            }
        }
        val fpsAdjusted = if (fps >= 50) (base * 1.25f).roundToInt() else base
        val codecAdjusted = if (codec.equals("h265", ignoreCase = true)) {
            (fpsAdjusted * 0.78f).roundToInt()
        } else {
            fpsAdjusted
        }
        return codecAdjusted.coerceIn(1, 50)
    }

    fun applyPreset(
        presetId: ExportPresetId,
        currentPreset: TimelineExportPreset,
        deviceProfile: DeviceEncoderProfile,
        projectAspectRatio: String
    ): TimelineExportPreset {
        val safe1080 = if ("1080p" in deviceProfile.supportedResolutions) "1080p" else deviceProfile.supportedResolutions.lastOrNull() ?: "720p"
        val bestRes = deviceProfile.supportedResolutions.lastOrNull() ?: safe1080
        val bestFps = deviceProfile.supportedFps.lastOrNull() ?: 30
        val safe30 = if (30 in deviceProfile.supportedFps) 30 else bestFps
        val safe24 = if (24 in deviceProfile.supportedFps) 24 else safe30

        return when (presetId) {
            ExportPresetId.YOUTUBE_1080P -> currentPreset.copy(
                selectedPresetId = presetId.wireId,
                resolution = safe1080,
                fps = safe30,
                aspectRatio = "16:9",
                aspectFitMode = ExportAspectFitMode.FIT.wireId,
                qualityTier = ExportQualityTier.HIGH.wireId,
                codec = "h264",
                bitrateMbps = recommendedBitrateMbps(safe1080, ExportQualityTier.HIGH, safe30, "h264")
            )
            ExportPresetId.YOUTUBE_SHORTS -> currentPreset.copy(
                selectedPresetId = presetId.wireId,
                resolution = safe1080,
                fps = safe30,
                aspectRatio = "9:16",
                aspectFitMode = ExportAspectFitMode.FILL_CROP.wireId,
                qualityTier = ExportQualityTier.HIGH.wireId,
                codec = "h264",
                bitrateMbps = recommendedBitrateMbps(safe1080, ExportQualityTier.HIGH, safe30, "h264")
            )
            ExportPresetId.FACEBOOK_REELS,
            ExportPresetId.INSTAGRAM_REELS,
            ExportPresetId.TIKTOK -> currentPreset.copy(
                selectedPresetId = presetId.wireId,
                resolution = safe1080,
                fps = safe30,
                aspectRatio = "9:16",
                aspectFitMode = ExportAspectFitMode.FILL_CROP.wireId,
                qualityTier = ExportQualityTier.HIGH.wireId,
                codec = "h264",
                bitrateMbps = 10
            )
            ExportPresetId.WHATSAPP_COMPRESSED -> {
                val res = if ("480p" in deviceProfile.supportedResolutions) "480p" else "720p"
                currentPreset.copy(
                    selectedPresetId = presetId.wireId,
                    resolution = res,
                    fps = safe24,
                    aspectRatio = projectAspectRatio.ifBlank { "original" },
                    aspectFitMode = ExportAspectFitMode.FIT.wireId,
                    qualityTier = ExportQualityTier.LOW.wireId,
                    codec = "h264",
                    bitrateMbps = recommendedBitrateMbps(res, ExportQualityTier.LOW, safe24, "h264")
                )
            }
            ExportPresetId.HIGH_QUALITY -> {
                val codec = if (deviceProfile.supportsH265) "h265" else "h264"
                currentPreset.copy(
                    selectedPresetId = presetId.wireId,
                    resolution = bestRes,
                    fps = bestFps,
                    aspectRatio = projectAspectRatio.ifBlank { "16:9" },
                    aspectFitMode = ExportAspectFitMode.FIT.wireId,
                    qualityTier = ExportQualityTier.BEST.wireId,
                    codec = codec,
                    bitrateMbps = recommendedBitrateMbps(bestRes, ExportQualityTier.BEST, bestFps, codec)
                )
            }
            ExportPresetId.CUSTOM -> currentPreset.copy(selectedPresetId = ExportPresetId.CUSTOM.wireId)
        }
    }

    fun buildLowerQualityFallback(
        current: TimelineExportPreset,
        deviceProfile: DeviceEncoderProfile
    ): TimelineExportPreset? {
        val currentOrder = allResolutionOptions.indexOfFirst { it.equals(current.resolution, true) }.coerceAtLeast(0)
        val candidateRes = when {
            currentOrder > 2 -> "1080p"
            currentOrder == 2 -> "720p"
            currentOrder == 1 -> "480p"
            else -> current.resolution
        }
        val finalRes = if (candidateRes in deviceProfile.supportedResolutions) candidateRes else "720p"
        val finalFps = if (current.fps > 30) 30 else current.fps
        val finalTier = ExportQualityTier.STANDARD
        val finalBitrate = recommendedBitrateMbps(finalRes, finalTier, finalFps, "h264")
            .coerceAtMost((current.bitrateMbps - 1).coerceAtLeast(2))
        if (finalRes.equals(current.resolution, true) &&
            finalFps == current.fps &&
            current.codec.equals("h264", true) &&
            finalBitrate >= current.bitrateMbps
        ) {
            return null
        }
        return current.copy(
            selectedPresetId = ExportPresetId.CUSTOM.wireId,
            resolution = finalRes,
            fps = finalFps,
            codec = "h264",
            qualityTier = finalTier.wireId,
            bitrateMbps = finalBitrate
        )
    }

    fun estimateFileSizeRange(
        durationMs: Long,
        bitrateMbps: Int,
        hasAudio: Boolean
    ): ExportSizeEstimate {
        val safeSec = (durationMs.coerceAtLeast(1000L)) / 1000.0
        val clampedMbps = bitrateMbps.coerceIn(1, 50)
        val audioKbps = if (hasAudio) AUDIO_BITRATE_KBPS else 0
        val totalBitsPerSec = (clampedMbps * 1_000_000.0) + (audioKbps * 1_000.0)
        val nominalBytes = ((totalBitsPerSec / 8.0) * safeSec * CONTAINER_OVERHEAD_FACTOR).roundToLong()
        val minBytes = (nominalBytes * 0.72).roundToLong().coerceAtLeast(32_768L)
        val maxBytes = (nominalBytes * 1.18).roundToLong().coerceAtLeast(minBytes + 16_384L)
        return ExportSizeEstimate(
            minBytes = minBytes,
            maxBytes = maxBytes,
            targetBitrateMbps = clampedMbps,
            audioBitrateKbps = audioKbps
        )
    }

    fun calculateCalculableEtaMs(elapsedMs: Long, progressPercent: Int?): Long? {
        val pct = progressPercent ?: return null
        if (pct !in 5..95 || elapsedMs < 800L) return null
        val totalEstimatedMs = (elapsedMs * 100.0 / pct.toDouble()).roundToLong()
        return (totalEstimatedMs - elapsedMs).coerceAtLeast(0L)
    }

    fun evaluatePreflight(
        state: TimelineProjectState,
        deviceProfile: DeviceEncoderProfile,
        sourceInspection: SourceMediaInspection,
        capabilitiesReport: com.example.video.timeline.RenderingCapabilitiesReport? = null
    ): ExportPreflightReport {
        val preset = state.exportSettings
        val visibleTracks = state.tracks.filter { !it.isHidden }.associateBy { it.trackId }
        val mainTrack = state.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }
        val mainClips = state.clips.filter {
            mainTrack != null && it.trackId == mainTrack.trackId && mainTrack.trackId in visibleTracks &&
                (it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE)
        }

        val blockingReasons = linkedSetOf<ExportBlockingReason>()
        val blockingMessages = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (mainTrack == null || mainClips.isEmpty()) {
            blockingReasons += ExportBlockingReason.EMPTY_TIMELINE
            blockingMessages += "Timeline has no visible Main Video clips to render."
        }
        if (sourceInspection.inaccessibleClipsCount > 0) {
            blockingReasons += ExportBlockingReason.MISSING_SOURCE_MEDIA
            blockingMessages += "${sourceInspection.inaccessibleClipsCount} source clip(s) cannot be accessed or are missing."
        }

        val resolvedAspect = resolveEffectiveAspectRatio(preset.aspectRatio, state.aspectRatio)
        val (outW, outH) = preset.resolveCanvasDimensions(resolvedAspect)

        if (preset.resolution !in deviceProfile.supportedResolutions &&
            deviceProfile.supportedResolutions.none { it.equals(preset.resolution, true) }
        ) {
            blockingReasons += ExportBlockingReason.UNSUPPORTED_RESOLUTION
            blockingMessages += "Selected resolution (${preset.resolution}) exceeds this device encoder's supported maximum."
        }
        if (preset.fps !in deviceProfile.supportedFps) {
            blockingReasons += ExportBlockingReason.UNSUPPORTED_FPS
            blockingMessages += "Selected frame rate (${preset.fps} FPS) is unsupported on this device hardware encoder."
        }
        if (preset.codec.equals("h265", ignoreCase = true) && !deviceProfile.supportsH265) {
            blockingReasons += ExportBlockingReason.UNSUPPORTED_CODEC
            blockingMessages += "H.265 / HEVC encoder is unavailable on this device. Switch to H.264 MP4."
        }
        if (!preset.codec.equals("h265", ignoreCase = true) && !deviceProfile.supportsH264) {
            blockingReasons += ExportBlockingReason.UNSUPPORTED_CODEC
            blockingMessages += "H.264 video encoder is unavailable on this device."
        }

        val activeAudioTracks = countActiveAudioTracks(state, visibleTracks)
        val hasEnabledVideoAudio = mainClips.any { clip ->
            val trackMuted = mainTrack?.let { AudioEnvelopeCalculator.isTrackEffectivelyMuted(it, state.tracks) } ?: false
            clip.clipType == TimelineClipType.VIDEO && !clip.mute && !trackMuted && clip.volume > 0.005f
        }
        val hasEnabledAudio = activeAudioTracks > 0 || hasEnabledVideoAudio
        if (!hasEnabledAudio && mainClips.isNotEmpty()) {
            warnings += "No enabled audio tracks or unmuted video audio; exported MP4 will be silent."
        }

        val durationMs = state.totalDurationMs.coerceAtLeast(mainClips.maxOfOrNull { it.endTimeMs } ?: 0L)
        val estimate = estimateFileSizeRange(
            durationMs = durationMs,
            bitrateMbps = preset.bitrateMbps,
            hasAudio = hasEnabledAudio
        )
        if (deviceProfile.availableStorageBytes in 1L..(estimate.maxBytes + SAFETY_FREE_SPACE_BUFFER_BYTES)) {
            blockingReasons += ExportBlockingReason.INSUFFICIENT_STORAGE
            blockingMessages += "Low storage space: need about ${formatFileSize(estimate.maxBytes)}, available ${formatFileSize(deviceProfile.availableStorageBytes)}."
        }

        val targetShortEdge = resolutionShortEdge(preset.resolution)
        if (sourceInspection.maxSourceShortEdge in 1 until targetShortEdge) {
            warnings += "Source media (${sourceInspection.maxSourceShortEdge}p) is lower than ${preset.resolution}; upscaling will not add extra detail."
        }
        if (sourceInspection.hasMixedFps) {
            warnings += "Timeline contains mixed source frame rates (${sourceInspection.detectedSourceFps.joinToString("/")} FPS); Media3 converts playback timing for ${preset.fps} FPS export."
        }

        val targetRatioFloat = VideoAspectRatio.fromWire(resolvedAspect).ratioFloat
        val fitMode = ExportAspectFitMode.fromWire(preset.aspectFitMode)
        if (sourceInspection.distinctSourceAspectRatios.any { abs(it - targetRatioFloat) > 0.08f }) {
            warnings += if (fitMode.usesCropLayout) {
                "Fill / Crop to $resolvedAspect will crop edges of clips whose original aspect ratio differs."
            } else {
                "Fit to $resolvedAspect preserves full source framing with letterboxing where source ratios differ."
            }
        }

        val subtitleCount = state.clips.count { it.clipType == TimelineClipType.SUBTITLE && it.trackId in visibleTracks }
        val gradedCount = state.clips.count { !it.colorCorrection.isDefault || it.colorFilter != null || it.effects.isNotEmpty() }
        val fxCount = state.clips.sumOf { it.visualEffects.count { fx -> fx.enabled } }
        val trCount = state.clips.count { it.transition != null }
        val animCount = state.clips.count { it.animations.isNotEmpty() || it.keyframes.isNotEmpty() }

        val previewOnly = capabilitiesReport?.previewOnlyNotices ?: buildPreviewOnlyFallbackNotices(state)
        val exportedFeatures = capabilitiesReport?.exportedCapabilities ?: listOf(
            "Sequential Video & Image merging",
            "Crop, Rotation, Scale & Color Grading / Filters / Keyframes",
            "Multi-Track Audio Mixing & Burn-in Unicode Subtitles"
        )

        return ExportPreflightReport(
            isValidToExport = blockingReasons.isEmpty(),
            blockingReasons = blockingReasons,
            blockingMessages = blockingMessages,
            warnings = warnings,
            previewOnlyNotices = previewOnly,
            exportedCapabilities = exportedFeatures,
            outputWidth = outW,
            outputHeight = outH,
            effectiveAspectRatio = resolvedAspect,
            hasEnabledAudioTracks = hasEnabledAudio,
            activeAudioTracksCount = activeAudioTracks,
            subtitleCueCount = subtitleCount,
            gradedClipsCount = gradedCount,
            visualEffectsCount = fxCount,
            transitionsCount = trCount,
            animatedClipsCount = animCount,
            sizeEstimate = estimate,
            lowerQualityFallback = buildLowerQualityFallback(preset, deviceProfile)
        )
    }

    fun resolveEffectiveAspectRatio(presetAspectRatio: String, projectAspectRatio: String): String {
        return if (presetAspectRatio.equals("original", ignoreCase = true)) {
            projectAspectRatio.takeIf { it.isNotBlank() && !it.equals("original", true) } ?: "16:9"
        } else {
            presetAspectRatio.ifBlank { "16:9" }
        }
    }

    private fun countActiveAudioTracks(
        state: TimelineProjectState,
        visibleTracks: Map<String, com.example.video.timeline.TimelineTrack>
    ): Int = state.clips
        .filter { it.clipType.isAudioOnly && !it.mute && it.volume > 0.005f }
        .groupBy { it.trackId }
        .count { (trackId, _) ->
            val track = visibleTracks[trackId]
            track != null && !AudioEnvelopeCalculator.isTrackEffectivelyMuted(track, state.tracks)
        }

    private fun buildPreviewOnlyFallbackNotices(state: TimelineProjectState): List<String> {
        val notices = mutableListOf<String>()
        if (state.clips.any { it.transition?.type?.isPreviewOnly == true }) {
            notices += "Dissolve, Crossfade, Wipe & Blur transitions are preview-only in this release."
        }
        if (state.clips.any { it.colorCorrection.usesPreviewOnlySpatialParams }) {
            notices += "Sharpness & Vignette sliders render in Live Preview only."
        }
        if (state.clips.any { it.visualEffects.any { fx -> fx.enabled && fx.isPreviewOnly } }) {
            notices += "Preview-only Visual Effects are skipped in MP4 export."
        }
        val subtitleCount = state.clips.count { it.clipType == TimelineClipType.SUBTITLE }
        if (subtitleCount > 0) {
            notices += "Muxed soft MP4 subtitle tracks are unsupported in this Media3 pipeline; use Burn-in or Companion UTF-8 .SRT."
        }
        return notices
    }

    fun buildUniqueExportFileName(projectTitle: String, timestampMs: Long = System.currentTimeMillis()): String {
        val cleaned = projectTitle
            .trim()
            .replace(Regex("[^a-zA-Z0-9_-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "AI_Super_Hub_Video" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        return "${cleaned}_${stamp}.mp4"
    }

    fun verifyDecodedMp4Metadata(
        fileSizeBytes: Long,
        decodedDurationMs: Long,
        decodedWidth: Int,
        decodedHeight: Int
    ): Boolean = fileSizeBytes > 0L && decodedDurationMs > 0L && decodedWidth > 0 && decodedHeight > 0

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> "${kb.roundToLong().coerceAtLeast(1L)} KB"
        }
    }

    fun formatDurationTimer(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
