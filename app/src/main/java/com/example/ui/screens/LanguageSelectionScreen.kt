package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.LanguageData
import com.example.data.LanguageSupportStatus
import com.example.i18n.FormattingUtils
import com.example.i18n.SearchTextNormalizer
import com.example.model.AppSettings
import com.example.ui.theme.LocalAppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageSelectionScreen(
    settings: AppSettings,
    onSelectAppLanguage: (String) -> Unit,
    onSelectFallbackLanguage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val pickerStrings = strings.languagePickerUi
    var searchQuery by remember { mutableStateOf("") }

    val allLanguages = remember { LanguageData.supportedLanguages }
    val filteredLanguages = remember(searchQuery, allLanguages) {
        if (searchQuery.isBlank()) {
            allLanguages
        } else {
            allLanguages.filter { lang ->
                SearchTextNormalizer.matchesAnyField(
                    searchQuery,
                    lang.nativeName,
                    lang.englishName,
                    lang.code,
                    lang.scriptLabel
                )
            }
        }
    }

    val recommendedLanguages = remember(filteredLanguages) {
        filteredLanguages.filter { it.isRecommended }
    }

    val recentLanguages = remember(settings.recentLanguageCodes, filteredLanguages) {
        val byCode = filteredLanguages.associateBy { it.code }
        settings.recentLanguageCodes.mapNotNull { byCode[it] }
    }

    val fallbackCandidates = remember(allLanguages) {
        allLanguages.filter { it.code == "en" || it.code == "bn" || it.code == "ar" || it.code == "es" || it.code == "hi" }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("language_selection_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = pickerStrings.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = pickerStrings.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = pickerStrings.switchPreservesDataNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(pickerStrings.searchHint) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_screen_search_input")
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = pickerStrings.fallbackHeader,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = pickerStrings.fallbackDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            fallbackCandidates.forEach { lang ->
                                val isSelected = settings.fallbackLanguageCode.equals(lang.code, ignoreCase = true)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectFallbackLanguage(lang.code) },
                                    label = { Text("${lang.nativeName} (${lang.code})") },
                                    modifier = Modifier.testTag("fallback_lang_chip_${lang.code}")
                                )
                            }
                        }
                    }
                }
            }

            if (recentLanguages.isNotEmpty()) {
                item {
                    SectionBannerHeader(pickerStrings.recentlyUsedHeader)
                }
                items(recentLanguages, key = { "recent_${it.code}" }) { lang ->
                    LanguageOptionRowCard(
                        lang = lang,
                        isSelected = settings.appLanguageCode.equals(lang.code, ignoreCase = true),
                        appLanguageCode = settings.appLanguageCode,
                        pickerStrings = pickerStrings,
                        testTagPrefix = "language_recent_card_",
                        onClick = { onSelectAppLanguage(lang.code) }
                    )
                }
            }

            if (recommendedLanguages.isNotEmpty()) {
                item {
                    SectionBannerHeader(pickerStrings.recommendedHeader)
                }
                items(recommendedLanguages, key = { "rec_${it.code}" }) { lang ->
                    LanguageOptionRowCard(
                        lang = lang,
                        isSelected = settings.appLanguageCode.equals(lang.code, ignoreCase = true),
                        appLanguageCode = settings.appLanguageCode,
                        pickerStrings = pickerStrings,
                        testTagPrefix = "language_rec_card_",
                        onClick = { onSelectAppLanguage(lang.code) }
                    )
                }
            }

            item {
                SectionBannerHeader(pickerStrings.allLanguagesHeader)
            }

            if (filteredLanguages.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = pickerStrings.noResults,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredLanguages, key = { "all_${it.code}" }) { lang ->
                    LanguageOptionRowCard(
                        lang = lang,
                        isSelected = settings.appLanguageCode.equals(lang.code, ignoreCase = true),
                        appLanguageCode = settings.appLanguageCode,
                        pickerStrings = pickerStrings,
                        testTagPrefix = "language_all_card_",
                        onClick = { onSelectAppLanguage(lang.code) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SectionBannerHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageOptionRowCard(
    lang: AppLanguage,
    isSelected: Boolean,
    appLanguageCode: String,
    pickerStrings: com.example.data.LanguagePickerStrings,
    testTagPrefix: String,
    onClick: () -> Unit
) {
    val pctText = FormattingUtils.formatNumber(lang.completionPercent.toLong(), appLanguageCode)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("$testTagPrefix${lang.code}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${lang.nativeName} · ${lang.englishName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BadgePill(
                        text = if (lang.isRtl) pickerStrings.rtlBadge else pickerStrings.ltrBadge,
                        highlighted = lang.isRtl
                    )
                    BadgePill(
                        text = when (lang.supportStatus) {
                            LanguageSupportStatus.REVIEWED -> "${pickerStrings.statusReviewed} ($pctText%)"
                            LanguageSupportStatus.DISABLED -> pickerStrings.statusDisabled
                            LanguageSupportStatus.PARTIAL -> "${pickerStrings.statusPartial} ($pctText%)"
                        },
                        highlighted = lang.supportStatus == LanguageSupportStatus.REVIEWED
                    )
                    BadgePill(text = lang.code, highlighted = false)
                }
            }
            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = pickerStrings.selectedBadge,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun BadgePill(text: String, highlighted: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
