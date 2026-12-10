package com.example.ui.components.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Forward5
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay5
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.Matrix
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbMatrix
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.TimelineEditorStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoStorageHelper
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterSpec
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.EvaluatedClipEffectsState
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TextAnimationType
import com.example.video.timeline.TextFontOption
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineMediaImporter
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.TransitionType
import com.example.video.timeline.VideoFilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TimelinePreviewSection(
    state: TimelineProjectState,
    playheadMs: Long,
    isPlaying: Boolean,
    isMuted: Boolean,
    isFullScreen: Boolean,
    strings: TimelineEditorStrings,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onStep: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullScreen: () -> Unit,
    showOriginalBeforeAfter: Boolean = false,
    splitComparisonFraction: Float? = null,
    viewportHeightDp: Int = 212,
    modifier: Modifier = Modifier
) {
    if (isFullScreen) {
        Dialog(
            onDismissRequest = onToggleFullScreen,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = Color.Black,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    TimelineStageViewport(
                        state = state,
                        playheadMs = playheadMs,
                        isPlaying = isPlaying,
                        isMuted = isMuted,
                        strings = strings,
                        showOriginalBeforeAfter = showOriginalBeforeAfter,
                        splitComparisonFraction = splitComparisonFraction,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    TimelineTransportControls(
                        playheadMs = playheadMs,
                        totalDurationMs = state.totalDurationMs,
                        isPlaying = isPlaying,
                        isMuted = isMuted,
                        isFullScreen = true,
                        strings = strings,
                        onTogglePlayPause = onTogglePlayPause,
                        onSeek = onSeek,
                        onStep = onStep,
                        onToggleMute = onToggleMute,
                        onToggleFullScreen = onToggleFullScreen
                    )
                }
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeightDp.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0E1015))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
        ) {
            val aspect = VideoAspectRatio.fromWire(state.aspectRatio).ratioFloat.coerceIn(0.45f, 2.4f)
            TimelineStageViewport(
                state = state,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                isMuted = isMuted,
                strings = strings,
                showOriginalBeforeAfter = showOriginalBeforeAfter,
                splitComparisonFraction = splitComparisonFraction,
                modifier = Modifier
                    .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1.2f)
                    .fillMaxSize()
            )
        }

        TimelineTransportControls(
            playheadMs = playheadMs,
            totalDurationMs = state.totalDurationMs,
            isPlaying = isPlaying,
            isMuted = isMuted,
            isFullScreen = false,
            strings = strings,
            onTogglePlayPause = onTogglePlayPause,
            onSeek = onSeek,
            onStep = onStep,
            onToggleMute = onToggleMute,
            onToggleFullScreen = onToggleFullScreen
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TimelineStageViewport(
    state: TimelineProjectState,
    playheadMs: Long,
    isPlaying: Boolean,
    isMuted: Boolean,
    strings: TimelineEditorStrings,
    showOriginalBeforeAfter: Boolean = false,
    splitComparisonFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visibleTrackMap = remember(state.tracks) {
        state.tracks.filter { !it.isHidden }.associateBy { it.trackId }
    }

    val activeVisualClip = remember(state.clips, visibleTrackMap, playheadMs) {
        val candidates = state.clips.filter { clip ->
            clip.trackId in visibleTrackMap &&
                (clip.clipType == TimelineClipType.VIDEO || clip.clipType == TimelineClipType.IMAGE) &&
                playheadMs >= clip.startTimeMs && playheadMs <= clip.endTimeMs
        }
        val mainTrackId = state.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }?.trackId
        candidates.firstOrNull { it.trackId == mainTrackId } ?: candidates.firstOrNull()
    }

    val activeOverlays = remember(state.clips, visibleTrackMap, playheadMs, activeVisualClip?.clipId) {
        state.clips.filter { clip ->
            clip.clipId != activeVisualClip?.clipId &&
                clip.trackId in visibleTrackMap &&
                (clip.clipType == TimelineClipType.IMAGE ||
                    clip.clipType == TimelineClipType.LOGO ||
                    clip.clipType == TimelineClipType.STICKER ||
                    clip.clipType == TimelineClipType.VIDEO_OVERLAY) &&
                playheadMs >= clip.startTimeMs && playheadMs <= clip.endTimeMs
        }.sortedBy { visibleTrackMap[it.trackId]?.order ?: 0 }
    }

    val activeTexts = remember(state.clips, visibleTrackMap, playheadMs) {
        state.clips.filter { clip ->
            clip.trackId in visibleTrackMap &&
                clip.clipType.isTextual &&
                clip.textSpec != null &&
                playheadMs >= clip.startTimeMs && playheadMs <= clip.endTimeMs
        }.sortedBy { visibleTrackMap[it.trackId]?.order ?: 0 }
    }

    val trackEffects = remember(state.clips, visibleTrackMap) {
        state.clips.filter { it.clipType == TimelineClipType.EFFECT && it.trackId in visibleTrackMap }
    }

    val activeClipTrack = activeVisualClip?.let { visibleTrackMap[it.trackId] }
    val sourceAccessible = remember(activeVisualClip?.sourceUri) {
        activeVisualClip != null && TimelineMediaImporter.isMediaAccessible(context, activeVisualClip.sourceUri)
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    var loadedMediaKey by remember { mutableStateOf("") }

    LaunchedEffect(
        activeVisualClip?.clipId,
        activeVisualClip?.sourceUri,
        activeVisualClip?.sourceStartTimeMs,
        activeVisualClip?.sourceEndTimeMs,
        sourceAccessible
    ) {
        val clip = activeVisualClip
        if (clip != null && clip.clipType == TimelineClipType.VIDEO && sourceAccessible) {
            val nextKey = "${clip.clipId}|${clip.sourceUri}|${clip.sourceStartTimeMs}|${clip.sourceEndTimeMs}"
            if (loadedMediaKey != nextKey) {
                loadedMediaKey = nextKey
                val parsed = Uri.parse(clip.sourceUri).let {
                    if (it.scheme == null) Uri.fromFile(File(clip.sourceUri)) else it
                }
                val item = MediaItem.Builder()
                    .setUri(parsed)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.sourceStartTimeMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.sourceEndTimeMs.coerceAtLeast(clip.sourceStartTimeMs + 250L))
                            .build()
                    )
                    .build()
                exoPlayer.setMediaItem(item)
                exoPlayer.prepare()
            }
        } else {
            loadedMediaKey = ""
            exoPlayer.stop()
        }
    }

    LaunchedEffect(
        playheadMs,
        isPlaying,
        isMuted,
        activeVisualClip?.clipId,
        activeVisualClip?.speed,
        activeVisualClip?.volume,
        activeVisualClip?.mute,
        activeClipTrack?.isMuted,
        activeClipTrack?.volume,
        sourceAccessible
    ) {
        val clip = activeVisualClip
        if (clip == null || clip.clipType != TimelineClipType.VIDEO || !sourceAccessible) {
            exoPlayer.playWhenReady = false
            return@LaunchedEffect
        }
        val gain = if (isMuted || clip.mute || activeClipTrack?.isMuted == true) {
            0f
        } else {
            (clip.volume * (activeClipTrack?.volume ?: 1f)).coerceIn(0f, 1f)
        }
        exoPlayer.volume = gain
        exoPlayer.playbackParameters = PlaybackParameters(clip.speed.coerceIn(0.25f, 4f))
        val targetLocalPosMs = ((playheadMs - clip.startTimeMs) * clip.speed)
            .toLong()
            .coerceIn(0L, (clip.sourceEndTimeMs - clip.sourceStartTimeMs).coerceAtLeast(0L))

        val playerPos = exoPlayer.currentPosition
        if (!isPlaying || abs(playerPos - targetLocalPosMs) > 260L) {
            exoPlayer.seekTo(targetLocalPosMs)
        }
        exoPlayer.playWhenReady = isPlaying
    }

    val filterPreset = activeVisualClip?.effects?.lastOrNull()?.filterPreset ?: VideoFilterPreset.NONE
    val evaluatedMain: EvaluatedClipEffectsState = remember(activeVisualClip, trackEffects, playheadMs, showOriginalBeforeAfter) {
        if (activeVisualClip == null || showOriginalBeforeAfter) {
            EvaluatedClipEffectsState(
                positionX = activeVisualClip?.positionX ?: 0.5f,
                positionY = activeVisualClip?.positionY ?: 0.5f,
                scale = activeVisualClip?.scale ?: 1f,
                rotation = activeVisualClip?.rotation ?: 0f,
                opacity = 1f,
                effectIntensityMultiplier = 1f,
                blurAmount = 0f,
                backgroundBlurAmount = 0f,
                glowAmount = 0f,
                vignetteAmount = 0f,
                grainAmount = 0f,
                sharpenAmount = 0f,
                lightAmount = 0f,
                tintColorArgb = null,
                tintIntensity = 0f,
                fadeAlpha = 1f
            )
        } else {
            EffectsCatalogAndMath.evaluateClipStateAtPlayhead(activeVisualClip, trackEffects, playheadMs)
        }
    }

    val combinedMatrixNorm = remember(
        activeVisualClip?.colorCorrection,
        activeVisualClip?.colorFilter,
        filterPreset,
        evaluatedMain.tintColorArgb,
        evaluatedMain.tintIntensity,
        evaluatedMain.fadeAlpha,
        showOriginalBeforeAfter
    ) {
        if (activeVisualClip == null || showOriginalBeforeAfter) {
            null
        } else {
            val emptyOrDefault = EffectsCatalogAndMath.isIdentityColorPipeline(
                correction = activeVisualClip.colorCorrection,
                filterSpec = activeVisualClip.colorFilter,
                legacyPreset = filterPreset,
                visualEffects = activeVisualClip.visualEffects + trackEffects.flatMap { it.visualEffects },
                transition = null
            ) && evaluatedMain.tintIntensity <= 0.01f && evaluatedMain.fadeAlpha >= 0.99f
            if (emptyOrDefault) null else EffectsCatalogAndMath.computeCombinedMatrix4x5(
                correction = activeVisualClip.colorCorrection,
                filterSpec = activeVisualClip.colorFilter,
                legacyPreset = filterPreset,
                tintColorArgb = evaluatedMain.tintColorArgb,
                tintIntensity = evaluatedMain.tintIntensity,
                fadeAlpha = evaluatedMain.fadeAlpha
            )
        }
    }

    val previewColorFilter = remember(combinedMatrixNorm) {
        combinedMatrixNorm?.let {
            ColorFilter.colorMatrix(ColorMatrix(EffectsCatalogAndMath.toComposeColorMatrixValues(it)))
        }
    }

    // Apply real GL color correction + filter effect directly on ExoPlayer video frames
    LaunchedEffect(
        activeVisualClip?.clipId,
        activeVisualClip?.colorCorrection,
        activeVisualClip?.colorFilter,
        filterPreset,
        showOriginalBeforeAfter
    ) {
        val clip = activeVisualClip
        if (clip != null && clip.clipType == TimelineClipType.VIDEO && sourceAccessible && !showOriginalBeforeAfter) {
            val fxList: List<Effect> = if (combinedMatrixNorm != null) {
                val glMat = EffectsCatalogAndMath.toMedia3GlMatrix4x4(combinedMatrixNorm)
                listOf(RgbMatrix { _, _ -> glMat })
            } else {
                emptyList()
            }
            runCatching {
                exoPlayer.setVideoEffects(fxList)
                if (exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_BUFFERING) {
                    exoPlayer.prepare()
                }
            }
        } else {
            runCatching { exoPlayer.setVideoEffects(emptyList()) }
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(Color.Black)
            .clipToBounds()
    ) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current

        if (activeVisualClip == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = strings.emptyTimelineHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        } else if (!sourceAccessible) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = strings.missingMediaTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                Text(
                    text = strings.missingMediaSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val blurDp = ((evaluatedMain.blurAmount + evaluatedMain.backgroundBlurAmount * 0.45f) * 14f).dp
            val cropModifier = Modifier
                .fillMaxSize()
                .let { mod ->
                    if (!showOriginalBeforeAfter && blurDp > 0.5.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        mod.blur(blurDp)
                    } else mod
                }
                .graphicsLayer {
                    rotationZ = evaluatedMain.rotation
                    val zoom = evaluatedMain.scale.coerceIn(0.2f, 3.5f)
                    scaleX = zoom
                    scaleY = zoom
                    alpha = evaluatedMain.opacity
                    translationX = (evaluatedMain.positionX - 0.5f) * boxW
                    translationY = (evaluatedMain.positionY - 0.5f) * boxH
                }

            if (activeVisualClip.clipType == TimelineClipType.VIDEO) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) view.player = exoPlayer
                    },
                    modifier = cropModifier
                )
                // Lightweight tint/contrast preview fallback on emulators where GL video effects skip SurfaceView pass
                if (!showOriginalBeforeAfter && activeVisualClip.colorFilter != null && activeVisualClip.colorFilter.customTintArgb != 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Color(activeVisualClip.colorFilter.customTintArgb.toInt())
                                    .copy(alpha = 0.16f * activeVisualClip.colorFilter.intensity)
                            )
                    )
                }
            } else {
                val bitmap by produceState<Bitmap?>(initialValue = null, activeVisualClip.sourceUri) {
                    value = loadPreviewBitmap(context, activeVisualClip.sourceUri)
                }
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = activeVisualClip.label,
                        contentScale = ContentScale.Crop,
                        colorFilter = previewColorFilter,
                        modifier = cropModifier
                    )
                }
            }

            // Visual Effects Preview Overlays (Vignette, Glow, Light Flare, Film Grain)
            if (!showOriginalBeforeAfter) {
                if (evaluatedMain.vignetteAmount > 0.01f ||
                    evaluatedMain.glowAmount > 0.01f ||
                    evaluatedMain.lightAmount > 0.01f ||
                    evaluatedMain.grainAmount > 0.01f
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (evaluatedMain.vignetteAmount > 0.01f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = (evaluatedMain.vignetteAmount * 0.72f).coerceIn(0f, 0.8f))
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.maxDimension * 0.72f
                                )
                            )
                        }
                        if (evaluatedMain.glowAmount > 0.01f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = (evaluatedMain.glowAmount * 0.24f).coerceIn(0f, 0.35f)),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                                    radius = size.maxDimension * 0.65f
                                )
                            )
                        }
                        if (evaluatedMain.lightAmount > 0.01f) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFFFD580).copy(alpha = (evaluatedMain.lightAmount * 0.28f).coerceIn(0f, 0.35f)),
                                        Color.Transparent
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width * 0.85f, size.height * 0.85f)
                                )
                            )
                        }
                        if (evaluatedMain.grainAmount > 0.02f) {
                            val step = 18f
                            var gx = 6f
                            while (gx < size.width) {
                                var gy = 6f
                                while (gy < size.height) {
                                    val hash = (((gx.toInt() * 73856093) xor (gy.toInt() * 19349663)) and 0xFF) / 255f
                                    if (hash > 0.52f) {
                                        drawRect(
                                            color = Color.White.copy(alpha = evaluatedMain.grainAmount * 0.16f),
                                            topLeft = Offset(gx, gy),
                                            size = Size(2f, 2f)
                                        )
                                    }
                                    gy += step
                                }
                                gx += step
                            }
                        }
                    }
                }
            }

            // Side-by-Side Split Screen Comparison indicator & unfiltered left-half preview (for Image clips or divider cue)
            if (splitComparisonFraction != null) {
                val frac = splitComparisonFraction.coerceIn(0.05f, 0.95f)
                val splitX = (boxW * frac).roundToInt()
                if (activeVisualClip.clipType != TimelineClipType.VIDEO) {
                    val bitmap by produceState<Bitmap?>(initialValue = null, activeVisualClip.sourceUri) {
                        value = loadPreviewBitmap(context, activeVisualClip.sourceUri)
                    }
                    bitmap?.let { bmp ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .graphicsLayer {
                                    clip = true
                                    shape = androidx.compose.foundation.shape.GenericShape { size, _ ->
                                        lineTo(size.width * frac, 0f)
                                        lineTo(size.width * frac, size.height)
                                        lineTo(0f, size.height)
                                        close()
                                    }
                                }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(splitX, 0) }
                        .width(2.dp)
                        .fillMaxSize()
                        .background(Color.White)
                )
            }

            if (!activeVisualClip.crop.isDefault) {
                // Visual crop frame indicator
                val l = activeVisualClip.crop.left.coerceIn(0f, 0.9f)
                val t = activeVisualClip.crop.top.coerceIn(0f, 0.9f)
                val r = activeVisualClip.crop.right.coerceIn(l + 0.08f, 1f)
                val b = activeVisualClip.crop.bottom.coerceIn(t + 0.08f, 1f)
                Box(
                    modifier = Modifier
                        .offset { IntOffset((l * boxW).roundToInt(), (t * boxH).roundToInt()) }
                        .size(
                            width = with(density) { ((r - l) * boxW).toDp() },
                            height = with(density) { ((b - t) * boxH).toDp() }
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f))
                )
            }
        }

        // Image / Logo / Sticker overlays (with keyframe & animation evaluation)
        activeOverlays.forEach { ov ->
            val ovBmp by produceState<Bitmap?>(initialValue = null, ov.sourceUri) {
                value = loadPreviewBitmap(context, ov.sourceUri)
            }
            ovBmp?.let { bmp ->
                val evalOv = if (showOriginalBeforeAfter) null else {
                    EffectsCatalogAndMath.evaluateClipStateAtPlayhead(ov, trackEffects, playheadMs)
                }
                val px = evalOv?.positionX ?: ov.positionX
                val py = evalOv?.positionY ?: ov.positionY
                val scl = (evalOv?.scale ?: ov.scale).coerceIn(0.25f, 2.8f)
                val rot = evalOv?.rotation ?: ov.rotation
                val alp = evalOv?.opacity ?: ov.opacity
                val xOff = ((px - 0.5f) * boxW * 0.8f).roundToInt()
                val yOff = ((py - 0.5f) * boxH * 0.8f).roundToInt()
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = ov.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size((90 * scl).dp)
                        .offset { IntOffset(xOff, yOff) }
                        .graphicsLayer {
                            rotationZ = rot
                            alpha = alp
                        }
                )
            }
        }

        // Text / Title / Subtitle overlays (supports Bengali & all Unicode scripts cleanly)
        activeTexts.forEach { txtClip ->
            val spec = txtClip.textSpec ?: return@forEach
            val animProgress = ((playheadMs - txtClip.startTimeMs).toFloat() / 380f).coerceIn(0f, 1f)
            val animAlpha = when (spec.animation) {
                TextAnimationType.FADE_IN -> animProgress
                else -> 1f
            }
            val animScale = when (spec.animation) {
                TextAnimationType.POP -> 0.75f + (0.25f * animProgress)
                else -> 1f
            }
            val animSlideY = when (spec.animation) {
                TextAnimationType.SLIDE_UP -> (1f - animProgress) * 28f
                else -> 0f
            }
            val shownText = if (spec.animation == TextAnimationType.TYPEWRITER) {
                val chars = (spec.content.length * ((playheadMs - txtClip.startTimeMs).toFloat() /
                    txtClip.durationMs.coerceAtLeast(300L).toFloat()).coerceIn(0.08f, 1f)).roundToInt()
                spec.content.take(chars.coerceAtLeast(1))
            } else {
                spec.content
            }

            val xOff = ((txtClip.positionX - 0.5f) * boxW * 0.72f).roundToInt()
            val yOff = (((txtClip.positionY - 0.5f) * boxH * 0.78f) + animSlideY).roundToInt()
            val textAlign = when (spec.alignment) {
                TextAlignmentOption.START -> TextAlign.Start
                TextAlignmentOption.END -> TextAlign.End
                TextAlignmentOption.CENTER -> TextAlign.Center
            }
            val fontFamily = when (spec.fontOption) {
                TextFontOption.SERIF -> FontFamily.Serif
                TextFontOption.MONO -> FontFamily.Monospace
                TextFontOption.DISPLAY, TextFontOption.SANS -> FontFamily.SansSerif
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(xOff, yOff) }
                    .graphicsLayer {
                        rotationZ = txtClip.rotation
                        scaleX = animScale * txtClip.scale
                        scaleY = animScale * txtClip.scale
                        alpha = (spec.opacity * animAlpha).coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(spec.cornerRadiusDp.coerceIn(0f, 24f).dp))
                    .background(Color(spec.backgroundColorArgb.toInt()))
                    .padding(
                        horizontal = spec.paddingHorizontalDp.coerceIn(4f, 32f).dp,
                        vertical = spec.paddingVerticalDp.coerceIn(2f, 24f).dp
                    )
            ) {
                val baseFontSize = (spec.fontSizeSp * 0.68f).coerceIn(11f, 34f)
                Text(
                    text = shownText,
                    textAlign = textAlign,
                    maxLines = spec.maxLines.coerceIn(1, 6),
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = Color(spec.textColorArgb.toInt()),
                        fontSize = baseFontSize.sp,
                        lineHeight = (baseFontSize * spec.lineSpacingMultiplier.coerceIn(1.0f, 2.0f)).sp,
                        fontFamily = fontFamily,
                        textDirection = TextDirection.Content,
                        fontWeight = if (spec.fontOption == TextFontOption.DISPLAY || txtClip.clipType == TimelineClipType.TITLE) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        shadow = if (spec.hasShadow) Shadow(color = Color.Black, blurRadius = 6f) else null
                    )
                )
            }
        }
    }
}

