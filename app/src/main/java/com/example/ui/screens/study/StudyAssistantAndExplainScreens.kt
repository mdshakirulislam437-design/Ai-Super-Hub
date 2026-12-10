package com.example.ui.screens.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.study.ExplanationMode
import com.example.study.StudyAssistantMode
import com.example.study.StudyExplanationResult
import com.example.study.StudyStudioUiState
import com.example.study.StudySubject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyAssistantScreen(
    uiState: StudyStudioUiState,
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onAskQuestion: (String, StudyAssistantMode) -> Unit,
    onClearConversation: () -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var question by rememberSaveable { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(uiState.assistantMode) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_assistant_screen")
    ) {
        item {
            StudySubHeader(
                title = "AI Study Assistant",
                subtitle = "Step-by-step help, simple explanations, examples & follow-up questions",
                onBack = onBack,
                trailingAction = {
                    if (uiState.assistantTurns.isNotEmpty()) {
                        IconButton(onClick = onClearConversation, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear conversation")
                        }
                    }
                }
            )
        }

        item {
            StudyErrorBanner(errorMessage = uiState.errorMessage, onDismiss = onDismissError)
        }

        item {
            StudySubjectChipSelector(selectedSubject = uiState.selectedSubject, onSelect = onSelectSubject)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Answer Style", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    StudyAssistantMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("study_assistant_mode_${mode.wireId}")
                        )
                    }
                }
            }
        }

        item {
            StudyLanguagePickerRow(
                label = "Explanation Language",
                selectedCode = uiState.studyLanguageCode,
                onSelectCode = onSelectLanguage
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Ask any educational question") },
                    placeholder = { Text("e.g., How does Newton's second law work with friction?") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_assistant_question_input")
                )
                Button(
                    onClick = {
                        onAskQuestion(question, selectedMode)
                        question = ""
                    },
                    enabled = !uiState.isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("study_assistant_ask_button")
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Thinking with AI Study Assistant...")
                    } else {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ask AI Study Assistant")
                    }
                }
            }
        }

        if (uiState.assistantTurns.isEmpty()) {
            item {
                StudyHonestyCard(text = uiState.capabilities.aiStudyDisclaimer)
            }
        }

        items(uiState.assistantTurns, key = { it.id }) { turn ->
            val isUser = turn.role == "user"
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isUser) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isUser) "Your Question" else turn.title.ifBlank { "AI Study Answer" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isUser) {
                            IconButton(onClick = { onCopyText(turn.text) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy answer", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (!isUser && turn.provider.isNotBlank()) {
                        Text(
                            text = "${turn.provider}/${turn.model}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = turn.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StudyBulletSection("Step-by-Step", turn.steps, numbered = true)
                    StudyBulletSection("Examples", turn.examples)
                    StudyBulletSection("Key Takeaways", turn.keyTakeaways)
                    if (turn.followUpSuggestions.isNotEmpty()) {
                        Text(
                            text = "Suggested Follow-Ups",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            turn.followUpSuggestions.forEach { suggestion ->
                                Surface(
                                    onClick = { onAskQuestion(suggestion, StudyAssistantMode.FOLLOW_UP) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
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
fun ExplanationStudioScreen(
    uiState: StudyStudioUiState,
    initialTopic: String = "",
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onExplain: (topic: String, compareWith: String, mode: ExplanationMode) -> Unit,
    onSendToNotes: (StudyExplanationResult) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable(initialTopic) { mutableStateOf(initialTopic) }
    var compareWith by rememberSaveable { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(ExplanationMode.BEGINNER) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_explanation_screen")
    ) {
        item {
            StudySubHeader(
                title = "Explanation Studio",
                subtitle = "Structured explanations from beginner level to step-by-step & comparisons",
                onBack = onBack
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item { StudySubjectChipSelector(uiState.selectedSubject, onSelectSubject) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Explanation Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ExplanationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("study_explain_mode_${mode.wireId}")
                        )
                    }
                }
            }
        }
        item {
            StudyLanguagePickerRow(
                label = "Explanation Language",
                selectedCode = uiState.studyLanguageCode,
                onSelectCode = onSelectLanguage
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic to explain") },
                    placeholder = { Text("e.g., Mitosis vs Meiosis or Quadratic Formula") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_explain_topic_input")
                )
                if (selectedMode == ExplanationMode.COMPARISON) {
                    OutlinedTextField(
                        value = compareWith,
                        onValueChange = { compareWith = it },
                        label = { Text("Compare with second topic") },
                        placeholder = { Text("e.g., Meiosis") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_explain_compare_input")
                    )
                }
                Button(
                    onClick = { onExplain(topic, compareWith, selectedMode) },
                    enabled = !uiState.isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("study_explain_generate_button")
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Explanation...")
                    } else {
                        Text("Explain Topic")
                    }
                }
            }
        }
        uiState.explanationResult?.let { res ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_explanation_result_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = res.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${res.subject.displayName} · ${res.mode.label} · ${res.provider}/${res.model}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(text = res.explanation, style = MaterialTheme.typography.bodyMedium)
                        StudyBulletSection("Definitions", res.definitions)
                        StudyBulletSection("Important Points", res.importantPoints)
                        StudyBulletSection("Step-by-Step", res.steps, numbered = true)
                        StudyBulletSection("Real-World Examples", res.examples)
                        StudyBulletSection("Comparison", res.comparisonPoints)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onSendToNotes(res) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save as Notes")
                            }
                            OutlinedButton(
                                onClick = { onCopyText(res.explanation) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy")
                            }
                        }
                    }
                }
            }
        }
    }
}
