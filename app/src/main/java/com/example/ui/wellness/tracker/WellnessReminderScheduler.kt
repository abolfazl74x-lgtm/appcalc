package com.example.ui.wellness.tracker

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Coordinates Android NotificationChannel creation and AlarmManager scheduling
 * for periodic hydration reminders, custom water/coffee reminders, and the
 * pre-sleep caffeine cutoff alert.
 */
object WellnessReminderScheduler {

    const val CHANNEL_ID = "lab_wellness_reminders"
    const val CHANNEL_NAME = "Lab Wellness Reminders"
    const val CHANNEL_DESCRIPTION = "Hydration, coffee timing, and pre-sleep caffeine cutoff alerts"

    const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_BODY = "extra_reminder_body"

    const val KIND_PERIODIC_HYDRATION = "periodic_hydration"
    const val KIND_CUSTOM_REMINDER = "custom_reminder"
    const val KIND_CAFFEINE_CUTOFF = "caffeine_cutoff"

    private const val REQUEST_CODE_HYDRATION = 88_101
    private const val REQUEST_CODE_CAFFEINE_CUTOFF = 88_102

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = CHANNEL_DESCRIPTION
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun syncAllSchedules(context: Context, settings: WellnessReminderSettings) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()

        // 1. Periodic Hydration Reminder
        if (settings.hydrationEnabled) {
            val triggerAt = WellnessReminderCalculator.computeNextHydrationTriggerMillis(
                nowMillis = now,
                intervalMinutes = settings.hydrationIntervalMinutes,
                startHour = settings.activeStartHour,
                startMinute = settings.activeStartMinute,
                endHour = settings.activeEndHour,
                endMinute = settings.activeEndMinute
            )
            scheduleInexactAlarm(
                context = appContext,
                alarmManager = alarmManager,
                requestCode = REQUEST_CODE_HYDRATION,
                triggerAtMillis = triggerAt,
                kind = KIND_PERIODIC_HYDRATION,
                reminderId = KIND_PERIODIC_HYDRATION,
                title = "Bench Hydration Check \uD83D\uDCA7",
                body = "Time for a quick water break to stay sharp in the lab."
            )
        } else {
            cancelAlarm(appContext, alarmManager, REQUEST_CODE_HYDRATION)
        }

        // 2. Smart Pre-Sleep Caffeine Cutoff Alert
        if (settings.caffeineCutoffEnabled) {
            val (cutoffHour, cutoffMinute) = WellnessReminderCalculator.computeCaffeineCutoffTime(
                bedtimeHour = settings.bedtimeHour,
                bedtimeMinute = settings.bedtimeMinute
            )
            val triggerAt = WellnessReminderCalculator.computeNextDailyTriggerMillis(
                nowMillis = now,
                targetHour = cutoffHour,
                targetMinute = cutoffMinute
            )
            val bedtimeLabel = WellnessReminderCalculator.formatTime24(
                settings.bedtimeHour,
                settings.bedtimeMinute
            )
            scheduleInexactAlarm(
                context = appContext,
                alarmManager = alarmManager,
                requestCode = REQUEST_CODE_CAFFEINE_CUTOFF,
                triggerAtMillis = triggerAt,
                kind = KIND_CAFFEINE_CUTOFF,
                reminderId = KIND_CAFFEINE_CUTOFF,
                title = "Caffeine Cutoff Window \u2615",
                body = "5h half-life window before your $bedtimeLabel bedtime — switch to water or decaf."
            )
        } else {
            cancelAlarm(appContext, alarmManager, REQUEST_CODE_CAFFEINE_CUTOFF)
        }

        // 3. Custom Water & Coffee Reminders
        settings.customReminders.forEach { reminder ->
            val reqCode = customRequestCode(reminder.id)
            if (reminder.isEnabled) {
                val triggerAt = WellnessReminderCalculator.computeNextDailyTriggerMillis(
                    nowMillis = now,
                    targetHour = reminder.hour,
                    targetMinute = reminder.minute
                )
                val title = when (reminder.type) {
                    WellnessReminderType.WATER -> "Water Reminder \uD83D\uDCA7"
                    WellnessReminderType.COFFEE -> "Coffee & Focus Reminder \u2615"
                }
                val body = reminder.note.ifBlank {
                    if (reminder.type == WellnessReminderType.WATER) {
                        "Hydration break (${WellnessReminderCalculator.formatTime12(reminder.hour, reminder.minute)})"
                    } else {
                        "Scheduled coffee check-in (${WellnessReminderCalculator.formatTime12(reminder.hour, reminder.minute)})"
                    }
                }
                scheduleInexactAlarm(
                    context = appContext,
                    alarmManager = alarmManager,
                    requestCode = reqCode,
                    triggerAtMillis = triggerAt,
                    kind = KIND_CUSTOM_REMINDER,
                    reminderId = reminder.id,
                    title = title,
                    body = body
                )
            } else {
                cancelAlarm(appContext, alarmManager, reqCode)
            }
        }
    }

    fun cancelCustomReminder(context: Context, reminderId: String) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAlarm(appContext, alarmManager, customRequestCode(reminderId))
    }

    private fun scheduleInexactAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        kind: String,
        reminderId: String,
        title: String,
        body: String
    ) {
        val intent = Intent(context, WellnessReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_KIND, kind)
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_REMINDER_BODY, body)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            // Gracefully ignore if restricted by system policy
        }
    }

    private fun cancelAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int
    ) {
        val intent = Intent(context, WellnessReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    internal fun customRequestCode(reminderId: String): Int {
        return 90_000 + (reminderId.hashCode() and 0x0FFF)
    }
}
