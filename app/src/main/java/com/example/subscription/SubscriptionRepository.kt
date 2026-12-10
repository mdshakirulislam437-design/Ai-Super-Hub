package com.example.subscription

import com.squareup.moshi.Moshi
import java.io.File

class SubscriptionRepository(
    private val filesDir: File,
    private val moshi: Moshi
) {
    private val adapter = moshi.adapter(SubscriptionCacheDocument::class.java)
    private val lock = Any()

    private fun storeFile(userId: String): File {
        require(userId.isNotBlank()) { "Authenticated userId is required." }
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(filesDir, "subscription_cache_$safeUid.json")
    }

    fun load(userId: String): SubscriptionCacheDocument = synchronized(lock) {
        val file = storeFile(userId)
        if (!file.exists()) {
            return defaultFreeOnlyCache(userId)
        }
        return runCatching {
            adapter.fromJson(file.readText())?.let { doc ->
                if (doc.userId != userId) {
                    throw SecurityException("Subscription cache owner mismatch.")
                }
                doc
            } ?: defaultFreeOnlyCache(userId)
        }.getOrElse { err ->
            if (err is SecurityException) throw err
            defaultFreeOnlyCache(userId)
        }
    }

    fun save(userId: String, doc: SubscriptionCacheDocument): SubscriptionCacheDocument = synchronized(lock) {
        if (doc.userId != userId) {
            throw SecurityException("Cannot save subscription cache for another user.")
        }
        val file = storeFile(userId)
        file.parentFile?.mkdirs()
        file.writeText(adapter.toJson(doc))
        doc
    }

    fun clearUser(userId: String) = synchronized(lock) {
        runCatching {
            val file = storeFile(userId)
            if (file.exists()) file.delete()
        }
    }

    private fun defaultFreeOnlyCache(userId: String): SubscriptionCacheDocument {
        val freePlans = SubscriptionDomainHelpers.defaultFallbackCatalog()
        return SubscriptionCacheDocument(
            userId = userId,
            isAdmin = false,
            syncedWithBackend = false,
            plans = freePlans,
            creditPacks = SubscriptionDomainHelpers.defaultFallbackCreditPacks(),
            paymentMethods = SubscriptionDomainHelpers.defaultPaymentMethods(),
            subscription = UserSubscriptionState(
                uid = userId,
                planId = "free",
                status = SubscriptionStatus.ACTIVE,
                paymentStatus = PaymentStatus.DISABLED
            ),
            credits = CreditAccountState(
                uid = userId,
                balances = emptyMap(),
                totalRemaining = 0
            ),
            creditCosts = SubscriptionDomainHelpers.defaultCreditCosts(),
            usage = UsageMetricsState(),
            paymentProvider = PaymentProviderInfo(),
            lifecycleDisclosures = SubscriptionDomainHelpers.defaultDisclosures()
        )
    }
}
