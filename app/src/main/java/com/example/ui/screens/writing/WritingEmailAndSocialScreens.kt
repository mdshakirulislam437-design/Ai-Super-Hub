package com.example.ui.screens.writing

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.viewmodel.WritingStudioUiState
import com.example.writing.SocialPlatform
import com.example.writing.WritingEmailAction
import com.example.writing.WritingEmailCategory
import com.example.writing.WritingGenerationUiResult
import com.example.writing.WritingSocialAction

@Composable
fun WritingEmailScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (WritingEmailCategory, WritingEmailAction, String, String, String, String, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var category by rememberSaveable { mutableStateOf(WritingEmailCategory.PROFESSIONAL) }
    var action by rememberSaveable { mutableStateOf(WritingEmailAction.DRAFT_EMAIL) }
    var recipient by rememberSaveable { mutableStateOf("") }
    var subject by rememberSaveable { mutableStateOf("") }
    var goalOrContext by rememberSaveable { mutableStateOf("") }
    var existingEmail by rememberSaveable { mutableStateOf("") }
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
                    title = "AI Email Writer",
                    subtitle = "Professional, business, formal, friendly, follow-up, request & response emails",
                    onBack = onBack
                )
            }
            item { WritingErrorBanner(uiState.errorMessage, onDismissError) }
            item {
                Text("Email Style", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingEmailCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
            item {
                Text("Action", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingEmailAction.entries.forEach { act ->
                        FilterChip(
                            selected = action == act,
                            onClick = { action = act },
                            label = { Text(act.label) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = recipient,
                    onValueChange = { recipient = it },
                    label = { Text("Recipient (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject Line Hint (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = goalOrContext,
                    onValueChange = { goalOrContext = it },
                    label = { Text("Email Purpose / Key Points") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("email_goal_input")
                )
            }
            item {
                OutlinedTextField(
                    value = existingEmail,
                    onValueChange = { existingEmail = it },
                    label = { Text("Existing Email to Shorten / Improve / Reply To (Optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
                    onClick = { onGenerate(category, action, recipient, subject, goalOrContext, existingEmail, tone) },
                    enabled = !uiState.isGenerating && (goalOrContext.isNotBlank() || existingEmail.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("email_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Writing Email..." else "Generate Email")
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
fun WritingSocialScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (SocialPlatform, WritingSocialAction, String, String, String, Int, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var platform by rememberSaveable { mutableStateOf(SocialPlatform.INSTAGRAM) }
    var action by rememberSaveable { mutableStateOf(WritingSocialAction.CAPTION) }
    var topic by rememberSaveable { mutableStateOf("") }
    var cta by rememberSaveable { mutableStateOf("") }
    var existingText by rememberSaveable { mutableStateOf("") }
    var variationCount by rememberSaveable { mutableIntStateOf(3) }
    var tone by rememberSaveable { mutableStateOf("Friendly") }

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
                    title = "Social Media Writer",
                    subtitle = "Facebook, Instagram, YouTube, LinkedIn, X & TikTok captions, hashtags & variations",
                    onBack = onBack
                )
            }
            item { WritingErrorBanner(uiState.errorMessage, onDismissError) }
            item {
                Text("Platform", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    SocialPlatform.entries.forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("social_platform_${p.wireId}")
                        )
                    }
                }
            }
            item {
                Text("Content Format", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingSocialAction.entries.forEach { act ->
                        FilterChip(
                            selected = action == act,
                            onClick = { action = act },
                            label = { Text(act.label) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic / Announcement") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("social_topic_input")
                )
            }
            item {
                OutlinedTextField(
                    value = cta,
                    onValueChange = { cta = it },
                    label = { Text("Call to Action (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Variations:", style = MaterialTheme.typography.labelLarge)
                    listOf(1, 3, 5).forEach { count ->
                        FilterChip(
                            selected = variationCount == count,
                            onClick = { variationCount = count },
                            label = { Text("$count") }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = existingText,
                    onValueChange = { existingText = it },
                    label = { Text("Existing Draft to Remix (Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
                    onClick = { onGenerate(platform, action, topic, cta, existingText, variationCount, tone) },
                    enabled = !uiState.isGenerating && topic.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("social_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Writing Post..." else "Generate Social Copy")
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
