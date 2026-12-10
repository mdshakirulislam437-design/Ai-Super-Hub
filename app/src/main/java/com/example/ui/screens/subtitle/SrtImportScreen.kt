package com.example.ui.screens.subtitle

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleStudioHelpers
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SubtitleEditorViewModel

@Composable
fun SrtImportScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    onBack: () -> Unit,
    onImported: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val pendingImport by subtitleViewModel.pendingSrtImport.collectAsStateWithLifecycle()
    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val activeTrack = bundle?.tracks?.firstOrNull { it.trackId == bundle?.activeTrackId }
        ?: bundle?.tracks?.firstOrNull()

    var rawSrtInput by remember { mutableStateOf("") }
    var importLang by remember(activeTrack?.targetLanguage) {
        mutableStateOf(activeTrack?.targetLanguage ?: "en")
    }

    val srtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            subtitleViewModel.previewSrtImport(uri, importLang)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.importSrtTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "srt_import_controls") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = strings.importSrtDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                SubtitleStudioHelpers.supportedLanguages.forEach { lang ->
                                    FilterChip(
                                        selected = importLang == lang.code,
                                        onClick = { importLang = lang.code },
                                        label = { Text(lang.nativeLabel) }
                                    )
                                }
                            }

                            Button(
                                onClick = { srtPicker.launch(arrayOf("application/x-subrip", "text/plain", "*/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("srt_choose_file_btn")
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.chooseSrtFileAction)
                            }

                            OutlinedTextField(
                                value = rawSrtInput,
                                onValueChange = { rawSrtInput = it },
                                placeholder = { Text(strings.pasteSrtHint) },
                                minLines = 5,
                                maxLines = 10,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .testTag("srt_raw_paste_input")
                            )

                            OutlinedButton(
                                onClick = { subtitleViewModel.previewRawSrtText(rawSrtInput, importLang) },
                                enabled = rawSrtInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("srt_parse_preview_btn")
                            ) {
                                Text(strings.parsePreviewAction)
                            }
                        }
                    }
                }

                pendingImport?.let { parsed ->
                    item(key = "srt_preview_summary") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "${parsed.segments.size} valid segments · ${parsed.skippedBlocks} skipped",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                parsed.errors.take(4).forEach { err ->
                                    Text(
                                        text = "• $err",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            subtitleViewModel.applyPendingSrtImport(replaceExisting = true)
                                            onImported()
                                        },
                                        enabled = parsed.segments.isNotEmpty(),
                                        modifier = Modifier.weight(1f).testTag("srt_import_replace_btn")
                                    ) {
                                        Text(strings.importReplaceAction)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            subtitleViewModel.applyPendingSrtImport(replaceExisting = false)
                                            onImported()
                                        },
                                        enabled = parsed.segments.isNotEmpty(),
                                        modifier = Modifier.weight(1f).testTag("srt_import_append_btn")
                                    ) {
                                        Text(strings.importAppendAction)
                                    }
                                }
                            }
                        }
                    }

                    items(parsed.segments.take(40), key = { it.segmentId }) { seg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${SrtParserAndFormatter.formatSrtTimestamp(seg.startTime)} --> ${SrtParserAndFormatter.formatSrtTimestamp(seg.endTime)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(text = seg.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
