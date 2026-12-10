package com.example.ui.screens.coding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.coding.CodingCatalog
import com.example.coding.CodingDomainHelpers
import com.example.data.CodingStudioStrings
import com.example.viewmodel.CodingStudioUiState

@Composable
fun SqlAssistantScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onPromptChange: (String) -> Unit,
    onDialectChange: (String) -> Unit,
    onTaskChange: (String) -> Unit,
    onSchemaOrQueryChange: (String) -> Unit,
    onRunSql: () -> Unit,
    onCopy: (String) -> Unit,
    onSaveSnippet: (String, String, String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val liveWarnings = CodingDomainHelpers.detectDestructiveSql(state.sqlSchemaOrQueryInput)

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
            CodingChipSelectorRow(
                title = "SQL Dialect",
                options = CodingCatalog.sqlDialects,
                selected = state.sqlDialect,
                onSelect = onDialectChange
            )
        }
        item {
            CodingChipSelectorRow(
                title = "SQL Task",
                options = CodingCatalog.sqlTasks,
                selected = state.sqlTaskKind,
                onSelect = onTaskChange
            )
        }
        item {
            OutlinedTextField(
                value = state.sqlPrompt,
                onValueChange = onPromptChange,
                label = { Text("Describe query, schema, or database error") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sql_prompt_input")
            )
        }
        item {
            OutlinedTextField(
                value = state.sqlSchemaOrQueryInput,
                onValueChange = onSchemaOrQueryChange,
                label = { Text("Existing Schema / SQL Query (optional)") },
                minLines = 4,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (liveWarnings.isNotEmpty()) {
            item {
                BulletSectionCard(
                    title = "Destructive SQL Warning (Auto-execution blocked)",
                    items = liveWarnings,
                    containerColor = cs.errorContainer
                )
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunSql,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sql_submit_btn")
            ) {
                Text("Run SQL Assistant")
            }
        }
        val res = state.sqlResult
        if (res != null) {
            if (res.safetyWarnings.isNotEmpty()) {
                item {
                    BulletSectionCard(
                        title = "SQL Safety Warnings (Execution Blocked)",
                        items = res.safetyWarnings,
                        containerColor = cs.errorContainer
                    )
                }
            }
            if (res.sqlOutput.isNotBlank()) {
                item {
                    CodeDisplayCard(
                        title = "${res.dialect} SQL (${res.taskKind})",
                        language = "SQL",
                        code = res.sqlOutput,
                        executionBadge = "Static SQL — Never Auto-Executed",
                        onCopy = onCopy,
                        onSaveSnippet = { onSaveSnippet("SQL (${res.dialect})", "SQL", res.dialect, res.sqlOutput) }
                    )
                }
            }
            if (res.explanation.isNotBlank()) {
                item { BulletSectionCard("Explanation", listOf(res.explanation)) }
            }
            item { BulletSectionCard("Index & Query Suggestions", res.indexSuggestions) }
        }
    }
}

@Composable
fun RegexAssistantScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onPromptChange: (String) -> Unit,
    onPatternChange: (String) -> Unit,
    onFlavorChange: (String) -> Unit,
    onSampleChange: (String) -> Unit,
    onCaseToggle: (Boolean) -> Unit,
    onTestLocally: () -> Unit,
    onRunRegexAi: () -> Unit,
    onCopy: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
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
            CodingChipSelectorRow(
                title = "Regex Flavor",
                options = CodingCatalog.regexFlavors,
                selected = state.regexFlavor,
                onSelect = onFlavorChange
            )
        }
        item {
            OutlinedTextField(
                value = state.regexPrompt,
                onValueChange = onPromptChange,
                label = { Text("Describe the pattern you need (for AI)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("regex_prompt_input")
            )
        }
        item {
            OutlinedTextField(
                value = state.regexPatternInput,
                onValueChange = onPatternChange,
                label = { Text("Regex Pattern") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("regex_pattern_input")
            )
        }
        item {
            OutlinedTextField(
                value = state.regexTestSampleInput,
                onValueChange = onSampleChange,
                label = { Text("Sample Test String (for Local Safe Matcher)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("regex_sample_input")
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Case-insensitive local test", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = state.regexCaseInsensitive,
                    onCheckedChange = onCaseToggle
                )
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onTestLocally,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("regex_local_test_btn")
                ) {
                    Text("Test Locally (Safe)")
                }
                Button(
                    onClick = onRunRegexAi,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("regex_ai_submit_btn")
                ) {
                    Text("Ask AI Regex")
                }
            }
        }
        val local = state.localRegexTestResult
        if (local != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (!local.validPattern) cs.errorContainer
                        else if (local.matched) cs.primaryContainer
                        else cs.surfaceContainerHigh
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_regex_result_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Local Safe Regex Matcher Result (Verified on device)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (!local.validPattern) {
                            Text(local.errorMessage ?: "Invalid regex", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text(
                                if (local.matched) "Matched (${local.matchSegments.size} hit(s))" else "Did not match sample text",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (local.matchSegments.isNotEmpty()) {
                                Text(
                                    "Hits: ${local.matchSegments.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
        val res = state.regexResult
        if (res != null) {
            if (res.pattern.isNotBlank()) {
                item {
                    CodeDisplayCard(
                        title = "AI Suggested Pattern (${res.flavor})",
                        language = "Regex",
                        code = res.pattern,
                        executionBadge = "AI Suggestion",
                        onCopy = onCopy
                    )
                }
            }
            if (res.explanation.isNotBlank()) {
                item { BulletSectionCard("AI Regex Explanation", listOf(res.explanation)) }
            }
            if (res.testExamples.isNotEmpty()) {
                item {
                    BulletSectionCard(
                        "AI Example Cases (Verify locally above)",
                        res.testExamples.map { "${if (it.shouldMatch) "[Match]" else "[No Match]"} ${it.sample} — ${it.note}" }
                    )
                }
            }
            item { BulletSectionCard("Edge Cases", res.edgeCases) }
        }
    }
}

@Composable
fun ApiAssistantScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onPromptChange: (String) -> Unit,
    onTaskChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onAuthPatternChange: (String) -> Unit,
    onEndpointOrErrorChange: (String) -> Unit,
    onRunApi: () -> Unit,
    onCopy: (String) -> Unit,
    onSaveSnippet: (String, String, String, String) -> Unit,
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
            CodingChipSelectorRow(
                title = "API Task",
                options = CodingCatalog.apiTasks,
                selected = state.apiTaskKind,
                onSelect = onTaskChange
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Client / Server Language",
                options = state.capabilities.supportedLanguages,
                selected = state.selectedLanguage,
                onSelect = onLanguageChange
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Authentication Pattern",
                options = CodingCatalog.authPatterns,
                selected = state.apiAuthPattern,
                onSelect = onAuthPatternChange
            )
        }
        item {
            OutlinedTextField(
                value = state.apiPrompt,
                onValueChange = onPromptChange,
                label = { Text("Describe endpoint, contract, or API issue") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_prompt_input")
            )
        }
        item {
            OutlinedTextField(
                value = state.apiEndpointOrErrorInput,
                onValueChange = onEndpointOrErrorChange,
                label = { Text("Endpoint URL, Spec, or API Error Payload (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunApi,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("api_submit_btn")
            ) {
                Text("Generate API Solution")
            }
        }
        val res = state.apiResult
        if (res != null) {
            if (res.secretPlaceholderNotice.isNotBlank()) {
                item { BulletSectionCard("Security & Secret Handling", listOf(res.secretPlaceholderNotice)) }
            }
            if (res.endpointSummary.isNotBlank()) {
                item { BulletSectionCard("Summary", listOf(res.endpointSummary)) }
            }
            if (res.codeOrSpec.isNotBlank()) {
                item {
                    CodeDisplayCard(
                        title = "${res.taskKind} (${res.language})",
                        language = res.language,
                        code = res.codeOrSpec,
                        executionBadge = "Static Example — Placeholders Only",
                        onCopy = onCopy,
                        onSaveSnippet = { onSaveSnippet("API ${res.taskKind}", res.language, state.apiAuthPattern, res.codeOrSpec) }
                    )
                }
            }
            if (res.requestExample.isNotBlank()) {
                item {
                    CodeDisplayCard(
                        title = "Request JSON Example",
                        language = "JSON",
                        code = res.requestExample,
                        executionBadge = "Schema Example",
                        onCopy = onCopy
                    )
                }
            }
            if (res.responseExample.isNotBlank()) {
                item {
                    CodeDisplayCard(
                        title = "Response JSON Example",
                        language = "JSON",
                        code = res.responseExample,
                        executionBadge = "Schema Example",
                        onCopy = onCopy
                    )
                }
            }
            if (res.authNotes.isNotBlank()) {
                item { BulletSectionCard("Authentication Notes", listOf(res.authNotes)) }
            }
        }
    }
}

@Composable
fun ProjectAssistantScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onDescriptionChange: (String) -> Unit,
    onStackChange: (String) -> Unit,
    onRequestedFilePathChange: (String) -> Unit,
    onAttachProjectFile: () -> Unit,
    onRemoveSuppliedFile: (String) -> Unit,
    onRunProjectPlan: () -> Unit,
    onCopy: (String) -> Unit,
    onSaveSnippet: (String, String, String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stackOptions = listOf(
        "Kotlin + Jetpack Compose",
        "TypeScript + Express + PostgreSQL",
        "React + Next.js",
        "Python + FastAPI",
        "Flutter + Dart",
        "Spring Boot + Java"
    )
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
            CodingChipSelectorRow(
                title = "Target Stack",
                options = stackOptions,
                selected = state.projectTargetStack,
                onSelect = onStackChange
            )
        }
        item {
            OutlinedTextField(
                value = state.projectDescriptionInput,
                onValueChange = onDescriptionChange,
                label = { Text("Describe the project or architecture to plan") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_desc_input")
            )
        }
        item {
            OutlinedTextField(
                value = state.projectRequestedFilePath,
                onValueChange = onRequestedFilePathChange,
                label = { Text("Optional individual file to generate (e.g. src/auth/AuthRepo.kt)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onAttachProjectFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("project_attach_file_btn")
                ) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Attach Readable Project File (Optional)")
                }
                state.suppliedProjectFiles.forEach { file ->
                    Surface(
                        color = if (file.readable) MaterialTheme.colorScheme.surfaceContainerLow
                        else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!file.readable) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.path, style = MaterialTheme.typography.labelLarge)
                                Text(file.note, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onRemoveSuppliedFile(file.id) }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Remove attached file")
                            }
                        }
                    }
                }
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunProjectPlan,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("project_submit_btn")
            ) {
                Text("Generate Project Plan & Structure")
            }
        }
        val res = state.projectPlanResult
        if (res != null) {
            item {
                BulletSectionCard(
                    title = "${res.projectTitle} — Architecture",
                    items = listOf(res.architectureSummary, res.inspectionScopeNote).filter { it.isNotBlank() }
                )
            }
            if (res.fileTree.isNotEmpty()) {
                item {
                    CodeDisplayCard(
                        title = "Suggested File Tree",
                        language = "Text",
                        code = res.fileTree.joinToString("\n"),
                        executionBadge = "Plan Only",
                        onCopy = onCopy
                    )
                }
            }
            item { BulletSectionCard("Modules Plan", res.modulesPlan) }
            val genContent = res.generatedFileContent
            if (!genContent.isNullOrBlank()) {
                item {
                    CodeDisplayCard(
                        title = res.generatedFilePath ?: "Generated Project File",
                        language = state.selectedLanguage,
                        code = genContent,
                        executionBadge = "Generated File — Not Executed",
                        onCopy = onCopy,
                        onSaveSnippet = {
                            onSaveSnippet(res.generatedFilePath ?: res.projectTitle, state.selectedLanguage, state.projectTargetStack, genContent)
                        }
                    )
                }
            }
            item { BulletSectionCard("Dependency Notes", res.dependencyNotes) }
            item { BulletSectionCard("Setup Instructions", res.setupInstructions) }
            item { BulletSectionCard("Implementation Checklist", res.implementationChecklist) }
        }
    }
}
