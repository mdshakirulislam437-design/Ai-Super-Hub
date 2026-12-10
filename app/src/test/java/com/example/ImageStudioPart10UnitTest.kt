package com.example

import com.example.data.localizedImageStudioStrings
import com.example.image.ImageAspectRatio
import com.example.image.ImageBackgroundMode
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageEditMode
import com.example.image.ImageExportFormat
import com.example.image.ImageExtendedMetadata
import com.example.image.ImageHistoryType
import com.example.image.ImageProcessingMethod
import com.example.image.ImageProjectRepository
import com.example.image.ImageProviderRegistry
import com.example.image.ImageStudioSection
import com.example.image.ImageStyle
import com.example.image.ImageVariationType
import com.example.image.LocalImageBitmapProcessor
import com.example.image.LocalImageColorFilter
import com.example.image.LocalImageEditParams
import com.example.network.ImageProviderCapabilityDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ImageStudioPart10UnitTest {

    @Test
    fun `1_all_11_plus_sections_and_tools_defined`() {
        val sections = ImageStudioSection.entries
        assertTrue(sections.contains(ImageStudioSection.HUB))
        assertTrue(sections.contains(ImageStudioSection.GENERATE))
        assertTrue(sections.contains(ImageStudioSection.IMAGE_TO_IMAGE))
        assertTrue(sections.contains(ImageStudioSection.ANALYZE))
        assertTrue(sections.contains(ImageStudioSection.EDIT))
        assertTrue(sections.contains(ImageStudioSection.BACKGROUND_REMOVER))
        assertTrue(sections.contains(ImageStudioSection.BACKGROUND_CHANGER))
        assertTrue(sections.contains(ImageStudioSection.UPSCALER))
        assertTrue(sections.contains(ImageStudioSection.VARIATIONS))
        assertTrue(sections.contains(ImageStudioSection.STYLES))
        assertTrue(sections.contains(ImageStudioSection.HISTORY))
        assertTrue(sections.contains(ImageStudioSection.PROJECTS))
    }

    @Test
    fun `2_part10_16_styles_and_6_aspect_ratios_present`() {
        val styles = ImageStyle.part10PrimaryStyles()
        assertEquals(16, styles.size)
        val wireIds = styles.map { it.wireId }.toSet()
        assertTrue("logo_concept" in wireIds)
        assertTrue("product_photography" in wireIds)
        assertTrue("documentary" in wireIds)
        assertTrue("oil_painting" in wireIds)

        val ratios = ImageAspectRatio.part10Ratios()
        assertEquals(6, ratios.size)
        assertEquals(
            listOf("1:1", "16:9", "9:16", "4:5", "3:2", "original"),
            ratios.map { it.wireId }
        )
    }

    @Test
    fun `3_provider_capability_gating_for_batch_negative_bg_and_upscale`() {
        val dtos = listOf(
            ImageProviderCapabilityDto(
                providerId = "gemini",
                displayName = "Google Gemini",
                available = true,
                supportsGeneration = true,
                supportsAnalysis = true,
                supportsEditing = true,
                supportsImageToImage = true,
                supportsVariations = true,
                supportsBackgroundRemove = false,
                supportsUpscale = false,
                supportsNegativePrompt = true,
                maxBatchSize = 4,
                supportedSizes = listOf("1024x1024", "1536x1024")
            ),
            ImageProviderCapabilityDto(
                providerId = "openai",
                displayName = "OpenAI",
                available = true,
                supportsGeneration = true,
                supportsAnalysis = true,
                supportsEditing = true,
                supportsImageToImage = true,
                supportsVariations = true,
                supportsBackgroundRemove = true,
                supportsUpscale = false,
                supportsNegativePrompt = false,
                maxBatchSize = 2
            )
        )
        val caps = ImageProviderRegistry.fromBackendDtos(dtos)

        assertTrue(ImageProviderRegistry.supportsNegativePrompt("gemini", caps))
        assertFalse(ImageProviderRegistry.supportsNegativePrompt("openai", caps))
        assertEquals(4, ImageProviderRegistry.maxBatchSizeFor("gemini", ImageCapabilityOperation.GENERATE, caps))
        assertEquals(2, ImageProviderRegistry.maxBatchSizeFor("openai", ImageCapabilityOperation.GENERATE, caps))
        assertTrue(ImageProviderRegistry.supportsBackgroundRemove("openai", caps))
        assertFalse(ImageProviderRegistry.supportsBackgroundRemove("gemini", caps))
        assertFalse(ImageProviderRegistry.supportsUpscale("auto", caps))
    }

    @Test
    fun `4_upscale_dimension_validation_enforces_2x_4x_and_safe_max`() {
        val ok2x = LocalImageBitmapProcessor.validateUpscaleDimensions(1024, 1024, 2)
        assertTrue(ok2x.isSuccess)
        assertEquals(2048 to 2048, ok2x.getOrNull())

        val ok4x = LocalImageBitmapProcessor.validateUpscaleDimensions(1024, 1024, 4)
        assertTrue(ok4x.isSuccess)
        assertEquals(4096 to 4096, ok4x.getOrNull())

        val tooLarge = LocalImageBitmapProcessor.validateUpscaleDimensions(3000, 3000, 4, maxDimension = 8192)
        assertTrue(tooLarge.isFailure)

        val badFactor = LocalImageBitmapProcessor.validateUpscaleDimensions(512, 512, 3)
        assertTrue(badFactor.isFailure)

        val resizedLandscape = LocalImageBitmapProcessor.computeResizeTargetDimensions(1920, 1080, 1080)
        assertEquals(1080 to 608, resizedLandscape)

        val resizedPortrait = LocalImageBitmapProcessor.computeResizeTargetDimensions(1080, 1920, 720)
        assertEquals(405 to 720, resizedPortrait)

        val resizedSquare = LocalImageBitmapProcessor.computeResizeTargetDimensions(1920, 1080, 1024, forceSquare = true)
        assertEquals(1024 to 1024, resizedSquare)

        assertFalse(ImageProcessingMethod.PROVIDER_AI_UPSCALE == ImageProcessingMethod.LOCAL_STANDARD_RESIZE)
    }

    @Test
    fun `5_local_edit_params_default_detection_and_color_matrix_math`() {
        val defaults = LocalImageEditParams()
        assertTrue(defaults.isDefault)

        val edited = defaults.copy(brightness = 20f, filter = LocalImageColorFilter.VIVID)
        assertFalse(edited.isDefault)

        val identityMatrix = LocalImageBitmapProcessor.computeColorMatrixArray()
        assertEquals(20, identityMatrix.size)
        assertEquals(1f, identityMatrix[0], 0.001f)
        assertEquals(1f, identityMatrix[6], 0.001f)
        assertEquals(1f, identityMatrix[12], 0.001f)
        assertEquals(1f, identityMatrix[18], 0.001f)

        val warmMatrix = LocalImageBitmapProcessor.computeColorMatrixArray(
            brightness = 15f,
            contrast = 1.2f,
            saturation = 1.1f,
            exposure = 0.25f,
            filter = LocalImageColorFilter.WARM
        )
        assertEquals(20, warmMatrix.size)
        assertTrue(warmMatrix[0] > warmMatrix[12]) // Warm shifts red gain higher than blue gain
    }

    @Test
    fun `6_image_project_repository_crud_and_user_isolation`() {
        val tempRoot: File = createTempDirectory("img_proj_test").toFile()
        try {
            val repo = ImageProjectRepository { tempRoot }
            val created = repo.createProject("user_a", "Campaign Assets", "Spring product shots").getOrThrow()
            assertEquals("Campaign Assets", created.name)
            assertEquals("user_a", created.userId)

            val attached = repo.attachItemToProject("user_a", created.id, "img_101", "/tmp/img_101.png").getOrThrow()
            assertEquals(listOf("img_101"), attached.itemIds)
            assertEquals("/tmp/img_101.png", attached.coverImagePath)

            // User isolation check
            assertTrue(repo.listProjects("user_b").isEmpty())
            assertTrue(repo.renameProject("user_b", created.id, "Hijacked").isFailure)

            val renamed = repo.renameProject("user_a", created.id, "Hero Shots").getOrThrow()
            assertEquals("Hero Shots", renamed.name)

            repo.saveItemMetadata(
                "user_a",
                "img_101",
                ImageExtendedMetadata(
                    width = 1024,
                    height = 1024,
                    projectId = created.id,
                    parentImageId = "img_001",
                    processingMethod = ImageProcessingMethod.PROVIDER_AI.wireId,
                    editHistorySummary = "Original"
                )
            )
            val meta = repo.getItemMetadata("user_a")["img_101"]
            assertNotNull(meta)
            assertEquals(1024, meta?.width)
            assertEquals("img_001", meta?.parentImageId)

            assertTrue(repo.deleteProject("user_a", created.id).isSuccess)
            assertTrue(repo.listProjects("user_a").isEmpty())
            // Item metadata remains preserved when deleting project folder
            assertNotNull(repo.getItemMetadata("user_a")["img_101"])
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `7_ai_edit_modes_variation_types_and_export_formats_complete`() {
        val aiModes = ImageEditMode.part10AiModes()
        assertTrue(aiModes.contains(ImageEditMode.REMOVE_OBJECT))
        assertTrue(aiModes.contains(ImageEditMode.INPAINT_REPLACE))
        assertTrue(aiModes.contains(ImageEditMode.OUTPAINT_EXTEND))
        assertTrue(aiModes.contains(ImageEditMode.CHANGE_BACKGROUND))
        assertTrue(aiModes.contains(ImageEditMode.CHANGE_STYLE))
        assertTrue(aiModes.contains(ImageEditMode.ENHANCE))

        assertEquals(5, ImageVariationType.entries.size)
        assertEquals(2, ImageExportFormat.entries.size)
        assertTrue(ImageBackgroundMode.entries.contains(ImageBackgroundMode.TRANSPARENT))
        assertTrue(ImageBackgroundMode.entries.contains(ImageBackgroundMode.AI_GENERATED))
        assertEquals(ImageHistoryType.LOCAL_EDIT, ImageHistoryType.fromWire("local_edit"))
    }

    @Test
    fun `8_localization_covers_all_8_app_languages_without_empty_strings`() {
        val langs = listOf("en", "bn", "hi", "ar", "ur", "fa", "es", "fr")
        langs.forEach { code ->
            val s = localizedImageStudioStrings(code)
            assertTrue("studioTitle blank for $code", s.studioTitle.isNotBlank())
            assertTrue("generateButton blank for $code", s.generateButton.isNotBlank())
            assertTrue("img2ImgTab blank for $code", s.img2ImgTab.isNotBlank())
            assertTrue("bgRemoverTab blank for $code", s.bgRemoverTab.isNotBlank())
            assertTrue("upscalerTab blank for $code", s.upscalerTab.isNotBlank())
            assertTrue("variationsTab blank for $code", s.variationsTab.isNotBlank())
            assertTrue("projectsTab blank for $code", s.projectsTab.isNotBlank())
            assertTrue("runLocalResizeButton blank for $code", s.runLocalResizeButton.isNotBlank())
        }
        assertNull(ImageProjectRepository { File("/nonexistent") }.getItemMetadata("")["none"])
    }
}
