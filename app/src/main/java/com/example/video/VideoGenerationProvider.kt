package com.example.video

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import com.example.image.SelectedImageSource
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.ChatApiFactory
import com.example.network.ChatApiResponse
import com.example.network.ImageToVideoApiRequest
import com.example.network.StoryboardApiRequest
import com.example.network.StoryboardSceneApiItem
import com.example.network.UnauthenticatedBackendAuthProvider
import com.example.network.VideoApiFactory
import com.example.network.VideoApiService
import com.example.network.VideoGenerateApiRequest
import com.example.network.VideoGenerationJobApiDto
import com.example.network.VideoPromptEnhanceApiRequest
import com.example.network.VideoProviderCapabilityDto
import com.example.service.AIConfigurationService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class VideoServiceException(
    override val message: String,
    val isConfigurationIssue: Boolean = false,
    val canRetry: Boolean = true,
    val errorCode: String? = null
) : Exception(message)

interface VideoGenerationProvider {
    val isBackendConfigured: Boolean
    suspend fun fetchCapabilities(): Result<Pair<Boolean, List<VideoProviderCapabilityInfo>>>
    suspend fun pollJob(jobId: String): Result<VideoGenerationRecord>
    suspend fun cancelJob(jobId: String): Result<VideoGenerationRecord>
    suspend fun downloadAssetToStorage(generationId: String, context: Context): Result<String>
    suspend fun enhancePrompt(
        prompt: String,
        mode: PromptEnhanceMode,
        targetLanguage: String?,
        providerId: String,
        modelId: String?
    ): Result<PromptEnhanceResult>
}

interface TextToVideoProvider : VideoGenerationProvider {
    suspend fun submitTextToVideo(
        projectId: String,
        input: TextToVideoPromptInput,
        aspectRatio: VideoAspectRatio,
        durationSec: Int?,
        quality: String,
        providerId: String,
        modelId: String?
    ): Result<VideoGenerationRecord>

    suspend fun submitStoryboard(
        projectId: String,
        scenes: List<StoryboardScene>,
        sceneImages: Map<String, SelectedImageSource>,
        aspectRatio: VideoAspectRatio,
        quality: String,
        style: VideoStyle,
        providerId: String,
        modelId: String?
    ): Result<Pair<String, List<VideoGenerationRecord>>>
}

interface ImageToVideoProvider : VideoGenerationProvider {
    suspend fun submitImageToVideo(
        projectId: String,
        image: SelectedImageSource,
        prompt: String,
        motionInstructions: String,
        cameraMovement: String,
        aspectRatio: VideoAspectRatio,
        durationSec: Int?,
        quality: String,
        providerId: String,
        modelId: String?
    ): Result<VideoGenerationRecord>
}

