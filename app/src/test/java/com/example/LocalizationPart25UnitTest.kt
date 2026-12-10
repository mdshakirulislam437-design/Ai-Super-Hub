package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ai.LanguageDetector
import com.example.data.LanguageData
import com.example.data.LanguageSupportStatus
import com.example.i18n.FormattingUtils
import com.example.i18n.LazyLanguagePackLoader
import com.example.i18n.PackReviewState
import com.example.i18n.SearchTextNormalizer
import com.example.service.ChatError
import com.example.service.ChatErrorLocalizer
import com.example.translation.TranslationDomainHelpers
import com.example.translation.TranslationLanguageOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationPart25UnitTest {

    private lateinit var app: Application

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        LazyLanguagePackLoader.clearForTesting()
    }

    @Test
    fun languageCatalogHas22PacksAndHonestReviewStatuses() {
        assertEquals(22, LanguageData.initial22Codes.size)
        val languages = LanguageData.supportedLanguages
        val codes = languages.map { it.code }.toSet()
        assertTrue(codes.containsAll(LanguageData.initial22Codes))

        val reviewed = languages.filter { it.supportStatus == LanguageSupportStatus.REVIEWED }.map { it.code }.toSet()
        assertEquals(setOf("en", "bn"), reviewed)

        val rtlCodes = languages.filter { it.isRtl }.map { it.code }.toSet()
        assertEquals(setOf("ar", "ur", "fa"), rtlCodes)
    }

    @Test
    fun lazyLoaderLoadsOnDemandCachesAndCanonicalizesAliases() {
        assertFalse(LazyLanguagePackLoader.isLoadedInMemory("zh-CN"))

        val simplified = LazyLanguagePackLoader.loadPack(app, "zh-Hans")
        assertNotNull(simplified)
        assertEquals("zh-CN", simplified!!.code)
        assertEquals(PackReviewState.PARTIAL, simplified.status)
        assertTrue(LazyLanguagePackLoader.isLoadedInMemory("zh-CN"))
        assertFalse(LazyLanguagePackLoader.isLoadedInMemory("ja"))

        val traditional = LazyLanguagePackLoader.loadPack(app, "zh-Hant")
        assertNotNull(traditional)
        assertEquals("zh-TW", traditional!!.code)

        val bangla = LazyLanguagePackLoader.loadPack(app, "bn-BD")
        assertNotNull(bangla)
        assertEquals("bn", bangla!!.code)
        assertEquals(PackReviewState.REVIEWED, bangla.status)
    }

    @Test
    fun lazyLoaderResolvesFallbackChainAndRecordsMissingKeyTelemetry() {
        val resolvedMissing = LazyLanguagePackLoader.resolveString(
            context = app,
            key = "nonexistent.translation.key",
            selectedCode = "es",
            fallbackCode = "en"
        )
        assertEquals("nonexistent.translation.key", resolvedMissing)
        val telemetry = LazyLanguagePackLoader.getMissingKeyTelemetry()
        assertTrue(telemetry.any { it.key == "nonexistent.translation.key" && it.languageCode == "es" })
    }

    @Test
    fun formattingUtilsPreservesFinancialAmountsWhileLocalizingDisplay() {
        val ts = 1765152000000L // fixed UTC timestamp
        val utc = TimeZone.getTimeZone("UTC")
        val enDateTime = FormattingUtils.formatDateTime(ts, "en", includeTimezone = false, timeZone = utc)
        val bnDateTime = FormattingUtils.formatDateTime(ts, "bn", includeTimezone = false, timeZone = utc)
        assertTrue(enDateTime.isNotBlank())
        assertTrue(bnDateTime.isNotBlank())
        assertNotEquals(enDateTime, bnDateTime)

        val enInt = FormattingUtils.formatNumber(1250L, "en")
        val bnInt = FormattingUtils.formatNumber(1250L, "bn")
        assertTrue(enInt.contains("1"))
        assertTrue(bnInt.contains("১"))

        // Currency formatting displays 10 BDT and 20 BDT without FX conversion to USD
        val basicEn = FormattingUtils.formatCurrencyDisplay(10.0, "BDT", "en")
        val basicBn = FormattingUtils.formatCurrencyDisplay(10.0, "BDT", "bn")
        assertTrue(basicEn.contains("10"))
        assertFalse(basicEn.contains("$"))
        assertTrue(basicBn.contains("১০"))
    }

    @Test
    fun searchTextNormalizerHandlesUnicodeNfcAndMultilingualScripts() {
        assertTrue(SearchTextNormalizer.matchesQuery("বাংলা ভাষায় এআই", "বাংলা"))
        assertTrue(SearchTextNormalizer.matchesQuery("الذكاء الاصطناعي", "الذكاء"))
        val nfdFrench = "Sécurité".replace("é", "e\u0301")
        assertTrue(SearchTextNormalizer.matchesQuery("Sécurité des comptes", nfdFrench))
        assertFalse(SearchTextNormalizer.matchesQuery("English Settings", "日本語"))
    }

    @Test
    fun languageDetectorAndChatErrorLocalizerPreservePromptsAndLocalizeErrors() {
        val originalPrompt = "কৃত্রিম বুদ্ধিমত্তা কীভাবে কাজ করে?"
        val autoResolved = LanguageDetector.resolve(LanguageDetector.AUTO_CODE, originalPrompt)
        assertEquals("bn", autoResolved.detectedCode)
        assertEquals(LanguageDetector.AUTO_CODE, autoResolved.requestValue)

        val explicitResolved = LanguageDetector.resolve("ar", "Explain neural networks")
        assertEquals("ar", explicitResolved.requestValue)
        assertEquals("ar", explicitResolved.detectedCode)

        assertEquals("ur", LanguageDetector.detectScriptLanguageCode("یہ اردو زبان کا پیغام ہے"))
        assertEquals("fa", LanguageDetector.detectScriptLanguageCode("این یک پیام فارسی است"))

        val bnNetErr = ChatErrorLocalizer.localize(ChatError.InternetUnavailable, "bn")
        val arNetErr = ChatErrorLocalizer.localize(ChatError.InternetUnavailable, "ar")
        val enNetErr = ChatErrorLocalizer.localize(ChatError.InternetUnavailable, "en")
        assertTrue(bnNetErr.contains("ইন্টারনেট"))
        assertTrue(arNetErr.contains("الإنترنت"))
        assertTrue(enNetErr.contains("Internet"))
    }

    @Test
    fun translationHelpersNormalizeChineseAndBengaliAliases() {
        val swapped = TranslationDomainHelpers.swapLanguageCodes("auto", "zh-Hans", detectedSourceCode = "bn-BD")
        assertEquals("zh-CN", swapped.first)
        assertEquals("bn", swapped.second)

        val label = TranslationDomainHelpers.languageDisplayLabel(
            "zh-Hant",
            listOf(TranslationLanguageOption("zh-TW", "Chinese (Traditional)", "繁體中文"))
        )
        assertTrue(label.contains("繁體中文"))
    }
}
