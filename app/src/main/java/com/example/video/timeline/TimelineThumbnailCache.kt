package com.example.video.timeline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class TimelineThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    suspend fun getThumbnail(
        context: Context,
        sourceUri: String,
        clipType: TimelineClipType,
        timeMs: Long = 0L
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (sourceUri.isBlank() || sourceUri.startsWith("generation://")) return@withContext null
        val bucketMs = (timeMs / 1000L) * 1000L
        val key = "${clipType.wireId}|$sourceUri|$bucketMs"
        cache.get(key)?.let { return@withContext it }

        val decoded = when {
            clipType == TimelineClipType.IMAGE || clipType == TimelineClipType.LOGO ->
                loadImageThumbnail(context, sourceUri)
            clipType == TimelineClipType.VIDEO || clipType == TimelineClipType.VIDEO_OVERLAY ->
                loadVideoFrameThumbnail(context, sourceUri, bucketMs)
            else -> null
        }
        if (decoded != null) {
            cache.put(key, decoded)
        }
        decoded
    }

    fun clear() {
        cache.evictAll()
    }

    private fun loadImageThumbnail(context: Context, sourceUri: String): Bitmap? = runCatching {
        val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openUriStream(context, sourceUri)?.use { BitmapFactory.decodeStream(it, null, optsBounds) }
        val reqWidth = 160
        val reqHeight = 96
        var inSampleSize = 1
        val (w, h) = optsBounds.outWidth to optsBounds.outHeight
        if (w > reqWidth || h > reqHeight) {
            val halfW = w / 2
            val halfH = h / 2
            while ((halfW / inSampleSize) >= reqWidth && (halfH / inSampleSize) >= reqHeight) {
                inSampleSize *= 2
            }
        }
        val optsDecode = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        openUriStream(context, sourceUri)?.use { BitmapFactory.decodeStream(it, null, optsDecode) }
    }.getOrNull()

    private fun loadVideoFrameThumbnail(context: Context, sourceUri: String, timeMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(sourceUri)
            if (uri.scheme == null || uri.scheme == "file") {
                val path = uri.path ?: sourceUri
                if (!File(path).exists()) return null
                retriever.setDataSource(path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val raw = retriever.getFrameAtTime(
                (timeMs.coerceAtLeast(0L)) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: return null
            val targetW = 160
            val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW)
                .toInt()
                .coerceIn(48, 180)
            val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
            if (scaled != raw) raw.recycle()
            scaled
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun openUriStream(context: Context, sourceUri: String) = runCatching {
        val uri = Uri.parse(sourceUri)
        if (uri.scheme == null || uri.scheme == "file") {
            val f = File(uri.path ?: sourceUri)
            if (f.exists()) f.inputStream() else null
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }.getOrNull()
}
