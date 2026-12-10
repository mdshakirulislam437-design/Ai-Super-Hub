package com.example.ui.components.video

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TimelineEditorStrings
import com.example.video.VideoStorageHelper
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineThumbnailCache
import com.example.video.timeline.TimelineTrack
import com.example.video.timeline.TimelineTrackType
import kotlin.math.roundToInt

@Composable
fun TimelineTrackBoard(
    state: TimelineProjectState,
    selectedClipId: String?,
    playheadMs: Long,
    scalePxPerSec: Float,
    snapEnabled: Boolean,
    thumbnailCache: TimelineThumbnailCache,
    strings: TimelineEditorStrings,
    onSelectClip: (String?) -> Unit,
    onSeekPlayhead: (Long) -> Unit,
    onMoveClip: (clipId: String, targetTrackId: String, newStartMs: Long) -> Unit,
    onTrimClip: (clipId: String, newStartMs: Long, newEndMs: Long) -> Unit,
    onZoomChange: (Float) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onToggleSnap: () -> Unit,
    onOpenTrackOptions: (TimelineTrack) -> Unit,
    onOpenAddTrackDialog: () -> Unit,
    onOpenMediaPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val pxPerSecDp = scalePxPerSec.coerceIn(24f, 180f)
    val pxPerMs = with(density) { pxPerSecDp.dp.toPx() / 1000f }
    val scrollState = rememberScrollState()
    val totalTrackDurationMs = maxOf(state.totalDurationMs + 10_000L, 30_000L)
    val timelineWidthDp = ((totalTrackDurationMs / 1000f) * pxPerSecDp).dp
    val headerWidth = 112.dp
    val trackRowHeight = 52.dp

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // Controls strip above timeline (Zoom, Snap, +Media, +Track)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = snapEnabled,
                onClick = onToggleSnap,
                leadingIcon = { Icon(Icons.Outlined.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (snapEnabled) strings.snapOnLabel else strings.snapOffLabel) },
                modifier = Modifier.testTag("timeline_snap_chip")
            )
            Surface(
                onClick = onZoomOut,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ZoomOut,
                    contentDescription = strings.zoomOutAction,
                    modifier = Modifier.padding(6.dp).size(18.dp)
                )
            }
            Surface(
                onClick = onZoomIn,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ZoomIn,
                    contentDescription = strings.zoomInAction,
                    modifier = Modifier.padding(6.dp).size(18.dp)
                )
            }
            Surface(
                onClick = onOpenMediaPicker,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.testTag("timeline_add_media_btn")
            ) {
                Text(
                    text = strings.addMediaAction,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            Surface(
                onClick = onOpenAddTrackDialog,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("timeline_add_track_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(strings.addTrackAction, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Track Area with Sticky Track Headers + Pinch-Zoomable Scrollable Timeline
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Sticky Track Headers
                Column(modifier = Modifier.width(headerWidth).fillMaxHeight()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = VideoStorageHelper.formatDurationLabel((playheadMs / 1000L).toInt()),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.tracks.sortedBy { it.order }, key = { it.trackId }) { track ->
                            TrackHeaderCell(
                                track = track,
                                strings = strings,
                                onClick = { onOpenTrackOptions(track) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(trackRowHeight)
                            )
                        }
                    }
                }

                // Horizontally Scrollable Ruler + Lanes + Playhead
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(pxPerSecDp) {
                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } >= 2) {
                                        val zoom = event.calculateZoom()
                                        if (zoom != 1f) {
                                            onZoomChange((pxPerSecDp * zoom).coerceIn(24f, 180f))
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                            }
                        }
                        .horizontalScroll(scrollState)
                ) {
                    Column(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
                        // Time Ruler (tap to seek playhead)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .pointerInput(pxPerMs) {
                                    detectTapGestures { offset ->
                                        val targetMs = (offset.x / pxPerMs).toLong().coerceAtLeast(0L)
                                        onSeekPlayhead(targetMs)
                                    }
                                }
                                .testTag("timeline_ruler")
                        ) {
                            val totalSecs = (totalTrackDurationMs / 1000L).toInt()
                            val stepSec = if (pxPerSecDp < 40f) 5 else if (pxPerSecDp < 75f) 2 else 1
                            for (sec in 0..totalSecs step stepSec) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (sec * pxPerSecDp).dp)
                                        .fillMaxHeight()
                                        .padding(start = 2.dp, top = 4.dp)
                                ) {
                                    Text(
                                        text = "${sec}s",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Multi-track lanes
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(state.tracks.sortedBy { it.order }, key = { "lane_${it.trackId}" }) { track ->
                                val trackClips = state.clips
                                    .filter { it.trackId == track.trackId }
                                    .sortedBy { it.startTimeMs }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(trackRowHeight)
                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                        .background(
                                            if (track.isHidden) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            else Color.Transparent
                                        )
                                        .clickable { onSelectClip(null) }
                                ) {
                                    trackClips.forEach { clip ->
                                        TimelineClipBlock(
                                            clip = clip,
                                            track = track,
                                            isSelected = clip.clipId == selectedClipId,
                                            pxPerSecDp = pxPerSecDp,
                                            pxPerMs = pxPerMs,
                                            thumbnailCache = thumbnailCache,
                                            onSelect = {
                                                onSelectClip(clip.clipId)
                                                onSeekPlayhead(clip.startTimeMs)
                                            },
                                            onMove = { newStartMs ->
                                                onMoveClip(clip.clipId, track.trackId, newStartMs)
                                            },
                                            onTrim = { newStart, newEnd ->
                                                onTrimClip(clip.clipId, newStart, newEnd)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Visible Playhead Line spanning Ruler + All Tracks
                    val playheadOffsetDp = ((playheadMs.coerceAtLeast(0L) / 1000f) * pxPerSecDp).dp
                    Box(
                        modifier = Modifier
                            .offset(x = playheadOffsetDp)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.error)
                            .testTag("timeline_playhead")
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackHeaderCell(
    track: TimelineTrack,
    strings: TimelineEditorStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = trackDisplayName(track, strings)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            .padding(horizontal = 6.dp)
            .testTag("track_header_${track.trackId}")
    ) {
        Icon(
            imageVector = trackIcon(track.trackType),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (track.isLocked) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.error)
                }
                if (track.isHidden) {
                    Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (track.isMuted) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeOff, contentDescription = null, modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
                if (track.isSolo) {
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "S",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clip: TimelineClip,
    track: TimelineTrack,
    isSelected: Boolean,
    pxPerSecDp: Float,
    pxPerMs: Float,
    thumbnailCache: TimelineThumbnailCache,
    onSelect: () -> Unit,
    onMove: (Long) -> Unit,
    onTrim: (Long, Long) -> Unit
) {
    val context = LocalContext.current
    var dragOffsetPx by remember(clip.clipId, clip.startTimeMs) { mutableFloatStateOf(0f) }
    var leftHandlePx by remember(clip.clipId, clip.startTimeMs) { mutableFloatStateOf(0f) }
    var rightHandlePx by remember(clip.clipId, clip.endTimeMs) { mutableFloatStateOf(0f) }

    val thumb by produceState<Bitmap?>(initialValue = null, clip.sourceUri, clip.sourceStartTimeMs) {
        value = if (clip.clipType == TimelineClipType.VIDEO ||
            clip.clipType == TimelineClipType.IMAGE ||
            clip.clipType == TimelineClipType.LOGO ||
            clip.clipType == TimelineClipType.VIDEO_OVERLAY
        ) {
            thumbnailCache.getThumbnail(context, clip.sourceUri, clip.clipType, clip.sourceStartTimeMs)
        } else null
    }

    val startDp = ((clip.startTimeMs / 1000f) * pxPerSecDp).dp
    val widthDp = (((clip.durationMs.coerceAtLeast(250L)) / 1000f) * pxPerSecDp).dp.coerceAtLeast(28.dp)
    val baseColor = when {
        clip.clipType == TimelineClipType.EFFECT -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        clip.clipType.isTextual -> MaterialTheme.colorScheme.secondaryContainer
        clip.clipType.isAudioOnly -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = Modifier
            .offset(x = startDp)
            .offset { IntOffset((dragOffsetPx + leftHandlePx).roundToInt(), 0) }
            .width(widthDp)
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(baseColor)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
            .pointerInput(clip.clipId, clip.startTimeMs, pxPerMs, track.isLocked) {
                detectTapGestures(onTap = { onSelect() })
            }
            .pointerInput(clip.clipId, clip.startTimeMs, pxPerMs, track.isLocked) {
                if (!track.isLocked) {
                    detectDragGesturesAfterLongPress(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx += dragAmount.x
                        },
                        onDragEnd = {
                            val deltaMs = (dragOffsetPx / pxPerMs).toLong()
                            dragOffsetPx = 0f
                            if (deltaMs != 0L) {
                                onMove((clip.startTimeMs + deltaMs).coerceAtLeast(0L))
                            }
                        },
                        onDragCancel = { dragOffsetPx = 0f }
                    )
                }
            }
            .testTag("timeline_clip_${clip.clipId}")
    ) {
        thumb?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = clip.label,
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (clip.clipType.isAudioOnly) {
            val waveColor = MaterialTheme.colorScheme.primary.copy(alpha = if (clip.mute || track.isMuted) 0.22f else 0.55f)
            val fadeShade = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.24f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val peaks = clip.waveformData
                if (peaks.isNotEmpty()) {
                    val barCount = peaks.size
                    val stepW = size.width / barCount.toFloat()
                    val barW = (stepW * 0.65f).coerceAtLeast(1.5f)
                    val centerY = size.height / 2f
                    peaks.forEachIndexed { idx, p ->
                        val amp = p.coerceIn(0.06f, 1f)
                        val barH = size.height * 0.72f * amp
                        drawRect(
                            color = waveColor,
                            topLeft = Offset(idx * stepW + (stepW - barW) / 2f, centerY - barH / 2f),
                            size = Size(barW, barH)
                        )
                    }
                }
                val durMs = clip.durationMs.coerceAtLeast(1L).toFloat()
                if (clip.fadeInDurationMs > 0L) {
                    val fadeInW = ((clip.fadeInDurationMs.toFloat() / durMs) * size.width).coerceIn(0f, size.width * 0.45f)
                    if (fadeInW > 2f) {
                        val path = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(fadeInW, 0f)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path = path, color = fadeShade)
                    }
                }
                if (clip.fadeOutDurationMs > 0L) {
                    val fadeOutW = ((clip.fadeOutDurationMs.toFloat() / durMs) * size.width).coerceIn(0f, size.width * 0.45f)
                    if (fadeOutW > 2f) {
                        val path = Path().apply {
                            moveTo(size.width - fadeOutW, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(path = path, color = fadeShade)
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isSelected) 16.dp else 6.dp)
        ) {
            Text(
                text = clip.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false)
            )
            val hasTransition = clip.transition != null
            val hasAnim = clip.animations.isNotEmpty()
            val hasKf = clip.keyframes.isNotEmpty()
            val hasFx = !clip.colorCorrection.isDefault ||
                clip.colorFilter != null ||
                clip.effects.isNotEmpty() ||
                clip.visualEffects.isNotEmpty()
            if (hasTransition) TimelineMarkerPill("TR", MaterialTheme.colorScheme.primary)
            if (hasAnim) TimelineMarkerPill("AN", MaterialTheme.colorScheme.tertiary)
            if (hasKf) TimelineMarkerPill("KF", MaterialTheme.colorScheme.secondary)
            if (hasFx) TimelineMarkerPill("FX", MaterialTheme.colorScheme.primary)
        }

        if (isSelected && !track.isLocked) {
            // Left Trim Handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(14.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(clip.clipId, clip.startTimeMs, clip.endTimeMs, pxPerMs) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                leftHandlePx += dragAmount
                            },
                            onDragEnd = {
                                val dMs = (leftHandlePx / pxPerMs).toLong()
                                leftHandlePx = 0f
                                if (dMs != 0L) onTrim((clip.startTimeMs + dMs).coerceAtLeast(0L), clip.endTimeMs)
                            },
                            onDragCancel = { leftHandlePx = 0f }
                        )
                    }
            )
            // Right Trim Handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(14.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(clip.clipId, clip.startTimeMs, clip.endTimeMs, pxPerMs) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                rightHandlePx += dragAmount
                            },
                            onDragEnd = {
                                val dMs = (rightHandlePx / pxPerMs).toLong()
                                rightHandlePx = 0f
                                if (dMs != 0L) onTrim(clip.startTimeMs, (clip.endTimeMs + dMs).coerceAtLeast(clip.startTimeMs + 250L))
                            },
                            onDragCancel = { rightHandlePx = 0f }
                        )
                    }
            )
        }
    }
}

