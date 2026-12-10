package com.example.performance

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

data class EndpointLatencyStats(
    val routeTemplate: String,
    val requestCount: Int,
    val failureCount: Int,
    val retryCount: Int,
    val slowCount: Int,
    val p50Ms: Int,
    val p95Ms: Int,
    val maxMs: Int
)

data class PerformanceSnapshot(
    val appCreateToShellReadyMs: Long? = null,
    val authResolveDurationMs: Long? = null,
    val deferredStudioInitsCount: Int = 0,
    val totalApiCalls: Int = 0,
    val totalApiFailures: Int = 0,
    val totalRetriesPerformed: Int = 0,
    val slowApiCallsCount: Int = 0,
    val p50ApiLatencyMs: Int = 0,
    val p95ApiLatencyMs: Int = 0,
    val navigationCount: Int = 0,
    val slowNavigationCount: Int = 0,
    val thumbnailCacheHits: Int = 0,
    val sanitizedErrorCount: Int = 0,
    val lastSanitizedError: String? = null,
    val topSlowEndpoints: List<EndpointLatencyStats> = emptyList()
)

/**
 * Privacy-conscious runtime performance and reliability tracker.
 * Stores strictly aggregate timings, sanitized route templates, and exception class names.
 * Never logs or retains prompts, passwords, tokens, emails, or user content.
 */
object PerformanceMonitor {
    const val SLOW_API_THRESHOLD_MS = 500L
    const val SLOW_NAVIGATION_THRESHOLD_MS = 250L
    private const val MAX_SAMPLES_PER_ENDPOINT = 64

    fun elapsedNowMs(): Long =
        runCatching { SystemClock.elapsedRealtime().takeIf { it > 0L } }.getOrNull()
            ?: (System.nanoTime() / 1_000_000L)

    @Volatile
    private var processStartElapsedMs: Long = elapsedNowMs()

    @Volatile
    private var activityCreatedElapsedMs: Long? = null

    @Volatile
    private var authResolveStartMs: Long? = null

    @Volatile
    private var authResolveDurationMs: Long? = null

    @Volatile
    private var shellReadyElapsedMs: Long? = null

    @Volatile
    private var deferredStudioInits: Int = 0

    @Volatile
    private var navCount: Int = 0

    @Volatile
    private var slowNavCount: Int = 0

    @Volatile
    private var thumbHits: Int = 0

    @Volatile
    private var errCount: Int = 0

    @Volatile
    private var lastErrSummary: String? = null

    private class MutableEndpointBucket {
        val latencies = ArrayDeque<Int>(MAX_SAMPLES_PER_ENDPOINT)
        var totalCount: Int = 0
        var failureCount: Int = 0
        var retryCount: Int = 0
        var slowCount: Int = 0
        var maxMs: Int = 0
    }

    private val lock = Any()
    private val endpoints = ConcurrentHashMap<String, MutableEndpointBucket>()
    private val _snapshot = MutableStateFlow(PerformanceSnapshot())
    val snapshot: StateFlow<PerformanceSnapshot> = _snapshot.asStateFlow()

    fun recordProcessInit(nowElapsedMs: Long = elapsedNowMs()) {
        processStartElapsedMs = nowElapsedMs
    }

    fun recordActivityCreated(nowElapsedMs: Long = elapsedNowMs()) {
        if (activityCreatedElapsedMs == null) {
            activityCreatedElapsedMs = nowElapsedMs
        }
    }

    fun recordAuthCheckStarted(nowElapsedMs: Long = elapsedNowMs()) {
        if (authResolveStartMs == null) {
            authResolveStartMs = nowElapsedMs
        }
    }

    fun recordAuthResolved(nowElapsedMs: Long = elapsedNowMs()) {
        val start = authResolveStartMs ?: activityCreatedElapsedMs ?: processStartElapsedMs
        if (authResolveDurationMs == null) {
            authResolveDurationMs = (nowElapsedMs - start).coerceAtLeast(0L)
            emitSnapshot()
        }
    }

    fun recordFirstShellReady(
        deferredCount: Int,
        nowElapsedMs: Long = elapsedNowMs()
    ) {
        if (shellReadyElapsedMs == null) {
            shellReadyElapsedMs = nowElapsedMs
            deferredStudioInits = deferredCount
            emitSnapshot()
        }
    }

    fun recordApiCall(
        rawPath: String,
        durationMs: Long,
        succeeded: Boolean,
        retryCount: Int = 0
    ) {
        val template = sanitizeRouteTemplate(rawPath)
        val clampedMs = durationMs.coerceIn(0L, 120_000L).toInt()
        synchronized(lock) {
            val bucket = endpoints.getOrPut(template) { MutableEndpointBucket() }
            bucket.totalCount += 1
            if (!succeeded) bucket.failureCount += 1
            bucket.retryCount += retryCount.coerceAtLeast(0)
            if (clampedMs >= SLOW_API_THRESHOLD_MS) bucket.slowCount += 1
            if (clampedMs > bucket.maxMs) bucket.maxMs = clampedMs
            if (bucket.latencies.size >= MAX_SAMPLES_PER_ENDPOINT) {
                bucket.latencies.removeFirst()
            }
            bucket.latencies.addLast(clampedMs)
        }
        emitSnapshot()
    }

