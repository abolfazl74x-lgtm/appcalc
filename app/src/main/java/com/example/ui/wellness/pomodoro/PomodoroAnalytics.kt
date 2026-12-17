package com.example.ui.wellness.pomodoro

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
import kotlin.math.roundToInt

enum class FocusQualityRating(val value: Int, val shortLabel: String, val fullLabel: String) {
    DISTRACTED(1, "Distracted", "Distracted"),
    STEADY(2, "Steady", "Steady"),
    DEEP_FOCUS(3, "Deep", "Deep Focus");

    companion object {
        fun fromValue(value: Int?): FocusQualityRating? =
            entries.firstOrNull { it.value == value }
    }
}

enum class FocusChartPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly")
}

data class FocusSessionRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val durationMinutes: Int,
    val completed: Boolean,
    val focusRating: Int? = null
)

data class FocusChartBar(
    val label: String,
    val minutes: Int,
    val isHighlighted: Boolean = false
)

data class FocusEvaluationSummary(
    val focusScore: Int = 0,
    val evaluationLabel: String = "Ready",
    val todayMinutes: Int = 0,
    val weeklyTotalMinutes: Int = 0,
    val currentStreakDays: Int = 0,
    val dailyGoalMinutes: Int = 100,
    val dailyBlockGoalMinutes: Int = 25,
    val weeklyAverageMinutes: Float = 0f,
    val dailyBars: List<FocusChartBar> = emptyList(),
    val weeklyBars: List<FocusChartBar> = emptyList(),
    val todayCompletedCount: Int = 0
)

/**
 * Local JSON persistence for Pomodoro focus sessions inside `labcalc_wellness` SharedPreferences
 * (automatically included in Settings Backup & Restore).
 */
class PomodoroSessionStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSessions(): List<FocusSessionRecord> {
        val raw = prefs.getString(KEY_FOCUS_SESSIONS_JSON, null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                    val timestamp = obj.optLong("timestamp", 0L)
                    val durationMinutes = obj.optInt("durationMinutes", 0)
                    val completed = obj.optBoolean("completed", false)
                    val rating = if (obj.isNull("focusRating")) {
                        null
                    } else {
                        obj.optInt("focusRating").takeIf { it in 1..3 }
                    }
                    if (timestamp > 0L && durationMinutes > 0) {
                        add(
                            FocusSessionRecord(
                                id = id,
                                timestamp = timestamp,
                                durationMinutes = durationMinutes,
                                completed = completed,
                                focusRating = rating
                            )
                        )
                    }
                }
            }.sortedBy { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSessions(sessions: List<FocusSessionRecord>) {
        val arr = JSONArray()
        sessions.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("timestamp", s.timestamp)
                    put("durationMinutes", s.durationMinutes)
                    put("completed", s.completed)
                    if (s.focusRating != null) {
                        put("focusRating", s.focusRating)
                    } else {
                        put("focusRating", JSONObject.NULL)
                    }
                }
            )
        }
        prefs.edit().putString(KEY_FOCUS_SESSIONS_JSON, arr.toString()).apply()
    }

    companion object {
        const val PREFS_NAME = "labcalc_wellness"
        const val KEY_FOCUS_SESSIONS_JSON = "pomodoro_focus_sessions_json"
    }
}

/**
 * Pure deterministic analytics calculator for daily/weekly focus charts, streaks, and Focus Score.
 */
object PomodoroAnalyticsEngine {

    private val DAILY_BLOCK_LABELS = listOf("6a", "9a", "12p", "3p", "6p", "9p")
    private const val DAILY_GOAL_MINUTES = 100
    private const val DAILY_BLOCK_GOAL_MINUTES = 25

