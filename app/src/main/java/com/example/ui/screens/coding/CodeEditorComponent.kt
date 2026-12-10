package com.example.ui.screens.coding

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.coding.CodeSyntaxTokenKind
import com.example.coding.CodingCapabilities
import com.example.coding.CodingDomainHelpers
import com.example.data.CodingStudioStrings

@Composable
fun CodingSafetyStatusBanner(
    capabilities: CodingCapabilities,
    isBackendConfigured: Boolean,
    strings: CodingStudioStrings,
    errorMessage: String?,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = if (capabilities.aiCodingAvailable) cs.primaryContainer else cs.secondaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coding_capability_banner")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (capabilities.aiCodingAvailable) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = if (capabilities.aiCodingAvailable) cs.onPrimaryContainer else cs.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (capabilities.aiCodingAvailable) strings.aiConnectedBadge
                        else if (isBackendConfigured) strings.aiNotConfiguredBadge
                        else "Backend Not Configured — AI coding requests require server provider keys",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (capabilities.aiCodingAvailable) cs.onPrimaryContainer else cs.onSecondaryContainer
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = strings.notExecutedBadge,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                color = cs.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coding_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = cs.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss error",
                            tint = cs.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CodeDisplayCard(
    title: String,
    language: String,
    code: String,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    executionBadge: String = "Not Executed",
    onSaveSnippet: (() -> Unit)? = null,
    onFormatCode: (() -> Unit)? = null,
    onApplyManually: (() -> Unit)? = null,
    secondaryActions: List<Pair<String, () -> Unit>> = emptyList()
) {
    val cs = MaterialTheme.colorScheme
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val matchingLines = remember(code, searchQuery) {
        CodingDomainHelpers.searchCodeLines(code, searchQuery)
    }
    val lines = remember(code) { code.replace("\r\n", "\n").lines() }

    val highlightedText: AnnotatedString = remember(code, searchQuery, cs) {
        val spans = CodingDomainHelpers.tokenizeForHighlighting(code, searchQuery)
        buildAnnotatedString {
            append(code)
            for (span in spans) {
                if (span.start < 0 || span.endExclusive > code.length || span.start >= span.endExclusive) continue
                val style = when (span.kind) {
                    CodeSyntaxTokenKind.KEYWORD -> SpanStyle(color = cs.primary, fontWeight = FontWeight.SemiBold)
                    CodeSyntaxTokenKind.STRING -> SpanStyle(color = cs.tertiary)
                    CodeSyntaxTokenKind.COMMENT -> SpanStyle(color = cs.onSurfaceVariant)
                    CodeSyntaxTokenKind.NUMBER -> SpanStyle(color = cs.secondary)
                    CodeSyntaxTokenKind.SEARCH_HIT -> SpanStyle(
                        background = cs.tertiaryContainer,
                        color = cs.onTertiaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    CodeSyntaxTokenKind.PLAIN -> SpanStyle()
                }
                addStyle(style, span.start, span.endExclusive)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "$language • ${lines.size} lines • $executionBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showSearch = !showSearch },
                        modifier = Modifier.testTag("code_search_toggle")
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search inside code")
                    }
                    if (onFormatCode != null) {
                        IconButton(onClick = onFormatCode, modifier = Modifier.testTag("code_format_button")) {
                            Icon(Icons.Outlined.AutoFixHigh, contentDescription = "Format code")
                        }
                    }
                    if (onSaveSnippet != null) {
                        IconButton(onClick = onSaveSnippet, modifier = Modifier.testTag("code_save_button")) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save code snippet")
                        }
                    }
                    IconButton(
                        onClick = { onCopy(code) },
                        modifier = Modifier.testTag("code_copy_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy code")
                    }
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search code") },
                    singleLine = true,
                    supportingText = {
                        if (searchQuery.isNotBlank()) {
                            Text(
                                if (matchingLines.isEmpty()) "No matching lines"
                                else "${matchingLines.size} line(s): ${matchingLines.take(6).joinToString(", ")}"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("code_search_input")
                )
            }

            Surface(
                color = cs.surfaceContainerLowest,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .background(cs.surfaceContainerLow, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        lines.indices.forEach { idx ->
                            val lineNum = idx + 1
                            val isHit = lineNum in matchingLines
                            Text(
                                text = lineNum.toString(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = if (isHit) cs.primary else cs.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = highlightedText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = cs.onSurface
                    )
                }
            }

            if (onApplyManually != null || secondaryActions.isNotEmpty()) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onApplyManually != null) {
                        AssistChip(
                            onClick = onApplyManually,
                            label = { Text("Apply Manually") },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = cs.primaryContainer,
                                labelColor = cs.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("apply_manually_chip")
                        )
                    }
                    secondaryActions.forEach { (label, action) ->
                        AssistChip(onClick = action, label = { Text(label) })
                    }
                }
            }
        }
    }
}

@Composable
fun CodeCompareCard(
    originalTitle: String,
    updatedTitle: String,
    language: String,
    originalCode: String,
    updatedCode: String,
    onCopy: (String) -> Unit,
    onApplyManually: (() -> Unit)? = null,
    onSaveUpdated: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(1) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(originalTitle) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(updatedTitle) }
            )
        }
        if (selectedTab == 0) {
            CodeDisplayCard(
                title = originalTitle,
                language = language,
                code = originalCode.ifBlank { "// Original code was not provided" },
                executionBadge = "Original Input (Preserved)",
                onCopy = onCopy
            )
        } else {
            CodeDisplayCard(
                title = updatedTitle,
                language = language,
                code = updatedCode,
                executionBadge = "Suggested Output — Not Executed",
                onCopy = onCopy,
                onSaveSnippet = onSaveUpdated,
                onApplyManually = onApplyManually
            )
        }
    }
}

@Composable
fun CodingChipSelectorRow(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { item ->
                FilterChip(
                    selected = selected == item,
                    onClick = { onSelect(item) },
                    label = { Text(item) }
                )
            }
        }
    }
}

@Composable
fun BulletSectionCard(
    title: String,
    items: List<String>,
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    if (items.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            items.forEach { item ->
                Text("• $item", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun CodingCodeInputBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onFormat: () -> Unit,
    modifier: Modifier = Modifier,
    onPickFile: (() -> Unit)? = null,
    minLines: Int = 5
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onPickFile != null) {
                    TextButton(onClick = onPickFile, modifier = Modifier.testTag("pick_source_file_btn")) {
                        Text("Load File")
                    }
                }
                if (value.isNotBlank()) {
                    TextButton(onClick = onFormat, modifier = Modifier.testTag("format_draft_btn")) {
                        Text("Format")
                    }
                }
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("Paste source code here...") },
            minLines = minLines,
            maxLines = 12,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shared_code_input_field")
        )
    }
}
