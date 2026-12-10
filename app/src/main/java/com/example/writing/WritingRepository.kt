package com.example.writing

import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import java.io.File

@JsonClass(generateAdapter = true)
data class WritingStorePayload(
    val documents: List<WritingDocumentItem> = emptyList()
)

class WritingRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val adapter = ChatApiFactory.moshi.adapter(WritingStorePayload::class.java)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun storeFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "writing_studio_store_${sanitizedUid(userId)}.json")
    }

    private fun readLocked(userId: String): WritingStorePayload {
        if (userId.isBlank()) return WritingStorePayload()
        val f = storeFile(userId)
        if (!f.exists()) return WritingStorePayload()
        return runCatching { adapter.fromJson(f.readText()) }.getOrNull() ?: WritingStorePayload()
    }

    private fun writeLocked(userId: String, payload: WritingStorePayload) {
        if (userId.isBlank()) throw IllegalStateException("Authentication required to save writing documents.")
        val f = storeFile(userId)
        val json = adapter.toJson(payload)
        f.writeText(json)
        check(f.exists() && f.length() > 0L) { "Failed to persist writing document on storage." }
    }

    fun listDocuments(userId: String): List<WritingDocumentItem> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readLocked(userId).documents
                .filter { it.userId == userId }
                .sortedByDescending { it.updatedAtMillis }
        }
    }

    fun saveDocument(userId: String, doc: WritingDocumentItem): Result<WritingDocumentItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required to save documents."))
        if (doc.userId.isNotBlank() && doc.userId != userId) {
            return Result.failure(SecurityException("Access denied: document belongs to another user."))
        }
        val cleanTitle = doc.title.trim().ifBlank { "Untitled Document" }.take(160)
        val (words, chars) = WritingDomainHelpers.countWordsAndChars(doc.content)
        val owned = doc.copy(
            userId = userId,
            title = cleanTitle,
            wordCount = words,
            charCount = chars,
            updatedAtMillis = System.currentTimeMillis()
        )
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val next = payload.documents.filterNot { it.id == owned.id }.toMutableList()
                next.add(0, owned)
                writeLocked(userId, payload.copy(documents = next.take(150)))
            }
            owned
        }
    }

    fun renameDocument(userId: String, docId: String, newTitle: String): Result<WritingDocumentItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        val clean = newTitle.trim().take(160)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Document title cannot be empty."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.documents.firstOrNull { it.id == docId }
                    ?: throw NoSuchElementException("Document not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: document belongs to another user.")
                }
                val updated = existing.copy(title = clean, updatedAtMillis = System.currentTimeMillis())
                writeLocked(userId, payload.copy(documents = payload.documents.map { if (it.id == docId) updated else it }))
                updated
            }
        }
    }

    fun toggleFavorite(userId: String, docId: String): Result<WritingDocumentItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.documents.firstOrNull { it.id == docId }
                    ?: throw NoSuchElementException("Document not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: document belongs to another user.")
                }
                val updated = existing.copy(
                    isFavorite = !existing.isFavorite,
                    updatedAtMillis = System.currentTimeMillis()
                )
                writeLocked(userId, payload.copy(documents = payload.documents.map { if (it.id == docId) updated else it }))
                updated
            }
        }
    }

    fun deleteDocument(userId: String, docId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.documents.firstOrNull { it.id == docId }
                    ?: throw NoSuchElementException("Document not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: document belongs to another user.")
                }
                writeLocked(userId, payload.copy(documents = payload.documents.filterNot { it.id == docId }))
            }
        }
    }

    fun clearForUser(userId: String) {
        if (userId.isBlank()) return
        synchronized(lock) {
            runCatching { storeFile(userId).delete() }
        }
    }
}
