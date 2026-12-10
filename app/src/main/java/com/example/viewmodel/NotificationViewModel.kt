package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.UpdateNotificationPreferencesApiRequest
import com.example.notifications.AppNotificationItem
import com.example.notifications.AppNotificationManager
import com.example.notifications.BackendNotificationGateway
import com.example.notifications.NotificationBackendGateway
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationPreferencesState
import com.example.notifications.NotificationProviderStatusBundle
import com.example.notifications.PushClientCapability
import com.example.notifications.PushDeviceItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NotificationUiState(
    val userId: String = "",
    val isBackendConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val notifications: List<AppNotificationItem> = emptyList(),
    val unreadCount: Int = 0,
    val selectedCategory: NotificationCategory? = null,
    val unreadOnlyFilter: Boolean = false,
    val selectedNotification: AppNotificationItem? = null,
    val preferences: NotificationPreferencesState = NotificationPreferencesState(),
    val devices: List<PushDeviceItem> = emptyList(),
    val providerStatus: NotificationProviderStatusBundle = NotificationProviderStatusBundle(),
    val osPermissionGranted: Boolean = false,
    val fcmClientCapability: PushClientCapability = PushClientCapability(false, ""),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredNotifications: List<AppNotificationItem>
        get() = notifications.filter { item ->
            val categoryMatch = selectedCategory == null || item.category == selectedCategory
            val unreadMatch = !unreadOnlyFilter || !item.read
            categoryMatch && unreadMatch
        }
}

