package com.example.coding

import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.CodingApiFactory
import com.example.network.CodingApiRequest
import com.example.network.CodingApiResponse
import com.example.network.CodingApiService
import com.example.network.CodingConvertRequest
import com.example.network.CodingConvertResponse
import com.example.network.CodingDebugRequest
import com.example.network.CodingDebugResponse
import com.example.network.CodingExplainRequest
import com.example.network.CodingExplainResponse
import com.example.network.CodingGenerateRequest
import com.example.network.CodingGenerateResponse
import com.example.network.CodingProjectFileDto
import com.example.network.CodingProjectPlanRequest
import com.example.network.CodingProjectPlanResponse
import com.example.network.CodingRefactorRequest
import com.example.network.CodingRefactorResponse
import com.example.network.CodingRegexRequest
import com.example.network.CodingRegexResponse
import com.example.network.CodingReviewRequest
import com.example.network.CodingReviewResponse
import com.example.network.CodingSqlRequest
import com.example.network.CodingSqlResponse
import com.example.service.AIConfigurationService

class CodingService(
    private val configService: AIConfigurationService,
    private val authProvider: BackendAuthProvider,
    private val customApi: CodingApiService? = null
) {
    private fun api(): CodingApiService? {
        if (customApi != null) return customApi
        val config: BackendConfiguration = configService.currentConfig
        return CodingApiFactory.create(config, authProvider)
    }

    val isBackendConfigured: Boolean
        get() = customApi != null || configService.currentConfig.isConfigured

    suspend fun getCapabilities(): Result<CodingCapabilities> {
        val service = api() ?: return Result.success(
            CodingCapabilities(
                aiCodingAvailable = false,
                executionSandboxAvailable = false,
                limitationsNote = "Backend URL is not configured in this build. Live AI code generation, debugging, and review require a configured backend AI provider."
            )
        )
        return runCatching {
            val res = service.getCapabilities()
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException("Coding capabilities check failed (HTTP ${res.code()}).")
            }
            val body = res.body()!!
            CodingCapabilities(
                aiCodingAvailable = body.aiCodingAvailable,
                executionSandboxAvailable = body.executionSandboxAvailable,
                executionSafetyNote = body.executionSafetyNote,
                supportedLanguages = body.supportedLanguages.ifEmpty { CodingCatalog.supportedLanguages },
                limitationsNote = body.limitationsNote
            )
        }
    }

    suspend fun generateCode(
        prompt: String,
        language: String,
        framework: String,
        platform: String,
        responseLanguage: String
    ): Result<CodingGenerateResponse> {
        val valid = CodingDomainHelpers.validatePrompt(prompt).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.generateCode(
                CodingGenerateRequest(
                    prompt = valid,
                    language = language,
                    framework = framework,
                    platform = platform,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun explainCode(
        code: String,
        language: String,
        explainStyle: CodingExplainStyle,
        responseLanguage: String
    ): Result<CodingExplainResponse> {
        val valid = CodingDomainHelpers.validateCodeInput(code).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.explainCode(
                CodingExplainRequest(
                    code = valid,
                    language = language,
                    explainStyle = explainStyle.wireId,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun debugCode(
        sourceCode: String,
        errorMessage: String,
        stackTrace: String,
        buildOutput: String,
        expectedBehavior: String,
        actualBehavior: String,
        language: String,
        responseLanguage: String
    ): Result<CodingDebugResponse> {
        if (sourceCode.isBlank() && errorMessage.isBlank() && stackTrace.isBlank() && buildOutput.isBlank()) {
            return Result.failure(IllegalArgumentException("Provide source code, an error message, stack trace, or build output."))
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.debugCode(
                CodingDebugRequest(
                    sourceCode = sourceCode,
                    errorMessage = errorMessage,
                    stackTrace = stackTrace,
                    buildOutput = buildOutput,
                    expectedBehavior = expectedBehavior,
                    actualBehavior = actualBehavior,
                    language = language,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun reviewCode(
        code: String,
        language: String,
        focusAreas: List<String>,
        responseLanguage: String
    ): Result<CodingReviewResponse> {
        val valid = CodingDomainHelpers.validateCodeInput(code).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.reviewCode(
                CodingReviewRequest(
                    code = valid,
                    language = language,
                    focusAreas = focusAreas,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun refactorCode(
        code: String,
        language: String,
        goals: List<String>,
        responseLanguage: String
    ): Result<CodingRefactorResponse> {
        val valid = CodingDomainHelpers.validateCodeInput(code).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.refactorCode(
                CodingRefactorRequest(
                    code = valid,
                    language = language,
                    goals = goals,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun convertCode(
        code: String,
        sourceLanguage: String,
        targetLanguage: String,
        sourceFramework: String,
        targetFramework: String,
        responseLanguage: String
    ): Result<CodingConvertResponse> {
        val valid = CodingDomainHelpers.validateCodeInput(code).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.convertCode(
                CodingConvertRequest(
                    code = valid,
                    sourceLanguage = sourceLanguage,
                    targetLanguage = targetLanguage,
                    sourceFramework = sourceFramework,
                    targetFramework = targetFramework,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun sqlAssistant(
        prompt: String,
        dialect: String,
        taskKind: String,
        schemaOrQuery: String,
        responseLanguage: String
    ): Result<CodingSqlResponse> {
        val valid = CodingDomainHelpers.validatePrompt(prompt).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.sqlAssistant(
                CodingSqlRequest(
                    prompt = valid,
                    dialect = dialect,
                    taskKind = taskKind,
                    schemaOrQuery = schemaOrQuery,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun regexAssistant(
        prompt: String,
        pattern: String,
        flavor: String,
        sampleInputs: List<String>,
        responseLanguage: String
    ): Result<CodingRegexResponse> {
        if (prompt.isBlank() && pattern.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a regex description or pattern."))
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.regexAssistant(
                CodingRegexRequest(
                    prompt = prompt,
                    pattern = pattern,
                    flavor = flavor,
                    sampleInputs = sampleInputs,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun apiAssistant(
        prompt: String,
        taskKind: String,
        language: String,
        authPattern: String,
        endpointOrError: String,
        responseLanguage: String
    ): Result<CodingApiResponse> {
        val valid = CodingDomainHelpers.validatePrompt(prompt).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.apiAssistant(
                CodingApiRequest(
                    prompt = valid,
                    taskKind = taskKind,
                    language = language,
                    authPattern = authPattern,
                    endpointOrError = endpointOrError,
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun projectPlan(
        projectDescription: String,
        targetStack: String,
        requestedFilePath: String,
        suppliedFiles: List<CodingProjectSuppliedFile>,
        responseLanguage: String
    ): Result<CodingProjectPlanResponse> {
        val valid = CodingDomainHelpers.validatePrompt(projectDescription, 4).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.projectPlan(
                CodingProjectPlanRequest(
                    projectDescription = valid,
                    targetStack = targetStack,
                    requestedFilePath = requestedFilePath,
                    suppliedFiles = suppliedFiles.map { CodingProjectFileDto(it.path, it.content.takeIf { c -> c.isNotBlank() }) },
                    responseLanguage = responseLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun deleteBackendHistory(id: String) {
        val service = api() ?: return
        runCatching { service.deleteHistory(id) }
    }

    private fun requireService(): Result<CodingApiService> {
        val service = api()
            ?: return Result.failure(
                IllegalStateException(
                    "Backend AI service is unavailable: configure BACKEND_BASE_URL and server AI provider keys for live AI coding."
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
            429 -> "Rate limit reached. Wait briefly and retry."
            503 -> msg ?: "AI Coding service unavailable: no AI provider key is configured on the backend."
            else -> msg ?: "Backend coding request failed (HTTP $code)."
        }
    }
}
