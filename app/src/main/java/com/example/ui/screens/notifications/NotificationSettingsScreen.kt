package com.example.ui.screens.notifications

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.NotificationUiState
import com.example.viewmodel.NotificationViewModel

@Composable
fun NotificationSettingsHost(
    viewModel: NotificationViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.syncOsPermissionStatus(granted)
    }

    NotificationSettingsContent(
        uiState = uiState,
        onRequestOsPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.syncOsPermissionStatus(true)
            }
        },
        onOpenSystemSettings = viewModel::openOsNotificationSettings,
        onTogglePush = { viewModel.updatePreferences(pushEnabled = it) },
        onToggleInApp = { viewModel.updatePreferences(inAppEnabled = it) },
        onToggleAiTasks = { viewModel.updatePreferences(aiTaskUpdates = it) },
        onToggleSubscription = { viewModel.updatePreferences(subscriptionUpdates = it) },
        onToggleAnnouncements = { viewModel.updatePreferences(productAnnouncements = it) },
        onToggleEmail = { viewModel.updatePreferences(emailEnabled = it) },
        onRegisterToken = { viewModel.registerPushToken(it) },
        onUnregisterDevice = viewModel::unregisterDevice,
        onClearBanners = viewModel::clearBanners,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun NotificationSettingsContent(
    uiState: NotificationUiState,
    onRequestOsPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onTogglePush: (Boolean) -> Unit,
    onToggleInApp: (Boolean) -> Unit,
    onToggleAiTasks: (Boolean) -> Unit,
    onToggleSubscription: (Boolean) -> Unit,
    onToggleAnnouncements: (Boolean) -> Unit,
    onToggleEmail: (Boolean) -> Unit,
    onRegisterToken: (String) -> Unit,
    onUnregisterDevice: (String) -> Unit,
    onClearBanners: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.notificationsUi
    var tokenInput by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notification_settings_screen")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (uiState.isLoading || uiState.isActionRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notification_settings_back")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("notification_settings_error")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            uiState.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().testTag("notification_settings_status")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(msg, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            // Card 1: OS Permission Status
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("os_permission_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (uiState.osPermissionGranted) {
                                Icons.Outlined.NotificationsActive
                            } else {
                                Icons.Outlined.NotificationsOff
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.osPermissionTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = if (uiState.osPermissionGranted) {
                            "System notifications are enabled for Android notification channels (AI Studio, Subscription, Payment, Security, Announcements, System)."
                        } else {
                            "System notifications are currently denied or disabled in Android settings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!uiState.osPermissionGranted) {
                            Button(
                                onClick = onRequestOsPermission,
                                modifier = Modifier.testTag("request_os_notification_permission_button")
                            ) {
                                Text("Allow Notifications")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenSystemSettings,
                            modifier = Modifier.testTag("open_os_notification_settings_button")
                        ) {
                            Text("System Settings")
                        }
                    }
                }
            }

            // Card 2: User Preferences
            val prefs = uiState.preferences
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("notification_preferences_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
                    PrefToggleRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = strings.pushNotificationsTitle,
                        subtitle = "Deliver verified alerts to registered devices",
                        checked = prefs.pushEnabled,
                        tag = "pref_switch_push",
                        onCheckedChange = onTogglePush
                    )
                    HorizontalDivider()
                    PrefToggleRow(
                        icon = Icons.Outlined.PhoneAndroid,
                        title = strings.inAppNotificationsTitle,
                        subtitle = "Display alerts in your in-app Notification Center",
                        checked = prefs.inAppEnabled,
                        tag = "pref_switch_in_app",
                        onCheckedChange = onToggleInApp
                    )
                    HorizontalDivider()
                    PrefToggleRow(
                        icon = Icons.Outlined.SmartToy,
                        title = strings.aiTaskUpdatesTitle,
                        subtitle = "Completion and failure alerts from AI studios",
                        checked = prefs.aiTaskUpdates,
                        tag = "pref_switch_ai_tasks",
                        onCheckedChange = onToggleAiTasks
                    )
                    HorizontalDivider()
                    PrefToggleRow(
                        icon = Icons.Outlined.WorkspacePremium,
                        title = strings.subscriptionUpdatesTitle,
                        subtitle = "Expiry reminders, grace period notices, and verified receipts",
                        checked = prefs.subscriptionUpdates,
                        tag = "pref_switch_subscription",
                        onCheckedChange = onToggleSubscription
                    )
                    HorizontalDivider()
                    PrefToggleRow(
                        icon = Icons.Outlined.Campaign,
                        title = strings.announcementsTitle,
                        subtitle = "Important product announcements and maintenance notices",
                        checked = prefs.productAnnouncements,
                        tag = "pref_switch_announcements",
                        onCheckedChange = onToggleAnnouncements
                    )
                    HorizontalDivider()
                    PrefToggleRow(
                        icon = Icons.Outlined.Email,
                        title = strings.emailNotificationsTitle,
                        subtitle = "Optional email notifications (${uiState.providerStatus.email.status})",
                        checked = prefs.emailEnabled,
                        tag = "pref_switch_email",
                        onCheckedChange = onToggleEmail
                    )
                    HorizontalDivider()
                    // Critical Security Alerts — always enabled, locked against disabling
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("pref_row_security_locked")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = strings.securityAlertsTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Locked mandatory security alerts",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = strings.securityLockedLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = true,
                            onCheckedChange = {},
                            enabled = false,
                            modifier = Modifier.testTag("pref_switch_security_locked")
                        )
                    }
                }
            }

            // Card 3: Delivery Provider Status (Honest Reporting)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("provider_status_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.providerStatusTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Push Backend (${uiState.providerStatus.push.providerId}): ${uiState.providerStatus.push.status}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                    )
                    Text(
                        text = uiState.providerStatus.push.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Text(
                        text = "Email Backend (${uiState.providerStatus.email.providerId}): ${uiState.providerStatus.email.status}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                    )
                    Text(
                        text = uiState.providerStatus.email.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Text(
                        text = "Android Push Client SDK: ${if (uiState.fcmClientCapability.fcmClientSdkAvailable) "Available" else "Not Bundled"}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                    )
                    Text(
                        text = uiState.fcmClientCapability.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Card 4: Registered Push Devices
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("registered_devices_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "${strings.registeredDevicesTitle} (${uiState.devices.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (uiState.devices.isEmpty()) {
                        Text(
                            text = "No push device tokens currently registered for this account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.devices.forEach { dev ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${dev.platform.uppercase()} • ${dev.tokenMasked}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                    Text(
                                        text = "Device ${dev.deviceId} • Locale ${dev.locale}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onUnregisterDevice(dev.deviceId) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("unregister_device_${dev.deviceId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Unregister device"
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("FCM / Push Device Token (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_token_input")
                    )
                    OutlinedButton(
                        onClick = {
                            onRegisterToken(tokenInput)
                            tokenInput = ""
                        },
                        enabled = tokenInput.trim().length >= 16 && uiState.isBackendConfigured && !uiState.isActionRunning,
                        modifier = Modifier.testTag("register_push_token_button")
                    ) {
                        Text("Register Device Token")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PrefToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
