package com.example.ui.screens.coding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.coding.CodingCatalog
import com.example.coding.CodingReviewFinding
import com.example.coding.CodingSeverity
import com.example.data.CodingStudioStrings
import com.example.viewmodel.CodingStudioUiState

@Composable
fun DebuggingAssistantScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onCodeChange: (String) -> Unit,
    onFormatDraft: () -> Unit,
    onErrorChange: (String) -> Unit,
    onStackTraceChange: (String) -> Unit,
    onBuildOutputChange: (String) -> Unit,
    onExpectedChange: (String) -> Unit,
    onActualChange: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onRunDebug: () -> Unit,
    onApplyManually: (String, String) -> Unit,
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
                title = "Language",
                options = state.capabilities.supportedLanguages,
                selected = state.selectedLanguage,
                onSelect = onSelectLanguage
            )
        }
        item {
            CodingCodeInputBox(
                label = "Source Code (optional if stack trace provided)",
                value = state.sharedCodeInput,
                onValueChange = onCodeChange,
                onFormat = onFormatDraft,
                minLines = 4
            )
        }
        item {
            OutlinedTextField(
                value = state.debugErrorInput,
                onValueChange = onErrorChange,
                label = { Text("Error Message") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debug_error_input")
            )
        }
        item {
            OutlinedTextField(
                value = state.debugStackTraceInput,
                onValueChange = onStackTraceChange,
                label = { Text("Stack Trace") },
                minLines = 2,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = state.debugBuildOutputInput,
                onValueChange = onBuildOutputChange,
                label = { Text("Build / Compiler Output (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.debugExpectedBehavior,
                    onValueChange = onExpectedChange,
                    label = { Text("Expected behavior") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.debugActualBehavior,
                    onValueChange = onActualChange,
                    label = { Text("Actual behavior") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunDebug,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("debug_submit_btn")
            ) {
                Text("Analyze & Suggest Fix")
            }
        }
        val res = state.debugResult
        if (res != null) {
            item {
                BulletSectionCard("Likely Causes", res.likelyCauses)
            }
            if (res.problemExplanation.isNotBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Problem Explanation", style = MaterialTheme.typography.titleSmall)
                            Text(res.problemExplanation, style = MaterialTheme.typography.bodySmall)
                            if (res.fixedClaimDisclaimer.isNotBlank()) {
                                Text(
                                    res.fixedClaimDisclaimer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }
            if (res.correctedCode.isNotBlank()) {
                item {
                    CodeCompareCard(
                        originalTitle = "Original Code",
                        updatedTitle = "Suggested Fix (Unverified)",
                        language = res.language.ifBlank { state.selectedLanguage },
                        originalCode = res.originalCode.ifBlank { state.sharedCodeInput },
                        updatedCode = res.correctedCode,
                        onCopy = onCopy,
                        onApplyManually = { onApplyManually(res.correctedCode, res.language) },
                        onSaveUpdated = {
                            onSaveSnippet("Suggested Fix (${res.language})", res.language, state.selectedFramework, res.correctedCode)
                        }
                    )
                }
            }
            item { BulletSectionCard("Change Summary", res.changeSummary) }
            item {
                BulletSectionCard(
                    title = "Still Requires Build / Runtime Verification",
                    items = res.stillRequiresTesting,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            }
        }
    }
}

@Composable
fun CodeReviewScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onCodeChange: (String) -> Unit,
    onFormatDraft: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleFocusArea: (String) -> Unit,
    onRunReview: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusOptions = listOf("Bugs", "Security", "Performance", "Edge Cases", "Null Safety", "Readability", "Maintainability")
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
                label = "Source Code for Static AI Review",
                value = state.sharedCodeInput,
                onValueChange = onCodeChange,
                onFormat = onFormatDraft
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
            Text("Review Focus Areas", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.padding(top = 4.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                focusOptions.forEach { area ->
                    FilterChip(
                        selected = area in state.reviewFocusAreas,
                        onClick = { onToggleFocusArea(area) },
                        label = { Text(area) }
                    )
                }
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunReview,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("review_submit_btn")
            ) {
                Text("Run Static Code Review")
            }
        }
        val res = state.reviewResult
        if (res != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Review Summary (${state.reviewFindings.size} findings)", style = MaterialTheme.typography.titleSmall)
                        Text(res.overallSummary, style = MaterialTheme.typography.bodySmall)
                        if (res.speculativeNote.isNotBlank()) {
                            Text(
                                res.speculativeNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            items(state.reviewFindings) { finding ->
                ReviewFindingCard(finding)
            }
        }
    }
}

@Composable
private fun ReviewFindingCard(finding: CodingReviewFinding) {
    val cs = MaterialTheme.colorScheme
    val container = when (finding.severity) {
        CodingSeverity.CRITICAL, CodingSeverity.HIGH -> cs.errorContainer
        CodingSeverity.MEDIUM -> cs.tertiaryContainer
        CodingSeverity.LOW, CodingSeverity.SUGGESTION -> cs.surfaceContainerLow
    }
    val content = when (finding.severity) {
        CodingSeverity.CRITICAL, CodingSeverity.HIGH -> cs.onErrorContainer
        CodingSeverity.MEDIUM -> cs.onTertiaryContainer
        CodingSeverity.LOW, CodingSeverity.SUGGESTION -> cs.onSurface
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = container),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${finding.severity.label.uppercase()} • ${finding.category}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = content
                )
                if (finding.isSpeculative) {
                    Text(
                        text = "Speculative — Verify",
                        style = MaterialTheme.typography.labelSmall,
                        color = content
                    )
                }
            }
            Text(finding.title, style = MaterialTheme.typography.titleSmall, color = content)
            if (!finding.lineHint.isNullOrBlank()) {
                Text("Location: ${finding.lineHint}", style = MaterialTheme.typography.labelSmall, color = content)
            }
            Text(finding.explanation, style = MaterialTheme.typography.bodySmall, color = content)
            if (finding.whyItMatters.isNotBlank()) {
                Text("Why it matters: ${finding.whyItMatters}", style = MaterialTheme.typography.bodySmall, color = content)
            }
            if (!finding.suggestedFix.isNullOrBlank()) {
                Text("Suggested improvement: ${finding.suggestedFix}", style = MaterialTheme.typography.bodySmall, color = content)
            }
        }
    }
}

@Composable
fun CodeRefactoringScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onCodeChange: (String) -> Unit,
    onFormatDraft: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleGoal: (String) -> Unit,
    onRunRefactor: () -> Unit,
    onApplyManually: (String, String) -> Unit,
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
            CodingCodeInputBox(
                label = "Original Code to Refactor",
                value = state.sharedCodeInput,
                onValueChange = onCodeChange,
                onFormat = onFormatDraft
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
            Text("Refactoring Goals", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.padding(top = 4.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CodingCatalog.refactorGoals.forEach { goal ->
                    FilterChip(
                        selected = goal in state.refactorGoals,
                        onClick = { onToggleGoal(goal) },
                        label = { Text(goal) }
                    )
                }
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunRefactor,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("refactor_submit_btn")
            ) {
                Text("Refactor Code")
            }
        }
        val res = state.refactorResult
        if (res != null && res.refactoredCode.isNotBlank()) {
            item {
                CodeCompareCard(
                    originalTitle = "Original Code",
                    updatedTitle = "Refactored Code",
                    language = res.language.ifBlank { state.selectedLanguage },
                    originalCode = res.originalCode.ifBlank { state.sharedCodeInput },
                    updatedCode = res.refactoredCode,
                    onCopy = onCopy,
                    onApplyManually = { onApplyManually(res.refactoredCode, res.language) },
                    onSaveUpdated = {
                        onSaveSnippet("Refactored (${res.language})", res.language, state.selectedFramework, res.refactoredCode)
                    }
                )
            }
            item { BulletSectionCard("Change Summary", res.changeSummary) }
            item {
                BulletSectionCard(
                    title = "Potential Behavior Changes",
                    items = res.potentialBehaviorChanges,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            }
        }
    }
}

@Composable
fun CodeConverterScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onCodeChange: (String) -> Unit,
    onFormatDraft: () -> Unit,
    onSourceLanguage: (String) -> Unit,
    onTargetLanguage: (String) -> Unit,
    onSourceFramework: (String) -> Unit,
    onTargetFramework: (String) -> Unit,
    onRunConvert: () -> Unit,
    onApplyManually: (String, String) -> Unit,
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
            CodingCodeInputBox(
                label = "Source Code to Convert",
                value = state.sharedCodeInput,
                onValueChange = onCodeChange,
                onFormat = onFormatDraft
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Source Language",
                options = state.capabilities.supportedLanguages,
                selected = state.convertSourceLanguage,
                onSelect = onSourceLanguage
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Target Language",
                options = state.capabilities.supportedLanguages,
                selected = state.convertTargetLanguage,
                onSelect = onTargetLanguage
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Source Framework",
                options = CodingCatalog.frameworksByPlatform,
                selected = state.convertSourceFramework,
                onSelect = onSourceFramework
            )
        }
        item {
            CodingChipSelectorRow(
                title = "Target Framework",
                options = CodingCatalog.frameworksByPlatform,
                selected = state.convertTargetFramework,
                onSelect = onTargetFramework
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onSourceLanguage("Java")
                        onTargetLanguage("Kotlin")
                    }
                ) { Text("Java → Kotlin") }
                OutlinedButton(
                    onClick = {
                        onSourceLanguage("JavaScript")
                        onTargetLanguage("TypeScript")
                    }
                ) { Text("JS → TS") }
                OutlinedButton(
                    onClick = {
                        onSourceLanguage("HTML")
                        onTargetLanguage("TypeScript")
                        onTargetFramework("React")
                    }
                ) { Text("HTML → JSX") }
            }
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onRunConvert,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("convert_submit_btn")
            ) {
                Text("Convert ${state.convertSourceLanguage} → ${state.convertTargetLanguage}")
            }
        }
        val res = state.convertResult
        if (res != null && res.convertedCode.isNotBlank()) {
            item {
                CodeCompareCard(
                    originalTitle = "Original (${res.sourceLanguage})",
                    updatedTitle = "Converted (${res.targetLanguage})",
                    language = res.targetLanguage,
                    originalCode = res.originalCode.ifBlank { state.sharedCodeInput },
                    updatedCode = res.convertedCode,
                    onCopy = onCopy,
                    onApplyManually = { onApplyManually(res.convertedCode, res.targetLanguage) },
                    onSaveUpdated = {
                        onSaveSnippet("${res.sourceLanguage} to ${res.targetLanguage}", res.targetLanguage, res.targetFramework, res.convertedCode)
                    }
                )
            }
            if (res.conversionDisclaimer.isNotBlank()) {
                item {
                    BulletSectionCard("Conversion Disclaimer", listOf(res.conversionDisclaimer))
                }
            }
            item { BulletSectionCard("Incompatible Features", res.incompatibleFeatures) }
            item { BulletSectionCard("Manual Changes Required", res.manualChangesRequired) }
        }
    }
}
