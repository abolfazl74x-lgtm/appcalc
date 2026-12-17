package com.example.ui.wellness.tracker

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class WellnessReminderType(val label: String, val emoji: String) {
    WATER("Water", "\uD83D\uDCA7"),
    COFFEE("Coffee / Caffeine", "\u2615");

    companion object {
        fun fromNameOrDefault(value: String?): WellnessReminderType {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: WATER
        }
    }
}

data class CustomWellnessReminder(
    val id: String = UUID.randomUUID().toString(),
    val type: WellnessReminderType = WellnessReminderType.WATER,
    val hour: Int = 10,
    val minute: Int = 0,
    val note: String = "",
    val repeatDaily: Boolean = true,
    val isEnabled: Boolean = true
)

data class WellnessReminderSettings(
    val hydrationEnabled: Boolean = false,
    val hydrationIntervalMinutes: Int = 60,
    val activeStartHour: Int = 9,
    val activeStartMinute: Int = 0,
    val activeEndHour: Int = 18,
    val activeEndMinute: Int = 0,
    val customReminders: List<CustomWellnessReminder> = emptyList(),
    val caffeineCutoffEnabled: Boolean = false,
    val bedtimeHour: Int = 23,
    val bedtimeMinute: Int = 0
)

data class HydrationDailySnapshot(
    val waterIntakeMl: Int,
    val waterHistory: List<Int>,
    val caffeineLogs: List<CaffeineLogEntry>
)

val HYDRATION_INTERVAL_PRESETS = listOf(
    45 to "45m",
    60 to "1h",
    90 to "1.5h",
    120 to "2h"
)

object WellnessReminderCalculator {

    private const val CAFFEINE_HALF_LIFE_MINUTES = 5 * 60

