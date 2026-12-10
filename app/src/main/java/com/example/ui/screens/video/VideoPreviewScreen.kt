package com.example.ui.screens.video

import android.content.Intent
import android.media.MediaPlayer
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoStorageHelper
import com.example.viewmodel.VideoGenerationViewModel
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPreviewScreen(
    generationId: String,
    viewModel: VideoGenerationViewModel,
    onBack: () -> Unit,
    onNavigateTextToVideo: () -> Unit,
    onNavigateImageToVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val g = strings.gen
    val context = LocalContext.current
    val recordFlow = remember(generationId) { viewModel.observeGenerationById(generationId) }
    val record by recordFlow.collectAsStateWithLifecycle(initialValue = null)
    val projects by viewModel.projects.collectAsStateWithLifecycle()

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var showProjectPickerDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val current = record

    if (showDeleteDialog && current != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(g.deleteGenerationTitle) },
            text = { Text(g.deleteGenerationConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteGeneration(current.generationId, onDeleted = onBack)
                    }
                ) {
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showProjectPickerDialog && current != null) {
        AlertDialog(
            onDismissRequest = { showProjectPickerDialog = false },
            title = { Text(g.saveToProjectAction) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (projects.isEmpty()) {
                        Text(strings.emptyProjectsTitle, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        projects.take(10).forEach { proj ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.saveGenerationToProject(
                                            record = current,
                                            projectId = proj.projectId,
                                            addToTimeline = true
                                        )
                                        showProjectPickerDialog = false
                                    }
                            ) {
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectPickerDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = g.previewTitle,
            strings = strings,
            onBack = onBack,
            extraActions = {
                if (current != null) {
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = strings.deleteAction,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        )

        if (current == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator()
            }
            return
        }

        val hasLocalFile = !current.localVideoPath.isNullOrBlank() && File(current.localVideoPath!!).exists()
        val isPlayableRealVideo = !current.isDemo && hasLocalFile

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(current.aspectRatio.ratioFloat.coerceIn(0.45f, 2.2f))
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (isPlayableRealVideo) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(current.localVideoPath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        mediaPlayerRef = mp
                                        val vol = if (isMuted) 0f else 1f
                                        mp.setVolume(vol, vol)
                                        if (isPlaying) start()
                                    }
                                    videoViewRef = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // Honest clearly-marked DEMO interactive preview
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val tertiaryColor = MaterialTheme.colorScheme.tertiary
                        val surfaceColor = MaterialTheme.colorScheme.surface
                        val transition = rememberInfiniteTransition(label = "demo_sweep")
                        val sweep by transition.animateFloat(
                            initialValue = 0f,
                            targetValue = if (isPlaying) 1f else 0.35f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 3200, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "demo_sweep_val"
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        surfaceColor,
                                        primaryColor.copy(alpha = 0.25f + 0.2f * sweep),
                                        tertiaryColor.copy(alpha = 0.2f)
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width * (0.4f + sweep * 0.6f), size.height)
                                )
                            )
                        }
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = g.demoPreviewBadge,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = current.prompt,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = g.demoPreviewDisclaimer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Player controls row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            isPlaying = !isPlaying
                            if (isPlayableRealVideo) {
                                if (isPlaying) videoViewRef?.start() else videoViewRef?.pause()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPlaying) g.pauseAction else g.playAction)
                    }
                    OutlinedButton(
                        onClick = {
                            isMuted = !isMuted
                            val vol = if (isMuted) 0f else 1f
                            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) {
                                Icons.AutoMirrored.Outlined.VolumeOff
                            } else {
                                Icons.AutoMirrored.Outlined.VolumeUp
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMuted) g.unmuteAction else g.muteAction)
                    }
                }

                // Metadata card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "${strings.durationLabel}: ${VideoStorageHelper.formatDurationLabel(current.durationSec)}   •   ${strings.aspectRatioLabel}: ${current.aspectRatio.wireId}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (!current.resolution.isNullOrBlank()) {
                            Text(
                                text = "${g.resolutionLabel}: ${current.resolution}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${g.providerUsedLabel}: ${current.provider} (${current.model.ifBlank { "default" }})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${g.promptUsedLabel}: ${current.prompt}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Action buttons
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showProjectPickerDialog = true },
                        modifier = Modifier.testTag("preview_save_project_button")
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(g.saveToProjectAction)
                    }

                    OutlinedButton(
                        onClick = { viewModel.addGenerationToStoryboard(current) },
                        modifier = Modifier.testTag("preview_add_storyboard_button")
                    ) {
                        Icon(Icons.Outlined.ViewCarousel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(g.addToStoryboardAction)
                    }

                    OutlinedButton(
                        onClick = {
                            if (current.projectId.isNotBlank()) {
                                viewModel.saveGenerationToProject(
                                    record = current,
                                    projectId = current.projectId,
                                    addToTimeline = true
                                )
                            } else {
                                showProjectPickerDialog = true
                            }
                        },
                        modifier = Modifier.testTag("preview_add_timeline_button")
                    ) {
                        Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(g.addToTimelineAction)
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.regenerateFromRecord(
                                record = current,
                                onNavigateText = onNavigateTextToVideo,
                                onNavigateImage = onNavigateImageToVideo
                            )
                        }
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(g.regenerateAction)
                    }

                    if (isPlayableRealVideo) {
                        OutlinedButton(
                            onClick = { viewModel.exportGenerationToMovies(current) }
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(g.exportMoviesAction)
                        }
                        OutlinedButton(
                            onClick = {
                                val shareUri = viewModel.getShareUri(current) ?: return@OutlinedButton
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, g.shareVideoAction)
                                )
                            }
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(g.shareVideoAction)
                        }
                    }
                }
            }
        }
    }
}
