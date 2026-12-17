package com.example.ui.wellness.tracker

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WellnessReminderTest {

    private lateinit var app: Application
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(WellnessReminderStorage.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `active window supports daytime and overnight windows`() {
        val noon = utcMillis(2026, Calendar.APRIL, 10, 12, 30)
        val lateNight = utcMillis(2026, Calendar.APRIL, 10, 23, 15)

        assertTrue(WellnessReminderCalculator.isWithinActiveWindow(noon, 9, 0, 18, 0, utc))
        assertFalse(WellnessReminderCalculator.isWithinActiveWindow(lateNight, 9, 0, 18, 0, utc))

        // Overnight lab shift (20:00 -> 06:00)
        assertTrue(WellnessReminderCalculator.isWithinActiveWindow(lateNight, 20, 0, 6, 0, utc))
        assertFalse(WellnessReminderCalculator.isWithinActiveWindow(noon, 20, 0, 6, 0, utc))
    }

    @Test
    fun `hydration trigger stays inside active hours and skips overnight`() {
        // Inside active hours: 10:00 + 60m -> 11:00
        val tenAm = utcMillis(2026, Calendar.APRIL, 10, 10, 0)
        val nextInside = WellnessReminderCalculator.computeNextHydrationTriggerMillis(
            nowMillis = tenAm,
            intervalMinutes = 60,
            startHour = 9,
            startMinute = 0,
            endHour = 18,
            endMinute = 0,
            timeZone = utc
        )
        assertEquals(utcMillis(2026, Calendar.APRIL, 10, 11, 0), nextInside)

        // Near end of active hours: 17:45 + 60m -> 18:45 (outside 09:00-18:00), advances to next day 09:00
        val lateAfternoon = utcMillis(2026, Calendar.APRIL, 10, 17, 45)
        val nextMorning = WellnessReminderCalculator.computeNextHydrationTriggerMillis(
            nowMillis = lateAfternoon,
            intervalMinutes = 60,
            startHour = 9,
            startMinute = 0,
            endHour = 18,
            endMinute = 0,
            timeZone = utc
        )
        assertEquals(utcMillis(2026, Calendar.APRIL, 11, 9, 0), nextMorning)
    }

    @Test
    fun `caffeine cutoff uses 5h half life before bedtime including midnight wrap`() {
        assertEquals(18 to 0, WellnessReminderCalculator.computeCaffeineCutoffTime(23, 0))
        assertEquals(19 to 30, WellnessReminderCalculator.computeCaffeineCutoffTime(0, 30))

        val eveningInside = utcMillis(2026, Calendar.APRIL, 10, 19, 15)
        val afternoonOutside = utcMillis(2026, Calendar.APRIL, 10, 15, 0)
        assertTrue(WellnessReminderCalculator.isInCaffeineCutoffWindow(eveningInside, 23, 0, utc))
        assertFalse(WellnessReminderCalculator.isInCaffeineCutoffWindow(afternoonOutside, 23, 0, utc))
    }

    @Test
    fun `storage round-trips reminder settings and daily snapshot`() {
        val storage = WellnessReminderStorage(app)
        val custom = CustomWellnessReminder(
            id = "rem-1",
            type = WellnessReminderType.COFFEE,
            hour = 14,
            minute = 15,
            note = "Post-lunch espresso",
            repeatDaily = false,
            isEnabled = true
        )
        val settings = WellnessReminderSettings(
            hydrationEnabled = true,
            hydrationIntervalMinutes = 90,
            activeStartHour = 8,
            activeStartMinute = 30,
            activeEndHour = 19,
            activeEndMinute = 0,
            customReminders = listOf(custom),
            caffeineCutoffEnabled = true,
            bedtimeHour = 22,
            bedtimeMinute = 45
        )
        storage.saveReminderSettings(settings)
        val loadedSettings = storage.loadReminderSettings()
        assertEquals(settings, loadedSettings)

        val snapshot = HydrationDailySnapshot(
            waterIntakeMl = 1250,
            waterHistory = listOf(250, 500, 500),
            caffeineLogs = listOf(CaffeineLogEntry(id = 42L, name = "Espresso Shot", caffeineMg = 65.0, timestampMs = 1_700_000_000_000L))
        )
        val fixedNow = utcMillis(2026, Calendar.APRIL, 10, 12, 0)
        storage.saveTodaySnapshot(snapshot, nowMillis = fixedNow)
        val loadedSnapshot = storage.loadTodaySnapshot(nowMillis = fixedNow)
        assertNotNull(loadedSnapshot)
        assertEquals(1250, loadedSnapshot!!.waterIntakeMl)
        assertEquals(listOf(250, 500, 500), loadedSnapshot.waterHistory)
        assertEquals(1, loadedSnapshot.caffeineLogs.size)
        assertEquals("Espresso Shot", loadedSnapshot.caffeineLogs.first().name)
    }

    @Test
    fun `scheduler creates lab wellness notification channel`() {
        WellnessReminderScheduler.ensureNotificationChannel(app)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = nm.getNotificationChannel(WellnessReminderScheduler.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(WellnessReminderScheduler.CHANNEL_NAME, channel.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
    }

    @Test
    fun `viewModel persists reminders, water and caffeine undo across instances`() {
        val vm1 = CaffeineHydrationViewModel(app)
        val initialWater = vm1.uiState.value.waterIntakeMl
        vm1.addWater(250)
        assertEquals(initialWater + 250, vm1.uiState.value.waterIntakeMl)
        vm1.undoLastWater()
        assertEquals(initialWater, vm1.uiState.value.waterIntakeMl)

        vm1.addWater(500)
        val initialCaffeineCount = vm1.uiState.value.caffeineLogs.size
        vm1.logCaffeinePreset(CAFFEINE_PRESETS.first())
        assertEquals(initialCaffeineCount + 1, vm1.uiState.value.caffeineLogs.size)
        vm1.undoLastCaffeine()
        assertEquals(initialCaffeineCount, vm1.uiState.value.caffeineLogs.size)

        vm1.logCaffeinePreset(CAFFEINE_PRESETS.first())
        vm1.toggleHydrationReminder(true)
        vm1.setHydrationInterval(45)
        vm1.addCustomReminder(
            type = WellnessReminderType.WATER,
            hour = 11,
            minute = 30,
            note = "Bench sip",
            repeatDaily = true
        )
        vm1.toggleCaffeineCutoffAlert(true)
        vm1.setBedtime(22, 30)

        // Recreate ViewModel to verify SharedPreferences persistence
        val vm2 = CaffeineHydrationViewModel(app)
        val state2 = vm2.uiState.value
        assertEquals(initialWater + 500, state2.waterIntakeMl)
        assertEquals(initialCaffeineCount + 1, state2.caffeineLogs.size)
        assertTrue(state2.reminderSettings.hydrationEnabled)
        assertEquals(45, state2.reminderSettings.hydrationIntervalMinutes)
        assertEquals(1, state2.reminderSettings.customReminders.size)
        assertEquals("Bench sip", state2.reminderSettings.customReminders.first().note)
        assertTrue(state2.reminderSettings.caffeineCutoffEnabled)
        assertEquals(17, state2.cutoffHour)
        assertEquals(30, state2.cutoffMinute)

        val reminderId = state2.reminderSettings.customReminders.first().id
        vm2.toggleCustomReminder(reminderId, false)
        assertFalse(vm2.uiState.value.reminderSettings.customReminders.first().isEnabled)
        vm2.deleteCustomReminder(reminderId)
        assertTrue(vm2.uiState.value.reminderSettings.customReminders.isEmpty())
    }
}
