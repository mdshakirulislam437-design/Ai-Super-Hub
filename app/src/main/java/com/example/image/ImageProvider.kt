package com.example.image

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.ChatApiFactory
import com.example.network.ImageAnalysisFollowUpDto
import com.example.network.ImageAnalyzeApiRequest
import com.example.network.ImageAnalyzeApiResponse
import com.example.network.ImageApiFactory
import com.example.network.ImageApiService
import com.example.network.ImageBackgroundRemoveApiRequest
import com.example.network.ImageBackgroundRemoveApiResponse
import com.example.network.ImageCapabilitiesApiResponse
import com.example.network.ImageEditApiRequest
import com.example.network.ImageEditApiResponse
import com.example.network.ImageFavoriteUpdateRequest
import com.example.network.ImageGenerateApiRequest
import com.example.network.ImageGenerateApiResponse
import com.example.network.ImageHistoryItemDto
import com.example.network.ImageJobDto
import com.example.network.ImageUpscaleApiRequest
import com.example.network.ImageUpscaleApiResponse
import com.example.network.ImageVariationsApiRequest
import com.example.network.ImageVariationsApiResponse
import com.example.network.UnauthenticatedBackendAuthProvider
import com.example.service.AIConfigurationService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ImageServiceException(
    override val message: String,
    val isConfigurationIssue: Boolean = false,
    val canRetry: Boolean = true,
    val errorCode: String? = null
) : Exception(message)

