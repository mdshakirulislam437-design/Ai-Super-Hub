package com.example

import com.example.data.localizedAiAssistantStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoClipRef
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.VideoProjectType
import com.example.video.VideoStudioRoutes
import com.example.video.aiassistant.ActionExecutionStatus
import com.example.video.aiassistant.AiActionCategory
import com.example.video.aiassistant.AiEditApprovalStatus
import com.example.video.aiassistant.AiEditHistoryEntry
import com.example.video.aiassistant.AiEditHistoryRepository
import com.example.video.aiassistant.AiEditOperationType
import com.example.video.aiassistant.AiNaturalLanguageInterpreter
import com.example.video.aiassistant.AiTimelineActionExecutor
import com.example.video.aiassistant.AiTimelinePlanValidator
import com.example.video.aiassistant.EditingPlan
import com.example.video.aiassistant.ProposedEditAction
import com.example.video.aiassistant.SmartEditMode
import com.example.video.aiassistant.SocialEditTarget
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineHistoryManager
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineOperationType
import com.example.video.timeline.TimelineStateCodec
import com.example.video.timeline.TimelineTrackType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class AiVideoAssistantPart9HUnitTest {

    private fun sampleTimeline(ownerId: String = "uid_owner_9h"): com.example.video.timeline.TimelineProjectState {
        val project = VideoProject(
            projectId = "proj_ai_9h",
            ownerId = ownerId,
            title = "AI Demo Video",
            projectType = VideoProjectType.VIDEO_EDITOR,
            aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
            videoClips = listOf(
                VideoClipRef(
                    clipId = "v_clip_1",
                    sourceRef = "/tmp/clip_a.mp4",
                    trimStartMs = 0L,
                    trimEndMs = 12_000L
                ),
                VideoClipRef(
                    clipId = "v_clip_2",
                    sourceRef = "/tmp/clip_b.mp4",
                    trimStartMs = 0L,
                    trimEndMs = 8_000L
                )
            ),
            exportSettings = VideoExportSettings(resolution = "1080p", fps = 30)
        )
        return TimelineEngine.fromVideoProject(project)
    }

    @Test
    fun `01_multilingual_prompt_interpretation_bengali_and_english`() {
        val state = sampleTimeline()
        val bnPrompt =
            "এই ভিডিওটি YouTube Shorts-এর উপযোগী করে 9:16 ফরম্যাটে সাজাও, ১.২x স্পিড দাও, শুরুতে টাইটেল যোগ করো, সব ক্লিপে smooth transition দাও এবং বাংলা সাবটাইটেল ও ব্যাকগ্রাউন্ড মিউজিক যোগ করো।"
        val bnPlan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = bnPrompt,
            state = state,
            mode = SmartEditMode.SOCIAL_MEDIA,
            socialTarget = SocialEditTarget.YOUTUBE_SHORTS,
            sttAvailable = false
        )
        assertEquals("bn", bnPlan.detectedLanguage)
        assertEquals("9:16", bnPlan.targetAspectRatio)
        assertTrue(bnPlan.actions.any { it.operation == AiEditOperationType.RESIZE })
        assertTrue(bnPlan.actions.any { it.operation == AiEditOperationType.CHANGE_SPEED && it.parameters["speed"] == "1.2" })
        assertTrue(bnPlan.actions.any { it.operation == AiEditOperationType.APPLY_TRANSITION })
        assertTrue(bnPlan.actions.any { it.operation == AiEditOperationType.ADD_MUSIC })
        assertTrue(bnPlan.actions.any { it.category == AiActionCategory.SUBTITLES })

        val enPlan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = "Make this cinematic with background music and smooth crossfade transitions.",
            state = state,
            mode = SmartEditMode.CINEMATIC,
            socialTarget = SocialEditTarget.YOUTUBE
        )
        assertEquals("en", enPlan.detectedLanguage)
        assertTrue(enPlan.actions.any { it.operation == AiEditOperationType.APPLY_PRESET })
        assertTrue(enPlan.actions.any { it.operation == AiEditOperationType.ADD_MUSIC })
        assertTrue(enPlan.actions.any { it.operation == AiEditOperationType.APPLY_TRANSITION })
    }

    @Test
    fun `02_editing_plan_generation_truthful_metadata_and_summaries`() {
        val state = sampleTimeline()
        val plan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = "ভিডিওর কালার উজ্জ্বল করো, শুরুতে সুন্দর Intro দাও এবং ভয়েস ক্লিয়ার রেখে মিউজিক যোগ করো।",
            state = state,
            mode = SmartEditMode.VLOG,
            socialTarget = SocialEditTarget.GENERAL,
            isDemoFallback = true
        )
        assertFalse(plan.mediaAnalysisAvailable)
        assertTrue(plan.isDemo)
        assertTrue(plan.affectedTracks.isNotEmpty())
        assertTrue(plan.editingGoal.isNotBlank())
        assertTrue(plan.effectsSummary.isNotBlank() || plan.audioChangesSummary.isNotBlank())
        assertEquals(state.clips.map { it.clipId }, plan.involvedClipIds)
    }

    @Test
    fun `03_plan_validation_rejects_missing_clip_locked_track_audio_fx_and_invalid_speed`() {
        var state = sampleTimeline()
        val bgmTrack = state.tracks.first { it.trackType == TimelineTrackType.BACKGROUND_MUSIC }
        val audioClip = TimelineClip(
            clipId = "aud_1",
            projectId = state.projectId,
            sourceUri = "file:///bgm.wav",
            clipType = TimelineClipType.AUDIO,
            trackId = bgmTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = 5000L,
            durationMs = 5000L
        )
        state = (TimelineEngine.addClip(state, bgmTrack.trackId, audioClip) as TimelineOperationResult.Success).state

        val shortVisual = TimelineClip(
            clipId = "short_v",
            projectId = state.projectId,
            sourceUri = "file:///tiny.mp4",
            clipType = TimelineClipType.IMAGE,
            trackId = state.tracks.first().trackId,
            startTimeMs = 20_000L,
            endTimeMs = 20_280L,
            durationMs = 280L
        )
        state = (TimelineEngine.addClip(state, state.tracks.first().trackId, shortVisual) as TimelineOperationResult.Success).state

        val overlayTrack = state.tracks.first { it.trackType == TimelineTrackType.IMAGE_OVERLAY }
        val lockedClip = TimelineClip(
            clipId = "locked_img",
            projectId = state.projectId,
            sourceUri = "file:///logo.png",
            clipType = TimelineClipType.IMAGE,
            trackId = overlayTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = 4000L,
            durationMs = 4000L
        )
        state = (TimelineEngine.addClip(state, overlayTrack.trackId, lockedClip) as TimelineOperationResult.Success).state
        state = (TimelineEngine.updateTrack(state, overlayTrack.trackId) { it.copy(isLocked = true) } as TimelineOperationResult.Success).state

        val plan = EditingPlan(
            planId = "plan_val",
            projectId = state.projectId,
            userId = state.userId,
            instruction = "Validation edge cases",
            editingGoal = "Test validation",
            projectSummary = "Summary",
            actions = listOf(
                ProposedEditAction(
                    actionId = "ok_title",
                    category = AiActionCategory.TEXT,
                    operation = AiEditOperationType.ADD_TITLE,
                    title = "Valid Title",
                    description = "Valid",
                    startTimeMs = 0L,
                    endTimeMs = 2500L,
                    parameters = mapOf("text" to "Hello")
                ),
                ProposedEditAction(
                    actionId = "bad_missing",
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.TRIM,
                    title = "Missing clip",
                    description = "Should fail",
                    targetClipId = "non_existent_clip"
                ),
                ProposedEditAction(
                    actionId = "bad_locked",
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.RESIZE,
                    title = "Locked Overlay Resize",
                    description = "Should fail",
                    targetClipId = "locked_img"
                ),
                ProposedEditAction(
                    actionId = "bad_audio_fx",
                    category = AiActionCategory.ANIMATION,
                    operation = AiEditOperationType.APPLY_ANIMATION,
                    title = "Animation on Audio",
                    description = "Should fail",
                    targetClipId = "aud_1"
                ),
                ProposedEditAction(
                    actionId = "bad_short_tr",
                    category = AiActionCategory.TRANSITIONS,
                    operation = AiEditOperationType.APPLY_TRANSITION,
                    title = "Short Transition",
                    description = "Should fail",
                    targetClipId = "short_v"
                ),
                ProposedEditAction(
                    actionId = "bad_speed",
                    category = AiActionCategory.VIDEO,
                    operation = AiEditOperationType.CHANGE_SPEED,
                    title = "Impossible Speed",
                    description = "Should fail",
                    targetClipId = "v_clip_1",
                    parameters = mapOf("speed" to "9.5")
                )
            )
        )

        val report = AiTimelinePlanValidator.validatePlan(plan, state, sttAvailable = false)
        assertFalse(report.valid)
        assertEquals(listOf("ok_title"), report.validActionIds)
        val codes = report.invalidActions.associate { it.actionId to it.code }
        assertEquals("CLIP_NOT_FOUND", codes["bad_missing"])
        assertEquals("TRACK_LOCKED", codes["bad_locked"])
        assertEquals("AUDIO_VISUAL_MISMATCH", codes["bad_audio_fx"])
        assertEquals("CLIP_TOO_SHORT_FOR_TRANSITION", codes["bad_short_tr"])
        assertEquals("INVALID_SPEED", codes["bad_speed"])
    }

    @Test
    fun `04_unsupported_auto_highlight_detection_never_invents_timestamps`() {
        val state = sampleTimeline()
        val plan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = "ভিডিওর সবচেয়ে ভালো অংশগুলো দিয়ে একটি হাইলাইট তৈরি করো।",
            state = state,
            mode = SmartEditMode.QUICK,
            socialTarget = SocialEditTarget.GENERAL
        )
        assertFalse(plan.mediaAnalysisAvailable)
        assertTrue(plan.unsupportedOperations.isNotEmpty())
        val unsupported = plan.actions.firstOrNull { !it.supported }
        assertNotNull(unsupported)
        assertEquals(AiEditOperationType.UNSUPPORTED, unsupported?.operation)
        assertNull(unsupported?.startTimeMs)
        assertNull(unsupported?.endTimeMs)
    }

    @Test
    fun `05_manual_timestamp_validation_enforces_valid_bounds`() {
        val state = sampleTimeline()
        val validRange = ProposedEditAction(
            actionId = "range_ok",
            category = AiActionCategory.VIDEO,
            operation = AiEditOperationType.SPLIT,
            title = "Split at 3s..7s",
            description = "Manual range",
            targetClipId = "v_clip_1",
            startTimeMs = 3000L,
            endTimeMs = 7000L
        )
        val invertedRange = validRange.copy(actionId = "range_inv", startTimeMs = 7000L, endTimeMs = 3000L)
        val negativeStart = validRange.copy(actionId = "range_neg", startTimeMs = -500L, endTimeMs = 2000L)

        val report = AiTimelinePlanValidator.validatePlan(
            EditingPlan(
                planId = "p_ts",
                projectId = state.projectId,
                userId = state.userId,
                instruction = "Split manually",
                editingGoal = "TS validation",
                projectSummary = "Summary",
                actions = listOf(validRange, invertedRange, negativeStart)
            ),
            state,
            sttAvailable = false
        )
        assertEquals(listOf("range_ok"), report.validActionIds)
        assertTrue(report.invalidActions.any { it.actionId == "range_inv" && it.code == "INVALID_TIME_RANGE" })
        assertTrue(report.invalidActions.any { it.actionId == "range_neg" && it.code == "INVALID_START_TIME" })
    }

    @Test
    fun `06_user_approval_required_before_modifying_timeline`() = runTest {
        val initial = sampleTimeline()
        val plan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = "Make it 9:16 vertical and add a welcome title and cinema preset.",
            state = initial,
            mode = SmartEditMode.CINEMATIC,
            socialTarget = SocialEditTarget.YOUTUBE_SHORTS
        )
        val outcome = AiTimelineActionExecutor.executeApprovedPlan(
            initialState = initial,
            plan = plan,
            approved = false,
            selectedActionIds = plan.actions.map { it.actionId }.toSet()
        )
        assertEquals(initial, outcome.resultState)
        assertTrue(outcome.report.appliedActionIds.isEmpty())
        assertEquals(plan.actions.size, outcome.report.skippedActionIds.size)
        assertTrue(outcome.report.actionResults.all { it.status == ActionExecutionStatus.SKIPPED })
    }

    @Test
    fun `07_apply_selected_actions_only_executes_checked_items`() = runTest {
        val initial = sampleTimeline()
        val a1 = ProposedEditAction(
            actionId = "act_resize",
            category = AiActionCategory.VIDEO,
            operation = AiEditOperationType.RESIZE,
            title = "Set 9:16",
            description = "Vertical layout",
            parameters = mapOf("aspectRatio" to "9:16")
        )
        val a2 = ProposedEditAction(
            actionId = "act_title",
            category = AiActionCategory.TEXT,
            operation = AiEditOperationType.ADD_TITLE,
            title = "Add Title",
            description = "Title at start",
            startTimeMs = 0L,
            endTimeMs = 3000L,
            parameters = mapOf("text" to "Selected Only")
        )
        val plan = EditingPlan(
            planId = "plan_sel",
            projectId = initial.projectId,
            userId = initial.userId,
            instruction = "Selective apply",
            editingGoal = "Apply only selected",
            projectSummary = "Summary",
            actions = listOf(a1, a2)
        )
        val outcome = AiTimelineActionExecutor.executeApprovedPlan(
            initialState = initial,
            plan = plan,
            approved = true,
            selectedActionIds = setOf("act_title")
        )
        assertEquals(listOf("act_title"), outcome.report.appliedActionIds)
        assertEquals(listOf("act_resize"), outcome.report.skippedActionIds)
        assertEquals("16:9", outcome.resultState.aspectRatio)
        assertTrue(
            outcome.resultState.clips.any {
                (it.clipType == TimelineClipType.TITLE || it.clipType == TimelineClipType.TEXT) &&
                    it.textSpec?.content == "Selected Only"
            }
        )
    }

    @Test
    fun `08_full_timeline_audio_subtitle_and_effects_integration`() = runTest {
        val initial = sampleTimeline()
        val actions = listOf(
            ProposedEditAction(
                actionId = "s_speed",
                category = AiActionCategory.VIDEO,
                operation = AiEditOperationType.CHANGE_SPEED,
                title = "Speed 1.2x",
                description = "Faster",
                targetClipId = "v_clip_1",
                parameters = mapOf("speed" to "1.2")
            ),
            ProposedEditAction(
                actionId = "s_music",
                category = AiActionCategory.AUDIO,
                operation = AiEditOperationType.ADD_MUSIC,
                title = "Add Music",
                description = "CC0 Music",
                parameters = mapOf("musicItemId" to "lib_lofi_rain", "volume" to "0.3")
            ),
            ProposedEditAction(
                actionId = "s_duck",
                category = AiActionCategory.AUDIO,
                operation = AiEditOperationType.DUCK_MUSIC,
                title = "Duck Music",
                description = "Ducking",
                parameters = mapOf("enabled" to "true", "targetMusicLevel" to "0.22")
            ),
            ProposedEditAction(
                actionId = "s_sub_add",
                category = AiActionCategory.SUBTITLES,
                operation = AiEditOperationType.USE_EXISTING_SUBTITLES,
                title = "Add Starter Subtitle",
                description = "Subtitle",
                startTimeMs = 0L,
                endTimeMs = 3000L,
                parameters = mapOf("text" to "নমস্কার বন্ধুরা")
            ),
            ProposedEditAction(
                actionId = "s_sub_style",
                category = AiActionCategory.SUBTITLES,
                operation = AiEditOperationType.APPLY_SUBTITLE_STYLE,
                title = "Bold Subtitle Style",
                description = "Style",
                parameters = mapOf("styleId" to "bold", "fontSizeSp" to "28", "position" to "bottom")
            ),
            ProposedEditAction(
                actionId = "s_preset",
                category = AiActionCategory.VISUAL_EFFECTS,
                operation = AiEditOperationType.APPLY_PRESET,
                title = "Cinema Preset",
                description = "Preset",
                targetClipId = "v_clip_1",
                parameters = mapOf("presetId" to "preset_cinema_gold")
            ),
            ProposedEditAction(
                actionId = "s_tr",
                category = AiActionCategory.TRANSITIONS,
                operation = AiEditOperationType.APPLY_TRANSITION,
                title = "Smooth Transition",
                description = "Dissolve",
                targetClipId = "v_clip_1",
                durationMs = 550L,
                parameters = mapOf("transitionType" to "dissolve", "applyAll" to "true")
            ),
            ProposedEditAction(
                actionId = "s_anim",
                category = AiActionCategory.ANIMATION,
                operation = AiEditOperationType.APPLY_ANIMATION,
                title = "Zoom In",
                description = "Anim",
                targetClipId = "v_clip_1",
                durationMs = 550L,
                parameters = mapOf("animationStyle" to "zoom_in")
            )
        )
        val plan = EditingPlan(
            planId = "plan_full_int",
            projectId = initial.projectId,
            userId = initial.userId,
            instruction = "Full integration",
            editingGoal = "Verify cross-studio state edits",
            projectSummary = "Summary",
            actions = actions
        )

        val outcome = AiTimelineActionExecutor.executeApprovedPlan(
            initialState = initial,
            plan = plan,
            approved = true,
            selectedActionIds = actions.map { it.actionId }.toSet(),
            musicResolver = { id -> "file:///synthetic/$id.wav" to 12_000L }
        )

        assertEquals(actions.size, outcome.report.appliedActionIds.size)
        val after = outcome.resultState
        val clip1 = after.clips.first { it.clipId == "v_clip_1" }
        assertEquals(1.2f, clip1.speed, 0.01f)
        assertNotNull(clip1.colorFilter)
        assertNotNull(clip1.transition)
        assertTrue(clip1.animations.isNotEmpty())
        assertTrue(after.clips.any { it.clipType == TimelineClipType.AUDIO })
        assertEquals(0.22f, after.globalDucking.targetMusicLevel, 0.01f)
        assertTrue(after.globalDucking.enabled)
        val sub = after.clips.firstOrNull { it.clipType == TimelineClipType.SUBTITLE }
        assertNotNull(sub)
        assertEquals(28f, sub!!.textSpec!!.fontSizeSp, 0.1f)
    }

    @Test
    fun `09_and_10_undo_and_redo_compatible_with_timeline_history`() = runTest {
        val before = sampleTimeline()
        val plan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = "Add opening title and apply Cinema Gold color look",
            state = before,
            mode = SmartEditMode.CINEMATIC,
            socialTarget = SocialEditTarget.GENERAL
        )
        val outcome = AiTimelineActionExecutor.executeApprovedPlan(
            initialState = before,
            plan = plan,
            approved = true,
            selectedActionIds = plan.actions.map { it.actionId }.toSet()
        )
        val history = TimelineHistoryManager()
        history.record(
            operationType = TimelineOperationType.EFFECT_CHANGED,
            description = "AI Edit",
            beforeState = before,
            afterState = outcome.resultState
        )
        assertTrue(history.canUndo)
        val undone = history.undo(outcome.resultState)
        assertEquals(before, undone)
        assertTrue(history.canRedo)
        val redone = history.redo(undone!!)
        assertEquals(outcome.resultState, redone)
    }

    @Test
    fun `11_checkpoint_restoration_and_cancellation_rollback`() = runTest {
        val initial = sampleTimeline()
        var steps = 0
        val actions = listOf(
            ProposedEditAction(
                actionId = "c1",
                category = AiActionCategory.VIDEO,
                operation = AiEditOperationType.RESIZE,
                title = "Vertical",
                description = "Resize",
                parameters = mapOf("aspectRatio" to "9:16")
            ),
            ProposedEditAction(
                actionId = "c2",
                category = AiActionCategory.TEXT,
                operation = AiEditOperationType.ADD_TITLE,
                title = "Title",
                description = "Title",
                parameters = mapOf("text" to "Temp")
            )
        )
        val plan = EditingPlan(
            planId = "plan_cancel",
            projectId = initial.projectId,
            userId = initial.userId,
            instruction = "Cancel mid-way",
            editingGoal = "Test rollback",
            projectSummary = "Summary",
            actions = actions
        )
        val outcome = AiTimelineActionExecutor.executeApprovedPlan(
            initialState = initial,
            plan = plan,
            approved = true,
            selectedActionIds = setOf("c1", "c2"),
            onStepProgress = { idx, _, _ -> steps = idx },
            isCancelled = { steps >= 1 }
        )
        assertTrue(outcome.report.rolledBack)
        assertEquals(initial, outcome.resultState)
        val decodedCheckpoint = TimelineStateCodec.decode(outcome.report.checkpoint.timelineStateJson)
        assertEquals(initial.clips.size, decodedCheckpoint?.clips?.size)
        assertEquals(initial.aspectRatio, decodedCheckpoint?.aspectRatio)
    }

    @Test
    fun `12_error_handling_reports_failed_missing_target_cleanly`() = runTest {
        val initial = sampleTimeline()
        val missingAction = ProposedEditAction(
            actionId = "fail_missing",
            category = AiActionCategory.VIDEO,
            operation = AiEditOperationType.TRIM,
            title = "Trim non-existent clip",
            description = "Fail safely",
            targetClipId = "does_not_exist",
            startTimeMs = 0L,
            endTimeMs = 2000L
        )
        val outcome = AiTimelineActionExecutor.executeApprovedPlan(
            initialState = initial,
            plan = EditingPlan(
                planId = "p_err",
                projectId = initial.projectId,
                userId = initial.userId,
                instruction = "Trim missing",
                editingGoal = "Error handling",
                projectSummary = "Summary",
                actions = listOf(missingAction)
            ),
            approved = true,
            selectedActionIds = setOf("fail_missing")
        )
        assertEquals(listOf("fail_missing"), outcome.report.failedActionIds)
        assertEquals(ActionExecutionStatus.FAILED, outcome.report.actionResults.single().status)
        assertEquals(initial, outcome.resultState)
    }

    @Test
    fun `13_agriculture_mode_generates_only_structural_placeholders_never_crop_advice`() {
        val state = sampleTimeline()
        val plan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
            instruction = "ধান চাষের সমস্যা ও সমাধান নিয়ে একটি কৃষি ভিডিও সাজাও।",
            state = state,
            mode = SmartEditMode.AGRICULTURE,
            socialTarget = SocialEditTarget.YOUTUBE
        )
        assertEquals(SmartEditMode.AGRICULTURE, plan.mode)
        assertTrue(plan.proposedTitles.isNotEmpty())
        assertTrue(plan.warnings.any { it.contains("কৃষি মোড") || it.contains("Agriculture Mode") })
        val allText = (plan.proposedTitles + plan.actions.map { it.title + " " + it.description }).joinToString(" ").lowercase()
        assertFalse(allText.contains("pesticide"))
        assertFalse(allText.contains("spray"))
        assertFalse(allText.contains("fungicide"))
        assertFalse(allText.contains("কীটনাশক"))
        assertTrue(plan.actions.filter { it.category == AiActionCategory.TEXT }.all { it.requiresUserInput })
    }

    @Test
    fun `14_user_scoping_and_repository_isolation_per_uid`() = runTest {
        val tempDir = Files.createTempDirectory("ai_hist_9h_test").toFile()
        try {
            val repo = AiEditHistoryRepository { tempDir }
            val basePlan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
                instruction = "Quick edit",
                state = sampleTimeline("user_alpha"),
                mode = SmartEditMode.QUICK,
                socialTarget = SocialEditTarget.GENERAL
            )
            repo.upsertEntry(
                "user_alpha",
                AiEditHistoryEntry(
                    historyId = "hist_alpha_1",
                    userId = "user_alpha",
                    projectId = "proj_ai_9h",
                    projectTitle = "Alpha Video",
                    instruction = "Alpha prompt",
                    mode = SmartEditMode.QUICK,
                    plan = basePlan,
                    approvalStatus = AiEditApprovalStatus.APPLIED
                )
            )
            repo.upsertEntry(
                "user_beta",
                AiEditHistoryEntry(
                    historyId = "hist_beta_1",
                    userId = "user_beta",
                    projectId = "proj_beta",
                    projectTitle = "Beta Video",
                    instruction = "Beta prompt",
                    mode = SmartEditMode.QUICK,
                    plan = basePlan.copy(userId = "user_beta"),
                    approvalStatus = AiEditApprovalStatus.APPLIED
                )
            )

            val alphaSnap = repo.loadSnapshot("user_alpha")
            val betaSnap = repo.loadSnapshot("user_beta")
            assertTrue(alphaSnap.entries.all { it.userId == "user_alpha" })
            assertTrue(alphaSnap.entries.none { it.historyId == "hist_beta_1" })
            assertTrue(betaSnap.entries.all { it.userId == "user_beta" })
            assertTrue(betaSnap.entries.none { it.historyId == "hist_alpha_1" })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `15_eight_language_localization_and_all_nine_routes_registered`() {
        val expectedRoutes = listOf(
            VideoStudioRoutes.AI_VIDEO_ASSISTANT,
            VideoStudioRoutes.AI_EDIT_PROMPT_INPUT,
            VideoStudioRoutes.AI_EDIT_PLAN,
            VideoStudioRoutes.AI_EDIT_PLAN_PREVIEW,
            VideoStudioRoutes.AI_EDIT_APPROVE_CHANGES,
            VideoStudioRoutes.AI_EDIT_APPLYING_CHANGES,
            VideoStudioRoutes.AI_EDIT_RESULTS,
            VideoStudioRoutes.AI_EDIT_HISTORY,
            VideoStudioRoutes.AI_EDIT_ERROR
        )
        expectedRoutes.forEach { r ->
            assertTrue("Missing route $r", VideoStudioRoutes.allRoutes.contains(r))
        }

        val languages = listOf("en", "bn", "hi", "ar", "ur", "fa", "es", "fr")
        val titles = languages.map { code ->
            val s = localizedAiAssistantStrings(code)
            assertTrue(s.homeTitle.isNotBlank())
            assertTrue(s.promptInputTitle.isNotBlank())
            assertTrue(s.planTitle.isNotBlank())
            assertTrue(s.approveChangesTitle.isNotBlank())
            assertTrue(s.historyTitle.isNotBlank())
            assertTrue(s.mediaNoticeBody.isNotBlank())
            s.homeTitle
        }.toSet()
        assertEquals(8, titles.size)
    }
}
