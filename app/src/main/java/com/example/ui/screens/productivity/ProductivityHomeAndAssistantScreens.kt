package com.example.ui.screens.productivity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.productivity.ProductivityDomainHelpers
import com.example.productivity.ProductivitySection
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.ProductivityStudioUiState

private data class StudioLauncherCard(
    val section: ProductivitySection,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
fun ProductivityHomeScreen(
    uiState: ProductivityStudioUiState,
    onOpenSection: (ProductivitySection) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.productivityStudio
    val today = ProductivityDomainHelpers.todayDateString()
    val todayTasksCount = uiState.tasks.count { it.dueDate == today || it.dueDate.isBlank() }
    val todayEventsCount = uiState.events.count { it.date == today }

    val cards = listOf(
        StudioLauncherCard(ProductivitySection.AI_ASSISTANT, strings.assistantTitle, "Organize tasks, daily plans, breakdowns & Q&A", Icons.Outlined.AutoAwesome),
        StudioLauncherCard(ProductivitySection.TASKS, strings.tasksTitle, "Priority, due dates, labels, subtasks & filters", Icons.Outlined.CheckBox),
        StudioLauncherCard(ProductivitySection.DAILY_PLANNER, strings.dailyPlannerTitle, "Today's time blocks, priorities & focus order", Icons.Outlined.Today),
        StudioLauncherCard(ProductivitySection.WEEKLY_PLANNER, strings.weeklyPlannerTitle, "7-day workload & schedule rebalancing", Icons.Outlined.DateRange),
        StudioLauncherCard(ProductivitySection.CALENDAR, strings.calendarTitle, "Month, Week & Day in-app calendar + events", Icons.Outlined.CalendarMonth),
        StudioLauncherCard(ProductivitySection.REMINDERS, strings.remindersTitle, "Permission-aware notifications & reminder history", Icons.Outlined.NotificationsActive),
        StudioLauncherCard(ProductivitySection.GOALS_HABITS, strings.goalsTitle, "Daily/weekly goals, check-ins & real streaks", Icons.Outlined.Flag),
        StudioLauncherCard(ProductivitySection.PROJECT_MANAGER, strings.projectsTitle, "Deadlines, dependencies & AI project plans", Icons.Outlined.AccountTree),
        StudioLauncherCard(ProductivitySection.MEETING_ASSISTANT, strings.meetingsTitle, "Agendas, prep, action items & mic recording", Icons.Outlined.Groups),
        StudioLauncherCard(ProductivitySection.NOTES_IDEAS, strings.notesTitle, "Quick notes, task links, favorites & AI summaries", Icons.Outlined.StickyNote2),
        StudioLauncherCard(ProductivitySection.REPORTS, strings.reportsTitle, "Accurate analytics & PDF/DOCX/CSV/TXT export", Icons.Outlined.Assessment)
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp
        val columns = if (maxWidth >= 960.dp) 3 else if (isWide) 2 else 1

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .testTag("productivity_home_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth()) {
                        ElevatedCard(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = strings.studioTitle,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.homeHeadline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    StatPill("Due / Open", "$todayTasksCount tasks")
                                    StatPill("Today Events", "$todayEventsCount")
                                    StatPill("Completion", "${uiState.reportSnapshot.completionRatePercent}%")
                                    StatPill("Projects", "${uiState.projects.size}")
                                    StatPill("Goals", "${uiState.goals.size}")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        ProductivityHonestyBanner(
                            text = uiState.capabilities.limitationsNote.ifBlank {
                                "Tasks, Planners, In-App Calendar, Reminders, Goals, Projects, Notes & Reports work locally per account; AI features require a live backend AI provider."
                            },
                            isWarning = !uiState.capabilities.aiProductivityAvailable
                        )
                    }
                }
            }

            val rows = cards.chunked(columns)
            items(rows.size) { rowIndex ->
                val rowCards = rows[rowIndex]
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth()
                    ) {
                        rowCards.forEach { card ->
                            ElevatedCard(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenSection(card.section) }
                                    .testTag("prod_card_${card.section.subModeId}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = card.icon,
                                                contentDescription = card.title,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = card.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = card.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        repeat(columns - rowCards.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun ProductivityAssistantScreen(
    uiState: ProductivityStudioUiState,
    onModeChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onAsk: () -> Unit,
    onConfirmProposal: () -> Unit,
    onDiscardProposal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = listOf(
        "organize_tasks" to "Organize Tasks",
        "daily_plan" to "Daily Plan",
        "break_down" to "Break Down Task",
        "prioritize" to "Prioritize",
        "summarize_tasks" to "Summarize",
        "schedule" to "Schedule",
        "project_help" to "Project Help",
        "qa" to "Ask Q&A"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("productivity_assistant_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProductivityHonestyBanner(
                text = "AI Personal Assistant proposes plans and subtasks for your review — tasks are never created or modified without your confirmation."
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                modes.forEach { (id, label) ->
                    FilterChip(
                        selected = uiState.assistantMode == id,
                        onClick = { onModeChange(id) },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = uiState.assistantPrompt,
                onValueChange = onPromptChange,
                label = { Text("Describe what you want to plan, prioritize, or break down") },
                placeholder = { Text("e.g., Organize my week and break down the product launch into subtasks") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assistant_prompt_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onAsk,
                enabled = !uiState.isLoadingAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assistant_submit_button")
            ) {
                if (uiState.isLoadingAi) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating proposal...")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ask AI Personal Assistant")
                }
            }
        }

        if (!uiState.errorMessage.isNullOrBlank()) {
            item {
                ProductivityHonestyBanner(text = uiState.errorMessage, isWarning = true)
            }
        }

        uiState.pendingAiProposal?.let { proposal ->
            item {
                PendingAiProposalCard(
                    proposal = proposal,
                    onConfirmApply = onConfirmProposal,
                    onDiscard = onDiscardProposal
                )
            }
        }

        if (uiState.assistantAnswer.isNotBlank() && uiState.pendingAiProposal == null) {
            item {
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Assistant Response",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = uiState.assistantAnswer, style = MaterialTheme.typography.bodyMedium)
                        uiState.assistantRecommendations.forEach { rec ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "• $rec", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
