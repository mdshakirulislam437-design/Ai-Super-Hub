package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Combines generated WAV/MP3/M4A voice segments with explicit pause gaps into a single WAV track,
 * and synthesizes clearly labeled Demo Mode cadence preview WAV files when cloud TTS is unavailable.
 */
object WavAudioCombiner {

    private const val TARGET_SAMPLE_RATE = 24_000

    /**
     * Synthesizes a smooth Demo Mode cadence tone WAV strictly for local preview/timeline sync testing
     * when no cloud TTS backend is connected. UI must always badge this output as Demo Mode.
     */
    suspend fun generateDemoVoiceCadenceWav(
        outFile: File,
        text: String,
        languageCode: String,
        speed: Float,
        pitch: Float,
        style: VoiceStyleCategory
    ): Long = withContext(Dispatchers.IO) {
        val wordCount = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size.coerceAtLeast(1)
        val rawMs = ((wordCount / 2.2) * 1000.0 / speed.coerceIn(0.5f, 2.0f)).roundToInt()
        val durationMs = rawMs.coerceIn(1200, 12_000).toLong()
        val totalSamples = ((durationMs / 1000.0) * TARGET_SAMPLE_RATE).roundToInt().coerceAtLeast(12_000)

        val baseFreq = when (style) {
            VoiceStyleCategory.DOCUMENTARY, VoiceStyleCategory.NEWS -> 148.0
            VoiceStyleCategory.CALM, VoiceStyleCategory.EDUCATIONAL -> 178.0
            VoiceStyleCategory.ENERGETIC -> 235.0
            VoiceStyleCategory.STORYTELLING -> 196.0
            else -> 208.0
        } * pitch.coerceIn(0.65f, 1.5f) * when (languageCode.lowercase()) {
            "bn", "hi" -> 1.04
            "ar", "ur", "fa" -> 0.96
            else -> 1.0
        }

        val samples = ShortArray(totalSamples)
        val syllableHz = 3.2 * speed.coerceIn(0.5f, 2.0f)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / TARGET_SAMPLE_RATE
            val fadeIn = (t / 0.08).coerceIn(0.0, 1.0)
            val fadeOut = (((durationMs / 1000.0) - t) / 0.12).coerceIn(0.0, 1.0)
            val syllableEnv = 0.35 + 0.65 * abs(sin(PI * syllableHz * t))
            val inton = 1.0 + 0.06 * sin(2.0 * PI * 0.7 * t)
            val fundamental = sin(2.0 * PI * baseFreq * inton * t)
            val harmonic2 = 0.42 * sin(2.0 * PI * baseFreq * 2.0 * inton * t)
            val harmonic3 = 0.18 * sin(2.0 * PI * baseFreq * 3.0 * inton * t)
            val valNorm = (fundamental + harmonic2 + harmonic3) * 0.18 * syllableEnv * fadeIn * fadeOut
            samples[i] = (valNorm.coerceIn(-0.92, 0.92) * 32767.0).roundToInt().toShort()
        }

