package com.example.video.timeline

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed class MediaImportOutcome {
    data class Imported(
        val uriString: String,
        val displayName: String,
        val mimeType: String,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val clipType: TimelineClipType
    ) : MediaImportOutcome()

    data class Error(val message: String) : MediaImportOutcome()
}

object TimelineMediaImporter {
    private const val MAX_DIRECT_IMPORT_COPY_BYTES = 200L * 1024L * 1024L
    private const val MAX_ALLOWED_FILE_BYTES = 600L * 1024L * 1024L

    suspend fun inspectAndPrepareMedia(
        context: Context,
        uri: Uri,
        intendedType: TimelineClipType
    ): MediaImportOutcome = withContext(Dispatchers.IO) {
        try {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val resolver = context.contentResolver
            val detectedMime = resolver.getType(uri).orEmpty()
            var displayName = "Media"
            var fileSizeBytes = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            fileSizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }

            if (fileSizeBytes == 0L) {
                return@withContext MediaImportOutcome.Error("Selected file appears to be empty or corrupted.")
            }
            if (fileSizeBytes > MAX_ALLOWED_FILE_BYTES) {
                return@withContext MediaImportOutcome.Error(
                    "Selected file exceeds the 600 MB mobile editor limit."
                )
            }

            val resolvedType = resolveClipType(intendedType, detectedMime, displayName)
                ?: return@withContext MediaImportOutcome.Error("Unsupported media format ($detectedMime).")

            // Copy reasonable-size assets into private app storage so drafts remain valid after restarts
            val localUri = if (fileSizeBytes in 1L..MAX_DIRECT_IMPORT_COPY_BYTES || fileSizeBytes < 0L) {
                copyIntoEditorStorage(context, uri, displayName, resolvedType)
            } else null

            val finalUriString = localUri ?: uri.toString()

            return@withContext when {
                resolvedType == TimelineClipType.IMAGE || resolvedType == TimelineClipType.LOGO -> {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    openStream(context, finalUriString)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                        MediaImportOutcome.Error("Unable to decode image file. It may be corrupted.")
                    } else {
                        MediaImportOutcome.Imported(
                            uriString = finalUriString,
                            displayName = displayName,
                            mimeType = detectedMime.ifBlank { "image/png" },
                            durationMs = TimelineEngine.DEFAULT_STILL_DURATION_MS,
                            width = opts.outWidth,
                            height = opts.outHeight,
                            clipType = resolvedType
                        )
                    }
                }
                resolvedType == TimelineClipType.VIDEO || resolvedType == TimelineClipType.VIDEO_OVERLAY -> {
                    val meta = extractMediaMetadata(context, finalUriString)
                    if (meta.durationMs <= 0L) {
                        MediaImportOutcome.Error("Could not read video duration. File may be unsupported or corrupted.")
                    } else {
                        MediaImportOutcome.Imported(
                            uriString = finalUriString,
                            displayName = displayName,
                            mimeType = detectedMime.ifBlank { "video/mp4" },
                            durationMs = meta.durationMs,
                            width = meta.width,
                            height = meta.height,
                            clipType = resolvedType
                        )
                    }
                }
                else -> {
                    val meta = extractMediaMetadata(context, finalUriString)
                    if (meta.durationMs <= 0L) {
                        MediaImportOutcome.Error("Could not read audio file duration. File may be corrupted.")
                    } else {
                        MediaImportOutcome.Imported(
                            uriString = finalUriString,
                            displayName = displayName,
                            mimeType = detectedMime.ifBlank { "audio/mpeg" },
                            durationMs = meta.durationMs,
                            width = 0,
                            height = 0,
                            clipType = resolvedType
                        )
                    }
                }
            }
        } catch (sec: SecurityException) {
            MediaImportOutcome.Error("Permission denied to read the selected media file.")
        } catch (e: Throwable) {
            MediaImportOutcome.Error(e.message ?: "Failed to import selected media file.")
        }
    }

    fun isMediaAccessible(context: Context, sourceUri: String): Boolean {
        if (sourceUri.isBlank() || sourceUri.startsWith("generation://")) return false
        return runCatching {
            val uri = Uri.parse(sourceUri)
            if (uri.scheme == null || uri.scheme == "file") {
                val f = File(uri.path ?: sourceUri)
                f.exists() && f.length() > 0L
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }

    private fun resolveClipType(
        intended: TimelineClipType,
        mime: String,
        displayName: String
    ): TimelineClipType? {
        val m = mime.lowercase()
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return when {
            m.startsWith("video/") || ext in setOf("mp4", "mov", "mkv", "webm", "3gp") ->
                if (intended == TimelineClipType.VIDEO_OVERLAY) TimelineClipType.VIDEO_OVERLAY else TimelineClipType.VIDEO
            m.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp", "bmp") ->
                if (intended == TimelineClipType.LOGO) TimelineClipType.LOGO else TimelineClipType.IMAGE
            m.startsWith("audio/") || ext in setOf("mp3", "m4a", "wav", "aac", "ogg", "flac") ->
                when (intended) {
                    TimelineClipType.VOICEOVER -> TimelineClipType.VOICEOVER
                    TimelineClipType.SFX -> TimelineClipType.SFX
                    else -> TimelineClipType.AUDIO
                }
            mime.isBlank() -> intended
            else -> null
        }
    }

    private fun copyIntoEditorStorage(
        context: Context,
        uri: Uri,
        displayName: String,
        clipType: TimelineClipType
    ): String? = runCatching {
        val dir = File(context.filesDir, "video_studio/imported").apply { mkdirs() }
        val ext = displayName.substringAfterLast('.', "").take(8).ifBlank {
            when {
                clipType == TimelineClipType.IMAGE || clipType == TimelineClipType.LOGO -> "png"
                clipType.isAudioOnly -> "m4a"
                else -> "mp4"
            }
        }
        val dest = File(dir, "imp_${UUID.randomUUID().toString().replace("-", "").take(12)}.$ext")
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DIRECT_IMPORT_COPY_BYTES) {
                        dest.delete()
                        return null
                    }
                    out.write(buf, 0, read)
                }
            }
        } ?: return null
        if (!dest.exists() || dest.length() <= 0L) {
            dest.delete()
            return null
        }
        dest.absolutePath
    }.getOrNull()

    private fun openStream(context: Context, sourceUri: String) = runCatching {
        val uri = Uri.parse(sourceUri)
        if (uri.scheme == null || uri.scheme == "file") {
            File(uri.path ?: sourceUri).inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }.getOrNull()

    private data class MediaMeta(val durationMs: Long, val width: Int, val height: Int)

    private fun extractMediaMetadata(context: Context, sourceUri: String): MediaMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(sourceUri)
            if (uri.scheme == null || uri.scheme == "file") {
                retriever.setDataSource(uri.path ?: sourceUri)
            } else {
                retriever.setDataSource(context, uri)
            }
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            MediaMeta(dur, w, h)
        } catch (_: Throwable) {
            MediaMeta(0L, 0, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
