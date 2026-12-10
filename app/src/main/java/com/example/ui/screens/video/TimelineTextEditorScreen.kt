package com.example.ui.screens.video

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TextAnimationType
import com.example.video.timeline.TextFontOption
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineTextSpec
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun TimelineTextEditorScreen(
    viewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.editor
    val timelineState by viewModel.timelineState.collectAsStateWithLifecycle()
    val selectedClipId by viewModel.selectedClipId.collectAsStateWithLifecycle()
    val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()

    val editingClip = remember(timelineState, selectedClipId) {
        timelineState?.clips?.firstOrNull { it.clipId == selectedClipId && it.clipType.isTextual }
    }
    val initialSpec = editingClip?.textSpec ?: TimelineTextSpec()

    var content by remember(editingClip?.clipId) { mutableStateOf(initialSpec.content) }
    var clipType by remember(editingClip?.clipId) {
        mutableStateOf(editingClip?.clipType ?: TimelineClipType.TEXT)
    }
    var fontOption by remember(editingClip?.clipId) { mutableStateOf(initialSpec.fontOption) }
    var fontSizeSp by remember(editingClip?.clipId) { mutableFloatStateOf(initialSpec.fontSizeSp) }
    var textColorArgb by remember(editingClip?.clipId) { mutableLongStateOf(initialSpec.textColorArgb) }
    var bgColorArgb by remember(editingClip?.clipId) { mutableLongStateOf(initialSpec.backgroundColorArgb) }
    var outlineWidthPx by remember(editingClip?.clipId) { mutableFloatStateOf(initialSpec.outlineWidthPx) }
    var hasShadow by remember(editingClip?.clipId) { mutableStateOf(initialSpec.hasShadow) }
    var alignment by remember(editingClip?.clipId) { mutableStateOf(initialSpec.alignment) }
    var opacity by remember(editingClip?.clipId) { mutableFloatStateOf(initialSpec.opacity) }
    var animation by remember(editingClip?.clipId) { mutableStateOf(initialSpec.animation) }
    var posX by remember(editingClip?.clipId) { mutableFloatStateOf(editingClip?.positionX ?: 0.5f) }
    var posY by remember(editingClip?.clipId) { mutableFloatStateOf(editingClip?.positionY ?: 0.78f) }
    var rotation by remember(editingClip?.clipId) { mutableFloatStateOf(editingClip?.rotation ?: 0f) }
    var startSecText by remember(editingClip?.clipId) {
        mutableStateOf(((editingClip?.startTimeMs ?: playheadMs) / 1000.0).toString())
    }
    var endSecText by remember(editingClip?.clipId) {
        val defaultEnd = (editingClip?.endTimeMs ?: (playheadMs + 3000L))
        mutableStateOf((defaultEnd / 1000.0).toString())
    }

    val colorSwatches = listOf(
        0xFFFFFFFFL, 0xFF000000L, 0xFFFFEB3BL, 0xFF00E5FFL,
        0xFFFF5252L, 0xFF69F0AEL, 0xFFE040FBL
    )
    val bgSwatches = listOf(
        0x00000000L, 0x66000000L, 0xCC000000L, 0xCCFFFFFFL, 0xCC1E3A8AL, 0xCCB91C1CL
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.textEditorTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(strings.textContentLabel) },
                    placeholder = { Text(strings.textContentPlaceholder) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_editor_input")
                )

                Text(strings.textKindLabel, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TimelineClipType.TEXT to strings.kindText,
                        TimelineClipType.TITLE to strings.kindTitle,
                        TimelineClipType.SUBTITLE to strings.kindSubtitle
                    ).forEach { (kind, label) ->
                        FilterChip(
                            selected = clipType == kind,
                            onClick = { clipType = kind },
                            label = { Text(label) }
                        )
                    }
                }

                Text(strings.fontLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TextFontOption.entries.forEach { font ->
                        FilterChip(
                            selected = fontOption == font,
                            onClick = { fontOption = font },
                            label = { Text(font.wireId.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                Text("${strings.fontSizeLabel}: ${fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelMedium)
                Slider(value = fontSizeSp, onValueChange = { fontSizeSp = it }, valueRange = 14f..54f)

                Text(strings.textColorLabel, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorSwatches.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    width = if (textColorArgb == argb) 3.dp else 1.dp,
                                    color = if (textColorArgb == argb) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { textColorArgb = argb }
                        )
                    }
                }

                Text(strings.bgColorLabel, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    bgSwatches.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    width = if (bgColorArgb == argb) 3.dp else 1.dp,
                                    color = if (bgColorArgb == argb) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { bgColorArgb = argb }
                        )
                    }
                }

                Text("${strings.outlineLabel}: ${outlineWidthPx.roundToInt()}px", style = MaterialTheme.typography.labelMedium)
                Slider(value = outlineWidthPx, onValueChange = { outlineWidthPx = it }, valueRange = 0f..6f)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.shadowLabel)
                    Switch(checked = hasShadow, onCheckedChange = { hasShadow = it })
                }

                Text(strings.alignmentLabel, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextAlignmentOption.entries.forEach { opt ->
                        FilterChip(
                            selected = alignment == opt,
                            onClick = { alignment = opt },
                            label = { Text(opt.wireId.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                Text("${strings.positionXLabel}: ${(posX * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = posX, onValueChange = { posX = it }, valueRange = 0.1f..0.9f)

                Text("${strings.positionYLabel}: ${(posY * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = posY, onValueChange = { posY = it }, valueRange = 0.1f..0.9f)

                Text("${strings.toolRotate}: ${rotation.roundToInt()}°", style = MaterialTheme.typography.labelMedium)
                Slider(value = rotation, onValueChange = { rotation = it }, valueRange = -45f..45f)

                Text("${strings.opacityLabel}: ${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.15f..1.0f)

                Text(strings.animationLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TextAnimationType.entries.forEach { anim ->
                        FilterChip(
                            selected = animation == anim,
                            onClick = { animation = anim },
                            label = { Text(anim.wireId.replace('_', ' ')) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = startSecText,
                        onValueChange = { startSecText = it },
                        label = { Text("${strings.clipStartLabel} (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endSecText,
                        onValueChange = { endSecText = it },
                        label = { Text("${strings.clipEndLabel} (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val sMs = ((startSecText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
                        val eMs = ((endSecText.toDoubleOrNull() ?: 3.0) * 1000.0).toLong().coerceAtLeast(sMs + 500L)
                        viewModel.upsertTextLayer(
                            existingClipId = editingClip?.clipId,
                            clipType = clipType,
                            spec = TimelineTextSpec(
                                content = content.trim(),
                                fontOption = fontOption,
                                fontSizeSp = fontSizeSp,
                                textColorArgb = textColorArgb,
                                backgroundColorArgb = bgColorArgb,
                                outlineWidthPx = outlineWidthPx,
                                hasShadow = hasShadow,
                                alignment = alignment,
                                opacity = opacity,
                                animation = animation
                            ),
                            startMs = sMs,
                            endMs = eMs,
                            positionX = posX,
                            positionY = posY,
                            rotation = rotation
                        )
                        if (content.isNotBlank()) onBack()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_editor_apply_btn")
                ) {
                    Text(strings.applyTextAction)
                }
                Spacer(modifier = Modifier.size(12.dp))
            }
        }
    }
}
