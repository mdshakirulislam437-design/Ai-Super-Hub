package com.example.ui.screens.subtitle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SubtitleStudioStrings
import com.example.subtitle.SubtitleProjectBundle
import com.example.subtitle.SubtitleSegment
import com.example.subtitle.SubtitleStudioHelpers
import com.example.subtitle.SubtitleStyleConfig
import com.example.subtitle.SubtitleStylePresetId
import com.example.subtitle.SubtitleTrack
import com.example.video.VideoAspectRatio
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TextFontOption
import com.example.viewmodel.ProposedSubtitleChanges
import kotlin.math.roundToInt

@Composable
fun SubtitlePreviewStage(
    bundle: SubtitleProjectBundle?,
    track: SubtitleTrack?,
    playheadMs: Long,
    showSafeAreaGuide: Boolean = false,
    modifier: Modifier = Modifier
) {
    val aspect = VideoAspectRatio.fromWire(bundle?.aspectRatio).ratioFloat.coerceIn(0.5f, 2.2f)
    val style = track?.subtitleStyle ?: SubtitleStyleConfig.classic()
    val activeSegment = track?.subtitleSegments
        ?.firstOrNull { playheadMs >= it.startTime && playheadMs <= it.endTime }
        ?: track?.subtitleSegments?.firstOrNull()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(188.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1118))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1.25f)
                .fillMaxSize()
                .background(Color(0xFF151B26))
        ) {
            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val safeArea = SubtitleStudioHelpers.safeAreaBounds(bundle?.aspectRatio ?: "16:9")

            if (showSafeAreaGuide) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = ((safeArea.minX) * 100f).dp.coerceIn(8.dp, 24.dp),
                            vertical = ((safeArea.minY) * 90f).dp.coerceIn(8.dp, 24.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = Color(0x664ADE80),
                            shape = RoundedCornerShape(6.dp)
                        )
                )
            }

            if (activeSegment != null && activeSegment.text.isNotBlank()) {
                val posX = style.resolvedPositionX(bundle?.aspectRatio ?: "16:9")
                val posY = style.resolvedPositionY(bundle?.aspectRatio ?: "16:9")
                val xOff = ((posX - 0.5f) * boxW * 0.72f).roundToInt()
                val yOff = ((posY - 0.5f) * boxH * 0.78f).roundToInt()

                val isRtl = SubtitleStudioHelpers.isTextRtl(activeSegment.text, activeSegment.language)
                val fontFamily = when (style.fontFamily) {
                    TextFontOption.SERIF -> FontFamily.Serif
                    TextFontOption.MONO -> FontFamily.Monospace
                    TextFontOption.DISPLAY, TextFontOption.SANS -> FontFamily.SansSerif
                }
                val textAlign = when (style.alignment) {
                    TextAlignmentOption.START -> if (isRtl) TextAlign.End else TextAlign.Start
                    TextAlignmentOption.END -> if (isRtl) TextAlign.Start else TextAlign.End
                    TextAlignmentOption.CENTER -> TextAlign.Center
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(xOff, yOff) }
                        .padding(horizontal = 10.dp)
                        .clip(RoundedCornerShape(style.cornerRadiusDp.dp))
                        .background(Color(style.resolvedBackgroundColorArgb().toInt()))
                        .padding(
                            horizontal = style.paddingHorizontalDp.coerceIn(4f, 24f).dp,
                            vertical = style.paddingVerticalDp.coerceIn(2f, 16f).dp
                        )
                ) {
                    val baseSize = (style.fontSizeSp * 0.68f).coerceIn(11f, 30f)
                    val baseStyle = TextStyle(
                        color = Color(style.textColorArgb.toInt()),
                        fontSize = baseSize.sp,
                        lineHeight = (baseSize * style.lineSpacingMultiplier).sp,
                        fontFamily = fontFamily,
                        textDirection = TextDirection.Content,
                        fontWeight = if (style.preset == SubtitleStylePresetId.BOLD ||
                            style.preset == SubtitleStylePresetId.OUTLINE ||
                            style.preset == SubtitleStylePresetId.HIGHLIGHT ||
                            style.preset == SubtitleStylePresetId.KARAOKE
                        ) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        shadow = if (style.hasShadow) Shadow(Color(style.shadowColorArgb.toInt()), blurRadius = style.shadowRadius) else null
                    )

                    val words = activeSegment.wordTimings
                    if (style.preset == SubtitleStylePresetId.KARAOKE && !words.isNullOrEmpty()) {
                        val annotated = buildAnnotatedString {
                            words.forEachIndexed { idx, w ->
                                if (idx > 0) append(' ')
                                val isSpoken = playheadMs >= w.startTimeMs
                                withStyle(
                                    SpanStyle(
                                        color = if (isSpoken) Color(style.highlightColorArgb.toInt()) else Color(style.textColorArgb.toInt()),
                                        fontWeight = if (isSpoken) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                ) {
                                    append(w.word)
                                }
                            }
                        }
                        Text(
                            text = annotated,
                            textAlign = textAlign,
                            maxLines = style.maxLines.coerceIn(1, 5),
                            overflow = TextOverflow.Ellipsis,
                            style = baseStyle
                        )
                    } else {
                        Text(
                            text = activeSegment.text,
                            textAlign = textAlign,
                            maxLines = style.maxLines.coerceIn(1, 5),
                            overflow = TextOverflow.Ellipsis,
                            style = baseStyle
                        )
                    }
                }
            } else {
                Text(
                    text = SubtitleStudioHelpers.formatTimestampMs(playheadMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
fun SttProviderStatusCard(
    hasConfiguredProvider: Boolean,
    errorMessage: String?,
    strings: SubtitleStudioStrings,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (hasConfiguredProvider) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = if (hasConfiguredProvider) Icons.Outlined.CheckCircle else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = if (hasConfiguredProvider) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasConfiguredProvider) strings.sttConnectedBannerTitle else strings.sttUnavailableBannerTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = errorMessage?.takeIf { !hasConfiguredProvider && it.isNotBlank() }
                        ?: if (hasConfiguredProvider) strings.sttConnectedBannerBody else strings.sttUnavailableBannerBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SubtitleTrackSelectorBar(
    bundle: SubtitleProjectBundle?,
    strings: SubtitleStudioStrings,
    onSelectTrack: (String) -> Unit,
    onCreateTrack: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onSyncToTimeline: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (bundle == null) return
    val activeTrack = bundle.tracks.firstOrNull { it.trackId == bundle.activeTrackId }
        ?: bundle.tracks.firstOrNull()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${strings.activeTrackLabel}: ${activeTrack?.name ?: "-"}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (activeTrack != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onToggleVisibility(activeTrack.trackId) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (activeTrack.isVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = "Toggle subtitle visibility"
                            )
                        }
                        IconButton(
                            onClick = { onToggleLock(activeTrack.trackId) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (activeTrack.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                contentDescription = "Toggle subtitle track lock"
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                bundle.tracks.forEach { tr ->
                    FilterChip(
                        selected = tr.trackId == activeTrack?.trackId,
                        onClick = { onSelectTrack(tr.trackId) },
                        label = {
                            Text("${tr.name} (${tr.targetLanguage.uppercase()} · ${tr.subtitleSegments.size})")
                        }
                    )
                }
                OutlinedButton(
                    onClick = onCreateTrack,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.addTrackAction)
                }
            }

            Button(
                onClick = onSyncToTimeline,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subtitle_sync_timeline_btn")
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.syncToTimelineAction)
            }
        }
    }
}

@Composable
fun AiProposalConfirmationDialog(
    proposal: ProposedSubtitleChanges,
    strings: SubtitleStudioStrings,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDiscard,
        title = { Text(strings.aiPreviewTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = proposal.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    items(proposal.edits, key = { it.segmentId }) { edit ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = edit.originalText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = edit.proposedText,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, modifier = Modifier.testTag("ai_subtitle_confirm_btn")) {
                Text(strings.aiApproveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDiscard) {
                Text(strings.aiDiscardAction)
            }
        }
    )
}
