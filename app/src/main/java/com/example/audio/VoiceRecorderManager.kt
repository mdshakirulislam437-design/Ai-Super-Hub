package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.File
import java.util.UUID

enum class VoiceRecorderPhase {
    IDLE,
    RECORDING,
    PAUSED,
    COMPLETED,
    ERROR
}

data class VoiceRecorderSnapshot(
    val phase: VoiceRecorderPhase = VoiceRecorderPhase.IDLE,
    val elapsedMs: Long = 0L,
    val liveAmplitude: Float = 0f,
    val liveWaveform: List<Float> = emptyList(),
    val currentFilePath: String = "",
    val errorMessage: String? = null
)

/**
 * Manages explicit user-initiated voice recording via Android MediaRecorder.
 * Requires Manifest.permission.RECORD_AUDIO and NEVER starts recording without user trigger.
 */
class VoiceRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var accumulatedMs: Long = 0L
    private var segmentStartMs: Long = 0L
    private var phase: VoiceRecorderPhase = VoiceRecorderPhase.IDLE
    private val waveformSamples = ArrayList<Float>(180)

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startRecording(): VoiceRecorderSnapshot {
        if (!hasRecordPermission()) {
            return VoiceRecorderSnapshot(
                phase = VoiceRecorderPhase.ERROR,
                errorMessage = "Microphone permission (RECORD_AUDIO) has not been granted."
            )
        }
        releaseRecorderOnly()
        return try {
            val dir = File(context.filesDir, "audio_studio/recordings").apply { mkdirs() }
            val file = File(dir, "voice_${UUID.randomUUID().toString().replace("-", "").take(12)}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()

            recorder = r
            outputFile = file
            accumulatedMs = 0L
            segmentStartMs = System.currentTimeMillis()
            waveformSamples.clear()
            phase = VoiceRecorderPhase.RECORDING
            snapshot()
        } catch (t: Throwable) {
            releaseRecorderOnly()
            phase = VoiceRecorderPhase.ERROR
            VoiceRecorderSnapshot(
                phase = VoiceRecorderPhase.ERROR,
                errorMessage = t.localizedMessage ?: "Unable to start microphone recording."
            )
        }
    }

    fun pauseRecording(): VoiceRecorderSnapshot {
        val r = recorder ?: return snapshot()
        if (phase != VoiceRecorderPhase.RECORDING) return snapshot()
        return runCatching {
            r.pause()
            accumulatedMs += (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
            phase = VoiceRecorderPhase.PAUSED
            snapshot()
        }.getOrElse { err ->
            VoiceRecorderSnapshot(
                phase = VoiceRecorderPhase.ERROR,
                elapsedMs = accumulatedMs,
                errorMessage = err.localizedMessage ?: "Unable to pause recording."
            )
        }
    }

    fun resumeRecording(): VoiceRecorderSnapshot {
        val r = recorder ?: return snapshot()
        if (phase != VoiceRecorderPhase.PAUSED) return snapshot()
        return runCatching {
            r.resume()
            segmentStartMs = System.currentTimeMillis()
            phase = VoiceRecorderPhase.RECORDING
            snapshot()
        }.getOrElse { err ->
            VoiceRecorderSnapshot(
                phase = VoiceRecorderPhase.ERROR,
                elapsedMs = accumulatedMs,
                errorMessage = err.localizedMessage ?: "Unable to resume recording."
            )
        }
    }

    fun stopRecording(): VoiceRecorderSnapshot {
        val r = recorder
        val file = outputFile
        if (r == null || file == null) {
            phase = VoiceRecorderPhase.IDLE
            return VoiceRecorderSnapshot()
        }
        val finalElapsed = if (phase == VoiceRecorderPhase.RECORDING) {
            accumulatedMs + (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
        } else {
            accumulatedMs
        }
        return try {
            runCatching { r.stop() }
            releaseRecorderOnly()
            accumulatedMs = finalElapsed
            if (!file.exists() || file.length() <= 0L) {
                phase = VoiceRecorderPhase.ERROR
                VoiceRecorderSnapshot(
                    phase = VoiceRecorderPhase.ERROR,
                    errorMessage = "Recording file is empty."
                )
            } else {
                phase = VoiceRecorderPhase.COMPLETED
                VoiceRecorderSnapshot(
                    phase = VoiceRecorderPhase.COMPLETED,
                    elapsedMs = finalElapsed.coerceAtLeast(250L),
                    liveAmplitude = 0f,
                    liveWaveform = waveformSamples.toList(),
                    currentFilePath = file.absolutePath
                )
            }
        } catch (t: Throwable) {
            releaseRecorderOnly()
            phase = VoiceRecorderPhase.ERROR
            VoiceRecorderSnapshot(
                phase = VoiceRecorderPhase.ERROR,
                errorMessage = t.localizedMessage ?: "Unable to finalize recording."
            )
        }
    }

    fun discardCurrent(): VoiceRecorderSnapshot {
        val prevFile = outputFile
        releaseRecorderOnly()
        runCatching { if (prevFile != null && prevFile.exists()) prevFile.delete() }
        outputFile = null
        accumulatedMs = 0L
        waveformSamples.clear()
        phase = VoiceRecorderPhase.IDLE
        return VoiceRecorderSnapshot()
    }

    fun pollSnapshot(): VoiceRecorderSnapshot {
        if (phase == VoiceRecorderPhase.RECORDING) {
            val rawAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
            val normAmp = (rawAmp / 32767f).coerceIn(0.03f, 1.0f)
            waveformSamples.add(normAmp)
            if (waveformSamples.size > 160) {
                waveformSamples.removeAt(0)
            }
        }
        return snapshot()
    }

    private fun snapshot(): VoiceRecorderSnapshot {
        val elapsed = when (phase) {
            VoiceRecorderPhase.RECORDING ->
                accumulatedMs + (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
            else -> accumulatedMs
        }
        return VoiceRecorderSnapshot(
            phase = phase,
            elapsedMs = elapsed,
            liveAmplitude = waveformSamples.lastOrNull() ?: 0f,
            liveWaveform = waveformSamples.toList(),
            currentFilePath = outputFile?.absolutePath.orEmpty()
        )
    }

    private fun releaseRecorderOnly() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }

    fun release() {
        releaseRecorderOnly()
    }
}
