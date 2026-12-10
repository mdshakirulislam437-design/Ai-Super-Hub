package com.example.network

import com.example.BuildConfig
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

interface TranslationApiService {
    @GET("api/v1/translation/capabilities")
    suspend fun getCapabilities(): Response<TranslationCapabilitiesResponse>

    @POST("api/v1/translation/text")
    suspend fun translateText(@Body request: TranslateTextRequest): Response<TranslateTextResponse>

    @POST("api/v1/translation/document")
    suspend fun translateDocument(@Body request: TranslateDocumentRequest): Response<TranslateDocumentResponse>

    @POST("api/v1/translation/image")
    suspend fun translateImage(@Body request: TranslateImageRequest): Response<TranslateImageResponse>

    @POST("api/v1/translation/dictionary")
    suspend fun lookupDictionary(@Body request: DictionaryLookupRequest): Response<DictionaryLookupResponse>

    @GET("api/v1/translation/history")
    suspend fun listHistory(): Response<TranslationHistoryListResponse>

    @PATCH("api/v1/translation/history/{id}")
    suspend fun toggleFavoriteHistory(@Path("id") id: String): Response<TranslationHistoryToggleResponse>

    @DELETE("api/v1/translation/history/{id}")
    suspend fun deleteHistory(@Path("id") id: String): Response<Unit>

    @DELETE("api/v1/translation/history")
    suspend fun clearHistory(): Response<Unit>

    @GET("api/v1/translation/vocabulary")
    suspend fun listVocabulary(): Response<TranslationVocabularyListResponse>

    @POST("api/v1/translation/vocabulary")
    suspend fun saveVocabulary(@Body request: TranslationVocabularySaveRequest): Response<TranslationVocabularySaveResponse>

    @DELETE("api/v1/translation/vocabulary/{id}")
    suspend fun deleteVocabulary(@Path("id") id: String): Response<Unit>
}

object TranslationApiFactory {
    fun create(config: BackendConfiguration, authProvider: BackendAuthProvider): TranslationApiService? {
        if (!config.isConfigured) return null

        val logging = HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            redactHeader("X-API-Key")
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = NetworkClientPool.newBuilder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(maxOf(config.readTimeoutSeconds, 75L), TimeUnit.SECONDS)
            .writeTimeout(maxOf(config.writeTimeoutSeconds, 35L), TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = kotlinx.coroutines.runBlocking { authProvider.getAccessToken() }
                val reqBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                if (!token.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(TranslationApiService::class.java)
    }
}
