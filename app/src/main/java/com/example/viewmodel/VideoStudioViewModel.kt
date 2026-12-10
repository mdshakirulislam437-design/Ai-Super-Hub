package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.service.FirestoreService
import com.example.video.VideoAspectRatio
import com.example.video.VideoExportSettings
import com.example.video.VideoProject
import com.example.video.VideoProjectRepository
import com.example.video.VideoProjectStatus
import com.example.video.VideoProjectType
import com.example.video.VideoStudioPreferences
import com.example.video.VideoSyncStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VideoStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val firestoreService = FirestoreService(application)
    private val repository = VideoProjectRepository(
        context = application,
        dao = database.videoProjectDao(),
        firestoreService = firestoreService
    )

    private val _ownerId = MutableStateFlow("")
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow<VideoProjectStatus?>(null)
    val statusFilter: StateFlow<VideoProjectStatus?> = _statusFilter.asStateFlow()

    private val _preferences = MutableStateFlow(VideoStudioPreferences())
    val preferences: StateFlow<VideoStudioPreferences> = _preferences.asStateFlow()

    val syncStatus: StateFlow<VideoSyncStatus> = repository.syncStatus

    val allProjects: StateFlow<List<VideoProject>> = _ownerId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else repository.observeProjects(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentProjects: StateFlow<List<VideoProject>> = allProjects
        .combine(_ownerId) { list, _ -> list.take(5) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredProjects: StateFlow<List<VideoProject>> = combine(
        allProjects,
        _searchQuery,
        _statusFilter
    ) { projects, query, status ->
        val q = query.trim().lowercase()
        projects.filter { project ->
            val matchesStatus = status == null || project.projectStatus == status
            val matchesQuery = q.isEmpty() ||
                project.title.lowercase().contains(q) ||
                project.projectType.wireId.replace('_', ' ').contains(q)
            matchesStatus && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun onUserAuthenticated(uid: String) {
        if (_ownerId.value != uid) {
            _ownerId.value = uid
            viewModelScope.launch {
                repository.syncWithCloud(uid)
            }
        }
    }

    fun onUserSignedOut() {
        _ownerId.value = ""
        _searchQuery.value = ""
        _statusFilter.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(status: VideoProjectStatus?) {
        _statusFilter.value = status
    }

    fun updatePreferences(
        aspectRatio: VideoAspectRatio = _preferences.value.defaultAspectRatio,
        resolution: String = _preferences.value.defaultResolution,
        fps: Int = _preferences.value.defaultFps
    ) {
        _preferences.value = VideoStudioPreferences(
            defaultAspectRatio = aspectRatio,
            defaultResolution = resolution,
            defaultFps = fps
        )
    }

    fun observeProjectById(projectId: String) = _ownerId.flatMapLatest { uid ->
        if (uid.isBlank() || projectId.isBlank()) flowOf(null)
        else repository.observeProject(uid, projectId)
    }

    fun createProject(
        title: String,
        projectType: VideoProjectType,
        aspectRatio: VideoAspectRatio = _preferences.value.defaultAspectRatio,
        toastMessage: String = "Project draft created",
        onCreated: (VideoProject) -> Unit = {}
    ) {
        val uid = _ownerId.value
        if (uid.isBlank()) return
        val prefs = _preferences.value
        viewModelScope.launch {
            repository.createProject(
                ownerId = uid,
                title = title,
                projectType = projectType,
                aspectRatio = aspectRatio,
                exportSettings = VideoExportSettings(
                    resolution = prefs.defaultResolution,
                    fps = prefs.defaultFps,
                    format = "mp4"
                )
            ).onSuccess { created ->
                _events.tryEmit(toastMessage)
                onCreated(created)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Unable to create project")
            }
        }
    }

    fun saveUnsavedDraft(project: VideoProject) {
        val uid = _ownerId.value
        if (uid.isBlank() || project.ownerId != uid) return
        viewModelScope.launch {
            repository.saveUnsavedDraft(project)
        }
    }

    fun saveProjectChanges(project: VideoProject, toastMessage: String = "Project changes saved") {
        val uid = _ownerId.value
        if (uid.isBlank() || project.ownerId != uid) return
        viewModelScope.launch {
            repository.saveProject(project)
                .onSuccess { _events.tryEmit(toastMessage) }
                .onFailure { _events.tryEmit(it.message ?: "Unable to save project") }
        }
    }

    fun renameProject(
        projectId: String,
        newTitle: String,
        toastMessage: String = "Project renamed"
    ) {
        val uid = _ownerId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.renameProject(uid, projectId, newTitle)
                .onSuccess { _events.tryEmit(toastMessage) }
                .onFailure { _events.tryEmit(it.message ?: "Unable to rename project") }
        }
    }

    fun duplicateProject(
        project: VideoProject,
        copySuffix: String = "Copy",
        toastMessage: String = "Project duplicated"
    ) {
        val uid = _ownerId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.duplicateProject(uid, project, copySuffix)
                .onSuccess { _events.tryEmit(toastMessage) }
                .onFailure { _events.tryEmit(it.message ?: "Unable to duplicate project") }
        }
    }

    fun deleteProject(
        projectId: String,
        toastMessage: String = "Project deleted",
        onDeleted: () -> Unit = {}
    ) {
        val uid = _ownerId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.deleteProject(uid, projectId)
                .onSuccess {
                    _events.tryEmit(toastMessage)
                    onDeleted()
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to delete project") }
        }
    }

    fun syncNow() {
        val uid = _ownerId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.syncWithCloud(uid)
        }
    }
}
