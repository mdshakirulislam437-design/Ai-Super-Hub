package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class FileSupportedFormatsDto(
    val documents: List<String> = emptyList(),
    val spreadsheets: List<String> = emptyList(),
    val presentations: List<String> = emptyList(),
    val images: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FileAnalysisCapabilitiesResponse(
    val success: Boolean = true,
    val aiAnalysisAvailable: Boolean = false,
    val visionOcrAvailable: Boolean = false,
    val supportedFormats: FileSupportedFormatsDto = FileSupportedFormatsDto(),
    val maxFileSizeBytes: Long = 12L * 1024L * 1024L,
    val maxImageUploadBytes: Long = 5L * 1024L * 1024L,
    val maxExtractedChars: Int = 60_000,
    val storageQuotaBytes: Long = 50L * 1024L * 1024L,
    val retentionDays: Int = 7,
    val limitationsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class RegisterFileRequest(
    val fileName: String,
    val displayLabel: String? = null,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String = "",
    val extractionStatus: String = "extracted",
    val extractionNote: String = "",
    val headerHex: String? = null,
    val pageCount: Int? = null,
    val slideCount: Int? = null,
    val sheetNames: List<String> = emptyList(),
    val rowCount: Int? = null,
    val columnCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class StoredUploadedFileDto(
    val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val displayLabel: String = "",
    val extension: String = "",
    val category: String = "document",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val extractedText: String = "",
    val extractionStatus: String = "extracted",
    val extractionNote: String = "",
    val pageCount: Int? = null,
    val slideCount: Int? = null,
    val sheetNames: List<String> = emptyList(),
    val rowCount: Int? = null,
    val columnCount: Int? = null,
    val createdAt: String = "",
    val expiresAt: String = ""
)

@JsonClass(generateAdapter = true)
data class RegisterFileResponse(
    val success: Boolean = true,
    val file: StoredUploadedFileDto
)

@JsonClass(generateAdapter = true)
data class RenameFileRequest(
    val displayLabel: String
)

@JsonClass(generateAdapter = true)
data class FileStorageUsageDto(
    val usedBytes: Long = 0L,
    val quotaBytes: Long = 50L * 1024L * 1024L,
    val fileCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class FileListResponse(
    val success: Boolean = true,
    val files: List<StoredUploadedFileDto> = emptyList(),
    val storage: FileStorageUsageDto = FileStorageUsageDto()
)

@JsonClass(generateAdapter = true)
data class AnalyzeFileRequest(
    val fileId: String? = null,
    val fileName: String,
    val category: String,
    val extractedText: String,
    val extractionNote: String = "",
    val task: String,
    val question: String = "",
    val responseLanguage: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class FileAnalysisHistoryItemDto(
    val id: String = "",
    val userId: String = "",
    val fileIds: List<String> = emptyList(),
    val fileNames: List<String> = emptyList(),
    val task: String = "",
    val title: String = "",
    val resultText: String = "",
    val references: List<String> = emptyList(),
    val isSaved: Boolean = false,
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class AnalyzeFileResponse(
    val success: Boolean = true,
    val historyItem: FileAnalysisHistoryItemDto? = null,
    val answerPresentInSource: Boolean = true,
    val references: List<String> = emptyList(),
    val resultText: String = "",
    val provider: String = "",
    val model: String = ""
)

@JsonClass(generateAdapter = true)
data class FileChatInputItemDto(
    val fileId: String? = null,
    val fileName: String,
    val category: String,
    val extractedText: String
)

@JsonClass(generateAdapter = true)
data class FileChatTurnDto(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class FileChatRequest(
    val fileIds: List<String> = emptyList(),
    val files: List<FileChatInputItemDto>,
    val question: String,
    val history: List<FileChatTurnDto> = emptyList(),
    val responseLanguage: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class FileChatResponse(
    val success: Boolean = true,
    val answer: String = "",
    val answerFoundInFiles: Boolean = true,
    val references: List<String> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val historyItemId: String = ""
)

@JsonClass(generateAdapter = true)
data class CompareFileInputDto(
    val fileId: String? = null,
    val fileName: String,
    val category: String,
    val extractedText: String,
    val extractionStatus: String = "extracted"
)

@JsonClass(generateAdapter = true)
data class CompareFilesRequest(
    val files: List<CompareFileInputDto>,
    val focus: String = "",
    val responseLanguage: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class CompareFilesResponse(
    val success: Boolean = true,
    val comparable: Boolean = true,
    val unreadableFiles: List<String> = emptyList(),
    val comparisonSummary: String = "",
    val commonPoints: List<String> = emptyList(),
    val differences: List<String> = emptyList(),
    val references: List<String> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val historyItem: FileAnalysisHistoryItemDto? = null
)

@JsonClass(generateAdapter = true)
data class AnalyzeImageFileRequest(
    val fileName: String,
    val mimeType: String,
    val imageBase64: String,
    val task: String = "image_summary",
    val question: String = "",
    val responseLanguage: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class AnalyzeImageFileResponse(
    val success: Boolean = true,
    val fileName: String = "",
    val observations: String = "",
    val extractedText: String = "",
    val uncertainInterpretations: String = "",
    val answer: String = "",
    val provider: String = "",
    val model: String = "",
    val historyItem: FileAnalysisHistoryItemDto? = null
)

@JsonClass(generateAdapter = true)
data class FileHistoryListResponse(
    val success: Boolean = true,
    val items: List<FileAnalysisHistoryItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FileHistorySingleResponse(
    val success: Boolean = true,
    val item: FileAnalysisHistoryItemDto? = null
)

@JsonClass(generateAdapter = true)
data class FileDeleteResponse(
    val success: Boolean = true,
    val deletedId: String = ""
)
