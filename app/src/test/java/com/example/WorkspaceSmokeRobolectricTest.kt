package com.example

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppSettings
import com.example.model.AuthSessionState
import com.example.model.AuthUserSnapshot
import com.example.ui.AuthenticatedWorkspaceShell
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class WorkspaceSmokeRobolectricTest {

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
    fun authenticatedWorkspaceInitializesAllViewModelsAndNavigatesStudios() {
        val fakeAuth = AuthSessionState.Authenticated(
            user = AuthUserSnapshot(
                uid = "test_uid_smoke",
                displayName = "Test User",
                email = "test@example.com",
                photoUrl = "",
                emailVerified = true
            ),
            profile = null
        )

        composeTestRule.setContent {
            val mainViewModel: MainViewModel = viewModel()
            val authViewModel: AuthViewModel = viewModel()
            val snackbarHostState = remember { SnackbarHostState() }
            AiSuperHubTheme {
                AuthenticatedWorkspaceShell(
                    authState = fakeAuth,
                    settings = AppSettings(),
                    viewModel = mainViewModel,
                    authViewModel = authViewModel,
                    snackbarHostState = snackbarHostState,
                    onOpenAppLanguagePicker = {},
                    onOpenAiLanguagePicker = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("header_menu_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_selector_button").assertIsDisplayed()

        // Studio tags and whether they replace the menu icon with a back button or custom header
        val studios = listOf(
            "sidebar_ai_image" to true,
            "sidebar_ai_video" to true,
            "sidebar_ai_voice" to true,
            "sidebar_ai_music" to true,
            "sidebar_ai_research" to true,
            "sidebar_ai_coding" to true,
            "sidebar_ai_writing" to true,
            "sidebar_ai_study" to true,
            "sidebar_ai_productivity" to true,
            "sidebar_ai_workspace" to true,
            "sidebar_pdf_file" to true,
            "sidebar_translator" to true,
            "sidebar_ai_tools" to false,
            "sidebar_settings" to false,
            "sidebar_new_chat" to false
        )

        for ((tag, usesBackOrCustomHeader) in studios) {
            composeTestRule.onNodeWithTag("header_menu_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("sidebar_menu_list", useUnmergedTree = true)
                .performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()

            if (usesBackOrCustomHeader) {
                if (tag == "sidebar_ai_video") {
                    composeTestRule.activityRule.scenario.onActivity { activity ->
                        activity.onBackPressedDispatcher.onBackPressed()
                    }
                } else {
                    composeTestRule.onNodeWithTag("header_back_button").performClick()
                }
                composeTestRule.waitForIdle()
            }
        }

        composeTestRule.onNodeWithTag("header_menu_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_selector_button").assertIsDisplayed()
    }
}
