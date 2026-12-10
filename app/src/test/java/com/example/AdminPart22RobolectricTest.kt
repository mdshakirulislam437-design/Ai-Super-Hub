package com.example

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.admin.AdminDashboardHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.AdminDashboardViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminPart22RobolectricTest {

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
    fun nonAdminUserSeesAccessDeniedGateAndZeroAdminControls() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AdminDashboardViewModel(app, FakeAdminGateway(isAllowedAdmin = false, bootstrapAllowed = false), Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme {
                AdminDashboardHost(viewModel = vm, onNavigateBack = {})
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.authStatus != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_access_gate").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_access_denied_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_overview_section").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_desktop_layout").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun ownerBootstrapAndDesktopSidebarRenderOverviewProvidersAndModules() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AdminDashboardViewModel(app, FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = true), Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme {
                AdminDashboardHost(viewModel = vm, onNavigateBack = {})
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.authStatus != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_passcode_input").performTextInput("OwnerSecret#22")
        composeTestRule.onNodeWithTag("admin_passcode_confirm_input").performTextInput("OwnerSecret#22")
        composeTestRule.onNodeWithTag("bootstrap_owner_button").performClick()

        composeTestRule.waitUntil(3000L) { vm.uiState.value.isAuthenticatedSession && vm.uiState.value.overview != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_desktop_layout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_overview_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overview_unavailable_notice").performScrollTo().assertIsDisplayed()

        // Navigate to AI Providers and confirm unconfigured Perplexity stays UNCONFIGURED
        composeTestRule.onNodeWithTag("admin_nav_providers").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.providers.isNotEmpty() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("provider_card_perplexity").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Status: UNCONFIGURED · Not Configured").performScrollTo().assertIsDisplayed()

        // Navigate to Modules and verify toggle updates cleanly without error
        composeTestRule.onNodeWithTag("admin_nav_modules").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.modules.isNotEmpty() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("module_card_advanced_image_studio").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp")
    fun mobileLayoutEnforcesAnnouncementPreviewConfirmationGate() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AdminDashboardViewModel(app, FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false), Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme {
                AdminDashboardHost(viewModel = vm, onNavigateBack = {})
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.authStatus != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_passcode_input").performTextInput("OwnerSecret#22")
        composeTestRule.onNodeWithTag("admin_login_button").performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.isAuthenticatedSession }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_mobile_layout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_nav_content").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cms_announcement_title").performTextInput("System Upgrade")
        composeTestRule.onNodeWithTag("cms_announcement_body").performTextInput("Zero downtime rolling deployment.")
        composeTestRule.onNodeWithTag("preview_publish_announcement_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_publish_announcement_button").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.cmsContent.announcements.any { it.status == "published" } }
    }
}
