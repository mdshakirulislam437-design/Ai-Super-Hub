package com.example

import com.example.network.BackendConfiguration
import com.example.network.ImageToVideoApiRequest
import com.example.network.StoryboardApiRequest
import com.example.network.StoryboardSubmitApiResponse
import com.example.network.VideoApiService
import com.example.network.VideoCapabilitiesApiResponse
import com.example.network.VideoDeleteApiResponse
import com.example.network.VideoGenerateApiRequest
import com.example.network.VideoGenerationJobApiDto
import com.example.network.VideoHistoryListApiResponse
import com.example.network.VideoJobApiResponse
import com.example.network.VideoPromptEnhanceApiRequest
import com.example.network.VideoPromptEnhanceApiResponse
import com.example.network.VideoProviderCapabilityDto
import com.example.video.BackendVideoGenerationProvider
import com.example.video.CloudVideoGenerationDoc
import com.example.video.PromptEnhanceMode
import com.example.video.TextToVideoPromptInput
import com.example.video.VideoAspectRatio
import com.example.video.VideoGenerationRecord
import com.example.video.VideoGenerationType
import com.example.video.VideoJobStatus
import com.example.video.VideoProviderRegistry
import com.example.video.VideoServiceException
import com.example.video.VideoStorageHelper
import com.example.video.VideoStyle
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class VideoGenerationUnitTest {

    @Test
    fun videoJobStatus_tracksActiveAndTerminalStatesTruthfully() {
        assertTrue(VideoJobStatus.QUEUED.isActive)
        assertTrue(VideoJobStatus.SUBMITTING.isActive)
        assertTrue(VideoJobStatus.PROCESSING.isActive)
        assertFalse(VideoJobStatus.DRAFT.isActive)
        assertFalse(VideoJobStatus.COMPLETED.isActive)

        assertTrue(VideoJobStatus.COMPLETED.isTerminal)
        assertTrue(VideoJobStatus.FAILED.isTerminal)
        assertTrue(VideoJobStatus.CANCELLED.isTerminal)
        assertFalse(VideoJobStatus.PROCESSING.isTerminal)

        assertEquals(VideoJobStatus.PROCESSING, VideoJobStatus.fromWire("processing"))
        assertEquals(VideoJobStatus.COMPLETED, VideoJobStatus.fromWire("COMPLETED"))
        assertEquals(VideoJobStatus.QUEUED, VideoJobStatus.fromWire("unknown"))
    }

    @Test
    fun textToVideoPromptInput_requiresMainPromptOrSceneDescription() {
        assertFalse(TextToVideoPromptInput().hasValidContent)
        assertFalse(TextToVideoPromptInput(subject = "River", environment = "Village").hasValidContent)
        assertTrue(TextToVideoPromptInput(prompt = "একটি গ্রামের সুন্দর দৃশ্য তৈরি করো।").hasValidContent)
        assertTrue(TextToVideoPromptInput(sceneDescription = "Morning mist over a quiet river").hasValidContent)
    }

    @Test
    fun videoProviderRegistry_gatesCapabilitiesByBackendConfiguration() {
        val unconfigured = VideoProviderRegistry.defaultUnconfiguredCapabilities()
        assertFalse(VideoProviderRegistry.hasAvailableProvider(VideoGenerationType.TEXT_TO_VIDEO, unconfigured))
        assertFalse(VideoProviderRegistry.hasAvailableProvider(VideoGenerationType.IMAGE_TO_VIDEO, unconfigured))

        val configured = VideoProviderRegistry.fromBackendDtos(
            listOf(
                VideoProviderCapabilityDto(
                    providerId = "gemini",
                    displayName = "Google Gemini (Veo)",
                    available = true,
                    configurationStatus = "Connected",
                    supportsTextToVideo = true,
                    supportsImageToVideo = true,
                    supportsJobCancellation = false,
                    supportsPromptEnhance = true,
                    reportsProgress = false,
                    textToVideoModels = listOf("veo-3.0-generate-001"),
                    imageToVideoModels = listOf("veo-3.0-generate-001"),
                    supportedAspectRatios = listOf("16:9", "9:16", "4:5"),
                    supportedDurationsSec = listOf(8, 5),
                    supportedQualities = listOf("standard", "high")
                )
            )
        )

        assertTrue(VideoProviderRegistry.hasAvailableProvider(VideoGenerationType.TEXT_TO_VIDEO, configured))
        assertTrue(VideoProviderRegistry.hasAvailableProvider(VideoGenerationType.IMAGE_TO_VIDEO, configured))
        assertEquals(
            listOf(VideoAspectRatio.LANDSCAPE_16_9, VideoAspectRatio.PORTRAIT_9_16, VideoAspectRatio.PORTRAIT_4_5),
            VideoProviderRegistry.aspectRatiosFor("gemini", configured)
        )
        assertEquals(listOf(5, 8), VideoProviderRegistry.durationsFor("gemini", configured))
        assertEquals(listOf("standard", "high"), VideoProviderRegistry.qualitiesFor("gemini", configured))
        assertEquals(
            listOf("veo-3.0-generate-001"),
            VideoProviderRegistry.modelsFor("gemini", VideoGenerationType.TEXT_TO_VIDEO, configured)
        )
    }

    @Test
    fun cloudVideoGenerationDoc_enforcesOwnershipAndRuleSafeBounds() {
        val record = VideoGenerationRecord(
            generationId = "gen-1",
            userId = "ignored-uid",
            projectId = "proj-1",
            storyboardId = "sb-1",
            sceneOrder = 2,
            provider = "gemini",
            model = "veo-3.0-generate-001",
            generationType = VideoGenerationType.TEXT_TO_VIDEO,
            prompt = "Sunlit mountain river",
            sourceImage = "a".repeat(800),
            generatedVideoUri = "https://example.com/video.mp4",
            thumbnailUri = "https://example.com/thumb.jpg",
            aspectRatio = VideoAspectRatio.PORTRAIT_4_5,
            durationSec = 999,
            status = VideoJobStatus.COMPLETED,
            isDemo = false,
            errorMessage = null
        )
        val createMap = CloudVideoGenerationDoc.fromDomain(record).toCreateMap(expectedUid = "uid-owner")
        assertFalse(createMap.containsKey("generationId"))
        assertEquals("uid-owner", createMap["userId"])
        assertEquals("4:5", createMap["aspectRatio"])
        assertEquals(600, createMap["duration"])
        assertEquals(500, (createMap["sourceImage"] as String).length)
        assertEquals("completed", createMap["status"])
        assertTrue(createMap.containsKey("createdAt"))
        assertTrue(createMap.containsKey("updatedAt"))
    }

    @Test
    fun videoStorageHelper_formatsDurationLabelsCleanly() {
        assertEquals("00:00", VideoStorageHelper.formatDurationLabel(-5))
        assertEquals("00:08", VideoStorageHelper.formatDurationLabel(8))
        assertEquals("01:05", VideoStorageHelper.formatDurationLabel(65))
    }

    @Test
    fun backendVideoProvider_reportsUnconfiguredOfflineAndSuccessfulJobsWithoutFakeProgress() = runTest {
        // 1. Unconfigured backend
        val unconfigured = BackendVideoGenerationProvider(
            config = BackendConfiguration(rawBaseUrl = ""),
            networkChecker = { true }
        )
        val unconfiguredRes = unconfigured.submitTextToVideo(
            projectId = "proj-1",
            input = TextToVideoPromptInput(prompt = "Ocean waves"),
            aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
            durationSec = 5,
            quality = "standard",
            providerId = "auto",
            modelId = null
        )
        assertTrue(unconfiguredRes.isFailure)
        val unconfiguredErr = unconfiguredRes.exceptionOrNull() as VideoServiceException
        assertTrue(unconfiguredErr.isConfigurationIssue)

        // 2. Offline device
        val fakeApi = FakeVideoApiService()
        val offline = BackendVideoGenerationProvider(
            config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
            apiServiceOverride = fakeApi,
            networkChecker = { false }
        )
        val offlineRes = offline.pollJob("job-1")
        assertTrue(offlineRes.isFailure)
        assertTrue(offlineRes.exceptionOrNull()?.message?.contains("internet", ignoreCase = true) == true)

        // 3. Successful submission & poll preserving null progress when provider omits it
        val online = BackendVideoGenerationProvider(
            config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
            apiServiceOverride = fakeApi,
            networkChecker = { true }
        )
        val submitRes = online.submitTextToVideo(
            projectId = "proj-1",
            input = TextToVideoPromptInput(prompt = "Village sunrise", visualStyle = VideoStyle.NATURE),
            aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
            durationSec = 6,
            quality = "high",
            providerId = "gemini",
            modelId = "veo-3.0-generate-001"
        )
        assertTrue(submitRes.isSuccess)
        val job = submitRes.getOrThrow()
        assertEquals("job-123", job.generationId)
        assertEquals(VideoJobStatus.PROCESSING, job.status)
        assertNull(job.progressPercent)

        val enhanceRes = online.enhancePrompt(
            prompt = "A village morning",
            mode = PromptEnhanceMode.CINEMATIC,
            targetLanguage = "en",
            providerId = "auto",
            modelId = null
        )
        assertTrue(enhanceRes.isSuccess)
        assertTrue(enhanceRes.getOrThrow().enhancedPrompt.contains("Golden hour"))
    }

    private class FakeVideoApiService : VideoApiService {
        private val sampleJob = VideoGenerationJobApiDto(
            generationId = "job-123",
            projectId = "proj-1",
            provider = "gemini",
            model = "veo-3.0-generate-001",
            generationType = "text_to_video",
            prompt = "Village sunrise",
            aspectRatio = "16:9",
            quality = "high",
            style = "nature",
            duration = 6,
            progressPercent = null,
            status = "processing",
            supportsCancel = false,
            isDemo = false
        )

        override suspend fun getCapabilities(): Response<VideoCapabilitiesApiResponse> =
            Response.success(VideoCapabilitiesApiResponse(success = true, promptEnhanceAvailable = true))

        override suspend fun submitTextToVideo(request: VideoGenerateApiRequest): Response<VideoJobApiResponse> =
            Response.success(VideoJobApiResponse(success = true, job = sampleJob))

        override suspend fun submitImageToVideo(request: ImageToVideoApiRequest): Response<VideoJobApiResponse> =
            Response.success(VideoJobApiResponse(success = true, job = sampleJob))

        override suspend fun submitStoryboard(request: StoryboardApiRequest): Response<StoryboardSubmitApiResponse> =
            Response.success(StoryboardSubmitApiResponse(success = true, storyboardId = "sb-1", jobs = listOf(sampleJob)))

        override suspend fun pollJob(jobId: String): Response<VideoJobApiResponse> =
            Response.success(VideoJobApiResponse(success = true, job = sampleJob))

        override suspend fun cancelJob(jobId: String): Response<VideoJobApiResponse> =
            Response.success(VideoJobApiResponse(success = true, job = sampleJob.copy(status = "cancelled")))

        override suspend fun listHistory(projectId: String?, limit: Int): Response<VideoHistoryListApiResponse> =
            Response.success(VideoHistoryListApiResponse(success = true, items = listOf(sampleJob)))

        override suspend fun deleteHistory(generationId: String): Response<VideoDeleteApiResponse> =
            Response.success(VideoDeleteApiResponse(success = true, deletedId = generationId))

        override suspend fun enhancePrompt(request: VideoPromptEnhanceApiRequest): Response<VideoPromptEnhanceApiResponse> =
            Response.success(
                VideoPromptEnhanceApiResponse(
                    success = true,
                    originalPrompt = request.prompt,
                    enhancedPrompt = "Golden hour mist drifting across a serene village courtyard",
                    mode = request.mode,
                    provider = "gemini",
                    model = "gemini-2.5-flash"
                )
            )

        override suspend fun downloadAsset(generationId: String): Response<ResponseBody> =
            Response.success(byteArrayOf(1, 2, 3).toResponseBody("video/mp4".toMediaType()))
    }
}
