package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.LanguageDetector
import com.example.model.AppSettings
import com.example.model.SubscriptionTier
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ai_super_hub_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language_code")
        val FALLBACK_LANGUAGE = stringPreferencesKey("fallback_language_code")
        val RECENT_LANGUAGES = stringPreferencesKey("recent_language_codes")
        val AI_RESPONSE_LANGUAGE = stringPreferencesKey("ai_response_language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_MODEL = stringPreferencesKey("selected_model_id")
        val SELECTED_PROVIDER = stringPreferencesKey("selected_provider_id")
        val SUBSCRIPTION_TIER = stringPreferencesKey("subscription_tier")
        val SUBSCRIPTION_EXPIRES_AT = longPreferencesKey("subscription_expires_at")
        val FREE_DAILY_LIMIT = intPreferencesKey("free_daily_limit")
        val FREE_DAILY_USED = intPreferencesKey("free_daily_used")
        val FREE_USAGE_DAY_KEY = intPreferencesKey("free_usage_day_key")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val STREAM_TYPING_ENABLED = booleanPreferencesKey("stream_typing_enabled")
        val SAVE_CHAT_HISTORY = booleanPreferencesKey("save_chat_history")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val rawTier = SubscriptionTier.fromId(prefs[Keys.SUBSCRIPTION_TIER])
        val expiresAt = prefs[Keys.SUBSCRIPTION_EXPIRES_AT]
        val now = System.currentTimeMillis()
        // Automatic expiry check: fixed-duration plans return to Free when expired
        val effectiveTier = if (rawTier != SubscriptionTier.FREE && expiresAt != null && expiresAt <= now) {
            SubscriptionTier.FREE
        } else {
            rawTier
        }
        val effectiveExpiry = if (effectiveTier == SubscriptionTier.FREE) null else expiresAt

        val todayKey = currentDayKey()
        val storedDayKey = prefs[Keys.FREE_USAGE_DAY_KEY] ?: todayKey
        val usedToday = if (storedDayKey == todayKey) (prefs[Keys.FREE_DAILY_USED] ?: 0) else 0
        val recentRaw = prefs[Keys.RECENT_LANGUAGES].orEmpty()
        val recentList = recentRaw
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)

        AppSettings(
            appLanguageCode = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(prefs[Keys.APP_LANGUAGE] ?: "en"),
            fallbackLanguageCode = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(prefs[Keys.FALLBACK_LANGUAGE] ?: "en"),
            recentLanguageCodes = recentList,
            aiResponseLanguageCode = prefs[Keys.AI_RESPONSE_LANGUAGE] ?: LanguageDetector.AUTO_CODE,
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
            selectedModelId = prefs[Keys.SELECTED_MODEL] ?: "auto",
            selectedProviderId = prefs[Keys.SELECTED_PROVIDER] ?: "auto",
            subscriptionTier = effectiveTier,
            subscriptionExpiresAtMillis = effectiveExpiry,
            freeDailyLimit = prefs[Keys.FREE_DAILY_LIMIT] ?: 20,
            freeDailyUsed = usedToday,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            streamTypingEnabled = prefs[Keys.STREAM_TYPING_ENABLED] ?: true,
            saveChatHistory = prefs[Keys.SAVE_CHAT_HISTORY] ?: true
        )
    }

    suspend fun setAppLanguage(code: String) {
        val canonical = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(code)
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = canonical
            val existing = prefs[Keys.RECENT_LANGUAGES].orEmpty()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(canonical, ignoreCase = true) }
            val updatedRecent = (listOf(canonical) + existing).take(6)
            prefs[Keys.RECENT_LANGUAGES] = updatedRecent.joinToString(",")
        }
    }

    suspend fun setFallbackLanguage(code: String) {
        val canonical = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(code)
        context.dataStore.edit { it[Keys.FALLBACK_LANGUAGE] = canonical }
    }

    suspend fun setAiResponseLanguage(code: String) {
        val normalized = if (code.equals(LanguageDetector.AUTO_CODE, ignoreCase = true)) {
            LanguageDetector.AUTO_CODE
        } else {
            com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(code)
        }
        context.dataStore.edit { it[Keys.AI_RESPONSE_LANGUAGE] = normalized }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setSelectedModel(modelId: String) {
        context.dataStore.edit { it[Keys.SELECTED_MODEL] = modelId }
    }

    suspend fun setSelectedProvider(providerId: String) {
        context.dataStore.edit { it[Keys.SELECTED_PROVIDER] = providerId }
    }

    suspend fun setFreeDailyLimit(limit: Int) {
        context.dataStore.edit { it[Keys.FREE_DAILY_LIMIT] = limit.coerceIn(5, 200) }
    }

    suspend fun incrementDailyUsage() {
        val todayKey = currentDayKey()
        context.dataStore.edit { prefs ->
            val storedDay = prefs[Keys.FREE_USAGE_DAY_KEY] ?: todayKey
            val current = if (storedDay == todayKey) (prefs[Keys.FREE_DAILY_USED] ?: 0) else 0
            prefs[Keys.FREE_USAGE_DAY_KEY] = todayKey
            prefs[Keys.FREE_DAILY_USED] = current + 1
        }
    }

    suspend fun activateDemoPlan(tier: SubscriptionTier, durationDays: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUBSCRIPTION_TIER] = tier.id
            if (tier == SubscriptionTier.FREE || durationDays <= 0) {
                prefs.remove(Keys.SUBSCRIPTION_EXPIRES_AT)
            } else {
                val expiry = System.currentTimeMillis() + durationDays * 24L * 60L * 60L * 1000L
                prefs[Keys.SUBSCRIPTION_EXPIRES_AT] = expiry
            }
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setStreamTypingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STREAM_TYPING_ENABLED] = enabled }
    }

    suspend fun setSaveChatHistory(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAVE_CHAT_HISTORY] = enabled }
    }

    private fun currentDayKey(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }
}
