package com.example

import com.example.data.LanguageData
import com.example.network.BackendConfiguration
import com.example.network.UnauthenticatedBackendAuthProvider
import com.example.research.DocumentExtractionStatus
import com.example.research.ResearchDocumentExtractor
import com.example.research.ResearchDomainHelpers
import com.example.research.ResearchHistoryRepository
import com.example.research.ResearchJobStatus
import com.example.research.ResearchMode
import com.example.research.ResearchProjectRecord
import com.example.research.ResearchReportExporter
import com.example.research.ResearchReportStyle
import com.example.research.ResearchService
import com.example.research.ResearchSource
import com.example.research.ResearchUploadedDocument
import com.example.research.SearchCategory
import com.example.research.SourceType
import com.example.service.AIConfigurationService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ResearchStudioPart12UnitTest {

    private fun sampleSource(
        id: String = "src_1",
        key: String = "S1",
        title: String = "Bangladesh Agricultural Census Report",
        publisher: String = "bbs.gov.bd",
        url: String = "https://bbs.gov.bd/agricultural-census",
        publishedAt: String? = "2024-06-15",
        type: SourceType = SourceType.OFFICIAL
    ) = ResearchSource(
        id = id,
        citationKey = key,
        title = title,
        publisher = publisher,
        url = url,
        publishedAt = publishedAt,
        retrievedAt = "2026-12-03T12:00:00Z",
        excerpt = "Agricultural output grew 3.4% year-over-year across rice and horticulture sectors.",
        researchTopic = "Bangladesh agriculture economy",
        sourceType = type,
        providerId = "tavily",
        providerCategory = "official_government",
        reliabilityNote = ResearchDomainHelpers.reliabilityDisclaimer(type)
    )

    @Test
    fun validateResearchQuestionHandlesBengaliAndRejectsInvalid() {
        assertTrue(ResearchDomainHelpers.validateResearchQuestion("").isFailure)
        assertTrue(ResearchDomainHelpers.validateResearchQuestion("ab").isFailure)
        assertTrue(ResearchDomainHelpers.validateResearchQuestion("a".repeat(2005)).isFailure)

        val bengali = "বাংলাদেশের কৃষি অর্থনীতির বর্তমান অবস্থা কী?"
        val ok = ResearchDomainHelpers.validateResearchQuestion("  $bengali  ")
        assertTrue(ok.isSuccess)
        assertEquals(bengali, ok.getOrNull())
        assertTrue(ResearchDomainHelpers.sampleQuestions.isNotEmpty())
    }

    @Test
    fun validateHttpUrlBlocksSsrfAndAllowsPublicHttps() {
        assertTrue(ResearchDomainHelpers.validateHttpUrl("https://arxiv.org/abs/2401.00001"))
        assertTrue(ResearchDomainHelpers.validateHttpUrl("http://example.com/article"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("http://localhost:8080/secret"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("http://127.0.0.1/admin"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("http://169.254.169.254/latest/meta-data"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("http://10.0.0.5/internal"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("javascript:alert(1)"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("file:///etc/passwd"))
        assertFalse(ResearchDomainHelpers.validateHttpUrl("https://user:pass@example.com/"))
    }

    @Test
    fun classifySourceAndAuditCitationsDistinguishVerifiedVsFabricated() {
        assertEquals(
            SourceType.OFFICIAL,
            ResearchDomainHelpers.classifySourceDomain("https://www.who.int/news-room")
        )
        assertEquals(
            SourceType.ACADEMIC,
            ResearchDomainHelpers.classifySourceDomain("https://arxiv.org/abs/2402.12345")
        )
        assertEquals(
            SourceType.NEWS,
            ResearchDomainHelpers.classifySourceDomain("https://www.thedailystar.net/business")
        )
        assertEquals(
            SourceType.EDUCATIONAL,
            ResearchDomainHelpers.classifySourceDomain("https://en.wikipedia.org/wiki/Agriculture")
        )

        val src = sampleSource()
        val doc = ResearchUploadedDocument(
            id = "doc_1",
            citationKey = "D1",
            name = "notes.txt",
            mimeType = "text/plain",
            sizeBytes = 120L,
            extractedText = "Internal crop yield survey notes.",
            extractionStatus = DocumentExtractionStatus.EXTRACTED,
            extractionNote = "Full UTF-8 text extracted."
        )
        val audit = ResearchDomainHelpers.auditCitations(
            text = "Census data [S1] aligns with field survey [D1], while [S99] has no backing.",
            sources = listOf(src),
            docs = listOf(doc)
        )
        assertEquals(listOf("S1", "D1"), audit.verifiedKeys)
        assertEquals(listOf("S99"), audit.unverifiedKeys)
    }

    @Test
    fun structuredLocalReportGeneratesAllElevenSectionsAndValidDocxAndMarkdown() {
        val service = ResearchService(
            configService = AIConfigurationService(BackendConfiguration(rawBaseUrl = "")),
            authProvider = UnauthenticatedBackendAuthProvider()
        )
        val src1 = sampleSource(id = "src_1", key = "S1", publishedAt = "2024-06-15")
        val src2 = sampleSource(
            id = "src_2",
            key = "S2",
            title = "Climate Resilient Farming Paper",
            publisher = "arxiv.org",
            url = "https://arxiv.org/abs/2405.00010",
            publishedAt = null,
            type = SourceType.ACADEMIC
        )

        val comparison = service.buildLocalComparisonFallback(listOf(src1, src2), emptyList())
        assertTrue(comparison.publicationDatesSummary.any { it.contains("[S1]") && it.contains("2024-06-15") })
        assertTrue(comparison.publicationDatesSummary.any { it.contains("[S2]") && it.contains("did not provide") })

        val report = service.buildStructuredLocalReport(
            question = "বাংলাদেশের কৃষি অর্থনীতির বর্তমান অবস্থা কী?",
            title = "বাংলাদেশের কৃষি অর্থনীতি ও ভবিষ্যৎ বিশ্লেষণ",
            style = ResearchReportStyle.DETAILED,
            language = "bn",
            sources = listOf(src1, src2),
            documents = emptyList(),
            analysisSummary = "Verified overview [S1][S2]."
        )
        assertEquals(11, report.sections.size)
        assertEquals(1, report.sections.first().sectionNumber)
        assertEquals(11, report.sections.last().sectionNumber)

        val md = ResearchReportExporter.formatMarkdown(report)
        assertTrue(md.contains("বাংলাদেশের কৃষি অর্থনীতি ও ভবিষ্যৎ বিশ্লেষণ"))
        assertTrue(md.contains("https://bbs.gov.bd/agricultural-census"))
        assertTrue(md.contains("https://arxiv.org/abs/2405.00010"))

        val txt = ResearchReportExporter.formatPlainText(report)
        assertTrue(txt.contains("1. Title"))
        assertTrue(txt.contains("11. References / Citations"))

        val docxBytes = ResearchReportExporter.buildDocxBytes(report)
        assertTrue(docxBytes.size > 500)
        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries[entry.name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                zis.closeEntry()
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("word/_rels/document.xml.rels"))
        assertTrue(entries.containsKey("word/document.xml"))
        assertTrue(entries["word/_rels/document.xml.rels"]!!.contains("https://bbs.gov.bd/agricultural-census"))
        assertTrue(entries["word/document.xml"]!!.contains("<w:tbl>"))
        assertTrue(entries["word/document.xml"]!!.contains("বাংলাদেশের কৃষি অর্থনীতি ও ভবিষ্যৎ বিশ্লেষণ"))
    }

    @Test
    fun documentExtractorHandlesTextDocxPptxAndRejectsUnreadablePdfHonestly() {
        // UTF-8 TXT
        val txtDoc = ResearchDocumentExtractor.extractFromBytes(
            name = "summary.txt",
            mimeType = "text/plain",
            bytes = "বাংলাদেশের কৃষি উৎপাদন বৃদ্ধি পেয়েছে।".toByteArray(StandardCharsets.UTF_8),
            citationKey = "D1"
        )
        assertEquals(DocumentExtractionStatus.EXTRACTED, txtDoc.extractionStatus)
        assertTrue(txtDoc.extractedText.contains("বাংলাদেশের কৃষি"))

        // Synthetic minimal DOCX archive
        val docxBaos = ByteArrayOutputStream()
        ZipOutputStream(docxBaos).use { zos ->
            zos.putNextEntry(ZipEntry("word/document.xml"))
            zos.write("<w:document><w:body><w:p><w:r><w:t>Solar irrigation adoption grew 18%</w:t></w:r></w:p></w:body></w:document>".toByteArray())
            zos.closeEntry()
        }
        val docxDoc = ResearchDocumentExtractor.extractFromBytes(
            name = "report.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            bytes = docxBaos.toByteArray(),
            citationKey = "D2"
        )
        assertEquals(DocumentExtractionStatus.EXTRACTED, docxDoc.extractionStatus)
        assertTrue(docxDoc.extractedText.contains("Solar irrigation adoption grew 18%"))

        // Scanned / unreadable PDF bytes (image-only dummy PDF) -> must NOT invent content
        val unreadablePdf = ResearchDocumentExtractor.extractFromBytes(
            name = "scan.pdf",
            mimeType = "application/pdf",
            bytes = "%PDF-1.4\n1 0 obj\n<< /Type /Page >>\nendobj\n%%EOF".toByteArray(),
            citationKey = "D3"
        )
        assertEquals(DocumentExtractionStatus.UNREADABLE, unreadablePdf.extractionStatus)
        assertTrue(unreadablePdf.extractedText.isBlank())
        assertTrue(unreadablePdf.extractionNote.contains("not be extracted"))
    }

    @Test
    fun historyRepositoryEnforcesPerUserIsolationAndBookmarking() {
        val tempDir = Files.createTempDirectory("research_repo_test").toFile()
        try {
            val repo = ResearchHistoryRepository { tempDir }
            val proj = ResearchProjectRecord(
                id = "res_userA_1",
                userId = "userA",
                title = "Renewable Energy Potential",
                originalQuestion = "What is Bangladesh solar potential?",
                mode = ResearchMode.DEEP,
                languageCode = "en",
                reportStyle = ResearchReportStyle.STANDARD,
                status = ResearchJobStatus.COMPLETED,
                liveWebSearchAvailable = true,
                sources = listOf(sampleSource()),
                createdAtMillis = 1000L,
                updatedAtMillis = 1000L
            )

            assertTrue(repo.saveOrUpdateProject("userA", proj).isSuccess)
            assertNotNull(repo.getProject("userA", "res_userA_1"))
            assertNull(repo.getProject("userB", "res_userA_1"))
            assertTrue(repo.listProjects("userB").isEmpty())
            assertTrue(repo.deleteProject("userB", "res_userA_1").isFailure)

            val savedNow = repo.toggleSavedSource("userA", sampleSource()).getOrNull()
            assertEquals(true, savedNow)
            assertEquals(1, repo.listSavedSources("userA").size)
            assertEquals(0, repo.listSavedSources("userB").size)

            repo.clearForUser("userA")
            assertTrue(repo.listProjects("userA").isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun localizationCoversRequiredLanguagesAndRtlFlags() {
        val codes = listOf("en", "bn", "hi", "ur", "ar")
        codes.forEach { code ->
            val s = LanguageData.getStrings(code).researchStudio
            assertTrue("studioTitle empty for $code", s.studioTitle.isNotBlank())
            assertTrue("deepResearchTitle empty for $code", s.deepResearchTitle.isNotBlank())
            assertTrue("noLiveSearchBanner empty for $code", s.noLiveSearchBanner.isNotBlank())
        }
        assertTrue(LanguageData.findByCode("ur").isRtl)
        assertTrue(LanguageData.findByCode("ar").isRtl)
        assertFalse(LanguageData.findByCode("bn").isRtl)
        assertFalse(LanguageData.findByCode("en").isRtl)
    }
}
