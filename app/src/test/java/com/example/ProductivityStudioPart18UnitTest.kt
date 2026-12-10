package com.example

import com.example.network.ChatApiFactory
import com.example.productivity.CalendarEvent
import com.example.productivity.HabitGoal
import com.example.productivity.PlannerCategory
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivityProject
import com.example.productivity.ProductivityRepository
import com.example.productivity.ProductivityService
import com.example.productivity.ProductivityStoreDocument
import com.example.productivity.ProductivityTask
import com.example.productivity.ProjectStatus
import com.example.productivity.TaskPriority
import com.example.productivity.TaskStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProductivityStudioPart18UnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun calendarGridAndWeekDatesCalculateAccurately() {
        val events = listOf(
            CalendarEvent(
                id = "e1",
                userId = "u1",
                title = "Sprint Planning",
                date = "2026-12-07"
            )
        )
        val tasks = listOf(
            ProductivityTask(
                id = "t1",
                userId = "u1",
                title = "Submit Q4 Specs",
                dueDate = "2026-12-07"
            )
        )

        val cells = ProductivityDomainHelpers.buildMonthGrid(2026, 12, events, tasks)
        assertEquals(42, cells.size)

        val dec7 = cells.first { it.dateString == "2026-12-07" }
        assertEquals(7, dec7.dayOfMonth)
        assertTrue(dec7.inCurrentMonth)
        assertEquals(1, dec7.eventCount)
        assertEquals(1, dec7.dueTaskCount)

        val week = ProductivityDomainHelpers.weekDates("2026-12-09")
        assertEquals(7, week.size)
        assertEquals("2026-12-07", week.first())
        assertEquals("2026-12-13", week.last())
    }

    @Test
    fun dependencyCycleDetectionAndBlockedStateWorkStrictly() {
        val taskA = ProductivityTask(id = "a", userId = "u1", title = "Design", status = TaskStatus.PENDING.wireValue)
        val taskB = ProductivityTask(id = "b", userId = "u1", title = "Build", dependsOnTaskIds = listOf("a"))
        val tasks = listOf(taskA, taskB)

        assertTrue(ProductivityDomainHelpers.isTaskBlocked(taskB, tasks))
        assertFalse(ProductivityDomainHelpers.hasDependencyCycle(tasks, "c", listOf("b")))
        assertTrue(ProductivityDomainHelpers.hasDependencyCycle(tasks, "a", listOf("b")))
        assertTrue(ProductivityDomainHelpers.hasDependencyCycle(tasks, "a", listOf("a")))

        val completedA = taskA.copy(status = TaskStatus.COMPLETED.wireValue)
        assertFalse(ProductivityDomainHelpers.isTaskBlocked(taskB, listOf(completedA, taskB)))
    }

    @Test
    fun habitStreakAndReportMetricsUseRecordedDataOnly() {
        val today = "2026-12-10"
        val streak = ProductivityDomainHelpers.computeStreakDays(
            completedDates = listOf("2026-12-08", "2026-12-09", "2026-12-10"),
            today = today
        )
        assertEquals(3, streak)

        val brokenStreak = ProductivityDomainHelpers.computeStreakDays(
            completedDates = listOf("2026-12-05", "2026-12-06"),
            today = today
        )
        assertEquals(0, brokenStreak)

        val tasks = listOf(
            ProductivityTask(id = "1", userId = "u", title = "Done", status = TaskStatus.COMPLETED.wireValue, category = PlannerCategory.WORK.wireValue, dueDate = today),
            ProductivityTask(id = "2", userId = "u", title = "Overdue", status = TaskStatus.PENDING.wireValue, category = PlannerCategory.STUDY.wireValue, dueDate = "2026-12-01")
        )
        val goals = listOf(
            HabitGoal(id = "g1", userId = "u", title = "Read 20m", completedDates = listOf("2026-12-09", "2026-12-10"))
        )
        val projects = listOf(
            ProductivityProject(id = "p1", userId = "u", title = "Launch", status = ProjectStatus.COMPLETED.wireValue)
        )

        val report = ProductivityDomainHelpers.computeReportSnapshot(
            tasks = tasks,
            goals = goals,
            projects = projects,
            events = emptyList(),
            meetings = emptyList(),
            notes = emptyList(),
            today = today
        )
        assertEquals(2, report.tasksTotal)
        assertEquals(1, report.tasksCompleted)
        assertEquals(50, report.completionRatePercent)
        assertEquals(1, report.overdueTasksCount)
        assertEquals(2, report.goalCheckInsTotal)
        assertEquals(1, report.activeStreaksCount)
        assertEquals(1, report.projectsCompleted)
    }

    @Test
    fun repositoryIsolatesDataPerUserAndRejectsCrossUserSave() {
        val repo = ProductivityRepository(tempFolder.root, ChatApiFactory.moshi)
        val docA = ProductivityStoreDocument(
            userId = "user_alpha",
            tasks = listOf(ProductivityTask(id = "t1", userId = "user_alpha", title = "Private Task", priority = TaskPriority.HIGH.wireValue))
        )
        repo.save("user_alpha", docA)

        val loadedA = repo.load("user_alpha")
        assertEquals(1, loadedA.tasks.size)
        val loadedB = repo.load("user_beta")
        assertTrue(loadedB.tasks.isEmpty())

        var threw = false
        try {
            repo.save("user_beta", docA)
        } catch (_: SecurityException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun unconfiguredServiceReportsHonestMissingBackendAndDoesNotFakeOutput() = runBlocking {
        val service = ProductivityService(null)
        val caps = service.fetchCapabilities()
        assertFalse(caps.aiProductivityAvailable)
        assertFalse(caps.sttAvailable)
        assertFalse(caps.externalCalendarSyncConfigured)

        val aiRes = service.runAssistant("daily_plan", "Plan my day", "en", emptyList())
        assertTrue(aiRes.isFailure)

        val sttRes = service.transcribeMeetingAudio("abc", "audio/m4a", "m.m4a", "en")
        assertTrue(sttRes.isFailure)
        assertTrue(sttRes.exceptionOrNull()?.message.orEmpty().contains("Speech-to-Text"))
    }
}