@Composable
private fun TimelineMarkerPill(text: String, bgColor: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = bgColor.copy(alpha = 0.88f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
        )
    }
}

fun trackIcon(type: TimelineTrackType): ImageVector = when (type) {
    TimelineTrackType.MAIN_VIDEO, TimelineTrackType.ADDITIONAL_VIDEO -> Icons.Outlined.Movie
    TimelineTrackType.IMAGE_OVERLAY -> Icons.Outlined.Image
    TimelineTrackType.TEXT -> Icons.Outlined.TextFields
    TimelineTrackType.SUBTITLE -> Icons.Outlined.Subtitles
    TimelineTrackType.EFFECTS -> Icons.Outlined.AutoAwesome
    TimelineTrackType.ORIGINAL_VIDEO_AUDIO -> Icons.AutoMirrored.Outlined.VolumeUp
    TimelineTrackType.VOICEOVER -> Icons.Outlined.Mic
    TimelineTrackType.AI_VOICE -> Icons.Outlined.RecordVoiceOver
    TimelineTrackType.BACKGROUND_MUSIC -> Icons.Outlined.MusicNote
    TimelineTrackType.SOUND_EFFECTS -> Icons.Outlined.GraphicEq
    TimelineTrackType.ADDITIONAL_AUDIO -> Icons.Outlined.Audiotrack
}