    fun formatTime24(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatTime12(hour: Int, minute: Int): String {
        val h24 = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    /**
     * Computes pre-sleep no-caffeine cutoff time using the 5.0h elimination half-life before bedtime.
     */
    fun computeCaffeineCutoffTime(bedtimeHour: Int, bedtimeMinute: Int): Pair<Int, Int> {
        val bedTotal = (bedtimeHour.coerceIn(0, 23) * 60) + bedtimeMinute.coerceIn(0, 59)
        val cutoffTotal = ((bedTotal - CAFFEINE_HALF_LIFE_MINUTES) % 1440 + 1440) % 1440
        return (cutoffTotal / 60) to (cutoffTotal % 60)
    }

    fun isInCaffeineCutoffWindow(
        nowMillis: Long,
        bedtimeHour: Int,
        bedtimeMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val (cutoffH, cutoffM) = computeCaffeineCutoffTime(bedtimeHour, bedtimeMinute)
        return isWithinActiveWindow(
            timestampMillis = nowMillis,
            startHour = cutoffH,
            startMinute = cutoffM,
            endHour = bedtimeHour,
            endMinute = bedtimeMinute,
            timeZone = timeZone
        )
    }

    fun isWithinActiveWindow(
        timestampMillis: Long,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMillis }
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = startHour.coerceIn(0, 23) * 60 + startMinute.coerceIn(0, 59)
        val endMinutes = endHour.coerceIn(0, 23) * 60 + endMinute.coerceIn(0, 59)

        return if (startMinutes <= endMinutes) {
            currentMinutes in startMinutes..endMinutes
        } else {
            // Overnight window support (e.g., 20:00 -> 06:00)
            currentMinutes >= startMinutes || currentMinutes <= endMinutes
        }
    }

    fun computeNextHydrationTriggerMillis(
        nowMillis: Long,
        intervalMinutes: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val safeInterval = intervalMinutes.coerceAtLeast(15)
        val candidate = nowMillis + safeInterval * 60_000L
        if (isWithinActiveWindow(candidate, startHour, startMinute, endHour, endMinute, timeZone)) {
            return candidate
        }

        // Advance to next upcoming activeStart
        val todayStartCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = candidate
            set(Calendar.HOUR_OF_DAY, startHour.coerceIn(0, 23))
            set(Calendar.MINUTE, startMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return if (todayStartCal.timeInMillis > nowMillis) {
            todayStartCal.timeInMillis
        } else {
            todayStartCal.add(Calendar.DAY_OF_YEAR, 1)
            todayStartCal.timeInMillis
        }
    }

    fun computeNextDailyTriggerMillis(
        nowMillis: Long,
        targetHour: Int,
        targetMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val targetCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
            set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (targetCal.timeInMillis <= nowMillis) {
            targetCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return targetCal.timeInMillis
    }
}

class WellnessReminderStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadReminderSettings(): WellnessReminderSettings {
        val raw = prefs.getString(KEY_REMINDER_SETTINGS_JSON, null)
        if (raw.isNullOrBlank()) return WellnessReminderSettings()
        return try {
            val root = JSONObject(raw)
            val customArr = root.optJSONArray("customReminders") ?: JSONArray()
            val reminders = buildList {
                for (i in 0 until customArr.length()) {
                    val obj = customArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                    add(
                        CustomWellnessReminder(
                            id = id,
                            type = WellnessReminderType.fromNameOrDefault(obj.optString("type")),
                            hour = obj.optInt("hour", 10).coerceIn(0, 23),
                            minute = obj.optInt("minute", 0).coerceIn(0, 59),
                            note = obj.optString("note", ""),
                            repeatDaily = obj.optBoolean("repeatDaily", true),
                            isEnabled = obj.optBoolean("isEnabled", true)
                        )
                    )
                }
            }
            WellnessReminderSettings(
                hydrationEnabled = root.optBoolean("hydrationEnabled", false),
                hydrationIntervalMinutes = root.optInt("hydrationIntervalMinutes", 60)
                    .takeIf { it in listOf(45, 60, 90, 120) } ?: 60,
                activeStartHour = root.optInt("activeStartHour", 9).coerceIn(0, 23),
                activeStartMinute = root.optInt("activeStartMinute", 0).coerceIn(0, 59),
                activeEndHour = root.optInt("activeEndHour", 18).coerceIn(0, 23),
                activeEndMinute = root.optInt("activeEndMinute", 0).coerceIn(0, 59),
                customReminders = reminders,
                caffeineCutoffEnabled = root.optBoolean("caffeineCutoffEnabled", false),
                bedtimeHour = root.optInt("bedtimeHour", 23).coerceIn(0, 23),
                bedtimeMinute = root.optInt("bedtimeMinute", 0).coerceIn(0, 59)
            )
        } catch (_: Exception) {
            WellnessReminderSettings()
        }
    }

    fun saveReminderSettings(settings: WellnessReminderSettings) {
        val root = JSONObject().apply {
            put("hydrationEnabled", settings.hydrationEnabled)
            put("hydrationIntervalMinutes", settings.hydrationIntervalMinutes)
            put("activeStartHour", settings.activeStartHour)
            put("activeStartMinute", settings.activeStartMinute)
            put("activeEndHour", settings.activeEndHour)
            put("activeEndMinute", settings.activeEndMinute)
            put("caffeineCutoffEnabled", settings.caffeineCutoffEnabled)
            put("bedtimeHour", settings.bedtimeHour)
            put("bedtimeMinute", settings.bedtimeMinute)

            val arr = JSONArray()
            settings.customReminders.forEach { reminder ->
                arr.put(
                    JSONObject().apply {
                        put("id", reminder.id)
                        put("type", reminder.type.name)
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
        prefs.edit().putString(KEY_REMINDER_SETTINGS_JSON, root.toString()).apply()
    }

    fun loadTodaySnapshot(nowMillis: Long = System.currentTimeMillis()): HydrationDailySnapshot? {
        val raw = prefs.getString(KEY_DAILY_SNAPSHOT_JSON, null) ?: return null
        return try {
            val root = JSONObject(raw)
            val savedDay = root.optString("dateKey", "")
            if (savedDay != formatDayKey(nowMillis)) {
                return HydrationDailySnapshot(
                    waterIntakeMl = 0,
                    waterHistory = emptyList(),
                    caffeineLogs = emptyList()
                )
            }
            val historyArr = root.optJSONArray("waterHistory") ?: JSONArray()
            val history = buildList {
                for (i in 0 until historyArr.length()) {
                    add(historyArr.optInt(i, 0))
                }
            }.filter { it > 0 }

            val logsArr = root.optJSONArray("caffeineLogs") ?: JSONArray()
            val logs = buildList {
                for (i in 0 until logsArr.length()) {
                    val obj = logsArr.optJSONObject(i) ?: continue
                    add(
                        CaffeineLogEntry(
                            id = obj.optLong("id", System.currentTimeMillis() + i),
                            name = obj.optString("name", "Coffee"),
                            caffeineMg = obj.optDouble("caffeineMg", 0.0),
                            timestampMs = obj.optLong("timestampMs", nowMillis)
                        )
                    )
                }
            }

            HydrationDailySnapshot(
                waterIntakeMl = root.optInt("waterIntakeMl", 0).coerceAtLeast(0),
                waterHistory = history,
                caffeineLogs = logs
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveTodaySnapshot(
        snapshot: HydrationDailySnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val root = JSONObject().apply {
            put("dateKey", formatDayKey(nowMillis))
            put("waterIntakeMl", snapshot.waterIntakeMl)
            put("waterHistory", JSONArray(snapshot.waterHistory))

            val logsArr = JSONArray()
            snapshot.caffeineLogs.forEach { log ->
                logsArr.put(
                    JSONObject().apply {
                        put("id", log.id)
                        put("name", log.name)
                        put("caffeineMg", log.caffeineMg)
                        put("timestampMs", log.timestampMs)
                    }
                )
            }
            put("caffeineLogs", logsArr)
        }
        prefs.edit().putString(KEY_DAILY_SNAPSHOT_JSON, root.toString()).apply()
    }

    private fun formatDayKey(millis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    companion object {
        const val PREFS_NAME = "labcalc_wellness"
        const val KEY_REMINDER_SETTINGS_JSON = "caffeine_hydration_reminders_json"
        const val KEY_DAILY_SNAPSHOT_JSON = "caffeine_hydration_daily_log_json"
    }
}
