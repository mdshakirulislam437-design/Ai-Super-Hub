package com.example

import com.example.coding.CodeSyntaxTokenKind
import com.example.coding.CodingCatalog
import com.example.coding.CodingDomainHelpers
import com.example.coding.CodingHistoryRecord
import com.example.coding.CodingHistoryRepository
import com.example.coding.CodingMode
import com.example.coding.CodingService
import com.example.coding.SavedCodeSnippet
import com.example.data.LanguageData
import com.example.network.BackendConfiguration
import com.example.network.UnauthenticatedBackendAuthProvider
import com.example.service.AIConfigurationService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class CodingStudioPart13UnitTest {

    @Test
    fun catalogCoversAllSeventeenRequestedLanguages() {
        val expected = listOf(
            "Kotlin", "Java", "JavaScript", "TypeScript", "Python",
            "Dart", "Swift", "C", "C++", "C#", "PHP", "Go", "Rust",
            "HTML", "CSS", "SQL", "Bash"
        )
        assertEquals(expected, CodingCatalog.supportedLanguages)
        assertEquals(17, CodingCatalog.supportedLanguages.size)
        assertTrue(CodingCatalog.generatorExamples.size >= 8)
    }

    @Test
    fun validationAndFormattingWorkDeterministically() {
        assertTrue(CodingDomainHelpers.validatePrompt("").isFailure)
        assertTrue(CodingDomainHelpers.validatePrompt("ab").isFailure)
        assertTrue(CodingDomainHelpers.validateCodeInput(" ").isFailure)

        val formatted = CodingDomainHelpers.formatCodeReadably("fun hi(){\nprintln(\"hello\")\n}")
        assertTrue(formatted.contains("    println(\"hello\")"))

        val matchingLines = CodingDomainHelpers.searchCodeLines("val a = 1\nval b = 2\nval c = 3", "b = 2")
        assertEquals(listOf(2), matchingLines)

        val spans = CodingDomainHelpers.tokenizeForHighlighting("fun test() = 42 // hi", searchQuery = "test")
        assertTrue(spans.any { it.kind == CodeSyntaxTokenKind.KEYWORD })
        assertTrue(spans.any { it.kind == CodeSyntaxTokenKind.NUMBER })
        assertTrue(spans.any { it.kind == CodeSyntaxTokenKind.COMMENT })
        assertTrue(spans.any { it.kind == CodeSyntaxTokenKind.SEARCH_HIT })
    }

    @Test
    fun localRegexMatcherEvaluatesPatternsAndHandlesInvalidSyntax() {
        val emailOk = CodingDomainHelpers.matchRegexLocally(
            patternText = "[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}",
            sampleText = "contact dev@example.com today",
            caseInsensitive = true
        )
        assertTrue(emailOk.validPattern)
        assertTrue(emailOk.matched)
        assertEquals(listOf("dev@example.com"), emailOk.matchSegments)

        val invalid = CodingDomainHelpers.matchRegexLocally(
            patternText = "[unclosed(",
            sampleText = "abc"
        )
        assertFalse(invalid.validPattern)
        assertFalse(invalid.matched)
        assertFalse(invalid.errorMessage.isNullOrBlank())
    }

    @Test
    fun destructiveSqlDetectionAndSecretSanitizationProtectUsers() {
        val warnings = CodingDomainHelpers.detectDestructiveSql(
            "DROP TABLE users; TRUNCATE TABLE audit_logs; DELETE FROM orders;"
        )
        assertEquals(3, warnings.size)

        val safeSqlWarnings = CodingDomainHelpers.detectDestructiveSql(
            "SELECT id, email FROM users WHERE active = TRUE LIMIT 20;"
        )
        assertTrue(safeSqlWarnings.isEmpty())

        val cleaned = CodingDomainHelpers.sanitizeApiSecretPlaceholders(
            "const apiKey = \"AIzaSyDummyKeyValue1234567890ABCD\"; header=\"Bearer abcdefghijklmnopqrstuvwxyz12345\";"
        )
        assertTrue(cleaned.contains("<YOUR_API_KEY>"))
        assertTrue(cleaned.contains("Bearer <YOUR_ACCESS_TOKEN>"))
        assertFalse(cleaned.contains("AIzaSyDummyKeyValue"))
    }

    @Test
    fun historyAndSavedCodeEnforcePerUserOwnershipIsolation() {
        val tempDir = Files.createTempDirectory("coding_repo_test").toFile()
        try {
            val repo = CodingHistoryRepository { tempDir }
            val record = CodingHistoryRecord(
                id = "hist_1",
                userId = "user_a",
                title = "Initial Kotlin Generator",
                mode = CodingMode.GENERATE,
                prompt = "Create repository",
                language = "Kotlin",
                framework = "Jetpack Compose",
                codeSnippet = "class Repo",
                explanation = "Simple repo",
                createdAtMillis = 100L,
                updatedAtMillis = 100L
            )
            assertTrue(repo.saveHistory("user_a", record).isSuccess)
            assertEquals(1, repo.listHistory("user_a").size)
            assertTrue(repo.listHistory("user_b").isEmpty())
            assertTrue(repo.renameHistory("user_b", "hist_1", "Hack").isFailure)
            assertTrue(repo.deleteHistory("user_b", "hist_1").isFailure)

            val renamed = repo.renameHistory("user_a", "hist_1", "Renamed Project")
            assertEquals("Renamed Project", renamed.getOrNull()?.title)
            assertEquals(true, repo.toggleFavoriteHistory("user_a", "hist_1").getOrNull()?.isFavorite)

            val snippet = SavedCodeSnippet(
                id = "snip_1",
                userId = "user_a",
                title = "Safe Retry",
                language = "Kotlin",
                framework = "Coroutines",
                code = "suspend fun retry() {}",
                notes = "Helper",
                savedAtMillis = 100L
            )
            assertTrue(repo.saveSnippet("user_a", snippet).isSuccess)
            assertEquals(1, repo.listSavedCode("user_a").size)
            assertTrue(repo.listSavedCode("user_b").isEmpty())

            repo.clearForUser("user_a")
            assertTrue(repo.listHistory("user_a").isEmpty())
            assertTrue(repo.listSavedCode("user_a").isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun serviceReportsMissingBackendInsteadOfSimulatingAiCode() = runBlocking {
        val service = CodingService(
            configService = AIConfigurationService(BackendConfiguration(rawBaseUrl = "")),
            authProvider = UnauthenticatedBackendAuthProvider()
        )
        assertFalse(service.isBackendConfigured)

        val caps = service.getCapabilities().getOrThrow()
        assertFalse(caps.aiCodingAvailable)
        assertFalse(caps.executionSandboxAvailable)

        val gen = service.generateCode("Create a REST endpoint", "Kotlin", "Ktor", "Backend API", "en")
        assertTrue(gen.isFailure)
        assertTrue(gen.exceptionOrNull()?.message?.contains("unavailable", ignoreCase = true) == true)
    }

    @Test
    fun multilingualStringsAndRtlFlagsWorkForCodingStudio() {
        val bn = LanguageData.getStrings("bn")
        assertEquals("AI কোডিং স্টুডিও", bn.codingStudio.studioTitle)

        val ar = LanguageData.getStrings("ar")
        assertTrue(LanguageData.findByCode("ar").isRtl)
        assertTrue(ar.codingStudio.generatorTitle.isNotBlank())

        val ur = LanguageData.getStrings("ur")
        assertTrue(LanguageData.findByCode("ur").isRtl)
        assertTrue(ur.codingStudio.studioTitle.isNotBlank())
    }
}
