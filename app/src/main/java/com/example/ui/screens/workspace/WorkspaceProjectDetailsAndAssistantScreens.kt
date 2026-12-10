package com.example.ui.screens.workspace

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.WorkspaceHubUiState
import com.example.workspace.CollaboratorRole
import com.example.workspace.ProjectVisibility
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.WorkspaceAssistantMode
import com.example.workspace.WorkspaceDomainHelpers
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceProject
import com.example.workspace.WorkspaceSection

@Composable
fun WorkspaceProjectDetailsScreen(
    state: WorkspaceHubUiState,
    project: WorkspaceProject?,
    onPickCoverPhoto: (String) -> Unit,
    onSetCoverRef: (String, String?) -> Unit,
    onUpdateDetails: (String, String, String, String, String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onArchiveProject: (String, Boolean) -> Unit,
    onDeleteProject: (String) -> Unit,
    onAddNote: (String, String, String, String) -> Unit,
    onAddTask: (String, String, String) -> Unit,
    onToggleTask: (String, String) -> Unit,
    onLinkSnapshot: (String, StudioSnapshotItem) -> Unit,
    onUnlinkItem: (String, String) -> Unit,
    onInviteCollaborator: (String, String, CollaboratorRole) -> Unit,
    onRevokeCollaborator: (String, String) -> Unit,
    onUpdateVisibility: (String, ProjectVisibility, Boolean) -> Unit,
    onOpenAssistantForProject: () -> Unit,
    onTransferToWriting: (String, String, String) -> Unit,
    onTransferToFileAnalysis: (String) -> Unit,
    onTransferToVideoScript: (String) -> Unit,
    onBackToProjects: () -> Unit
) {
    if (project == null) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("workspace_project_details_empty")
        ) {
            Text("No project selected.", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Button(onClick = onBackToProjects) { Text("Browse Projects") }
        }
        return
    }

    var isEditing by remember(project.id) { mutableStateOf(false) }
    var editName by remember(project.id, project.name) { mutableStateOf(project.name) }
    var editDesc by remember(project.id, project.description) { mutableStateOf(project.description) }
    var editCat by remember(project.id, project.category) { mutableStateOf(project.category) }
    var editFolderId by remember(project.id, project.folderId) { mutableStateOf(project.folderId) }

    var showDeleteConfirm by remember(project.id) { mutableStateOf(false) }
    var showVisibilityConfirm by remember(project.id) { mutableStateOf(false) }

    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var noteFolder by remember { mutableStateOf("General") }
    var taskTitle by remember { mutableStateOf("") }
    var taskPriority by remember { mutableStateOf("medium") }
    var showLinkPicker by remember { mutableStateOf(false) }
    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf(CollaboratorRole.VIEWER) }

    val wsFolders = remember(state.folders, project.workspaceId) {
        state.folders.filter { it.workspaceId == project.workspaceId }
    }
    val imageSnapshots = remember(state.studioSnapshots) {
        state.studioSnapshots.filter { it.itemType == WorkspaceItemType.IMAGE && it.secureRef.isNotBlank() }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_project_details_screen")
    ) {
        // Project Header & Cover Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (!project.coverImageRef.isNullOrBlank()) {
                        AsyncImage(
                            model = project.coverImageRef,
                            contentDescription = "${project.name} cover image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${project.category} · ${if (project.visibility == ProjectVisibility.PRIVATE) "Private" else "Collaborators Invited"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onToggleFavorite(project.id) },
                                modifier = Modifier.testTag("project_detail_favorite_btn")
                            ) {
                                Icon(
                                    imageVector = if (project.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "Favorite project"
                                )
                            }
                            IconButton(
                                onClick = { isEditing = !isEditing },
                                modifier = Modifier.testTag("project_detail_edit_btn")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit project")
                            }
                            IconButton(
                                onClick = { onArchiveProject(project.id, !project.isArchived) },
                                modifier = Modifier.testTag("project_detail_archive_btn")
                            ) {
                                Icon(Icons.Outlined.Archive, contentDescription = "Archive or restore project")
                            }
                            IconButton(
                                onClick = { showDeleteConfirm = !showDeleteConfirm },
                                modifier = Modifier.testTag("project_detail_delete_btn")
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete project")
                            }
                        }
                    }

                    if (project.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(project.description, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        OutlinedButton(
                            onClick = { onPickCoverPhoto(project.id) },
                            modifier = Modifier.testTag("project_pick_cover_button")
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Cover Photo")
                        }
                        if (imageSnapshots.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { onSetCoverRef(project.id, imageSnapshots.first().secureRef) }
                            ) {
                                Text("Use Latest AI Image")
                            }
                        }
                        Button(
                            onClick = onOpenAssistantForProject,
                            modifier = Modifier.testTag("project_open_ai_assistant_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Project Assistant")
                        }
                    }
                }
            }
        }

        if (showDeleteConfirm) {
            item {
                InlineConfirmationCard(
                    title = "Delete \"${project.name}\"?",
                    message = "This removes the project and its workspace links/notes/tasks. Original studio files remain untouched.",
                    confirmLabel = "Delete Project",
                    isDestructive = true,
                    confirmTag = "confirm_delete_project_button",
                    cancelTag = "cancel_delete_project_button",
                    onConfirm = {
                        onDeleteProject(project.id)
                        onBackToProjects()
                    },
                    onCancel = { showDeleteConfirm = false }
                )
            }
        }

        if (isEditing) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text("Edit Project", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Project Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editCat,
                            onValueChange = { editCat = it },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editDesc,
                            onValueChange = { editDesc = it },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (wsFolders.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(
                                    selected = editFolderId == null,
                                    onClick = { editFolderId = null },
                                    label = { Text("No Folder") }
                                )
                                wsFolders.forEach { f ->
                                    FilterChip(
                                        selected = editFolderId == f.id,
                                        onClick = { editFolderId = f.id },
                                        label = { Text(f.name) }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { isEditing = false }) { Text("Cancel") }
                            Button(
                                onClick = {
                                    onUpdateDetails(project.id, editName, editDesc, editCat, editFolderId)
                                    isEditing = false
                                }
                            ) {
                                Text("Save Changes")
                            }
                        }
                    }
                }
            }
        }

        // Cross-Studio Linking & Workflow Triggers
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Linked Studio Materials (${project.linkedItems.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        OutlinedButton(
                            onClick = { showLinkPicker = !showLinkPicker },
                            modifier = Modifier.testTag("project_link_studio_toggle")
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showLinkPicker) "Close" else "Link Output")
                        }
                    }

                    if (showLinkPicker) {
                        Spacer(modifier = Modifier.height(8.dp))
                        if (state.studioSnapshots.isEmpty()) {
                            Text(
                                text = "No recent chats, documents, research, code, or media outputs available yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.studioSnapshots.take(12).forEach { snap ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onLinkSnapshot(project.id, snap)
                                                showLinkPicker = false
                                            }
                                            .testTag("link_snapshot_${snap.sourceId}")
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = snap.title,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = snap.studioLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text("Link", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    if (project.linkedItems.isEmpty()) {
                        Text(
                            text = "Link chats, research reports, documents, images, videos, code snippets, or translations to keep them grouped under this project.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            project.linkedItems.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${item.itemType.label}: ${item.title}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.preview.isNotBlank()) {
                                                    Text(
                                                        text = item.preview,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            TextButton(onClick = { onUnlinkItem(project.id, item.id) }) {
                                                Text("Remove")
                                            }
                                        }
                                        // Cross-Studio Workflow Buttons
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .horizontalScroll(rememberScrollState())
                                                .padding(top = 4.dp)
                                        ) {
                                            if (item.itemType == WorkspaceItemType.RESEARCH || item.itemType == WorkspaceItemType.TRANSLATION) {
                                                OutlinedButton(
                                                    onClick = { onTransferToWriting(item.title, item.preview, "article") },
                                                    modifier = Modifier.testTag("transfer_to_writing_${item.id}")
                                                ) {
                                                    Text("Send to Writing Studio")
                                                }
                                            }
                                            if (item.itemType == WorkspaceItemType.DOCUMENT) {
                                                OutlinedButton(
                                                    onClick = { onTransferToFileAnalysis(item.sourceId) },
                                                    modifier = Modifier.testTag("transfer_to_file_analysis_${item.id}")
                                                ) {
                                                    Text("Open in File Analysis")
                                                }
                                            }
                                            if (item.itemType == WorkspaceItemType.WRITING || item.itemType == WorkspaceItemType.RESEARCH || item.itemType == WorkspaceItemType.NOTE) {
                                                OutlinedButton(
                                                    onClick = { onTransferToVideoScript("${item.title}\n\n${item.preview}") },
                                                    modifier = Modifier.testTag("transfer_to_video_${item.id}")
                                                ) {
                                                    Text("Send to Video Studio")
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
        }

        // Project Tasks & Notes
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Project Tasks (${project.tasks.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = taskTitle,
                            onValueChange = { taskTitle = it },
                            label = { Text("Add Project Task") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("project_new_task_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onAddTask(project.id, taskTitle, taskPriority)
                                taskTitle = ""
                            },
                            modifier = Modifier.testTag("project_add_task_button")
                        ) {
                            Text("Add")
                        }
                    }
                    project.tasks.forEach { t ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTask(project.id, t.id) }
                                .padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (t.completed) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (t.completed) "Completed" else "Pending"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = t.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(t.priority, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Project Notes (${project.notes.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text("Note Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_new_note_title")
                    )
                    OutlinedTextField(
                        value = noteContent,
                        onValueChange = { noteContent = it },
                        label = { Text("Note Content") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_new_note_content")
                    )
                    Button(
                        onClick = {
                            onAddNote(project.id, noteTitle, noteContent, noteFolder)
                            noteTitle = ""
                            noteContent = ""
                        },
                        modifier = Modifier.testTag("project_add_note_button")
                    ) {
                        Text("Save Note")
                    }
                    project.notes.forEach { n ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(n.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                if (n.content.isNotBlank()) {
                                    Text(n.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Collaboration & Privacy Control Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Collaboration & Privacy",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = if (project.visibility == ProjectVisibility.PRIVATE) {
                            "Private to project owner only. Public links are disabled."
                        } else {
                            "Shared only with explicitly invited collaborators (${project.collaborators.size})."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = project.visibility == ProjectVisibility.PRIVATE,
                            onClick = { onUpdateVisibility(project.id, ProjectVisibility.PRIVATE, true) },
                            label = { Text("Private") },
                            modifier = Modifier.testTag("visibility_private_chip")
                        )
                        FilterChip(
                            selected = project.visibility == ProjectVisibility.COLLABORATORS,
                            onClick = {
                                if (project.visibility != ProjectVisibility.COLLABORATORS) {
                                    showVisibilityConfirm = true
                                }
                            },
                            label = { Text("Collaborators") },
                            modifier = Modifier.testTag("visibility_collab_chip")
                        )
                    }

                    if (showVisibilityConfirm) {
                        InlineConfirmationCard(
                            title = "Enable Collaborator Access?",
                            message = "Only explicitly invited collaborator emails with assigned Viewer or Editor roles will gain access.",
                            confirmLabel = "Enable Invited Access",
                            confirmTag = "confirm_visibility_collab_button",
                            cancelTag = "cancel_visibility_collab_button",
                            onConfirm = {
                                onUpdateVisibility(project.id, ProjectVisibility.COLLABORATORS, true)
                                showVisibilityConfirm = false
                            },
                            onCancel = { showVisibilityConfirm = false }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = inviteEmail,
                            onValueChange = { inviteEmail = it },
                            label = { Text("Collaborator Email") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("collab_invite_email_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onInviteCollaborator(project.id, inviteEmail, inviteRole)
                                inviteEmail = ""
                            },
                            modifier = Modifier.testTag("collab_invite_button")
                        ) {
                            Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Invite")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(CollaboratorRole.VIEWER, CollaboratorRole.EDITOR).forEach { r ->
                            FilterChip(
                                selected = inviteRole == r,
                                onClick = { inviteRole = r },
                                label = { Text(r.label) },
                                modifier = Modifier.testTag("collab_role_${r.wireId}")
                            )
                        }
                    }

                    project.collaborators.forEach { c ->
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${c.email} (${c.role.label})", style = MaterialTheme.typography.bodySmall)
                            TextButton(
                                onClick = { onRevokeCollaborator(project.id, c.id) },
                                modifier = Modifier.testTag("revoke_collab_${c.id}")
                            ) {
                                Text("Revoke")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkspaceAssistantScreen(
    state: WorkspaceHubUiState,
    onSelectProject: (String) -> Unit,
    onSelectMode: (WorkspaceAssistantMode) -> Unit,
    onPromptChange: (String) -> Unit,
    onRunAssistant: () -> Unit,
    onConfirmTasks: () -> Unit,
    onDismissTasks: () -> Unit
) {
    val strings = LocalAppStrings.current.workspaceHub
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_assistant_screen")
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "AI Project Assistant",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state.capabilities.aiAssistantAvailable) {
                            "Grounded strictly in your accessible project notes, tasks, saved items, and activity."
                        } else {
                            strings.aiNotConfiguredNotice
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.projects.isNotEmpty()) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    state.projects.filterNot { it.isArchived }.forEach { p ->
                        FilterChip(
                            selected = state.selectedProjectId == p.id,
                            onClick = { onSelectProject(p.id) },
                            label = { Text(p.name) }
                        )
                    }
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                WorkspaceAssistantMode.entries.forEach { m ->
                    FilterChip(
                        selected = state.assistantMode == m,
                        onClick = { onSelectMode(m) },
                        label = { Text(m.label) },
                        modifier = Modifier.testTag("assistant_mode_${m.wireId}")
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    OutlinedTextField(
                        value = state.assistantPrompt,
                        onValueChange = onPromptChange,
                        label = { Text("Ask about project docs, activity, tasks, or next steps") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_assistant_prompt_input")
                    )
                    Button(
                        onClick = onRunAssistant,
                        enabled = !state.isAssistantLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_assistant_run_button")
                    ) {
                        Text(if (state.isAssistantLoading) "Analyzing accessible content..." else "Run Project Assistant")
                    }
                }
            }
        }

        if (!state.assistantError.isNullOrBlank()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = state.assistantError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        state.assistantResult?.let { res ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Answer (${res.provider} · ${res.groundedSourceCount} grounded records)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(res.answer, style = MaterialTheme.typography.bodyMedium)
                        if (res.nextSteps.isNotEmpty()) {
                            Text("Recommended Next Steps", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            res.nextSteps.forEach { step ->
                                Text("• $step", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(
                            text = res.disclaimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (state.pendingAssistantTasks.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Suggested Tasks (Confirm Before Adding)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        state.pendingAssistantTasks.forEach { t ->
                            Text("• ${t.title} [${t.priority}]", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismissTasks) { Text("Dismiss") }
                            Button(
                                onClick = onConfirmTasks,
                                modifier = Modifier.testTag("confirm_add_assistant_tasks_button")
                            ) {
                                Text("Confirm & Add Tasks")
                            }
                        }
                    }
                }
            }
        }
    }
}
