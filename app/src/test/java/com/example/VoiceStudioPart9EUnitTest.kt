package com.example

import com.example.audio.NarrationScriptDraft
import com.example.audio.NarrationSegment
import com.example.audio.NarrationSegmentStatus
import com.example.audio.VoiceCatalogEntry
import com.example.audio.VoiceCatalogHelper
import com.example.audio.VoiceLanguageOption
import com.example.audio.VoiceSettingsValidator
import com.example.audio.VoiceStyleCategory
import com.example.audio.VoiceTextSegmentation
import com.example.audio.VoiceValidationResult
import com.example.audio.WavAudioCombiner
import com.example.data.localizedVideoStudioStrings
import com.example.data.localizedVoiceStudioStrings
import com.example.video.VideoStudioRoutes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VoiceStudioPart9EUnitTest {

    @Test
    fun textSegmentationPreservesParagraphsAndMultilingualSentenceBoundaries() {
        val longBn = "প্রথম বাক্য বাংলায়। দ্বিতীয় বাক্য এখানে রয়েছে। তৃতীয় বাক্যটিও সমান গুরুত্বপূর্ণ।"
        val longEn = "First sentence is here. Second sentence follows immediately! Third sentence finishes the block?"
        val longUr = "یہ پہلا جملہ ہے۔ کیا یہ دوسرا سوال ہے؟"
        val combined = "$longBn\n\n$longEn\n$longUr"

        val segments = VoiceTextSegmentation.splitIntoParagraphSegments(combined, maxCharsPerSegment = 100)
        assertTrue(segments.size >= 3)
        assertTrue(segments.first().contains("প্রথম বাক্য বাংলায়"))
        assertTrue(segments.any { it.contains("First sentence is here.") })
        assertTrue(segments.last().contains("یہ پہلا جملہ ہے"))
    }

    @Test
    fun languageHeuristicDetectsPriorityAndRtlScripts() {
        assertEquals("bn", VoiceTextSegmentation.detectLanguageHeuristic("এআই সুপার হাব ভয়েস স্টুডিও"))
        assertEquals("hi", VoiceTextSegmentation.detectLanguageHeuristic("एआई सुपर हब वॉइस स्टूडियो"))
        assertEquals("ar", VoiceTextSegmentation.detectLanguageHeuristic("مرحبا بكم في استوديو الصوت"))
        assertEquals("ur", VoiceTextSegmentation.detectLanguageHeuristic("اے آئی سپر ہب وائس اسٹوڈیو میں خوش آمدید"))
        assertEquals("fa", VoiceTextSegmentation.detectLanguageHeuristic("به استودیو صدای هوش مصنوعی خوش آمدید"))
        assertEquals("es", VoiceTextSegmentation.detectLanguageHeuristic("¡Hola! ¿Cómo estás hoy, niño?"))
        assertEquals("fr", VoiceTextSegmentation.detectLanguageHeuristic("Ça va très bien aujourd'hui à Paris"))
        assertEquals("en", VoiceTextSegmentation.detectLanguageHeuristic("Welcome to AI Super Hub Voice Studio"))

        assertTrue(VoiceLanguageOption.isRtlCode("ar"))
        assertTrue(VoiceLanguageOption.isRtlCode("ur"))
        assertTrue(VoiceLanguageOption.isRtlCode("fa"))
        assertFalse(VoiceLanguageOption.isRtlCode("bn"))
        assertFalse(VoiceLanguageOption.isRtlCode("en"))
    }

    @Test
    fun voiceCatalogFilteringMatchesLanguageStyleSearchAndFavorites() {
        val catalog = VoiceCatalogHelper.buildDemoModeCatalog()
        assertEquals(5, catalog.size)

        val rtlCalm = VoiceCatalogHelper.filterVoices(
            voices = catalog,
            languageCode = "fa",
            styleWireId = VoiceStyleCategory.CALM.wireId,
            searchQuery = "",
            favoritesOnly = false,
            favoriteIds = emptySet()
        )
        assertEquals(listOf("demo_sage"), rtlCalm.map { it.voiceId })

        val favOnly = VoiceCatalogHelper.filterVoices(
            voices = catalog,
            languageCode = "all",
            styleWireId = "all",
            searchQuery = "doc",
            favoritesOnly = true,
            favoriteIds = setOf("demo_onyx")
        )
        assertEquals(listOf("demo_onyx"), favOnly.map { it.voiceId })
    }

    @Test
    fun settingsValidatorRejectsInvalidInputsAndIncompatibleVoiceLanguages() {
        val strictArabicVoice = VoiceCatalogEntry(
            voiceId = "ar_only",
            providerId = "custom_tts",
            displayName = "Arabic Only",
            supportedLanguages = listOf("ar"),
            available = true
        )

        val emptyErr = VoiceSettingsValidator.validateSettings("   ", "en", strictArabicVoice, 1.0f, 1.0f)
        assertTrue(emptyErr is VoiceValidationResult.Invalid)

        val speedErr = VoiceSettingsValidator.validateSettings("Hello", "ar", strictArabicVoice, 2.5f, 1.0f)
        assertTrue(speedErr is VoiceValidationResult.Invalid)

        val langMismatchErr = VoiceSettingsValidator.validateSettings("বাংলা টেক্সট", "bn", strictArabicVoice, 1.0f, 1.0f)
        assertTrue(langMismatchErr is VoiceValidationResult.Invalid)

        val validRes = VoiceSettingsValidator.validateSettings("مرحبا", "ar", strictArabicVoice, 1.1f, 1.0f)
        assertTrue(validRes is VoiceValidationResult.Valid)
    }

    @Test
    fun segmentTimingCalculatorComputesOrderedNonOverlappingMarkersFromRealDurations() {
        val segments = listOf(
            NarrationSegment(
                segmentId = "s2",
                order = 1,
                text = "Second scene narration",
                durationMs = 2400L,
                pauseBeforeMs = 500L,
                generatedAudioUri = "/tmp/s2.wav"
            ),
            NarrationSegment(
                segmentId = "s1",
                order = 0,
                text = "First scene narration",
                durationMs = 1800L,
                pauseBeforeMs = 200L,
                generatedAudioUri = "/tmp/s1.wav"
            )
        )

        val timings = VoiceSettingsValidator.computeSegmentTimings(segments, initialOffsetMs = 1000L)
        assertEquals(2, timings.size)
        assertEquals(1200L, timings[0].startMs)
        assertEquals(3000L, timings[0].endMs)
        assertEquals(3500L, timings[1].startMs)
        assertEquals(5900L, timings[1].endMs)
        assertTrue(timings.all { it.hasAudio })
    }

    @Test
    fun demoCadenceWavGeneratorCreatesValidPlayableRiffWavFile() = runBlocking {
        val tmp = File.createTempFile("voice_demo_test", ".wav")
        try {
            val dur = WavAudioCombiner.generateDemoVoiceCadenceWav(
                outFile = tmp,
                text = "Testing demo voice synthesis cadence output.",
                languageCode = "en",
                speed = 1.0f,
                pitch = 1.0f,
                style = VoiceStyleCategory.NARRATION
            )
            assertTrue(dur >= 900L)
            assertTrue(tmp.exists())
            assertTrue(tmp.length() > 44L)
            val header = tmp.readBytes().copyOfRange(0, 12).toString(Charsets.US_ASCII)
            assertTrue(header.startsWith("RIFF"))
            assertTrue(header.endsWith("WAVE"))
        } finally {
            tmp.delete()
        }
        Unit
    }

    @Test
    fun scriptDraftPreservesOriginalScriptAndTracksSegmentStatuses() {
        val draft = NarrationScriptDraft(
            draftId = "draft_1",
            title = "Product Intro",
            originalScript = "Original user script stays untouched.",
            pendingAiSuggestion = "Proposed AI improvement.",
            pendingAiActionLabel = "Improve narration",
            segments = listOf(
                NarrationSegment(
                    segmentId = "seg_1",
                    order = 0,
                    text = "Original user script stays untouched.",
                    generationStatus = NarrationSegmentStatus.GENERATING.wireId
                )
            )
        )
        assertEquals("Original user script stays untouched.", draft.originalScript)
        assertNotNull(draft.pendingAiSuggestion)
        assertEquals(NarrationSegmentStatus.GENERATING, draft.segments.first().statusEnum)
    }

    @Test
    fun localizationAndRoutesCoverAllEightLanguagesAndSevenVoiceScreens() {
        val supportedAppLangs = listOf("en", "bn", "hi", "ar", "ur", "fa", "es", "fr")
        supportedAppLangs.forEach { code ->
            val voiceStrings = localizedVoiceStudioStrings(code)
            val videoStrings = localizedVideoStudioStrings(code)
            assertTrue("Missing voiceStudioTitle for $code", voiceStrings.voiceStudioTitle.isNotBlank())
            assertTrue("Missing demoModeBannerTitle for $code", voiceStrings.demoModeBannerTitle.isNotBlank())
            assertTrue("Missing wordTimingUnavailableNote for $code", voiceStrings.wordTimingUnavailableNote.isNotBlank())
            assertEquals(voiceStrings.voiceStudioTitle, videoStrings.voice.voiceStudioTitle)
        }

        val requiredRoutes = listOf(
            VideoStudioRoutes.VOICE_STUDIO_HOME,
            VideoStudioRoutes.VOICE_TEXT_TO_SPEECH,
            VideoStudioRoutes.VOICE_SCRIPT_TO_VOICE,
            VideoStudioRoutes.VOICE_LIBRARY,
            VideoStudioRoutes.VOICE_PREVIEW,
            VideoStudioRoutes.VOICE_NARRATION_EDITOR,
            VideoStudioRoutes.VOICE_GENERATION_HISTORY
        )
        requiredRoutes.forEach { route ->
            assertTrue("Route missing from allRoutes: $route", route in VideoStudioRoutes.allRoutes)
            assertTrue("Route failed isVideoStudioRoute: $route", VideoStudioRoutes.isVideoStudioRoute(route))
        }
    }
}
