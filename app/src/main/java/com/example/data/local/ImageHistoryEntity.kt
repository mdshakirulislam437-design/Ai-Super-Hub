package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.image.ImageHistoryItem
import com.example.image.ImageHistoryType
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "image_history",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["createdAtMillis"]),
        Index(name = "index_image_history_user_created", value = ["userId", "createdAtMillis"])
    ]
)
data class ImageHistoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val prompt: String,
    val provider: String,
    val model: String,
    val storageRef: String,
    val localFilePath: String?,
    val createdAtMillis: Long,
    val imageType: String,
    val isFavorite: Boolean,
    val style: String,
    val aspectRatio: String,
    val mimeType: String
)

fun ImageHistoryEntity.toDomain(): ImageHistoryItem = ImageHistoryItem(
    id = id,
    userId = userId,
    prompt = prompt,
    provider = provider,
    model = model,
    storageRef = storageRef,
    localFilePath = localFilePath,
    createdAtMillis = createdAtMillis,
    imageType = ImageHistoryType.fromWire(imageType),
    isFavorite = isFavorite,
    style = style,
    aspectRatio = aspectRatio,
    mimeType = mimeType
)

fun ImageHistoryItem.toEntity(): ImageHistoryEntity = ImageHistoryEntity(
    id = id,
    userId = userId,
    prompt = prompt,
    provider = provider,
    model = model,
    storageRef = storageRef,
    localFilePath = localFilePath,
    createdAtMillis = createdAtMillis,
    imageType = imageType.wireId,
    isFavorite = isFavorite,
    style = style,
    aspectRatio = aspectRatio,
    mimeType = mimeType
)

@Dao
interface ImageHistoryDao {
    @Query("SELECT * FROM image_history WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeForUser(userId: String): Flow<List<ImageHistoryEntity>>

    @Query("SELECT * FROM image_history WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT :limit OFFSET :offset")
    suspend fun getPageForUser(userId: String, limit: Int = 30, offset: Int = 0): List<ImageHistoryEntity>

    @Query("SELECT * FROM image_history WHERE userId = :userId AND isFavorite = 1 ORDER BY createdAtMillis DESC")
    fun observeFavoritesForUser(userId: String): Flow<List<ImageHistoryEntity>>

    @Query("SELECT * FROM image_history WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getById(id: String, userId: String): ImageHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ImageHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ImageHistoryEntity>)

    @Query("UPDATE image_history SET isFavorite = :isFavorite WHERE id = :id AND userId = :userId")
    suspend fun updateFavorite(id: String, userId: String, isFavorite: Boolean)

    @Query("DELETE FROM image_history WHERE id = :id AND userId = :userId")
    suspend fun deleteById(id: String, userId: String)

    @Query("DELETE FROM image_history WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
