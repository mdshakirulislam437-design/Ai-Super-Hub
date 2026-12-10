package com.example.video.aiassistant

import com.example.audio.AudioDuckingSettings
import com.example.video.effects.AnimationCategory
import com.example.video.effects.AnimationDirection
import com.example.video.effects.AnimationStyle
import com.example.video.effects.ClipAnimationSpec
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.KeyframeInterpolation
import com.example.video.effects.KeyframeProperty
import com.example.video.effects.TimedVisualEffect
import com.example.video.effects.TimelineKeyframe
import com.example.video.effects.VisualEffectType
import com.example.video.timeline.CropPreset
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TextAnimationType
import com.example.video.timeline.TextFontOption
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineCropRect
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineStateCodec
import com.example.video.timeline.TimelineTextSpec
import com.example.video.timeline.TimelineTrack
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.TransitionType
import java.util.UUID

data class AiExecutorOutcome(
    val resultState: TimelineProjectState,
    val report: AiEditApplyReport
)

object AiTimelineActionExecutor {

    suspend fun executeApprovedPlan(
        initialState: TimelineProjectState,
        plan: EditingPlan,
        approved: Boolean,
        selectedActionIds: Set<String>,
        userInputOverrides: Map<String, String> = emptyMap(),
        sttAvailable: Boolean = false,
        musicResolver: suspend (musicId: String) -> Pair<String, Long>? = { null },
        onStepProgress: (completed: Int, total: Int, currentLabel: String) -> Unit = { _, _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): AiExecutorOutcome {
        val checkpoint = AiEditCheckpointSnapshot(
            checkpointId = "chk_${UUID.randomUUID().toString().take(10)}",
            projectId = initialState.projectId,
            userId = initialState.userId,
            label = "Pre-AI Edit: ${plan.editingGoal.take(60)}",
            timelineStateJson = TimelineStateCodec.encode(initialState)
        )
        val historyId = "hist_${UUID.randomUUID().toString().take(12)}"

        if (!approved) {
            return AiExecutorOutcome(
                resultState = initialState,
                report = AiEditApplyReport(
                    planId = plan.planId,
                    historyId = historyId,
                    checkpoint = checkpoint,
                    actionResults = plan.actions.map {
                        ActionExecutionResult(
                            actionId = it.actionId,
                            title = it.title,
                            category = it.category,
                            status = ActionExecutionStatus.SKIPPED,
                            detail = "User approval is required before applying changes."
                        )
                    },
                    appliedActionIds = emptyList(),
                    failedActionIds = emptyList(),
                    skippedActionIds = plan.actions.map { it.actionId },
                    rolledBack = false
                )
            )
        }

        var workingState = initialState
        val actionResults = mutableListOf<ActionExecutionResult>()
        val appliedIds = mutableListOf<String>()
        val failedIds = mutableListOf<String>()
        val skippedIds = mutableListOf<String>()

        val selectedActions = plan.actions.filter { it.actionId in selectedActionIds }
        val total = selectedActions.size.coerceAtLeast(1)

        try {
            plan.actions.forEach { action ->
                if (action.actionId !in selectedActionIds) {
                    skippedIds += action.actionId
                    actionResults += ActionExecutionResult(
                        actionId = action.actionId,
                        title = action.title,
                        category = action.category,
                        status = ActionExecutionStatus.SKIPPED,
                        detail = "Excluded by user selection."
                    )
                    return@forEach
                }

                if (isCancelled()) {
                    skippedIds += action.actionId
                    actionResults += ActionExecutionResult(
                        actionId = action.actionId,
                        title = action.title,
                        category = action.category,
                        status = ActionExecutionStatus.SKIPPED,
                        detail = "Cancelled by user."
                    )
                    return@forEach
                }

                if (!action.supported || action.operation == AiEditOperationType.UNSUPPORTED) {
                    failedIds += action.actionId
                    actionResults += ActionExecutionResult(
                        actionId = action.actionId,
                        title = action.title,
                        category = action.category,
                        status = ActionExecutionStatus.UNSUPPORTED,
                        detail = action.unsupportedReason ?: "Unsupported operation."
                    )
                    return@forEach
                }

                val stepIndex = appliedIds.size + failedIds.size + 1
                onStepProgress(stepIndex, total, action.title)

                val stepResult = executeSingleAction(
                    state = workingState,
                    action = action,
                    userOverride = userInputOverrides[action.actionId],
                    sttAvailable = sttAvailable,
                    musicResolver = musicResolver
                )

                when (stepResult) {
                    is SingleActionResult.Applied -> {
                        workingState = stepResult.nextState
                        appliedIds += action.actionId
                        actionResults += ActionExecutionResult(
                            actionId = action.actionId,
                            title = action.title,
                            category = action.category,
                            status = ActionExecutionStatus.APPLIED,
                            detail = stepResult.detail
                        )
                    }
                    is SingleActionResult.Failed -> {
                        failedIds += action.actionId
                        actionResults += ActionExecutionResult(
                            actionId = action.actionId,
                            title = action.title,
                            category = action.category,
                            status = ActionExecutionStatus.FAILED,
                            detail = stepResult.reason
                        )
                    }
                }
            }

            if (isCancelled()) {
                val restored = TimelineStateCodec.decode(checkpoint.timelineStateJson) ?: initialState
                return AiExecutorOutcome(
                    resultState = restored,
                    report = AiEditApplyReport(
                        planId = plan.planId,
                        historyId = historyId,
                        checkpoint = checkpoint,
                        actionResults = actionResults,
                        appliedActionIds = emptyList(),
                        failedActionIds = failedIds,
                        skippedActionIds = skippedIds,
                        rolledBack = true,
                        rollbackReason = "Task cancelled by user; timeline restored to pre-edit checkpoint."
                    )
                )
            }
        } catch (err: Exception) {
            val restored = TimelineStateCodec.decode(checkpoint.timelineStateJson) ?: initialState
            return AiExecutorOutcome(
                resultState = restored,
                report = AiEditApplyReport(
                    planId = plan.planId,
                    historyId = historyId,
                    checkpoint = checkpoint,
                    actionResults = actionResults,
                    appliedActionIds = emptyList(),
                    failedActionIds = plan.actions.filter { it.actionId in selectedActionIds }.map { it.actionId },
                    skippedActionIds = skippedIds,
                    rolledBack = true,
                    rollbackReason = "Restored checkpoint after execution error: ${err.message ?: "Unknown error"}"
                )
            )
        }

        return AiExecutorOutcome(
            resultState = workingState,
            report = AiEditApplyReport(
                planId = plan.planId,
                historyId = historyId,
                checkpoint = checkpoint,
                actionResults = actionResults,
                appliedActionIds = appliedIds,
                failedActionIds = failedIds,
                skippedActionIds = skippedIds,
                rolledBack = false
            )
        )
    }

    private sealed interface SingleActionResult {
        data class Applied(val nextState: TimelineProjectState, val detail: String) : SingleActionResult
        data class Failed(val reason: String) : SingleActionResult
    }

    private suspend fun executeSingleAction(
        state: TimelineProjectState,
        action: ProposedEditAction,
        userOverride: String?,
        sttAvailable: Boolean,
        musicResolver: suspend (musicId: String) -> Pair<String, Long>?
    ): SingleActionResult {
        val targetClip = action.targetClipId?.let { id -> state.clips.firstOrNull { it.clipId == id } }
            ?: state.clips.firstOrNull { it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE }

        return when (action.operation) {
            AiEditOperationType.RESIZE -> {
                val ratio = action.parameters["aspectRatio"]
                val posX = action.parameters["positionX"]?.toFloatOrNull()
                val posY = action.parameters["positionY"]?.toFloatOrNull()
                val scale = action.parameters["scale"]?.toFloatOrNull()
                if (!ratio.isNullOrBlank()) {
                    val preset = state.exportSettings.copy(aspectRatio = ratio)
                    val (w, h) = preset.resolveCanvasDimensions()
                    SingleActionResult.Applied(
                        state.copy(
                            canvasWidth = w,
                            canvasHeight = h,
                            aspectRatio = ratio,
                            exportSettings = preset,
                            updatedAt = System.currentTimeMillis()
                        ),
                        "Updated timeline canvas & export aspect ratio to $ratio (${w}x${h})."
                    )
                } else if (action.targetClipId != null && (posX != null || posY != null || scale != null)) {
                    val res = TimelineEngine.updateClip(state, action.targetClipId) { clip ->
                        clip.copy(
                            positionX = (posX ?: clip.positionX).coerceIn(0.05f, 0.95f),
                            positionY = (posY ?: clip.positionY).coerceIn(0.05f, 0.95f),
                            scale = (scale ?: clip.scale).coerceIn(0.15f, 3.0f)
                        )
                    }
                    toSingleResult(res, "Updated clip placement & scale.")
                } else {
                    SingleActionResult.Failed("Missing resize aspect ratio or overlay placement coordinates.")
                }
            }

            AiEditOperationType.TRIM -> {
                val clip = action.targetClipId?.let { id -> state.clips.firstOrNull { it.clipId == id } }
                    ?: return SingleActionResult.Failed("Target clip not found for trim.")
                val newStart = action.startTimeMs ?: clip.startTimeMs
                val newEnd = action.endTimeMs
                    ?: action.parameters["trimDurationMs"]?.toLongOrNull()?.let { newStart + it }
                    ?: return SingleActionResult.Failed("Manual trim end timestamp is required.")
                toSingleResult(
                    TimelineEngine.trimClip(state, clip.clipId, newStart, newEnd),
                    "Trimmed ${clip.label} to ${newStart}ms..${newEnd}ms."
                )
            }

            AiEditOperationType.SPLIT -> {
                val clip = action.targetClipId?.let { id -> state.clips.firstOrNull { it.clipId == id } }
                    ?: return SingleActionResult.Failed("Target clip not found for split.")
                val cutStart = action.startTimeMs ?: action.parameters["cutStartMs"]?.toLongOrNull()
                val cutEnd = action.endTimeMs ?: action.parameters["cutEndMs"]?.toLongOrNull()
                if (cutStart != null && cutEnd != null && cutEnd > cutStart) {
                    val splitAt = cutStart.coerceIn(clip.startTimeMs + 200L, clip.endTimeMs - 200L)
                    toSingleResult(
                        TimelineEngine.splitClipAtPlayhead(state, clip.clipId, splitAt),
                        "Split ${clip.label} at ${splitAt}ms."
                    )
                } else {
                    val mid = clip.startTimeMs + (clip.durationMs / 2L)
                    toSingleResult(
                        TimelineEngine.splitClipAtPlayhead(state, clip.clipId, mid),
                        "Split ${clip.label} at ${mid}ms."
                    )
                }
            }

            AiEditOperationType.DUPLICATE -> {
                val clip = action.targetClipId?.let { id -> state.clips.firstOrNull { it.clipId == id } }
                    ?: return SingleActionResult.Failed("Target clip not found for duplicate.")
                toSingleResult(TimelineEngine.duplicateClip(state, clip.clipId), "Duplicated ${clip.label}.")
            }

            AiEditOperationType.DELETE_CLIP -> {
                val clipId = action.targetClipId ?: return SingleActionResult.Failed("Clip ID required for deletion.")
                toSingleResult(TimelineEngine.deleteClip(state, clipId), "Removed clip $clipId from timeline.")
            }

            AiEditOperationType.CROP -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No visual clip available to crop.")
                val preset = CropPreset.fromWire(action.parameters["cropPreset"] ?: "9:16")
                val cropRect = TimelineCropRect(left = 0.08f, top = 0.08f, right = 0.92f, bottom = 0.92f, preset = preset)
                toSingleResult(
                    TimelineEngine.updateClip(state, clip.clipId) { it.copy(crop = cropRect) },
                    "Updated crop preset (${preset.wireId}) on ${clip.label}."
                )
            }

            AiEditOperationType.ROTATE -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No visual clip available to rotate.")
                val deg = action.parameters["degrees"]?.toFloatOrNull() ?: 90f
                toSingleResult(
                    TimelineEngine.updateClip(state, clip.clipId) { it.copy(rotation = (it.rotation + deg) % 360f) },
                    "Rotated ${clip.label} by ${deg.toInt()}°."
                )
            }

            AiEditOperationType.CHANGE_SPEED -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No clip found for speed adjustment.")
                val spd = action.parameters["speed"]?.toFloatOrNull() ?: 1.2f
                toSingleResult(
                    TimelineEngine.updateClipSpeed(state, clip.clipId, spd),
                    "Set playback speed of ${clip.label} to ${spd}x."
                )
            }