    fun recordScreenNavigation(durationMs: Long) {
        synchronized(lock) {
            navCount += 1
            if (durationMs >= SLOW_NAVIGATION_THRESHOLD_MS) {
                slowNavCount += 1
            }
        }
        emitSnapshot()
    }

    fun recordThumbnailCacheHit() {
        synchronized(lock) {
            thumbHits += 1
        }
        emitSnapshot()
    }

    fun recordSanitizedError(component: String, throwable: Throwable?) {
        val type = throwable?.javaClass?.simpleName ?: "UnknownError"
        val cleanComponent = component.replace(Regex("[^a-zA-Z0-9_.-]"), "_").take(36)
        synchronized(lock) {
            errCount += 1
            lastErrSummary = "$cleanComponent: $type"
        }
        emitSnapshot()
    }

    fun sanitizeRouteTemplate(rawPath: String): String {
        val noQuery = rawPath.substringBefore('?').trim()
        if (noQuery.isBlank()) return "/"
        return noQuery
            .split('/')
            .joinToString("/") { segment ->
                when {
                    segment.isEmpty() -> ""
                    segment.matches(Regex("^[0-9]+$")) -> ":id"
                    segment.matches(Regex("^(tkt|msg|bug|fb|pay|sub|usr|job|proj|vid|aud)_[a-zA-Z0-9_-]+$")) -> ":id"
                    segment.length >= 20 && segment.any { it.isDigit() } -> ":id"
                    segment.contains("@") -> ":email"
                    else -> segment
                }
            }
            .ifBlank { "/" }
    }

    fun currentSnapshot(): PerformanceSnapshot = buildSnapshot()

    fun resetForTest() {
        synchronized(lock) {
            endpoints.clear()
            activityCreatedElapsedMs = null
            authResolveStartMs = null
            authResolveDurationMs = null
            shellReadyElapsedMs = null
            deferredStudioInits = 0
            navCount = 0
            slowNavCount = 0
            thumbHits = 0
            errCount = 0
            lastErrSummary = null
        }
        _snapshot.value = PerformanceSnapshot()
    }

    private fun buildSnapshot(): PerformanceSnapshot {
        val start = activityCreatedElapsedMs ?: processStartElapsedMs
        val startupMs = shellReadyElapsedMs?.let { (it - start).coerceAtLeast(0L) }
        val endpointStats: List<EndpointLatencyStats>
        val allSamples = mutableListOf<Int>()
        var calls = 0
        var fails = 0
        var retries = 0
        var slowCalls = 0

        synchronized(lock) {
            endpointStats = endpoints.entries.map { (route, b) ->
                calls += b.totalCount
                fails += b.failureCount
                retries += b.retryCount
                slowCalls += b.slowCount
                allSamples.addAll(b.latencies)
                val sorted = b.latencies.sorted()
                EndpointLatencyStats(
                    routeTemplate = route,
                    requestCount = b.totalCount,
                    failureCount = b.failureCount,
                    retryCount = b.retryCount,
                    slowCount = b.slowCount,
                    p50Ms = percentile(sorted, 50),
                    p95Ms = percentile(sorted, 95),
                    maxMs = b.maxMs
                )
            }.sortedByDescending { it.p95Ms }.take(6)

            val allSorted = allSamples.sorted()
            return PerformanceSnapshot(
                appCreateToShellReadyMs = startupMs,
                authResolveDurationMs = authResolveDurationMs,
                deferredStudioInitsCount = deferredStudioInits,
                totalApiCalls = calls,
                totalApiFailures = fails,
                totalRetriesPerformed = retries,
                slowApiCallsCount = slowCalls,
                p50ApiLatencyMs = percentile(allSorted, 50),
                p95ApiLatencyMs = percentile(allSorted, 95),
                navigationCount = navCount,
                slowNavigationCount = slowNavCount,
                thumbnailCacheHits = thumbHits,
                sanitizedErrorCount = errCount,
                lastSanitizedError = lastErrSummary,
                topSlowEndpoints = endpointStats
            )
        }
    }

    private fun emitSnapshot() {
        _snapshot.value = buildSnapshot()
    }

    private fun percentile(sorted: List<Int>, pct: Int): Int {
        if (sorted.isEmpty()) return 0
        val rank = ((pct / 100.0) * (sorted.size - 1)).roundToInt().coerceIn(0, sorted.lastIndex)
        return sorted[rank]
    }
}
