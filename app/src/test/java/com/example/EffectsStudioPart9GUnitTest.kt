package com.example

import com.example.data.localizedEffectsStudioStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoClipRef
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.VideoProjectType
import com.example.video.VideoStudioRoutes
import com.example.video.effects.AnimationCategory
import com.example.video.effects.AnimationDirection
import com.example.video.effects.AnimationStyle
import com.example.video.effects.ClipAnimationSpec
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterCategory
import com.example.video.effects.ColorFilterSpec
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.KeyframeInterpolation
import com.example.video.effects.KeyframeProperty
import com.example.video.effects.TimedVisualEffect
import com.example.video.effects.TimelineKeyframe
import com.example.video.effects.VisualEffectType
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineHistoryManager
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineOperationType
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.TransitionType
import com.example.video.timeline.VideoFilterPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsStudioPart9GUnitTest {

    private fun sampleProject(): VideoProject = VideoProject(
        projectId = "proj_fx_9g",
        ownerId = "uid_9g",
        title = "Part 9G Effects Demo",
        projectType = VideoProjectType.VIDEO_EDITOR,
        aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
        videoClips = listOf(
            VideoClipRef(
                clipId = "v_clip_1",
                sourceRef = "/tmp/sample1.mp4",
                trimStartMs = 0L,
                trimEndMs = 6000L
            ),
            VideoClipRef(
                clipId = "v_clip_2",
                sourceRef = "/tmp/sample2.mp4",
                trimStartMs = 0L,
                trimEndMs = 4000L
            )
        ),
        exportSettings = VideoExportSettings(resolution = "1080p", fps = 30)
    )

    @Test
    fun `1_color_correction_adjustment_clamping_and_reset`() {
        val state = TimelineEngine.fromVideoProject(sampleProject())
        val rawCorrection = ColorCorrectionSettings(
            brightness = 1.8f,
            contrast = -1.6f,
            saturation = 0.5f,
            exposure = -0.3f,
            temperature = 0.7f,
            tint = -0.4f,
            highlights = 0.9f,
            shadows = -1.2f,
            sharpness = 1.5f,
            vignette = -0.2f
        )
        val res = TimelineEngine.updateColorCorrection(state, "v_clip_1", rawCorrection)
        assertTrue(res is TimelineOperationResult.Success)
        val clip = (res as TimelineOperationResult.Success).state.clips.first { it.clipId == "v_clip_1" }
        assertEquals(1.0f, clip.colorCorrection.brightness, 0.001f)
        assertEquals(-1.0f, clip.colorCorrection.contrast, 0.001f)
        assertEquals(0.5f, clip.colorCorrection.saturation, 0.001f)
        assertEquals(1.0f, clip.colorCorrection.sharpness, 0.001f)
        assertEquals(0.0f, clip.colorCorrection.vignette, 0.001f)
        assertTrue(clip.colorCorrection.usesPreviewOnlySpatialParams)
        assertFalse(clip.colorCorrection.isDefault)

        val resetRes = TimelineEngine.updateColorCorrection(res.state, "v_clip_1", ColorCorrectionSettings())
        val resetClip = (resetRes as TimelineOperationResult.Success).state.clips.first { it.clipId == "v_clip_1" }
        assertTrue(resetClip.colorCorrection.isDefault)
        assertFalse(resetClip.colorCorrection.usesPreviewOnlySpatialParams)
    }

    @Test
    fun `2_color_filters_cover_13_categories_and_scale_with_intensity`() {
        val categories = ColorFilterCategory.entries
        assertEquals(13, categories.size)
        val builtInCategories = EffectsCatalogAndMath.builtInFilters.map { it.category }.toSet()
        assertTrue(builtInCategories.contains(ColorFilterCategory.CINEMATIC))
        assertTrue(builtInCategories.contains(ColorFilterCategory.BLACK_AND_WHITE))
        assertTrue(builtInCategories.contains(ColorFilterCategory.VLOG))

        val filter = EffectsCatalogAndMath.builtInFilters.first { it.category == ColorFilterCategory.WARM }
        val state = TimelineEngine.fromVideoProject(sampleProject())
        val applied = (TimelineEngine.updateColorFilter(
            state = state,
            clipId = "v_clip_1",
            filterSpec = filter.copy(intensity = 0.5f)
        ) as TimelineOperationResult.Success).state
        val clip = applied.clips.first { it.clipId == "v_clip_1" }
        assertNotNull(clip.colorFilter)
        assertEquals(0.5f, clip.colorFilter!!.intensity, 0.001f)

        val matrixHalf = EffectsCatalogAndMath.computeCombinedMatrix4x5(
            correction = ColorCorrectionSettings(),
            filterSpec = filter.copy(intensity = 0.5f),
            legacyPreset = VideoFilterPreset.NONE
        )
        val matrixFull = EffectsCatalogAndMath.computeCombinedMatrix4x5(
            correction = ColorCorrectionSettings(),
            filterSpec = filter.copy(intensity = 1.0f),
            legacyPreset = VideoFilterPreset.NONE
        )
        // Warm filter boosts red gain relative to blue gain more at 1.0f intensity than 0.5f
        assertTrue((matrixFull[0] - matrixFull[12]) > (matrixHalf[0] - matrixHalf[12]))

        val cleared = (TimelineEngine.updateColorFilter(
            state = applied,
            clipId = "v_clip_1",
            filterSpec = ColorFilterSpec(filterId = "none")
        ) as TimelineOperationResult.Success).state
        assertNull(cleared.clips.first { it.clipId == "v_clip_1" }.colorFilter)
    }

    @Test
    fun `3_visual_effects_timed_upsert_toggle_remove_and_effects_track_creation`() {
        var state = TimelineEngine.fromVideoProject(sampleProject())
        assertEquals(8, state.tracks.size)

        val fxGlow = TimedVisualEffect(
            effectId = "fx_glow_1",
            type = VisualEffectType.GLOW,
            name = "Soft Glow",
            intensity = 1.4f, // should clamp to 1.0f
            startTimeMs = 1000L,
            endTimeMs = 9500L, // should clamp to clip duration 6000L
            enabled = true
        )
        state = (TimelineEngine.upsertVisualEffect(state, "v_clip_1", fxGlow) as TimelineOperationResult.Success).state
        val updatedClip = state.clips.first { it.clipId == "v_clip_1" }
        assertEquals(1, updatedClip.visualEffects.size)
        assertEquals(1.0f, updatedClip.visualEffects.first().intensity, 0.001f)
        assertEquals(6000L, updatedClip.visualEffects.first().endTimeMs)

        // Toggle off -> evaluateClipStateAtPlayhead should report 0 glow
        state = (TimelineEngine.upsertVisualEffect(
            state,
            "v_clip_1",
            updatedClip.visualEffects.first().copy(enabled = false)
        ) as TimelineOperationResult.Success).state
        val evalDisabled = EffectsCatalogAndMath.evaluateClipStateAtPlayhead(
            clip = state.clips.first { it.clipId == "v_clip_1" },
            trackEffects = emptyList(),
            playheadMs = 2000L
        )
        assertEquals(0f, evalDisabled.glowAmount, 0.001f)

        // Add timed effect block directly onto dedicated EFFECTS track
        val trackFx = TimedVisualEffect(
            effectId = "fx_tint_track",
            type = VisualEffectType.COLOR_TINT,
            name = "Warm Tint",
            intensity = 0.7f,
            startTimeMs = 0L,
            endTimeMs = 3000L,
            tintColorArgb = 0xFFFF8800L
        )
        state = (TimelineEngine.addTimedEffectTrackClip(
            state = state,
            effect = trackFx,
            startTimeMs = 1000L,
            endTimeMs = 3500L
        ) as TimelineOperationResult.Success).state
        assertEquals(9, state.tracks.size)
        assertTrue(state.tracks.any { it.trackType == TimelineTrackType.EFFECTS })
        val fxClips = state.clips.filter { it.clipType == TimelineClipType.EFFECT }
        assertEquals(1, fxClips.size)

        // Evaluating clip at playhead 2000ms picks up overlapping track effect
        val evalWithTrackFx = EffectsCatalogAndMath.evaluateClipStateAtPlayhead(
            clip = state.clips.first { it.clipId == "v_clip_1" },
            trackEffects = fxClips,
            playheadMs = 2000L
        )
        assertEquals(0.7f, evalWithTrackFx.tintIntensity, 0.01f)
        assertEquals(0xFFFF8800L, evalWithTrackFx.tintColorArgb)

        // Remove visual effect from clip
        state = (TimelineEngine.removeVisualEffect(state, "v_clip_1", "fx_glow_1") as TimelineOperationResult.Success).state
        assertTrue(state.clips.first { it.clipId == "v_clip_1" }.visualEffects.isEmpty())
    }

    @Test
    fun `4_transitions_validation_boundary_and_apply_all_eligible_clips`() {
        assertEquals(14, TransitionType.entries.size) // NONE + 13 transition types

        val shortInvalid = EffectsCatalogAndMath.validateTransitionDuration(
            clipDurationMs = 300L,
            previousClipDurationMs = 2000L,
            requestedDurationMs = 500L,
            type = TransitionType.FADE
        )
        assertFalse(shortInvalid.isValid)

        val boundaryExceeded = EffectsCatalogAndMath.validateTransitionDuration(
            clipDurationMs = 4000L,
            previousClipDurationMs = 1000L,
            requestedDurationMs = 1500L,
            type = TransitionType.CROSSFADE
        )
        assertFalse(boundaryExceeded.isValid)
        assertEquals(900L, boundaryExceeded.clampedDurationMs)

        var state = TimelineEngine.fromVideoProject(sampleProject())
        val rejected = TimelineEngine.updateClipTransitionValidated(state, "v_clip_2", TransitionType.SLIDE_LEFT, 1800L)
        assertTrue(rejected is TimelineOperationResult.Success) // v_clip_1 is 6000ms, v_clip_2 is 4000ms, 1800 <= 2000 max

        val tooLong = TimelineEngine.updateClipTransitionValidated(state, "v_clip_2", TransitionType.SLIDE_LEFT, 3500L)
        assertTrue(tooLong is TimelineOperationResult.Failure)

        val mainTrackId = state.tracks.first { it.trackType == TimelineTrackType.MAIN_VIDEO }.trackId
        state = (TimelineEngine.applyTransitionToAllEligibleClips(
            state = state,
            trackId = mainTrackId,
            type = TransitionType.ZOOM_IN,
            durationMs = 700L
        ) as TimelineOperationResult.Success).state
        assertTrue(state.clips.filter { it.trackId == mainTrackId }.all {
            it.transition?.type == TransitionType.ZOOM_IN && it.transition.durationMs == 700L
        })
    }

    @Test
    fun `5_clip_animations_and_audio_incompatibility_guard`() {
        var state = TimelineEngine.fromVideoProject(sampleProject())
        val bgmTrack = state.tracks.first { it.trackType == TimelineTrackType.BACKGROUND_MUSIC }
        val audioClip = TimelineClip(
            clipId = "aud_guard_1",
            projectId = state.projectId,
            sourceUri = "/tmp/bgm.m4a",
            clipType = TimelineClipType.AUDIO,
            trackId = bgmTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = 4000L,
            durationMs = 4000L
        )
        state = (TimelineEngine.addClip(state, bgmTrack.trackId, audioClip, 0L) as TimelineOperationResult.Success).state

        val animSpec = ClipAnimationSpec(
            animationId = "anim_in_1",
            category = AnimationCategory.IN,
            style = AnimationStyle.SLIDE_IN,
            durationMs = 800L,
            direction = AnimationDirection.LEFT,
            strength = 1.0f
        )
        val audioFail = TimelineEngine.upsertClipAnimation(state, "aud_guard_1", animSpec)
        assertTrue(audioFail is TimelineOperationResult.Failure)

        val videoOk = TimelineEngine.upsertClipAnimation(state, "v_clip_1", animSpec)
        assertTrue(videoOk is TimelineOperationResult.Success)
        val animatedClip = (videoOk as TimelineOperationResult.Success).state.clips.first { it.clipId == "v_clip_1" }
        assertEquals(1, animatedClip.animations.size)

        val envStart = EffectsCatalogAndMath.evaluateClipAnimations(animatedClip.animations, animatedClip.durationMs, 0L)
        val envEnd = EffectsCatalogAndMath.evaluateClipAnimations(animatedClip.animations, animatedClip.durationMs, 800L)
        assertTrue(envStart.offsetXFrac < 0f)
        assertEquals(0f, envEnd.offsetXFrac, 0.001f)
    }

    @Test
    fun `6_keyframe_upsert_move_delete_and_interpolations`() {
        var state = TimelineEngine.fromVideoProject(sampleProject())
        val k1 = TimelineKeyframe(
            keyframeId = "kf_1",
            property = KeyframeProperty.SCALE,
            timeOffsetMs = 0L,
            value = 1.0f,
            interpolation = KeyframeInterpolation.LINEAR
        )
        val k2 = TimelineKeyframe(
            keyframeId = "kf_2",
            property = KeyframeProperty.SCALE,
            timeOffsetMs = 2000L,
            value = 2.0f,
            interpolation = KeyframeInterpolation.EASE_IN_OUT
        )
        state = (TimelineEngine.upsertKeyframe(state, "v_clip_1", k1) as TimelineOperationResult.Success).state
        state = (TimelineEngine.upsertKeyframe(state, "v_clip_1", k2) as TimelineOperationResult.Success).state

        val clip = state.clips.first { it.clipId == "v_clip_1" }
        assertEquals(2, clip.keyframes.size)
        val midScale = EffectsCatalogAndMath.interpolateKeyframes(clip.keyframes, KeyframeProperty.SCALE, 1000L, 1.0f)
        assertEquals(1.5f, midScale, 0.01f)

        // Ease-in check
        assertEquals(0.25f, EffectsCatalogAndMath.applyEasing(0.5f, KeyframeInterpolation.EASE_IN), 0.001f)
        assertEquals(0.75f, EffectsCatalogAndMath.applyEasing(0.5f, KeyframeInterpolation.EASE_OUT), 0.001f)
        assertEquals(0.50f, EffectsCatalogAndMath.applyEasing(0.5f, KeyframeInterpolation.EASE_IN_OUT), 0.001f)

        // Move keyframe and delete
        state = (TimelineEngine.moveKeyframe(state, "v_clip_1", "kf_2", 4000L) as TimelineOperationResult.Success).state
        val movedKf = state.clips.first { it.clipId == "v_clip_1" }.keyframes.first { it.keyframeId == "kf_2" }
        assertEquals(4000L, movedKf.timeOffsetMs)

        state = (TimelineEngine.deleteKeyframe(state, "v_clip_1", "kf_1") as TimelineOperationResult.Success).state
        assertEquals(1, state.clips.first { it.clipId == "v_clip_1" }.keyframes.size)
    }

    @Test
    fun `7_matrix_conversions_produce_valid_compose_and_gl_formats`() {
        val m4x5 = EffectsCatalogAndMath.computeCombinedMatrix4x5(
            correction = ColorCorrectionSettings(brightness = 0.2f, contrast = 0.15f, saturation = 0.1f),
            filterSpec = null,
            legacyPreset = VideoFilterPreset.NONE,
            tintColorArgb = 0xFF3366FFL,
            tintIntensity = 0.3f,
            fadeAlpha = 0.9f
        )
        assertEquals(20, m4x5.size)
        val compose = EffectsCatalogAndMath.toComposeColorMatrixValues(m4x5)
        assertEquals(20, compose.size)
        assertEquals(m4x5[4] * 255f, compose[4], 0.001f)

        val gl = EffectsCatalogAndMath.toMedia3GlMatrix4x4(m4x5)
        assertEquals(16, gl.size)
        assertEquals(1.0f, gl[15], 0.001f)
        assertEquals(m4x5[4], gl[12], 0.001f)
        assertEquals(m4x5[9], gl[13], 0.001f)
        assertEquals(m4x5[14], gl[14], 0.001f)
    }

    @Test
    fun `8_undo_redo_and_project_persistence_round_trip`() {
        val baseProj = sampleProject()
        var state = TimelineEngine.fromVideoProject(baseProj)
        val history = TimelineHistoryManager()

        val preset = EffectsCatalogAndMath.builtInPresets.first()
        val afterPreset = (TimelineEngine.applyEffectPresetToClip(state, "v_clip_1", preset) as TimelineOperationResult.Success).state
        history.record(TimelineOperationType.EFFECT_CHANGED, "Apply preset", state, afterPreset)
        state = afterPreset

        assertNotNull(state.clips.first { it.clipId == "v_clip_1" }.appliedPresetId)

        // Undo reverts preset cleanly
        val undone = history.undo(state)!!
        assertNull(undone.clips.first { it.clipId == "v_clip_1" }.appliedPresetId)

        // Redo restores preset
        val redone = history.redo(undone)!!
        assertEquals(preset.presetId, redone.clips.first { it.clipId == "v_clip_1" }.appliedPresetId)

        // Save to VideoProject & restore preserves 8 default tracks and all PART 9G fields
        val savedProj = TimelineEngine.applyStateToProject(baseProj, redone)
        assertTrue(savedProj.effects.isNotEmpty())
        val restored = TimelineEngine.fromVideoProject(savedProj)
        assertEquals(8, restored.tracks.size)
        val restoredClip = restored.clips.first { it.clipId == "v_clip_1" }
        assertEquals(preset.presetId, restoredClip.appliedPresetId)
        assertEquals(preset.filterSpec?.filterId, restoredClip.colorFilter?.filterId)
        assertEquals(preset.animations.size, restoredClip.animations.size)
    }

    @Test
    fun `9_localization_and_navigation_routes_cover_8_languages_and_9_screens`() {
        val codes = listOf("en", "bn", "hi", "ar", "ur", "fa", "es", "fr")
        val en = localizedEffectsStudioStrings("en")
        codes.forEach { code ->
            val s = localizedEffectsStudioStrings(code)
            assertTrue("Missing effectsStudioTitle for $code", s.effectsStudioTitle.isNotBlank())
            assertTrue("Missing paramBrightness for $code", s.paramBrightness.isNotBlank())
            if (code != "en") {
                assertTrue("Expected localized title for $code", s.effectsStudioTitle != en.effectsStudioTitle)
            }
        }

        val expectedRoutes = listOf(
            VideoStudioRoutes.EFFECTS_STUDIO_HOME,
            VideoStudioRoutes.EFFECTS_COLOR_CORRECTION,
            VideoStudioRoutes.EFFECTS_FILTERS,
            VideoStudioRoutes.EFFECTS_VISUAL,
            VideoStudioRoutes.EFFECTS_TRANSITIONS,
            VideoStudioRoutes.EFFECTS_ANIMATION,
            VideoStudioRoutes.EFFECTS_KEYFRAMES,
            VideoStudioRoutes.EFFECTS_PREVIEW,
            VideoStudioRoutes.EFFECTS_PRESETS
        )
        expectedRoutes.forEach { route ->
            assertTrue("Route $route missing from VideoStudioRoutes.allRoutes", VideoStudioRoutes.isVideoStudioRoute(route))
        }
    }
}
