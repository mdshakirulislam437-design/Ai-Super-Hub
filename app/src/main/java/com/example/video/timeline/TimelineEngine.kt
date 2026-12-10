package com.example.video.timeline

import com.example.video.AudioTrackRef
import com.example.video.EffectSpec
import com.example.video.ImageClipRef
import com.example.video.TextLayerSpec
import com.example.video.TransitionSpec
import com.example.video.VideoAspectRatio
import com.example.video.VideoClipRef
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.effects.ClipAnimationSpec
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterSpec
import com.example.video.effects.EffectPresetItem
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.KeyframeProperty
import com.example.video.effects.TimedVisualEffect
import com.example.video.effects.TimelineKeyframe
import java.util.UUID
import kotlin.math.abs

sealed class TimelineOperationResult {
    data class Success(val state: TimelineProjectState, val affectedClipId: String? = null) :
        TimelineOperationResult()

    data class Failure(val reason: String) : TimelineOperationResult()
}

object TimelineEngine {
    const val MIN_CLIP_DURATION_MS = 250L
    const val DEFAULT_STILL_DURATION_MS = 3000L
    const val DEFAULT_SNAP_THRESHOLD_MS = 220L
    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 4.0f

    fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    fun createDefaultTracks(projectId: String): List<TimelineTrack> = listOf(
        TimelineTrack(
            trackId = "track_main_video",
            projectId = projectId,
            name = "Main Video",
            trackType = TimelineTrackType.MAIN_VIDEO,
            order = 0,
            isDeletable = false
        ),
        TimelineTrack(
            trackId = "track_additional_video",
            projectId = projectId,
            name = "Additional Video",
            trackType = TimelineTrackType.ADDITIONAL_VIDEO,
            order = 1,
            isDeletable = true
        ),
        TimelineTrack(
            trackId = "track_image_overlay",
            projectId = projectId,
            name = "Image Overlay",
            trackType = TimelineTrackType.IMAGE_OVERLAY,
            order = 2,
            isDeletable = true
        ),
        TimelineTrack(
            trackId = "track_text",
            projectId = projectId,
            name = "Text",
            trackType = TimelineTrackType.TEXT,
            order = 3,
            isDeletable = true
        ),
        TimelineTrack(
            trackId = "track_subtitle",
            projectId = projectId,
            name = "Subtitle",
            trackType = TimelineTrackType.SUBTITLE,
            order = 4,
            isDeletable = true
        ),
        TimelineTrack(
            trackId = "track_voiceover",
            projectId = projectId,
            name = "Voiceover",
            trackType = TimelineTrackType.VOICEOVER,
            order = 5,
            isDeletable = true
        ),
        TimelineTrack(
            trackId = "track_bgm",
            projectId = projectId,
            name = "Background Music",
            trackType = TimelineTrackType.BACKGROUND_MUSIC,
            order = 6,
            isDeletable = true
        ),
        TimelineTrack(
            trackId = "track_sfx",
            projectId = projectId,
            name = "Sound Effects",
            trackType = TimelineTrackType.SOUND_EFFECTS,
            order = 7,
            isDeletable = true
        )
    )

