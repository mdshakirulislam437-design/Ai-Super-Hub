package com.example.viewmodel

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.audio.VoiceRecorderManager
import com.example.audio.VoiceRecorderPhase
import com.example.network.ChatApiFactory
import com.example.network.ProductivityApiFactory
import com.example.network.ProductivityCapabilitiesApiResponse
import com.example.service.AIConfigurationService
import com.example.productivity.CalendarEvent
import com.example.productivity.ExportedProductivityFile
import com.example.productivity.GoalTimeframe
import com.example.productivity.HabitGoal
import com.example.productivity.MeetingActionItem
import com.example.productivity.MeetingRecord
import com.example.productivity.NotificationHistoryEntry
import com.example.productivity.PendingAiProposal
import com.example.productivity.PlannerCategory
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivityNote
import com.example.productivity.ProductivityNoteCategory
import com.example.productivity.ProductivityNotificationManager
import com.example.productivity.ProductivityProject
import com.example.productivity.ProductivityReportExporter
import com.example.productivity.ProductivityReportSnapshot
import com.example.productivity.ProductivityRepository
import com.example.productivity.ProductivitySection
import com.example.productivity.ProductivityService
import com.example.productivity.ProductivityStoreDocument
import com.example.productivity.ProductivitySubtask
import com.example.productivity.ProductivityTask
import com.example.productivity.ProjectStatus
import com.example.productivity.ProposedTaskDraft
import com.example.productivity.ReminderDispatchOutcome
import com.example.productivity.ReminderTargetType
import com.example.productivity.SmartReminder
import com.example.productivity.TaskPriority
import com.example.productivity.TaskStatus
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID

data class ProductivityStudioUiState(
    val userId: String? = null,
    val isBackendConfigured: Boolean = false,
    val appLanguageCode: String = "en",
    val activeSection: ProductivitySection = ProductivitySection.HOME,
    val sectionHistory: List<ProductivitySection> = emptyList(),
    val capabilities: ProductivityCapabilitiesApiResponse = ProductivityCapabilitiesApiResponse(),
    val isLoadingAi: Boolean = false,
    val errorMessage: String? = null,

    // Stored user workspace items
    val tasks: List<ProductivityTask> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val reminders: List<SmartReminder> = emptyList(),
    val notificationHistory: List<NotificationHistoryEntry> = emptyList(),
    val goals: List<HabitGoal> = emptyList(),
    val projects: List<ProductivityProject> = emptyList(),
    val meetings: List<MeetingRecord> = emptyList(),
    val notes: List<ProductivityNote> = emptyList(),

    // Task filters
    val taskSearchQuery: String = "",
    val taskFilterStatus: TaskStatus? = null,
    val taskFilterPriority: TaskPriority? = null,
    val taskFilterCategory: PlannerCategory? = null,

    // AI Assistant state
    val assistantMode: String = "organize_tasks",
    val assistantPrompt: String = "",
    val assistantAnswer: String = "",
    val assistantRecommendations: List<String> = emptyList(),
    val pendingAiProposal: PendingAiProposal? = null,

    // Planner & Calendar state
    val selectedPlannerDate: String = ProductivityDomainHelpers.todayDateString(),
    val calendarViewMode: String = "Month", // Month, Week, Day
    val calendarYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val calendarMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
    val selectedCalendarDate: String = ProductivityDomainHelpers.todayDateString(),

    // Notifications state
    val notificationPermissionGranted: Boolean = false,

    // Project workspace
    val selectedProjectId: String? = null,

    // Meeting recording & assistant
    val hasRecordAudioPermission: Boolean = false,
    val isRecordingMeetingAudio: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordedAudioPath: String = "",
    val activeMeetingDraftNotes: String = "",
    val lastMeetingResult: MeetingRecord? = null,

    // Notes search
    val noteSearchQuery: String = "",
    val noteFilterCategory: ProductivityNoteCategory? = null,

    // Reports & Export
    val reportSnapshot: ProductivityReportSnapshot = ProductivityDomainHelpers.computeReportSnapshot(
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
    ),
    val lastExportedReport: ExportedProductivityFile? = null
)

class ProductivityStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProductivityRepository(application.filesDir, ChatApiFactory.moshi)
    private val notificationManager = ProductivityNotificationManager(application)
    private val recorderManager = VoiceRecorderManager(application)

    private var service: ProductivityService = createDefaultService()
    private var recorderPollingJob: Job? = null

    private val _uiState = MutableStateFlow(
        ProductivityStudioUiState(
            notificationPermissionGranted = notificationManager.hasNotificationPermission(),
            hasRecordAudioPermission = recorderManager.hasRecordPermission()
        )
    )
    val uiState: StateFlow<ProductivityStudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private fun createDefaultService(): ProductivityService {
        val config = AIConfigurationService().currentConfig
        val authProvider = FirebaseBackendAuthProvider()
        val api = ProductivityApiFactory.create(config, authProvider)
        return ProductivityService(api)
    }

    internal fun overrideServiceForTest(customService: ProductivityService) {
        service = customService
    }

    fun onUserAuthenticated(uid: String, isBackendConfigured: Boolean) {
        val prevUid = _uiState.value.userId
        if (prevUid == uid && _uiState.value.isBackendConfigured == isBackendConfigured) return
        val doc = repository.load(uid)
        applyLoadedDocument(uid, isBackendConfigured, doc)
        refreshCapabilities()
        refreshPermissions()
    }

    fun onUserSignedOut() {
        stopRecorderPolling()
        recorderManager.discardCurrent()
        _uiState.value = ProductivityStudioUiState(
            notificationPermissionGranted = notificationManager.hasNotificationPermission(),
            hasRecordAudioPermission = recorderManager.hasRecordPermission()
        )
    }

    fun syncAppLanguage(code: String) {
        _uiState.update { it.copy(appLanguageCode = code) }
    }

    fun refreshPermissions() {
        _uiState.update {
            it.copy(
                notificationPermissionGranted = notificationManager.hasNotificationPermission(),
                hasRecordAudioPermission = recorderManager.hasRecordPermission()
            )
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            val caps = withContext(Dispatchers.IO) { service.fetchCapabilities() }
            _uiState.update { it.copy(capabilities = caps) }
        }
    }

    // Navigation inside 12 screens
    fun openSection(section: ProductivitySection, subModeArg: String? = null) {
        val resolved = if (subModeArg != null) ProductivitySection.fromSubMode(subModeArg) else section
        _uiState.update { state ->
            if (state.activeSection == resolved) {
                state
            } else {
                val updatedHistory = if (resolved == ProductivitySection.HOME) {
                    emptyList()
                } else {
                    (state.sectionHistory + state.activeSection).takeLast(12)
                }
                state.copy(activeSection = resolved, sectionHistory = updatedHistory, errorMessage = null)
            }
        }
    }

    fun navigateBackSection(): Boolean {
        val state = _uiState.value
        if (state.activeSection == ProductivitySection.HOME) return false
        val target = state.sectionHistory.lastOrNull() ?: ProductivitySection.HOME
        val remaining = if (state.sectionHistory.isNotEmpty()) state.sectionHistory.dropLast(1) else emptyList()
        _uiState.update { it.copy(activeSection = target, sectionHistory = remaining, errorMessage = null) }
        return true
    }

    // AI Personal Assistant (NEVER creates or modifies tasks without confirmation)
    fun setAssistantMode(mode: String) = _uiState.update { it.copy(assistantMode = mode) }
    fun setAssistantPrompt(prompt: String) = _uiState.update { it.copy(assistantPrompt = prompt) }

    fun askAiAssistant(promptOverride: String? = null) {
        val state = _uiState.value
        val prompt = (promptOverride ?: state.assistantPrompt).trim()
        if (prompt.isBlank()) {
            emitEvent("Enter a request or question for the AI Personal Assistant.")
            return
        }
        _uiState.update { it.copy(isLoadingAi = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                service.runAssistant(
                    mode = state.assistantMode,
                    prompt = prompt,
                    language = state.appLanguageCode,
                    tasks = state.tasks
                )
            }
            result.fold(
                onSuccess = { res ->
                    val drafts = res.proposedTasks.map { d ->
                        ProposedTaskDraft(
                            title = d.title,
                            description = d.description,
                            priority = TaskPriority.fromWire(d.priority),
                            category = PlannerCategory.fromWire(d.category),
                            dueDate = d.dueDate.ifBlank { state.selectedPlannerDate },
                            plannedBlockStart = d.plannedBlockStart,
                            plannedBlockEnd = d.plannedBlockEnd,
                            subtasks = d.subtasks
                        )
                    }
                    val proposal = if (drafts.isNotEmpty()) {
                        PendingAiProposal(
                            sourceLabel = "AI Personal Assistant",
                            confirmationPrompt = res.confirmationPrompt.ifBlank {
                                "Confirm before applying these ${drafts.size} proposed tasks to your task list."
                            },
                            summaryText = res.answer,
                            recommendations = res.recommendations,
                            proposedTasks = drafts,
                            providerName = res.provider,
                            modelName = res.model
                        )
                    } else null

                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            assistantAnswer = res.answer,
                            assistantRecommendations = res.recommendations,
                            pendingAiProposal = proposal
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            errorMessage = err.localizedMessage ?: "AI Personal Assistant is unavailable."
                        )
                    }
                }
            )
        }
    }

    fun confirmApplyAiProposal() {
        val uid = _uiState.value.userId ?: return
        val proposal = _uiState.value.pendingAiProposal ?: return
        if (proposal.proposedTasks.isEmpty()) {
            _uiState.update { it.copy(pendingAiProposal = null) }
            return
        }
        val now = System.currentTimeMillis()
        val createdTasks = proposal.proposedTasks.map { draft ->
            ProductivityTask(
                id = "task_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                userId = uid,
                title = draft.title,
                description = draft.description,
                priority = draft.priority.wireValue,
                status = TaskStatus.PENDING.wireValue,
                dueDate = draft.dueDate,
                category = draft.category.wireValue,
                projectId = proposal.targetProjectId,
                plannedBlockStart = draft.plannedBlockStart,
                plannedBlockEnd = draft.plannedBlockEnd,
                subtasks = draft.subtasks.mapIndexed { idx, sub ->
                    ProductivitySubtask(id = "sub_${idx}_${now}", title = sub, completed = false)
                },
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
        mutateAndPersist { doc ->
            doc.copy(tasks = createdTasks + doc.tasks)
        }
        _uiState.update { it.copy(pendingAiProposal = null) }
        emitEvent("Applied ${createdTasks.size} confirmed tasks to your workspace.")
    }

    fun discardAiProposal() {
        _uiState.update { it.copy(pendingAiProposal = null) }
        emitEvent("AI proposal discarded without modifying tasks.")
    }

    // Task Manager
    fun setTaskSearchQuery(q: String) = _uiState.update { it.copy(taskSearchQuery = q) }
    fun setTaskFilterStatus(status: TaskStatus?) = _uiState.update { it.copy(taskFilterStatus = status) }
    fun setTaskFilterPriority(priority: TaskPriority?) = _uiState.update { it.copy(taskFilterPriority = priority) }
    fun setTaskFilterCategory(category: PlannerCategory?) = _uiState.update { it.copy(taskFilterCategory = category) }

    fun saveTask(
        existingId: String? = null,
        title: String,
        description: String = "",
        priority: TaskPriority = TaskPriority.MEDIUM,
        dueDate: String = "",
        dueTime: String = "",
        category: PlannerCategory = PlannerCategory.WORK,
        labels: List<String> = emptyList(),
        projectId: String? = null,
        dependsOnTaskIds: List<String> = emptyList(),
        plannedBlockStart: String? = null,
        plannedBlockEnd: String? = null
    ): Boolean {
        val uid = _uiState.value.userId ?: return false
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent("Task title cannot be empty.")
            return false
        }
        val targetId = existingId ?: "task_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        if (dependsOnTaskIds.isNotEmpty() &&
            ProductivityDomainHelpers.hasDependencyCycle(_uiState.value.tasks, targetId, dependsOnTaskIds)
        ) {
            emitEvent("Cannot save dependency: circular or self-dependency detected.")
            return false
        }
        val now = System.currentTimeMillis()
        val prev = _uiState.value.tasks.firstOrNull { it.id == targetId }
        val updatedTask = ProductivityTask(
            id = targetId,
            userId = uid,
            title = cleanTitle,
            description = description.trim(),
            priority = priority.wireValue,
            status = prev?.status ?: TaskStatus.PENDING.wireValue,
            dueDate = dueDate.trim(),
            dueTime = dueTime.trim(),
            category = category.wireValue,
            labels = labels.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            projectId = projectId ?: prev?.projectId,
            dependsOnTaskIds = dependsOnTaskIds.distinct(),
            subtasks = prev?.subtasks ?: emptyList(),
            plannedBlockStart = plannedBlockStart ?: prev?.plannedBlockStart,
            plannedBlockEnd = plannedBlockEnd ?: prev?.plannedBlockEnd,
            reminderAtMillis = prev?.reminderAtMillis,
            createdAtMillis = prev?.createdAtMillis ?: now,
            updatedAtMillis = now,
            completedAtMillis = prev?.completedAtMillis
        )
        mutateAndPersist { doc ->
            val rest = doc.tasks.filterNot { it.id == targetId }
            doc.copy(tasks = listOf(updatedTask) + rest)
        }
        emitEvent(if (existingId != null) "Task updated." else "Task created.")
        return true
    }

    fun setTaskStatus(taskId: String, status: TaskStatus) {
        val now = System.currentTimeMillis()
        mutateAndPersist { doc ->
            val updated = doc.tasks.map { task ->
                if (task.id != taskId) task
                else task.copy(
                    status = status.wireValue,
                    updatedAtMillis = now,
                    completedAtMillis = if (status == TaskStatus.COMPLETED) now else null
                )
            }
            doc.copy(tasks = updated)
        }
    }

    fun toggleTaskComplete(taskId: String) {
        val task = _uiState.value.tasks.firstOrNull { it.id == taskId } ?: return
        val next = if (task.status == TaskStatus.COMPLETED.wireValue) {
            TaskStatus.PENDING
        } else {
            TaskStatus.COMPLETED
        }
        setTaskStatus(taskId, next)
    }

    fun addSubtask(taskId: String, subtaskTitle: String) {
        val clean = subtaskTitle.trim()
        if (clean.isBlank()) return
        val now = System.currentTimeMillis()
        mutateAndPersist { doc ->
            doc.copy(
                tasks = doc.tasks.map { t ->
                    if (t.id != taskId) t
                    else t.copy(
                        subtasks = t.subtasks + ProductivitySubtask(
                            id = "sub_${UUID.randomUUID().toString().replace("-", "").take(8)}",
                            title = clean,
                            completed = false
                        ),
                        updatedAtMillis = now
                    )
                }
            )
        }
    }

    fun toggleSubtask(taskId: String, subtaskId: String) {
        val now = System.currentTimeMillis()
        mutateAndPersist { doc ->
            doc.copy(
                tasks = doc.tasks.map { t ->
                    if (t.id != taskId) t
                    else t.copy(
                        subtasks = t.subtasks.map { s ->
                            if (s.id == subtaskId) s.copy(completed = !s.completed) else s
                        },
                        updatedAtMillis = now
                    )
                }
            )
        }
    }

    fun deleteTask(taskId: String) {
        mutateAndPersist { doc ->
            doc.copy(
                tasks = doc.tasks.filterNot { it.id == taskId }.map { t ->
                    if (taskId in t.dependsOnTaskIds) {
                        t.copy(dependsOnTaskIds = t.dependsOnTaskIds.filterNot { it == taskId })
                    } else t
                }
            )
        }
        emitEvent("Task deleted.")
    }

    // Daily & Weekly Planner
    fun setSelectedPlannerDate(date: String) {
        _uiState.update { it.copy(selectedPlannerDate = date, selectedCalendarDate = date) }
    }

    fun shiftPlannerDate(offsetDays: Int) {
        val next = ProductivityDomainHelpers.offsetDateString(_uiState.value.selectedPlannerDate, offsetDays)
        setSelectedPlannerDate(next)
    }

    fun scheduleTaskTimeBlock(taskId: String, date: String, startTime: String, endTime: String) {
        val now = System.currentTimeMillis()
        mutateAndPersist { doc ->
            doc.copy(
                tasks = doc.tasks.map { task ->
                    if (task.id != taskId) task
                    else task.copy(
                        dueDate = date.trim(),
                        plannedBlockStart = startTime.trim(),
                        plannedBlockEnd = endTime.trim(),
                        updatedAtMillis = now
                    )
                }
            )
        }
        emitEvent("Scheduled task block on $date ($startTime - $endTime).")
    }

    // Calendar Integration (In-App)
    fun setCalendarViewMode(mode: String) = _uiState.update { it.copy(calendarViewMode = mode) }
    fun selectCalendarDate(date: String) = _uiState.update { it.copy(selectedCalendarDate = date, selectedPlannerDate = date) }

    fun shiftCalendarMonth(delta: Int) {
        _uiState.update { state ->
            val cal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, state.calendarYear)
                set(Calendar.MONTH, state.calendarMonth - 1)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, delta)
            }
            state.copy(
                calendarYear = cal.get(Calendar.YEAR),
                calendarMonth = cal.get(Calendar.MONTH) + 1
            )
        }
    }

    fun saveCalendarEvent(
        existingId: String? = null,
        title: String,
        description: String = "",
        date: String,
        startTime: String = "09:00",
        endTime: String = "10:00",
        category: PlannerCategory = PlannerCategory.MEETING,
        location: String = ""
    ): Boolean {
        val uid = _uiState.value.userId ?: return false
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent("Event title cannot be empty.")
            return false
        }
        val targetId = existingId ?: "evt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val prev = _uiState.value.events.firstOrNull { it.id == targetId }
        val event = CalendarEvent(
            id = targetId,
            userId = uid,
            title = cleanTitle,
            description = description.trim(),
            date = date.trim().ifBlank { _uiState.value.selectedCalendarDate },
            startTime = startTime.trim().ifBlank { "09:00" },
            endTime = endTime.trim().ifBlank { "10:00" },
            category = category.wireValue,
            location = location.trim(),
            createdAtMillis = prev?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        mutateAndPersist { doc ->
            val rest = doc.events.filterNot { it.id == targetId }
            doc.copy(events = (listOf(event) + rest).sortedBy { "${it.date}T${it.startTime}" })
        }
        emitEvent(if (existingId != null) "Calendar event updated." else "Calendar event created.")
        return true
    }

    fun deleteCalendarEvent(eventId: String) {
        mutateAndPersist { doc -> doc.copy(events = doc.events.filterNot { it.id == eventId }) }
        emitEvent("Calendar event deleted.")
    }

    // Smart Reminder System
    fun createReminder(
        title: String,
        message: String,
        delayMinutes: Int,
        targetType: ReminderTargetType = ReminderTargetType.CUSTOM,
        targetId: String? = null
    ) {
        val uid = _uiState.value.userId ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent("Reminder title is required.")
            return
        }
        refreshPermissions()
        val now = System.currentTimeMillis()
        val triggerAt = now + (delayMinutes.coerceAtLeast(0) * 60_000L)
        val reminderId = "rem_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val draft = SmartReminder(
            id = reminderId,
            userId = uid,
            title = cleanTitle,
            message = message.trim().ifBlank { "Reminder from AI Super Hub" },
            targetType = targetType.wireValue,
            targetId = targetId,
            triggerAtMillis = triggerAt,
            enabled = true,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        val outcome = notificationManager.scheduleReminder(draft)
        val (status, permGranted, historyOutcome, logMsg) = when (outcome) {
            is ReminderDispatchOutcome.SentNow ->
                Quad("sent", true, "SENT", "Notification delivered immediately.")
            is ReminderDispatchOutcome.Scheduled ->
                Quad("scheduled", true, "SCHEDULED", "Scheduled in ${delayMinutes}m via AlarmManager.")
            is ReminderDispatchOutcome.PermissionRequired ->
                Quad("permission_denied", false, "PERMISSION_DENIED", outcome.reason)
            is ReminderDispatchOutcome.Cancelled ->
                Quad("disabled", true, "DISABLED", outcome.reason)
        }

        val finalReminder = draft.copy(status = status, permissionGrantedAtSchedule = permGranted)
        val logEntry = NotificationHistoryEntry(
            id = "nlog_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            reminderId = reminderId,
            title = cleanTitle,
            message = logMsg,
            outcome = historyOutcome,
            timestampMillis = now
        )
        mutateAndPersist { doc ->
            doc.copy(
                reminders = listOf(finalReminder) + doc.reminders,
                notificationHistory = (listOf(logEntry) + doc.notificationHistory).take(50)
            )
        }
        emitEvent(logMsg)
    }

    fun toggleReminderEnabled(reminderId: String, enabled: Boolean) {
        refreshPermissions()
        val existing = _uiState.value.reminders.firstOrNull { it.id == reminderId } ?: return
        val now = System.currentTimeMillis()
        val outcome = if (enabled) {
            notificationManager.scheduleReminder(existing.copy(enabled = true))
        } else {
            notificationManager.cancelReminder(reminderId)
            ReminderDispatchOutcome.Cancelled("Reminder disabled by user.")
        }
        val nextStatus = when (outcome) {
            is ReminderDispatchOutcome.SentNow -> "sent"
            is ReminderDispatchOutcome.Scheduled -> "scheduled"
            is ReminderDispatchOutcome.PermissionRequired -> "permission_denied"
            is ReminderDispatchOutcome.Cancelled -> "disabled"
        }
        mutateAndPersist { doc ->
            doc.copy(
                reminders = doc.reminders.map {
                    if (it.id == reminderId) it.copy(enabled = enabled, status = nextStatus, updatedAtMillis = now)
                    else it
                }
            )
        }
    }

    fun triggerReminderNow(reminderId: String) {
        refreshPermissions()
        val existing = _uiState.value.reminders.firstOrNull { it.id == reminderId } ?: return
        val now = System.currentTimeMillis()
        val outcome = notificationManager.sendImmediateReminder(existing.id, existing.title, existing.message)
        val (status, histOutcome, msg) = when (outcome) {
            is ReminderDispatchOutcome.SentNow -> Triple("sent", "SENT", "Notification sent now.")
            is ReminderDispatchOutcome.PermissionRequired -> Triple("permission_denied", "PERMISSION_DENIED", outcome.reason)
            else -> Triple("disabled", "DISABLED", "Notification cancelled.")
        }
        val entry = NotificationHistoryEntry(
            id = "nlog_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            reminderId = existing.id,
            title = existing.title,
            message = msg,
            outcome = histOutcome,
            timestampMillis = now
        )
        mutateAndPersist { doc ->
            doc.copy(
                reminders = doc.reminders.map { if (it.id == reminderId) it.copy(status = status, updatedAtMillis = now) else it },
                notificationHistory = (listOf(entry) + doc.notificationHistory).take(50)
            )
        }
        emitEvent(msg)
    }

    fun deleteReminder(reminderId: String) {
        notificationManager.cancelReminder(reminderId)
        mutateAndPersist { doc -> doc.copy(reminders = doc.reminders.filterNot { it.id == reminderId }) }
        emitEvent("Reminder removed.")
    }

    // Goals & Habits
    fun saveGoal(
        existingId: String? = null,
        title: String,
        description: String = "",
        timeframe: GoalTimeframe = GoalTimeframe.DAILY,
        targetPerPeriod: Int = 1,
        category: PlannerCategory = PlannerCategory.HEALTH,
        reminderTime: String? = null
    ): Boolean {
        val uid = _uiState.value.userId ?: return false
        val clean = title.trim()
        if (clean.isBlank()) {
            emitEvent("Goal title cannot be empty.")
            return false
        }
        val targetId = existingId ?: "goal_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val prev = _uiState.value.goals.firstOrNull { it.id == targetId }
        val goal = HabitGoal(
            id = targetId,
            userId = uid,
            title = clean,
            description = description.trim(),
            timeframe = timeframe.wireValue,
            targetPerPeriod = targetPerPeriod.coerceIn(1, 30),
            category = category.wireValue,
            reminderTime = reminderTime?.takeIf { it.isNotBlank() },
            completedDates = prev?.completedDates ?: emptyList(),
            createdAtMillis = prev?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        mutateAndPersist { doc ->
            val rest = doc.goals.filterNot { it.id == targetId }
            doc.copy(goals = listOf(goal) + rest)
        }
        emitEvent(if (existingId != null) "Goal updated." else "Goal added.")
        return true
    }

    fun toggleGoalCheckIn(goalId: String, dateString: String = ProductivityDomainHelpers.todayDateString()) {
        val now = System.currentTimeMillis()
        mutateAndPersist { doc ->
            doc.copy(
                goals = doc.goals.map { g ->
                    if (g.id != goalId) g
                    else {
                        val updatedDates = if (dateString in g.completedDates) {
                            g.completedDates.filterNot { it == dateString }
                        } else {
                            (g.completedDates + dateString).distinct().sorted()
                        }
                        g.copy(completedDates = updatedDates, updatedAtMillis = now)
                    }
                }
            )
        }
    }

    fun deleteGoal(goalId: String) {
        mutateAndPersist { doc -> doc.copy(goals = doc.goals.filterNot { it.id == goalId }) }
        emitEvent("Goal deleted.")
    }

    // AI Project Manager
    fun selectProject(projectId: String?) = _uiState.update { it.copy(selectedProjectId = projectId) }

    fun saveProject(
        existingId: String? = null,
        title: String,
        description: String = "",
        priority: TaskPriority = TaskPriority.MEDIUM,
        deadline: String = "",
        status: ProjectStatus = ProjectStatus.ACTIVE
    ): String? {
        val uid = _uiState.value.userId ?: return null
        val clean = title.trim()
        if (clean.isBlank()) {
            emitEvent("Project title is required.")
            return null
        }
        val targetId = existingId ?: "proj_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val prev = _uiState.value.projects.firstOrNull { it.id == targetId }
        val proj = ProductivityProject(
            id = targetId,
            userId = uid,
            title = clean,
            description = description.trim(),
            priority = priority.wireValue,
            deadline = deadline.trim(),
            status = status.wireValue,
            aiSummary = prev?.aiSummary,
            milestones = prev?.milestones ?: emptyList(),
            createdAtMillis = prev?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        mutateAndPersist { doc ->
            val rest = doc.projects.filterNot { it.id == targetId }
            doc.copy(projects = listOf(proj) + rest)
        }
        _uiState.update { it.copy(selectedProjectId = targetId) }
        emitEvent(if (existingId != null) "Project updated." else "Project created.")
        return targetId
    }

    fun deleteProject(projectId: String) {
        mutateAndPersist { doc ->
            doc.copy(
                projects = doc.projects.filterNot { it.id == projectId },
                tasks = doc.tasks.filterNot { it.projectId == projectId }
            )
        }
        _uiState.update {
            it.copy(selectedProjectId = if (it.selectedProjectId == projectId) null else it.selectedProjectId)
        }
        emitEvent("Project deleted.")
    }

    fun generateAiProjectPlan(projectId: String) {
        val project = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val existingTaskTitles = _uiState.value.tasks.filter { it.projectId == projectId }.map { it.title }
        _uiState.update { it.copy(isLoadingAi = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                service.generateProjectPlan(
                    projectTitle = project.title,
                    description = project.description,
                    deadline = project.deadline,
                    priority = project.priority,
                    language = _uiState.value.appLanguageCode,
                    existingTasks = existingTaskTitles
                )
            }
            result.fold(
                onSuccess = { res ->
                    mutateAndPersist { doc ->
                        doc.copy(
                            projects = doc.projects.map { p ->
                                if (p.id == projectId) p.copy(aiSummary = res.summary, milestones = res.milestones)
                                else p
                            }
                        )
                    }
                    val drafts = res.proposedTasks.map { d ->
                        ProposedTaskDraft(
                            title = d.title,
                            description = d.description,
                            priority = TaskPriority.fromWire(d.priority),
                            category = PlannerCategory.fromWire(d.category),
                            dueDate = d.dueDate.ifBlank { project.deadline },
                            subtasks = d.subtasks
                        )
                    }
                    val proposal = if (drafts.isNotEmpty()) {
                        PendingAiProposal(
                            sourceLabel = "AI Project Plan · ${project.title}",
                            confirmationPrompt = res.confirmationPrompt.ifBlank {
                                "Confirm before adding ${drafts.size} AI-proposed tasks to ${project.title}."
                            },
                            summaryText = res.summary,
                            recommendations = res.milestones,
                            proposedTasks = drafts,
                            targetProjectId = projectId,
                            providerName = res.provider,
                            modelName = res.model
                        )
                    } else null
                    _uiState.update { it.copy(isLoadingAi = false, pendingAiProposal = proposal) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            errorMessage = err.localizedMessage ?: "Unable to generate AI project plan."
                        )
                    }
                }
            )
        }
    }

    // Meeting Assistant (explicit RECORD_AUDIO permission + visible recording indicator)
    fun setMeetingDraftNotes(text: String) = _uiState.update { it.copy(activeMeetingDraftNotes = text) }

    fun startMeetingRecording() {
        refreshPermissions()
        val snap = recorderManager.startRecording()
        if (snap.phase == VoiceRecorderPhase.RECORDING) {
            _uiState.update { it.copy(isRecordingMeetingAudio = true, recordingElapsedMs = 0L, errorMessage = null) }
            startRecorderPolling()
            emitEvent("Microphone recording started (visible indicator active).")
        } else {
            _uiState.update {
                it.copy(
                    isRecordingMeetingAudio = false,
                    errorMessage = snap.errorMessage ?: "Unable to start recording."
                )
            }
        }
    }

    fun stopMeetingRecording() {
        stopRecorderPolling()
        val snap = recorderManager.stopRecording()
        _uiState.update {
            it.copy(
                isRecordingMeetingAudio = false,
                recordingElapsedMs = snap.elapsedMs,
                recordedAudioPath = snap.currentFilePath,
                errorMessage = snap.errorMessage
            )
        }
        if (snap.phase == VoiceRecorderPhase.COMPLETED && snap.currentFilePath.isNotBlank()) {
            emitEvent("Recording saved (${snap.elapsedMs / 1000}s). Tap 'Transcribe Audio' to run STT.")
        }
    }

    private fun startRecorderPolling() {
        stopRecorderPolling()
        recorderPollingJob = viewModelScope.launch {
            while (true) {
                delay(350L)
                val snap = recorderManager.pollSnapshot()
                if (snap.phase != VoiceRecorderPhase.RECORDING) break
                _uiState.update { it.copy(recordingElapsedMs = snap.elapsedMs) }
            }
        }
    }

    private fun stopRecorderPolling() {
        recorderPollingJob?.cancel()
        recorderPollingJob = null
    }

    fun transcribeRecordedMeetingAudio() {
        val path = _uiState.value.recordedAudioPath
        if (path.isBlank()) {
            emitEvent("No recorded meeting audio file yet.")
            return
        }
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            emitEvent("Recorded audio file is missing or empty.")
            return
        }
        _uiState.update { it.copy(isLoadingAi = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                service.transcribeMeetingAudio(
                    audioBase64 = b64,
                    mimeType = "audio/m4a",
                    fileName = file.name,
                    language = _uiState.value.appLanguageCode
                )
            }
            result.fold(
                onSuccess = { res ->
                    _uiState.update { state ->
                        val merged = if (state.activeMeetingDraftNotes.isBlank()) {
                            res.transcript
                        } else {
                            "${state.activeMeetingDraftNotes}\n${res.transcript}"
                        }
                        state.copy(isLoadingAi = false, activeMeetingDraftNotes = merged)
                    }
                    emitEvent("Transcribed via ${res.sttProvider}.")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            errorMessage = err.localizedMessage ?: "Audio transcription failed."
                        )
                    }
                }
            )
        }
    }

    fun runMeetingAssistant(
        mode: String,
        title: String,
        date: String,
        participantsText: String,
        notesOrTranscript: String
    ) {
        val uid = _uiState.value.userId ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent("Meeting title is required.")
            return
        }
        val participants = participantsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
        _uiState.update { it.copy(isLoadingAi = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                service.runMeetingAssistant(
                    mode = mode,
                    meetingTitle = cleanTitle,
                    meetingDate = date,
                    participants = participants,
                    notesOrTranscript = notesOrTranscript,
                    language = _uiState.value.appLanguageCode
                )
            }
            result.fold(
                onSuccess = { res ->
                    val now = System.currentTimeMillis()
                    val actionItems = res.actionItems.map { a ->
                        MeetingActionItem(
                            title = a.title,
                            priority = TaskPriority.fromWire(a.priority).wireValue,
                            dueDate = a.dueDate
                        )
                    }
                    val record = MeetingRecord(
                        id = "mtg_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        userId = uid,
                        title = cleanTitle,
                        date = date.ifBlank { ProductivityDomainHelpers.todayDateString() },
                        participants = participants,
                        notesOrTranscript = notesOrTranscript,
                        agendaItems = res.agendaItems,
                        prepNotes = res.prepNotes,
                        summary = res.summary,
                        decisions = res.decisions,
                        actionItems = actionItems,
                        transcriptSource = if (_uiState.value.recordedAudioPath.isNotBlank()) "audio_stt" else "user_text",
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                    mutateAndPersist { doc ->
                        doc.copy(meetings = listOf(record) + doc.meetings)
                    }
                    val proposal = if (actionItems.isNotEmpty()) {
                        PendingAiProposal(
                            sourceLabel = "Meeting Action Items · $cleanTitle",
                            confirmationPrompt = "Confirm before creating ${actionItems.size} follow-up tasks extracted from this meeting.",
                            summaryText = res.summary.ifBlank { res.prepNotes },
                            recommendations = res.decisions,
                            proposedTasks = actionItems.map { item ->
                                ProposedTaskDraft(
                                    title = item.title,
                                    description = "Follow-up from meeting: $cleanTitle",
                                    priority = TaskPriority.fromWire(item.priority),
                                    category = PlannerCategory.MEETING,
                                    dueDate = item.dueDate.ifBlank { record.date }
                                )
                            },
                            targetMeetingId = record.id,
                            providerName = res.provider,
                            modelName = res.model
                        )
                    } else null
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            lastMeetingResult = record,
                            pendingAiProposal = proposal
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            errorMessage = err.localizedMessage ?: "Meeting assistant request failed."
                        )
                    }
                }
            )
        }
    }

    fun deleteMeeting(meetingId: String) {
        mutateAndPersist { doc -> doc.copy(meetings = doc.meetings.filterNot { it.id == meetingId }) }
        emitEvent("Meeting record deleted.")
    }

    // Notes & Ideas
    fun setNoteSearchQuery(q: String) = _uiState.update { it.copy(noteSearchQuery = q) }
    fun setNoteFilterCategory(cat: ProductivityNoteCategory?) = _uiState.update { it.copy(noteFilterCategory = cat) }

    fun saveNote(
        existingId: String? = null,
        title: String,
        content: String,
        category: ProductivityNoteCategory = ProductivityNoteCategory.QUICK,
        linkedTaskId: String? = null
    ): Boolean {
        val uid = _uiState.value.userId ?: return false
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent("Note title cannot be empty.")
            return false
        }
        val targetId = existingId ?: "note_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val prev = _uiState.value.notes.firstOrNull { it.id == targetId }
        val note = ProductivityNote(
            id = targetId,
            userId = uid,
            title = cleanTitle,
            content = content,
            category = category.wireValue,
            linkedTaskId = linkedTaskId ?: prev?.linkedTaskId,
            isFavorite = prev?.isFavorite ?: false,
            aiSummary = prev?.aiSummary,
            createdAtMillis = prev?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        mutateAndPersist { doc ->
            val rest = doc.notes.filterNot { it.id == targetId }
            doc.copy(notes = listOf(note) + rest)
        }
        emitEvent(if (existingId != null) "Note updated." else "Note saved.")
        return true
    }

    fun toggleNoteFavorite(noteId: String) {
        val now = System.currentTimeMillis()
        mutateAndPersist { doc ->
            doc.copy(
                notes = doc.notes.map { n ->
                    if (n.id == noteId) n.copy(isFavorite = !n.isFavorite, updatedAtMillis = now) else n
                }
            )
        }
    }

    fun deleteNote(noteId: String) {
        mutateAndPersist { doc -> doc.copy(notes = doc.notes.filterNot { it.id == noteId }) }
        emitEvent("Note deleted.")
    }

    fun summarizeNote(noteId: String) {
        val note = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return
        if (note.content.isBlank()) {
            emitEvent("Add note text before summarizing.")
            return
        }
        _uiState.update { it.copy(isLoadingAi = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                service.summarizeNote(note.title, note.content, _uiState.value.appLanguageCode)
            }
            result.fold(
                onSuccess = { res ->
                    val combinedSummary = buildString {
                        append(res.summary)
                        if (res.keyPoints.isNotEmpty()) {
                            append("\n")
                            res.keyPoints.forEach { append("\n• ").append(it) }
                        }
                    }
                    mutateAndPersist { doc ->
                        doc.copy(
                            notes = doc.notes.map { n ->
                                if (n.id == noteId) n.copy(aiSummary = combinedSummary, updatedAtMillis = System.currentTimeMillis())
                                else n
                            }
                        )
                    }
                    _uiState.update { it.copy(isLoadingAi = false) }
                    emitEvent("Note summary updated.")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            errorMessage = err.localizedMessage ?: "AI note summarization unavailable."
                        )
                    }
                }
            )
        }
    }

    // Productivity Reports Export
    fun exportProductivityReport(format: String, onDone: (Result<ExportedProductivityFile>) -> Unit = {}) {
        val state = _uiState.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ProductivityReportExporter.exportReport(
                        context = getApplication(),
                        format = format,
                        snapshot = state.reportSnapshot,
                        tasks = state.tasks,
                        goals = state.goals,
                        projects = state.projects
                    )
                }
            }
            result.fold(
                onSuccess = { exported ->
                    _uiState.update { it.copy(lastExportedReport = exported) }
                    emitEvent("Exported ${format.uppercase()} report (${exported.sizeBytes} bytes).")
                },
                onFailure = { err ->
                    emitEvent(err.localizedMessage ?: "Failed to export report.")
                }
            )
            onDone(result)
        }
    }

    private fun applyLoadedDocument(uid: String, isBackendConfigured: Boolean, doc: ProductivityStoreDocument) {
        val snapshot = ProductivityDomainHelpers.computeReportSnapshot(
            tasks = doc.tasks,
            goals = doc.goals,
            projects = doc.projects,
            events = doc.events,
            meetings = doc.meetings,
            notes = doc.notes
        )
        _uiState.update {
            it.copy(
                userId = uid,
                isBackendConfigured = isBackendConfigured,
                tasks = doc.tasks,
                events = doc.events,
                reminders = doc.reminders,
                notificationHistory = doc.notificationHistory,
                goals = doc.goals,
                projects = doc.projects,
                meetings = doc.meetings,
                notes = doc.notes,
                reportSnapshot = snapshot
            )
        }
    }

    private fun mutateAndPersist(transform: (ProductivityStoreDocument) -> ProductivityStoreDocument) {
        val uid = _uiState.value.userId ?: return
        val currentDoc = repository.load(uid)
        val nextDoc = transform(currentDoc).copy(userId = uid)
        repository.save(uid, nextDoc)
        applyLoadedDocument(uid, _uiState.value.isBackendConfigured, nextDoc)
    }

    private fun emitEvent(message: String) {
        _events.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        stopRecorderPolling()
        recorderManager.release()
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
