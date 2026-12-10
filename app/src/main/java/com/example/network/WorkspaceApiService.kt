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
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface WorkspaceApiService {
    @GET("api/v1/workspace/capabilities")
    suspend fun getCapabilities(): Response<WorkspaceCapabilitiesApiResponse>

    @POST("api/v1/workspace/assistant")
    suspend fun runAssistant(
        @Body request: WorkspaceAssistantApiRequest
    ): Response<WorkspaceAssistantApiResponse>

    @POST("api/v1/workspace/workspaces")
    suspend fun saveWorkspace(
        @Body request: SaveWorkspaceApiRequest
    ): Response<WorkspaceGenericMutationResponse>

    @DELETE("api/v1/workspace/workspaces/{id}")
    suspend fun deleteWorkspace(@Path("id") id: String): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/folders")
    suspend fun saveFolder(@Body request: SaveFolderApiRequest): Response<WorkspaceGenericMutationResponse>

    @DELETE("api/v1/workspace/folders/{id}")
    suspend fun deleteFolder(@Path("id") id: String): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/projects")
    suspend fun saveProject(
        @Body request: SaveWorkspaceProjectApiRequest
    ): Response<WorkspaceGenericMutationResponse>

    @DELETE("api/v1/workspace/projects/{id}")
    suspend fun deleteProject(@Path("id") id: String): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/projects/{id}/link")
    suspend fun linkItemToProject(
        @Path("id") projectId: String,
        @Body request: LinkProjectItemApiRequest
    ): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/projects/{id}/collaborators")
    suspend fun inviteCollaborator(
        @Path("id") projectId: String,
        @Body request: InviteCollaboratorApiRequest
    ): Response<WorkspaceGenericMutationResponse>

    @DELETE("api/v1/workspace/projects/{id}/collaborators/{collaboratorId}")
    suspend fun revokeCollaborator(
        @Path("id") projectId: String,
        @Path("collaboratorId") collaboratorId: String
    ): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/projects/{id}/visibility")
    suspend fun updateVisibility(
        @Path("id") projectId: String,
        @Body request: UpdateProjectVisibilityApiRequest
    ): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/saved")
    suspend fun saveSavedItem(@Body request: SaveSavedItemApiRequest): Response<WorkspaceGenericMutationResponse>

    @DELETE("api/v1/workspace/saved/{id}")
    suspend fun deleteSavedItem(@Path("id") id: String): Response<WorkspaceGenericMutationResponse>

    @POST("api/v1/workspace/settings")
    suspend fun saveSettings(
        @Body request: WorkspaceSettingsApiRequest
    ): Response<WorkspaceGenericMutationResponse>
}

object WorkspaceApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): WorkspaceApiService? {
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
            .create(WorkspaceApiService::class.java)
    }
}
