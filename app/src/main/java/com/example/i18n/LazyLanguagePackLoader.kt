package com.example.i18n

import android.content.Context
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class PackReviewState(val wireValue: String) {
    REVIEWED("reviewed"),
    PARTIAL("partial"),
    DISABLED("disabled");

    companion object {
        fun fromWire(value: String?): PackReviewState = when (value?.trim()?.lowercase(Locale.ROOT)) {
            "reviewed" -> REVIEWED
            "disabled" -> DISABLED
            else -> PARTIAL
        }
    }
}

data class LazyLanguageBundle(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean,
    val status: PackReviewState,
    val reviewed: Boolean,
    val completionPercent: Int,
    val version: Int,
    val strings: Map<String, String>
)

data class MissingKeyTelemetry(
    val key: String,
    val languageCode: String,
    val fallbackUsed: String,
    val hitCount: Int
)

object LazyLanguagePackLoader {
    private val cache = ConcurrentHashMap<String, LazyLanguageBundle>()
    private val remoteOverrides = ConcurrentHashMap<String, Map<String, String>>()
    private val missingKeys = ConcurrentHashMap<String, MissingKeyTelemetry>()

    private val aliasMap = mapOf(
        "zh" to "zh-CN",
        "zh-cn" to "zh-CN",
        "zh-hans" to "zh-CN",
        "zh-sg" to "zh-CN",
        "zh-tw" to "zh-TW",
        "zh-hant" to "zh-TW",
        "zh-hk" to "zh-TW",
        "zh-mo" to "zh-TW",
        "bn-bd" to "bn",
        "bn-in" to "bn",
        "en-us" to "en",
        "en-gb" to "en",
        "ar-sa" to "ar",
        "hi-in" to "hi",
        "ur-pk" to "ur",
        "fa-ir" to "fa"
    )

    fun canonicalizeCode(rawCode: String?, defaultCode: String = "en"): String {
        val cleaned = rawCode?.trim()?.replace('_', '-') ?: ""
        if (cleaned.isEmpty()) return defaultCode
        val lower = cleaned.lowercase(Locale.ROOT)
        aliasMap[lower]?.let { return it }
        if (lower.startsWith("zh-hans")) return "zh-CN"
        if (lower.startsWith("zh-hant")) return "zh-TW"
        val exactKnown = listOf(
            "en", "bn", "ar", "hi", "ur", "zh-CN", "zh-TW", "ja", "ko",
            "fr", "de", "es", "pt", "it", "ru", "tr", "id", "ms", "th", "vi", "fa", "sw"
        )
        exactKnown.firstOrNull { it.equals(cleaned, ignoreCase = true) }?.let { return it }
        val base = lower.substringBefore('-')
        aliasMap[base]?.let { return it }
        exactKnown.firstOrNull { it.equals(base, ignoreCase = true) }?.let { return it }
        return cleaned
    }

    fun isLoadedInMemory(rawCode: String): Boolean =
        cache.containsKey(canonicalizeCode(rawCode))

    fun loadedLanguageCodes(): Set<String> = cache.keys.toSet()

    fun loadPack(context: Context?, rawCode: String): LazyLanguageBundle? {
        val canonical = canonicalizeCode(rawCode)
        cache[canonical]?.let { return it }

        val fromAssets = readAssetBundle(context, canonical)
        val overrides = remoteOverrides[canonical]
        val finalBundle = when {
            fromAssets != null && !overrides.isNullOrEmpty() ->
                fromAssets.copy(strings = fromAssets.strings + overrides)
            fromAssets != null -> fromAssets
            !overrides.isNullOrEmpty() -> LazyLanguageBundle(
                code = canonical,
                nativeName = canonical,
                englishName = canonical,
                isRtl = canonical == "ar" || canonical == "ur" || canonical == "fa",
                status = PackReviewState.PARTIAL,
                reviewed = false,
                completionPercent = 0,
                version = 1,
                strings = overrides
            )
            else -> null
        }

        if (finalBundle != null) {
            cache[canonical] = finalBundle
        }
        return finalBundle
    }

