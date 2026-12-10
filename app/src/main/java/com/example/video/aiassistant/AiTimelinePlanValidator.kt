package com.example.video.aiassistant

import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineProjectState

object AiTimelinePlanValidator {

    fun validatePlan(
        plan: EditingPlan,
        state: TimelineProjectState,
        sttAvailable: Boolean
    ): PlanValidationReport {
        val clipMap = state.clips.associateBy { it.clipId }
        val trackMap = state.tracks.associateBy { it.trackId }
        val validActionIds = mutableListOf<String>()
        val invalidActions = mutableListOf<PlanValidationIssue>()
        val warnings = plan.warnings.toMutableList()

        if (plan.mediaAnalysisAvailable) {
            warnings += "Video frame content analysis claim overridden: content analysis is not available."
        }

        for (action in plan.actions) {
            if (!action.supported || action.operation == AiEditOperationType.UNSUPPORTED) {
                invalidActions += PlanValidationIssue(
                    actionId = action.actionId,
                    code = "UNSUPPORTED_ACTION",
                    message = action.unsupportedReason
                        ?: "This operation is not supported without manual user input or additional capability."
                )
                continue
            }

            if (action.targetClipId != null) {
                val clip = clipMap[action.targetClipId]
                if (clip == null) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "CLIP_NOT_FOUND",
                        message = "Referenced clip \"${action.targetClipId}\" does not exist in timeline."
                    )
                    continue
                }
                val track = trackMap[clip.trackId]
                if (track?.isLocked == true) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "TRACK_LOCKED",
                        message = "Track \"${track.name}\" is locked."
                    )
                    continue
                }
                if ((action.category == AiActionCategory.ANIMATION || action.category == AiActionCategory.VISUAL_EFFECTS) &&
                    !clip.clipType.supportsVisualEffects
                ) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "AUDIO_VISUAL_MISMATCH",
                        message = "Visual effects and animations cannot be applied to audio-only clip \"${clip.label}\"."
                    )
                    continue
                }
                if (action.operation == AiEditOperationType.APPLY_TRANSITION && clip.durationMs < 350L) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "CLIP_TOO_SHORT_FOR_TRANSITION",
                        message = "Clip \"${clip.label}\" must be at least 350ms to accept a transition."
                    )
                    continue
                }
            }

            if (action.startTimeMs != null && action.startTimeMs < 0L) {
                invalidActions += PlanValidationIssue(
                    actionId = action.actionId,
                    code = "INVALID_START_TIME",
                    message = "Start timestamp cannot be negative."
                )
                continue
            }

            if (action.startTimeMs != null && action.endTimeMs != null) {
                if (action.endTimeMs <= action.startTimeMs) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "INVALID_TIME_RANGE",
                        message = "End timestamp (${action.endTimeMs}ms) must be after Start (${action.startTimeMs}ms)."
                    )
                    continue
                }
                if ((action.endTimeMs - action.startTimeMs) < TimelineEngine.MIN_CLIP_DURATION_MS) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "DURATION_TOO_SHORT",
                        message = "Resulting clip segment must be at least ${TimelineEngine.MIN_CLIP_DURATION_MS}ms."
                    )
                    continue
                }
            }

            if (action.operation == AiEditOperationType.CHANGE_SPEED) {
                val speed = action.parameters["speed"]?.toFloatOrNull()
                if (speed == null || speed < TimelineEngine.MIN_SPEED || speed > TimelineEngine.MAX_SPEED) {
                    invalidActions += PlanValidationIssue(
                        actionId = action.actionId,
                        code = "INVALID_SPEED",
                        message = "Speed must be between ${TimelineEngine.MIN_SPEED}x and ${TimelineEngine.MAX_SPEED}x."
                    )
                    continue
                }
            }

            if (action.operation == AiEditOperationType.GENERATE_SUBTITLES && !sttAvailable) {
                warnings += "Speech-to-text transcription is not configured; Auto Captions requires an STT provider or manual/SRT subtitles."
            }

            validActionIds += action.actionId
        }

        return PlanValidationReport(
            valid = invalidActions.isEmpty(),
            validActionIds = validActionIds,
            invalidActions = invalidActions,
            warnings = warnings.distinct(),
            estimatedOutputDurationMs = AiNaturalLanguageInterpreter.estimateDurationAfterActions(state, plan.actions)
        )
    }
}
