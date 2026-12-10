package com.example.ui.screens.study

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.study.StudyMaterialItem
import com.example.study.StudyStudioSection
import com.example.study.StudyStudioUiState
import com.example.study.StudySubject
import com.example.ui.theme.LocalAppStrings

private data class StudyHomeToolCardSpec(
    val section: StudyStudioSection,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun StudyHomeScreen(
    uiState: StudyStudioUiState,
    onRefreshCapabilities: () -> Unit,
    onOpenSection: (StudyStudioSection) -> Unit,
    onOpenMaterial: (StudyMaterialItem) -> Unit
) {
    val strings = LocalAppStrings.current.studyStudio
    val tools = listOf(
        StudyHomeToolCardSpec(
            section = StudyStudioSection.ASSISTANT,
            title = strings.assistantTitle,
            desc = strings.assistantDesc,
            icon = Icons.Outlined.Psychology,
            testTag = "study_card_assistant"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.SUBJECTS,
            title = strings.subjectsTitle,
            desc = strings.subjectsDesc,
            icon = Icons.Outlined.MenuBook,
            testTag = "study_card_subjects"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.EXPLANATION,
            title = strings.explanationTitle,
            desc = strings.explanationDesc,
            icon = Icons.Outlined.Lightbulb,
            testTag = "study_card_explanation"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.NOTES,
            title = strings.notesTitle,
            desc = strings.notesDesc,
            icon = Icons.Outlined.Description,
            testTag = "study_card_notes"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.QUIZ,
            title = strings.quizTitle,
            desc = strings.quizDesc,
            icon = Icons.Outlined.Quiz,
            testTag = "study_card_quiz"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.FLASHCARDS,
            title = strings.flashcardsTitle,
            desc = strings.flashcardsDesc,
            icon = Icons.Outlined.Style,
            testTag = "study_card_flashcards"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.PRACTICE,
            title = strings.practiceTitle,
            desc = strings.practiceDesc,
            icon = Icons.Outlined.FitnessCenter,
            testTag = "study_card_practice"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.PLANNER,
            title = strings.plannerTitle,
            desc = strings.plannerDesc,
            icon = Icons.Outlined.CalendarToday,
            testTag = "study_card_planner"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.LANGUAGE_LEARNING,
            title = strings.languageTitle,
            desc = strings.languageDesc,
            icon = Icons.Outlined.Translate,
            testTag = "study_card_language"
        ),
        StudyHomeToolCardSpec(
            section = StudyStudioSection.HISTORY,
            title = strings.historyTitle,
            desc = strings.historyDesc,
            icon = Icons.Outlined.History,
            testTag = "study_card_history"
        )
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_home_screen")
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.studioTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.studioSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            StudyCapabilityBanner(
                capabilities = uiState.capabilities,
                isChecking = uiState.isLoadingCapabilities,
                onRefresh = onRefreshCapabilities
            )
        }

        item {
            val totalTasks = uiState.studyPlans.sumOf { it.tasks.size }
            val completedTasks = uiState.studyPlans.sumOf { p -> p.tasks.count { it.isCompleted } }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StudyStatChip("Saved", uiState.savedMaterials.size.toString(), Modifier.weight(1f))
                StudyStatChip("Decks", uiState.flashcardDecks.size.toString(), Modifier.weight(1f))
                StudyStatChip("Quizzes", uiState.quizAttempts.size.toString(), Modifier.weight(1f))
                StudyStatChip("Tasks", "$completedTasks/$totalTasks", Modifier.weight(1f))
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onOpenSection(StudyStudioSection.ASSISTANT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("study_home_ask_btn")
                ) {
                    Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask a Question", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onOpenSection(StudyStudioSection.NOTES) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("study_home_notes_btn")
                ) {
                    Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Study Notes", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 680.dp) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tools.chunked(columns).forEach { rowTools ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowTools.forEach { spec ->
                                Card(
                                    onClick = { onOpenSection(spec.section) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(spec.testTag)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = spec.icon,
                                                    contentDescription = spec.title,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = spec.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = spec.desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowTools.size < columns) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (uiState.savedMaterials.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Recent Saved Learning Materials",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(uiState.savedMaterials.take(4), key = { it.id }) { mat ->
                Card(
                    onClick = { onOpenMaterial(mat) },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mat.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${StudySubject.fromWire(mat.subjectId).displayName} · ${mat.materialType}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            StudyHonestyCard(text = uiState.capabilities.aiStudyDisclaimer)
        }
    }
}

@Composable
private fun StudyStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectExplorerScreen(
    uiState: StudyStudioUiState,
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onLaunchTopic: (StudySubject, String, StudyStudioSection) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var chosenTopic by remember { mutableStateOf("") }
    val filteredSubjects = StudySubject.entries.filter { subj ->
        search.isBlank() ||
            subj.displayName.contains(search, ignoreCase = true) ||
            subj.summary.contains(search, ignoreCase = true) ||
            subj.starterTopics.any { it.contains(search, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_subjects_screen")
    ) {
        item {
            StudySubHeader(
                title = "Subject Explorer",
                subtitle = "12 supported subjects · pick a subject and starter topic to launch any tool",
                onBack = onBack
            )
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search subjects or starter topics") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_subjects_search")
            )
        }
        items(filteredSubjects, key = { it.wireId }) { subject ->
            val isSelected = subject == uiState.selectedSubject
            Card(
                onClick = { onSelectSubject(subject) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_subject_card_${subject.wireId}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = subject.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subject.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subject.starterTopics.forEach { topic ->
                            FilterChip(
                                selected = isSelected && chosenTopic == topic,
                                onClick = {
                                    onSelectSubject(subject)
                                    chosenTopic = topic
                                },
                                label = { Text(topic) }
                            )
                        }
                    }
                    val activeTopic = if (isSelected && chosenTopic.isNotBlank()) {
                        chosenTopic
                    } else {
                        subject.starterTopics.first()
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = { onLaunchTopic(subject, activeTopic, StudyStudioSection.EXPLANATION) }) {
                            Text("Explain")
                        }
                        OutlinedButton(onClick = { onLaunchTopic(subject, activeTopic, StudyStudioSection.NOTES) }) {
                            Text("Notes")
                        }
                        OutlinedButton(onClick = { onLaunchTopic(subject, activeTopic, StudyStudioSection.QUIZ) }) {
                            Text("Quiz")
                        }
                        OutlinedButton(onClick = { onLaunchTopic(subject, activeTopic, StudyStudioSection.FLASHCARDS) }) {
                            Text("Flashcards")
                        }
                        OutlinedButton(onClick = { onLaunchTopic(subject, activeTopic, StudyStudioSection.PRACTICE) }) {
                            Text("Practice")
                        }
                    }
                }
            }
        }
    }
}
