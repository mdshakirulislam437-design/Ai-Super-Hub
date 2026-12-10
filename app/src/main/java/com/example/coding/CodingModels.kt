package com.example.coding

import java.util.regex.Pattern

enum class CodingSection(val routeId: String) {
    HOME("coding_home"),
    GENERATOR("coding_generator"),
    EXPLAINER("coding_explainer"),
    DEBUGGER("coding_debugger"),
    REVIEWER("coding_reviewer"),
    REFACTOR("coding_refactor"),
    CONVERTER("coding_converter"),
    SQL_ASSISTANT("coding_sql"),
    REGEX_ASSISTANT("coding_regex"),
    API_ASSISTANT("coding_api"),
    PROJECT_ASSISTANT("coding_project"),
    HISTORY("coding_history"),
    SAVED_CODE("coding_saved")
}

enum class CodingMode(val wireId: String, val label: String) {
    GENERATE("generate", "AI Code Generator"),
    EXPLAIN("explain", "Code Explainer"),
    DEBUG("debug", "Debugging Assistant"),
    REVIEW("review", "Code Reviewer"),
    REFACTOR("refactor", "Code Refactoring"),
    CONVERT("convert", "Code Converter"),
    SQL("sql", "SQL Assistant"),
    REGEX("regex", "Regex Assistant"),
    API("api", "API Assistant"),
    PROJECT("project_plan", "Project Assistant");

    companion object {
        fun fromWire(value: String?): CodingMode =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: GENERATE
    }
}

enum class CodingExplainStyle(val wireId: String, val label: String) {
    SIMPLE("simple", "Simple"),
    DETAILED("detailed", "Detailed"),
    LINE_BY_LINE("line_by_line", "Line-by-Line"),
    FUNCTION_BY_FUNCTION("function_by_function", "Functions"),
    VARIABLES_STATE("variables_state", "Variables"),
    ARCHITECTURE("architecture", "Architecture")
}

enum class CodingSeverity(val label: String, val priority: Int) {
    CRITICAL("Critical", 0),
    HIGH("High", 1),
    MEDIUM("Medium", 2),
    LOW("Low", 3),
    SUGGESTION("Suggestion", 4);

    companion object {
        fun fromWire(value: String?): CodingSeverity =
            entries.firstOrNull { it.label.equals(value?.trim(), ignoreCase = true) } ?: SUGGESTION
    }
}

enum class CodeSyntaxTokenKind {
    PLAIN,
    KEYWORD,
    STRING,
    COMMENT,
    NUMBER,
    SEARCH_HIT
}

data class CodeSyntaxSpan(
    val start: Int,
    val endExclusive: Int,
    val kind: CodeSyntaxTokenKind
)

data class CodingCapabilities(
    val aiCodingAvailable: Boolean = false,
    val executionSandboxAvailable: Boolean = false,
    val executionSafetyNote: String = "Code execution is disabled: no isolated execution sandbox is connected.",
    val supportedLanguages: List<String> = CodingCatalog.supportedLanguages,
    val limitationsNote: String = "Connect backend AI provider keys for live code generation, debugging, and review."
)

data class CodingReviewFinding(
    val severity: CodingSeverity,
    val category: String,
    val title: String,
    val explanation: String,
    val whyItMatters: String,
    val lineHint: String? = null,
    val suggestedFix: String? = null,
    val isSpeculative: Boolean = true
)

data class CodingRegexExample(
    val sample: String,
    val shouldMatch: Boolean,
    val note: String
)

data class LocalRegexTestResult(
    val validPattern: Boolean,
    val errorMessage: String? = null,
    val matched: Boolean = false,
    val matchSegments: List<String> = emptyList()
)

data class CodingProjectSuppliedFile(
    val id: String,
    val path: String,
    val content: String,
    val readable: Boolean = true,
    val note: String = ""
)