        writeMonoPcmWav(outFile, samples, TARGET_SAMPLE_RATE)
        durationMs
    }

    /**
     * Combines multiple local audio segment files (WAV, MP3, M4A, AAC) with silence pauses between them
     * into a unified 24kHz mono 16-bit PCM WAV file. Returns the real combined duration in ms.
     */
    suspend fun combineSegmentsToWav(
        context: Context,
        segments: List<Pair<File, Long>>,
        outputFile: File
    ): Long = withContext(Dispatchers.IO) {
        val pcmChunks = mutableListOf<ShortArray>()
        var totalSamples = 0L

        for ((file, pauseBeforeMs) in segments) {
            if (pauseBeforeMs > 0L) {
                val pauseSamples = ((pauseBeforeMs.coerceAtMost(10_000L) / 1000.0) * TARGET_SAMPLE_RATE).roundToInt()
                if (pauseSamples > 0) {
                    pcmChunks.add(ShortArray(pauseSamples))
                    totalSamples += pauseSamples
                }
            }
            if (!file.exists() || file.length() <= 44L) continue
            val decoded = decodeAudioFileToTargetMono(context, file, TARGET_SAMPLE_RATE)
            if (decoded.isNotEmpty()) {
                pcmChunks.add(decoded)
                totalSamples += decoded.size
            }
        }

        val combined = ShortArray(totalSamples.toInt().coerceAtLeast(1))
        var offset = 0
        for (chunk in pcmChunks) {
            System.arraycopy(chunk, 0, combined, offset, chunk.size)
            offset += chunk.size
        }

        writeMonoPcmWav(outputFile, combined, TARGET_SAMPLE_RATE)
        ((totalSamples * 1000.0) / TARGET_SAMPLE_RATE).roundToLong()
    }

    private fun Double.roundToLong(): Long = kotlin.math.round(this).toLong()

    private fun writeMonoPcmWav(outFile: File, samples: ShortArray, sampleRate: Int) {
        outFile.parentFile?.mkdirs()
        val dataBytes = samples.size * 2
        val byteBuf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        byteBuf.put("RIFF".toByteArray(Charsets.US_ASCII))
        byteBuf.putInt(36 + dataBytes)
        byteBuf.put("WAVE".toByteArray(Charsets.US_ASCII))
        byteBuf.put("fmt ".toByteArray(Charsets.US_ASCII))
        byteBuf.putInt(16)
        byteBuf.putShort(1) // PCM
        byteBuf.putShort(1) // Mono
        byteBuf.putInt(sampleRate)
        byteBuf.putInt(sampleRate * 2)
        byteBuf.putShort(2)
        byteBuf.putShort(16)
        byteBuf.put("data".toByteArray(Charsets.US_ASCII))
        byteBuf.putInt(dataBytes)
        for (s in samples) {
            byteBuf.putShort(s)
        }
        FileOutputStream(outFile).use { fos ->
            fos.write(byteBuf.array())
        }
    }

    private fun decodeAudioFileToTargetMono(
        context: Context,
        file: File,
        targetRate: Int
    ): ShortArray {
        if (file.extension.equals("wav", ignoreCase = true)) {
            readWavAsMono(file, targetRate)?.let { return it }
        }
        return decodeViaMediaCodecToMono(context, Uri.fromFile(file), targetRate) ?: ShortArray(0)
    }

    private fun readWavAsMono(file: File, targetRate: Int): ShortArray? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() <= 44L) return null
            val header = ByteArray(44)
            raf.readFully(header)
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            if (header[0].toInt().toChar() != 'R' || header[8].toInt().toChar() != 'W') return null
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val srcRate = bb.getInt(24).coerceAtLeast(8000)
            val dataSize = (raf.length() - 44L).toInt().coerceAtLeast(0)
            val raw = ByteArray(dataSize)
            raf.readFully(raw)
            val sb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val frameCount = sb.remaining() / channels
            val mono = ShortArray(frameCount)
            for (i in 0 until frameCount) {
                var sum = 0
                for (c in 0 until channels) {
                    sum += sb.get(i * channels + c).toInt()
                }
                mono[i] = (sum / channels).toShort()
            }
            resampleMono(mono, srcRate, targetRate)
        }
    }.getOrNull()

    private fun decodeViaMediaCodecToMono(
        context: Context,
        uri: Uri,
        targetRate: Int
    ): ShortArray? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var trackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                    trackIdx = i
                    format = f
                    break
                }
            }
            if (trackIdx < 0 || format == null) return null
            extractor.selectTrack(trackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else targetRate
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1

            val codec = MediaCodec.createDecoderByType(mime)
            val pcmBytes = ByteArrayOutputStream()
            var started = false
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                started = true
                val info = MediaCodec.BufferInfo()
                var eosIn = false
                var eosOut = false
                var guard = 0
                while (!eosOut && guard < 2500) {
                    guard++
                    if (!eosIn) {
                        val inIdx = codec.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)
                            val sampleSize = if (buf != null) extractor.readSampleData(buf, 0) else -1
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                eosIn = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(chunk)
                            pcmBytes.write(chunk)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            eosOut = true
                        }
                    }
                }
            } finally {
                if (started) runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            val raw = pcmBytes.toByteArray()
            if (raw.isEmpty()) return null
            val sb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val ch = channels.coerceAtLeast(1)
            val frames = sb.remaining() / ch
            val mono = ShortArray(frames)
            for (i in 0 until frames) {
                var sum = 0
                for (c in 0 until ch) {
                    sum += sb.get(i * ch + c).toInt()
                }
                mono[i] = (sum / ch).toShort()
            }
            resampleMono(mono, srcRate, targetRate)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun resampleMono(input: ShortArray, srcRate: Int, targetRate: Int): ShortArray {
        if (input.isEmpty() || srcRate == targetRate || srcRate <= 0) return input
        val outLen = ((input.size.toDouble() * targetRate) / srcRate).roundToInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = (input.size - 1).toDouble() / (outLen - 1).coerceAtLeast(1)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, input.size - 1)
            val idx1 = (idx0 + 1).coerceIn(0, input.size - 1)
            val frac = pos - idx0
            out[i] = (input[idx0] * (1.0 - frac) + input[idx1] * frac).roundToInt().toShort()
        }
        return out
    }
}
