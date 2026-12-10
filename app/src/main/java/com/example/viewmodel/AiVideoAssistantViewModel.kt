package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ProceduralAudioSynthesizer
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.VideoEditApiFactory
import com.example.network.VideoEditApiService
import com.example.network.VideoEditApplyApiRequest
import com.example.network.VideoEditCapabilitiesApiResponse
import com.example.network.VideoEditFailedActionDto
import com.example.network.VideoEditPlanApiRequest
import com.example.service.AIConfigurationService
import com.example.video.aiassistant.AiEditApplyReport
import com.example.video.aiassistant.AiEditApprovalStatus
import com.example.video.aiassistant.AiEditConversationTurn
import com.example.video.aiassistant.AiEditHistoryEntry
import com.example.video.aiassistant.AiEditHistoryRepository
import com.example.video.aiassistant.AiEditHistoryStorageSnapshot
import com.example.video.aiassistant.AiEditOperationType
import com.example.video.aiassistant.AiEditTaskPhase
import com.example.video.aiassistant.AiNaturalLanguageInterpreter
import com.example.video.aiassistant.AiTimelineActionExecutor
import com.example.video.aiassistant.AiTimelinePlanValidator
import com.example.video.aiassistant.EditingPlan
import com.example.video.aiassistant.PlanValidationReport
import com.example.video.aiassistant.SmartEditMode
import com.example.video.aiassistant.SocialEditTarget
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineStateCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

class AiVideoAssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val videoEditApi: VideoEditApiService? by lazy {
        VideoEditApiFactory.create(configService.currentConfig, authProvider)
    }
    private val historyRepo = AiEditHistoryRepository(application)

    private var timelineVm: TimelineEditorViewModel? = null
    private var audioVm: AudioStudioViewModel? = null
    private var subtitleVm: SubtitleEditorViewModel? = null

    private val _activeUserId = MutableStateFlow("")
    val activeUserId: StateFlow<String> = _activeUserId.asStateFlow()

    private val _capabilities = MutableStateFlow<VideoEditCapabilitiesApiResponse?>(null)
    val capabilities: StateFlow<VideoEditCapabilitiesApiResponse?> = _capabilities.asStateFlow()

    private val _promptText = MutableStateFlow("")
    val promptText: StateFlow<String> = _promptText.asStateFlow()

    private val _selectedMode = MutableStateFlow(SmartEditMode.QUICK)
    val selectedMode: StateFlow<SmartEditMode> = _selectedMode.asStateFlow()

    private val _selectedSocialTarget = MutableStateFlow(SocialEditTarget.YOUTUBE_SHORTS)
    val selectedSocialTarget: StateFlow<SocialEditTarget> = _selectedSocialTarget.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _manualStartSecText = MutableStateFlow("")
    val manualStartSecText: StateFlow<String> = _manualStartSecText.asStateFlow()

    private val _manualEndSecText = MutableStateFlow("")
    val manualEndSecText: StateFlow<String> = _manualEndSecText.asStateFlow()

    private val _conversationTurns = MutableStateFlow<List<AiEditConversationTurn>>(emptyList())
    val conversationTurns: StateFlow<List<AiEditConversationTurn>> = _conversationTurns.asStateFlow()

    private val _currentPlan = MutableStateFlow<EditingPlan?>(null)
    val currentPlan: StateFlow<EditingPlan?> = _currentPlan.asStateFlow()

    private val _validationReport = MutableStateFlow<PlanValidationReport?>(null)
    val validationReport: StateFlow<PlanValidationReport?> = _validationReport.asStateFlow()

    private val _selectedActionIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedActionIds: StateFlow<Set<String>> = _selectedActionIds.asStateFlow()

    private val _userInputOverrides = MutableStateFlow<Map<String, String>>(emptyMap())
    val userInputOverrides: StateFlow<Map<String, String>> = _userInputOverrides.asStateFlow()

    private val _taskPhase = MutableStateFlow(AiEditTaskPhase.IDLE)
    val taskPhase: StateFlow<AiEditTaskPhase> = _taskPhase.asStateFlow()

    private val _progressCompleted = MutableStateFlow(0)
    val progressCompleted: StateFlow<Int> = _progressCompleted.asStateFlow()

    private val _progressTotal = MutableStateFlow(0)
    val progressTotal: StateFlow<Int> = _progressTotal.asStateFlow()

    private val _progressLabel = MutableStateFlow("")
    val progressLabel: StateFlow<String> = _progressLabel.asStateFlow()

    private val _lastApplyReport = MutableStateFlow<AiEditApplyReport?>(null)
    val lastApplyReport: StateFlow<AiEditApplyReport?> = _lastApplyReport.asStateFlow()

    private val _historySnapshot = MutableStateFlow(AiEditHistoryStorageSnapshot())
    val historySnapshot: StateFlow<AiEditHistoryStorageSnapshot> = _historySnapshot.asStateFlow()

    private val _lastErrorTitle = MutableStateFlow("")
    val lastErrorTitle: StateFlow<String> = _lastErrorTitle.asStateFlow()

    private val _lastErrorMessage = MutableStateFlow("")
    val lastErrorMessage: StateFlow<String> = _lastErrorMessage.asStateFlow()

    private val _isProviderUnavailableError = MutableStateFlow(false)
    val isProviderUnavailableError: StateFlow<Boolean> = _isProviderUnavailableError.asStateFlow()

    private val _responseLanguage = MutableStateFlow("auto")

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private var activeTaskJob: Job? = null
    private var activeBackendJobId: String? = null

    val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured

    fun bindBridges(
        timelineEditorViewModel: TimelineEditorViewModel,
        audioStudioViewModel: AudioStudioViewModel,
        subtitleEditorViewModel: SubtitleEditorViewModel
    ) {
        timelineVm = timelineEditorViewModel
        audioVm = audioStudioViewModel
        subtitleVm = subtitleEditorViewModel
    }

    fun updatePreferredResponseLanguage(langCode: String) {
        _responseLanguage.value = langCode.ifBlank { "auto" }
    }

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank() || _activeUserId.value == uid) return
        _activeUserId.value = uid
        viewModelScope.launch {
            _historySnapshot.value = historyRepo.loadSnapshot(uid)
            refreshCapabilities()
        }
    }

    fun onUserSignedOut() {
        cancelCurrentTask()
        _activeUserId.value = ""
        _capabilities.value = null
        _promptText.value = ""
        _conversationTurns.value = emptyList()
        _currentPlan.value = null
        _validationReport.value = null
        _selectedActionIds.value = emptySet()
        _userInputOverrides.value = emptyMap()
        _lastApplyReport.value = null
        _historySnapshot.value = AiEditHistoryStorageSnapshot()
        _taskPhase.value = AiEditTaskPhase.IDLE
    }

    fun refreshCapabilities() {
        val api = videoEditApi ?: run {
            _capabilities.value = null
            return
        }
        viewModelScope.launch {
            runCatching { api.getCapabilities() }
                .onSuccess { res ->
                    if (res.isSuccessful) {
                        _capabilities.value = res.body()
                    }
                }
        }
    }

    fun updatePrompt(text: String) {
        _promptText.value = text
    }

    fun appendVoiceTranscript(spoken: String) {
        if (spoken.isBlank()) return
        val existing = _promptText.value
        _promptText.value = if (existing.isBlank()) spoken.trim() else "$existing ${spoken.trim()}"
    }

    fun selectMode(mode: SmartEditMode) {
        _selectedMode.value = mode
    }

    fun selectSocialTarget(target: SocialEditTarget) {
        _selectedSocialTarget.value = target
    }

    fun selectManualClip(clipId: String?) {
        _selectedClipId.value = clipId
    }

    fun updateManualRange(startSecText: String, endSecText: String) {
        _manualStartSecText.value = startSecText
        _manualEndSecText.value = endSecText
    }

    fun clearConversation() {
        _conversationTurns.value = emptyList()
        _promptText.value = ""
        _currentPlan.value = null
        _validationReport.value = null
        _selectedActionIds.value = emptySet()
        _userInputOverrides.value = emptyMap()
        _lastErrorTitle.value = ""
        _lastErrorMessage.value = ""
    }

    fun generateEditingPlan(
        projectId: String? = null,
        preferDemoLocal: Boolean = false,
        onPlanReady: () -> Unit,
        onError: () -> Unit
    ) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in to use the AI Video Editing Assistant.")
            return
        }
        val cleanPrompt = _promptText.value.trim()
        if (cleanPrompt.isBlank()) {
            _events.tryEmit("Please enter an editing instruction or choose a suggested prompt.")
            return
        }
        val manualStartMs = _manualStartSecText.value.trim().toDoubleOrNull()?.times(1000)?.toLong()
        val manualEndMs = _manualEndSecText.value.trim().toDoubleOrNull()?.times(1000)?.toLong()
        if (manualStartMs != null && manualEndMs != null && manualEndMs <= manualStartMs) {
            _events.tryEmit("End time (sec) must be greater than Start time (sec).")
            return
        }

        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            try {
                _taskPhase.value = AiEditTaskPhase.INTERPRETING
                _lastErrorTitle.value = ""
                _lastErrorMessage.value = ""
                _isProviderUnavailableError.value = false

                _conversationTurns.value = _conversationTurns.value + AiEditConversationTurn(
                    turnId = "u_${UUID.randomUUID().toString().take(8)}",
                    isUser = true,
                    text = cleanPrompt
                )

                val state = timelineVm?.ensureProjectLoadedForAssistant(projectId)
                    ?: run {
                        _taskPhase.value = AiEditTaskPhase.FAILED
                        _lastErrorTitle.value = "Project Unavailable"
                        _lastErrorMessage.value = "Could not load an active video project timeline."
                        onError()
                        return@launch
                    }

                val sttAvailable = subtitleVm?.hasConfiguredSttProvider?.value ?: false
                val api = videoEditApi
                val canCallBackend = !preferDemoLocal && api != null && (_capabilities.value?.aiPlanningAvailable != false)

                var generatedPlan: EditingPlan? = null
                var remoteFailureMsg: String? = null
                var providerMissing = false

                if (canCallBackend && api != null) {
                    val contextDto = AiNaturalLanguageInterpreter.buildProjectContextDto(state, sttAvailable)
                    val req = VideoEditPlanApiRequest(
                        projectId = state.projectId,
                        instruction = cleanPrompt,
                        mode = _selectedMode.value.wireId,
                        socialTarget = _selectedSocialTarget.value.wireId,
                        responseLanguage = _responseLanguage.value,
                        provider = "auto",
                        selectedClipId = _selectedClipId.value,
                        manualStartMs = manualStartMs,
                        manualEndMs = manualEndMs,
                        projectContext = contextDto
                    )
                    val res = runCatching { api.generatePlan(req) }.getOrElse { err ->
                        remoteFailureMsg = err.message ?: "Unable to connect to AI backend."
                        null
                    }
                    if (res != null) {
                        if (res.isSuccessful && res.body() != null) {
                            val body = res.body()!!
                            activeBackendJobId = body.job.jobId
                            generatedPlan = AiNaturalLanguageInterpreter.fromBackendDto(body.plan)
                        } else {
                            val rawErr = res.errorBody()?.string().orEmpty()
                            val errObj = runCatching { JSONObject(rawErr).optJSONObject("error") }.getOrNull()
                            val code = errObj?.optString("code").orEmpty()
                            val msg = errObj?.optString("message").orEmpty().ifBlank { "HTTP ${res.code()}" }
                            providerMissing = code == "PROVIDER_NOT_CONFIGURED" || res.code() == 503
                            remoteFailureMsg = msg
                        }
                    }
                }

                // If backend is unconfigured/demo-requested, fall back cleanly & transparently to Local Rule-Based Planner
                if (generatedPlan == null) {
                    if (!preferDemoLocal && remoteFailureMsg != null && isBackendConfigured) {
                        _taskPhase.value = AiEditTaskPhase.FAILED
                        _isProviderUnavailableError.value = providerMissing
                        _lastErrorTitle.value = if (providerMissing) "AI Provider Not Configured" else "AI Planning Error"
                        _lastErrorMessage.value = remoteFailureMsg!!
                        _conversationTurns.value = _conversationTurns.value + AiEditConversationTurn(
                            turnId = "err_${UUID.randomUUID().toString().take(8)}",
                            isUser = false,
                            text = remoteFailureMsg!!,
                            isError = true
                        )
                        onError()
                        return@launch
                    }

                    generatedPlan = AiNaturalLanguageInterpreter.generateLocalRuleBasedPlan(
                        instruction = cleanPrompt,
                        state = state,
                        mode = _selectedMode.value,
                        socialTarget = _selectedSocialTarget.value,
                        selectedClipId = _selectedClipId.value,
                        manualStartMs = manualStartMs,
                        manualEndMs = manualEndMs,
                        sttAvailable = sttAvailable,
                        responseLanguage = _responseLanguage.value,
                        isDemoFallback = true
                    )
                }

                _taskPhase.value = AiEditTaskPhase.VALIDATING
                val validated = AiTimelinePlanValidator.validatePlan(generatedPlan, state, sttAvailable)

                _currentPlan.value = generatedPlan
                _validationReport.value = validated
                _selectedActionIds.value = validated.validActionIds.toSet()
                _userInputOverrides.value = emptyMap()
                _taskPhase.value = AiEditTaskPhase.AWAITING_APPROVAL

                _conversationTurns.value = _conversationTurns.value + AiEditConversationTurn(
                    turnId = "ai_${UUID.randomUUID().toString().take(8)}",
                    isUser = false,
                    text = generatedPlan.editingGoal,
                    planId = generatedPlan.planId
                )

                // Save pending plan entry to user history
                val pendingEntry = AiEditHistoryEntry(
                    historyId = "hist_${UUID.randomUUID().toString().take(12)}",
                    userId = uid,
                    projectId = state.projectId,
                    projectTitle = state.projectTitle,
                    instruction = cleanPrompt,
                    mode = _selectedMode.value,
                    plan = generatedPlan,
                    approvalStatus = AiEditApprovalStatus.PENDING
                )
                _historySnapshot.value = historyRepo.upsertEntry(uid, pendingEntry)
                onPlanReady()
            } catch (_: CancellationException) {
                _taskPhase.value = AiEditTaskPhase.CANCELLED
            } catch (err: Exception) {
                _taskPhase.value = AiEditTaskPhase.FAILED
                _lastErrorTitle.value = "Planning Failed"
                _lastErrorMessage.value = err.message ?: "Unexpected error while planning edits."
                onError()
            }
        }
    }

    fun toggleActionSelected(actionId: String) {
        val report = _validationReport.value
        val validSet = report?.validActionIds?.toSet()
        if (validSet != null && actionId !in validSet) {
            _events.tryEmit("Unsupported or invalid actions cannot be applied.")
            return
        }
        val cur = _selectedActionIds.value
        _selectedActionIds.value = if (actionId in cur) cur - actionId else cur + actionId
    }

    fun selectAllValidActions() {
        val valid = _validationReport.value?.validActionIds?.toSet() ?: emptySet()
        _selectedActionIds.value = valid
    }

    fun clearSelectedActions() {
        _selectedActionIds.value = emptySet()
    }

    fun updateUserInputOverride(actionId: String, text: String) {
        _userInputOverrides.value = _userInputOverrides.value + (actionId to text)
        val plan = _currentPlan.value ?: return
        val updatedActions = plan.actions.map { act ->
            if (act.actionId == actionId && text.isNotBlank()) {
                act.copy(
                    parameters = act.parameters + ("text" to text.trim()),
                    requiresUserInput = false
                )
            } else {
                act
            }
        }
        val nextPlan = plan.copy(actions = updatedActions)
        _currentPlan.value = nextPlan
        timelineVm?.timelineState?.value?.let { st ->
            _validationReport.value = AiTimelinePlanValidator.validatePlan(
                nextPlan,
                st,
                subtitleVm?.hasConfiguredSttProvider?.value ?: false
            )
        }
    }

    fun updatePlanTargetAspectRatio(ratio: String) {
        val plan = _currentPlan.value ?: return
        val nextActions = plan.actions.map { act ->
            if (act.operation == AiEditOperationType.RESIZE && act.parameters.containsKey("aspectRatio")) {
                act.copy(
                    title = "Set project canvas to $ratio",
                    parameters = act.parameters + ("aspectRatio" to ratio)
                )
            } else act
        }
        _currentPlan.value = plan.copy(targetAspectRatio = ratio, actions = nextActions)
    }

    fun revalidateCurrentPlan() {
        val plan = _currentPlan.value ?: return
        val state = timelineVm?.timelineState?.value ?: return
        val stt = subtitleVm?.hasConfiguredSttProvider?.value ?: false
        val report = AiTimelinePlanValidator.validatePlan(plan, state, stt)
        _validationReport.value = report
        _selectedActionIds.value = _selectedActionIds.value.intersect(report.validActionIds.toSet())
    }

    fun approveAndApplySelected(
        onApplyingStarted: () -> Unit,
        onCompleted: () -> Unit,
        onError: () -> Unit
    ) {
        val uid = _activeUserId.value
        val plan = _currentPlan.value ?: return
        val tlVm = timelineVm ?: return
        val currentTimeline = tlVm.timelineState.value ?: return
        val selected = _selectedActionIds.value

        if (uid.isBlank()) {
            _events.tryEmit("Please sign in first.")
            return
        }
        if (currentTimeline.userId.isNotBlank() && currentTimeline.userId != uid) {
            _events.tryEmit("Permission denied: project belongs to another user.")
            return
        }
        if (selected.isEmpty()) {
            _events.tryEmit("Select at least one approved edit action to apply.")
            return
        }

        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            onApplyingStarted()
            try {
                _taskPhase.value = AiEditTaskPhase.CREATING_CHECKPOINT
                _progressCompleted.value = 0
                _progressTotal.value = selected.size
                _progressLabel.value = "Creating safety checkpoint..."

                val sttAvailable = subtitleVm?.hasConfiguredSttProvider?.value ?: false
                _taskPhase.value = AiEditTaskPhase.APPLYING

                val outcome = AiTimelineActionExecutor.executeApprovedPlan(
                    initialState = currentTimeline,
                    plan = plan,
                    approved = true,
                    selectedActionIds = selected,
                    userInputOverrides = _userInputOverrides.value,
                    sttAvailable = sttAvailable,
                    musicResolver = { musicId ->
                        val catItem = ProceduralAudioSynthesizer.buildDefaultCatalogSpecs()
                            .firstOrNull { it.itemId == musicId }
                            ?: ProceduralAudioSynthesizer.buildDefaultCatalogSpecs().firstOrNull { !it.isSfx }
                        catItem?.let { item ->
                            val ready = audioVm?.ensurePlayableCatalogItem(item)
                            if (ready != null && ready.sourceUri.isNotBlank()) {
                                ready.sourceUri to ready.durationMs
                            } else {
                                val file = ProceduralAudioSynthesizer.ensureMaterialized(getApplication(), item)
                                file.absolutePath to item.durationMs
                            }
                        }
                    },
                    onStepProgress = { done, tot, label ->
                        _progressCompleted.value = done
                        _progressTotal.value = tot
                        _progressLabel.value = label
                    },
                    isCancelled = { _taskPhase.value == AiEditTaskPhase.CANCELLED }
                )

                val report = outcome.report
                _lastApplyReport.value = report

                if (!report.rolledBack && report.appliedActionIds.isNotEmpty()) {
                    tlVm.applyAiTimelineState(
                        newState = outcome.resultState,
                        description = "AI Edit: ${plan.editingGoal.take(48)}"
                    )
                }

                val status = when {
                    report.rolledBack -> AiEditApprovalStatus.ROLLED_BACK
                    report.appliedActionIds.isNotEmpty() && report.failedActionIds.isNotEmpty() ->
                        AiEditApprovalStatus.PARTIALLY_APPROVED
                    report.appliedActionIds.isNotEmpty() -> AiEditApprovalStatus.APPLIED
                    else -> AiEditApprovalStatus.FAILED
                }

                val failMap = report.actionResults
                    .filter { it.actionId in report.failedActionIds }
                    .associate { it.actionId to it.detail }

                val entry = AiEditHistoryEntry(
                    historyId = report.historyId,
                    userId = uid,
                    projectId = currentTimeline.projectId,
                    projectTitle = currentTimeline.projectTitle,
                    instruction = plan.instruction,
                    mode = plan.mode,
                    plan = plan,
                    approvalStatus = status,
                    appliedActionIds = report.appliedActionIds,
                    failedActionMessages = failMap,
                    checkpointBefore = report.checkpoint,
                    checkpointAfterJson = TimelineStateCodec.encode(outcome.resultState),
                    undoAvailable = report.appliedActionIds.isNotEmpty() && !report.rolledBack,
                    isUndone = false
                )
                _historySnapshot.value = historyRepo.upsertEntry(uid, entry)

                // Best-effort sync to backend /apply log (non-blocking if offline)
                videoEditApi?.let { api ->
                    runCatching {
                        api.applyPlan(
                            VideoEditApplyApiRequest(
                                projectId = currentTimeline.projectId,
                                plan = AiNaturalLanguageInterpreter.toBackendDto(plan),
                                approved = true,
                                selectedActionIds = selected.toList(),
                                appliedActionIds = report.appliedActionIds,
                                failedActions = failMap.map { (k, v) -> VideoEditFailedActionDto(k, v) },
                                projectContext = AiNaturalLanguageInterpreter.buildProjectContextDto(
                                    outcome.resultState,
                                    sttAvailable
                                )
                            )
                        )
                    }
                }

                _taskPhase.value = if (report.rolledBack) AiEditTaskPhase.FAILED else AiEditTaskPhase.COMPLETED
                onCompleted()
            } catch (_: CancellationException) {
                _taskPhase.value = AiEditTaskPhase.CANCELLED
            } catch (err: Exception) {
                _taskPhase.value = AiEditTaskPhase.FAILED
                _lastErrorTitle.value = "Execution Failed"
                _lastErrorMessage.value = err.message ?: "Failed while applying approved changes."
                onError()
            }
        }
    }

    fun cancelCurrentTask() {
        _taskPhase.value = AiEditTaskPhase.CANCELLED
        activeTaskJob?.cancel()
        val jobId = activeBackendJobId
        if (!jobId.isNullOrBlank()) {
            activeBackendJobId = null
            viewModelScope.launch {
                runCatching { videoEditApi?.cancelJob(jobId) }
            }
        }
    }

    fun undoLastAiEdit() {
        val tlVm = timelineVm ?: return
        if (!tlVm.canUndo.value) {
            _events.tryEmit("Nothing to undo.")
            return
        }
        tlVm.undo("Undid AI edit")
        val uid = _activeUserId.value
        val lastReport = _lastApplyReport.value
        if (uid.isNotBlank() && lastReport != null) {
            viewModelScope.launch {
                val entry = _historySnapshot.value.entries.firstOrNull { it.historyId == lastReport.historyId }
                if (entry != null) {
                    _historySnapshot.value = historyRepo.upsertEntry(uid, entry.copy(isUndone = true))
                }
            }
        }
    }

    fun redoLastAiEdit() {
        val tlVm = timelineVm ?: return
        if (!tlVm.canRedo.value) {
            _events.tryEmit("Nothing to redo.")
            return
        }
        tlVm.redo("Redid AI edit")
    }

    fun restoreCheckpointFromHistory(entry: AiEditHistoryEntry) {
        val tlVm = timelineVm ?: return
        val uid = _activeUserId.value
        if (entry.userId != uid) {
            _events.tryEmit("Permission denied.")
            return
        }
        val checkpoint = entry.checkpointBefore ?: run {
            _events.tryEmit("No pre-edit checkpoint stored for this entry.")
            return
        }
        val ok = tlVm.restoreAiCheckpointJson(checkpoint.timelineStateJson, "Restored checkpoint: ${checkpoint.label}")
        if (ok) {
            viewModelScope.launch {
                _historySnapshot.value = historyRepo.upsertEntry(
                    uid,
                    entry.copy(approvalStatus = AiEditApprovalStatus.ROLLED_BACK, isUndone = true)
                )
            }
            _events.tryEmit("Restored project to checkpoint before AI edit.")
        }
    }

    fun prepareReapplyFromHistory(entry: AiEditHistoryEntry, onReady: () -> Unit) {
        val uid = _activeUserId.value
        if (entry.userId != uid) {
            _events.tryEmit("Permission denied.")
            return
        }
        val state = timelineVm?.timelineState?.value
        val sttAvailable = subtitleVm?.hasConfiguredSttProvider?.value ?: false
        val plan = entry.plan.copy(planId = "plan_${UUID.randomUUID().toString().take(10)}")
        _promptText.value = entry.instruction
        _selectedMode.value = entry.mode
        _currentPlan.value = plan
        val report = state?.let { AiTimelinePlanValidator.validatePlan(plan, it, sttAvailable) }
        _validationReport.value = report
        _selectedActionIds.value = report?.validActionIds?.toSet() ?: emptySet()
        _taskPhase.value = AiEditTaskPhase.AWAITING_APPROVAL
        onReady()
    }

    fun deleteHistoryEntry(historyId: String) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            _historySnapshot.value = historyRepo.deleteEntry(uid, historyId)
            runCatching { videoEditApi?.deleteHistory(historyId) }
        }
    }

    fun compareVersionsSummary(entry: AiEditHistoryEntry): String {
        val beforeState = entry.checkpointBefore?.timelineStateJson?.let { TimelineStateCodec.decode(it) }
        val afterState = entry.checkpointAfterJson?.let { TimelineStateCodec.decode(it) }
        if (beforeState == null || afterState == null) {
            return "Checkpoint comparison unavailable for pending or unapplied plan."
        }
        return buildString {
            appendLine("Before: ${beforeState.clips.size} clips · ${beforeState.aspectRatio} · ${beforeState.totalDurationMs / 1000}s")
            appendLine("After:  ${afterState.clips.size} clips · ${afterState.aspectRatio} · ${afterState.totalDurationMs / 1000}s")
            appendLine("Applied steps: ${entry.appliedActionIds.size}")
        }
    }
}
