package com.example.ui.screens.video

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoStorageHelper
import com.example.video.export.ExportAspectFitMode
import com.example.video.export.ExportPresetId
import com.example.video.export.ExportQualityTier
import com.example.video.export.ExportSubtitleMode
import com.example.video.export.VideoExportValidatorAndMath
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineTrackType
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VideoExportViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelineExportScreen(
    viewModel: TimelineEditorViewModel,
    exportViewModel: VideoExportViewModel,
    onBack: () -> Unit,
    onOpenAudioMixer: () -> Unit = {},
    subtitleViewModel: SubtitleEditorViewModel? = null,
    onOpenSubtitleStudio: () -> Unit = {},
    onOpenEffectsPreview: () -> Unit = {},
    onOpenExportProgress: () -> Unit = {},
    onOpenExportHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.editor
    val expStrings = vsStrings.exportStudio
    val musicStrings = vsStrings.music
    val subStrings = vsStrings.subtitle
    val effStrings = vsStrings.effects

    val state by viewModel.timelineState.collectAsStateWithLifecycle()
    val deviceProfile by exportViewModel.deviceProfile.collectAsStateWithLifecycle()
    val preflight by exportViewModel.preflightReport.collectAsStateWithLifecycle()
    val autoSaveToGallery by exportViewModel.autoSaveToGallery.collectAsStateWithLifecycle()

    val companionSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            exportViewModel.exportCompanionSrtToDocumentUri(uri)
        }
    }

    LaunchedEffect(state) {
        viewModel.refreshCapabilitiesReport()
        exportViewModel.refreshDiagnostics()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        VideoStudioTopBar(
            title = expStrings.studioTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = onOpenExportHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("export_history_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = expStrings.exportHistoryTitle
                    )
                }
            }
        )

        val currentState = state
        if (currentState == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(strings.emptyTimelineHint, style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        val preset = currentState.exportSettings
        val resolvedAspect = preflight?.effectiveAspectRatio
            ?: VideoExportValidatorAndMath.resolveEffectiveAspectRatio(preset.aspectRatio, currentState.aspectRatio)
        val (outW, outH) = preset.resolveCanvasDimensions(resolvedAspect)
        val selectedPresetId = ExportPresetId.fromWire(preset.selectedPresetId)
        val fitMode = ExportAspectFitMode.fromWire(preset.aspectFitMode)
        val qualityTier = ExportQualityTier.fromWire(preset.qualityTier)
        val subtitleMode = ExportSubtitleMode.fromPreset(preset)

        val mainTrackId = currentState.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }?.trackId
        val previewClipUri = currentState.clips
            .firstOrNull {
                it.trackId == mainTrackId &&
                    (it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE) &&
                    it.sourceUri.isNotBlank()
            }
            ?.sourceUri

        val durationSec = (currentState.totalDurationMs / 1000L).toInt()
        val sampleSubtitleCue = currentState.clips
            .firstOrNull { it.clipType == TimelineClipType.SUBTITLE && !it.textSpec?.content.isNullOrBlank() }
            ?.textSpec?.content
            ?: subtitleViewModel?.activeTrack()?.subtitleSegments?.firstOrNull()?.text

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Project Summary + Output Aspect Frame Preview Banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        val ratioFloat = VideoAspectRatio.fromWire(resolvedAspect).ratioFloat.coerceIn(0.45f, 2.35f)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .aspectRatio(ratioFloat)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.85f))
                            ) {
                                if (!previewClipUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = previewClipUri,
                                        contentDescription = currentState.projectTitle,
                                        contentScale = if (fitMode.usesCropLayout) ContentScale.Crop else ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Movie,
                                        contentDescription = currentState.projectTitle,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = currentState.projectTitle.ifBlank { "Untitled Video" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${VideoStorageHelper.formatDurationLabel(durationSec)} · ${outW}x$outH · ${preset.fps} FPS · ${preset.codec.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val sizeRange = preflight?.sizeEstimate ?: VideoExportValidatorAndMath.estimateFileSizeRange(
                                durationMs = currentState.totalDurationMs,
                                bitrateMbps = preset.bitrateMbps,
                                hasAudio = preflight?.hasEnabledAudioTracks ?: true
                            )
                            Text(
                                text = "${expStrings.estimatedSizeLabel}: ${VideoExportValidatorAndMath.formatFileSize(sizeRange.minBytes)} – ${VideoExportValidatorAndMath.formatFileSize(sizeRange.maxBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Blocking errors (if any)
                preflight?.let { pf ->
                    if (pf.blockingMessages.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_blocking_error_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = expStrings.blockingHeader,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = expStrings.blockingHeader,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                pf.blockingMessages.forEach { msg ->
                                    Text(
                                        text = "• $msg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    if (pf.warnings.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = expStrings.warningsHeader,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = expStrings.warningsHeader,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                pf.warnings.forEach { warn ->
                                    Text(
                                        text = "• $warn",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // 8 Export Presets
                Text(expStrings.presetsSectionTitle, style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    ExportPresetId.entries.forEach { presetOption ->
                        FilterChip(
                            selected = selectedPresetId == presetOption,
                            onClick = { exportViewModel.applyExportPreset(presetOption) },
                            label = { Text(expStrings.presetLabel(presetOption)) },
                            modifier = Modifier.testTag("export_preset_${presetOption.wireId}")
                        )
                    }
                }

                // Resolution
                Text(expStrings.resolutionSectionTitle, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoExportValidatorAndMath.allResolutionOptions.forEach { res ->
                        val supported = deviceProfile.supportedResolutions.any { it.equals(res, true) }
                        FilterChip(
                            selected = preset.resolution.equals(res, ignoreCase = true),
                            enabled = supported,
                            onClick = { exportViewModel.updateResolution(res) },
                            label = { Text(if (supported) res else "$res (N/A)") },
                            modifier = Modifier.testTag("export_res_${res.lowercase()}")
                        )
                    }
                }

                // Frame Rate
                Text(expStrings.fpsSectionTitle, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoExportValidatorAndMath.allFpsOptions.forEach { fps ->
                        val supported = fps in deviceProfile.supportedFps
                        FilterChip(
                            selected = preset.fps == fps,
                            enabled = supported,
                            onClick = { exportViewModel.updateFps(fps) },
                            label = { Text(if (supported) "$fps FPS" else "$fps (N/A)") },
                            modifier = Modifier.testTag("export_fps_$fps")
                        )
                    }
                }

                // Aspect Ratio & Fit/Crop
                Text(expStrings.aspectSectionTitle, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoExportValidatorAndMath.allAspectRatioOptions.forEach { ratio ->
                        FilterChip(
                            selected = preset.aspectRatio.equals(ratio, ignoreCase = true),
                            onClick = { exportViewModel.updateAspectRatio(ratio) },
                            label = { Text(ratio.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    ExportAspectFitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = fitMode == mode,
                            onClick = { exportViewModel.updateAspectFitMode(mode) },
                            label = { Text(expStrings.fitModeLabel(mode)) },
                            modifier = Modifier.testTag("export_fit_${mode.wireId}")
                        )
                    }
                }

                // Quality Tier & Bitrate
                Text(expStrings.qualityBitrateSectionTitle, style = MaterialTheme.typography.labelLarge)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            ExportQualityTier.entries.forEach { tier ->
                                FilterChip(
                                    selected = qualityTier == tier,
                                    onClick = { exportViewModel.updateQualityTier(tier) },
                                    label = { Text(expStrings.qualityTierLabel(tier)) },
                                    modifier = Modifier.testTag("export_quality_${tier.wireId}")
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(expStrings.bitrateLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${preset.bitrateMbps} ${expStrings.customBitrateSuffix}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = preset.bitrateMbps.coerceIn(1, 50).toFloat(),
                            onValueChange = { exportViewModel.updateBitrateMbps(it.roundToInt()) },
                            valueRange = 1f..50f,
                            steps = 48
                        )
                    }
                }

                // Video Codec
                Text(expStrings.codecSectionTitle, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preset.codec.equals("h264", ignoreCase = true),
                        enabled = deviceProfile.supportsH264,
                        onClick = { exportViewModel.updateCodec("h264") },
                        label = { Text("H.264 MP4") }
                    )
                    FilterChip(
                        selected = preset.codec.equals("h265", ignoreCase = true),
                        enabled = deviceProfile.supportsH265,
                        onClick = { exportViewModel.updateCodec("h265") },
                        label = { Text(if (deviceProfile.supportsH265) "H.265 HEVC" else "H.265 (N/A)") }
                    )
                }
                if (!deviceProfile.supportsH265) {
                    Text(
                        text = strings.h265UnsupportedNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Audio Status Card
                val audioClipsCount = currentState.clips.count { it.clipType.isAudioOnly }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = expStrings.audioStatusTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            val audioSummary = if (preflight?.hasEnabledAudioTracks == false) {
                                expStrings.noAudioWarning
                            } else {
                                "${musicStrings.masterVolumeLabel}: ${(currentState.masterVolume * 100).roundToInt()}% · $audioClipsCount clips · ${if (currentState.globalDucking.enabled) musicStrings.duckingTitle else musicStrings.duckingEnableLabel}"
                            }
                            Text(
                                text = audioSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (preflight?.hasEnabledAudioTracks == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenAudioMixer) {
                            Icon(Icons.Outlined.Tune, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(musicStrings.openAudioMixerAction)
                        }
                    }
                }

                // Subtitle Export Section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = expStrings.subtitleExportTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            TextButton(onClick = onOpenSubtitleStudio) {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(subStrings.subtitleStudioTitle)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = subtitleMode == ExportSubtitleMode.BURN_IN,
                                onClick = { exportViewModel.updateSubtitleMode(ExportSubtitleMode.BURN_IN) },
                                label = { Text(expStrings.subtitleModeLabel(ExportSubtitleMode.BURN_IN)) },
                                modifier = Modifier.testTag("export_sub_burn_in_chip")
                            )
                            FilterChip(
                                selected = subtitleMode == ExportSubtitleMode.SEPARATE_SRT,
                                onClick = { exportViewModel.updateSubtitleMode(ExportSubtitleMode.SEPARATE_SRT) },
                                label = { Text(expStrings.subtitleModeLabel(ExportSubtitleMode.SEPARATE_SRT)) },
                                modifier = Modifier.testTag("export_sub_separate_srt_chip")
                            )
                            FilterChip(
                                selected = subtitleMode == ExportSubtitleMode.BURN_IN_AND_SRT,
                                onClick = { exportViewModel.updateSubtitleMode(ExportSubtitleMode.BURN_IN_AND_SRT) },
                                label = { Text(expStrings.subtitleModeLabel(ExportSubtitleMode.BURN_IN_AND_SRT)) },
                                modifier = Modifier.testTag("export_sub_burn_and_srt_chip")
                            )
                            FilterChip(
                                selected = subtitleMode == ExportSubtitleMode.NONE,
                                onClick = { exportViewModel.updateSubtitleMode(ExportSubtitleMode.NONE) },
                                label = { Text(expStrings.subtitleModeLabel(ExportSubtitleMode.NONE)) },
                                modifier = Modifier.testTag("export_sub_none_chip")
                            )
                            FilterChip(
                                selected = false,
                                enabled = false,
                                onClick = {},
                                label = { Text(subStrings.softSubtitlesUnsupportedMode) },
                                modifier = Modifier.testTag("export_sub_soft_disabled_chip")
                            )
                        }

                        Text(
                            text = expStrings.softSubUnsupportedNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!sampleSubtitleCue.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "\"$sampleSubtitleCue\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (subtitleViewModel != null && subtitleViewModel.buildActiveTrackSrt().isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val baseName = currentState.projectTitle
                                        .replace(Regex("""[^\p{L}\p{N}_-]+"""), "_")
                                        .trim('_')
                                        .ifBlank { "subtitles" }
                                    companionSrtLauncher.launch("${baseName}.srt")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_companion_srt_btn")
                            ) {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(subStrings.exportCompanionSrtAction)
                            }
                        }
                    }
                }

                // Effects Status & Preview Link
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = expStrings.effectsStatusTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${preflight?.gradedClipsCount ?: 0} ${effStrings.filterLibraryTitle} · ${preflight?.visualEffectsCount ?: 0} FX · ${preflight?.transitionsCount ?: 0} ${effStrings.transitionLibraryTitle} · ${preflight?.animatedClipsCount ?: 0} ${effStrings.animationTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onOpenEffectsPreview,
                            modifier = Modifier.testTag("export_open_effects_preview_btn")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(effStrings.effectPreviewTitle)
                        }
                    }
                }

                // Capabilities & Preview-Only notices
                preflight?.let { pf ->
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
                                text = expStrings.capabilitiesHeader,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            pf.exportedCapabilities.forEach { cap ->
                                Text("• $cap", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (pf.previewOnlyNotices.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Info, contentDescription = null)
                                    Text(
                                        text = strings.previewOnlyHeader,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                                pf.previewOnlyNotices.forEach { notice ->
                                    Text("• $notice", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                // Auto-save to Gallery toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = expStrings.autoSaveGalleryLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoSaveToGallery,
                            onCheckedChange = exportViewModel::setAutoSaveToGallery
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        // Bottom Export Action Bar
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenExportHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("export_open_history_bottom_btn")
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(expStrings.exportHistoryCta)
                }
                Button(
                    onClick = { exportViewModel.startExport(onNavigateToProgress = onOpenExportProgress) },
                    enabled = preflight?.isValidToExport == true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("export_start_btn")
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(expStrings.startExportCta)
                }
            }
        }
    }
}
