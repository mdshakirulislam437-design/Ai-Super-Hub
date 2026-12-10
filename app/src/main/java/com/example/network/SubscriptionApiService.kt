package com.example.network

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface SubscriptionApiService {
    @GET("api/v1/subscription/plans")
    suspend fun getPlans(): Response<PlansCatalogApiResponse>

    @GET("api/v1/subscription/dashboard")
    suspend fun getDashboard(): Response<SubscriptionDashboardApiResponse>

    @GET("api/v1/subscription/history")
    suspend fun getHistory(): Response<SubscriptionHistoryApiResponse>

    @POST("api/v1/subscription/activate-free")
    suspend fun activateFree(
        @Body request: ActivateFreeApiRequest
    ): Response<SubscriptionMutationApiResponse>

    @POST("api/v1/subscription/cancel")
    suspend fun cancelSubscription(
        @Body request: CancelSubscriptionApiRequest
    ): Response<SubscriptionMutationApiResponse>

    @POST("api/v1/subscription/checkout")
    suspend fun initiateCheckout(
        @Body request: CheckoutApiRequest
    ): Response<CheckoutApiResponse>

    @POST("api/v1/subscription/entitlements/check")
    suspend fun checkEntitlement(
        @Body request: EntitlementCheckApiRequest
    ): Response<EntitlementCheckApiResponse>

    @POST("api/v1/subscription/credits/consume")
    suspend fun consumeCredits(
        @Body request: ConsumeCreditsApiRequest
    ): Response<ConsumeCreditsApiResponse>

    @GET("api/v1/subscription/admin/plans")
    suspend fun adminListPlans(): Response<AdminPlansApiResponse>

    @PATCH("api/v1/subscription/admin/plans/{planId}")
    suspend fun adminUpdatePlan(
        @Path("planId") planId: String,
        @Body request: AdminUpdatePlanApiRequest
    ): Response<AdminPlanUpdateApiResponse>

    @POST("api/v1/subscription/admin/plans/{planId}/status")
    suspend fun adminSetPlanStatus(
        @Path("planId") planId: String,
        @Body request: AdminPlanStatusApiRequest
    ): Response<AdminPlanUpdateApiResponse>

    @PATCH("api/v1/subscription/admin/credit-costs")
    suspend fun adminUpdateCreditCosts(
        @Body request: AdminUpdateCreditCostsApiRequest
    ): Response<AdminCreditCostsApiResponse>

    @GET("api/v1/subscription/admin/stats")
    suspend fun adminGetStats(): Response<AdminStatsApiResponse>

    // PART 21 Payment & Credit Transaction endpoints
    @GET("api/v1/payments/methods")
    suspend fun getPaymentMethods(): Response<PaymentMethodsApiResponse>

    @GET("api/v1/payments/packs")
    suspend fun getCreditPacks(): Response<CreditPacksApiResponse>

    @POST("api/v1/payments/intents")
    suspend fun createPaymentIntent(
        @Body request: CreatePaymentIntentApiRequest
    ): Response<PaymentIntentApiResponse>

    @POST("api/v1/payments/{paymentId}/confirm")
    suspend fun confirmPaymentIntent(
        @Path("paymentId") paymentId: String,
        @Body request: ConfirmPaymentIntentApiRequest
    ): Response<PaymentConfirmApiResponse>

    @POST("api/v1/payments/{paymentId}/cancel")
    suspend fun cancelPaymentTransaction(
        @Path("paymentId") paymentId: String,
        @Body request: CancelPaymentApiRequest
    ): Response<PaymentMutationApiResponse>

    @POST("api/v1/payments/{paymentId}/verify")
    suspend fun verifyPaymentStatus(
        @Path("paymentId") paymentId: String
    ): Response<PaymentVerifyApiResponse>

    @GET("api/v1/payments/transactions")
    suspend fun listUserPayments(): Response<PaymentTransactionsApiResponse>

    @GET("api/v1/payments/{paymentId}/receipt")
    suspend fun getPaymentReceipt(
        @Path("paymentId") paymentId: String
    ): Response<PaymentReceiptApiResponse>

    @GET("api/v1/payments/admin/transactions")
    suspend fun adminSearchPayments(
        @retrofit2.http.Query("state") state: String? = null,
        @retrofit2.http.Query("purpose") purpose: String? = null,
        @retrofit2.http.Query("q") query: String? = null
    ): Response<PaymentTransactionsApiResponse>

    @POST("api/v1/payments/admin/transactions/{paymentId}/review")
    suspend fun adminReviewPayment(
        @Path("paymentId") paymentId: String,
        @Body request: AdminReviewPaymentApiRequest
    ): Response<PaymentMutationApiResponse>

    @POST("api/v1/payments/admin/transactions/{paymentId}/refund")
    suspend fun adminRefundPayment(
        @Path("paymentId") paymentId: String,
        @Body request: AdminRefundPaymentApiRequest
    ): Response<PaymentMutationApiResponse>

    @POST("api/v1/payments/admin/credits/adjust")
    suspend fun adminAdjustUserCredits(
        @Body request: AdminCreditAdjustmentApiRequest
    ): Response<AdminAdjustCreditsApiResponse>

    @PATCH("api/v1/payments/admin/provider")
    suspend fun adminUpdateProviderConfig(
        @Body request: AdminProviderConfigApiRequest
    ): Response<AdminProviderConfigApiResponse>

    @GET("api/v1/payments/admin/reports")
    suspend fun adminGetPaymentReport(): Response<AdminPaymentReportApiResponse>
}

object SubscriptionApiFactory {
    fun create(
        config: BackendConfiguration,
        authProvider: BackendAuthProvider
    ): SubscriptionApiService? {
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
            .readTimeout(60L, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(config.normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(ChatApiFactory.moshi))
            .build()
            .create(SubscriptionApiService::class.java)
    }
}
