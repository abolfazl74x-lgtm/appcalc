package com.example.ui.wellness.pomodoro

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class PomodoroMode(val title: String, val defaultMinutes: Int) {
    FOCUS("Focus Session", 25),
    SHORT_BREAK("Short Break", 5),
    LONG_BREAK("Long Break", 15)
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

data class IncubationPreset(
    val id: String,
    val name: String,
    val durationMinutes: Int,
    val description: String
)

val INCUBATION_PRESETS = listOf(
    IncubationPreset("western_pri", "Primary Antibody (Western)", 120, "4°C overnight or 2h at RT"),
    IncubationPreset("western_sec", "Secondary Antibody (Western)", 60, "1h at room temperature"),
    IncubationPreset("membrane_block", "Membrane Blocking (BSA/Milk)", 60, "5% BSA or non-fat milk in TBST"),
    IncubationPreset("agarose_gel", "Agarose Gel Electrophoresis", 35, "100V in 1X TAE buffer"),
    IncubationPreset("pcr_run", "PCR Thermal Cycler Protocol", 90, "Standard 30-cycle amplification"),
    IncubationPreset("digest_react", "Restriction Enzyme Digest", 60, "37°C water bath or heating block"),
    IncubationPreset("ligation", "T4 DNA Ligation", 15, "Rapid ligation at room temp"),
    IncubationPreset("trypsin", "Cell Detachment (Trypsin-EDTA)", 4, "37°C incubator observation"),
    IncubationPreset("centrifuge", "Benchtop Centrifuge Spin", 10, "High-speed pellet separation")
)

data class PomodoroUiState(
    val currentMode: PomodoroMode = PomodoroMode.FOCUS,
    val timerStatus: TimerStatus = TimerStatus.IDLE,
    val totalSecondsRemaining: Int = 25 * 60,
    val initialTotalSeconds: Int = 25 * 60,
    val completedSessions: Int = 0,

    // Linked Incubation Timer
    val incubationEnabled: Boolean = false,
    val selectedIncubationName: String = "Primary Antibody (Western)",
    val incubationSecondsRemaining: Int = 120 * 60,
    val initialIncubationSeconds: Int = 120 * 60,
    val incubationStatus: TimerStatus = TimerStatus.IDLE,
    val incubationAlertMessage: String? = null,

    // Focus Evaluation & Session Analytics
    val selectedChartPeriod: FocusChartPeriod = FocusChartPeriod.DAILY,
    val pendingQualitySessionId: String? = null,
    val pendingQualityDurationMinutes: Int = 0,
    val analyticsSummary: FocusEvaluationSummary = PomodoroAnalyticsEngine.computeSummary(emptyList())
)

class LabPomodoroViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = PomodoroSessionStorage(application)
    private var sessionRecords: MutableList<FocusSessionRecord> = mutableListOf()
    private var focusElapsedSecondsThisSprint: Int = 0

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    private var pomodoroJob: Job? = null
    private var incubationJob: Job? = null

    init {
        sessionRecords = storage.loadSessions().toMutableList()
        refreshAnalyticsState()
    }

    fun selectMode(mode: PomodoroMode) {
        recordPartialFocusSessionIfEligible()
        pausePomodoro()
        focusElapsedSecondsThisSprint = 0
        val seconds = mode.defaultMinutes * 60
        _uiState.update {
            it.copy(
                currentMode = mode,
                timerStatus = TimerStatus.IDLE,
                totalSecondsRemaining = seconds,
                initialTotalSeconds = seconds
            )
        }
    }

    fun startPomodoro() {
        if (_uiState.value.totalSecondsRemaining <= 0) {
            val seconds = _uiState.value.currentMode.defaultMinutes * 60
            _uiState.update { it.copy(totalSecondsRemaining = seconds, initialTotalSeconds = seconds) }
        }
        _uiState.update { it.copy(timerStatus = TimerStatus.RUNNING) }
        pomodoroJob?.cancel()
        pomodoroJob = viewModelScope.launch {
            while (_uiState.value.totalSecondsRemaining > 0 && _uiState.value.timerStatus == TimerStatus.RUNNING) {
                delay(1000L)
                var completedSessionToSave: FocusSessionRecord? = null

                _uiState.update { state ->
                    if (state.currentMode == PomodoroMode.FOCUS) {
                        focusElapsedSecondsThisSprint += 1
                    }
                    val next = state.totalSecondsRemaining - 1
                    if (next <= 0) {
                        val isFocus = state.currentMode == PomodoroMode.FOCUS
                        val newCompleted = if (isFocus) state.completedSessions + 1 else state.completedSessions
                        val nextMode = if (isFocus) {
                            if ((newCompleted % 4) == 0) PomodoroMode.LONG_BREAK else PomodoroMode.SHORT_BREAK
                        } else {
                            PomodoroMode.FOCUS
                        }
                        if (isFocus) {
                            val loggedMinutes = ((focusElapsedSecondsThisSprint + 30) / 60).coerceAtLeast(1)
                            completedSessionToSave = FocusSessionRecord(
                                id = UUID.randomUUID().toString(),
                                timestamp = System.currentTimeMillis(),
                                durationMinutes = loggedMinutes,
                                completed = true,
                                focusRating = null
                            )
                            focusElapsedSecondsThisSprint = 0
                        }
                        val nextSeconds = nextMode.defaultMinutes * 60
                        state.copy(
                            currentMode = nextMode,
                            timerStatus = TimerStatus.COMPLETED,
                            totalSecondsRemaining = nextSeconds,
                            initialTotalSeconds = nextSeconds,
                            completedSessions = newCompleted
                        )
                    } else {
                        state.copy(totalSecondsRemaining = next)
                    }
                }

                completedSessionToSave?.let { record ->
                    persistNewSession(record, showQualityPrompt = true)
                }
            }
        }
    }

    fun pausePomodoro() {
        pomodoroJob?.cancel()
        _uiState.update { it.copy(timerStatus = TimerStatus.PAUSED) }
    }

    fun resetPomodoro() {
        recordPartialFocusSessionIfEligible()
        pomodoroJob?.cancel()
        focusElapsedSecondsThisSprint = 0
        val seconds = _uiState.value.currentMode.defaultMinutes * 60
        _uiState.update {
            it.copy(
                timerStatus = TimerStatus.IDLE,
                totalSecondsRemaining = seconds,
                initialTotalSeconds = seconds
            )
        }
    }

    fun addFiveMinutes() {
        _uiState.update {
            val updated = it.totalSecondsRemaining + 300
            val updatedInitial = maxOf(it.initialTotalSeconds, updated)
            it.copy(totalSecondsRemaining = updated, initialTotalSeconds = updatedInitial)
        }
    }

    fun skipSession() {
        recordPartialFocusSessionIfEligible()
        pomodoroJob?.cancel()
        focusElapsedSecondsThisSprint = 0
        val nextMode = if (_uiState.value.currentMode == PomodoroMode.FOCUS) {
            PomodoroMode.SHORT_BREAK
        } else {
            PomodoroMode.FOCUS
        }
        val seconds = nextMode.defaultMinutes * 60
        _uiState.update {
            it.copy(
                currentMode = nextMode,
                timerStatus = TimerStatus.IDLE,
                totalSecondsRemaining = seconds,
                initialTotalSeconds = seconds
            )
        }
    }

    fun selectChartPeriod(period: FocusChartPeriod) {
        _uiState.update { it.copy(selectedChartPeriod = period) }
    }

    fun submitFocusQuality(rating: FocusQualityRating) {
        val targetId = _uiState.value.pendingQualitySessionId ?: return
        val idx = sessionRecords.indexOfLast { it.id == targetId }
        if (idx >= 0) {
            sessionRecords[idx] = sessionRecords[idx].copy(focusRating = rating.value)
            storage.saveSessions(sessionRecords)
        }
        _uiState.update {
            it.copy(
                pendingQualitySessionId = null,
                pendingQualityDurationMinutes = 0
            )
        }
        refreshAnalyticsState()
    }

    fun dismissFocusQualityPrompt() {
        _uiState.update {
            it.copy(
                pendingQualitySessionId = null,
                pendingQualityDurationMinutes = 0
            )
        }
    }

    /**
     * Logs a partial focus session if the user spent at least 60 seconds in focus mode
     * before resetting, skipping, or switching modes.
     */
    private fun recordPartialFocusSessionIfEligible() {
        val state = _uiState.value
        if (state.currentMode == PomodoroMode.FOCUS && focusElapsedSecondsThisSprint >= 60) {
            val mins = (focusElapsedSecondsThisSprint / 60).coerceAtLeast(1)
            val record = FocusSessionRecord(
                id = UUID.randomUUID().toString(),
                timestamp = System.currentTimeMillis(),
                durationMinutes = mins,
                completed = false,
                focusRating = null
            )
            focusElapsedSecondsThisSprint = 0
            persistNewSession(record, showQualityPrompt = false)
        }
    }

    private fun persistNewSession(record: FocusSessionRecord, showQualityPrompt: Boolean) {
        sessionRecords.add(record)
        storage.saveSessions(sessionRecords)
        val summary = PomodoroAnalyticsEngine.computeSummary(sessionRecords)
        _uiState.update { state ->
            state.copy(
                completedSessions = summary.todayCompletedCount,
                analyticsSummary = summary,
                pendingQualitySessionId = if (showQualityPrompt) record.id else state.pendingQualitySessionId,
                pendingQualityDurationMinutes = if (showQualityPrompt) record.durationMinutes else state.pendingQualityDurationMinutes
            )
        }
    }

    private fun refreshAnalyticsState() {
        val summary = PomodoroAnalyticsEngine.computeSummary(sessionRecords)
        _uiState.update { state ->
            state.copy(
                completedSessions = summary.todayCompletedCount,
                analyticsSummary = summary
            )
        }
    }

    // Incubation Sync Controls
    fun toggleIncubation(enabled: Boolean) {
        _uiState.update { it.copy(incubationEnabled = enabled) }
        if (!enabled) {
            pauseIncubation()
        }
    }

    fun setIncubationPreset(preset: IncubationPreset) {
        pauseIncubation()
        val seconds = preset.durationMinutes * 60
        _uiState.update {
            it.copy(
                selectedIncubationName = preset.name,
                incubationSecondsRemaining = seconds,
                initialIncubationSeconds = seconds,
                incubationStatus = TimerStatus.IDLE,
                incubationAlertMessage = null
            )
        }
    }

    fun setCustomIncubationMinutes(minutes: Int) {
        val safeMin = minutes.coerceIn(1, 1440)
        pauseIncubation()
        val seconds = safeMin * 60
        _uiState.update {
            it.copy(
                selectedIncubationName = "Custom Lab Incubation ($safeMin min)",
                incubationSecondsRemaining = seconds,
                initialIncubationSeconds = seconds,
                incubationStatus = TimerStatus.IDLE,
                incubationAlertMessage = null
            )
        }
    }

    fun startIncubation() {
        _uiState.update { it.copy(incubationStatus = TimerStatus.RUNNING, incubationAlertMessage = null) }
        incubationJob?.cancel()
        incubationJob = viewModelScope.launch {
            while (_uiState.value.incubationSecondsRemaining > 0 && _uiState.value.incubationStatus == TimerStatus.RUNNING) {
                delay(1000L)
                _uiState.update { state ->
                    val next = state.incubationSecondsRemaining - 1
                    if (next <= 0) {
                        state.copy(
                            incubationSecondsRemaining = 0,
                            incubationStatus = TimerStatus.COMPLETED,
                            incubationAlertMessage = "Incubation finished for ${state.selectedIncubationName}! Transfer or harvest your samples now."
                        )
                    } else {
                        state.copy(incubationSecondsRemaining = next)
                    }
                }
            }
        }
    }

    fun pauseIncubation() {
        incubationJob?.cancel()
        _uiState.update { it.copy(incubationStatus = TimerStatus.PAUSED) }
    }

    fun resetIncubation() {
        incubationJob?.cancel()
        _uiState.update {
            it.copy(
                incubationSecondsRemaining = it.initialIncubationSeconds,
                incubationStatus = TimerStatus.IDLE,
                incubationAlertMessage = null
            )
        }
    }

    fun dismissIncubationAlert() {
        _uiState.update { it.copy(incubationAlertMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        pomodoroJob?.cancel()
        incubationJob?.cancel()
    }
}
