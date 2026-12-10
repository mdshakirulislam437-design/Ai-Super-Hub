package com.example

import com.example.data.LanguageData
import com.example.writing.UndoRedoHistoryManager
import com.example.writing.WritingDocumentExporter
import com.example.writing.WritingDocumentItem
import com.example.writing.WritingDomainHelpers
import com.example.writing.WritingExportFormat
import com.example.writing.WritingPaneLayoutMode
import com.example.writing.WritingRepository
import com.example.writing.WritingStudioSection
import com.example.writing.WritingTemplatesData
import com.example.writing.WritingToolType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipInputStream

class WritingStudioPart16UnitTest {

    @Test
    fun wordAndCharacterCountsMatchLiveEditorBuffer() {
        assertEquals(0 to 0, WritingDomainHelpers.countWordsAndChars(""))
        assertEquals(0 to 4, WritingDomainHelpers.countWordsAndChars("    "))
        assertEquals(5 to 27, WritingDomainHelpers.countWordsAndChars("AI Writing Studio works cleanly".take(27)))
        assertEquals(4 to 24, WritingDomainHelpers.countWordsAndChars("বাংলা লেখার  শব্দ   গণনা"))
    }

    @Test
    fun undoRedoHistoryManagerHandlesEditsUndoRedoAndBranchDiscard() {
        val manager = UndoRedoHistoryManager("Draft start")
        assertFalse(manager.canUndo)
        assertFalse(manager.canRedo)

        manager.push("Draft start one")
        manager.push("Draft start one two")
        assertTrue(manager.canUndo)
        assertFalse(manager.canRedo)

        assertEquals("Draft start one", manager.undo())
        assertTrue(manager.canRedo)
        assertEquals("Draft start one two", manager.redo())
        assertEquals("Draft start one", manager.undo())

        // Editing after undo clears redo branch
        manager.push("Draft branched")
        assertFalse(manager.canRedo)
        assertNull(manager.redo())
        assertEquals("Draft branched", manager.currentText)
    }

    @Test
    fun repositoryEnforcesPerUserIsolationRenameFavoritesAndDelete() {
        val tempDir = Files.createTempDirectory("writing_repo_test").toFile()
        try {
            val repo = WritingRepository { tempDir }
            val docA = WritingDocumentItem(
                id = "doc_1",
                userId = "uid_alpha",
                title = "Solar Article",
                toolTypeWire = WritingToolType.ARTICLE.wireId,
                content = "Microgrids help clinics stay powered.",
                language = "en",
                isDraft = true
            )
            val savedA = repo.saveDocument("uid_alpha", docA)
            assertTrue(savedA.isSuccess)
            assertEquals(5, savedA.getOrThrow().wordCount)

            // Cross-user save rejected
            val crossSave = repo.saveDocument("uid_beta", docA)
            assertTrue(crossSave.isFailure)
            assertTrue(crossSave.exceptionOrNull() is SecurityException)

            // User B sees zero documents
            assertTrue(repo.listDocuments("uid_beta").isEmpty())

            // Rename, toggle favorite, filter, then delete
            val renamed = repo.renameDocument("uid_alpha", "doc_1", "Community Solar Report")
            assertTrue(renamed.isSuccess)
            assertEquals("Community Solar Report", renamed.getOrThrow().title)

            val fav = repo.toggleFavorite("uid_alpha", "doc_1")
            assertTrue(fav.isSuccess)
            assertTrue(fav.getOrThrow().isFavorite)

            val allAlpha = repo.listDocuments("uid_alpha")
            assertEquals(1, WritingDomainHelpers.filterDocuments(allAlpha, "solar", draftsOnly = true, favoritesOnly = true).size)
            assertEquals(0, WritingDomainHelpers.filterDocuments(allAlpha, "missing_term").size)

            assertTrue(repo.deleteDocument("uid_alpha", "doc_1").isSuccess)
            assertTrue(repo.listDocuments("uid_alpha").isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun templatesIncludeHonestCvPlaceholdersAndCoverAllMajorWorkflows() {
        val templates = WritingTemplatesData.allTemplates
        assertTrue(templates.size >= 8)
        val cvTemplate = templates.firstOrNull { it.id == "tpl_cv_honest" }
        assertTrue(cvTemplate != null)
        assertTrue(cvTemplate!!.starterBody.contains("[Your Full Name]"))
        assertTrue(cvTemplate.starterBody.contains("[Job Title]"))
    }

    @Test
    fun exporterBuildsValidTxtAndDocxArchiveWithWordDocumentXml() {
        val txt = WritingDocumentExporter.buildPlainTextPayload(
            title = "Q4 Notes",
            language = "en",
            content = "Prepared draft body."
        )
        assertTrue(txt.contains("Q4 Notes"))
        assertTrue(txt.contains("Prepared draft body."))

        val docxBytes = WritingDocumentExporter.buildDocxBytes(
            title = "Q4 Notes",
            content = "Line 1\nLine 2 & Symbols <ok>"
        )
        assertTrue(docxBytes.isNotEmpty())

        var foundWordXml = false
        ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    foundWordXml = true
                    val xml = String(zis.readAllBytes())
                    assertTrue(xml.contains("Line 2 &amp; Symbols &lt;ok&gt;"))
                }
                entry = zis.nextEntry
            }
        }
        assertTrue(foundWordXml)

        val tempTxt = File.createTempFile("writing_verify", ".txt")
        tempTxt.writeText(txt)
        assertTrue(WritingDocumentExporter.verifyWrittenFile(tempTxt, WritingExportFormat.TXT))
        tempTxt.delete()
    }

    @Test
    fun localizationAndResponsiveLayoutAndSectionsCoverAllElevenScreens() {
        assertEquals(11, WritingStudioSection.entries.size)
        assertEquals(WritingPaneLayoutMode.COMPACT, WritingDomainHelpers.computeLayoutMode(411))
        assertEquals(WritingPaneLayoutMode.MEDIUM, WritingDomainHelpers.computeLayoutMode(700))
        assertEquals(WritingPaneLayoutMode.EXPANDED, WritingDomainHelpers.computeLayoutMode(900))

        val bn = LanguageData.getStrings("bn")
        val en = LanguageData.getStrings("en")
        val ar = LanguageData.getStrings("ar")
        assertEquals("AI রাইটিং", bn.aiWriting)
        assertEquals("AI রাইটিং স্টুডিও", bn.writingStudio.studioTitle)
        assertEquals("AI Writing", en.aiWriting)
        assertEquals("AI Writing Studio", en.writingStudio.studioTitle)
        assertEquals("الكتابة بالذكاء الاصطناعي", ar.aiWriting)
    }
}
