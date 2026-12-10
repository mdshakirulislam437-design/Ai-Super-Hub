package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.image.MediaOptimizationManager
import com.example.notifications.AppNotificationManager
import com.example.performance.PerformanceMonitor
import com.example.performance.SafeCacheCleanupManager
import com.example.ui.AiSuperHubApp
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var openNotificationsLaunch by mutableStateOf(false)
    private var launchNotificationId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        PerformanceMonitor.recordActivityCreated()
        installSanitizedCrashRecorder()
        super.onCreate(savedInstanceState)
        readNotificationLaunchExtras(intent)
        MediaOptimizationManager.installGlobalImageLoader(applicationContext)
        runCatching {
            if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                FirebaseApp.initializeApp(applicationContext)
            }
        }
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = viewModel()
            val authViewModel: AuthViewModel = viewModel()
            LaunchedEffect(Unit) {
                delay(2_500L)
                withContext(Dispatchers.IO) {
                    SafeCacheCleanupManager.pruneIfNeeded(applicationContext)
                }
            }
            AiSuperHubApp(
                viewModel = mainViewModel,
                authViewModel = authViewModel,
                openNotificationsInitially = openNotificationsLaunch,
                initialNotificationId = launchNotificationId
            )
        }
    }

    private fun installSanitizedCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous != null && previous.javaClass.name.contains("SanitizedCrashRecorder")) return
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                PerformanceMonitor.recordSanitizedError("UncaughtException", throwable)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotificationLaunchExtras(intent)
    }

    private fun readNotificationLaunchExtras(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AppNotificationManager.EXTRA_OPEN_NOTIFICATIONS, false)) {
            openNotificationsLaunch = true
            launchNotificationId = intent.getStringExtra(AppNotificationManager.EXTRA_NOTIFICATION_ID)
        }
    }
}
