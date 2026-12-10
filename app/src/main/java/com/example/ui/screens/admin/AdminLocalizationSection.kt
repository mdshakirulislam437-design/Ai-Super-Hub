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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.admin.AdminLanguagePackItem
import com.example.i18n.FormattingUtils
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.AdminDashboardUiState

@Composable
fun AdminLocalizationSection(
    uiState: AdminDashboardUiState,
    onSetFallbackLanguage: (String) -> Unit,
    onUpsertPack: (code: String, nativeName: String, englishName: String, direction: String, script: String) -> Unit,
    onUpdatePackKeys: (code: String, keys: Map<String, String>, markReviewed: Boolean?) -> Unit,
    onPublishPack: (code: String, published: Boolean) -> Unit,
    onEnablePack: (code: String, enabled: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val overview = uiState.localizationOverview
    val langCode = com.example.ui.theme.LocalAppLanguageCode.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingKeysPack by remember { mutableStateOf<AdminLanguagePackItem?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_localization_section")
    ) {
        if (overview == null) {
            Text(
                text = "Load Localization to manage language packs, fallback configuration, review coverage, and missing-key telemetry.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Global Language Coverage",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Total Packs: ${FormattingUtils.formatNumber(overview.totalPacks.toLong(), langCode)} · Reviewed: ${FormattingUtils.formatNumber(overview.reviewedCount.toLong(), langCode)} · Partial: ${FormattingUtils.formatNumber(overview.partialCount.toLong(), langCode)} · Disabled: ${FormattingUtils.formatNumber(overview.disabledCount.toLong(), langCode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("admin_loc_summary_text")
                )
                Text(
                    text = "Default Fallback Language (${overview.fallbackLanguage}):",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf("en", "bn", "ar", "hi", "es").forEach { code ->
                        FilterChip(
                            selected = overview.fallbackLanguage.equals(code, ignoreCase = true),
                            onClick = { onSetFallbackLanguage(code) },
                            label = { Text(code.uppercase()) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_loc_fallback_$code")
                        )
                    }
                }
                Button(
                    onClick = { showAddDialog = true },
                    enabled = !uiState.isActionRunning,
                    modifier = Modifier.testTag("admin_loc_add_pack_button")
                ) {
                    Text("Add or Register Language Pack")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Configured Language Packs (${overview.packs.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                overview.packs.forEach { pack ->
                    val statusBadge = when {
                        !pack.enabled -> "DISABLED"
                        pack.reviewStatus.equals("reviewed", ignoreCase = true) -> "REVIEWED"
                        else -> "PARTIAL"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_loc_pack_card_${pack.code}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pack.nativeName} (${pack.englishName}) [${pack.code}]",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${pack.direction.uppercase()} · ${pack.script} · ${FormattingUtils.formatNumber(pack.completionPercent.toLong(), langCode)}% (${pack.coveredKeys}/${pack.totalKeys}) · $statusBadge${if (!pack.published) " · UNPUBLISHED" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (statusBadge == "REVIEWED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                OutlinedButton(
                                    onClick = { editingKeysPack = pack },
                                    enabled = !uiState.isActionRunning,
                                    modifier = Modifier.testTag("admin_loc_edit_keys_${pack.code}")
                                ) { Text("Edit Keys") }

                                if (pack.reviewStatus != "reviewed") {
                                    OutlinedButton(
                                        onClick = { onUpdatePackKeys(pack.code, emptyMap(), true) },
                                        enabled = !uiState.isActionRunning,
                                        modifier = Modifier.testTag("admin_loc_mark_reviewed_${pack.code}")
                                    ) { Text("Mark Reviewed") }
                                }

                                if (!pack.published) {
                                    OutlinedButton(
                                        onClick = { onPublishPack(pack.code, true) },
                                        enabled = !uiState.isActionRunning && pack.enabled && pack.reviewStatus == "reviewed",
                                        modifier = Modifier.testTag("admin_loc_publish_${pack.code}")
                                    ) { Text("Publish") }
                                } else {
                                    OutlinedButton(
                                        onClick = { onPublishPack(pack.code, true) },
                                        enabled = false,
                                        modifier = Modifier.testTag("admin_loc_publish_${pack.code}")
                                    ) { Text("Published") }
                                }

                                OutlinedButton(
                                    onClick = { onEnablePack(pack.code, !pack.enabled) },
                                    enabled = !uiState.isActionRunning && pack.code != "en",
                                    modifier = Modifier.testTag("admin_loc_enable_${pack.code}")
                                ) { Text(if (pack.enabled) "Disable" else "Enable") }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_loc_missing_keys_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Missing Translation Key Telemetry (${overview.missingKeys.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (overview.missingKeys.isEmpty()) {
                    Text(
                        text = "No missing translation keys recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    overview.missingKeys.take(25).forEach { entry ->
                        Text(
                            text = "• [${entry.languageCode}] ${entry.key} -> fallback=${entry.fallbackUsed} (${entry.occurrences}x via ${entry.source})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddLanguagePackDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { code, native, english, dir, script ->
                onUpsertPack(code, native, english, dir, script)
                showAddDialog = false
            }
        )
    }

    editingKeysPack?.let { pack ->
        EditPackKeysDialog(
            pack = pack,
            onDismiss = { editingKeysPack = null },
            onConfirm = { keyName, keyValue, markReviewed ->
                val updates = if (keyName.isNotBlank()) mapOf(keyName.trim() to keyValue.trim()) else emptyMap()
                onUpdatePackKeys(pack.code, updates, markReviewed)
                editingKeysPack = null
            }
        )
    }
}

@Composable
private fun AddLanguagePackDialog(
    onDismiss: () -> Unit,
    onConfirm: (code: String, nativeName: String, englishName: String, direction: String, script: String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var nativeName by remember { mutableStateOf("") }
    var englishName by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf("ltr") }
    var script by remember { mutableStateOf("Latin") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Language Pack") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Language Code (e.g. nl, ta, pt-BR)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_loc_add_code_input")
                )
                OutlinedTextField(
                    value = nativeName,
                    onValueChange = { nativeName = it },
                    label = { Text("Native Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_loc_add_native_input")
                )
                OutlinedTextField(
                    value = englishName,
                    onValueChange = { englishName = it },
                    label = { Text("English Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_loc_add_english_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = direction == "ltr",
                        onClick = { direction = "ltr" },
                        label = { Text("LTR") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    Spacer(Modifier.width(4.dp))
                    FilterChip(
                        selected = direction == "rtl",
                        onClick = { direction = "rtl" },
                        label = { Text("RTL") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
                OutlinedTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = { Text("Script (e.g. Latin, Arabic, Devanagari)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(code, nativeName, englishName, direction, script) },
                enabled = code.isNotBlank() && nativeName.isNotBlank() && englishName.isNotBlank(),
                modifier = Modifier.testTag("admin_loc_add_confirm_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditPackKeysDialog(
    pack: AdminLanguagePackItem,
    onDismiss: () -> Unit,
    onConfirm: (keyName: String, keyValue: String, markReviewed: Boolean?) -> Unit
) {
    var keyName by remember { mutableStateOf(pack.keys.keys.firstOrNull() ?: "nav_chat") }
    var keyValue by remember { mutableStateOf(pack.keys[keyName].orEmpty()) }
    var markReviewed by remember { mutableStateOf(pack.reviewStatus == "reviewed") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Keys (${pack.code})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = keyName,
                    onValueChange = { keyName = it },
                    label = { Text("Key Name (e.g. nav_chat, settings_title)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keyValue,
                    onValueChange = { keyValue = it },
                    label = { Text("Translated Value") },
                    modifier = Modifier.fillMaxWidth()
                )
                FilterChip(
                    selected = markReviewed,
                    onClick = { markReviewed = !markReviewed },
                    label = { Text("Mark Pack as Reviewed") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(keyName, keyValue, markReviewed) }) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
