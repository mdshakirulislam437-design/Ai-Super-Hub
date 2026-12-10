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
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface WritingApiService {
    @GET("api/v1/writing/capabilities")
    suspend fun getCapabilities(): Response<WritingCapabilitiesResponse>

    @POST("api/v1/writing/article")
    suspend fun generateArticle(@Body request: WritingArticleRequest): Response<WritingArticleResponse>

    @POST("api/v1/writing/blog")
    suspend fun generateBlog(@Body request: WritingBlogRequest): Response<WritingBlogResponse>

    @POST("api/v1/writing/email")
    suspend fun generateEmail(@Body request: WritingEmailRequest): Response<WritingEmailResponse>

    @POST("api/v1/writing/social")
    suspend fun generateSocial(@Body request: WritingSocialRequest): Response<WritingSocialResponse>

    @POST("api/v1/writing/story")
    suspend fun generateStory(@Body request: WritingStoryRequest): Response<WritingStoryResponse>

    @POST("api/v1/writing/cv")
    suspend fun generateCv(@Body request: WritingCvRequest): Response<WritingCvResponse>

    @POST("api/v1/writing/document")
    suspend fun generateDocument(@Body request: WritingDocumentRequest): Response<WritingDocumentResponse>

    @POST("api/v1/writing/rewrite")
    suspend fun rewriteText(@Body request: WritingRewriteRequest): Response<WritingRewriteResponse>

    @GET("api/v1/writing/documents")
    suspend fun listDocuments(
        @Query("q") q: String? = null,
        @Query("draftsOnly") draftsOnly: Boolean? = null,
        @Query("favoritesOnly") favoritesOnly: Boolean? = null
    ): Response<WritingDocumentListResponse>

    @POST("api/v1/writing/documents")
    suspend fun saveDocument(@Body request: SaveWritingDocumentRequest): Response<WritingDocumentSingleResponse>

    @PATCH("api/v1/writing/documents/{id}")
    suspend fun updateDocument(
        @Path("id") id: String,
        @Body request: UpdateWritingDocumentRequest
    ): Response<WritingDocumentSingleResponse>

    @DELETE("api/v1/writing/documents/{id}")
    suspend fun deleteDocument(@Path("id") id: String): Response<WritingDocumentDeleteResponse>
}

object WritingApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): WritingApiService? {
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
            .create(WritingApiService::class.java)
    }
}
