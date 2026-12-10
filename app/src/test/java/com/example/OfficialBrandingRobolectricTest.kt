package com.example

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppSettings
import com.example.ui.components.EmptyChatScreen
import com.example.ui.screens.AuthLoadingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AiSuperHubTheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class OfficialBrandingRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun launcherIconsAndLogoDrawablesLoadCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val launcher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val roundLauncher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        val officialLogo = ContextCompat.getDrawable(context, R.drawable.ai_super_hub_logo)
        val foregroundAsset = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground_asset)

        assertNotNull(launcher)
        assertNotNull(roundLauncher)
        assertNotNull(officialLogo)
        assertNotNull(foregroundAsset)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertTrue(launcher is AdaptiveIconDrawable)
            assertTrue(roundLauncher is AdaptiveIconDrawable)
        }
    }

    @Test
    fun splashScreenDisplaysCenteredOfficialLogoWithoutExtraText() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cdLogo = context.getString(R.string.cd_app_logo)

        composeRule.setContent {
            AiSuperHubTheme {
                AuthLoadingScreen()
            }
        }

        composeRule.onNodeWithTag("splash_screen_container").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_screen_logo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(cdLogo).assertIsDisplayed()
    }

    @Test
    fun homeEmptyScreenDisplaysOfficialBrandLogo() {
        composeRule.setContent {
            AiSuperHubTheme {
                EmptyChatScreen(
                    recentConversations = emptyList(),
                    onSuggestionPrompt = {},
                    onNavigateRoute = {},
                    onOpenConversation = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_brand_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("home_welcome_message").assertIsDisplayed()
    }

    @Test
    fun settingsAboutSectionAndDialogDisplayOfficialLogo() {
        composeRule.setContent {
            AiSuperHubTheme {
                SettingsScreen(
                    settings = AppSettings(),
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

        composeRule.onNodeWithTag("settings_about").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_brand_logo").assertIsDisplayed()
    }
}
