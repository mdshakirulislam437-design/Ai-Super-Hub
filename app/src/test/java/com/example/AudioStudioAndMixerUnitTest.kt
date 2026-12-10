package com.example

import com.example.audio.AudioDuckingSettings
import com.example.audio.AudioEnvelopeCalculator
import com.example.audio.AudioLicenseType
import com.example.audio.MusicCategory
import com.example.audio.ProceduralAudioSynthesizer
import com.example.audio.SfxCategory
import com.example.data.localizedMusicStudioStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoProject
import com.example.video.VideoProjectType
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineStateCodec
import com.example.video.timeline.TimelineTrackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioStudioAndMixerUnitTest {

    private fun baseProject(): VideoProject = VideoProject(
        projectId = "proj_audio_test",
        ownerId = "user_audio_1",
        title = "Audio Mix Test",
        projectType = VideoProjectType.VIDEO_EDITOR,
        aspectRatio = VideoAspectRatio.LANDSCAPE_16_9
    )

    @Test
    fun catalogCoversAllSixteenMusicAndThirteenSfxCategoriesHonestly() {
        val items = ProceduralAudioSynthesizer.buildDefaultCatalogSpecs()
        val musicCats = items.mapNotNull { it.musicCategory }.toSet()
        val sfxCats = items.mapNotNull { it.sfxCategory }.toSet()

        assertEquals(MusicCategory.entries.toSet(), musicCats)
        assertEquals(SfxCategory.entries.toSet(), sfxCats)
        assertEquals(16, musicCats.size)
        assertEquals(13, sfxCats.size)
        assertTrue(items.all { it.licenseType == AudioLicenseType.CC0_SYNTH_ORIGINAL })
    }

    @Test
    fun muteAndSoloPrecedenceFollowMixerRules() {
        var state = TimelineEngine.fromVideoProject(baseProject())
        val bgmTrack = state.tracks.first { it.trackType == TimelineTrackType.BACKGROUND_MUSIC }
        val voiceTrack = state.tracks.first { it.trackType == TimelineTrackType.VOICEOVER }

        assertFalse(AudioEnvelopeCalculator.isTrackEffectivelyMuted(bgmTrack, state.tracks))
        assertFalse(AudioEnvelopeCalculator.isTrackEffectivelyMuted(voiceTrack, state.tracks))

        state = (TimelineEngine.updateTrack(state, voiceTrack.trackId) { it.copy(isSolo = true) }
            as TimelineOperationResult.Success).state

        val updatedBgm = state.tracks.first { it.trackId == bgmTrack.trackId }
        val updatedVoice = state.tracks.first { it.trackId == voiceTrack.trackId }

        assertTrue(AudioEnvelopeCalculator.isTrackEffectivelyMuted(updatedBgm, state.tracks))
        assertFalse(AudioEnvelopeCalculator.isTrackEffectivelyMuted(updatedVoice, state.tracks))
    }

    @Test
    fun fadeInOutDuckingAndSoftLimiterProduceExpectedGainCurves() {
        val duckWindows = listOf(
            com.example.audio.EnvelopeGainWindow(
                startMs = 2000L,
                endMs = 5000L,
                minGainFactor = 0.25f,
                attackMs = 200L,
                releaseMs = 400L
            )
        )

        // Fade-in starts at 0, mid-fade at 0.5, full gain before ducking
        val gainStart = AudioEnvelopeCalculator.computeClipEnvelopeGain(
            timelinePositionMs = 0L,
            clipStartMs = 0L,
            clipEndMs = 8000L,
            clipVolume = 1.0f,
            trackVolume = 1.0f,
            masterVolume = 1.0f,
            fadeInMs = 1000L,
            fadeOutMs = 1000L,
            duckingWindows = duckWindows,
            isMuted = false
        )
        assertEquals(0f, gainStart, 0.001f)

        val gainMidFade = AudioEnvelopeCalculator.computeClipEnvelopeGain(
            timelinePositionMs = 500L,
            clipStartMs = 0L,
            clipEndMs = 8000L,
            clipVolume = 1.0f,
            trackVolume = 1.0f,
            masterVolume = 1.0f,
            fadeInMs = 1000L,
            fadeOutMs = 1000L,
            duckingWindows = duckWindows,
            isMuted = false
        )
        assertEquals(0.5f, gainMidFade, 0.02f)

        // Inside sustained ducking window (2500ms) -> attenuated down to 0.25
        val gainDucked = AudioEnvelopeCalculator.computeClipEnvelopeGain(
            timelinePositionMs = 2500L,
            clipStartMs = 0L,
            clipEndMs = 8000L,
            clipVolume = 1.0f,
            trackVolume = 1.0f,
            masterVolume = 1.0f,
            fadeInMs = 1000L,
            fadeOutMs = 1000L,
            duckingWindows = duckWindows,
            isMuted = false
        )
        assertEquals(0.25f, gainDucked, 0.02f)

        // During release halfway (5200ms) -> halfway back from 0.25 to 1.0
        val gainReleasing = AudioEnvelopeCalculator.computeClipEnvelopeGain(
            timelinePositionMs = 5200L,
            clipStartMs = 0L,
            clipEndMs = 8000L,
            clipVolume = 1.0f,
            trackVolume = 1.0f,
            masterVolume = 1.0f,
            fadeInMs = 1000L,
            fadeOutMs = 1000L,
            duckingWindows = duckWindows,
            isMuted = false
        )
        assertEquals(0.625f, gainReleasing, 0.02f)

        // Soft limiter prevents digital clipping > 0.995f
        assertTrue(AudioEnvelopeCalculator.softLimitNormalized(3.0f) <= 0.995f)
        assertTrue(AudioEnvelopeCalculator.softLimitNormalized(-3.0f) >= -0.995f)
    }

    @Test
    fun audioTrimSplitFadeDuckingAndCodecRoundTripWork() {
        var state = TimelineEngine.fromVideoProject(baseProject())
        val bgmTrack = state.tracks.first { it.trackType == TimelineTrackType.BACKGROUND_MUSIC }
        val voiceTrack = state.tracks.first { it.trackType == TimelineTrackType.VOICEOVER }

        val bgmClip = TimelineClip(
            clipId = "bgm_1",
            projectId = state.projectId,
            sourceUri = "/tmp/bgm.wav",
            clipType = TimelineClipType.AUDIO,
            trackId = bgmTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = 10_000L,
            sourceStartTimeMs = 0L,
            sourceEndTimeMs = 10_000L,
            sourceTotalDurationMs = 10_000L,
            durationMs = 10_000L
        )
        state = (TimelineEngine.addClip(state, bgmTrack.trackId, bgmClip, 0L)
            as TimelineOperationResult.Success).state

        state = (TimelineEngine.updateClipFade(state, "bgm_1", 1200L, 1500L)
            as TimelineOperationResult.Success).state
        state = (TimelineEngine.updateMasterVolume(state, 1.25f)
            as TimelineOperationResult.Success).state
        state = (TimelineEngine.updateGlobalDucking(
            state,
            AudioDuckingSettings(enabled = true, strength = 0.8f, targetMusicLevel = 0.2f)
        ) as TimelineOperationResult.Success).state

        val voiceClip = TimelineClip(
            clipId = "vo_1",
            projectId = state.projectId,
            sourceUri = "/tmp/vo.m4a",
            clipType = TimelineClipType.VOICEOVER,
            trackId = voiceTrack.trackId,
            startTimeMs = 2_000L,
            endTimeMs = 6_000L,
            sourceStartTimeMs = 0L,
            sourceEndTimeMs = 4_000L,
            sourceTotalDurationMs = 4_000L,
            durationMs = 4_000L
        )
        state = (TimelineEngine.addClip(state, voiceTrack.trackId, voiceClip, 2_000L)
            as TimelineOperationResult.Success).state

        val duckWindows = AudioEnvelopeCalculator.buildDuckingWindows(
            clips = state.clips,
            tracks = state.tracks,
            targetTrackType = TimelineTrackType.BACKGROUND_MUSIC,
            globalDucking = state.globalDucking
        )
        assertEquals(1, duckWindows.size)
        assertEquals(2_000L, duckWindows.first().startMs)
        assertEquals(6_000L, duckWindows.first().endMs)

        // Split audio clip at 5000ms
        state = (TimelineEngine.splitClipAtPlayhead(state, "bgm_1", 5_000L)
            as TimelineOperationResult.Success).state
        assertEquals(2, state.clips.count { it.trackId == bgmTrack.trackId })

        val json = TimelineStateCodec.encode(state)
        val decoded = TimelineStateCodec.decode(json)
        assertNotNull(decoded)
        assertEquals(1.25f, decoded!!.masterVolume, 0.001f)
        assertTrue(decoded.globalDucking.enabled)
        assertEquals(state.clips.size, decoded.clips.size)

        val resetState = (TimelineEngine.resetAudioMixerVolumes(decoded)
            as TimelineOperationResult.Success).state
        assertEquals(1.0f, resetState.masterVolume, 0.001f)
        assertFalse(resetState.globalDucking.enabled)
    }

    @Test
    fun musicStudioStringsAreLocalizedAcrossSupportedLanguages() {
        val locales = listOf("en", "bn", "hi", "ar", "ur", "fa", "es", "fr")
        locales.forEach { code ->
            val strings = localizedMusicStudioStrings(code)
            assertTrue("Missing musicStudioTitle for $code", strings.musicStudioTitle.isNotBlank())
            assertEquals(16, strings.musicCategories.size)
            assertEquals(13, strings.sfxCategories.size)
        }
    }
}
