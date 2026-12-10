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

interface ImageApiService {
    @GET("api/v1/images/capabilities")
    suspend fun getCapabilities(): Response<ImageCapabilitiesApiResponse>

    @POST("api/v1/images/generate")
    suspend fun generateImage(@Body request: ImageGenerateApiRequest): Response<ImageGenerateApiResponse>

    @POST("api/v1/images/analyze")
    suspend fun analyzeImage(@Body request: ImageAnalyzeApiRequest): Response<ImageAnalyzeApiResponse>

    @POST("api/v1/images/edit")
    suspend fun editImage(@Body request: ImageEditApiRequest): Response<ImageEditApiResponse>

    @POST("api/v1/image/variations")
    suspend fun generateVariations(@Body request: ImageVariationsApiRequest): Response<ImageVariationsApiResponse>

    @POST("api/v1/image/background-remove")
    suspend fun removeBackground(@Body request: ImageBackgroundRemoveApiRequest): Response<ImageBackgroundRemoveApiResponse>

    @POST("api/v1/image/upscale")
    suspend fun upscaleImage(@Body request: ImageUpscaleApiRequest): Response<ImageUpscaleApiResponse>

    @GET("api/v1/image/jobs/{jobId}")
    suspend fun getJob(@Path("jobId") jobId: String): Response<ImageJobApiResponse>

    @POST("api/v1/image/jobs/{jobId}/cancel")
    suspend fun cancelJob(@Path("jobId") jobId: String): Response<ImageJobApiResponse>

    @GET("api/v1/images/history")
    suspend fun getHistory(
        @Query("limit") limit: Int = 50,
        @Query("favoritesOnly") favoritesOnly: Boolean = false,
        @Query("projectId") projectId: String? = null
    ): Response<ImageHistoryListApiResponse>

    @PATCH("api/v1/images/history/{id}")
    suspend fun updateFavorite(
        @Path("id") id: String,
        @Body request: ImageFavoriteUpdateRequest
    ): Response<ImageFavoriteUpdateResponse>

    @DELETE("api/v1/images/history/{id}")
    suspend fun deleteHistoryItem(@Path("id") id: String): Response<ImageDeleteResponse>
}

object ImageApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): ImageApiService? {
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
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        val client = NetworkClientPool.newBuilder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(90L, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(ImageApiService::class.java)
    }
}
