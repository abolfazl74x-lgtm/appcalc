package com.example.ui.wellness.ergonomics

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.wellness.tracker.CaffeineHydrationViewModel
import com.example.ui.wellness.tracker.WellnessReminderScheduler
import com.example.ui.wellness.tracker.WellnessReminderStorage
import com.example.ui.wellness.tracker.WellnessReminderType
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
class StretchCoachReminderTest {

    private lateinit var app: Application
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(StretchReminderStorage.PREFS_NAME, Context.MODE_PRIVATE)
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
    fun `every stretch exercise has explicit animationType and routine labels align`() {
        assertEquals(4, ERGONOMIC_ROUTINES.size)
        val totalExercises = ERGONOMIC_ROUTINES.sumOf { it.exercises.size }
        assertEquals(16, totalExercises)
        ERGONOMIC_ROUTINES.forEach { routine ->
            assertTrue(routine.exercises.isNotEmpty())
            assertNotEquals("Stretch Break", StretchRoutineShortLabel.shortLabelFor(routine.id))
            routine.exercises.forEach { exercise ->
                assertNotNull(exercise.animationType)
            }
        }
        assertEquals("Rotate All", StretchRoutineShortLabel.shortLabelFor(null))
    }

    @Test
    fun `periodic stretch trigger respects active lab hours and rotates routines`() {
        val tenAm = utcMillis(2026, Calendar.MAY, 4, 10, 0)
        val nextInside = StretchReminderCalculator.computeNextPeriodicTriggerMillis(
            nowMillis = tenAm,
            intervalMinutes = 45,
            startHour = 9,
            startMinute = 0,
            endHour = 18,
            endMinute = 0,
            timeZone = utc
        )
        assertEquals(utcMillis(2026, Calendar.MAY, 4, 10, 45), nextInside)

        val evening = utcMillis(2026, Calendar.MAY, 4, 17, 50)
        val nextMorning = StretchReminderCalculator.computeNextPeriodicTriggerMillis(
            nowMillis = evening,
            intervalMinutes = 60,
            startHour = 9,
            startMinute = 0,
            endHour = 18,
            endMinute = 0,
            timeZone = utc
        )
        assertEquals(utcMillis(2026, Calendar.MAY, 5, 9, 0), nextMorning)

        assertEquals("pipette_relief", StretchReminderCalculator.resolveRoutineForNotification(null, 0).id)
        assertEquals("microscope_reset", StretchReminderCalculator.resolveRoutineForNotification(null, 1).id)
        assertEquals("hood_lumbar", StretchReminderCalculator.resolveRoutineForNotification("hood_lumbar", 0).id)
    }

    @Test
    fun `stretch storage round-trips settings without disturbing caffeine hydration storage`() {
        val caffeineVm = CaffeineHydrationViewModel(app)
        caffeineVm.addCustomReminder(
            type = WellnessReminderType.COFFEE,
            hour = 9,
            minute = 15,
            note = "Morning pour-over",
            repeatDaily = true
        )

        val storage = StretchReminderStorage(app)
        val custom = CustomStretchReminder(
            id = "stretch-1",
            routineId = "microscope_reset",
            hour = 14,
            minute = 30,
            note = "Mid-bench neck release",
            repeatDaily = false,
            isEnabled = true
        )
        val settings = StretchReminderSettings(
            periodicEnabled = true,
            intervalMinutes = 90,
            activeStartHour = 8,
            activeStartMinute = 30,
            activeEndHour = 17,
            activeEndMinute = 30,
            preferredRoutineId = "pipette_relief",
            customReminders = listOf(custom)
        )
        storage.saveReminderSettings(settings)

        assertEquals(settings, storage.loadReminderSettings())

        // Verify Caffeine & Hydration reminders remain intact
        val wellnessStorage = WellnessReminderStorage(app)
        val wellnessSettings = wellnessStorage.loadReminderSettings()
        assertEquals(1, wellnessSettings.customReminders.size)
        assertEquals("Morning pour-over", wellnessSettings.customReminders.first().note)
    }

    @Test
    fun `scheduler keeps request codes disjoint and ensures notification channel`() {
        StretchReminderScheduler.ensureNotificationChannel(app)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = nm.getNotificationChannel(WellnessReminderScheduler.CHANNEL_ID)
        assertNotNull(channel)

        val reqCode = StretchReminderScheduler.customRequestCode("abc-123")
        assertTrue("Stretch request codes must stay in 96_000..100_095", reqCode in 96_000..100_095)
    }

    @Test
    fun `viewModel navigation, reset, and reminder persistence work across instances`() {
        val vm1 = ErgonomicsCoachViewModel(app)
        vm1.nextExercise()
        assertEquals(1, vm1.uiState.value.currentExerciseIndex)
        vm1.resetRoutine()
        assertEquals(0, vm1.uiState.value.currentExerciseIndex)

        vm1.togglePeriodicStretchAlert(true)
        vm1.setStretchInterval(45)
        vm1.setPeriodicRoutinePreference("hood_lumbar")
        vm1.addCustomReminder(
            routineId = "fumehood_standing",
            hour = 15,
            minute = 0,
            note = "Fume hood calf stretch",
            repeatDaily = true
        )

        val vm2 = ErgonomicsCoachViewModel(app)
        val state2 = vm2.uiState.value
        assertTrue(state2.reminderSettings.periodicEnabled)
        assertEquals(45, state2.reminderSettings.intervalMinutes)
        assertEquals("hood_lumbar", state2.reminderSettings.preferredRoutineId)
        assertEquals(1, state2.reminderSettings.customReminders.size)
        assertEquals("Fume hood calf stretch", state2.reminderSettings.customReminders.first().note)

        val id = state2.reminderSettings.customReminders.first().id
        vm2.toggleCustomReminder(id, false)
        assertFalse(vm2.uiState.value.reminderSettings.customReminders.first().isEnabled)
        vm2.deleteCustomReminder(id)
        assertTrue(vm2.uiState.value.reminderSettings.customReminders.isEmpty())
    }
}
