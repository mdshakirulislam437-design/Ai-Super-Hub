package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppSettings
import com.example.model.AuthSessionState
import com.example.model.AuthUserSnapshot
import com.example.productivity.HabitGoal
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivityNotificationManager
import com.example.productivity.ProductivityProject
import com.example.productivity.ProductivityReportExporter
import com.example.productivity.ProductivityTask
import com.example.productivity.ReminderDispatchOutcome
import com.example.productivity.SmartReminder
import com.example.productivity.TaskStatus
import com.example.ui.AuthenticatedWorkspaceShell
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ProductivityStudioPart18RobolectricTest {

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
    fun reminderNotificationsRespectPermissionAndDispatchRealNotificationsWhenGranted() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = ProductivityNotificationManager(app)
        val shadowApp = Shadows.shadowOf(app)

        // Deny POST_NOTIFICATIONS first -> must refuse cleanly
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val reminder = SmartReminder(
            id = "rem_test_1",
            userId = "u1",
            title = "Standup Meeting",
            message = "Starts in 10 minutes",
            triggerAtMillis = System.currentTimeMillis()
        )
        val deniedOutcome = manager.scheduleReminder(reminder)
        assertTrue(deniedOutcome is ReminderDispatchOutcome.PermissionRequired)

        // Grant POST_NOTIFICATIONS -> dispatches Notification to system NotificationManager
        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val sentOutcome = manager.sendImmediateReminder(reminder.id, reminder.title, reminder.message)
        assertTrue(sentOutcome is ReminderDispatchOutcome.SentNow)

        val sysNotif = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = Shadows.shadowOf(sysNotif)
        assertEquals(1, shadowNotif.allNotifications.size)
    }

    @Test
    fun reportExporterGeneratesVerifiedTxtCsvDocxAndPdfFiles() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tasks = listOf(
            ProductivityTask(id = "t1", userId = "u1", title = "Audit Bills", status = TaskStatus.COMPLETED.wireValue),
            ProductivityTask(id = "t2", userId = "u1", title = "Write Memo", status = TaskStatus.PENDING.wireValue)
        )
        val goals = listOf(HabitGoal(id = "g1", userId = "u1", title = "Hydrate", completedDates = listOf("2026-12-10")))
        val projects = listOf(ProductivityProject(id = "p1", userId = "u1", title = "Mobile Release"))
        val snapshot = ProductivityDomainHelpers.computeReportSnapshot(tasks, goals, projects, emptyList(), emptyList(), emptyList(), "2026-12-10")

        val txt = ProductivityReportExporter.exportReport(app, "TXT", snapshot, tasks, goals, projects)
        assertTrue(txt.file.readText().contains("Audit Bills"))

        val csv = ProductivityReportExporter.exportReport(app, "CSV", snapshot, tasks, goals, projects)
        assertTrue(csv.file.readText().contains("Audit Bills"))

        val docx = ProductivityReportExporter.exportReport(app, "DOCX", snapshot, tasks, goals, projects)
        val docxBytes = docx.file.readBytes()
        assertEquals('P'.code.toByte(), docxBytes[0])
        assertEquals('K'.code.toByte(), docxBytes[1])

        val pdf = ProductivityReportExporter.exportReport(app, "PDF", snapshot, tasks, goals, projects)
        val pdfHeader = String(pdf.file.readBytes().copyOfRange(0, 4))
        assertEquals("%PDF", pdfHeader)
    }

    @Test
    fun mobileCompactProductivityStudioCreatesTaskAndNavigatesCalendarAndReminders() {
        launchShell()
        composeTestRule.onNodeWithTag("header_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sidebar_menu_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("sidebar_ai_productivity"))
        composeTestRule.onNodeWithTag("sidebar_ai_productivity", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("productivity_home_screen").assertIsDisplayed()

        // Navigate to Tasks and create one
        composeTestRule.onNodeWithTag("prod_tab_tasks").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_task_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("task_title_input").performTextInput("Review Sprint PR")
        composeTestRule.onNodeWithTag("save_task_dialog_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Review Sprint PR").assertIsDisplayed()

        // Navigate to Calendar -> honest local notice + Month/Week/Day modes
        composeTestRule.onNodeWithTag("prod_tab_calendar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("productivity_calendar_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calendar_mode_Week").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Reminders
        composeTestRule.onNodeWithTag("prod_tab_reminders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("productivity_reminders_screen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h900dp")
    fun expandedDesktopLayoutRendersProductivityStudioWithoutMenuButtonCrash() {
        launchShell()
        composeTestRule.onNodeWithTag("sidebar_menu_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("sidebar_ai_productivity"))
        composeTestRule.onNodeWithTag("sidebar_ai_productivity", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("productivity_home_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("productivity_home_screen")
            .performScrollToNode(hasTestTag("prod_card_reports"))
        composeTestRule.onNodeWithTag("prod_card_reports").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("productivity_reports_screen").assertIsDisplayed()
    }

    private fun launchShell() {
        val fakeAuth = AuthSessionState.Authenticated(
            user = AuthUserSnapshot(
                uid = "test_uid_prod_18",
                displayName = "Productivity User",
                email = "prod@example.com",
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
    }
}
