package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterCategory
import com.example.video.effects.ColorFilterSpec
import com.example.video.effects.EffectPresetItem
import com.example.video.effects.EffectPresetRepository
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.EffectsPresetLibrarySnapshot
import com.example.video.effects.RecentEffectUsage
import com.example.video.effects.TimedVisualEffect
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineTransition
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EffectsStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = EffectPresetRepository(application)

    private val _activeUserId = MutableStateFlow("")

    private val _customPresets = MutableStateFlow<List<EffectPresetItem>>(emptyList())
    private val _customFilters = MutableStateFlow<List<ColorFilterSpec>>(emptyList())
    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    private val _recentUsages = MutableStateFlow<List<RecentEffectUsage>>(emptyList())
    val recentUsages: StateFlow<List<RecentEffectUsage>> = _recentUsages.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilterCategory = MutableStateFlow<ColorFilterCategory?>(null)
    val selectedFilterCategory: StateFlow<ColorFilterCategory?> = _selectedFilterCategory.asStateFlow()

    private val _showOriginalBeforeAfter = MutableStateFlow(false)
    val showOriginalBeforeAfter: StateFlow<Boolean> = _showOriginalBeforeAfter.asStateFlow()

    private val _splitComparisonEnabled = MutableStateFlow(false)
    val splitComparisonEnabled: StateFlow<Boolean> = _splitComparisonEnabled.asStateFlow()

    private val _splitComparisonFraction = MutableStateFlow(0.5f)
    val splitComparisonFraction: StateFlow<Float> = _splitComparisonFraction.asStateFlow()

    private val _copiedVisualEffects = MutableStateFlow<List<TimedVisualEffect>>(emptyList())
    val copiedVisualEffects: StateFlow<List<TimedVisualEffect>> = _copiedVisualEffects.asStateFlow()

    private val _copiedTransition = MutableStateFlow<TimelineTransition?>(null)
    val copiedTransition: StateFlow<TimelineTransition?> = _copiedTransition.asStateFlow()

    val allFilters: StateFlow<List<ColorFilterSpec>> = _customFilters
        .combine(_searchQuery) { custom, q ->
            val combined = EffectsCatalogAndMath.builtInFilters + custom
            val query = q.trim()
            if (query.isBlank()) combined
            else combined.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.category.wireId.contains(query, ignoreCase = true)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), EffectsCatalogAndMath.builtInFilters)

    val allPresets: StateFlow<List<EffectPresetItem>> = combine(
        _customPresets,
        _favoriteIds
    ) { custom, favs ->
        (EffectsCatalogAndMath.builtInPresets + custom).map { preset ->
            preset.copy(isFavorite = preset.presetId in favs)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), EffectsCatalogAndMath.builtInPresets)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank() || _activeUserId.value == uid) return
        _activeUserId.value = uid
        viewModelScope.launch {
            val snap = repository.loadSnapshot(uid)
            _customPresets.value = snap.customPresets
            _customFilters.value = snap.customFilters
            _favoriteIds.value = snap.favoriteIds
            _recentUsages.value = snap.recentUsages
        }
    }

    fun onUserSignedOut() {
        _activeUserId.value = ""
        _customPresets.value = emptyList()
        _customFilters.value = emptyList()
        _favoriteIds.value = emptySet()
        _recentUsages.value = emptyList()
        _showOriginalBeforeAfter.value = false
        _splitComparisonEnabled.value = false
        _copiedVisualEffects.value = emptyList()
        _copiedTransition.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilterCategory(category: ColorFilterCategory?) {
        _selectedFilterCategory.value = category
    }

    fun setBeforeAfterOriginal(showOriginal: Boolean) {
        _showOriginalBeforeAfter.value = showOriginal
    }

    fun toggleBeforeAfter() {
        _showOriginalBeforeAfter.value = !_showOriginalBeforeAfter.value
    }

    fun toggleSplitComparison() {
        _splitComparisonEnabled.value = !_splitComparisonEnabled.value
        if (_splitComparisonEnabled.value) {
            _showOriginalBeforeAfter.value = false
        }
    }

    fun setSplitComparisonFraction(fraction: Float) {
        _splitComparisonFraction.value = fraction.coerceIn(0.05f, 0.95f)
    }

    fun toggleFavorite(itemId: String) {
        val current = _favoriteIds.value
        _favoriteIds.value = if (itemId in current) current - itemId else current + itemId
        persistSnapshot()
    }

    fun recordUsage(id: String, kind: String, label: String) {
        val updated = (listOf(RecentEffectUsage(id = id, kind = kind, label = label)) +
            _recentUsages.value.filterNot { it.id == id && it.kind == kind })
            .take(20)
        _recentUsages.value = updated
        persistSnapshot()
    }

    fun copyVisualEffects(effects: List<TimedVisualEffect>) {
        _copiedVisualEffects.value = effects
        _events.tryEmit("Copied ${effects.size} visual effect(s)")
    }

    fun copyTransition(transition: TimelineTransition?) {
        _copiedTransition.value = transition
        if (transition != null) {
            _events.tryEmit("Copied transition")
        }
    }

    fun createCustomFilter(
        name: String,
        correction: ColorCorrectionSettings,
        tintArgb: Long = 0L
    ): ColorFilterSpec? {
        val cleanName = name.trim().take(36)
        if (cleanName.isBlank()) return null
        val filter = ColorFilterSpec(
            filterId = TimelineEngine.newId("cfilter"),
            name = cleanName,
            category = ColorFilterCategory.CUSTOM,
            intensity = 1.0f,
            isCustom = true,
            customTintArgb = tintArgb,
            customCorrection = correction.clamped()
        )
        _customFilters.value = listOf(filter) + _customFilters.value
        persistSnapshot()
        _events.tryEmit("Saved custom filter: $cleanName")
        return filter
    }

    fun deleteCustomFilter(filterId: String) {
        _customFilters.value = _customFilters.value.filterNot { it.filterId == filterId }
        _favoriteIds.value = _favoriteIds.value - filterId
        persistSnapshot()
    }

    fun saveCustomPresetFromClip(name: String, clip: TimelineClip): EffectPresetItem? {
        val cleanName = name.trim().take(40)
        if (cleanName.isBlank()) return null
        val preset = EffectPresetItem(
            presetId = TimelineEngine.newId("cpreset"),
            name = cleanName,
            category = "custom",
            isBuiltIn = false,
            isFavorite = false,
            colorCorrection = clip.colorCorrection,
            filterSpec = clip.colorFilter,
            visualEffects = clip.visualEffects,
            animations = clip.animations
        )
        _customPresets.value = listOf(preset) + _customPresets.value
        persistSnapshot()
        _events.tryEmit("Saved preset: $cleanName")
        return preset
    }

    fun renameCustomPreset(presetId: String, newName: String) {
        val clean = newName.trim().take(40)
        if (clean.isBlank()) return
        _customPresets.value = _customPresets.value.map {
            if (it.presetId == presetId && !it.isBuiltIn) it.copy(name = clean) else it
        }
        persistSnapshot()
    }

    fun deleteCustomPreset(presetId: String) {
        _customPresets.value = _customPresets.value.filterNot { it.presetId == presetId && !it.isBuiltIn }
        _favoriteIds.value = _favoriteIds.value - presetId
        persistSnapshot()
    }

    private fun persistSnapshot() {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        val snap = EffectsPresetLibrarySnapshot(
            customPresets = _customPresets.value,
            customFilters = _customFilters.value,
            favoriteIds = _favoriteIds.value,
            recentUsages = _recentUsages.value
        )
        viewModelScope.launch {
            repository.saveSnapshot(uid, snap)
        }
    }
}
