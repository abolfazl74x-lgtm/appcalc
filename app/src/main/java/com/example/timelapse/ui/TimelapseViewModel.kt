package com.example.timelapse.ui

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.camera.core.CameraSelector
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.timelapse.data.TimelapseRepository
import com.example.timelapse.model.SessionStatus
import com.example.timelapse.model.TimelapseSession
import com.example.timelapse.service.TimelapseForegroundService
import com.example.timelapse.video.VideoStitcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class TimelapseConfig(
    val intervalSeconds: Int = 10,
    val durationMinutes: Int = 60,
    val sessionTitle: String = "Lab Experiment Interval",
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val isFlashEnabled: Boolean = false
) {
    val totalPhotos: Int
        get() = ((durationMinutes * 60) / intervalSeconds).coerceAtLeast(1)

    val videoDurationSecAt30Fps: Float
        get() = totalPhotos / 30f
}

class TimelapseViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TimelapseRepository(application)

    val activeSession: StateFlow<TimelapseSession?> = TimelapseForegroundService.currentSessionState
    val isServiceRunning: StateFlow<Boolean> = TimelapseForegroundService.isServiceRunning
    val pastSessions: StateFlow<List<TimelapseSession>> = repository.pastSessions

    private val _config = MutableStateFlow(TimelapseConfig())
    val config: StateFlow<TimelapseConfig> = _config.asStateFlow()

    private val _isBatteryOptimizationIgnored = MutableStateFlow(false)
    val isBatteryOptimizationIgnored: StateFlow<Boolean> = _isBatteryOptimizationIgnored.asStateFlow()

    private val _canScheduleExactAlarms = MutableStateFlow(true)
    val canScheduleExactAlarms: StateFlow<Boolean> = _canScheduleExactAlarms.asStateFlow()

    private val _isBlackoutMode = MutableStateFlow(false)
    val isBlackoutMode: StateFlow<Boolean> = _isBlackoutMode.asStateFlow()

    private val _stitchingStatusMessage = MutableStateFlow<String?>(null)
    val stitchingStatusMessage: StateFlow<String?> = _stitchingStatusMessage.asStateFlow()

    init {
        checkSystemSettings()
        loadPastSessions()
    }

    fun checkSystemSettings() {
        val context = getApplication<Application>()
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        _isBatteryOptimizationIgnored.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            _canScheduleExactAlarms.value = alarmManager.canScheduleExactAlarms()
        } else {
            _canScheduleExactAlarms.value = true
        }
    }

    fun loadPastSessions() {
        viewModelScope.launch {
            repository.refreshSessions()
        }
    }

    fun updateInterval(seconds: Int) {
        _config.value = _config.value.copy(intervalSeconds = seconds)
    }

    fun updateDuration(minutes: Int) {
        _config.value = _config.value.copy(durationMinutes = minutes)
    }

    fun updateTitle(title: String) {
        _config.value = _config.value.copy(sessionTitle = title)
    }

    fun toggleLensFacing() {
        val next = if (_config.value.lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        _config.value = _config.value.copy(lensFacing = next)
    }

    fun toggleFlash() {
        _config.value = _config.value.copy(isFlashEnabled = !_config.value.isFlashEnabled)
    }

    fun setFlashEnabled(enabled: Boolean) {
        _config.value = _config.value.copy(isFlashEnabled = enabled)
    }

    fun toggleBlackoutMode() {
        _isBlackoutMode.value = !_isBlackoutMode.value
    }

    fun startTimelapseSession() {
        val context = getApplication<Application>()
        val cfg = _config.value
        TimelapseForegroundService.startSession(
            context = context,
            intervalSeconds = cfg.intervalSeconds,
            durationMinutes = cfg.durationMinutes,
            title = cfg.sessionTitle.ifBlank { "Timelapse Session" },
            lensFacing = cfg.lensFacing,
            isFlashEnabled = cfg.isFlashEnabled
        )
    }

    fun stopTimelapseSession() {
        val context = getApplication<Application>()
        TimelapseForegroundService.stopSession(context)
        loadPastSessions()
    }

    fun stitchVideoForSession(session: TimelapseSession, frameRate: Int = 30) {
        viewModelScope.launch {
            _stitchingStatusMessage.value = "Stitching ${session.capturedCount} frames into video..."
            val result = VideoStitcher.stitchImagesToVideo(
                context = getApplication(),
                sessionDir = File(session.folderPath),
                frameRate = frameRate
            ) { progressLog ->
                _stitchingStatusMessage.value = progressLog
            }

            if (result.success) {
                _stitchingStatusMessage.value = "Stitching completed! Video ready."
            } else {
                _stitchingStatusMessage.value = "Stitching failed: ${result.logs.takeLast(120)}"
            }
            repository.refreshSessions()
        }
    }

    fun deleteSession(session: TimelapseSession) {
        viewModelScope.launch {
            repository.deleteSession(session)
        }
    }

    fun createRequestBatteryOptimizationIntent(): Intent {
        val context = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun createRequestExactAlarmIntent(): Intent {
        val context = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
    }
}
