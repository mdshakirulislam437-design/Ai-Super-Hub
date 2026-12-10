package com.example

import com.example.data.LanguageData
import com.example.network.BackendConfiguration
import com.example.network.UnauthenticatedBackendAuthProvider
import com.example.service.AIConfigurationService
import com.example.translation.DocumentTranslationDraft
import com.example.translation.ImageTranslationDraft
import com.example.translation.TranslationDocumentExporter
import com.example.translation.TranslationDomainHelpers
import com.example.translation.TranslationHistoryRecord
import com.example.translation.TranslationRepository
import com.example.translation.TranslationService
import com.example.translation.TranslationTone
import com.example.translation.VocabularyItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipInputStream

class TranslationStudioPart14UnitTest {

    @Test
    fun textAndDictionaryValidationRejectEmptyAndOversizedInputs() {
        assertTrue(TranslationDomainHelpers.validateTextInput("").isFailure)
        assertTrue(TranslationDomainHelpers.validateTextInput("   \n  ").isFailure)
        assertTrue(TranslationDomainHelpers.validateTextInput("a".repeat(12_001)).isFailure)
        assertEquals("Hello world", TranslationDomainHelpers.validateTextInput("  Hello world  ").getOrNull())

        assertTrue(TranslationDomainHelpers.validateDictionaryTerm("").isFailure)
        assertTrue(TranslationDomainHelpers.validateDictionaryTerm("x".repeat(161)).isFailure)
        assertEquals("serenity", TranslationDomainHelpers.validateDictionaryTerm("  serenity ").getOrNull())
    }

    @Test
    fun documentAndImageUploadValidationEnforcesTypesSizesAndReadability() {
        assertTrue(
            TranslationDomainHelpers.validateDocumentUpload(
                fileName = "contract.pdf",
                mimeType = "application/pdf",
                sizeBytes = 2_048L,
                extractedText = "Section 1: Overview"
            ).isSuccess
        )
        assertTrue(
            TranslationDomainHelpers.validateDocumentUpload(
                fileName = "notes.docx",
                mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                sizeBytes = 1_024L,
                extractedText = "Meeting summary"
            ).isSuccess
        )
        assertTrue(
            TranslationDomainHelpers.validateDocumentUpload(
                fileName = "malware.exe",
                mimeType = "application/octet-stream",
                sizeBytes = 512L,
                extractedText = "binary"
            ).isFailure
        )
        assertTrue(
            TranslationDomainHelpers.validateDocumentUpload(
                fileName = "scanned.pdf",
                mimeType = "application/pdf",
                sizeBytes = 1024L,
                extractedText = "   "
            ).isFailure
        )
        assertTrue(
            TranslationDomainHelpers.validateDocumentUpload(
                fileName = "huge.txt",
                mimeType = "text/plain",
                sizeBytes = TranslationDomainHelpers.MAX_DOCUMENT_BYTES + 1L,
                extractedText = "hello"
            ).isFailure
        )

        assertEquals(
            "image/jpeg",
            TranslationDomainHelpers.validateImageUpload("image/jpg", 4_096L, 10_000_000L).getOrNull()
        )
        assertEquals(
            "image/webp",
            TranslationDomainHelpers.validateImageUpload("image/webp", 4_096L, 10_000_000L).getOrNull()
        )
        assertTrue(
            TranslationDomainHelpers.validateImageUpload("image/gif", 4_096L, 10_000_000L).isFailure
        )
        assertTrue(
            TranslationDomainHelpers.validateImageUpload("image/png", 0L, 10_000_000L).isFailure
        )
        assertTrue(
            TranslationDomainHelpers.validateImageUpload("image/png", 10_000_001L, 10_000_000L).isFailure
        )
    }

    @Test
    fun languageSwappingHandlesExplicitPairsAndAutoDetectedSources() {
        val explicit = TranslationDomainHelpers.swapLanguageCodes("en", "bn")
        assertEquals("bn" to "en", explicit)

        val autoDetected = TranslationDomainHelpers.swapLanguageCodes(
            sourceCode = "auto",
            targetCode = "es",
            detectedSourceCode = "fr"
        )
        assertEquals("es" to "fr", autoDetected)

        val autoFallbackEn = TranslationDomainHelpers.swapLanguageCodes(
            sourceCode = "auto",
            targetCode = "ar",
            detectedSourceCode = null
        )
        assertEquals("ar" to "en", autoFallbackEn)

        val cannotSwapToAuto = TranslationDomainHelpers.swapLanguageCodes("en", "auto")
        assertEquals("en" to "auto", cannotSwapToAuto)
    }