    fun applyRemoteOverrides(rawCode: String, overrides: Map<String, String>) {
        val canonical = canonicalizeCode(rawCode)
        val existingOverrides = remoteOverrides[canonical].orEmpty()
        remoteOverrides[canonical] = existingOverrides + overrides
        cache[canonical]?.let { current ->
            cache[canonical] = current.copy(strings = current.strings + overrides)
        }
    }

    fun resolveString(
        context: Context?,
        key: String,
        selectedCode: String,
        fallbackCode: String = "en",
        defaultValue: String? = null
    ): String {
        val primaryCanonical = canonicalizeCode(selectedCode)
        val fallbackCanonical = canonicalizeCode(fallbackCode, defaultCode = "en")

        val primaryPack = loadPack(context, primaryCanonical)
        primaryPack?.strings?.get(key)?.takeIf { it.isNotBlank() }?.let { return it }

        if (fallbackCanonical != primaryCanonical) {
            val fallbackPack = loadPack(context, fallbackCanonical)
            fallbackPack?.strings?.get(key)?.takeIf { it.isNotBlank() }?.let { resolved ->
                recordMissingKey(key, primaryCanonical, fallbackCanonical)
                return resolved
            }
        }

        if (primaryCanonical != "en" && fallbackCanonical != "en") {
            val enPack = loadPack(context, "en")
            enPack?.strings?.get(key)?.takeIf { it.isNotBlank() }?.let { resolved ->
                recordMissingKey(key, primaryCanonical, "en")
                return resolved
            }
        }

        val fallbackOut = defaultValue ?: key
        if (primaryCanonical != "en") {
            recordMissingKey(key, primaryCanonical, if (defaultValue != null) "default" else "key")
        }
        return fallbackOut
    }

    fun getResolvedMap(
        context: Context?,
        selectedCode: String,
        fallbackCode: String = "en"
    ): Map<String, String> {
        val primary = canonicalizeCode(selectedCode)
        val fallback = canonicalizeCode(fallbackCode, defaultCode = "en")
        val enMap = loadPack(context, "en")?.strings.orEmpty()
        val fbMap = if (fallback != "en") loadPack(context, fallback)?.strings.orEmpty() else emptyMap()
        val primaryMap = if (primary != "en" && primary != fallback) {
            loadPack(context, primary)?.strings.orEmpty()
        } else if (primary == fallback) {
            fbMap
        } else {
            emptyMap()
        }
        return enMap + fbMap + primaryMap
    }

    fun getMissingKeyTelemetry(): List<MissingKeyTelemetry> =
        missingKeys.values.sortedByDescending { it.hitCount }

    fun clearForTesting() {
        cache.clear()
        remoteOverrides.clear()
        missingKeys.clear()
    }

    private fun recordMissingKey(key: String, languageCode: String, fallbackUsed: String) {
        val mapKey = "${languageCode}::${key}"
        missingKeys.compute(mapKey) { _, prev ->
            if (prev == null) {
                MissingKeyTelemetry(key = key, languageCode = languageCode, fallbackUsed = fallbackUsed, hitCount = 1)
            } else {
                prev.copy(fallbackUsed = fallbackUsed, hitCount = prev.hitCount + 1)
            }
        }
    }

    private fun readAssetBundle(context: Context?, canonicalCode: String): LazyLanguageBundle? {
        if (context == null) return null
        val path = "i18n/$canonicalCode.json"
        val rawJson = runCatching {
            context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return null

        return parseBundleJson(rawJson, canonicalCode)
    }

    internal fun parseBundleJson(rawJson: String, fallbackCode: String): LazyLanguageBundle? {
        return runCatching {
            val root = JSONObject(rawJson)
            val stringsObj = root.optJSONObject("strings") ?: JSONObject()
            val map = LinkedHashMap<String, String>(stringsObj.length())
            val keys = stringsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = stringsObj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) {
                    map[k] = v
                }
            }
            LazyLanguageBundle(
                code = root.optString("code", fallbackCode),
                nativeName = root.optString("nativeName", fallbackCode),
                englishName = root.optString("englishName", fallbackCode),
                isRtl = root.optBoolean("isRtl", false),
                status = PackReviewState.fromWire(root.optString("status", "partial")),
                reviewed = root.optBoolean("reviewed", false),
                completionPercent = root.optInt("completionPercent", 0),
                version = root.optInt("version", 1),
                strings = map
            )
        }.getOrNull()
    }
}
