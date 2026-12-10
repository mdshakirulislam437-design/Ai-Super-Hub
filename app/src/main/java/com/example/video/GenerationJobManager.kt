package com.example.video

import android.content.Context
import com.example.image.SelectedImageSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class GenerationJobManager(
    private val context: Context,
    private val textToVideoProvider: TextToVideoProvider,
    private val imageToVideoProvider: ImageToVideoProvider,
    private val historyRepository: GenerationHistoryRepository,
    private val scope: CoroutineScope
) {
    private val activePollingJobs = ConcurrentHashMap<String, Job>()
    private val inFlightSubmissionKeys = ConcurrentHashMap.newKeySet<String>()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    suspend fun restoreActiveJobs(userId: String) {
        if (userId.isBlank()) return
        val pending = historyRepository.getActiveJobs(userId)
        for (job in pending) {
            if (job.isDemo) {
                startDemoSimulation(job)
            } else {
                startPolling(userId, job.generationId)
            }
        }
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
        useDemoMode: Boolean,
        onJobFinished: (VideoGenerationRecord) -> Unit = {}
    ): Result<VideoGenerationRecord> {
        val dedupeKey = "t2v:${userId}:${projectId}:${input.prompt.trim()}:${aspectRatio.wireId}"
        if (!inFlightSubmissionKeys.add(dedupeKey)) {
            return Result.failure(
                VideoServiceException("This video generation request is already in progress.", canRetry = false)
            )
        }
        _isSubmitting.value = true
        return try {
            if (useDemoMode) {
                val demoJob = createDemoRecord(
                    userId = userId,
                    projectId = projectId,
                    type = VideoGenerationType.TEXT_TO_VIDEO,
                    prompt = input.prompt.trim().ifBlank { input.sceneDescription.trim() },
                    sourceImage = "",
                    aspectRatio = aspectRatio,
                    durationSec = durationSec ?: 5,
                    quality = quality,
                    style = input.visualStyle
                )
                historyRepository.saveOrUpdate(demoJob)
                startDemoSimulation(demoJob, onJobFinished)
                Result.success(demoJob)
            } else {
                val submitted = textToVideoProvider.submitTextToVideo(
                    projectId = projectId,
                    input = input,
                    aspectRatio = aspectRatio,
                    durationSec = durationSec,
                    quality = quality,
                    providerId = providerId,
                    modelId = modelId
                ).getOrElse { return Result.failure(it) }

                val record = submitted.copy(userId = userId)
                val saved = historyRepository.saveOrUpdate(record)
                if (!saved.status.isTerminal) {
                    startPolling(userId, saved.generationId, onJobFinished)
                } else if (saved.status == VideoJobStatus.COMPLETED) {
                    finalizeCompletedRecord(userId, saved, onJobFinished)
                }
                Result.success(saved)
            }
        } finally {
            _isSubmitting.value = false
            inFlightSubmissionKeys.remove(dedupeKey)
        }
    }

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
        useDemoMode: Boolean,
        onJobFinished: (VideoGenerationRecord) -> Unit = {}
    ): Result<VideoGenerationRecord> {
        val dedupeKey = "i2v:${userId}:${projectId}:${image.name}:${motionInstructions.trim()}"
        if (!inFlightSubmissionKeys.add(dedupeKey)) {
            return Result.failure(
                VideoServiceException("This Image-to-Video request is already submitting.", canRetry = false)
            )
        }
        _isSubmitting.value = true
        return try {
            val effectivePrompt = prompt.trim()
                .ifBlank { motionInstructions.trim() }
                .ifBlank { cameraMovement.trim() }
            if (useDemoMode) {
                val demoJob = createDemoRecord(
                    userId = userId,
                    projectId = projectId,
                    type = VideoGenerationType.IMAGE_TO_VIDEO,
                    prompt = effectivePrompt,
                    sourceImage = (image.previewUriString?.takeIf { it.isNotBlank() } ?: image.name).take(500),
                    aspectRatio = aspectRatio,
                    durationSec = durationSec ?: 5,
                    quality = quality,
                    style = VideoStyle.CINEMATIC
                )
                historyRepository.saveOrUpdate(demoJob)
                startDemoSimulation(demoJob, onJobFinished)
                Result.success(demoJob)
            } else {
                val submitted = imageToVideoProvider.submitImageToVideo(
                    projectId = projectId,
                    image = image,
                    prompt = prompt,
                    motionInstructions = motionInstructions,
                    cameraMovement = cameraMovement,
                    aspectRatio = aspectRatio,
                    durationSec = durationSec,
                    quality = quality,
                    providerId = providerId,
                    modelId = modelId
                ).getOrElse { return Result.failure(it) }

                val record = submitted.copy(userId = userId)
                val saved = historyRepository.saveOrUpdate(record)
                if (!saved.status.isTerminal) {
                    startPolling(userId, saved.generationId, onJobFinished)
                } else if (saved.status == VideoJobStatus.COMPLETED) {
                    finalizeCompletedRecord(userId, saved, onJobFinished)
                }
                Result.success(saved)
            }
        } finally {
            _isSubmitting.value = false
            inFlightSubmissionKeys.remove(dedupeKey)
        }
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
        onSceneJobUpdated: (VideoGenerationRecord) -> Unit = {}
    ): Result<Pair<String, List<VideoGenerationRecord>>> {
        val dedupeKey = "sb:${userId}:${projectId}:${scenes.size}"
        if (!inFlightSubmissionKeys.add(dedupeKey)) {
            return Result.failure(
                VideoServiceException("Storyboard submission is already in progress.", canRetry = false)
            )
        }
        _isSubmitting.value = true
        return try {
            if (useDemoMode) {
                val storyboardId = scenes.firstOrNull()?.storyboardId ?: "default"
                val jobs = scenes.sortedBy { it.order }.map { scene ->
                    val demoJob = createDemoRecord(
                        userId = userId,
                        projectId = projectId,
                        type = VideoGenerationType.STORYBOARD,
                        prompt = scene.prompt,
                        sourceImage = scene.referenceImageUri.take(500),
                        aspectRatio = aspectRatio,
                        durationSec = scene.durationSec ?: 5,
                        quality = quality,
                        style = style,
                        storyboardId = storyboardId,
                        sceneOrder = scene.order
                    )
                    historyRepository.saveOrUpdate(demoJob)
                    startDemoSimulation(demoJob, onSceneJobUpdated)
                    demoJob
                }
                Result.success("individual_clips_demo" to jobs)
            } else {
                val (execMode, jobs) = textToVideoProvider.submitStoryboard(
                    projectId = projectId,
                    scenes = scenes,
                    sceneImages = sceneImages,
                    aspectRatio = aspectRatio,
                    quality = quality,
                    style = style,
                    providerId = providerId,
                    modelId = modelId
                ).getOrElse { return Result.failure(it) }

                val savedJobs = jobs.map { item ->
                    val saved = historyRepository.saveOrUpdate(item.copy(userId = userId))
                    if (!saved.status.isTerminal) {
                        startPolling(userId, saved.generationId, onSceneJobUpdated)
                    } else if (saved.status == VideoJobStatus.COMPLETED) {
                        finalizeCompletedRecord(userId, saved, onSceneJobUpdated)
                    }
                    saved
                }
                Result.success(execMode to savedJobs)
            }
        } finally {
            _isSubmitting.value = false
            inFlightSubmissionKeys.remove(dedupeKey)
        }
    }

    suspend fun cancelJob(userId: String, generationId: String): Result<VideoGenerationRecord> {
        val existing = historyRepository.getGeneration(userId, generationId)
            ?: return Result.failure(VideoServiceException("Video job not found."))
        if (existing.status == VideoJobStatus.COMPLETED) {
            return Result.failure(VideoServiceException("Completed jobs cannot be cancelled."))
        }
        activePollingJobs.remove(generationId)?.cancel()

        return if (existing.isDemo) {
            val cancelled = existing.copy(
                status = VideoJobStatus.CANCELLED,
                errorMessage = "Cancelled by user.",
                updatedAtMillis = System.currentTimeMillis()
            )
            Result.success(historyRepository.saveOrUpdate(cancelled))
        } else {
            val res = textToVideoProvider.cancelJob(generationId)
            res.mapCatching { updated ->
                historyRepository.saveOrUpdate(updated.copy(userId = userId))
            }
        }
    }

    fun startPolling(
        userId: String,
        generationId: String,
        onJobFinished: (VideoGenerationRecord) -> Unit = {}
    ) {
        if (activePollingJobs.containsKey(generationId)) return
        val job = scope.launch {
            var transientFailures = 0
            try {
                while (true) {
                    delay(4_500L)
                    val current = historyRepository.getGeneration(userId, generationId) ?: break
                    if (current.status.isTerminal) break

                    val pollRes = textToVideoProvider.pollJob(generationId)
                    if (pollRes.isSuccess) {
                        transientFailures = 0
                        val polled = pollRes.getOrThrow().copy(
                            userId = userId,
                            createdAtMillis = current.createdAtMillis,
                            localVideoPath = current.localVideoPath
                        )
                        val saved = historyRepository.saveOrUpdate(polled)
                        if (saved.status == VideoJobStatus.COMPLETED) {
                            finalizeCompletedRecord(userId, saved, onJobFinished)
                            break
                        } else if (saved.status.isTerminal) {
                            onJobFinished(saved)
                            break
                        }
                    } else {
                        transientFailures += 1
                        if (transientFailures >= 6) {
                            val errMsg = pollRes.exceptionOrNull()?.message
                                ?: "Lost connection while polling generation status."
                            val failed = current.copy(
                                status = VideoJobStatus.FAILED,
                                errorMessage = errMsg,
                                updatedAtMillis = System.currentTimeMillis()
                            )
                            val saved = historyRepository.saveOrUpdate(failed)
                            onJobFinished(saved)
                            break
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Job cancelled or ViewModel cleared cleanly
            } finally {
                activePollingJobs.remove(generationId)
            }
        }
        activePollingJobs[generationId] = job
    }

    private suspend fun finalizeCompletedRecord(
        userId: String,
        record: VideoGenerationRecord,
        onJobFinished: (VideoGenerationRecord) -> Unit
    ) {
        var finalRecord = record
        if (record.generatedVideoUri.startsWith("/api/v1/videos/assets/") && record.localVideoPath.isNullOrBlank()) {
            val dlRes = textToVideoProvider.downloadAssetToStorage(record.generationId, context)
            dlRes.onSuccess { localPath ->
                finalRecord = historyRepository.saveOrUpdate(
                    record.copy(localVideoPath = localPath)
                )
            }
        }
        if (finalRecord.projectId.isNotBlank()) {
            historyRepository.attachGenerationToProject(
                userId = userId,
                projectId = finalRecord.projectId,
                record = finalRecord,
                addToTimeline = true
            )
        }
        onJobFinished(finalRecord)
    }

    private fun startDemoSimulation(
        initial: VideoGenerationRecord,
        onJobFinished: (VideoGenerationRecord) -> Unit = {}
    ) {
        if (activePollingJobs.containsKey(initial.generationId)) return
        val job = scope.launch {
            try {
                delay(700L)
                val submitting = historyRepository.saveOrUpdate(
                    initial.copy(status = VideoJobStatus.SUBMITTING)
                )
                delay(900L)
                val processing = historyRepository.saveOrUpdate(
                    submitting.copy(status = VideoJobStatus.PROCESSING)
                )
                delay(1600L)
                val completed = historyRepository.saveOrUpdate(
                    processing.copy(
                        status = VideoJobStatus.COMPLETED,
                        generatedVideoUri = "demo://video/${processing.generationId}",
                        resolution = when (processing.aspectRatio) {
                            VideoAspectRatio.PORTRAIT_9_16 -> "720x1280 (Demo)"
                            VideoAspectRatio.SQUARE_1_1 -> "720x720 (Demo)"
                            VideoAspectRatio.PORTRAIT_4_5 -> "720x900 (Demo)"
                            else -> "1280x720 (Demo)"
                        }
                    )
                )
                if (completed.projectId.isNotBlank()) {
                    historyRepository.attachGenerationToProject(
                        userId = completed.userId,
                        projectId = completed.projectId,
                        record = completed,
                        addToTimeline = true
                    )
                }
                onJobFinished(completed)
            } catch (_: CancellationException) {
                // Cancelled cleanly
            } finally {
                activePollingJobs.remove(initial.generationId)
            }
        }
        activePollingJobs[initial.generationId] = job
    }

    private fun createDemoRecord(
        userId: String,
        projectId: String,
        type: VideoGenerationType,
        prompt: String,
        sourceImage: String,
        aspectRatio: VideoAspectRatio,
        durationSec: Int,
        quality: String,
        style: VideoStyle,
        storyboardId: String? = null,
        sceneOrder: Int? = null
    ): VideoGenerationRecord {
        val now = System.currentTimeMillis()
        val id = "demo_vg_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return VideoGenerationRecord(
            generationId = id,
            userId = userId,
            projectId = projectId,
            storyboardId = storyboardId,
            sceneOrder = sceneOrder,
            provider = "demo_mode",
            model = "demo-preview-simulator",
            generationType = type,
            prompt = prompt,
            sourceImage = sourceImage,
            generatedVideoUri = "",
            localVideoPath = null,
            thumbnailUri = sourceImage,
            aspectRatio = aspectRatio,
            quality = quality,
            style = style,
            durationSec = durationSec,
            resolution = null,
            progressPercent = null, // Honest: no fake numeric percentage invented
            status = VideoJobStatus.QUEUED,
            supportsCancel = true,
            isDemo = true,
            createdAtMillis = now,
            updatedAtMillis = now
        )
    }

    fun clearAllActiveJobs() {
        activePollingJobs.values.forEach { it.cancel() }
        activePollingJobs.clear()
        inFlightSubmissionKeys.clear()
    }
}
