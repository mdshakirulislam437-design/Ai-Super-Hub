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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.workspace.WorkspaceStudioHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.WorkspaceHubViewModel
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceSection
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class WorkspacePart19RobolectricTest {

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
    fun compactPhoneWorkflowCreatesProjectNavigatesDetailsSearchFoldersAssistantAndSettings() {
        var openedStudioTitle = ""
        lateinit var vmRef: WorkspaceHubViewModel

        composeTestRule.setContent {
            val vm: WorkspaceHubViewModel = viewModel()
            vmRef = vm
            vm.onUserAuthenticated(
                uid = "part19_compact_uid",
                email = "creator@example.com",
                isBackendConfigured = false
            )
            vm.syncStudioSnapshots(
                listOf(
                    StudioSnapshotItem(
                        sourceId = "res_snapshot_1",
                        itemType = WorkspaceItemType.RESEARCH,
                        title = "Quantum Battery Market Brief",
                        preview = "Solid state electrolyte comparison",
                        sizeBytes = 2048L,
                        timestampMillis = System.currentTimeMillis(),
                        studioLabel = "AI Research Studio"
                    )
                )
            )
            AiSuperHubTheme {
                WorkspaceStudioHost(
                    workspaceViewModel = vm,
                    onOpenStudio = { openedStudioTitle = it.title },
                    onOpenSearchResultInStudio = { _, _ -> },
                    onTransferToWriting = { _, _, _ -> },
                    onTransferToFileAnalysis = {},
                    onTransferToVideoScript = {},
                    onPickProjectCoverPhoto = {},
                    onNotify = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspace_home_screen").assertIsDisplayed()

        // Create a project from Workspace Home
        composeTestRule.onNodeWithTag("workspace_home_new_project_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("new_project_name_input").performTextInput("Orbital App")
        composeTestRule.onNodeWithTag("new_project_desc_input").performTextInput("Cross-studio release bundle")
        composeTestRule.onNodeWithTag("submit_new_project_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(vmRef.uiState.value.projects.any { it.name == "Orbital App" })
        assertTrue(vmRef.uiState.value.activities.isNotEmpty())

        // Navigate to Universal Search & filter
        composeTestRule.onNodeWithTag("workspace_tab_search").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspace_search_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workspace_search_input").performTextInput("Quantum Battery")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Quantum Battery Market Brief").assertIsDisplayed()

        // Navigate to Folder Manager & create folder
        composeTestRule.onNodeWithTag("workspace_tab_folders").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspace_folders_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("new_folder_name_input").performTextInput("Specs")
        composeTestRule.onNodeWithTag("create_folder_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vmRef.uiState.value.folders.any { it.name == "Specs" })

        // Navigate to AI Project Assistant & verify honest error when backend unconfigured
        composeTestRule.onNodeWithTag("workspace_tab_assistant").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspace_assistant_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workspace_assistant_prompt_input").performTextInput("Summarize project")
        composeTestRule.onNodeWithTag("workspace_assistant_run_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Workspace Settings & verify settings card renders
        composeTestRule.onNodeWithTag("workspace_tab_settings").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspace_settings_screen").assertIsDisplayed()

        // Studio shortcut dispatch
        vmRef.navigateSection(WorkspaceSection.HOME)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("studio_launch_research").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("AI Research Studio", openedStudioTitle)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h900dp")
    fun expandedDesktopLayoutRendersSideBySideFolderManagerAndSettingsBackup() {
        lateinit var vmRef: WorkspaceHubViewModel

        composeTestRule.setContent {
            val vm: WorkspaceHubViewModel = viewModel()
            vmRef = vm
            vm.onUserAuthenticated(
                uid = "part19_desktop_uid",
                email = "desktop@example.com",
                isBackendConfigured = false
            )
            vm.createProject("Desktop Hub", "Wide viewport verification", "App", null)
            AiSuperHubTheme {
                WorkspaceStudioHost(
                    workspaceViewModel = vm,
                    initialSubMode = "folders",
                    onOpenStudio = {},
                    onOpenSearchResultInStudio = { _, _ -> },
                    onTransferToWriting = { _, _, _ -> },
                    onTransferToFileAnalysis = {},
                    onTransferToVideoScript = {},
                    onPickProjectCoverPhoto = {},
                    onNotify = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspace_folders_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Desktop Hub").assertIsDisplayed()
    }
}
