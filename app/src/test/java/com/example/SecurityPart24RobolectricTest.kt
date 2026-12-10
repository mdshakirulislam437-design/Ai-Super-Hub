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
import com.example.model.AuthUserSnapshot
import com.example.security.AccountActivityItem
import com.example.security.AccountDeletionReceipt
import com.example.security.DeleteChatsResult
import com.example.security.DeleteFilesResult
import com.example.security.EncryptionStatusSummary
import com.example.security.PrivacyOverviewState
import com.example.security.SecurityBackendGateway
import com.example.security.SecuritySessionItem
import com.example.security.SessionsBundle
import com.example.ui.screens.security.PrivacyCenterHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.SecurityViewModel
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
class SecurityPart24RobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun initFirebase() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
    }

    private class StubSecurityGateway : SecurityBackendGateway {
        override val isConfigured: Boolean = true
        var logoutAllInvoked = false
        var chatsDeletedInvoked = false
        var filesDeletedInvoked = false

        override suspend fun getPrivacyOverview(): Result<PrivacyOverviewState> = Result.success(
            PrivacyOverviewState(
                uid = "user_24",
                email = "user24@example.com",
                role = "user",
                encryptionStatus = EncryptionStatusSummary(
                    transport = "TLS/HTTPS enforced on Android client",
                    backendStorage = "In-memory runtime store",
                    androidLocalStorage = "AutoBackup disabled; Room cache uses standard app sandbox",
                    secretsProtection = "Backend-only keys"
                )
            )
        )

        override suspend fun listSessions(): Result<SessionsBundle> = Result.success(
            SessionsBundle(
                role = "user",
                sessions = listOf(
                    SecuritySessionItem(
                        sessionId = "sess_1",
                        deviceLabel = "Pixel 9 (Android)",
                        ipMasked = "192.168.*.*",
                        isCurrent = true,
                        createdAt = "2026-12-08T00:00:00Z",
                        lastActiveAt = "2026-12-08T00:05:00Z",
                        expiresAt = "2026-12-08T01:00:00Z",
                        status = "active"
                    )
                )
            )
        )

        override suspend fun listActivity(limit: Int): Result<List<AccountActivityItem>> = Result.success(
            listOf(
                AccountActivityItem(
                    id = "act_1",
                    action = "session_login",
                    ipMasked = "192.168.*.*",
                    deviceLabel = "Pixel 9 (Android)",
                    details = "Authenticated API session established",
                    timestamp = "2026-12-08T00:00:00Z"
                )
            )
        )

        override suspend fun logoutCurrent(): Result<Unit> = Result.success(Unit)
        override suspend fun logoutAll(): Result<Int> {
            logoutAllInvoked = true
            return Result.success(1)
        }

        override suspend fun exportUserData(): Result<String> =
            Result.success("""{"uid":"user_24","conversations":[]}""")

        override suspend fun deleteAllChats(): Result<DeleteChatsResult> {
            chatsDeletedInvoked = true
            return Result.success(DeleteChatsResult(deletedConversations = 2, deletedMessages = 8))
        }

        override suspend fun deleteAllFiles(): Result<DeleteFilesResult> {
            filesDeletedInvoked = true
            return Result.success(DeleteFilesResult(deletedFiles = 1, deletedAnalyses = 2))
        }

        override suspend fun deleteAccount(confirmationText: String): Result<AccountDeletionReceipt> =
            Result.success(
                AccountDeletionReceipt(
                    deletedAt = "2026-12-08T00:10:00Z",
                    uid = "user_24",
                    anonymizedReferenceId = "anon_999",
                    deletedConversations = 2,
                    deletedMessages = 8,
                    deletedFiles = 1,
                    deletedFileAnalyses = 2,
                    deletedImages = 0,
                    deletedNotifications = 0,
                    removedSubscription = true,
                    removedCreditAccount = true,
                    anonymizedPaymentRecords = 0,
                    anonymizedSupportTickets = 0,
                    revokedSessionsCount = 1,
                    retainedForLegalAuditNote = "Anonymized"
                )
            )
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun privacyCenterDisplaysSessionsDisclosuresAndExecutesControls() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = StubSecurityGateway()
        val vm = SecurityViewModel(app, gateway, Dispatchers.Unconfined)
        var signedOut = false
        var localChatsCleared = false

        composeTestRule.setContent {
            AiSuperHubTheme {
                PrivacyCenterHost(
                    securityViewModel = vm,
                    authUser = AuthUserSnapshot(
                        uid = "user_24",
                        displayName = "Alice",
                        email = "user24@example.com",
                        photoUrl = "",
                        emailVerified = true
                    ),
                    localConversationCount = 2,
                    onClearLocalChats = { localChatsCleared = true },
                    onSignOutCurrentDevice = { signedOut = true },
                    onProceedFirebaseDelete = {}
                )
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.overview != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("privacy_center_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pixel 9 (Android) (Current)").assertIsDisplayed()

        // Test export preview opens cleanly
        composeTestRule.onNodeWithTag("privacy_export_data_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Personal Data Export (JSON)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()

        // Test chat deletion
        composeTestRule.onNodeWithTag("privacy_delete_chats_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_chats_button").performClick()
        composeTestRule.waitUntil(3000L) { localChatsCleared && gateway.chatsDeletedInvoked }
        assertTrue(localChatsCleared)
        assertTrue(gateway.chatsDeletedInvoked)

        // Test logout all devices
        composeTestRule.onNodeWithTag("privacy_logout_all_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_logout_all_button").performClick()
        composeTestRule.waitUntil(3000L) { gateway.logoutAllInvoked && signedOut }
        assertTrue(gateway.logoutAllInvoked)
        assertTrue(signedOut)
    }
}