class BackendVideoGenerationProvider(
    private val context: Context? = null,
    config: BackendConfiguration = BackendConfiguration(),
    private val authProvider: BackendAuthProvider = UnauthenticatedBackendAuthProvider(),
    private val apiServiceOverride: VideoApiService? = null,
    private val networkChecker: (() -> Boolean)? = null,
    private val configService: AIConfigurationService = AIConfigurationService(config)
) : TextToVideoProvider, ImageToVideoProvider {

    override val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured || apiServiceOverride != null

    private val apiService: VideoApiService? by lazy {
        apiServiceOverride ?: VideoApiFactory.create(configService.currentConfig, authProvider)
    }

    override suspend fun fetchCapabilities(): Result<Pair<Boolean, List<VideoProviderCapabilityInfo>>> =
        withContext(Dispatchers.IO) {
            val service = apiService ?: return@withContext Result.success(
                false to VideoProviderRegistry.defaultUnconfiguredCapabilities()
            )
            if (!hasNetworkConnection()) {
                return@withContext Result.failure(
                    VideoServiceException(
                        message = "Internet connection unavailable.",
                        isConfigurationIssue = false,
                        canRetry = true,
                        errorCode = "INTERNET_UNAVAILABLE"
                    )
                )
            }
            try {
                val res = service.getCapabilities()
                val body = res.body()
                if (res.isSuccessful && body?.success == true) {
                    Result.success(
                        body.promptEnhanceAvailable to VideoProviderRegistry.fromBackendDtos(body.providers)
                    )
                } else {
                    Result.failure(mapHttpError(res, "Unable to fetch video provider capabilities."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    override suspend fun submitTextToVideo(
        projectId: String,
        input: TextToVideoPromptInput,
        aspectRatio: VideoAspectRatio,
        durationSec: Int?,
        quality: String,
        providerId: String,
        modelId: String?
    ): Result<VideoGenerationRecord> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val req = VideoGenerateApiRequest(
                projectId = projectId,
                prompt = input.prompt.trim().ifBlank { input.sceneDescription.trim() },
                sceneDescription = input.sceneDescription.trim().ifBlank { null },
                subject = input.subject.trim().ifBlank { null },
                environment = input.environment.trim().ifBlank { null },
                lighting = input.lighting.trim().ifBlank { null },
                cameraMovement = input.cameraMovement.trim().ifBlank { null },
                visualStyle = input.visualStyle.wireId,
                customStyle = input.customStyle.trim().ifBlank { null },
                motionDescription = input.motionDescription.trim().ifBlank { null },
                durationSec = durationSec,
                aspectRatio = aspectRatio.wireId,
                quality = quality,
                provider = providerId,
                model = modelId
            )
            val res = service.submitTextToVideo(req)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body.job.toDomain())
            } else {
                Result.failure(mapHttpError(res, "Unable to submit Text-to-Video generation."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun submitImageToVideo(
        projectId: String,
        image: SelectedImageSource,
        prompt: String,
        motionInstructions: String,
        cameraMovement: String,
        aspectRatio: VideoAspectRatio,
        durationSec: Int?,
        quality: String,
        providerId: String,
        modelId: String?
    ): Result<VideoGenerationRecord> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val encoded = Base64.encodeToString(image.bytes, Base64.NO_WRAP)
            val req = ImageToVideoApiRequest(
                projectId = projectId,
                prompt = prompt.trim().ifBlank { null },
                motionInstructions = motionInstructions.trim().ifBlank { null },
                cameraMovement = cameraMovement.trim().ifBlank { null },
                imageBase64 = encoded,
                mimeType = image.mimeType,
                sourceImageRef = (image.previewUriString?.takeIf { it.isNotBlank() } ?: image.name).take(500),
                durationSec = durationSec,
                aspectRatio = aspectRatio.wireId,
                quality = quality,
                provider = providerId,
                model = modelId
            )
            val res = service.submitImageToVideo(req)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body.job.toDomain())
            } else {
                Result.failure(mapHttpError(res, "Unable to submit Image-to-Video generation."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun submitStoryboard(
        projectId: String,
        scenes: List<StoryboardScene>,
        sceneImages: Map<String, SelectedImageSource>,
        aspectRatio: VideoAspectRatio,
        quality: String,
        style: VideoStyle,
        providerId: String,
        modelId: String?
    ): Result<Pair<String, List<VideoGenerationRecord>>> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val req = StoryboardApiRequest(
                projectId = projectId,
                aspectRatio = aspectRatio.wireId,
                quality = quality,
                visualStyle = style.wireId,
                provider = providerId,
                model = modelId,
                scenes = scenes.sortedBy { it.order }.map { scene ->
                    val img = sceneImages[scene.sceneId]
                    StoryboardSceneApiItem(
                        sceneId = scene.sceneId,
                        order = scene.order,
                        prompt = scene.prompt,
                        motionInstructions = scene.motionInstructions.trim().ifBlank { null },
                        imageBase64 = img?.let { Base64.encodeToString(it.bytes, Base64.NO_WRAP) },
                        mimeType = img?.mimeType,
                        sourceImageRef = scene.referenceImageUri.take(500).ifBlank { null },
                        durationSec = scene.durationSec
                    )
                }
            )
            val res = service.submitStoryboard(req)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body.executionMode to body.jobs.map { it.toDomain() })
            } else {
                Result.failure(mapHttpError(res, "Unable to submit storyboard generation."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun pollJob(jobId: String): Result<VideoGenerationRecord> =
        withContext(Dispatchers.IO) {
            val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
            try {
                val res = service.pollJob(jobId)
                val body = res.body()
                if (res.isSuccessful && body?.success == true) {
                    Result.success(body.job.toDomain())
                } else {
                    Result.failure(mapHttpError(res, "Unable to check video job status."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    override suspend fun cancelJob(jobId: String): Result<VideoGenerationRecord> =
        withContext(Dispatchers.IO) {
            val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
            try {
                val res = service.cancelJob(jobId)
                val body = res.body()
                if (res.isSuccessful && body?.success == true) {
                    Result.success(body.job.toDomain())
                } else {
                    Result.failure(mapHttpError(res, "Cancellation failed."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    override suspend fun downloadAssetToStorage(
        generationId: String,
        context: Context
    ): Result<String> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val res: Response<ResponseBody> = service.downloadAsset(generationId)
            val body = res.body()
            if (res.isSuccessful && body != null) {
                VideoStorageHelper.saveStreamToAppStorage(context, generationId, body)
            } else {
                Result.failure(mapHttpError(res, "Failed to download generated video."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun enhancePrompt(
        prompt: String,
        mode: PromptEnhanceMode,
        targetLanguage: String?,
        providerId: String,
        modelId: String?
    ): Result<PromptEnhanceResult> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val res = service.enhancePrompt(
                VideoPromptEnhanceApiRequest(
                    prompt = prompt,
                    mode = mode.wireId,
                    targetLanguage = targetLanguage,
                    provider = providerId,
                    model = modelId
                )
            )
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(
                    PromptEnhanceResult(
                        originalPrompt = body.originalPrompt.ifBlank { prompt },
                        enhancedPrompt = body.enhancedPrompt.ifBlank { prompt },
                        mode = PromptEnhanceMode.fromWire(body.mode),
                        provider = body.provider,
                        model = body.model
                    )
                )
            } else {
                Result.failure(mapHttpError(res, "Unable to enhance video prompt."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    private fun requireConfiguredService(): Result<VideoApiService> {
        val service = apiService
        if (service == null) {
            return Result.failure(
                VideoServiceException(
                    message = "Video AI backend is not connected. Demo Mode is active.",
                    isConfigurationIssue = true,
                    canRetry = false,
                    errorCode = "BACKEND_NOT_CONFIGURED"
                )
            )
        }
        if (!hasNetworkConnection()) {
            return Result.failure(
                VideoServiceException(
                    message = "Internet connection unavailable. Please check your connection and retry.",
                    isConfigurationIssue = false,
                    canRetry = true,
                    errorCode = "INTERNET_UNAVAILABLE"
                )
            )
        }
        return Result.success(service)
    }

    private fun mapHttpError(response: Response<*>, fallbackMessage: String): VideoServiceException {
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull()
        val payloadErr = if (!rawErr.isNullOrBlank()) {
            runCatching {
                ChatApiFactory.moshi.adapter(ChatApiResponse::class.java).fromJson(rawErr)?.error
            }.getOrNull()
        } else {
            null
        }
        val code = payloadErr?.code
        val detail = payloadErr?.message ?: fallbackMessage
        val isConfig = response.code() == 503 ||
            code in setOf("PROVIDER_NOT_CONFIGURED", "NO_AI_PROVIDER", "INVALID_CONFIG")
        val userMsg = when {
            response.code() == 401 -> "Authentication required. Please sign in again."
            response.code() == 403 -> "Access denied for this video job."
            response.code() == 429 -> "Video generation limit reached. Please wait and try again."
            isConfig -> detail
            else -> detail
        }
        return VideoServiceException(
            message = userMsg,
            isConfigurationIssue = isConfig,
            canRetry = response.code() != 400 && response.code() != 403 && response.code() != 413,
            errorCode = code
        )
    }

    private fun mapException(err: Throwable): VideoServiceException = when (err) {
        is SocketTimeoutException -> VideoServiceException(
            message = "Video request timed out while waiting for the backend.",
            canRetry = true,
            errorCode = "REQUEST_TIMEOUT"
        )
        is UnknownHostException, is ConnectException, is IOException -> VideoServiceException(
            message = "Video AI server is unreachable right now.",
            canRetry = true,
            errorCode = "BACKEND_UNAVAILABLE"
        )
        else -> VideoServiceException(
            message = err.message ?: "Unexpected video service error.",
            canRetry = true
        )
    }

    private fun hasNetworkConnection(): Boolean {
        networkChecker?.let { return it.invoke() }
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

fun VideoGenerationJobApiDto.toDomain(): VideoGenerationRecord {
    val now = System.currentTimeMillis()
    return VideoGenerationRecord(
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
        thumbnailUri = thumbnailUri,
        aspectRatio = VideoAspectRatio.fromWire(aspectRatio),
        quality = quality,
        style = VideoStyle.fromWire(style),
        durationSec = duration,
        resolution = resolution,
        progressPercent = progressPercent,
        status = VideoJobStatus.fromWire(status),
        supportsCancel = supportsCancel,
        isDemo = isDemo,
        errorMessage = errorMessage,
        createdAtMillis = now,
        updatedAtMillis = now,
        syncPending = false
    )
}

object VideoProviderRegistry {

    fun defaultUnconfiguredCapabilities(): List<VideoProviderCapabilityInfo> = listOf(
        VideoProviderCapabilityInfo(
            providerId = "gemini",
            displayName = "Google Gemini (Veo)",
            available = false,
            configurationStatus = "Provider credentials not configured",
            supportsTextToVideo = true,
            supportsImageToVideo = true,
            supportsMultiSceneStoryboard = false,
            supportsJobCancellation = false,
            supportsPromptEnhance = false,
            reportsProgress = false,
            textToVideoModels = emptyList(),
            imageToVideoModels = emptyList(),
            supportedAspectRatios = listOf("16:9", "9:16"),
            supportedDurationsSec = listOf(5, 6, 8),
            supportedQualities = listOf("standard", "high"),
            supportedStyles = VideoStyle.entries.map { it.wireId }
        )
    )

    fun fromBackendDtos(dtos: List<VideoProviderCapabilityDto>): List<VideoProviderCapabilityInfo> {
        if (dtos.isEmpty()) return defaultUnconfiguredCapabilities()
        return dtos.map { dto ->
            VideoProviderCapabilityInfo(
                providerId = dto.providerId.lowercase(),
                displayName = dto.displayName,
                available = dto.available,
                configurationStatus = dto.configurationStatus.ifBlank {
                    if (dto.available) "Available" else "Configuration Required"
                },
                supportsTextToVideo = dto.supportsTextToVideo,
                supportsImageToVideo = dto.supportsImageToVideo,
                supportsMultiSceneStoryboard = dto.supportsMultiSceneStoryboard,
                supportsJobCancellation = dto.supportsJobCancellation,
                supportsPromptEnhance = dto.supportsPromptEnhance,
                reportsProgress = dto.reportsProgress,
                textToVideoModels = dto.textToVideoModels,
                imageToVideoModels = dto.imageToVideoModels,
                supportedAspectRatios = dto.supportedAspectRatios,
                supportedDurationsSec = dto.supportedDurationsSec,
                supportedQualities = dto.supportedQualities,
                supportedStyles = dto.supportedStyles,
                pricingNote = dto.pricingNote
            )
        }
    }

    fun hasAvailableProvider(
        mode: VideoGenerationType,
        capabilities: List<VideoProviderCapabilityInfo>
    ): Boolean = capabilities.any { cap ->
        cap.available && when (mode) {
            VideoGenerationType.TEXT_TO_VIDEO -> cap.supportsTextToVideo && cap.textToVideoModels.isNotEmpty()
            VideoGenerationType.IMAGE_TO_VIDEO -> cap.supportsImageToVideo && cap.imageToVideoModels.isNotEmpty()
            VideoGenerationType.STORYBOARD -> cap.supportsTextToVideo && cap.textToVideoModels.isNotEmpty()
        }
    }

    fun aspectRatiosFor(
        providerId: String,
        capabilities: List<VideoProviderCapabilityInfo>
    ): List<VideoAspectRatio> {
        val active = resolveScope(providerId, capabilities)
        val raw = active.flatMap { it.supportedAspectRatios }.distinct()
        val mapped = raw.mapNotNull { w -> VideoAspectRatio.entries.firstOrNull { it.wireId == w } }
        return mapped.ifEmpty { listOf(VideoAspectRatio.LANDSCAPE_16_9, VideoAspectRatio.PORTRAIT_9_16) }
    }

    fun durationsFor(
        providerId: String,
        capabilities: List<VideoProviderCapabilityInfo>
    ): List<Int> = resolveScope(providerId, capabilities)
        .flatMap { it.supportedDurationsSec }
        .distinct()
        .sorted()

    fun qualitiesFor(
        providerId: String,
        capabilities: List<VideoProviderCapabilityInfo>
    ): List<String> = resolveScope(providerId, capabilities)
        .flatMap { it.supportedQualities }
        .distinct()

    fun modelsFor(
        providerId: String,
        mode: VideoGenerationType,
        capabilities: List<VideoProviderCapabilityInfo>
    ): List<String> {
        if (providerId == "auto") return emptyList()
        val cap = capabilities.firstOrNull { it.providerId.equals(providerId, ignoreCase = true) }
            ?: return emptyList()
        return when (mode) {
            VideoGenerationType.IMAGE_TO_VIDEO -> cap.imageToVideoModels
            else -> cap.textToVideoModels
        }
    }

    private fun resolveScope(
        providerId: String,
        capabilities: List<VideoProviderCapabilityInfo>
    ): List<VideoProviderCapabilityInfo> {
        if (providerId == "auto") {
            val available = capabilities.filter { it.available }
            return available.ifEmpty { capabilities }
        }
        return capabilities.filter { it.providerId.equals(providerId, ignoreCase = true) }
            .ifEmpty { capabilities }
    }
}
