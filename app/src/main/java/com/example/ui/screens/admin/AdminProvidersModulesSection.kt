package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.viewmodel.AdminDashboardUiState

@Composable
fun AdminProvidersSection(
    uiState: AdminDashboardUiState,
    onProbeProviders: () -> Unit,
    onUpdateProvider: (providerId: String, enabled: Boolean?, defaultModelId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_providers_section")
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Provider Management",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "API keys remain strictly backend-only; providers show CONNECTED only after live probes succeed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onProbeProviders,
                enabled = !uiState.isActionRunning,
                modifier = Modifier.testTag("probe_providers_button")
            ) {
                Icon(Icons.Outlined.NetworkCheck, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Test Health")
            }
        }

        uiState.providers.forEach { prov ->
            var defaultModelDraft by remember(prov.providerId, prov.defaultModelId) {
                mutableStateOf(prov.defaultModelId)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_card_${prov.providerId}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prov.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Status: ${prov.healthStatus} · ${prov.keyStatusLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prov.enabled,
                            onCheckedChange = { nextEnabled ->
                                onUpdateProvider(prov.providerId, nextEnabled, null)
                            },
                            modifier = Modifier.testTag("provider_switch_${prov.providerId}")
                        )
                    }

                    Text(
                        text = "Requests: ${prov.requestsCount} · Failures: ${prov.failuresCount} · Avg Latency: ${prov.avgLatencyMs}ms" +
                            (prov.lastErrorCode?.let { " · Last Error: $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Available Models: ${prov.availableModels.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = defaultModelDraft,
                            onValueChange = { defaultModelDraft = it },
                            label = { Text("Default Model ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                onUpdateProvider(prov.providerId, null, defaultModelDraft.trim())
                            },
                            enabled = defaultModelDraft.isNotBlank() && !uiState.isActionRunning
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminModulesSection(
    uiState: AdminDashboardUiState,
    onUpdateModule: (moduleId: String, enabled: Boolean?, maintenanceMode: Boolean?, maintenanceMessage: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_modules_section")
    ) {
        Text(
            text = "AI Feature & Studio Module Management (${uiState.modules.size} studios)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        )
        Text(
            text = "Toggle studio availability or maintenance mode cleanly without deleting any user history or projects.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        uiState.modules.forEach { mod ->
            var maintenanceMsg by remember(mod.id, mod.maintenanceMessage) {
                mutableStateOf(mod.maintenanceMessage)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("module_card_${mod.id}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mod.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "ID: ${mod.id} · Enabled: ${mod.enabled} · Maintenance: ${mod.maintenanceMode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Active", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = mod.enabled,
                                onCheckedChange = { onUpdateModule(mod.id, it, null, null) },
                                modifier = Modifier.testTag("module_enable_${mod.id}")
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = maintenanceMsg,
                            onValueChange = { maintenanceMsg = it },
                            label = { Text("Maintenance banner") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                onUpdateModule(mod.id, null, !mod.maintenanceMode, maintenanceMsg.trim())
                            },
                            modifier = Modifier.testTag("module_maintenance_${mod.id}")
                        ) {
                            Text(if (mod.maintenanceMode) "Exit Maint." else "Maintenance")
                        }
                    }
                }
            }
        }
    }
}
