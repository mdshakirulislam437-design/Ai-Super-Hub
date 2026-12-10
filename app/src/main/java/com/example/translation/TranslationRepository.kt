package com.example.translation

import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import java.io.File

@JsonClass(generateAdapter = true)
data class TranslationUserStorePayload(
    val history: List<TranslationHistoryRecord> = emptyList(),
    val vocabulary: List<VocabularyItem> = emptyList()
)

class TranslationRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val adapter = ChatApiFactory.moshi.adapter(TranslationUserStorePayload::class.java)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun storeFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "translation_store_${sanitizedUid(userId)}.json")
    }

    private fun readPayloadLocked(userId: String): TranslationUserStorePayload {
        if (userId.isBlank()) return TranslationUserStorePayload()
        val file = storeFile(userId)
        if (!file.exists()) return TranslationUserStorePayload()
        return runCatching { adapter.fromJson(file.readText()) }.getOrNull() ?: TranslationUserStorePayload()
    }

    private fun writePayloadLocked(userId: String, payload: TranslationUserStorePayload) {
        if (userId.isBlank()) return
        storeFile(userId).writeText(adapter.toJson(payload))
    }

    fun listHistory(userId: String): List<TranslationHistoryRecord> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readPayloadLocked(userId).history
                .filter { it.userId == userId }
                .sortedByDescending { it.updatedAtMillis }
        }
    }

    fun saveHistory(userId: String, record: TranslationHistoryRecord): Result<TranslationHistoryRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (record.userId.isNotBlank() && record.userId != userId) {
            return Result.failure(SecurityException("Access denied: translation belongs to another user."))
        }
        val owned = record.copy(userId = userId, updatedAtMillis = System.currentTimeMillis())
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val next = payload.history.filterNot { it.id == owned.id }.toMutableList()
            next.add(0, owned)
            writePayloadLocked(userId, payload.copy(history = next.take(150)))
        }
        return Result.success(owned)
    }

    fun mergeRemoteHistory(userId: String, remote: List<TranslationHistoryRecord>) {
        if (userId.isBlank() || remote.isEmpty()) return
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val byId = payload.history.filter { it.userId == userId }.associateBy { it.id }.toMutableMap()
            remote.filter { it.userId == userId }.forEach { item ->
                byId[item.id] = item
            }
            writePayloadLocked(
                userId,
                payload.copy(history = byId.values.sortedByDescending { it.updatedAtMillis }.take(150))
            )
        }
    }

    fun toggleFavoriteHistory(userId: String, recordId: String): Result<TranslationHistoryRecord> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.history.firstOrNull { it.id == recordId }
                ?: return Result.failure(NoSuchElementException("Translation record not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: record belongs to another user."))
            }
            val updated = target.copy(
                isFavorite = !target.isFavorite,
                updatedAtMillis = System.currentTimeMillis()
            )
            writePayloadLocked(
                userId,
                payload.copy(history = payload.history.map { if (it.id == recordId) updated else it })
            )
            return Result.success(updated)
        }
    }

    fun deleteHistory(userId: String, recordId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.history.firstOrNull { it.id == recordId }
                ?: return Result.failure(NoSuchElementException("Translation record not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: record belongs to another user."))
            }
            writePayloadLocked(
                userId,
                payload.copy(history = payload.history.filterNot { it.id == recordId })
            )
        }
        return Result.success(Unit)
    }

    fun clearHistory(userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            writePayloadLocked(userId, payload.copy(history = emptyList()))
        }
        return Result.success(Unit)
    }

    fun listVocabulary(userId: String): List<VocabularyItem> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readPayloadLocked(userId).vocabulary
                .filter { it.userId == userId }
                .sortedByDescending { it.createdAtMillis }
        }
    }

    fun saveVocabulary(userId: String, item: VocabularyItem): Result<VocabularyItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (item.userId.isNotBlank() && item.userId != userId) {
            return Result.failure(SecurityException("Access denied: vocabulary entry belongs to another user."))
        }
        if (item.term.isBlank() || item.translation.isBlank()) {
            return Result.failure(IllegalArgumentException("Both term and translation are required."))
        }
        val owned = item.copy(userId = userId, createdAtMillis = System.currentTimeMillis())
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val next = payload.vocabulary.filterNot { it.id == owned.id }.toMutableList()
            next.add(0, owned)
            writePayloadLocked(userId, payload.copy(vocabulary = next.take(200)))
        }
        return Result.success(owned)
    }

    fun mergeRemoteVocabulary(userId: String, remote: List<VocabularyItem>) {
        if (userId.isBlank() || remote.isEmpty()) return
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val byId = payload.vocabulary.filter { it.userId == userId }.associateBy { it.id }.toMutableMap()
            remote.filter { it.userId == userId }.forEach { item ->
                byId[item.id] = item
            }
            writePayloadLocked(
                userId,
                payload.copy(vocabulary = byId.values.sortedByDescending { it.createdAtMillis }.take(200))
            )
        }
    }

    fun deleteVocabulary(userId: String, itemId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.vocabulary.firstOrNull { it.id == itemId }
                ?: return Result.failure(NoSuchElementException("Vocabulary entry not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied: vocabulary entry belongs to another user."))
            }
            writePayloadLocked(
                userId,
                payload.copy(vocabulary = payload.vocabulary.filterNot { it.id == itemId })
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
