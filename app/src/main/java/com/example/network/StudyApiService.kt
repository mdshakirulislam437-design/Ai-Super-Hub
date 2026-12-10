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

interface StudyApiService {
    @GET("api/v1/study/capabilities")
    suspend fun getCapabilities(): Response<StudyCapabilitiesResponse>

    @POST("api/v1/study/assistant")
    suspend fun askAssistant(@Body request: StudyAssistantRequest): Response<StudyAssistantResponse>

    @POST("api/v1/study/explain")
    suspend fun explainTopic(@Body request: StudyExplainRequest): Response<StudyExplainResponse>

    @POST("api/v1/study/notes")
    suspend fun generateNotes(@Body request: StudyNotesRequest): Response<StudyNotesResponse>

    @POST("api/v1/study/quiz")
    suspend fun generateQuiz(@Body request: StudyQuizRequest): Response<StudyQuizResponse>

    @POST("api/v1/study/flashcards")
    suspend fun generateFlashcards(@Body request: StudyFlashcardsRequest): Response<StudyFlashcardsGenerateResponse>

    @POST("api/v1/study/practice")
    suspend fun generatePractice(@Body request: StudyPracticeRequest): Response<StudyPracticeResponse>

    @POST("api/v1/study/practice/check")
    suspend fun checkPracticeAnswer(@Body request: StudyPracticeCheckRequest): Response<StudyPracticeCheckResponse>

    @POST("api/v1/study/language")
    suspend fun generateLanguageLesson(@Body request: StudyLanguageRequest): Response<StudyLanguageResponse>

    @GET("api/v1/study/materials")
    suspend fun listMaterials(
        @Query("q") q: String? = null,
        @Query("type") type: String? = null,
        @Query("subject") subject: String? = null,
        @Query("bookmarkedOnly") bookmarkedOnly: Boolean? = null
    ): Response<StudyMaterialsListResponse>

    @POST("api/v1/study/materials")
    suspend fun saveMaterial(@Body request: SaveStudyMaterialRequest): Response<StudyMaterialSingleResponse>

    @PATCH("api/v1/study/materials/{id}")
    suspend fun updateMaterial(
        @Path("id") id: String,
        @Body request: UpdateStudyMaterialRequest
    ): Response<StudyMaterialSingleResponse>

    @DELETE("api/v1/study/materials/{id}")
    suspend fun deleteMaterial(@Path("id") id: String): Response<StudyDeleteResponse>

    @GET("api/v1/study/flashcard-decks")
    suspend fun listFlashcardDecks(): Response<StudyDecksListResponse>

    @POST("api/v1/study/flashcard-decks")
    suspend fun saveFlashcardDeck(@Body request: SaveStudyFlashcardDeckRequest): Response<StudyDeckSingleResponse>

    @PATCH("api/v1/study/flashcard-decks/{id}")
    suspend fun updateFlashcardDeck(
        @Path("id") id: String,
        @Body request: UpdateStudyFlashcardDeckRequest
    ): Response<StudyDeckSingleResponse>

    @DELETE("api/v1/study/flashcard-decks/{id}")
    suspend fun deleteFlashcardDeck(@Path("id") id: String): Response<StudyDeleteResponse>

    @GET("api/v1/study/quiz-attempts")
    suspend fun listQuizAttempts(): Response<StudyQuizAttemptsListResponse>

    @POST("api/v1/study/quiz-attempts")
    suspend fun saveQuizAttempt(@Body request: SaveStudyQuizAttemptRequest): Response<StudyQuizAttemptSingleResponse>

    @DELETE("api/v1/study/quiz-attempts/{id}")
    suspend fun deleteQuizAttempt(@Path("id") id: String): Response<StudyDeleteResponse>

    @GET("api/v1/study/plans")
    suspend fun listPlans(): Response<StudyPlansListResponse>

    @POST("api/v1/study/plans")
    suspend fun savePlan(@Body request: SaveStudyPlanRequest): Response<StudyPlanSingleResponse>

    @PATCH("api/v1/study/plans/{id}")
    suspend fun updatePlan(
        @Path("id") id: String,
        @Body request: UpdateStudyPlanRequest
    ): Response<StudyPlanSingleResponse>

    @DELETE("api/v1/study/plans/{id}")
    suspend fun deletePlan(@Path("id") id: String): Response<StudyDeleteResponse>
}

object StudyApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): StudyApiService? {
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
            .create(StudyApiService::class.java)
    }
}
