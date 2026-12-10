package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.example.ai.AIModelRegistry
import com.example.data.ModelsAndPlansData
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.AttachmentType
import com.example.model.AuthSessionState
import com.example.ui.components.AppHeader
import com.example.ui.components.AttachmentAction
import com.example.ui.components.AttachmentBottomSheet
import com.example.ui.components.ModelSelectorDialog
import com.example.ui.components.SidebarContent
import com.example.ui.screens.EmailVerificationBanner
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeChatScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.screens.audio.AIVoiceStudioScreen
import com.example.ui.screens.audio.AudioMixerScreen
import com.example.ui.screens.audio.AudioPickerScreen
import com.example.ui.screens.audio.AudioPreviewScreen
import com.example.ui.screens.audio.MusicLibraryScreen
import com.example.ui.screens.audio.MusicStudioScreen
import com.example.ui.screens.audio.SoundEffectsLibraryScreen
import com.example.ui.screens.audio.VoiceRecordingStudioScreen
import com.example.ui.screens.image.ImageStudioScreen
import com.example.ui.screens.subtitle.AutoCaptionScreen
import com.example.ui.screens.subtitle.SrtExportScreen
import com.example.ui.screens.subtitle.SrtImportScreen
import com.example.ui.screens.subtitle.SubtitleEditorScreen
import com.example.ui.screens.subtitle.SubtitleStudioHomeScreen
import com.example.ui.screens.subtitle.SubtitleStyleScreen
import com.example.ui.screens.subtitle.SubtitleTimelineScreen
import com.example.ui.screens.subtitle.SubtitleTranslationScreen
import com.example.ui.screens.video.ExportedVideoPlayerScreen
import com.example.ui.screens.video.GenerationHistoryScreen
import com.example.ui.screens.video.GenerationProgressScreen
import com.example.ui.screens.video.ImageToVideoScreen
import com.example.ui.screens.video.MyVideoProjectsScreen
import com.example.ui.screens.video.StoryboardScreen
import com.example.ui.screens.video.TextToVideoScreen
import com.example.ui.screens.video.TimelineAudioEditorScreen
import com.example.ui.screens.video.TimelineClipSettingsScreen
import com.example.ui.screens.video.TimelineEditorScreen
import com.example.ui.screens.video.TimelineExportScreen
import com.example.ui.screens.video.TimelineMediaPickerScreen
import com.example.ui.screens.video.TimelineTextEditorScreen
import com.example.ui.screens.video.VideoExportHistoryScreen
import com.example.ui.screens.video.VideoExportProgressScreen
import com.example.ui.screens.video.VideoFeaturePlaceholderScreen
import com.example.ui.screens.video.VideoGenerationHomeScreen
import com.example.ui.screens.video.VideoPreviewScreen
import com.example.ui.screens.video.VideoProjectDetailsScreen
import com.example.ui.screens.video.VideoStudioHomeScreen
import com.example.ui.screens.voice.NarrationEditorScreen
import com.example.ui.screens.voice.ScriptToVoiceScreen
import com.example.ui.screens.voice.TextToSpeechScreen
import com.example.ui.screens.voice.VoiceGenerationHistoryScreen
import com.example.ui.screens.effects.AnimationScreen
import com.example.ui.screens.effects.ColorCorrectionScreen
import com.example.ui.screens.effects.EffectPreviewScreen
import com.example.ui.screens.effects.EffectsStudioHomeScreen
import com.example.ui.screens.effects.FilterLibraryScreen
import com.example.ui.screens.effects.KeyframeEditorScreen
import com.example.ui.screens.effects.PresetManagerScreen
import com.example.ui.screens.effects.TransitionLibraryScreen
import com.example.ui.screens.effects.VisualEffectsScreen
import com.example.ui.screens.aiassistant.AiEditApplyingChangesScreen
import com.example.ui.screens.aiassistant.AiEditApproveChangesScreen
import com.example.ui.screens.aiassistant.AiEditErrorScreen
import com.example.ui.screens.aiassistant.AiEditHistoryScreen
import com.example.ui.screens.aiassistant.AiEditPlanPreviewScreen
import com.example.ui.screens.aiassistant.AiEditPlanScreen
import com.example.ui.screens.aiassistant.AiEditPromptInputScreen
import com.example.ui.screens.aiassistant.AiEditResultsScreen
import com.example.ui.screens.aiassistant.AiVideoAssistantHomeScreen
import com.example.ui.screens.voice.VoiceLibraryScreen
import com.example.ui.screens.voice.VoicePreviewScreen
import com.example.ui.screens.voice.VoiceStudioHomeScreen
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoJobStatus
import com.example.video.VideoProjectType
import com.example.video.VideoStudioRoutes
import com.example.viewmodel.AiVideoAssistantViewModel
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.ImageStudioViewModel
import com.example.ui.screens.coding.CodingStudioHost
import com.example.ui.screens.fileanalysis.FileAnalysisStudioHost
import com.example.ui.screens.research.ResearchStudioHost
import com.example.ui.screens.translation.TranslationStudioHost
import com.example.ui.screens.writing.WritingStudioHost
import com.example.ui.screens.study.StudyStudioHost
import com.example.ui.screens.productivity.ProductivityStudioHost
import com.example.ui.screens.workspace.WorkspaceStudioHost
import com.example.ui.screens.subscription.SubscriptionStudioHost
import com.example.ui.screens.admin.AdminDashboardHost
import com.example.ui.screens.notifications.NotificationCenterHost
import com.example.ui.screens.notifications.NotificationSettingsHost
import com.example.ui.screens.security.PrivacyCenterHost
import com.example.viewmodel.AdminDashboardViewModel
import com.example.viewmodel.CodingStudioViewModel
import com.example.viewmodel.FileAnalysisStudioViewModel
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.NotificationViewModel
import com.example.viewmodel.ResearchStudioViewModel
import com.example.viewmodel.SecurityViewModel
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.SubscriptionViewModel
import com.example.viewmodel.SupportViewModel
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.TranslationStudioViewModel
import com.example.viewmodel.VideoExportViewModel
import com.example.viewmodel.VideoGenerationViewModel
import com.example.viewmodel.VideoStudioViewModel
import com.example.viewmodel.VoiceStudioViewModel
import com.example.viewmodel.WritingStudioViewModel
import com.example.viewmodel.StudyStudioViewModel
import com.example.viewmodel.ProductivityStudioViewModel
import com.example.viewmodel.WorkspaceHubViewModel
import com.example.workspace.StudioShortcutTarget
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.WorkspaceActivityType
import com.example.workspace.WorkspaceItemType
import com.example.performance.PerformanceMonitor
import com.example.writing.WritingToolType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

