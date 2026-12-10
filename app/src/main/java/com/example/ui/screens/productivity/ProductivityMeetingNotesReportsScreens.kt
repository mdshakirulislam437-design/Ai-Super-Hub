package com.example.ui.screens.productivity

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.productivity.ExportedProductivityFile
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivityNote
import com.example.productivity.ProductivityNoteCategory
import com.example.viewmodel.ProductivityStudioUiState

@Composable
fun ProductivityMeetingAssistantScreen(
    uiState: ProductivityStudioUiState,
    onNotesDraftChange: (String) -> Unit,
    onRefreshPermissions: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onTranscribeAudio: () -> Unit,
    onRunAssistant: (mode: String, title: String, date: String, participants: String, text: String) -> Unit,
    onConfirmProposal: () -> Unit,
    onDiscardProposal: () -> Unit,
    onDeleteMeeting: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) onStartRecording()
    }

    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(ProductivityDomainHelpers.todayDateString()) }
    var participants by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("summary_from_text") }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_meetings_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ProductivityHonestyBanner(
                text = uiState.capabilities.honestyNotices.meetingAudioNotice.ifBlank {
                    "Microphone recording requires explicit user trigger, RECORD_AUDIO permission, and displays a visible active indicator."
                },
                isWarning = !uiState.capabilities.sttAvailable
            )
        }

        if (uiState.isRecordingMeetingAudio) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("visible_recording_indicator")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Outlined.Mic, contentDescription = "Recording active", tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Recording in Progress (${uiState.recordingElapsedMs / 1000}s)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onStopRecording,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("stop_meeting_recording_button")
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = "Stop recording")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Meeting Workspace", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Meeting title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = participants, onValueChange = { participants = it }, label = { Text("Participants (comma)") }, singleLine = true, modifier = Modifier.weight(1.4f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "agenda" to "Agenda",
                            "prep_notes" to "Prep Notes",
                            "summary_from_text" to "Summary & Actions",
                            "action_items" to "Action Items"
                        ).forEach { (id, label) ->
                            FilterChip(selected = mode == id, onClick = { mode = id }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = uiState.activeMeetingDraftNotes,
                        onValueChange = onNotesDraftChange,
                        label = { Text("Meeting notes or transcript") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (uiState.isRecordingMeetingAudio) {
                                    onStopRecording()
                                } else if (uiState.hasRecordAudioPermission) {
                                    onStartRecording()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("meeting_record_button")
                        ) {
                            Icon(if (uiState.isRecordingMeetingAudio) Icons.Outlined.Stop else Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.isRecordingMeetingAudio) "Stop Mic" else "Record Audio")
                        }
                        OutlinedButton(
                            onClick = onTranscribeAudio,
                            enabled = uiState.recordedAudioPath.isNotBlank() && !uiState.isLoadingAi,
                            modifier = Modifier.weight(1f)
                        ) { Text("Transcribe Audio") }
                    }
                    Button(
                        onClick = { onRunAssistant(mode, title, date, participants, uiState.activeMeetingDraftNotes) },
                        enabled = !uiState.isLoadingAi,
                        modifier = Modifier.fillMaxWidth().testTag("run_meeting_ai_button")
                    ) {
                        if (uiState.isLoadingAi) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analyzing...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate Meeting Output")
                        }
                    }
                }
            }
        }

        if (!uiState.errorMessage.isNullOrBlank()) {
            item { ProductivityHonestyBanner(text = uiState.errorMessage, isWarning = true) }
        }

        uiState.pendingAiProposal?.let { prop ->
            item { PendingAiProposalCard(proposal = prop, onConfirmApply = onConfirmProposal, onDiscard = onDiscardProposal) }
        }

        item { Text("Meeting History (${uiState.meetings.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)) }
        items(uiState.meetings, key = { it.id }) { m ->
            ElevatedCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.title} · ${m.date}", style = MaterialTheme.typography.titleSmall)
                            if (m.participants.isNotEmpty()) Text("Participants: ${m.participants.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onDeleteMeeting(m.id) }) { Icon(Icons.Outlined.Delete, contentDescription = "Delete meeting") }
                    }
                    if (m.summary.isNotBlank()) Text(m.summary, style = MaterialTheme.typography.bodySmall)
                    if (m.agendaItems.isNotEmpty()) {
                        m.agendaItems.forEach { a -> Text("• Agenda: $a", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun ProductivityNotesScreen(
    uiState: ProductivityStudioUiState,
    onSearchChange: (String) -> Unit,
    onFilterCategory: (ProductivityNoteCategory?) -> Unit,
    onSaveNote: (existingId: String?, title: String, content: String, cat: ProductivityNoteCategory, linkedTaskId: String?) -> Boolean,
    onToggleFavorite: (String) -> Unit,
    onSummarizeNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<ProductivityNote?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }

    val filtered = remember(uiState.notes, uiState.noteSearchQuery, uiState.noteFilterCategory, favoritesOnly) {
        val q = uiState.noteSearchQuery.trim().lowercase()
        uiState.notes.filter { n ->
            val matchQ = q.isBlank() || n.title.lowercase().contains(q) || n.content.lowercase().contains(q)
            val matchCat = uiState.noteFilterCategory == null || n.category == uiState.noteFilterCategory.wireValue
            val matchFav = !favoritesOnly || n.isFavorite
            matchQ && matchCat && matchFav
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_notes_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = uiState.noteSearchQuery,
                    onValueChange = onSearchChange,
                    label = { Text("Search notes & ideas") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { editingNote = null; showDialog = true }, modifier = Modifier.testTag("add_note_button")) {
                    Icon(Icons.Outlined.Add, contentDescription = "New Note")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Note")
                }
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favorites") })
                FilterChip(selected = uiState.noteFilterCategory == null, onClick = { onFilterCategory(null) }, label = { Text("All") })
                ProductivityNoteCategory.entries.forEach { c ->
                    FilterChip(
                        selected = uiState.noteFilterCategory == c,
                        onClick = { onFilterCategory(if (uiState.noteFilterCategory == c) null else c) },
                        label = { Text(c.label) }
                    )
                }
            }
        }

        if (!uiState.errorMessage.isNullOrBlank()) {
            item { ProductivityHonestyBanner(text = uiState.errorMessage, isWarning = true) }
        }

        if (filtered.isEmpty()) {
            item { ProductivityHonestyBanner(text = "No notes saved yet.") }
        } else {
            items(filtered, key = { it.id }) { note ->
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                val linkedTitle = uiState.tasks.firstOrNull { it.id == note.linkedTaskId }?.title
                                Text(
                                    ProductivityNoteCategory.fromWire(note.category).label +
                                        (if (linkedTitle != null) " · Task: $linkedTitle" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(note.id) }) {
                                Icon(if (note.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder, contentDescription = "Toggle favorite")
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete note")
                            }
                        }
                        if (note.content.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(note.content, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!note.aiSummary.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                                Text("AI Summary: ${note.aiSummary}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editingNote = note; showDialog = true }) { Text("Edit") }
                            TextButton(onClick = { onSummarizeNote(note.id) }, enabled = !uiState.isLoadingAi) { Text("AI Summarize") }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showDialog) {
        NoteEditorDialog(
            initial = editingNote,
            availableTasks = uiState.tasks.map { it.id to it.title },
            onDismiss = { showDialog = false },
            onSave = { title, content, cat, linkedId ->
                if (onSaveNote(editingNote?.id, title, content, cat, linkedId)) showDialog = false
            }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    initial: ProductivityNote?,
    availableTasks: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (String, String, ProductivityNoteCategory, String?) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var cat by remember { mutableStateOf(ProductivityNoteCategory.fromWire(initial?.category)) }
    var linkedTaskId by remember { mutableStateOf(initial?.linkedTaskId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Note" else "Edit Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("note_title_input"))
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductivityNoteCategory.entries.forEach { c ->
                        FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.label) })
                    }
                }
                if (availableTasks.isNotEmpty()) {
                    Text("Link to Task (optional)", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = linkedTaskId == null, onClick = { linkedTaskId = null }, label = { Text("None") })
                        availableTasks.take(6).forEach { (id, tTitle) ->
                            FilterChip(selected = linkedTaskId == id, onClick = { linkedTaskId = id }, label = { Text(tTitle.take(18)) })
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(title, content, cat, linkedTaskId) }, modifier = Modifier.testTag("save_note_button")) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ProductivityReportsScreen(
    uiState: ProductivityStudioUiState,
    onExportReport: (format: String, onDone: (Result<ExportedProductivityFile>) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snap = uiState.reportSnapshot

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_reports_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ProductivityHonestyBanner(
                text = uiState.capabilities.honestyNotices.reportsNotice.ifBlank {
                    "All metrics reflect strictly recorded tasks, goals, projects, events, meetings, and notes."
                }
            )
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Task Completion Overview", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(snap.trendSummary, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { snap.completionRatePercent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Completed: ${snap.tasksCompleted} · In Progress: ${snap.tasksInProgress} · Pending: ${snap.tasksPending} · Overdue: ${snap.overdueTasksCount}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Goals, Projects & Workspace Totals", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text("• Goals: ${snap.goalsTotal} (${snap.goalCheckInsTotal} recorded check-ins, ${snap.activeStreaksCount} active streaks)", style = MaterialTheme.typography.bodySmall)
                    Text("• Projects: ${snap.projectsCompleted} of ${snap.projectsTotal} completed", style = MaterialTheme.typography.bodySmall)
                    Text("• Upcoming Events: ${snap.upcomingEventsCount} · Meetings: ${snap.meetingsCount} · Notes: ${snap.notesCount}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export Productivity Report", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("TXT", "CSV", "DOCX", "PDF").forEach { fmt ->
                            OutlinedButton(
                                onClick = {
                                    onExportReport(fmt) { res ->
                                        res.getOrNull()?.uri?.let { uri ->
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = res.getOrNull()?.mimeType ?: "*/*"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            if (share.resolveActivity(context.packageManager) != null) {
                                                context.startActivity(Intent.createChooser(share, "Share Productivity Report ($fmt)"))
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("export_report_${fmt.lowercase()}")
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(fmt)
                            }
                        }
                    }
                    uiState.lastExportedReport?.let { exported ->
                        Text(
                            text = "Last export verified: ${exported.file.name} (${exported.sizeBytes} bytes)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
