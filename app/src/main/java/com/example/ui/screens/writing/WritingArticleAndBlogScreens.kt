package com.example.ui.screens.writing

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.example.writing.WritingArticleAction
import com.example.writing.WritingBlogAction
import com.example.writing.WritingGenerationUiResult
import com.example.writing.WritingLength

@Composable
fun WritingArticleScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (String, WritingArticleAction, WritingLength, String, String, String, Boolean, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var action by rememberSaveable { mutableStateOf(WritingArticleAction.COMPLETE_ARTICLE) }
    var length by rememberSaveable { mutableStateOf(WritingLength.MEDIUM) }
    var tone by rememberSaveable { mutableStateOf("Clear & Informative") }
    var audience by rememberSaveable { mutableStateOf("") }
    var keywords by rememberSaveable { mutableStateOf("") }
    var includeHeadings by rememberSaveable { mutableStateOf(true) }
    var existingDraft by rememberSaveable { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            item {
                WritingSubHeader(
                    title = "AI Article Writer",
                    subtitle = "Title generation, outlines, headings, long/short articles & grammar review",
                    onBack = onBack
                )
            }
            item {
                WritingErrorBanner(uiState.errorMessage, onDismissError)
            }
            item {
                Text("Task", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingArticleAction.entries.forEach { item ->
                        FilterChip(
                            selected = action == item,
                            onClick = { action = item },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Article Topic") },
                    placeholder = { Text("e.g., How community solar grids cut clinic electricity outages") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("article_topic_input")
                )
            }
            item {
                OutlinedTextField(
                    value = audience,
                    onValueChange = { audience = it },
                    label = { Text("Target Audience (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Key Points / Keywords (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Include Headings & Subheadings", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeHeadings, onCheckedChange = { includeHeadings = it })
                }
            }
            item {
                WritingLengthChipSelector(length) { length = it }
            }
            item {
                WritingToneChipSelector(tone, uiState.capabilities.supportedTones) { tone = it }
            }
            item {
                WritingLanguageAndAssistBar(
                    targetLanguage = uiState.targetLanguage,
                    translationAssistEnabled = uiState.translationAssistEnabled,
                    translateFromLanguage = uiState.translateFromLanguage,
                    onUpdate = onUpdateLanguage
                )
            }
            item {
                OutlinedTextField(
                    value = existingDraft,
                    onValueChange = { existingDraft = it },
                    label = { Text("Existing Draft to Rewrite / Check Grammar (Optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Button(
                    onClick = { onGenerate(topic, action, length, tone, audience, keywords, includeHeadings, existingDraft) },
                    enabled = !uiState.isGenerating && (topic.isNotBlank() || existingDraft.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("article_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Writing Article..." else "Generate with AI")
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
fun WritingBlogScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (String, WritingBlogAction, WritingLength, String, String, String, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var action by rememberSaveable { mutableStateOf(WritingBlogAction.COMPLETE_BLOG) }
    var length by rememberSaveable { mutableStateOf(WritingLength.MEDIUM) }
    var tone by rememberSaveable { mutableStateOf("Conversational") }
    var audience by rememberSaveable { mutableStateOf("") }
    var keywords by rememberSaveable { mutableStateOf("") }
    var existingDraft by rememberSaveable { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            item {
                WritingSubHeader(
                    title = "AI Blog Writer",
                    subtitle = "Blog titles, outlines, SEO-friendly headings, meta descriptions & keywords",
                    onBack = onBack
                )
            }
            item {
                WritingHonestyCard(uiState.capabilities.seoDisclaimer)
            }
            item {
                WritingErrorBanner(uiState.errorMessage, onDismissError)
            }
            item {
                Text("Blog Task", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingBlogAction.entries.forEach { item ->
                        FilterChip(
                            selected = action == item,
                            onClick = { action = item },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Blog Topic") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("blog_topic_input")
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = audience,
                        onValueChange = { audience = it },
                        label = { Text("Audience (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    OutlinedTextField(
                        value = keywords,
                        onValueChange = { keywords = it },
                        label = { Text("Seed Keywords") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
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
                OutlinedTextField(
                    value = existingDraft,
                    onValueChange = { existingDraft = it },
                    label = { Text("Existing Blog Draft to Edit / Rewrite (Optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Button(
                    onClick = { onGenerate(topic, action, length, tone, audience, keywords, existingDraft) },
                    enabled = !uiState.isGenerating && (topic.isNotBlank() || existingDraft.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("blog_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Writing Blog..." else "Generate Blog")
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
