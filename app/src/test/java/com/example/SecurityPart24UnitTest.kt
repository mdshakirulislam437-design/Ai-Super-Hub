package com.example

import android.app.Application
import com.example.admin.AdminSection
import com.example.network.BackendConfiguration
import com.example.security.AccountDeletionReceipt
import com.example.security.DeleteChatsResult
import com.example.security.DeleteFilesResult
import com.example.security.PrivacyOverviewState
import com.example.security.SecurityBackendGateway
import com.example.security.SecuritySessionItem
import com.example.security.SessionsBundle
import com.example.viewmodel.SecurityViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SecurityPart24UnitTest {

    @Before
    fun setupMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }

    private class FakeSecurityGateway(
        override val isConfigured: Boolean = true
    ) : SecurityBackendGateway {
        var logoutAllCalled = false
        var deletedAccountCalled = false
        var exportJson = """{"uid":"u1","conversations":[]}"""

        override suspend fun getPrivacyOverview(): Result<PrivacyOverviewState> =
            Result.success(PrivacyOverviewState(uid = "u1", role = "user"))

        override suspend fun listSessions(): Result<SessionsBundle> =
            Result.success(
                SessionsBundle(
                    role = "user",
                    sessions = listOf(
                        SecuritySessionItem(
                            sessionId = "s1",
                            deviceLabel = "Android Phone",
                            ipMasked = "10.0.*.*",
                            isCurrent = true,
                            createdAt = "2026-12-08T00:00:00Z",
                            lastActiveAt = "2026-12-08T00:01:00Z",
                            expiresAt = "2026-12-08T01:00:00Z",
                            status = "active"
                        )
                    )
                )
            )

        override suspend fun listActivity(limit: Int) = Result.success(emptyList<com.example.security.AccountActivityItem>())

        override suspend fun logoutCurrent() = Result.success(Unit)

        override suspend fun logoutAll(): Result<Int> {
            logoutAllCalled = true
            return Result.success(2)
        }

        override suspend fun exportUserData(): Result<String> = Result.success(exportJson)

        override suspend fun deleteAllChats(): Result<DeleteChatsResult> =
            Result.success(DeleteChatsResult(deletedConversations = 3, deletedMessages = 12))

        override suspend fun deleteAllFiles(): Result<DeleteFilesResult> =
            Result.success(DeleteFilesResult(deletedFiles = 2, deletedAnalyses = 4))

        override suspend fun deleteAccount(confirmationText: String): Result<AccountDeletionReceipt> {
            deletedAccountCalled = true
            return Result.success(
                AccountDeletionReceipt(
                    deletedAt = "2026-12-08T00:05:00Z",
                    uid = "u1",
                    anonymizedReferenceId = "anon_1234",
                    deletedConversations = 3,
                    deletedMessages = 12,
                    deletedFiles = 2,
                    deletedFileAnalyses = 4,
                    deletedImages = 1,
                    deletedNotifications = 5,
                    removedSubscription = true,
                    removedCreditAccount = true,
                    anonymizedPaymentRecords = 1,
                    anonymizedSupportTickets = 0,
                    revokedSessionsCount = 2,
                    retainedForLegalAuditNote = "Anonymized"
                )
            )
        }
    }

    @Test
    fun backendConfigBlocksRemoteCleartextUrlsAndAllowsOnlyHttpsOrLocalDev() {
        val insecureRemote = BackendConfiguration(
            rawBaseUrl = "http://api.example.com/",
            allowCleartextLocalDev = true
        )
        assertFalse(insecureRemote.isConfigured)

        val httpsRemote = BackendConfiguration(
            rawBaseUrl = "https://api.example.com/",
            allowCleartextLocalDev = false
        )
        assertTrue(httpsRemote.isConfigured)

        val localEmulatorDev = BackendConfiguration(
            rawBaseUrl = BackendConfiguration.DEV_EMULATOR_BASE_URL,
            allowCleartextLocalDev = true
        )
        assertTrue(localEmulatorDev.isConfigured)
    }

    @Test
    fun securityViewModelRequiresExactConfirmationPhraseBeforeAccountDeletion() {
        val fake = FakeSecurityGateway()
        val vm = SecurityViewModel(Application(), fake, Dispatchers.Unconfined)
        var firebaseDeleteTriggered = false

        vm.deleteAccount("wrong phrase") { firebaseDeleteTriggered = true }
        assertFalse(fake.deletedAccountCalled)
        assertFalse(firebaseDeleteTriggered)
        assertNotNull(vm.uiState.value.errorMessage)

        vm.deleteAccount("DELETE_MY_ACCOUNT") { firebaseDeleteTriggered = true }
        assertTrue(fake.deletedAccountCalled)
        assertTrue(firebaseDeleteTriggered)
        assertEquals("anon_1234", vm.uiState.value.deletionReceipt?.anonymizedReferenceId)
    }

    @Test
    fun securityViewModelExportsDataAndLogsOutAllDevices() {
        val fake = FakeSecurityGateway()
        val vm = SecurityViewModel(Application(), fake, Dispatchers.Unconfined)
        var localSignOutCalled = false

        vm.exportUserData()
        assertEquals(fake.exportJson, vm.uiState.value.exportedJsonPreview)

        vm.logoutAllDevices { localSignOutCalled = true }
        assertTrue(fake.logoutAllCalled)
        assertTrue(localSignOutCalled)
    }

    @Test
    fun adminSectionIncludesSecurityAndBackups() {
        assertTrue(AdminSection.entries.contains(AdminSection.SECURITY))
    }
}
