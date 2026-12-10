package com.example.video.aiassistant

import com.example.audio.ProceduralAudioSynthesizer
import com.example.network.EditingPlanDto
import com.example.network.ProposedEditActionDto
import com.example.network.VideoEditClipSummaryDto
import com.example.network.VideoEditProjectContextDto
import com.example.network.VideoEditTrackSummaryDto
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineTrackType
import org.json.JSONObject
import java.util.UUID

object AiNaturalLanguageInterpreter {

    const val MEDIA_ANALYSIS_NOTICE =
        "Video frame/content understanding is not available; timestamps and actions are strictly anchored to project metadata, selected clips, and user inputs."

    fun buildProjectContextDto(
        state: TimelineProjectState,
        sttAvailable: Boolean
    ): VideoEditProjectContextDto {
        val trackById = state.tracks.associateBy { it.trackId }
        val clips = state.clips.take(120).map { clip ->
            val trackType = trackById[clip.trackId]?.trackType?.wireId ?: "main_video"
            VideoEditClipSummaryDto(
                clipId = clip.clipId,
                clipType = clip.clipType.wireId,
                trackId = clip.trackId,
                trackType = trackType,
                title = clip.label,
                startTimeMs = clip.startTimeMs,
                endTimeMs = clip.endTimeMs,
                durationMs = clip.durationMs,
                hasAudio = clip.clipType.isAudioOnly || clip.clipType == TimelineClipType.VIDEO,
                hasSubtitles = clip.clipType == TimelineClipType.SUBTITLE,
                hasTransition = clip.transition != null,
                hasColorFilter = clip.colorFilter != null || !clip.colorCorrection.isDefault,
                hasVisualEffects = clip.visualEffects.isNotEmpty()
            )
        }
        val tracks = state.tracks.take(32).map { trk ->
            VideoEditTrackSummaryDto(
                trackId = trk.trackId,
                trackType = trk.trackType.wireId,
                name = trk.name,
                isLocked = trk.isLocked,
                isHidden = trk.isHidden,
                isMuted = trk.isMuted
            )
        }
        val musicCatalog = ProceduralAudioSynthesizer.buildDefaultCatalogSpecs().filterNot { it.isSfx }
        return VideoEditProjectContextDto(
            projectId = state.projectId,
            ownerId = state.userId.takeIf { it.isNotBlank() },
            title = state.projectTitle,
            aspectRatio = state.exportSettings.aspectRatio.ifBlank { state.aspectRatio },
            resolution = state.exportSettings.resolution,
            fps = state.frameRate,
            totalDurationMs = state.totalDurationMs,
            clips = clips,
            tracks = tracks,
            subtitleCount = state.clips.count { it.clipType == TimelineClipType.SUBTITLE },
            audioTrackCount = state.clips.count { it.clipType.isAudioOnly },
            hasNarration = state.clips.any {
                it.clipType == TimelineClipType.VOICEOVER || it.clipType == TimelineClipType.AI_VOICE
            },
            hasBackgroundMusic = state.clips.any { it.clipType == TimelineClipType.AUDIO },
            mediaAnalysisAvailable = false,
            sttAvailable = sttAvailable,
            availableMusicIds = musicCatalog.map { it.itemId },
            availableFilterIds = EffectsCatalogAndMath.builtInFilters.map { it.filterId },
            availablePresetIds = EffectsCatalogAndMath.builtInPresets.map { it.presetId }
        )
    }

