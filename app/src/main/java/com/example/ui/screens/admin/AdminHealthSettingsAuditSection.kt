package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.viewmodel.AdminDashboardUiState

@Composable
fun AdminHealthLogsSection(
    uiState: AdminDashboardUiState,
    onFilterLogs: (level: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val health = uiState.systemHealth
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_health_logs_section")
    ) {
        if (health != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
                    Text("Backend & Database Health", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Service: ${health.serviceName} v${health.appVersion} (${health.backendStatus})")
                    Text("Environment: ${health.environment} · Node: ${health.nodeVersion} · Uptime: ${health.uptimeSeconds}s")
                    Text("Database Mode: ${health.databaseStorageMode} · Connectivity: ${health.databaseConnectivityStatus}")
                    Text(
                        text = health.databaseNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Text(
                        text = "Providers: ${health.providersConfigured}/${health.providersTotal} configured (${health.providersEnabled} enabled, ${health.providersUnconfigured} unconfigured)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Jobs — Video: ${health.videoJobs}, Audio: ${health.audioJobs}, Subtitle: ${health.subtitleJobs}, Research: ${health.researchJobs}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Security — Active Admin Sessions: ${health.activeAdminSessions} · Suspended Users: ${health.suspendedUsersCount} · Security Events 24h: ${health.securityEvents24h}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Sanitized System & Security Logs (${uiState.systemLogs.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(null to "All", "error" to "Errors", "security" to "Security", "warn" to "Warnings", "info" to "Info").forEach { (lvl, lbl) ->
                        FilterChip(
                            selected = uiState.logLevelFilter == lvl,
                            onClick = { onFilterLogs(lvl) },
                            label = { Text(lbl) }
                        )
                    }
                }
                HorizontalDivider()
                if (uiState.systemLogs.isEmpty()) {
                    Text(
                        text = "No log entries match the selected severity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.systemLogs.forEach { log ->
                        Text(
                            text = "[${log.level.uppercase()}][${log.code}] ${log.endpoint ?: log.category}: ${log.message}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSettingsSection(
    uiState: AdminDashboardUiState,
    onSaveSettings: (
        appName: String,
        tagline: String,
        defaultLanguage: String,
        globalMaintenanceMode: Boolean,
        maintenanceBanner: String,
        notificationsEnabled: Boolean,
        requirePreviewBeforePublish: Boolean,
        privacyRetentionDays: Int,
        sessionTtlMinutes: Int
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = uiState.settings ?: return
    var appName by remember(cfg.appName) { mutableStateOf(cfg.appName) }
    var tagline by remember(cfg.tagline) { mutableStateOf(cfg.tagline) }
    var defaultLanguage by remember(cfg.defaultLanguage) { mutableStateOf(cfg.defaultLanguage) }
    var globalMaintenanceMode by remember(cfg.globalMaintenanceMode) { mutableStateOf(cfg.globalMaintenanceMode) }
    var maintenanceBanner by remember(cfg.maintenanceBanner) { mutableStateOf(cfg.maintenanceBanner) }
    var notificationsEnabled by remember(cfg.notificationsEnabled) { mutableStateOf(cfg.notificationsEnabled) }
    var requirePreview by remember(cfg.requirePreviewBeforeAnnouncementPublish) {
        mutableStateOf(cfg.requirePreviewBeforeAnnouncementPublish)
    }
    var retentionDaysText by remember(cfg.privacyRetentionDays) { mutableStateOf(cfg.privacyRetentionDays.toString()) }
    var sessionTtlText by remember(cfg.sessionTtlMinutes) { mutableStateOf(cfg.sessionTtlMinutes.toString()) }
    var showMaintConfirm by remember { mutableStateOf(false) }

    if (showMaintConfirm) {
        AlertDialog(
            onDismissRequest = { showMaintConfirm = false },
            title = { Text("Enable Global Maintenance Mode?") },
            text = { Text("Non-admin runtime API calls across AI studios will return HTTP 503 until maintenance mode is disabled.") },
            confirmButton = {
                Button(onClick = {
                    globalMaintenanceMode = true
                    showMaintConfirm = false
                }) { Text("Enable Maintenance") }
            },
            dismissButton = {
                TextButton(onClick = { showMaintConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_settings_section")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
            Text("Application & Admin Security Settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("Brand App Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Brand Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = defaultLanguage, onValueChange = { defaultLanguage = it }, label = { Text("Default Language Code (e.g. en, bn)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Global Maintenance Mode")
                Switch(
                    checked = globalMaintenanceMode,
                    onCheckedChange = { want ->
                        if (want) showMaintConfirm = true else globalMaintenanceMode = false
                    },
                    modifier = Modifier.testTag("settings_maintenance_switch")
                )
            }
            OutlinedTextField(value = maintenanceBanner, onValueChange = { maintenanceBanner = it }, label = { Text("Global Maintenance Banner") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("In-App Notifications Enabled")
                Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Require Preview Before Announcement Publish")
                Switch(checked = requirePreview, onCheckedChange = { requirePreview = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = retentionDaysText,
                    onValueChange = { retentionDaysText = it },
                    label = { Text("Log Retention (days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sessionTtlText,
                    onValueChange = { sessionTtlText = it },
                    label = { Text("Admin Session TTL (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    onSaveSettings(
                        appName.trim(),
                        tagline.trim(),
                        defaultLanguage.trim(),
                        globalMaintenanceMode,
                        maintenanceBanner.trim(),
                        notificationsEnabled,
                        requirePreview,
                        retentionDaysText.toIntOrNull()?.coerceIn(7, 3650) ?: cfg.privacyRetentionDays,
                        sessionTtlText.toIntOrNull()?.coerceIn(5, 240) ?: cfg.sessionTtlMinutes
                    )
                },
                enabled = !uiState.isActionRunning,
                modifier = Modifier.testTag("save_admin_settings_button")
            ) { Text("Save Server Settings") }
        }
    }
}

@Composable
fun AdminAuditLogsSection(
    uiState: AdminDashboardUiState,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_audit_logs_section")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Admin Activity Audit Log (${uiState.auditLogs.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            if (uiState.auditLogs.isEmpty()) {
                Text(
                    text = "No audit log entries recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                uiState.auditLogs.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${entry.action} (${entry.targetType})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = entry.actorUid,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(entry.details, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
