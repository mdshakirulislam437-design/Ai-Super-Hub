package com.example.productivity

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

sealed class ReminderDispatchOutcome {
    data class Scheduled(val triggerAtMillis: Long) : ReminderDispatchOutcome()
    data class SentNow(val sentAtMillis: Long) : ReminderDispatchOutcome()
    data class PermissionRequired(val reason: String) : ReminderDispatchOutcome()
    data class Cancelled(val reason: String) : ReminderDispatchOutcome()
}

class ProductivityNotificationManager(private val context: Context) {

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    fun areAppNotificationsEnabled(): Boolean =
        hasNotificationPermission() && NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun scheduleReminder(reminder: SmartReminder): ReminderDispatchOutcome {
        if (!reminder.enabled) {
            cancelReminder(reminder.id)
            return ReminderDispatchOutcome.Cancelled("Reminder toggle is disabled.")
        }
        if (!hasNotificationPermission()) {
            return ReminderDispatchOutcome.PermissionRequired(
                "POST_NOTIFICATIONS permission is required on Android 13+ before sending reminders."
            )
        }

        ensureChannel(context)
        val now = System.currentTimeMillis()
        if (reminder.triggerAtMillis <= now + 5_000L) {
            return sendImmediateReminder(
                reminderId = reminder.id,
                title = reminder.title,
                message = reminder.message
            )
        }

        val pendingIntent = buildPendingIntent(reminder.id, reminder.title, reminder.message)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager != null) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtMillis,
                    pendingIntent
                )
            }
        }
        return ReminderDispatchOutcome.Scheduled(reminder.triggerAtMillis)
    }

    fun sendImmediateReminder(
        reminderId: String,
        title: String,
        message: String
    ): ReminderDispatchOutcome {
        if (!hasNotificationPermission()) {
            return ReminderDispatchOutcome.PermissionRequired(
                "Notification permission is not granted. Enable Notifications permission first."
            )
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return ReminderDispatchOutcome.PermissionRequired(
                "System notifications for AI Super Hub are disabled in Android settings."
            )
        }

        ensureChannel(context)
        val notificationId = reminderId.hashCode() and 0x7FFFFFFF
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message.ifBlank { "Scheduled reminder from AI Super Hub" })
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            ReminderDispatchOutcome.SentNow(System.currentTimeMillis())
        }.getOrElse { err ->
            ReminderDispatchOutcome.PermissionRequired(
                err.localizedMessage ?: "Unable to post notification on this device."
            )
        }
    }

    fun cancelReminder(reminderId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ProductivityReminderReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(context, reminderId.hashCode(), intent, flags)
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildPendingIntent(reminderId: String, title: String, message: String): PendingIntent {
        val notifId = reminderId.hashCode() and 0x7FFFFFFF
        val intent = Intent(context, ProductivityReminderReceiver::class.java).apply {
            putExtra(ProductivityReminderReceiver.EXTRA_TITLE, title)
            putExtra(ProductivityReminderReceiver.EXTRA_MESSAGE, message)
            putExtra(ProductivityReminderReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, reminderId.hashCode(), intent, flags)
    }

    companion object {
        const val CHANNEL_ID = "productivity_reminders"
        const val CHANNEL_NAME = "Productivity Reminders"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Task due dates, calendar events, and habit reminders from AI Super Hub"
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }
    }
}
