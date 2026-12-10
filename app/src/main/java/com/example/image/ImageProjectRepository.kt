package com.example.image

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.util.UUID

@JsonClass(generateAdapter = true)
data class ImageExtendedMetadata(
    val width: Int? = null,
    val height: Int? = null,
    val projectId: String? = null,
    val parentImageId: String? = null,
    val processingMethod: String = "",
    val editHistorySummary: String = ""
)

@JsonClass(generateAdapter = true)
internal data class ImageProjectStorageRecord(
    val id: String,
    val userId: String,
    val name: String,
    val description: String = "",
    val coverImagePath: String? = null,
    val itemIds: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

/**
 * Pure-JVM Moshi JSON persistence repository for Image Studio projects and extended Part 10 metadata.
 * Keeps Room v6 ImageHistoryEntity unchanged while persisting user-isolated projects and edit lineage.
 */
class ImageProjectRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val moshi = Moshi.Builder().build()
    private val projectListType = Types.newParameterizedType(
        List::class.java,
        ImageProjectStorageRecord::class.java
    )
    private val projectsAdapter = moshi.adapter<List<ImageProjectStorageRecord>>(projectListType)
    private val metaMapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        ImageExtendedMetadata::class.java
    )
    private val metaAdapter = moshi.adapter<Map<String, ImageExtendedMetadata>>(metaMapType)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun projectsFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "image_projects_${sanitizedUid(userId)}.json")
    }

    private fun metaFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "image_meta_${sanitizedUid(userId)}.json")
    }

    fun listProjects(userId: String): List<ImageProject> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            val file = projectsFile(userId)
            if (!file.exists()) return emptyList()
            val records = runCatching { projectsAdapter.fromJson(file.readText()) }.getOrNull().orEmpty()
            return records
                .filter { it.userId == userId }
                .map { rec ->
                    ImageProject(
                        id = rec.id,
                        userId = rec.userId,
                        name = rec.name,
                        description = rec.description,
                        coverImagePath = rec.coverImagePath?.takeIf { it.isNotBlank() },
                        itemIds = rec.itemIds,
                        createdAtMillis = rec.createdAtMillis,
                        updatedAtMillis = rec.updatedAtMillis
                    )
                }
                .sortedByDescending { it.updatedAtMillis }
        }
    }

    fun createProject(userId: String, name: String, description: String = ""): Result<ImageProject> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("User authentication required."))
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Project name cannot be empty."))
        val now = System.currentTimeMillis()
        val project = ImageProject(
            id = "imgproj_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            userId = userId,
            name = trimmed.take(64),
            description = description.trim().take(240),
            coverImagePath = null,
            itemIds = emptyList(),
            createdAtMillis = now,
            updatedAtMillis = now
        )
        synchronized(lock) {
            val existing = listProjects(userId).toMutableList()
            existing.add(0, project)
            saveProjectsLocked(userId, existing)
        }
        return Result.success(project)
    }

    fun renameProject(userId: String, projectId: String, newName: String): Result<ImageProject> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("User authentication required."))
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Project name cannot be empty."))
        synchronized(lock) {
            val list = listProjects(userId).toMutableList()
            val idx = list.indexOfFirst { it.id == projectId && it.userId == userId }
            if (idx < 0) return Result.failure(NoSuchElementException("Image project not found."))
            val updated = list[idx].copy(
                name = trimmed.take(64),
                updatedAtMillis = System.currentTimeMillis()
            )
            list[idx] = updated
            saveProjectsLocked(userId, list)
            return Result.success(updated)
        }
    }

    fun attachItemToProject(
        userId: String,
        projectId: String,
        itemId: String,
        previewPath: String? = null
    ): Result<ImageProject> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("User authentication required."))
        synchronized(lock) {
            val list = listProjects(userId).toMutableList()
            val idx = list.indexOfFirst { it.id == projectId && it.userId == userId }
            if (idx < 0) return Result.failure(NoSuchElementException("Image project not found."))
            val cur = list[idx]
            val nextItems = (listOf(itemId) + cur.itemIds).distinct()
            val updated = cur.copy(
                itemIds = nextItems,
                coverImagePath = previewPath?.takeIf { it.isNotBlank() } ?: cur.coverImagePath,
                updatedAtMillis = System.currentTimeMillis()
            )
            list[idx] = updated
            saveProjectsLocked(userId, list)
            return Result.success(updated)
        }
    }

    fun deleteProject(userId: String, projectId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("User authentication required."))
        synchronized(lock) {
            val list = listProjects(userId)
            if (list.none { it.id == projectId && it.userId == userId }) {
                return Result.failure(NoSuchElementException("Image project not found."))
            }
            saveProjectsLocked(userId, list.filterNot { it.id == projectId })
        }
        return Result.success(Unit)
    }

    fun saveItemMetadata(userId: String, itemId: String, meta: ImageExtendedMetadata) {
        if (userId.isBlank() || itemId.isBlank()) return
        synchronized(lock) {
            val map = loadMetaMapLocked(userId).toMutableMap()
            map[itemId] = meta
            metaFile(userId).writeText(metaAdapter.toJson(map))
        }
    }

    fun getItemMetadata(userId: String): Map<String, ImageExtendedMetadata> {
        if (userId.isBlank()) return emptyMap()
        synchronized(lock) {
            return loadMetaMapLocked(userId)
        }
    }

    fun clearForUser(userId: String) {
        if (userId.isBlank()) return
        synchronized(lock) {
            runCatching { projectsFile(userId).delete() }
            runCatching { metaFile(userId).delete() }
        }
    }

    private fun loadMetaMapLocked(userId: String): Map<String, ImageExtendedMetadata> {
        val file = metaFile(userId)
        if (!file.exists()) return emptyMap()
        return runCatching { metaAdapter.fromJson(file.readText()) }.getOrNull().orEmpty()
    }

    private fun saveProjectsLocked(userId: String, projects: List<ImageProject>) {
        val records = projects.map { proj ->
            ImageProjectStorageRecord(
                id = proj.id,
                userId = proj.userId,
                name = proj.name,
                description = proj.description,
                coverImagePath = proj.coverImagePath,
                itemIds = proj.itemIds,
                createdAtMillis = proj.createdAtMillis,
                updatedAtMillis = proj.updatedAtMillis
            )
        }
        projectsFile(userId).writeText(projectsAdapter.toJson(records))
    }
}
