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
import com.example.ui.screens.support.SupportCenterHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.AdminDashboardViewModel
import com.example.viewmodel.SupportViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupportPart26RobolectricTest {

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
    fun supportCenterRendersHelpCategoriesAiAssistantDisclosureAndEscalatesToTicketForm() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SupportViewModel(app, FakePart26SupportGateway(), Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme(appLanguageCode = "en") {
                SupportCenterHost(
                    viewModel = vm,
                    onOpenSettings = {},
                    appLanguageCode = "en"
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("support_center_root").assertIsDisplayed()
        composeTestRule.onNodeWithTag("help_channel_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("All (16)", substring = true).assertIsDisplayed()

        // Open AI Assistant tab and verify explicit Automated AI disclosure + escalation prefill
        composeTestRule.onNodeWithTag("support_tab_ai_assistant").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_support_disclosure_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Not a human agent", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("ai_support_question_input").performTextInput("My payment failed talk to human")
        composeTestRule.onNodeWithTag("ai_support_ask_btn").performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.assistantHistory.isNotEmpty() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_escalate_human_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Should have switched to Tickets tab with ticket form inputs
        composeTestRule.onNodeWithTag("support_ticket_subject_input").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun supportTicketsBugReportsWithOptionalConsentAndFeedbackTabsWorkEndToEnd() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val fakeGateway = FakePart26SupportGateway()
        val vm = SupportViewModel(app, fakeGateway, Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme(appLanguageCode = "en") {
                SupportCenterHost(
                    viewModel = vm,
                    onOpenSettings = {},
                    appLanguageCode = "en"
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("support_tab_tickets").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("support_ticket_subject_input").performTextInput("Voice recording issue")
        composeTestRule.onNodeWithTag("support_ticket_desc_input")
            .performScrollTo()
            .performTextInput("Recording stopped immediately after starting.")
        composeTestRule.onNodeWithTag("support_create_ticket_btn").performScrollTo().performClick()

        composeTestRule.waitUntil(3000L) { vm.uiState.value.selectedTicketDetail != null }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("support_ticket_detail_card").assertIsDisplayed()

        // Switch to Bug Report tab and toggle optional diagnostics checkbox
        composeTestRule.onNodeWithTag("support_tab_bug_report").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bug_title_input").performTextInput("PDF parse stalled")
        composeTestRule.onNodeWithTag("bug_description_input")
            .performScrollTo()
            .performTextInput("Large PDF upload froze without error code.")
        composeTestRule.onNodeWithTag("bug_consent_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("bug_submit_btn").performScrollTo().performClick()

        composeTestRule.waitUntil(3000L) { vm.uiState.value.bugReports.isNotEmpty() }
        assertTrue(fakeGateway.lastDiagnosticsSent != null)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun adminDashboardSupportQueueDisplaysEscalatedTicketReplyAndStaffInternalNotes() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val wrapper = Part26AdminSupportGatewayWrapper(FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = true))
        val vm = AdminDashboardViewModel(app, wrapper, Dispatchers.Unconfined)

        composeTestRule.setContent {
            AiSuperHubTheme {
                AdminDashboardHost(viewModel = vm, onNavigateBack = {})
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.authStatus != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_passcode_input").performTextInput("OwnerSecret#26")
        composeTestRule.onNodeWithTag("admin_passcode_confirm_input").performTextInput("OwnerSecret#26")
        composeTestRule.onNodeWithTag("bootstrap_owner_button").performClick()

        composeTestRule.waitUntil(3000L) { vm.uiState.value.isAuthenticatedSession }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_nav_support").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.adminSupportTickets.isNotEmpty() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_support_overview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_support_ticket_tkt_admin_1").performScrollTo().performClick()

        composeTestRule.waitUntil(3000L) { vm.uiState.value.selectedAdminTicketDetail != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_internal_note_note_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_ticket_reply_input")
            .performScrollTo()
            .performTextInput("Verified your invoice details cleanly.")
        composeTestRule.onNodeWithTag("admin_ticket_reply_send_btn").performScrollTo().performClick()

        composeTestRule.waitUntil(3000L) {
            vm.uiState.value.selectedAdminTicketDetail?.messages?.any { it.senderType == "support_staff" } == true
        }
    }
}
