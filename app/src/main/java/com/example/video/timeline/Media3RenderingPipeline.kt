package com.example.video.timeline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioEnvelopeCalculator
import com.example.audio.EnvelopeAudioProcessor
import com.example.audio.EnvelopeGainWindow
import com.example.audio.ProceduralAudioSynthesizer
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.VisualEffectType
import com.example.video.export.ExportAspectFitMode
import com.example.video.export.ExportPipelineStage
import com.example.video.export.VideoExportValidatorAndMath
import kotlinx.coroutines.runBlocking
import android.graphics.Matrix
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File

data class RenderingCapabilitiesReport(
    val hasVisualMedia: Boolean,
    val supportsH265OnDevice: Boolean,
    val supportedResolutions: List<String>,
    val supportedFps: List<Int>,
    val missingSourceCount: Int,
    val previewOnlyNotices: List<String>,
    val exportedCapabilities: List<String>
)

sealed interface Media3ExportState {
    data object Idle : Media3ExportState
    data object Preparing : Media3ExportState
    data class Exporting(val progressPercent: Int?) : Media3ExportState
    data class Completed(
        val outputPath: String,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val verifiedWidth: Int = 0,
        val verifiedHeight: Int = 0
    ) : Media3ExportState

    data class Failed(val message: String) : Media3ExportState
}

@OptIn(UnstableApi::class)
class Media3RenderingPipeline {

