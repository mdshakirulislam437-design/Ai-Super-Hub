package com.example.files

import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import java.io.File

@JsonClass(generateAdapter = true)
data class StoredFileSummaryRecord(
    val id: String,
    val userId: String,
    val fileName: String,
    val displayLabel: String,
    val extension: String,
    val categoryWire: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String,
    val extractionStatusWire: String,
    val extractionNote: String,
    val headings: List<String> = emptyList(),
    val pageCount: Int = 0,
    val slideCount: Int = 0,
    val sheetNames: List<String> = emptyList(),
    val embeddedMediaNames: List<String> = emptyList(),
    val uploadedAtMillis: Long = System.currentTimeMillis(),
    val remoteFileId: String? = null
)

@JsonClass(generateAdapter = true)
data class FileAnalysisStorePayload(
    val files: List<StoredFileSummaryRecord> = emptyList(),
    val history: List<FileAnalysisRecord> = emptyList()
)

class FileAnalysisRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val adapter = ChatApiFactory.moshi.adapter(FileAnalysisStorePayload::class.java)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun storeFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "file_analysis_store_${sanitizedUid(userId)}.json")
    }

    private fun readLocked(userId: String): FileAnalysisStorePayload {
        if (userId.isBlank()) return FileAnalysisStorePayload()
        val f = storeFile(userId)
        if (!f.exists()) return FileAnalysisStorePayload()
        return runCatching { adapter.fromJson(f.readText()) }.getOrNull() ?: FileAnalysisStorePayload()
    }

    private fun writeLocked(userId: String, payload: FileAnalysisStorePayload) {
        if (userId.isBlank()) return
        storeFile(userId).writeText(adapter.toJson(payload))
    }

    fun listFiles(userId: String): List<AnalyzedFileItem> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readLocked(userId).files
                .filter { it.userId == userId }
                .sortedByDescending { it.uploadedAtMillis }
                .map { rec ->
                    val cat = FileCategory.entries.firstOrNull { it.wireId == rec.categoryWire } ?: FileCategory.DOCUMENT
                    val status = FileExtractionStatus.entries.firstOrNull { it.wireId == rec.extractionStatusWire }
                        ?: FileExtractionStatus.PARTIAL
                    val reParsedSheets = emptyList<SpreadsheetSheet>()
                    AnalyzedFileItem(
                        id = rec.id,
                        userId = rec.userId,
                        fileName = rec.fileName,
                        displayLabel = rec.displayLabel,
                        extension = rec.extension,
                        category = cat,
                        mimeType = rec.mimeType,
                        sizeBytes = rec.sizeBytes,
                        extractedText = rec.extractedText,
                        extractionStatus = status,
                        extractionNote = rec.extractionNote,
                        headings = rec.headings,
                        pageCount = rec.pageCount,
                        slides = emptyList(),
                        embeddedMediaNames = rec.embeddedMediaNames,
                        sheets = reParsedSheets,
                        uploadedAtMillis = rec.uploadedAtMillis,
                        remoteFileId = rec.remoteFileId
                    )
                }
        }
    }

    fun saveFile(userId: String, item: AnalyzedFileItem): Result<AnalyzedFileItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (item.userId.isNotBlank() && item.userId != userId) {
            return Result.failure(SecurityException("Access denied: file belongs to another user."))
        }
        val owned = item.copy(userId = userId)
        val record = StoredFileSummaryRecord(
            id = owned.id,
            userId = userId,
            fileName = owned.fileName,
            displayLabel = owned.displayLabel,
            extension = owned.extension,
            categoryWire = owned.category.wireId,
            mimeType = owned.mimeType,
            sizeBytes = owned.sizeBytes,
            extractedText = owned.extractedText.take(FileAnalysisDomainHelpers.MAX_EXTRACTED_CHARS),
            extractionStatusWire = owned.extractionStatus.wireId,
            extractionNote = owned.extractionNote,
            headings = owned.headings,
            pageCount = maxOf(owned.pageCount, owned.pdfPages.size),
            slideCount = owned.slides.size,
            sheetNames = owned.sheets.map { it.name },
            embeddedMediaNames = owned.embeddedMediaNames,
            uploadedAtMillis = owned.uploadedAtMillis,
            remoteFileId = owned.remoteFileId
        )
        synchronized(lock) {
            val payload = readLocked(userId)
            val next = payload.files.filterNot { it.id == record.id }.toMutableList()
            next.add(0, record)
            writeLocked(userId, payload.copy(files = next.take(50)))
        }
        return Result.success(owned)
    }

    fun renameFile(userId: String, fileId: String, newLabel: String): Result<String> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        val clean = newLabel.trim().take(140)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Display label cannot be empty."))
        synchronized(lock) {
            val payload = readLocked(userId)
            val target = payload.files.firstOrNull { it.id == fileId }
                ?: return Result.failure(NoSuchElementException("File not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: file belongs to another user."))
            }
            val updated = payload.files.map {
                if (it.id == fileId) it.copy(displayLabel = clean) else it
            }
            writeLocked(userId, payload.copy(files = updated))
        }
        return Result.success(clean)
    }

    fun deleteFile(userId: String, fileId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readLocked(userId)
            val target = payload.files.firstOrNull { it.id == fileId }
                ?: return Result.failure(NoSuchElementException("File not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: file belongs to another user."))
            }
            writeLocked(userId, payload.copy(files = payload.files.filterNot { it.id == fileId }))
        }
        return Result.success(Unit)
    }

    fun storageUsedBytes(userId: String): Long {
        if (userId.isBlank()) return 0L
        synchronized(lock) {
            return readLocked(userId).files.filter { it.userId == userId }.sumOf { it.sizeBytes }
        }
    }

    fun listHistory(userId: String): List<FileAnalysisRecord> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readLocked(userId).history
                .filter { it.userId == userId }
                .sortedByDescending { it.createdAtMillis }
        }
    }

    fun saveHistory(userId: String, record: FileAnalysisRecord): Result<FileAnalysisRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (record.userId.isNotBlank() && record.userId != userId) {
            return Result.failure(SecurityException("Access denied: analysis belongs to another user."))
        }
        val owned = record.copy(userId = userId)
        synchronized(lock) {
            val payload = readLocked(userId)
            val next = payload.history.filterNot { it.id == owned.id }.toMutableList()
            next.add(0, owned)
            writeLocked(userId, payload.copy(history = next.take(120)))
        }
        return Result.success(owned)
    }

    fun toggleSavedHistory(userId: String, historyId: String): Result<FileAnalysisRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readLocked(userId)
            val target = payload.history.firstOrNull { it.id == historyId }
                ?: return Result.failure(NoSuchElementException("Analysis entry not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: entry belongs to another user."))
            }
            val updated = target.copy(isSaved = !target.isSaved)
            writeLocked(
                userId,
                payload.copy(history = payload.history.map { if (it.id == historyId) updated else it })
            )
            return Result.success(updated)
        }
    }

    fun deleteHistory(userId: String, historyId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readLocked(userId)
            val target = payload.history.firstOrNull { it.id == historyId }
                ?: return Result.failure(NoSuchElementException("Analysis entry not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: entry belongs to another user."))
            }
            writeLocked(userId, payload.copy(history = payload.history.filterNot { it.id == historyId }))
        }
        return Result.success(Unit)
    }

    fun clearForUser(userId: String) {
        if (userId.isBlank()) return
        synchronized(lock) {
            runCatching { storeFile(userId).delete() }
        }
    }
}
