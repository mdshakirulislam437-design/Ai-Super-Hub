package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineProjectState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Multi-track audio preview playback engine synchronized to Timeline playhead.
 * Uses pooled ExoPlayer instances for concurrent Audio, Voiceover, AI Voice, and SFX clips,
 * handles AudioFocus + Bluetooth / becoming-noisy disconnect pausing cleanly, and exposes
 * real-time per-track visual mixer levels.
 */
class TimelineAudioSyncEngine(
    private val context: Context,
    private val onPauseRequested: () -> Unit = {},
    private val onPlaybackIssue: (String) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val playersByClipId = mutableMapOf<String, ExoPlayer>()
    private val preparedUriByClipId = mutableMapOf<String, String>()
    private val failedClipIds = mutableSetOf<String>()

    private var latestState: TimelineProjectState? = null
    private var latestPlayheadMs: Long = 0L
    private var latestIsPlaying: Boolean = false
    private var latestGlobalMuted: Boolean = false
    private var syncLoopJob: Job? = null
    private var hasAudioFocus = false
    private var receiverRegistered = false

    private val _trackMeterLevels = MutableStateFlow<Map<String, Float>>(emptyMap())
    val trackMeterLevels: StateFlow<Map<String, Float>> = _trackMeterLevels.asStateFlow()

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && latestIsPlaying) {
                pauseAll()
                onPauseRequested()
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                pauseAll()
                onPauseRequested()
            }
        }
    }

    private val focusRequest: AudioFocusRequest? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
        } else null

    fun syncState(
        state: TimelineProjectState?,
        playheadMs: Long,
        isPlaying: Boolean,
        globalMuted: Boolean
    ) {
        latestState = state
        latestPlayheadMs = playheadMs
        latestIsPlaying = isPlaying
        latestGlobalMuted = globalMuted

        if (state == null) {
            releaseAllPlayers()
            _trackMeterLevels.value = emptyMap()
            return
        }

        reconcilePlayers(state)

        if (isPlaying) {
            requestFocusIfNeeded()
            registerNoisyReceiverIfNeeded()
            startEnvelopeLoop()
        } else {
            syncLoopJob?.cancel()
            syncLoopJob = null
            pauseAllPlayers()
            _trackMeterLevels.value = emptyMap()
        }
        applySynchronizedStep(state, playheadMs, isPlaying, globalMuted)
    }

    private fun startEnvelopeLoop() {
        if (syncLoopJob?.isActive == true) return
        syncLoopJob = scope.launch {
            while (latestIsPlaying) {
                val st = latestState ?: break
                applySynchronizedStep(st, latestPlayheadMs, true, latestGlobalMuted)
                delay(45L)
            }
        }
    }

    private fun reconcilePlayers(state: TimelineProjectState) {
        val activeAudioClips = state.clips
            .filter { it.clipType.isAudioOnly && it.sourceUri.isNotBlank() && it.clipId !in failedClipIds }
            .take(6) // Bound active concurrent ExoPlayer pool cleanly
        val keepIds = activeAudioClips.map { it.clipId }.toSet()

        val staleIds = playersByClipId.keys.filter { it !in keepIds }
        for (id in staleIds) {
            runCatching { playersByClipId.remove(id)?.release() }
            preparedUriByClipId.remove(id)
        }

        for (clip in activeAudioClips) {
            val prevUri = preparedUriByClipId[clip.clipId]
            if (prevUri != clip.sourceUri) {
                runCatching { playersByClipId.remove(clip.clipId)?.release() }
                val player = createPlayerForClip(clip)
                if (player != null) {
                    playersByClipId[clip.clipId] = player
                    preparedUriByClipId[clip.clipId] = clip.sourceUri
                }
            }
        }
    }

    private fun createPlayerForClip(clip: TimelineClip): ExoPlayer? {
        return try {
            val uri = parseUri(clip.sourceUri)
            val player = ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = false
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        failedClipIds.add(clip.clipId)
                        onPlaybackIssue("Audio playback error (${clip.label}): ${error.errorCodeName}")
                    }
                })
            }
            player
        } catch (t: Throwable) {
            failedClipIds.add(clip.clipId)
            onPlaybackIssue("Unsupported audio format for ${clip.label}.")
            null
        }
    }

    private fun applySynchronizedStep(
        state: TimelineProjectState,
        playheadMs: Long,
        isPlaying: Boolean,
        globalMuted: Boolean
    ) {
        val tracksById = state.tracks.associateBy { it.trackId }
        val levels = mutableMapOf<String, Float>()

        for ((clipId, player) in playersByClipId) {
            val clip = state.clips.firstOrNull { it.clipId == clipId } ?: continue
            val track = tracksById[clip.trackId] ?: continue

            val trackMuted = AudioEnvelopeCalculator.isTrackEffectivelyMuted(track, state.tracks)
            val isClipActive = playheadMs in clip.startTimeMs..clip.endTimeMs

            if (!isPlaying || !isClipActive) {
                if (player.isPlaying) player.pause()
                player.volume = 0f
                continue
            }

            val duckWindows = AudioEnvelopeCalculator.buildDuckingWindows(
                clips = state.clips,
                tracks = state.tracks,
                targetTrackType = track.trackType,
                globalDucking = state.globalDucking
            )

            val envGain = if (globalMuted) 0f else AudioEnvelopeCalculator.computeClipEnvelopeGain(
                timelinePositionMs = playheadMs,
                clipStartMs = clip.startTimeMs,
                clipEndMs = clip.endTimeMs,
                clipVolume = clip.volume,
                trackVolume = track.volume,
                masterVolume = state.masterVolume,
                fadeInMs = clip.fadeInDurationMs,
                fadeOutMs = clip.fadeOutDurationMs,
                duckingWindows = duckWindows,
                isMuted = clip.mute || trackMuted
            )

            val desiredSourcePosMs = (clip.sourceStartTimeMs + ((playheadMs - clip.startTimeMs) * clip.speed).toLong())
                .coerceIn(0L, clip.sourceTotalDurationMs.coerceAtLeast(250L))

            val driftMs = kotlin.math.abs(player.currentPosition - desiredSourcePosMs)
            if (driftMs > 260L) {
                player.seekTo(desiredSourcePosMs)
            }
            player.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 4.0f))
            player.volume = envGain.coerceIn(0f, 1.0f)
            if (!player.isPlaying) {
                player.play()
            }

            val currentLevel = levels[track.trackId] ?: 0f
            levels[track.trackId] = maxOf(currentLevel, (envGain / 1.5f).coerceIn(0f, 1f))
        }
        _trackMeterLevels.value = levels
    }

    private fun pauseAllPlayers() {
        playersByClipId.values.forEach { p ->
            if (p.isPlaying) p.pause()
        }
    }

    private fun pauseAll() {
        latestIsPlaying = false
        syncLoopJob?.cancel()
        pauseAllPlayers()
        _trackMeterLevels.value = emptyMap()
    }

    private fun requestFocusIfNeeded() {
        if (hasAudioFocus) return
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager.requestAudioFocus(focusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        hasAudioFocus = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun registerNoisyReceiverIfNeeded() {
        if (receiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                context,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    private fun parseUri(raw: String): Uri {
        val parsed = Uri.parse(raw)
        return if (parsed.scheme == null) Uri.fromFile(File(raw)) else parsed
    }

    fun releaseAllPlayers() {
        syncLoopJob?.cancel()
        syncLoopJob = null
        playersByClipId.values.forEach { runCatching { it.release() } }
        playersByClipId.clear()
        preparedUriByClipId.clear()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(becomingNoisyReceiver) }
            receiverRegistered = false
        }
        if (hasAudioFocus) {
            val req = focusRequest
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
                runCatching { audioManager.abandonAudioFocusRequest(req) }
            } else {
                @Suppress("DEPRECATION")
                runCatching { audioManager.abandonAudioFocus(focusListener) }
            }
            hasAudioFocus = false
        }
    }

    fun destroy() {
        releaseAllPlayers()
        scope.cancel()
    }
}
