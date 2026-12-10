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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.WorkspaceHubUiState
import com.example.workspace.WorkspaceDomainHelpers
import com.example.workspace.WorkspaceSortBy
import com.example.workspace.WorkspaceViewMode

@Composable
fun WorkspaceFoldersScreen(
    state: WorkspaceHubUiState,
    onSelectFolder: (String?) -> Unit,
    onCreateFolder: (String, String?) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onMoveFolder: (String, String?) -> Unit,
    onReorderFolder: (String, Boolean) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMoveProjectToFolder: (String, String?) -> Unit,
    onOpenProject: (String) -> Unit
) {
    var folderNameInput by remember { mutableStateOf("") }
    var renamingFolderId by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var movingFolderId by remember { mutableStateOf<String?>(null) }

    val wsFolders = remember(state.folders, state.activeWorkspaceId) {
        state.folders.filter { it.workspaceId == state.activeWorkspaceId }.sortedBy { it.sortOrder }
    }
    val childFolders = remember(wsFolders, state.currentFolderId) {
        wsFolders.filter { it.parentFolderId == state.currentFolderId }
    }
    val breadcrumbs = remember(wsFolders, state.currentFolderId) {
        WorkspaceDomainHelpers.folderBreadcrumb(wsFolders, state.currentFolderId)
    }
    val projectsHere = remember(state.projects, state.activeWorkspaceId, state.currentFolderId) {
        state.projects.filter {
            !it.isArchived &&
                (state.activeWorkspaceId.isBlank() || it.workspaceId == state.activeWorkspaceId) &&
                it.folderId == state.currentFolderId
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_folders_screen")
    ) {
        val isWide = maxWidth >= 840.dp

        val folderPane: @Composable (Modifier) -> Unit = { paneModifier ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = paneModifier
            ) {
                item {
                    Text(
                        text = "Folder Manager",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    // Breadcrumbs
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = state.currentFolderId == null,
                            onClick = { onSelectFolder(null) },
                            label = { Text("Root") },
                            modifier = Modifier.testTag("folder_breadcrumb_root")
                        )
                        breadcrumbs.forEach { b ->
                            FilterChip(
                                selected = state.currentFolderId == b.id,
                                onClick = { onSelectFolder(b.id) },
                                label = { Text(b.name) }
                            )
                        }
                    }
                }

                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            OutlinedTextField(
                                value = folderNameInput,
                                onValueChange = { folderNameInput = it },
                                label = { Text(if (state.currentFolderId == null) "New Folder" else "New Subfolder") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("new_folder_name_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onCreateFolder(folderNameInput, state.currentFolderId)
                                    folderNameInput = ""
                                },
                                modifier = Modifier.testTag("create_folder_button")
                            ) {
                                Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }

                if (!state.statusError.isNullOrBlank()) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.statusError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (childFolders.isEmpty()) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No subfolders in this location.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(childFolders, key = { it.id }) { folder ->
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectFolder(folder.id) }
                                .testTag("folder_card_${folder.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onReorderFolder(folder.id, true) }) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                                    }
                                    IconButton(onClick = { onReorderFolder(folder.id, false) }) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                                    }
                                    IconButton(
                                        onClick = {
                                            renamingFolderId = folder.id
                                            renameInput = folder.name
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Rename folder")
                                    }
                                    IconButton(
                                        onClick = {
                                            movingFolderId = if (movingFolderId == folder.id) null else folder.id
                                        }
                                    ) {
                                        Icon(Icons.Outlined.DriveFileMove, contentDescription = "Move folder")
                                    }
                                    IconButton(
                                        onClick = { onDeleteFolder(folder.id) },
                                        modifier = Modifier.testTag("delete_folder_${folder.id}")
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete folder")
                                    }
                                }

                                if (renamingFolderId == folder.id) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                        OutlinedTextField(
                                            value = renameInput,
                                            onValueChange = { renameInput = it },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                onRenameFolder(folder.id, renameInput)
                                                renamingFolderId = null
                                            }
                                        ) { Text("Save") }
                                    }
                                }

                                if (movingFolderId == folder.id) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Move into:", style = MaterialTheme.typography.labelSmall)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        OutlinedButton(onClick = { onMoveFolder(folder.id, null); movingFolderId = null }) {
                                            Text("Root")
                                        }
                                        wsFolders.filter { it.id != folder.id }.forEach { target ->
                                            OutlinedButton(
                                                onClick = {
                                                    onMoveFolder(folder.id, target.id)
                                                    movingFolderId = null
                                                }
                                            ) {
                                                Text(target.name)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val projectsPane: @Composable (Modifier) -> Unit = { paneModifier ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = paneModifier
            ) {
                item {
                    Text(
                        text = "Projects in This Folder (${projectsHere.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                if (projectsHere.isEmpty()) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No projects placed in this folder yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(projectsHere, key = { it.id }) { proj ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = proj.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { onOpenProject(proj.id) }) { Text("Open") }
                                }
                                if (wsFolders.isNotEmpty()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        if (proj.folderId != null) {
                                            OutlinedButton(onClick = { onMoveProjectToFolder(proj.id, null) }) {
                                                Text("Move to Root")
                                            }
                                        }
                                        wsFolders.filter { it.id != proj.folderId }.take(4).forEach { target ->
                                            OutlinedButton(onClick = { onMoveProjectToFolder(proj.id, target.id) }) {
                                                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(target.name)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                folderPane(Modifier.weight(1f))
                projectsPane(Modifier.weight(1f))
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Folder Manager",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = state.currentFolderId == null,
                                onClick = { onSelectFolder(null) },
                                label = { Text("Root") },
                                modifier = Modifier.testTag("folder_breadcrumb_root")
                            )
                            breadcrumbs.forEach { b ->
                                FilterChip(
                                    selected = state.currentFolderId == b.id,
                                    onClick = { onSelectFolder(b.id) },
                                    label = { Text(b.name) }
                                )
                            }
                        }
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                OutlinedTextField(
                                    value = folderNameInput,
                                    onValueChange = { folderNameInput = it },
                                    label = { Text(if (state.currentFolderId == null) "New Folder" else "New Subfolder") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_folder_name_input")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        onCreateFolder(folderNameInput, state.currentFolderId)
                                        folderNameInput = ""
                                    },
                                    modifier = Modifier.testTag("create_folder_button")
                                ) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                }

                if (!state.statusError.isNullOrBlank()) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Text(state.statusError, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
                        }
                    }
                }

                items(childFolders, key = { it.id }) { folder ->
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFolder(folder.id) }
                            .testTag("folder_card_${folder.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(folder.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteFolder(folder.id) }, modifier = Modifier.testTag("delete_folder_${folder.id}")) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete folder")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Projects Here (${projectsHere.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                items(projectsHere, key = { "p_${it.id}" }) { proj ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(proj.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onOpenProject(proj.id) }) { Text("Open") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkspaceSettingsScreen(
    state: WorkspaceHubUiState,
    onSaveSettings: (String, WorkspaceViewMode, WorkspaceSortBy, Boolean, Boolean, Boolean) -> Unit,
    onRestoreProject: (String) -> Unit,
    onRestoreWorkspace: (String) -> Unit,
    onExportBackup: () -> Unit
) {
    val strings = LocalAppStrings.current.workspaceHub
    var nameInput by remember(state.settings.workspaceName) { mutableStateOf(state.settings.workspaceName) }
    var viewMode by remember(state.settings.defaultView) { mutableStateOf(state.settings.defaultView) }
    var sortBy by remember(state.settings.defaultSort) { mutableStateOf(state.settings.defaultSort) }
    var privateByDefault by remember(state.settings.privateByDefault) { mutableStateOf(state.settings.privateByDefault) }
    var autoTrackActivity by remember(state.settings.autoTrackActivity) { mutableStateOf(state.settings.autoTrackActivity) }
    var showArchived by remember(state.settings.showArchivedByDefault) { mutableStateOf(state.settings.showArchivedByDefault) }

    val archivedProjects = remember(state.projects) { state.projects.filter { it.isArchived } }
    val archivedWorkspaces = remember(state.workspaces) { state.workspaces.filter { it.isArchived } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_settings_screen")
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Workspace Settings",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Workspace Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_settings_name_input")
                    )

                    Text("Default View", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkspaceViewMode.entries.forEach { vm ->
                            FilterChip(
                                selected = viewMode == vm,
                                onClick = { viewMode = vm },
                                label = { Text(vm.label) }
                            )
                        }
                    }

                    Text("Default Sort", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkspaceSortBy.entries.forEach { s ->
                            FilterChip(
                                selected = sortBy == s,
                                onClick = { sortBy = s },
                                label = { Text(s.label) }
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Private Projects by Default", style = MaterialTheme.typography.bodyMedium)
                            Text(strings.privateDefaultNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = privateByDefault, onCheckedChange = { privateByDefault = it })
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Track Recent Activity Automatically", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoTrackActivity, onCheckedChange = { autoTrackActivity = it })
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Show Archived Projects by Default", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = showArchived, onCheckedChange = { showArchived = it })
                    }

                    Button(
                        onClick = {
                            onSaveSettings(nameInput, viewMode, sortBy, privateByDefault, autoTrackActivity, showArchived)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_workspace_settings_button")
                    ) {
                        Text("Save Settings")
                    }
                }
            }
        }

        // Storage Usage & Backup Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Storage & Backup",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Referenced Assets Size: ${WorkspaceDomainHelpers.formatBytes(state.referenceStorageBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Workspace links store secure references without duplicating heavy files, images, or videos across studios.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier.testTag("workspace_export_backup_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Workspace JSON Backup")
                    }
                    if (!state.lastBackupFilePath.isNullOrBlank()) {
                        Text(
                            text = "Backup exported to: ${state.lastBackupFilePath}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Archive Management
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Archive Management",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (archivedProjects.isEmpty() && archivedWorkspaces.isEmpty()) {
                        Text(
                            text = "No archived workspaces or projects.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        archivedWorkspaces.forEach { ws ->
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Workspace: ${ws.name}", style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onRestoreWorkspace(ws.id) }) { Text("Restore") }
                            }
                        }
                        archivedProjects.forEach { proj ->
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Project: ${proj.name}", style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onRestoreProject(proj.id) }) { Text("Restore") }
                            }
                        }
                    }
                }
            }
        }
    }
}