    fun detectPromptLanguage(prompt: String, fallbackLang: String = "en"): String {
        val text = prompt.trim()
        if (text.isEmpty()) return fallbackLang.ifBlank { "en" }
        var bengali = 0
        var devanagari = 0
        var arabic = 0
        var urduHints = 0
        var persianHints = 0
        for (ch in text) {
            when (ch.code) {
                in 0x0980..0x09FF -> bengali++
                in 0x0900..0x097F -> devanagari++
                in 0x0600..0x06FF -> {
                    arabic++
                    if (ch in charArrayOf('ٹ', 'ڈ', 'ڑ', 'ں', 'ے', 'ہ', 'ھ')) urduHints++
                    if (ch in charArrayOf('پ', 'چ', 'ژ', 'گ', 'ک', 'ی')) persianHints++
                }
            }
        }
        if (bengali > 0) return "bn"
        if (devanagari > 0) return "hi"
        if (arabic > 0) {
            return when {
                urduHints > 0 -> "ur"
                persianHints > 0 -> "fa"
                else -> "ar"
            }
        }
        val lower = text.lowercase()
        if (lower.contains("subtítulo") || lower.contains("agregar") || lower.contains("música") || lower.contains("transición")) {
            return "es"
        }
        if (lower.contains("sous-titre") || lower.contains("ajouter") || lower.contains("musique") || lower.contains("montage")) {
            return "fr"
        }
        return if (fallbackLang in setOf("bn", "en", "hi", "ur", "ar", "fa", "es", "fr") && text.all { it.code < 128 } && fallbackLang != "en") {
            "en"
        } else {
            "en"
        }
    }

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch.code) {
                in 0x09E6..0x09EF -> ('0'.code + (ch.code - 0x09E6)).toChar()
                in 0x0966..0x096F -> ('0'.code + (ch.code - 0x0966)).toChar()
                in 0x0660..0x0669 -> ('0'.code + (ch.code - 0x0660)).toChar()
                in 0x06F0..0x06F9 -> ('0'.code + (ch.code - 0x06F0)).toChar()
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    fun generateLocalRuleBasedPlan(
        instruction: String,
        state: TimelineProjectState,
        mode: SmartEditMode,
        socialTarget: SocialEditTarget,
        selectedClipId: String? = null,
        manualStartMs: Long? = null,
        manualEndMs: Long? = null,
        sttAvailable: Boolean = false,
        responseLanguage: String = "auto",
        isDemoFallback: Boolean = true
    ): EditingPlan {
        val detectedLang = detectPromptLanguage(instruction, responseLanguage)
        val outLang = if (responseLanguage == "auto" || responseLanguage.isBlank()) detectedLang else responseLanguage
        val normalized = normalizeDigits(instruction).lowercase()

        val primaryVisualClip = selectedClipId?.let { id ->
            state.clips.firstOrNull { it.clipId == id }
        } ?: state.clips.firstOrNull {
            it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE
        }
        val audioClips = state.clips.filter { it.clipType == TimelineClipType.AUDIO || it.clipType == TimelineClipType.VOICEOVER }
        val existingSubtitles = state.clips.filter { it.clipType == TimelineClipType.SUBTITLE }
        val existingLogoOverlay = state.clips.firstOrNull {
            it.clipType == TimelineClipType.LOGO || it.clipType == TimelineClipType.IMAGE_OVERLAY_FALLBACK()
        } ?: state.clips.firstOrNull { clip ->
            clip.clipType == TimelineClipType.LOGO ||
                clip.clipType == TimelineClipType.STICKER ||
                (clip.clipType == TimelineClipType.IMAGE &&
                    state.tracks.firstOrNull { it.trackId == clip.trackId }?.trackType == TimelineTrackType.IMAGE_OVERLAY)
        }

        val actions = mutableListOf<ProposedEditAction>()
        val proposedTitles = mutableListOf<String>()
        val warnings = mutableListOf(MEDIA_ANALYSIS_NOTICE)
        val unsupportedOps = mutableListOf<String>()
        val requiredUserInputs = mutableListOf<String>()

        var targetAspectRatio: String? = null
        var subtitleSummary = ""
        var audioSummary = ""
        var effectsSummary = ""
        var transitionsSummary = ""
        var animationSummary = ""

        fun nextActionId(): String = "act_${actions.size + 1}"

        // 1. Speed commands ("স্পিড ১.২x করো", "speed 1.5x", "1.2x")
        val speedRegex = Regex("""(\d+(?:\.\d+)?)\s*[x×]""")
        val speedMatch = speedRegex.find(normalized)
        val mentionsSpeed = normalized.containsAny("speed", "স্পিড", "গতি", "রफ्तार", "गति", "سرعة", "velocidad", "vitesse", "slow mo", "fast")
        if (speedMatch != null && (mentionsSpeed || speedMatch.groupValues[1].toFloatOrNull() != null)) {
            val rawFactor = speedMatch.groupValues[1].toFloatOrNull() ?: 1.2f
            val clampedFactor = rawFactor.coerceIn(0.25f, 4.0f)
            if (primaryVisualClip != null) {
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.CHANGE_SPEED,
                    title = if (outLang == "bn") "ক্লিপের গতি ${clampedFactor}x করুন" else "Set clip speed to ${clampedFactor}x",
                    description = "Adjust playback speed of ${primaryVisualClip.label} to ${clampedFactor}x.",
                    targetClipId = primaryVisualClip.clipId,
                    targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                    parameters = mapOf("speed" to clampedFactor.toString())
                )
            } else {
                unsupportedOps += "Speed change requires at least one video clip on the timeline."
            }
        }

        // 2. Vertical Shorts / Reels / Social Aspect Ratio & Target Duration
        val wantsShorts = normalized.containsAny("shorts", "short", "reels", "reel", "tiktok", "শর্ট", "রিল", "9:16", "vertical")
        val wantsSquare = normalized.containsAny("1:1", "square", "স্কয়ার")
        val wants16x9 = normalized.containsAny("16:9", "youtube", "landscape", "ওয়াইড") && !wantsShorts
        val durationSecMatch = Regex("""(\d+)\s*(?:sec|secs|second|seconds|s|সেকেন্ড|সেকেন্ডের|सेकंड|ثانية|ثانیه)""").find(normalized)
        val requestedDurationMs = durationSecMatch?.groupValues?.getOrNull(1)?.toLongOrNull()?.times(1000L)

        val resolvedSocialTarget = when {
            normalized.containsAny("youtube shorts", "shorts", "short") -> SocialEditTarget.YOUTUBE_SHORTS
            normalized.containsAny("instagram") -> SocialEditTarget.INSTAGRAM_REELS
            normalized.containsAny("facebook") -> SocialEditTarget.FACEBOOK_REELS
            normalized.containsAny("tiktok") -> SocialEditTarget.TIKTOK
            wantsSquare -> SocialEditTarget.SQUARE
            mode == SmartEditMode.SOCIAL_MEDIA -> socialTarget
            else -> socialTarget
        }

        if (wantsShorts || mode == SmartEditMode.SOCIAL_MEDIA) {
            val ratio = when {
                wantsSquare -> "1:1"
                wants16x9 -> "16:9"
                resolvedSocialTarget != SocialEditTarget.GENERAL -> resolvedSocialTarget.aspectRatio
                else -> "9:16"
            }
            targetAspectRatio = ratio
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.VIDEO,
                operation = AiEditOperationType.RESIZE,
                title = if (outLang == "bn") "ভিডিও ফরম্যাট $ratio এ সেট করুন" else "Set project canvas to $ratio",
                description = "Update export & timeline aspect ratio to $ratio for ${resolvedSocialTarget.name.lowercase().replace('_', ' ')}.",
                targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                parameters = mapOf("aspectRatio" to ratio)
            )
            if (requestedDurationMs != null && requestedDurationMs >= 1000L && primaryVisualClip != null) {
                val trimEnd = requestedDurationMs.coerceAtMost(primaryVisualClip.startTimeMs + primaryVisualClip.durationMs)
                if (primaryVisualClip.durationMs > requestedDurationMs && primaryVisualClip.clipType == TimelineClipType.VIDEO) {
                    actions += ProposedEditAction(
                        actionId = nextActionId(),
                        category = AiActionCategory.VIDEO,
                        operation = AiEditOperationType.TRIM,
                        title = if (outLang == "bn") "ভিডিও ${requestedDurationMs / 1000} সেকেন্ডে ট্রিম করুন" else "Trim primary clip to ${requestedDurationMs / 1000}s",
                        description = "Trim ${primaryVisualClip.label} from 0ms to ${trimEnd}ms.",
                        targetClipId = primaryVisualClip.clipId,
                        targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                        startTimeMs = primaryVisualClip.startTimeMs,
                        endTimeMs = primaryVisualClip.startTimeMs + trimEnd,
                        destructive = true,
                        parameters = mapOf("trimDurationMs" to trimEnd.toString())
                    )
                } else {
                    warnings += "Current project duration (${state.totalDurationMs / 1000}s) is within ${requestedDurationMs / 1000}s; no shortening trim needed."
                }
            }
        }

        // 3. Unnecessary section cutting OR highlight detection (Timecode Safety!)
        val asksHighlight = normalized.containsAny("highlight", "হাইলাইট", "সবচেয়ে ভালো", "সবচেয়ে ভালো", "best scene", "detect scene", "auto cut")
        val asksCutSection = normalized.containsAny("অপ্রয়োজনীয়", "অপ্রয়োজনীয়", "কাটো", "cut", "trim", "remove section", "trim middle", "বাদ দাও")
        if (asksHighlight) {
            unsupportedOps += "Automatic highlight & best-scene detection requires video frame understanding (currently unavailable)."
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.VIDEO,
                operation = AiEditOperationType.UNSUPPORTED,
                title = if (outLang == "bn") "স্বয়ংক্রিয় দৃশ্য শনাক্তকরণ উপলব্ধ নয়" else "Auto scene/highlight detection unavailable",
                description = "Cannot watch video frames to pick highlights automatically. Select a clip and provide manual Start/End timestamps instead.",
                supported = false,
                unsupportedReason = "Video content analysis is unavailable; AI will never invent timestamps.",
                requiresUserInput = true,
                userInputHint = "Select clip and enter Start/End timestamps (e.g. 4s - 9s)."
            )
        } else if (asksCutSection && !wantsShorts) {
            if (primaryVisualClip != null && manualStartMs != null && manualEndMs != null && manualEndMs > manualStartMs) {
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.SPLIT,
                    title = if (outLang == "bn") "${manualStartMs / 1000}s–${manualEndMs / 1000}s অংশ আলাদা করে বাদ দিন" else "Trim selected range ${manualStartMs / 1000}s–${manualEndMs / 1000}s",
                    description = "Keep content cleanly by trimming clip using user-specified range.",
                    targetClipId = primaryVisualClip.clipId,
                    targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                    startTimeMs = manualStartMs,
                    endTimeMs = manualEndMs,
                    destructive = true,
                    parameters = mapOf(
                        "cutStartMs" to manualStartMs.toString(),
                        "cutEndMs" to manualEndMs.toString()
                    )
                )
            } else {
                val hint = if (outLang == "bn") {
                    "কোন সময় থেকে কোন সময় কাটতে চান (যেমন: 00:05 - 00:12) তা নির্ধারণ করুন।"
                } else {
                    "Specify Start and End timestamps (e.g., 5s to 12s) before cutting any clip segment."
                }
                requiredUserInputs += hint
                unsupportedOps += "Cutting unnecessary parts requires manual Start/End timestamps because video content inspection is unavailable."
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.TRIM,
                    title = if (outLang == "bn") "কাটার সময়সীমা (Start/End) নির্বাচন প্রয়োজন" else "Manual timestamp range required before trimming",
                    description = hint,
                    targetClipId = primaryVisualClip?.clipId,
                    targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                    supported = false,
                    unsupportedReason = "Cannot guess which timestamps are unnecessary without inspecting video content.",
                    requiresUserInput = true,
                    userInputHint = hint,
                    destructive = true
                )
            }
        }

        // 4. Logo / Overlay Placement ("লোগো উপরে ডান কোণায় ছোট করে বসাও")
        val wantsLogoCorner = normalized.containsAny("লোগো", "logo", "ডান কোণ", "কোণা", "corner", "watermark", "top right", "ছোট করে বসাও")
        if (wantsLogoCorner) {
            val topRight = normalized.containsAny("উপরে ডান", "ডান", "top right", "upper right")
            val posX = if (topRight || normalized.contains("right")) 0.86f else 0.14f
            val posY = if (normalized.containsAny("নিচে", "bottom")) 0.86f else 0.14f
            if (existingLogoOverlay != null) {
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.RESIZE,
                    title = if (outLang == "bn") "লোগো/ওভারলে উপরে ডান কোণায় ছোট করুন" else "Place logo overlay neatly in corner",
                    description = "Move overlay clip (${existingLogoOverlay.label}) to (${(posX * 100).toInt()}%, ${(posY * 100).toInt()}%) at 28% scale.",
                    targetClipId = existingLogoOverlay.clipId,
                    targetTrackType = TimelineTrackType.IMAGE_OVERLAY.wireId,
                    parameters = mapOf(
                        "positionX" to posX.toString(),
                        "positionY" to posY.toString(),
                        "scale" to "0.28"
                    )
                )
            } else {
                val hint = if (outLang == "bn") {
                    "ইমেজ/ওভারলে ট্র্যাকে কোনো লোগো ক্লিপ পাওয়া যায়নি। প্রথমে লোগো ছবি যোগ করুন অথবা টেক্সট ওয়াটারমার্ক বেছে নিন।"
                } else {
                    "No logo/overlay image exists on timeline yet. Import a logo overlay first or confirm text badge."
                }
                requiredUserInputs += hint
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.TEXT,
                    operation = AiEditOperationType.ADD_LOWER_THIRD,
                    title = if (outLang == "bn") "উপরে ডান কোণায় ব্র্যান্ড ব্যাজ টেক্সট যোগ করুন" else "Add corner watermark badge",
                    description = hint,
                    targetTrackType = TimelineTrackType.TEXT.wireId,
                    startTimeMs = 0L,
                    endTimeMs = state.totalDurationMs.coerceAtLeast(3000L),
                    requiresUserInput = true,
                    userInputHint = hint,
                    parameters = mapOf(
                        "text" to state.projectTitle.take(24).ifBlank { "BRAND" },
                        "positionX" to posX.toString(),
                        "positionY" to posY.toString(),
                        "fontSizeSp" to "14"
                    )
                )
            }
        }

        // 5. Agriculture Mode — strictly structural, NEVER invent agricultural advice
        val isAgri = mode == SmartEditMode.AGRICULTURE || normalized.containsAny("কৃষি", "ফসল", "চাষ", "agriculture", "farming", "crop")
        if (isAgri) {
            warnings += if (outLang == "bn") {
                "কৃষি মোড: AI শুধুমাত্র কাঠামোগত শিরোনাম ও লেবেল সাজায় — কোনো ফসল বা রোগের চিকিৎসা/পরামর্শ তৈরি করে না। অনুগ্রহ করে আপনার সঠিক তথ্য লিখে দিন।"
            } else {
                "Agriculture Mode generates structural section titles/placeholders only and will never invent agricultural facts or treatments."
            }
            val segDur = (state.totalDurationMs.takeIf { it > 3000L } ?: 12_000L) / 3L
            val problemLabel = if (outLang == "bn") "সমস্যা পরিচিতি (আপনার বিবরণ লিখুন)" else "Problem Overview (Edit Text)"
            val solutionLabel = if (outLang == "bn") "সমাধানের ধাপ (আপনার পরামর্শ লিখুন)" else "Solution Steps (Edit Text)"
            proposedTitles += problemLabel
            proposedTitles += solutionLabel
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.TEXT,
                operation = AiEditOperationType.ADD_TITLE,
                title = if (outLang == "bn") "সমস্যার শিরোনাম কার্ড যোগ করুন" else "Add Problem Statement Title Card",
                description = "Structural banner at 0–${segDur / 1000}s for user-provided problem statement.",
                targetTrackType = TimelineTrackType.TEXT.wireId,
                startTimeMs = 0L,
                endTimeMs = segDur.coerceAtLeast(1500L),
                requiresUserInput = true,
                userInputHint = if (outLang == "bn") "ভিডিওর মূল সমস্যাটি লিখুন" else "Enter the exact problem statement",
                parameters = mapOf("text" to problemLabel, "positionX" to "0.5", "positionY" to "0.22")
            )
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.TEXT,
                operation = AiEditOperationType.ADD_LOWER_THIRD,
                title = if (outLang == "bn") "সমাধান শিরোনাম লেয়ার যোগ করুন" else "Add Solution Section Title Layer",
                description = "Structural banner at ${segDur / 1000}s–${(segDur * 2) / 1000}s for user-provided solution.",
                targetTrackType = TimelineTrackType.TEXT.wireId,
                startTimeMs = segDur,
                endTimeMs = (segDur * 2L).coerceAtLeast(segDur + 1500L),
                requiresUserInput = true,
                userInputHint = if (outLang == "bn") "আপনার যাচাইকৃত সমাধান লিখুন" else "Enter verified solution text",
                parameters = mapOf("text" to solutionLabel, "positionX" to "0.5", "positionY" to "0.78")
            )
        }

        // 6. Educational Mode ("ছবি এবং টেক্সট দিয়ে একটি এডুকেশনাল ভিডিও সাজাও")
        val isEdu = mode == SmartEditMode.EDUCATIONAL || normalized.containsAny("এডুকেশনাল", "শিক্ষামূলক", "educational", "lesson", "tutorial", "স্টাডি")
        if (isEdu && !isAgri) {
            val introTitle = state.projectTitle.ifBlank { if (outLang == "bn") "আজকের পাঠ" else "Lesson Overview" }
            proposedTitles += introTitle
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.TEXT,
                operation = AiEditOperationType.ADD_INTRO,
                title = if (outLang == "bn") "এডুকেশনাল ইন্ট্রো টাইটেল যোগ করুন" else "Add Educational Intro Banner",
                description = "Place clear intro heading \"$introTitle\" at 0–3s.",
                targetTrackType = TimelineTrackType.TEXT.wireId,
                startTimeMs = 0L,
                endTimeMs = 3000L,
                parameters = mapOf("text" to introTitle, "positionX" to "0.5", "positionY" to "0.24")
            )
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.TEXT,
                operation = AiEditOperationType.ADD_LOWER_THIRD,
                title = if (outLang == "bn") "মূল পয়েন্ট লোয়ার-থার্ড যোগ করুন" else "Add Key Point Lower-Third",
                description = "Add structured key point summary callout.",
                targetTrackType = TimelineTrackType.TEXT.wireId,
                startTimeMs = 3000L,
                endTimeMs = 6500L,
                requiresUserInput = true,
                userInputHint = "Edit the key takeaway caption text",
                parameters = mapOf(
                    "text" to if (outLang == "bn") "মূল বিষয় (এডিট করুন)" else "Key Takeaway (Edit)",
                    "positionX" to "0.5",
                    "positionY" to "0.80"
                )
            )
        }

        // 7. Generic Intro Title ("শুরুতে সুন্দর একটি টাইটেল যোগ করো")
        val wantsTitle = normalized.containsAny("টাইটেল", "শিরোনাম", "title", "intro", "heading", "শুরুতে", "headline")
        if (wantsTitle && !isAgri && !isEdu) {
            val defaultTitle = state.projectTitle.takeIf { it.isNotBlank() && !it.equals("Timeline Project", true) }
                ?: if (outLang == "bn") "স্বাগতম — মূল গল্প" else "Welcome to the Story"
            proposedTitles += defaultTitle
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.TEXT,
                operation = AiEditOperationType.ADD_TITLE,
                title = if (outLang == "bn") "শুরুতে ওপেনিং টাইটেল যোগ করুন" else "Add Opening Title Overlay",
                description = "Insert \"$defaultTitle\" on the Text track at 0–3.2s.",
                targetTrackType = TimelineTrackType.TEXT.wireId,
                startTimeMs = 0L,
                endTimeMs = 3200L,
                parameters = mapOf(
                    "text" to defaultTitle,
                    "positionX" to "0.5",
                    "positionY" to "0.25",
                    "fontSizeSp" to "30",
                    "animation" to "fade_in"
                )
            )
        }

        // 8. Transitions ("সব ক্লিপে smooth transition দাও", "সিনেমাটিক")
        val wantsTransition = normalized.containsAny("transition", "ট্রানজিশন", "smooth", "স্মুথ", "crossfade", "fade") ||
            mode == SmartEditMode.CINEMATIC || mode == SmartEditMode.DOCUMENTARY || isEdu
        if (wantsTransition) {
            val visualClips = state.clips.filter { it.clipType.supportsVisualEffects && it.durationMs >= 350L }
            val trType = if (mode == SmartEditMode.CINEMATIC || normalized.containsAny("smooth", "স্মুথ", "dissolve")) {
                "dissolve"
            } else {
                "fade"
            }
            if (visualClips.isNotEmpty()) {
                val target = primaryVisualClip?.takeIf { it.durationMs >= 350L } ?: visualClips.first()
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.TRANSITIONS,
                    operation = AiEditOperationType.APPLY_TRANSITION,
                    title = if (outLang == "bn") "ক্লিপগুলোতে ${trType} ট্রানজিশন যোগ করুন" else "Apply smooth $trType transitions",
                    description = "Apply 550ms $trType transition across eligible timeline visual clips.",
                    targetClipId = target.clipId,
                    targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                    durationMs = 550L,
                    previewOnly = trType == "dissolve",
                    parameters = mapOf(
                        "transitionType" to trType,
                        "durationMs" to "550",
                        "applyAll" to "true"
                    )
                )
                transitionsSummary = "Smooth 550ms $trType transitions across eligible visual clips."
            } else if (normalized.containsAny("transition", "ট্রানজিশন")) {
                warnings += "Add at least one video or image clip (≥350ms) to apply transitions."
            }
        }

        // 9. Color / Brightness / Cinematic Look ("কালার আরও উজ্জ্বল ও পরিষ্কার", "সিনেমাটিক লুক")
        val wantsCinematic = mode == SmartEditMode.CINEMATIC || normalized.containsAny("সিনেমাটিক", "cinematic", "film look", "dramatic")
        val wantsBright = normalized.containsAny("উজ্জ্বল", "পরিষ্কার", "bright", "vivid", "clear", "enhance color", "কালার")
        if (wantsCinematic && primaryVisualClip != null) {
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.VISUAL_EFFECTS,
                operation = AiEditOperationType.APPLY_PRESET,
                title = if (outLang == "bn") "Cinema Gold সিনেমাটিক কালার প্রিসেট প্রয়োগ করুন" else "Apply Cinema Gold Cinematic Preset",
                description = "Apply balanced contrast, warm temperature, Teal & Orange filter, and subtle vignette.",
                targetClipId = primaryVisualClip.clipId,
                targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                parameters = mapOf("presetId" to "preset_cinema_gold")
            )
            effectsSummary = "Cinema Gold preset (balanced cinematic contrast & warm tone)."
        } else if (wantsBright && primaryVisualClip != null) {
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.VISUAL_EFFECTS,
                operation = AiEditOperationType.COLOR_CORRECTION,
                title = if (outLang == "bn") "ভিডিও উজ্জ্বলতা, কনট্রাস্ট ও স্যাচুরেশন বাড়ান" else "Brighten & Clarify Clip Color",
                description = "Boost brightness (+0.10), contrast (+0.14), and saturation (+0.16) cleanly.",
                targetClipId = primaryVisualClip.clipId,
                targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                parameters = mapOf(
                    "brightness" to "0.10",
                    "contrast" to "0.14",
                    "saturation" to "0.16",
                    "exposure" to "0.06"
                )
            )
            effectsSummary = "Brightness +10%, Contrast +14%, Saturation +16%."
        } else if (mode == SmartEditMode.VLOG && primaryVisualClip != null) {
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.VISUAL_EFFECTS,
                operation = AiEditOperationType.APPLY_PRESET,
                title = "Apply Bright Creator Vlog Look",
                description = "Clean crisp creator grading with subtle zoom animation.",
                targetClipId = primaryVisualClip.clipId,
                targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                parameters = mapOf("presetId" to "preset_bright_vlog")
            )
            effectsSummary = "Bright Creator preset."
        }

        // 10. Animation (zoom/fade/kinetic in Quick/Cinematic/Social/Vlog)
        val wantsAnim = normalized.containsAny("animation", "অ্যানিমেশন", "zoom", "জুম", "kinetic", "পপ") ||
            mode == SmartEditMode.SOCIAL_MEDIA || mode == SmartEditMode.VLOG
        if (wantsAnim && primaryVisualClip != null) {
            val animStyle = if (mode == SmartEditMode.CINEMATIC) "fade_in" else "zoom_in"
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.ANIMATION,
                operation = AiEditOperationType.APPLY_ANIMATION,
                title = if (outLang == "bn") "ক্লিপে $animStyle অ্যানিমেশন যোগ করুন" else "Apply $animStyle clip motion",
                description = "Add smooth 550ms $animStyle intro motion to ${primaryVisualClip.label}.",
                targetClipId = primaryVisualClip.clipId,
                targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                durationMs = 550L,
                parameters = mapOf("animationStyle" to animStyle, "durationMs" to "550")
            )
            animationSummary = "550ms $animStyle intro motion."
        }

        // 11. Audio, Background Music & Voiceover Ducking
        val wantsMusic = normalized.containsAny("মিউজিক", "গান", "music", "background audio", "bgm") ||
            mode == SmartEditMode.CINEMATIC || mode == SmartEditMode.DOCUMENTARY || mode == SmartEditMode.VLOG
        val wantsDuck = normalized.containsAny("ভয়েস ক্লিয়ার", "ভয়েস ক্লিয়ার", "ভয়েসওভারের নিচে", "ভয়েসওভারের নিচে", "কমিয়ে", "কমিয়ে", "duck", "voice clear", "lower music", "keep voice")
        val wantsFade = normalized.containsAny("fade in", "fade out", "ফেড")

        if (wantsMusic) {
            val musicId = when (mode) {
                SmartEditMode.CINEMATIC -> "lib_cinematic_horizon"
                SmartEditMode.DOCUMENTARY -> "lib_doc_atlas"
                SmartEditMode.VLOG -> "lib_vlog_bounce"
                SmartEditMode.EDUCATIONAL, SmartEditMode.AGRICULTURE -> "lib_calm_piano"
                SmartEditMode.SOCIAL_MEDIA -> "lib_upbeat_pulse"
                else -> "lib_lofi_rain"
            }
            val musicVolume = if (wantsDuck || state.clips.any { it.clipType == TimelineClipType.VOICEOVER || it.clipType == TimelineClipType.AI_VOICE }) "0.24" else "0.38"
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.AUDIO,
                operation = AiEditOperationType.ADD_MUSIC,
                title = if (outLang == "bn") "হালকা রয়্যালটি-ফ্রি ব্যাকগ্রাউন্ড মিউজিক যোগ করুন" else "Add Gentle Royalty-Free Background Music",
                description = "Insert built-in CC0 1.0 audio track ($musicId) at gentle volume ($musicVolume).",
                targetTrackType = TimelineTrackType.BACKGROUND_MUSIC.wireId,
                startTimeMs = 0L,
                parameters = mapOf(
                    "musicItemId" to musicId,
                    "volume" to musicVolume,
                    "fadeInMs" to "600",
                    "fadeOutMs" to "900"
                )
            )
            audioSummary = "Add CC0 music ($musicId) at volume ${(musicVolume.toFloat() * 100).toInt()}%."
        }

        if (wantsDuck || (wantsMusic && (state.clips.any { it.clipType == TimelineClipType.VOICEOVER || it.clipType == TimelineClipType.AI_VOICE || it.clipType == TimelineClipType.VIDEO }))) {
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.AUDIO,
                operation = AiEditOperationType.DUCK_MUSIC,
                title = if (outLang == "bn") "ভয়েসওভারের নিচে মিউজিক অটো-ডাকিং চালু করুন" else "Enable Music Ducking Under Voice",
                description = "Automatically lower music level to 22% during voice/narration clips so speech remains clear.",
                targetTrackType = TimelineTrackType.BACKGROUND_MUSIC.wireId,
                parameters = mapOf(
                    "enabled" to "true",
                    "targetMusicLevel" to "0.22",
                    "strength" to "0.72"
                )
            )
            audioSummary = if (audioSummary.isBlank()) {
                "Auto-duck background music under voiceover (target level 22%)."
            } else {
                "$audioSummary Auto-ducking enabled (22%)."
            }
        } else if (wantsFade && audioClips.isNotEmpty()) {
            val ac = audioClips.first()
            actions += ProposedEditAction(
                actionId = nextActionId(),
                category = AiActionCategory.AUDIO,
                operation = AiEditOperationType.FADE_IN,
                title = "Apply Audio Fade In/Out",
                description = "Smooth 600ms fade-in and 800ms fade-out on ${ac.label}.",
                targetClipId = ac.clipId,
                targetTrackType = TimelineTrackType.BACKGROUND_MUSIC.wireId,
                parameters = mapOf("fadeInMs" to "600", "fadeOutMs" to "800")
            )
        }

        // 12. Subtitles ("বাংলা সাবটাইটেল যোগ করো", "সাবটাইটেল বড় এবং বোল্ড করো")
        val wantsSubtitles = normalized.containsAny("সাবটাইটেল", "ক্যাপশন", "subtitle", "subtitles", "caption", "captions") ||
            mode == SmartEditMode.EDUCATIONAL || mode == SmartEditMode.SOCIAL_MEDIA
        val wantsBoldLargeSub = normalized.containsAny("বড়", "বড়", "বোল্ড", "bold", "large", "big", "size", "readable")
        val wantsBanglaSub = normalized.containsAny("বাংলা", "bengali", "bangla")

        if (wantsSubtitles) {
            if (existingSubtitles.isEmpty()) {
                if (sttAvailable) {
                    actions += ProposedEditAction(
                        actionId = nextActionId(),
                        category = AiActionCategory.SUBTITLES,
                        operation = AiEditOperationType.GENERATE_SUBTITLES,
                        title = if (outLang == "bn") "সাবটাইটেল স্টুডিও দিয়ে অটো-ক্যাপশন তৈরি করুন" else "Generate Auto Captions via Subtitle Studio",
                        description = "Prepare auto-caption workflow in Subtitle Studio.",
                        targetTrackType = TimelineTrackType.SUBTITLE.wireId,
                        parameters = mapOf("language" to if (wantsBanglaSub) "bn" else outLang)
                    )
                } else {
                    val starterText = if (wantsBanglaSub || outLang == "bn") {
                        "এখানে আপনার বাংলা সাবটাইটেল লিখুন বা Subtitle Studio থেকে SRT ইম্পোর্ট করুন"
                    } else {
                        "Add your subtitle text here or import SRT in Subtitle Studio"
                    }
                    warnings += if (outLang == "bn") {
                        "স্পিচ-টু-টেক্সট (STT) প্রোভাইডার কনফিগার করা নেই; তাই অটো-ট্রান্সক্রিপশন অনুপলব্ধ। ম্যানুয়াল/SRT সাবটাইটেল ব্যবহার করুন।"
                    } else {
                        "Speech-to-text provider is not configured; a manual starter subtitle placeholder will be created instead of fake transcription."
                    }
                    actions += ProposedEditAction(
                        actionId = nextActionId(),
                        category = AiActionCategory.SUBTITLES,
                        operation = AiEditOperationType.USE_EXISTING_SUBTITLES,
                        title = if (outLang == "bn") "বাংলা সাবটাইটেল লেয়ার প্রস্তুত করুন (ম্যানুয়াল/SRT)" else "Prepare Starter Subtitle Track Layer",
                        description = "STT unavailable — insert editable subtitle placeholder at 0–3.5s on Subtitle track.",
                        targetTrackType = TimelineTrackType.SUBTITLE.wireId,
                        startTimeMs = 0L,
                        endTimeMs = 3500L,
                        requiresUserInput = true,
                        userInputHint = "Edit caption text or open Subtitle Studio to import SRT",
                        parameters = mapOf(
                            "text" to starterText,
                            "language" to if (wantsBanglaSub) "bn" else outLang,
                            "fontSizeSp" to if (wantsBoldLargeSub) "28" else "22",
                            "styleId" to if (wantsBoldLargeSub) "bold" else "classic"
                        )
                    )
                }
            }
            if (wantsBoldLargeSub || wantsSubtitles) {
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.SUBTITLES,
                    operation = AiEditOperationType.APPLY_SUBTITLE_STYLE,
                    title = if (outLang == "bn") "সাবটাইটেল বড় এবং বোল্ড স্টাইলে আপডেট করুন" else "Apply Bold High-Readability Subtitle Style",
                    description = "Set subtitle font size to ${if (wantsBoldLargeSub) 28 else 24}sp with Bold high-contrast background.",
                    targetTrackType = TimelineTrackType.SUBTITLE.wireId,
                    parameters = mapOf(
                        "styleId" to "bold",
                        "fontSizeSp" to if (wantsBoldLargeSub) "28" else "24",
                        "position" to if (mode == SmartEditMode.SOCIAL_MEDIA) "center" else "bottom"
                    )
                )
            }
            subtitleSummary = if (existingSubtitles.isNotEmpty()) {
                "Update ${existingSubtitles.size} existing subtitle clips to bold readable styling."
            } else if (sttAvailable) {
                "Generate subtitles via Subtitle Studio (${if (wantsBanglaSub) "Bengali" else outLang})."
            } else {
                "STT unconfigured: prepare editable manual/SRT subtitle layer with bold styling."
            }
        }

        // Guarantee at least one sensible non-destructive plan item if user wrote a generic quick/cinematic/vlog prompt
        if (actions.isEmpty()) {
            if (primaryVisualClip != null) {
                actions += ProposedEditAction(
                    actionId = nextActionId(),
                    category = AiActionCategory.VISUAL_EFFECTS,
                    operation = AiEditOperationType.APPLY_PRESET,
                    title = "Apply Clean ${mode.name.lowercase().replaceFirstChar { it.uppercase() }} Polish",
                    description = "Apply subtle contrast and balanced tone to ${primaryVisualClip.label}.",
                    targetClipId = primaryVisualClip.clipId,
                    targetTrackType = TimelineTrackType.MAIN_VIDEO.wireId,
                    parameters = mapOf("presetId" to if (mode == SmartEditMode.CINEMATIC) "preset_cinema_gold" else "preset_bright_vlog")
                )
            } else {
                val hint = if (outLang == "bn") {
                    "টাইমলাইনে এখনও কোনো ভিডিও বা ছবি ক্লিপ নেই। প্রথমে মিডিয়া যোগ করুন।"
                } else {
                    "Timeline has no video or image clips yet. Add media clips before applying video edits."
                }
                requiredUserInputs += hint
            }
        }

        val affectedTracks = actions.mapNotNull { it.targetTrackType ?: it.category.wireId }.distinct()
        val estDuration = estimateDurationAfterActions(state, actions)

        return EditingPlan(
            planId = "plan_${UUID.randomUUID().toString().take(10)}",
            projectId = state.projectId,
            userId = state.userId,
            instruction = instruction,
            detectedLanguage = detectedLang,
            responseLanguage = outLang,
            mode = mode,
            socialTarget = resolvedSocialTarget,
            editingGoal = buildGoalSummary(mode, outLang, actions.size, instruction),
            projectSummary = "${state.projectTitle} · ${state.clips.size} clips · ${state.aspectRatio}",
            involvedClipIds = state.clips.map { it.clipId },
            actions = actions,
            proposedTitles = proposedTitles.distinct(),
            subtitleChangesSummary = subtitleSummary,
            audioChangesSummary = audioSummary,
            effectsSummary = effectsSummary,
            transitionsSummary = transitionsSummary,
            animationSummary = animationSummary,
            targetAspectRatio = targetAspectRatio,
            estimatedOutputDurationMs = estDuration,
            unsupportedOperations = unsupportedOps.distinct(),
            warnings = warnings.distinct(),
            requiredUserInputs = requiredUserInputs.distinct(),
            affectedTracks = affectedTracks,
            mediaAnalysisAvailable = false,
            mediaAnalysisNotice = MEDIA_ANALYSIS_NOTICE,
            isDemo = isDemoFallback,
            provider = if (isDemoFallback) "local_rule_planner" else "backend",
            model = if (isDemoFallback) "demo_rule_based" else "auto"
        )
    }

    fun fromBackendDto(dto: EditingPlanDto): EditingPlan {
        return EditingPlan(
            planId = dto.planId,
            projectId = dto.projectId,
            userId = dto.userId,
            instruction = dto.instruction,
            detectedLanguage = dto.detectedLanguage,
            responseLanguage = dto.responseLanguage,
            mode = SmartEditMode.fromWire(dto.mode),
            socialTarget = SocialEditTarget.fromWire(dto.socialTarget),
            editingGoal = dto.editingGoal,
            projectSummary = dto.projectSummary,
            involvedClipIds = dto.involvedClipIds,
            actions = dto.actions.map { fromBackendActionDto(it) },
            proposedTitles = dto.proposedTitles,
            subtitleChangesSummary = dto.subtitleChangesSummary,
            audioChangesSummary = dto.audioChangesSummary,
            effectsSummary = dto.effectsSummary,
            transitionsSummary = dto.transitionsSummary,
            animationSummary = dto.animationSummary,
            targetAspectRatio = dto.targetAspectRatio,
            estimatedOutputDurationMs = dto.estimatedOutputDurationMs,
            unsupportedOperations = dto.unsupportedOperations,
            warnings = dto.warnings,
            requiredUserInputs = dto.requiredUserInputs,
            affectedTracks = dto.affectedTracks,
            mediaAnalysisAvailable = false,
            mediaAnalysisNotice = dto.mediaAnalysisNotice.ifBlank { MEDIA_ANALYSIS_NOTICE },
            isDemo = dto.isDemo,
            provider = dto.provider,
            model = dto.model
        )
    }

    fun toBackendDto(plan: EditingPlan): EditingPlanDto {
        return EditingPlanDto(
            planId = plan.planId,
            projectId = plan.projectId,
            userId = plan.userId,
            instruction = plan.instruction,
            detectedLanguage = plan.detectedLanguage,
            responseLanguage = plan.responseLanguage,
            mode = plan.mode.wireId,
            socialTarget = plan.socialTarget.wireId,
            editingGoal = plan.editingGoal,
            projectSummary = plan.projectSummary,
            involvedClipIds = plan.involvedClipIds,
            actions = plan.actions.map { act ->
                ProposedEditActionDto(
                    actionId = act.actionId,
                    category = act.category.wireId,
                    operation = act.operation.wireId,
                    title = act.title,
                    description = act.description,
                    targetClipId = act.targetClipId,
                    targetTrackType = act.targetTrackType,
                    startTimeMs = act.startTimeMs,
                    endTimeMs = act.endTimeMs,
                    durationMs = act.durationMs,
                    parameters = act.parameters,
                    supported = act.supported,
                    unsupportedReason = act.unsupportedReason,
                    requiresUserInput = act.requiresUserInput,
                    userInputHint = act.userInputHint,
                    destructive = act.destructive,
                    previewOnly = act.previewOnly
                )
            },
            proposedTitles = plan.proposedTitles,
            subtitleChangesSummary = plan.subtitleChangesSummary,
            audioChangesSummary = plan.audioChangesSummary,
            effectsSummary = plan.effectsSummary,
            transitionsSummary = plan.transitionsSummary,
            animationSummary = plan.animationSummary,
            targetAspectRatio = plan.targetAspectRatio,
            estimatedOutputDurationMs = plan.estimatedOutputDurationMs,
            unsupportedOperations = plan.unsupportedOperations,
            warnings = plan.warnings,
            requiredUserInputs = plan.requiredUserInputs,
            affectedTracks = plan.affectedTracks,
            mediaAnalysisAvailable = false,
            mediaAnalysisNotice = plan.mediaAnalysisNotice,
            isDemo = plan.isDemo,
            provider = plan.provider,
            model = plan.model
        )
    }

    private fun fromBackendActionDto(dto: ProposedEditActionDto): ProposedEditAction {
        val op = AiEditOperationType.fromWire(dto.operation)
        return ProposedEditAction(
            actionId = dto.actionId,
            category = AiActionCategory.fromWire(dto.category),
            operation = op,
            title = dto.title,
            description = dto.description,
            targetClipId = dto.targetClipId,
            targetTrackType = dto.targetTrackType,
            startTimeMs = dto.startTimeMs,
            endTimeMs = dto.endTimeMs,
            durationMs = dto.durationMs,
            parameters = dto.parameters.mapValues { (_, v) -> v.toString() },
            supported = dto.supported && op != AiEditOperationType.UNSUPPORTED,
            unsupportedReason = dto.unsupportedReason,
            requiresUserInput = dto.requiresUserInput,
            userInputHint = dto.userInputHint,
            destructive = dto.destructive || op.isDestructive,
            previewOnly = dto.previewOnly
        )
    }

    fun parseChatCompletionJsonPlan(
        rawResponse: String,
        instruction: String,
        state: TimelineProjectState,
        mode: SmartEditMode,
        socialTarget: SocialEditTarget,
        providerId: String,
        modelId: String,
        responseLanguage: String
    ): EditingPlan? {
        val cleaned = rawResponse.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val json = runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull() ?: return null
        val actionsJson = json.optJSONArray("actions") ?: return null

        val clipSet = state.clips.map { it.clipId }.toSet()
        val actions = buildList {
            for (i in 0 until minOf(actionsJson.length(), 25)) {
                val obj = actionsJson.optJSONObject(i) ?: continue
                val op = AiEditOperationType.fromWire(obj.optString("operation"))
                val cat = AiActionCategory.fromWire(obj.optString("category", op.defaultCategory.wireId))
                val targetClipId = obj.optString("targetClipId").takeIf { it.isNotBlank() && it in clipSet }
                val paramsObj = obj.optJSONObject("parameters")
                val params = buildMap<String, String> {
                    paramsObj?.keys()?.forEach { key ->
                        put(key, paramsObj.opt(key)?.toString().orEmpty())
                    }
                }
                add(
                    ProposedEditAction(
                        actionId = obj.optString("actionId").ifBlank { "act_${i + 1}" },
                        category = cat,
                        operation = op,
                        title = obj.optString("title").ifBlank { op.wireId },
                        description = obj.optString("description"),
                        targetClipId = targetClipId,
                        targetTrackType = obj.optString("targetTrackType").takeIf { it.isNotBlank() },
                        startTimeMs = if (obj.has("startTimeMs") && !obj.isNull("startTimeMs")) obj.optLong("startTimeMs") else null,
                        endTimeMs = if (obj.has("endTimeMs") && !obj.isNull("endTimeMs")) obj.optLong("endTimeMs") else null,
                        durationMs = if (obj.has("durationMs") && !obj.isNull("durationMs")) obj.optLong("durationMs") else null,
                        parameters = params,
                        supported = obj.optBoolean("supported", true) && op != AiEditOperationType.UNSUPPORTED,
                        unsupportedReason = obj.optString("unsupportedReason").takeIf { it.isNotBlank() },
                        requiresUserInput = obj.optBoolean("requiresUserInput", false),
                        userInputHint = obj.optString("userInputHint").takeIf { it.isNotBlank() },
                        destructive = obj.optBoolean("destructive", op.isDestructive),
                        previewOnly = obj.optBoolean("previewOnly", false)
                    )
                )
            }
        }
        val detected = json.optString("detectedLanguage").ifBlank { detectPromptLanguage(instruction, responseLanguage) }
        return EditingPlan(
            planId = "plan_${UUID.randomUUID().toString().take(10)}",
            projectId = state.projectId,
            userId = state.userId,
            instruction = instruction,
            detectedLanguage = detected,
            responseLanguage = responseLanguage,
            mode = mode,
            socialTarget = socialTarget,
            editingGoal = json.optString("editingGoal").ifBlank { instruction.take(180) },
            projectSummary = "${state.projectTitle} · ${state.clips.size} clips · ${state.aspectRatio}",
            involvedClipIds = state.clips.map { it.clipId },
            actions = actions,
            proposedTitles = List(json.optJSONArray("proposedTitles")?.length() ?: 0) { idx ->
                json.optJSONArray("proposedTitles")?.optString(idx).orEmpty()
            }.filter { it.isNotBlank() },
            subtitleChangesSummary = json.optString("subtitleChangesSummary"),
            audioChangesSummary = json.optString("audioChangesSummary"),
            effectsSummary = json.optString("effectsSummary"),
            transitionsSummary = json.optString("transitionsSummary"),
            animationSummary = json.optString("animationSummary"),
            targetAspectRatio = json.optString("targetAspectRatio").takeIf { it.isNotBlank() && it != "null" },
            estimatedOutputDurationMs = estimateDurationAfterActions(state, actions),
            unsupportedOperations = List(json.optJSONArray("unsupportedOperations")?.length() ?: 0) { idx ->
                json.optJSONArray("unsupportedOperations")?.optString(idx).orEmpty()
            }.filter { it.isNotBlank() },
            warnings = (listOf(MEDIA_ANALYSIS_NOTICE) + List(json.optJSONArray("warnings")?.length() ?: 0) { idx ->
                json.optJSONArray("warnings")?.optString(idx).orEmpty()
            }).filter { it.isNotBlank() }.distinct(),
            requiredUserInputs = List(json.optJSONArray("requiredUserInputs")?.length() ?: 0) { idx ->
                json.optJSONArray("requiredUserInputs")?.optString(idx).orEmpty()
            }.filter { it.isNotBlank() },
            affectedTracks = actions.mapNotNull { it.targetTrackType ?: it.category.wireId }.distinct(),
            mediaAnalysisAvailable = false,
            mediaAnalysisNotice = MEDIA_ANALYSIS_NOTICE,
            isDemo = false,
            provider = providerId,
            model = modelId
        )
    }

    fun buildGoalSummary(
        mode: SmartEditMode,
        outLang: String,
        actionCount: Int,
        instruction: String
    ): String {
        val modeName = when (mode) {
            SmartEditMode.QUICK -> if (outLang == "bn") "কুইক এডিট" else "Quick Edit"
            SmartEditMode.CINEMATIC -> if (outLang == "bn") "সিনেমাটিক এডিট" else "Cinematic Edit"
            SmartEditMode.SOCIAL_MEDIA -> if (outLang == "bn") "সোশ্যাল মিডিয়া এডিট" else "Social Media Edit"
            SmartEditMode.EDUCATIONAL -> if (outLang == "bn") "এডুকেশনাল ভিডিও" else "Educational Video"
            SmartEditMode.AGRICULTURE -> if (outLang == "bn") "কৃষি ভিডিও (কাঠামোগত)" else "Agriculture Video (Structural)"
            SmartEditMode.VLOG -> if (outLang == "bn") "ভ্লগ এডিট" else "Vlog Edit"
            SmartEditMode.DOCUMENTARY -> if (outLang == "bn") "ডকুমেন্টারি এডিট" else "Documentary Edit"
        }
        return if (outLang == "bn") {
            "$modeName — \"$instruction\" অনুযায়ী $actionCount টি ধাপ প্রস্তুত"
        } else {
            "$modeName — $actionCount proposed steps for \"$instruction\""
        }
    }

    fun estimateDurationAfterActions(
        state: TimelineProjectState,
        actions: List<ProposedEditAction>
    ): Long? {
        if (state.clips.isEmpty() || state.totalDurationMs <= 0L) return null
        var estimated = state.totalDurationMs
        for (act in actions) {
            if (!act.supported) continue
            when (act.operation) {
                AiEditOperationType.TRIM -> {
                    val clip = state.clips.firstOrNull { it.clipId == act.targetClipId }
                    val newDur = act.parameters["trimDurationMs"]?.toLongOrNull()
                        ?: if (act.startTimeMs != null && act.endTimeMs != null) (act.endTimeMs - act.startTimeMs) else null
                    if (clip != null && newDur != null && newDur > 0L) {
                        val delta = newDur - clip.durationMs
                        estimated = (estimated + delta).coerceAtLeast(1000L)
                    }
                }
                AiEditOperationType.CHANGE_SPEED -> {
                    val clip = state.clips.firstOrNull { it.clipId == act.targetClipId }
                    val spd = act.parameters["speed"]?.toFloatOrNull()?.coerceIn(0.25f, 4.0f)
                    if (clip != null && spd != null) {
                        val srcDur = (clip.sourceEndTimeMs - clip.sourceStartTimeMs).coerceAtLeast(250L)
                        val newDur = (srcDur / spd).toLong()
                        estimated = (estimated + (newDur - clip.durationMs)).coerceAtLeast(500L)
                    }
                }
                else -> Unit
            }
        }
        return estimated
    }

    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { this.contains(it, ignoreCase = true) }

    // Helper extension to match cleanly without ambiguity
    private fun TimelineClipType.Companion.IMAGE_OVERLAY_FALLBACK(): TimelineClipType = TimelineClipType.LOGO
}
