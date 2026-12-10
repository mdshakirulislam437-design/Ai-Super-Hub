package com.example.ui.screens.workspace

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.WorkspaceHubUiState
import com.example.workspace.StudioShortcutTarget
import com.example.workspace.WorkspaceDomainHelpers
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceKind
import com.example.workspace.WorkspaceSection
import com.example.workspace.WorkspaceSortBy
import com.example.workspace.WorkspaceViewMode

private fun iconForStudio(target: StudioShortcutTarget): ImageVector = when (target) {
    StudioShortcutTarget.CHAT -> Icons.AutoMirrored.Outlined.Chat
    StudioShortcutTarget.IMAGE -> Icons.Outlined.Image
    StudioShortcutTarget.VIDEO -> Icons.Outlined.Videocam
    StudioShortcutTarget.VOICE -> Icons.Outlined.RecordVoiceOver
    StudioShortcutTarget.RESEARCH -> Icons.Outlined.Science
    StudioShortcutTarget.CODING -> Icons.Outlined.Code
    StudioShortcutTarget.TRANSLATION -> Icons.Outlined.Translate
    StudioShortcutTarget.FILE_ANALYSIS -> Icons.Outlined.PictureAsPdf
    StudioShortcutTarget.WRITING -> Icons.Outlined.EditNote
    StudioShortcutTarget.STUDY -> Icons.Outlined.School
    StudioShortcutTarget.PRODUCTIVITY -> Icons.Outlined.Today
}

