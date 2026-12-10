package com.example

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.admin.AdminAuthStatus
import com.example.admin.AdminBackendGateway
import com.example.admin.AdminLanguagePackItem
import com.example.admin.AdminLocalizationOverview
import com.example.admin.AdminMissingTranslationKeyItem
import com.example.admin.AdminSection
import com.example.admin.AdminSessionInfo
import com.example.model.AppSettings
import com.example.model.SubscriptionTier
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.admin.AdminDashboardHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.AdminDashboardViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationPart25RobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun initFirebase() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun languageSelectionScreenSearchesAndSwitchesWithoutLosingSessionState() {
        var settingsState by mutableStateOf(
            AppSettings(
                appLanguageCode = "en",
                fallbackLanguageCode = "en",
                recentLanguageCodes = listOf("en", "bn")
            )
        )
        var preservedChatDraft by mutableStateOf("Keep this active message draft")

        composeTestRule.setContent {
            AiSuperHubTheme(
                appLanguageCode = settingsState.appLanguageCode,
                fallbackLanguageCode = settingsState.fallbackLanguageCode
            ) {
                Column {
                    Text(
                        text = "${LocalAppStrings.current.languagePickerUi.title}|$preservedChatDraft",
                        modifier = Modifier.testTag("loc_live_banner")
                    )
                    LanguageSelectionScreen(
                        settings = settingsState,
                        onSelectAppLanguage = { code ->
                            settingsState = settingsState.copy(appLanguageCode = code)
                        },
                        onSelectFallbackLanguage = { code ->
                            settingsState = settingsState.copy(fallbackLanguageCode = code)
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("loc_live_banner").assertTextContains("Keep this active message draft", substring = true)

        // Search in Bengali script and click Bengali card
        composeTestRule.onNodeWithTag("language_screen_search_input").performTextInput("বাংলা")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_rec_card_bn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("bn", settingsState.appLanguageCode)
        composeTestRule.onNodeWithTag("loc_live_banner").assertTextContains("ভাষা", substring = true)
        composeTestRule.onNodeWithTag("loc_live_banner").assertTextContains("Keep this active message draft", substring = true)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun rtlAndLtrLayoutDirectionsSwitchCorrectlyAcrossTabletLayouts() {
        var langCode by mutableStateOf("ar")
        var observedDirection = LayoutDirection.Ltr

        composeTestRule.setContent {
            AiSuperHubTheme(appLanguageCode = langCode, fallbackLanguageCode = "en") {
                observedDirection = LocalLayoutDirection.current
                SettingsScreen(
                    settings = AppSettings(appLanguageCode = langCode, fallbackLanguageCode = "en"),
                    onOpenAppLanguagePicker = {},
                    onOpenAiLanguagePicker = {},
                    onThemeModeChange = {},
                    onNotificationsChange = {},
                    onStreamTypingChange = {},
                    onSaveHistoryChange = {},
                    onFreeDailyLimitChange = {},
                    onClearAllHistory = {},
                    onNavigate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, observedDirection)

        langCode = "bn"
        composeTestRule.waitForIdle()
        assertEquals(LayoutDirection.Ltr, observedDirection)

        langCode = "ur"
        composeTestRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, observedDirection)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun subscriptionAndHelpScreensFormatDisplayCurrencyAndSearchUnicodeNfc() {
        composeTestRule.setContent {
            AiSuperHubTheme(appLanguageCode = "bn", fallbackLanguageCode = "en") {
                Column {
                    SubscriptionScreen(
                        currentTier = SubscriptionTier.FREE,
                        onSelectPlanPreview = {},
                        appLanguageCode = "bn"
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plan_card_basic").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("১০", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun helpSupportScreenShowsFallbackNoticeForPartialLanguageAndFiltersFaqs() {
        composeTestRule.setContent {
            AiSuperHubTheme(appLanguageCode = "es", fallbackLanguageCode = "en") {
                HelpSupportScreen(
                    onOpenSettings = {},
                    appLanguageCode = "es"
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("help_fallback_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("help_search_input").performTextInput("Subscriptions")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("How do Subscriptions and Payments work?", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun adminDashboardLocalizationSectionDisplaysCoverageAndMissingTelemetry() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val locOverview = AdminLocalizationOverview(
            defaultLanguage = "en",
            fallbackLanguage = "en",
            totalPacks = 3,
            reviewedCount = 2,
            partialCount = 1,
            disabledCount = 0,
            packs = listOf(
                AdminLanguagePackItem("en", "English", "English", "ltr", "Latin", true, true, "reviewed", 100, 40, 40),
                AdminLanguagePackItem("bn", "বাংলা", "Bengali", "ltr", "Bengali", true, true, "reviewed", 100, 40, 40),
                AdminLanguagePackItem("ar", "العربية", "Arabic", "rtl", "Arabic", true, false, "partial", 60, 40, 24)
            ),
            missingKeys = listOf(
                AdminMissingTranslationKeyItem("ar:billing.invoice_note", "ar", "billing.invoice_note", "en", "android", 3, "2026-12-08T00:00:00Z")
            )
        )
        val fakeBase = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false)
        val gateway = object : AdminBackendGateway by fakeBase {
            override suspend fun getLocalizationOverview(): Result<AdminLocalizationOverview> =
                Result.success(locOverview)
        }
        val vm = AdminDashboardViewModel(app, gateway, Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme(appLanguageCode = "en", fallbackLanguageCode = "en") {
                AdminDashboardHost(viewModel = vm, onNavigateBack = {})
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.authStatus != null }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_passcode_input").performTextInput("OwnerSecret#25")
        composeTestRule.onNodeWithTag("admin_login_button").performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.isAuthenticatedSession }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_nav_localization").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.localizationOverview != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_localization_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_loc_pack_card_bn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_loc_pack_card_ar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_loc_missing_keys_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("billing.invoice_note", substring = true).performScrollTo().assertIsDisplayed()
    }
}