            AiEditOperationType.ADJUST_DURATION -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No clip found to adjust duration.")
                val newDur = action.durationMs ?: action.parameters["durationMs"]?.toLongOrNull() ?: clip.durationMs
                toSingleResult(
                    TimelineEngine.trimClip(state, clip.clipId, clip.startTimeMs, clip.startTimeMs + newDur),
                    "Adjusted ${clip.label} duration to ${newDur}ms."
                )
            }

            AiEditOperationType.REORDER, AiEditOperationType.CREATE_SEQUENCE -> {
                val videoClips = state.clips
                    .filter { it.clipType == TimelineClipType.VIDEO || it.clipType == TimelineClipType.IMAGE }
                    .sortedBy { it.startTimeMs }
                if (videoClips.isEmpty()) {
                    SingleActionResult.Failed("No visual clips on timeline to sequence.")
                } else {
                    var cursor = 0L
                    val reordered = mutableListOf<TimelineClip>()
                    val byId = mutableMapOf<String, TimelineClip>()
                    videoClips.forEach { c ->
                        val next = c.copy(startTimeMs = cursor, endTimeMs = cursor + c.durationMs)
                        byId[c.clipId] = next
                        cursor += c.durationMs
                    }
                    state.clips.forEach { c -> reordered += byId[c.clipId] ?: c }
                    SingleActionResult.Applied(
                        state.copy(
                            clips = reordered,
                            totalDurationMs = TimelineEngine.recalculateTotalDuration(reordered),
                            updatedAt = System.currentTimeMillis()
                        ),
                        "Compacted & sequenced ${videoClips.size} timeline clips cleanly."
                    )
                }
            }

            AiEditOperationType.ADD_TITLE,
            AiEditOperationType.ADD_INTRO,
            AiEditOperationType.ADD_OUTRO,
            AiEditOperationType.ADD_CAPTION,
            AiEditOperationType.ADD_LOWER_THIRD -> {
                val rawText = (userOverride?.takeIf { it.isNotBlank() } ?: action.parameters["text"])
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: return SingleActionResult.Failed("Text content cannot be empty.")

                val (ensuredState, textTrack) = ensureTrack(state, TimelineTrackType.TEXT, "Text & Titles")
                val startMs = (action.startTimeMs ?: 0L).coerceAtLeast(0L)
                val endMs = (action.endTimeMs ?: (startMs + 3000L)).coerceAtLeast(startMs + 500L)
                val posX = action.parameters["positionX"]?.toFloatOrNull()?.coerceIn(0.08f, 0.92f) ?: 0.5f
                val posY = action.parameters["positionY"]?.toFloatOrNull()?.coerceIn(0.08f, 0.92f) ?: when (action.operation) {
                    AiEditOperationType.ADD_LOWER_THIRD, AiEditOperationType.ADD_CAPTION -> 0.80f
                    else -> 0.26f
                }
                val fontSize = action.parameters["fontSizeSp"]?.toFloatOrNull()?.coerceIn(12f, 52f) ?: 26f
                val clipType = if (action.operation == AiEditOperationType.ADD_TITLE || action.operation == AiEditOperationType.ADD_INTRO) {
                    TimelineClipType.TITLE
                } else {
                    TimelineClipType.TEXT
                }
                val newTextClip = TimelineClip(
                    clipId = TimelineEngine.newId("txt"),
                    projectId = ensuredState.projectId,
                    sourceUri = "",
                    clipType = clipType,
                    trackId = textTrack.trackId,
                    startTimeMs = startMs,
                    endTimeMs = endMs,
                    sourceStartTimeMs = 0L,
                    sourceEndTimeMs = endMs - startMs,
                    sourceTotalDurationMs = endMs - startMs,
                    durationMs = endMs - startMs,
                    positionX = posX,
                    positionY = posY,
                    textSpec = TimelineTextSpec(
                        content = rawText.take(240),
                        fontOption = TextFontOption.DISPLAY,
                        fontSizeSp = fontSize,
                        alignment = TextAlignmentOption.CENTER,
                        animation = if (action.parameters["animation"] == "fade_in") TextAnimationType.FADE_IN else TextAnimationType.NONE
                    ),
                    metadata = mapOf("title" to rawText.take(40))
                )
                toSingleResult(
                    TimelineEngine.addClip(ensuredState, textTrack.trackId, newTextClip, startMs),
                    "Added text overlay \"$rawText\" (${startMs / 1000}s–${endMs / 1000}s)."
                )
            }

            AiEditOperationType.CHANGE_TEXT_STYLE, AiEditOperationType.CHANGE_TEXT_PLACEMENT -> {
                val textClips = state.clips.filter { it.clipType == TimelineClipType.TEXT || it.clipType == TimelineClipType.TITLE }
                if (textClips.isEmpty()) {
                    SingleActionResult.Failed("No text layers exist on timeline.")
                } else {
                    val fontSize = action.parameters["fontSizeSp"]?.toFloatOrNull()
                    val posX = action.parameters["positionX"]?.toFloatOrNull()
                    val posY = action.parameters["positionY"]?.toFloatOrNull()
                    var working = state
                    textClips.forEach { tc ->
                        val res = TimelineEngine.updateClip(working, tc.clipId) { c ->
                            c.copy(
                                positionX = (posX ?: c.positionX).coerceIn(0.05f, 0.95f),
                                positionY = (posY ?: c.positionY).coerceIn(0.05f, 0.95f),
                                textSpec = (c.textSpec ?: TimelineTextSpec()).let { spec ->
                                    spec.copy(fontSizeSp = (fontSize ?: spec.fontSizeSp).coerceIn(12f, 52f))
                                }
                            )
                        }
                        if (res is TimelineOperationResult.Success) working = res.state
                    }
                    SingleActionResult.Applied(working, "Updated ${textClips.size} text layer(s).")
                }
            }

            AiEditOperationType.ADD_MUSIC, AiEditOperationType.ADD_VOICEOVER -> {
                val musicId = action.parameters["musicItemId"] ?: "lib_calm_piano"
                val resolved = musicResolver(musicId)
                if (resolved == null) {
                    SingleActionResult.Failed("Audio source \"$musicId\" could not be prepared.")
                } else {
                    val (sourcePath, rawDur) = resolved
                    val trackType = if (action.operation == AiEditOperationType.ADD_VOICEOVER) {
                        TimelineTrackType.VOICEOVER
                    } else {
                        TimelineTrackType.BACKGROUND_MUSIC
                    }
                    val clipType = if (action.operation == AiEditOperationType.ADD_VOICEOVER) {
                        TimelineClipType.VOICEOVER
                    } else {
                        TimelineClipType.AUDIO
                    }
                    val (ensuredState, audioTrack) = ensureTrack(state, trackType, if (clipType == TimelineClipType.VOICEOVER) "Voiceover" else "Background Music")
                    val targetDur = if (ensuredState.totalDurationMs > 1000L) {
                        rawDur.coerceAtMost(ensuredState.totalDurationMs.coerceAtLeast(3000L))
                    } else {
                        rawDur
                    }.coerceAtLeast(1000L)
                    val vol = action.parameters["volume"]?.toFloatOrNull()?.coerceIn(0.05f, 1.5f) ?: 0.30f
                    val fadeIn = action.parameters["fadeInMs"]?.toLongOrNull() ?: 600L
                    val fadeOut = action.parameters["fadeOutMs"]?.toLongOrNull() ?: 800L
                    val audioClip = TimelineClip(
                        clipId = TimelineEngine.newId("aud"),
                        projectId = ensuredState.projectId,
                        sourceUri = sourcePath,
                        clipType = clipType,
                        trackId = audioTrack.trackId,
                        startTimeMs = action.startTimeMs ?: 0L,
                        endTimeMs = (action.startTimeMs ?: 0L) + targetDur,
                        sourceStartTimeMs = 0L,
                        sourceEndTimeMs = targetDur,
                        sourceTotalDurationMs = rawDur,
                        durationMs = targetDur,
                        volume = vol,
                        fadeInDurationMs = fadeIn.coerceAtMost(targetDur / 2L),
                        fadeOutDurationMs = fadeOut.coerceAtMost(targetDur / 2L),
                        metadata = mapOf("title" to musicId.removePrefix("lib_").replace('_', ' '))
                    )
                    toSingleResult(
                        TimelineEngine.addClip(ensuredState, audioTrack.trackId, audioClip, action.startTimeMs ?: 0L),
                        "Added audio track ($musicId) at volume ${(vol * 100).toInt()}%."
                    )
                }
            }

            AiEditOperationType.ADJUST_VOLUME -> {
                val vol = action.parameters["volume"]?.toFloatOrNull()?.coerceIn(0f, 1.5f) ?: 0.8f
                if (action.targetClipId != null) {
                    toSingleResult(
                        TimelineEngine.updateClip(state, action.targetClipId) { it.copy(volume = vol) },
                        "Adjusted clip volume to ${(vol * 100).toInt()}%."
                    )
                } else {
                    toSingleResult(
                        TimelineEngine.updateMasterVolume(state, vol),
                        "Adjusted master volume to ${(vol * 100).toInt()}%."
                    )
                }
            }

            AiEditOperationType.FADE_IN, AiEditOperationType.FADE_OUT -> {
                val targetAudio = action.targetClipId?.let { id -> state.clips.firstOrNull { it.clipId == id } }
                    ?: state.clips.firstOrNull { it.clipType.isAudioOnly }
                    ?: return SingleActionResult.Failed("No audio clip found for fade.")
                val fadeIn = action.parameters["fadeInMs"]?.toLongOrNull() ?: 600L
                val fadeOut = action.parameters["fadeOutMs"]?.toLongOrNull() ?: 800L
                toSingleResult(
                    TimelineEngine.updateClipFade(state, targetAudio.clipId, fadeIn, fadeOut),
                    "Applied audio fades (${fadeIn}ms in / ${fadeOut}ms out) on ${targetAudio.label}."
                )
            }

            AiEditOperationType.DUCK_MUSIC, AiEditOperationType.SYNC_AUDIO -> {
                val enabled = action.parameters["enabled"]?.toBooleanStrictOrNull() ?: true
                val level = action.parameters["targetMusicLevel"]?.toFloatOrNull()?.coerceIn(0.05f, 0.9f) ?: 0.22f
                val strength = action.parameters["strength"]?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.72f
                val duckedState = TimelineEngine.updateGlobalDucking(
                    state,
                    AudioDuckingSettings(enabled = enabled, strength = strength, targetMusicLevel = level)
                )
                toSingleResult(duckedState, "Configured audio ducking (music target ${(level * 100).toInt()}% under speech).")
            }

            AiEditOperationType.GENERATE_SUBTITLES -> {
                if (!sttAvailable) {
                    SingleActionResult.Failed("STT transcription provider is not configured; use manual/SRT subtitles in Subtitle Studio.")
                } else {
                    val (ensuredState, _) = ensureTrack(state, TimelineTrackType.SUBTITLE, "Subtitles")
                    SingleActionResult.Applied(
                        ensuredState,
                        "Prepared Subtitle Track. Open Subtitle Studio -> Auto Captions to transcribe audio."
                    )
                }
            }

            AiEditOperationType.TRANSLATE_SUBTITLES -> {
                val subs = state.clips.filter { it.clipType == TimelineClipType.SUBTITLE }
                if (subs.isEmpty()) {
                    SingleActionResult.Failed("No subtitle clips exist to translate.")
                } else {
                    SingleActionResult.Applied(state, "Verified ${subs.size} subtitle clips ready for Subtitle Translation.")
                }
            }

            AiEditOperationType.USE_EXISTING_SUBTITLES -> {
                val rawText = (userOverride?.takeIf { it.isNotBlank() } ?: action.parameters["text"])
                    ?.takeIf { it.isNotBlank() }
                    ?: "Subtitle Placeholder"
                val (ensuredState, subTrack) = ensureTrack(state, TimelineTrackType.SUBTITLE, "Subtitles")
                val startMs = (action.startTimeMs ?: 0L).coerceAtLeast(0L)
                val endMs = (action.endTimeMs ?: (startMs + 3500L)).coerceAtLeast(startMs + 500L)
                val fontSize = action.parameters["fontSizeSp"]?.toFloatOrNull()?.coerceIn(14f, 44f) ?: 24f
                val subClip = TimelineClip(
                    clipId = TimelineEngine.newId("sub"),
                    projectId = ensuredState.projectId,
                    sourceUri = "",
                    clipType = TimelineClipType.SUBTITLE,
                    trackId = subTrack.trackId,
                    startTimeMs = startMs,
                    endTimeMs = endMs,
                    sourceStartTimeMs = 0L,
                    sourceEndTimeMs = endMs - startMs,
                    sourceTotalDurationMs = endMs - startMs,
                    durationMs = endMs - startMs,
                    positionX = 0.5f,
                    positionY = 0.84f,
                    textSpec = TimelineTextSpec(
                        content = rawText.take(240),
                        fontSizeSp = fontSize,
                        subtitleStyleId = action.parameters["styleId"] ?: "classic"
                    ),
                    metadata = mapOf("language" to (action.parameters["language"] ?: "en"))
                )
                toSingleResult(
                    TimelineEngine.addClip(ensuredState, subTrack.trackId, subClip, startMs),
                    "Inserted editable subtitle clip (${startMs / 1000}s–${endMs / 1000}s)."
                )
            }

            AiEditOperationType.APPLY_SUBTITLE_STYLE, AiEditOperationType.CHANGE_SUBTITLE_PLACEMENT -> {
                val styleId = action.parameters["styleId"] ?: "bold"
                val fontSize = action.parameters["fontSizeSp"]?.toFloatOrNull()?.coerceIn(14f, 44f) ?: 28f
                val pos = action.parameters["position"] ?: "bottom"
                val posY = when (pos) {
                    "top" -> 0.16f
                    "center" -> 0.50f
                    else -> 0.84f
                }
                val subs = state.clips.filter { it.clipType == TimelineClipType.SUBTITLE }
                if (subs.isEmpty()) {
                    SingleActionResult.Failed("No subtitle clips found on timeline to style.")
                } else {
                    var working = state
                    subs.forEach { sc ->
                        val res = TimelineEngine.updateClip(working, sc.clipId) { c ->
                            val curSpec = c.textSpec ?: TimelineTextSpec()
                            c.copy(
                                positionY = posY,
                                textSpec = curSpec.copy(
                                    fontSizeSp = fontSize,
                                    outlineWidthPx = if (styleId == "bold") 3.5f else curSpec.outlineWidthPx,
                                    subtitleStyleId = styleId
                                )
                            )
                        }
                        if (res is TimelineOperationResult.Success) working = res.state
                    }
                    SingleActionResult.Applied(working, "Updated ${subs.size} subtitle clip(s) to $styleId style (${fontSize.toInt()}sp).")
                }
            }

            AiEditOperationType.COLOR_CORRECTION,
            AiEditOperationType.BRIGHTNESS,
            AiEditOperationType.CONTRAST,
            AiEditOperationType.SATURATION,
            AiEditOperationType.TEMPERATURE,
            AiEditOperationType.VIGNETTE -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No visual clip found for color grading.")
                val cur = clip.colorCorrection
                val next = ColorCorrectionSettings(
                    brightness = action.parameters["brightness"]?.toFloatOrNull() ?: cur.brightness,
                    contrast = action.parameters["contrast"]?.toFloatOrNull() ?: cur.contrast,
                    saturation = action.parameters["saturation"]?.toFloatOrNull() ?: cur.saturation,
                    exposure = action.parameters["exposure"]?.toFloatOrNull() ?: cur.exposure,
                    temperature = action.parameters["temperature"]?.toFloatOrNull() ?: cur.temperature,
                    vignette = action.parameters["vignette"]?.toFloatOrNull() ?: cur.vignette
                ).clamped()
                toSingleResult(
                    TimelineEngine.updateColorCorrection(state, clip.clipId, next),
                    "Updated color correction on ${clip.label}."
                )
            }

            AiEditOperationType.APPLY_FILTER -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No visual clip found for filter.")
                val filterId = action.parameters["filterId"] ?: "filter_cinematic_teal_orange"
                val spec = EffectsCatalogAndMath.builtInFilters.firstOrNull { it.filterId == filterId }
                    ?: EffectsCatalogAndMath.builtInFilters.first()
                toSingleResult(
                    TimelineEngine.updateColorFilter(state, clip.clipId, spec),
                    "Applied filter \"${spec.name}\" to ${clip.label}."
                )
            }

            AiEditOperationType.APPLY_PRESET -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No visual clip found for preset.")
                val presetId = action.parameters["presetId"] ?: "preset_cinema_gold"
                val preset = EffectsCatalogAndMath.builtInPresets.firstOrNull { it.presetId == presetId }
                    ?: EffectsCatalogAndMath.builtInPresets.first()
                toSingleResult(
                    TimelineEngine.applyEffectPresetToClip(state, clip.clipId, preset),
                    "Applied effect preset \"${preset.name}\" to ${clip.label}."
                )
            }

            AiEditOperationType.VISUAL_EFFECT -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No visual clip found for visual effect.")
                val fxType = VisualEffectType.fromWire(action.parameters["effectType"] ?: "color_tint")
                val intensity = action.parameters["intensity"]?.toFloatOrNull()?.coerceIn(0.1f, 1f) ?: 0.55f
                val fx = TimedVisualEffect(
                    effectId = TimelineEngine.newId("fx"),
                    type = fxType,
                    name = fxType.wireId.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    intensity = intensity,
                    startTimeMs = 0L,
                    endTimeMs = clip.durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS)
                )
                toSingleResult(
                    TimelineEngine.upsertVisualEffect(state, clip.clipId, fx),
                    "Added visual effect (${fx.name}) on ${clip.label}."
                )
            }

            AiEditOperationType.APPLY_TRANSITION -> {
                val trType = TransitionType.fromWire(action.parameters["transitionType"] ?: "dissolve")
                val durMs = action.durationMs ?: action.parameters["durationMs"]?.toLongOrNull() ?: 550L
                val applyAll = action.parameters["applyAll"]?.toBooleanStrictOrNull() ?: false
                if (applyAll) {
                    val mainTrack = state.tracks.firstOrNull { it.trackType == TimelineTrackType.MAIN_VIDEO }
                        ?: return SingleActionResult.Failed("Main video track not found.")
                    toSingleResult(
                        TimelineEngine.applyTransitionToAllEligibleClips(state, mainTrack.trackId, trType, durMs),
                        "Applied ${durMs}ms ${trType.wireId} transition to eligible main track clips."
                    )
                } else {
                    val clip = targetClip ?: return SingleActionResult.Failed("No clip found for transition.")
                    toSingleResult(
                        TimelineEngine.updateClipTransitionValidated(state, clip.clipId, trType, durMs),
                        "Applied ${durMs}ms ${trType.wireId} transition to ${clip.label}."
                    )
                }
            }

            AiEditOperationType.APPLY_ANIMATION -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No clip found for animation.")
                val style = AnimationStyle.fromWire(action.parameters["animationStyle"] ?: "zoom_in")
                val durMs = action.durationMs ?: action.parameters["durationMs"]?.toLongOrNull() ?: 550L
                val anim = ClipAnimationSpec(
                    animationId = TimelineEngine.newId("anim"),
                    category = AnimationCategory.IN,
                    style = style,
                    durationMs = durMs,
                    direction = AnimationDirection.LEFT
                )
                toSingleResult(
                    TimelineEngine.upsertClipAnimation(state, clip.clipId, anim),
                    "Added ${style.wireId} animation (${durMs}ms) to ${clip.label}."
                )
            }

            AiEditOperationType.ADJUST_KEYFRAME -> {
                val clip = targetClip ?: return SingleActionResult.Failed("No clip found for keyframe.")
                val prop = KeyframeProperty.fromWire(action.parameters["property"] ?: "scale")
                val offset = action.startTimeMs ?: 0L
                val value = action.parameters["value"]?.toFloatOrNull() ?: prop.defaultVal
                val kf = TimelineKeyframe(
                    keyframeId = TimelineEngine.newId("kf"),
                    property = prop,
                    timeOffsetMs = offset,
                    value = value,
                    interpolation = KeyframeInterpolation.EASE_IN_OUT
                )
                toSingleResult(
                    TimelineEngine.upsertKeyframe(state, clip.clipId, kf),
                    "Updated ${prop.wireId} keyframe at ${offset}ms on ${clip.label}."
                )
            }

            AiEditOperationType.UNSUPPORTED -> SingleActionResult.Failed(
                action.unsupportedReason ?: "Operation is unsupported."
            )
        }
    }

    private fun ensureTrack(
        state: TimelineProjectState,
        trackType: TimelineTrackType,
        name: String
    ): Pair<TimelineProjectState, TimelineTrack> {
        val existing = state.tracks.firstOrNull { it.trackType == trackType }
        if (existing != null) return state to existing
        val res = TimelineEngine.addTrack(state, trackType, name)
        return if (res is TimelineOperationResult.Success) {
            val added = res.state.tracks.first { it.trackType == trackType }
            res.state to added
        } else {
            state to state.tracks.first()
        }
    }

    private fun toSingleResult(res: TimelineOperationResult, successDetail: String): SingleActionResult =
        when (res) {
            is TimelineOperationResult.Success -> SingleActionResult.Applied(res.state, successDetail)
            is TimelineOperationResult.Failure -> SingleActionResult.Failed(res.reason)
        }
}
