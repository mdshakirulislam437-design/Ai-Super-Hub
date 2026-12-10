package com.example

import com.example.data.localizedTimelineEditorStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoClipRef
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.VideoProjectType
import com.example.video.timeline.CropPreset
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineCropRect
import com.example.video.timeline.TimelineEffect
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineExportPreset
import com.example.video.timeline.TimelineHistoryManager
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineOperationType
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineTextSpec
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.VideoFilterPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEditorUnitTest {

    private fun sampleProject(): VideoProject = VideoProject(
        projectId = "proj_test_1",
        ownerId = "user_1",
        title = "Demo Edit",
        projectType = VideoProjectType.VIDEO_EDITOR,
        aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
        videoClips = listOf(
            VideoClipRef(
                clipId = "clip_1",
                sourceRef = "/data/user/0/com.example/files/video_studio/sample.mp4",
                trimStartMs = 0L,
                trimEndMs = 8000L
            )
        ),
        exportSettings = VideoExportSettings(resolution = "1080p", fps = 30)
    )

    @Test
    fun initializationCreatesEightTracksAndHydratesVideoClips() {
        val state = TimelineEngine.fromVideoProject(sampleProject())
        assertEquals(8, state.tracks.size)
        assertEquals(TimelineTrackType.MAIN_VIDEO, state.tracks.first().trackType)
        assertEquals(1, state.clips.size)
        assertEquals(8000L, state.totalDurationMs)
    }

    @Test
    fun addClipEnforcesTrackTypeCompatibilityAndLockState() {
        var state = TimelineEngine.fromVideoProject(sampleProject())
        val mainTrack = state.tracks.first { it.trackType == TimelineTrackType.MAIN_VIDEO }
        val bgmTrack = state.tracks.first { it.trackType == TimelineTrackType.BACKGROUND_MUSIC }

        val badAudio = TimelineClip(
            clipId = "aud_bad",
            projectId = state.projectId,
            sourceUri = "file:///audio.mp3",
            clipType = TimelineClipType.AUDIO,
            trackId = mainTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = 4000L,
            durationMs = 4000L
        )
        val failIncompatible = TimelineEngine.addClip(state, mainTrack.trackId, badAudio)
        assertTrue(failIncompatible is TimelineOperationResult.Failure)

        val lockedRes = TimelineEngine.updateTrack(state, bgmTrack.trackId) { it.copy(isLocked = true) }
        state = (lockedRes as TimelineOperationResult.Success).state
        val failLocked = TimelineEngine.addClip(state, bgmTrack.trackId, badAudio.copy(trackId = bgmTrack.trackId))
        assertTrue(failLocked is TimelineOperationResult.Failure)
    }

    @Test
    fun trimUpdatesSourceAndTimelineDurationAccurately() {
        val state = TimelineEngine.fromVideoProject(sampleProject())
        val trimmedRes = TimelineEngine.trimClip(
            state = state,
            clipId = "clip_1",
            newStartTimeMs = 1500L,
            newEndTimeMs = 6500L
        )
        val updated = (trimmedRes as TimelineOperationResult.Success).state
        val clip = updated.clips.first()
        assertEquals(1500L, clip.startTimeMs)
        assertEquals(6500L, clip.endTimeMs)
        assertEquals(5000L, clip.durationMs)
        assertEquals(1500L, clip.sourceStartTimeMs)
        assertEquals(6500L, clip.sourceEndTimeMs)
    }

    @Test
    fun splitAtPlayheadProducesTwoContiguousSegments() {
        val state = TimelineEngine.fromVideoProject(sampleProject())
        val splitRes = TimelineEngine.splitClipAtPlayhead(
            state = state,
            clipId = "clip_1",
            playheadMs = 3000L
        )
        val next = (splitRes as TimelineOperationResult.Success).state
        assertEquals(2, next.clips.size)
        val left = next.clips[0]
        val right = next.clips[1]
        assertEquals(0L, left.startTimeMs)
        assertEquals(3000L, left.endTimeMs)
        assertEquals(3000L, left.sourceEndTimeMs)
        assertEquals(3000L, right.startTimeMs)
        assertEquals(8000L, right.endTimeMs)
        assertEquals(3000L, right.sourceStartTimeMs)

        // Playhead too close to edge should fail cleanly
        val badSplit = TimelineEngine.splitClipAtPlayhead(next, left.clipId, 50L)
        assertTrue(badSplit is TimelineOperationResult.Failure)
    }

    @Test
    fun moveClipSnapsNearPlayheadAnchor() {
        val base = TimelineEngine.fromVideoProject(sampleProject())
        val txtTrack = base.tracks.first { it.trackType == TimelineTrackType.TEXT }
        val txtClip = TimelineClip(
            clipId = "txt_1",
            projectId = base.projectId,
            sourceUri = "",
            clipType = TimelineClipType.TEXT,
            trackId = txtTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = 2000L,
            durationMs = 2000L,
            textSpec = TimelineTextSpec(content = "বাংলা শিরোনাম")
        )
        val withTxt = (TimelineEngine.addClip(base, txtTrack.trackId, txtClip, 0L) as TimelineOperationResult.Success).state
        val moved = (TimelineEngine.moveClip(
            state = withTxt,
            clipId = "txt_1",
            targetTrackId = txtTrack.trackId,
            newStartTimeMs = 3920L,
            snapEnabled = true,
            playheadMs = 4000L
        ) as TimelineOperationResult.Success).state
        val movedTxt = moved.clips.first { it.clipId == "txt_1" }
        assertEquals(4000L, movedTxt.startTimeMs)
        assertEquals(6000L, movedTxt.endTimeMs)
    }

    @Test
    fun historyManagerEnforcesBoundedCapacityAndUndoRedo() {
        val manager = TimelineHistoryManager(maxHistorySize = 3)
        val initial = TimelineEngine.fromVideoProject(sampleProject())
        var current: TimelineProjectState = initial
        repeat(5) { idx ->
            val next = current.copy(projectTitle = "Title $idx")
            manager.record(TimelineOperationType.LAYER_CHANGED, "Rename $idx", current, next)
            current = next
        }
        assertEquals(3, manager.undoSize)
        assertEquals("Title 4", current.projectTitle)

        val u1 = manager.undo(current)!!
        assertEquals("Title 3", u1.projectTitle)
        assertTrue(manager.canRedo)

        val r1 = manager.redo(u1)!!
        assertEquals("Title 4", r1.projectTitle)
        assertFalse(manager.canRedo)
    }

    @Test
    fun autosaveAndRestoreRoundTripPreservesUnicodeTextFiltersAndCrop() {
        val baseProject = sampleProject()
        var state = TimelineEngine.fromVideoProject(baseProject)
        val textTrack = state.tracks.first { it.trackType == TimelineTrackType.TEXT }
        state = (TimelineEngine.updateClip(state, "clip_1") { clip ->
            clip.copy(
                rotation = 90f,
                crop = TimelineCropRect(0.1f, 0.1f, 0.9f, 0.9f, CropPreset.RATIO_1_1, true),
                effects = listOf(TimelineEffect("fx1", VideoFilterPreset.DARK_CINEMA, 1.0f))
            )
        } as TimelineOperationResult.Success).state
        state = (TimelineEngine.addClip(
            state = state,
            trackId = textTrack.trackId,
            clip = TimelineClip(
                clipId = "txt_bn",
                projectId = state.projectId,
                sourceUri = "",
                clipType = TimelineClipType.TEXT,
                trackId = textTrack.trackId,
                startTimeMs = 500L,
                endTimeMs = 3500L,
                durationMs = 3000L,
                textSpec = TimelineTextSpec(content = "সুন্দর বাংলাদেশ")
            ),
            requestedStartMs = 500L
        ) as TimelineOperationResult.Success).state

        val savedProject = TimelineEngine.applyStateToProject(baseProject, state)
        assertTrue(savedProject.timelineEditorJson.isNotBlank())
        assertEquals("সুন্দর বাংলাদেশ", savedProject.textLayers.first().text)

        val restored = TimelineEngine.fromVideoProject(savedProject)
        assertEquals(8, restored.tracks.size)
        val restoredVideo = restored.clips.first { it.clipId == "clip_1" }
        assertEquals(90f, restoredVideo.rotation, 0.01f)
        assertEquals(CropPreset.RATIO_1_1, restoredVideo.crop.preset)
        assertEquals(VideoFilterPreset.DARK_CINEMA, restoredVideo.effects.first().filterPreset)
        val restoredBn = restored.clips.first { it.clipId == "txt_bn" }
        assertEquals("সুন্দর বাংলাদেশ", restoredBn.textSpec?.content)
    }

    @Test
    fun exportPresetComputesEvenDimensionsAcrossAspectRatios() {
        val hdPortrait = TimelineExportPreset(resolution = "1080p", fps = 60, aspectRatio = "9:16")
        val (w1, h1) = hdPortrait.resolveCanvasDimensions()
        assertEquals(1080, w1)
        assertEquals(1920, h1)

        val square4k = TimelineExportPreset(resolution = "4K", fps = 30, aspectRatio = "1:1")
        val (w2, h2) = square4k.resolveCanvasDimensions()
        assertEquals(2160, w2)
        assertEquals(2160, h2)

        val qhdLandscape = TimelineExportPreset(resolution = "2K", fps = 24, aspectRatio = "16:9")
        val (w3, h3) = qhdLandscape.resolveCanvasDimensions()
        assertEquals(2560, w3)
        assertEquals(1440, h3)
    }

    @Test
    fun localizationStringsContainEnglishAndBengaliTranslations() {
        val en = localizedTimelineEditorStrings("en")
        val bn = localizedTimelineEditorStrings("bn")
        assertNotNull(en.editorTitle)
        assertTrue(bn.editorTitle.isNotBlank() && bn.editorTitle != en.editorTitle)
        assertTrue(bn.toolTrim.isNotBlank() && bn.exportAction.isNotBlank())
    }
}
