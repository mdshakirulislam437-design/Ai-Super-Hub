package com.example

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.admin.CmsAnnouncement
import com.example.admin.CmsContentState
import com.example.data.ModelsAndPlansData
import com.example.notifications.AppNotificationManager
import com.example.notifications.NotificationDeliveryLogItem
import com.example.notifications.AdminNotificationHistoryBundle
import com.example.ui.components.AppHeader
import com.example.ui.screens.admin.AdminContentSection
import com.example.ui.screens.notifications.NotificationCenterHost
import com.example.ui.screens.notifications.NotificationSettingsHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.AdminDashboardUiState
import com.example.viewmodel.NotificationViewModel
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
class NotificationPart23RobolectricTest {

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
    fun headerBellDisplaysLiveUnreadBadgeAndTriggersClick() {
        var clicked = false
        composeTestRule.setContent {
            AiSuperHubTheme {
                AppHeader(
                    title = "AI Super Hub",
                    selectedModel = ModelsAndPlansData.modelCategories.first(),
                    showModelSelector = true,
                    showMenuIcon = true,
                    showBackIcon = false,
                    onMenuClick = {},
                    onBackClick = {},
                    onModelSelectorClick = {},
                    onNewChatClick = {},
                    unreadNotificationCount = 5,
                    onNotificationsClick = { clicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("header_notification_bell").assertIsDisplayed()
        composeTestRule.onNodeWithTag("header_unread_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("5").assertIsDisplayed()
        composeTestRule.onNodeWithTag("header_notification_bell").performClick()
        composeTestRule.waitForIdle()
        assertTrue(clicked)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun notificationCenterOpensDetailsMarksReadAndDeletesNotification() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeNotificationGateway()
        val vm = NotificationViewModel(app, gateway, AppNotificationManager(app), Dispatchers.Unconfined)
        vm.onUserAuthenticated("user-1", "en")

        var navigatedToRoute: String? = null
        composeTestRule.setContent {
            AiSuperHubTheme {
                NotificationCenterHost(
                    viewModel = vm,
                    onOpenSettings = {},
                    onNavigateByActionRoute = { navigatedToRoute = it },
                    onBack = {}
                )
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.notifications.isNotEmpty() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("notification_center_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_card_notif_ai").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Details dialog appears and triggers action route
        composeTestRule.onNodeWithTag("notification_details_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_action_route_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(navigatedToRoute == "image")

        // Delete remaining payment notification
        composeTestRule.onNodeWithTag("delete_notification_notif_pay").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notification_card_notif_pay").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun notificationSettingsLocksSecurityAlertsAndShowsProviderHonesty() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeNotificationGateway()
        val vm = NotificationViewModel(app, gateway, AppNotificationManager(app), Dispatchers.Unconfined)
        vm.onUserAuthenticated("user-1", "en")

        composeTestRule.setContent {
            AiSuperHubTheme {
                NotificationSettingsHost(viewModel = vm, onBack = {})
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.userId == "user-1" }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("os_permission_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pref_switch_security_locked")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsOn()
            .assertIsNotEnabled()

        composeTestRule.onNodeWithTag("provider_status_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_token_input")
            .performScrollTo()
            .performTextInput("fcm_robolectric_valid_token_9988")
        composeTestRule.onNodeWithTag("register_push_token_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("ANDROID • ****9988").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun adminContentSectionSupportsTargetingSchedulingAndDeliveryHistory() {
        var cancelledId: String? = null
        val uiState = AdminDashboardUiState(
            isBackendConfigured = true,
            cmsContent = CmsContentState(
                announcements = listOf(
                    CmsAnnouncement(
                        id = "ann_sched_1",
                        title = "Scheduled Release",
                        body = "Maintenance tonight at 23:00 UTC.",
                        severity = "warning",
                        category = "maintenance",
                        targetAudience = "premium",
                        status = "scheduled",
                        previewConfirmed = true,
                        scheduledAt = "2027-01-15T10:00:00Z"
                    )
                )
            ),
            notificationHistory = AdminNotificationHistoryBundle(
                deliveryLogs = listOf(
                    NotificationDeliveryLogItem(
                        id = "dlog_1",
                        channel = "in_app",
                        providerId = "internal",
                        category = "announcement",
                        status = "delivered",
                        message = "Delivered in-app alert"
                    )
                )
            )
        )

        composeTestRule.setContent {
            AiSuperHubTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    AdminContentSection(
                        uiState = uiState,
                        onCreateAnnouncement = { _, _, _, _, _ -> },
                        onUpdateAnnouncementStatus = { id, status, _ ->
                            if (status == "cancelled") cancelledId = id
                        },
                        onUpdateMaintenanceNotice = { _, _, _ -> },
                        onUpsertFaq = { _, _, _ -> },
                        onUpsertHelpArticle = { _, _, _ -> },
                        onUpdateLegalLinks = { _, _, _ -> },
                        onCreateNotification = { _, _, _ -> }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("cms_ann_category_security").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cms_ann_audience_premium").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cms_announcement_schedule").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_announcement_ann_sched_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_announcement_ann_sched_1").performScrollTo().performClick()
        assertTrue(cancelledId == "ann_sched_1")
        composeTestRule.onNodeWithTag("admin_notification_history_card").performScrollTo().assertIsDisplayed()
    }
}
