package com.example.subtitle

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

data class ExtractedMediaAudio(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val wasExtractedFromVideo: Boolean
)

object SubtitleAudioExtractor {

    private val directAudioExts = setOf("mp3", "wav", "m4a", "aac", "ogg", "oga", "flac", "webm")

    suspend fun prepareAudioForTranscription(
        context: Context,
        sourceUri: Uri,
        maxUploadBytes: Long
    ): Result<ExtractedMediaAudio> = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "subtitle_stt_uploads").apply { mkdirs() }
            val displayName = resolveDisplayName(context, sourceUri)
            val mimeType = resolveMimeType(context, sourceUri, displayName)
            val ext = displayName.substringAfterLast('.', "").lowercase()

            // Fast path: directly copy lightweight audio files when within limit
            if ((mimeType.startsWith("audio/") || ext in directAudioExts) && !mimeType.startsWith("video/")) {
                val safeExt = ext.ifBlank { "m4a" }
                val dest = File(cacheDir, "stt_${UUID.randomUUID().toString().take(10)}.$safeExt")
                openSourceStream(context, sourceUri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Unable to read selected audio file.")

                val bytes = dest.length()
                if (bytes <= 0L) {
                    dest.delete()
                    error("Selected audio file is empty.")
                }
                if (bytes <= maxUploadBytes) {
                    return@runCatching ExtractedMediaAudio(
                        file = dest,
                        displayName = displayName,
                        mimeType = mimeType,
                        sizeBytes = bytes,
                        wasExtractedFromVideo = false
                    )
                }
                dest.delete()
                error("Audio file (${formatMb(bytes)}) exceeds backend limit (${formatMb(maxUploadBytes)}).")
            }

            // Video path: extract compressed audio track into M4A before uploading
            val extractedFile = File(cacheDir, "stt_track_${UUID.randomUUID().toString().take(10)}.m4a")
            val extractor = MediaExtractor()
            try {
                if (sourceUri.scheme == "file" || sourceUri.scheme == null) {
                    extractor.setDataSource(sourceUri.path ?: sourceUri.toString())
                } else {
                    extractor.setDataSource(context, sourceUri, null)
                }

                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val trackMime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (trackMime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = fmt
                        break
                    }
                }

                if (audioTrackIndex < 0 || audioFormat == null) {
                    // If extraction fails or video is silent, surface clear error rather than guessing
                    error("No audio track found in the selected video.")
                }

                val trackMime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                val muxableInMp4 = trackMime.contains("aac", true) ||
                    trackMime.contains("mp4a", true) ||
                    trackMime.contains("mpeg", true)

                if (muxableInMp4) {
                    extractor.selectTrack(audioTrackIndex)
                    val muxer = MediaMuxer(extractedFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                    var muxerStarted = false
                    try {
                        val outTrack = muxer.addTrack(audioFormat)
                        muxer.start()
                        muxerStarted = true
                        val maxInputSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(32 * 1024, 2 * 1024 * 1024)
                        } else {
                            256 * 1024
                        }
                        val buffer = ByteBuffer.allocate(maxInputSize)
                        val info = MediaCodec.BufferInfo()
                        while (true) {
                            coroutineContext.ensureActive()
                            info.offset = 0
                            val sampleSize = extractor.readSampleData(buffer, 0)
                            if (sampleSize < 0) break
                            info.size = sampleSize
                            info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                            @Suppress("WrongConstant")
                            info.flags = extractor.sampleFlags
                            muxer.writeSampleData(outTrack, buffer, info)
                            extractor.advance()
                        }
                    } finally {
                        if (muxerStarted) {
                            runCatching { muxer.stop() }
                        }
                        runCatching { muxer.release() }
                    }
                } else {
                    // Fallback: copy original container if audio codec isn't directly MP4-muxable (e.g., Opus in WebM)
                    extractedFile.delete()
                    val fallbackDest = File(cacheDir, "stt_raw_${UUID.randomUUID().toString().take(10)}.${ext.ifBlank { "mp4" }}")
                    openSourceStream(context, sourceUri)?.use { input ->
                        fallbackDest.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Unable to read selected video.")
                    val size = fallbackDest.length()
                    if (size <= 0L) {
                        fallbackDest.delete()
                        error("Selected media file is empty.")
                    }
                    if (size > maxUploadBytes) {
                        fallbackDest.delete()
                        error("Media (${formatMb(size)}) exceeds backend upload limit (${formatMb(maxUploadBytes)}).")
                    }
                    return@runCatching ExtractedMediaAudio(
                        file = fallbackDest,
                        displayName = fallbackDest.name,
                        mimeType = mimeType,
                        sizeBytes = size,
                        wasExtractedFromVideo = false
                    )
                }

                val size = extractedFile.length()
                if (size <= 0L) {
                    extractedFile.delete()
                    error("Extracted audio track is empty.")
                }
                if (size > maxUploadBytes) {
                    extractedFile.delete()
                    error("Extracted audio (${formatMb(size)}) exceeds upload limit (${formatMb(maxUploadBytes)}).")
                }
                val baseName = displayName.substringBeforeLast('.').ifBlank { "audio" }
                ExtractedMediaAudio(
                    file = extractedFile,
                    displayName = "${baseName}_audio.m4a",
                    mimeType = "audio/mp4",
                    sizeBytes = size,
                    wasExtractedFromVideo = true
                )
            } finally {
                runCatching { extractor.release() }
            }
        }
    }

    private fun openSourceStream(context: Context, uri: Uri) =
        if (uri.scheme == "file" || uri.scheme == null) {
            File(uri.path ?: uri.toString()).takeIf { it.exists() }?.inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) {
                                val found = cursor.getString(idx)
                                if (!found.isNullOrBlank()) return found
                            }
                        }
                    }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "media.m4a"
    }

    private fun resolveMimeType(context: Context, uri: Uri, displayName: String): String {
        val resolverType = if (uri.scheme == "content") {
            context.contentResolver.getType(uri)
        } else null
        if (!resolverType.isNullOrBlank()) return resolverType
        return when (displayName.substringAfterLast('.', "").lowercase()) {
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg", "oga" -> "audio/ogg"
            "flac" -> "audio/flac"
            "webm" -> "video/webm"
            else -> "video/mp4"
        }
    }

    private fun formatMb(bytes: Long): String = "%.1f MB".format(bytes / (1024f * 1024f))
}
