package com.example

import com.example.data.LanguageData
import com.example.files.AnalyzedFileItem
import com.example.files.FileAnalysisDomainHelpers
import com.example.files.FileAnalysisExporter
import com.example.files.FileAnalysisParser
import com.example.files.FileAnalysisRecord
import com.example.files.FileAnalysisRepository
import com.example.files.FileAnalysisService
import com.example.files.FileCategory
import com.example.files.FileExtractionStatus
import com.example.files.SpreadsheetAnalytics
import com.example.network.BackendConfiguration
import com.example.network.UnauthenticatedBackendAuthProvider
import com.example.service.AIConfigurationService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class FileAnalysisPart15UnitTest {

    private fun buildZipArchive(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            entries.forEach { (name, payload) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(payload)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun fileValidationBlocksExecutablesOversizedAndSpoofedSignatures() {
        // Accept valid document & image candidates with proper magic bytes
        assertTrue(
            FileAnalysisDomainHelpers.validateFileCandidate(
                fileName = "quarterly.pdf",
                mimeType = "application/pdf",
                sizeBytes = 2_048L,
                headerBytes = "%PDF-1.7\n".toByteArray(StandardCharsets.US_ASCII)
            ).isSuccess
        )
        assertTrue(
            FileAnalysisDomainHelpers.validateFileCandidate(
                fileName = "budget.xlsx",
                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                sizeBytes = 4_096L,
                headerBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
            ).isSuccess
        )
        assertTrue(
            FileAnalysisDomainHelpers.validateFileCandidate(
                fileName = "diagram.png",
                mimeType = "image/png",
                sizeBytes = 1_024L,
                headerBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
            ).isSuccess
        )

        // Block dangerous executables/scripts
        listOf("payload.exe", "run.sh", "install.apk", "script.bat", "macro.jar").forEach { bad ->
            assertTrue(
                "Expected $bad to be blocked",
                FileAnalysisDomainHelpers.validateFileCandidate(
                    fileName = bad,
                    mimeType = "application/octet-stream",
                    sizeBytes = 512L
                ).isFailure
            )
        }

        // Enforce 12 MB ceiling and empty check
        assertTrue(
            FileAnalysisDomainHelpers.validateFileCandidate(
                fileName = "empty.txt",
                mimeType = "text/plain",
                sizeBytes = 0L
            ).isFailure
        )
        assertTrue(
            FileAnalysisDomainHelpers.validateFileCandidate(
                fileName = "oversized.txt",
                mimeType = "text/plain",
                sizeBytes = FileAnalysisDomainHelpers.MAX_UPLOAD_BYTES + 1L
            ).isFailure
        )

        // Catch extension spoofing (PNG magic bytes renamed to .pdf)
        val spoofed = FileAnalysisDomainHelpers.validateFileCandidate(
            fileName = "fake.pdf",
            mimeType = "application/pdf",
            sizeBytes = 128L,
            headerBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
        )
        assertTrue(spoofed.isFailure)
        assertTrue(spoofed.exceptionOrNull()?.message?.contains("signature", ignoreCase = true) == true)
    }

    @Test
    fun parsesDocxParagraphsAndTablesFromOoxmlZip() {
        val docXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>EXECUTIVE SUMMARY:</w:t></w:r></w:p>
                <w:p><w:r><w:t>Revenue rose 18% in Q4 across Dhaka and Sylhet.</w:t></w:r></w:p>
                <w:tbl>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Region</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Growth</w:t></w:r></w:p></w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Dhaka</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>18%</w:t></w:r></w:p></w:tc>
                  </w:tr>
                </w:tbl>
              </w:body>
            </w:document>
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)

        val docxBytes = buildZipArchive(
            mapOf(
                "[Content_Types].xml" to "<Types/>".toByteArray(),
                "word/document.xml" to docXml
            )
        )

        val parsed = FileAnalysisParser.parseFromBytes(
            userId = "u1",
            fileName = "q4_report.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            bytes = docxBytes
        ).getOrThrow()

        assertEquals(FileCategory.DOCUMENT, parsed.category)
        assertEquals(FileExtractionStatus.EXTRACTED, parsed.extractionStatus)
        assertTrue(parsed.extractedText.contains("EXECUTIVE SUMMARY"))
        assertTrue(parsed.extractedText.contains("Revenue rose 18% in Q4"))
        assertTrue(parsed.extractedText.contains("Dhaka"))
        assertTrue(parsed.headings.contains("EXECUTIVE SUMMARY"))
    }

    @Test
    fun parsesCsvAndXlsxAndComputesSpreadsheetStatisticsAndAnomalies() {
        val csvPayload = """
            Month,Revenue,Expenses
            Jan,100,40
            Feb,120,45
            Mar,110,42
            Apr,115,43
            May,,50
            Jun,900,48
            Jan,100,40
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)

        val csvItem = FileAnalysisParser.parseFromBytes(
            userId = "u1",
            fileName = "sales.csv",
            mimeType = "text/csv",
            bytes = csvPayload
        ).getOrThrow()

        assertEquals(FileCategory.SPREADSHEET, csvItem.category)
        assertEquals(1, csvItem.sheets.size)
        val rpt = csvItem.spreadsheetReports.single()
        assertEquals(7, rpt.rowCount)
        assertEquals(3, rpt.columnCount)
        assertEquals(1, rpt.totalMissingCells)
        assertEquals(1, rpt.duplicateRowCount)

        val revStats = rpt.columnStats.first { it.columnName == "Revenue" }
        assertEquals(6, revStats.nonEmptyCount)
        assertEquals(1, revStats.missingCount)
        assertEquals(100.0, revStats.min!!, 0.01)
        assertEquals(900.0, revStats.max!!, 0.01)
        assertEquals(1445.0, revStats.sum!!, 0.01)
        assertNotNull(rpt.chartCandidateColumn)
        assertTrue(rpt.anomalies.any { it.contains("duplicate", ignoreCase = true) })

        val csvStatsRows = SpreadsheetAnalytics.reportToCsvRows(rpt)
        assertTrue(csvStatsRows.size >= 4)
        assertEquals("Column", csvStatsRows.first().first())

        // Also test multi-sheet XLSX parsing with sharedStrings + workbook sheet names
        val xlsxBytes = buildZipArchive(
            mapOf(
                "xl/workbook.xml" to """
                    <workbook><sheets><sheet name="Revenue2026" sheetId="1" r:id="rId1"/></sheets></workbook>
                """.trimIndent().toByteArray(),
                "xl/sharedStrings.xml" to """
                    <sst><si><t>Quarter</t></si><si><t>Total</t></si><si><t>Q1</t></si></sst>
                """.trimIndent().toByteArray(),
                "xl/worksheets/sheet1.xml" to """
                    <worksheet><sheetData>
                      <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c></row>
                      <row r="2"><c r="A2" t="s"><v>2</v></c><c r="B2"><v>4250</v></c></row>
                    </sheetData></worksheet>
                """.trimIndent().toByteArray()
            )
        )
        val xlsxItem = FileAnalysisParser.parseFromBytes(
            userId = "u1",
            fileName = "finance.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            bytes = xlsxBytes
        ).getOrThrow()

        assertEquals("Revenue2026", xlsxItem.sheets.single().name)
        assertEquals(listOf("Quarter", "Total"), xlsxItem.sheets.single().headers)
        assertEquals(listOf("Q1", "4250"), xlsxItem.sheets.single().rows.single())
    }

    @Test
    fun parsesPptxSlidesSpeakerNotesAndEmbeddedMediaNames() {
        val pptxBytes = buildZipArchive(
            mapOf(
                "ppt/slides/slide1.xml" to """
                    <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <p:cSld><p:spTree><p:sp><p:txBody>
                        <a:p><a:r><a:t>AI Launch Roadmap</a:t></a:r></a:p>
                        <a:p><a:r><a:t>Milestone 1 ships in May</a:t></a:r></a:p>
                      </p:txBody></p:sp></p:spTree></p:cSld>
                    </p:sld>
                """.trimIndent().toByteArray(),
                "ppt/notesSlides/notesSlide1.xml" to """
                    <p:notes xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <a:p><a:r><a:t>Mention security audit timeline</a:t></a:r></a:p>
                    </p:notes>
                """.trimIndent().toByteArray(),
                "ppt/media/architecture_diagram.png" to byteArrayOf(1, 2, 3, 4)
            )
        )

        val pptxItem = FileAnalysisParser.parseFromBytes(
            userId = "u1",
            fileName = "roadmap.pptx",
            mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            bytes = pptxBytes
        ).getOrThrow()

        assertEquals(FileCategory.PRESENTATION, pptxItem.category)
        assertEquals(FileExtractionStatus.EXTRACTED, pptxItem.extractionStatus)
        assertEquals(1, pptxItem.slides.size)
        assertEquals("AI Launch Roadmap", pptxItem.slides.single().title)
        assertEquals("Mention security audit timeline", pptxItem.slides.single().speakerNotes)
        assertEquals(listOf("architecture_diagram.png"), pptxItem.embeddedMediaNames)
        assertTrue(pptxItem.extractedText.contains("[Slide 1]"))
    }

    @Test
    fun parsesSearchablePdfAndHonestyFlagsScannedPdfWithoutText() {
        val textPdf = "%PDF-1.4\n1 0 obj\n<<>>\nstream\nBT\n(Quarterly Summary) Tj\n(Profit increased to 25 percent) Tj\nET\nendstream\nendobj\n%%EOF"
            .toByteArray(StandardCharsets.ISO_8859_1)

        val parsedTextPdf = FileAnalysisParser.parseFromBytes(
            userId = "u1",
            fileName = "summary.pdf",
            mimeType = "application/pdf",
            bytes = textPdf,
            pdfPageCountHint = 1
        ).getOrThrow()

        assertEquals(1, parsedTextPdf.pdfPages.size)
        assertTrue(parsedTextPdf.extractedText.contains("[Page 1]"))
        assertTrue(parsedTextPdf.extractedText.contains("Profit increased to 25 percent"))

        val scannedPdf = "%PDF-1.4\n1 0 obj\n<< /Subtype /Image >>\nendobj\n%%EOF"
            .toByteArray(StandardCharsets.ISO_8859_1)

        val parsedScanned = FileAnalysisParser.parseFromBytes(
            userId = "u1",
            fileName = "scan.pdf",
            mimeType = "application/pdf",
            bytes = scannedPdf,
            pdfPageCountHint = 2
        ).getOrThrow()

        assertEquals(FileExtractionStatus.UNREADABLE, parsedScanned.extractionStatus)
        assertTrue(parsedScanned.extractedText.isBlank())
        assertTrue(parsedScanned.extractionNote.contains("Vision/OCR", ignoreCase = true))
    }

    @Test
    fun multiFileComparisonAndUnconfiguredBackendFailHonestlyWithoutFakingAnswers() = runBlocking {
        val service = FileAnalysisService(
            configService = AIConfigurationService(BackendConfiguration(rawBaseUrl = "")),
            authProvider = UnauthenticatedBackendAuthProvider()
        )
        assertFalse(service.isBackendConfigured)

        val readable = AnalyzedFileItem(
            id = "f1",
            userId = "u1",
            fileName = "notes.txt",
            displayLabel = "notes.txt",
            extension = "txt",
            category = FileCategory.DOCUMENT,
            mimeType = "text/plain",
            sizeBytes = 64L,
            extractedText = "Budget approved: $50,000",
            extractionStatus = FileExtractionStatus.EXTRACTED,
            extractionNote = "Full text"
        )
        val unreadableScan = AnalyzedFileItem(
            id = "f2",
            userId = "u1",
            fileName = "scanned_contract.pdf",
            displayLabel = "scanned_contract.pdf",
            extension = "pdf",
            category = FileCategory.DOCUMENT,
            mimeType = "application/pdf",
            sizeBytes = 4096L,
            extractedText = "",
            extractionStatus = FileExtractionStatus.UNREADABLE,
            extractionNote = "No extractable text"
        )

        // Compare with unreadable file refuses comparison and names the unreadable file explicitly
        val compareUnreadable = service.compareFiles(listOf(readable, unreadableScan), "Budget")
        assertTrue(compareUnreadable.isSuccess)
        val cmp = compareUnreadable.getOrThrow()
        assertFalse(cmp.comparable)
        assertEquals(listOf("scanned_contract.pdf"), cmp.unreadableFiles)
        assertTrue(cmp.comparisonSummary.contains("scanned_contract.pdf"))

        // Analysis & chat fail cleanly instead of mocking responses when backend is not configured
        val analyzeRes = service.analyzeFile(readable, "summary")
        assertTrue(analyzeRes.isFailure)

        val chatRes = service.chatWithFiles(listOf(readable), "What is the budget?", emptyList())
        assertTrue(chatRes.isFailure)

        val ocrRes = service.analyzeImageFile(
            readable.copy(category = FileCategory.IMAGE, fileName = "receipt.png", imageBase64 = "ZmFrZQ=="),
            task = "ocr"
        )
        assertTrue(ocrRes.isFailure)
    }

    @Test
    fun exporterBuildsVerifiedTxtCsvAndDocxPayloads() {
        val txt = FileAnalysisExporter.buildPlainTextPayload(
            title = "Audit Brief",
            sourceFiles = listOf("audit.pdf"),
            references = listOf("Page 1"),
            bodyText = "All controls passed."
        )
        assertTrue(txt.contains("Audit Brief"))
        assertTrue(txt.contains("Source Files: audit.pdf"))
        assertTrue(txt.contains("References: Page 1"))

        val csv = FileAnalysisExporter.buildCsvPayload(
            listOf(
                listOf("Col", "Note"),
                listOf("Revenue", "High, outlier")
            )
        )
        assertTrue(csv.contains("\"High, outlier\""))

        val docxBytes = FileAnalysisExporter.buildDocxBytes(
            title = "Q1 & Q2 <Summary>",
            sourceFiles = listOf("q1.docx"),
            references = listOf("Section 2"),
            bodyText = "Income & expense balanced."
        )
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries[e.name] = String(zis.readBytes(), StandardCharsets.UTF_8)
                e = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("word/document.xml"))
        assertTrue(entries.getValue("word/document.xml").contains("Q1 &amp; Q2 &lt;Summary&gt;"))
    }

    @Test
    fun repositoryEnforcesPerUserIsolationRenameDeleteStorageAndLocalization() {
        val tempDir = Files.createTempDirectory("file_analysis_repo_part15_test").toFile()
        try {
            val repo = FileAnalysisRepository { tempDir }
            val fileA = AnalyzedFileItem(
                id = "fa_1",
                userId = "user_a",
                fileName = "plan.md",
                displayLabel = "plan.md",
                extension = "md",
                category = FileCategory.DOCUMENT,
                mimeType = "text/markdown",
                sizeBytes = 2_048L,
                extractedText = "# Launch Plan",
                extractionStatus = FileExtractionStatus.EXTRACTED,
                extractionNote = "Extracted"
            )
            assertTrue(repo.saveFile("user_a", fileA).isSuccess)
            assertEquals(1, repo.listFiles("user_a").size)
            assertEquals(2_048L, repo.storageUsedBytes("user_a"))
            assertTrue(repo.listFiles("user_b").isEmpty())

            // Cross-user isolation
            assertTrue(repo.saveFile("user_b", fileA).isFailure)
            assertTrue(repo.renameFile("user_b", "fa_1", "Stolen").isFailure)
            assertTrue(repo.deleteFile("user_b", "fa_1").isFailure)

            // Same-user rename & delete
            assertEquals("Q2 Launch Plan", repo.renameFile("user_a", "fa_1", "Q2 Launch Plan").getOrNull())
            assertEquals("Q2 Launch Plan", repo.listFiles("user_a").single().displayLabel)

            // History save + toggle favorite + delete
            val rec = FileAnalysisRecord(
                id = "rec_1",
                userId = "user_a",
                fileIds = listOf("fa_1"),
                fileNames = listOf("plan.md"),
                task = "summary",
                title = "Summary of plan.md",
                resultText = "Contains launch milestones."
            )
            assertTrue(repo.saveHistory("user_a", rec).isSuccess)
            assertTrue(repo.toggleSavedHistory("user_a", "rec_1").getOrThrow().isSaved)
            assertTrue(repo.deleteHistory("user_b", "rec_1").isFailure)
            assertTrue(repo.deleteHistory("user_a", "rec_1").isSuccess)
            assertTrue(repo.deleteFile("user_a", "fa_1").isSuccess)
            assertEquals(0L, repo.storageUsedBytes("user_a"))
        } finally {
            tempDir.deleteRecursively()
        }

        // Multilingual localization + RTL verification
        assertEquals("AI File Analysis Studio", LanguageData.getStrings("en").fileAnalysisStudio.studioTitle)
        assertEquals("AI ফাইল অ্যানালাইসিস স্টুডিও", LanguageData.getStrings("bn").fileAnalysisStudio.studioTitle)
        assertTrue(LanguageData.getStrings("hi").fileAnalysisStudio.studioTitle.isNotBlank())
        assertTrue(LanguageData.findByCode("ur").isRtl)
        assertTrue(LanguageData.getStrings("ur").fileAnalysisStudio.studioTitle.isNotBlank())
        assertTrue(LanguageData.findByCode("ar").isRtl)
        assertTrue(LanguageData.getStrings("ar").fileAnalysisStudio.studioTitle.isNotBlank())
    }
}
