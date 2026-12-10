package com.example.ui.screens.study

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.UploadFile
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
import com.example.files.AnalyzedFileItem
import com.example.study.LanguageLearningMode
import com.example.study.NotesMode
import com.example.study.StudyDifficulty
import com.example.study.StudyStudioUiState
import com.example.study.StudySubject

@Composable
fun NotesGeneratorScreen(
    uiState: StudyStudioUiState,
    recentAnalyzedFiles: List<AnalyzedFileItem>,
    initialTopic: String = "",
    onBack: () -> Unit,
    onSelectSubject: (StudySubject) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onExtractDocumentUri: (Uri, (String, String) -> Unit) -> Unit,
    onUseAnalyzedFile: (AnalyzedFileItem, (String, String) -> Unit) -> Unit,
    onGenerateNotes: (topic: String, mode: NotesMode, sourceText: String, sourceFileName: String) -> Unit,
    onEditTitle: (String) -> Unit,
    onEditContent: (String) -> Unit,
    onSaveEditedNotes: (Boolean?) -> Unit,
    onSendNotesToFlashcards: () -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var topic by rememberSaveable(initialTopic) { mutableStateOf(initialTopic) }
    var selectedMode by remember { mutableStateOf(NotesMode.TOPIC) }
    var sourceText by rememberSaveable { mutableStateOf("") }
    var sourceFileName by rememberSaveable { mutableStateOf("") }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onExtractDocumentUri(uri) { name, extracted ->
                sourceFileName = name
                sourceText = extracted
                if (topic.isBlank()) topic = name.substringBeforeLast('.')
                selectedMode = NotesMode.FROM_DOCUMENT
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_notes_screen")
    ) {
        item {
            StudySubHeader(
                title = "Notes Generator & Editor",
                subtitle = "Create topic notes, document summaries, key points & revision sheets",
                onBack = onBack
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item { StudySubjectChipSelector(uiState.selectedSubject, onSelectSubject) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Notes Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    NotesMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("study_notes_mode_${mode.wireId}")
                        )
                    }
                }
            }
        }
        item {
            StudyLanguagePickerRow(
                label = "Notes Language",
                selectedCode = uiState.studyLanguageCode,
                onSelectCode = onSelectLanguage
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Study topic or chapter title") },
                    placeholder = { Text("e.g., Chapter 4: Photosynthesis") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_notes_topic_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "text/plain",
                                    "text/markdown",
                                    "text/csv"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("study_notes_upload_doc_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load Supported Document")
                    }
                }

                val readableRecent = recentAnalyzedFiles.filter { it.extractedText.isNotBlank() }
                if (readableRecent.isNotEmpty()) {
                    Text(
                        text = "Or import from File Analysis Studio:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        readableRecent.take(6).forEach { item ->
                            FilterChip(
                                selected = sourceFileName == item.fileName,
                                onClick = {
                                    onUseAnalyzedFile(item) { name, text ->
                                        sourceFileName = name
                                        sourceText = text
                                        selectedMode = NotesMode.FROM_DOCUMENT
                                    }
                                },
                                label = { Text(item.fileName) }
                            )
                        }
                    }
                }

                if (selectedMode == NotesMode.FROM_DOCUMENT || sourceText.isNotBlank()) {
                    OutlinedTextField(
                        value = sourceText,
                        onValueChange = { sourceText = it },
                        label = {
                            Text(
                                if (sourceFileName.isNotBlank()) "Extracted text ($sourceFileName)"
                                else "Paste chapter or document text"
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = { onGenerateNotes(topic, selectedMode, sourceText, sourceFileName) },
                    enabled = !uiState.isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("study_notes_generate_button")
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Study Notes...")
                    } else {
                        Text("Generate Study Notes")
                    }
                }
            }
        }

        item {
            val draft = uiState.notesDraft
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_notes_editor_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Editable Study Notes",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        IconButton(
                            onClick = { onSaveEditedNotes(!draft.isBookmarked) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (draft.isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Bookmark study notes",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = onEditTitle,
                        label = { Text("Notes Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_notes_edit_title")
                    )
                    OutlinedTextField(
                        value = draft.content,
                        onValueChange = onEditContent,
                        label = { Text("Notes Content (edit freely offline or online)") },
                        minLines = 6,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_notes_edit_content")
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onSaveEditedNotes(null) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("study_notes_save_button")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Notes")
                        }
                        OutlinedButton(
                            onClick = { onCopyText(draft.content) },
                            enabled = draft.content.isNotBlank(),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy notes", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy")
                        }
                    }
                    OutlinedButton(
                        onClick = onSendNotesToFlashcards,
                        enabled = draft.content.length >= 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Turn Notes into Flashcards")
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageLearningScreen(
    uiState: StudyStudioUiState,
    onBack: () -> Unit,
    onSelectTargetLanguage: (String) -> Unit,
    onGenerateLesson: (LanguageLearningMode, String, String, String, StudyDifficulty) -> Unit,
    onSpeakPronunciation: (String, String) -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(LanguageLearningMode.VOCABULARY) }
    var targetLanguage by rememberSaveable { mutableStateOf(uiState.studyLanguageCode) }
    var topicOrText by rememberSaveable { mutableStateOf("") }
    var userAttempt by rememberSaveable { mutableStateOf("") }
    var difficulty by remember { mutableStateOf(StudyDifficulty.INTERMEDIATE) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_language_screen")
    ) {
        item {
            StudySubHeader(
                title = "Language Learning Studio",
                subtitle = "Vocabulary, grammar, sentence drills, reading, writing & conversation",
                onBack = onBack
            )
        }
        item { StudyErrorBanner(uiState.errorMessage, onDismissError) }
        item {
            StudyLanguagePickerRow(
                label = "Target Language",
                selectedCode = targetLanguage,
                onSelectCode = {
                    targetLanguage = it
                    onSelectTargetLanguage(it)
                }
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Learning Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    LanguageLearningMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("study_lang_mode_${mode.wireId}")
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyDifficulty.entries.forEach { level ->
                    FilterChip(
                        selected = difficulty == level,
                        onClick = { difficulty = level },
                        label = { Text(level.label) }
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = topicOrText,
                    onValueChange = { topicOrText = it },
                    label = { Text("Topic, phrase, or scenario") },
                    placeholder = { Text("e.g., Daily greetings and polite introductions") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_lang_topic_input")
                )
                if (selectedMode == LanguageLearningMode.WRITING ||
                    selectedMode == LanguageLearningMode.SENTENCE_PRACTICE ||
                    selectedMode == LanguageLearningMode.CONVERSATION
                ) {
                    OutlinedTextField(
                        value = userAttempt,
                        onValueChange = { userAttempt = it },
                        label = { Text("Your practice sentence or reply (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        onGenerateLesson(selectedMode, targetLanguage, topicOrText, userAttempt, difficulty)
                    },
                    enabled = !uiState.isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("study_lang_generate_button")
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preparing Lesson...")
                    } else {
                        Text("Start Language Practice")
                    }
                }
            }
        }
        item {
            StudyHonestyCard(text = uiState.capabilities.pronunciationNotice)
        }
        uiState.languageLesson?.let { lesson ->
            item {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakPronunciation(lesson.lessonText, lesson.targetLanguage) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = "Listen to pronunciation"
                                )
                            }
                        }
                        Text(
                            text = "Target: ${lesson.targetLanguage} · ${lesson.provider}/${lesson.model}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(text = lesson.lessonText, style = MaterialTheme.typography.bodyMedium)

                        if (lesson.vocabularyItems.isNotEmpty()) {
                            Text(
                                text = "Vocabulary",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            lesson.vocabularyItems.forEach { vocab ->
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${vocab.term} (${vocab.pronunciation})",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(text = vocab.meaning, style = MaterialTheme.typography.bodySmall)
                                            if (vocab.exampleSentence.isNotBlank()) {
                                                Text(
                                                    text = vocab.exampleSentence,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (vocab.translatedSentence.isNotBlank()) {
                                                Text(
                                                    text = vocab.translatedSentence,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onSpeakPronunciation(vocab.term, lesson.targetLanguage) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                                contentDescription = "Pronounce ${vocab.term}"
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        StudyBulletSection("Grammar Rules", lesson.grammarRules)
                        StudyBulletSection("Practice Prompts", lesson.practicePrompts, numbered = true)
                        if (lesson.correctedText.isNotBlank()) {
                            Text(
                                text = "Suggested Correction: ${lesson.correctedText}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (lesson.feedback.isNotBlank()) {
                            Text(
                                text = "Feedback: ${lesson.feedback}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { onCopyText(lesson.lessonText) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Lesson")
                        }
                    }
                }
            }
        }
    }
}
