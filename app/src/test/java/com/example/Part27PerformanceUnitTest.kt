package com.example

import com.example.image.MediaOptimizationManager
import com.example.network.IdempotentBackoffRetryInterceptor
import com.example.network.NetworkClientPool
import com.example.performance.PerformanceMonitor
import com.example.performance.SafeCacheCleanupManager
import com.example.service.FileAttachmentHelper
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.Reader
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class Part27PerformanceUnitTest {

    @Before
    fun resetTelemetry() {
        PerformanceMonitor.resetForTest()
    }

    @Test
    fun networkClientPoolSharesConnectionPoolAndDispatcherAcrossClients() {
        val c1 = NetworkClientPool.newBuilder().build()
        val c2 = NetworkClientPool.newBuilder().build()
        assertSame(c1.connectionPool, c2.connectionPool)
        assertSame(c1.dispatcher, c2.dispatcher)
    }

    @Test
    fun idempotentGetRetriesOn503WithExponentialBackoffWhileUnsafePostDoesNotDuplicate() {
        val sleepDelays = mutableListOf<Long>()
        val getAttempts = AtomicInteger(0)

        val stubGetInterceptor = Interceptor { chain ->
            val attempt = getAttempts.incrementAndGet()
            val code = if (attempt <= 2) 503 else 200
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Service Unavailable")
                .body("""{"ok":true}""".toResponseBody("application/json".toMediaType()))
                .build()
        }

        val getClient = OkHttpClient.Builder()
            .addInterceptor(
                IdempotentBackoffRetryInterceptor(
                    maxRetries = 2,
                    baseBackoffMs = 100L,
                    sleepFn = { ms -> sleepDelays.add(ms) }
                )
            )
            .addInterceptor(stubGetInterceptor)
            .build()

        val getResponse = getClient.newCall(
            Request.Builder().url("https://example.invalid/api/v1/support/tickets/tkt_123").get().build()
        ).execute()
        assertEquals(200, getResponse.code)
        assertEquals(3, getAttempts.get())
        assertEquals(listOf(100L, 200L), sleepDelays)
        getResponse.close()

        // Unsafe POST without X-Idempotency-Key MUST NOT retry on 503
        val postAttempts = AtomicInteger(0)
        val postClient = OkHttpClient.Builder()
            .addInterceptor(
                IdempotentBackoffRetryInterceptor(
                    maxRetries = 2,
                    baseBackoffMs = 100L,
                    sleepFn = {}
                )
            )
            .addInterceptor { chain ->
                postAttempts.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Service Unavailable")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val unsafePostResp = postClient.newCall(
            Request.Builder()
                .url("https://example.invalid/api/v1/chat")
                .post("""{"prompt":"hi"}""".toRequestBody("application/json".toMediaType()))
                .build()
        ).execute()
        assertEquals(503, unsafePostResp.code)
        assertEquals(1, postAttempts.get())
        unsafePostResp.close()

        // Safe POST WITH X-Idempotency-Key IS allowed to retry
        postAttempts.set(0)
        val idempotentPostResp = postClient.newCall(
            Request.Builder()
                .url("https://example.invalid/api/v1/subscription/consume")
                .header("X-Idempotency-Key", "idem_key_123")
                .post("""{"category":"ai_chat"}""".toRequestBody("application/json".toMediaType()))
                .build()
        ).execute()
        assertEquals(3, postAttempts.get())
        idempotentPostResp.close()

        val snap = PerformanceMonitor.currentSnapshot()
        assertEquals(3, snap.totalApiCalls)
        assertTrue(snap.totalRetriesPerformed >= 2)
    }

    @Test
    fun safeCacheCleanupManagerPrunesOnlyAllowlistedCacheAndNeverTouchesUserFiles() {
        val tempRoot = Files.createTempDirectory("part27_cache_test").toFile()
        try {
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            val filesDir = File(tempRoot, "files").apply { mkdirs() }
            val dbDir = File(tempRoot, "databases").apply { mkdirs() }

            val httpCacheDir = File(cacheDir, "http_cache").apply { mkdirs() }
            val thumbCacheDir = File(cacheDir, "media_thumbnails").apply { mkdirs() }
            val userImageDir = File(filesDir, "image_studio").apply { mkdirs() }

            val expiredCacheFile = File(httpCacheDir, "stale.bin").apply {
                writeBytes(ByteArray(2048))
                setLastModified(System.currentTimeMillis() - (10L * 24L * 60L * 60L * 1000L))
            }
            val freshThumbFile = File(thumbCacheDir, "fresh.jpg").apply {
                writeBytes(ByteArray(1024))
                setLastModified(System.currentTimeMillis())
            }
            val userSavedImage = File(userImageDir, "user_masterpiece.png").apply {
                writeBytes(ByteArray(4096))
            }
            val roomDbFile = File(dbDir, "ai_super_hub.db").apply {
                writeBytes(ByteArray(4096))
            }

            // TTL prune deletes only expired cache file
            val pruneReport = SafeCacheCleanupManager.pruneCacheDir(cacheDir)
            assertEquals(1, pruneReport.deletedFileCount)
            assertFalse(expiredCacheFile.exists())
            assertTrue(freshThumbFile.exists())
            assertTrue(userSavedImage.exists())
            assertTrue(roomDbFile.exists())

            // Manual clear deletes remaining allowlisted temp cache files while preserving user data
            val clearReport = SafeCacheCleanupManager.clearCacheDirNow(cacheDir)
            assertEquals(1, clearReport.deletedFileCount)
            assertFalse(freshThumbFile.exists())
            assertTrue(userSavedImage.exists())
            assertTrue(roomDbFile.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun fileAttachmentHelperReadsBoundedSnippetInsteadOfMultiMegabyteFile() {
        var totalCharsServed = 0
        val twoMegabytesVirtualReader = object : Reader() {
            private val remainingTotal = 2_000_000
            override fun read(cbuf: CharArray, off: Int, len: Int): Int {
                if (totalCharsServed >= remainingTotal) return -1
                val chunk = minOf(len, remainingTotal - totalCharsServed)
                for (i in 0 until chunk) {
                    cbuf[off + i] = 'A'
                }
                totalCharsServed += chunk
                return chunk
            }

            override fun close() = Unit
        }

        val snippet = FileAttachmentHelper.readBoundedSnippet(twoMegabytesVirtualReader, maxChars = 400)
        assertEquals(400, snippet.length)
        assertTrue("Expected <= 400 chars read from stream, got $totalCharsServed", totalCharsServed <= 400)
    }

    @Test
    fun mediaOptimizationCalculateInSampleSizeReducesLarge4KDimensions() {
        val sample = MediaOptimizationManager.calculateInSampleSize(
            srcWidth = 4032,
            srcHeight = 3024,
            reqWidth = 512,
            reqHeight = 512
        )
        assertEquals(4, sample)
        assertEquals(1, MediaOptimizationManager.calculateInSampleSize(256, 256, 512, 512))
    }

    @Test
    fun performanceMonitorSanitizesRoutesAndComputesPercentilesWithoutPII() {
        PerformanceMonitor.recordProcessInit(100L)
        PerformanceMonitor.recordActivityCreated(120L)
        PerformanceMonitor.recordAuthCheckStarted(130L)
        PerformanceMonitor.recordAuthResolved(180L)
        PerformanceMonitor.recordFirstShellReady(deferredCount = 18, nowElapsedMs = 240L)

        val route = PerformanceMonitor.sanitizeRouteTemplate("/api/v1/support/tickets/tkt_9911/user@domain.com?token=secret123")
        assertEquals("/api/v1/support/tickets/:id/:email", route)

        for (ms in 10L..100L step 10L) {
            PerformanceMonitor.recordApiCall("/api/v1/support/tickets/tkt_$ms", ms, succeeded = true)
        }
        val snap = PerformanceMonitor.currentSnapshot()
        assertEquals(120L, snap.appCreateToShellReadyMs)
        assertEquals(50L, snap.authResolveDurationMs)
        assertEquals(18, snap.deferredStudioInitsCount)
        assertEquals(10, snap.totalApiCalls)
        assertTrue(snap.p95ApiLatencyMs >= snap.p50ApiLatencyMs)
        assertNotNull(snap.topSlowEndpoints.firstOrNull())
        assertEquals("/api/v1/support/tickets/:id", snap.topSlowEndpoints.first().routeTemplate)
    }
}
