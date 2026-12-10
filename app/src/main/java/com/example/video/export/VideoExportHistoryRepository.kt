package com.example.video.export

import android.content.Context
import com.example.network.ChatApiFactory
import com.example.video.VideoStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class DeleteExportHistoryOutcome(
    val snapshot: ExportHistoryStorageSnapshot,
    val deletedMp4File: Boolean,
    val deletedCompanionSrtFile: Boolean
)

class VideoExportHistoryRepository(
    private val baseDirProvider: () -> File
) {
    constructor(context: Context) : this({ context.filesDir })

    private val snapshotAdapter = ChatApiFactory.moshi.adapter(ExportHistoryStorageSnapshot::class.java)

    private fun storageFileForUser(userId: String): File {
        val dir = File(baseDirProvider(), "video_export").apply { mkdirs() }
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "default" }
        return File(dir, "history_${safeUid}.json")
    }

    suspend fun loadSnapshot(userId: String): ExportHistoryStorageSnapshot = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext ExportHistoryStorageSnapshot()
        val file = storageFileForUser(userId)
        val raw = runCatching {
            if (file.exists()) file.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")
        val parsed = if (raw.isNotBlank()) {
            runCatching { snapshotAdapter.fromJson(raw) }.getOrNull()
        } else {
            null
        }
        val base = parsed ?: ExportHistoryStorageSnapshot(userId = userId)
        val reconciledEntries = base.entries.map { entry ->
            if (entry.status == ExportRecordStatus.VERIFIED.wireId && entry.localFilePath.isNotBlank()) {
                val f = File(entry.localFilePath)
                if (!f.exists() || f.length() <= 0L) {
                    entry.copy(status = ExportRecordStatus.FILE_MISSING.wireId)
                } else entry
            } else entry
        }
        base.copy(userId = userId, entries = reconciledEntries)
    }

    suspend fun saveSnapshot(snapshot: ExportHistoryStorageSnapshot): Boolean = withContext(Dispatchers.IO) {
        if (snapshot.userId.isBlank()) return@withContext false
        runCatching {
            val file = storageFileForUser(snapshot.userId)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(snapshotAdapter.toJson(snapshot), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
            true
        }.getOrDefault(false)
    }

    suspend fun recordEntry(
        userId: String,
        entry: ExportHistoryEntry
    ): ExportHistoryStorageSnapshot {
        val current = loadSnapshot(userId)
        val updated = current.copy(
            userId = userId,
            entries = (listOf(entry) + current.entries.filterNot { it.exportId == entry.exportId }).take(80),
            updatedAt = System.currentTimeMillis()
        )
        saveSnapshot(updated)
        return updated
    }

    suspend fun updateMediaStoreInfo(
        userId: String,
        exportId: String,
        mediaStoreUriString: String,
        galleryDisplayPath: String
    ): ExportHistoryStorageSnapshot {
        val current = loadSnapshot(userId)
        val nextEntries = current.entries.map { entry ->
            if (entry.exportId == exportId) {
                entry.copy(
                    mediaStoreUriString = mediaStoreUriString,
                    galleryDisplayPath = galleryDisplayPath
                )
            } else entry
        }
        val updated = current.copy(entries = nextEntries, updatedAt = System.currentTimeMillis())
        saveSnapshot(updated)
        return updated
    }

    suspend fun deleteEntry(
        userId: String,
        exportId: String,
        deleteExportFiles: Boolean
    ): DeleteExportHistoryOutcome = withContext(Dispatchers.IO) {
        val current = loadSnapshot(userId)
        val target = current.entries.firstOrNull { it.exportId == exportId }
        var deletedMp4 = false
        var deletedSrt = false

        if (deleteExportFiles && target != null) {
            val baseDir = baseDirProvider()
            if (VideoStorageHelper.isSafeDeletableExportPath(baseDir, target.localFilePath)) {
                deletedMp4 = runCatching {
                    val f = File(target.localFilePath)
                    f.exists() && f.delete()
                }.getOrDefault(false)
            }
            val srtPath = target.companionSrtPath
            if (!srtPath.isNullOrBlank() && VideoStorageHelper.isSafeDeletableExportPath(baseDir, srtPath)) {
                deletedSrt = runCatching {
                    val f = File(srtPath)
                    f.exists() && f.delete()
                }.getOrDefault(false)
            }
        }

        val updated = current.copy(
            entries = current.entries.filterNot { it.exportId == exportId },
            updatedAt = System.currentTimeMillis()
        )
        saveSnapshot(updated)
        DeleteExportHistoryOutcome(
            snapshot = updated,
            deletedMp4File = deletedMp4,
            deletedCompanionSrtFile = deletedSrt
        )
    }
}
