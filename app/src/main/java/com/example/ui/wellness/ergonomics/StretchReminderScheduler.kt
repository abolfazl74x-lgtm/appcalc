package com.example.ui.wellness.ergonomics

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.ui.wellness.tracker.WellnessReminderCalculator
import com.example.ui.wellness.tracker.WellnessReminderScheduler

/**
 * Schedules and cancels periodic micro-break and custom routine reminders
 * for Stretch Coach & Ergonomics using distinct request codes and `stretch_reminder_`
 * prefixed IDs so they never collide with Caffeine & Hydration reminders.
 */
object StretchReminderScheduler {

    const val EXTRA_STRETCH_KIND = "stretch_reminder_kind"
    const val EXTRA_STRETCH_ID = "stretch_reminder_id"
    const val EXTRA_STRETCH_ROUTINE_ID = "stretch_reminder_routine_id"
    const val EXTRA_STRETCH_TITLE = "stretch_reminder_title"
    const val EXTRA_STRETCH_BODY = "stretch_reminder_body"

    const val KIND_STRETCH_PERIODIC = "stretch_reminder_periodic"
    const val KIND_STRETCH_CUSTOM = "stretch_reminder_custom"

    // Disjoint from Caffeine & Hydration request codes (88_101, 88_102, 90_000..94_095)
    private const val REQUEST_CODE_STRETCH_PERIODIC = 95_101
    private const val REQUEST_CODE_STRETCH_CUSTOM_BASE = 96_000

    fun ensureNotificationChannel(context: Context) {
        WellnessReminderScheduler.ensureNotificationChannel(context)
    }

    fun syncAllSchedules(context: Context, settings: StretchReminderSettings) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()

        // 1. Periodic Lab Micro-Break Reminder
        if (settings.periodicEnabled) {
            val triggerAt = StretchReminderCalculator.computeNextPeriodicTriggerMillis(
                nowMillis = now,
                intervalMinutes = settings.intervalMinutes,
                startHour = settings.activeStartHour,
                startMinute = settings.activeStartMinute,
                endHour = settings.activeEndHour,
                endMinute = settings.activeEndMinute
            )
            val routineLabel = StretchRoutineShortLabel.shortLabelFor(settings.preferredRoutineId)
            val body = if (settings.preferredRoutineId.isNullOrBlank()) {
                "Take a 2-minute lab stretch break (rotating ergonomics routines)."
            } else {
                "Time for a 2-minute $routineLabel stretch break at the bench."
            }
            scheduleInexactAlarm(
                context = appContext,
                alarmManager = alarmManager,
                requestCode = REQUEST_CODE_STRETCH_PERIODIC,
                triggerAtMillis = triggerAt,
                kind = KIND_STRETCH_PERIODIC,
                reminderId = KIND_STRETCH_PERIODIC,
                routineId = settings.preferredRoutineId ?: "",
                title = "Lab Stretch Break \uD83E\uDDD8",
                body = body
            )
        } else {
            cancelAlarm(appContext, alarmManager, REQUEST_CODE_STRETCH_PERIODIC)
        }

        // 2. Custom Scheduled Stretch Reminders
        settings.customReminders.forEach { reminder ->
            val reqCode = customRequestCode(reminder.id)
            if (reminder.isEnabled) {
                val triggerAt = StretchReminderCalculator.computeNextDailyTriggerMillis(
                    nowMillis = now,
                    targetHour = reminder.hour,
                    targetMinute = reminder.minute
                )
                val routineTitle = ERGONOMIC_ROUTINES.firstOrNull { it.id == reminder.routineId }?.title
                    ?: "Stretch Routine"
                val timeLabel = WellnessReminderCalculator.formatTime12(reminder.hour, reminder.minute)
                val body = reminder.note.ifBlank {
                    "Scheduled $routineTitle break ($timeLabel)"
                }
                scheduleInexactAlarm(
                    context = appContext,
                    alarmManager = alarmManager,
                    requestCode = reqCode,
                    triggerAtMillis = triggerAt,
                    kind = KIND_STRETCH_CUSTOM,
                    reminderId = "stretch_reminder_${reminder.id}",
                    routineId = reminder.routineId,
                    title = "$routineTitle \uD83E\uDDD8",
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
        routineId: String,
        title: String,
        body: String
    ) {
        val intent = Intent(context, StretchReminderReceiver::class.java).apply {
            putExtra(EXTRA_STRETCH_KIND, kind)
            putExtra(EXTRA_STRETCH_ID, reminderId)
            putExtra(EXTRA_STRETCH_ROUTINE_ID, routineId)
            putExtra(EXTRA_STRETCH_TITLE, title)
            putExtra(EXTRA_STRETCH_BODY, body)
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
        val intent = Intent(context, StretchReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    internal fun customRequestCode(reminderId: String): Int {
        return REQUEST_CODE_STRETCH_CUSTOM_BASE + (reminderId.hashCode() and 0x0FFF)
    }

    internal fun notificationIdFor(reminderTag: String): Int {
        return 0x40000000 or (reminderTag.hashCode() and 0x0FFFFFFF)
    }
}
