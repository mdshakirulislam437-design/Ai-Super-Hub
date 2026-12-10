package com.example.network

import com.example.BuildConfig

/**
 * Provides bearer session tokens from a user authentication layer (e.g., Firebase Auth / OAuth)
 * without storing static secrets in Android source code.
 */
interface BackendAuthProvider {
    suspend fun getAccessToken(): String?
}

class UnauthenticatedBackendAuthProvider : BackendAuthProvider {
    override suspend fun getAccessToken(): String? = null
}

data class BackendConfiguration(
    val rawBaseUrl: String = BuildConfig.BACKEND_BASE_URL,
    val allowCleartextLocalDev: Boolean = false,
    val connectTimeoutSeconds: Long = 15L,
    val readTimeoutSeconds: Long = 45L,
    val writeTimeoutSeconds: Long = 20L,
    val maxContextMessages: Int = 12,
    val maxMessageLength: Int = 8000,
    val streamingSupported: Boolean = false
) {
    companion object {
        /**
         * Standard Android Emulator host-loopback URL for local backend development.
         * Production builds must always use a deployed HTTPS Cloud Run / backend URL.
         */
        const val DEV_EMULATOR_BASE_URL = "http://10.0.2.2:8080/"
    }

    val normalizedBaseUrl: String
        get() = rawBaseUrl.trim().let { url ->
            if (url.isNotEmpty() && !url.endsWith("/")) "$url/" else url
        }

    /**
     * Production backend connections strictly require HTTPS.
     */
    val isHttpsValid: Boolean
        get() = normalizedBaseUrl.startsWith("https://", ignoreCase = true) &&
            normalizedBaseUrl.length > "https://".length

    val isLocalDevAddress: Boolean
        get() = normalizedBaseUrl.startsWith("http://10.0.2.2", ignoreCase = true) ||
            normalizedBaseUrl.startsWith("http://127.0.0.1", ignoreCase = true) ||
            normalizedBaseUrl.startsWith("http://localhost", ignoreCase = true)

    val isConfigured: Boolean
        get() = normalizedBaseUrl.isNotBlank() &&
            (isHttpsValid || (allowCleartextLocalDev && isLocalDevAddress))
}
