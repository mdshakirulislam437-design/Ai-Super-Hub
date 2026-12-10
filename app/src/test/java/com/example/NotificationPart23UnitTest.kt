package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.localizedNotificationStrings
import com.example.network.UpdateNotificationPreferencesApiRequest
import com.example.notifications.AppNotificationItem
import com.example.notifications.AppNotificationManager
import com.example.notifications.DeliveryChannelStatus
import com.example.notifications.NotificationBackendGateway
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationChannelProviderInfo
import com.example.notifications.NotificationInboxSnapshot
import com.example.notifications.NotificationPreferencesSnapshot
import com.example.notifications.NotificationPreferencesState
import com.example.notifications.NotificationProviderStatusBundle
import com.example.notifications.NotificationServiceException
import com.example.notifications.NotificationSeverity
import com.example.notifications.PushDeviceItem
import com.example.viewmodel.NotificationViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationPart23UnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun authLoadsInboxPreferencesDevicesAndPreservesSecurityAlerts() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeNotificationGateway()
        val vm = NotificationViewModel(app, gateway, AppNotificationManager(app), testDispatcher)

        vm.onUserAuthenticated("user-1", "bn")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(3, state.notifications.size)
        assertEquals(2, state.unreadCount)
        assertTrue(state.preferences.securityAlerts)
        assertFalse(state.providerStatus.push.configured)
        assertFalse(state.providerStatus.email.configured)

        // Category + unread filtering
        vm.selectCategory(NotificationCategory.PAYMENT)
        assertEquals(1, vm.uiState.value.filteredNotifications.size)
        assertEquals("notif_pay", vm.uiState.value.filteredNotifications.first().id)

        vm.selectCategory(null)
        vm.setUnreadOnlyFilter(true)
        assertEquals(2, vm.uiState.value.filteredNotifications.size)
    }

    @Test
    fun markReadMarkAllReadAndDeleteUpdateUnreadCountAndList() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeNotificationGateway()
        val vm = NotificationViewModel(app, gateway, AppNotificationManager(app), testDispatcher)

        vm.onUserAuthenticated("user-1", "en")
        advanceUntilIdle()

        vm.markAsRead("notif_ai", keepDialogOpen = false)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.unreadCount)
        assertTrue(vm.uiState.value.notifications.first { it.id == "notif_ai" }.read)

        vm.markAllAsRead()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.unreadCount)
        assertTrue(vm.uiState.value.notifications.all { it.read })

        vm.deleteNotification("notif_pay")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.notifications.size)
        assertNull(vm.uiState.value.notifications.firstOrNull { it.id == "notif_pay" })
    }

    @Test
    fun preferencesToggleAndDeviceRegistrationMaskRawToken() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gateway = FakeNotificationGateway()
        val vm = NotificationViewModel(app, gateway, AppNotificationManager(app), testDispatcher)

        vm.onUserAuthenticated("user-1", "en")
        advanceUntilIdle()

        vm.updatePreferences(pushEnabled = false, emailEnabled = true)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.preferences.pushEnabled)
        assertTrue(vm.uiState.value.preferences.emailEnabled)
        assertTrue(vm.uiState.value.preferences.securityAlerts)

        vm.registerPushToken("short")
        assertNotNull(vm.uiState.value.errorMessage)

        val rawToken = "fcm_super_secret_token_9876543210"
        vm.registerPushToken(rawToken)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.devices.size)
        val registered = vm.uiState.value.devices.first()
        assertFalse(registered.tokenMasked.contains(rawToken))
        assertTrue(registered.tokenMasked.endsWith("3210"))

        vm.unregisterDevice(registered.deviceId)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.devices.isEmpty())
    }

    @Test
    fun localizedStringsCoverRequiredLanguagesAndFallbackToEnglish() {
        val requiredCodes = listOf("en", "bn", "es", "fr", "ar", "hi", "de", "ja")
        requiredCodes.forEach { code ->
            val localized = localizedNotificationStrings(code)
            assertTrue(localized.centerTitle.isNotBlank())
            assertTrue(localized.securityAlertsTitle.isNotBlank())
        }
        assertEquals(localizedNotificationStrings("en"), localizedNotificationStrings("xx-unknown"))
    }

    @Test
    fun appNotificationManagerCreatesAllAndroidNotificationChannels() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = AppNotificationManager(app)
        manager.ensureAllChannels()

        val systemManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            AppNotificationManager.CHANNEL_AI_STUDIO,
            AppNotificationManager.CHANNEL_SUBSCRIPTION,
            AppNotificationManager.CHANNEL_PAYMENT,
            AppNotificationManager.CHANNEL_SECURITY,
            AppNotificationManager.CHANNEL_ANNOUNCEMENT,
            AppNotificationManager.CHANNEL_SYSTEM
        ).forEach { channelId ->
            assertNotNull("Expected notification channel $channelId", systemManager.getNotificationChannel(channelId))
        }
    }
}

