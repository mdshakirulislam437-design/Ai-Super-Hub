package com.example.ui.screens.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceCatalogHelper
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.VoiceStudioViewModel

@Composable
fun VoiceLibraryScreen(
    voiceViewModel: VoiceStudioViewModel,
    onBack: () -> Unit,
    onOpenVoicePreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val voiceCatalog by voiceViewModel.voiceCatalog.collectAsStateWithLifecycle()
    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val searchQuery by voiceViewModel.librarySearchQuery.collectAsStateWithLifecycle()
    val langFilter by voiceViewModel.libraryLanguageFilter.collectAsStateWithLifecycle()
    val styleFilter by voiceViewModel.libraryStyleFilter.collectAsStateWithLifecycle()
    val favoritesOnly by voiceViewModel.libraryFavoritesOnly.collectAsStateWithLifecycle()
    val isCloudConnected by voiceViewModel.isCloudTtsConnected.collectAsStateWithLifecycle()
    val cloningMessage by voiceViewModel.voiceCloningMessage.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        voiceViewModel.refreshVoiceCatalog()
    }

    val filteredVoices = VoiceCatalogHelper.filterVoices(
        voices = voiceCatalog,
        languageCode = langFilter,
        styleWireId = styleFilter,
        searchQuery = searchQuery,
        favoritesOnly = favoritesOnly,
        favoriteIds = snapshot.favoriteVoiceIds
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.voiceLibraryTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = voiceViewModel::refreshVoiceCatalog,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = strings.voiceLibraryTitle)
                }
            }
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
                item(key = "voice_lib_banner") {
                    VoiceProviderStatusBanner(
                        isCloudTtsConnected = isCloudConnected,
                        voiceCloningMessage = cloningMessage,
                        strings = strings
                    )
                }

                item(key = "voice_lib_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = voiceViewModel::updateLibrarySearch,
                            placeholder = { Text(strings.searchHint) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { voiceViewModel.updateLibrarySearch("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = strings.cancelAction)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_library_search_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = favoritesOnly,
                                onClick = voiceViewModel::toggleLibraryFavoritesOnly,
                                label = { Text(strings.favoritesOnlyLabel) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (favoritesOnly) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("voice_library_fav_filter")
                            )
                        }

                        VoiceLanguageChipRow(
                            selectedCode = langFilter,
                            includeAllOption = true,
                            allLabel = strings.allFilterLabel,
                            onSelectCode = voiceViewModel::updateLibraryLangFilter,
                            testTagPrefix = "voice_lib_lang"
                        )

                        VoiceStyleChipRow(
                            selectedStyle = styleFilter,
                            includeAllOption = true,
                            allLabel = strings.allFilterLabel,
                            onSelectStyle = voiceViewModel::updateLibraryStyleFilter,
                            testTagPrefix = "voice_lib_style"
                        )
                    }
                }

                items(filteredVoices, key = { "${it.providerId}_${it.voiceId}" }) { voice ->
                    val isSelected = preferences.selectedVoiceId == voice.voiceId
                    val isFav = voice.voiceId in snapshot.favoriteVoiceIds
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                voiceViewModel.openVoiceDetails(voice)
                                onOpenVoicePreview()
                            }
                            .testTag("voice_lib_card_${voice.voiceId}")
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${voice.providerId} · ${voice.voiceStyle} · ${voice.genderLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { voiceViewModel.toggleFavoriteVoice(voice.voiceId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = strings.favoritesOnlyLabel,
                                        tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (voice.voiceDescription.isNotBlank()) {
                                Text(
                                    text = voice.voiceDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "${strings.languageLabel}: ${voice.supportedLanguages.joinToString(", ") { it.uppercase() }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    enabled = voice.available || voice.isDemoVoice,
                                    onClick = { voiceViewModel.previewVoiceCatalogSample(voice) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_lib_preview_${voice.voiceId}")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.previewSampleAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Button(
                                    enabled = voice.available || voice.isDemoVoice,
                                    onClick = { voiceViewModel.selectVoice(voice) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_lib_select_${voice.voiceId}")
                                ) {
                                    if (isSelected) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(strings.selectVoiceAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item(key = "voice_lib_bottom_space") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        StickyVoicePlayerBar(
            target = playbackTarget,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            strings = strings,
            onTogglePlayPause = voiceViewModel::togglePlayPause,
            onStop = { voiceViewModel.stopPlayback() },
            onOpenPreview = onOpenVoicePreview
        )
    }
}
