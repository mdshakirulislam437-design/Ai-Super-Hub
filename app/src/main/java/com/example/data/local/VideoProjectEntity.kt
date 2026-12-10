package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.network.ChatApiFactory
import com.example.video.AudioTrackRef
import com.example.video.EffectSpec
import com.example.video.ImageClipRef
import com.example.video.TextLayerSpec
import com.example.video.TransitionSpec
import com.example.video.VideoAspectRatio
import com.example.video.VideoClipRef
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.VideoProjectStatus
import com.example.video.VideoProjectType
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.flow.Flow

@JsonClass(generateAdapter = true)
data class VideoProjectTimelinePayload(
    val videoClips: List<VideoClipRef> = emptyList(),
    val imageClips: List<ImageClipRef> = emptyList(),
    val audioTracks: List<AudioTrackRef> = emptyList(),
    val textLayers: List<TextLayerSpec> = emptyList(),
    val transitions: List<TransitionSpec> = emptyList(),
    val effects: List<EffectSpec> = emptyList(),
    val exportSettings: VideoExportSettings = VideoExportSettings()
)

object VideoProjectJsonCodec {
    private val adapter = ChatApiFactory.moshi.adapter(VideoProjectTimelinePayload::class.java)

    fun encode(project: VideoProject): String {
        val payload = VideoProjectTimelinePayload(
            videoClips = project.videoClips,
            imageClips = project.imageClips,
            audioTracks = project.audioTracks,
            textLayers = project.textLayers,
            transitions = project.transitions,
            effects = project.effects,
            exportSettings = project.exportSettings
        )
        return runCatching { adapter.toJson(payload) }.getOrDefault("{}")
    }

    fun decode(json: String?): VideoProjectTimelinePayload {
        if (json.isNullOrBlank()) return VideoProjectTimelinePayload()
        return runCatching { adapter.fromJson(json) }.getOrNull() ?: VideoProjectTimelinePayload()
    }
}

@Entity(
    tableName = "video_projects",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["updatedAt"]),
        Index(name = "index_video_projects_owner_updated", value = ["ownerId", "updatedAt"])
    ]
)
data class VideoProjectEntity(
    @PrimaryKey val projectId: String,
    val ownerId: String,
    val title: String,
    val projectType: String,
    val createdAt: Long,
    val updatedAt: Long,
    val thumbnailUri: String,
    val aspectRatio: String,
    val projectStatus: String,
    val timelineJson: String,
    val timelineEditorJson: String = "",
    val duration: Long,
    val hasUnsavedChanges: Boolean,
    val syncPending: Boolean
)

fun VideoProjectEntity.toDomain(): VideoProject {
    val payload = VideoProjectJsonCodec.decode(timelineJson)
    return VideoProject(
        projectId = projectId,
        ownerId = ownerId,
        title = title,
        projectType = VideoProjectType.fromWire(projectType),
        createdAt = createdAt,
        updatedAt = updatedAt,
        thumbnailUri = thumbnailUri,
        aspectRatio = VideoAspectRatio.fromWire(aspectRatio),
        projectStatus = VideoProjectStatus.fromWire(projectStatus),
        videoClips = payload.videoClips,
        imageClips = payload.imageClips,
        audioTracks = payload.audioTracks,
        textLayers = payload.textLayers,
        transitions = payload.transitions,
        effects = payload.effects,
        exportSettings = payload.exportSettings,
        duration = duration,
        hasUnsavedChanges = hasUnsavedChanges,
        syncPending = syncPending,
        timelineEditorJson = timelineEditorJson
    )
}

fun VideoProject.toEntity(): VideoProjectEntity = VideoProjectEntity(
    projectId = projectId,
    ownerId = ownerId,
    title = title,
    projectType = projectType.wireId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    thumbnailUri = thumbnailUri,
    aspectRatio = aspectRatio.wireId,
    projectStatus = projectStatus.wireId,
    timelineJson = VideoProjectJsonCodec.encode(this),
    timelineEditorJson = timelineEditorJson,
    duration = duration,
    hasUnsavedChanges = hasUnsavedChanges,
    syncPending = syncPending
)

@Dao
interface VideoProjectDao {
    @Query("SELECT * FROM video_projects WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    fun observeForOwner(ownerId: String): Flow<List<VideoProjectEntity>>

    @Query("SELECT * FROM video_projects WHERE ownerId = :ownerId ORDER BY updatedAt DESC LIMIT :limit OFFSET :offset")
    suspend fun getPageForOwner(ownerId: String, limit: Int = 25, offset: Int = 0): List<VideoProjectEntity>

    @Query("SELECT * FROM video_projects WHERE projectId = :projectId AND ownerId = :ownerId LIMIT 1")
    fun observeById(projectId: String, ownerId: String): Flow<VideoProjectEntity?>

    @Query("SELECT * FROM video_projects WHERE projectId = :projectId AND ownerId = :ownerId LIMIT 1")
    suspend fun getById(projectId: String, ownerId: String): VideoProjectEntity?

    @Query("SELECT * FROM video_projects WHERE ownerId = :ownerId AND syncPending = 1")
    suspend fun getPendingSync(ownerId: String): List<VideoProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VideoProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<VideoProjectEntity>)

    @Query("UPDATE video_projects SET title = :title, updatedAt = :updatedAt, syncPending = :syncPending WHERE projectId = :projectId AND ownerId = :ownerId")
    suspend fun renameProject(
        projectId: String,
        ownerId: String,
        title: String,
        updatedAt: Long,
        syncPending: Boolean
    )

    @Query("DELETE FROM video_projects WHERE projectId = :projectId AND ownerId = :ownerId")
    suspend fun deleteById(projectId: String, ownerId: String)

    @Query("DELETE FROM video_projects WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}
