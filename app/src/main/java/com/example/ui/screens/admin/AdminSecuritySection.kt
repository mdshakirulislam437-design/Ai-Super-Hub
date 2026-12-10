package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.security.AdminSecurityDashboardState
import com.example.viewmodel.AdminDashboardUiState

@Composable
fun AdminSecuritySection(
    uiState: AdminDashboardUiState,
    onAssignRole: (targetUid: String, role: String, reason: String) -> Unit,
    onResolveIncident: (incidentId: String, resolutionNotes: String) -> Unit,
    onCreateBackup: () -> Unit,
    onVerifyBackupRestore: (backupId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dashboard: AdminSecurityDashboardState? = uiState.securityDashboard
    var targetUid by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("support") }
    var roleReason by remember { mutableStateOf("") }
    var resolutionNotes by remember { mutableStateOf("Reviewed and mitigated") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth().testTag("admin_security_section")
    ) {
        if (dashboard == null) {
            Text(
                text = "Load Security & Backups to view threat telemetry, RBAC roles, open incidents, and snapshot recovery checks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        // Summary Metrics
        SecurityCard("Security Monitoring (Last 24h)") {
            val s = dashboard.summary
            Text("Total Security Events: ${s.eventsLast24h} · Active User Sessions: ${s.activeUserSessionsCount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text("Failed Logins: ${s.failedLoginsLast24h} · Suspicious Logins: ${s.suspiciousLoginsLast24h}", style = MaterialTheme.typography.bodySmall)
            Text("Unauthorized Admin Attempts: ${s.unauthorizedAttemptsLast24h} · Rate Limit Hits: ${s.rateLimitAbuseHitsLast24h}", style = MaterialTheme.typography.bodySmall)
            Text("Blocked Uploads: ${s.uploadBlocksLast24h} · Webhook Failures: ${s.webhookFailuresLast24h} · Open Incidents: ${s.openIncidentsCount}", style = MaterialTheme.typography.bodySmall)
        }

        // Database & Encryption Boundaries
        SecurityCard("Database & Encryption Boundaries") {
            Text("Storage Mode: ${dashboard.databaseSecurity.storageMode}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text("Firestore Rules: ${dashboard.databaseSecurity.firestoreRulesStatus}", style = MaterialTheme.typography.bodySmall)
            Text(dashboard.databaseSecurity.firestoreLiveVerificationNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Transport: ${dashboard.encryptionBoundaries.inTransitNote}", style = MaterialTheme.typography.bodySmall)
            Text("Android Local: ${dashboard.encryptionBoundaries.atRestAndroidNote}", style = MaterialTheme.typography.bodySmall)
            Text("Secrets: ${dashboard.encryptionBoundaries.secretsNote}", style = MaterialTheme.typography.bodySmall)
        }

        // Incidents Queue
        SecurityCard("Security Incidents (${dashboard.incidents.size})") {
            if (dashboard.incidents.isEmpty()) {
                Text("No security incidents logged.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                dashboard.incidents.take(8).forEach { inc ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("[${inc.severity.uppercase()}] ${inc.title} — ${inc.status.uppercase()}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(inc.summary, style = MaterialTheme.typography.bodySmall)
                        if (inc.status != "resolved") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = resolutionNotes,
                                    onValueChange = { resolutionNotes = it },
                                    label = { Text("Resolution note") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onResolveIncident(inc.id, resolutionNotes) },
                                    enabled = !uiState.isActionRunning,
                                    modifier = Modifier.testTag("resolve_incident_${inc.id}")
                                ) { Text("Resolve") }
                            }
                        } else {
                            Text("Resolved: ${inc.resolutionNotes.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
        }

        // RBAC Management (Owner-only enforced on server)
        SecurityCard("Role-Based Access Control (Your Role: ${dashboard.actorRole.uppercase()})") {
            dashboard.roleAssignments.forEach { r ->
                Text("• ${r.uidMasked} — ${r.role.uppercase()} (${r.source})", style = MaterialTheme.typography.bodySmall)
            }
            if (dashboard.actorRole.equals("owner", ignoreCase = true)) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Text("Grant or Revoke Role (Owner Only)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = targetUid,
                    onValueChange = { targetUid = it },
                    label = { Text("Target Firebase UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rbac_target_uid_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("user", "support", "admin").forEach { roleOpt ->
                        FilterChip(
                            selected = selectedRole == roleOpt,
                            onClick = { selectedRole = roleOpt },
                            label = { Text(roleOpt.uppercase()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = roleReason,
                    onValueChange = { roleReason = it },
                    label = { Text("Audit reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onAssignRole(targetUid.trim(), selectedRole, roleReason.trim()) },
                    enabled = targetUid.isNotBlank() && roleReason.isNotBlank() && !uiState.isActionRunning,
                    modifier = Modifier.fillMaxWidth().testTag("rbac_assign_button")
                ) { Text("Assign Role") }
            }
        }

        // Backups & Restore Verification
        SecurityCard("Backups & Recovery Verification") {
            Button(
                onClick = onCreateBackup,
                enabled = !uiState.isActionRunning,
                modifier = Modifier.fillMaxWidth().testTag("create_backup_button")
            ) { Text("Create Checksummed Snapshot") }

            if (dashboard.backups.isEmpty()) {
                Text("No snapshots created yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                dashboard.backups.take(6).forEach { b ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${b.backupId} · ${b.restoreVerificationStatus.uppercase()}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "SHA-256: ${b.checksumSha256.take(16)}… · ${b.payloadSizeBytes}B · Subs=${b.recordCounts.subscriptions}, Pay=${b.recordCounts.payments}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            b.lastVerificationMessage?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onVerifyBackupRestore(b.backupId) },
                            enabled = !uiState.isActionRunning,
                            modifier = Modifier.testTag("verify_backup_${b.backupId}")
                        ) { Text("Verify Restore") }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }

        // Recent Security Events Feed
        SecurityCard("Recent Security Telemetry (${dashboard.recentEvents.size})") {
            dashboard.recentEvents.take(12).forEach { ev ->
                Text(
                    text = "[${ev.severity.uppercase()}] ${ev.type}: ${ev.summary} (${ev.timestamp.take(19)})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun SecurityCard(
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
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            content()
        }
    }
}
