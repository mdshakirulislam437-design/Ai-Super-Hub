package com.example.productivity

import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class ProductivitySection(val subModeId: String, val label: String) {
    HOME("home", "Productivity Home"),
    AI_ASSISTANT("assistant", "AI Assistant"),
    TASKS("tasks", "My Tasks"),
    DAILY_PLANNER("daily_planner", "Daily Planner"),
    WEEKLY_PLANNER("weekly_planner", "Weekly Planner"),
    CALENDAR("calendar", "Calendar"),
    REMINDERS("reminders", "Smart Reminders"),
    GOALS_HABITS("goals", "Goals & Habits"),
    PROJECT_MANAGER("projects", "Project Manager"),
    MEETING_ASSISTANT("meetings", "Meeting Assistant"),
    NOTES_IDEAS("notes", "Notes & Ideas"),
    REPORTS("reports", "Reports");

    companion object {
        fun fromSubMode(value: String?): ProductivitySection {
            if (value.isNullOrBlank()) return HOME
            return entries.firstOrNull {
                it.subModeId.equals(value, ignoreCase = true) ||
                    it.name.equals(value, ignoreCase = true)
            } ?: HOME
        }
    }
}

enum class TaskPriority(val wireValue: String, val label: String) {
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High"),
    URGENT("urgent", "Urgent");

