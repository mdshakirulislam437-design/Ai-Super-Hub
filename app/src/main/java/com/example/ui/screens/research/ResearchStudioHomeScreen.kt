package com.example.ui.screens.research

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LanguageData
import com.example.data.ResearchStudioStrings
import com.example.research.ResearchDomainHelpers
import com.example.research.ResearchMode
import com.example.research.ResearchProjectRecord
import com.example.research.ResearchReportStyle
import com.example.research.ResearchSection
import com.example.research.SearchCategory
import com.example.viewmodel.ResearchStudioUiState

private data class ResearchToolCardSpec(
    val mode: ResearchMode,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun ResearchStudioHomeScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onRefreshCapabilities: () -> Unit,
    onOpenTool: (ResearchMode) -> Unit,
    onOpenSection: (ResearchSection) -> Unit,
    onOpenProject: (ResearchProjectRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val toolCards = listOf(
        ResearchToolCardSpec(ResearchMode.QUICK, strings.quickResearchTitle, strings.quickResearchDesc, Icons.Outlined.AutoAwesome, "tool_quick_research"),
        ResearchToolCardSpec(ResearchMode.DEEP, strings.deepResearchTitle, strings.deepResearchDesc, Icons.Outlined.Science, "tool_deep_research"),
        ResearchToolCardSpec(ResearchMode.WEB_SEARCH, strings.webSearchTitle, strings.webSearchDesc, Icons.Outlined.Public, "tool_web_search"),
        ResearchToolCardSpec(ResearchMode.TOPIC_ANALYSIS, strings.topicAnalysisTitle, strings.topicAnalysisDesc, Icons.Outlined.Analytics, "tool_topic_analysis"),
        ResearchToolCardSpec(ResearchMode.SOURCE_VERIFICATION, strings.sourceVerificationTitle, strings.sourceVerificationDesc, Icons.AutoMirrored.Outlined.FactCheck, "tool_source_verification"),
        ResearchToolCardSpec(ResearchMode.COMPARISON, strings.researchComparisonTitle, strings.researchComparisonDesc, Icons.Outlined.CompareArrows, "tool_research_comparison"),
        ResearchToolCardSpec(ResearchMode.REPORT_GENERATOR, strings.reportGeneratorTitle, strings.reportGeneratorDesc, Icons.Outlined.Summarize, "tool_report_generator")
    )

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 760.dp)
    ) {
        item {
            Column {
                Text(
                    text = strings.studioTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.studioSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ResearchCapabilityBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                onRefresh = onRefreshCapabilities
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onOpenTool(ResearchMode.DEEP) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("start_new_research_btn")
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.newResearchCta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onOpenSection(ResearchSection.SAVED_SOURCES) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("open_saved_sources_btn")
                ) {
                    Icon(Icons.Outlined.Bookmark, contentDescription = strings.savedSourcesTitle)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${state.savedSources.size}")
                }
                OutlinedButton(
                    onClick = { onOpenSection(ResearchSection.HISTORY) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("open_research_history_btn")
                ) {
                    Icon(Icons.Outlined.History, contentDescription = strings.recentHistoryTitle)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${state.historyProjects.size}")
                }
            }
        }

        item {
            Text(
                text = "Research Studio Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(toolCards, key = { it.mode.wireId }) { card ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenTool(card.mode) }
                    .testTag(card.tag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(card.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(card.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(card.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.recentHistoryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (state.historyProjects.isNotEmpty()) {
                    TextButton(onClick = { onOpenSection(ResearchSection.HISTORY) }) {
                        Text("View All")
                    }
                }
            }
        }

        if (state.historyProjects.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.noHistoryTitle, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(strings.noHistorySubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(state.historyProjects.take(4), key = { it.id }) { proj ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenProject(proj) }
                        .testTag("home_history_item_${proj.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(proj.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${proj.mode.label} · ${proj.sources.size} sources · ${proj.status.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResearchQuestionScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onSelectMode: (ResearchMode) -> Unit,
    onQuestionChange: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleCategory: (SearchCategory) -> Unit,
    onSelectReportStyle: (ResearchReportStyle) -> Unit,
    onToggleAiFallback: (Boolean) -> Unit,
    onPickDocument: () -> Unit,
    onRemoveDocument: (String) -> Unit,
    onRunDirect: () -> Unit,
    onOpenPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val languages = remember {
        listOf("auto" to "Auto", "bn" to "বাংলা", "en" to "English", "hi" to "हिन्दी", "ur" to "اردو", "ar" to "العربية") +
            LanguageData.supportedLanguages.filterNot { it.code in setOf("en", "bn", "hi", "ur", "ar") }
                .take(6).map { it.code to it.nativeName }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("question_back_btn")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = state.selectedMode.label,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Mode switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            listOf(
                ResearchMode.QUICK,
                ResearchMode.DEEP,
                ResearchMode.WEB_SEARCH,
                ResearchMode.TOPIC_ANALYSIS
            ).forEach { mode ->
                FilterChip(
                    selected = state.selectedMode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label) }
                )
            }
        }

        OutlinedTextField(
            value = state.questionInput,
            onValueChange = onQuestionChange,
            label = { Text(strings.enterTopicHint) },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            isError = state.errorMessage != null,
            supportingText = state.errorMessage?.let { err -> { Text(err) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("research_question_input")
        )

        // Sample questions
        Text(strings.sampleQuestionsTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            ResearchDomainHelpers.sampleQuestions.forEachIndexed { idx, sample ->
                FilterChip(
                    selected = state.questionInput == sample,
                    onClick = { onQuestionChange(sample) },
                    label = { Text(sample, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("sample_question_$idx")
                )
            }
        }

        // Language selector
        Text("Research Output Language", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            languages.forEach { (code, label) ->
                FilterChip(
                    selected = state.selectedLanguageCode == code,
                    onClick = { onSelectLanguage(code) },
                    label = { Text(label) }
                )
            }
        }

        // Search Category selector
        Text("Search Source Categories", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            SearchCategory.entries.forEach { cat ->
                FilterChip(
                    selected = cat in state.selectedCategories,
                    onClick = { onToggleCategory(cat) },
                    label = { Text(cat.label) }
                )
            }
        }

        // Report style
        Text("Target Report Format", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            ResearchReportStyle.entries.forEach { style ->
                FilterChip(
                    selected = state.selectedReportStyle == style,
                    onClick = { onSelectReportStyle(style) },
                    label = { Text(style.label) }
                )
            }
        }

        // Uploaded documents
        OutlinedButton(
            onClick = onPickDocument,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("attach_research_doc_btn")
        ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.attachDocumentLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        state.attachedDocuments.forEach { doc ->
            ResearchDocumentBadgeCard(
                doc = doc,
                onRemove = { onRemoveDocument(doc.id) }
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow AI Knowledge Explanation if search offline", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Clearly labeled as unverified when no live search provider is configured.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = state.allowAiKnowledgeFallback,
                onCheckedChange = onToggleAiFallback
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onOpenPlan,
                enabled = !state.isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("create_research_plan_btn")
            ) {
                Text(strings.startPlanCta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onRunDirect,
                enabled = !state.isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("run_research_cta_btn")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    if (state.selectedMode == ResearchMode.DEEP) strings.runDeepResearchCta else strings.runQuickResearchCta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ResearchPlanScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onUpdateQuestion: (String) -> Unit,
    onAddSubtopic: (String) -> Unit,
    onRemoveSubtopic: (Int) -> Unit,
    onStartDeepResearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = state.activePlan
    var newSubtopic by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("plan_back_btn")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(strings.editPlanTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        if (plan == null) {
            Text("No research plan created yet.", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        OutlinedTextField(
            value = plan.question,
            onValueChange = onUpdateQuestion,
            label = { Text("Research Question") },
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Clarified Objective", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(plan.clarifiedObjective, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text("Subtopics (${plan.subtopics.size}/8)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        plan.subtopics.forEachIndexed { idx, sub ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("${idx + 1}. $sub", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (plan.subtopics.size > 1) {
                        IconButton(onClick = { onRemoveSubtopic(idx) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove subtopic")
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = newSubtopic,
                onValueChange = { newSubtopic = it },
                label = { Text(strings.addSubtopicHint) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    if (newSubtopic.isNotBlank()) {
                        onAddSubtopic(newSubtopic)
                        newSubtopic = ""
                    }
                },
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add subtopic")
            }
        }

        Text("Execution Steps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        plan.steps.forEach { step ->
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("${step.stepNumber}. ${step.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(step.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Button(
            onClick = onStartDeepResearch,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("approve_plan_start_btn")
        ) {
            Icon(Icons.Outlined.Science, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.approveAndStartCta)
        }
    }
}