interface ImageProvider {
    val isBackendConfigured: Boolean
    suspend fun fetchCapabilities(): Result<List<ImageProviderCapabilityInfo>>
    suspend fun generateImage(request: ImageGenerateApiRequest): Result<ImageGenerateApiResponse>
    suspend fun analyzeImage(
        prompt: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        taskType: String?,
        followUpContext: List<ImageAnalysisTurn>
    ): Result<ImageAnalyzeApiResponse>
    suspend fun editImage(
        prompt: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        editMode: String?,
        mode: String,
        aspectRatio: String,
        style: String?,
        strength: Double? = null,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<ImageEditApiResponse>
    suspend fun generateVariations(
        provider: String,
        model: String?,
        source: SelectedImageSource,
        variationType: String,
        prompt: String?,
        style: String?,
        count: Int,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<ImageVariationsApiResponse>
    suspend fun removeBackground(
        provider: String,
        model: String?,
        source: SelectedImageSource,
        outputFormat: String = "png",
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<ImageBackgroundRemoveApiResponse>
    suspend fun upscaleImage(
        provider: String,
        model: String?,
        source: SelectedImageSource,
        scaleFactor: Int,
        detailEnhancement: Int,
        noiseReduction: Int,
        sharpening: Int,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<ImageUpscaleApiResponse>
    suspend fun fetchJob(jobId: String): Result<ImageJobDto?>
    suspend fun cancelJob(jobId: String): Result<ImageJobDto?>
    suspend fun fetchHistory(favoritesOnly: Boolean = false, projectId: String? = null): Result<List<ImageHistoryItemDto>>
    suspend fun updateFavorite(id: String, isFavorite: Boolean): Result<ImageHistoryItemDto?>
    suspend fun deleteHistoryItem(id: String): Result<Unit>
}

class BackendImageProvider(
    private val context: Context? = null,
    config: BackendConfiguration = BackendConfiguration(),
    private val authProvider: BackendAuthProvider = UnauthenticatedBackendAuthProvider(),
    private val apiServiceOverride: ImageApiService? = null,
    private val networkChecker: (() -> Boolean)? = null,
    private val configService: AIConfigurationService = AIConfigurationService(config)
) : ImageProvider {

    override val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured || apiServiceOverride != null

    private val apiService: ImageApiService? by lazy {
        apiServiceOverride ?: ImageApiFactory.create(configService.currentConfig, authProvider)
    }

    override suspend fun fetchCapabilities(): Result<List<ImageProviderCapabilityInfo>> =
        withContext(Dispatchers.IO) {
            val service = apiService ?: return@withContext Result.success(
                ImageProviderRegistry.defaultUnconfiguredCapabilities()
            )
            if (!hasNetworkConnection()) {
                return@withContext Result.failure(
                    ImageServiceException(
                        message = "Internet connection unavailable.",
                        isConfigurationIssue = false,
                        canRetry = true,
                        errorCode = "INTERNET_UNAVAILABLE"
                    )
                )
            }
            try {
                val response = service.getCapabilities()
                val body: ImageCapabilitiesApiResponse? = response.body()
                if (response.isSuccessful && body?.success == true) {
                    Result.success(ImageProviderRegistry.fromBackendDtos(body.providers))
                } else {
                    Result.failure(mapHttpError(response, "Unable to fetch image provider capabilities."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    override suspend fun generateImage(
        request: ImageGenerateApiRequest
    ): Result<ImageGenerateApiResponse> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val response = service.generateImage(request)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(mapHttpError(response, body?.error?.message ?: "Image generation failed."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun analyzeImage(
        prompt: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        taskType: String?,
        followUpContext: List<ImageAnalysisTurn>
    ): Result<ImageAnalyzeApiResponse> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val encoded = Base64.encodeToString(source.bytes, Base64.NO_WRAP)
            val req = ImageAnalyzeApiRequest(
                prompt = prompt,
                provider = provider,
                model = model,
                imageBase64 = encoded,
                mimeType = source.mimeType,
                taskType = taskType,
                followUpContext = followUpContext.takeLast(6).map {
                    ImageAnalysisFollowUpDto(question = it.question, answer = it.answer)
                }
            )
            val response = service.analyzeImage(req)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(mapHttpError(response, body?.error?.message ?: "Image analysis failed."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun editImage(
        prompt: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        editMode: String?,
        mode: String,
        aspectRatio: String,
        style: String?,
        strength: Double?,
        projectId: String?,
        parentImageId: String?
    ): Result<ImageEditApiResponse> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val encoded = Base64.encodeToString(source.bytes, Base64.NO_WRAP)
            val req = ImageEditApiRequest(
                prompt = prompt,
                provider = provider,
                model = model,
                imageBase64 = encoded,
                mimeType = source.mimeType,
                editMode = editMode,
                mode = mode,
                aspectRatio = aspectRatio,
                style = style,
                strength = strength,
                projectId = projectId,
                parentImageId = parentImageId
            )
            val response = service.editImage(req)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(mapHttpError(response, body?.error?.message ?: "Image editing failed."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun generateVariations(
        provider: String,
        model: String?,
        source: SelectedImageSource,
        variationType: String,
        prompt: String?,
        style: String?,
        count: Int,
        projectId: String?,
        parentImageId: String?
    ): Result<ImageVariationsApiResponse> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val encoded = Base64.encodeToString(source.bytes, Base64.NO_WRAP)
            val req = ImageVariationsApiRequest(
                provider = provider,
                model = model,
                imageBase64 = encoded,
                mimeType = source.mimeType,
                variationType = variationType,
                prompt = prompt?.takeIf { it.isNotBlank() },
                style = style,
                count = count.coerceIn(1, 4),
                projectId = projectId,
                parentImageId = parentImageId
            )
            val response = service.generateVariations(req)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(mapHttpError(response, body?.error?.message ?: "Variations generation failed."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun removeBackground(
        provider: String,
        model: String?,
        source: SelectedImageSource,
        outputFormat: String,
        projectId: String?,
        parentImageId: String?
    ): Result<ImageBackgroundRemoveApiResponse> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val encoded = Base64.encodeToString(source.bytes, Base64.NO_WRAP)
            val req = ImageBackgroundRemoveApiRequest(
                provider = provider,
                model = model,
                imageBase64 = encoded,
                mimeType = source.mimeType,
                outputFormat = outputFormat,
                projectId = projectId,
                parentImageId = parentImageId
            )
            val response = service.removeBackground(req)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(mapHttpError(response, body?.error?.message ?: "Background removal failed."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun upscaleImage(
        provider: String,
        model: String?,
        source: SelectedImageSource,
        scaleFactor: Int,
        detailEnhancement: Int,
        noiseReduction: Int,
        sharpening: Int,
        projectId: String?,
        parentImageId: String?
    ): Result<ImageUpscaleApiResponse> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val encoded = Base64.encodeToString(source.bytes, Base64.NO_WRAP)
            val req = ImageUpscaleApiRequest(
                provider = provider,
                model = model,
                imageBase64 = encoded,
                mimeType = source.mimeType,
                scaleFactor = scaleFactor,
                detailEnhancement = detailEnhancement,
                noiseReduction = noiseReduction,
                sharpening = sharpening,
                projectId = projectId,
                parentImageId = parentImageId
            )
            val response = service.upscaleImage(req)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(mapHttpError(response, body?.error?.message ?: "AI image upscaling unavailable."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun fetchJob(jobId: String): Result<ImageJobDto?> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val response = service.getJob(jobId)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body.job)
            } else {
                Result.failure(mapHttpError(response, "Unable to fetch image job status."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun cancelJob(jobId: String): Result<ImageJobDto?> = withContext(Dispatchers.IO) {
        val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
        try {
            val response = service.cancelJob(jobId)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(body.job)
            } else {
                Result.failure(mapHttpError(response, "Unable to cancel image job."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapException(e))
        }
    }

    override suspend fun fetchHistory(
        favoritesOnly: Boolean,
        projectId: String?
    ): Result<List<ImageHistoryItemDto>> =
        withContext(Dispatchers.IO) {
            val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
            try {
                val response = service.getHistory(
                    limit = 60,
                    favoritesOnly = favoritesOnly,
                    projectId = projectId
                )
                val body = response.body()
                if (response.isSuccessful && body?.success == true) {
                    Result.success(body.items)
                } else {
                    Result.failure(mapHttpError(response, "Unable to load remote image history."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    override suspend fun updateFavorite(id: String, isFavorite: Boolean): Result<ImageHistoryItemDto?> =
        withContext(Dispatchers.IO) {
            val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
            try {
                val response = service.updateFavorite(id, ImageFavoriteUpdateRequest(isFavorite))
                val body = response.body()
                if (response.isSuccessful && body?.success == true) {
                    Result.success(body.item)
                } else {
                    Result.failure(mapHttpError(response, "Unable to update favorite status."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    override suspend fun deleteHistoryItem(id: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val service = requireConfiguredService().getOrElse { return@withContext Result.failure(it) }
            try {
                val response = service.deleteHistoryItem(id)
                val body = response.body()
                if (response.isSuccessful && body?.success == true) {
                    Result.success(Unit)
                } else {
                    Result.failure(mapHttpError(response, "Unable to delete remote history item."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapException(e))
            }
        }

    private fun requireConfiguredService(): Result<ImageApiService> {
        val service = apiService
        if (service == null) {
            val cfg = configService.currentConfig
            val msg = if (cfg.normalizedBaseUrl.isNotBlank() && !cfg.isHttpsValid) {
                "Invalid backend URL configuration. HTTPS endpoint required."
            } else {
                "AI Backend Not Connected — Configure your secure backend server and provider keys to run Image Studio."
            }
            return Result.failure(
                ImageServiceException(
                    message = msg,
                    isConfigurationIssue = true,
                    canRetry = true,
                    errorCode = "BACKEND_NOT_CONFIGURED"
                )
            )
        }
        if (!hasNetworkConnection()) {
            return Result.failure(
                ImageServiceException(
                    message = "Internet connection unavailable. Check your connection and retry.",
                    isConfigurationIssue = false,
                    canRetry = true,
                    errorCode = "INTERNET_UNAVAILABLE"
                )
            )
        }
        return Result.success(service)
    }

    private fun mapHttpError(response: Response<*>, fallbackMessage: String): ImageServiceException {
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull()
        val payloadErr = if (!rawErr.isNullOrBlank()) {
            runCatching {
                ChatApiFactory.moshi.adapter(ImageGenerateApiResponse::class.java)
                    .fromJson(rawErr)?.error
            }.getOrNull()
        } else {
            null
        }
        val code = payloadErr?.code
        val detail = payloadErr?.message ?: fallbackMessage
        val isConfig = response.code() == 503 ||
            code in setOf("PROVIDER_NOT_CONFIGURED", "NO_AI_PROVIDER", "INVALID_CONFIG", "UNSUPPORTED_CAPABILITY")
        val userMsg = when {
            response.code() == 401 || response.code() == 403 ->
                "Authentication required. Please sign in again."
            response.code() == 429 ->
                "Image request limit reached. Please wait a moment and retry."
            isConfig ->
                detail
            else -> detail
        }
        return ImageServiceException(
            message = userMsg,
            isConfigurationIssue = isConfig,
            canRetry = response.code() != 400 && response.code() != 413 && response.code() != 415,
            errorCode = code
        )
    }

    private fun mapException(err: Throwable): ImageServiceException = when (err) {
        is SocketTimeoutException -> ImageServiceException(
            message = "Image request timed out while waiting for the backend.",
            canRetry = true,
            errorCode = "REQUEST_TIMEOUT"
        )
        is UnknownHostException, is ConnectException, is IOException -> ImageServiceException(
            message = "AI backend server is unreachable right now. Please try again later.",
            canRetry = true,
            errorCode = "BACKEND_UNAVAILABLE"
        )
        else -> ImageServiceException(
            message = err.message ?: "Unexpected image service error.",
            canRetry = true
        )
    }

    private fun hasNetworkConnection(): Boolean {
        networkChecker?.let { return it.invoke() }
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
