package com.example.ui.screens.writing

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.viewmodel.WritingStudioUiState
import com.example.writing.WritingDocumentKind
import com.example.writing.WritingGenerationUiResult
import com.example.writing.WritingLength
import com.example.writing.WritingRewriteAction

@Composable
fun WritingDocumentScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (WritingDocumentKind, String, String, String, WritingLength, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var docType by rememberSaveable { mutableStateOf(WritingDocumentKind.REPORT) }
    var title by rememberSaveable { mutableStateOf("") }
    var promptOrNotes by rememberSaveable { mutableStateOf("") }
    var existingText by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf(WritingLength.MEDIUM) }
    var tone by rememberSaveable { mutableStateOf("Professional") }

    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
        ) {
            item {
                WritingSubHeader(
                    title = "Document Writer",
                    subtitle = "Reports, proposals, business plans, meeting summaries, official letters & applications",
                    onBack = onBack
                )
            }
            item { WritingErrorBanner(uiState.errorMessage, onDismissError) }
            item {
                Text("Document Type", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingDocumentKind.entries.forEach { kind ->
                        FilterChip(
                            selected = docType == kind,
                            onClick = { docType = kind },
                            label = { Text(kind.label) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = promptOrNotes,
                    onValueChange = { promptOrNotes = it },
                    label = { Text("Notes / Requirements / Key Points") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("document_notes_input")
                )
            }
            item {
                OutlinedTextField(
                    value = existingText,
                    onValueChange = { existingText = it },
                    label = { Text("Existing Document Text to Refine (Optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item { WritingLengthChipSelector(length) { length = it } }
            item { WritingToneChipSelector(tone, uiState.capabilities.supportedTones) { tone = it } }
            item {
                WritingLanguageAndAssistBar(
                    targetLanguage = uiState.targetLanguage,
                    translationAssistEnabled = uiState.translationAssistEnabled,
                    translateFromLanguage = uiState.translateFromLanguage,
                    onUpdate = onUpdateLanguage
                )
            }
            item {
                Button(
                    onClick = { onGenerate(docType, title, promptOrNotes, existingText, length, tone) },
                    enabled = !uiState.isGenerating && (promptOrNotes.isNotBlank() || existingText.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("document_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Drafting Document..." else "Generate Document")
                }
            }
            item {
                WritingResultCard(
                    result = uiState.activeResult,
                    isGenerating = uiState.isGenerating,
                    onOpenInEditor = onOpenInEditor,
                    onCopyText = onCopyText
                )
            }
        }
    }
}

@Composable
fun WritingRewriteScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (String, WritingRewriteAction, String, Boolean) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var sourceText by rememberSaveable { mutableStateOf("") }
    var action by rememberSaveable { mutableStateOf(WritingRewriteAction.IMPROVE_CLARITY) }
    var targetTone by rememberSaveable { mutableStateOf("Clear & Informative") }
    var preserveMeaning by rememberSaveable { mutableStateOf(true) }

    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
        ) {
            item {
                WritingSubHeader(
                    title = "Rewrite & Improve",
                    subtitle = "Clarity, grammar, spelling, shorten, expand, tone shift & bullet conversion",
                    onBack = onBack
                )
            }
            item { WritingErrorBanner(uiState.errorMessage, onDismissError) }
            if (uiState.editorContent.isNotBlank()) {
                item {
                    OutlinedButton(
                        onClick = { sourceText = uiState.editorContent },
                        modifier = Modifier.height(48.dp).testTag("rewrite_pull_editor_btn")
                    ) {
                        Text("Load Current Editor Text (${uiState.editorWordCount} words)")
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Text to Rewrite or Improve") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("rewrite_source_input")
                )
            }
            item {
                Text("Transformation Action", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingRewriteAction.entries.forEach { act ->
                        FilterChip(
                            selected = action == act,
                            onClick = { action = act },
                            label = { Text(act.label) }
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Strictly Preserve Original Meaning",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = preserveMeaning, onCheckedChange = { preserveMeaning = it })
                }
            }
            item { WritingToneChipSelector(targetTone, uiState.capabilities.supportedTones) { targetTone = it } }
            item {
                WritingLanguageAndAssistBar(
                    targetLanguage = uiState.targetLanguage,
                    translationAssistEnabled = uiState.translationAssistEnabled,
                    translateFromLanguage = uiState.translateFromLanguage,
                    onUpdate = onUpdateLanguage
                )
            }
            item {
                Button(
                    onClick = { onGenerate(sourceText, action, targetTone, preserveMeaning) },
                    enabled = !uiState.isGenerating && sourceText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("rewrite_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Refining Text..." else "Apply Rewrite")
                }
            }
            item {
                WritingResultCard(
                    result = uiState.activeResult,
                    isGenerating = uiState.isGenerating,
                    onOpenInEditor = onOpenInEditor,
                    onCopyText = onCopyText
                )
            }
        }
    }
}
