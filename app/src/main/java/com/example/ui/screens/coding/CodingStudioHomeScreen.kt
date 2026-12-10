package com.example.ui.screens.coding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.coding.CodingCatalog
import com.example.coding.CodingExplainStyle
import com.example.coding.CodingSection
import com.example.data.CodingStudioStrings
import com.example.viewmodel.CodingStudioUiState

private data class CodingToolTile(
    val section: CodingSection,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun CodingStudioHomeScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onOpenSection: (CodingSection) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tiles = listOf(
        CodingToolTile(CodingSection.GENERATOR, strings.generatorTitle, strings.generatorDesc, Icons.Outlined.Code, "tile_generator"),
        CodingToolTile(CodingSection.EXPLAINER, strings.explainerTitle, strings.explainerDesc, Icons.Outlined.Terminal, "tile_explainer"),
        CodingToolTile(CodingSection.DEBUGGER, strings.debuggerTitle, strings.debuggerDesc, Icons.Outlined.BugReport, "tile_debugger"),
        CodingToolTile(CodingSection.REVIEWER, strings.reviewerTitle, strings.reviewerDesc, Icons.Outlined.FactCheck, "tile_reviewer"),
        CodingToolTile(CodingSection.REFACTOR, strings.refactorTitle, strings.refactorDesc, Icons.Outlined.CleaningServices, "tile_refactor"),
        CodingToolTile(CodingSection.CONVERTER, strings.converterTitle, strings.converterDesc, Icons.Outlined.SwapHoriz, "tile_converter"),
        CodingToolTile(CodingSection.SQL_ASSISTANT, strings.sqlTitle, strings.sqlDesc, Icons.Outlined.Storage, "tile_sql"),
        CodingToolTile(CodingSection.REGEX_ASSISTANT, strings.regexTitle, strings.regexDesc, Icons.Outlined.FindReplace, "tile_regex"),
        CodingToolTile(CodingSection.API_ASSISTANT, strings.apiTitle, strings.apiDesc, Icons.Outlined.Api, "tile_api"),
        CodingToolTile(CodingSection.PROJECT_ASSISTANT, strings.projectTitle, strings.projectDesc, Icons.Outlined.AccountTree, "tile_project"),
        CodingToolTile(CodingSection.HISTORY, strings.historyTitle, strings.historyDesc, Icons.Outlined.History, "tile_history"),
        CodingToolTile(CodingSection.SAVED_CODE, strings.savedCodeTitle, strings.savedCodeDesc, Icons.Outlined.BookmarkBorder, "tile_saved")
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = cs.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = strings.studioTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = cs.onPrimaryContainer
                            )
                            Text(
                                text = strings.studioSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onPrimaryContainer
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenSection(CodingSection.GENERATOR) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_open_generator_btn")
                        ) {
                            Text(strings.generatorTitle)
                        }
                        OutlinedButton(
                            onClick = { onOpenSection(CodingSection.HISTORY) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("${strings.historyTitle} (${state.historyRecords.size})")
                        }
                    }
                }
            }
        }

        item {
            CodingSafetyStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError
            )
        }

        item {
            CodingChipSelectorRow(
                title = "Active Language (${state.capabilities.supportedLanguages.size} supported)",
                options = state.capabilities.supportedLanguages,
                selected = state.selectedLanguage,
                onSelect = onSelectLanguage
            )
        }

        item {
            Text("Coding Studio Modules", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { tile ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 112.dp)
                                    .testTag(tile.testTag)
                                    .clickable { onOpenSection(tile.section) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = tile.title,
                                        tint = cs.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = tile.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = tile.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun CodeGeneratorScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onPromptChange: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectFramework: (String) -> Unit,
    onSelectPlatform: (String) -> Unit,
    onGenerate: () -> Unit,
    onCopy: (String) -> Unit,
    onSaveSnippet: (String, String, String, String) -> Unit,
    onSendToTool: (CodingSection, String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CodingSafetyStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError
            )
        }
        item {
            OutlinedTextField(
                value = state.generatorPrompt,
                onValueChange = onPromptChange,
                label = { Text("What code do you want to generate?") },
                placeholder = { Text("Describe the screen, function, API, or script...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generator_prompt_input")
            )
        }
        item {
            Text("Quick Examples", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CodingCatalog.generatorExamples.forEach { (label, promptText) ->
                    AssistChip(
                        onClick = { onPromptChange(promptText) },
                        label = { Text(label) }
                    )
                }
            }
        }
        item {
            CodingChipSelectorRow(
                title = "Programming Language",
                options = state.capabilities.supportedLanguages,
                selected = state.selectedLanguage,
                onSelect = onSelectLanguage
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Framework",
                options = CodingCatalog.frameworksByPlatform,
                selected = state.selectedFramework,
                onSelect = onSelectFramework
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Target Platform",
                options = CodingCatalog.platforms,
                selected = state.selectedPlatform,
                onSelect = onSelectPlatform
            )
        }
        item {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(state.busyLabel, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onGenerate,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("generate_code_submit_btn")
                ) {
                    Text("Generate Code")
                }
                if (state.generateResult != null) {
                    OutlinedButton(
                        onClick = onGenerate,
                        enabled = !state.isBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Regenerate")
                    }
                }
            }
        }
        val res = state.generateResult
        if (res != null && res.generatedCode.isNotBlank()) {
            item {
                CodeDisplayCard(
                    title = res.title.ifBlank { "Generated ${res.language}" },
                    language = res.language,
                    code = res.generatedCode,
                    executionBadge = "Generated — Not Executed",
                    onCopy = onCopy,
                    onSaveSnippet = {
                        onSaveSnippet(res.title, res.language, res.framework, res.generatedCode)
                    },
                    secondaryActions = listOf(
                        "Explain Code" to { onSendToTool(CodingSection.EXPLAINER, res.generatedCode, res.language) },
                        "Review Code" to { onSendToTool(CodingSection.REVIEWER, res.generatedCode, res.language) },
                        "Refactor" to { onSendToTool(CodingSection.REFACTOR, res.generatedCode, res.language) },
                        "Debug" to { onSendToTool(CodingSection.DEBUGGER, res.generatedCode, res.language) }
                    )
                )
            }
            if (res.explanation.isNotBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Explanation", style = MaterialTheme.typography.titleSmall)
                            Text(res.explanation, style = MaterialTheme.typography.bodySmall)
                            if (res.frameworkDisclaimer.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    res.frameworkDisclaimer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CodeExplainerScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onCodeChange: (String) -> Unit,
    onFormatDraft: () -> Unit,
    onPickFile: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectStyle: (CodingExplainStyle) -> Unit,
    onExplain: () -> Unit,
    onCopy: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CodingSafetyStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError
            )
        }
        item {
            CodingCodeInputBox(
                label = "Source Code to Explain",
                value = state.sharedCodeInput,
                onValueChange = onCodeChange,
                onFormat = onFormatDraft,
                onPickFile = onPickFile
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Language",
                options = state.capabilities.supportedLanguages,
                selected = state.selectedLanguage,
                onSelect = onSelectLanguage
            )
        }
        item {
            Text("Explanation Style", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CodingExplainStyle.entries.forEach { style ->
                    FilterChip(
                        selected = state.explainStyle == style,
                        onClick = { onSelectStyle(style) },
                        label = { Text(style.label) }
                    )
                }
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onExplain,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("explain_code_submit_btn")
            ) {
                Text("Explain Code")
            }
        }
        val res = state.explainResult
        if (res != null) {
            item {
                CodeDisplayCard(
                    title = "Original Code (Unmodified)",
                    language = res.language.ifBlank { state.selectedLanguage },
                    code = res.originalCode.ifBlank { state.sharedCodeInput },
                    executionBadge = "Original Input",
                    onCopy = onCopy
                )
            }
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Summary (${res.explainStyle})", style = MaterialTheme.typography.titleSmall)
                        if (res.summary.isNotBlank()) Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                        if (res.explanation.isNotBlank()) Text(res.explanation, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { BulletSectionCard("Line-by-Line Breakdown", res.lineBreakdown) }
            item { BulletSectionCard("Function-by-Function Breakdown", res.functionBreakdown) }
            item { BulletSectionCard("Variables & State", res.variableNotes) }
            item { BulletSectionCard("Architecture Notes", res.architectureNotes) }
        }
    }
}