    fun fromVideoProject(project: VideoProject): TimelineProjectState {
        TimelineStateCodec.decode(project.timelineEditorJson)?.let { decoded ->
            val ensuredTracks = if (decoded.tracks.isEmpty()) {
                createDefaultTracks(project.projectId)
            } else {
                decoded.tracks.sortedBy { it.order }
            }
            val synced = decoded.copy(
                projectId = project.projectId,
                userId = project.ownerId,
                projectTitle = project.title,
                tracks = ensuredTracks,
                totalDurationMs = recalculateTotalDuration(decoded.clips)
            )
            // Merge any newly added Part 9B video clips not yet on timeline
            val existingSourceIds = synced.clips.map { it.clipId }.toSet()
            val extraClips = mutableListOf<TimelineClip>()
            var cursor = synced.clips
                .filter { it.trackId == ensuredTracks.first().trackId }
                .maxOfOrNull { it.endTimeMs } ?: 0L
            project.videoClips.forEach { ref ->
                if (ref.clipId !in existingSourceIds) {
                    val dur = (ref.trimEndMs - ref.trimStartMs).takeIf { it > 0L } ?: DEFAULT_STILL_DURATION_MS
                    val clip = TimelineClip(
                        clipId = ref.clipId,
                        projectId = project.projectId,
                        sourceUri = ref.sourceRef,
                        clipType = TimelineClipType.VIDEO,
                        trackId = ensuredTracks.first().trackId,
                        startTimeMs = cursor,
                        endTimeMs = cursor + dur,
                        sourceStartTimeMs = ref.trimStartMs,
                        sourceEndTimeMs = ref.trimStartMs + dur,
                        sourceTotalDurationMs = (ref.trimStartMs + dur).coerceAtLeast(dur),
                        durationMs = dur,
                        speed = ref.speed.coerceIn(MIN_SPEED, MAX_SPEED),
                        volume = ref.volume.coerceIn(0f, 2f)
                    )
                    extraClips += clip
                    cursor += dur
                }
            }
            return if (extraClips.isEmpty()) synced else {
                val all = synced.clips + extraClips
                synced.copy(clips = all, totalDurationMs = recalculateTotalDuration(all))
            }
        }

        val tracks = createDefaultTracks(project.projectId)
        val clips = mutableListOf<TimelineClip>()
        val mainTrackId = tracks.first { it.trackType == TimelineTrackType.MAIN_VIDEO }.trackId
        val imageOverlayId = tracks.first { it.trackType == TimelineTrackType.IMAGE_OVERLAY }.trackId
        val textTrackId = tracks.first { it.trackType == TimelineTrackType.TEXT }.trackId
        val bgmTrackId = tracks.first { it.trackType == TimelineTrackType.BACKGROUND_MUSIC }.trackId

        var mainCursor = 0L
        project.videoClips.forEach { ref ->
            val dur = (ref.trimEndMs - ref.trimStartMs).takeIf { it > 0L } ?: 5000L
            clips += TimelineClip(
                clipId = ref.clipId,
                projectId = project.projectId,
                sourceUri = ref.sourceRef,
                clipType = TimelineClipType.VIDEO,
                trackId = mainTrackId,
                startTimeMs = mainCursor,
                endTimeMs = mainCursor + dur,
                sourceStartTimeMs = ref.trimStartMs,
                sourceEndTimeMs = ref.trimStartMs + dur,
                sourceTotalDurationMs = (ref.trimStartMs + dur).coerceAtLeast(dur),
                durationMs = dur,
                speed = ref.speed.coerceIn(MIN_SPEED, MAX_SPEED),
                volume = ref.volume.coerceIn(0f, 2f),
                metadata = mapOf("title" to "Clip ${clips.size + 1}")
            )
            mainCursor += dur
        }

        var imgCursor = 0L
        project.imageClips.forEach { img ->
            val dur = img.durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)
            clips += TimelineClip(
                clipId = img.clipId,
                projectId = project.projectId,
                sourceUri = img.sourceRef,
                clipType = TimelineClipType.IMAGE,
                trackId = if (project.videoClips.isEmpty()) mainTrackId else imageOverlayId,
                startTimeMs = if (project.videoClips.isEmpty()) mainCursor else imgCursor,
                endTimeMs = (if (project.videoClips.isEmpty()) mainCursor else imgCursor) + dur,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = dur,
                sourceTotalDurationMs = 60_000L,
                durationMs = dur,
                metadata = mapOf("title" to img.caption.ifBlank { "Image" })
            )
            if (project.videoClips.isEmpty()) mainCursor += dur else imgCursor += dur
        }

        project.audioTracks.forEach { audio ->
            val dur = 15_000L
            clips += TimelineClip(
                clipId = audio.trackId,
                projectId = project.projectId,
                sourceUri = audio.sourceRef,
                clipType = TimelineClipType.AUDIO,
                trackId = bgmTrackId,
                startTimeMs = audio.startOffsetMs.coerceAtLeast(0L),
                endTimeMs = audio.startOffsetMs.coerceAtLeast(0L) + dur,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = dur,
                sourceTotalDurationMs = dur,
                durationMs = dur,
                volume = audio.volume.coerceIn(0f, 2f),
                metadata = mapOf("title" to audio.title.ifBlank { "Audio" })
            )
        }

        project.textLayers.forEach { txt ->
            val start = txt.startMs.coerceAtLeast(0L)
            val end = txt.endMs.coerceAtLeast(start + 1000L)
            clips += TimelineClip(
                clipId = txt.layerId,
                projectId = project.projectId,
                sourceUri = "",
                clipType = TimelineClipType.TEXT,
                trackId = textTrackId,
                startTimeMs = start,
                endTimeMs = end,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = end - start,
                sourceTotalDurationMs = 60_000L,
                durationMs = end - start,
                positionX = txt.positionX,
                positionY = txt.positionY,
                textSpec = TimelineTextSpec(content = txt.text, fontSizeSp = txt.fontSizeSp)
            )
        }