    companion object {
        fun fromWire(value: String?): TaskPriority =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskStatus(val wireValue: String, val label: String) {
    PENDING("pending", "Pending"),
    IN_PROGRESS("in_progress", "In Progress"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromWire(value: String?): TaskStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: PENDING
    }
}

enum class PlannerCategory(val wireValue: String, val label: String) {
    WORK("work", "Work"),
    STUDY("study", "Study"),
    PERSONAL("personal", "Personal"),
    MEETING("meeting", "Meeting"),
    HEALTH("health", "Health");

    companion object {
        fun fromWire(value: String?): PlannerCategory =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: WORK
    }
}

enum class ProductivityNoteCategory(val wireValue: String, val label: String) {
    QUICK("quick", "Quick Note"),
    MEETING("meeting", "Meeting Note"),
    IDEA("idea", "Idea"),
    TASK_LINKED("task_linked", "Task Note");

    companion object {
        fun fromWire(value: String?): ProductivityNoteCategory =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: QUICK
    }
}

enum class ReminderTargetType(val wireValue: String) {
    TASK("task"),
    EVENT("event"),
    GOAL("goal"),
    CUSTOM("custom");

    companion object {
        fun fromWire(value: String?): ReminderTargetType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

enum class GoalTimeframe(val wireValue: String, val label: String) {
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly");

    companion object {
        fun fromWire(value: String?): GoalTimeframe =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: DAILY
    }
}

enum class ProjectStatus(val wireValue: String, val label: String) {
    ACTIVE("active", "Active"),
    COMPLETED("completed", "Completed"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromWire(value: String?): ProjectStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: ACTIVE
    }
}

@JsonClass(generateAdapter = true)
data class ProductivitySubtask(
    val id: String,
    val title: String,
    val completed: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ProductivityTask(
    val id: String,
    val userId: String,
    val title: String,
    val description: String = "",
    val priority: String = TaskPriority.MEDIUM.wireValue,
    val status: String = TaskStatus.PENDING.wireValue,
    val dueDate: String = "",
    val dueTime: String = "",
    val category: String = PlannerCategory.WORK.wireValue,
    val labels: List<String> = emptyList(),
    val projectId: String? = null,
    val dependsOnTaskIds: List<String> = emptyList(),
    val subtasks: List<ProductivitySubtask> = emptyList(),
    val plannedBlockStart: String? = null,
    val plannedBlockEnd: String? = null,
    val reminderAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)

@JsonClass(generateAdapter = true)
data class CalendarEvent(
    val id: String,
    val userId: String,
    val title: String,
    val description: String = "",
    val date: String, // YYYY-MM-DD
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val category: String = PlannerCategory.MEETING.wireValue,
    val location: String = "",
    val reminderMinutesBefore: Int? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SmartReminder(
    val id: String,
    val userId: String,
    val title: String,
    val message: String = "",
    val targetType: String = ReminderTargetType.CUSTOM.wireValue,
    val targetId: String? = null,
    val triggerAtMillis: Long,
    val enabled: Boolean = true,
    val status: String = "scheduled", // scheduled, sent, cancelled, permission_denied, disabled
    val permissionGrantedAtSchedule: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class NotificationHistoryEntry(
    val id: String,
    val reminderId: String? = null,
    val title: String,
    val message: String,
    val outcome: String, // SCHEDULED, SENT, PERMISSION_DENIED, DISABLED
    val timestampMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class HabitGoal(
    val id: String,
    val userId: String,
    val title: String,
    val description: String = "",
    val timeframe: String = GoalTimeframe.DAILY.wireValue,
    val targetPerPeriod: Int = 1,
    val category: String = PlannerCategory.HEALTH.wireValue,
    val reminderTime: String? = null,
    val completedDates: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class ProductivityProject(
    val id: String,
    val userId: String,
    val title: String,
    val description: String = "",
    val priority: String = TaskPriority.MEDIUM.wireValue,
    val deadline: String = "",
    val status: String = ProjectStatus.ACTIVE.wireValue,
    val aiSummary: String? = null,
    val milestones: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class MeetingActionItem(
    val title: String,
    val priority: String = TaskPriority.MEDIUM.wireValue,
    val dueDate: String = "",
    val appliedAsTaskId: String? = null
)

@JsonClass(generateAdapter = true)
data class MeetingRecord(
    val id: String,
    val userId: String,
    val title: String,
    val date: String,
    val participants: List<String> = emptyList(),
    val notesOrTranscript: String = "",
    val agendaItems: List<String> = emptyList(),
    val prepNotes: String = "",
    val summary: String = "",
    val decisions: List<String> = emptyList(),
    val actionItems: List<MeetingActionItem> = emptyList(),
    val transcriptSource: String = "user_text", // user_text, audio_stt, none
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class ProductivityNote(
    val id: String,
    val userId: String,
    val title: String,
    val content: String = "",
    val category: String = ProductivityNoteCategory.QUICK.wireValue,
    val linkedTaskId: String? = null,
    val linkedMeetingId: String? = null,
    val isFavorite: Boolean = false,
    val aiSummary: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ProposedTaskDraft(
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: PlannerCategory = PlannerCategory.WORK,
    val dueDate: String = "",
    val plannedBlockStart: String? = null,
    val plannedBlockEnd: String? = null,
    val subtasks: List<String> = emptyList()
)

data class PendingAiProposal(
    val sourceLabel: String,
    val confirmationPrompt: String,
    val summaryText: String,
    val recommendations: List<String> = emptyList(),
    val proposedTasks: List<ProposedTaskDraft> = emptyList(),
    val targetProjectId: String? = null,
    val targetMeetingId: String? = null,
    val providerName: String = "",
    val modelName: String = ""
)

data class ProductivityReportSnapshot(
    val generatedDate: String,
    val tasksTotal: Int,
    val tasksCompleted: Int,
    val tasksPending: Int,
    val tasksInProgress: Int,
    val completionRatePercent: Int,
    val overdueTasksCount: Int,
    val dueTodayCount: Int,
    val goalsTotal: Int,
    val goalCheckInsTotal: Int,
    val activeStreaksCount: Int,
    val projectsTotal: Int,
    val projectsCompleted: Int,
    val upcomingEventsCount: Int,
    val meetingsCount: Int,
    val notesCount: Int,
    val completedByCategory: Map<PlannerCategory, Int>,
    val trendSummary: String
)

data class CalendarDayCell(
    val dateString: String,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
    val eventCount: Int,
    val dueTaskCount: Int
)

@JsonClass(generateAdapter = true)
data class ProductivityStoreDocument(
    val userId: String,
    val tasks: List<ProductivityTask> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val reminders: List<SmartReminder> = emptyList(),
    val notificationHistory: List<NotificationHistoryEntry> = emptyList(),
    val goals: List<HabitGoal> = emptyList(),
    val projects: List<ProductivityProject> = emptyList(),
    val meetings: List<MeetingRecord> = emptyList(),
    val notes: List<ProductivityNote> = emptyList()
)

object ProductivityDomainHelpers {

    private fun dateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    fun todayDateString(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return dateFormat().format(cal.time)
    }

    fun offsetDateString(baseDate: String, offsetDays: Int): String {
        val cal = Calendar.getInstance()
        runCatching {
            val parsed = dateFormat().parse(baseDate)
            if (parsed != null) cal.time = parsed
        }
        cal.add(Calendar.DAY_OF_MONTH, offsetDays)
        return dateFormat().format(cal.time)
    }

    fun weekDates(anchorDate: String): List<String> {
        val cal = Calendar.getInstance()
        runCatching {
            val parsed = dateFormat().parse(anchorDate)
            if (parsed != null) cal.time = parsed
        }
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return (0 until 7).map { idx ->
            val d = dateFormat().format(cal.time)
            cal.add(Calendar.DAY_OF_MONTH, 1)
            d
        }
    }

    fun monthTitle(year: Int, monthOneBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (monthOneBased - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
    }

    fun buildMonthGrid(
        year: Int,
        monthOneBased: Int,
        events: List<CalendarEvent>,
        tasks: List<ProductivityTask>
    ): List<CalendarDayCell> {
        val firstOfMonth = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (monthOneBased - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val dayOfWeek = firstOfMonth.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val mondayOffset = (dayOfWeek - Calendar.MONDAY + 7) % 7
        val cursor = (firstOfMonth.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -mondayOffset)
        }
        val fmt = dateFormat()
        val eventsByDate = events.groupBy { it.date }
        val tasksByDate = tasks.filter { it.dueDate.isNotBlank() }.groupBy { it.dueDate }

        return (0 until 42).map {
            val dateStr = fmt.format(cursor.time)
            val inMonth = cursor.get(Calendar.MONTH) == (monthOneBased - 1).coerceIn(0, 11)
            val cell = CalendarDayCell(
                dateString = dateStr,
                dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
                inCurrentMonth = inMonth,
                eventCount = eventsByDate[dateStr]?.size ?: 0,
                dueTaskCount = tasksByDate[dateStr]?.size ?: 0
            )
            cursor.add(Calendar.DAY_OF_MONTH, 1)
            cell
        }
    }

    fun hasDependencyCycle(
        allTasks: List<ProductivityTask>,
        candidateTaskId: String,
        candidateDependencies: List<String>
    ): Boolean {
        if (candidateDependencies.contains(candidateTaskId)) return true
        val graph = allTasks.associate { it.id to it.dependsOnTaskIds }.toMutableMap()
        graph[candidateTaskId] = candidateDependencies.distinct()

        val visiting = mutableSetOf<String>()
        val visited = mutableSetOf<String>()

        fun dfs(node: String): Boolean {
            if (node in visiting) return true
            if (node in visited) return false
            visiting.add(node)
            for (dep in graph[node].orEmpty()) {
                if (dfs(dep)) return true
            }
            visiting.remove(node)
            visited.add(node)
            return false
        }

        return dfs(candidateTaskId)
    }

    fun isTaskBlocked(task: ProductivityTask, allTasks: List<ProductivityTask>): Boolean {
        if (task.dependsOnTaskIds.isEmpty()) return false
        val byId = allTasks.associateBy { it.id }
        return task.dependsOnTaskIds.any { depId ->
            val dep = byId[depId] ?: return@any false
            dep.status != TaskStatus.COMPLETED.wireValue
        }
    }

    fun computeStreakDays(completedDates: List<String>, today: String = todayDateString()): Int {
        if (completedDates.isEmpty()) return 0
        val distinct = completedDates.toSet()
        var cursor = if (today in distinct) {
            today
        } else {
            val yesterday = offsetDateString(today, -1)
            if (yesterday in distinct) yesterday else return 0
        }
        var streak = 0
        while (cursor in distinct && streak < 3650) {
            streak += 1
            cursor = offsetDateString(cursor, -1)
        }
        return streak
    }

    fun computeReportSnapshot(
        tasks: List<ProductivityTask>,
        goals: List<HabitGoal>,
        projects: List<ProductivityProject>,
        events: List<CalendarEvent>,
        meetings: List<MeetingRecord>,
        notes: List<ProductivityNote>,
        today: String = todayDateString()
    ): ProductivityReportSnapshot {
        val completed = tasks.count { it.status == TaskStatus.COMPLETED.wireValue }
        val pending = tasks.count { it.status == TaskStatus.PENDING.wireValue }
        val inProgress = tasks.count { it.status == TaskStatus.IN_PROGRESS.wireValue }
        val rate = if (tasks.isEmpty()) 0 else ((completed * 100) / tasks.size)
        val overdue = tasks.count {
            it.status != TaskStatus.COMPLETED.wireValue &&
                it.dueDate.isNotBlank() &&
                it.dueDate < today
        }
        val dueToday = tasks.count { it.dueDate == today }
        val checkIns = goals.sumOf { it.completedDates.size }
        val activeStreaks = goals.count { computeStreakDays(it.completedDates, today) > 0 }
        val completedProjects = projects.count { it.status == ProjectStatus.COMPLETED.wireValue }
        val upcomingEvents = events.count { it.date >= today }
        val completedByCategory = PlannerCategory.entries.associateWith { cat ->
            tasks.count { it.status == TaskStatus.COMPLETED.wireValue && it.category == cat.wireValue }
        }
        val trendSummary = if (tasks.isEmpty() && goals.isEmpty()) {
            "No completed tasks or habit check-ins recorded yet. Metrics below reflect zero real activity until you create and complete items."
        } else {
            "$completed of ${tasks.size} recorded tasks completed ($rate%), $checkIns recorded habit check-ins across ${goals.size} goals."
        }

        return ProductivityReportSnapshot(
            generatedDate = today,
            tasksTotal = tasks.size,
            tasksCompleted = completed,
            tasksPending = pending,
            tasksInProgress = inProgress,
            completionRatePercent = rate,
            overdueTasksCount = overdue,
            dueTodayCount = dueToday,
            goalsTotal = goals.size,
            goalCheckInsTotal = checkIns,
            activeStreaksCount = activeStreaks,
            projectsTotal = projects.size,
            projectsCompleted = completedProjects,
            upcomingEventsCount = upcomingEvents,
            meetingsCount = meetings.size,
            notesCount = notes.size,
            completedByCategory = completedByCategory,
            trendSummary = trendSummary
        )
    }
}
