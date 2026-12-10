package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.image.MediaOptimizationManager
import com.example.model.AppSettings
import com.example.performance.PerformanceMonitor
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AiSuperHubTheme
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part27PerformanceRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setup() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
        PerformanceMonitor.resetForTest()
    }

    @Test
    fun roomDatabaseSupportsCompositeIndexesAndPaginatedQueriesAtScale() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val chatDao = db.chatDao()
            val insertStartNs = System.nanoTime()
            var targetConvId = 0L
            for (i in 1..120) {
                val id = chatDao.insertConversation(
                    ConversationEntity(
                        title = "Conv $i",
                        createdAtMillis = 1_000_000L + i,
                        updatedAtMillis = 1_000_000L + i,
                        modelCategoryId = "fast",
                        lastMessagePreview = "Preview $i",
                        userId = "uid_perf",
                        isPinned = (i == 120)
                    )
                )
                if (i == 60) targetConvId = id
            }
            for (m in 1..150) {
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = targetConvId,
                        role = if (m % 2 == 0) "ASSISTANT" else "USER",
                        content = "Message content $m",
                        timestampMillis = 2_000_000L + m,
                        modelCategoryName = "Fast",
                        isDemoResponse = false,
                        attachmentsJson = "[]",
                        isError = false
                    )
                )
            }
            val insertMs = (System.nanoTime() - insertStartNs) / 1_000_000.0

            val queryStartNs = System.nanoTime()
            val page1 = chatDao.getConversationsPageForUser("uid_perf", limit = 20, offset = 0)
            val page2 = chatDao.getConversationsPageForUser("uid_perf", limit = 20, offset = 20)
            val msgPage = chatDao.getMessagesPageDesc(targetConvId, limit = 25, offset = 0)
            val queryMs = (System.nanoTime() - queryStartNs) / 1_000_000.0

            assertEquals(20, page1.size)
            assertEquals(20, page2.size)
            assertEquals("Conv 120", page1.first().title) // pinned first
            assertEquals(25, msgPage.size)

            // Verify Room index metadata exists in SQLite schema
            val cursor = db.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'"
            )
            val indexNames = mutableSetOf<String>()
            cursor.use {
                while (it.moveToNext()) {
                    indexNames.add(it.getString(0))
                }
            }
            assertTrue(indexNames.contains("index_conversations_userId_pinned_updated"))
            assertTrue(indexNames.contains("index_messages_conv_ts_id"))
            assertTrue(indexNames.contains("index_image_history_user_created"))
            assertTrue(indexNames.contains("index_video_projects_owner_updated"))
            assertTrue(indexNames.contains("index_video_generations_user_created"))
            println("BENCH_ROOM_PAGINATION insert_270_rows_ms=$insertMs paged_queries_ms=$queryMs indexes=${indexNames.size}")
        } finally {
            db.close()
        }
    }

    @Test
    fun mediaOptimizationGeneratesBoundedThumbnailAndReusesCache() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sourceFile = File(app.filesDir, "image_studio/benchmark_large.png").apply {
            parentFile?.mkdirs()
        }
        val bigBitmap = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        bigBitmap.eraseColor(Color.rgb(42, 128, 220))
        FileOutputStream(sourceFile).use { out ->
            bigBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bigBitmap.recycle()

        try {
            val t0 = System.nanoTime()
            val thumb1 = MediaOptimizationManager.getOrCreateJpegThumbnail(app, sourceFile, maxDimensionPx = 360)
            val coldMs = (System.nanoTime() - t0) / 1_000_000.0

            val t1 = System.nanoTime()
            val thumb2 = MediaOptimizationManager.getOrCreateJpegThumbnail(app, sourceFile, maxDimensionPx = 360)
            val warmMs = (System.nanoTime() - t1) / 1_000_000.0

            assertTrue(thumb1.exists())
            assertTrue(thumb1.absolutePath.contains("media_thumbnails"))
            assertEquals(thumb1.absolutePath, thumb2.absolutePath)
            assertTrue(PerformanceMonitor.currentSnapshot().thumbnailCacheHits >= 1)
            println("BENCH_THUMBNAIL src_bytes=${sourceFile.length()} thumb_bytes=${thumb1.length()} cold_ms=$coldMs warm_ms=$warmMs")
        } finally {
            sourceFile.delete()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun settingsPerformanceCardShowsMetricsAndCleansTempCacheOnly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val httpCache = File(app.cacheDir, "http_cache/test_cached_entry.json").apply {
            parentFile?.mkdirs()
            writeText("{\"cached\":true}")
        }
        val protectedUserFile = File(app.filesDir, "image_studio/keep_user_art.png").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }

        PerformanceMonitor.recordFirstShellReady(deferredCount = 18)

        try {
            composeTestRule.setContent {
                AiSuperHubTheme(appLanguageCode = "en") {
                    SettingsScreen(
                        settings = AppSettings(),
                        onOpenAppLanguagePicker = {},
                        onOpenAiLanguagePicker = {},
                        onThemeModeChange = {},
                        onNotificationsChange = {},
                        onStreamTypingChange = {},
                        onSaveHistoryChange = {},
                        onFreeDailyLimitChange = {},
                        onClearAllHistory = {},
                        onNavigate = {}
                    )
                }
            }

            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_clean_temp_cache").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithTag("settings_clean_temp_cache").performClick()
            composeTestRule.waitForIdle()

            assertFalse("Allowlisted temp cache file should have been cleared", httpCache.exists())
            assertTrue("Protected user media in filesDir must never be deleted", protectedUserFile.exists())
        } finally {
            protectedUserFile.delete()
        }
    }
}