        val exportPreset = TimelineExportPreset(
            resolution = project.exportSettings.resolution,
            fps = project.exportSettings.fps,
            aspectRatio = project.aspectRatio.wireId,
            format = project.exportSettings.format,
            bitrateMbps = project.exportSettings.bitrateMbps
        )
        val (w, h) = exportPreset.resolveCanvasDimensions()
        return TimelineProjectState(
            projectId = project.projectId,
            userId = project.ownerId,
            projectTitle = project.title,
            canvasWidth = w,
            canvasHeight = h,
            aspectRatio = project.aspectRatio.wireId,
            frameRate = project.exportSettings.fps,
            totalDurationMs = recalculateTotalDuration(clips),
            tracks = tracks,
            clips = clips,
            exportSettings = exportPreset,
            createdAt = project.createdAt,
            updatedAt = project.updatedAt
        )
    }

    fun applyStateToProject(base: VideoProject, state: TimelineProjectState): VideoProject {
        val videoRefs = state.clips
            .filter { it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.VIDEO_OVERLAY }
            .sortedBy { it.startTimeMs }
            .take(30)
            .map {
                VideoClipRef(
                    clipId = it.clipId,
                    sourceRef = it.sourceUri.take(300),
                    trimStartMs = it.sourceStartTimeMs,
                    trimEndMs = it.sourceEndTimeMs,
                    speed = it.speed,
                    volume = if (it.mute) 0f else it.volume
                )
            }
        val imageRefs = state.clips
            .filter { it.clipType == TimelineClipType.IMAGE || it.clipType == TimelineClipType.LOGO }
            .sortedBy { it.startTimeMs }
            .take(50)
            .map {
                ImageClipRef(
                    clipId = it.clipId,
                    sourceRef = it.sourceUri.take(300),
                    durationMs = it.durationMs,
                    caption = it.label.take(200)
                )
            }
        val audioRefs = state.clips
            .filter { it.clipType.isAudioOnly }
            .sortedBy { it.startTimeMs }
            .take(15)
            .map {
                AudioTrackRef(
                    trackId = it.clipId,
                    sourceRef = it.sourceUri.take(300),
                    title = it.label.take(100),
                    volume = if (it.mute) 0f else it.volume,
                    startOffsetMs = it.startTimeMs
                )
            }
        val textRefs = state.clips
            .filter { it.clipType.isTextual }
            .sortedBy { it.startTimeMs }
            .take(50)
            .map {
                TextLayerSpec(
                    layerId = it.clipId,
                    text = (it.textSpec?.content ?: "").take(300),
                    startMs = it.startTimeMs,
                    endMs = it.endTimeMs,
                    positionX = it.positionX,
                    positionY = it.positionY,
                    fontSizeSp = it.textSpec?.fontSizeSp ?: 24f
                )
            }
        val transitionRefs = state.clips
            .sortedBy { it.startTimeMs }
            .mapIndexedNotNull { idx, clip ->
                clip.transition?.takeIf { it.type != TransitionType.NONE }?.let { tr ->
                    TransitionSpec(
                        transitionId = tr.transitionId,
                        type = tr.type.wireId,
                        durationMs = tr.durationMs,
                        afterClipIndex = idx
                    )
                }
            }
            .take(30)
        val legacyEffects = state.clips
            .flatMap { it.effects }
            .filter { it.filterPreset != VideoFilterPreset.NONE }
            .map {
                EffectSpec(
                    effectId = it.effectId,
                    name = it.filterPreset.wireId,
                    intensity = it.intensity
                )
            }
        val studioEffects = state.clips.flatMap { clip ->
            buildList {
                clip.colorFilter?.takeIf { it.filterId != "none" }?.let { f ->
                    add(EffectSpec(f.filterId, f.name.take(60), f.intensity))
                }
                clip.visualEffects.filter { it.enabled }.forEach { fx ->
                    add(EffectSpec(fx.effectId, fx.type.wireId, fx.intensity))
                }
            }
        }
        val effectRefs = (legacyEffects + studioEffects).distinctBy { it.effectId }.take(30)

        return base.copy(
            title = state.projectTitle.ifBlank { base.title }.take(120),
            aspectRatio = VideoAspectRatio.fromWire(state.exportSettings.aspectRatio),
            videoClips = videoRefs,
            imageClips = imageRefs,
            audioTracks = audioRefs,
            textLayers = textRefs,
            transitions = transitionRefs,
            effects = effectRefs,
            exportSettings = VideoExportSettings(
                resolution = state.exportSettings.resolution,
                fps = state.exportSettings.fps,
                format = state.exportSettings.format,
                bitrateMbps = state.exportSettings.bitrateMbps
            ),
            duration = state.totalDurationMs,
            timelineEditorJson = TimelineStateCodec.encode(state),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun recalculateTotalDuration(clips: List<TimelineClip>): Long =
        clips.maxOfOrNull { it.endTimeMs }?.coerceAtLeast(0L) ?: 0L

    fun findSnapPositionMs(
        candidateMs: Long,
        excludeClipId: String,
        clips: List<TimelineClip>,
        playheadMs: Long,
        snapThresholdMs: Long = DEFAULT_SNAP_THRESHOLD_MS
    ): Long {
        val clamped = candidateMs.coerceAtLeast(0L)
        if (snapThresholdMs <= 0L) return clamped
        val anchors = buildList {
            add(0L)
            add(playheadMs)
            clips.forEach {
                if (it.clipId != excludeClipId) {
                    add(it.startTimeMs)
                    add(it.endTimeMs)
                }
            }
        }
        var bestAnchor: Long? = null
        var bestDist = Long.MAX_VALUE
        for (anchor in anchors) {
            val d = abs(anchor - clamped)
            if (d <= snapThresholdMs && d < bestDist) {
                bestDist = d
                bestAnchor = anchor
            }
        }
        return bestAnchor ?: clamped
    }

    fun addClip(
        state: TimelineProjectState,
        trackId: String,
        clip: TimelineClip,
        requestedStartMs: Long? = null
    ): TimelineOperationResult {
        val track = state.tracks.firstOrNull { it.trackId == trackId }
            ?: return TimelineOperationResult.Failure("Target track not found.")
        if (track.isLocked) {
            return TimelineOperationResult.Failure("Track \"${track.name}\" is locked.")
        }
        if (!track.trackType.accepts(clip.clipType)) {
            return TimelineOperationResult.Failure(
                "${clip.clipType.wireId} clips cannot be placed on ${track.name}."
            )
        }
        val trackClips = state.clips.filter { it.trackId == trackId }
        val start = (requestedStartMs ?: trackClips.maxOfOrNull { it.endTimeMs } ?: 0L).coerceAtLeast(0L)
        val dur = clip.durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)
        val placed = clip.copy(
            projectId = state.projectId,
            trackId = trackId,
            startTimeMs = start,
            endTimeMs = start + dur,
            durationMs = dur
        )
        val nextClips = (state.clips + placed).sortedBy { it.startTimeMs }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = placed.clipId
        )
    }

    fun moveClip(
        state: TimelineProjectState,
        clipId: String,
        targetTrackId: String,
        newStartTimeMs: Long,
        snapEnabled: Boolean = true,
        playheadMs: Long = 0L
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val currentTrack = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (currentTrack?.isLocked == true) {
            return TimelineOperationResult.Failure("Track is locked.")
        }
        val targetTrack = state.tracks.firstOrNull { it.trackId == targetTrackId }
            ?: return TimelineOperationResult.Failure("Target track not found.")
        if (targetTrack.isLocked) {
            return TimelineOperationResult.Failure("Target track is locked.")
        }
        if (!targetTrack.trackType.accepts(clip.clipType)) {
            return TimelineOperationResult.Failure(
                "Incompatible track for ${clip.clipType.wireId}."
            )
        }

        val snappedStart = if (snapEnabled) {
            findSnapPositionMs(newStartTimeMs, clipId, state.clips, playheadMs)
        } else {
            newStartTimeMs.coerceAtLeast(0L)
        }
        val dur = clip.durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)
        val updatedClip = clip.copy(
            trackId = targetTrackId,
            startTimeMs = snappedStart,
            endTimeMs = snappedStart + dur
        )
        val nextClips = state.clips.map { if (it.clipId == clipId) updatedClip else it }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = clipId
        )
    }

    fun trimClip(
        state: TimelineProjectState,
        clipId: String,
        newStartTimeMs: Long,
        newEndTimeMs: Long
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val track = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (track?.isLocked == true) {
            return TimelineOperationResult.Failure("Track is locked.")
        }

        val clampedStart = newStartTimeMs.coerceAtLeast(0L)
        val clampedEnd = newEndTimeMs.coerceAtLeast(clampedStart + MIN_CLIP_DURATION_MS)
        val deltaStartTimeline = clampedStart - clip.startTimeMs
        val deltaEndTimeline = clampedEnd - clip.endTimeMs

        val boundedSourceMax = if (clip.clipType == TimelineClipType.VIDEO ||
            clip.clipType == TimelineClipType.AUDIO ||
            clip.clipType == TimelineClipType.VOICEOVER ||
            clip.clipType == TimelineClipType.AI_VOICE ||
            clip.clipType == TimelineClipType.SFX ||
            clip.clipType == TimelineClipType.VIDEO_OVERLAY
        ) {
            clip.sourceTotalDurationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)
        } else {
            3_600_000L
        }

        var nextSrcStart = (clip.sourceStartTimeMs + (deltaStartTimeline * clip.speed).toLong())
            .coerceIn(0L, (boundedSourceMax - MIN_CLIP_DURATION_MS).coerceAtLeast(0L))
        var nextSrcEnd = (clip.sourceEndTimeMs + (deltaEndTimeline * clip.speed).toLong())
            .coerceIn(nextSrcStart + (MIN_CLIP_DURATION_MS * clip.speed).toLong(), boundedSourceMax)

        if (nextSrcEnd <= nextSrcStart) {
            nextSrcEnd = (nextSrcStart + MIN_CLIP_DURATION_MS).coerceAtMost(boundedSourceMax)
        }

        val actualDurationMs = (((nextSrcEnd - nextSrcStart) / clip.speed).toLong())
            .coerceAtLeast(MIN_CLIP_DURATION_MS)
        val actualStartTimeMs = (clip.endTimeMs - actualDurationMs).takeIf {
            deltaStartTimeline != 0L && deltaEndTimeline == 0L
        }?.coerceAtLeast(0L) ?: clampedStart
        val actualEndTimeMs = actualStartTimeMs + actualDurationMs

        val updated = clip.copy(
            startTimeMs = actualStartTimeMs,
            endTimeMs = actualEndTimeMs,
            sourceStartTimeMs = nextSrcStart,
            sourceEndTimeMs = nextSrcEnd,
            durationMs = actualDurationMs
        )
        val nextClips = state.clips.map { if (it.clipId == clipId) updated else it }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = clipId
        )
    }

    fun splitClipAtPlayhead(
        state: TimelineProjectState,
        clipId: String,
        playheadMs: Long
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val track = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (track?.isLocked == true) {
            return TimelineOperationResult.Failure("Track is locked.")
        }
        val minMargin = 150L
        if (playheadMs <= clip.startTimeMs + minMargin || playheadMs >= clip.endTimeMs - minMargin) {
            return TimelineOperationResult.Failure("Move the playhead inside the clip to split it.")
        }

        val leftTimelineDur = playheadMs - clip.startTimeMs
        val rightTimelineDur = clip.endTimeMs - playheadMs
        val sourceSplitOffset = (leftTimelineDur * clip.speed).toLong()
        val splitSourceTime = (clip.sourceStartTimeMs + sourceSplitOffset)
            .coerceIn(clip.sourceStartTimeMs + 1L, clip.sourceEndTimeMs.coerceAtLeast(clip.sourceStartTimeMs + 2L))

        val leftClip = clip.copy(
            endTimeMs = playheadMs,
            sourceEndTimeMs = splitSourceTime,
            durationMs = leftTimelineDur
        )
        val rightClip = clip.copy(
            clipId = newId("clip"),
            startTimeMs = playheadMs,
            endTimeMs = clip.endTimeMs,
            sourceStartTimeMs = splitSourceTime,
            durationMs = rightTimelineDur
        )
        val nextClips = state.clips.flatMap {
            if (it.clipId == clipId) listOf(leftClip, rightClip) else listOf(it)
        }.sortedBy { it.startTimeMs }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = rightClip.clipId
        )
    }

    fun duplicateClip(state: TimelineProjectState, clipId: String): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val track = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (track?.isLocked == true) {
            return TimelineOperationResult.Failure("Track is locked.")
        }
        val copyClip = clip.copy(
            clipId = newId("clip"),
            startTimeMs = clip.endTimeMs,
            endTimeMs = clip.endTimeMs + clip.durationMs
        )
        val nextClips = (state.clips + copyClip).sortedBy { it.startTimeMs }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = copyClip.clipId
        )
    }

    fun deleteClip(state: TimelineProjectState, clipId: String): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val track = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (track?.isLocked == true) {
            return TimelineOperationResult.Failure("Track is locked.")
        }
        val nextClips = state.clips.filterNot { it.clipId == clipId }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = null
        )
    }

    fun updateClip(
        state: TimelineProjectState,
        clipId: String,
        transform: (TimelineClip) -> TimelineClip
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val track = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (track?.isLocked == true) {
            return TimelineOperationResult.Failure("Track is locked.")
        }
        val edited = transform(clip)
        val nextClips = state.clips.map { if (it.clipId == clipId) edited else it }
        return TimelineOperationResult.Success(
            state.copy(
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = clipId
        )
    }

    fun updateClipSpeed(
        state: TimelineProjectState,
        clipId: String,
        newSpeed: Float
    ): TimelineOperationResult {
        val safeSpeed = newSpeed.coerceIn(MIN_SPEED, MAX_SPEED)
        return updateClip(state, clipId) { clip ->
            val srcDur = (clip.sourceEndTimeMs - clip.sourceStartTimeMs).coerceAtLeast(MIN_CLIP_DURATION_MS)
            val newDur = (srcDur / safeSpeed).toLong().coerceAtLeast(MIN_CLIP_DURATION_MS)
            clip.copy(
                speed = safeSpeed,
                durationMs = newDur,
                endTimeMs = clip.startTimeMs + newDur
            )
        }
    }

    fun addTrack(
        state: TimelineProjectState,
        trackType: TimelineTrackType,
        customName: String? = null
    ): TimelineOperationResult {
        val count = state.tracks.count { it.trackType == trackType } + 1
        val baseLabel = customName?.takeIf { it.isNotBlank() }
            ?: "${trackType.wireId.replace('_', ' ').replaceFirstChar { it.uppercase() }} $count"
        val newTrack = TimelineTrack(
            trackId = newId("trk"),
            projectId = state.projectId,
            name = baseLabel.take(40),
            trackType = trackType,
            order = (state.tracks.maxOfOrNull { it.order } ?: -1) + 1,
            isDeletable = true
        )
        return TimelineOperationResult.Success(
            state.copy(
                tracks = state.tracks + newTrack,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun removeTrack(state: TimelineProjectState, trackId: String): TimelineOperationResult {
        val target = state.tracks.firstOrNull { it.trackId == trackId }
            ?: return TimelineOperationResult.Failure("Track not found.")
        if (!target.isDeletable || target.trackType == TimelineTrackType.MAIN_VIDEO) {
            return TimelineOperationResult.Failure("Main Video track cannot be removed.")
        }
        val nextTracks = state.tracks.filterNot { it.trackId == trackId }
            .mapIndexed { idx, trk -> trk.copy(order = idx) }
        val nextClips = state.clips.filterNot { it.trackId == trackId }
        return TimelineOperationResult.Success(
            state.copy(
                tracks = nextTracks,
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun updateTrack(
        state: TimelineProjectState,
        trackId: String,
        transform: (TimelineTrack) -> TimelineTrack
    ): TimelineOperationResult {
        if (state.tracks.none { it.trackId == trackId }) {
            return TimelineOperationResult.Failure("Track not found.")
        }
        val nextTracks = state.tracks.map { if (it.trackId == trackId) transform(it) else it }
        return TimelineOperationResult.Success(
            state.copy(tracks = nextTracks, updatedAt = System.currentTimeMillis())
        )
    }

    fun updateMasterVolume(
        state: TimelineProjectState,
        masterVolume: Float
    ): TimelineOperationResult = TimelineOperationResult.Success(
        state.copy(
            masterVolume = masterVolume.coerceIn(0f, 1.5f),
            updatedAt = System.currentTimeMillis()
        )
    )

    fun updateGlobalDucking(
        state: TimelineProjectState,
        ducking: com.example.audio.AudioDuckingSettings
    ): TimelineOperationResult = TimelineOperationResult.Success(
        state.copy(
            globalDucking = ducking.copy(
                strength = ducking.strength.coerceIn(0f, 1f),
                attackMs = ducking.attackMs.coerceIn(20L, 1500L),
                releaseMs = ducking.releaseMs.coerceIn(50L, 3000L),
                targetMusicLevel = ducking.targetMusicLevel.coerceIn(0.05f, 0.9f)
            ),
            updatedAt = System.currentTimeMillis()
        )
    )

    fun updateClipFade(
        state: TimelineProjectState,
        clipId: String,
        fadeInMs: Long,
        fadeOutMs: Long
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        val maxFade = (clip.durationMs / 2L).coerceAtLeast(0L)
        clip.copy(
            fadeInDurationMs = fadeInMs.coerceIn(0L, maxFade),
            fadeOutDurationMs = fadeOutMs.coerceIn(0L, maxFade)
        )
    }

    fun resetAudioMixerVolumes(state: TimelineProjectState): TimelineOperationResult {
        val resetTracks = state.tracks.map { trk ->
            if (trk.trackType.isAudioTrack) trk.copy(volume = 1.0f, isMuted = false, isSolo = false) else trk
        }
        val resetClips = state.clips.map { clip ->
            if (clip.clipType.isAudioOnly || clip.clipType == TimelineClipType.VIDEO) {
                clip.copy(volume = 1.0f, mute = false, fadeInDurationMs = 0L, fadeOutDurationMs = 0L)
            } else clip
        }
        return TimelineOperationResult.Success(
            state.copy(
                tracks = resetTracks,
                clips = resetClips,
                masterVolume = 1.0f,
                globalDucking = com.example.audio.AudioDuckingSettings(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun syncSubtitleTrackClips(
        state: TimelineProjectState,
        subtitleClips: List<TimelineClip>
    ): TimelineOperationResult {
        val existingSubTrack = state.tracks.firstOrNull { it.trackType == TimelineTrackType.SUBTITLE }
        val ensuredTracks = if (existingSubTrack != null) {
            state.tracks
        } else {
            state.tracks + TimelineTrack(
                trackId = "track_subtitle",
                projectId = state.projectId,
                name = "Subtitles",
                trackType = TimelineTrackType.SUBTITLE,
                order = (state.tracks.maxOfOrNull { it.order } ?: 0) + 1,
                isDeletable = true
            )
        }
        val targetTrack = ensuredTracks.first { it.trackType == TimelineTrackType.SUBTITLE }
        if (targetTrack.isLocked) {
            return TimelineOperationResult.Failure("Subtitle track is locked.")
        }
        val preservedClips = state.clips.filterNot {
            it.trackId == targetTrack.trackId && it.clipType == TimelineClipType.SUBTITLE
        }
        val mappedSubClips = subtitleClips
            .filter { it.endTimeMs > it.startTimeMs && !(it.textSpec?.content.isNullOrBlank()) }
            .sortedBy { it.startTimeMs }
            .map { clip ->
                clip.copy(
                    projectId = state.projectId,
                    trackId = targetTrack.trackId,
                    clipType = TimelineClipType.SUBTITLE
                )
            }
        val nextClips = (preservedClips + mappedSubClips).sortedBy { it.startTimeMs }
        return TimelineOperationResult.Success(
            state.copy(
                tracks = ensuredTracks,
                clips = nextClips,
                totalDurationMs = recalculateTotalDuration(nextClips),
                updatedAt = System.currentTimeMillis()
            ),
            affectedClipId = mappedSubClips.firstOrNull()?.clipId
        )
    }

    fun ensureEffectsTrack(state: TimelineProjectState): Pair<TimelineProjectState, TimelineTrack> {
        val existing = state.tracks.firstOrNull { it.trackType == TimelineTrackType.EFFECTS }
        if (existing != null) return state to existing
        val newTrack = TimelineTrack(
            trackId = "track_effects",
            projectId = state.projectId,
            name = "Effects",
            trackType = TimelineTrackType.EFFECTS,
            order = (state.tracks.maxOfOrNull { it.order } ?: 0) + 1,
            isDeletable = true
        )
        return state.copy(tracks = state.tracks + newTrack) to newTrack
    }

    fun updateColorCorrection(
        state: TimelineProjectState,
        clipId: String,
        correction: ColorCorrectionSettings
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        if (!clip.clipType.supportsVisualEffects) return@updateClip clip
        clip.copy(colorCorrection = correction.clamped())
    }

    fun updateColorFilter(
        state: TimelineProjectState,
        clipId: String,
        filterSpec: ColorFilterSpec?
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        if (!clip.clipType.supportsVisualEffects) return@updateClip clip
        val cleaned = filterSpec?.takeIf { it.filterId != "none" }
            ?.copy(intensity = filterSpec.intensity.coerceIn(0f, 1f))
        val syncedLegacy = if (cleaned == null) emptyList() else clip.effects
        clip.copy(colorFilter = cleaned, effects = syncedLegacy)
    }

    fun upsertVisualEffect(
        state: TimelineProjectState,
        clipId: String,
        effect: TimedVisualEffect
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        if (!clip.clipType.supportsVisualEffects) return@updateClip clip
        val safeEnd = effect.endTimeMs.coerceAtLeast(effect.startTimeMs + MIN_CLIP_DURATION_MS)
        val clamped = effect.copy(
            intensity = effect.intensity.coerceIn(0f, 1f),
            startTimeMs = effect.startTimeMs.coerceIn(0L, clip.durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)),
            endTimeMs = safeEnd.coerceAtMost(clip.durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS))
        )
        val next = clip.visualEffects.filterNot { it.effectId == clamped.effectId } + clamped
        clip.copy(visualEffects = next)
    }

    fun removeVisualEffect(
        state: TimelineProjectState,
        clipId: String,
        effectId: String
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        clip.copy(visualEffects = clip.visualEffects.filterNot { it.effectId == effectId })
    }

    fun clearVisualEffects(
        state: TimelineProjectState,
        clipId: String
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        clip.copy(visualEffects = emptyList())
    }

    fun addTimedEffectTrackClip(
        state: TimelineProjectState,
        effect: TimedVisualEffect,
        startTimeMs: Long,
        endTimeMs: Long
    ): TimelineOperationResult {
        val (ensuredState, fxTrack) = ensureEffectsTrack(state)
        if (fxTrack.isLocked) return TimelineOperationResult.Failure("Effects track is locked.")
        val cleanStart = startTimeMs.coerceAtLeast(0L)
        val cleanEnd = endTimeMs.coerceAtLeast(cleanStart + MIN_CLIP_DURATION_MS)
        val fxClip = TimelineClip(
            clipId = newId("fxclip"),
            projectId = ensuredState.projectId,
            sourceUri = "",
            clipType = TimelineClipType.EFFECT,
            trackId = fxTrack.trackId,
            startTimeMs = cleanStart,
            endTimeMs = cleanEnd,
            sourceStartTimeMs = 0L,
            sourceEndTimeMs = cleanEnd - cleanStart,
            sourceTotalDurationMs = cleanEnd - cleanStart,
            durationMs = cleanEnd - cleanStart,
            visualEffects = listOf(effect.copy(startTimeMs = 0L, endTimeMs = cleanEnd - cleanStart)),
            metadata = mapOf("title" to effect.name.take(40))
        )
        return addClip(ensuredState, fxTrack.trackId, fxClip, cleanStart)
    }

    fun updateClipTransitionValidated(
        state: TimelineProjectState,
        clipId: String,
        type: TransitionType,
        durationMs: Long
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        val track = state.tracks.firstOrNull { it.trackId == clip.trackId }
        if (track?.isLocked == true) return TimelineOperationResult.Failure("Track is locked.")
        if (!clip.clipType.supportsVisualEffects) {
            return TimelineOperationResult.Failure("Transitions apply to video, image, or visual clips only.")
        }
        val trackClips = state.clips.filter { it.trackId == clip.trackId }.sortedBy { it.startTimeMs }
        val idx = trackClips.indexOfFirst { it.clipId == clipId }
        val prevClip = if (idx > 0) trackClips[idx - 1] else null

        val validation = EffectsCatalogAndMath.validateTransitionDuration(
            clipDurationMs = clip.durationMs,
            previousClipDurationMs = prevClip?.durationMs,
            requestedDurationMs = durationMs,
            type = type
        )
        if (!validation.isValid && type != TransitionType.NONE) {
            return TimelineOperationResult.Failure(validation.errorReason ?: "Invalid transition duration.")
        }
        return updateClip(state, clipId) { c ->
            val nextTr = if (type == TransitionType.NONE) {
                null
            } else {
                TimelineTransition(
                    transitionId = c.transition?.transitionId ?: newId("tr"),
                    type = type,
                    durationMs = validation.clampedDurationMs
                )
            }
            c.copy(transition = nextTr)
        }
    }

    fun applyTransitionToAllEligibleClips(
        state: TimelineProjectState,
        trackId: String,
        type: TransitionType,
        durationMs: Long
    ): TimelineOperationResult {
        val track = state.tracks.firstOrNull { it.trackId == trackId }
            ?: return TimelineOperationResult.Failure("Track not found.")
        if (track.isLocked) return TimelineOperationResult.Failure("Track is locked.")
        val nextClips = state.clips.map { clip ->
            if (clip.trackId != trackId || !clip.clipType.supportsVisualEffects) {
                clip
            } else if (type == TransitionType.NONE) {
                clip.copy(transition = null)
            } else {
                val valRes = EffectsCatalogAndMath.validateTransitionDuration(
                    clipDurationMs = clip.durationMs,
                    previousClipDurationMs = null,
                    requestedDurationMs = durationMs,
                    type = type
                )
                if (clip.durationMs >= 350L) {
                    clip.copy(
                        transition = TimelineTransition(
                            transitionId = newId("tr"),
                            type = type,
                            durationMs = valRes.clampedDurationMs
                        )
                    )
                } else {
                    clip
                }
            }
        }
        return TimelineOperationResult.Success(
            state.copy(clips = nextClips, updatedAt = System.currentTimeMillis())
        )
    }

    fun upsertClipAnimation(
        state: TimelineProjectState,
        clipId: String,
        animation: ClipAnimationSpec
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        if (!clip.clipType.supportsAnimations) {
            return TimelineOperationResult.Failure("Animations only support Video, Image, Text, Sticker, or Overlay clips.")
        }
        val clampedDur = animation.durationMs.coerceIn(150L, clip.durationMs.coerceAtLeast(150L))
        val clampedDelay = animation.delayMs.coerceIn(0L, (clip.durationMs - 150L).coerceAtLeast(0L))
        val cleanAnim = animation.copy(
            durationMs = clampedDur,
            delayMs = clampedDelay,
            strength = animation.strength.coerceIn(0.1f, 2.0f)
        )
        return updateClip(state, clipId) { c ->
            val filtered = c.animations.filterNot {
                it.animationId == cleanAnim.animationId || it.category == cleanAnim.category
            }
            val next = if (cleanAnim.style == com.example.video.effects.AnimationStyle.NONE) {
                filtered
            } else {
                filtered + cleanAnim
            }
            c.copy(animations = next)
        }
    }

    fun clearClipAnimations(state: TimelineProjectState, clipId: String): TimelineOperationResult =
        updateClip(state, clipId) { it.copy(animations = emptyList()) }

    fun upsertKeyframe(
        state: TimelineProjectState,
        clipId: String,
        keyframe: TimelineKeyframe
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        if (!clip.clipType.supportsVisualEffects) {
            return TimelineOperationResult.Failure("Keyframes apply to visual, text, overlay, or effect clips.")
        }
        val clampedOffset = keyframe.timeOffsetMs.coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        val clampedVal = keyframe.value.coerceIn(keyframe.property.minVal, keyframe.property.maxVal)
        val cleanKf = keyframe.copy(timeOffsetMs = clampedOffset, value = clampedVal)
        return updateClip(state, clipId) { c ->
            val without = c.keyframes.filterNot {
                it.keyframeId == cleanKf.keyframeId ||
                    (it.property == cleanKf.property && abs(it.timeOffsetMs - cleanKf.timeOffsetMs) < 40L)
            }
            c.copy(keyframes = (without + cleanKf).sortedBy { it.timeOffsetMs })
        }
    }

    fun moveKeyframe(
        state: TimelineProjectState,
        clipId: String,
        keyframeId: String,
        newTimeOffsetMs: Long
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        val maxOffset = clip.durationMs.coerceAtLeast(1L)
        clip.copy(
            keyframes = clip.keyframes.map { kf ->
                if (kf.keyframeId == keyframeId) {
                    kf.copy(timeOffsetMs = newTimeOffsetMs.coerceIn(0L, maxOffset))
                } else kf
            }.sortedBy { it.timeOffsetMs }
        )
    }

    fun deleteKeyframe(
        state: TimelineProjectState,
        clipId: String,
        keyframeId: String
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        clip.copy(keyframes = clip.keyframes.filterNot { it.keyframeId == keyframeId })
    }

    fun clearKeyframes(
        state: TimelineProjectState,
        clipId: String,
        property: KeyframeProperty? = null
    ): TimelineOperationResult = updateClip(state, clipId) { clip ->
        val remaining = if (property == null) emptyList() else clip.keyframes.filterNot { it.property == property }
        clip.copy(keyframes = remaining)
    }

    fun applyEffectPresetToClip(
        state: TimelineProjectState,
        clipId: String,
        preset: EffectPresetItem
    ): TimelineOperationResult {
        val clip = state.clips.firstOrNull { it.clipId == clipId }
            ?: return TimelineOperationResult.Failure("Clip not found.")
        if (!clip.clipType.supportsVisualEffects) {
            return TimelineOperationResult.Failure("Presets apply to visual or overlay clips only.")
        }
        return updateClip(state, clipId) { c ->
            val scaledFx = preset.visualEffects.map { fx ->
                fx.copy(
                    effectId = newId("fx"),
                    startTimeMs = 0L,
                    endTimeMs = c.durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)
                )
            }
            val scaledAnims = if (c.clipType.supportsAnimations) {
                preset.animations.map { anim ->
                    anim.copy(
                        animationId = newId("anim"),
                        durationMs = anim.durationMs.coerceIn(150L, c.durationMs.coerceAtLeast(150L))
                    )
                }
            } else c.animations
            c.copy(
                colorCorrection = preset.colorCorrection.clamped(),
                colorFilter = preset.filterSpec,
                visualEffects = scaledFx,
                animations = scaledAnims,
                appliedPresetId = preset.presetId
            )
        }
    }
}
