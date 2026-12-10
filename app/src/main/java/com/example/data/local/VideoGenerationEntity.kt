package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.example.video.StoryboardScene
import com.example.video.VideoAspectRatio
import com.example.video.VideoGenerationRecord
import com.example.video.VideoGenerationType
import com.example.video.VideoJobStatus
import com.example.video.VideoStyle
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "video_generations",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["projectId"]),
        Index(value = ["createdAtMillis"]),
        Index(name = "index_video_generations_user_created", value = ["userId", "createdAtMillis"])
    ]
)
data class VideoGenerationEntity(
    @PrimaryKey val generationId: String,
    val userId: String,
    val projectId: String,
    val storyboardId: String?,
    val sceneOrder: Int?,
    val provider: String,
    val model: String,
    val generationType: String,
    val prompt: String,
    val sourceImage: String,
    val generatedVideoUri: String,
    val localVideoPath: String?,
    val thumbnailUri: String,
    val aspectRatio: String,
    val quality: String,
    val style: String,
    val durationSec: Int,
    val resolution: String?,
    val progressPercent: Int?,
    val status: String,
    val supportsCancel: Boolean,
    val isDemo: Boolean,
    val errorMessage: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncPending: Boolean
)

@Entity(
    tableName = "storyboard_scenes",
    indices = [
        Index(value = ["storyboardId"]),
        Index(value = ["sceneOrder"])
    ]
)
data class StoryboardSceneEntity(
    @PrimaryKey val sceneId: String,
    val storyboardId: String,
    val userId: String,
    val sceneOrder: Int,
    val prompt: String,
    val motionInstructions: String,
    val referenceImageUri: String,
    val durationSec: Int?,
    val linkedGenerationId: String?,
    val status: String,
    val generatedVideoUri: String,
    val localVideoPath: String?,
    val isDemo: Boolean
)

@Dao
interface VideoGenerationDao {
    @Query("SELECT * FROM video_generations WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeForUser(userId: String): Flow<List<VideoGenerationEntity>>

    @Query("SELECT * FROM video_generations WHERE userId = :userId AND projectId = :projectId ORDER BY createdAtMillis DESC")
    fun observeForProject(userId: String, projectId: String): Flow<List<VideoGenerationEntity>>

    @Query("SELECT * FROM video_generations WHERE generationId = :generationId AND userId = :userId LIMIT 1")
    fun observeById(generationId: String, userId: String): Flow<VideoGenerationEntity?>

    @Query("SELECT * FROM video_generations WHERE generationId = :generationId AND userId = :userId LIMIT 1")
    suspend fun getById(generationId: String, userId: String): VideoGenerationEntity?

    @Query("SELECT * FROM video_generations WHERE userId = :userId AND status IN ('queued', 'submitting', 'processing') ORDER BY createdAtMillis DESC")
    suspend fun getActiveJobs(userId: String): List<VideoGenerationEntity>

    @Query("SELECT * FROM video_generations WHERE userId = :userId AND syncPending = 1")
    suspend fun getPendingSync(userId: String): List<VideoGenerationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VideoGenerationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<VideoGenerationEntity>)

    @Query("DELETE FROM video_generations WHERE generationId = :generationId AND userId = :userId")
    suspend fun deleteById(generationId: String, userId: String)
}

@Dao
interface StoryboardSceneDao {
    @Query("SELECT * FROM storyboard_scenes WHERE userId = :userId AND storyboardId = :storyboardId ORDER BY sceneOrder ASC")
    fun observeScenes(userId: String, storyboardId: String): Flow<List<StoryboardSceneEntity>>

    @Query("SELECT * FROM storyboard_scenes WHERE userId = :userId AND storyboardId = :storyboardId ORDER BY sceneOrder ASC")
    suspend fun getScenes(userId: String, storyboardId: String): List<StoryboardSceneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(scene: StoryboardSceneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(scenes: List<StoryboardSceneEntity>)

    @Query("DELETE FROM storyboard_scenes WHERE userId = :userId AND storyboardId = :storyboardId")
    suspend fun clearStoryboard(userId: String, storyboardId: String)

    @Query("DELETE FROM storyboard_scenes WHERE sceneId = :sceneId AND userId = :userId")
    suspend fun deleteScene(sceneId: String, userId: String)

    @Transaction
    suspend fun replaceStoryboard(userId: String, storyboardId: String, scenes: List<StoryboardSceneEntity>) {
        clearStoryboard(userId, storyboardId)
        if (scenes.isNotEmpty()) {
            upsertAll(scenes)
        }
    }
}

fun VideoGenerationEntity.toDomain(): VideoGenerationRecord = VideoGenerationRecord(
    generationId = generationId,
    userId = userId,
    projectId = projectId,
    storyboardId = storyboardId,
    sceneOrder = sceneOrder,
    provider = provider,
    model = model,
    generationType = VideoGenerationType.fromWire(generationType),
    prompt = prompt,
    sourceImage = sourceImage,
    generatedVideoUri = generatedVideoUri,
    localVideoPath = localVideoPath,
    thumbnailUri = thumbnailUri,
    aspectRatio = VideoAspectRatio.fromWire(aspectRatio),
    quality = quality,
    style = VideoStyle.fromWire(style),
    durationSec = durationSec,
    resolution = resolution,
    progressPercent = progressPercent,
    status = VideoJobStatus.fromWire(status),
    supportsCancel = supportsCancel,
    isDemo = isDemo,
    errorMessage = errorMessage,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    syncPending = syncPending
)

fun VideoGenerationRecord.toEntity(): VideoGenerationEntity = VideoGenerationEntity(
    generationId = generationId,
    userId = userId,
    projectId = projectId,
    storyboardId = storyboardId,
    sceneOrder = sceneOrder,
    provider = provider,
    model = model,
    generationType = generationType.wireId,
    prompt = prompt,
    sourceImage = sourceImage,
    generatedVideoUri = generatedVideoUri,
    localVideoPath = localVideoPath,
    thumbnailUri = thumbnailUri,
    aspectRatio = aspectRatio.wireId,
    quality = quality,
    style = style.wireId,
    durationSec = durationSec,
    resolution = resolution,
    progressPercent = progressPercent,
    status = status.wireId,
    supportsCancel = supportsCancel,
    isDemo = isDemo,
    errorMessage = errorMessage,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    syncPending = syncPending
)

fun StoryboardSceneEntity.toDomain(): StoryboardScene = StoryboardScene(
    sceneId = sceneId,
    storyboardId = storyboardId,
    order = sceneOrder,
    prompt = prompt,
    motionInstructions = motionInstructions,
    referenceImageUri = referenceImageUri,
    durationSec = durationSec,
    linkedGenerationId = linkedGenerationId,
    status = VideoJobStatus.fromWire(status),
    generatedVideoUri = generatedVideoUri,
    localVideoPath = localVideoPath,
    isDemo = isDemo
)

fun StoryboardScene.toEntity(userId: String): StoryboardSceneEntity = StoryboardSceneEntity(
    sceneId = sceneId,
    storyboardId = storyboardId,
    userId = userId,
    sceneOrder = order,
    prompt = prompt,
    motionInstructions = motionInstructions,
    referenceImageUri = referenceImageUri,
    durationSec = durationSec,
    linkedGenerationId = linkedGenerationId,
    status = status.wireId,
    generatedVideoUri = generatedVideoUri,
    localVideoPath = localVideoPath,
    isDemo = isDemo
)
