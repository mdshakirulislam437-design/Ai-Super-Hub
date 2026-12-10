package com.example

import com.example.audio.VoiceLanguageOption
import com.example.data.localizedSubtitleStudioStrings
import com.example.network.ChatApiFactory
import com.example.network.SubtitleJobApiResponse
import com.example.network.SubtitleLanguagesApiResponse
import com.example.network.SubtitleSegmentApiDto
import com.example.network.SubtitleTranscriptionJobDto
import com.example.network.SubtitleWordTimingApiDto
import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleExportMode
import com.example.subtitle.SubtitlePositionPreset
import com.example.subtitle.SubtitleProjectBundle
import com.example.subtitle.SubtitleSegment
import com.example.subtitle.SubtitleSourceType
import com.example.subtitle.SubtitleStudioHelpers
import com.example.subtitle.SubtitleStyleConfig
import com.example.subtitle.SubtitleStylePresetId
import com.example.subtitle.SubtitleTrack
import com.example.subtitle.SubtitleTrackExportSettings
import com.example.subtitle.SubtitleTranscriptionRecord
import com.example.subtitle.SubtitleUserStudioSnapshot
import com.example.subtitle.SubtitleWordTiming
import com.example.video.VideoAspectRatio
import com.example.video.VideoClipRef
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.VideoProjectType
import com.example.video.VideoStudioRoutes
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineExportPreset
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineTrackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleStudioPart9FUnitTest {

    private fun sampleVideoProject(): VideoProject = VideoProject(
        projectId = "proj_sub_9f",
        ownerId = "uid_9f",
        title = "Part 9F Subtitle Demo",
        projectType = VideoProjectType.VIDEO_EDITOR,
        aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
        videoClips = listOf(
            VideoClipRef(
                clipId = "v1",
                sourceRef = "/tmp/sample.mp4",
                trimStartMs = 0L,
                trimEndMs = 10_000L
            )
        ),
        exportSettings = VideoExportSettings(resolution = "1080p", fps = 30)
    )

    @Test
    fun `1_subtitle_generation_request_and_response_dto_mapping`() {
        val dto = SubtitleJobApiResponse(
            success = true,
            job = SubtitleTranscriptionJobDto(
                jobId = "stt_job_101",
                userId = "uid_9f",
                projectId = "proj_sub_9f",
                provider = "openai_whisper",
                status = "completed",
                sourceFileName = "sample.m4a",
                sourceMimeType = "audio/mp4",
                sourceBytes = 1024L,
                requestedLanguage = "bn",
                detectedLanguage = "bn",
                supportsCancel = true,
                supportsWordTimestamps = true,
                hasWordTimestamps = true,
                segments = listOf(
                    SubtitleSegmentApiDto(
                        segmentId = "seg_api_1",
                        startTimeMs = 500L,
                        endTimeMs = 2400L,
                        durationMs = 1900L,
                        text = "বাংলা সাবটাইটেল পরীক্ষা",
                        language = "bn",
                        confidence = 0.94f,
                        wordTimings = listOf(
                            SubtitleWordTimingApiDto("বাংলা", 500L, 1100L, 0.95f),
                            SubtitleWordTimingApiDto("সাবটাইটেল", 1120L, 1800L, 0.93f),
                            SubtitleWordTimingApiDto("পরীক্ষা", 1820L, 2400L, 0.94f)
                        )
                    )
                )
            )
        )
        val adapter = ChatApiFactory.moshi.adapter(SubtitleJobApiResponse::class.java)
        val roundTrip = adapter.fromJson(adapter.toJson(dto))
        assertNotNull(roundTrip)
        assertEquals("openai_whisper", roundTrip!!.job.provider)
        assertEquals("completed", roundTrip.job.status)
        assertTrue(roundTrip.job.hasWordTimestamps)
        assertEquals(3, roundTrip.job.segments.first().wordTimings?.size)

        val unconfiguredCapsJson = """{"success":true,"hasConfiguredProvider":false,"maxUploadBytes":26214400,"providers":[],"supportedLanguages":[],"manualLanguages":[]}"""
        val caps = ChatApiFactory.moshi.adapter(SubtitleLanguagesApiResponse::class.java).fromJson(unconfiguredCapsJson)
        assertNotNull(caps)
        assertFalse(caps!!.hasConfiguredProvider)
        assertTrue(caps.providers.isEmpty())
    }

    @Test
    fun `2_language_selection_localization_and_routes`() {
        val codes = SubtitleStudioHelpers.supportedLanguages.map { it.code }.toSet()
        assertEquals(setOf("bn", "en", "hi", "ar", "ur", "fa", "es", "fr", "de"), codes)

        for (lang in VoiceLanguageOption.entries) {
            val localized = localizedSubtitleStudioStrings(lang.code)
            assertTrue(localized.subtitleStudioTitle.isNotBlank())
            assertTrue(localized.autoCaptionsTitle.isNotBlank())
            assertTrue(localized.syncToTimelineAction.isNotBlank())
        }

        assertTrue(VideoStudioRoutes.SUBTITLE_STUDIO_HOME in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_AUTO_CAPTION in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_EDITOR in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_TRANSLATION in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_STYLE in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_TIMELINE in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_SRT_IMPORT in VideoStudioRoutes.allRoutes)
        assertTrue(VideoStudioRoutes.SUBTITLE_SRT_EXPORT in VideoStudioRoutes.allRoutes)
    }

    @Test
    fun `3_segment_model_fields_and_word_timings`() {
        val seg = SubtitleSegment(
            segmentId = "s1",
            projectId = "p1",
            subtitleTrackId = "t1",
            startTime = 1000L,
            endTime = 3500L,
            text = "Hello world",
            language = "en",
            styleId = SubtitleStylePresetId.KARAOKE.wireId,
            position = SubtitlePositionPreset.BOTTOM,
            alignment = TextAlignmentOption.CENTER,
            sourceType = SubtitleSourceType.AUTO_SPEECH_TO_TEXT,
            wordTimings = listOf(
                SubtitleWordTiming("Hello", 1000L, 1800L, 0.99f),
                SubtitleWordTiming("world", 1850L, 3500L, 0.97f)
            )
        )
        assertTrue(seg.isValidTiming)
        assertTrue(seg.hasRealWordTimings)
        assertEquals(2500L, seg.duration)
        assertEquals(SubtitleSourceType.AUTO_SPEECH_TO_TEXT, seg.sourceType)
    }

    @Test
    fun `4_time_validation_and_overlap_normalization`() {
        val overlapping = listOf(
            SubtitleSegment("s1", "p1", "t1", 0L, 3000L, text = "First"),
            SubtitleSegment("s2", "p1", "t1", 2000L, 4500L, text = "Second")
        )
        val strictReport = SubtitleStudioHelpers.validateSegments(overlapping, allowOverlapping = false)
        assertFalse(strictReport.isValid)
        assertEquals(1, strictReport.overlappingPairs.size)

        val allowedReport = SubtitleStudioHelpers.validateSegments(overlapping, allowOverlapping = true)
        assertTrue(allowedReport.isValid)

        val invalidTimes = listOf(
            SubtitleSegment("bad1", "p1", "t1", -100L, 500L, text = "Negative"),
            SubtitleSegment("bad2", "p1", "t1", 2000L, 1500L, text = "Reversed")
        )
        val badReport = SubtitleStudioHelpers.validateSegments(invalidTimes, allowOverlapping = true)
        assertFalse(badReport.isValid)
        assertTrue(badReport.errors.size >= 2)

        val normalized = SubtitleStudioHelpers.normalizeAndSort(overlapping, allowOverlapping = false)
        assertEquals(0L, normalized[0].startTime)
        assertEquals(3000L, normalized[0].endTime)
        assertEquals(3000L, normalized[1].startTime)
        assertTrue(normalized[1].endTime >= 3200L)
    }

    @Test
    fun `5_text_editing_updates_track_segment_cleanly`() {
        val orig = SubtitleSegment("s1", "p1", "t1", 500L, 2500L, text = "Old caption")
        val edited = orig.copy(text = "Updated caption text")
        val track = SubtitleTrack(
            trackId = "t1",
            projectId = "p1",
            name = "Original",
            subtitleSegments = listOf(edited)
        )
        assertEquals("Updated caption text", track.subtitleSegments.single().text)
        assertEquals(500L, track.subtitleSegments.single().startTime)
    }

    @Test
    fun `6_subtitle_splitting_preserves_word_boundaries_and_word_timings`() {
        val seg = SubtitleSegment(
            segmentId = "s_split",
            projectId = "p1",
            subtitleTrackId = "t1",
            startTime = 1000L,
            endTime = 5000L,
            duration = 4000L,
            text = "First part of subtitle second part continues",
            wordTimings = listOf(
                SubtitleWordTiming("First", 1000L, 1600L),
                SubtitleWordTiming("part", 1600L, 2200L),
                SubtitleWordTiming("second", 3100L, 3800L),
                SubtitleWordTiming("continues", 3800L, 5000L)
            )
        )
        val split = SubtitleStudioHelpers.splitSegment(seg, splitAtMs = 3000L, newSegmentId = "s_split_2")
        assertNotNull(split)
        val (left, right) = split!!
        assertEquals(1000L, left.startTime)
        assertEquals(3000L, left.endTime)
        assertEquals(3000L, right.startTime)
        assertEquals(5000L, right.endTime)
        assertEquals("s_split_2", right.segmentId)
        assertTrue(left.text.isNotBlank() && right.text.isNotBlank())
        assertEquals(2, left.wordTimings?.size)
        assertEquals(2, right.wordTimings?.size)

        val tooClose = SubtitleStudioHelpers.splitSegment(seg, splitAtMs = 1050L, newSegmentId = "x")
        assertNull(tooClose)
    }

    @Test
    fun `7_subtitle_merging_combines_adjacent_segments`() {
        val first = SubtitleSegment("s1", "p1", "t1", 1000L, 2500L, text = "Hello")
        val second = SubtitleSegment("s2", "p1", "t1", 2600L, 4200L, text = "World")
        val merged = SubtitleStudioHelpers.mergeAdjacentSegments(first, second)
        assertEquals(1000L, merged.startTime)
        assertEquals(4200L, merged.endTime)
        assertEquals(3200L, merged.duration)
        assertEquals("Hello World", merged.text)
    }

    @Test
    fun `8_timeline_synchronization_replaces_subtitle_track_and_preserves_video_clips`() {
        val initial = TimelineEngine.fromVideoProject(sampleVideoProject())
        val style = SubtitleStyleConfig.forPreset(SubtitleStylePresetId.BOLD)
        val subClip = TimelineClip(
            clipId = "subclip_1",
            projectId = initial.projectId,
            sourceUri = "",
            clipType = TimelineClipType.SUBTITLE,
            trackId = "track_subtitle",
            startTimeMs = 1000L,
            endTimeMs = 4000L,
            durationMs = 3000L,
            positionX = 0.5f,
            positionY = style.resolvedPositionY("16:9"),
            textSpec = style.toTimelineTextSpec("Synced caption", isRtl = false)
        )
        val synced = TimelineEngine.syncSubtitleTrackClips(initial, listOf(subClip))
        assertTrue(synced is TimelineOperationResult.Success)
        val nextState = (synced as TimelineOperationResult.Success).state
        assertTrue(nextState.tracks.any { it.trackType == TimelineTrackType.SUBTITLE })
        assertEquals(1, nextState.clips.count { it.clipType == TimelineClipType.SUBTITLE })
        assertEquals(1, nextState.clips.count { it.clipType == TimelineClipType.VIDEO })
    }

    @Test
    fun `9_translation_creates_separate_track_while_preserving_original_track`() {
        val original = SubtitleTrack(
            trackId = "trk_orig",
            projectId = "p1",
            name = "Original Captions",
            sourceLanguage = "en",
            targetLanguage = "en",
            isOriginal = true,
            subtitleSegments = listOf(
                SubtitleSegment("s1", "p1", "trk_orig", 0L, 2000L, text = "Welcome to AI Super Hub")
            )
        )
        val translated = SubtitleTrack(
            trackId = "trk_bn",
            projectId = "p1",
            name = "Bengali Translation",
            sourceLanguage = "en",
            targetLanguage = "bn",
            isOriginal = false,
            subtitleSegments = listOf(
                SubtitleSegment(
                    "s1_bn",
                    "p1",
                    "trk_bn",
                    0L,
                    2000L,
                    text = "এআই সুপার হাবে স্বাগতম",
                    language = "bn",
                    sourceType = SubtitleSourceType.AI_TRANSLATED
                )
            )
        )
        val bundle = SubtitleProjectBundle(
            projectId = "p1",
            userId = "u1",
            tracks = listOf(original, translated),
            activeTrackId = translated.trackId
        )
        assertEquals(2, bundle.tracks.size)
        assertEquals("Welcome to AI Super Hub", bundle.tracks.first { it.isOriginal }.subtitleSegments.first().text)
        assertEquals("এআই সুপার হাবে স্বাগতম", bundle.tracks.first { !it.isOriginal }.subtitleSegments.first().text)
    }

    @Test
    fun `10_style_presets_and_safe_area_bounds`() {
        val presets = SubtitleStyleConfig.allPresets()
        assertEquals(8, presets.size)
        val verticalSafe = SubtitleStudioHelpers.safeAreaBounds("9:16")
        val customOutOfBounds = SubtitleStyleConfig.classic().copy(
            position = SubtitlePositionPreset.CUSTOM,
            customPositionX = 0.01f,
            customPositionY = 0.99f
        )
        assertTrue(customOutOfBounds.resolvedPositionX("9:16") >= verticalSafe.minX)
        assertTrue(customOutOfBounds.resolvedPositionY("9:16") <= verticalSafe.maxY)

        val spec = presets.first { it.preset == SubtitleStylePresetId.HIGHLIGHT }.toTimelineTextSpec("Styled Line")
        assertEquals(SubtitleStylePresetId.HIGHLIGHT.wireId, spec.subtitleStyleId)
    }

    @Test
    fun `11_srt_import_parses_utf8_bom_crlf_and_reports_invalid_blocks`() {
        val rawSrt = "\uFEFF1\r\n00:00:01,250 --> 00:00:03,500\r\nFirst line\r\nSecond line\r\n\r\n" +
            "2\r\ninvalid_timecode_here\r\nShould skip\r\n\r\n" +
            "3\r\n00:00:05,000 --> 00:00:04,000\r\nEnd before start\r\n\r\n" +
            "4\r\n00:00:06,000 --> 00:00:08,100\r\nClean final cue\r\n"

        val result = SrtParserAndFormatter.parse(
            rawSrt = rawSrt,
            projectId = "p1",
            subtitleTrackId = "t1",
            language = "en"
        )
        assertEquals(2, result.segments.size)
        assertEquals(2, result.skippedBlocks)
        assertEquals(2, result.errors.size)
        assertEquals("First line\nSecond line", result.segments[0].text)
        assertEquals(1250L, result.segments[0].startTime)
        assertEquals(3500L, result.segments[0].endTime)
    }

    @Test
    fun `12_srt_export_formats_sorted_canonical_timecodes`() {
        val segments = listOf(
            SubtitleSegment("s2", "p1", "t1", 5100L, 8450L, text = "Second cue"),
            SubtitleSegment("s1", "p1", "t1", 250L, 2000L, text = "First cue")
        )
        val exported = SrtParserAndFormatter.format(segments)
        assertTrue(exported.contains("1\n00:00:00,250 --> 00:00:02,000\nFirst cue"))
        assertTrue(exported.contains("2\n00:00:05,100 --> 00:00:08,450\nSecond cue"))
    }

    @Test
    fun `13_bengali_unicode_preserves_through_srt_roundtrip`() {
        val bengaliText = "স্বাগতম! আজকের ভিডিওতে আমরা এআই সাবটাইটেল দেখবো।"
        val seg = SubtitleSegment("bn1", "p1", "t1", 1200L, 4600L, text = bengaliText, language = "bn")
        val srt = SrtParserAndFormatter.format(listOf(seg))
        val parsed = SrtParserAndFormatter.parse(srt, "p1", "t1", language = "bn")
        assertEquals(1, parsed.segments.size)
        assertEquals(bengaliText, parsed.segments.first().text)
        assertFalse(SubtitleStudioHelpers.isTextRtl(bengaliText, "bn"))
    }

    @Test
    fun `14_rtl_detection_for_arabic_urdu_persian_and_alignment_flip`() {
        assertTrue(SubtitleStudioHelpers.isTextRtl("مرحبا بكم في الاستوديو", "ar"))
        assertTrue(SubtitleStudioHelpers.isTextRtl("ویڈیو ایڈیٹر میں خوش آمدید", "ur"))
        assertTrue(SubtitleStudioHelpers.isTextRtl("به استودیو خوش آمدید", "fa"))

        val rtlSpec = SubtitleStyleConfig.classic()
            .copy(alignment = TextAlignmentOption.START)
            .toTimelineTextSpec("مرحبا بكم", isRtl = true)
        assertEquals(TextAlignmentOption.END, rtlSpec.alignment)
    }

    @Test
    fun `15_video_export_preset_tracks_burn_in_none_and_companion_srt`() {
        val presetBurn = TimelineExportPreset(
            resolution = "1080p",
            fps = 30,
            subtitleRenderMode = SubtitleExportMode.BURN_IN.wireId,
            exportCompanionSrt = true
        )
        assertEquals("burn_in", presetBurn.subtitleRenderMode)
        assertTrue(presetBurn.exportCompanionSrt)

        val presetNone = presetBurn.copy(subtitleRenderMode = SubtitleExportMode.NONE.wireId)
        assertEquals("none", presetNone.subtitleRenderMode)
    }

    @Test
    fun `16_autosave_snapshot_json_roundtrip_restores_all_subtitle_tracks_and_history`() {
        val snapshot = SubtitleUserStudioSnapshot(
            userId = "uid_9f",
            bundles = listOf(
                SubtitleProjectBundle(
                    projectId = "proj_sub_9f",
                    userId = "uid_9f",
                    projectTitle = "Saved Subtitle Project",
                    aspectRatio = "9:16",
                    activeTrackId = "trk_bn",
                    tracks = listOf(
                        SubtitleTrack(
                            trackId = "trk_bn",
                            projectId = "proj_sub_9f",
                            name = "Bengali Track",
                            sourceLanguage = "bn",
                            targetLanguage = "bn",
                            subtitleSegments = listOf(
                                SubtitleSegment("seg1", "proj_sub_9f", "trk_bn", 0L, 2500L, text = "হ্যালো বাংলাদেশ", language = "bn")
                            ),
                            subtitleStyle = SubtitleStyleConfig.forPreset(SubtitleStylePresetId.HIGHLIGHT),
                            exportSettings = SubtitleTrackExportSettings(
                                renderMode = SubtitleExportMode.BURN_IN,
                                alsoExportSidecarSrt = true,
                                activeTrackId = "trk_bn"
                            )
                        )
                    )
                )
            ),
            recentTranscriptions = listOf(
                SubtitleTranscriptionRecord(
                    jobId = "stt_1",
                    projectId = "proj_sub_9f",
                    provider = "openai_whisper",
                    sourceFileName = "voice.m4a",
                    requestedLanguage = "bn",
                    detectedLanguage = "bn",
                    segmentCount = 1,
                    hasWordTimestamps = false,
                    status = "completed"
                )
            )
        )
        val adapter = ChatApiFactory.moshi.adapter(SubtitleUserStudioSnapshot::class.java)
        val json = adapter.toJson(snapshot)
        val restored = adapter.fromJson(json)
        assertNotNull(restored)
        assertEquals("uid_9f", restored!!.userId)
        assertEquals("9:16", restored.bundles.single().aspectRatio)
        assertEquals("হ্যালো বাংলাদেশ", restored.bundles.single().tracks.single().subtitleSegments.single().text)
        assertEquals(SubtitleStylePresetId.HIGHLIGHT, restored.bundles.single().tracks.single().subtitleStyle.preset)
        assertTrue(restored.bundles.single().tracks.single().exportSettings.alsoExportSidecarSrt)
        assertEquals(1, restored.recentTranscriptions.size)
    }
}
