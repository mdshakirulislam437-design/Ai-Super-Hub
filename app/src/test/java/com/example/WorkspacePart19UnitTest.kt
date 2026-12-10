package com.example

import com.example.network.ChatApiFactory
import com.example.workspace.CollaboratorRole
import com.example.workspace.CollaboratorStatus
import com.example.workspace.ProjectVisibility
import com.example.workspace.SearchDateRangeFilter
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.WorkspaceAssistantMode
import com.example.workspace.WorkspaceCollaborator
import com.example.workspace.WorkspaceDomainHelpers
import com.example.workspace.WorkspaceFolder
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceLinkedItem
import com.example.workspace.WorkspaceProject
import com.example.workspace.WorkspaceProjectNote
import com.example.workspace.WorkspaceRepository
import com.example.workspace.WorkspaceSavedItem
import com.example.workspace.WorkspaceService
import com.example.workspace.WorkspaceStoreDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WorkspacePart19UnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `folder cycle detection prevents self and descendant cycles and builds breadcrumbs`() {
        val root = WorkspaceFolder(id = "f1", workspaceId = "ws1", ownerId = "u1", name = "Product")
        val child = WorkspaceFolder(id = "f2", workspaceId = "ws1", ownerId = "u1", parentFolderId = "f1", name = "Design")
        val grand = WorkspaceFolder(id = "f3", workspaceId = "ws1", ownerId = "u1", parentFolderId = "f2", name = "Assets")
        val folders = listOf(root, child, grand)

        assertTrue(WorkspaceDomainHelpers.wouldCreateFolderCycle(folders, "f1", "f1"))
        assertTrue(WorkspaceDomainHelpers.wouldCreateFolderCycle(folders, "f1", "f3"))
        assertFalse(WorkspaceDomainHelpers.wouldCreateFolderCycle(folders, "f3", "f1"))
        assertFalse(WorkspaceDomainHelpers.wouldCreateFolderCycle(folders, "f2", null))

        val crumbNames = WorkspaceDomainHelpers.folderBreadcrumb(folders, "f3").map { it.name }
        assertEquals(listOf("Product", "Design", "Assets"), crumbNames)
    }

    @Test
    fun `project access enforces private default, owner isolation, and collaborator roles`() {
        val privateProj = WorkspaceProject(
            id = "p_priv",
            ownerId = "owner_1",
            name = "Private Roadmap",
            visibility = ProjectVisibility.PRIVATE,
            collaborators = listOf(
                WorkspaceCollaborator(
                    id = "c1",
                    email = "col@example.com",
                    role = CollaboratorRole.EDITOR,
                    status = CollaboratorStatus.INVITED
                )
            )
        )
        assertTrue(WorkspaceDomainHelpers.isOwner(privateProj, "owner_1"))
        assertTrue(WorkspaceDomainHelpers.canReadProject(privateProj, "owner_1", "owner@example.com"))
        // Even if collaborator exists in list, PRIVATE visibility blocks non-owners
        assertFalse(WorkspaceDomainHelpers.canReadProject(privateProj, "other_uid", "col@example.com"))
        assertFalse(WorkspaceDomainHelpers.canEditProject(privateProj, "other_uid", "col@example.com"))

        val sharedProj = privateProj.copy(
            visibility = ProjectVisibility.COLLABORATORS,
            collaborators = listOf(
                WorkspaceCollaborator(
                    id = "c_view",
                    email = "viewer@example.com",
                    role = CollaboratorRole.VIEWER,
                    status = CollaboratorStatus.ACTIVE
                ),
                WorkspaceCollaborator(
                    id = "c_edit",
                    email = "editor@example.com",
                    role = CollaboratorRole.EDITOR,
                    status = CollaboratorStatus.ACTIVE
                ),
                WorkspaceCollaborator(
                    id = "c_revoked",
                    email = "revoked@example.com",
                    role = CollaboratorRole.EDITOR,
                    status = CollaboratorStatus.REVOKED
                )
            )
        )
        assertTrue(WorkspaceDomainHelpers.canReadProject(sharedProj, "u2", "viewer@example.com"))
        assertFalse(WorkspaceDomainHelpers.canEditProject(sharedProj, "u2", "viewer@example.com"))
        assertTrue(WorkspaceDomainHelpers.canEditProject(sharedProj, "u3", "editor@example.com"))
        assertFalse(WorkspaceDomainHelpers.canReadProject(sharedProj, "u4", "revoked@example.com"))
        assertFalse(WorkspaceDomainHelpers.canReadProject(sharedProj, "u5", "stranger@example.com"))
    }

    @Test
    fun `universal search filters by content type, project, date range and isolates private projects`() {
        val now = 1_750_000_000_000L
        val oldTs = now - 40L * 24L * 60L * 60L * 1000L

        val ownedProject = WorkspaceProject(
            id = "p1",
            ownerId = "u1",
            name = "Launch Kit",
            description = "Marketing research and scripts",
            category = "Marketing",
            visibility = ProjectVisibility.PRIVATE,
            linkedItems = listOf(
                WorkspaceLinkedItem(
                    id = "l1",
                    itemType = WorkspaceItemType.RESEARCH,
                    sourceId = "res_1",
                    title = "Competitor Brief",
                    preview = "Quarterly analysis report",
                    sizeBytes = 2048L,
                    addedAtMillis = now - 1000L
                )
            ),
            notes = listOf(
                WorkspaceProjectNote(
                    id = "n1",
                    title = "Launch Checklist Note",
                    content = "Review video script before release",
                    updatedAtMillis = now - 500L
                )
            ),
            updatedAtMillis = now - 100L
        )
        val foreignPrivateProject = WorkspaceProject(
            id = "p_foreign",
            ownerId = "u_other",
            name = "Secret Foreign Research",
            description = "Should never leak to u1",
            visibility = ProjectVisibility.PRIVATE,
            updatedAtMillis = now
        )
        val savedItems = listOf(
            WorkspaceSavedItem(
                id = "s1",
                ownerId = "u1",
                category = "Engineering",
                itemType = WorkspaceItemType.CODING,
                sourceId = "code_1",
                title = "Compose Auth Interceptor",
                contentPreview = "Kotlin Retrofit bearer interceptor",
                sizeBytes = 1024L,
                projectId = "p1",
                updatedAtMillis = now - 2000L
            ),
            WorkspaceSavedItem(
                id = "s_old",
                ownerId = "u1",
                category = "Archive",
                itemType = WorkspaceItemType.WRITING,
                sourceId = "write_old",
                title = "Old Research Draft",
                contentPreview = "Legacy analysis draft",
                sizeBytes = 512L,
                updatedAtMillis = oldTs
            ),
            WorkspaceSavedItem(
                id = "s_other_user",
                ownerId = "u_other",
                itemType = WorkspaceItemType.WRITING,
                sourceId = "write_other",
                title = "Secret Foreign Writing",
                updatedAtMillis = now
            )
        )
        val snapshots = listOf(
            StudioSnapshotItem(
                sourceId = "chat_9",
                itemType = WorkspaceItemType.CHAT,
                title = "Kotlin Architecture Discussion",
                preview = "Modular studio navigation checklist",
                timestampMillis = now - 300L
            )
        )

        val allU1 = WorkspaceDomainHelpers.searchAll(
            query = "",
            typeFilter = null,
            projectIdFilter = null,
            dateRange = SearchDateRangeFilter.ALL,
            nowMillis = now,
            currentUserId = "u1",
            currentUserEmail = "u1@example.com",
            projects = listOf(ownedProject, foreignPrivateProject),
            savedItems = savedItems,
            studioSnapshots = snapshots
        )
        assertFalse(allU1.any { it.title.contains("Secret Foreign") })
        assertTrue(allU1.any { it.sourceId == "p1" })
        assertTrue(allU1.any { it.sourceId == "chat_9" })

        val codingOnly = WorkspaceDomainHelpers.searchAll(
            query = "Interceptor",
            typeFilter = WorkspaceItemType.CODING,
            projectIdFilter = "p1",
            dateRange = SearchDateRangeFilter.LAST_7_DAYS,
            nowMillis = now,
            currentUserId = "u1",
            currentUserEmail = "u1@example.com",
            projects = listOf(ownedProject),
            savedItems = savedItems,
            studioSnapshots = snapshots
        )
        assertEquals(1, codingOnly.size)
        assertEquals("code_1", codingOnly.first().sourceId)

        val last7Days = WorkspaceDomainHelpers.searchAll(
            query = "Old Research",
            typeFilter = null,
            projectIdFilter = null,
            dateRange = SearchDateRangeFilter.LAST_7_DAYS,
            nowMillis = now,
            currentUserId = "u1",
            currentUserEmail = "u1@example.com",
            projects = listOf(ownedProject),
            savedItems = savedItems,
            studioSnapshots = snapshots
        )
        assertTrue(last7Days.isEmpty())
    }

    @Test
    fun `reference storage deduplicates shared assets and redacts query tokens`() {
        val proj = WorkspaceProject(
            id = "p1",
            ownerId = "u1",
            name = "Assets",
            linkedItems = listOf(
                WorkspaceLinkedItem(
                    id = "l1",
                    itemType = WorkspaceItemType.DOCUMENT,
                    sourceId = "doc_1",
                    title = "Spec PDF",
                    sizeBytes = 4096L
                )
            )
        )
        val savedDuplicate = WorkspaceSavedItem(
            id = "s1",
            ownerId = "u1",
            itemType = WorkspaceItemType.DOCUMENT,
            sourceId = "doc_1",
            title = "Spec PDF",
            sizeBytes = 4096L
        )
        val savedUnique = WorkspaceSavedItem(
            id = "s2",
            ownerId = "u1",
            itemType = WorkspaceItemType.IMAGE,
            sourceId = "img_2",
            title = "Banner",
            sizeBytes = 2048L
        )

        val total = WorkspaceDomainHelpers.calculateReferenceStorageBytes(
            projects = listOf(proj),
            savedItems = listOf(savedDuplicate, savedUnique)
        )
        assertEquals(6144L, total)

        val cleaned = WorkspaceDomainHelpers.sanitizeSecureRef("https://cdn.example.com/file.pdf?token=secret123&page=1")
        assertFalse(cleaned.contains("secret123"))
        assertTrue(cleaned.contains("token=REDACTED"))
    }

    @Test
    fun `repository persists per user workspace documents cleanly and exports valid JSON backup`() {
        val repo = WorkspaceRepository(tempFolder.newFolder("ws_repo"), ChatApiFactory.moshi)
        val u1Initial = repo.load("user_alpha")
        assertTrue(u1Initial.workspaces.isNotEmpty())
        assertEquals("user_alpha", u1Initial.userId)

        val updatedDoc = u1Initial.copy(
            projects = listOf(
                WorkspaceProject(
                    id = "p_alpha",
                    workspaceId = u1Initial.activeWorkspaceId,
                    ownerId = "user_alpha",
                    name = "Alpha Project"
                )
            )
        )
        repo.save("user_alpha", updatedDoc)

        val u1Reloaded = repo.load("user_alpha")
        assertEquals(1, u1Reloaded.projects.size)
        assertEquals("Alpha Project", u1Reloaded.projects.first().name)

        // Separate user remains isolated
        val u2Doc = repo.load("user_beta")
        assertTrue(u2Doc.projects.isEmpty())

        val json = WorkspaceDomainHelpers.exportBackupJson(u1Reloaded, ChatApiFactory.moshi)
        assertTrue(json.contains("Alpha Project"))
        assertTrue(json.contains("user_alpha"))

        // Unconfigured WorkspaceService returns honest error for AI assistant rather than fake output
        val service = WorkspaceService(apiService = null)
        val aiRes = runBlocking {
            service.runProjectAssistant(
                project = updatedDoc.projects.first(),
                mode = WorkspaceAssistantMode.SUMMARIZE_ACTIVITY,
                prompt = "Summarize project",
                language = "en",
                savedItems = emptyList(),
                recentActivities = emptyList()
            )
        }
        assertTrue(aiRes.isFailure)
        assertTrue(aiRes.exceptionOrNull()?.message?.contains("not configured", ignoreCase = true) == true)
    }
}
