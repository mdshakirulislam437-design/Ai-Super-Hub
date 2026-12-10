package com.example.workspace

import com.squareup.moshi.Moshi
import java.util.UUID

enum class WorkspaceSection(val wireId: String, val title: String) {
    HOME("home", "Workspace Home"),
    PROJECTS("projects", "My Projects"),
    PROJECT_DETAILS("project_details", "Project Details"),
    PROJECT_ASSISTANT("assistant", "AI Project Assistant"),
    SEARCH("search", "Universal Search"),
    ACTIVITY("activity", "Recent Activity"),
    FAVORITES("favorites", "Favorites"),
    SAVED_ITEMS("saved", "Saved Items"),
    FOLDERS("folders", "Folder Manager"),
    SETTINGS("settings", "Workspace Settings");

    companion object {
        fun fromWire(value: String?): WorkspaceSection =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: HOME
    }
}

enum class WorkspaceKind(val wireId: String, val label: String) {
    PERSONAL("personal", "Personal"),
    PROJECT("project", "Project")
}

enum class WorkspaceViewMode(val wireId: String, val label: String) {
    GRID("grid", "Grid"),
    LIST("list", "List")
}

enum class WorkspaceSortBy(val wireId: String, val label: String) {
    DATE("date", "Date"),
    NAME("name", "Name"),
    TYPE("type", "Category")
}

enum class ProjectVisibility(val wireId: String, val label: String) {
    PRIVATE("private", "Private (Owner Only)"),
    COLLABORATORS("collaborators", "Invited Collaborators")
}

enum class CollaboratorRole(val wireId: String, val label: String) {
    OWNER("owner", "Owner"),
    EDITOR("editor", "Editor"),
    VIEWER("viewer", "Viewer")
}

enum class CollaboratorStatus(val wireId: String) {
    INVITED("invited"),
    ACTIVE("active"),
    REVOKED("revoked")
}

enum class WorkspaceItemType(val wireId: String, val label: String) {
    CHAT("chat", "Chats"),
    PROJECT("project", "Projects"),
    DOCUMENT("document", "Documents"),
    WRITING("writing", "Writing"),
    RESEARCH("research", "Research"),
    IMAGE("image", "Images"),
    VIDEO("video", "Videos"),
    CODING("coding", "Coding"),
    TRANSLATION("translation", "Translations"),
    NOTE("note", "Notes")
}

enum class WorkspaceActivityType(val wireId: String, val label: String) {
    PROJECT_OPENED("project_opened", "Project"),
    STUDIO_USED("studio_used", "Studio"),
    DOCUMENT_EDITED("document_edited", "Document"),
    AI_GENERATED("ai_generated", "AI Output"),
    ITEM_SAVED("item_saved", "Saved"),
    ITEM_TRANSFERRED("item_transferred", "Transfer")
}

enum class WorkspaceAssistantMode(val wireId: String, val label: String) {
    SUMMARIZE_ACTIVITY("summarize_activity", "Summarize Activity"),
    EXPLAIN_DOCUMENTS("explain_documents", "Explain Docs"),
    QA_CONTENT("qa_content", "Q&A Project"),
    SUGGEST_TASKS("suggest_tasks", "Suggest Tasks"),
    ORGANIZE_NOTES("organize_notes", "Organize Notes"),
    FIND_RELATED("find_related", "Find Related"),
    NEXT_STEPS("next_steps", "Next Steps")
}

enum class StudioShortcutTarget(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String
) {
    CHAT("chat", "AI Chat", "Multi-provider assistant & tools", "Chat"),
    IMAGE("image", "AI Image Studio", "Generate, edit & analyze art", "Image"),
    VIDEO("video", "AI Video Studio", "Text/image to video & editor", "Video"),
    VOICE("voice", "AI Voice Studio", "Speech, TTS & audio workflows", "Voice"),
    RESEARCH("research", "AI Research Studio", "Deep research, sources & briefs", "Research"),
    CODING("coding", "AI Coding Studio", "Code gen, review, SQL & debug", "Code"),
    TRANSLATION("translation", "AI Translation Studio", "Text, docs, OCR & voice", "Translate"),
    FILE_ANALYSIS("file_analysis", "AI File Analysis", "PDF, DOCX, XLSX, PPTX & OCR", "Files"),
    WRITING("writing", "AI Writing Studio", "Articles, blogs, CV & editor", "Writing"),
    STUDY("study", "AI Study Studio", "Notes, quizzes, flashcards & drills", "Study"),
    PRODUCTIVITY("productivity", "AI Productivity", "Tasks, planners, calendar & goals", "Plan")
}

