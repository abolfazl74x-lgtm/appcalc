package com.example.ui.wellness.ergonomics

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
import com.example.ui.wellness.tracker.WellnessReminderScheduler

/**
 * Receives scheduled Stretch Coach micro-break and custom stretch alarms,
 * verifies active lab hours for periodic alerts, posts a notification opening
 * `ergonomics_stretch`, and reschedules subsequent occurrences.
 */
class StretchReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        StretchReminderScheduler.ensureNotificationChannel(appContext)

        val storage = StretchReminderStorage(appContext)
        var settings = storage.loadReminderSettings()

        val kind = intent.getStringExtra(StretchReminderScheduler.EXTRA_STRETCH_KIND) ?: return
        val reminderTag = intent.getStringExtra(StretchReminderScheduler.EXTRA_STRETCH_ID) ?: kind
        val rawCustomId = reminderTag.removePrefix("stretch_reminder_")
        var title = intent.getStringExtra(StretchReminderScheduler.EXTRA_STRETCH_TITLE)
            ?: "Stretch Coach Break"
        var body = intent.getStringExtra(StretchReminderScheduler.EXTRA_STRETCH_BODY)
            ?: "Take 2 minutes to stretch at the bench."

        val now = System.currentTimeMillis()
        var shouldNotify = false

        when (kind) {
            StretchReminderScheduler.KIND_STRETCH_PERIODIC -> {
                if (settings.periodicEnabled) {
                    shouldNotify = StretchReminderCalculator.isWithinActiveWindow(
                        timestampMillis = now,
                        startHour = settings.activeStartHour,
                        startMinute = settings.activeStartMinute,
                        endHour = settings.activeEndHour,
                        endMinute = settings.activeEndMinute
                    )
                    if (shouldNotify && settings.preferredRoutineId.isNullOrBlank()) {
                        val routine = StretchReminderCalculator.resolveRoutineForNotification(
                            preferredRoutineId = null,
                            rotationIndex = storage.nextRotationIndex()
                        )
                        title = "${routine.title} \uD83E\uDDD8"
                        body = "2-min lab micro-break: ${routine.subtitle}"
                    }
                }
            }

            StretchReminderScheduler.KIND_STRETCH_CUSTOM -> {
                val reminder = settings.customReminders.firstOrNull {
                    it.id == rawCustomId || "stretch_reminder_${it.id}" == reminderTag
                }
                if (reminder != null && reminder.isEnabled) {
                    shouldNotify = true
                    if (!reminder.repeatDaily) {
                        val updatedList = settings.customReminders.map {
                            if (it.id == reminder.id) it.copy(isEnabled = false) else it
                        }
                        settings = settings.copy(customReminders = updatedList)
                        storage.saveReminderSettings(settings)
                    }
                }
            }
        }

        if (shouldNotify && hasNotificationPermission(appContext)) {
            postNotification(
                context = appContext,
                notificationId = StretchReminderScheduler.notificationIdFor(reminderTag),
                title = title,
                body = body
            )
        }

        StretchReminderScheduler.syncAllSchedules(appContext, settings)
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
            putExtra("open_route", "ergonomics_stretch")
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