    @Test
    fun repositoryEnforcesPerUserIsolationAndHistoryVocabularyCrud() {
        val tempDir = Files.createTempDirectory("translation_repo_part14_test").toFile()
        try {
            val repo = TranslationRepository { tempDir }
            val record = TranslationHistoryRecord(
                id = "tr_1",
                userId = "user_a",
                kind = "text",
                sourceText = "Good morning",
                translatedText = "সুপ্রভাত",
                sourceLanguage = "en",
                detectedSourceLanguage = "en",
                targetLanguage = "bn",
                tone = "neutral",
                isFavorite = false,
                createdAtMillis = 100L,
                updatedAtMillis = 100L
            )
            assertTrue(repo.saveHistory("user_a", record).isSuccess)
            assertEquals(1, repo.listHistory("user_a").size)
            assertTrue(repo.listHistory("user_b").isEmpty())

            // Cross-user mutation rejection
            assertTrue(repo.saveHistory("user_b", record).isFailure)
            assertTrue(repo.toggleFavoriteHistory("user_b", "tr_1").isFailure)
            assertTrue(repo.deleteHistory("user_b", "tr_1").isFailure)

            val favorited = repo.toggleFavoriteHistory("user_a", "tr_1").getOrThrow()
            assertTrue(favorited.isFavorite)

            val vocab = VocabularyItem(
                id = "voc_1",
                userId = "user_a",
                term = "Grateful",
                translation = "কৃতজ্ঞ",
                sourceLanguage = "en",
                targetLanguage = "bn",
                partOfSpeech = "adjective",
                pronunciation = "/ˈɡreɪtfəl/",
                exampleSentence = "I am grateful for your help.",
                createdAtMillis = 200L
            )
            assertTrue(repo.saveVocabulary("user_a", vocab).isSuccess)
            assertEquals(1, repo.listVocabulary("user_a").size)
            assertTrue(repo.listVocabulary("user_b").isEmpty())
            assertTrue(repo.deleteVocabulary("user_b", "voc_1").isFailure)
            assertTrue(repo.deleteVocabulary("user_a", "voc_1").isSuccess)
            assertTrue(repo.listVocabulary("user_a").isEmpty())

            assertTrue(repo.clearHistory("user_a").isSuccess)
            assertTrue(repo.listHistory("user_a").isEmpty())

            repo.clearForUser("user_a")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun exporterBuildsValidPlainTextAndDocxZipArchiveWithEscapedXml() {
        val txt = TranslationDocumentExporter.buildPlainTextPayload(
            title = "Annual Report",
            sourceLangLabel = "English",
            targetLangLabel = "Bengali",
            translatedText = "বার্ষিক প্রতিবেদন <2026> & সারসংক্ষেপ",
            disclaimer = "Machine translation"
        )
        assertTrue(txt.contains("Annual Report"))
        assertTrue(txt.contains("Source: English -> Target: Bengali"))
        assertTrue(txt.contains("বার্ষিক প্রতিবেদন <2026> & সারসংক্ষেপ"))

        val docxBytes = TranslationDocumentExporter.buildDocxBytes(
            title = "Annual & Quarterly <Report>",
            sourceLangLabel = "English",
            targetLangLabel = "Spanish",
            translatedText = "Informe anual & trimestre",
            disclaimer = "AI-generated machine translation"
        )
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = String(zis.readBytes(), StandardCharsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("word/document.xml"))
        val docXml = entries.getValue("word/document.xml")
        assertTrue(docXml.contains("Annual &amp; Quarterly &lt;Report&gt;"))
        assertTrue(docXml.contains("Informe anual &amp; trimestre"))
    }

    @Test
    fun serviceReportsMissingBackendInsteadOfFakingTranslationsOrOcr() = runBlocking {
        val service = TranslationService(
            configService = AIConfigurationService(BackendConfiguration(rawBaseUrl = "")),
            authProvider = UnauthenticatedBackendAuthProvider()
        )
        assertFalse(service.isBackendConfigured)

        val caps = service.getCapabilities(
            deviceSpeechAvailable = false,
            deviceTtsAvailable = false
        ).getOrThrow()
        assertFalse(caps.translationAvailable)
        assertFalse(caps.ocrAvailable)
        assertFalse(caps.sttAvailable)
        assertFalse(caps.ttsAvailable)

        val textResult = service.translateText("Hello", "en", "es", TranslationTone.NEUTRAL)
        assertTrue(textResult.isFailure)
        assertTrue(textResult.exceptionOrNull()?.message?.contains("unavailable", ignoreCase = true) == true)

        val docResult = service.translateDocument(
            draft = DocumentTranslationDraft(
                fileName = "memo.txt",
                mimeType = "text/plain",
                sizeBytes = 64L,
                extractedText = "Team meeting at 10 AM.",
                isReadable = true,
                extractionNote = "Plain text"
            ),
            sourceLanguage = "en",
            targetLanguage = "fr",
            tone = TranslationTone.PROFESSIONAL
        )
        assertTrue(docResult.isFailure)

        val imageResult = service.translateImage(
            draft = ImageTranslationDraft(
                fileName = "sign.png",
                mimeType = "image/png",
                sizeBytes = 1024L,
                imageBase64 = "ZmFrZQ=="
            ),
            sourceLanguageHint = "auto",
            targetLanguage = "en",
            tone = TranslationTone.NEUTRAL,
            maxBytes = 10_000_000L
        )
        assertTrue(imageResult.isFailure)

        val dictResult = service.lookupDictionary("bonjour", "fr", "en")
        assertTrue(dictResult.isFailure)
    }

    @Test
    fun multilingualStringsAndRtlFlagsWorkForTranslationStudio() {
        val en = LanguageData.getStrings("en")
        assertEquals("AI Translation Studio", en.translationStudio.studioTitle)

        val bn = LanguageData.getStrings("bn")
        assertEquals("AI ট্রান্সলেশন স্টুডিও", bn.translationStudio.studioTitle)

        val hi = LanguageData.getStrings("hi")
        assertEquals("AI अनुवाद स्टूडियो", hi.translationStudio.studioTitle)

        val ur = LanguageData.getStrings("ur")
        assertTrue(LanguageData.findByCode("ur").isRtl)
        assertTrue(ur.translationStudio.studioTitle.isNotBlank())

        val ar = LanguageData.getStrings("ar")
        assertTrue(LanguageData.findByCode("ar").isRtl)
        assertTrue(ar.translationStudio.textTitle.isNotBlank())
    }
}
