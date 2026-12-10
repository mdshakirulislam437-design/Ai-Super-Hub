package com.example.video

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.VideoProjectDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.service.FirestoreService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class VideoProjectRepository(
    private val context: Context,
    private val dao: VideoProjectDao,
    private val firestoreService: FirestoreService
) {
    private fun currentUidOrNull(): String? =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    private val _syncStatus = MutableStateFlow(
        VideoSyncStatus(
            isCloudConfigured = firestoreService.isConfigured,
            isAuthenticated = currentUidOrNull() != null
        )
    )
    val syncStatus: StateFlow<VideoSyncStatus> = _syncStatus.asStateFlow()

    fun observeProjects(ownerId: String): Flow<List<VideoProject>> =
        dao.observeForOwner(ownerId).map { list -> list.map { it.toDomain() } }

    fun observeProject(ownerId: String, projectId: String): Flow<VideoProject?> =
        dao.observeById(projectId, ownerId).map { it?.toDomain() }

    suspend fun getProject(ownerId: String, projectId: String): VideoProject? =
        dao.getById(projectId, ownerId)?.toDomain()

    suspend fun createProject(
        ownerId: String,
        title: String,
        projectType: VideoProjectType,
        aspectRatio: VideoAspectRatio,
        exportSettings: VideoExportSettings,
        thumbnailUri: String = ""
    ): Result<VideoProject> {
        return try {
            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifBlank { "Untitled Video" }.take(120)
            val id = "vp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val draft = VideoProject(
                projectId = id,
                ownerId = ownerId,
                title = cleanTitle,
                projectType = projectType,
                createdAt = now,
                updatedAt = now,
                thumbnailUri = thumbnailUri.take(500),
                aspectRatio = aspectRatio,
                projectStatus = VideoProjectStatus.DRAFT,
                exportSettings = exportSettings,
                duration = 0L,
                hasUnsavedChanges = false,
                syncPending = true
            )
            dao.upsert(draft.toEntity())
            val synced = pushToCloudIfAvailable(draft)
            val finalProject = draft.copy(syncPending = !synced)
            dao.upsert(finalProject.toEntity())
            refreshPendingCount(ownerId)
            Result.success(finalProject)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveUnsavedDraft(project: VideoProject): Result<VideoProject> {
        return try {
            val updated = project.copy(
                title = project.title.trim().ifBlank { "Untitled Video" }.take(120),
                thumbnailUri = project.thumbnailUri.take(500),
                updatedAt = System.currentTimeMillis(),
                hasUnsavedChanges = true,
                syncPending = true
            )
            dao.upsert(updated.toEntity())
            refreshPendingCount(updated.ownerId)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveProject(project: VideoProject): Result<VideoProject> {
        return try {
            val savedLocal = project.copy(
                title = project.title.trim().ifBlank { "Untitled Video" }.take(120),
                thumbnailUri = project.thumbnailUri.take(500),
                updatedAt = System.currentTimeMillis(),
                hasUnsavedChanges = false,
                syncPending = true
            )
            dao.upsert(savedLocal.toEntity())
            val synced = pushToCloudIfAvailable(savedLocal)
            val finalized = savedLocal.copy(syncPending = !synced)
            dao.upsert(finalized.toEntity())
            refreshPendingCount(finalized.ownerId)
            Result.success(finalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameProject(
        ownerId: String,
        projectId: String,
        newTitle: String
    ): Result<VideoProject> {
        return try {
            val existing = dao.getById(projectId, ownerId)?.toDomain()
                ?: return Result.failure(IllegalStateException("Project not found."))
            val clean = newTitle.trim().ifBlank { return Result.failure(IllegalArgumentException("Title cannot be empty.")) }
                .take(120)
            val updated = existing.copy(
                title = clean,
                updatedAt = System.currentTimeMillis(),
                hasUnsavedChanges = false,
                syncPending = true
            )
            dao.upsert(updated.toEntity())
            val synced = pushToCloudIfAvailable(updated)
            val finalized = updated.copy(syncPending = !synced)
            dao.upsert(finalized.toEntity())
            refreshPendingCount(ownerId)
            Result.success(finalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun duplicateProject(
        ownerId: String,
        source: VideoProject,
        copySuffix: String = "Copy"
    ): Result<VideoProject> {
        return try {
            val now = System.currentTimeMillis()
            val newId = "vp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val duplicated = source.copy(
                projectId = newId,
                ownerId = ownerId,
                title = "${source.title} ($copySuffix)".take(120),
                createdAt = now,
                updatedAt = now,
                projectStatus = VideoProjectStatus.DRAFT,
                hasUnsavedChanges = false,
                syncPending = true
            )
            dao.upsert(duplicated.toEntity())
            val synced = pushToCloudIfAvailable(duplicated)
            val finalized = duplicated.copy(syncPending = !synced)
            dao.upsert(finalized.toEntity())
            refreshPendingCount(ownerId)
            Result.success(finalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProject(ownerId: String, projectId: String): Result<Unit> {
        return try {
            dao.deleteById(projectId, ownerId)
            if (canAccessCloud(ownerId)) {
                firestoreService.deleteVideoProject(ownerId, projectId)
            }
            refreshPendingCount(ownerId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncWithCloud(ownerId: String): Result<Unit> {
        if (ownerId.isBlank()) return Result.success(Unit)
        val cloudReady = canAccessCloud(ownerId)
        refreshPendingCount(ownerId)
        if (!cloudReady) {
            _syncStatus.value = _syncStatus.value.copy(
                isCloudConfigured = firestoreService.isConfigured,
                isAuthenticated = currentUidOrNull() == ownerId,
                isSyncing = false,
                lastSyncError = null
            )
            return Result.success(Unit)
        }

        _syncStatus.value = _syncStatus.value.copy(isSyncing = true, lastSyncError = null)
        return try {
            // 1. Push pending saved local projects
            val pending = dao.getPendingSync(ownerId).map { it.toDomain() }
            for (proj in pending) {
                if (!proj.hasUnsavedChanges && pushToCloudIfAvailable(proj)) {
                    dao.upsert(proj.copy(syncPending = false).toEntity())
                }
            }

            // 2. Pull cloud projects without clobbering local unsaved drafts
            val cloudResult = firestoreService.fetchVideoProjectsOnce(ownerId)
            cloudResult.onSuccess { remoteList ->
                remoteList.forEach { doc ->
                    if (doc.projectId.isBlank()) return@forEach
                    val existing = dao.getById(doc.projectId, ownerId)?.toDomain()
                    if (existing?.hasUnsavedChanges == true) {
                        return@forEach
                    }
                    val merged = fromCloudDoc(ownerId, doc, existing)
                    dao.upsert(merged.toEntity())
                }
            }.onFailure { err ->
                _syncStatus.value = _syncStatus.value.copy(lastSyncError = err.message)
            }

            refreshPendingCount(ownerId)
            _syncStatus.value = _syncStatus.value.copy(isSyncing = false)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _syncStatus.value = _syncStatus.value.copy(
                isSyncing = false,
                lastSyncError = e.message ?: "Cloud sync unavailable"
            )
            Result.failure(e)
        }
    }

    private suspend fun pushToCloudIfAvailable(project: VideoProject): Boolean {
        if (!canAccessCloud(project.ownerId)) return false
        val doc = CloudVideoProjectDoc.fromDomain(project)
        return firestoreService.upsertVideoProject(project.ownerId, project.projectId, doc).isSuccess
    }

    private suspend fun refreshPendingCount(ownerId: String) {
        val pendingCount = if (ownerId.isBlank()) 0 else dao.getPendingSync(ownerId).size
        _syncStatus.value = _syncStatus.value.copy(
            isCloudConfigured = firestoreService.isConfigured,
            isAuthenticated = currentUidOrNull() == ownerId && ownerId.isNotBlank(),
            pendingCount = pendingCount
        )
    }

    private fun canAccessCloud(ownerId: String): Boolean {
        if (ownerId.isBlank() || !firestoreService.isConfigured) return false
        if (currentUidOrNull() != ownerId) return false
        return isNetworkAvailable()
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun fromCloudDoc(
        ownerId: String,
        doc: CloudVideoProjectDoc,
        existing: VideoProject?
    ): VideoProject {
        val createdMs = doc.createdAt?.toDate()?.time ?: existing?.createdAt ?: System.currentTimeMillis()
        val updatedMs = doc.updatedAt?.toDate()?.time ?: existing?.updatedAt ?: createdMs
        val exportMap = doc.exportSettings
        val resolution = (exportMap["resolution"] as? String) ?: existing?.exportSettings?.resolution ?: "1080p"
        val fps = (exportMap["fps"] as? Number)?.toInt() ?: existing?.exportSettings?.fps ?: 30
        val format = (exportMap["format"] as? String) ?: existing?.exportSettings?.format ?: "mp4"
        val bitrate = (exportMap["bitrateMbps"] as? Number)?.toInt() ?: existing?.exportSettings?.bitrateMbps ?: 10

        return VideoProject(
            projectId = doc.projectId,
            ownerId = ownerId,
            title = doc.title.ifBlank { existing?.title ?: "Untitled Video" },
            projectType = VideoProjectType.fromWire(doc.projectType),
            createdAt = createdMs,
            updatedAt = updatedMs,
            thumbnailUri = doc.thumbnailUri,
            aspectRatio = VideoAspectRatio.fromWire(doc.aspectRatio),
            projectStatus = VideoProjectStatus.fromWire(doc.projectStatus),
            videoClips = existing?.videoClips ?: emptyList(),
            imageClips = existing?.imageClips ?: emptyList(),
            audioTracks = existing?.audioTracks ?: emptyList(),
            textLayers = existing?.textLayers ?: emptyList(),
            transitions = existing?.transitions ?: emptyList(),
            effects = existing?.effects ?: emptyList(),
            exportSettings = VideoExportSettings(
                resolution = resolution,
                fps = fps,
                format = format,
                bitrateMbps = bitrate
            ),
            duration = doc.duration,
            hasUnsavedChanges = false,
            syncPending = false
        )
    }
}
