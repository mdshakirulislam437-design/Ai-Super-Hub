package com.example.ui.screens.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.study.StudyDifficulty
import com.example.study.StudyDomainHelpers
import com.example.study.StudyFlashcardDeckItem
import com.example.study.StudyHistoryTab
import com.example.study.StudyMaterialItem
import com.example.study.StudyMaterialType
import com.example.study.StudyPlanItem
import com.example.study.StudyPlanTimeframe
import com.example.study.StudyStudioUiState
import com.example.study.StudySubject

@Composable
fun PracticeCenterScreen(
    uiState: StudyStudioUiState,
    initialTopic: String = "",
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onGeneratePractice: (String, StudyDifficulty, Int) -> Unit,
    onRevealHint: (Int) -> Unit,
    onUpdateAnswer: (Int, String) -> Unit,
    onCheckAnswer: (Int) -> Unit,
    onSelectIndex: (Int) -> Unit,
    onRetryMistake: (String) -> Unit,
    onRemoveMistake: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable(initialTopic) { mutableStateOf(initialTopic) }
    var difficulty by remember { mutableStateOf(uiState.practiceDifficulty) }
    var showMistakesTab by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_practice_screen")
    ) {
        item {
            StudySubHeader(
                title = "Practice Center",
                subtitle = "Step-by-step practice drills, hints, answer checks & mistake review",
                onBack = onBack
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showMistakesTab,
                    onClick = { showMistakesTab = false },
                    label = { Text("Topic Practice") }
                )
                FilterChip(
                    selected = showMistakesTab,
                    onClick = { showMistakesTab = true },
                    label = { Text("Mistakes Review (${uiState.practiceMistakes.size})") }
                )
            }
        }

        if (!showMistakesTab) {
            item { StudySubjectChipSelector(uiState.selectedSubject, onSelectSubject) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudyDifficulty.entries.forEach { d ->
                            FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                        }
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Practice Topic") },
                        placeholder = { Text("e.g., Linear Equations or Active Passive Voice") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_practice_topic_input")
                    )
                    Button(
                        onClick = { onGeneratePractice(topic, difficulty, 4) },
                        enabled = !uiState.isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("study_practice_generate_button")
                    ) {
                        if (uiState.isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Preparing Practice...")
                        } else {
                            Text("Generate Practice Questions")
                        }
                    }
                }
            }

            if (uiState.practiceQuestions.isNotEmpty()) {
                item {
                    val idx = uiState.activePracticeIndex.coerceIn(0, uiState.practiceQuestions.lastIndex)
                    val q = uiState.practiceQuestions[idx]
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Problem ${idx + 1} of ${uiState.practiceQuestions.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = q.prompt, style = MaterialTheme.typography.titleSmall)
                            if (q.hintRevealed && q.hint.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Hint: ${q.hint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = q.userAnswer,
                                onValueChange = { onUpdateAnswer(idx, it) },
                                label = { Text("Your solution / answer") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("study_practice_answer_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onRevealHint(idx) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Hint")
                                }
                                Button(
                                    onClick = { onCheckAnswer(idx) },
                                    enabled = !uiState.isGenerating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("study_practice_check_button")
                                ) {
                                    Text("Check Answer (AI)")
                                }
                            }
                            if (q.checkedCorrect != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (q.checkedCorrect) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = if (q.checkedCorrect) "Correct Answer!" else "Needs Review",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(q.feedback, style = MaterialTheme.typography.bodySmall)
                                        if (q.keyMistake.isNotBlank()) {
                                            Text("Key Point: ${q.keyMistake}", style = MaterialTheme.typography.labelSmall)
                                        }
                                        StudyBulletSection("Step-by-Step Explanation", q.checkedSteps, numbered = true)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { onSelectIndex(idx - 1) }, enabled = idx > 0) { Text("Previous") }
                                OutlinedButton(
                                    onClick = { onSelectIndex(idx + 1) },
                                    enabled = idx < uiState.practiceQuestions.lastIndex
                                ) { Text("Next") }
                            }
                        }
                    }
                }
            }
            item {
                val checked = uiState.practiceQuestions.count { it.checkedCorrect != null }
                val correct = uiState.practiceQuestions.count { it.checkedCorrect == true }
                StudyHonestyCard(
                    text = "Recorded activity: $correct/$checked practice checks correct · ${uiState.quizAttempts.size} quizzes saved. ${uiState.capabilities.progressDisclaimer}"
                )
            }
        } else {
            if (uiState.practiceMistakes.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No practice mistakes recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.practiceMistakes, key = { it.id }) { mistake ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "${StudySubject.fromWire(mistake.subjectId).displayName} · ${mistake.topic}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(mistake.prompt, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            Text("Last answer: ${mistake.lastUserAnswer}", style = MaterialTheme.typography.bodySmall)
                            if (mistake.keyMistake.isNotBlank()) {
                                Text("Mistake: ${mistake.keyMistake}", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    showMistakesTab = false
                                    onRetryMistake(mistake.id)
                                }) { Text("Retry") }
                                OutlinedButton(onClick = { onRemoveMistake(mistake.id) }) { Text("Dismiss") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudyPlannerScreen(
    uiState: StudyStudioUiState,
    onBack: () -> Unit,
    onSetTimeframeFilter: (StudyPlanTimeframe?) -> Unit,
    onSavePlan: (
        planId: String?,
        goalTitle: String,
        subject: StudySubject,
        timeframe: StudyPlanTimeframe,
        targetDate: String,
        notes: String,
        taskLines: List<String>
    ) -> Unit,
    onToggleTask: (planId: String, taskId: String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<StudyPlanItem?>(null) }
    var goalTitle by remember { mutableStateOf("") }
    var planSubject by remember { mutableStateOf(uiState.selectedSubject) }
    var planTimeframe by remember { mutableStateOf(StudyPlanTimeframe.DAILY) }
    var targetDate by remember { mutableStateOf(StudyDomainHelpers.defaultDateString(0)) }
    var notes by remember { mutableStateOf("") }
    var tasksMultiline by remember { mutableStateOf("") }

    fun openEditor(existing: StudyPlanItem?) {
        editingPlan = existing
        goalTitle = existing?.goalTitle ?: ""
        planSubject = existing?.let { StudySubject.fromWire(it.subjectId) } ?: uiState.selectedSubject
        planTimeframe = StudyPlanTimeframe.fromWire(existing?.timeframe)
        targetDate = existing?.targetDate ?: StudyDomainHelpers.defaultDateString(0)
        notes = existing?.notes ?: ""
        tasksMultiline = existing?.tasks?.joinToString("\n") { it.title } ?: ""
        showDialog = true
    }

    val filteredPlans = uiState.studyPlans.filter { plan ->
        uiState.plannerTimeframeFilter == null || plan.timeframe == uiState.plannerTimeframeFilter.wireId
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_planner_screen")
    ) {
        item {
            StudySubHeader(
                title = "Study Planner",
                subtitle = "Organize study goals, daily/weekly tasks & target dates",
                onBack = onBack,
                trailingAction = {
                    IconButton(
                        onClick = { openEditor(null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("study_planner_add_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add study plan")
                    }
                }
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = uiState.plannerTimeframeFilter == null,
                    onClick = { onSetTimeframeFilter(null) },
                    label = { Text("All (${uiState.studyPlans.size})") }
                )
                StudyPlanTimeframe.entries.forEach { tf ->
                    FilterChip(
                        selected = uiState.plannerTimeframeFilter == tf,
                        onClick = { onSetTimeframeFilter(tf) },
                        label = { Text(tf.label) },
                        modifier = Modifier.testTag("study_planner_filter_${tf.wireId}")
                    )
                }
            }
        }
        item {
            Button(
                onClick = { openEditor(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create New Study Goal & Tasks")
            }
        }

        if (filteredPlans.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No study plans yet. Tap 'Create New Study Goal & Tasks' to plan your daily or weekly study schedule.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        items(filteredPlans, key = { it.id }) { plan ->
            val pct = StudyDomainHelpers.planProgressPercent(plan)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.goalTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${StudySubject.fromWire(plan.subjectId).displayName} · ${StudyPlanTimeframe.fromWire(plan.timeframe).label} · Target: ${plan.targetDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { openEditor(plan) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit plan", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeletePlan(plan.id) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete plan", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (plan.notes.isNotBlank()) {
                        Text(text = plan.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    if (plan.tasks.isNotEmpty()) {
                        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Completed ${plan.tasks.count { it.isCompleted }} / ${plan.tasks.size} tasks ($pct%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        plan.tasks.forEach { task ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = task.isCompleted,
                                    onCheckedChange = { onToggleTask(plan.id, task.id) }
                                )
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editingPlan == null) "New Study Goal" else "Edit Study Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = goalTitle,
                        onValueChange = { goalTitle = it },
                        label = { Text("Goal Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_planner_goal_input")
                    )
                    StudySubjectChipSelector(selectedSubject = planSubject, onSelect = { planSubject = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudyPlanTimeframe.entries.forEach { tf ->
                            FilterChip(selected = planTimeframe == tf, onClick = { planTimeframe = tf }, label = { Text(tf.label) })
                        }
                    }
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { targetDate = it },
                        label = { Text("Target Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tasksMultiline,
                        onValueChange = { tasksMultiline = it },
                        label = { Text("Study Tasks (one per line)") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_planner_tasks_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val lines = tasksMultiline.lines().map { it.trim() }.filter { it.isNotBlank() }
                    onSavePlan(editingPlan?.id, goalTitle, planSubject, planTimeframe, targetDate, notes, lines)
                    showDialog = false
                }) { Text("Save Plan") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun LearningHistoryScreen(
    uiState: StudyStudioUiState,
    onBack: () -> Unit,
    onUpdateFilter: (String?, StudyHistoryTab?) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenMaterial: (StudyMaterialItem) -> Unit,
    onDeleteMaterial: (String) -> Unit,
    onOpenDeck: (StudyFlashcardDeckItem) -> Unit,
    onDeleteDeck: (String) -> Unit,
    onDeleteQuizAttempt: (String) -> Unit
) {
    val q = uiState.historySearchQuery.trim()
    val filteredMaterials = uiState.savedMaterials.filter { m ->
        val matchesTab = when (uiState.historyTab) {
            StudyHistoryTab.ALL -> true
            StudyHistoryTab.QUESTIONS -> m.materialType == StudyMaterialType.QUESTION.wireId
            StudyHistoryTab.EXPLANATIONS -> m.materialType == StudyMaterialType.EXPLANATION.wireId
            StudyHistoryTab.NOTES -> m.materialType == StudyMaterialType.NOTES.wireId
            StudyHistoryTab.BOOKMARKS -> m.isBookmarked
            else -> false
        }
        val matchesSearch = q.isBlank() ||
            m.title.contains(q, ignoreCase = true) ||
            m.content.contains(q, ignoreCase = true)
        matchesTab && matchesSearch
    }

    val filteredQuizzes = if (uiState.historyTab == StudyHistoryTab.ALL || uiState.historyTab == StudyHistoryTab.QUIZZES) {
        uiState.quizAttempts.filter { attempt ->
            q.isBlank() || attempt.title.contains(q, ignoreCase = true) || attempt.topic.contains(q, ignoreCase = true)
        }
    } else emptyList()

    val filteredDecks = if (uiState.historyTab == StudyHistoryTab.ALL || uiState.historyTab == StudyHistoryTab.FLASHCARDS) {
        uiState.flashcardDecks.filter { deck ->
            q.isBlank() || deck.title.contains(q, ignoreCase = true) || deck.topic.contains(q, ignoreCase = true)
        }
    } else emptyList()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_history_screen")
    ) {
        item {
            StudySubHeader(
                title = "Learning History",
                subtitle = "Search saved questions, explanations, notes, quizzes & flashcard decks",
                onBack = onBack
            )
        }
        item {
            OutlinedTextField(
                value = uiState.historySearchQuery,
                onValueChange = { onUpdateFilter(it, null) },
                label = { Text("Search learning history") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_history_search")
            )
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                StudyHistoryTab.entries.forEach { tab ->
                    FilterChip(
                        selected = uiState.historyTab == tab,
                        onClick = { onUpdateFilter(null, tab) },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("study_history_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        items(filteredMaterials, key = { it.id }) { mat ->
            Card(
                onClick = { onOpenMaterial(mat) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mat.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = "${StudyMaterialType.fromWire(mat.materialType).label} · ${StudySubject.fromWire(mat.subjectId).displayName} · ${StudyDomainHelpers.formatTimestamp(mat.updatedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onToggleBookmark(mat.id) }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (mat.isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onDeleteMaterial(mat.id) }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete material")
                    }
                }
            }
        }

        items(filteredQuizzes, key = { it.id }) { attempt ->
            val pct = StudyDomainHelpers.calculateAccuracyPercent(attempt.correctCount, attempt.totalQuestions)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quiz: ${attempt.title}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Score: ${attempt.correctCount}/${attempt.totalQuestions} ($pct%) · ${StudySubject.fromWire(attempt.subjectId).displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteQuizAttempt(attempt.id) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete quiz attempt")
                        }
                    }
                    if (attempt.incorrectQuestions.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            "Incorrect answers (${attempt.incorrectQuestions.size}):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        attempt.incorrectQuestions.take(3).forEach { w ->
                            Text("• ${w.prompt} -> Correct: ${w.correctAnswer}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        items(filteredDecks, key = { it.id }) { deck ->
            val (total, learned, _) = StudyDomainHelpers.deckStats(deck)
            Card(
                onClick = { onOpenDeck(deck) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flashcard Deck: ${deck.title}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            "$learned/$total learned · ${StudySubject.fromWire(deck.subjectId).displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteDeck(deck.id) }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete flashcard deck")
                    }
                }
            }
        }
    }
}
