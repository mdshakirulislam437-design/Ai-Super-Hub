package com.example.ui.screens.productivity

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.productivity.ProductivitySection
import com.example.viewmodel.ProductivityStudioViewModel

@Composable
fun ProductivityStudioHost(
    productivityViewModel: ProductivityStudioViewModel,
    initialSubMode: String? = null,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by productivityViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialSubMode) {
        if (!initialSubMode.isNullOrBlank()) {
            productivityViewModel.openSection(
                ProductivitySection.fromSubMode(initialSubMode),
                initialSubMode
            )
        }
    }

    LaunchedEffect(productivityViewModel) {
        productivityViewModel.events.collect { msg ->
            onNotify(msg)
        }
    }

    BackHandler(enabled = uiState.activeSection != ProductivitySection.HOME) {
        productivityViewModel.navigateBackSection()
    }

    Column(modifier = modifier.fillMaxSize()) {
        ProductivitySectionNavStrip(
            activeSection = uiState.activeSection,
            onSelectSection = { productivityViewModel.openSection(it) }
        )

        when (uiState.activeSection) {
            ProductivitySection.HOME -> ProductivityHomeScreen(
                uiState = uiState,
                onOpenSection = { productivityViewModel.openSection(it) },
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.AI_ASSISTANT -> ProductivityAssistantScreen(
                uiState = uiState,
                onModeChange = productivityViewModel::setAssistantMode,
                onPromptChange = productivityViewModel::setAssistantPrompt,
                onAsk = { productivityViewModel.askAiAssistant() },
                onConfirmProposal = productivityViewModel::confirmApplyAiProposal,
                onDiscardProposal = productivityViewModel::discardAiProposal,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.TASKS -> ProductivityTasksScreen(
                uiState = uiState,
                onSearchChange = productivityViewModel::setTaskSearchQuery,
                onFilterStatus = productivityViewModel::setTaskFilterStatus,
                onFilterPriority = productivityViewModel::setTaskFilterPriority,
                onSaveTask = { existingId, title, desc, prio, dueDate, cat, labels ->
                    productivityViewModel.saveTask(
                        existingId = existingId,
                        title = title,
                        description = desc,
                        priority = prio,
                        dueDate = dueDate,
                        category = cat,
                        labels = labels
                    )
                },
                onToggleComplete = productivityViewModel::toggleTaskComplete,
                onCycleStatus = productivityViewModel::setTaskStatus,
                onAddSubtask = productivityViewModel::addSubtask,
                onToggleSubtask = productivityViewModel::toggleSubtask,
                onDeleteTask = productivityViewModel::deleteTask,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.DAILY_PLANNER -> ProductivityDailyPlannerScreen(
                uiState = uiState,
                onShiftDate = productivityViewModel::shiftPlannerDate,
                onScheduleTask = productivityViewModel::scheduleTaskTimeBlock,
                onToggleTaskComplete = productivityViewModel::toggleTaskComplete,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.WEEKLY_PLANNER -> ProductivityWeeklyPlannerScreen(
                uiState = uiState,
                onSelectDate = { d ->
                    productivityViewModel.setSelectedPlannerDate(d)
                    productivityViewModel.openSection(ProductivitySection.DAILY_PLANNER)
                },
                onScheduleTask = productivityViewModel::scheduleTaskTimeBlock,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.CALENDAR -> ProductivityCalendarScreen(
                uiState = uiState,
                onViewModeChange = productivityViewModel::setCalendarViewMode,
                onSelectDate = productivityViewModel::selectCalendarDate,
                onShiftMonth = productivityViewModel::shiftCalendarMonth,
                onSaveEvent = productivityViewModel::saveCalendarEvent,
                onDeleteEvent = productivityViewModel::deleteCalendarEvent,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.REMINDERS -> ProductivityRemindersScreen(
                uiState = uiState,
                onRefreshPermissions = productivityViewModel::refreshPermissions,
                onCreateReminder = productivityViewModel::createReminder,
                onToggleReminder = productivityViewModel::toggleReminderEnabled,
                onTriggerNow = productivityViewModel::triggerReminderNow,
                onDeleteReminder = productivityViewModel::deleteReminder,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.GOALS_HABITS -> ProductivityGoalsAndHabitsScreen(
                uiState = uiState,
                onSaveGoal = productivityViewModel::saveGoal,
                onToggleCheckIn = productivityViewModel::toggleGoalCheckIn,
                onDeleteGoal = productivityViewModel::deleteGoal,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.PROJECT_MANAGER -> ProductivityProjectsScreen(
                uiState = uiState,
                onSelectProject = productivityViewModel::selectProject,
                onSaveProject = productivityViewModel::saveProject,
                onDeleteProject = productivityViewModel::deleteProject,
                onGenerateAiPlan = productivityViewModel::generateAiProjectPlan,
                onConfirmProposal = productivityViewModel::confirmApplyAiProposal,
                onDiscardProposal = productivityViewModel::discardAiProposal,
                onToggleTaskComplete = productivityViewModel::toggleTaskComplete,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.MEETING_ASSISTANT -> ProductivityMeetingAssistantScreen(
                uiState = uiState,
                onNotesDraftChange = productivityViewModel::setMeetingDraftNotes,
                onRefreshPermissions = productivityViewModel::refreshPermissions,
                onStartRecording = productivityViewModel::startMeetingRecording,
                onStopRecording = productivityViewModel::stopMeetingRecording,
                onTranscribeAudio = productivityViewModel::transcribeRecordedMeetingAudio,
                onRunAssistant = productivityViewModel::runMeetingAssistant,
                onConfirmProposal = productivityViewModel::confirmApplyAiProposal,
                onDiscardProposal = productivityViewModel::discardAiProposal,
                onDeleteMeeting = productivityViewModel::deleteMeeting,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.NOTES_IDEAS -> ProductivityNotesScreen(
                uiState = uiState,
                onSearchChange = productivityViewModel::setNoteSearchQuery,
                onFilterCategory = productivityViewModel::setNoteFilterCategory,
                onSaveNote = productivityViewModel::saveNote,
                onToggleFavorite = productivityViewModel::toggleNoteFavorite,
                onSummarizeNote = productivityViewModel::summarizeNote,
                onDeleteNote = productivityViewModel::deleteNote,
                modifier = Modifier.weight(1f)
            )

            ProductivitySection.REPORTS -> ProductivityReportsScreen(
                uiState = uiState,
                onExportReport = productivityViewModel::exportProductivityReport,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
