package com.example.ui.screens.productivity

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.productivity.GoalTimeframe
import com.example.productivity.HabitGoal
import com.example.productivity.PlannerCategory
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivityProject
import com.example.productivity.ProjectStatus
import com.example.productivity.TaskPriority
import com.example.productivity.TaskStatus
import com.example.viewmodel.ProductivityStudioUiState

@Composable
fun ProductivityGoalsAndHabitsScreen(
    uiState: ProductivityStudioUiState,
    onSaveGoal: (existingId: String?, title: String, desc: String, tf: GoalTimeframe, target: Int, cat: PlannerCategory, reminderTime: String?) -> Boolean,
    onToggleCheckIn: (String, String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<HabitGoal?>(null) }
    val today = ProductivityDomainHelpers.todayDateString()

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_goals_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Goals & Habit Tracker", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Streaks and counts are calculated strictly from recorded check-ins.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = { editingGoal = null; showDialog = true },
                    modifier = Modifier.testTag("add_goal_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add goal")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Goal")
                }
            }
        }

        if (uiState.goals.isEmpty()) {
            item { ProductivityHonestyBanner(text = "No goals or habits created yet.") }
        } else {
            items(uiState.goals, key = { it.id }) { goal ->
                val checkedToday = today in goal.completedDates
                val streak = ProductivityDomainHelpers.computeStreakDays(goal.completedDates, today)
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "${GoalTimeframe.fromWire(goal.timeframe).label} · ${goal.completedDates.size} check-ins · $streak-day streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onToggleCheckIn(goal.id, today) },
                                modifier = Modifier.testTag("goal_checkin_${goal.id}")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (checkedToday) "Checked" else "Check In")
                            }
                            IconButton(onClick = { onDeleteGoal(goal.id) }) { Icon(Icons.Outlined.Delete, contentDescription = "Delete goal") }
                        }
                        if (goal.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(goal.description, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { editingGoal = goal; showDialog = true }) { Text("Edit Goal") }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showDialog) {
        GoalEditorDialog(
            initial = editingGoal,
            onDismiss = { showDialog = false },
            onSave = { title, desc, tf, target, cat, rem ->
                if (onSaveGoal(editingGoal?.id, title, desc, tf, target, cat, rem)) showDialog = false
            }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    initial: HabitGoal?,
    onDismiss: () -> Unit,
    onSave: (String, String, GoalTimeframe, Int, PlannerCategory, String?) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var tf by remember { mutableStateOf(GoalTimeframe.fromWire(initial?.timeframe)) }
    var reminder by remember { mutableStateOf(initial?.reminderTime.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Goal / Habit" else "Edit Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("goal_title_input"))
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reminder, onValueChange = { reminder = it }, label = { Text("Reminder time (HH:mm, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalTimeframe.entries.forEach { t ->
                        FilterChip(selected = tf == t, onClick = { tf = t }, label = { Text(t.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, desc, tf, 1, PlannerCategory.HEALTH, reminder.ifBlank { null }) }, modifier = Modifier.testTag("save_goal_button")) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ProductivityProjectsScreen(
    uiState: ProductivityStudioUiState,
    onSelectProject: (String?) -> Unit,
    onSaveProject: (existingId: String?, title: String, desc: String, priority: TaskPriority, deadline: String, status: ProjectStatus) -> String?,
    onDeleteProject: (String) -> Unit,
    onGenerateAiPlan: (String) -> Unit,
    onConfirmProposal: () -> Unit,
    onDiscardProposal: () -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showProjectDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProductivityProject?>(null) }
    val selectedProject = uiState.projects.firstOrNull { it.id == uiState.selectedProjectId } ?: uiState.projects.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_projects_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("AI Project Manager", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                Button(onClick = { editingProject = null; showProjectDialog = true }, modifier = Modifier.testTag("add_project_button")) {
                    Icon(Icons.Outlined.Add, contentDescription = "Create project")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Project")
                }
            }
        }

        uiState.pendingAiProposal?.let { proposal ->
            item {
                PendingAiProposalCard(proposal = proposal, onConfirmApply = onConfirmProposal, onDiscard = onDiscardProposal)
            }
        }

        if (uiState.projects.isEmpty()) {
            item { ProductivityHonestyBanner(text = "Create a project to organize deadlines, dependencies, and AI-assisted milestones.") }
        } else {
            items(uiState.projects, key = { it.id }) { proj ->
                val projTasks = uiState.tasks.filter { it.projectId == proj.id }
                val done = projTasks.count { it.status == TaskStatus.COMPLETED.wireValue }
                val progress = if (projTasks.isEmpty()) 0f else done.toFloat() / projTasks.size.toFloat()
                val isSelected = selectedProject?.id == proj.id

                ElevatedCard(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectProject(proj.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text("${TaskPriority.fromWire(proj.priority).label} · ${ProjectStatus.fromWire(proj.status).label}" + if (proj.deadline.isNotBlank()) " · Due ${proj.deadline}" else "", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onDeleteProject(proj.id) }) { Icon(Icons.Outlined.Delete, contentDescription = "Delete project") }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Text("$done / ${projTasks.size} project tasks completed", style = MaterialTheme.typography.labelSmall)
                        if (isSelected) {
                            Spacer(modifier = Modifier.height(8.dp))
                            if (!proj.aiSummary.isNullOrBlank()) {
                                Text("Summary: ${proj.aiSummary}", style = MaterialTheme.typography.bodySmall)
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onGenerateAiPlan(proj.id) },
                                    enabled = !uiState.isLoadingAi
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generate AI Plan")
                                }
                                OutlinedButton(onClick = { editingProject = proj; showProjectDialog = true }) { Text("Edit") }
                            }
                            projTasks.forEach { t ->
                                val blocked = ProductivityDomainHelpers.isTaskBlocked(t, uiState.tasks)
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                    TextButton(onClick = { onToggleTaskComplete(t.id) }) {
                                        Text(if (t.status == TaskStatus.COMPLETED.wireValue) "[Done]" else "[Open]")
                                    }
                                    Text(
                                        text = t.title + if (blocked) " (Blocked)" else "",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showProjectDialog) {
        ProjectEditorDialog(
            initial = editingProject,
            onDismiss = { showProjectDialog = false },
            onSave = { title, desc, prio, deadline, status ->
                if (onSaveProject(editingProject?.id, title, desc, prio, deadline, status) != null) showProjectDialog = false
            }
        )
    }
}

@Composable
private fun ProjectEditorDialog(
    initial: ProductivityProject?,
    onDismiss: () -> Unit,
    onSave: (String, String, TaskPriority, String, ProjectStatus) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var deadline by remember { mutableStateOf(initial?.deadline.orEmpty()) }
    var prio by remember { mutableStateOf(TaskPriority.fromWire(initial?.priority)) }
    var status by remember { mutableStateOf(ProjectStatus.fromWire(initial?.status)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Project" else "Edit Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("project_title_input"))
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("Deadline (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p -> FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p.label) }) }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectStatus.entries.forEach { s -> FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) }) }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(title, desc, prio, deadline, status) }, modifier = Modifier.testTag("save_project_button")) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
