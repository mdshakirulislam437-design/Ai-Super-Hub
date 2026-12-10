package com.example.ui.screens.productivity

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.productivity.PlannerCategory
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivityTask
import com.example.productivity.TaskPriority
import com.example.productivity.TaskStatus
import com.example.viewmodel.ProductivityStudioUiState

@Composable
fun ProductivityTasksScreen(
    uiState: ProductivityStudioUiState,
    onSearchChange: (String) -> Unit,
    onFilterStatus: (TaskStatus?) -> Unit,
    onFilterPriority: (TaskPriority?) -> Unit,
    onSaveTask: (
        existingId: String?,
        title: String,
        description: String,
        priority: TaskPriority,
        dueDate: String,
        category: PlannerCategory,
        labels: List<String>
    ) -> Boolean,
    onToggleComplete: (String) -> Unit,
    onCycleStatus: (String, TaskStatus) -> Unit,
    onAddSubtask: (String, String) -> Unit,
    onToggleSubtask: (String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ProductivityTask?>(null) }
    var subtaskDialogTask by remember { mutableStateOf<ProductivityTask?>(null) }

    val filteredTasks = remember(
        uiState.tasks,
        uiState.taskSearchQuery,
        uiState.taskFilterStatus,
        uiState.taskFilterPriority,
        uiState.taskFilterCategory
    ) {
        val q = uiState.taskSearchQuery.trim().lowercase()
        uiState.tasks.filter { task ->
            val matchQ = q.isBlank() ||
                task.title.lowercase().contains(q) ||
                task.description.lowercase().contains(q) ||
                task.labels.any { it.lowercase().contains(q) }
            val matchStatus = uiState.taskFilterStatus == null || task.status == uiState.taskFilterStatus.wireValue
            val matchPriority = uiState.taskFilterPriority == null || task.priority == uiState.taskFilterPriority.wireValue
            val matchCategory = uiState.taskFilterCategory == null || task.category == uiState.taskFilterCategory.wireValue
            matchQ && matchStatus && matchPriority && matchCategory
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("productivity_tasks_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = uiState.taskSearchQuery,
                    onValueChange = onSearchChange,
                    label = { Text("Search tasks") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("task_search_input")
                )
                Button(
                    onClick = {
                        editingTask = null
                        showTaskDialog = true
                    },
                    modifier = Modifier.testTag("add_task_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New Task")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = uiState.taskFilterStatus == null,
                    onClick = { onFilterStatus(null) },
                    label = { Text("All") }
                )
                TaskStatus.entries.forEach { st ->
                    FilterChip(
                        selected = uiState.taskFilterStatus == st,
                        onClick = { onFilterStatus(if (uiState.taskFilterStatus == st) null else st) },
                        label = { Text(st.label) }
                    )
                }
                TaskPriority.entries.forEach { pr ->
                    FilterChip(
                        selected = uiState.taskFilterPriority == pr,
                        onClick = { onFilterPriority(if (uiState.taskFilterPriority == pr) null else pr) },
                        label = { Text(pr.label) }
                    )
                }
            }
        }

        if (showTaskDialog) {
            item(key = "inline_task_editor") {
                TaskEditorCard(
                    initial = editingTask,
                    defaultDate = uiState.selectedPlannerDate,
                    onDismiss = { showTaskDialog = false },
                    onSave = { title, desc, priority, dueDate, cat, labels ->
                        val ok = onSaveTask(editingTask?.id, title, desc, priority, dueDate, cat, labels)
                        if (ok) showTaskDialog = false
                    }
                )
            }
        }

        if (filteredTasks.isEmpty()) {
            item {
                ProductivityHonestyBanner(text = "No matching tasks yet. Tap 'New' to add a task.")
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                val isCompleted = task.status == TaskStatus.COMPLETED.wireValue
                val isBlocked = ProductivityDomainHelpers.isTaskBlocked(task, uiState.tasks)
                ElevatedCard(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("task_card_${task.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isCompleted,
                                onCheckedChange = { onToggleComplete(task.id) },
                                modifier = Modifier.testTag("task_checkbox_${task.id}")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (isCompleted) TextDecoration.LineThrough else null
                                    )
                                )
                                Text(
                                    text = "${TaskPriority.fromWire(task.priority).label} · ${PlannerCategory.fromWire(task.category).label}" +
                                        (if (task.dueDate.isNotBlank()) " · Due ${task.dueDate}" else "") +
                                        (if (isBlocked) " · Blocked by dependency" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                editingTask = task
                                showTaskDialog = true
                            }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit task")
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete task")
                            }
                        }

                        if (task.description.isNotBlank()) {
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                            )
                        }

                        if (task.subtasks.isNotEmpty()) {
                            task.subtasks.forEach { sub ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = sub.completed,
                                        onCheckedChange = { onToggleSubtask(task.id, sub.id) }
                                    )
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textDecoration = if (sub.completed) TextDecoration.LineThrough else null
                                        )
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val nextStatus = when (TaskStatus.fromWire(task.status)) {
                                TaskStatus.PENDING -> TaskStatus.IN_PROGRESS
                                TaskStatus.IN_PROGRESS -> TaskStatus.COMPLETED
                                TaskStatus.COMPLETED -> TaskStatus.PENDING
                            }
                            OutlinedButton(onClick = { onCycleStatus(task.id, nextStatus) }) {
                                Text("Move to ${nextStatus.label}")
                            }
                            TextButton(onClick = { subtaskDialogTask = task }) {
                                Text("+ Subtask")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    subtaskDialogTask?.let { target ->
        var subText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { subtaskDialogTask = null },
            title = { Text("Add Subtask to ${target.title}") },
            text = {
                OutlinedTextField(
                    value = subText,
                    onValueChange = { subText = it },
                    label = { Text("Subtask title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (subText.isNotBlank()) {
                        onAddSubtask(target.id, subText)
                        subtaskDialogTask = null
                    }
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { subtaskDialogTask = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TaskEditorCard(
    initial: ProductivityTask?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (String, String, TaskPriority, String, PlannerCategory, List<String>) -> Unit
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var priority by remember(initial?.id) { mutableStateOf(TaskPriority.fromWire(initial?.priority)) }
    var dueDate by remember(initial?.id) { mutableStateOf(initial?.dueDate?.ifBlank { defaultDate } ?: defaultDate) }
    var category by remember(initial?.id) { mutableStateOf(PlannerCategory.fromWire(initial?.category)) }
    var labelsText by remember(initial?.id) { mutableStateOf(initial?.labels?.joinToString(", ").orEmpty()) }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("task_editor_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (initial == null) "Create Task" else "Edit Task",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("task_title_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dueDate,
                onValueChange = { dueDate = it },
                label = { Text("Due Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = labelsText,
                onValueChange = { labelsText = it },
                label = { Text("Labels (comma separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Priority", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskPriority.entries.forEach { pr ->
                    FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(pr.label) })
                }
            }
            Text("Category", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlannerCategory.entries.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        val labels = labelsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onSave(title, description, priority, dueDate, category, labels)
                    },
                    modifier = Modifier.weight(1f).testTag("save_task_dialog_button")
                ) { Text("Save") }
            }
        }
    }
}

@Composable
fun ProductivityDailyPlannerScreen(
    uiState: ProductivityStudioUiState,
    onShiftDate: (Int) -> Unit,
    onScheduleTask: (taskId: String, date: String, start: String, end: String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var schedulingTask by remember { mutableStateOf<ProductivityTask?>(null) }
    val date = uiState.selectedPlannerDate
    val dayTasks = uiState.tasks.filter { it.dueDate == date || (date == ProductivityDomainHelpers.todayDateString() && it.dueDate.isBlank()) }
        .sortedBy { it.plannedBlockStart ?: "99:99" }
    val dayEvents = uiState.events.filter { it.date == date }
    val doneCount = dayTasks.count { it.status == TaskStatus.COMPLETED.wireValue }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_daily_planner_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { onShiftDate(-1) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous day")
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Daily Schedule · $date", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(text = "$doneCount/${dayTasks.size} tasks completed · ${dayEvents.size} events", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { onShiftDate(1) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next day")
                }
            }
        }

        if (dayEvents.isNotEmpty()) {
            item { Text("Calendar Events", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)) }
            items(dayEvents, key = { "ev_${it.id}" }) { ev ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${ev.startTime}–${ev.endTime} · ${ev.title} (${PlannerCategory.fromWire(ev.category).label})",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item { Text("Planned Time Blocks & Tasks", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)) }

        if (dayTasks.isEmpty()) {
            item { ProductivityHonestyBanner(text = "No tasks scheduled for $date. Add a task or reschedule from Weekly Planner.") }
        } else {
            items(dayTasks, key = { it.id }) { task ->
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Checkbox(checked = task.status == TaskStatus.COMPLETED.wireValue, onCheckedChange = { onToggleTaskComplete(task.id) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = task.title, style = MaterialTheme.typography.titleSmall)
                            val block = if (!task.plannedBlockStart.isNullOrBlank()) "${task.plannedBlockStart}–${task.plannedBlockEnd.orEmpty()}" else "Unscheduled block"
                            Text(text = "$block · ${TaskPriority.fromWire(task.priority).label}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { schedulingTask = task }) {
                            Icon(Icons.Outlined.Schedule, contentDescription = "Reschedule time block")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    schedulingTask?.let { task ->
        ScheduleBlockDialog(
            task = task,
            defaultDate = date,
            onDismiss = { schedulingTask = null },
            onSave = { d, start, end ->
                onScheduleTask(task.id, d, start, end)
                schedulingTask = null
            }
        )
    }
}

@Composable
fun ProductivityWeeklyPlannerScreen(
    uiState: ProductivityStudioUiState,
    onSelectDate: (String) -> Unit,
    onScheduleTask: (taskId: String, date: String, start: String, end: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekDates = ProductivityDomainHelpers.weekDates(uiState.selectedPlannerDate)
    var schedulingTask by remember { mutableStateOf<ProductivityTask?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_weekly_planner_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Weekly Schedule (${weekDates.first()} → ${weekDates.last()})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        items(weekDates, key = { it }) { day ->
            val tasksForDay = uiState.tasks.filter { it.dueDate == day }
            val eventsForDay = uiState.events.filter { it.date == day }
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = day,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${tasksForDay.size} tasks · ${eventsForDay.size} events",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { onSelectDate(day) }) { Text("Focus") }
                    }
                    tasksForDay.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "• ${t.title} [${TaskStatus.fromWire(t.status).label}]",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { schedulingTask = t }) { Text("Move") }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    schedulingTask?.let { task ->
        ScheduleBlockDialog(
            task = task,
            defaultDate = uiState.selectedPlannerDate,
            onDismiss = { schedulingTask = null },
            onSave = { d, start, end ->
                onScheduleTask(task.id, d, start, end)
                schedulingTask = null
            }
        )
    }
}

@Composable
private fun ScheduleBlockDialog(
    task: ProductivityTask,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var date by remember { mutableStateOf(task.dueDate.ifBlank { defaultDate }) }
    var start by remember { mutableStateOf(task.plannedBlockStart ?: "09:00") }
    var end by remember { mutableStateOf(task.plannedBlockEnd ?: "10:00") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Time Block · ${task.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start (HH:mm)") }, singleLine = true)
                OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End (HH:mm)") }, singleLine = true)
            }
        },
        confirmButton = { Button(onClick = { onSave(date, start, end) }) { Text("Save Block") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