@Composable
private fun TimelineTransportControls(
    playheadMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    isMuted: Boolean,
    isFullScreen: Boolean,
    strings: TimelineEditorStrings,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onStep: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullScreen: () -> Unit
) {
    val maxMs = totalDurationMs.coerceAtLeast(1000L)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = VideoStorageHelper.formatDurationLabel((playheadMs / 1000L).toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = playheadMs.coerceIn(0L, maxMs).toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..maxMs.toFloat(),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .testTag("timeline_preview_scrubber")
            )
            Text(
                text = VideoStorageHelper.formatDurationLabel((totalDurationMs / 1000L).toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("editor_mute_btn")
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = strings.muteClipLabel
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onStep(-1000L) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Replay5, contentDescription = strings.seekBackAction)
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_play_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                IconButton(
                    onClick = { onStep(1000L) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Forward5, contentDescription = strings.seekForwardAction)
                }
            }

            IconButton(
                onClick = onToggleFullScreen,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("editor_fullscreen_btn")
            ) {
                Icon(
                    imageVector = if (isFullScreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    contentDescription = if (isFullScreen) strings.exitFullscreenAction else strings.fullscreenAction
                )
            }
        }
    }
}

private suspend fun loadPreviewBitmap(context: android.content.Context, sourceUri: String): Bitmap? =
    withContext(Dispatchers.IO) {
        if (sourceUri.isBlank() || sourceUri.startsWith("generation://")) return@withContext null
        runCatching {
            val uri = Uri.parse(sourceUri)
            val stream = if (uri.scheme == null || uri.scheme == "file") {
                val f = File(uri.path ?: sourceUri)
                if (f.exists()) f.inputStream() else null
            } else {
                context.contentResolver.openInputStream(uri)
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            stream?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }
