package com.example.ui.wellness.tracker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

data class CaffeineLogEntry(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val caffeineMg: Double,
    val timestampMs: Long = System.currentTimeMillis()
)

data class CaffeinePreset(
    val id: String,
    val name: String,
    val caffeineMg: Double,
    val description: String
)

val CAFFEINE_PRESETS = listOf(
    CaffeinePreset("espresso", "Espresso Shot", 65.0, "Single 30 mL shot"),
    CaffeinePreset("drip", "Drip / Filter Coffee", 120.0, "Standard 250 mL mug"),
    CaffeinePreset("coldbrew", "Cold Brew / V60", 180.0, "Concentrated 350 mL brew"),
    CaffeinePreset("blacktea", "Black Tea / Earl Grey", 50.0, "Steeped 250 mL cup"),
    CaffeinePreset("greentea", "Green Tea / Matcha", 35.0, "Steeped 200 mL cup"),
    CaffeinePreset("energy", "Energy Drink", 160.0, "Standard 250-350 mL can")
)

data class CaffeineHydrationUiState(
    // Hydration
    val waterIntakeMl: Int = 750,
    val waterGoalMl: Int = 2500,
    val waterHistory: List<Int> = listOf(250, 500),

    // Caffeine
    val caffeineLogs: List<CaffeineLogEntry> = listOf(
        CaffeineLogEntry(
            id = 1L,
            name = "Morning Drip Coffee",
            caffeineMg = 120.0,
            timestampMs = System.currentTimeMillis() - (4 * 3600 * 1000L) // 4 hours ago
        )
    ),
    val totalCaffeineConsumedTodayMg: Double = 120.0,
    val activeSystemicCaffeineMg: Double = 68.9,
    val sleepReadinessHoursRemaining: Double = 0.0,
    val fdaSafetyLimitMg: Double = 400.0,

    // Lab Reminders & Alerts
    val reminderSettings: WellnessReminderSettings = WellnessReminderSettings(),
    val cutoffHour: Int = 18,
    val cutoffMinute: Int = 0,
    val isInCaffeineCutoffWindow: Boolean = false
)

class CaffeineHydrationViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = WellnessReminderStorage(appContext)

    private val _uiState = MutableStateFlow(CaffeineHydrationUiState())
    val uiState: StateFlow<CaffeineHydrationUiState> = _uiState.asStateFlow()

    init {
        WellnessReminderScheduler.ensureNotificationChannel(appContext)
        val savedSettings = storage.loadReminderSettings()
        val savedSnapshot = storage.loadTodaySnapshot()

        _uiState.update { current ->
            val withSnapshot = if (savedSnapshot != null) {
                current.copy(
                    waterIntakeMl = savedSnapshot.waterIntakeMl,
                    waterHistory = savedSnapshot.waterHistory,
                    caffeineLogs = savedSnapshot.caffeineLogs
                )
            } else {
                current
            }
            withSnapshot.copy(reminderSettings = savedSettings)
        }
        recalculateCaffeineMetrics()
        refreshCutoffWindowState()
        WellnessReminderScheduler.syncAllSchedules(appContext, savedSettings)
    }

    // =========================================================================
    // Hydration Actions
    // =========================================================================

    fun addWater(amountMl: Int) {
        if (amountMl <= 0) return
        _uiState.update { current ->
            val nextIntake = current.waterIntakeMl + amountMl
            val nextHistory = current.waterHistory + amountMl
            current.copy(waterIntakeMl = nextIntake, waterHistory = nextHistory)
        }
        persistTodaySnapshot()
    }

    fun undoLastWater() {
        _uiState.update { current ->
            if (current.waterHistory.isNotEmpty()) {
                val last = current.waterHistory.last()
                val nextHistory = current.waterHistory.dropLast(1)
                val nextIntake = max(0, current.waterIntakeMl - last)
                current.copy(waterIntakeMl = nextIntake, waterHistory = nextHistory)
            } else {
                current
            }
        }
        persistTodaySnapshot()
    }

    fun setWaterGoal(goalMl: Int) {
        _uiState.update { it.copy(waterGoalMl = goalMl.coerceAtLeast(500)) }
    }

    fun resetWater() {
        _uiState.update { it.copy(waterIntakeMl = 0, waterHistory = emptyList()) }
        persistTodaySnapshot()
    }

    // =========================================================================
    // Caffeine Actions
    // =========================================================================

    fun logCaffeinePreset(preset: CaffeinePreset) {
        logCustomCaffeine(preset.name, preset.caffeineMg)
    }

    fun logCustomCaffeine(name: String, mg: Double) {
        val entry = CaffeineLogEntry(
            id = System.currentTimeMillis(),
            name = name,
            caffeineMg = mg,
            timestampMs = System.currentTimeMillis()
        )
        _uiState.update { current ->
            current.copy(caffeineLogs = current.caffeineLogs + entry)
        }
        recalculateCaffeineMetrics()
        persistTodaySnapshot()
    }

    fun undoLastCaffeine() {
        _uiState.update { current ->
            if (current.caffeineLogs.isNotEmpty()) {
                current.copy(caffeineLogs = current.caffeineLogs.dropLast(1))
            } else {
                current
            }
        }
        recalculateCaffeineMetrics()
        persistTodaySnapshot()
    }

    fun removeCaffeineEntry(id: Long) {
        _uiState.update { current ->
            current.copy(caffeineLogs = current.caffeineLogs.filter { it.id != id })
        }
        recalculateCaffeineMetrics()
        persistTodaySnapshot()
    }

    fun resetCaffeine() {
        _uiState.update { current ->
            current.copy(caffeineLogs = emptyList())
        }
        recalculateCaffeineMetrics()
        persistTodaySnapshot()
    }

    private fun recalculateCaffeineMetrics() {
        val now = System.currentTimeMillis()
        val halfLifeHours = 5.0

        val logs = _uiState.value.caffeineLogs
        val totalToday = logs.sumOf { it.caffeineMg }

        var activeMg = 0.0
        for (log in logs) {
            val deltaHours = max(0.0, (now - log.timestampMs) / (1000.0 * 3600.0))
            // C(t) = C0 * 0.5^(t / half_life)
            val decay = 0.5.pow(deltaHours / halfLifeHours)
            activeMg += log.caffeineMg * decay
        }

        // Sleep readiness: Safe restorative sleep threshold is approx < 25 mg in bloodstream
        val sleepHours = if (activeMg > 25.0) {
            (halfLifeHours * ln(activeMg / 25.0) / ln(2.0)).coerceAtLeast(0.0)
        } else {
            0.0
        }

        _uiState.update { current ->
            current.copy(
                totalCaffeineConsumedTodayMg = totalToday,
                activeSystemicCaffeineMg = activeMg,
                sleepReadinessHoursRemaining = sleepHours
            )
        }
    }

    private fun persistTodaySnapshot() {
        val state = _uiState.value
        storage.saveTodaySnapshot(
            HydrationDailySnapshot(
                waterIntakeMl = state.waterIntakeMl,
                waterHistory = state.waterHistory,
                caffeineLogs = state.caffeineLogs
            )
        )
    }

    // =========================================================================
    // Lab Reminders & Alerts Actions
    // =========================================================================

    fun toggleHydrationReminder(enabled: Boolean) {
        updateReminderSettings { it.copy(hydrationEnabled = enabled) }
    }

    fun setHydrationInterval(intervalMinutes: Int) {
        updateReminderSettings { it.copy(hydrationIntervalMinutes = intervalMinutes) }
    }

    fun setActiveStartTime(hour: Int, minute: Int) {
        updateReminderSettings {
            it.copy(
                activeStartHour = hour.coerceIn(0, 23),
                activeStartMinute = minute.coerceIn(0, 59)
            )
        }
    }

    fun setActiveEndTime(hour: Int, minute: Int) {
        updateReminderSettings {
            it.copy(
                activeEndHour = hour.coerceIn(0, 23),
                activeEndMinute = minute.coerceIn(0, 59)
            )
        }
    }

    fun addCustomReminder(
        type: WellnessReminderType,
        hour: Int,
        minute: Int,
        note: String,
        repeatDaily: Boolean
    ) {
        val reminder = CustomWellnessReminder(
            id = UUID.randomUUID().toString(),
            type = type,
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            note = note.trim(),
            repeatDaily = repeatDaily,
            isEnabled = true
        )
        updateReminderSettings { settings ->
            settings.copy(customReminders = settings.customReminders + reminder)
        }
    }

    fun toggleCustomReminder(reminderId: String, enabled: Boolean) {
        updateReminderSettings { settings ->
            settings.copy(
                customReminders = settings.customReminders.map { r ->
                    if (r.id == reminderId) r.copy(isEnabled = enabled) else r
                }
            )
        }
    }

    fun deleteCustomReminder(reminderId: String) {
        WellnessReminderScheduler.cancelCustomReminder(appContext, reminderId)
        updateReminderSettings { settings ->
            settings.copy(
                customReminders = settings.customReminders.filterNot { it.id == reminderId }
            )
        }
    }

    fun toggleCaffeineCutoffAlert(enabled: Boolean) {
        updateReminderSettings { it.copy(caffeineCutoffEnabled = enabled) }
    }

    fun setBedtime(hour: Int, minute: Int) {
        updateReminderSettings {
            it.copy(
                bedtimeHour = hour.coerceIn(0, 23),
                bedtimeMinute = minute.coerceIn(0, 59)
            )
        }
    }

    private fun updateReminderSettings(
        transform: (WellnessReminderSettings) -> WellnessReminderSettings
    ) {
        val updated = transform(_uiState.value.reminderSettings)
        storage.saveReminderSettings(updated)
        val (cutoffH, cutoffM) = WellnessReminderCalculator.computeCaffeineCutoffTime(
            bedtimeHour = updated.bedtimeHour,
            bedtimeMinute = updated.bedtimeMinute
        )
        val inCutoff = WellnessReminderCalculator.isInCaffeineCutoffWindow(
            nowMillis = System.currentTimeMillis(),
            bedtimeHour = updated.bedtimeHour,
            bedtimeMinute = updated.bedtimeMinute
        )
        _uiState.update {
            it.copy(
                reminderSettings = updated,
                cutoffHour = cutoffH,
                cutoffMinute = cutoffM,
                isInCaffeineCutoffWindow = inCutoff
            )
        }
        WellnessReminderScheduler.syncAllSchedules(appContext, updated)
    }

    private fun refreshCutoffWindowState() {
        val settings = _uiState.value.reminderSettings
        val (cutoffH, cutoffM) = WellnessReminderCalculator.computeCaffeineCutoffTime(
            bedtimeHour = settings.bedtimeHour,
            bedtimeMinute = settings.bedtimeMinute
        )
        val inCutoff = WellnessReminderCalculator.isInCaffeineCutoffWindow(
            nowMillis = System.currentTimeMillis(),
            bedtimeHour = settings.bedtimeHour,
            bedtimeMinute = settings.bedtimeMinute
        )
        _uiState.update {
            it.copy(
                cutoffHour = cutoffH,
                cutoffMinute = cutoffM,
                isInCaffeineCutoffWindow = inCutoff
            )
        }
    }
}
