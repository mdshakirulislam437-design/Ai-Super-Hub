package com.example.audio

import com.squareup.moshi.JsonClass

enum class VoiceLanguageOption(
    val code: String,
    val nativeLabel: String,
    val englishName: String,
    val isRtl: Boolean = false
) {
    BENGALI("bn", "বাংলা (BN)", "Bengali", false),
    ENGLISH("en", "English (EN)", "English", false),
    HINDI("hi", "हिन्दी (HI)", "Hindi", false),
    ARABIC("ar", "العربية (AR)", "Arabic", true),
    URDU("ur", "اردو (UR)", "Urdu", true),
    PERSIAN("fa", "فارسی (FA)", "Persian", true),
    SPANISH("es", "Español (ES)", "Spanish", false),
    FRENCH("fr", "Français (FR)", "French", false),
    GERMAN("de", "Deutsch (DE)", "German", false);

    companion object {
        fun fromCode(code: String?): VoiceLanguageOption =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ENGLISH

        fun isRtlCode(code: String?): Boolean =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }?.isRtl == true
    }
}

enum class VoiceStyleCategory(val wireId: String) {
    NATURAL("natural"),
    NARRATION("narration"),
    DOCUMENTARY("documentary"),
    EDUCATIONAL("educational"),
    CALM("calm"),
    ENERGETIC("energetic"),
    STORYTELLING("storytelling"),
    NEWS("news"),
    CONVERSATIONAL("conversational");

    companion object {
        fun fromWire(value: String?): VoiceStyleCategory =
            entries.firstOrNull { it.wireId.equals(value?.trim(), ignoreCase = true) } ?: NARRATION
    }
}

enum class NarrationSegmentStatus(val wireId: String) {
    IDLE("idle"),
    QUEUED("queued"),
    GENERATING("generating"),
    COMPLETED("completed"),
    FAILED("failed"),
    CANCELLED("cancelled");

    companion object {
        fun fromWire(value: String?): NarrationSegmentStatus =
            entries.firstOrNull { it.wireId.equals(value?.trim(), ignoreCase = true) } ?: IDLE
    }
}

enum class VoiceScriptAssistAction {
    GENERATE_SCRIPT,
    IMPROVE_NARRATION,
    SIMPLIFY_TEXT,
    SUMMARIZE_SCRIPT,
    TRANSLATE_SCRIPT,
    CONVERT_DOCUMENTARY,
    CONVERT_EDUCATIONAL,
    CONVERT_STORYTELLING,
    SCENE_BY_SCENE_NARRATION
}

@JsonClass(generateAdapter = true)
data class VoiceCatalogEntry(
    val voiceId: String,
    val providerId: String,
    val displayName: String,
    val supportedLanguages: List<String>,
    val supportedStyles: List<String> = VoiceStyleCategory.entries.map { it.wireId },
    val genderLabel: String = "neutral",
    val voiceDescription: String = "",
    val sampleAudioUri: String = "",
    val available: Boolean = false,
    val voiceStyle: String = "narration",
    val providerMetadata: Map<String, String> = emptyMap(),
    val isDemoVoice: Boolean = false
)

@JsonClass(generateAdapter = true)
data class NarrationSegment(
    val segmentId: String,
    val projectId: String = "default",
    val order: Int = 0,
    val text: String = "",
    val language: String = "en",
    val voiceId: String = "alloy",
    val providerId: String = "auto",
    val style: String = "narration",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val pronunciationHint: String = "",
    val generatedAudioUri: String = "",
    val durationMs: Long = 0L,
    val pauseBeforeMs: Long = 350L,
    val generationStatus: String = NarrationSegmentStatus.IDLE.wireId,
    val isDemoAudio: Boolean = false,
    val errorMessage: String? = null,
    val metadata: Map<String, String> = emptyMap()
) {
    val statusEnum: NarrationSegmentStatus
        get() = NarrationSegmentStatus.fromWire(generationStatus)
}

