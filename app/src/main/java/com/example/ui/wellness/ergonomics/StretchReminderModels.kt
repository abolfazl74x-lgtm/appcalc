package com.example.ui.wellness.ergonomics

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.wellness.tracker.WellnessReminderCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class StretchRoutineShortLabel(val routineId: String, val shortLabel: String) {
    PIPETTE_RELIEF("pipette_relief", "Pipetting Relief"),
    MICROSCOPE_RESET("microscope_reset", "Microscope Reset"),
    HOOD_LUMBAR("hood_lumbar", "Lumbar & Shoulder"),
    FUMEHOOD_STANDING("fumehood_standing", "Fume Hood Leg");

    companion object {
        fun shortLabelFor(routineId: String?): String {
            if (routineId.isNullOrBlank()) return "Rotate All"
            return entries.firstOrNull { it.routineId == routineId }?.shortLabel
                ?: ERGONOMIC_ROUTINES.firstOrNull { it.id == routineId }?.title
                ?: "Stretch Break"
        }
    }
}

data class CustomStretchReminder(
    val id: String = UUID.randomUUID().toString(),
    val routineId: String = "pipette_relief",
    val hour: Int = 11,
    val minute: Int = 0,
    val note: String = "",
    val repeatDaily: Boolean = true,
    val isEnabled: Boolean = true
)

data class StretchReminderSettings(
    val periodicEnabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val activeStartHour: Int = 9,
    val activeStartMinute: Int = 0,
    val activeEndHour: Int = 18,
    val activeEndMinute: Int = 0,
    val preferredRoutineId: String? = null, // null = Rotate All Routines
    val customReminders: List<CustomStretchReminder> = emptyList()
)

val STRETCH_INTERVAL_PRESETS = listOf(
    45 to "45m",
    60 to "1h",
    90 to "1.5h",
    120 to "2h"
)

object StretchReminderCalculator {

    fun isWithinActiveWindow(
        timestampMillis: Long,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Boolean {
        return WellnessReminderCalculator.isWithinActiveWindow(
            timestampMillis = timestampMillis,
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            timeZone = timeZone
        )
    }

    fun computeNextPeriodicTriggerMillis(
        nowMillis: Long,
        intervalMinutes: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        return WellnessReminderCalculator.computeNextHydrationTriggerMillis(
            nowMillis = nowMillis,
            intervalMinutes = intervalMinutes,
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            timeZone = timeZone
        )
    }

    fun computeNextDailyTriggerMillis(
        nowMillis: Long,
        targetHour: Int,
        targetMinute: Int,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        return WellnessReminderCalculator.computeNextDailyTriggerMillis(
            nowMillis = nowMillis,
            targetHour = targetHour,
            targetMinute = targetMinute,
            timeZone = timeZone
        )
    }

    fun resolveRoutineForNotification(preferredRoutineId: String?, rotationIndex: Int): ErgonomicRoutine {
        if (!preferredRoutineId.isNullOrBlank()) {
            ERGONOMIC_ROUTINES.firstOrNull { it.id == preferredRoutineId }?.let { return it }
        }
        val safeIdx = ((rotationIndex % ERGONOMIC_ROUTINES.size) + ERGONOMIC_ROUTINES.size) % ERGONOMIC_ROUTINES.size
        return ERGONOMIC_ROUTINES[safeIdx]
    }
}

class StretchReminderStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadReminderSettings(): StretchReminderSettings {
        val raw = prefs.getString(KEY_STRETCH_REMINDERS_JSON, null)
        if (raw.isNullOrBlank()) return StretchReminderSettings()
        return try {
            val root = JSONObject(raw)
            val customArr = root.optJSONArray("customReminders") ?: JSONArray()
            val validRoutineIds = ERGONOMIC_ROUTINES.map { it.id }.toSet()
            val reminders = buildList {
                for (i in 0 until customArr.length()) {
                    val obj = customArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                    val rId = obj.optString("routineId", "pipette_relief")
                        .takeIf { it in validRoutineIds } ?: "pipette_relief"
                    add(
                        CustomStretchReminder(
                            id = id,
                            routineId = rId,
                            hour = obj.optInt("hour", 11).coerceIn(0, 23),
                            minute = obj.optInt("minute", 0).coerceIn(0, 59),
                            note = obj.optString("note", ""),
                            repeatDaily = obj.optBoolean("repeatDaily", true),
                            isEnabled = obj.optBoolean("isEnabled", true)
                        )
                    )
                }
            }
            val prefRoutine = root.optString("preferredRoutineId", "").takeIf { it in validRoutineIds }
            StretchReminderSettings(
                periodicEnabled = root.optBoolean("periodicEnabled", false),
                intervalMinutes = root.optInt("intervalMinutes", 60)
                    .takeIf { it in listOf(45, 60, 90, 120) } ?: 60,
                activeStartHour = root.optInt("activeStartHour", 9).coerceIn(0, 23),
                activeStartMinute = root.optInt("activeStartMinute", 0).coerceIn(0, 59),
                activeEndHour = root.optInt("activeEndHour", 18).coerceIn(0, 23),
                activeEndMinute = root.optInt("activeEndMinute", 0).coerceIn(0, 59),
                preferredRoutineId = prefRoutine,
                customReminders = reminders
            )
        } catch (_: Exception) {
            StretchReminderSettings()
        }
    }

    fun saveReminderSettings(settings: StretchReminderSettings) {
        val root = JSONObject().apply {
            put("periodicEnabled", settings.periodicEnabled)
            put("intervalMinutes", settings.intervalMinutes)
            put("activeStartHour", settings.activeStartHour)
            put("activeStartMinute", settings.activeStartMinute)
            put("activeEndHour", settings.activeEndHour)
            put("activeEndMinute", settings.activeEndMinute)
            put("preferredRoutineId", settings.preferredRoutineId ?: "")

            val arr = JSONArray()
            settings.customReminders.forEach { reminder ->
                arr.put(
                    JSONObject().apply {
                        put("id", reminder.id)
                        put("routineId", reminder.routineId)
                        put("hour", reminder.hour)
                        put("minute", reminder.minute)
                        put("note", reminder.note)
                        put("repeatDaily", reminder.repeatDaily)
                        put("isEnabled", reminder.isEnabled)
                    }
                )
            }
            put("customReminders", arr)
        }
        prefs.edit().putString(KEY_STRETCH_REMINDERS_JSON, root.toString()).apply()
    }

    fun loadCompletedCount(): Int {
        return prefs.getInt(KEY_COMPLETED_COUNT, 0).coerceAtLeast(0)
    }

    fun saveCompletedCount(count: Int) {
        prefs.edit().putInt(KEY_COMPLETED_COUNT, count.coerceAtLeast(0)).apply()
    }

    fun nextRotationIndex(): Int {
        val current = prefs.getInt(KEY_ROTATION_INDEX, 0).coerceAtLeast(0)
        val next = (current + 1) % ERGONOMIC_ROUTINES.size
        prefs.edit().putInt(KEY_ROTATION_INDEX, next).apply()
        return current
    }

    companion object {
        const val PREFS_NAME = "labcalc_wellness"
        const val KEY_STRETCH_REMINDERS_JSON = "stretch_coach_reminders_json"
        const val KEY_COMPLETED_COUNT = "stretch_coach_completed_count"
        const val KEY_ROTATION_INDEX = "stretch_coach_rotation_index"
    }
}
