package com.example.video

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.VideoGenerationDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.service.FirestoreService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GenerationHistoryRepository(
    private val context: Context,
    private val dao: VideoGenerationDao,
    private val projectRepository: VideoProjectRepository,
    private val firestoreService: FirestoreService
) {

    fun observeAllGenerations(userId: String): Flow<List<VideoGenerationRecord>> =
        dao.observeForUser(userId).map { rows -> rows.map { it.toDomain() } }

    fun observeProjectGenerations(userId: String, projectId: String): Flow<List<VideoGenerationRecord>> =
        dao.observeForProject(userId, projectId).map { rows -> rows.map { it.toDomain() } }

    fun observeGeneration(userId: String, generationId: String): Flow<VideoGenerationRecord?> =
        dao.observeById(generationId, userId).map { it?.toDomain() }

    suspend fun getGeneration(userId: String, generationId: String): VideoGenerationRecord? =
        dao.getById(generationId, userId)?.toDomain()

    suspend fun getActiveJobs(userId: String): List<VideoGenerationRecord> =
        dao.getActiveJobs(userId).map { it.toDomain() }

    suspend fun saveOrUpdate(record: VideoGenerationRecord): VideoGenerationRecord {
        val localWithFlag = record.copy(
            updatedAtMillis = System.currentTimeMillis(),
            syncPending = true
        )
        dao.upsert(localWithFlag.toEntity())
        val synced = pushToCloudIfAvailable(localWithFlag)
        val finalized = localWithFlag.copy(syncPending = !synced)
        dao.upsert(finalized.toEntity())
        return finalized
    }

    suspend fun deleteGeneration(userId: String, generationId: String): Result<Unit> {
        return try {
            val existing = dao.getById(generationId, userId)?.toDomain()
            dao.deleteById(generationId, userId)
            VideoStorageHelper.deleteLocalVideo(existing?.localVideoPath)
            if (canAccessCloud(userId)) {
                firestoreService.deleteVideoGeneration(userId, generationId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun attachGenerationToProject(
        userId: String,
        projectId: String,
        record: VideoGenerationRecord,
        addToTimeline: Boolean = true
    ): Result<VideoProject> {
        val project = projectRepository.getProject(userId, projectId)
            ?: return Result.failure(IllegalStateException("Selected project was not found."))

        // Also update the generation record's projectId association
        if (record.projectId != projectId) {
            saveOrUpdate(record.copy(projectId = projectId))
        }

        val clipSourceRef = (record.localVideoPath ?: record.generatedVideoUri)
            .ifBlank { "generation://${record.generationId}" }
            .take(300)

        val nextClips = if (addToTimeline && project.videoClips.none { it.clipId == record.generationId }) {
            project.videoClips + VideoClipRef(
                clipId = record.generationId,
                sourceRef = clipSourceRef,
                trimStartMs = 0L,
                trimEndMs = record.durationSec * 1000L
            )
        } else {
            project.videoClips
        }

        val totalDurationMs = nextClips.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(0L) }
        val updatedThumb = project.thumbnailUri.ifBlank {
            record.thumbnailUri.ifBlank { record.sourceImage }
        }.take(500)

        val nextStatus = when {
            record.status == VideoJobStatus.COMPLETED && project.projectStatus == VideoProjectStatus.DRAFT ->
                VideoProjectStatus.COMPLETED
            else -> project.projectStatus
        }

        val updatedProject = project.copy(
            thumbnailUri = updatedThumb,
            videoClips = nextClips,
            duration = if (totalDurationMs > 0L) totalDurationMs else project.duration,
            projectStatus = nextStatus
        )
        return projectRepository.saveProject(updatedProject)
    }

    suspend fun syncWithCloud(userId: String): Result<Unit> {
        if (userId.isBlank() || !canAccessCloud(userId)) return Result.success(Unit)
        return try {
            val pending = dao.getPendingSync(userId).map { it.toDomain() }
            for (item in pending) {
                if (pushToCloudIfAvailable(item)) {
                    dao.upsert(item.copy(syncPending = false).toEntity())
                }
            }
            val remoteResult = firestoreService.fetchVideoGenerationsOnce(userId)
            remoteResult.onSuccess { docs ->
                docs.forEach { doc ->
                    if (doc.generationId.isBlank()) return@forEach
                    val existing = dao.getById(doc.generationId, userId)?.toDomain()
                    val merged = fromCloudDoc(userId, doc, existing)
                    dao.upsert(merged.toEntity())
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun pushToCloudIfAvailable(record: VideoGenerationRecord): Boolean {
        if (!canAccessCloud(record.userId)) return false
        val doc = CloudVideoGenerationDoc.fromDomain(record)
        return firestoreService.upsertVideoGeneration(record.userId, record.generationId, doc).isSuccess
    }

    private fun canAccessCloud(userId: String): Boolean {
        if (userId.isBlank() || !firestoreService.isConfigured) return false
        if (runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != userId) return false
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun fromCloudDoc(
        userId: String,
        doc: CloudVideoGenerationDoc,
        existing: VideoGenerationRecord?
    ): VideoGenerationRecord {
        val createdMs = doc.createdAt?.toDate()?.time ?: existing?.createdAtMillis ?: System.currentTimeMillis()
        val updatedMs = doc.updatedAt?.toDate()?.time ?: existing?.updatedAtMillis ?: createdMs
        return VideoGenerationRecord(
            generationId = doc.generationId,
            userId = userId,
            projectId = doc.projectId,
            storyboardId = doc.storyboardId.ifBlank { null },
            sceneOrder = if (doc.storyboardId.isNotBlank()) doc.sceneOrder else existing?.sceneOrder,
            provider = doc.provider,
            model = doc.model,
            generationType = VideoGenerationType.fromWire(doc.generationType),
            prompt = doc.prompt,
            sourceImage = doc.sourceImage,
            generatedVideoUri = doc.generatedVideoUri,
            localVideoPath = existing?.localVideoPath,
            thumbnailUri = doc.thumbnailUri,
            aspectRatio = VideoAspectRatio.fromWire(doc.aspectRatio),
            quality = existing?.quality ?: "standard",
            style = existing?.style ?: VideoStyle.CINEMATIC,
            durationSec = doc.duration,
            resolution = existing?.resolution,
            progressPercent = existing?.progressPercent,
            status = VideoJobStatus.fromWire(doc.status),
            supportsCancel = existing?.supportsCancel ?: false,
            isDemo = doc.isDemo,
            errorMessage = doc.errorMessage.ifBlank { null },
            createdAtMillis = createdMs,
            updatedAtMillis = updatedMs,
            syncPending = false
        )
    }
}
