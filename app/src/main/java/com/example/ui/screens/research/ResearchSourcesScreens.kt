package com.example.ui.screens.research

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ResearchStudioStrings
import com.example.research.ResearchDomainHelpers
import com.example.research.ResearchSource
import com.example.research.SourceType
import com.example.viewmodel.ResearchStudioUiState

@Composable
fun SourceDetailsScreen(
    source: ResearchSource?,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onToggleSave: (ResearchSource) -> Unit,
    onCopyText: (String) -> Unit,
    onUseInResearch: (ResearchSource) -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("source_details_back_btn")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Source Verification", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        if (source == null) {
            Text("Select a retrieved or saved source to inspect verification details.", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("[${source.citationKey}] ${source.sourceType.label}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(source.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                DetailRow("Publisher", source.publisher)
                DetailRow("Provider", "${source.providerId} (${source.providerCategory})")
                DetailRow("Publication Date", source.publishedAt ?: "Not provided by source")
                DetailRow("Retrieved At", source.retrievedAt.ifBlank { "Unknown" })
                DetailRow("Topic", source.researchTopic.ifBlank { "General" })
                DetailRow("Full URL", source.url)
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(12.dp)) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Reliability & Verification Note", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(source.reliabilityNote, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Extracted Snippet / Excerpt", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(source.excerpt.ifBlank { "No excerpt available." }, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (ResearchDomainHelpers.validateHttpUrl(source.url)) {
                Button(
                    onClick = { uriHandler.openUri(source.url) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("source_detail_open_url")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.openUrlAction)
                }
            }
            OutlinedButton(
                onClick = { onToggleSave(source) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("source_detail_bookmark")
            ) {
                Icon(
                    imageVector = if (source.isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (source.isSaved) strings.removeSourceAction else strings.saveSourceAction)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onCopyText("${source.title}\n${source.publisher}\n${source.url}") },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.copyCitationAction)
            }
            OutlinedButton(
                onClick = { onUseInResearch(source) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Use in Research")
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun SourceComparisonScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onToggleSelectSource: (String) -> Unit,
    onRunComparison: () -> Unit,
    modifier: Modifier = Modifier
) {
    val comparison = state.comparison
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("comparison_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(strings.researchComparisonTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        if (state.sources.isNotEmpty()) {
            item {
                Text("Select Sources to Compare", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            items(state.sources, key = { it.id }) { src ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = src.id in state.comparedSourceIds,
                        onCheckedChange = { onToggleSelectSource(src.id) }
                    )
                    Text(
                        text = "[${src.citationKey}] ${src.title} (${src.publisher})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Button(
                    onClick = onRunComparison,
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("run_comparison_btn")
                ) {
                    Icon(Icons.Outlined.CompareArrows, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Compare Selected Sources")
                }
            }
        }

        if (comparison != null) {
            item { ComparisonSectionCard("Common Findings", comparison.commonFindings) }
            item { ComparisonSectionCard("Conflicting Information", comparison.conflictingInformation, isWarning = true) }
            item { ComparisonSectionCard("Different Claims & Perspectives", comparison.differentClaims) }
            item { ComparisonSectionCard("Publication Dates & Freshness", comparison.publicationDatesSummary) }
            item { ComparisonSectionCard("Evidence Quality Notes", comparison.evidenceQualityNotes) }
            item { ComparisonSectionCard("Missing Information & Gaps", comparison.missingInformation) }
        } else {
            item {
                Text(
                    text = "Run Quick or Deep Research with 2+ sources (or attach documents) to compare agreements, conflicts, and date gaps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ComparisonSectionCard(
    title: String,
    items: List<String>,
    isWarning: Boolean = false
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isWarning && items.isNotEmpty()) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            if (items.isEmpty()) {
                Text("None identified.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                items.forEach { bullet ->
                    Text("• $bullet", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }
    }
}

@Composable
fun SavedSourcesScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onInspectSource: (ResearchSource) -> Unit,
    onRemoveSource: (String) -> Unit,
    onUseInResearch: (ResearchSource) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedType by remember { mutableStateOf<SourceType?>(null) }
    val filtered = state.savedSources.filter { src ->
        val matchesType = selectedType == null || src.sourceType == selectedType
        val q = state.savedSourceSearchQuery.trim()
        val matchesQuery = q.isEmpty() ||
            src.title.contains(q, ignoreCase = true) ||
            src.publisher.contains(q, ignoreCase = true) ||
            src.researchTopic.contains(q, ignoreCase = true)
        matchesType && matchesQuery
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("saved_sources_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(strings.savedSourcesTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        item {
            OutlinedTextField(
                value = state.savedSourceSearchQuery,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                label = { Text("Filter bookmarked sources...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("saved_sources_search_input")
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(selected = selectedType == null, onClick = { selectedType = null }, label = { Text("All") })
                SourceType.entries.forEach { st ->
                    FilterChip(selected = selectedType == st, onClick = { selectedType = st }, label = { Text(st.label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.noSavedSourcesTitle, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(strings.noSavedSourcesSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { src ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(src.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${src.publisher} · ${src.sourceType.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(src.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onInspectSource(src) }) { Text("Details") }
                            OutlinedButton(onClick = { onUseInResearch(src) }) { Text("Use") }
                            IconButton(onClick = { onRemoveSource(src.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove bookmark")
                            }
                        }
                    }
                }
            }
        }
    }
}
