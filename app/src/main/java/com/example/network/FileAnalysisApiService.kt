package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface FileAnalysisApiService {
    @GET("api/v1/files/capabilities")
    suspend fun getCapabilities(): Response<FileAnalysisCapabilitiesResponse>

    @GET("api/v1/files")
    suspend fun listFiles(): Response<FileListResponse>

    @POST("api/v1/files/register")
    suspend fun registerFile(@Body request: RegisterFileRequest): Response<RegisterFileResponse>

    @PATCH("api/v1/files/{id}")
    suspend fun renameFile(
        @Path("id") id: String,
        @Body request: RenameFileRequest
    ): Response<RegisterFileResponse>

    @DELETE("api/v1/files/{id}")
    suspend fun deleteFile(@Path("id") id: String): Response<FileDeleteResponse>

    @POST("api/v1/files/analyze")
    suspend fun analyzeFile(@Body request: AnalyzeFileRequest): Response<AnalyzeFileResponse>

    @POST("api/v1/files/chat")
    suspend fun chatWithFiles(@Body request: FileChatRequest): Response<FileChatResponse>

    @POST("api/v1/files/compare")
    suspend fun compareFiles(@Body request: CompareFilesRequest): Response<CompareFilesResponse>

    @POST("api/v1/files/image/analyze")
    suspend fun analyzeImage(@Body request: AnalyzeImageFileRequest): Response<AnalyzeImageFileResponse>

    @GET("api/v1/files/history")
    suspend fun listHistory(): Response<FileHistoryListResponse>

    @PATCH("api/v1/files/history/{id}/save")
    suspend fun toggleSavedHistory(@Path("id") id: String): Response<FileHistorySingleResponse>

    @DELETE("api/v1/files/history/{id}")
    suspend fun deleteHistory(@Path("id") id: String): Response<FileDeleteResponse>
}

object FileAnalysisApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): FileAnalysisApiService? {
        if (!config.isConfigured) return null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
            val builder = original.newBuilder()
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            redactHeader("X-API-Key")
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }

        val client = NetworkClientPool.newBuilder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(120L, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(FileAnalysisApiService::class.java)
    }
}