class FakeNotificationGateway(
    override val isConfigured: Boolean = true
) : NotificationBackendGateway {

    private val notifications = mutableListOf(
        AppNotificationItem(
            id = "notif_ai",
            uid = "user-1",
            eventKey = "ai:1",
            category = NotificationCategory.AI_STUDIO,
            severity = NotificationSeverity.SUCCESS,
            title = "AI Image Ready",
            message = "Your image generation request finished.",
            actionRoute = "image",
            read = false,
            pushStatus = DeliveryChannelStatus.SKIPPED_UNCONFIGURED,
            emailStatus = DeliveryChannelStatus.SKIPPED_UNCONFIGURED,
            createdAt = "2026-12-06T12:00:00Z"
        ),
        AppNotificationItem(
            id = "notif_pay",
            uid = "user-1",
            eventKey = "pay:1",
            category = NotificationCategory.PAYMENT,
            severity = NotificationSeverity.SUCCESS,
            title = "Payment Verified",
            message = "Verified 10 BDT payment for Basic Plan.",
            actionRoute = "subscription",
            read = false,
            pushStatus = DeliveryChannelStatus.SKIPPED_UNCONFIGURED,
            emailStatus = DeliveryChannelStatus.SKIPPED_UNCONFIGURED,
            createdAt = "2026-12-06T11:00:00Z"
        ),
        AppNotificationItem(
            id = "notif_sec",
            uid = "user-1",
            eventKey = "sec:1",
            category = NotificationCategory.SECURITY,
            severity = NotificationSeverity.CRITICAL,
            title = "Security Alert",
            message = "Security status check completed.",
            read = true,
            pushStatus = DeliveryChannelStatus.SKIPPED_NO_DEVICE,
            emailStatus = DeliveryChannelStatus.SKIPPED_UNCONFIGURED,
            createdAt = "2026-12-06T10:00:00Z"
        )
    )

    private var prefs = NotificationPreferencesState(
        uid = "user-1",
        pushEnabled = true,
        inAppEnabled = true,
        aiTaskUpdates = true,
        subscriptionUpdates = true,
        productAnnouncements = true,
        emailEnabled = false,
        securityAlerts = true,
        preferredLanguage = "en",
        osPermissionStatus = "denied"
    )

    private val devices = mutableListOf<PushDeviceItem>()

    private val providerStatus = NotificationProviderStatusBundle(
        push = NotificationChannelProviderInfo(
            providerId = "fcm_v1",
            enabled = false,
            configured = false,
            status = "unconfigured",
            message = "FCM service account not configured on server."
        ),
        email = NotificationChannelProviderInfo(
            providerId = "unconfigured",
            enabled = false,
            configured = false,
            status = "unconfigured",
            message = "Email provider not configured."
        )
    )

    override suspend fun listNotifications(
        category: NotificationCategory?,
        unreadOnly: Boolean,
        limit: Int
    ): Result<NotificationInboxSnapshot> {
        val filtered = notifications.filter {
            (category == null || it.category == category) && (!unreadOnly || !it.read)
        }.take(limit)
        return Result.success(
            NotificationInboxSnapshot(
                notifications = filtered,
                unreadCount = notifications.count { !it.read },
                totalCount = notifications.size,
                providerStatus = providerStatus
            )
        )
    }

    override suspend fun getUnreadCount(): Result<Int> = Result.success(notifications.count { !it.read })

    override suspend fun getNotificationDetails(id: String): Result<AppNotificationItem> {
        val found = notifications.firstOrNull { it.id == id }
            ?: return Result.failure(NotificationServiceException("NOTIFICATION_NOT_FOUND", "Not found"))
        return Result.success(found)
    }

    override suspend fun markAsRead(id: String): Result<Pair<AppNotificationItem, Int>> {
        val idx = notifications.indexOfFirst { it.id == id }
        if (idx < 0) return Result.failure(NotificationServiceException("NOTIFICATION_NOT_FOUND", "Not found"))
        val updated = notifications[idx].copy(read = true, readAt = "2026-12-06T13:00:00Z")
        notifications[idx] = updated
        return Result.success(updated to notifications.count { !it.read })
    }

    override suspend fun markAllAsRead(category: NotificationCategory?): Result<Pair<Int, Int>> {
        var count = 0
        for (i in notifications.indices) {
            if (!notifications[i].read && (category == null || notifications[i].category == category)) {
                notifications[i] = notifications[i].copy(read = true)
                count += 1
            }
        }
        return Result.success(count to notifications.count { !it.read })
    }

    override suspend fun deleteNotification(id: String): Result<Int> {
        notifications.removeAll { it.id == id }
        return Result.success(notifications.count { !it.read })
    }

    override suspend fun getPreferences(): Result<NotificationPreferencesSnapshot> =
        Result.success(NotificationPreferencesSnapshot(prefs, providerStatus))

    override suspend fun updatePreferences(
        request: UpdateNotificationPreferencesApiRequest
    ): Result<NotificationPreferencesSnapshot> {
        prefs = prefs.copy(
            pushEnabled = request.pushEnabled ?: prefs.pushEnabled,
            inAppEnabled = request.inAppEnabled ?: prefs.inAppEnabled,
            aiTaskUpdates = request.aiTaskUpdates ?: prefs.aiTaskUpdates,
            subscriptionUpdates = request.subscriptionUpdates ?: prefs.subscriptionUpdates,
            productAnnouncements = request.productAnnouncements ?: prefs.productAnnouncements,
            emailEnabled = request.emailEnabled ?: prefs.emailEnabled,
            preferredLanguage = request.preferredLanguage ?: prefs.preferredLanguage,
            osPermissionStatus = request.osPermissionStatus ?: prefs.osPermissionStatus,
            securityAlerts = true
        )
        return Result.success(NotificationPreferencesSnapshot(prefs, providerStatus))
    }

    override suspend fun listDevices(): Result<List<PushDeviceItem>> = Result.success(devices.toList())

    override suspend fun registerDeviceToken(
        deviceId: String,
        token: String,
        appVersion: String,
        locale: String
    ): Result<PushDeviceItem> {
        val masked = "****${token.takeLast(4)}"
        val item = PushDeviceItem(
            deviceId = deviceId,
            platform = "android",
            tokenMasked = masked,
            appVersion = appVersion,
            locale = locale,
            active = true
        )
        devices.removeAll { it.deviceId == deviceId }
        devices.add(item)
        return Result.success(item)
    }

    override suspend fun unregisterDeviceToken(deviceId: String): Result<Int> {
        devices.removeAll { it.deviceId == deviceId }
        return Result.success(devices.size)
    }
}
