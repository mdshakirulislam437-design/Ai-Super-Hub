package com.example.image

import android.content.Context
import com.example.data.local.ImageHistoryDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.service.FirestoreService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ImageHistoryRepository(
    private val context: Context,
    private val dao: ImageHistoryDao,
    private val firestoreService: FirestoreService,
    private val imageProvider: ImageProvider,
    private val projectRepository: ImageProjectRepository? = null
) {
    fun observeHistory(userId: String): Flow<List<ImageHistoryItem>> =
        dao.observeForUser(userId).map { list ->
            val metaMap = projectRepository?.getItemMetadata(userId).orEmpty()
            list.map { entity ->
                val domain = entity.toDomain()
                val meta = metaMap[domain.id]
                if (meta != null) {
                    domain.copy(
                        width = meta.width ?: domain.width,
                        height = meta.height ?: domain.height,
                        projectId = meta.projectId ?: domain.projectId,
                        parentImageId = meta.parentImageId ?: domain.parentImageId,
                        processingMethod = meta.processingMethod.ifBlank { domain.processingMethod },
                        editHistorySummary = meta.editHistorySummary.ifBlank { domain.editHistorySummary }
                    )
                } else {
                    domain
                }
            }
        }

    fun observeFavorites(userId: String): Flow<List<ImageHistoryItem>> =
        dao.observeFavoritesForUser(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveItem(item: ImageHistoryItem): Result<ImageHistoryItem> {
        return try {
            dao.upsert(item.toEntity())
            if (item.width != null ||
                item.height != null ||
                item.projectId != null ||
                item.parentImageId != null ||
                item.processingMethod.isNotBlank() ||
                item.editHistorySummary.isNotBlank()
            ) {
                projectRepository?.saveItemMetadata(
                    userId = item.userId,
                    itemId = item.id,
                    meta = ImageExtendedMetadata(
                        width = item.width,
                        height = item.height,
                        projectId = item.projectId,
                        parentImageId = item.parentImageId,
                        processingMethod = item.processingMethod,
                        editHistorySummary = item.editHistorySummary
                    )
                )
            }
            if (!item.projectId.isNullOrBlank()) {
                projectRepository?.attachItemToProject(
                    userId = item.userId,
                    projectId = item.projectId,
                    itemId = item.id,
                    previewPath = item.localFilePath
                )
            }
            if (firestoreService.isConfigured && item.userId.isNotBlank()) {
                val cloudDoc = CloudImageHistoryDoc(
                    id = item.id,
                    prompt = item.prompt,
                    provider = item.provider,
                    model = item.model,
                    storageRef = item.storageRef.take(500),
                    imageType = item.imageType.wireId,
                    aspectRatio = item.aspectRatio,
                    style = item.style,
                    mimeType = item.mimeType,
                    isFavorite = item.isFavorite
                )
                firestoreService.upsertImageHistory(item.userId, item.id, cloudDoc)
            }
            Result.success(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(userId: String, itemId: String, isFavorite: Boolean): Result<Unit> {
        return try {
            dao.updateFavorite(itemId, userId, isFavorite)
            if (imageProvider.isBackendConfigured) {
                imageProvider.updateFavorite(itemId, isFavorite)
            }
            if (firestoreService.isConfigured && userId.isNotBlank()) {
                firestoreService.toggleImageFavorite(userId, itemId, isFavorite)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteItem(userId: String, item: ImageHistoryItem): Result<Unit> {
        return try {
            ImageStorageHelper.deleteLocalFile(item.localFilePath)
            dao.deleteById(item.id, userId)
            if (imageProvider.isBackendConfigured) {
                imageProvider.deleteHistoryItem(item.id)
            }
            if (firestoreService.isConfigured && userId.isNotBlank()) {
                firestoreService.deleteImageHistory(userId, item.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncFromCloudAndBackend(userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        return try {
            if (imageProvider.isBackendConfigured) {
                imageProvider.fetchHistory(favoritesOnly = false).onSuccess { remoteItems ->
                    remoteItems.forEach { dto ->
                        val existing = dao.getById(dto.id, userId)
                        val merged = ImageHistoryItem(
                            id = dto.id,
                            userId = userId,
                            prompt = dto.prompt,
                            provider = dto.provider,
                            model = dto.model,
                            storageRef = dto.storageRef,
                            localFilePath = existing?.localFilePath,
                            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                            imageType = ImageHistoryType.fromWire(dto.imageType),
                            isFavorite = dto.isFavorite || (existing?.isFavorite == true),
                            style = dto.style.orEmpty(),
                            aspectRatio = dto.aspectRatio.orEmpty(),
                            mimeType = dto.mimeType,
                            width = dto.width,
                            height = dto.height,
                            projectId = dto.projectId,
                            parentImageId = dto.parentImageId,
                            processingMethod = dto.processingMethod.orEmpty()
                        )
                        dao.upsert(merged.toEntity())
                        if (dto.width != null ||
                            dto.height != null ||
                            dto.projectId != null ||
                            dto.parentImageId != null ||
                            !dto.processingMethod.isNullOrBlank()
                        ) {
                            projectRepository?.saveItemMetadata(
                                userId = userId,
                                itemId = dto.id,
                                meta = ImageExtendedMetadata(
                                    width = dto.width,
                                    height = dto.height,
                                    projectId = dto.projectId,
                                    parentImageId = dto.parentImageId,
                                    processingMethod = dto.processingMethod.orEmpty()
                                )
                            )
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToGallery(
        item: ImageHistoryItem,
        format: ImageExportFormat? = null
    ): Result<String> {
        val localPath = item.localFilePath
            ?: return Result.failure(IllegalStateException("No local image file available to save."))
        val targetFormat = format ?: when (item.mimeType.lowercase()) {
            "image/jpeg", "image/jpg" -> ImageExportFormat.JPG
            else -> ImageExportFormat.PNG
        }
        val filename = "AISuperHub_${item.id.take(12)}.${targetFormat.extension}"
        return ImageStorageHelper.exportToDeviceGallery(
            context = context,
            localFilePath = localPath,
            displayName = filename,
            mimeType = targetFormat.mimeType,
            format = targetFormat
        )
    }
}
