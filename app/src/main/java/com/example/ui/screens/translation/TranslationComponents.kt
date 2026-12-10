package com.example.ui.screens.translation

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TranslationStudioStrings
import com.example.translation.TranslationCapabilities
import com.example.translation.TranslationDomainHelpers
import com.example.translation.TranslationLanguageOption

@Composable
fun TranslationStatusBanner(
    capabilities: TranslationCapabilities,
    isBackendConfigured: Boolean,
    strings: TranslationStudioStrings,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = if (capabilities.translationAvailable) cs.primaryContainer else cs.secondaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("translation_capability_banner")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (capabilities.translationAvailable) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = if (capabilities.translationAvailable) cs.onPrimaryContainer else cs.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (capabilities.translationAvailable) strings.aiConnectedBadge
                        else if (isBackendConfigured) strings.aiUnavailableBadge
                        else "Backend Not Configured — AI translation requires server provider keys",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (capabilities.translationAvailable) cs.onPrimaryContainer else cs.onSecondaryContainer
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    Text(
                        text = strings.machineTranslationNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                color = cs.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("translation_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = cs.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    if (onRetry != null) {
                        TextButton(onClick = onRetry) {
                            Text(strings.retryAction, color = cs.onErrorContainer)
                        }
                    }
                    IconButton(onClick = onDismissError) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss error", tint = cs.onErrorContainer)
                    }
                }
            }
        }
    }
}

@Composable
fun TranslationLanguageBar(
    sourceCode: String,
    targetCode: String,
    allowAutoSource: Boolean,
    supportedLanguages: List<TranslationLanguageOption>,
    onSelectSource: (String) -> Unit,
    onSelectTarget: (String) -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val effectiveList = remember(supportedLanguages) {
        supportedLanguages.ifEmpty { TranslationDomainHelpers.fallbackUiLanguageOptions() }
    }
    var pickingSource by remember { mutableStateOf(false) }
    var pickingTarget by remember { mutableStateOf(false) }

    if (pickingSource) {
        TranslationLanguagePickerDialog(
            title = "Select Source Language",
            selectedCode = sourceCode,
            options = if (allowAutoSource) {
                listOf(TranslationLanguageOption("auto", "Auto Detect", "Auto Detect")) + effectiveList
            } else effectiveList,
            onSelect = {
                onSelectSource(it.code)
                pickingSource = false
            },
            onDismiss = { pickingSource = false }
        )
    }
    if (pickingTarget) {
        TranslationLanguagePickerDialog(
            title = "Select Target Language",
            selectedCode = targetCode,
            options = effectiveList,
            onSelect = {
                onSelectTarget(it.code)
                pickingTarget = false
            },
            onDismiss = { pickingTarget = false }
        )
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
                .testTag("source_language_selector")
                .clickable { pickingSource = true }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("From", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text(
                    text = TranslationDomainHelpers.languageDisplayLabel(sourceCode, effectiveList),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }

        IconButton(
            onClick = onSwap,
            modifier = Modifier
                .size(48.dp)
                .testTag("swap_languages_btn")
        ) {
            Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap languages")
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
                .testTag("target_language_selector")
                .clickable { pickingTarget = true }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("To", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text(
                    text = TranslationDomainHelpers.languageDisplayLabel(targetCode, effectiveList),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TranslationLanguagePickerDialog(
    title: String,
    selectedCode: String,
    options: List<TranslationLanguageOption>,
    onSelect: (TranslationLanguageOption) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        if (query.isBlank()) options
        else options.filter {
            com.example.i18n.SearchTextNormalizer.matchesAnyField(
                query,
                it.englishName,
                it.nativeName,
                it.code
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search language") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.code }) { option ->
                        val isSelected = option.code.equals(selectedCode, ignoreCase = true)
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clickable { onSelect(option) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(option.nativeName, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${option.englishName} (${option.code})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun TranslatedOutputCard(
    title: String,
    translatedText: String,
    editable: Boolean,
    onTextChange: (String) -> Unit,
    detectedLanguageLabel: String?,
    providerInfo: String,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onSpeak: (() -> Unit)? = null,
    onSaveVocabulary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    val meta = buildList {
                        add("AI Machine Translation")
                        if (!detectedLanguageLabel.isNullOrBlank()) add("Detected: $detectedLanguageLabel")
                        if (providerInfo.isNotBlank()) add(providerInfo)
                    }.joinToString(" • ")
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }

            if (editable) {
                OutlinedTextField(
                    value = translatedText,
                    onValueChange = onTextChange,
                    label = { Text("Translated Output (Editable for review)") },
                    minLines = 3,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translated_output_editable")
                )
            } else {
                Text(
                    text = translatedText,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("translated_output_text")
                )
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = { onCopy(translatedText) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Copy") },
                    modifier = Modifier.testTag("copy_translation_chip")
                )
                AssistChip(
                    onClick = { onShare(translatedText) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Share") }
                )
                if (onSpeak != null) {
                    AssistChip(
                        onClick = onSpeak,
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Listen") }
                    )
                }
                if (onSaveVocabulary != null) {
                    AssistChip(
                        onClick = onSaveVocabulary,
                        leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Save Phrase") }
                    )
                }
            }
        }
    }
}
