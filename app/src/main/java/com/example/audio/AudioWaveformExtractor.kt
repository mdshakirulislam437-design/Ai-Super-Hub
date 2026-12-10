package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Extracts normalized waveform peak envelopes (0.05f..1.0f) safely on Dispatchers.IO
 * without blocking the main thread, backed by a bounded LruCache.
 */
class AudioWaveformExtractor {

    private val cache = LruCache<String, List<Float>>(80)

    fun getCached(sourceUri: String, bucketCount: Int): List<Float>? =
        cache.get("$sourceUri#$bucketCount")

    suspend fun extractWaveform(
        context: Context,
        sourceUri: String,
        bucketCount: Int = 64
    ): List<Float> = withContext(Dispatchers.IO) {
        val safeBuckets = bucketCount.coerceIn(16, 160)
        val cacheKey = "$sourceUri#$safeBuckets"
        cache.get(cacheKey)?.let { return@withContext it }

        val peaks = runCatching {
            val uri = parseUri(sourceUri)
            val filePath = if (uri.scheme == "file" || uri.scheme == null) {
                uri.path ?: sourceUri
            } else null

            if (filePath != null && filePath.endsWith(".wav", ignoreCase = true)) {
                extractFromWavFile(File(filePath), safeBuckets)
            } else {
                extractWithMediaCodec(context, uri, safeBuckets)
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: defaultPlaceholderPeaks(safeBuckets)

        val normalized = normalizePeaks(peaks)
        cache.put(cacheKey, normalized)
        normalized
    }

    fun normalizePeaks(raw: List<Float>): List<Float> {
        if (raw.isEmpty()) return emptyList()
        val maxVal = raw.maxOrNull()?.coerceAtLeast(0.001f) ?: 1f
        return raw.map { v -> (v / maxVal).coerceIn(0.06f, 1.0f) }
    }

    private fun extractFromWavFile(file: File, bucketCount: Int): List<Float>? {
        if (!file.exists() || file.length() <= 44L) return null
        return RandomAccessFile(file, "r").use { raf ->
            val dataBytes = (raf.length() - 44L).coerceAtLeast(2L)
            val totalSamples = dataBytes / 2L
            val samplesPerBucket = (totalSamples / bucketCount).coerceAtLeast(1L)
            val stride = (samplesPerBucket / 24L).coerceAtLeast(1L)
            val result = ArrayList<Float>(bucketCount)
            val sampleBuf = ByteArray(2)
            for (b in 0 until bucketCount) {
                val startSample = b * samplesPerBucket
                var peak = 0f
                var s = 0L
                while (s < samplesPerBucket && startSample + s < totalSamples) {
                    val pos = 44L + (startSample + s) * 2L
                    if (pos + 2L <= raf.length()) {
                        raf.seek(pos)
                        if (raf.read(sampleBuf) == 2) {
                            val valShort = ByteBuffer.wrap(sampleBuf).order(ByteOrder.LITTLE_ENDIAN).short
                            val norm = abs(valShort.toInt()) / 32768f
                            if (norm > peak) peak = norm
                        }
                    }
                    s += stride
                }
                result.add(peak)
            }
            result
        }
    }

    private fun extractWithMediaCodec(context: Context, uri: Uri, bucketCount: Int): List<Float>? {
        val extractor = MediaExtractor()
        return try {
            if (uri.scheme == "file") {
                extractor.setDataSource(uri.path ?: return null)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null
            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(250_000L)
            } else 5_000_000L

            val codec = MediaCodec.createDecoderByType(mime)
            val bins = FloatArray(bucketCount)
            var codecStarted = false
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                codecStarted = true
                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                var iterations = 0
                val maxIterations = 900

                while (!sawOutputEos && iterations < maxIterations) {
                    iterations++
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)
                            val sampleSize = if (buf != null) extractor.readSampleData(buf, 0) else -1
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val bucketIdx = (((info.presentationTimeUs.coerceAtLeast(0L).toDouble() / durationUs) * bucketCount).toInt())
                                .coerceIn(0, bucketCount - 1)
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            var sumSq = 0.0
                            var count = 0
                            val step = (shortBuf.remaining() / 24).coerceAtLeast(1)
                            var p = 0
                            while (p < shortBuf.remaining()) {
                                val s = shortBuf.get(p) / 32768.0
                                sumSq += s * s
                                count++
                                p += step
                            }
                            if (count > 0) {
                                val rms = sqrt(sumSq / count).toFloat()
                                if (rms > bins[bucketIdx]) bins[bucketIdx] = rms
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            } finally {
                if (codecStarted) runCatching { codec.stop() }
                runCatching { codec.release() }
            }
            bins.toList()
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun defaultPlaceholderPeaks(count: Int): List<Float> =
        List(count) { idx ->
            val phase = (idx % 8) / 8f
            (0.22f + 0.52f * kotlin.math.sin(phase * Math.PI).toFloat()).coerceIn(0.12f, 0.85f)
        }

    private fun parseUri(raw: String): Uri {
        val parsed = Uri.parse(raw)
        return if (parsed.scheme == null) Uri.fromFile(File(raw)) else parsed
    }

    fun clearCache() {
        cache.evictAll()
    }
}
