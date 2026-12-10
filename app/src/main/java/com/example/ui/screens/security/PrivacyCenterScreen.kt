package com.example.ui.screens.security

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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AuthUserSnapshot
import com.example.security.PrivacyOverviewState
import com.example.viewmodel.PrivacyCenterUiState
import com.example.viewmodel.SecurityViewModel

@Composable
fun PrivacyCenterHost(
    securityViewModel: SecurityViewModel,
    authUser: AuthUserSnapshot?,
    localConversationCount: Int,
    onClearLocalChats: () -> Unit,
    onSignOutCurrentDevice: () -> Unit,
    onProceedFirebaseDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by securityViewModel.uiState.collectAsStateWithLifecycle()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(authUser?.uid) {
        securityViewModel.loadPrivacyCenter()
    }

    PrivacyCenterContent(
        uiState = uiState,
        authUser = authUser,
        localConversationCount = localConversationCount,
        onRefresh = securityViewModel::loadPrivacyCenter,
        onClearBanners = securityViewModel::clearBanners,
        onLogoutCurrent = { securityViewModel.logoutCurrentSession(onSignOutCurrentDevice) },
        onLogoutAll = { securityViewModel.logoutAllDevices(onSignOutCurrentDevice) },
        onExportData = securityViewModel::exportUserData,
        onCopyExport = { json -> clipboard.setText(AnnotatedString(json)) },
        onDismissExportPreview = securityViewModel::dismissExportPreview,
        onDeleteAllChats = { securityViewModel.deleteAllChats(onClearLocalChats) },
        onDeleteAllFiles = securityViewModel::deleteAllFiles,
        onDeleteAccount = { confirm ->
            securityViewModel.deleteAccount(confirm, onProceedFirebaseDelete)
        },
        modifier = modifier
    )
}

