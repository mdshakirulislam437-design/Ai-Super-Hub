package com.example.video

import com.example.data.local.StoryboardSceneDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.image.SelectedImageSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class VideoGenerationRepository(
    private val textToVideoProvider: TextToVideoProvider,
    private val imageToVideoProvider: ImageToVideoProvider,
    private val historyRepository: GenerationHistoryRepository,
    private val projectRepository: VideoProjectRepository,
    private val jobManager: GenerationJobManager,
    private val storyboardDao: StoryboardSceneDao
) {
    val isBackendConfigured: Boolean
        get() = textToVideoProvider.isBackendConfigured

    suspend fun fetchCapabilities(): Result<Pair<Boolean, List<VideoProviderCapabilityInfo>>> =
        textToVideoProvider.fetchCapabilities()

    fun observeHistory(userId: String): Flow<List<VideoGenerationRecord>> =
        historyRepository.observeAllGenerations(userId)

    fun observeProjectGenerations(userId: String, projectId: String): Flow<List<VideoGenerationRecord>> =
        historyRepository.observeProjectGenerations(userId, projectId)

    fun observeGeneration(userId: String, generationId: String): Flow<VideoGenerationRecord?> =
        historyRepository.observeGeneration(userId, generationId)

    suspend fun syncHistory(userId: String): Result<Unit> =
        historyRepository.syncWithCloud(userId)

    suspend fun restoreActiveJobs(userId: String) {
        jobManager.restoreActiveJobs(userId)
    }

    suspend fun submitTextToVideo(
        userId: String,
        projectId: String,
        input: TextToVideoPromptInput,
        aspectRatio: VideoAspectRatio,
        durationSec: Int?,
        quality: String,
        providerId: String,
        modelId: String?,
        useDemoMode: Boolean
    ): Result<VideoGenerationRecord> = jobManager.submitTextToVideo(
        userId = userId,
        projectId = projectId,
        input = input,
        aspectRatio = aspectRatio,
        durationSec = durationSec,
        quality = quality,
        providerId = providerId,
        modelId = modelId,
        useDemoMode = useDemoMode
    )

    suspend fun submitImageToVideo(
        userId: String,
        projectId: String,
        image: SelectedImageSource,
        prompt: String,
        motionInstructions: String,
        cameraMovement: String,
        aspectRatio: VideoAspectRatio,
        durationSec: Int?,
        quality: String,
        providerId: String,
        modelId: String?,
        useDemoMode: Boolean
    ): Result<VideoGenerationRecord> = jobManager.submitImageToVideo(
        userId = userId,
        projectId = projectId,
        image = image,
        prompt = prompt,
        motionInstructions = motionInstructions,
        cameraMovement = cameraMovement,
        aspectRatio = aspectRatio,
        durationSec = durationSec,
        quality = quality,
        providerId = providerId,
        modelId = modelId,
        useDemoMode = useDemoMode
    )

    suspend fun cancelJob(userId: String, generationId: String): Result<VideoGenerationRecord> =
        jobManager.cancelJob(userId, generationId)

    suspend fun deleteGeneration(userId: String, generationId: String): Result<Unit> =
        historyRepository.deleteGeneration(userId, generationId)

    suspend fun saveGenerationToProject(
        userId: String,
        projectId: String,
        generationId: String,
        addToTimeline: Boolean
    ): Result<VideoProject> {
        val rec = historyRepository.getGeneration(userId, generationId)
            ?: return Result.failure(IllegalStateException("Video generation not found."))
        return historyRepository.attachGenerationToProject(
            userId = userId,
            projectId = projectId,
            record = rec,
            addToTimeline = addToTimeline
        )
    }

    suspend fun enhancePrompt(
        prompt: String,
        mode: PromptEnhanceMode,
        targetLanguage: String?,
        providerId: String,
        modelId: String?,
        backendPromptEnhanceAvailable: Boolean
    ): Result<PromptEnhanceResult> {
        val clean = prompt.trim()
        if (clean.isBlank()) {
            return Result.failure(VideoServiceException("Please enter a prompt first."))
        }
        if (backendPromptEnhanceAvailable && isBackendConfigured) {
            return textToVideoProvider.enhancePrompt(
                prompt = clean,
                mode = mode,
                targetLanguage = targetLanguage,
                providerId = providerId,
                modelId = modelId
            )
        }
        // Offline / Demo local prompt assistant helper — always preserves originalPrompt
        val refined = when (mode) {
            PromptEnhanceMode.ENHANCE ->
                "$clean, rich lighting, natural depth of field, smooth camera tracking shot"
            PromptEnhanceMode.SIMPLIFY ->
                clean.split(".", ",", ";").firstOrNull()?.trim().orEmpty().ifBlank { clean }
            PromptEnhanceMode.CINEMATIC ->
                "Cinematic wide shot of $clean, golden hour lighting, volumetric mist, smooth dolly push-in, 35mm film color grade"
            PromptEnhanceMode.REALISTIC ->
                "Documentary-style realistic video of $clean, natural daylight, authentic motion, handheld steadicam feel"
            PromptEnhanceMode.TRANSLATE ->
                "[Demo Prompt Assistant — connect backend LLM for full translation] $clean"
        }
        return Result.success(
            PromptEnhanceResult(
                originalPrompt = clean,
                enhancedPrompt = refined,
                mode = mode,
                provider = "demo_assistant",
                model = "local-template"
            )
        )
    }

    // Storyboard management
    fun observeStoryboardScenes(userId: String, storyboardId: String = "default"): Flow<List<StoryboardScene>> =
        storyboardDao.observeScenes(userId, storyboardId).map { list -> list.map { it.toDomain() } }

    suspend fun addStoryboardScene(
        userId: String,
        prompt: String,
        motionInstructions: String = "",
        referenceImageUri: String = "",
        durationSec: Int? = 5,
        storyboardId: String = "default"
    ): StoryboardScene {
        val existing = storyboardDao.getScenes(userId, storyboardId).map { it.toDomain() }
        val nextOrder = (existing.maxOfOrNull { it.order } ?: -1) + 1
        val scene = StoryboardScene(
            sceneId = "sc_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            storyboardId = storyboardId,
            order = nextOrder,
            prompt = prompt.trim(),
            motionInstructions = motionInstructions.trim(),
            referenceImageUri = referenceImageUri.take(500),
            durationSec = durationSec,
            status = VideoJobStatus.DRAFT
        )
        storyboardDao.upsert(scene.toEntity(userId))
        return scene
    }

    suspend fun updateStoryboardScene(userId: String, scene: StoryboardScene) {
        storyboardDao.upsert(scene.toEntity(userId))
    }

    suspend fun duplicateStoryboardScene(userId: String, sceneId: String, storyboardId: String = "default") {
        val list = storyboardDao.getScenes(userId, storyboardId).map { it.toDomain() }.toMutableList()
        val idx = list.indexOfFirst { it.sceneId == sceneId }
        if (idx < 0) return
        val source = list[idx]
        val copy = source.copy(
            sceneId = "sc_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            linkedGenerationId = null,
            status = VideoJobStatus.DRAFT,
            generatedVideoUri = "",
            localVideoPath = null
        )
        list.add(idx + 1, copy)
        val reindexed = list.mapIndexed { i, item -> item.copy(order = i) }
        storyboardDao.replaceStoryboard(userId, storyboardId, reindexed.map { it.toEntity(userId) })
    }

    suspend fun moveStoryboardScene(
        userId: String,
        sceneId: String,
        delta: Int,
        storyboardId: String = "default"
    ) {
        val list = storyboardDao.getScenes(userId, storyboardId).map { it.toDomain() }.toMutableList()
        val idx = list.indexOfFirst { it.sceneId == sceneId }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        val item = list.removeAt(idx)
        list.add(target, item)
        val reindexed = list.mapIndexed { i, s -> s.copy(order = i) }
        storyboardDao.replaceStoryboard(userId, storyboardId, reindexed.map { it.toEntity(userId) })
    }

    suspend fun deleteStoryboardScene(userId: String, sceneId: String, storyboardId: String = "default") {
        val list = storyboardDao.getScenes(userId, storyboardId)
            .map { it.toDomain() }
            .filterNot { it.sceneId == sceneId }
        val reindexed = list.mapIndexed { i, s -> s.copy(order = i) }
        storyboardDao.replaceStoryboard(userId, storyboardId, reindexed.map { it.toEntity(userId) })
    }

    suspend fun submitStoryboard(
        userId: String,
        projectId: String,
        scenes: List<StoryboardScene>,
        sceneImages: Map<String, SelectedImageSource>,
        aspectRatio: VideoAspectRatio,
        quality: String,
        style: VideoStyle,
        providerId: String,
        modelId: String?,
        useDemoMode: Boolean,
        storyboardId: String = "default"
    ): Result<Pair<String, List<VideoGenerationRecord>>> {
        val ordered = scenes.sortedBy { it.order }
        val res = jobManager.submitStoryboard(
            userId = userId,
            projectId = projectId,
            scenes = ordered,
            sceneImages = sceneImages,
            aspectRatio = aspectRatio,
            quality = quality,
            style = style,
            providerId = providerId,
            modelId = modelId,
            useDemoMode = useDemoMode
        ) { finished ->
            // Note: scene status syncs cleanly via updateSceneFromJob in ViewModel/Observer
        }
        res.onSuccess { (_, jobs) ->
            val updatedScenes = ordered.mapIndexed { idx, scene ->
                val matchedJob = jobs.getOrNull(idx)
                if (matchedJob != null) {
                    scene.copy(
                        linkedGenerationId = matchedJob.generationId,
                        status = matchedJob.status,
                        generatedVideoUri = matchedJob.generatedVideoUri,
                        localVideoPath = matchedJob.localVideoPath,
                        isDemo = matchedJob.isDemo
                    )
                } else {
                    scene
                }
            }
            storyboardDao.replaceStoryboard(userId, storyboardId, updatedScenes.map { it.toEntity(userId) })
        }
        return res
    }

    suspend fun syncScenesWithGenerations(
        userId: String,
        generations: List<VideoGenerationRecord>,
        storyboardId: String = "default"
    ) {
        val scenes = storyboardDao.getScenes(userId, storyboardId).map { it.toDomain() }
        if (scenes.isEmpty()) return
        val byId = generations.associateBy { it.generationId }
        var changed = false
        val next = scenes.map { scene ->
            val job = scene.linkedGenerationId?.let { byId[it] }
            if (job != null && (job.status != scene.status ||
                    job.generatedVideoUri != scene.generatedVideoUri ||
                    job.localVideoPath != scene.localVideoPath)
            ) {
                changed = true
                scene.copy(
                    status = job.status,
                    generatedVideoUri = job.generatedVideoUri,
                    localVideoPath = job.localVideoPath,
                    isDemo = job.isDemo
                )
            } else {
                scene
            }
        }
        if (changed) {
            storyboardDao.upsertAll(next.map { it.toEntity(userId) })
        }
    }

    suspend fun combineCompletedScenesIntoProject(
        userId: String,
        projectId: String,
        storyboardId: String = "default"
    ): Result<VideoProject> {
        val project = projectRepository.getProject(userId, projectId)
            ?: return Result.failure(IllegalStateException("Target video project not found."))
        val scenes = storyboardDao.getScenes(userId, storyboardId)
            .map { it.toDomain() }
            .sortedBy { it.order }
        val completed = scenes.filter { it.status == VideoJobStatus.COMPLETED && !it.linkedGenerationId.isNullOrBlank() }
        if (completed.isEmpty()) {
            return Result.failure(IllegalStateException("Generate and complete at least one scene before combining into a project."))
        }

        val clips = completed.map { scene ->
            val sourceRef = (scene.localVideoPath ?: scene.generatedVideoUri)
                .ifBlank { "generation://${scene.linkedGenerationId}" }
                .take(300)
            VideoClipRef(
                clipId = scene.linkedGenerationId!!,
                sourceRef = sourceRef,
                trimStartMs = 0L,
                trimEndMs = (scene.durationSec ?: 5) * 1000L
            )
        }
        val mergedClips = (project.videoClips + clips).distinctBy { it.clipId }
        val totalMs = mergedClips.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(0L) }
        val thumb = project.thumbnailUri.ifBlank {
            completed.firstOrNull { it.referenceImageUri.isNotBlank() }?.referenceImageUri.orEmpty()
        }
        val updated = project.copy(
            videoClips = mergedClips,
            duration = totalMs,
            thumbnailUri = thumb.take(500),
            projectStatus = VideoProjectStatus.COMPLETED
        )
        return projectRepository.saveProject(updated)
    }

    fun clearActiveJobs() {
        jobManager.clearAllActiveJobs()
    }
}
