package com.example.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.network.NetworkClientPool
import com.example.performance.PerformanceMonitor
import java.io.File
import java.io.FileOutputStream

/**
 * Part 27: Central media memory & disk cache optimizer.
 * - Configures a single shared Coil ImageLoader sharing NetworkClientPool's connection pool,
 *   bounded memory cache (18% heap), and bounded disk cache (48 MB in cacheDir).
 * - Decodes bitmaps with BitmapFactory inSampleSize pre-sampling to eliminate OOM spikes.
 * - Generates reusable JPEG thumbnails strictly inside cacheDir/media_thumbnails.
 */
object MediaOptimizationManager {
    private const val DISK_CACHE_MAX_BYTES = 48L * 1024L * 1024L
    const val THUMBNAIL_DIR_NAME = "media_thumbnails"
    const val IMAGE_DISK_CACHE_DIR_NAME = "image_disk_cache"

    @Volatile
    private var sharedImageLoader: ImageLoader? = null

    fun getImageLoader(context: Context): ImageLoader {
        sharedImageLoader?.let { return it }
        return synchronized(this) {
            sharedImageLoader ?: buildImageLoader(context.applicationContext).also {
                sharedImageLoader = it
            }
        }
    }

    fun installGlobalImageLoader(context: Context) {
        val loader = getImageLoader(context)
        runCatching { Coil.setImageLoader(loader) }
    }

    private fun buildImageLoader(appContext: Context): ImageLoader {
        val cacheDir = File(appContext.cacheDir, IMAGE_DISK_CACHE_DIR_NAME).apply { mkdirs() }
        return ImageLoader.Builder(appContext)
            .okHttpClient { NetworkClientPool.getBaseClient(appContext) }
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.18)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir)
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(true)
            .build()
    }

    fun calculateInSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
        var inSampleSize = 1
        if (srcHeight > reqHeight || srcWidth > reqWidth) {
            val halfHeight = srcHeight / 2
            val halfWidth = srcWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    fun decodeSampledBitmap(
        bytes: ByteArray,
        maxDimensionPx: Int = 1536,
        preferredConfig: Bitmap.Config = Bitmap.Config.ARGB_8888
    ): Bitmap? {
        if (bytes.isEmpty()) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
        val sampleSize = calculateInSampleSize(
            srcWidth = boundsOpts.outWidth,
            srcHeight = boundsOpts.outHeight,
            reqWidth = maxDimensionPx,
            reqHeight = maxDimensionPx
        )
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = preferredConfig
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    fun decodeSampledBitmapFromFile(
        file: File,
        maxDimensionPx: Int = 512,
        preferredConfig: Bitmap.Config = Bitmap.Config.RGB_565
    ): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return BitmapFactory.decodeFile(file.absolutePath)
        }
        val sampleSize = calculateInSampleSize(
            srcWidth = boundsOpts.outWidth,
            srcHeight = boundsOpts.outHeight,
            reqWidth = maxDimensionPx,
            reqHeight = maxDimensionPx
        )
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = preferredConfig
        }
        return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }

    /**
     * Returns an existing or newly compressed JPEG thumbnail inside temp cacheDir/media_thumbnails.
     * Falls back to sourceFile if decoding fails. Never touches persistent filesDir media.
     */
    fun getOrCreateJpegThumbnail(
        context: Context,
        sourceFile: File,
        maxDimensionPx: Int = 360,
        quality: Int = 80
    ): File {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return sourceFile
        val thumbDir = File(context.applicationContext.cacheDir, THUMBNAIL_DIR_NAME).apply { mkdirs() }
        val cacheKey = "${sourceFile.absolutePath.hashCode()}_${sourceFile.length()}_$maxDimensionPx"
        val thumbFile = File(thumbDir, "thumb_${cacheKey}.jpg")
        if (thumbFile.exists() && thumbFile.length() > 0L && thumbFile.lastModified() >= sourceFile.lastModified()) {
            PerformanceMonitor.recordThumbnailCacheHit()
            return thumbFile
        }

        val sampled = decodeSampledBitmapFromFile(sourceFile, maxDimensionPx = maxDimensionPx)
            ?: return sourceFile
        val maxDim = maxOf(sampled.width, sampled.height)
        val scaled = if (maxDim > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / maxDim.toFloat()
            Bitmap.createScaledBitmap(
                sampled,
                (sampled.width * ratio).toInt().coerceAtLeast(1),
                (sampled.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            sampled
        }

        return runCatching {
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(45, 95), out)
            }
            if (scaled !== sampled) scaled.recycle()
            sampled.recycle()
            if (thumbFile.exists() && thumbFile.length() > 0L) thumbFile else sourceFile
        }.getOrElse {
            sourceFile
        }
    }

    fun buildThumbnailRequest(
        context: Context,
        model: Any?,
        targetSizePx: Int = 360
    ): ImageRequest {
        return ImageRequest.Builder(context)
            .data(model)
            .size(targetSizePx.coerceAtLeast(64))
            .crossfade(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }
}