data class WorkspaceContainer(
    val id: String = "ws_personal_${UUID.randomUUID().toString().take(6)}",
    val ownerId: String = "",
    val name: String = "My Personal Workspace",
    val kind: WorkspaceKind = WorkspaceKind.PERSONAL,
    val description: String = "Private workspace for your AI projects, studios, and saved materials.",
    val isArchived: Boolean = false,
    val privacyMode: String = "private",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceFolder(
    val id: String = "fld_${UUID.randomUUID().toString().take(8)}",
    val workspaceId: String = "",
    val ownerId: String = "",
    val parentFolderId: String? = null,
    val name: String = "",
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceCollaborator(
    val id: String = "col_${UUID.randomUUID().toString().take(8)}",
    val email: String = "",
    val role: CollaboratorRole = CollaboratorRole.VIEWER,
    val status: CollaboratorStatus = CollaboratorStatus.INVITED,
    val invitedBy: String = "",
    val invitedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceLinkedItem(
    val id: String = "lnk_${UUID.randomUUID().toString().take(8)}",
    val itemType: WorkspaceItemType = WorkspaceItemType.DOCUMENT,
    val sourceId: String = "",
    val title: String = "",
    val preview: String = "",
    val secureRef: String = "",
    val sizeBytes: Long = 0L,
    val folderId: String? = null,
    val isFavorite: Boolean = false,
    val addedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceProjectNote(
    val id: String = "pnote_${UUID.randomUUID().toString().take(8)}",
    val title: String = "",
    val content: String = "",
    val folderName: String = "General",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceProjectTask(
    val id: String = "ptask_${UUID.randomUUID().toString().take(8)}",
    val title: String = "",
    val completed: Boolean = false,
    val priority: String = "medium",
    val dueDate: String = ""
)

data class WorkspaceProject(
    val id: String = "wproj_${UUID.randomUUID().toString().take(8)}",
    val workspaceId: String = "",
    val ownerId: String = "",
    val folderId: String? = null,
    val name: String = "",
    val description: String = "",
    val category: String = "General",
    val coverImageRef: String? = null,
    val isArchived: Boolean = false,
    val isFavorite: Boolean = false,
    val visibility: ProjectVisibility = ProjectVisibility.PRIVATE,
    val collaborators: List<WorkspaceCollaborator> = emptyList(),
    val linkedItems: List<WorkspaceLinkedItem> = emptyList(),
    val notes: List<WorkspaceProjectNote> = emptyList(),
    val tasks: List<WorkspaceProjectTask> = emptyList(),
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceSavedItem(
    val id: String = "sav_${UUID.randomUUID().toString().take(8)}",
    val ownerId: String = "",
    val category: String = "General",
    val itemType: WorkspaceItemType = WorkspaceItemType.WRITING,
    val sourceId: String = "",
    val title: String = "",
    val contentPreview: String = "",
    val secureRef: String = "",
    val sizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val projectId: String? = null,
    val folderId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class WorkspaceActivityRecord(
    val id: String = "act_${UUID.randomUUID().toString().take(8)}",
    val ownerId: String = "",
    val actionType: WorkspaceActivityType = WorkspaceActivityType.PROJECT_OPENED,
    val targetType: String = "",
    val targetId: String = "",
    val title: String = "",
    val studioId: String = "workspace",
    val timestampMillis: Long = System.currentTimeMillis()
)

data class WorkspaceSettingsPrefs(
    val workspaceName: String = "AI Super Hub Workspace",
    val defaultView: WorkspaceViewMode = WorkspaceViewMode.GRID,
    val defaultSort: WorkspaceSortBy = WorkspaceSortBy.DATE,
    val privateByDefault: Boolean = true,
    val allowPublicSharing: Boolean = false,
    val autoTrackActivity: Boolean = true,
    val showArchivedByDefault: Boolean = false
)

data class WorkspaceCapabilitiesUiState(
    val aiAssistantAvailable: Boolean = false,
    val backendConfigured: Boolean = false,
    val collaborationReady: Boolean = false,
    val publicSharingDefault: Boolean = false,
    val limitationsNote: String = "Workspaces, folders, local search, favorites, and cross-studio links work offline per user. AI Project Assistant requires a configured backend AI provider."
)

data class AssistantSuggestedTask(
    val title: String,
    val priority: String = "medium",
    val rationale: String = ""
)

data class AssistantNoteGroup(
    val folderName: String,
    val noteTitles: List<String> = emptyList()
)

data class WorkspaceAssistantResult(
    val mode: WorkspaceAssistantMode = WorkspaceAssistantMode.QA_CONTENT,
    val provider: String = "",
    val model: String = "",
    val answer: String = "",
    val suggestedTasks: List<AssistantSuggestedTask> = emptyList(),
    val organizedNoteFolders: List<AssistantNoteGroup> = emptyList(),
    val nextSteps: List<String> = emptyList(),
    val groundedSourceCount: Int = 0,
    val requiresConfirmationForTasks: Boolean = true,
    val disclaimer: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class StudioSnapshotItem(
    val sourceId: String,
    val itemType: WorkspaceItemType,
    val title: String,
    val preview: String,
    val fullContent: String = preview,
    val secureRef: String = "",
    val sizeBytes: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
    val studioLabel: String = itemType.label
)

data class UniversalSearchResult(
    val id: String,
    val sourceId: String,
    val itemType: WorkspaceItemType,
    val title: String,
    val snippet: String,
    val projectId: String? = null,
    val projectName: String? = null,
    val timestampMillis: Long = 0L,
    val isFavorite: Boolean = false,
    val studioLabel: String = itemType.label
)

enum class SearchDateRangeFilter(val label: String, val lookbackMillis: Long?) {
    ALL("All Dates", null),
    TODAY("24 Hours", 24L * 60L * 60L * 1000L),
    LAST_7_DAYS("7 Days", 7L * 24L * 60L * 60L * 1000L),
    LAST_30_DAYS("30 Days", 30L * 24L * 60L * 60L * 1000L)
}

data class WorkspaceStoreDocument(
    val schemaVersion: Int = 1,
    val userId: String = "",
    val activeWorkspaceId: String = "",
    val workspaces: List<WorkspaceContainer> = emptyList(),
    val folders: List<WorkspaceFolder> = emptyList(),
    val projects: List<WorkspaceProject> = emptyList(),
    val savedItems: List<WorkspaceSavedItem> = emptyList(),
    val activities: List<WorkspaceActivityRecord> = emptyList(),
    val settings: WorkspaceSettingsPrefs = WorkspaceSettingsPrefs()
)

object WorkspaceDomainHelpers {

    fun sanitizeSecureRef(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim().take(480)
        // Strip accidental secret/token query params
        return trimmed.replace(Regex("([?&](token|key|secret|apikey|auth|sig)=)[^&]+", RegexOption.IGNORE_CASE), "$1REDACTED")
    }

    fun wouldCreateFolderCycle(
        folders: List<WorkspaceFolder>,
        targetFolderId: String,
        candidateParentId: String?
    ): Boolean {
        if (candidateParentId.isNullOrBlank()) return false
        if (candidateParentId == targetFolderId) return true
        val map = folders.associateBy { it.id }
        val visited = mutableSetOf(targetFolderId)
        var cursor: String? = candidateParentId
        while (!cursor.isNullOrBlank()) {
            if (!visited.add(cursor)) return true
            cursor = map[cursor]?.parentFolderId
        }
        return false
    }

    fun folderBreadcrumb(folders: List<WorkspaceFolder>, folderId: String?): List<WorkspaceFolder> {
        if (folderId.isNullOrBlank()) return emptyList()
        val map = folders.associateBy { it.id }
        val chain = mutableListOf<WorkspaceFolder>()
        val seen = mutableSetOf<String>()
        var curr = folderId
        while (!curr.isNullOrBlank() && seen.add(curr)) {
            val f = map[curr] ?: break
            chain += f
            curr = f.parentFolderId
        }
        return chain.reversed()
    }

    fun sortProjects(projects: List<WorkspaceProject>, sortBy: WorkspaceSortBy): List<WorkspaceProject> =
        when (sortBy) {
            WorkspaceSortBy.DATE -> projects.sortedWith(
                compareByDescending<WorkspaceProject> { it.isFavorite }.thenByDescending { it.updatedAtMillis }
            )
            WorkspaceSortBy.NAME -> projects.sortedWith(
                compareByDescending<WorkspaceProject> { it.isFavorite }.thenBy { it.name.lowercase() }
            )
            WorkspaceSortBy.TYPE -> projects.sortedWith(
                compareBy<WorkspaceProject> { it.category.lowercase() }.thenBy { it.name.lowercase() }
            )
        }

    fun isOwner(project: WorkspaceProject, uid: String): Boolean =
        uid.isNotBlank() && project.ownerId == uid

    fun canReadProject(project: WorkspaceProject, uid: String, email: String?): Boolean {
        if (isOwner(project, uid)) return true
        if (project.visibility == ProjectVisibility.PRIVATE) return false
        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        return project.collaborators.any {
            it.status != CollaboratorStatus.REVOKED &&
                normalizedEmail.isNotBlank() &&
                it.email.equals(normalizedEmail, ignoreCase = true)
        }
    }

    fun canEditProject(project: WorkspaceProject, uid: String, email: String?): Boolean {
        if (isOwner(project, uid)) return true
        if (project.visibility == ProjectVisibility.PRIVATE) return false
        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        return project.collaborators.any {
            it.status != CollaboratorStatus.REVOKED &&
                (it.role == CollaboratorRole.EDITOR || it.role == CollaboratorRole.OWNER) &&
                normalizedEmail.isNotBlank() &&
                it.email.equals(normalizedEmail, ignoreCase = true)
        }
    }

    fun calculateReferenceStorageBytes(
        projects: List<WorkspaceProject>,
        savedItems: List<WorkspaceSavedItem>
    ): Long {
        val seenSourceIds = mutableSetOf<String>()
        var total = 0L
        projects.forEach { p ->
            p.linkedItems.forEach { item ->
                val key = "${item.itemType.wireId}:${item.sourceId}"
                if (seenSourceIds.add(key)) {
                    total += item.sizeBytes.coerceAtLeast(0L)
                }
            }
        }
        savedItems.forEach { item ->
            val key = "${item.itemType.wireId}:${item.sourceId}"
            if (seenSourceIds.add(key)) {
                total += item.sizeBytes.coerceAtLeast(0L)
            }
        }
        return total
    }

    fun formatBytes(bytes: Long): String = when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
        else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
    }

    fun searchAll(
        query: String,
        typeFilter: WorkspaceItemType?,
        projectIdFilter: String?,
        dateRange: SearchDateRangeFilter,
        nowMillis: Long,
        currentUserId: String,
        currentUserEmail: String?,
        projects: List<WorkspaceProject>,
        savedItems: List<WorkspaceSavedItem>,
        studioSnapshots: List<StudioSnapshotItem>
    ): List<UniversalSearchResult> {
        val q = query.trim().lowercase()
        val minTs = dateRange.lookbackMillis?.let { nowMillis - it } ?: Long.MIN_VALUE
        val out = mutableListOf<UniversalSearchResult>()
        val dedup = mutableSetOf<String>()

        fun matches(title: String, body: String, ts: Long, type: WorkspaceItemType, pId: String?): Boolean {
            if (ts < minTs) return false
            if (typeFilter != null && type != typeFilter) return false
            if (!projectIdFilter.isNullOrBlank() && pId != projectIdFilter) return false
            if (q.isEmpty()) return true
            return title.lowercase().contains(q) || body.lowercase().contains(q)
        }

        // 1. Accessible Projects & linked items
        for (p in projects) {
            if (!canReadProject(p, currentUserId, currentUserEmail)) continue
            if (matches(p.name, "${p.description} ${p.category}", p.updatedAtMillis, WorkspaceItemType.PROJECT, p.id)) {
                val key = "project:${p.id}"
                if (dedup.add(key)) {
                    out += UniversalSearchResult(
                        id = key,
                        sourceId = p.id,
                        itemType = WorkspaceItemType.PROJECT,
                        title = p.name,
                        snippet = p.description.ifBlank { p.category },
                        projectId = p.id,
                        projectName = p.name,
                        timestampMillis = p.updatedAtMillis,
                        isFavorite = p.isFavorite,
                        studioLabel = "Project"
                    )
                }
            }
            for (l in p.linkedItems) {
                if (matches(l.title, l.preview, l.addedAtMillis, l.itemType, p.id)) {
                    val key = "${l.itemType.wireId}:${l.sourceId}:${p.id}"
                    if (dedup.add(key)) {
                        out += UniversalSearchResult(
                            id = key,
                            sourceId = l.sourceId,
                            itemType = l.itemType,
                            title = l.title,
                            snippet = l.preview,
                            projectId = p.id,
                            projectName = p.name,
                            timestampMillis = l.addedAtMillis,
                            isFavorite = l.isFavorite,
                            studioLabel = l.itemType.label
                        )
                    }
                }
            }
            for (n in p.notes) {
                if (matches(n.title, n.content, n.updatedAtMillis, WorkspaceItemType.NOTE, p.id)) {
                    val key = "note:${n.id}"
                    if (dedup.add(key)) {
                        out += UniversalSearchResult(
                            id = key,
                            sourceId = n.id,
                            itemType = WorkspaceItemType.NOTE,
                            title = n.title,
                            snippet = n.content.take(180),
                            projectId = p.id,
                            projectName = p.name,
                            timestampMillis = n.updatedAtMillis,
                            isFavorite = false,
                            studioLabel = "Project Note"
                        )
                    }
                }
            }
        }

        // 2. Saved items owned by user
        for (s in savedItems) {
            if (s.ownerId.isNotBlank() && s.ownerId != currentUserId) continue
            if (matches(s.title, "${s.contentPreview} ${s.category}", s.updatedAtMillis, s.itemType, s.projectId)) {
                val key = "${s.itemType.wireId}:${s.sourceId}"
                if (dedup.add(key)) {
                    out += UniversalSearchResult(
                        id = s.id,
                        sourceId = s.sourceId,
                        itemType = s.itemType,
                        title = s.title,
                        snippet = s.contentPreview,
                        projectId = s.projectId,
                        projectName = projects.firstOrNull { it.id == s.projectId }?.name,
                        timestampMillis = s.updatedAtMillis,
                        isFavorite = s.isFavorite,
                        studioLabel = "Saved · ${s.itemType.label}"
                    )
                }
            }
        }

        // 3. Cross-studio live snapshots (already user-scoped)
        if (projectIdFilter.isNullOrBlank()) {
            for (snap in studioSnapshots) {
                if (matches(snap.title, snap.preview, snap.timestampMillis, snap.itemType, null)) {
                    val key = "${snap.itemType.wireId}:${snap.sourceId}"
                    if (dedup.add(key)) {
                        out += UniversalSearchResult(
                            id = key,
                            sourceId = snap.sourceId,
                            itemType = snap.itemType,
                            title = snap.title,
                            snippet = snap.preview,
                            projectId = null,
                            projectName = null,
                            timestampMillis = snap.timestampMillis,
                            isFavorite = false,
                            studioLabel = snap.studioLabel
                        )
                    }
                }
            }
        }

        return out.sortedByDescending { it.timestampMillis }
    }

    fun exportBackupJson(doc: WorkspaceStoreDocument, moshi: Moshi): String {
        val adapter = moshi.adapter(WorkspaceStoreDocument::class.java).indent("  ")
        return adapter.toJson(doc)
    }
}
