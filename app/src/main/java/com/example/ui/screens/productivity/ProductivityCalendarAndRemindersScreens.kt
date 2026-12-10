package com.example.ui.screens.productivity

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.productivity.CalendarEvent
import com.example.productivity.PlannerCategory
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ReminderTargetType
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.ProductivityStudioUiState

@Composable
fun ProductivityCalendarScreen(
    uiState: ProductivityStudioUiState,
    onViewModeChange: (String) -> Unit,
    onSelectDate: (String) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onSaveEvent: (existingId: String?, title: String, desc: String, date: String, start: String, end: String, cat: PlannerCategory, loc: String) -> Boolean,
    onDeleteEvent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.productivityStudio
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }

    val selectedDate = uiState.selectedCalendarDate
    val monthCells = remember(uiState.calendarYear, uiState.calendarMonth, uiState.events, uiState.tasks) {
        ProductivityDomainHelpers.buildMonthGrid(uiState.calendarYear, uiState.calendarMonth, uiState.events, uiState.tasks)
    }
    val dayEvents = uiState.events.filter { it.date == selectedDate }
    val dayDueTasks = uiState.tasks.filter { it.dueDate == selectedDate }
    val upcomingEvents = uiState.events.filter { it.date >= ProductivityDomainHelpers.todayDateString() }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_calendar_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ProductivityHonestyBanner(
                text = uiState.capabilities.honestyNotices.calendarNotice.ifBlank { strings.localCalendarNotice },
                isWarning = false
            )
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Month", "Week", "Day").forEach { mode ->
                    FilterChip(
                        selected = uiState.calendarViewMode == mode,
                        onClick = { onViewModeChange(mode) },
                        label = { Text(mode) },
                        modifier = Modifier.testTag("calendar_mode_$mode")
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        editingEvent = null
                        showEventDialog = true
                    },
                    modifier = Modifier.testTag("add_calendar_event_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add event")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Event")
                }
            }
        }

        if (uiState.calendarViewMode == "Month") {
            item {
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { onShiftMonth(-1) }) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month")
                            }
                            Text(
                                text = ProductivityDomainHelpers.monthTitle(uiState.calendarYear, uiState.calendarMonth),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onShiftMonth(1) }) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        monthCells.chunked(7).forEach { weekRow ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                weekRow.forEach { cell ->
                                    val isSelected = cell.dateString == selectedDate
                                    val bg = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .clickable { onSelectDate(cell.dateString) }
                                            .padding(vertical = 6.dp)
                                            .testTag("cal_day_${cell.dateString}")
                                    ) {
                                        Text(
                                            text = cell.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (cell.inCurrentMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        )
                                        if (cell.eventCount > 0 || cell.dueTaskCount > 0) {
                                            Text(
                                                text = "${cell.eventCount}e/${cell.dueTaskCount}t",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (uiState.calendarViewMode == "Week") {
            val weekDays = ProductivityDomainHelpers.weekDates(selectedDate)
            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    weekDays.forEach { day ->
                        FilterChip(selected = day == selectedDate, onClick = { onSelectDate(day) }, label = { Text(day.takeLast(5)) })
                    }
                }
            }
        }

        item {
            Text(
                text = "Schedule for $selectedDate (${dayEvents.size} events · ${dayDueTasks.size} due tasks)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        if (dayEvents.isEmpty() && dayDueTasks.isEmpty()) {
            item { ProductivityHonestyBanner(text = "Nothing scheduled on $selectedDate.") }
        } else {
            items(dayEvents, key = { "cal_ev_${it.id}" }) { ev ->
                ElevatedCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "${ev.startTime}–${ev.endTime} · ${ev.title}", style = MaterialTheme.typography.titleSmall)
                            if (ev.location.isNotBlank()) Text(text = ev.location, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { editingEvent = ev; showEventDialog = true }) { Text("Edit") }
                        IconButton(onClick = { onDeleteEvent(ev.id) }) { Icon(Icons.Outlined.Delete, contentDescription = "Delete event") }
                    }
                }
            }
            items(dayDueTasks, key = { "cal_task_${it.id}" }) { t ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Task Due: ${t.title} [${t.priority}]",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Text("Upcoming Events (${upcomingEvents.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
        }
        items(upcomingEvents.take(5), key = { "up_${it.id}" }) { ev ->
            Text(text = "• ${ev.date} ${ev.startTime}: ${ev.title}", style = MaterialTheme.typography.bodySmall)
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showEventDialog) {
        EventEditorDialog(
            initial = editingEvent,
            defaultDate = selectedDate,
            onDismiss = { showEventDialog = false },
            onSave = { title, desc, date, start, end, cat, loc ->
                val ok = onSaveEvent(editingEvent?.id, title, desc, date, start, end, cat, loc)
                if (ok) showEventDialog = false
            }
        )
    }
}

@Composable
private fun EventEditorDialog(
    initial: CalendarEvent?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, PlannerCategory, String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var date by remember { mutableStateOf(initial?.date ?: defaultDate) }
    var start by remember { mutableStateOf(initial?.startTime ?: "10:00") }
    var end by remember { mutableStateOf(initial?.endTime ?: "11:00") }
    var location by remember { mutableStateOf(initial?.location.orEmpty()) }
    var category by remember { mutableStateOf(PlannerCategory.fromWire(initial?.category)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Calendar Event" else "Edit Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("event_title_input"))
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, desc, date, start, end, category, location) },
                modifier = Modifier.testTag("save_event_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ProductivityRemindersScreen(
    uiState: ProductivityStudioUiState,
    onRefreshPermissions: () -> Unit,
    onCreateReminder: (title: String, message: String, delayMinutes: Int, targetType: ReminderTargetType, targetId: String?) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onTriggerNow: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.productivityStudio
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> onRefreshPermissions() }

    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(15) }
    var targetType by remember { mutableStateOf(ReminderTargetType.CUSTOM) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("productivity_reminders_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (!uiState.notificationPermissionGranted) {
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        ProductivityHonestyBanner(text = strings.permissionRequiredNotice, isWarning = true)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onRefreshPermissions()
                                }
                            },
                            modifier = Modifier.testTag("request_notification_permission_button")
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grant Notification Permission")
                        }
                    }
                }
            } else {
                ProductivityHonestyBanner(text = "Notification permission is granted. Reminders dispatch through Android AlarmManager & NotificationManager.")
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Schedule Smart Reminder", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reminder title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reminder_title_input")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(0 to "Now", 15 to "15m", 60 to "1h", 240 to "4h", 1440 to "1d").forEach { (mins, label) ->
                            FilterChip(selected = delayMinutes == mins, onClick = { delayMinutes = mins }, label = { Text(label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ReminderTargetType.entries.forEach { t ->
                            FilterChip(selected = targetType == t, onClick = { targetType = t }, label = { Text(t.wireValue.uppercase()) })
                        }
                    }
                    Button(
                        onClick = {
                            onCreateReminder(title, message, delayMinutes, targetType, null)
                            title = ""
                            message = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("create_reminder_button")
                    ) { Text("Save & Schedule Reminder") }
                }
            }
        }

        item { Text("Scheduled Reminders (${uiState.reminders.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)) }

        items(uiState.reminders, key = { it.id }) { rem ->
            ElevatedCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = rem.title, style = MaterialTheme.typography.titleSmall)
                        Text(text = "Status: ${rem.status} · ${rem.targetType}", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { onTriggerNow(rem.id) }) { Text("Send Now") }
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(checked = rem.enabled, onCheckedChange = { onToggleReminder(rem.id, it) })
                    IconButton(onClick = { onDeleteReminder(rem.id) }) { Icon(Icons.Outlined.Delete, contentDescription = "Delete reminder") }
                }
            }
        }

        item { Text("Notification History (${uiState.notificationHistory.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)) }
        items(uiState.notificationHistory, key = { it.id }) { entry ->
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "[${entry.outcome}] ${entry.title} — ${entry.message}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