@Composable
fun AuthenticatedWorkspaceShell(
    authState: AuthSessionState.Authenticated,
    settings: AppSettings,
    viewModel: MainViewModel,
    authViewModel: AuthViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenAppLanguagePicker: () -> Unit,
    onOpenAiLanguagePicker: () -> Unit,
    openNotificationsInitially: Boolean = false,
    initialNotificationId: String? = null
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val allConversations by viewModel.allConversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val composerDraft by viewModel.composerDraft.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val streamingContent by viewModel.streamingContent.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val isProbingHealth by viewModel.isProbingHealth.collectAsStateWithLifecycle()
    val routingNotice by viewModel.routingNotice.collectAsStateWithLifecycle()
    val messageFeedback by viewModel.messageFeedback.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isHistoryLoading by viewModel.isHistoryLoading.collectAsStateWithLifecycle()
    val historyError by viewModel.historyError.collectAsStateWithLifecycle()
    val hasMoreCloudHistory by viewModel.hasMoreCloudHistory.collectAsStateWithLifecycle()
    val needsReauthForDelete by authViewModel.needsReauthForDelete.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoute.HOME.route

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val strings = LocalAppStrings.current

    val imageStudioViewModel: ImageStudioViewModel = viewModel()
    val videoStudioViewModel: VideoStudioViewModel = viewModel()
    val videoGenerationViewModel: VideoGenerationViewModel = viewModel()
    val timelineEditorViewModel: TimelineEditorViewModel = viewModel()
    val audioStudioViewModel: AudioStudioViewModel = viewModel()
    val voiceStudioViewModel: VoiceStudioViewModel = viewModel()
    val subtitleEditorViewModel: SubtitleEditorViewModel = viewModel()
    val effectsStudioViewModel: EffectsStudioViewModel = viewModel()
    val aiVideoAssistantViewModel: AiVideoAssistantViewModel = viewModel()
    val videoExportViewModel: VideoExportViewModel = viewModel()
    val researchStudioViewModel: ResearchStudioViewModel = viewModel()
    val codingStudioViewModel: CodingStudioViewModel = viewModel()
    val translationStudioViewModel: TranslationStudioViewModel = viewModel()
    val fileAnalysisStudioViewModel: FileAnalysisStudioViewModel = viewModel()
    val securityViewModel: SecurityViewModel = viewModel()
    val writingStudioViewModel: WritingStudioViewModel = viewModel()
    val studyStudioViewModel: StudyStudioViewModel = viewModel()
    val productivityStudioViewModel: ProductivityStudioViewModel = viewModel()
    val workspaceHubViewModel: WorkspaceHubViewModel = viewModel()
    val subscriptionViewModel: SubscriptionViewModel = viewModel()
    val supportViewModel: SupportViewModel = viewModel()
    val adminDashboardViewModel: AdminDashboardViewModel = viewModel()
    val notificationViewModel: NotificationViewModel = viewModel()
    val notificationState by notificationViewModel.uiState.collectAsStateWithLifecycle()
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }

    var imageSubMode by remember { mutableStateOf<String?>(null) }
    var voiceSubMode by remember { mutableStateOf("VoiceChat") }
    var researchSubMode by remember { mutableStateOf("Deep") }
    var codingSubMode by remember { mutableStateOf("Generate") }
    var writingSubMode by remember { mutableStateOf<String?>(null) }
    var studySubMode by remember { mutableStateOf<String?>(null) }
    var productivitySubMode by remember { mutableStateOf<String?>(null) }
    var workspaceSubMode by remember { mutableStateOf<String?>(null) }
    var fileSubMode by remember { mutableStateOf<String?>(null) }
    var translatorSubMode by remember { mutableStateOf<String?>(null) }
    var pendingCoverProjectId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(timelineEditorViewModel, audioStudioViewModel, subtitleEditorViewModel) {
        aiVideoAssistantViewModel.bindBridges(
            timelineEditorViewModel = timelineEditorViewModel,
            audioStudioViewModel = audioStudioViewModel,
            subtitleEditorViewModel = subtitleEditorViewModel
        )
        videoExportViewModel.bindDependencies(
            timelineViewModel = timelineEditorViewModel,
            subtitleViewModel = subtitleEditorViewModel
        )
    }

    val hydratedStudios = remember(authState.user.uid) { mutableSetOf<String>() }
    var pendingNavStartMs by remember { mutableLongStateOf(0L) }

    fun hydrateStudio(studioKey: String) {
        if (!hydratedStudios.add(studioKey)) return
        val uid = authState.user.uid
        when (studioKey) {
            "image" -> imageStudioViewModel.onUserAuthenticated(uid)
            "video" -> videoStudioViewModel.onUserAuthenticated(uid)
            "video_gen" -> videoGenerationViewModel.onUserAuthenticated(uid)
            "timeline" -> timelineEditorViewModel.onUserAuthenticated(uid)
            "audio" -> audioStudioViewModel.onUserAuthenticated(uid)
            "voice" -> voiceStudioViewModel.onUserAuthenticated(uid)
            "subtitle" -> subtitleEditorViewModel.onUserAuthenticated(uid)
            "effects" -> effectsStudioViewModel.onUserAuthenticated(uid)
            "ai_video" -> aiVideoAssistantViewModel.onUserAuthenticated(uid)
            "export" -> videoExportViewModel.onUserAuthenticated(uid)
            "research" -> researchStudioViewModel.onUserAuthenticated(uid)
            "coding" -> codingStudioViewModel.onUserAuthenticated(uid)
            "translation" -> translationStudioViewModel.onUserAuthenticated(uid)
            "file_analysis" -> fileAnalysisStudioViewModel.onUserAuthenticated(uid)
            "writing" -> writingStudioViewModel.onUserAuthenticated(uid, viewModel.isBackendConfigured)
            "study" -> studyStudioViewModel.onUserAuthenticated(uid, viewModel.isBackendConfigured)
            "productivity" -> productivityStudioViewModel.onUserAuthenticated(uid, viewModel.isBackendConfigured)
            "workspace" -> workspaceHubViewModel.onUserAuthenticated(
                uid = uid,
                email = authState.user.email,
                isBackendConfigured = viewModel.isBackendConfigured
            )
        }
    }

    fun hydrateStudioForRoute(route: String?) {
        val r = route ?: return
        when {
            r == AppRoute.IMAGE_GEN.route -> hydrateStudio("image")
            r == AppRoute.VIDEO_GEN.route || r.startsWith("video/") -> {
                hydrateStudio("video")
                hydrateStudio("video_gen")
                hydrateStudio("timeline")
                hydrateStudio("audio")
                hydrateStudio("voice")
                hydrateStudio("subtitle")
                hydrateStudio("effects")
                hydrateStudio("ai_video")
                hydrateStudio("export")
            }
            r == AppRoute.MUSIC.route -> hydrateStudio("audio")
            r == AppRoute.VOICE.route -> hydrateStudio("voice")
            r == AppRoute.RESEARCH.route -> hydrateStudio("research")
            r == AppRoute.CODING.route -> hydrateStudio("coding")
            r == AppRoute.TRANSLATOR.route -> hydrateStudio("translation")
            r == AppRoute.FILE_ANALYSIS.route -> hydrateStudio("file_analysis")
            r == AppRoute.WRITING.route -> hydrateStudio("writing")
            r == AppRoute.STUDY.route -> hydrateStudio("study")
            r == AppRoute.PRODUCTIVITY.route -> hydrateStudio("productivity")
            r == AppRoute.WORKSPACE.route -> {
                hydrateStudio("workspace")
                listOf("image", "video", "research", "coding", "translation", "file_analysis", "writing", "study", "productivity")
                    .forEach { hydrateStudio(it) }
            }
        }
    }

    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            hydrateStudioForRoute(destination.route)
            val startMs = pendingNavStartMs
            if (startMs > 0L) {
                pendingNavStartMs = 0L
                val dur = (PerformanceMonitor.elapsedNowMs() - startMs).coerceAtLeast(0L)
                PerformanceMonitor.recordScreenNavigation(dur)
            }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    LaunchedEffect(authState.user.uid) {
        val uid = authState.user.uid
        // Frame-1 essentials only; 18 secondary studio ViewModels defer cleanly until route visit or post-frame idle stagger
        viewModel.onUserAuthenticated(uid)
        subscriptionViewModel.syncAppLanguage(settings.appLanguageCode)
        subscriptionViewModel.onUserAuthenticated(
            uid = uid,
            email = authState.user.email
        )
        notificationViewModel.onUserAuthenticated(
            uid = uid,
            appLanguageCode = settings.appLanguageCode
        )
        PerformanceMonitor.recordFirstShellReady(deferredCount = 18)

        // Ensure current route is hydrated immediately if user launched straight into a deep route
        hydrateStudioForRoute(currentRoute)

        // Gentle post-frame idle hydration so Workspace search & offline sync stay warm without blocking startup
        delay(450L)
        val deferredOrder = listOf(
            "image", "research", "writing", "coding", "translation",
            "file_analysis", "study", "productivity", "workspace",
            "video", "video_gen", "timeline", "audio", "voice",
            "subtitle", "effects", "ai_video", "export"
        )
        for (studioKey in deferredOrder) {
            yield()
            hydrateStudio(studioKey)
            delay(24L)
        }
    }

    LaunchedEffect(settings.appLanguageCode) {
        subscriptionViewModel.syncAppLanguage(settings.appLanguageCode)
        notificationViewModel.syncLanguagePreference(settings.appLanguageCode)
    }

    LaunchedEffect(openNotificationsInitially, initialNotificationId) {
        if (openNotificationsInitially) {
            navController.navigate(AppRoute.NOTIFICATIONS.route) {
                launchSingleTop = true
            }
            if (!initialNotificationId.isNullOrBlank()) {
                notificationViewModel.openNotificationById(initialNotificationId)
            }
        }
    }

    LaunchedEffect(videoStudioViewModel) {
        videoStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(videoGenerationViewModel) {
        videoGenerationViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(timelineEditorViewModel) {
        timelineEditorViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(audioStudioViewModel) {
        audioStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(voiceStudioViewModel) {
        voiceStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(subtitleEditorViewModel) {
        subtitleEditorViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(effectsStudioViewModel) {
        effectsStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(aiVideoAssistantViewModel) {
        aiVideoAssistantViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(videoExportViewModel) {
        videoExportViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(researchStudioViewModel) {
        researchStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(codingStudioViewModel) {
        codingStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(translationStudioViewModel) {
        translationStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(fileAnalysisStudioViewModel) {
        fileAnalysisStudioViewModel.events.collect { msg ->
            viewModel.emitSnackbar(msg)
        }
    }

    LaunchedEffect(
        authState.user.uid,
        settings.appLanguageCode,
        settings.aiResponseLanguageCode,
        settings.themeMode
    ) {
        authViewModel.syncPreferencesToProfile(settings)
        aiVideoAssistantViewModel.updatePreferredResponseLanguage(settings.aiResponseLanguageCode)
        researchStudioViewModel.updatePreferredResponseLanguage(settings.aiResponseLanguageCode)
        codingStudioViewModel.updatePreferredResponseLanguage(settings.aiResponseLanguageCode)
        fileAnalysisStudioViewModel.updatePreferredResponseLanguage(settings.aiResponseLanguageCode)
        writingStudioViewModel.syncAppLanguage(settings.appLanguageCode)
        studyStudioViewModel.syncAppLanguage(settings.appLanguageCode)
        productivityStudioViewModel.syncAppLanguage(settings.appLanguageCode)
        workspaceHubViewModel.syncAppLanguage(settings.appLanguageCode)
    }

    val liveImageHistory by imageStudioViewModel.historyItems.collectAsStateWithLifecycle()
    val liveVideoProjects by videoStudioViewModel.allProjects.collectAsStateWithLifecycle()
    val liveResearchState by researchStudioViewModel.uiState.collectAsStateWithLifecycle()
    val liveCodingState by codingStudioViewModel.uiState.collectAsStateWithLifecycle()
    val liveTranslationState by translationStudioViewModel.uiState.collectAsStateWithLifecycle()
    val liveFileAnalysisState by fileAnalysisStudioViewModel.uiState.collectAsStateWithLifecycle()
    val liveWritingState by writingStudioViewModel.uiState.collectAsStateWithLifecycle()
    val liveProductivityState by productivityStudioViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(
        authState.user.uid,
        allConversations,
        liveImageHistory,
        liveVideoProjects,
        liveResearchState.historyProjects,
        liveCodingState.historyRecords,
        liveCodingState.savedSnippets,
        liveTranslationState.historyRecords,
        liveFileAnalysisState.uploadedFiles,
        liveWritingState.documents,
        liveProductivityState.notes
    ) {
        val snapshots = buildList {
            allConversations.filterNot { it.isArchived }.forEach { conv ->
                add(
                    StudioSnapshotItem(
                        sourceId = conv.id.toString(),
                        itemType = WorkspaceItemType.CHAT,
                        title = conv.title.ifBlank { "AI Chat" },
                        preview = conv.lastMessagePreview,
                        fullContent = "${conv.title}\n${conv.lastMessagePreview}".trim(),
                        secureRef = "chat:${conv.id}",
                        sizeBytes = (conv.lastMessagePreview.length * 2).toLong(),
                        timestampMillis = conv.updatedAtMillis,
                        studioLabel = "AI Chat"
                    )
                )
            }
            liveImageHistory.forEach { img ->
                add(
                    StudioSnapshotItem(
                        sourceId = img.id,
                        itemType = WorkspaceItemType.IMAGE,
                        title = img.prompt.take(70).ifBlank { "Generated Image" },
                        preview = "${img.imageType.name} • ${img.style}".trim(' ', '•'),
                        fullContent = img.prompt,
                        secureRef = img.localFilePath ?: img.storageRef,
                        timestampMillis = img.createdAtMillis,
                        studioLabel = "AI Image Studio"
                    )
                )
            }
            liveVideoProjects.forEach { vid ->
                add(
                    StudioSnapshotItem(
                        sourceId = vid.projectId,
                        itemType = WorkspaceItemType.VIDEO,
                        title = vid.title.ifBlank { "Video Project" },
                        preview = vid.projectType.wireId.replace('_', ' '),
                        fullContent = "${vid.title} (${vid.projectStatus.wireId})",
                        secureRef = vid.thumbnailUri.ifBlank { "video:${vid.projectId}" },
                        timestampMillis = vid.updatedAt,
                        studioLabel = "AI Video Studio"
                    )
                )
            }
            liveResearchState.historyProjects.forEach { res ->
                add(
                    StudioSnapshotItem(
                        sourceId = res.id,
                        itemType = WorkspaceItemType.RESEARCH,
                        title = res.title.ifBlank { res.originalQuestion.take(64) },
                        preview = res.analysis?.summary?.take(220) ?: res.originalQuestion,
                        fullContent = buildString {
                            append(res.originalQuestion)
                            res.analysis?.summary?.let { append("\n\n").append(it) }
                        },
                        secureRef = "research:${res.id}",
                        sizeBytes = (res.analysis?.summary?.length ?: res.originalQuestion.length).toLong(),
                        timestampMillis = res.updatedAtMillis,
                        studioLabel = "AI Research Studio"
                    )
                )
            }
            liveCodingState.historyRecords.forEach { code ->
                add(
                    StudioSnapshotItem(
                        sourceId = code.id,
                        itemType = WorkspaceItemType.CODING,
                        title = code.title.ifBlank { "${code.language} ${code.mode.name}" },
                        preview = code.explanation.take(180).ifBlank { code.codeSnippet.take(180) },
                        fullContent = buildString {
                            if (code.codeSnippet.isNotBlank()) append(code.codeSnippet).append("\n\n")
                            append(code.explanation)
                        },
                        secureRef = "coding:${code.id}",
                        sizeBytes = code.codeSnippet.length.toLong(),
                        timestampMillis = code.updatedAtMillis,
                        studioLabel = "AI Coding Studio"
                    )
                )
            }
            liveCodingState.savedSnippets.forEach { snip ->
                add(
                    StudioSnapshotItem(
                        sourceId = snip.id,
                        itemType = WorkspaceItemType.CODING,
                        title = snip.title.ifBlank { "${snip.language} Snippet" },
                        preview = snip.code.take(180),
                        fullContent = snip.code,
                        secureRef = "snippet:${snip.id}",
                        sizeBytes = snip.code.length.toLong(),
                        timestampMillis = snip.savedAtMillis,
                        studioLabel = "AI Coding Studio"
                    )
                )
            }
            liveTranslationState.historyRecords.forEach { tr ->
                add(
                    StudioSnapshotItem(
                        sourceId = tr.id,
                        itemType = WorkspaceItemType.TRANSLATION,
                        title = "${tr.sourceLanguage.uppercase()} -> ${tr.targetLanguage.uppercase()}: ${tr.sourceText.take(40)}",
                        preview = tr.translatedText.take(200),
                        fullContent = "${tr.sourceText}\n---\n${tr.translatedText}",
                        secureRef = "translation:${tr.id}",
                        sizeBytes = tr.translatedText.length.toLong(),
                        timestampMillis = tr.updatedAtMillis,
                        studioLabel = "AI Translation Studio"
                    )
                )
            }
            liveFileAnalysisState.uploadedFiles.forEach { f ->
                add(
                    StudioSnapshotItem(
                        sourceId = f.id,
                        itemType = WorkspaceItemType.DOCUMENT,
                        title = f.displayLabel.ifBlank { f.fileName },
                        preview = f.extractedText.take(200).ifBlank { "${f.extension.uppercase()} • ${f.mimeType}" },
                        fullContent = f.extractedText.ifBlank { f.fileName },
                        secureRef = "file:${f.id}",
                        sizeBytes = f.sizeBytes,
                        timestampMillis = f.uploadedAtMillis,
                        studioLabel = "AI File Analysis"
                    )
                )
            }
            liveWritingState.documents.forEach { doc ->
                add(
                    StudioSnapshotItem(
                        sourceId = doc.id,
                        itemType = WorkspaceItemType.WRITING,
                        title = doc.title.ifBlank { "Untitled Writing" },
                        preview = doc.content.take(200),
                        fullContent = doc.content,
                        secureRef = "writing:${doc.id}",
                        sizeBytes = doc.content.length.toLong(),
                        timestampMillis = doc.updatedAtMillis,
                        studioLabel = "AI Writing Studio"
                    )
                )
            }
            liveProductivityState.notes.forEach { note ->
                add(
                    StudioSnapshotItem(
                        sourceId = note.id,
                        itemType = WorkspaceItemType.NOTE,
                        title = note.title.ifBlank { "Note" },
                        preview = note.content.take(200),
                        fullContent = note.content,
                        secureRef = "note:${note.id}",
                        sizeBytes = note.content.length.toLong(),
                        timestampMillis = note.updatedAtMillis,
                        studioLabel = "AI Productivity"
                    )
                )
            }
        }
        workspaceHubViewModel.syncStudioSnapshots(snapshots)
    }

    // Real device launchers
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.addAttachmentFromUri(it, AttachmentType.PHOTO) }
    }

    val workspaceCoverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val pid = pendingCoverProjectId
        pendingCoverProjectId = null
        if (uri != null && !pid.isNullOrBlank()) {
            workspaceHubViewModel.setProjectCoverImage(pid, uri.toString())
        }
    }

    val anyFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.addAttachmentFromUri(it, AttachmentType.FILE) }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.addAttachmentFromUri(it, AttachmentType.PDF) }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.addCameraBitmap(bitmap)
        } else {
            viewModel.emitSnackbar("Camera capture cancelled or unavailable.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching { cameraPreviewLauncher.launch(null) }
                .onFailure { viewModel.emitSnackbar("No camera app available on this device.") }
        } else {
            viewModel.emitSnackbar("Camera permission denied. You can still attach photos from gallery.")
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val existing = viewModel.composerDraft.value
                val updated = if (existing.isBlank()) spoken else "$existing $spoken"
                viewModel.updateComposerDraft(updated)
            }
        }
    }

    val aiAssistantSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                aiVideoAssistantViewModel.appendVoiceTranscript(spoken)
            }
        }
    }

    fun launchAiAssistantVoicePrompt() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toLanguageTag())
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            aiAssistantSpeechLauncher.launch(intent)
        } else {
            viewModel.emitSnackbar("Voice input service is unavailable on this device.")
        }
    }

    fun navigateTo(route: AppRoute) {
        scope.launch { drawerState.close() }
        if (currentRoute != route.route) {
            pendingNavStartMs = PerformanceMonitor.elapsedNowMs()
            hydrateStudioForRoute(route.route)
            navController.navigate(route.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    fun openVideoStudio(subRoute: String? = null) {
        scope.launch { drawerState.close() }
        pendingNavStartMs = PerformanceMonitor.elapsedNowMs()
        hydrateStudioForRoute(subRoute ?: AppRoute.VIDEO_GEN.route)
        navController.navigate(AppRoute.VIDEO_GEN.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
        }
        if (subRoute != null && currentRoute != subRoute) {
            navController.navigate(subRoute) {
                launchSingleTop = true
            }
        }
    }

    fun startNewChatAndGoHome() {
        viewModel.startNewChat()
        scope.launch { drawerState.close() }
        pendingNavStartMs = PerformanceMonitor.elapsedNowMs()
        navController.navigate(AppRoute.HOME.route) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
            launchSingleTop = true
        }
    }

    fun openConversationAndGoChat(convId: Long) {
        viewModel.openConversation(convId)
        scope.launch { drawerState.close() }
        pendingNavStartMs = PerformanceMonitor.elapsedNowMs()
        navController.navigate(AppRoute.HOME.route) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
            launchSingleTop = true
        }
    }

    if (showAttachmentSheet) {
        AttachmentBottomSheet(
            onDismiss = { showAttachmentSheet = false },
            onSelectAction = { action ->
                when (action) {
                    AttachmentAction.CAMERA -> {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            runCatching { cameraPreviewLauncher.launch(null) }
                                .onFailure { viewModel.emitSnackbar("No camera app available on this device.") }
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                    AttachmentAction.PHOTOS -> {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    AttachmentAction.FILES -> anyFileLauncher.launch(arrayOf("*/*"))
                    AttachmentAction.PDF -> pdfLauncher.launch(arrayOf("application/pdf"))
                    AttachmentAction.IMAGE_ANALYSIS -> {
                        imageSubMode = "Analyze"
                        navigateTo(AppRoute.IMAGE_GEN)
                    }
                    AttachmentAction.AI_IMAGE_GENERATION -> {
                        imageSubMode = "Generate"
                        navigateTo(AppRoute.IMAGE_GEN)
                    }
                    AttachmentAction.AI_VIDEO_GENERATION -> {
                        openVideoStudio(VideoStudioRoutes.TEXT_TO_VIDEO)
                    }
                    AttachmentAction.DEEP_RESEARCH -> {
                        researchSubMode = "Deep"
                        navigateTo(AppRoute.RESEARCH)
                    }
                }
            }
        )
    }

    if (showModelSheet) {
        ModelSelectorDialog(
            selectedModelId = settings.selectedModelId,
            selectedProviderId = settings.selectedProviderId,
            providers = providers,
            isBackendConfigured = viewModel.isBackendConfigured,
            isProbingHealth = isProbingHealth,
            onSelectModel = { viewModel.setSelectedModel(it.id) },
            onSelectSpecificModel = { viewModel.selectSpecificBackendModel(it) },
            onSelectProvider = { viewModel.setSelectedProvider(it.providerId) },
            onCheckHealth = viewModel::probeProviderHealth,
            onDismiss = { showModelSheet = false }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedScreen = maxWidth >= 840.dp

        if (!isExpandedScreen && drawerState.isOpen) {
            BackHandler {
                scope.launch { drawerState.close() }
            }
        }

        val isVideoStudioRoute = VideoStudioRoutes.isVideoStudioRoute(currentRoute)

        val drawerBody: @Composable () -> Unit = {
            SidebarContent(
                currentRoute = if (isVideoStudioRoute) AppRoute.VIDEO_GEN.route else currentRoute,
                activeConversationId = activeConversationId,
                recentConversations = allConversations,
                subscriptionTier = settings.subscriptionTier,
                authUser = authState.user,
                userProfile = authState.profile,
                isBackendConfigured = viewModel.isBackendConfigured,
                onNewChat = { startNewChatAndGoHome() },
                onSearchChats = { navigateTo(AppRoute.HISTORY) },
                onNavigate = { route ->
                    if (route == AppRoute.IMAGE_GEN) imageSubMode = null
                    if (route == AppRoute.TRANSLATOR) translatorSubMode = null
                    if (route == AppRoute.FILE_ANALYSIS) fileSubMode = null
                    if (route == AppRoute.WRITING) writingSubMode = null
                    if (route == AppRoute.STUDY) studySubMode = null
                    if (route == AppRoute.PRODUCTIVITY) productivitySubMode = null
                    if (route == AppRoute.WORKSPACE) workspaceSubMode = null
                    if (route == AppRoute.VIDEO_GEN) {
                        openVideoStudio(null)
                    } else {
                        navigateTo(route)
                    }
                },
                onOpenConversation = { id -> openConversationAndGoChat(id) }
            )
        }

        val appScaffold: @Composable () -> Unit = {
            val isChatDestination = currentRoute == AppRoute.HOME.route || currentRoute == AppRoute.CHAT.route
            val selectedModel = ModelsAndPlansData.findModelById(settings.selectedModelId)
            val selectedModelLabel = AIModelRegistry.resolveDisplayLabel(settings.selectedModelId, providers)
            val selectedProviderLabel = providers
                .firstOrNull { it.providerId == settings.selectedProviderId && it.providerId != "auto" }
                ?.displayName
            val headerTitle = when (currentRoute) {
                AppRoute.HOME.route, AppRoute.CHAT.route -> "AI Super Hub"
                AppRoute.TOOLS.route -> strings.aiTools
                AppRoute.HISTORY.route -> strings.chatHistory
                AppRoute.PROFILE.route -> strings.profile
                AppRoute.IMAGE_GEN.route -> strings.aiImage
                AppRoute.VIDEO_GEN.route -> strings.aiVideo
                AppRoute.VOICE.route -> strings.aiVoice
                AppRoute.MUSIC.route -> strings.aiMusic
                AppRoute.RESEARCH.route -> strings.aiResearch
                AppRoute.CODING.route -> strings.aiCoding
                AppRoute.WRITING.route -> strings.aiWriting
                AppRoute.STUDY.route -> strings.aiStudy
                AppRoute.PRODUCTIVITY.route -> strings.aiProductivity
                AppRoute.WORKSPACE.route -> strings.aiWorkspace
                AppRoute.FILE_ANALYSIS.route -> strings.pdfFileAnalysis
                AppRoute.TRANSLATOR.route -> strings.translator
                AppRoute.SUBSCRIPTION.route -> strings.subscription
                AppRoute.SETTINGS.route -> strings.settings
                AppRoute.LANGUAGE_SETTINGS.route -> strings.languagePickerUi.title
                AppRoute.HELP_SUPPORT.route -> strings.helpSupport
                AppRoute.ADMIN_DASHBOARD.route -> strings.adminUi.dashboardTitle
                AppRoute.NOTIFICATIONS.route -> strings.notificationsUi.centerTitle
                AppRoute.NOTIFICATION_SETTINGS.route -> strings.notificationsUi.settingsTitle
                AppRoute.PRIVACY_CENTER.route -> strings.privacyUi.title
                else -> "AI Super Hub"
            }

            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (!isVideoStudioRoute) {
                        AppHeader(
                            title = headerTitle,
                            selectedModel = selectedModel,
                            selectedProviderName = selectedProviderLabel,
                            selectedModelLabel = selectedModelLabel,
                            showModelSelector = isChatDestination,
                            showMenuIcon = !isExpandedScreen,
                            showBackIcon = !isChatDestination && !isExpandedScreen &&
                                currentRoute != AppRoute.TOOLS.route &&
                                currentRoute != AppRoute.HISTORY.route &&
                                currentRoute != AppRoute.PROFILE.route &&
                                currentRoute != AppRoute.SETTINGS.route &&
                                currentRoute != AppRoute.SUBSCRIPTION.route,
                            onMenuClick = { scope.launch { drawerState.open() } },
                            onBackClick = { navController.popBackStack() },
                            onModelSelectorClick = { showModelSheet = true },
                            onNewChatClick = { startNewChatAndGoHome() },
                            unreadNotificationCount = notificationState.unreadCount,
                            onNotificationsClick = {
                                notificationViewModel.refreshAll(triggerOsAlertsForNewUnread = false)
                                navigateTo(AppRoute.NOTIFICATIONS)
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (!authState.user.emailVerified) {
                        EmailVerificationBanner(
                            email = authState.user.email,
                            onResendClick = { authViewModel.sendVerificationEmail() },
                            onRefreshClick = { authViewModel.refreshEmailVerificationStatus() }
                        )
                    }

                    AnimatedVisibility(
                        visible = isChatDestination && (syncStatus.isOffline || syncStatus.pendingCount > 0)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (syncStatus.isOffline) {
                                            Icons.Outlined.CloudOff
                                        } else {
                                            Icons.Outlined.CloudSync
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val bannerLabel = if (syncStatus.isOffline) {
                                        strings.historyUi.offlineBanner
                                    } else {
                                        "${syncStatus.pendingCount} ${strings.historyUi.pendingSyncCountLabel}"
                                    }
                                    Text(
                                        text = bannerLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!syncStatus.isOffline && syncStatus.pendingCount > 0 && !syncStatus.isSyncing) {
                                    TextButton(onClick = viewModel::syncNow) {
                                        Text(strings.historyUi.syncNow)
                                    }
                                }
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.HOME.route,
                        enterTransition = { fadeIn(animationSpec = tween(180)) },
                        exitTransition = { fadeOut(animationSpec = tween(140)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                        popExitTransition = { fadeOut(animationSpec = tween(140)) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val homeChatContent: @Composable () -> Unit = {
                            HomeChatScreen(
                                messages = messages,
                                recentConversations = allConversations.filterNot { it.isArchived },
                                composerText = composerDraft,
                                pendingAttachments = pendingAttachments,
                                isGenerating = isGenerating,
                                streamingContent = streamingContent,
                                chatError = chatError,
                                onComposerTextChange = viewModel::updateComposerDraft,
                                onAttachClick = { showAttachmentSheet = true },
                                onRemoveAttachment = viewModel::removePendingAttachment,
                                onVoiceClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                    }
                                    if (intent.resolveActivity(context.packageManager) != null) {
                                        speechLauncher.launch(intent)
                                    } else {
                                        viewModel.emitSnackbar("Voice input service is unavailable on this device.")
                                    }
                                },
                                onSendClick = { viewModel.sendMessage(composerDraft) },
                                onStopClick = viewModel::stopGenerating,
                                onCopyMessage = { content ->
                                    clipboardManager.setText(AnnotatedString(content))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                },
                                onShareMessage = { content ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, content)
                                    }
                                    if (shareIntent.resolveActivity(context.packageManager) != null) {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share AI response"))
                                    } else {
                                        viewModel.emitSnackbar("No sharing app is available on this device.")
                                    }
                                },
                                onRegenerateMessage = viewModel::regenerateResponse,
                                onEditMessage = viewModel::editUserMessage,
                                onDismissError = viewModel::dismissError,
                                onRetryClick = viewModel::retryLastMessage,
                                onOpenConversation = { id -> openConversationAndGoChat(id) },
                                onNavigateRoute = { route -> navigateTo(route) },
                                onSuggestionPrompt = { prompt -> viewModel.updateComposerDraft(prompt) },
                                routingNotice = routingNotice,
                                onDismissRoutingNotice = viewModel::dismissRoutingNotice,
                                messageFeedback = messageFeedback,
                                onFeedbackMessage = { msg, positive ->
                                    viewModel.submitMessageFeedback(msg.id, positive)
                                },
                                onContinueMessage = viewModel::continueFromMessage,
                                appLanguageCode = settings.appLanguageCode,
                                aiResponseLanguageCode = settings.aiResponseLanguageCode,
                                onOpenAiLanguagePicker = onOpenAiLanguagePicker
                            )
                        }

                        composable(AppRoute.HOME.route) { homeChatContent() }
                        composable(AppRoute.CHAT.route) { homeChatContent() }

                        composable(AppRoute.TOOLS.route) {
                            ToolsScreen(
                                onToolSelected = { tool ->
                                    when (tool.targetRoute) {
                                        AppRoute.CHAT -> {
                                            viewModel.startNewChat()
                                            tool.initialSubMode?.let { viewModel.updateComposerDraft(it) }
                                            navigateTo(AppRoute.HOME)
                                        }
                                        AppRoute.IMAGE_GEN -> {
                                            imageSubMode = tool.initialSubMode ?: "Generate"
                                            navigateTo(AppRoute.IMAGE_GEN)
                                        }
                                        AppRoute.VIDEO_GEN -> {
                                            val targetSubRoute = when (tool.initialSubMode) {
                                                "TextToVideo" -> VideoStudioRoutes.TEXT_TO_VIDEO
                                                "ImageToVideo" -> VideoStudioRoutes.IMAGE_TO_VIDEO
                                                "Script" -> VideoStudioRoutes.SCRIPT_TO_VIDEO
                                                else -> null
                                            }
                                            openVideoStudio(targetSubRoute)
                                        }
                                        AppRoute.VOICE -> {
                                            voiceSubMode = tool.initialSubMode ?: "VoiceChat"
                                            navigateTo(AppRoute.VOICE)
                                        }
                                        AppRoute.RESEARCH -> {
                                            researchSubMode = tool.initialSubMode ?: "Deep"
                                            navigateTo(AppRoute.RESEARCH)
                                        }
                                        AppRoute.CODING -> {
                                            codingSubMode = tool.initialSubMode ?: "Generate"
                                            navigateTo(AppRoute.CODING)
                                        }
                                        AppRoute.WRITING -> {
                                            writingSubMode = tool.initialSubMode
                                            navigateTo(AppRoute.WRITING)
                                        }
                                        AppRoute.STUDY -> {
                                            studySubMode = tool.initialSubMode
                                            navigateTo(AppRoute.STUDY)
                                        }
                                        AppRoute.PRODUCTIVITY -> {
                                            productivitySubMode = tool.initialSubMode
                                            navigateTo(AppRoute.PRODUCTIVITY)
                                        }
                                        AppRoute.WORKSPACE -> {
                                            workspaceSubMode = tool.initialSubMode
                                            navigateTo(AppRoute.WORKSPACE)
                                        }
                                        AppRoute.FILE_ANALYSIS -> {
                                            fileSubMode = tool.initialSubMode
                                            navigateTo(AppRoute.FILE_ANALYSIS)
                                        }
                                        AppRoute.TRANSLATOR -> {
                                            translatorSubMode = tool.initialSubMode
                                            navigateTo(AppRoute.TRANSLATOR)
                                        }
                                        else -> navigateTo(tool.targetRoute)
                                    }
                                }
                            )
                        }

                        composable(AppRoute.HISTORY.route) {
                            HistoryScreen(
                                conversations = conversations,
                                searchQuery = searchQuery,
                                syncStatus = syncStatus,
                                isHistoryLoading = isHistoryLoading,
                                historyError = historyError,
                                hasMoreCloudHistory = hasMoreCloudHistory,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onNewChat = { startNewChatAndGoHome() },
                                onOpenConversation = { id -> openConversationAndGoChat(id) },
                                onRenameConversation = viewModel::renameConversation,
                                onPinConversation = viewModel::pinConversation,
                                onArchiveConversation = viewModel::archiveConversation,
                                onDeleteConversation = viewModel::deleteConversation,
                                onSyncNow = viewModel::syncNow,
                                onLoadOlderCloud = viewModel::loadOlderCloudHistory,
                                appLanguageCode = settings.appLanguageCode
                            )
                        }

                        composable(AppRoute.PROFILE.route) {
                            ProfileScreen(
                                settings = settings,
                                conversationCount = allConversations.count { !it.isArchived },
                                authUser = authState.user,
                                userProfile = authState.profile,
                                needsReauthForDelete = needsReauthForDelete,
                                onOpenAppLanguagePicker = onOpenAppLanguagePicker,
                                onOpenAiLanguagePicker = onOpenAiLanguagePicker,
                                onThemeModeChange = viewModel::setThemeMode,
                                onUpdateDisplayName = authViewModel::updateDisplayName,
                                onUpdatePhotoUrl = authViewModel::updatePhotoUrl,
                                onChangePassword = authViewModel::submitChangePassword,
                                onSendVerificationEmail = authViewModel::sendVerificationEmail,
                                onRefreshVerificationStatus = authViewModel::refreshEmailVerificationStatus,
                                onSignOut = {
                                    authViewModel.signOut(context) {
                                        viewModel.onUserSignedOut()
                                        imageStudioViewModel.onUserSignedOut()
                                        videoStudioViewModel.onUserSignedOut()
                                        videoGenerationViewModel.onUserSignedOut()
                                        timelineEditorViewModel.onUserSignedOut()
                                        audioStudioViewModel.onUserSignedOut()
                                        voiceStudioViewModel.onUserSignedOut()
                                        subtitleEditorViewModel.onUserSignedOut()
                                        effectsStudioViewModel.onUserSignedOut()
                                        aiVideoAssistantViewModel.onUserSignedOut()
                                        videoExportViewModel.onUserSignedOut()
                                        researchStudioViewModel.onUserSignedOut()
                                            codingStudioViewModel.onUserSignedOut()
                                            translationStudioViewModel.onUserSignedOut()
                                            fileAnalysisStudioViewModel.onUserSignedOut()
                                            writingStudioViewModel.onUserSignedOut()
                                            studyStudioViewModel.onUserSignedOut()
                                            productivityStudioViewModel.onUserSignedOut()
                                            workspaceHubViewModel.onUserSignedOut()
                                        }
                                    },
                                    onDeleteAccount = {
                                        authViewModel.deleteAccount(context) {
                                            viewModel.onUserSignedOut()
                                            imageStudioViewModel.onUserSignedOut()
                                            videoStudioViewModel.onUserSignedOut()
                                            videoGenerationViewModel.onUserSignedOut()
                                            timelineEditorViewModel.onUserSignedOut()
                                            audioStudioViewModel.onUserSignedOut()
                                            voiceStudioViewModel.onUserSignedOut()
                                            subtitleEditorViewModel.onUserSignedOut()
                                            effectsStudioViewModel.onUserSignedOut()
                                            aiVideoAssistantViewModel.onUserSignedOut()
                                            videoExportViewModel.onUserSignedOut()
                                            researchStudioViewModel.onUserSignedOut()
                                            codingStudioViewModel.onUserSignedOut()
                                            translationStudioViewModel.onUserSignedOut()
                                            fileAnalysisStudioViewModel.onUserSignedOut()
                                            writingStudioViewModel.onUserSignedOut()
                                            studyStudioViewModel.onUserSignedOut()
                                            productivityStudioViewModel.onUserSignedOut()
                                            workspaceHubViewModel.onUserSignedOut()
                                        }
                                    },
                                    onReauthAndDeleteAccount = {
                                        authViewModel.reauthenticateAndDeleteAccount(context) {
                                            viewModel.onUserSignedOut()
                                            imageStudioViewModel.onUserSignedOut()
                                            videoStudioViewModel.onUserSignedOut()
                                            videoGenerationViewModel.onUserSignedOut()
                                            timelineEditorViewModel.onUserSignedOut()
                                            audioStudioViewModel.onUserSignedOut()
                                            voiceStudioViewModel.onUserSignedOut()
                                            subtitleEditorViewModel.onUserSignedOut()
                                            effectsStudioViewModel.onUserSignedOut()
                                            aiVideoAssistantViewModel.onUserSignedOut()
                                            videoExportViewModel.onUserSignedOut()
                                            researchStudioViewModel.onUserSignedOut()
                                            codingStudioViewModel.onUserSignedOut()
                                            translationStudioViewModel.onUserSignedOut()
                                            fileAnalysisStudioViewModel.onUserSignedOut()
                                            writingStudioViewModel.onUserSignedOut()
                                            studyStudioViewModel.onUserSignedOut()
                                            productivityStudioViewModel.onUserSignedOut()
                                            workspaceHubViewModel.onUserSignedOut()
                                        }
                                    },
                                onDismissReauthPrompt = authViewModel::dismissReauthPrompt,
                                onNavigate = { navigateTo(it) }
                            )
                        }

                        composable(AppRoute.IMAGE_GEN.route) {
                            ImageStudioScreen(
                                imageStudioViewModel = imageStudioViewModel,
                                initialSubMode = imageSubMode,
                                onSendToVideoStudio = { item ->
                                    videoGenerationViewModel.loadImageFromHistory(item)
                                    openVideoStudio(VideoStudioRoutes.IMAGE_TO_VIDEO)
                                },
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        navigation(
                            startDestination = VideoStudioRoutes.HOME,
                            route = AppRoute.VIDEO_GEN.route
                        ) {
                            composable(VideoStudioRoutes.HOME) {
                                val activeJobs by videoGenerationViewModel.activeJobs.collectAsStateWithLifecycle()
                                VideoStudioHomeScreen(
                                    videoStudioViewModel = videoStudioViewModel,
                                    activeGenerationCount = activeJobs.size,
                                    onBack = {
                                        if (!navController.popBackStack()) {
                                            navigateTo(AppRoute.HOME)
                                        }
                                    },
                                    onNavigateRoute = { route ->
                                        navController.navigate(route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenProjectDetails = { projectId ->
                                        navController.navigate(VideoStudioRoutes.projectDetails(projectId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenAllProjects = {
                                        navController.navigate(VideoStudioRoutes.MY_PROJECTS) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VIDEO_GENERATION_HOME) {
                                VideoGenerationHomeScreen(
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenTextToVideo = {
                                        navController.navigate(VideoStudioRoutes.TEXT_TO_VIDEO) { launchSingleTop = true }
                                    },
                                    onOpenImageToVideo = {
                                        navController.navigate(VideoStudioRoutes.IMAGE_TO_VIDEO) { launchSingleTop = true }
                                    },
                                    onOpenStoryboard = {
                                        navController.navigate(VideoStudioRoutes.STORYBOARD) { launchSingleTop = true }
                                    },
                                    onOpenHistory = {
                                        navController.navigate(VideoStudioRoutes.GENERATION_HISTORY) { launchSingleTop = true }
                                    },
                                    onOpenJobProgress = { jobId ->
                                        navController.navigate(VideoStudioRoutes.generationProgress(jobId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenVideoPreview = { genId ->
                                        navController.navigate(VideoStudioRoutes.videoPreview(genId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.TEXT_TO_VIDEO) {
                                TextToVideoScreen(
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onCreatedJob = { jobId ->
                                        navController.navigate(VideoStudioRoutes.generationProgress(jobId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.IMAGE_TO_VIDEO) {
                                ImageToVideoScreen(
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onCreatedJob = { jobId ->
                                        navController.navigate(VideoStudioRoutes.generationProgress(jobId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.STORYBOARD) {
                                StoryboardScreen(
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenJobProgress = { jobId ->
                                        navController.navigate(VideoStudioRoutes.generationProgress(jobId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenVideoPreview = { genId ->
                                        navController.navigate(VideoStudioRoutes.videoPreview(genId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.GENERATION_HISTORY) {
                                GenerationHistoryScreen(
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenProgress = { jobId ->
                                        navController.navigate(VideoStudioRoutes.generationProgress(jobId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenPreview = { genId ->
                                        navController.navigate(VideoStudioRoutes.videoPreview(genId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(
                                route = VideoStudioRoutes.GENERATION_PROGRESS,
                                arguments = listOf(
                                    navArgument(VideoStudioRoutes.GENERATION_ID_ARG) { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val genId = backStackEntry.arguments
                                    ?.getString(VideoStudioRoutes.GENERATION_ID_ARG)
                                    .orEmpty()
                                GenerationProgressScreen(
                                    generationId = genId,
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenPreview = { previewId ->
                                        navController.navigate(VideoStudioRoutes.videoPreview(previewId)) {
                                            popUpTo(VideoStudioRoutes.GENERATION_PROGRESS) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onReplaceWithNewJob = { newId ->
                                        navController.navigate(VideoStudioRoutes.generationProgress(newId)) {
                                            popUpTo(VideoStudioRoutes.GENERATION_PROGRESS) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(
                                route = VideoStudioRoutes.VIDEO_PREVIEW,
                                arguments = listOf(
                                    navArgument(VideoStudioRoutes.GENERATION_ID_ARG) { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val genId = backStackEntry.arguments
                                    ?.getString(VideoStudioRoutes.GENERATION_ID_ARG)
                                    .orEmpty()
                                VideoPreviewScreen(
                                    generationId = genId,
                                    viewModel = videoGenerationViewModel,
                                    onBack = { navController.popBackStack() },
                                    onNavigateTextToVideo = {
                                        navController.navigate(VideoStudioRoutes.TEXT_TO_VIDEO) { launchSingleTop = true }
                                    },
                                    onNavigateImageToVideo = {
                                        navController.navigate(VideoStudioRoutes.IMAGE_TO_VIDEO) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VIDEO_EDITOR) {
                                TimelineEditorScreen(
                                    projectId = null,
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenMediaPicker = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_MEDIA_PICKER) { launchSingleTop = true }
                                    },
                                    onOpenTextEditor = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_TEXT_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenAudioEditor = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_AUDIO_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenClipSettings = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_CLIP_SETTINGS) { launchSingleTop = true }
                                    },
                                    onOpenExport = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_EXPORT) { launchSingleTop = true }
                                    },
                                    onOpenMusicStudio = {
                                        navController.navigate(VideoStudioRoutes.MUSIC_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenAudioMixer = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_MIXER) { launchSingleTop = true }
                                    },
                                    onOpenSubtitleStudio = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) { launchSingleTop = true }
                                    },
                                    onOpenEffectsStudio = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_STUDIO_HOME) { launchSingleTop = true }
                                    },
                                    onOpenFilterLibrary = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_FILTERS) { launchSingleTop = true }
                                    },
                                    onOpenTransitionLibrary = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_TRANSITIONS) { launchSingleTop = true }
                                    },
                                    onOpenAnimationStudio = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_ANIMATION) { launchSingleTop = true }
                                    },
                                    onOpenKeyframeEditor = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_KEYFRAMES) { launchSingleTop = true }
                                    },
                                    onOpenAiAssistant = {
                                        navController.navigate(VideoStudioRoutes.AI_VIDEO_ASSISTANT) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(
                                route = VideoStudioRoutes.VIDEO_EDITOR_PROJECT,
                                arguments = listOf(
                                    navArgument(VideoStudioRoutes.PROJECT_ID_ARG) { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val pid = backStackEntry.arguments
                                    ?.getString(VideoStudioRoutes.PROJECT_ID_ARG)
                                TimelineEditorScreen(
                                    projectId = pid,
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenMediaPicker = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_MEDIA_PICKER) { launchSingleTop = true }
                                    },
                                    onOpenTextEditor = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_TEXT_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenAudioEditor = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_AUDIO_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenClipSettings = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_CLIP_SETTINGS) { launchSingleTop = true }
                                    },
                                    onOpenExport = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_EXPORT) { launchSingleTop = true }
                                    },
                                    onOpenMusicStudio = {
                                        navController.navigate(VideoStudioRoutes.MUSIC_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenAudioMixer = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_MIXER) { launchSingleTop = true }
                                    },
                                    onOpenSubtitleStudio = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) { launchSingleTop = true }
                                    },
                                    onOpenEffectsStudio = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_STUDIO_HOME) { launchSingleTop = true }
                                    },
                                    onOpenFilterLibrary = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_FILTERS) { launchSingleTop = true }
                                    },
                                    onOpenTransitionLibrary = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_TRANSITIONS) { launchSingleTop = true }
                                    },
                                    onOpenAnimationStudio = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_ANIMATION) { launchSingleTop = true }
                                    },
                                    onOpenKeyframeEditor = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_KEYFRAMES) { launchSingleTop = true }
                                    },
                                    onOpenAiAssistant = {
                                        navController.navigate(VideoStudioRoutes.AI_VIDEO_ASSISTANT) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.TIMELINE_MEDIA_PICKER) {
                                TimelineMediaPickerScreen(
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.TIMELINE_TEXT_EDITOR) {
                                TimelineTextEditorScreen(
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.TIMELINE_AUDIO_EDITOR) {
                                TimelineAudioEditorScreen(
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenMusicStudio = {
                                        navController.navigate(VideoStudioRoutes.MUSIC_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenVoiceRecorder = {
                                        navController.navigate(VideoStudioRoutes.VOICE_RECORDING_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenAiVoiceStudio = {
                                        navController.navigate(VideoStudioRoutes.AI_VOICE_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenAudioMixer = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_MIXER) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.TIMELINE_CLIP_SETTINGS) {
                                TimelineClipSettingsScreen(
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenEffectsStudio = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_STUDIO_HOME) { launchSingleTop = true }
                                    },
                                    onOpenAnimationStudio = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_ANIMATION) { launchSingleTop = true }
                                    },
                                    onOpenKeyframeEditor = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_KEYFRAMES) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.TIMELINE_EXPORT) {
                                TimelineExportScreen(
                                    viewModel = timelineEditorViewModel,
                                    exportViewModel = videoExportViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenAudioMixer = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_MIXER) { launchSingleTop = true }
                                    },
                                    subtitleViewModel = subtitleEditorViewModel,
                                    onOpenSubtitleStudio = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) { launchSingleTop = true }
                                    },
                                    onOpenEffectsPreview = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    },
                                    onOpenExportProgress = {
                                        navController.navigate(VideoStudioRoutes.VIDEO_EXPORT_PROGRESS) { launchSingleTop = true }
                                    },
                                    onOpenExportHistory = {
                                        navController.navigate(VideoStudioRoutes.VIDEO_EXPORT_HISTORY) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VIDEO_EXPORT_PROGRESS) {
                                VideoExportProgressScreen(
                                    exportViewModel = videoExportViewModel,
                                    onBackToExportSettings = { navController.popBackStack() },
                                    onReturnToEditor = {
                                        navController.popBackStack()
                                        navController.popBackStack()
                                    },
                                    onReturnToProject = { projectId ->
                                        navController.navigate(VideoStudioRoutes.projectDetails(projectId)) {
                                            popUpTo(VideoStudioRoutes.TIMELINE_EXPORT) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onPlayExportedVideo = {
                                        navController.navigate(VideoStudioRoutes.VIDEO_EXPORT_PLAYER) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VIDEO_EXPORT_HISTORY) {
                                VideoExportHistoryScreen(
                                    exportViewModel = videoExportViewModel,
                                    onBack = { navController.popBackStack() },
                                    onPlayExportedVideo = {
                                        navController.navigate(VideoStudioRoutes.VIDEO_EXPORT_PLAYER) { launchSingleTop = true }
                                    },
                                    onOpenProject = { projectId ->
                                        navController.navigate(VideoStudioRoutes.projectDetails(projectId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VIDEO_EXPORT_PLAYER) {
                                ExportedVideoPlayerScreen(
                                    exportViewModel = videoExportViewModel,
                                    onBack = {
                                        videoExportViewModel.clearActivePlayer()
                                        navController.popBackStack()
                                    }
                                )
                            }

                            // Part 9D: Music Studio & Professional Audio Mixing Destinations
                            composable(VideoStudioRoutes.MUSIC_STUDIO) {
                                MusicStudioScreen(
                                    audioViewModel = audioStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenMusicLibrary = {
                                        navController.navigate(VideoStudioRoutes.MUSIC_LIBRARY) { launchSingleTop = true }
                                    },
                                    onOpenSoundEffects = {
                                        navController.navigate(VideoStudioRoutes.SOUND_EFFECTS_LIBRARY) { launchSingleTop = true }
                                    },
                                    onOpenVoiceRecorder = {
                                        navController.navigate(VideoStudioRoutes.VOICE_RECORDING_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenAiVoice = {
                                        navController.navigate(VideoStudioRoutes.AI_VOICE_STUDIO) { launchSingleTop = true }
                                    },
                                    onOpenAudioMixer = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_MIXER) { launchSingleTop = true }
                                    },
                                    onOpenAudioPicker = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_PICKER) { launchSingleTop = true }
                                    },
                                    onOpenFullPreview = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_PREVIEW) { launchSingleTop = true }
                                    },
                                    onOpenSubtitleStudio = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.MUSIC_LIBRARY) {
                                MusicLibraryScreen(
                                    audioViewModel = audioStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullPreview = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.SOUND_EFFECTS_LIBRARY) {
                                SoundEffectsLibraryScreen(
                                    audioViewModel = audioStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullPreview = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AUDIO_PICKER) {
                                AudioPickerScreen(
                                    audioViewModel = audioStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullPreview = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AUDIO_PREVIEW) {
                                AudioPreviewScreen(
                                    audioViewModel = audioStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onNotify = viewModel::emitSnackbar
                                )
                            }

                            composable(VideoStudioRoutes.AUDIO_MIXER) {
                                AudioMixerScreen(
                                    viewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.VOICE_RECORDING_STUDIO) {
                                VoiceRecordingStudioScreen(
                                    audioViewModel = audioStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullPreview = {
                                        navController.navigate(VideoStudioRoutes.AUDIO_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            val voiceHomeContent: @Composable () -> Unit = {
                                VoiceStudioHomeScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    videoStudioViewModel = videoStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenTextToSpeech = {
                                        navController.navigate(VideoStudioRoutes.VOICE_TEXT_TO_SPEECH) { launchSingleTop = true }
                                    },
                                    onOpenScriptToVoice = {
                                        navController.navigate(VideoStudioRoutes.VOICE_SCRIPT_TO_VOICE) { launchSingleTop = true }
                                    },
                                    onOpenNarrationEditor = {
                                        navController.navigate(VideoStudioRoutes.VOICE_NARRATION_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenVoiceLibrary = {
                                        navController.navigate(VideoStudioRoutes.VOICE_LIBRARY) { launchSingleTop = true }
                                    },
                                    onOpenVoicePreview = {
                                        navController.navigate(VideoStudioRoutes.VOICE_PREVIEW) { launchSingleTop = true }
                                    },
                                    onOpenHistory = {
                                        navController.navigate(VideoStudioRoutes.VOICE_GENERATION_HISTORY) { launchSingleTop = true }
                                    },
                                    onOpenProjectDetails = { projectId ->
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.VOICE_NARRATION_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenSubtitleStudio = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_VOICE_STUDIO) {
                                voiceHomeContent()
                            }

                            composable(VideoStudioRoutes.VOICE_STUDIO_HOME) {
                                voiceHomeContent()
                            }

                            composable(VideoStudioRoutes.VOICE_TEXT_TO_SPEECH) {
                                TextToSpeechScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenVoiceLibrary = {
                                        navController.navigate(VideoStudioRoutes.VOICE_LIBRARY) { launchSingleTop = true }
                                    },
                                    onOpenVoicePreview = {
                                        navController.navigate(VideoStudioRoutes.VOICE_PREVIEW) { launchSingleTop = true }
                                    },
                                    onOpenNarrationEditor = {
                                        navController.navigate(VideoStudioRoutes.VOICE_NARRATION_EDITOR) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VOICE_SCRIPT_TO_VOICE) {
                                ScriptToVoiceScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    videoStudioViewModel = videoStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenVoicePreview = {
                                        navController.navigate(VideoStudioRoutes.VOICE_PREVIEW) { launchSingleTop = true }
                                    },
                                    onOpenNarrationEditor = {
                                        navController.navigate(VideoStudioRoutes.VOICE_NARRATION_EDITOR) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VOICE_LIBRARY) {
                                VoiceLibraryScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenVoicePreview = {
                                        navController.navigate(VideoStudioRoutes.VOICE_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VOICE_PREVIEW) {
                                VoicePreviewScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.VOICE_NARRATION_EDITOR) {
                                NarrationEditorScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    videoStudioViewModel = videoStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenTimelineEditor = { pid ->
                                        if (!pid.isNullOrBlank()) {
                                            navController.navigate(VideoStudioRoutes.timelineEditor(pid)) { launchSingleTop = true }
                                        } else {
                                            navController.navigate(VideoStudioRoutes.VIDEO_EDITOR) { launchSingleTop = true }
                                        }
                                    },
                                    onOpenScriptToVoice = {
                                        navController.navigate(VideoStudioRoutes.VOICE_SCRIPT_TO_VOICE) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.VOICE_GENERATION_HISTORY) {
                                VoiceGenerationHistoryScreen(
                                    voiceViewModel = voiceStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenVoicePreview = {
                                        navController.navigate(VideoStudioRoutes.VOICE_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            // Part 9F: Subtitle Studio, Auto Captions & Multilingual Subtitles Destinations
                            composable(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) {
                                SubtitleStudioHomeScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    videoStudioViewModel = videoStudioViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    voiceViewModel = voiceStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenAutoCaptions = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_AUTO_CAPTION) { launchSingleTop = true }
                                    },
                                    onOpenManualEditor = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenTranslation = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_TRANSLATION) { launchSingleTop = true }
                                    },
                                    onOpenStyles = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STYLE) { launchSingleTop = true }
                                    },
                                    onOpenTimeline = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_TIMELINE) { launchSingleTop = true }
                                    },
                                    onOpenImportSrt = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_SRT_IMPORT) { launchSingleTop = true }
                                    },
                                    onOpenExportSrt = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_SRT_EXPORT) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_AUTO_CAPTION) {
                                AutoCaptionScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenEditor = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenManualImportSrt = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_SRT_IMPORT) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_EDITOR) {
                                SubtitleEditorScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenTranslation = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_TRANSLATION) { launchSingleTop = true }
                                    },
                                    onOpenStyles = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STYLE) { launchSingleTop = true }
                                    },
                                    onOpenAnimation = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_ANIMATION) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_TRANSLATION) {
                                SubtitleTranslationScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_STYLE) {
                                SubtitleStyleScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_TIMELINE) {
                                SubtitleTimelineScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_SRT_IMPORT) {
                                SrtImportScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onImported = {
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_EDITOR) {
                                            popUpTo(VideoStudioRoutes.SUBTITLE_SRT_IMPORT) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.SUBTITLE_SRT_EXPORT) {
                                SrtExportScreen(
                                    subtitleViewModel = subtitleEditorViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenVideoExport = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_EXPORT) { launchSingleTop = true }
                                    },
                                    onNotify = viewModel::emitSnackbar
                                )
                            }

                            // Part 9G: Video Effects, Filters, Transitions & Animation Studio Destinations
                            composable(VideoStudioRoutes.EFFECTS_STUDIO_HOME) {
                                EffectsStudioHomeScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onNavigateRoute = { route ->
                                        navController.navigate(route) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_COLOR_CORRECTION) {
                                ColorCorrectionScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_FILTERS) {
                                FilterLibraryScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_VISUAL) {
                                VisualEffectsScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_TRANSITIONS) {
                                TransitionLibraryScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_ANIMATION) {
                                AnimationScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_KEYFRAMES) {
                                KeyframeEditorScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_PREVIEW) {
                                EffectPreviewScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenColorCorrection = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_COLOR_CORRECTION) { launchSingleTop = true }
                                    },
                                    onOpenExport = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_EXPORT) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.EFFECTS_PRESETS) {
                                PresetManagerScreen(
                                    timelineViewModel = timelineEditorViewModel,
                                    effectsViewModel = effectsStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenFullCompare = {
                                        navController.navigate(VideoStudioRoutes.EFFECTS_PREVIEW) { launchSingleTop = true }
                                    }
                                )
                            }

                            // Part 9H: AI Video Editing Assistant & Natural Language Editing Destinations
                            composable(VideoStudioRoutes.AI_VIDEO_ASSISTANT) {
                                AiVideoAssistantHomeScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onVoicePromptClick = ::launchAiAssistantVoicePrompt,
                                    onOpenPromptInput = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PROMPT_INPUT) { launchSingleTop = true }
                                    },
                                    onOpenPlan = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PLAN) { launchSingleTop = true }
                                    },
                                    onOpenHistory = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_HISTORY) { launchSingleTop = true }
                                    },
                                    onOpenError = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_ERROR) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_PROMPT_INPUT) {
                                AiEditPromptInputScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onVoicePromptClick = ::launchAiAssistantVoicePrompt,
                                    onPlanGenerated = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PLAN) { launchSingleTop = true }
                                    },
                                    onError = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_ERROR) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_PLAN) {
                                AiEditPlanScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    onBack = { navController.popBackStack() },
                                    onPreviewPlan = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PLAN_PREVIEW) { launchSingleTop = true }
                                    },
                                    onOpenApproveScreen = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_APPROVE_CHANGES) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_PLAN_PREVIEW) {
                                AiEditPlanPreviewScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onProceedToApprove = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_APPROVE_CHANGES) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_APPROVE_CHANGES) {
                                AiEditApproveChangesScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    onBack = { navController.popBackStack() },
                                    onStartApplying = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_APPLYING_CHANGES) { launchSingleTop = true }
                                    },
                                    onCompleted = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_RESULTS) {
                                            popUpTo(VideoStudioRoutes.AI_EDIT_APPLYING_CHANGES) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onError = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_ERROR) {
                                            popUpTo(VideoStudioRoutes.AI_EDIT_APPLYING_CHANGES) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_APPLYING_CHANGES) {
                                AiEditApplyingChangesScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    onCancelAndBack = { navController.popBackStack() }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_RESULTS) {
                                AiEditResultsScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenTimelineEditor = {
                                        navController.navigate(VideoStudioRoutes.VIDEO_EDITOR) { launchSingleTop = true }
                                    },
                                    onOpenExport = {
                                        navController.navigate(VideoStudioRoutes.TIMELINE_EXPORT) { launchSingleTop = true }
                                    },
                                    onOpenHistory = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_HISTORY) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_HISTORY) {
                                AiEditHistoryScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenPlanForReapply = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PLAN) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(VideoStudioRoutes.AI_EDIT_ERROR) {
                                AiEditErrorScreen(
                                    assistantViewModel = aiVideoAssistantViewModel,
                                    timelineViewModel = timelineEditorViewModel,
                                    onBack = { navController.popBackStack() },
                                    onPlanReady = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PLAN) {
                                            popUpTo(VideoStudioRoutes.AI_EDIT_ERROR) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenPromptInput = {
                                        navController.navigate(VideoStudioRoutes.AI_EDIT_PROMPT_INPUT) {
                                            popUpTo(VideoStudioRoutes.AI_EDIT_ERROR) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            val placeholderWorkflows = listOf(
                                VideoStudioRoutes.SCRIPT_TO_VIDEO to VideoProjectType.SCRIPT_TO_VIDEO,
                                VideoStudioRoutes.PHOTO_SLIDESHOW to VideoProjectType.PHOTO_SLIDESHOW
                            )
                            placeholderWorkflows.forEach { (route, workflowType) ->
                                composable(route) {
                                    VideoFeaturePlaceholderScreen(
                                        projectType = workflowType,
                                        videoStudioViewModel = videoStudioViewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenMyProjects = {
                                            navController.navigate(VideoStudioRoutes.MY_PROJECTS) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenProjectDetails = { projectId ->
                                            navController.navigate(VideoStudioRoutes.projectDetails(projectId)) {
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }
                            }

                            composable(VideoStudioRoutes.MY_PROJECTS) {
                                MyVideoProjectsScreen(
                                    videoStudioViewModel = videoStudioViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenProjectDetails = { projectId ->
                                        navController.navigate(VideoStudioRoutes.projectDetails(projectId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(
                                route = VideoStudioRoutes.PROJECT_DETAILS,
                                arguments = listOf(
                                    navArgument(VideoStudioRoutes.PROJECT_ID_ARG) { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val projectId = backStackEntry.arguments
                                    ?.getString(VideoStudioRoutes.PROJECT_ID_ARG)
                                    .orEmpty()
                                val projGensFlow = remember(projectId) {
                                    videoGenerationViewModel.observeProjectGenerations(projectId)
                                }
                                val projGens by projGensFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                                VideoProjectDetailsScreen(
                                    projectId = projectId,
                                    videoStudioViewModel = videoStudioViewModel,
                                    projectGenerations = projGens,
                                    onOpenGeneration = { record ->
                                        if (record.status == VideoJobStatus.COMPLETED) {
                                            navController.navigate(VideoStudioRoutes.videoPreview(record.generationId)) {
                                                launchSingleTop = true
                                            }
                                        } else {
                                            navController.navigate(VideoStudioRoutes.generationProgress(record.generationId)) {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onOpenTimelineEditor = {
                                        navController.navigate(VideoStudioRoutes.timelineEditor(projectId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenMusicStudio = {
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.MUSIC_STUDIO) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenAudioMixer = {
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.AUDIO_MIXER) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenVoiceStudio = {
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.VOICE_STUDIO_HOME) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenSubtitleStudio = {
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenEffectsStudio = {
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.EFFECTS_STUDIO_HOME) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenAiAssistant = {
                                        timelineEditorViewModel.openProjectOrLatest(projectId)
                                        navController.navigate(VideoStudioRoutes.AI_VIDEO_ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onBack = { navController.popBackStack() },
                                    onNavigateWorkflow = { route ->
                                        videoGenerationViewModel.selectProject(projectId)
                                        navController.navigate(route) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }

                        composable(AppRoute.VOICE.route) {
                            VoiceScreen(
                                initialMode = voiceSubMode,
                                onRunDemoTask = viewModel::executeToolPreview,
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.MUSIC.route) {
                            MusicScreen(
                                onRunDemoTask = viewModel::executeToolPreview,
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.RESEARCH.route) {
                            ResearchStudioHost(
                                researchViewModel = researchStudioViewModel,
                                initialSubMode = researchSubMode,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                }
                            )
                        }

                        composable(AppRoute.CODING.route) {
                            CodingStudioHost(
                                codingViewModel = codingStudioViewModel,
                                initialSubMode = codingSubMode,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                }
                            )
                        }

                        composable(AppRoute.WRITING.route) {
                            WritingStudioHost(
                                writingViewModel = writingStudioViewModel,
                                initialSubMode = writingSubMode,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                },
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.STUDY.route) {
                            val analyzedState by fileAnalysisStudioViewModel.uiState.collectAsStateWithLifecycle()
                            StudyStudioHost(
                                studyViewModel = studyStudioViewModel,
                                recentAnalyzedFiles = analyzedState.uploadedFiles,
                                initialSubMode = studySubMode,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                },
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.PRODUCTIVITY.route) {
                            ProductivityStudioHost(
                                productivityViewModel = productivityStudioViewModel,
                                initialSubMode = productivitySubMode,
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.WORKSPACE.route) {
                            WorkspaceStudioHost(
                                workspaceViewModel = workspaceHubViewModel,
                                initialSubMode = workspaceSubMode,
                                onOpenStudio = { target ->
                                    workspaceHubViewModel.recordActivity(
                                        actionType = WorkspaceActivityType.STUDIO_USED,
                                        targetType = "studio",
                                        targetId = target.id,
                                        title = "Opened ${target.title}",
                                        studioId = target.id
                                    )
                                    when (target) {
                                        StudioShortcutTarget.CHAT -> navigateTo(AppRoute.HOME)
                                        StudioShortcutTarget.IMAGE -> {
                                            imageSubMode = null
                                            navigateTo(AppRoute.IMAGE_GEN)
                                        }
                                        StudioShortcutTarget.VIDEO -> openVideoStudio(null)
                                        StudioShortcutTarget.VOICE -> {
                                            voiceSubMode = "VoiceChat"
                                            navigateTo(AppRoute.VOICE)
                                        }
                                        StudioShortcutTarget.RESEARCH -> {
                                            researchSubMode = "Deep"
                                            navigateTo(AppRoute.RESEARCH)
                                        }
                                        StudioShortcutTarget.CODING -> {
                                            codingSubMode = "Generate"
                                            navigateTo(AppRoute.CODING)
                                        }
                                        StudioShortcutTarget.TRANSLATION -> {
                                            translatorSubMode = null
                                            navigateTo(AppRoute.TRANSLATOR)
                                        }
                                        StudioShortcutTarget.FILE_ANALYSIS -> {
                                            fileSubMode = null
                                            navigateTo(AppRoute.FILE_ANALYSIS)
                                        }
                                        StudioShortcutTarget.WRITING -> {
                                            writingSubMode = null
                                            navigateTo(AppRoute.WRITING)
                                        }
                                        StudioShortcutTarget.STUDY -> {
                                            studySubMode = null
                                            navigateTo(AppRoute.STUDY)
                                        }
                                        StudioShortcutTarget.PRODUCTIVITY -> {
                                            productivitySubMode = null
                                            navigateTo(AppRoute.PRODUCTIVITY)
                                        }
                                    }
                                },
                                onOpenSearchResultInStudio = { sourceId, itemType ->
                                    when (itemType) {
                                        WorkspaceItemType.CHAT -> {
                                            sourceId.toLongOrNull()?.let { openConversationAndGoChat(it) }
                                                ?: navigateTo(AppRoute.HISTORY)
                                        }
                                        WorkspaceItemType.IMAGE -> {
                                            imageSubMode = null
                                            navigateTo(AppRoute.IMAGE_GEN)
                                        }
                                        WorkspaceItemType.VIDEO -> {
                                            if (sourceId.isNotBlank()) {
                                                openVideoStudio(VideoStudioRoutes.projectDetails(sourceId))
                                            } else {
                                                openVideoStudio(null)
                                            }
                                        }
                                        WorkspaceItemType.RESEARCH -> {
                                            val match = liveResearchState.historyProjects.firstOrNull { it.id == sourceId }
                                            if (match != null) {
                                                researchStudioViewModel.openHistoryProject(match)
                                            }
                                            navigateTo(AppRoute.RESEARCH)
                                        }
                                        WorkspaceItemType.CODING -> navigateTo(AppRoute.CODING)
                                        WorkspaceItemType.TRANSLATION -> navigateTo(AppRoute.TRANSLATOR)
                                        WorkspaceItemType.DOCUMENT -> {
                                            val match = liveFileAnalysisState.uploadedFiles.firstOrNull { it.id == sourceId }
                                            if (match != null) {
                                                fileAnalysisStudioViewModel.selectFile(match.id, openViewer = true)
                                            }
                                            navigateTo(AppRoute.FILE_ANALYSIS)
                                        }
                                        WorkspaceItemType.WRITING -> {
                                            val doc = liveWritingState.documents.firstOrNull { it.id == sourceId }
                                            if (doc != null) {
                                                writingStudioViewModel.openInEditor(
                                                    title = doc.title,
                                                    content = doc.content,
                                                    toolType = doc.toolType,
                                                    tone = doc.tone,
                                                    documentId = doc.id,
                                                    remoteId = doc.remoteId
                                                )
                                                writingSubMode = "editor"
                                            }
                                            navigateTo(AppRoute.WRITING)
                                        }
                                        WorkspaceItemType.NOTE -> navigateTo(AppRoute.PRODUCTIVITY)
                                        WorkspaceItemType.PROJECT -> navigateTo(AppRoute.WORKSPACE)
                                    }
                                },
                                onTransferToWriting = { title, content, toolTypeWire ->
                                    writingStudioViewModel.openInEditor(
                                        title = title,
                                        content = content,
                                        toolType = WritingToolType.fromWire(toolTypeWire)
                                    )
                                    writingSubMode = "editor"
                                    workspaceHubViewModel.recordActivity(
                                        actionType = WorkspaceActivityType.ITEM_TRANSFERRED,
                                        targetType = "writing",
                                        targetId = title,
                                        title = "Sent \"$title\" to Writing Studio",
                                        studioId = "writing"
                                    )
                                    navigateTo(AppRoute.WRITING)
                                },
                                onTransferToFileAnalysis = { fileId ->
                                    val found = liveFileAnalysisState.uploadedFiles.firstOrNull { it.id == fileId }
                                    if (found != null) {
                                        fileAnalysisStudioViewModel.selectFile(found.id, openViewer = true)
                                    }
                                    fileSubMode = "viewer"
                                    workspaceHubViewModel.recordActivity(
                                        actionType = WorkspaceActivityType.ITEM_TRANSFERRED,
                                        targetType = "file",
                                        targetId = fileId,
                                        title = "Opened file in File Analysis Studio",
                                        studioId = "file_analysis"
                                    )
                                    navigateTo(AppRoute.FILE_ANALYSIS)
                                },
                                onTransferToVideoScript = { promptText ->
                                    videoGenerationViewModel.updateTextPrompt(promptText)
                                    workspaceHubViewModel.recordActivity(
                                        actionType = WorkspaceActivityType.ITEM_TRANSFERRED,
                                        targetType = "video",
                                        targetId = "text_to_video",
                                        title = "Sent script/summary to AI Video Studio",
                                        studioId = "video"
                                    )
                                    openVideoStudio(VideoStudioRoutes.TEXT_TO_VIDEO)
                                },
                                onPickProjectCoverPhoto = { pid ->
                                    pendingCoverProjectId = pid
                                    workspaceCoverPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.FILE_ANALYSIS.route) {
                            FileAnalysisStudioHost(
                                fileAnalysisViewModel = fileAnalysisStudioViewModel,
                                initialSubMode = fileSubMode,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                },
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.TRANSLATOR.route) {
                            TranslationStudioHost(
                                translationViewModel = translationStudioViewModel,
                                defaultTargetLanguageCode = settings.aiResponseLanguageCode,
                                initialSubMode = translatorSubMode,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.emitSnackbar("Copied to clipboard")
                                },
                                onNotify = viewModel::emitSnackbar
                            )
                        }

                        composable(AppRoute.SUBSCRIPTION.route) {
                            SubscriptionStudioHost(
                                viewModel = subscriptionViewModel,
                                strings = strings,
                                onNavigateBack = {
                                    if (!navController.popBackStack()) {
                                        navigateTo(AppRoute.HOME)
                                    }
                                }
                            )
                        }

                        composable(AppRoute.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                onOpenAppLanguagePicker = onOpenAppLanguagePicker,
                                onOpenAiLanguagePicker = onOpenAiLanguagePicker,
                                onThemeModeChange = viewModel::setThemeMode,
                                onNotificationsChange = viewModel::setNotificationsEnabled,
                                onStreamTypingChange = viewModel::setStreamTypingEnabled,
                                onSaveHistoryChange = viewModel::setSaveChatHistory,
                                onFreeDailyLimitChange = viewModel::setFreeDailyLimit,
                                onClearAllHistory = viewModel::clearAllHistory,
                                onNavigate = { navigateTo(it) }
                            )
                        }

                        composable(AppRoute.LANGUAGE_SETTINGS.route) {
                            LanguageSelectionScreen(
                                settings = settings,
                                onSelectAppLanguage = viewModel::setAppLanguage,
                                onSelectFallbackLanguage = viewModel::setFallbackLanguage
                            )
                        }

                        composable(AppRoute.HELP_SUPPORT.route) {
                            HelpSupportScreen(
                                onOpenSettings = { navigateTo(AppRoute.SETTINGS) },
                                appLanguageCode = settings.appLanguageCode,
                                supportViewModel = supportViewModel
                            )
                        }

                        composable(AppRoute.ADMIN_DASHBOARD.route) {
                            AdminDashboardHost(
                                viewModel = adminDashboardViewModel,
                                onNavigateBack = {
                                    if (!navController.popBackStack()) {
                                        navigateTo(AppRoute.HOME)
                                    }
                                }
                            )
                        }

                        composable(AppRoute.NOTIFICATIONS.route) {
                            NotificationCenterHost(
                                viewModel = notificationViewModel,
                                onOpenSettings = { navigateTo(AppRoute.NOTIFICATION_SETTINGS) },
                                onNavigateByActionRoute = { actionRoute ->
                                    when (actionRoute.lowercase()) {
                                        "subscription", "payment" -> navigateTo(AppRoute.SUBSCRIPTION)
                                        "image" -> navigateTo(AppRoute.IMAGE_GEN)
                                        "video" -> openVideoStudio(null)
                                        "voice" -> navigateTo(AppRoute.VOICE)
                                        "research" -> navigateTo(AppRoute.RESEARCH)
                                        "coding" -> navigateTo(AppRoute.CODING)
                                        "writing" -> navigateTo(AppRoute.WRITING)
                                        "study" -> navigateTo(AppRoute.STUDY)
                                        "productivity" -> navigateTo(AppRoute.PRODUCTIVITY)
                                        "file_analysis" -> navigateTo(AppRoute.FILE_ANALYSIS)
                                        "workspace" -> navigateTo(AppRoute.WORKSPACE)
                                        "admin" -> navigateTo(AppRoute.ADMIN_DASHBOARD)
                                        "help_support", "support" -> {
                                            supportViewModel.selectTab(com.example.support.SupportTab.TICKETS)
                                            navigateTo(AppRoute.HELP_SUPPORT)
                                        }
                                        "notification_settings", "settings" -> navigateTo(AppRoute.NOTIFICATION_SETTINGS)
                                        else -> notificationViewModel.refreshAll(triggerOsAlertsForNewUnread = false)
                                    }
                                },
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navigateTo(AppRoute.HOME)
                                    }
                                }
                            )
                        }

                        composable(AppRoute.NOTIFICATION_SETTINGS.route) {
                            NotificationSettingsHost(
                                viewModel = notificationViewModel,
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navigateTo(AppRoute.NOTIFICATIONS)
                                    }
                                }
                            )
                        }

                        composable(AppRoute.PRIVACY_CENTER.route) {
                            val clearAllSessionCaches: () -> Unit = {
                                viewModel.onUserSignedOut()
                                imageStudioViewModel.onUserSignedOut()
                                videoStudioViewModel.onUserSignedOut()
                                videoGenerationViewModel.onUserSignedOut()
                                timelineEditorViewModel.onUserSignedOut()
                                audioStudioViewModel.onUserSignedOut()
                                voiceStudioViewModel.onUserSignedOut()
                                subtitleEditorViewModel.onUserSignedOut()
                                effectsStudioViewModel.onUserSignedOut()
                                aiVideoAssistantViewModel.onUserSignedOut()
                                videoExportViewModel.onUserSignedOut()
                                researchStudioViewModel.onUserSignedOut()
                                codingStudioViewModel.onUserSignedOut()
                                translationStudioViewModel.onUserSignedOut()
                                fileAnalysisStudioViewModel.onUserSignedOut()
                                writingStudioViewModel.onUserSignedOut()
                                studyStudioViewModel.onUserSignedOut()
                                productivityStudioViewModel.onUserSignedOut()
                                workspaceHubViewModel.onUserSignedOut()
                                supportViewModel.resetOnSignOut()
                            }
                            PrivacyCenterHost(
                                securityViewModel = securityViewModel,
                                authUser = authState.user,
                                localConversationCount = allConversations.size,
                                onClearLocalChats = { viewModel.clearAllHistory() },
                                onSignOutCurrentDevice = {
                                    authViewModel.signOut(context) { clearAllSessionCaches() }
                                },
                                onProceedFirebaseDelete = {
                                    authViewModel.deleteAccount(context) { clearAllSessionCaches() }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isExpandedScreen) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet { drawerBody() }
                }
            ) {
                appScaffold()
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet { drawerBody() }
                }
            ) {
                appScaffold()
            }
        }
    }
}