data class CodingHistoryRecord(
    val id: String,
    val userId: String,
    val title: String,
    val mode: CodingMode,
    val prompt: String,
    val language: String,
    val framework: String,
    val codeSnippet: String,
    val explanation: String,
    val reviewSummary: String? = null,
    val projectReference: String? = null,
    val isFavorite: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class SavedCodeSnippet(
    val id: String,
    val userId: String,
    val title: String,
    val language: String,
    val framework: String,
    val code: String,
    val notes: String,
    val isFavorite: Boolean = true,
    val savedAtMillis: Long
)

object CodingCatalog {
    val supportedLanguages: List<String> = listOf(
        "Kotlin",
        "Java",
        "JavaScript",
        "TypeScript",
        "Python",
        "Dart",
        "Swift",
        "C",
        "C++",
        "C#",
        "PHP",
        "Go",
        "Rust",
        "HTML",
        "CSS",
        "SQL",
        "Bash"
    )

    val frameworksByPlatform: List<String> = listOf(
        "Standard / None",
        "Jetpack Compose",
        "Android SDK",
        "React",
        "Next.js",
        "Node.js / Express",
        "FastAPI / Django",
        "Flutter",
        "SwiftUI",
        "Spring Boot",
        "ASP.NET Core",
        "Laravel",
        "Tailwind CSS"
    )

    val platforms: List<String> = listOf(
        "Android",
        "Web Frontend",
        "Backend API",
        "Cross-Platform Mobile",
        "CLI / Script",
        "Database"
    )

    val generatorExamples: List<Pair<String, String>> = listOf(
        "Android Login" to "Create an Android Jetpack Compose login screen with email validation and password visibility toggle.",
        "Responsive Website" to "Create a responsive HTML + CSS landing page with mobile menu and feature cards.",
        "Calculator App" to "Build a clean Kotlin calculator state machine supporting +, -, *, / and clear.",
        "REST API" to "Create an Express TypeScript REST API endpoint for tasks CRUD with input validation.",
        "Python Script" to "Write a Python CLI script that summarizes CSV rows safely without shell execution.",
        "DB Schema" to "Create a normalized PostgreSQL database schema for an e-commerce store with indexes.",
        "React Component" to "Build an accessible React TypeScript search filter component with debounced input.",
        "Firebase Auth" to "Create a Kotlin Firebase Auth sign-in repository example using environment/config safety."
    )

    val refactorGoals: List<String> = listOf(
        "Improve structure",
        "Reduce duplication",
        "Simplify functions",
        "Improve readability",
        "Separate responsibilities",
        "Better naming",
        "Add doc comments",
        "Modernize callbacks"
    )

    val sqlDialects: List<String> = listOf("PostgreSQL", "MySQL", "SQLite", "SQL Server", "BigQuery")
    val sqlTasks: List<String> = listOf("Generate Query", "Explain Query", "Review & Indexes", "Database Error", "Sample Schema")
    val regexFlavors: List<String> = listOf("PCRE / JavaScript / Java", "Python re", "POSIX / Bash")
    val apiTasks: List<String> = listOf("Endpoint Example", "Explain REST API", "Request/Response JSON", "OpenAPI Docs", "Auth Pattern", "Client Code", "Review API Error")
    val authPatterns: List<String> = listOf("Bearer JWT", "OAuth 2.0", "API Key Header (Server)", "Session Cookie")
}

object CodingDomainHelpers {

    private val commonKeywords: Set<String> = setOf(
        "fun", "val", "var", "class", "object", "interface", "enum", "data", "sealed", "when",
        "if", "else", "for", "while", "return", "import", "package", "private", "public",
        "protected", "internal", "suspend", "override", "const", "let", "function", "async",
        "await", "export", "default", "def", "lambda", "try", "catch", "except", "finally",
        "throw", "throws", "new", "void", "int", "string", "boolean", "bool", "float",
        "double", "struct", "impl", "fn", "pub", "match", "select", "from", "where", "join",
        "insert", "into", "update", "delete", "create", "table", "index", "true", "false", "null"
    )

    fun validatePrompt(prompt: String, minLen: Int = 3): Result<String> {
        val clean = prompt.trim()
        return when {
            clean.length < minLen -> Result.failure(IllegalArgumentException("Enter at least $minLen characters."))
            clean.length > 8000 -> Result.failure(IllegalArgumentException("Prompt cannot exceed 8000 characters."))
            else -> Result.success(clean)
        }
    }

    fun validateCodeInput(code: String): Result<String> {
        val clean = code.trim()
        return when {
            clean.length < 2 -> Result.failure(IllegalArgumentException("Paste or enter source code first."))
            clean.length > 48000 -> Result.failure(IllegalArgumentException("Source code exceeds 48,000 characters."))
            else -> Result.success(clean)
        }
    }

    fun formatCodeReadably(rawCode: String): String {
        val lines = rawCode.replace("\r\n", "\n").lines()
        val out = mutableListOf<String>()
        var indent = 0
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (out.lastOrNull()?.isNotEmpty() == true) out += ""
                continue
            }
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            out += "    ".repeat(indent) + trimmed
            val openCount = trimmed.count { it == '{' }
            val closeCount = trimmed.count { it == '}' }
            indent = (indent + openCount - closeCount).coerceIn(0, 12)
        }
        return out.joinToString("\n").trim()
    }

    fun searchCodeLines(code: String, query: String): List<Int> {
        val q = query.trim()
        if (q.isEmpty() || code.isEmpty()) return emptyList()
        return code.lines().mapIndexedNotNull { idx, line ->
            if (line.contains(q, ignoreCase = true)) idx + 1 else null
        }
    }

    fun tokenizeForHighlighting(code: String, searchQuery: String = ""): List<CodeSyntaxSpan> {
        if (code.isEmpty()) return emptyList()
        val spans = mutableListOf<CodeSyntaxSpan>()

        val commentRegex = Regex("(//[^\\n]*|#[^\\n]*|--[^\\n]*)")
        val stringRegex = Regex("(\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*')")
        val numberRegex = Regex("\\b\\d+(?:\\.\\d+)?\\b")
        val wordRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b")

        commentRegex.findAll(code).forEach {
            spans += CodeSyntaxSpan(it.range.first, it.range.last + 1, CodeSyntaxTokenKind.COMMENT)
        }
        stringRegex.findAll(code).forEach {
            spans += CodeSyntaxSpan(it.range.first, it.range.last + 1, CodeSyntaxTokenKind.STRING)
        }
        wordRegex.findAll(code).forEach {
            if (it.value.lowercase() in commonKeywords) {
                spans += CodeSyntaxSpan(it.range.first, it.range.last + 1, CodeSyntaxTokenKind.KEYWORD)
            }
        }
        numberRegex.findAll(code).forEach {
            spans += CodeSyntaxSpan(it.range.first, it.range.last + 1, CodeSyntaxTokenKind.NUMBER)
        }

        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            var idx = code.indexOf(q, ignoreCase = true)
            var guard = 0
            while (idx >= 0 && guard < 120) {
                spans += CodeSyntaxSpan(idx, idx + q.length, CodeSyntaxTokenKind.SEARCH_HIT)
                idx = code.indexOf(q, startIndex = idx + q.length.coerceAtLeast(1), ignoreCase = true)
                guard++
            }
        }
        return spans
    }

    fun matchRegexLocally(patternText: String, sampleText: String, caseInsensitive: Boolean = false): LocalRegexTestResult {
        if (patternText.isBlank()) {
            return LocalRegexTestResult(validPattern = false, errorMessage = "Enter a regular expression pattern.")
        }
        if (patternText.length > 500 || sampleText.length > 2000) {
            return LocalRegexTestResult(validPattern = false, errorMessage = "Pattern/sample exceeds safe local matcher limits.")
        }
        return runCatching {
            val flags = if (caseInsensitive) Pattern.CASE_INSENSITIVE else 0
            val compiled = Pattern.compile(patternText, flags)
            val matcher = compiled.matcher(sampleText)
            val hits = mutableListOf<String>()
            var guard = 0
            while (matcher.find() && guard < 25) {
                val grp = matcher.group().orEmpty()
                if (grp.isNotEmpty() || hits.isEmpty()) hits += grp
                if (matcher.start() == matcher.end()) break
                guard++
            }
            LocalRegexTestResult(
                validPattern = true,
                matched = hits.isNotEmpty() || compiled.matcher(sampleText).matches(),
                matchSegments = hits
            )
        }.getOrElse { err ->
            LocalRegexTestResult(
                validPattern = false,
                errorMessage = err.message ?: "Invalid regular expression syntax."
            )
        }
    }

    fun detectDestructiveSql(sql: String): List<String> {
        val checks = listOf(
            Regex("\\bDROP\\s+(?:TABLE|DATABASE|SCHEMA|VIEW|INDEX)\\b", RegexOption.IGNORE_CASE) to
                "DROP statement detected — double-check backups before running on a real DB.",
            Regex("\\bTRUNCATE\\s+TABLE\\b", RegexOption.IGNORE_CASE) to
                "TRUNCATE TABLE detected — deletes all rows permanently.",
            Regex("\\bDELETE\\s+FROM\\b(?![^;]*\\bWHERE\\b)", RegexOption.IGNORE_CASE) to
                "DELETE FROM without WHERE clause detected."
        )
        return checks.filter { (re, _) -> re.containsMatchIn(sql) }.map { it.second }
    }

    fun sanitizeApiSecretPlaceholders(text: String): String {
        return text
            .replace(Regex("\\bAIza[0-9A-Za-z_-]{20,}\\b"), "<YOUR_API_KEY>")
            .replace(Regex("\\bsk-(?:proj-|ant-api\\d+-)?[0-9A-Za-z_-]{16,}\\b"), "<YOUR_SECRET_KEY>")
            .replace(Regex("\\bghp_[0-9A-Za-z]{20,}\\b"), "<YOUR_GITHUB_TOKEN>")
            .replace(Regex("\\bBearer\\s+[A-Za-z0-9._-]{24,}\\b", RegexOption.IGNORE_CASE), "Bearer <YOUR_ACCESS_TOKEN>")
    }
}