class NotificationViewModel @JvmOverloads constructor(
    application: Application,
    private val gateway: NotificationBackendGateway = BackendNotificationGateway.fromContext(application),
    private val appNotificationManager: AppNotificationManager = AppNotificationManager(application),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        NotificationUiState(
            isBackendConfigured = gateway.isConfigured,
            osPermissionGranted = appNotificationManager.areSystemNotificationsEnabled(),
            fcmClientCapability = appNotificationManager.inspectPushClientCapability()
        )
    )
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    private val notifiedItemIds = mutableSetOf<String>()
    private var initialInboxLoaded = false

    fun clearBanners() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun onUserAuthenticated(uid: String, appLanguageCode: String) {
        appNotificationManager.ensureAllChannels()
        val osGranted = appNotificationManager.areSystemNotificationsEnabled()
        val capability = appNotificationManager.inspectPushClientCapability()

        if (_uiState.value.userId != uid) {
            notifiedItemIds.clear()
            initialInboxLoaded = false
        }

        _uiState.update {
            it.copy(
                userId = uid,
                isBackendConfigured = gateway.isConfigured,
                osPermissionGranted = osGranted,
                fcmClientCapability = capability,
                errorMessage = null
            )
        }

        if (!gateway.isConfigured) return

        refreshAll(triggerOsAlertsForNewUnread = false)
        syncLanguageAndPermissionIfNeeded(appLanguageCode, osGranted)
    }

    fun refreshAll(triggerOsAlertsForNewUnread: Boolean = true) {
        if (!gateway.isConfigured) {
            _uiState.update {
                it.copy(
                    isBackendConfigured = false,
                    isLoading = false
                )
            }
            return
        }

        val osGranted = appNotificationManager.areSystemNotificationsEnabled()
        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                osPermissionGranted = osGranted,
                fcmClientCapability = appNotificationManager.inspectPushClientCapability()
            )
        }

        viewModelScope.launch {
            val inboxRes = withContext(ioDispatcher) { gateway.listNotifications(limit = 80) }
            val prefRes = withContext(ioDispatcher) { gateway.getPreferences() }
            val devRes = withContext(ioDispatcher) { gateway.listDevices() }

            inboxRes.fold(
                onSuccess = { inbox ->
                    val currentPrefs = prefRes.getOrNull()?.preferences ?: _uiState.value.preferences
                    val currentProviders = prefRes.getOrNull()?.providerStatus ?: inbox.providerStatus
                    val currentDevices = devRes.getOrNull() ?: _uiState.value.devices

                    if (!initialInboxLoaded) {
                        inbox.notifications.forEach { notifiedItemIds.add(it.id) }
                        initialInboxLoaded = true
                    } else if (triggerOsAlertsForNewUnread && osGranted) {
                        inbox.notifications
                            .filter { !it.read && !notifiedItemIds.contains(it.id) }
                            .forEach { item ->
                                val allowedByPref = item.category == NotificationCategory.SECURITY ||
                                    currentPrefs.pushEnabled
                                if (allowedByPref) {
                                    appNotificationManager.displayVerifiedSystemNotification(item)
                                }
                                notifiedItemIds.add(item.id)
                            }
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            notifications = inbox.notifications,
                            unreadCount = inbox.unreadCount,
                            preferences = currentPrefs,
                            devices = currentDevices,
                            providerStatus = currentProviders,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load notifications."
                        )
                    }
                }
            )
        }
    }

    fun selectCategory(category: NotificationCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun setUnreadOnlyFilter(unreadOnly: Boolean) {
        _uiState.update { it.copy(unreadOnlyFilter = unreadOnly) }
    }

    fun openNotificationById(notificationId: String) {
        val existing = _uiState.value.notifications.firstOrNull { it.id == notificationId }
        if (existing != null) {
            openNotificationDetails(existing)
            return
        }
        if (!gateway.isConfigured) return
        viewModelScope.launch {
            val res = withContext(ioDispatcher) { gateway.getNotificationDetails(notificationId) }
            res.onSuccess { item ->
                _uiState.update { it.copy(selectedNotification = item) }
            }
        }
    }

    fun openNotificationDetails(item: AppNotificationItem) {
        _uiState.update { it.copy(selectedNotification = item) }
        if (!item.read && gateway.isConfigured) {
            markAsRead(item.id, keepDialogOpen = true)
        }
    }

    fun closeNotificationDetails() {
        _uiState.update { it.copy(selectedNotification = null) }
    }

    fun markAsRead(notificationId: String, keepDialogOpen: Boolean = false) {
        if (!gateway.isConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.markAsRead(notificationId) }
            res.fold(
                onSuccess = { (updated, unread) ->
                    _uiState.update { state ->
                        val nextSelected = if (keepDialogOpen && state.selectedNotification?.id == updated.id) {
                            updated
                        } else if (!keepDialogOpen && state.selectedNotification?.id == updated.id) {
                            null
                        } else {
                            state.selectedNotification
                        }
                        state.copy(
                            isActionRunning = false,
                            notifications = state.notifications.map { if (it.id == updated.id) updated else it },
                            unreadCount = unread,
                            selectedNotification = nextSelected
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Unable to mark notification as read."
                        )
                    }
                }
            )
        }
    }

    fun markAllAsRead() {
        if (!gateway.isConfigured) return
        val category = _uiState.value.selectedCategory
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.markAllAsRead(category) }
            res.fold(
                onSuccess = { (_, unread) ->
                    _uiState.update { state ->
                        val updatedList = state.notifications.map { item ->
                            if (category == null || item.category == category) {
                                item.copy(read = true)
                            } else {
                                item
                            }
                        }
                        state.copy(
                            isActionRunning = false,
                            notifications = updatedList,
                            unreadCount = unread,
                            statusMessage = "Notifications marked as read."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Unable to mark notifications as read."
                        )
                    }
                }
            )
        }
    }

    fun deleteNotification(notificationId: String) {
        if (!gateway.isConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.deleteNotification(notificationId) }
            res.fold(
                onSuccess = { unread ->
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            notifications = state.notifications.filterNot { it.id == notificationId },
                            unreadCount = unread,
                            selectedNotification = if (state.selectedNotification?.id == notificationId) {
                                null
                            } else {
                                state.selectedNotification
                            },
                            statusMessage = "Notification deleted."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Unable to delete notification."
                        )
                    }
                }
            )
        }
    }

    fun updatePreferences(
        pushEnabled: Boolean? = null,
        inAppEnabled: Boolean? = null,
        aiTaskUpdates: Boolean? = null,
        subscriptionUpdates: Boolean? = null,
        productAnnouncements: Boolean? = null,
        emailEnabled: Boolean? = null
    ) {
        val current = _uiState.value.preferences
        val optimistic = current.copy(
            pushEnabled = pushEnabled ?: current.pushEnabled,
            inAppEnabled = inAppEnabled ?: current.inAppEnabled,
            aiTaskUpdates = aiTaskUpdates ?: current.aiTaskUpdates,
            subscriptionUpdates = subscriptionUpdates ?: current.subscriptionUpdates,
            productAnnouncements = productAnnouncements ?: current.productAnnouncements,
            emailEnabled = emailEnabled ?: current.emailEnabled,
            securityAlerts = true
        )
        _uiState.update { it.copy(preferences = optimistic) }

        if (!gateway.isConfigured) return

        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.updatePreferences(
                    UpdateNotificationPreferencesApiRequest(
                        pushEnabled = pushEnabled,
                        inAppEnabled = inAppEnabled,
                        aiTaskUpdates = aiTaskUpdates,
                        subscriptionUpdates = subscriptionUpdates,
                        productAnnouncements = productAnnouncements,
                        emailEnabled = emailEnabled,
                        osPermissionStatus = appNotificationManager.currentOsPermissionWireStatus()
                    )
                )
            }
            res.fold(
                onSuccess = { snapshot ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            preferences = snapshot.preferences.copy(securityAlerts = true),
                            providerStatus = snapshot.providerStatus,
                            statusMessage = "Notification preferences updated."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            preferences = current,
                            errorMessage = err.message ?: "Failed to update notification preferences."
                        )
                    }
                }
            )
        }
    }

    fun syncOsPermissionStatus(grantedOverride: Boolean? = null) {
        val granted = grantedOverride ?: appNotificationManager.areSystemNotificationsEnabled()
        val wireStatus = if (granted) "granted" else "denied"
        _uiState.update {
            it.copy(
                osPermissionGranted = granted,
                preferences = it.preferences.copy(osPermissionStatus = wireStatus)
            )
        }
        if (!gateway.isConfigured || _uiState.value.userId.isBlank()) return

        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                gateway.updatePreferences(
                    UpdateNotificationPreferencesApiRequest(osPermissionStatus = wireStatus)
                )
            }
            res.onSuccess { snapshot ->
                _uiState.update {
                    it.copy(
                        preferences = snapshot.preferences.copy(securityAlerts = true),
                        providerStatus = snapshot.providerStatus
                    )
                }
            }
        }
    }

    fun syncLanguagePreference(languageCode: String) {
        val clean = languageCode.trim().lowercase().ifBlank { "en" }
        _uiState.update {
            it.copy(preferences = it.preferences.copy(preferredLanguage = clean))
        }
        if (!gateway.isConfigured || _uiState.value.userId.isBlank()) return
        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                gateway.updatePreferences(
                    UpdateNotificationPreferencesApiRequest(preferredLanguage = clean)
                )
            }
            res.onSuccess { snapshot ->
                _uiState.update {
                    it.copy(
                        preferences = snapshot.preferences.copy(securityAlerts = true),
                        providerStatus = snapshot.providerStatus
                    )
                }
            }
        }
    }

    private fun syncLanguageAndPermissionIfNeeded(languageCode: String, osGranted: Boolean) {
        val cleanLang = languageCode.trim().lowercase().ifBlank { "en" }
        val wireOs = if (osGranted) "granted" else "denied"
        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                gateway.updatePreferences(
                    UpdateNotificationPreferencesApiRequest(
                        preferredLanguage = cleanLang,
                        osPermissionStatus = wireOs
                    )
                )
            }
            res.onSuccess { snapshot ->
                _uiState.update {
                    it.copy(
                        preferences = snapshot.preferences.copy(securityAlerts = true),
                        providerStatus = snapshot.providerStatus
                    )
                }
            }
        }
    }

    fun registerPushToken(rawToken: String, appVersion: String = "1.0") {
        val trimmed = rawToken.trim()
        if (trimmed.length < 16) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid push token (at least 16 characters).")
            }
            return
        }
        if (!gateway.isConfigured) {
            _uiState.update {
                it.copy(errorMessage = "Backend server URL is not configured for device token registration.")
            }
            return
        }

        val deviceId = appNotificationManager.getOrCreateAppDeviceId()
        val locale = _uiState.value.preferences.preferredLanguage.ifBlank { "en" }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.registerDeviceToken(
                    deviceId = deviceId,
                    token = trimmed,
                    appVersion = appVersion,
                    locale = locale
                )
            }
            res.fold(
                onSuccess = { registered ->
                    _uiState.update { state ->
                        val updatedList = state.devices
                            .filterNot { it.deviceId == registered.deviceId } + registered
                        state.copy(
                            isActionRunning = false,
                            devices = updatedList,
                            statusMessage = "Push token registered (${registered.tokenMasked})."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Failed to register push device token."
                        )
                    }
                }
            )
        }
    }

    fun unregisterDevice(deviceId: String) {
        if (!gateway.isConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.unregisterDeviceToken(deviceId) }
            res.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            isActionRunning = false,
                            devices = state.devices.filterNot { it.deviceId == deviceId },
                            statusMessage = "Push device unregistered."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Unable to unregister push device."
                        )
                    }
                }
            )
        }
    }

    fun openOsNotificationSettings() {
        appNotificationManager.openAppNotificationSettings()
    }
}