@Composable
fun PrivacyCenterContent(
    uiState: PrivacyCenterUiState,
    authUser: AuthUserSnapshot?,
    localConversationCount: Int,
    onRefresh: () -> Unit,
    onClearBanners: () -> Unit,
    onLogoutCurrent: () -> Unit,
    onLogoutAll: () -> Unit,
    onExportData: () -> Unit,
    onCopyExport: (String) -> Unit,
    onDismissExportPreview: () -> Unit,
    onDeleteAllChats: () -> Unit,
    onDeleteAllFiles: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = com.example.ui.theme.LocalAppStrings.current
    val privacyStrings = strings.privacyUi
    var showDeleteChatsDialog by remember { mutableStateOf(false) }
    var showDeleteFilesDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showLogoutAllDialog by remember { mutableStateOf(false) }
    var deleteConfirmationInput by remember { mutableStateOf("") }

    if (showLogoutAllDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutAllDialog = false },
            title = { Text("Log Out From All Devices") },
            text = {
                Text("This immediately revokes all active backend API sessions across every device and signs out this device. Continue?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutAllDialog = false
                        onLogoutAll()
                    },
                    modifier = Modifier.testTag("confirm_logout_all_button")
                ) { Text("Log Out All", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutAllDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteChatsDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteChatsDialog = false },
            title = { Text("Delete All AI Chat History") },
            text = {
                Text("This permanently deletes your conversations and messages from this device, Cloud Firestore sync, and connected backend storage. Continue?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteChatsDialog = false
                        onDeleteAllChats()
                    },
                    modifier = Modifier.testTag("confirm_delete_chats_button")
                ) { Text("Delete Chats", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChatsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteFilesDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteFilesDialog = false },
            title = { Text("Delete Uploaded Files") },
            text = {
                Text("Permanently remove your uploaded documents and file analysis history from backend storage?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteFilesDialog = false
                        onDeleteAllFiles()
                    },
                    modifier = Modifier.testTag("confirm_delete_files_button")
                ) { Text("Delete Files", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteFilesDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Permanently Delete Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This deletes your chats, uploaded files, images, notifications, active sessions, and Firebase account. Required payment audit records are anonymized (no personal identity retained)."
                    )
                    Text(
                        "Type DELETE_MY_ACCOUNT below to confirm:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = deleteConfirmationInput,
                        onValueChange = { deleteConfirmationInput = it },
                        singleLine = true,
                        label = { Text("Confirmation phrase") },
                        modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deleteConfirmationInput.trim() == "DELETE_MY_ACCOUNT",
                    onClick = {
                        val phrase = deleteConfirmationInput.trim()
                        showDeleteAccountDialog = false
                        deleteConfirmationInput = ""
                        onDeleteAccount(phrase)
                    },
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Forever", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteAccountDialog = false
                    deleteConfirmationInput = ""
                }) { Text("Cancel") }
            }
        )
    }

    uiState.exportedJsonPreview?.let { json ->
        AlertDialog(
            onDismissRequest = onDismissExportPreview,
            title = { Text("Personal Data Export (JSON)") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState())
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = json,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCopyExport(json)
                    onDismissExportPreview()
                }) { Text("Copy & Close") }
            },
            dismissButton = {
                TextButton(onClick = onDismissExportPreview) { Text("Close") }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("privacy_center_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = privacyStrings.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("privacy_refresh_button")) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh privacy status")
                }
            }

            if (uiState.isLoading || uiState.isActionRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_error_banner")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearBanners) { Text("Dismiss") }
                    }
                }
            }

            uiState.statusMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_status_banner")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(msg, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            // Account Security Verification Summary
            PrivacySectionCard(
                icon = Icons.Outlined.VerifiedUser,
                title = privacyStrings.securityStatusHeader
            ) {
                val emailText = authUser?.email?.takeIf { it.isNotBlank() } ?: "Not linked"
                val phoneText = authUser?.phoneNumber?.takeIf { it.isNotBlank() } ?: "Not linked"
                val emailState = if (authUser?.emailVerified == true) strings.auth.emailVerifiedBadge else strings.auth.emailUnverifiedBadge
                Text("${uiState.role.uppercase()} · ${privacyStrings.rbacVerifiedNote}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("${strings.auth.emailLabel} ($emailState): $emailText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Phone Verification: $phoneText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Local device chats: $localConversationCount" + (uiState.overview?.let { " · Backend chats: ${it.userDataCounts.conversations} · Files: ${it.userDataCounts.uploadedFiles}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Session Management & Device Logout
            PrivacySectionCard(
                icon = Icons.Outlined.Devices,
                title = privacyStrings.activeSessionsHeader
            ) {
                if (!uiState.isBackendConfigured) {
                    Text(
                        "Connect a backend server URL to view multi-device session tokens and revoke remote sessions. Local device sign-out still ends your Firebase session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (uiState.sessions.isEmpty()) {
                    Text(
                        "No active backend session records yet. Sessions are recorded automatically on API requests.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.sessions.take(5).forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${s.deviceLabel}${if (s.isCurrent) " (Current)" else ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (s.isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                )
                                Text(
                                    text = "IP ${s.ipMasked} · Expires ${s.expiresAt.take(16)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = s.status.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (s.status == "active") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onLogoutCurrent,
                        modifier = Modifier.weight(1f).testTag("privacy_logout_current_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(privacyStrings.logoutCurrentAction)
                    }
                    Button(
                        onClick = { showLogoutAllDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.weight(1f).testTag("privacy_logout_all_button")
                    ) {
                        Text(privacyStrings.logoutAllAction)
                    }
                }
            }

            // Recent Account Security Activity
            if (uiState.activity.isNotEmpty()) {
                PrivacySectionCard(
                    icon = Icons.Outlined.History,
                    title = privacyStrings.securityAlertsHeader
                ) {
                    uiState.activity.take(8).forEach { item ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${item.action} · ${item.deviceLabel} (${item.ipMasked})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${item.details} · ${item.timestamp.take(19)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }

            // Encryption & Storage Disclosures
            PrivacySectionCard(
                icon = Icons.Outlined.EnhancedEncryption,
                title = "Encryption & Storage Boundaries"
            ) {
                val overview: PrivacyOverviewState? = uiState.overview
                if (overview != null) {
                    Text("• Transport: ${overview.encryptionStatus.transport}", style = MaterialTheme.typography.bodySmall)
                    Text("• Android Device Storage: ${overview.encryptionStatus.androidLocalStorage}", style = MaterialTheme.typography.bodySmall)
                    Text("• Backend Storage: ${overview.encryptionStatus.backendStorage}", style = MaterialTheme.typography.bodySmall)
                    Text("• Secrets Isolation: ${overview.encryptionStatus.secretsProtection}", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(
                        "• Transport: TLS/HTTPS enforced by network_security_config (HTTP blocked except local dev 10.0.2.2/localhost).\n" +
                            "• Device Backup: Android cloud auto-backup and device transfer of Room DB and DataStore are disabled (allowBackup=false).\n" +
                            "• Local Cache Note: Local Room SQLite cache uses standard Android app-sandbox storage (not SQLCipher-encrypted).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Data Collection & Third-Party Disclosures
            uiState.overview?.let { overview ->
                PrivacySectionCard(
                    icon = Icons.Outlined.PrivacyTip,
                    title = "Collected Data & Processors (${overview.uploadedFilesRetentionDays}d file TTL)"
                ) {
                    overview.collectedCategories.forEach { cat ->
                        Text("• ${cat.category}: ${cat.purpose}", style = MaterialTheme.typography.bodySmall)
                        Text("  Stored in: ${cat.storageLocation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("External Services:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    overview.externalProcessors.forEach { proc ->
                        Text("• ${proc.name} — ${proc.status}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // User Data Controls
            PrivacySectionCard(
                icon = Icons.Outlined.DeleteSweep,
                title = privacyStrings.dataPrivacyHeader
            ) {
                OutlinedButton(
                    onClick = onExportData,
                    modifier = Modifier.fillMaxWidth().testTag("privacy_export_data_button")
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(privacyStrings.exportDataAction)
                }
                OutlinedButton(
                    onClick = { showDeleteChatsDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("privacy_delete_chats_button")
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete All AI Chat History")
                }
                OutlinedButton(
                    onClick = { showDeleteFilesDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("privacy_delete_files_button")
                ) {
                    Icon(Icons.Outlined.FolderDelete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete All Uploaded Files")
                }
                Button(
                    onClick = { showDeleteAccountDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_delete_account_button")
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(privacyStrings.deleteAccountAction)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PrivacySectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            content()
        }
    }
}
