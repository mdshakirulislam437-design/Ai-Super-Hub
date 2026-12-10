package com.example.productivity

import com.squareup.moshi.Moshi
import java.io.File

class ProductivityRepository(
    private val filesDir: File,
    private val moshi: Moshi
) {
    private val adapter = moshi.adapter(ProductivityStoreDocument::class.java)
    private val lock = Any()

    private fun storeFile(userId: String): File {
        require(userId.isNotBlank()) { "Authenticated userId is required." }
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(filesDir, "productivity_studio_store_$safeUid.json")
    }

    fun load(userId: String): ProductivityStoreDocument = synchronized(lock) {
        val file = storeFile(userId)
        if (!file.exists()) return ProductivityStoreDocument(userId = userId)
        return runCatching {
            adapter.fromJson(file.readText())?.let { doc ->
                if (doc.userId != userId) {
                    throw SecurityException("Store owner mismatch for Productivity Studio.")
                }
                doc
            } ?: ProductivityStoreDocument(userId = userId)
        }.getOrElse { err ->
            if (err is SecurityException) throw err
            ProductivityStoreDocument(userId = userId)
        }
    }

    fun save(userId: String, doc: ProductivityStoreDocument): ProductivityStoreDocument = synchronized(lock) {
        if (doc.userId != userId) {
            throw SecurityException("Cannot save Productivity Studio data owned by another user.")
        }
        val file = storeFile(userId)
        file.parentFile?.mkdirs()
        file.writeText(adapter.toJson(doc))
        doc
    }

    fun clearUser(userId: String) = synchronized(lock) {
        runCatching {
            val file = storeFile(userId)
            if (file.exists()) file.delete()
        }
    }
}
