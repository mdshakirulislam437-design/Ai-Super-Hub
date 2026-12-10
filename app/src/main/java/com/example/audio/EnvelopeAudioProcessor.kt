package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Sample-accurate Media3 BaseAudioProcessor for exported MP4 rendering.
 * Applies:
 * - Track Volume * Clip Volume * Master Volume
 * - Linear Fade In & Fade Out ramps
 * - Ducking windows (smooth attack & release)
 * - Soft-knee anti-clipping limiter
 */
@UnstableApi
class EnvelopeAudioProcessor(
    private val clipStartTimelineMs: Long,
    private val clipEndTimelineMs: Long,
    private val clipVolume: Float,
    private val trackVolume: Float,
    private val masterVolume: Float,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
    private val duckingWindows: List<EnvelopeGainWindow>
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        processedFrames = 0L
    }

    override fun onReset() {
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val outputBuffer = replaceOutputBuffer(remaining)

        val bytesPerFrame = channels * 2
        val totalFramesInChunk = remaining / bytesPerFrame

        for (frame in 0 until totalFramesInChunk) {
            val timelineMs = clipStartTimelineMs + ((processedFrames * 1000L) / sampleRate)
            val gain = AudioEnvelopeCalculator.computeClipEnvelopeGain(
                timelinePositionMs = timelineMs,
                clipStartMs = clipStartTimelineMs,
                clipEndMs = clipEndTimelineMs,
                clipVolume = clipVolume,
                trackVolume = trackVolume,
                masterVolume = masterVolume,
                fadeInMs = fadeInMs,
                fadeOutMs = fadeOutMs,
                duckingWindows = duckingWindows,
                isMuted = false
            )

            for (ch in 0 until channels) {
                val sampleShort = inputBuffer.getShort()
                val scaled = (sampleShort.toFloat() / 32768f) * gain
                val limited = AudioEnvelopeCalculator.softLimitNormalized(scaled)
                val outShort = (limited * 32767f)
                    .roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                outputBuffer.putShort(outShort)
            }
            processedFrames++
        }

        // Preserve any trailing unaligned byte if ever encountered
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }
}
