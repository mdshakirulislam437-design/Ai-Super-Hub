package com.example.files

import java.util.Locale

enum class FileStudioSection(val routeId: String) {
    HOME("file_studio_home"),
    UPLOAD("file_studio_upload"),
    DOCUMENT("file_studio_document"),
    PDF("file_studio_pdf"),
    SPREADSHEET("file_studio_spreadsheet"),
    PRESENTATION("file_studio_presentation"),
    IMAGE("file_studio_image"),
    CHAT("file_studio_chat"),
    COMPARE("file_studio_compare"),
    LIBRARY("file_studio_library"),
    HISTORY("file_studio_history")
}

enum class FileCategory(val wireId: String, val label: String) {
    DOCUMENT("document", "Document"),
    SPREADSHEET("spreadsheet", "Spreadsheet"),
    PRESENTATION("presentation", "Presentation"),
    IMAGE("image", "Image")
}

enum class FileExtractionStatus(val wireId: String, val label: String) {
    EXTRACTED("extracted", "Extracted"),
    PARTIAL("partial", "Partial"),
    UNREADABLE("unreadable", "Unreadable")
}

enum class FileAnalysisExportFormat(val extension: String, val mimeType: String, val label: String) {
    TXT("txt", "text/plain", "TXT"),
    PDF("pdf", "application/pdf", "PDF"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX"),
    CSV("csv", "text/csv", "CSV")
}

enum class DocumentAnalysisTask(val wireId: String, val label: String) {
    SUMMARY("summary", "Summarize"),
    EXPLAIN("explain", "Explain Sections"),
    IMPORTANT_INFO("important_info", "Important Info"),
    KEY_TOPICS("key_topics", "Key Topics"),
    BULLETS("bullets", "Bullet Summary"),
    QA_SET("qa_set", "Q&A Set"),
    ENTITIES("entities", "Dates, Names & Figures"),
    COMPARE_SECTIONS("compare_sections", "Compare Sections"),
    CUSTOM("custom", "Ask Question")
}

data class FileAnalysisCapabilities(
    val aiAnalysisAvailable: Boolean = false,
    val visionOcrAvailable: Boolean = false,
    val maxFileSizeBytes: Long = 12L * 1024L * 1024L,
    val maxImageUploadBytes: Long = 5L * 1024L * 1024L,
    val maxExtractedChars: Int = 60_000,
    val storageQuotaBytes: Long = 50L * 1024L * 1024L,
    val retentionDays: Int = 7,
    val limitationsNote: String =
        "Connect backend AI keys for AI summaries/Q&A and vision-capable provider keys for OCR/image/scanned PDF inspection."
)

data class PdfPageContent(
    val pageNumber: Int,
    val text: String,
    val headings: List<String> = emptyList()
)

data class PptxSlideContent(
    val slideNumber: Int,
    val title: String,
    val bodyText: String,
    val speakerNotes: String = "",
    val embeddedMediaNames: List<String> = emptyList()
)

data class SpreadsheetSheet(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class NumericColumnStats(
    val columnIndex: Int,
    val columnName: String,
    val nonEmptyCount: Int,
    val missingCount: Int,
    val numericCount: Int,
    val min: Double? = null,
    val max: Double? = null,
    val mean: Double? = null,
    val median: Double? = null,
    val sum: Double? = null,
    val anomalyCount: Int = 0,
    val sampleValues: List<Pair<String, Double>> = emptyList()
)

data class SpreadsheetAnalysisReport(
    val sheetName: String,
    val rowCount: Int,
    val columnCount: Int,
    val totalMissingCells: Int,
    val duplicateRowCount: Int,
    val columnStats: List<NumericColumnStats>,
    val anomalies: List<String>,
    val chartCandidateColumn: NumericColumnStats? = null
)

data class AnalyzedFileItem(
    val id: String,
    val userId: String,
    val fileName: String,
    val displayLabel: String,
    val extension: String,
    val category: FileCategory,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String,
    val extractionStatus: FileExtractionStatus,
    val extractionNote: String,
    val headings: List<String> = emptyList(),
    val pdfPages: List<PdfPageContent> = emptyList(),
    val pageCount: Int = 0,
    val slides: List<PptxSlideContent> = emptyList(),
    val embeddedMediaNames: List<String> = emptyList(),
    val sheets: List<SpreadsheetSheet> = emptyList(),
    val spreadsheetReports: List<SpreadsheetAnalysisReport> = emptyList(),
    val imageBase64: String? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
    val uploadedAtMillis: Long = System.currentTimeMillis(),
    val remoteFileId: String? = null
)

data class FileAnalysisRecord(
    val id: String,
    val userId: String,
    val fileIds: List<String>,
    val fileNames: List<String>,
    val task: String,
    val title: String,
    val resultText: String,
    val references: List<String> = emptyList(),
    val isSaved: Boolean = false,
    val answerPresentInSource: Boolean = true,
    val provider: String = "",
    val model: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val csvExportRows: List<List<String>> = emptyList()
)

data class FileChatMessage(
    val id: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val references: List<String> = emptyList(),
    val answerFoundInFiles: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class FileComparisonUiResult(
    val comparable: Boolean,
    val unreadableFiles: List<String>,
    val comparisonSummary: String,
    val commonPoints: List<String>,
    val differences: List<String>,
    val references: List<String>
)

data class ImageInspectionUiResult(
    val fileName: String,
    val observations: String,
    val extractedText: String,
    val uncertainInterpretations: String,
    val answer: String,
    val provider: String,
    val model: String
)

object FileAnalysisDomainHelpers {
    const val MAX_UPLOAD_BYTES = 12L * 1024L * 1024L
    const val MAX_EXTRACTED_CHARS = 60_000

    val SUPPORTED_DOCUMENT_EXTS = setOf("pdf", "docx", "txt", "md")
    val SUPPORTED_SPREADSHEET_EXTS = setOf("xlsx", "csv")
    val SUPPORTED_PRESENTATION_EXTS = setOf("pptx")
    val SUPPORTED_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp")
    val ALL_SUPPORTED_EXTS = SUPPORTED_DOCUMENT_EXTS + SUPPORTED_SPREADSHEET_EXTS +
        SUPPORTED_PRESENTATION_EXTS + SUPPORTED_IMAGE_EXTS

    val BLOCKED_EXECUTABLE_EXTS = setOf(
        "exe", "bat", "cmd", "sh", "bash", "ps1", "vbs", "js", "mjs",
        "apk", "aab", "jar", "so", "dll", "msi", "php", "py"
    )

    fun validateFileCandidate(
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        headerBytes: ByteArray? = null
    ): Result<Pair<String, FileCategory>> {
        val cleanName = fileName.replace('\u0000', '_').substringAfterLast('/').substringAfterLast('\\').trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("File name is empty or invalid."))
        }
        val ext = cleanName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isBlank()) {
            return Result.failure(IllegalArgumentException("File extension is missing for \"$cleanName\"."))
        }
        if (ext in BLOCKED_EXECUTABLE_EXTS) {
            return Result.failure(IllegalArgumentException("Blocked executable/script file type (.$ext)."))
        }
        if (ext !in ALL_SUPPORTED_EXTS) {
            return Result.failure(
                IllegalArgumentException(
                    "Unsupported file type (.$ext). Supported: PDF, DOCX, TXT, MD, XLSX, CSV, PPTX, JPG, JPEG, PNG, WEBP."
                )
            )
        }
        if (sizeBytes <= 0L || sizeBytes > MAX_UPLOAD_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "File \"$cleanName\" must be between 1 byte and ${MAX_UPLOAD_BYTES / (1024 * 1024)} MB."
                )
            )
        }

        if (headerBytes != null && headerBytes.isNotEmpty()) {
            val sigOk = matchesMagicBytes(ext, headerBytes)
            if (!sigOk) {
                return Result.failure(
                    IllegalArgumentException("File \"$cleanName\" failed binary signature validation for .$ext.")
                )
            }
        }

        val category = when (ext) {
            in SUPPORTED_SPREADSHEET_EXTS -> FileCategory.SPREADSHEET
            in SUPPORTED_PRESENTATION_EXTS -> FileCategory.PRESENTATION
            in SUPPORTED_IMAGE_EXTS -> FileCategory.IMAGE
            else -> FileCategory.DOCUMENT
        }
        return Result.success(ext to category)
    }

    fun matchesMagicBytes(ext: String, bytes: ByteArray): Boolean {
        if (bytes.size < 4) return ext in setOf("txt", "md", "csv")
        return when (ext) {
            "pdf" -> bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x44.toByte() && bytes[3] == 0x46.toByte()
            "docx", "xlsx", "pptx" -> bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            "png" -> bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
            "jpg", "jpeg" -> bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
            "webp" -> bytes.size >= 12 &&
                bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
                bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte() &&
                bytes[8] == 0x57.toByte() && bytes[9] == 0x45.toByte() &&
                bytes[10] == 0x42.toByte() && bytes[11] == 0x50.toByte()
            else -> true
        }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }

    fun mimeForExtension(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "txt" -> "text/plain"
        "md" -> "text/markdown"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "csv" -> "text/csv"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }
}
