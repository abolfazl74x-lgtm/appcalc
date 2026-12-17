package com.example.ui.wellness.pomodoro

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class PomodoroAnalyticsTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun epochUtc(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance(utc).apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun analyticsEngine_emptySessions_returnsCleanZeroSummaryAndAllBuckets() {
        val now = epochUtc(2026, Calendar.DECEMBER, 16, 14, 0)
        val summary = PomodoroAnalyticsEngine.computeSummary(
            sessions = emptyList(),
            nowMillis = now,
            timeZone = utc
        )

        assertEquals(0, summary.focusScore)
        assertEquals("Ready", summary.evaluationLabel)
        assertEquals(0, summary.todayMinutes)
        assertEquals(0, summary.weeklyTotalMinutes)
        assertEquals(0, summary.currentStreakDays)
        assertEquals(6, summary.dailyBars.size)
        assertEquals(listOf("6a", "9a", "12p", "3p", "6p", "9p"), summary.dailyBars.map { it.label })
        assertEquals(7, summary.weeklyBars.size)
        assertTrue(summary.weeklyBars.last().isHighlighted)
        assertTrue(summary.dailyBars.all { it.minutes == 0 })
        assertTrue(summary.weeklyBars.all { it.minutes == 0 })
    }

    @Test
    fun analyticsEngine_dailyBucketsWeeklyTotalsStreakAndScoreComputeAccurately() {
        val now = epochUtc(2026, Calendar.DECEMBER, 16, 15, 30)
        val sessions = listOf(
            // 2 days ago (Dec 14)
            FocusSessionRecord(id = "s1", timestamp = epochUtc(2026, Calendar.DECEMBER, 14, 10, 0), durationMinutes = 25, completed = true, focusRating = 3),
            // Yesterday (Dec 15)
            FocusSessionRecord(id = "s2", timestamp = epochUtc(2026, Calendar.DECEMBER, 15, 14, 0), durationMinutes = 50, completed = true, focusRating = 2),
            // Today (Dec 16): morning block (6a = <9), midday block (12p = 12..14), afternoon block (3p = 15..17)
            FocusSessionRecord(id = "s3", timestamp = epochUtc(2026, Calendar.DECEMBER, 16, 8, 15), durationMinutes = 25, completed = true, focusRating = 3),
            FocusSessionRecord(id = "s4", timestamp = epochUtc(2026, Calendar.DECEMBER, 16, 13, 0), durationMinutes = 30, completed = true, focusRating = 3),
            FocusSessionRecord(id = "s5", timestamp = epochUtc(2026, Calendar.DECEMBER, 16, 15, 10), durationMinutes = 10, completed = false, focusRating = null)
        )

        val summary = PomodoroAnalyticsEngine.computeSummary(
            sessions = sessions,
            nowMillis = now,
            timeZone = utc
        )

        assertEquals(65, summary.todayMinutes)
        assertEquals(140, summary.weeklyTotalMinutes)
        assertEquals(20f, summary.weeklyAverageMinutes, 0.01f)
        assertEquals(3, summary.currentStreakDays)
        assertEquals(2, summary.todayCompletedCount)

        // Daily block totals: 6a=25, 9a=0, 12p=30, 3p=10, 6p=0, 9p=0
        assertEquals(25, summary.dailyBars[0].minutes)
        assertEquals(0, summary.dailyBars[1].minutes)
        assertEquals(30, summary.dailyBars[2].minutes)
        assertEquals(10, summary.dailyBars[3].minutes)
        assertTrue(summary.dailyBars[3].isHighlighted)

        // Weekly bars sum matches weeklyTotalMinutes and last bar is today (65m)
        assertEquals(140, summary.weeklyBars.sumOf { it.minutes })
        assertEquals(65, summary.weeklyBars.last().minutes)
        assertTrue(summary.weeklyBars.last().isHighlighted)

        // Focus Score should be high (>= 70: 65/100*45=29.25, 2/3*30=20, 3/3*25=25 -> 74)
        assertEquals(74, summary.focusScore)
        assertEquals("Strong", summary.evaluationLabel)
    }

    @Test
    fun sessionStorage_persistsAndReloadsSessionsWithOptionalRatings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(PomodoroSessionStorage.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()

        val storage = PomodoroSessionStorage(context)
        val initial = listOf(
            FocusSessionRecord(id = "a1", timestamp = 1_700_000_000_000L, durationMinutes = 25, completed = true, focusRating = 3),
            FocusSessionRecord(id = "a2", timestamp = 1_700_000_900_000L, durationMinutes = 12, completed = false, focusRating = null)
        )

        storage.saveSessions(initial)
        val reloaded = storage.loadSessions()

        assertEquals(2, reloaded.size)
        assertEquals("a1", reloaded[0].id)
        assertEquals(25, reloaded[0].durationMinutes)
        assertEquals(true, reloaded[0].completed)
        assertEquals(3, reloaded[0].focusRating)

        assertEquals("a2", reloaded[1].id)
        assertEquals(12, reloaded[1].durationMinutes)
        assertEquals(false, reloaded[1].completed)
        assertEquals(null, reloaded[1].focusRating)
    }
}
