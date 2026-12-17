package com.example.ui.wellness.tracker

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Receives scheduled hydration, custom coffee/water, and pre-sleep caffeine cutoff alarms,
 * posts a user-facing notification when within active lab hours, and schedules the next occurrence.
 */
class WellnessReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        WellnessReminderScheduler.ensureNotificationChannel(appContext)

        val storage = WellnessReminderStorage(appContext)
        var settings = storage.loadReminderSettings()

        val kind = intent.getStringExtra(WellnessReminderScheduler.EXTRA_REMINDER_KIND) ?: return
        val reminderId = intent.getStringExtra(WellnessReminderScheduler.EXTRA_REMINDER_ID) ?: kind
        val title = intent.getStringExtra(WellnessReminderScheduler.EXTRA_REMINDER_TITLE) ?: "Lab Wellness Reminder"
        val body = intent.getStringExtra(WellnessReminderScheduler.EXTRA_REMINDER_BODY) ?: "Stay hydrated and balanced at the bench."

        val now = System.currentTimeMillis()
        var shouldNotify = false

        when (kind) {
            WellnessReminderScheduler.KIND_PERIODIC_HYDRATION -> {
                if (settings.hydrationEnabled) {
                    shouldNotify = WellnessReminderCalculator.isWithinActiveWindow(
                        timestampMillis = now,
                        startHour = settings.activeStartHour,
                        startMinute = settings.activeStartMinute,
                        endHour = settings.activeEndHour,
                        endMinute = settings.activeEndMinute
                    )
                }
            }

            WellnessReminderScheduler.KIND_CUSTOM_REMINDER -> {
                val reminder = settings.customReminders.firstOrNull { it.id == reminderId }
                if (reminder != null && reminder.isEnabled) {
                    shouldNotify = true
                    if (!reminder.repeatDaily) {
                        val updatedList = settings.customReminders.map {
                            if (it.id == reminderId) it.copy(isEnabled = false) else it
                        }
                        settings = settings.copy(customReminders = updatedList)
                        storage.saveReminderSettings(settings)
                    }
                }
            }

            WellnessReminderScheduler.KIND_CAFFEINE_CUTOFF -> {
                if (settings.caffeineCutoffEnabled) {
                    shouldNotify = true
                }
            }
        }

        if (shouldNotify && hasNotificationPermission(appContext)) {
            postNotification(
                context = appContext,
                notificationId = reminderId.hashCode(),
                title = title,
                body = body
            )
        }

        // Re-sync schedules for next recurring / daily occurrences
        WellnessReminderScheduler.syncAllSchedules(appContext, settings)
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_route", "caffeine_hydration")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, WellnessReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            nm.notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Ignored safely if user revoked notification permission
        }
    }
}
