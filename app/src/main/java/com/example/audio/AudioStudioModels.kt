package com.example.audio

import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineTrack
import com.example.video.timeline.TimelineTrackType
import com.squareup.moshi.JsonClass
import kotlin.math.abs
import kotlin.math.tanh

enum class MusicCategory(val wireId: String) {
    CINEMATIC("cinematic"),
    LOFI("lo_fi"),
    EMOTIONAL("emotional"),
    DOCUMENTARY("documentary"),
    SAD("sad"),
    INSPIRATIONAL("inspirational"),
    ISLAMIC_DEVOTIONAL("islamic_devotional"),
    CORPORATE("corporate"),
    TECH_AI("tech_ai"),
    TRAVEL("travel"),
    VLOG("vlog"),
    UPBEAT("upbeat"),
    AMBIENT("ambient"),
    ROCK("rock"),
    HIP_HOP_BEAT("hip_hop_beat"),
    CALM_PIANO("calm_piano")
}

enum class SfxCategory(val wireId: String) {
    WHOOSH("whoosh"),
    POP("pop"),
    CLICK("click"),
    NOTIFICATION("notification"),
    TRANSITION("transition"),
    BOOM_IMPACT("boom_impact"),
    NATURE("nature"),
    CITY("city"),
    TECH_UI("tech_ui"),
    LAUGH("laugh"),
    CLAPPING("clapping"),
    SAD_TONE("sad_tone"),
    MYSTERY_TONE("mystery_tone")
}

enum class AudioLicenseType(val wireId: String) {
    CC0_SYNTH_ORIGINAL("cc0_synth_original"),
    ROYALTY_FREE_ATTRIBUTION("royalty_free_attribution"),
    USER_IMPORTED("user_imported"),
    USER_RECORDED("user_recorded"),
    AI_SYNTHESIZED("ai_synthesized");

    companion object {
        fun fromWire(value: String?): AudioLicenseType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: CC0_SYNTH_ORIGINAL
    }
}

enum class AudioStudioSection {
    MUSIC_LIBRARY,
    MY_AUDIO,
    VOICE_RECORDING,
    AI_VOICE,
    SOUND_EFFECTS,
    AUDIO_MIXER,
    RECENT_AUDIO,
    FAVORITES
}

@JsonClass(generateAdapter = true)
data class AudioDuckingSettings(
    val enabled: Boolean = false,
    val strength: Float = 0.65f,
    val attackMs: Long = 150L,
    val releaseMs: Long = 450L,
    val targetMusicLevel: Float = 0.30f
)

