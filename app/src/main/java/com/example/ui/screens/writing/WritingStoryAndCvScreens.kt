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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.viewmodel.WritingStudioUiState
import com.example.writing.WritingCvTask
import com.example.writing.WritingGenerationUiResult
import com.example.writing.WritingLength
import com.example.writing.WritingStorySubMode

@Composable
fun WritingStoryScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (WritingStorySubMode, String, String, String, String, String, WritingLength, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var subMode by rememberSaveable { mutableStateOf(WritingStorySubMode.SHORT_STORY) }
    var premise by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf("General Fiction") }
    var ageGroup by rememberSaveable { mutableStateOf("") }
    var charactersHint by rememberSaveable { mutableStateOf("") }
    var existingStory by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf(WritingLength.MEDIUM) }
    var tone by rememberSaveable { mutableStateOf("Storytelling") }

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
                    title = "Story & Creative Writer",
                    subtitle = "Short stories, children's stories, dialogue, characters & chapter outlines",
                    onBack = onBack
                )
            }
            item { WritingHonestyCard(uiState.capabilities.storyCopyrightNotice) }
            item { WritingErrorBanner(uiState.errorMessage, onDismissError) }
            item {
                Text("Creative Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingStorySubMode.entries.forEach { m ->
                        FilterChip(
                            selected = subMode == m,
                            onClick = { subMode = m },
                            label = { Text(m.label) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = premise,
                    onValueChange = { premise = it },
                    label = { Text("Story Premise / Scene Idea") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("story_premise_input")
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text("Genre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ageGroup,
                        onValueChange = { ageGroup = it },
                        label = { Text("Age Group (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = charactersHint,
                    onValueChange = { charactersHint = it },
                    label = { Text("Characters / Setting Notes (Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = existingStory,
                    onValueChange = { existingStory = it },
                    label = { Text("Existing Story Draft to Continue (Optional)") },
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
                    onClick = { onGenerate(subMode, premise, genre, ageGroup, charactersHint, existingStory, length, tone) },
                    enabled = !uiState.isGenerating && (premise.isNotBlank() || existingStory.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("story_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Crafting Story..." else "Write Story")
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
fun WritingCvScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onUpdateLanguage: (String, Boolean, String) -> Unit,
    onGenerate: (WritingCvTask, String, String, String, String, String, String, String, String) -> Unit,
    onOpenInEditor: (WritingGenerationUiResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var task by rememberSaveable { mutableStateOf(WritingCvTask.CV_DRAFT) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var targetRole by rememberSaveable { mutableStateOf("") }
    var targetCompany by rememberSaveable { mutableStateOf("") }
    var providedExperience by rememberSaveable { mutableStateOf("") }
    var providedEducation by rememberSaveable { mutableStateOf("") }
    var providedSkills by rememberSaveable { mutableStateOf("") }
    var existingResume by rememberSaveable { mutableStateOf("") }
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
                    title = "CV & Resume Writer",
                    subtitle = "CV creation, resume improvement, skills, work experience, education & cover letters",
                    onBack = onBack
                )
            }
            item { WritingHonestyCard(uiState.capabilities.cvTruthfulnessNotice, isWarning = true) }
            item { WritingErrorBanner(uiState.errorMessage, onDismissError) }
            item {
                Text("CV / Resume Task", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WritingCvTask.entries.forEach { t ->
                        FilterChip(
                            selected = task == t,
                            onClick = { task = t },
                            label = { Text(t.label) }
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Your Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetRole,
                        onValueChange = { targetRole = it },
                        label = { Text("Target Role") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("cv_role_input")
                    )
                }
            }
            if (task == WritingCvTask.COVER_LETTER) {
                item {
                    OutlinedTextField(
                        value = targetCompany,
                        onValueChange = { targetCompany = it },
                        label = { Text("Target Company (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = providedExperience,
                    onValueChange = { providedExperience = it },
                    label = { Text("Your Real Work Experience (Only facts you provide are used)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = providedEducation,
                    onValueChange = { providedEducation = it },
                    label = { Text("Your Education / Degrees (Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = providedSkills,
                    onValueChange = { providedSkills = it },
                    label = { Text("Your Skills (Comma separated, Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = existingResume,
                    onValueChange = { existingResume = it },
                    label = { Text("Existing Resume to Polish / Format (Optional)") },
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
                val hasFact = targetRole.isNotBlank() ||
                    providedExperience.isNotBlank() ||
                    providedEducation.isNotBlank() ||
                    providedSkills.isNotBlank() ||
                    existingResume.isNotBlank()
                Button(
                    onClick = {
                        onGenerate(
                            task,
                            fullName,
                            targetRole,
                            providedExperience,
                            providedEducation,
                            providedSkills,
                            existingResume,
                            targetCompany,
                            tone
                        )
                    },
                    enabled = !uiState.isGenerating && hasFact,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cv_generate_btn")
                ) {
                    Text(if (uiState.isGenerating) "Formatting CV..." else "Generate Truthful CV Draft")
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
