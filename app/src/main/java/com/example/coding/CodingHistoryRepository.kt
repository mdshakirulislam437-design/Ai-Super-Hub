package com.example.coding

import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import java.io.File

@JsonClass(generateAdapter = true)
data class CodingUserStorePayload(
    val history: List<CodingHistoryRecord> = emptyList(),
    val savedSnippets: List<SavedCodeSnippet> = emptyList()
)

class CodingHistoryRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val adapter = ChatApiFactory.moshi.adapter(CodingUserStorePayload::class.java)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun storeFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "coding_store_${sanitizedUid(userId)}.json")
    }

    private fun readPayloadLocked(userId: String): CodingUserStorePayload {
        if (userId.isBlank()) return CodingUserStorePayload()
        val file = storeFile(userId)
        if (!file.exists()) return CodingUserStorePayload()
        return runCatching { adapter.fromJson(file.readText()) }.getOrNull() ?: CodingUserStorePayload()
    }

    private fun writePayloadLocked(userId: String, payload: CodingUserStorePayload) {
        if (userId.isBlank()) return
        storeFile(userId).writeText(adapter.toJson(payload))
    }

    fun listHistory(userId: String): List<CodingHistoryRecord> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readPayloadLocked(userId).history
                .filter { it.userId == userId }
                .sortedByDescending { it.updatedAtMillis }
        }
    }

    fun saveHistory(userId: String, record: CodingHistoryRecord): Result<CodingHistoryRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (record.userId.isNotBlank() && record.userId != userId) {
            return Result.failure(SecurityException("Access denied: record belongs to another user."))
        }
        val owned = record.copy(userId = userId, updatedAtMillis = System.currentTimeMillis())
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val next = payload.history.filterNot { it.id == owned.id }.toMutableList()
            next.add(0, owned)
            writePayloadLocked(userId, payload.copy(history = next.take(120)))
        }
        return Result.success(owned)
    }

    fun renameHistory(userId: String, recordId: String, newTitle: String): Result<CodingHistoryRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Project title cannot be empty."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.history.firstOrNull { it.id == recordId }
                ?: return Result.failure(NoSuchElementException("Coding history item not found."))
            if (target.userId != userId) return Result.failure(SecurityException("Access denied."))
            val updated = target.copy(title = trimmed.take(120), updatedAtMillis = System.currentTimeMillis())
            val next = payload.history.map { if (it.id == recordId) updated else it }
            writePayloadLocked(userId, payload.copy(history = next))
            return Result.success(updated)
        }
    }

    fun toggleFavoriteHistory(userId: String, recordId: String): Result<CodingHistoryRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.history.firstOrNull { it.id == recordId }
                ?: return Result.failure(NoSuchElementException("Coding history item not found."))
            if (target.userId != userId) return Result.failure(SecurityException("Access denied."))
            val updated = target.copy(isFavorite = !target.isFavorite, updatedAtMillis = System.currentTimeMillis())
            val next = payload.history.map { if (it.id == recordId) updated else it }
            writePayloadLocked(userId, payload.copy(history = next))
            return Result.success(updated)
        }
    }

    fun deleteHistory(userId: String, recordId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.history.firstOrNull { it.id == recordId }
                ?: return Result.failure(NoSuchElementException("Coding history item not found."))
            if (target.userId != userId) return Result.failure(SecurityException("Access denied."))
            writePayloadLocked(
                userId,
                payload.copy(history = payload.history.filterNot { it.id == recordId })
            )
        }
        return Result.success(Unit)
    }

    fun listSavedCode(userId: String): List<SavedCodeSnippet> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readPayloadLocked(userId).savedSnippets
                .filter { it.userId == userId }
                .sortedByDescending { it.savedAtMillis }
        }
    }

    fun saveSnippet(userId: String, snippet: SavedCodeSnippet): Result<SavedCodeSnippet> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (snippet.code.isBlank()) return Result.failure(IllegalArgumentException("Cannot save empty code."))
        val owned = snippet.copy(userId = userId, savedAtMillis = System.currentTimeMillis())
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val next = payload.savedSnippets.filterNot { it.id == owned.id }.toMutableList()
            next.add(0, owned)
            writePayloadLocked(userId, payload.copy(savedSnippets = next.take(150)))
        }
        return Result.success(owned)
    }

    fun deleteSnippet(userId: String, snippetId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.savedSnippets.firstOrNull { it.id == snippetId }
                ?: return Result.failure(NoSuchElementException("Saved snippet not found."))
            if (target.userId != userId) return Result.failure(SecurityException("Access denied."))
            writePayloadLocked(
                userId,
                payload.copy(savedSnippets = payload.savedSnippets.filterNot { it.id == snippetId })
            )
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
