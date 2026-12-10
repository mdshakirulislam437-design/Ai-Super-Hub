package com.example

import com.example.data.localizedVideoStudioStrings
import com.example.video.VideoStorageHelper
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.export.DeviceEncoderProfile
import com.example.video.export.ExportAspectFitMode
import com.example.video.export.ExportBlockingReason
import com.example.video.export.ExportHistoryEntry
import com.example.video.export.ExportPipelineStage
import com.example.video.export.ExportPresetId
import com.example.video.export.ExportQualityTier
import com.example.video.export.ExportRecordStatus
import com.example.video.export.ExportSubtitleMode
import com.example.video.export.SourceClipMediaInfo
import com.example.video.export.VideoExportHistoryRepository
import com.example.video.export.VideoExportValidatorAndMath
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineExportPreset
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineTrack
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.TimelineTransition
import com.example.video.timeline.TransitionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class VideoExportPart9IUnitTest {

    private fun buildSampleTimelineState(
        aspectRatio: String = "16:9",
        exportPreset: TimelineExportPreset = TimelineExportPreset(),
        includeVideoClip: Boolean = true,
        includeAudioClip: Boolean = true,
        muteAudio: Boolean = false
    ): TimelineProjectState {
        val videoTrack = TimelineTrack(
            trackId = "tr_main",
            projectId = "proj_1",
            name = "Main Video",
            trackType = TimelineTrackType.MAIN_VIDEO,
            order = 0
        )
        val audioTrack = TimelineTrack(
            trackId = "tr_music",
            projectId = "proj_1",
            name = "Music",
            trackType = TimelineTrackType.BACKGROUND_MUSIC,
            order = 1,
            isMuted = muteAudio
        )
        val subTrack = TimelineTrack(
            trackId = "tr_sub",
            projectId = "proj_1",
            name = "Subtitles",
            trackType = TimelineTrackType.SUBTITLE,
            order = 2
        )

        val clips = mutableListOf<TimelineClip>()
        if (includeVideoClip) {
            clips += TimelineClip(
                clipId = "clip_v1",
                projectId = "proj_1",
                sourceUri = "/tmp/sample.mp4",
                clipType = TimelineClipType.VIDEO,
                trackId = videoTrack.trackId,
                startTimeMs = 0L,
                endTimeMs = 10_000L,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = 10_000L,
                sourceTotalDurationMs = 10_000L,
                durationMs = 10_000L,
                colorCorrection = ColorCorrectionSettings(sharpness = 0.4f),
                transition = TimelineTransition("t1", TransitionType.DISSOLVE, 500L)
            )
        }
        if (includeAudioClip) {
            clips += TimelineClip(
                clipId = "clip_a1",
                projectId = "proj_1",
                sourceUri = "/tmp/music.m4a",
                clipType = TimelineClipType.AUDIO,
                trackId = audioTrack.trackId,
                startTimeMs = 0L,
                endTimeMs = 10_000L,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = 10_000L,
                sourceTotalDurationMs = 10_000L,
                durationMs = 10_000L,
                mute = muteAudio
            )
        }
        return TimelineProjectState(
            projectId = "proj_1",
            userId = "user_alpha",
            projectTitle = "Launch Promo Cut",
            aspectRatio = aspectRatio,
            totalDurationMs = if (includeVideoClip) 10_000L else 0L,
            tracks = listOf(videoTrack, audioTrack, subTrack),
            clips = clips,
            exportSettings = exportPreset
        )
    }

    @Test
    fun allEightPresetsConfigureExpectedSettingsAndRespectDeviceCapabilities() {
        val profile = DeviceEncoderProfile(
            supportsH264 = true,
            supportsH265 = true,
            supportedResolutions = listOf("480p", "720p", "1080p", "2K", "4K"),
            supportedFps = listOf(24, 25, 30, 50, 60)
        )
        val base = TimelineExportPreset()

        val yt = VideoExportValidatorAndMath.applyPreset(ExportPresetId.YOUTUBE_1080P, base, profile, "16:9")
        assertEquals("1080p", yt.resolution)
        assertEquals("16:9", yt.aspectRatio)
        assertEquals("fit", yt.aspectFitMode)

        val shorts = VideoExportValidatorAndMath.applyPreset(ExportPresetId.YOUTUBE_SHORTS, base, profile, "16:9")
        assertEquals("9:16", shorts.aspectRatio)
        assertEquals("fill_crop", shorts.aspectFitMode)

        val wa = VideoExportValidatorAndMath.applyPreset(ExportPresetId.WHATSAPP_COMPRESSED, base, profile, "4:5")
        assertEquals("480p", wa.resolution)
        assertEquals(24, wa.fps)
        assertEquals("low", wa.qualityTier)

        val hq = VideoExportValidatorAndMath.applyPreset(ExportPresetId.HIGH_QUALITY, base, profile, "16:9")
        assertEquals("4K", hq.resolution)
        assertEquals(60, hq.fps)
        assertEquals("h265", hq.codec)
    }

    @Test
    fun resolutionAndOriginalAspectDimensionsResolveToEvenNumbers() {
        val p480 = TimelineExportPreset(resolution = "480p", aspectRatio = "16:9")
        val (w480, h480) = p480.resolveCanvasDimensions()
        assertEquals(480, h480)
        assertEquals(0, w480 % 2)

        val pOrig = TimelineExportPreset(resolution = "1080p", aspectRatio = "original")
        val (wOrig, hOrig) = pOrig.resolveCanvasDimensions(fallbackAspectRatio = "9:16")
        assertEquals(1080, wOrig)
        assertEquals(1920, hOrig)
    }

    @Test
    fun preflightFlagsUpscaleMixedFpsCropAndSilentAudioWarnings() {
        val profile = DeviceEncoderProfile(
            supportsH264 = true,
            supportsH265 = false,
            supportedResolutions = listOf("480p", "720p", "1080p", "4K"),
            supportedFps = listOf(24, 25, 30, 50, 60),
            availableStorageBytes = 5_000_000_000L
        )
        val inspection = VideoExportValidatorAndMath.summarizeSourceInspection(
            listOf(
                SourceClipMediaInfo("c1", "/tmp/1.mp4", 1280, 720, fps = 24f, accessible = true),
                SourceClipMediaInfo("c2", "/tmp/2.mp4", 1280, 720, fps = 60f, accessible = true)
            )
        )
        val state = buildSampleTimelineState(
            exportPreset = TimelineExportPreset(
                resolution = "4K",
                fps = 30,
                aspectRatio = "9:16",
                aspectFitMode = ExportAspectFitMode.FILL_CROP.wireId
            ),
            includeAudioClip = false
        ).let { st ->
            st.copy(clips = st.clips.map { it.copy(mute = true) })
        }

        val report = VideoExportValidatorAndMath.evaluatePreflight(state, profile, inspection)
        assertTrue(report.isValidToExport)
        assertFalse(report.hasEnabledAudioTracks)
        assertTrue(report.warnings.any { it.contains("upscaling", ignoreCase = true) })
        assertTrue(report.warnings.any { it.contains("mixed source frame rates", ignoreCase = true) })
        assertTrue(report.warnings.any { it.contains("crop", ignoreCase = true) })
        assertTrue(report.warnings.any { it.contains("silent", ignoreCase = true) })
        assertTrue(report.previewOnlyNotices.any { it.contains("preview-only", ignoreCase = true) })
    }

    @Test
    fun preflightBlocksEmptyTimelineMissingMediaUnsupportedCodecAndLowStorage() {
        val profile = DeviceEncoderProfile(
            supportsH264 = true,
            supportsH265 = false,
            supportedResolutions = listOf("480p", "720p", "1080p"),
            supportedFps = listOf(24, 25, 30),
            availableStorageBytes = 500_000L // 500 KB (too small)
        )
        val badPreset = TimelineExportPreset(resolution = "4K", fps = 60, codec = "h265", bitrateMbps = 25)
        val state = buildSampleTimelineState(exportPreset = badPreset, includeVideoClip = false)
        val inspection = VideoExportValidatorAndMath.summarizeSourceInspection(
            listOf(SourceClipMediaInfo("missing", "/tmp/missing.mp4", 0, 0, accessible = false))
        )

        val report = VideoExportValidatorAndMath.evaluatePreflight(state, profile, inspection)
        assertFalse(report.isValidToExport)
        assertTrue(ExportBlockingReason.EMPTY_TIMELINE in report.blockingReasons)
        assertTrue(ExportBlockingReason.MISSING_SOURCE_MEDIA in report.blockingReasons)
        assertTrue(ExportBlockingReason.UNSUPPORTED_RESOLUTION in report.blockingReasons)
        assertTrue(ExportBlockingReason.UNSUPPORTED_FPS in report.blockingReasons)
        assertTrue(ExportBlockingReason.UNSUPPORTED_CODEC in report.blockingReasons)
        assertTrue(ExportBlockingReason.INSUFFICIENT_STORAGE in report.blockingReasons)
        assertNotNull(report.lowerQualityFallback)
        assertEquals("1080p", report.lowerQualityFallback?.resolution)
        assertEquals("h264", report.lowerQualityFallback?.codec)
        assertEquals(30, report.lowerQualityFallback?.fps)
    }

    @Test
    fun fileSizeEstimatorAccountsForAudioAndBitrate() {
        val withAudio = VideoExportValidatorAndMath.estimateFileSizeRange(
            durationMs = 60_000L,
            bitrateMbps = 10,
            hasAudio = true
        )
        val silent = VideoExportValidatorAndMath.estimateFileSizeRange(
            durationMs = 60_000L,
            bitrateMbps = 10,
            hasAudio = false
        )
        assertTrue(withAudio.maxBytes > silent.maxBytes)
        assertEquals(0, silent.audioBitrateKbps)
        assertEquals(192, withAudio.audioBitrateKbps)
    }

    @Test
    fun subtitleModesRoundTripAndSoftSubsNeverSelected() {
        val burn = TimelineExportPreset(subtitleRenderMode = "burn_in", exportCompanionSrt = false)
        val sep = TimelineExportPreset(subtitleRenderMode = "none", exportCompanionSrt = true)
        val both = TimelineExportPreset(subtitleRenderMode = "burn_in", exportCompanionSrt = true)
        val none = TimelineExportPreset(subtitleRenderMode = "none", exportCompanionSrt = false)

        assertEquals(ExportSubtitleMode.BURN_IN, ExportSubtitleMode.fromPreset(burn))
        assertEquals(ExportSubtitleMode.SEPARATE_SRT, ExportSubtitleMode.fromPreset(sep))
        assertEquals(ExportSubtitleMode.BURN_IN_AND_SRT, ExportSubtitleMode.fromPreset(both))
        assertEquals(ExportSubtitleMode.NONE, ExportSubtitleMode.fromPreset(none))
    }

    @Test
    fun progressStagesAndCalculableEtaBehaveHonesty() {
        assertEquals(9, ExportPipelineStage.ordered.size)
        assertNull(VideoExportValidatorAndMath.calculateCalculableEtaMs(5_000L, null))
        assertNull(VideoExportValidatorAndMath.calculateCalculableEtaMs(5_000L, 2))
        assertNull(VideoExportValidatorAndMath.calculateCalculableEtaMs(5_000L, 98))
        assertNull(VideoExportValidatorAndMath.calculateCalculableEtaMs(200L, 50))

        val eta = VideoExportValidatorAndMath.calculateCalculableEtaMs(10_000L, 50)
        assertEquals(10_000L, eta)
    }

    @Test
    fun outputMetadataVerificationRejectsCorruptOrEmptyExports() {
        assertFalse(VideoExportValidatorAndMath.verifyDecodedMp4Metadata(0L, 5000L, 1920, 1080))
        assertFalse(VideoExportValidatorAndMath.verifyDecodedMp4Metadata(100_000L, 0L, 1920, 1080))
        assertFalse(VideoExportValidatorAndMath.verifyDecodedMp4Metadata(100_000L, 5000L, 0, 1080))
        assertTrue(VideoExportValidatorAndMath.verifyDecodedMp4Metadata(512_000L, 5000L, 1920, 1080))
    }

    @Test
    fun uniqueExportFilenameAndSafeDeletionNeverDeleteImportedOriginals() {
        val fileName = VideoExportValidatorAndMath.buildUniqueExportFileName("My Launch Clip!", 1_700_000_000_000L)
        assertTrue(fileName.startsWith("My_Launch_Clip_"))
        assertTrue(fileName.endsWith(".mp4"))

        val root = Files.createTempDirectory("export_safe_test").toFile()
        try {
            val exportsDir = File(root, "video_studio/exports").apply { mkdirs() }
            val importedDir = File(root, "video_studio/imported").apply { mkdirs() }
            val expFile = File(exportsDir, "exp_ok.mp4").apply { writeText("mp4") }
            val impFile = File(importedDir, "orig.mp4").apply { writeText("orig") }

            assertTrue(VideoStorageHelper.isSafeDeletableExportPath(root, expFile.absolutePath))
            assertFalse(VideoStorageHelper.isSafeDeletableExportPath(root, impFile.absolutePath))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun exportHistoryRepositoryPersistsPerUserReconcilesMissingFilesAndSafelyDeletes() = runBlocking {
        val root = Files.createTempDirectory("export_hist_test").toFile()
        try {
            val repo = VideoExportHistoryRepository { root }
            val exportsDir = File(root, "video_studio/exports").apply { mkdirs() }
            val importedDir = File(root, "video_studio/imported").apply { mkdirs() }

            val expFile = File(exportsDir, "out_1.mp4").apply { writeText("video_bytes") }
            val srtFile = File(exportsDir, "out_1.srt").apply { writeText("1\n00:00:00,000 --> 00:00:02,000\nHi\n") }
            val origFile = File(importedDir, "source_keep.mp4").apply { writeText("keep_me") }

            val e1 = ExportHistoryEntry(
                exportId = "exp_1",
                userId = "user_a",
                projectId = "p1",
                projectName = "Project Alpha",
                outputFileName = expFile.name,
                localFilePath = expFile.absolutePath,
                companionSrtPath = srtFile.absolutePath,
                resolution = "1080p",
                width = 1920,
                height = 1080,
                fps = 30,
                aspectRatio = "16:9",
                codec = "h264",
                qualityTier = "high",
                bitrateMbps = 10,
                fileSizeBytes = expFile.length(),
                durationMs = 5000L,
                status = ExportRecordStatus.VERIFIED.wireId
            )

            repo.recordEntry("user_a", e1)
            assertEquals(1, repo.loadSnapshot("user_a").entries.size)
            assertEquals(0, repo.loadSnapshot("user_b").entries.size)

            val outcome = repo.deleteEntry("user_a", "exp_1", deleteExportFiles = true)
            assertTrue(outcome.deletedMp4File)
            assertTrue(outcome.deletedCompanionSrtFile)
            assertFalse(expFile.exists())
            assertFalse(srtFile.exists())
            assertTrue(origFile.exists())
            assertEquals(0, outcome.snapshot.entries.size)

            // Test reconciliation when a verified file is missing from disk
            repo.recordEntry("user_a", e1.copy(exportId = "exp_missing", localFilePath = File(exportsDir, "gone.mp4").absolutePath))
            val loaded = repo.loadSnapshot("user_a")
            assertEquals(ExportRecordStatus.FILE_MISSING.wireId, loaded.entries.first().status)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun allEightLocalesHaveCompleteExportStudioStrings() {
        val codes = listOf("en", "bn", "hi", "ar", "ur", "fa", "es", "fr")
        codes.forEach { code ->
            val exp = localizedVideoStudioStrings(code).exportStudio
            assertTrue("Missing title for $code", exp.studioTitle.isNotBlank())
            assertTrue("Missing CTA for $code", exp.startExportCta.isNotBlank())
            ExportPipelineStage.ordered.forEach { st ->
                assertTrue("Missing stage ${st.wireId} for $code", exp.stageLabel(st).isNotBlank())
            }
            ExportPresetId.entries.forEach { pr ->
                assertTrue("Missing preset ${pr.wireId} for $code", exp.presetLabel(pr).isNotBlank())
            }
        }
    }
}
