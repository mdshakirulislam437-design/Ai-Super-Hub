package com.example.performance

import android.content.Context
import java.io.File

data class TempCacheSummary(
    val totalBytes: Long,
    val fileCount: Int,
    val protectedDirectoriesPreserved: Boolean = true
)

data class CacheCleanupReport(
    val deletedFileCount: Int,
    val reclaimedBytes: Long,
    val remainingBytes: Long,
    val protectedDirectoriesPreserved: Boolean = true
)

/**
 * Safe temporary cache maintenance for AI Super Hub.
 * Strictly operates ONLY on allowlisted temporary subdirectories inside Context.cacheDir.
 * NEVER touches Context.filesDir, Room databases, DataStore preferences, SharedPreferences, or user media.
 */
object SafeCacheCleanupManager {
    val ALLOWLISTED_CACHE_SUBDIRS = setOf(
        "http_cache",
        "image_disk_cache",
        "media_thumbnails",
        "coil_cache",
        "temp_exports",
        "temp_uploads"
    )

    const val DEFAULT_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L // 7 days
    const val DEFAULT_MAX_TOTAL_BYTES = 75L * 1024L * 1024L // 75 MB

    fun measureTempCache(cacheDir: File?): TempCacheSummary {
        if (cacheDir == null || !cacheDir.exists()) {
            return TempCacheSummary(totalBytes = 0L, fileCount = 0)
        }
        val files = collectAllowlistedFiles(cacheDir)
        var bytes = 0L
        files.forEach { f ->
            if (f.isFile) bytes += f.length().coerceAtLeast(0L)
        }
        return TempCacheSummary(totalBytes = bytes, fileCount = files.size)
    }

    fun pruneIfNeeded(
        context: Context,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
        maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
        nowMs: Long = System.currentTimeMillis()
    ): CacheCleanupReport {
        return pruneCacheDir(
            cacheDir = context.applicationContext.cacheDir,
            maxAgeMs = maxAgeMs,
            maxTotalBytes = maxTotalBytes,
            nowMs = nowMs
        )
    }

    fun pruneCacheDir(
        cacheDir: File?,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
        maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
        nowMs: Long = System.currentTimeMillis()
    ): CacheCleanupReport {
        if (cacheDir == null || !cacheDir.exists()) {
            return CacheCleanupReport(0, 0L, 0L)
        }
        val candidates = collectAllowlistedFiles(cacheDir).toMutableList()
        var deletedCount = 0
        var reclaimedBytes = 0L

        // Pass 1: Remove expired temporary cache entries older than TTL
        val remaining = mutableListOf<File>()
        for (file in candidates) {
            val age = (nowMs - file.lastModified()).coerceAtLeast(0L)
            if (age > maxAgeMs && file.exists()) {
                val len = file.length().coerceAtLeast(0L)
                if (file.delete()) {
                    deletedCount += 1
                    reclaimedBytes += len
                } else {
                    remaining.add(file)
                }
            } else {
                remaining.add(file)
            }
        }

        // Pass 2: Enforce total bounded size (oldest LRU deleted first)
        var totalRemainingBytes = remaining.sumOf { if (it.exists()) it.length().coerceAtLeast(0L) else 0L }
        if (totalRemainingBytes > maxTotalBytes) {
            val sortedOldestFirst = remaining.sortedBy { it.lastModified() }
            for (file in sortedOldestFirst) {
                if (totalRemainingBytes <= maxTotalBytes) break
                val len = file.length().coerceAtLeast(0L)
                if (file.exists() && file.delete()) {
                    deletedCount += 1
                    reclaimedBytes += len
                    totalRemainingBytes = (totalRemainingBytes - len).coerceAtLeast(0L)
                }
            }
        }

        return CacheCleanupReport(
            deletedFileCount = deletedCount,
            reclaimedBytes = reclaimedBytes,
            remainingBytes = totalRemainingBytes
        )
    }

    fun clearTemporaryCachesNow(context: Context): CacheCleanupReport {
        return clearCacheDirNow(context.applicationContext.cacheDir)
    }

    fun clearCacheDirNow(cacheDir: File?): CacheCleanupReport {
        if (cacheDir == null || !cacheDir.exists()) {
            return CacheCleanupReport(0, 0L, 0L)
        }
        val files = collectAllowlistedFiles(cacheDir)
        var deletedCount = 0
        var reclaimedBytes = 0L
        for (file in files) {
            val len = file.length().coerceAtLeast(0L)
            if (file.exists() && file.delete()) {
                deletedCount += 1
                reclaimedBytes += len
            }
        }
        val remainingBytes = measureTempCache(cacheDir).totalBytes
        return CacheCleanupReport(
            deletedFileCount = deletedCount,
            reclaimedBytes = reclaimedBytes,
            remainingBytes = remainingBytes
        )
    }

    fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        return when {
            b >= 1024L * 1024L -> String.format("%.1f MB", b / (1024.0 * 1024.0))
            b >= 1024L -> "${b / 1024L} KB"
            else -> "$b B"
        }
    }

    private fun collectAllowlistedFiles(cacheDir: File): List<File> {
        val results = mutableListOf<File>()
        ALLOWLISTED_CACHE_SUBDIRS.forEach { dirName ->
            val sub = File(cacheDir, dirName)
            if (sub.exists() && sub.isDirectory) {
                sub.walkBottomUp().filter { it.isFile }.forEach { results.add(it) }
            }
        }
        cacheDir.listFiles()?.forEach { child ->
            if (child.isFile && child.name.endsWith(".tmp", ignoreCase = true)) {
                results.add(child)
            }
        }
        return results
    }
}