@Composable
fun WorkspaceHomeScreen(
    state: WorkspaceHubUiState,
    onSelectWorkspace: (String) -> Unit,
    onCreateWorkspace: (String, WorkspaceKind, String) -> Unit,
    onCreateProject: (String, String, String, String?) -> Unit,
    onOpenProject: (String) -> Unit,
    onToggleProjectFavorite: (String) -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenStudio: (StudioShortcutTarget) -> Unit,
    onOpenSearchWithQuery: (String) -> Unit
) {
    val strings = LocalAppStrings.current.workspaceHub
    var showCreateWsForm by remember { mutableStateOf(false) }
    var wsName by remember { mutableStateOf("") }
    var wsKind by remember { mutableStateOf(WorkspaceKind.PERSONAL) }
    var wsDesc by remember { mutableStateOf("") }

    var showCreateProjForm by remember { mutableStateOf(false) }
    var projName by remember { mutableStateOf("") }
    var projDesc by remember { mutableStateOf("") }
    var projCat by remember { mutableStateOf("General") }
    var quickSearch by remember { mutableStateOf("") }

    val activeProjects = remember(state.projects, state.activeWorkspaceId) {
        state.projects.filter { !it.isArchived && (state.activeWorkspaceId.isBlank() || it.workspaceId == state.activeWorkspaceId) }
    }
    val recentChats = remember(state.studioSnapshots) {
        state.studioSnapshots.filter { it.itemType == WorkspaceItemType.CHAT }.take(4)
    }
    val recentDocs = remember(state.studioSnapshots) {
        state.studioSnapshots.filter {
            it.itemType == WorkspaceItemType.DOCUMENT ||
                it.itemType == WorkspaceItemType.WRITING ||
                it.itemType == WorkspaceItemType.RESEARCH
        }.take(4)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_home_screen")
    ) {
        // Header & Workspace Switcher
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.studioTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.homeHeadline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.workspaces.filterNot { it.isArchived }.forEach { ws ->
                            FilterChip(
                                selected = ws.id == state.activeWorkspaceId,
                                onClick = { onSelectWorkspace(ws.id) },
                                label = { Text("${ws.name} (${ws.kind.label})") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Workspaces,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("workspace_chip_${ws.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { showCreateProjForm = !showCreateProjForm; showCreateWsForm = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workspace_home_new_project_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.createProject, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showCreateWsForm = !showCreateWsForm; showCreateProjForm = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workspace_home_new_workspace_button")
                        ) {
                            Icon(Icons.Outlined.Workspaces, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.createWorkspace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Inline Create Workspace Card
        if (showCreateWsForm) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Create New Workspace",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        OutlinedTextField(
                            value = wsName,
                            onValueChange = { wsName = it },
                            label = { Text("Workspace Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_workspace_name_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WorkspaceKind.entries.forEach { kind ->
                                FilterChip(
                                    selected = wsKind == kind,
                                    onClick = { wsKind = kind },
                                    label = { Text("${kind.label} Workspace") },
                                    modifier = Modifier.testTag("workspace_kind_${kind.wireId}")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = wsDesc,
                            onValueChange = { wsDesc = it },
                            label = { Text("Description (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showCreateWsForm = false }) { Text("Cancel") }
                            Button(
                                onClick = {
                                    onCreateWorkspace(wsName, wsKind, wsDesc)
                                    wsName = ""
                                    wsDesc = ""
                                    showCreateWsForm = false
                                },
                                modifier = Modifier.testTag("submit_new_workspace_button")
                            ) {
                                Text("Create Workspace")
                            }
                        }
                    }
                }
            }
        }

        // Inline Create Project Card
        if (showCreateProjForm) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Create New Project",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        OutlinedTextField(
                            value = projName,
                            onValueChange = { projName = it },
                            label = { Text("Project Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_project_name_input")
                        )
                        OutlinedTextField(
                            value = projCat,
                            onValueChange = { projCat = it },
                            label = { Text("Category (e.g. Research, App, Video)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_project_category_input")
                        )
                        OutlinedTextField(
                            value = projDesc,
                            onValueChange = { projDesc = it },
                            label = { Text("Project Description") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_project_desc_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showCreateProjForm = false }) { Text("Cancel") }
                            Button(
                                onClick = {
                                    onCreateProject(projName, projDesc, projCat, state.currentFolderId)
                                    projName = ""
                                    projDesc = ""
                                    showCreateProjForm = false
                                },
                                modifier = Modifier.testTag("submit_new_project_button")
                            ) {
                                Text("Create Project")
                            }
                        }
                    }
                }
            }
        }

        // Quick Search Everything Bar
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    OutlinedTextField(
                        value = quickSearch,
                        onValueChange = { quickSearch = it },
                        placeholder = { Text(strings.searchEverythingHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workspace_home_quick_search_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onOpenSearchWithQuery(quickSearch) },
                        modifier = Modifier.testTag("workspace_home_search_go_button")
                    ) {
                        Text("Search")
                    }
                }
            }
        }

        // Summary Metric Grid (Projects, Favorites, Saved Results, Recent Activity)
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 600.dp
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        WorkspaceMetricTile(
                            title = "My Projects",
                            value = "${activeProjects.size}",
                            subtitle = "Active projects",
                            icon = Icons.Outlined.Workspaces,
                            testTag = "home_tile_projects",
                            onClick = { onNavigateSection(WorkspaceSection.PROJECTS) },
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceMetricTile(
                            title = "Favorites",
                            value = "${state.favoriteProjects.size + state.favoriteSavedItems.size}",
                            subtitle = "Starred items",
                            icon = Icons.Outlined.Star,
                            testTag = "home_tile_favorites",
                            onClick = { onNavigateSection(WorkspaceSection.FAVORITES) },
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceMetricTile(
                            title = "Saved Results",
                            value = "${state.savedItems.size}",
                            subtitle = "AI outputs & links",
                            icon = Icons.Outlined.BookmarkBorder,
                            testTag = "home_tile_saved",
                            onClick = { onNavigateSection(WorkspaceSection.SAVED_ITEMS) },
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceMetricTile(
                            title = "Recent Activity",
                            value = "${state.activities.size}",
                            subtitle = "Recorded events",
                            icon = Icons.Outlined.History,
                            testTag = "home_tile_activity",
                            onClick = { onNavigateSection(WorkspaceSection.ACTIVITY) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            WorkspaceMetricTile(
                                title = "My Projects",
                                value = "${activeProjects.size}",
                                subtitle = "Active projects",
                                icon = Icons.Outlined.Workspaces,
                                testTag = "home_tile_projects",
                                onClick = { onNavigateSection(WorkspaceSection.PROJECTS) },
                                modifier = Modifier.weight(1f)
                            )
                            WorkspaceMetricTile(
                                title = "Favorites",
                                value = "${state.favoriteProjects.size + state.favoriteSavedItems.size}",
                                subtitle = "Starred items",
                                icon = Icons.Outlined.Star,
                                testTag = "home_tile_favorites",
                                onClick = { onNavigateSection(WorkspaceSection.FAVORITES) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            WorkspaceMetricTile(
                                title = "Saved Results",
                                value = "${state.savedItems.size}",
                                subtitle = "AI outputs & links",
                                icon = Icons.Outlined.BookmarkBorder,
                                testTag = "home_tile_saved",
                                onClick = { onNavigateSection(WorkspaceSection.SAVED_ITEMS) },
                                modifier = Modifier.weight(1f)
                            )
                            WorkspaceMetricTile(
                                title = "Recent Activity",
                                value = "${state.activities.size}",
                                subtitle = "Recorded events",
                                icon = Icons.Outlined.History,
                                testTag = "home_tile_activity",
                                onClick = { onNavigateSection(WorkspaceSection.ACTIVITY) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Unified AI Studio Access (All 11 existing studios)
        item {
            Text(
                text = "Unified AI Studio Access",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("unified_studio_launcher_row")
            ) {
                StudioShortcutTarget.entries.forEach { target ->
                    ElevatedCard(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenStudio(target) }
                            .testTag("studio_launch_${target.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Icon(
                                imageVector = iconForStudio(target),
                                contentDescription = target.title,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = target.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = target.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "My Projects",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                TextButton(onClick = { onNavigateSection(WorkspaceSection.PROJECTS) }) {
                    Text("View All")
                }
            }
        }

        if (activeProjects.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No projects in this workspace yet. Tap \"New Project\" to organize your chats, files, research, media, and notes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(activeProjects.take(4), key = { it.id }) { proj ->
                val folderName = state.folders.firstOrNull { it.id == proj.folderId }?.name
                WorkspaceProjectCard(
                    project = proj,
                    folderName = folderName,
                    onOpen = { onOpenProject(proj.id) },
                    onToggleFavorite = { onToggleProjectFavorite(proj.id) }
                )
            }
        }

        // Recent Chats & Recent Documents
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 700.dp
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        RecentSnapshotCard(
                            title = "Recent Chats",
                            emptyLabel = "No conversations recorded yet.",
                            items = recentChats.map { it.title to it.preview },
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            onHeaderClick = { onOpenStudio(StudioShortcutTarget.CHAT) },
                            modifier = Modifier.weight(1f)
                        )
                        RecentSnapshotCard(
                            title = "Recent Documents",
                            emptyLabel = "No analyzed or written documents yet.",
                            items = recentDocs.map { it.title to it.preview },
                            icon = Icons.Outlined.Description,
                            onHeaderClick = { onOpenStudio(StudioShortcutTarget.FILE_ANALYSIS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RecentSnapshotCard(
                            title = "Recent Chats",
                            emptyLabel = "No conversations recorded yet.",
                            items = recentChats.map { it.title to it.preview },
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            onHeaderClick = { onOpenStudio(StudioShortcutTarget.CHAT) }
                        )
                        RecentSnapshotCard(
                            title = "Recent Documents",
                            emptyLabel = "No analyzed or written documents yet.",
                            items = recentDocs.map { it.title to it.preview },
                            icon = Icons.Outlined.Description,
                            onHeaderClick = { onOpenStudio(StudioShortcutTarget.FILE_ANALYSIS) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentSnapshotCard(
    title: String,
    emptyLabel: String,
    items: List<Pair<String, String>>,
    icon: ImageVector,
    onHeaderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                TextButton(onClick = onHeaderClick) { Text("Open") }
            }
            if (items.isEmpty()) {
                Text(
                    text = emptyLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { (itemTitle, snippet) ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = itemTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (snippet.isNotBlank()) {
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WorkspaceProjectsScreen(
    state: WorkspaceHubUiState,
    onCreateProject: (String, String, String, String?) -> Unit,
    onOpenProject: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onMoveProjectToFolder: (String, String?) -> Unit,
    onReorderProject: (String, Boolean) -> Unit,
    onArchiveProject: (String, Boolean) -> Unit,
    onSetViewMode: (WorkspaceViewMode) -> Unit,
    onSetSortBy: (WorkspaceSortBy) -> Unit,
    onToggleShowArchived: (Boolean) -> Unit
) {
    var showCreateForm by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("General") }
    var filterFolderId by remember { mutableStateOf<String?>(null) }

    val wsFolders = remember(state.folders, state.activeWorkspaceId) {
        state.folders.filter { it.workspaceId == state.activeWorkspaceId }
    }
    val visibleProjects = remember(state.projects, state.activeWorkspaceId, state.showArchived, state.sortBy, filterFolderId) {
        val base = state.projects.filter { p ->
            (state.activeWorkspaceId.isBlank() || p.workspaceId == state.activeWorkspaceId) &&
                (state.showArchived || !p.isArchived) &&
                (filterFolderId == null || p.folderId == filterFolderId)
        }
        WorkspaceDomainHelpers.sortProjects(base, state.sortBy)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_projects_screen")
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "My Projects (${visibleProjects.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Button(
                    onClick = { showCreateForm = !showCreateForm },
                    modifier = Modifier.testTag("projects_create_toggle_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Project")
                }
            }
        }

        if (showCreateForm) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Project Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("projects_form_name_input")
                        )
                        OutlinedTextField(
                            value = categoryInput,
                            onValueChange = { categoryInput = it },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = descInput,
                            onValueChange = { descInput = it },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showCreateForm = false }) { Text("Cancel") }
                            Button(
                                onClick = {
                                    onCreateProject(nameInput, descInput, categoryInput, filterFolderId)
                                    nameInput = ""
                                    descInput = ""
                                    showCreateForm = false
                                },
                                modifier = Modifier.testTag("projects_form_submit_button")
                            ) {
                                Text("Save Project")
                            }
                        }
                    }
                }
            }
        }

        // View mode, sort & archive controls
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.viewMode == WorkspaceViewMode.GRID,
                    onClick = { onSetViewMode(WorkspaceViewMode.GRID) },
                    leadingIcon = { Icon(Icons.Outlined.GridView, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Grid") },
                    modifier = Modifier.testTag("projects_view_grid")
                )
                FilterChip(
                    selected = state.viewMode == WorkspaceViewMode.LIST,
                    onClick = { onSetViewMode(WorkspaceViewMode.LIST) },
                    leadingIcon = { Icon(Icons.Outlined.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("List") },
                    modifier = Modifier.testTag("projects_view_list")
                )
                WorkspaceSortBy.entries.forEach { sort ->
                    FilterChip(
                        selected = state.sortBy == sort,
                        onClick = { onSetSortBy(sort) },
                        label = { Text("Sort: ${sort.label}") },
                        modifier = Modifier.testTag("projects_sort_${sort.wireId}")
                    )
                }
                FilterChip(
                    selected = state.showArchived,
                    onClick = { onToggleShowArchived(!state.showArchived) },
                    label = { Text("Archived") },
                    modifier = Modifier.testTag("projects_filter_archived")
                )
            }
        }

        if (wsFolders.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterFolderId == null,
                        onClick = { filterFolderId = null },
                        label = { Text("All Folders") }
                    )
                    wsFolders.forEach { f ->
                        FilterChip(
                            selected = filterFolderId == f.id,
                            onClick = { filterFolderId = f.id },
                            leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text(f.name) }
                        )
                    }
                }
            }
        }

        if (visibleProjects.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No matching projects found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val useGrid = state.viewMode == WorkspaceViewMode.GRID
            if (useGrid) {
                items(visibleProjects.chunked(2), key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { proj ->
                            val folderName = state.folders.firstOrNull { it.id == proj.folderId }?.name
                            Column(modifier = Modifier.weight(1f)) {
                                WorkspaceProjectCard(
                                    project = proj,
                                    folderName = folderName,
                                    onOpen = { onOpenProject(proj.id) },
                                    onToggleFavorite = { onToggleFavorite(proj.id) }
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(visibleProjects, key = { it.id }) { proj ->
                    val folderName = state.folders.firstOrNull { it.id == proj.folderId }?.name
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            WorkspaceProjectCard(
                                project = proj,
                                folderName = folderName,
                                onOpen = { onOpenProject(proj.id) },
                                onToggleFavorite = { onToggleFavorite(proj.id) }
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                IconButton(onClick = { onReorderProject(proj.id, true) }) {
                                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(onClick = { onReorderProject(proj.id, false) }) {
                                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                                }
                                if (wsFolders.isNotEmpty()) {
                                    wsFolders.take(2).forEach { f ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onMoveProjectToFolder(proj.id, f.id) }
                                        ) {
                                            Text(
                                                text = "Move -> ${f.name}",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                TextButton(onClick = { onArchiveProject(proj.id, !proj.isArchived) }) {
                                    Text(if (proj.isArchived) "Restore" else "Archive")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
