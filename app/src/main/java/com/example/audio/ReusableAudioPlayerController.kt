package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.viewmodel.VoicePlaybackTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Reusable Part 11 Media3 ExoPlayer controller with volume control, playback speed (0.5x..2.0x),
 * seek, loading/error states, and Android AudioFocus interruption handling.
 */
class ReusableAudioPlayerController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onErrorEvent: (String) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var exoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private val _target = MutableStateFlow<VoicePlaybackTarget?>(null)
    val target: StateFlow<VoicePlaybackTarget?> = _target.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(1.0f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _speed = MutableStateFlow(1.0f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _focusState = MutableStateFlow(VoicePlaybackAudioFocusState.NONE)
    val focusState: StateFlow<VoicePlaybackAudioFocusState> = _focusState.asStateFlow()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                _focusState.value = VoicePlaybackAudioFocusState.LOST_PERMANENT
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                _focusState.value = VoicePlaybackAudioFocusState.LOST_TRANSIENT
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                exoPlayer?.volume = (_volume.value * 0.25f).coerceIn(0f, 1f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                _focusState.value = VoicePlaybackAudioFocusState.GAINED
                exoPlayer?.volume = _volume.value
            }
        }
    }

    fun play(target: VoicePlaybackTarget, autoPlay: Boolean = true) {
        if (_target.value?.id == target.id && exoPlayer != null) {
            togglePlayPause()
            return
        }
        stop(clearTarget = false)
        _playbackError.value = null

        val file = File(target.filePath)
        if (!file.exists() || file.length() <= 0L) {
            val msg = "Audio file is unavailable or missing."
            _playbackError.value = msg
            onErrorEvent(msg)
            return
        }

        if (autoPlay) {
            requestAudioFocus()
        }

        _isLoading.value = true
        val player = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            volume = _volume.value.coerceIn(0f, 1f)
            playbackParameters = PlaybackParameters(_speed.value.coerceIn(0.5f, 2.0f))
            prepare()
            playWhenReady = autoPlay
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    _isPlaying.value = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> _isLoading.value = true
                        Player.STATE_READY -> {
                            _isLoading.value = false
                            if (duration > 0L) _durationMs.value = duration
                        }
                        Player.STATE_ENDED -> {
                            _isLoading.value = false
                            _isPlaying.value = false
                            seekTo(0L)
                            pause()
                            _positionMs.value = 0L
                        }
                        Player.STATE_IDLE -> _isLoading.value = false
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _isLoading.value = false
                    _isPlaying.value = false
                    val msg = "Playback error (${error.errorCodeName})"
                    _playbackError.value = msg
                    onErrorEvent(msg)
                }
            })
        }

        exoPlayer = player
        _target.value = target
        _durationMs.value = target.durationMs.coerceAtLeast(1000L)
        _positionMs.value = 0L

        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (exoPlayer != null) {
                val p = exoPlayer ?: break
                _positionMs.value = p.currentPosition.coerceAtLeast(0L)
                if (p.duration > 0L) _durationMs.value = p.duration
                delay(80L)
            }
        }
    }

    fun togglePlayPause() {
        val p = exoPlayer ?: run {
            _target.value?.let { play(it, autoPlay = true) }
            return
        }
        if (p.isPlaying) {
            p.pause()
        } else {
            requestAudioFocus()
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
            p.play()
        }
    }

    fun pause() {
        runCatching { exoPlayer?.pause() }
        _isPlaying.value = false
    }

    fun seekTo(positionMs: Long) {
        val p = exoPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _durationMs.value.coerceAtLeast(1L))
        p.seekTo(clamped)
        _positionMs.value = clamped
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _volume.value = clamped
        exoPlayer?.volume = clamped
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _speed.value = clamped
        exoPlayer?.playbackParameters = PlaybackParameters(clamped)
    }

    fun stop(clearTarget: Boolean = true) {
        tickerJob?.cancel()
        tickerJob = null
        runCatching { exoPlayer?.release() }
        exoPlayer = null
        abandonAudioFocus()
        _isPlaying.value = false
        _isLoading.value = false
        _positionMs.value = 0L
        if (clearTarget) {
            _target.value = null
            _playbackError.value = null
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { focusRequest = it }
            val result = am.requestAudioFocus(req)
            _focusState.value = if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                VoicePlaybackAudioFocusState.GAINED
            } else {
                VoicePlaybackAudioFocusState.UNAVAILABLE
            }
        } else {
            @Suppress("DEPRECATION")
            val result = am.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
            _focusState.value = if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                VoicePlaybackAudioFocusState.GAINED
            } else {
                VoicePlaybackAudioFocusState.UNAVAILABLE
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(focusChangeListener) }
        }
    }
}
