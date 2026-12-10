package com.example.research

import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import java.io.File

@JsonClass(generateAdapter = true)
data class ResearchUserStorePayload(
    val projects: List<ResearchProjectRecord> = emptyList(),
    val savedSources: List<ResearchSource> = emptyList()
)

class ResearchHistoryRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val adapter = ChatApiFactory.moshi.adapter(ResearchUserStorePayload::class.java)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun storeFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "research_store_${sanitizedUid(userId)}.json")
    }

    private fun readPayloadLocked(userId: String): ResearchUserStorePayload {
        if (userId.isBlank()) return ResearchUserStorePayload()
        val file = storeFile(userId)
        if (!file.exists()) return ResearchUserStorePayload()
        return runCatching {
            adapter.fromJson(file.readText())
        }.getOrNull() ?: ResearchUserStorePayload()
    }

    private fun writePayloadLocked(userId: String, payload: ResearchUserStorePayload) {
        if (userId.isBlank()) return
        storeFile(userId).writeText(adapter.toJson(payload))
    }

    fun listProjects(userId: String): List<ResearchProjectRecord> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readPayloadLocked(userId).projects
                .filter { it.userId == userId }
                .sortedByDescending { it.updatedAtMillis }
        }
    }

    fun getProject(userId: String, projectId: String): ResearchProjectRecord? {
        if (userId.isBlank() || projectId.isBlank()) return null
        synchronized(lock) {
            return readPayloadLocked(userId).projects.firstOrNull { it.userId == userId && it.id == projectId }
        }
    }

    fun saveOrUpdateProject(userId: String, project: ResearchProjectRecord): Result<ResearchProjectRecord> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Authentication required to save research projects."))
        }
        if (project.userId.isNotBlank() && project.userId != userId) {
            return Result.failure(SecurityException("Access denied: project belongs to another user."))
        }
        val owned = project.copy(userId = userId, updatedAtMillis = System.currentTimeMillis())
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val next = payload.projects.filterNot { it.id == owned.id }.toMutableList()
            next.add(0, owned)
            writePayloadLocked(userId, payload.copy(projects = next.take(100)))
        }
        return Result.success(owned)
    }

    fun deleteProject(userId: String, projectId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val target = payload.projects.firstOrNull { it.id == projectId }
                ?: return Result.failure(NoSuchElementException("Research project not found."))
            if (target.userId != userId) {
                return Result.failure(SecurityException("Access denied."))
            }
            writePayloadLocked(
                userId,
                payload.copy(projects = payload.projects.filterNot { it.id == projectId })
            )
        }
        return Result.success(Unit)
    }

    fun listSavedSources(userId: String): List<ResearchSource> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readPayloadLocked(userId).savedSources
        }
    }

    fun toggleSavedSource(userId: String, source: ResearchSource): Result<Boolean> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            val exists = payload.savedSources.any { it.url == source.url || it.id == source.id }
            val nextSources = if (exists) {
                payload.savedSources.filterNot { it.url == source.url || it.id == source.id }
            } else {
                listOf(source.copy(isSaved = true)) + payload.savedSources
            }
            writePayloadLocked(userId, payload.copy(savedSources = nextSources.take(200)))
            return Result.success(!exists)
        }
    }

    fun removeSavedSource(userId: String, sourceId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        synchronized(lock) {
            val payload = readPayloadLocked(userId)
            writePayloadLocked(
                userId,
                payload.copy(savedSources = payload.savedSources.filterNot { it.id == sourceId })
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