@JsonClass(generateAdapter = true)
data class NarrationScriptDraft(
    val draftId: String,
    val projectId: String = "default",
    val title: String = "Untitled Narration Script",
    val originalScript: String = "",
    val pendingAiSuggestion: String? = null,
    val pendingAiActionLabel: String = "",
    val segments: List<NarrationSegment> = emptyList(),
    val combinedAudioUri: String = "",
    val combinedDurationMs: Long = 0L,
    val combinedIsDemo: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class VoiceGenerationHistoryItem(
    val generationId: String,
    val userId: String,
    val projectId: String = "default",
    val title: String,
    val text: String,
    val language: String,
    val voiceId: String,
    val providerId: String,
    val style: String,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val pronunciationHint: String = "",
    val filePath: String = "",
    val durationMs: Long = 0L,
    val isDemoAudio: Boolean = false,
    val isPreviewOnly: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val waveformPeaks: List<Float> = emptyList(),
    val metadata: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class VoiceStudioPreferences(
    val selectedLanguageCode: String = "bn",
    val autoDetectLanguage: Boolean = false,
    val selectedStyle: String = "narration",
    val selectedVoiceId: String = "nova",
    val selectedProviderId: String = "auto",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val pronunciationHint: String = "",
    val volume: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class VoiceStudioSettingsConfig(
    val confirmBeforeSendVoiceChat: Boolean = true,
    val autoPlayVoiceResponses: Boolean = false,
    val preferredSttMode: String = "backend_audio",
    val assistantHandsFreeContinue: Boolean = true,
    val saveVoiceHistory: Boolean = true,
    val saveTranscriptHistory: Boolean = true,
    val preferredTranslationTarget: String = "en"
)

@JsonClass(generateAdapter = true)
data class VoiceChatTurn(
    val turnId: String,
    val role: String, // "user" | "assistant"
    val text: String,
    val language: String = "en",
    val audioFilePath: String = "",
    val durationMs: Long = 0L,
    val providerId: String = "",
    val isDemoAudio: Boolean = false,
    val isAssistantMode: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class VoiceTranscriptSegment(
    val segmentId: String,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val text: String = "",
    val confidence: Float? = null
)

@JsonClass(generateAdapter = true)
data class AudioTranscriptionItem(
    val transcriptionId: String,
    val userId: String,
    val projectId: String = "default",
    val title: String,
    val sourceFileName: String = "",
    val sourceAudioPath: String = "",
    val transcriptText: String,
    val translatedText: String = "",
    val detectedLanguage: String = "en",
    val targetTranslationLanguage: String = "",
    val providerId: String = "whisper",
    val hasTimestamps: Boolean = false,
    val isUncertain: Boolean = false,
    val segments: List<VoiceTranscriptSegment> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class VoiceUserStudioSnapshot(
    val userId: String,
    val preferences: VoiceStudioPreferences = VoiceStudioPreferences(),
    val voiceSettings: VoiceStudioSettingsConfig = VoiceStudioSettingsConfig(),
    val scriptDrafts: List<NarrationScriptDraft> = emptyList(),
    val generationHistory: List<VoiceGenerationHistoryItem> = emptyList(),
    val transcriptions: List<AudioTranscriptionItem> = emptyList(),
    val voiceChatHistory: List<VoiceChatTurn> = emptyList(),
    val favoriteVoiceIds: Set<String> = emptySet(),
    val favoriteHistoryIds: Set<String> = emptySet()
)

data class NarrationSegmentTiming(
    val segmentId: String,
    val order: Int,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val pauseBeforeMs: Long,
    val text: String,
    val hasAudio: Boolean
)

sealed interface VoiceValidationResult {
    data object Valid : VoiceValidationResult
    data class Invalid(val message: String) : VoiceValidationResult
}

object VoiceTextSegmentation {

    /**
     * Safely splits long narration scripts into ordered segments preserving paragraphs
     * and multilingual punctuation (including '.', '!', '?', '।', '۔', '؟').
     */
    fun splitIntoParagraphSegments(
        rawText: String,
        maxCharsPerSegment: Int = 650
    ): List<String> {
        val normalized = rawText.replace("\r\n", "\n").trim()
        if (normalized.isBlank()) return emptyList()
        val safeMax = maxCharsPerSegment.coerceIn(100, 2400)

        val paragraphs = normalized
            .split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val output = mutableListOf<String>()
        for (para in paragraphs) {
            if (para.length <= safeMax) {
                output.add(para)
            } else {
                output.addAll(splitParagraphBySentences(para, safeMax))
            }
        }
        return output
    }

    private fun splitParagraphBySentences(paragraph: String, maxChars: Int): List<String> {
        val sentenceRegex = Regex("(?<=[.!?।۔؟])\\s+")
        val sentences = paragraph.split(sentenceRegex).map { it.trim() }.filter { it.isNotEmpty() }
        val result = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flushBuffer() {
            if (buffer.isNotEmpty()) {
                result.add(buffer.toString().trim())
                buffer.clear()
            }
        }

        for (sentence in sentences) {
            if (sentence.length > maxChars) {
                flushBuffer()
                // Hard word-boundary split for unusually long unbroken text
                val words = sentence.split(Regex("\\s+"))
                for (w in words) {
                    if (buffer.isNotEmpty() && buffer.length + 1 + w.length > maxChars) {
                        flushBuffer()
                    }
                    if (w.length > maxChars) {
                        flushBuffer()
                        var start = 0
                        while (start < w.length) {
                            val end = (start + maxChars).coerceAtMost(w.length)
                            result.add(w.substring(start, end))
                            start = end
                        }
                    } else {
                        if (buffer.isNotEmpty()) buffer.append(' ')
                        buffer.append(w)
                    }
                }
                flushBuffer()
            } else if (buffer.isEmpty()) {
                buffer.append(sentence)
            } else if (buffer.length + 1 + sentence.length <= maxChars) {
                buffer.append(' ').append(sentence)
            } else {
                flushBuffer()
                buffer.append(sentence)
            }
        }
        flushBuffer()
        return result
    }

    /**
     * Heuristic Unicode script detection across priority languages (bn, hi, ar, ur, fa, es, fr, en).
     */
    fun detectLanguageHeuristic(text: String): String {
        val sample = text.trim()
        if (sample.isEmpty()) return "en"

        var bengaliCount = 0
        var devanagariCount = 0
        var arabicScriptCount = 0
        var urduSpecificCount = 0
        var persianSpecificCount = 0
        var spanishHints = 0
        var frenchHints = 0
        var germanHints = 0

        for (ch in sample) {
            when (ch.code) {
                in 0x0980..0x09FF -> bengaliCount++
                in 0x0900..0x097F -> devanagariCount++
                in 0x0600..0x06FF, in 0x0750..0x077F -> {
                    arabicScriptCount++
                    when (ch) {
                        '\u0679', '\u0688', '\u0691', '\u06BA', '\u06C1', '\u06D2', '\u06BE' -> urduSpecificCount++
                        '\u067E', '\u0686', '\u0698', '\u06AF', '\u06CC' -> persianSpecificCount++
                    }
                }
                'ñ'.code, 'Ñ'.code, '¿'.code, '¡'.code -> spanishHints++
                'ç'.code, 'Ç'.code, 'œ'.code, 'ê'.code, 'è'.code, 'à'.code -> frenchHints++
                'ß'.code, 'ä'.code, 'Ä'.code, 'ö'.code, 'Ö'.code, 'ü'.code, 'Ü'.code -> germanHints++
            }
        }

        return when {
            bengaliCount >= 2 || (bengaliCount > 0 && bengaliCount >= arabicScriptCount && bengaliCount >= devanagariCount) -> "bn"
            devanagariCount >= 2 || (devanagariCount > 0 && devanagariCount >= arabicScriptCount) -> "hi"
            arabicScriptCount > 0 -> when {
                urduSpecificCount > 0 && urduSpecificCount >= persianSpecificCount -> "ur"
                persianSpecificCount > 0 -> "fa"
                else -> "ar"
            }
            spanishHints > 0 -> "es"
            frenchHints > 0 -> "fr"
            germanHints > 0 -> "de"
            else -> "en"
        }
    }
}

object VoiceCatalogHelper {

    private val priorityLangCodes = listOf("bn", "en", "hi", "ar", "ur", "fa", "es", "fr", "de")
    private val allStyles = VoiceStyleCategory.entries.map { it.wireId }

    fun buildDemoModeCatalog(): List<VoiceCatalogEntry> = listOf(
        VoiceCatalogEntry(
            voiceId = "demo_nova",
            providerId = "demo_local",
            displayName = "Nova Demo (Warm Narration)",
            supportedLanguages = priorityLangCodes,
            supportedStyles = listOf(
                VoiceStyleCategory.NATURAL.wireId,
                VoiceStyleCategory.NARRATION.wireId,
                VoiceStyleCategory.CONVERSATIONAL.wireId,
                VoiceStyleCategory.NEWS.wireId
            ),
            genderLabel = "female",
            voiceDescription = "Demo Mode cadence preview narrator (synthetic tone preview; connect cloud TTS for neural voice).",
            available = true,
            voiceStyle = VoiceStyleCategory.NARRATION.wireId,
            providerMetadata = mapOf("mode" to "demo", "pitch" to "supported"),
            isDemoVoice = true
        ),
        VoiceCatalogEntry(
            voiceId = "demo_onyx",
            providerId = "demo_local",
            displayName = "Onyx Demo (Documentary)",
            supportedLanguages = listOf("en", "bn", "hi", "ar", "ur"),
            supportedStyles = listOf(
                VoiceStyleCategory.DOCUMENTARY.wireId,
                VoiceStyleCategory.NEWS.wireId,
                VoiceStyleCategory.NARRATION.wireId
            ),
            genderLabel = "male",
            voiceDescription = "Demo Mode deep documentary pacing preview for timeline testing.",
            available = true,
            voiceStyle = VoiceStyleCategory.DOCUMENTARY.wireId,
            providerMetadata = mapOf("mode" to "demo", "pitch" to "supported"),
            isDemoVoice = true
        ),
        VoiceCatalogEntry(
            voiceId = "demo_shimmer",
            providerId = "demo_local",
            displayName = "Shimmer Demo (Educational)",
            supportedLanguages = listOf("en", "bn", "hi", "es", "fr"),
            supportedStyles = listOf(
                VoiceStyleCategory.EDUCATIONAL.wireId,
                VoiceStyleCategory.ENERGETIC.wireId,
                VoiceStyleCategory.CONVERSATIONAL.wireId
            ),
            genderLabel = "female",
            voiceDescription = "Demo Mode educational clarity preview voice.",
            available = true,
            voiceStyle = VoiceStyleCategory.EDUCATIONAL.wireId,
            providerMetadata = mapOf("mode" to "demo", "pitch" to "supported"),
            isDemoVoice = true
        ),
        VoiceCatalogEntry(
            voiceId = "demo_sage",
            providerId = "demo_local",
            displayName = "Sage Demo (Calm & RTL)",
            supportedLanguages = listOf("ar", "ur", "fa", "en"),
            supportedStyles = listOf(
                VoiceStyleCategory.CALM.wireId,
                VoiceStyleCategory.NARRATION.wireId
            ),
            genderLabel = "neutral",
            voiceDescription = "Demo Mode calm voice curated for Arabic, Urdu, Persian, and English previews.",
            available = true,
            voiceStyle = VoiceStyleCategory.CALM.wireId,
            providerMetadata = mapOf("mode" to "demo", "pitch" to "supported"),
            isDemoVoice = true
        ),
        VoiceCatalogEntry(
            voiceId = "demo_fable",
            providerId = "demo_local",
            displayName = "Fable Demo (Storytelling)",
            supportedLanguages = priorityLangCodes,
            supportedStyles = listOf(
                VoiceStyleCategory.STORYTELLING.wireId,
                VoiceStyleCategory.ENERGETIC.wireId,
                VoiceStyleCategory.NATURAL.wireId
            ),
            genderLabel = "neutral",
            voiceDescription = "Demo Mode expressive storytelling cadence preview.",
            available = true,
            voiceStyle = VoiceStyleCategory.STORYTELLING.wireId,
            providerMetadata = mapOf("mode" to "demo", "pitch" to "supported"),
            isDemoVoice = true
        )
    )

    fun filterVoices(
        voices: List<VoiceCatalogEntry>,
        languageCode: String?,
        styleWireId: String?,
        searchQuery: String,
        favoritesOnly: Boolean,
        favoriteIds: Set<String>
    ): List<VoiceCatalogEntry> {
        val lang = languageCode?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
        val style = styleWireId?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
        val q = searchQuery.trim().lowercase()

        return voices.filter { v ->
            val langOk = lang == null || v.supportedLanguages.any { it.equals(lang, ignoreCase = true) }
            val styleOk = style == null ||
                v.voiceStyle.equals(style, ignoreCase = true) ||
                v.supportedStyles.any { it.equals(style, ignoreCase = true) }
            val queryOk = q.isBlank() ||
                v.displayName.lowercase().contains(q) ||
                v.voiceDescription.lowercase().contains(q) ||
                v.voiceStyle.lowercase().contains(q) ||
                v.providerId.lowercase().contains(q)
            val favOk = !favoritesOnly || v.voiceId in favoriteIds
            langOk && styleOk && queryOk && favOk
        }
    }
}

object VoiceSettingsValidator {

    fun validateSettings(
        text: String,
        languageCode: String,
        voice: VoiceCatalogEntry?,
        speed: Float,
        pitch: Float,
        maxChars: Int = 10_000
    ): VoiceValidationResult {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return VoiceValidationResult.Invalid("Please enter narration text before generating audio.")
        }
        if (cleanText.length > maxChars) {
            return VoiceValidationResult.Invalid("Text exceeds maximum allowed length of $maxChars characters.")
        }
        if (speed !in 0.5f..2.0f) {
            return VoiceValidationResult.Invalid("Speed must be between 0.5x and 2.0x.")
        }
        if (pitch !in 0.5f..2.0f) {
            return VoiceValidationResult.Invalid("Pitch must be between 0.5x and 2.0x.")
        }
        if (voice != null && voice.supportedLanguages.none { it.equals(languageCode, ignoreCase = true) }) {
            return VoiceValidationResult.Invalid(
                "Voice ${voice.displayName} does not support language ${languageCode.uppercase()}."
            )
        }
        return VoiceValidationResult.Valid
    }

    /**
     * Calculates segment start and end timeline markers strictly from real durations and pauses.
     */
    fun computeSegmentTimings(
        segments: List<NarrationSegment>,
        initialOffsetMs: Long = 0L
    ): List<NarrationSegmentTiming> {
        var cursor = initialOffsetMs.coerceAtLeast(0L)
        return segments.sortedBy { it.order }.map { seg ->
            val pause = seg.pauseBeforeMs.coerceIn(0L, 10_000L)
            cursor += pause
            val dur = seg.durationMs.coerceAtLeast(0L)
            val start = cursor
            val end = start + dur
            cursor = end
            NarrationSegmentTiming(
                segmentId = seg.segmentId,
                order = seg.order,
                startMs = start,
                endMs = end,
                durationMs = dur,
                pauseBeforeMs = pause,
                text = seg.text,
                hasAudio = seg.generatedAudioUri.isNotBlank() && dur > 0L
            )
        }
    }
}
