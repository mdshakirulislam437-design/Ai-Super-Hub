package com.example.files

import com.example.network.AnalyzeFileRequest
import com.example.network.AnalyzeFileResponse
import com.example.network.AnalyzeImageFileRequest
import com.example.network.AnalyzeImageFileResponse
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.CompareFileInputDto
import com.example.network.CompareFilesRequest
import com.example.network.CompareFilesResponse
import com.example.network.FileAnalysisApiFactory
import com.example.network.FileAnalysisApiService
import com.example.network.FileChatInputItemDto
import com.example.network.FileChatRequest
import com.example.network.FileChatResponse
import com.example.network.FileChatTurnDto
import com.example.network.RegisterFileRequest
import com.example.network.RenameFileRequest
import com.example.service.AIConfigurationService

class FileAnalysisService(
    private val configService: AIConfigurationService,
    private val authProvider: BackendAuthProvider,
    private val customApi: FileAnalysisApiService? = null
) {
    private fun api(): FileAnalysisApiService? {
        if (customApi != null) return customApi
        val config: BackendConfiguration = configService.currentConfig
        return FileAnalysisApiFactory.create(config, authProvider)
    }

    val isBackendConfigured: Boolean
        get() = customApi != null || configService.currentConfig.isConfigured

    suspend fun getCapabilities(): Result<FileAnalysisCapabilities> {
        val service = api() ?: return Result.success(
            FileAnalysisCapabilities(
                aiAnalysisAvailable = false,
                visionOcrAvailable = false,
                limitationsNote = "Backend URL is not configured in this build. Local parsing works offline, while AI analysis and Vision OCR require a configured backend."
            )
        )
        return runCatching {
            val res = service.getCapabilities()
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException("File capabilities check failed (HTTP ${res.code()}).")
            }
            val body = res.body()!!
            FileAnalysisCapabilities(
                aiAnalysisAvailable = body.aiAnalysisAvailable,
                visionOcrAvailable = body.visionOcrAvailable,
                maxFileSizeBytes = body.maxFileSizeBytes,
                maxImageUploadBytes = body.maxImageUploadBytes,
                maxExtractedChars = body.maxExtractedChars,
                storageQuotaBytes = body.storageQuotaBytes,
                retentionDays = body.retentionDays,
                limitationsNote = body.limitationsNote
            )
        }
    }

    suspend fun registerRemoteFile(item: AnalyzedFileItem): String? {
        val service = api() ?: return null
        return runCatching {
            val res = service.registerFile(
                RegisterFileRequest(
                    fileName = item.fileName,
                    displayLabel = item.displayLabel,
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes,
                    extractedText = item.extractedText,
                    extractionStatus = item.extractionStatus.wireId,
                    extractionNote = item.extractionNote,
                    pageCount = item.pageCount.takeIf { it > 0 },
                    slideCount = item.slides.size.takeIf { it > 0 },
                    sheetNames = item.sheets.map { it.name },
                    rowCount = item.sheets.firstOrNull()?.rows?.size,
                    columnCount = item.sheets.firstOrNull()?.headers?.size
                )
            )
            if (res.isSuccessful) res.body()?.file?.id else null
        }.getOrNull()
    }

    suspend fun renameRemoteFile(remoteFileId: String?, displayLabel: String) {
        if (remoteFileId.isNullOrBlank()) return
        val service = api() ?: return
        runCatching { service.renameFile(remoteFileId, RenameFileRequest(displayLabel)) }
    }

    suspend fun deleteRemoteFile(remoteFileId: String?) {
        if (remoteFileId.isNullOrBlank()) return
        val service = api() ?: return
        runCatching { service.deleteFile(remoteFileId) }
    }

    suspend fun analyzeFile(
        file: AnalyzedFileItem,
        taskWireId: String,
        question: String = "",
        responseLanguage: String = "en"
    ): Result<AnalyzeFileResponse> {
        if (file.extractedText.isBlank()) {
            return Result.failure(
                IllegalArgumentException("No readable content was extracted from \"${file.fileName}\". Scanned PDFs or images require Vision/OCR analysis.")
            )
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.analyzeFile(
                AnalyzeFileRequest(
                    fileId = file.remoteFileId,
                    fileName = file.fileName,
                    category = file.category.wireId,
                    extractedText = file.extractedText,
                    extractionNote = file.extractionNote,
                    task = taskWireId,
                    question = question,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun chatWithFiles(
        files: List<AnalyzedFileItem>,
        question: String,
        history: List<FileChatMessage>,
        responseLanguage: String = "en"
    ): Result<FileChatResponse> {
        if (question.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a question about the selected file(s)."))
        }
        val readable = files.filter { it.extractedText.isNotBlank() }
        if (readable.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Selected file(s) do not contain extracted text. Extract or run OCR first.")
            )
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.chatWithFiles(
                FileChatRequest(
                    fileIds = readable.mapNotNull { it.remoteFileId },
                    files = readable.map {
                        FileChatInputItemDto(
                            fileId = it.remoteFileId,
                            fileName = it.fileName,
                            category = it.category.wireId,
                            extractedText = it.extractedText
                        )
                    },
                    question = question.trim(),
                    history = history.takeLast(10).map { FileChatTurnDto(it.role, it.content) },
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun compareFiles(
        files: List<AnalyzedFileItem>,
        focus: String,
        responseLanguage: String = "en"
    ): Result<CompareFilesResponse> {
        if (files.size < 2) {
            return Result.failure(IllegalArgumentException("Select at least 2 files to compare."))
        }
        val unreadable = files.filter { it.extractedText.isBlank() }
        if (unreadable.isNotEmpty()) {
            val names = unreadable.joinToString(", ") { it.fileName }
            return Result.success(
                CompareFilesResponse(
                    success = true,
                    comparable = false,
                    unreadableFiles = unreadable.map { it.fileName },
                    comparisonSummary = "Cannot compare selected files because readable content could not be extracted from: $names."
                )
            )
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.compareFiles(
                CompareFilesRequest(
                    files = files.map {
                        CompareFileInputDto(
                            fileId = it.remoteFileId,
                            fileName = it.fileName,
                            category = it.category.wireId,
                            extractedText = it.extractedText,
                            extractionStatus = it.extractionStatus.wireId
                        )
                    },
                    focus = focus.trim(),
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun analyzeImageFile(
        file: AnalyzedFileItem,
        task: String,
        question: String = "",
        responseLanguage: String = "en"
    ): Result<AnalyzeImageFileResponse> {
        val base64 = file.imageBase64
        if (base64.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Image data is not loaded in memory. Re-select the image file to analyze it."))
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.analyzeImage(
                AnalyzeImageFileRequest(
                    fileName = file.fileName,
                    mimeType = file.mimeType,
                    imageBase64 = base64,
                    task = task,
                    question = question.trim(),
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    private fun requireService(): Result<FileAnalysisApiService> {
        val service = api()
            ?: return Result.failure(
                IllegalStateException(
                    "Backend AI File Analysis service is unavailable: configure BACKEND_BASE_URL and server AI provider keys."
                )
            )
        return Result.success(service)
    }

    private fun parseHttpError(code: Int, rawBody: String?): String {
        val msg = rawBody?.let {
            Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
                ?: Regex("\"error\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
        }
        return when (code) {
            401 -> "Authentication required or expired. Please sign in again."
            429 -> "Rate limit reached. Please wait a moment and retry."
            503 -> msg ?: "Required AI or Vision/OCR provider is not configured on the backend."
            else -> msg ?: "File analysis request failed (HTTP $code)."
        }
    }
}