fun trackDisplayName(track: TimelineTrack, strings: TimelineEditorStrings): String {
    val defaultEnglishNames = setOf(
        "Main Video", "Additional Video", "Image Overlay", "Text",
        "Subtitle", "Effects", "Original Audio", "Voiceover", "AI Voice",
        "Background Music", "Sound Effects", "Additional Audio"
    )
    if (track.name !in defaultEnglishNames) return track.name
    return when (track.trackType) {
        TimelineTrackType.MAIN_VIDEO -> strings.trackMainVideo
        TimelineTrackType.ADDITIONAL_VIDEO -> strings.trackAdditionalVideo
        TimelineTrackType.IMAGE_OVERLAY -> strings.trackImageOverlay
        TimelineTrackType.TEXT -> strings.trackText
        TimelineTrackType.SUBTITLE -> strings.trackSubtitle
        TimelineTrackType.EFFECTS -> strings.trackEffects
        TimelineTrackType.ORIGINAL_VIDEO_AUDIO -> strings.trackOriginalAudio
        TimelineTrackType.VOICEOVER -> strings.trackVoiceover
        TimelineTrackType.AI_VOICE -> strings.trackAiVoice
        TimelineTrackType.BACKGROUND_MUSIC -> strings.trackBgm
        TimelineTrackType.SOUND_EFFECTS -> strings.trackSfx
        TimelineTrackType.ADDITIONAL_AUDIO -> strings.trackAdditionalAudio
    }
}
