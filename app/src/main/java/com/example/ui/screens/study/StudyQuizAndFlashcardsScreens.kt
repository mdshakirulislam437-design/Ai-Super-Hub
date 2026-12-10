package com.example.ui.screens.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.example.study.FlashcardStatus
import com.example.study.QuizQuestionType
import com.example.study.StudyDifficulty
import com.example.study.StudyDomainHelpers
import com.example.study.StudyStudioUiState
import com.example.study.StudySubject

@Composable
fun QuizGeneratorScreen(
    uiState: StudyStudioUiState,
    initialTopic: String = "",
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onGenerateQuiz: (topic: String, qType: QuizQuestionType, diff: StudyDifficulty, count: Int, notes: String) -> Unit,
    onUpdateAnswer: (Int, String) -> Unit,
    onSubmitQuestion: (Int) -> Unit,
    onSelectQuestionIndex: (Int) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable(initialTopic) { mutableStateOf(initialTopic) }
    var questionType by remember { mutableStateOf(QuizQuestionType.MULTIPLE_CHOICE) }
    var difficulty by remember { mutableStateOf(StudyDifficulty.INTERMEDIATE) }
    var questionCount by remember { mutableIntStateOf(5) }
    var sourceNotes by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_quiz_screen")
    ) {
        item {
            StudySubHeader(
                title = "Quiz Generator",
                subtitle = "MCQ, True/False, Short Answer & Mixed quizzes with instant feedback",
                onBack = onBack
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item { StudySubjectChipSelector(uiState.selectedSubject, onSelectSubject) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Question Type", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    QuizQuestionType.entries.forEach { qType ->
                        FilterChip(
                            selected = questionType == qType,
                            onClick = { questionType = qType },
                            label = { Text(qType.label) },
                            modifier = Modifier.testTag("study_quiz_type_${qType.wireId}")
                        )
                    }
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                StudyDifficulty.entries.forEach { d ->
                    FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                }
                listOf(3, 5, 10, 15).forEach { count ->
                    FilterChip(
                        selected = questionCount == count,
                        onClick = { questionCount = count },
                        label = { Text("$count Qs") }
                    )
                }
            }
        }
        item {
            StudyLanguagePickerRow(
                label = "Quiz Language",
                selectedCode = uiState.studyLanguageCode,
                onSelectCode = onSelectLanguage
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Quiz Topic") },
                    placeholder = { Text("e.g., Newton's Laws or World Capitals") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_quiz_topic_input")
                )
                OutlinedTextField(
                    value = sourceNotes,
                    onValueChange = { sourceNotes = it },
                    label = { Text("Optional study notes to base questions on") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onGenerateQuiz(topic, questionType, difficulty, questionCount, sourceNotes) },
                    enabled = !uiState.isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("study_quiz_generate_button")
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Building Quiz...")
                    } else {
                        Text("Generate Quiz")
                    }
                }
            }
        }

        uiState.activeQuiz?.let { quiz ->
            if (quiz.questions.isNotEmpty()) {
                item {
                    val answeredCount = quiz.questions.count { it.isSubmitted }
                    val progress = answeredCount.toFloat() / quiz.questions.size.toFloat()
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_quiz_runner_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = quiz.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Answered $answeredCount / ${quiz.questions.size} · ${quiz.provider}/${quiz.model}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())

                            val idx = quiz.currentIndex.coerceIn(0, quiz.questions.lastIndex)
                            val q = quiz.questions[idx]

                            Text(
                                text = "Question ${idx + 1} of ${quiz.questions.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = q.prompt,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                            )

                            if (q.options.isNotEmpty() && q.type != QuizQuestionType.SHORT_ANSWER) {
                                q.options.forEach { option ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !q.isSubmitted) { onUpdateAnswer(idx, option) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        RadioButton(
                                            selected = q.userAnswer == option,
                                            onClick = if (!q.isSubmitted) ({ onUpdateAnswer(idx, option) }) else null
                                        )
                                        Text(text = option, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            } else if (q.type == QuizQuestionType.TRUE_FALSE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf("True", "False").forEach { tf ->
                                        FilterChip(
                                            selected = q.userAnswer.equals(tf, ignoreCase = true),
                                            onClick = { if (!q.isSubmitted) onUpdateAnswer(idx, tf) },
                                            label = { Text(tf) }
                                        )
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = q.userAnswer,
                                    onValueChange = { if (!q.isSubmitted) onUpdateAnswer(idx, it) },
                                    label = { Text("Your short answer") },
                                    enabled = !q.isSubmitted,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (!q.isSubmitted) {
                                Button(
                                    onClick = { onSubmitQuestion(idx) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("study_quiz_submit_answer")
                                ) {
                                    Text("Check Answer")
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (q.isCorrect) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = if (q.isCorrect) "Correct!" else "Incorrect — Correct answer: ${q.correctAnswer}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        if (q.explanation.isNotBlank()) {
                                            Text(text = q.explanation, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { onSelectQuestionIndex(idx - 1) },
                                    enabled = idx > 0
                                ) { Text("Previous") }
                                OutlinedButton(
                                    onClick = { onSelectQuestionIndex(idx + 1) },
                                    enabled = idx < quiz.questions.lastIndex
                                ) { Text("Next Question") }
                            }

                            if (quiz.isCompleted) {
                                val correctTotal = quiz.questions.count { it.isCorrect }
                                val pct = StudyDomainHelpers.calculateAccuracyPercent(correctTotal, quiz.questions.size)
                                HorizontalDivider()
                                Text(
                                    text = "Quiz Score: $correctTotal / ${quiz.questions.size} ($pct%)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StudyHonestyCard(text = uiState.capabilities.progressDisclaimer)
                                val incorrectList = quiz.questions.filterNot { it.isCorrect }
                                if (incorrectList.isNotEmpty()) {
                                    Text(
                                        text = "Review Incorrect Answers (${incorrectList.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    incorrectList.forEach { wrong ->
                                        Card(
                                            shape = RoundedCornerShape(10.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Text(wrong.prompt, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("Your answer: ${wrong.userAnswer}", style = MaterialTheme.typography.bodySmall)
                                                Text(
                                                    "Correct answer: ${wrong.correctAnswer}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (wrong.explanation.isNotBlank()) {
                                                    Text(wrong.explanation, style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }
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
fun FlashcardsScreen(
    uiState: StudyStudioUiState,
    initialTopic: String = "",
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onGenerateDeck: (topic: String, count: Int) -> Unit,
    onSelectDeck: (String) -> Unit,
    onFlipCard: () -> Unit,
    onSetCardIndex: (Int, Int) -> Unit,
    onSetFilter: (FlashcardStatus?) -> Unit,
    onMarkCardStatus: (cardId: String, status: FlashcardStatus) -> Unit,
    onAddManualCard: (deckTitle: String, front: String, back: String, hint: String) -> Unit,
    onDeleteDeck: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable(initialTopic) { mutableStateOf(initialTopic) }
    var cardCount by remember { mutableIntStateOf(6) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newFront by remember { mutableStateOf("") }
    var newBack by remember { mutableStateOf("") }
    var newHint by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_flashcards_screen")
    ) {
        item {
            StudySubHeader(
                title = "Flashcards Studio",
                subtitle = "Flip cards, mark Learned vs Revision & save collections",
                onBack = onBack,
                trailingAction = {
                    IconButton(onClick = { showAddDialog = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add manual flashcard")
                    }
                }
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item { StudySubjectChipSelector(uiState.selectedSubject, onSelectSubject) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Flashcard Deck Topic") },
                    placeholder = { Text("e.g., Periodic Table Elements") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_flashcards_topic_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 6, 10, 15).forEach { count ->
                        FilterChip(
                            selected = cardCount == count,
                            onClick = { cardCount = count },
                            label = { Text("$count cards") }
                        )
                    }
                }
                Button(
                    onClick = { onGenerateDeck(topic, cardCount) },
                    enabled = !uiState.isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("study_flashcards_generate_button")
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Flashcards...")
                    } else {
                        Text("Generate Flashcard Deck")
                    }
                }
            }
        }

        if (uiState.flashcardDecks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Saved Flashcard Decks (${uiState.flashcardDecks.size})", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        uiState.flashcardDecks.forEach { deck ->
                            FilterChip(
                                selected = uiState.activeDeck?.id == deck.id,
                                onClick = { onSelectDeck(deck.id) },
                                label = { Text("${deck.title} (${deck.cards.size})") }
                            )
                        }
                    }
                }
            }
        }

        uiState.activeDeck?.let { deck ->
            item {
                val (total, learned, revision) = StudyDomainHelpers.deckStats(deck)
                val visibleCards = if (uiState.flashcardFilterStatus == null) {
                    deck.cards
                } else {
                    deck.cards.filter { it.status == uiState.flashcardFilterStatus.wireId }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${deck.title} · Learned $learned/$total · Revision $revision",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteDeck(deck.id) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete deck")
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = uiState.flashcardFilterStatus == null,
                            onClick = { onSetFilter(null) },
                            label = { Text("All (${deck.cards.size})") }
                        )
                        FlashcardStatus.entries.forEach { status ->
                            FilterChip(
                                selected = uiState.flashcardFilterStatus == status,
                                onClick = { onSetFilter(status) },
                                label = { Text(status.label) }
                            )
                        }
                    }

                    if (visibleCards.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No flashcards match the current filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        val idx = uiState.flashcardIndex.coerceIn(0, visibleCards.lastIndex)
                        val card = visibleCards[idx]
                        Card(
                            onClick = onFlipCard,
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (uiState.isCardFlipped) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("study_flashcard_flip_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (uiState.isCardFlipped) "ANSWER (${idx + 1}/${visibleCards.size})" else "QUESTION (${idx + 1}/${visibleCards.size})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(Icons.Outlined.Flip, contentDescription = "Tap to flip flashcard")
                                }
                                Text(
                                    text = if (uiState.isCardFlipped) card.back else card.front,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!uiState.isCardFlipped && card.hint.isNotBlank()) {
                                    Text(
                                        text = "Hint: ${card.hint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Status: ${FlashcardStatus.fromWire(card.status).label} · Tap card to flip",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onMarkCardStatus(card.id, FlashcardStatus.REVISION) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("study_flashcard_mark_revision")
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Needs Revision")
                            }
                            Button(
                                onClick = { onMarkCardStatus(card.id, FlashcardStatus.LEARNED) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("study_flashcard_mark_learned")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Learned")
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onSetCardIndex(idx - 1, visibleCards.size) },
                                enabled = idx > 0
                            ) { Text("Previous") }
                            OutlinedButton(
                                onClick = { onSetCardIndex(idx + 1, visibleCards.size) },
                                enabled = idx < visibleCards.lastIndex
                            ) { Text("Next") }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newFront,
                        onValueChange = { newFront = it },
                        label = { Text("Front (Question / Term)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBack,
                        onValueChange = { newBack = it },
                        label = { Text("Back (Answer / Definition)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newHint,
                        onValueChange = { newHint = it },
                        label = { Text("Hint (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddManualCard(topic, newFront, newBack, newHint)
                    newFront = ""
                    newBack = ""
                    newHint = ""
                    showAddDialog = false
                }) { Text("Add Card") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
