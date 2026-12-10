package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.UUID

data class PushClientCapability(
    val fcmClientSdkAvailable: Boolean,
    val statusNote: String
)

class AppNotificationManager(private val context: Context) {

    fun ensureAllChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_AI_STUDIO,
                "AI Studio Tasks",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Completion and status alerts for AI Image, Video, Voice, Research, and File studios."
            },
            NotificationChannel(
                CHANNEL_SUBSCRIPTION,
                "Subscriptions & Credits",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Plan activations, renewal reminders, grace period notices, and credit balance updates."
            },
            NotificationChannel(
                CHANNEL_PAYMENT,
                "Payments & Receipts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Verified payment confirmations, failures, cancellations, and refunds."
            },
            NotificationChannel(
                CHANNEL_SECURITY,
                "Critical Security Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Mandatory account security, login, and authentication alerts."
            },
            NotificationChannel(
                CHANNEL_ANNOUNCEMENT,
                "Product Announcements",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Important announcements and maintenance notices from AI Super Hub."
            },
            NotificationChannel(
                CHANNEL_SYSTEM,
                "System & General",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General account updates and system status notices."
            }
        )
        channels.forEach { ch ->
            if (manager.getNotificationChannel(ch.id) == null) {
                manager.createNotificationChannel(ch)
            }
        }
    }

    fun hasRuntimeNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areSystemNotificationsEnabled(): Boolean {
        return hasRuntimeNotificationPermission() &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun currentOsPermissionWireStatus(): String {
        return if (areSystemNotificationsEnabled()) "granted" else "denied"
    }

    fun channelIdFor(category: NotificationCategory): String = when (category) {
        NotificationCategory.AI_STUDIO -> CHANNEL_AI_STUDIO
        NotificationCategory.SUBSCRIPTION -> CHANNEL_SUBSCRIPTION
        NotificationCategory.PAYMENT -> CHANNEL_PAYMENT
        NotificationCategory.SECURITY -> CHANNEL_SECURITY
        NotificationCategory.ANNOUNCEMENT -> CHANNEL_ANNOUNCEMENT
        NotificationCategory.SYSTEM -> CHANNEL_SYSTEM
    }

    /**
     * Posts a local Android OS notification ONLY for a real verified backend notification
     * record when system notification permissions allow it.
     */
    fun displayVerifiedSystemNotification(item: AppNotificationItem): Boolean {
        if (!areSystemNotificationsEnabled()) return false
        ensureAllChannels()

        val channelId = channelIdFor(item.category)
        val priority = when (item.severity) {
            NotificationSeverity.CRITICAL, NotificationSeverity.WARNING -> NotificationCompat.PRIORITY_HIGH
            else -> NotificationCompat.PRIORITY_DEFAULT
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            putExtra(EXTRA_NOTIFICATION_ID, item.id)
        }
        val requestCode = item.id.hashCode() and 0x7FFFFFFF
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(item.title)
            .setContentText(item.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.message))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        return runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        }.getOrDefault(false)
    }

    fun getOrCreateAppDeviceId(): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = "and_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun inspectPushClientCapability(): PushClientCapability {
        val hasFcmSdk = runCatching {
            Class.forName("com.google.firebase.messaging.FirebaseMessaging")
            true
        }.getOrDefault(false)

        return if (hasFcmSdk) {
            PushClientCapability(
                fcmClientSdkAvailable = true,
                statusNote = "Firebase Cloud Messaging SDK is available on this client."
            )
        } else {
            PushClientCapability(
                fcmClientSdkAvailable = false,
                statusNote = "Firebase Messaging client SDK is not bundled in this offline build. " +
                    "In-app notifications, local system channels, and manual/provider token registration remain functional."
            )
        }
    }

    fun openAppNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }

    companion object {
        const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        const val CHANNEL_AI_STUDIO = "aisuperhub_ai_studio"
        const val CHANNEL_SUBSCRIPTION = "aisuperhub_subscription"
        const val CHANNEL_PAYMENT = "aisuperhub_payment"
        const val CHANNEL_SECURITY = "aisuperhub_security"
        const val CHANNEL_ANNOUNCEMENT = "aisuperhub_announcement"
        const val CHANNEL_SYSTEM = "aisuperhub_system"

        private const val PREFS_NAME = "ai_super_hub_notifications_prefs"
        private const val KEY_DEVICE_ID = "push_device_id"
    }
}