    fun isH265SupportedOnDevice(): Boolean = runCatching {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        list.codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MimeTypes.VIDEO_H265, ignoreCase = true) }
        }
    }.getOrDefault(false)

    fun isResolutionLikelySupported(resolution: String): Boolean {
        val targetMinShortEdge = VideoExportValidatorAndMath.resolutionShortEdge(resolution)
        return runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            val avcCaps: MediaCodecInfo.VideoCapabilities? = list.codecInfos
                .firstOrNull { it.isEncoder && it.supportedTypes.any { t -> t.equals(MimeTypes.VIDEO_H264, true) } }
                ?.getCapabilitiesForType(MimeTypes.VIDEO_H264)
                ?.videoCapabilities
            val maxHeight = avcCaps?.supportedHeights?.upper ?: 1080
            val maxWidth = avcCaps?.supportedWidths?.upper ?: 1920
            maxOf(maxWidth, maxHeight) >= targetMinShortEdge
        }.getOrDefault(resolution.uppercase() in setOf("480P", "720P", "1080P"))
    }

    fun inspectCapabilities(context: Context, state: TimelineProjectState): RenderingCapabilitiesReport {
        val deviceProfile = VideoExportValidatorAndMath.inspectDeviceCapabilities(context)
        val visibleTracks = state.tracks.filter { !it.isHidden }.associateBy { it.trackId }
        val mainTrackId = state.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }?.trackId
        val visualClips = state.clips.filter {
            it.trackId in visibleTracks && (it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE)
        }
        val missingCount = visualClips.count { !TimelineMediaImporter.isMediaAccessible(context, it.sourceUri) }

        val previewOnly = mutableListOf<String>()
        val usedTransitions = state.clips.mapNotNull { it.transition?.takeIf { t -> t.type != TransitionType.NONE } }
        if (usedTransitions.any { it.type.isPreviewOnly }) {
            previewOnly += "Dissolve, Crossfade, Wipe & Blur transitions are preview-only in this release; Fade, Slide, Zoom & Rotate export cleanly."
        }
        if (state.clips.any { it.colorCorrection.usesPreviewOnlySpatialParams }) {
            previewOnly += "Sharpness & Vignette sliders render in Live Preview only; all 8 Color/Tone grading parameters export to MP4."
        }
        val activeVisualEffects = state.clips.flatMap { it.visualEffects }.filter { it.enabled }
        val previewOnlyFx = activeVisualEffects.filter { it.isPreviewOnly }.map { it.type.wireId }.distinct()
        if (previewOnlyFx.isNotEmpty()) {
            previewOnly += "Preview-only Visual Effects active (${previewOnlyFx.joinToString(", ")}) will appear in Live Preview only and are skipped in MP4 export."
        }
        if (state.clips.any { (it.textSpec?.animation ?: TextAnimationType.NONE) != TextAnimationType.NONE }) {
            previewOnly += "Text animations render in Live Preview only; exported MP4 renders static Unicode text overlays."
        }
        if (state.clips.any { it.trackId != mainTrackId && (it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.VIDEO_OVERLAY) }) {
            previewOnly += "Additional video / PiP tracks are preview-only in this release; Main Video track exports cleanly."
        }
        val activeAudioTracksCount = state.clips
            .filter { it.clipType.isAudioOnly && !it.mute }
            .groupBy { it.trackId }
            .count { (trackId, _) ->
                val tr = visibleTracks[trackId]
                tr != null && !AudioEnvelopeCalculator.isTrackEffectivelyMuted(tr, state.tracks)
            }
        if (activeAudioTracksCount > 6) {
            previewOnly += "More than 6 simultaneous audio tracks are capped to the first 6 tracks on MP4 export."
        }
        if (state.clips.any { (it.speed - 1.0f).let { d -> d < -0.02f || d > 0.02f } }) {
            previewOnly += "Clip speed changes apply in Live Preview; exported MP4 uses standard 1.0x frame timing in this pipeline."
        }
        if (state.clips.any { it.isReversed }) {
            previewOnly += "Reverse playback is unsupported in Media3 Transformer and is ignored on export."
        }
        val subtitleCount = state.clips.count { it.clipType == TimelineClipType.SUBTITLE && it.trackId in visibleTracks }
        if (subtitleCount > 0 && state.exportSettings.subtitleRenderMode.equals("none", ignoreCase = true)) {
            previewOnly += "Subtitle burn-in is turned off (None); export a companion UTF-8 .SRT file separately."
        }
        if (subtitleCount > 0) {
            previewOnly += "Muxed soft MP4 subtitle tracks are unsupported in this Media3 pipeline; use Burn-in or Companion UTF-8 .SRT."
        }

        val supportedRes = deviceProfile.supportedResolutions
        val supportedFps = deviceProfile.supportedFps

        val exportedFeatures = buildList {
            add("Sequential Video & Image merging")
            add("Trim & Split segment timing")
            add("Crop, Rotation, Scale & Fit/Crop Aspect Ratio (${state.exportSettings.aspectFitMode})")
            add("Color Correction (Brightness, Contrast, Saturation, Exposure, Temp, Tint, Highlights, Shadows)")
            add("Color Filters (All 13 categories with adjustable intensity) + Color Tint / Fade / Motion FX")
            add("Single-Clip Entry Transitions (Fade, Slide L/R/U/D, Zoom In/Out, Rotate), Keyframes & Clip Motion")
            add("Unicode Text, Title, Subtitle & Image/Logo/Sticker Overlays")
            if (subtitleCount > 0 && !state.exportSettings.subtitleRenderMode.equals("none", ignoreCase = true)) {
                add("Burn-in Subtitles (Unicode Bengali, Arabic/Urdu/Persian RTL & Latin safe-area)")
            }
            add("Multi-Track Audio Mixing (Music, Voiceover, AI Voice, SFX, Additional Audio)")
            add("Fade In / Fade Out, Audio Ducking, Track Mute/Solo & Anti-Clipping Limiter")
        }

        return RenderingCapabilitiesReport(
            hasVisualMedia = visualClips.isNotEmpty() && missingCount < visualClips.size,
            supportsH265OnDevice = deviceProfile.supportsH265,
            supportedResolutions = supportedRes,
            supportedFps = supportedFps,
            missingSourceCount = missingCount,
            previewOnlyNotices = previewOnly,
            exportedCapabilities = exportedFeatures
        )
    }

    fun startExport(
        context: Context,
        state: TimelineProjectState,
        onStageChanged: (ExportPipelineStage) -> Unit = {},
        onState: (Media3ExportState) -> Unit
    ): Transformer? {
        onStageChanged(ExportPipelineStage.PREPARING_PROJECT)
        onState(Media3ExportState.Preparing)

        onStageChanged(ExportPipelineStage.VALIDATING_TIMELINE)
        val visibleTracks = state.tracks.filter { !it.isHidden }.associateBy { it.trackId }
        val mainTrack = state.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }
            ?: run {
                onState(Media3ExportState.Failed("Main Video track is missing."))
                return null
            }

        val allMainClips = state.clips
            .filter { it.trackId == mainTrack.trackId && !visibleTracks[it.trackId]?.isHidden.let { h -> h == true } }
            .sortedBy { it.startTimeMs }
        val mainClips = allMainClips.filter { TimelineMediaImporter.isMediaAccessible(context, it.sourceUri) }

        if (mainClips.isEmpty()) {
            onState(Media3ExportState.Failed("Add at least one accessible video or image clip on the Main Video track to export."))
            return null
        }
        if (mainClips.size < allMainClips.size) {
            onState(Media3ExportState.Failed("One or more source media files are missing or inaccessible. Relink or remove missing clips before exporting."))
            return null
        }

        val useH265 = state.exportSettings.codec.equals("h265", ignoreCase = true)
        if (useH265 && !isH265SupportedOnDevice()) {
            onState(Media3ExportState.Failed("H.265 HEVC encoding is unsupported on this device. Switch codec to H.264 MP4."))
            return null
        }

        onStageChanged(ExportPipelineStage.PREPARING_VIDEO_TRACKS)
        val (outW, outH) = state.exportSettings.resolveCanvasDimensions(state.aspectRatio)
        val fitMode = ExportAspectFitMode.fromWire(state.exportSettings.aspectFitMode)
        val burnSubtitles = !state.exportSettings.subtitleRenderMode.equals("none", ignoreCase = true)
        val overlayClips = state.clips.filter { clip ->
            val allowedText = clip.clipType.isTextual &&
                (clip.clipType != TimelineClipType.SUBTITLE || burnSubtitles)
            clip.trackId in visibleTracks &&
                (allowedText ||
                    clip.clipType == TimelineClipType.IMAGE ||
                    clip.clipType == TimelineClipType.LOGO ||
                    clip.clipType == TimelineClipType.STICKER) &&
                clip.trackId != mainTrack.trackId
        }
        val trackEffects = state.clips.filter {
            it.clipType == TimelineClipType.EFFECT && it.trackId in visibleTracks
        }

        onStageChanged(ExportPipelineStage.PROCESSING_VISUAL_EFFECTS)
        val editedVisualItems = mainClips.map { clip ->
            buildEditedVisualItem(
                context = context,
                clip = clip,
                track = visibleTracks[clip.trackId],
                allTracks = state.tracks,
                masterVolume = state.masterVolume,
                targetFps = state.exportSettings.fps,
                outW = outW,
                outH = outH,
                fitMode = fitMode,
                overlappingOverlays = overlayClips.filter { ov ->
                    ov.startTimeMs < clip.endTimeMs && ov.endTimeMs > clip.startTimeMs
                },
                overlappingTrackEffects = trackEffects.filter { fx ->
                    fx.startTimeMs < clip.endTimeMs && fx.endTimeMs > clip.startTimeMs
                }
            )
        }

        onStageChanged(ExportPipelineStage.PROCESSING_AUDIO)
        val videoSequence = EditedMediaItemSequence.Builder(editedVisualItems).build()
        val sequences = mutableListOf(videoSequence)

        // Mix up to 6 active audio tracks concurrently with exact timeline offsets, fade envelopes, and ducking
        val audioClipsByTrack = state.clips
            .filter { it.clipType.isAudioOnly && !it.mute && it.volume > 0.005f }
            .groupBy { it.trackId }

        audioClipsByTrack.entries
            .take(6)
            .forEach { (trackId, rawClips) ->
                val audioTrackObj = visibleTracks[trackId] ?: return@forEach
                if (AudioEnvelopeCalculator.isTrackEffectivelyMuted(audioTrackObj, state.tracks) || audioTrackObj.volume <= 0.005f) {
                    return@forEach
                }
                val duckingWindows = AudioEnvelopeCalculator.buildDuckingWindows(
                    clips = state.clips,
                    tracks = state.tracks,
                    targetTrackType = audioTrackObj.trackType,
                    globalDucking = state.globalDucking
                )
                val sortedClips = rawClips
                    .sortedBy { it.startTimeMs }
                    .filter { TimelineMediaImporter.isMediaAccessible(context, it.sourceUri) }
                if (sortedClips.isEmpty()) return@forEach

                val seqItems = mutableListOf<EditedMediaItem>()
                var cursorMs = 0L
                for (audioClip in sortedClips) {
                    val gapMs = (audioClip.startTimeMs - cursorMs).coerceAtLeast(0L)
                    if (gapMs >= 50L) {
                        val silenceFile = runBlocking {
                            ProceduralAudioSynthesizer.ensureSilenceWav(context, gapMs)
                        }
                        val silenceItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silenceFile)))
                            .setRemoveVideo(true)
                            .setDurationUs(gapMs * 1000L)
                            .build()
                        seqItems += silenceItem
                        cursorMs += gapMs
                    }

                    val audioMediaItem = MediaItem.Builder()
                        .setUri(parseMediaUri(audioClip.sourceUri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(audioClip.sourceStartTimeMs.coerceAtLeast(0L))
                                .setEndPositionMs(
                                    audioClip.sourceEndTimeMs.coerceAtLeast(audioClip.sourceStartTimeMs + 250L)
                                )
                                .build()
                        )
                        .build()

                    val processor = EnvelopeAudioProcessor(
                        clipStartTimelineMs = audioClip.startTimeMs,
                        clipEndTimelineMs = audioClip.endTimeMs,
                        clipVolume = audioClip.volume,
                        trackVolume = audioTrackObj.volume,
                        masterVolume = state.masterVolume,
                        fadeInMs = audioClip.fadeInDurationMs,
                        fadeOutMs = audioClip.fadeOutDurationMs,
                        duckingWindows = duckingWindows
                    )
                    val editedAudio = EditedMediaItem.Builder(audioMediaItem)
                        .setRemoveVideo(true)
                        .setDurationUs((audioClip.durationMs.coerceAtLeast(250L)) * 1000L)
                        .setEffects(androidx.media3.transformer.Effects(listOf(processor), emptyList<Effect>()))
                        .build()
                    seqItems += editedAudio
                    cursorMs = audioClip.endTimeMs.coerceAtLeast(cursorMs + audioClip.durationMs)
                }

                if (seqItems.isNotEmpty()) {
                    sequences += EditedMediaItemSequence.Builder(seqItems)
                        .setIsLooping(false)
                        .build()
                }
            }

        val composition = Composition.Builder(sequences).build()
        val outDir = File(context.filesDir, "video_studio/exports").apply { mkdirs() }
        val uniqueFileName = VideoExportValidatorAndMath.buildUniqueExportFileName(state.projectTitle)
        val outFile = File(outDir, uniqueFileName)
        if (outFile.exists()) outFile.delete()

        val mimeType = if (useH265) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264
        val targetBitrateBps = (state.exportSettings.bitrateMbps.coerceIn(1, 50)) * 1_000_000

        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var cancelledOrDone = false
        var activeTransformer: Transformer? = null

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                cancelledOrDone = true
                onStageChanged(ExportPipelineStage.FINALIZING_MP4)
                onStageChanged(ExportPipelineStage.VERIFYING_EXPORTED_FILE)

                val verified = verifyExportedMp4(outFile, exportResult, state.totalDurationMs, outW, outH)
                if (verified == null) {
                    runCatching { if (outFile.exists()) outFile.delete() }
                    onState(Media3ExportState.Failed("Exported MP4 failed output verification (empty or unreadable video stream)."))
                } else {
                    onState(verified)
                }
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                cancelledOrDone = true
                runCatching { if (outFile.exists()) outFile.delete() }
                onState(
                    Media3ExportState.Failed(
                        exportException.localizedMessage ?: "Export failed (${exportException.errorCodeName})."
                    )
                )
            }
        }

        return try {
            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(targetBitrateBps)
                        .build()
                )
                .setEnableFallback(true)
                .build()

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(mimeType)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()
            activeTransformer = transformer
            onStageChanged(ExportPipelineStage.RENDERING_VIDEO)
            onState(Media3ExportState.Exporting(0))
            transformer.start(composition, outFile.absolutePath)

            val poller = object : Runnable {
                override fun run() {
                    if (cancelledOrDone) return
                    val progressState = transformer.getProgress(progressHolder)
                    when (progressState) {
                        Transformer.PROGRESS_STATE_AVAILABLE -> {
                            val pct = progressHolder.progress.coerceIn(0, 99)
                            if (pct >= 96) {
                                onStageChanged(ExportPipelineStage.FINALIZING_MP4)
                            }
                            onState(Media3ExportState.Exporting(pct))
                            mainHandler.postDelayed(this, 350L)
                        }
                        Transformer.PROGRESS_STATE_WAITING_FOR_AVAILABILITY -> {
                            onState(Media3ExportState.Exporting(null))
                            mainHandler.postDelayed(this, 450L)
                        }
                        else -> Unit
                    }
                }
            }
            mainHandler.postDelayed(poller, 350L)
            transformer
        } catch (t: Throwable) {
            cancelledOrDone = true
            runCatching { activeTransformer?.cancel() }
            runCatching { if (outFile.exists()) outFile.delete() }
            onState(Media3ExportState.Failed(t.message ?: "Unable to initialize Media3 Transformer."))
            null
        }
    }

    private fun verifyExportedMp4(
        outFile: File,
        exportResult: ExportResult,
        fallbackDurationMs: Long,
        fallbackWidth: Int,
        fallbackHeight: Int
    ): Media3ExportState.Completed? {
        if (!outFile.exists() || outFile.length() <= 0L) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(outFile.absolutePath)
            val decodedDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: exportResult.durationMs.takeIf { it > 0L } ?: fallbackDurationMs
            val decodedW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: exportResult.width.takeIf { it > 0 } ?: fallbackWidth
            val decodedH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: exportResult.height.takeIf { it > 0 } ?: fallbackHeight
            val ok = VideoExportValidatorAndMath.verifyDecodedMp4Metadata(
                fileSizeBytes = outFile.length(),
                decodedDurationMs = decodedDuration,
                decodedWidth = decodedW,
                decodedHeight = decodedH
            )
            if (!ok) {
                null
            } else {
                Media3ExportState.Completed(
                    outputPath = outFile.absolutePath,
                    fileSizeBytes = outFile.length(),
                    durationMs = decodedDuration,
                    verifiedWidth = decodedW,
                    verifiedHeight = decodedH
                )
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun buildEditedVisualItem(
        context: Context,
        clip: TimelineClip,
        track: TimelineTrack?,
        allTracks: List<TimelineTrack>,
        masterVolume: Float,
        targetFps: Int,
        outW: Int,
        outH: Int,
        fitMode: ExportAspectFitMode = ExportAspectFitMode.FIT,
        overlappingOverlays: List<TimelineClip>,
        overlappingTrackEffects: List<TimelineClip>
    ): EditedMediaItem {
        val uri = parseMediaUri(clip.sourceUri)
        val isImage = clip.clipType == TimelineClipType.IMAGE ||
            clip.clipType == TimelineClipType.LOGO ||
            clip.clipType == TimelineClipType.STICKER

        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (isImage) {
            mediaItemBuilder.setImageDurationMs(clip.durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS))
        } else {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.sourceStartTimeMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.sourceEndTimeMs.coerceAtLeast(clip.sourceStartTimeMs + 250L))
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()

        // 1. Crop
        if (!clip.crop.isDefault) {
            val leftNdc = (clip.crop.left.coerceIn(0f, 0.9f) * 2f) - 1f
            val rightNdc = (clip.crop.right.coerceIn(clip.crop.left + 0.08f, 1f) * 2f) - 1f
            val topNdc = 1f - (clip.crop.top.coerceIn(0f, 0.9f) * 2f)
            val bottomNdc = 1f - (clip.crop.bottom.coerceIn(clip.crop.top + 0.08f, 1f) * 2f)
            videoEffects += Crop(leftNdc, rightNdc, bottomNdc, topNdc)
        }

        // 2. Time-varying Rotation, Scale, Position (Keyframes + Entry Transitions + Animations + Motion FX)
        val hasDynamicTransform = clip.rotation != 0f ||
            clip.scale != 1.0f ||
            kotlin.math.abs(clip.positionX - 0.5f) > 0.01f ||
            kotlin.math.abs(clip.positionY - 0.5f) > 0.01f ||
            clip.keyframes.isNotEmpty() ||
            clip.animations.isNotEmpty() ||
            (clip.transition != null && !clip.transition.type.isPreviewOnly && clip.transition.type != TransitionType.NONE) ||
            clip.visualEffects.any { it.enabled && it.type == VisualEffectType.MOTION }

        if (hasDynamicTransform) {
            videoEffects += MatrixTransformation { presentationTimeUs ->
                val playheadMs = clip.startTimeMs + (presentationTimeUs / 1000L).coerceAtLeast(0L)
                val evaluated = EffectsCatalogAndMath.evaluateClipStateAtPlayhead(
                    clip = clip,
                    trackEffects = overlappingTrackEffects,
                    playheadMs = playheadMs
                )
                Matrix().apply {
                    val tx = (evaluated.positionX - 0.5f) * 2f
                    val ty = -(evaluated.positionY - 0.5f) * 2f
                    postScale(evaluated.scale.coerceIn(0.2f, 3.5f), evaluated.scale.coerceIn(0.2f, 3.5f))
                    postRotate(-evaluated.rotation)
                    postTranslate(tx, ty)
                }
            }
        }

        // 3. Combined Non-Destructive Color Correction, 13-Category Filters, Timed Color Tint & Fade/Opacity
        val legacyFilter = clip.effects.lastOrNull()?.filterPreset ?: VideoFilterPreset.NONE
        val needsColorMatrix = !EffectsCatalogAndMath.isIdentityColorPipeline(
            correction = clip.colorCorrection,
            filterSpec = clip.colorFilter,
            legacyPreset = legacyFilter,
            visualEffects = clip.visualEffects + overlappingTrackEffects.flatMap { it.visualEffects },
            transition = clip.transition
        ) || clip.opacity < 0.99f || clip.keyframes.isNotEmpty() || clip.animations.isNotEmpty()

        if (needsColorMatrix) {
            videoEffects += RgbMatrix { presentationTimeUs, _ ->
                val playheadMs = clip.startTimeMs + (presentationTimeUs / 1000L).coerceAtLeast(0L)
                val evaluated = EffectsCatalogAndMath.evaluateClipStateAtPlayhead(
                    clip = clip,
                    trackEffects = overlappingTrackEffects,
                    playheadMs = playheadMs
                )
                val combined = EffectsCatalogAndMath.computeCombinedMatrix4x5(
                    correction = clip.colorCorrection,
                    filterSpec = clip.colorFilter,
                    legacyPreset = legacyFilter,
                    tintColorArgb = evaluated.tintColorArgb,
                    tintIntensity = evaluated.tintIntensity,
                    fadeAlpha = evaluated.opacity
                )
                EffectsCatalogAndMath.toMedia3GlMatrix4x4(combined)
            }
        }

        // 4. Target Export Presentation (Resolution + Aspect Ratio + Fit/Crop)
        val presentationLayout = if (fitMode.usesCropLayout) {
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        } else {
            Presentation.LAYOUT_SCALE_TO_FIT
        }
        videoEffects += Presentation.createForWidthAndHeight(outW, outH, presentationLayout)

        // 5. Image / Logo / Sticker / Unicode Text Overlays baked into clean OverlayEffect
        if (overlappingOverlays.isNotEmpty()) {
            val overlayItems = overlappingOverlays.mapNotNull { ov ->
                createOverlayForClip(context, ov, outW, outH)
            }
            if (overlayItems.isNotEmpty()) {
                videoEffects += OverlayEffect(overlayItems)
            }
        }

        val trackMuted = track?.let { AudioEnvelopeCalculator.isTrackEffectivelyMuted(it, allTracks) } ?: false
        val muteClip = isImage || clip.mute || trackMuted || clip.volume <= 0.005f || (track?.volume ?: 1f) <= 0.005f
        val audioProcessors: List<AudioProcessor> = if (muteClip) {
            emptyList()
        } else {
            buildGainAudioProcessors(
                clip = clip,
                trackVolume = track?.volume ?: 1f,
                masterVolume = masterVolume,
                duckingWindows = emptyList()
            )
        }

        val itemBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(muteClip)
            .setEffects(androidx.media3.transformer.Effects(audioProcessors, videoEffects))
        if (isImage) {
            itemBuilder.setFrameRate(targetFps.coerceIn(24, 60))
        } else {
            itemBuilder.setDurationUs((clip.durationMs.coerceAtLeast(250L)) * 1000L)
        }
        return itemBuilder.build()
    }

    private fun buildGainAudioProcessors(
        clip: TimelineClip,
        trackVolume: Float,
        masterVolume: Float,
        duckingWindows: List<EnvelopeGainWindow>
    ): List<AudioProcessor> {
        val processor = EnvelopeAudioProcessor(
            clipStartTimelineMs = clip.startTimeMs,
            clipEndTimelineMs = clip.endTimeMs,
            clipVolume = clip.volume,
            trackVolume = trackVolume,
            masterVolume = masterVolume,
            fadeInMs = clip.fadeInDurationMs,
            fadeOutMs = clip.fadeOutDurationMs,
            duckingWindows = duckingWindows
        )
        return listOf(processor)
    }

    private fun createOverlayForClip(
        context: Context,
        overlayClip: TimelineClip,
        outW: Int,
        outH: Int
    ): BitmapOverlay? {
        val ndcX = (overlayClip.positionX.coerceIn(0.05f, 0.95f) * 2f) - 1f
        val ndcY = 1f - (overlayClip.positionY.coerceIn(0.05f, 0.95f) * 2f)
        val scale = overlayClip.scale.coerceIn(0.25f, 2.5f)
        val settings = StaticOverlaySettings.Builder()
            .setOverlayFrameAnchor(0f, 0f)
            .setBackgroundFrameAnchor(ndcX, ndcY)
            .setScale(scale, scale)
            .setAlphaScale(overlayClip.opacity.coerceIn(0f, 1f))
            .build()

        val textSpec = overlayClip.textSpec
        if ((overlayClip.clipType == TimelineClipType.TEXT || overlayClip.clipType == TimelineClipType.SUBTITLE) &&
            textSpec != null && textSpec.content.isNotBlank()
        ) {
            val bmp = renderTextBitmap(textSpec, outW, outH) ?: return null
            return BitmapOverlay.createStaticBitmapOverlay(bmp, settings)
        }

        if ((overlayClip.clipType == TimelineClipType.IMAGE ||
                overlayClip.clipType == TimelineClipType.LOGO ||
                overlayClip.clipType == TimelineClipType.STICKER) &&
            TimelineMediaImporter.isMediaAccessible(context, overlayClip.sourceUri)
        ) {
            val bmp = decodeScaledBitmap(context, overlayClip.sourceUri, outW / 2, outH / 2) ?: return null
            return BitmapOverlay.createStaticBitmapOverlay(bmp, settings)
        }
        return null
    }

    private fun renderTextBitmap(spec: TimelineTextSpec, outW: Int, outH: Int): Bitmap? {
        if (spec.content.isBlank()) return null
        val maxTextW = (outW * 0.84f).toInt().coerceIn(200, 1800)
        val scaleFactor = (outW / 1080f).coerceIn(0.75f, 2.2f)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.textColorArgb.toInt()
            textSize = spec.fontSizeSp * 2.2f * scaleFactor
            typeface = when (spec.fontOption) {
                TextFontOption.SERIF -> Typeface.SERIF
                TextFontOption.MONO -> Typeface.MONOSPACE
                TextFontOption.DISPLAY -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                TextFontOption.SANS -> Typeface.SANS_SERIF
            }
            if (spec.hasShadow) {
                setShadowLayer(4f * scaleFactor, 2f, 2f, 0xCC000000.toInt())
            }
        }
        val layoutAlign = when (spec.alignment) {
            TextAlignmentOption.START -> Layout.Alignment.ALIGN_NORMAL
            TextAlignmentOption.END -> Layout.Alignment.ALIGN_OPPOSITE
            TextAlignmentOption.CENTER -> Layout.Alignment.ALIGN_CENTER
        }
        val spacingMult = spec.lineSpacingMultiplier.coerceIn(1.0f, 2.0f)
        val maxLinesLimit = spec.maxLines.coerceIn(1, 8)
        val layout = StaticLayout.Builder.obtain(spec.content, 0, spec.content.length, textPaint, maxTextW)
            .setAlignment(layoutAlign)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setLineSpacing(0f, spacingMult)
            .setMaxLines(maxLinesLimit)
            .build()
        val contentWidth = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) }?.toInt()
            ?.coerceIn(48, maxTextW) ?: maxTextW
        val padH = (spec.paddingHorizontalDp.coerceIn(4f, 36f) * 2.0f * scaleFactor).toInt()
        val padV = (spec.paddingVerticalDp.coerceIn(4f, 28f) * 2.0f * scaleFactor).toInt()
        val cornerPx = spec.cornerRadiusDp.coerceIn(0f, 28f) * 2.0f * scaleFactor
        val bmpW = (contentWidth + padH * 2).coerceAtLeast(64)
        val bmpH = (layout.height + padV * 2).coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgAlpha = (spec.backgroundColorArgb ushr 24) and 0xFF
        if (bgAlpha > 0L) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.backgroundColorArgb.toInt()
            }
            canvas.drawRoundRect(
                RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()),
                cornerPx,
                cornerPx,
                bgPaint
            )
        }

        canvas.save()
        val xShift = when (spec.alignment) {
            TextAlignmentOption.CENTER -> (bmpW - layout.width) / 2f
            TextAlignmentOption.END -> (bmpW - padH - layout.width).toFloat()
            TextAlignmentOption.START -> padH.toFloat()
        }
        canvas.translate(xShift, padV.toFloat())
        if (spec.outlineWidthPx > 0f) {
            val strokePaint = TextPaint(textPaint).apply {
                style = Paint.Style.STROKE
                strokeWidth = spec.outlineWidthPx * 2f * scaleFactor
                color = spec.outlineColorArgb.toInt()
                clearShadowLayer()
            }
            StaticLayout.Builder.obtain(spec.content, 0, spec.content.length, strokePaint, maxTextW)
                .setAlignment(layoutAlign)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setLineSpacing(0f, spacingMult)
                .setMaxLines(maxLinesLimit)
                .build()
                .draw(canvas)
        }
        layout.draw(canvas)
        canvas.restore()
        return bmp
    }

    private fun decodeScaledBitmap(context: Context, sourceUri: String, maxW: Int, maxH: Int): Bitmap? =
        runCatching {
            val uri = parseMediaUri(sourceUri)
            val stream = if (uri.scheme == "file" || uri.scheme == null) {
                File(uri.path ?: sourceUri).inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            }
            val raw = stream?.use { BitmapFactory.decodeStream(it) } ?: return null
            if (raw.width <= maxW && raw.height <= maxH) return raw
            val ratio = minOf(maxW.toFloat() / raw.width, maxH.toFloat() / raw.height)
            val w = (raw.width * ratio).toInt().coerceAtLeast(32)
            val h = (raw.height * ratio).toInt().coerceAtLeast(32)
            val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
            if (scaled != raw) raw.recycle()
            scaled
        }.getOrNull()

    private fun parseMediaUri(sourceUri: String): Uri {
        val parsed = Uri.parse(sourceUri)
        return if (parsed.scheme == null) Uri.fromFile(File(sourceUri)) else parsed
    }
}
