package com.example.ui.screens.research

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ResearchStudioStrings
import com.example.research.DocumentExtractionStatus
import com.example.research.ResearchCapabilities
import com.example.research.ResearchDomainHelpers
import com.example.research.ResearchSource
import com.example.research.ResearchUploadedDocument
import com.example.research.SourceType

@Composable
fun ResearchCapabilityBanner(
    capabilities: ResearchCapabilities,
    isBackendConfigured: Boolean,
    strings: ResearchStudioStrings,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val live = isBackendConfigured && capabilities.liveWebSearchAvailable
    val containerColor = if (live) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
    }
    val contentColor = if (live) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (live) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("research_capability_banner")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (live) Icons.Outlined.Verified else Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (live) strings.liveSearchConnectedBadge else strings.noLiveSearchBanner,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                }
                TextButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_capabilities_button")
                ) {
                    Text("Check")
                }
            }
            if (capabilities.searchProviders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = capabilities.searchProviders.joinToString(" · ") {
                        "${it.displayName}: ${if (it.available) "Ready" else it.configurationStatus}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun ResearchSourceCard(
    source: ResearchSource,
    strings: ResearchStudioStrings,
    onInspect: () -> Unit,
    onOpenUrl: () -> Unit,
    onToggleSave: () -> Unit,
    onCopyCitation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (source.sourceType) {
        SourceType.OFFICIAL -> MaterialTheme.colorScheme.primary
        SourceType.ACADEMIC -> MaterialTheme.colorScheme.tertiary
        SourceType.NEWS -> MaterialTheme.colorScheme.secondary
        SourceType.EDUCATIONAL -> MaterialTheme.colorScheme.primary
        SourceType.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("research_source_card_${source.citationKey}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "[${source.citationKey}] ${source.sourceType.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCopyCitation,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("copy_citation_${source.citationKey}")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = strings.copyCitationAction)
                    }
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bookmark_source_${source.citationKey}")
                    ) {
                        Icon(
                            imageVector = if (source.isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (source.isSaved) strings.removeSourceAction else strings.saveSourceAction,
                            tint = if (source.isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = source.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(source.publisher)
                    source.publishedAt?.let { append(" · Published $it") }
                    append(" · Provider: ${source.providerId}")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (source.excerpt.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = source.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = source.reliabilityNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (ResearchDomainHelpers.validateHttpUrl(source.url)) {
                    TextButton(
                        onClick = onOpenUrl,
                        modifier = Modifier.testTag("open_source_url_${source.citationKey}")
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open")
                    }
                }
            }
        }
    }
}

@Composable
fun ResearchDocumentBadgeCard(
    doc: ResearchUploadedDocument,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isReadable = doc.extractionStatus == DocumentExtractionStatus.EXTRACTED ||
        doc.extractionStatus == DocumentExtractionStatus.PARTIAL
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isReadable) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = if (isReadable) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                contentDescription = doc.extractionStatus.label,
                tint = if (isReadable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "[${doc.citationKey}] ${doc.name} (${doc.extractionStatus.label})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = doc.extractionNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onRemove != null) {
                TextButton(onClick = onRemove) {
                    Text("Remove")
                }
            }
        }
    }
}

@Composable
fun ResearchCitationBadgeRow(
    verifiedKeys: List<String>,
    unverifiedKeys: List<String>,
    modifier: Modifier = Modifier
) {
    if (verifiedKeys.isEmpty() && unverifiedKeys.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        verifiedKeys.take(6).forEach { key ->
            AssistChip(
                onClick = {},
                enabled = false,
                label = { Text("[$key] Verified") },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Verified,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )
        }
        unverifiedKeys.take(3).forEach { key ->
            AssistChip(
                onClick = {},
                enabled = false,
                label = { Text("[$key] Unverified") },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            )
        }
    }
}