    fun computeSummary(
        sessions: List<FocusSessionRecord>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US
    ): FocusEvaluationSummary {
        val validSessions = sessions.filter { it.durationMinutes > 0 && it.timestamp > 0L }
        val todayStart = dayStartMillis(nowMillis, timeZone)

        // Group sessions by start-of-day millis
        val sessionsByDay = validSessions.groupBy { dayStartMillis(it.timestamp, timeZone) }
        val todaySessions = sessionsByDay[todayStart].orEmpty()

        val todayMinutes = todaySessions.sumOf { it.durationMinutes }
        val todayCompletedCount = todaySessions.count { it.completed }

        // Daily 6-block buckets (00-08 -> 6a, 09-11 -> 9a, 12-14 -> 12p, 15-17 -> 3p, 18-20 -> 6p, 21-23 -> 9p)
        val blockTotals = IntArray(DAILY_BLOCK_LABELS.size)
        val cal = Calendar.getInstance(timeZone)
        todaySessions.forEach { session ->
            cal.timeInMillis = session.timestamp
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val bucketIndex = when {
                hour < 9 -> 0
                hour < 12 -> 1
                hour < 15 -> 2
                hour < 18 -> 3
                hour < 21 -> 4
                else -> 5
            }
            blockTotals[bucketIndex] += session.durationMinutes
        }
        val currentHour = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        val currentBucketIndex = when {
            currentHour < 9 -> 0
            currentHour < 12 -> 1
            currentHour < 15 -> 2
            currentHour < 18 -> 3
            currentHour < 21 -> 4
            else -> 5
        }
        val dailyBars = DAILY_BLOCK_LABELS.mapIndexed { idx, label ->
            FocusChartBar(
                label = label,
                minutes = blockTotals[idx],
                isHighlighted = idx == currentBucketIndex && blockTotals[idx] > 0
            )
        }

        // Last 7 days ending today
        val dayFormat = SimpleDateFormat("EEE", locale).apply { this.timeZone = timeZone }
        val weeklyBars = (-6..0).map { offset ->
            val dayCal = Calendar.getInstance(timeZone).apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dayKey = dayStartMillis(dayCal.timeInMillis, timeZone)
            val mins = sessionsByDay[dayKey].orEmpty().sumOf { it.durationMinutes }
            FocusChartBar(
                label = dayFormat.format(Date(dayKey)),
                minutes = mins,
                isHighlighted = offset == 0
            )
        }
        val weeklyTotalMinutes = weeklyBars.sumOf { it.minutes }
        val weeklyAverageMinutes = weeklyTotalMinutes / 7f

        // Streak calculation (consecutive days with >= 1 logged session ending today or yesterday)
        val streakDays = computeStreakDays(sessionsByDay, todayStart, timeZone)

        // Focus Score (0..100) from daily target progress (45), completion rate (30), and quality rating (25)
        val (score, evalLabel) = computeFocusScore(
            todaySessions = todaySessions,
            todayMinutes = todayMinutes
        )

        return FocusEvaluationSummary(
            focusScore = score,
            evaluationLabel = evalLabel,
            todayMinutes = todayMinutes,
            weeklyTotalMinutes = weeklyTotalMinutes,
            currentStreakDays = streakDays,
            dailyGoalMinutes = DAILY_GOAL_MINUTES,
            dailyBlockGoalMinutes = DAILY_BLOCK_GOAL_MINUTES,
            weeklyAverageMinutes = weeklyAverageMinutes,
            dailyBars = dailyBars,
            weeklyBars = weeklyBars,
            todayCompletedCount = todayCompletedCount
        )
    }

    private fun computeStreakDays(
        sessionsByDay: Map<Long, List<FocusSessionRecord>>,
        todayStart: Long,
        timeZone: TimeZone
    ): Int {
        val cursor = Calendar.getInstance(timeZone).apply { timeInMillis = todayStart }
        val todayActive = sessionsByDay[todayStart]?.any { it.durationMinutes > 0 } == true
        if (!todayActive) {
            cursor.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayKey = dayStartMillis(cursor.timeInMillis, timeZone)
            val yesterdayActive = sessionsByDay[yesterdayKey]?.any { it.durationMinutes > 0 } == true
            if (!yesterdayActive) return 0
        }

        var streak = 0
        while (true) {
            val key = dayStartMillis(cursor.timeInMillis, timeZone)
            val hasMinutes = sessionsByDay[key]?.any { it.durationMinutes > 0 } == true
            if (!hasMinutes) break
            streak++
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    private fun computeFocusScore(
        todaySessions: List<FocusSessionRecord>,
        todayMinutes: Int
    ): Pair<Int, String> {
        if (todaySessions.isEmpty()) return 0 to "Ready"

        val targetPts = (todayMinutes.toFloat() / DAILY_GOAL_MINUTES.toFloat()).coerceIn(0f, 1f) * 45f
        val completedCount = todaySessions.count { it.completed }
        val completionPts = (completedCount.toFloat() / todaySessions.size.toFloat()) * 30f

        val rated = todaySessions.mapNotNull { it.focusRating?.takeIf { r -> r in 1..3 } }
        val avgQualityNorm = if (rated.isNotEmpty()) {
            rated.average().toFloat() / 3f
        } else {
            2f / 3f
        }
        val qualityPts = avgQualityNorm * 25f

        val score = (targetPts + completionPts + qualityPts).roundToInt().coerceIn(0, 100)
        val label = when {
            score >= 85 -> "Peak Focus"
            score >= 65 -> "Strong"
            score >= 40 -> "Building"
            else -> "Warming Up"
        }
        return score to label
    }

    internal fun dayStartMillis(timestampMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = timestampMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