@JsonClass(generateAdapter = true)
data class AudioLibraryItem(
    val itemId: String,
    val title: String,
    val artistOrCreator: String,
    val musicCategory: MusicCategory? = null,
    val sfxCategory: SfxCategory? = null,
    val durationMs: Long,
    val bpm: Int = 90,
    val mood: String = "Clean",
    val licenseType: AudioLicenseType = AudioLicenseType.CC0_SYNTH_ORIGINAL,
    val commercialUseAllowed: Boolean = true,
    val attributionRequired: Boolean = false,
    val attributionText: String = "Generated original synth by AI Super Hub (CC0 1.0).",
    val sourceUri: String = "",
    val isBuiltIn: Boolean = true,
    val isSfx: Boolean = false,
    val isDownloadable: Boolean = true,
    val waveformPeaks: List<Float> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MyAudioItem(
    val audioId: String,
    val userId: String,
    val title: String,
    val sourceUri: String,
    val mimeType: String = "audio/mpeg",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val importedAtMs: Long = System.currentTimeMillis(),
    val waveformPeaks: List<Float> = emptyList(),
    val licenseNote: String = "User-imported local file (verify external rights before commercial release)."
)

@JsonClass(generateAdapter = true)
data class VoiceRecordingItem(
    val recordingId: String,
    val userId: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
    val timelineInsertMs: Long = 0L,
    val waveformPeaks: List<Float> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AiVoiceAssetItem(
    val jobId: String,
    val userId: String,
    val title: String,
    val text: String,
    val language: String,
    val voiceId: String,
    val style: String,
    val provider: String,
    val speed: Float = 1.0f,
    val filePath: String = "",
    val durationMs: Long = 0L,
    val isDeviceTtsFallback: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val waveformPeaks: List<Float> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RecentAudioEntry(
    val refId: String,
    val title: String,
    val subtitle: String,
    val sourceUri: String,
    val targetClipType: String = TimelineClipType.AUDIO.wireId,
    val durationMs: Long = 0L,
    val usedAtMs: Long = System.currentTimeMillis()
)

data class EnvelopeGainWindow(
    val startMs: Long,
    val endMs: Long,
    val minGainFactor: Float,
    val attackMs: Long,
    val releaseMs: Long
)

object AudioEnvelopeCalculator {

    fun isTrackEffectivelyMuted(track: TimelineTrack, allTracks: List<TimelineTrack>): Boolean {
        if (track.isHidden || track.isMuted) return true
        val anyAudioTrackSolo = allTracks.any { !it.isHidden && it.trackType.isAudioTrack && it.isSolo }
        return anyAudioTrackSolo && !track.isSolo
    }

    fun buildDuckingWindows(
        clips: List<TimelineClip>,
        tracks: List<TimelineTrack>,
        targetTrackType: TimelineTrackType?,
        globalDucking: AudioDuckingSettings
    ): List<EnvelopeGainWindow> {
        // Ducking mainly attenuates Background Music & Additional Audio under Voiceover / AI Voice
        val shouldDuckTrack = targetTrackType == TimelineTrackType.BACKGROUND_MUSIC ||
            targetTrackType == TimelineTrackType.ADDITIONAL_AUDIO
        if (!shouldDuckTrack) return emptyList()

        val tracksById = tracks.associateBy { it.trackId }
        val speechClips = clips.filter { clip ->
            val tr = tracksById[clip.trackId] ?: return@filter false
            !clip.mute && !isTrackEffectivelyMuted(tr, tracks) &&
                (clip.clipType == TimelineClipType.VOICEOVER ||
                    clip.clipType == TimelineClipType.AI_VOICE ||
                    tr.trackType == TimelineTrackType.VOICEOVER ||
                    tr.trackType == TimelineTrackType.AI_VOICE)
        }
        if (speechClips.isEmpty()) return emptyList()

        val duckingActive = globalDucking.enabled || clips.any { it.audioDucking?.enabled == true }
        if (!duckingActive) return emptyList()

        return speechClips.map { speechClip ->
            val cfg = speechClip.audioDucking?.takeIf { it.enabled } ?: globalDucking
            val targetFloor = cfg.targetMusicLevel.coerceIn(0.05f, 0.9f)
            val effectiveMin = (1f - (1f - targetFloor) * cfg.strength.coerceIn(0f, 1f)).coerceIn(0.05f, 1f)
            EnvelopeGainWindow(
                startMs = speechClip.startTimeMs,
                endMs = speechClip.endTimeMs,
                minGainFactor = effectiveMin,
                attackMs = cfg.attackMs.coerceIn(20L, 1500L),
                releaseMs = cfg.releaseMs.coerceIn(50L, 3000L)
            )
        }
    }

    fun computeClipEnvelopeGain(
        timelinePositionMs: Long,
        clipStartMs: Long,
        clipEndMs: Long,
        clipVolume: Float,
        trackVolume: Float,
        masterVolume: Float,
        fadeInMs: Long,
        fadeOutMs: Long,
        duckingWindows: List<EnvelopeGainWindow>,
        isMuted: Boolean
    ): Float {
        if (isMuted || timelinePositionMs < clipStartMs || timelinePositionMs > clipEndMs) {
            return 0f
        }
        val clipDuration = (clipEndMs - clipStartMs).coerceAtLeast(1L)
        val elapsedInClip = (timelinePositionMs - clipStartMs).coerceAtLeast(0L)
        val remainingInClip = (clipEndMs - timelinePositionMs).coerceAtLeast(0L)

        val fadeInFactor = if (fadeInMs > 0L && elapsedInClip < fadeInMs) {
            (elapsedInClip.toFloat() / fadeInMs.coerceAtMost(clipDuration).toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }

        val fadeOutFactor = if (fadeOutMs > 0L && remainingInClip < fadeOutMs) {
            (remainingInClip.toFloat() / fadeOutMs.coerceAtMost(clipDuration).toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }

        val duckFactor = computeDuckingFactor(timelinePositionMs, duckingWindows)
        val rawGain = clipVolume.coerceIn(0f, 2f) *
            trackVolume.coerceIn(0f, 1.5f) *
            masterVolume.coerceIn(0f, 1.5f) *
            fadeInFactor *
            fadeOutFactor *
            duckFactor
        return rawGain.coerceIn(0f, 2.5f)
    }

    fun computeDuckingFactor(
        timelinePositionMs: Long,
        windows: List<EnvelopeGainWindow>
    ): Float {
        if (windows.isEmpty()) return 1f
        var minFactor = 1f
        for (w in windows) {
            val factor = when {
                timelinePositionMs in w.startMs..w.endMs -> {
                    val sinceStart = timelinePositionMs - w.startMs
                    if (w.attackMs > 0L && sinceStart < w.attackMs) {
                        val t = (sinceStart.toFloat() / w.attackMs.toFloat()).coerceIn(0f, 1f)
                        1f - (1f - w.minGainFactor) * t
                    } else {
                        w.minGainFactor
                    }
                }
                timelinePositionMs > w.endMs && timelinePositionMs <= w.endMs + w.releaseMs -> {
                    val sinceEnd = timelinePositionMs - w.endMs
                    val t = (sinceEnd.toFloat() / w.releaseMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    w.minGainFactor + (1f - w.minGainFactor) * t
                }
                else -> 1f
            }
            if (factor < minFactor) minFactor = factor
        }
        return minFactor.coerceIn(0.05f, 1f)
    }

    /**
     * Soft-knee limiter protecting output PCM against digital clipping while preserving normal headroom.
     */
    fun softLimitNormalized(sample: Float): Float {
        val threshold = 0.89f
        val magnitude = abs(sample)
        if (magnitude <= threshold) return sample
        val overshoot = magnitude - threshold
        val compressed = threshold + (1f - threshold) * tanh(overshoot / (1f - threshold))
        val limited = compressed.coerceIn(0f, 0.995f)
        return if (sample < 0f) -limited else limited
    }
}
