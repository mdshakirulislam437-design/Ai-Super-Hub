package com.example.ui.screens.translation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TranslationStudioStrings
import com.example.translation.ExportedTranslationFileResult
import com.example.translation.TranslationExportFormat
import com.example.viewmodel.TranslationStudioUiState

@Composable
fun DocumentTranslationScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onPickDocument: () -> Unit,
    onSourceChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSwap: () -> Unit,
    onTranslateDocument: () -> Unit,
    onExport: (TranslationExportFormat) -> Unit,
    onShareExportedFile: (ExportedTranslationFileResult) -> Unit,
    onCopy: (String) -> Unit,
    onShareText: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TranslationStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError
            )
        }
        item {
            TranslationLanguageBar(
                sourceCode = state.sourceLanguage,
                targetCode = state.targetLanguage,
                allowAutoSource = true,
                supportedLanguages = state.capabilities.supportedLanguages,
                onSelectSource = onSourceChange,
                onSelectTarget = onTargetChange,
                onSwap = onSwap
            )
        }
        item {
            OutlinedButton(
                onClick = onPickDocument,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tr_upload_doc_btn")
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.uploadDocumentAction)
            }
        }
        val draft = state.docDraft
        if (draft != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (draft.isReadable) cs.surfaceContainerLow else cs.errorContainer
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(draft.fileName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${draft.mimeType} • ${draft.sizeBytes / 1024} KB • ${draft.extractedText.length} readable chars",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (draft.extractionNote.isNotBlank()) {
                            Text(draft.extractionNote, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = onTranslateDocument,
                    enabled = !state.isBusy && draft.isReadable,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tr_translate_doc_btn")
                ) {
                    Text(if (state.isBusy) strings.translatingLabel else "Translate Document")
                }
            }
        }

        val res = state.docResult
        if (res != null) {
            item {
                Surface(
                    color = cs.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = cs.onTertiaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(res.layoutPreservationWarning, style = MaterialTheme.typography.bodySmall, color = cs.onTertiaryContainer)
                    }
                }
            }
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 700.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Original Text", style = MaterialTheme.typography.titleSmall)
                                    Text(res.originalExtractedText.take(4000), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            TranslatedOutputCard(
                                title = "Translated Document",
                                translatedText = res.translatedText,
                                editable = false,
                                onTextChange = {},
                                detectedLanguageLabel = res.detectedSourceLanguageName,
                                providerInfo = res.provider,
                                onCopy = onCopy,
                                onShare = onShareText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        TranslatedOutputCard(
                            title = "Translated Document (${res.fileName})",
                            translatedText = res.translatedText,
                            editable = false,
                            onTextChange = {},
                            detectedLanguageLabel = res.detectedSourceLanguageName,
                            providerInfo = res.provider,
                            onCopy = onCopy,
                            onShare = onShareText
                        )
                    }
                }
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Download & Share Translated File", style = MaterialTheme.typography.titleSmall)
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TranslationExportFormat.entries.forEach { fmt ->
                                AssistChip(
                                    onClick = { onExport(fmt) },
                                    leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Export ${fmt.label}") }
                                )
                            }
                        }
                        val exported = state.lastExportedFile
                        if (exported != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Saved: ${exported.fileName} (${exported.byteCount} bytes)",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(onClick = { onShareExportedFile(exported) }) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.shareAction)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageTranslationScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onPickImage: () -> Unit,
    onSourceChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSwap: () -> Unit,
    onTranslateImage: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onSpeak: (String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TranslationStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError
            )
        }
        if (!state.capabilities.ocrAvailable) {
            item {
                Surface(
                    color = cs.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ocr_unavailable_banner")
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.ocrUnavailableBadge, style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer)
                    }
                }
            }
        }
        item {
            TranslationLanguageBar(
                sourceCode = state.sourceLanguage,
                targetCode = state.targetLanguage,
                allowAutoSource = true,
                supportedLanguages = state.capabilities.supportedLanguages,
                onSelectSource = onSourceChange,
                onSelectTarget = onTargetChange,
                onSwap = onSwap
            )
        }
        item {
            OutlinedButton(
                onClick = onPickImage,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tr_pick_image_btn")
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.uploadImageAction)
            }
        }
        val draft = state.imageDraft
        if (draft != null) {
            item {
                Surface(color = cs.surfaceContainerLow, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(draft.fileName, style = MaterialTheme.typography.titleSmall)
                        Text("${draft.mimeType} • ${draft.sizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            item {
                if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = onTranslateImage,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tr_translate_image_btn")
                ) {
                    Text(if (state.isBusy) "Running OCR & Translation..." else "Recognize Text & Translate")
                }
            }
        }

        val res = state.imageResult
        if (res != null) {
            if (!res.hasVisibleText) {
                item {
                    Surface(color = cs.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(res.disclaimer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Recognized Image Text (OCR • ${res.ocrProvider})", style = MaterialTheme.typography.titleSmall)
                            Text(res.recognizedText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item {
                    TranslatedOutputCard(
                        title = "Translated Image Text",
                        translatedText = res.translatedText,
                        editable = false,
                        onTextChange = {},
                        detectedLanguageLabel = res.detectedSourceLanguageName,
                        providerInfo = res.translationProvider,
                        onCopy = onCopy,
                        onShare = onShare,
                        onSpeak = { onSpeak(res.translatedText, res.targetLanguage) }
                    )
                }
            }
        }
    }
}
