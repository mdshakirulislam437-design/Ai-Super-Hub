package com.example.ui.screens.translation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TranslationStudioStrings
import com.example.translation.TranslationSection
import com.example.translation.TranslationTone
import com.example.viewmodel.TranslationStudioUiState

private data class TranslationModuleTile(
    val section: TranslationSection,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun TranslationStudioHomeScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onOpenSection: (TranslationSection) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tiles = listOf(
        TranslationModuleTile(TranslationSection.TEXT, strings.textTitle, strings.textDesc, Icons.Outlined.Translate, "tr_tile_text"),
        TranslationModuleTile(TranslationSection.DOCUMENT, strings.documentTitle, strings.documentDesc, Icons.Outlined.Description, "tr_tile_doc"),
        TranslationModuleTile(TranslationSection.IMAGE, strings.imageTitle, strings.imageDesc, Icons.Outlined.DocumentScanner, "tr_tile_image"),
        TranslationModuleTile(TranslationSection.VOICE, strings.voiceTitle, strings.voiceDesc, Icons.Outlined.Mic, "tr_tile_voice"),
        TranslationModuleTile(TranslationSection.CONVERSATION, strings.conversationTitle, strings.conversationDesc, Icons.Outlined.Forum, "tr_tile_conv"),
        TranslationModuleTile(TranslationSection.DICTIONARY, strings.dictionaryTitle, strings.dictionaryDesc, Icons.Outlined.MenuBook, "tr_tile_dict"),
        TranslationModuleTile(TranslationSection.HISTORY, strings.historyTitle, strings.historyDesc, Icons.Outlined.History, "tr_tile_history")
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = cs.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(strings.studioTitle, style = MaterialTheme.typography.titleLarge, color = cs.onPrimaryContainer)
                            Text(strings.studioSubtitle, style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenSection(TranslationSection.TEXT) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tr_home_open_text_btn")
                        ) { Text(strings.textTitle) }
                        OutlinedButton(
                            onClick = { onOpenSection(TranslationSection.CONVERSATION) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(strings.conversationTitle) }
                    }
                }
            }
        }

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
            Text(
                text = if (state.capabilities.supportedLanguages.isNotEmpty())
                    "Verified Supported Languages: ${state.capabilities.supportedLanguages.size}"
                else
                    "Translation Studio Modules",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 700.dp) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tiles.chunked(columns).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { tile ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 112.dp)
                                        .testTag(tile.tag)
                                        .clickable { onOpenSection(tile.section) }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(tile.icon, contentDescription = tile.title, tint = cs.primary, modifier = Modifier.size(22.dp))
                                        Text(tile.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(tile.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                            }
                            repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextTranslationScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onSourceChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSwap: () -> Unit,
    onToneChange: (TranslationTone) -> Unit,
    onTextInputChange: (String) -> Unit,
    onEditableOutputChange: (String) -> Unit,
    onClearInput: () -> Unit,
    onTranslate: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onSpeak: (String, String) -> Unit,
    onSaveVocabulary: (String, String, String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                onDismissError = onClearError,
                onRetry = if (state.textInput.isNotBlank()) onTranslate else null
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
            Text("Tone", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TranslationTone.entries.forEach { tone ->
                    FilterChip(
                        selected = state.selectedTone == tone,
                        onClick = { onToneChange(tone) },
                        label = { Text(tone.label) }
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Source Text (${state.textInput.length}/12000)", style = MaterialTheme.typography.labelMedium)
                    if (state.textInput.isNotBlank()) {
                        TextButton(onClick = onClearInput, modifier = Modifier.testTag("tr_clear_input_btn")) {
                            Text(strings.clearAction)
                        }
                    }
                }
                OutlinedTextField(
                    value = state.textInput,
                    onValueChange = onTextInputChange,
                    placeholder = { Text("Enter text, paragraphs, or lists to translate...") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tr_text_input")
                )
            }
        }
        item {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(state.busyLabel, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = onTranslate,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tr_translate_submit_btn")
            ) {
                Text(if (state.isBusy) strings.translatingLabel else strings.translateAction)
            }
        }
        val res = state.textResult
        if (state.editableTranslatedOutput.isNotBlank() || res != null) {
            item {
                TranslatedOutputCard(
                    title = "Translated Result",
                    translatedText = state.editableTranslatedOutput,
                    editable = true,
                    onTextChange = onEditableOutputChange,
                    detectedLanguageLabel = res?.detectedSourceLanguageName?.takeIf { it.isNotBlank() },
                    providerInfo = res?.let { "${it.provider} • ${it.tone}" }.orEmpty(),
                    onCopy = onCopy,
                    onShare = onShare,
                    onSpeak = { onSpeak(state.editableTranslatedOutput, state.targetLanguage) },
                    onSaveVocabulary = {
                        onSaveVocabulary(
                            state.textInput.take(120),
                            state.editableTranslatedOutput.take(300),
                            res?.detectedSourceLanguage ?: state.sourceLanguage,
                            state.targetLanguage
                        )
                    }
                )
            }
            if (res != null && res.alternatives.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Alternative Phrasings", style = MaterialTheme.typography.titleSmall)
                            res.alternatives.forEach { alt ->
                                Text("• $alt", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if (res != null && res.notes.isNotBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Translation Notes", style = MaterialTheme.typography.titleSmall)
                            Text(res.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
