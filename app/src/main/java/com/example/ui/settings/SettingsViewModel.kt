package com.example.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.settings.AppScientificPalette
import com.example.data.settings.BackupRestoreManager
import com.example.data.settings.BackupRestoreStatus
import com.example.data.settings.LocalDataOverview
import com.example.data.settings.ThemeMode
import com.example.data.settings.ThemePreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val themeRepository = ThemePreferencesRepository.getInstance(application)
    private val backupManager = BackupRestoreManager(application)

    val themeMode: StateFlow<ThemeMode> = themeRepository.themeMode
    val selectedPalette: StateFlow<AppScientificPalette> = themeRepository.selectedPalette
    val enableSurfaceTexture: StateFlow<Boolean> = themeRepository.enableSurfaceTexture

    private val _includeApiKeys = MutableStateFlow(false)
    val includeApiKeys: StateFlow<Boolean> = _includeApiKeys.asStateFlow()

    private val _localDataOverview = MutableStateFlow(LocalDataOverview())
    val localDataOverview: StateFlow<LocalDataOverview> = _localDataOverview.asStateFlow()

    private val _backupRestoreStatus = MutableStateFlow<BackupRestoreStatus>(BackupRestoreStatus.Idle)
    val backupRestoreStatus: StateFlow<BackupRestoreStatus> = _backupRestoreStatus.asStateFlow()

    private val _pendingRestoreUri = MutableStateFlow<Uri?>(null)
    val pendingRestoreUri: StateFlow<Uri?> = _pendingRestoreUri.asStateFlow()

    init {
        refreshLocalDataOverview()
    }

    fun setThemeMode(mode: ThemeMode) {
        themeRepository.setThemeMode(mode)
    }

    fun setScientificPalette(palette: AppScientificPalette) {
        themeRepository.setScientificPalette(palette)
    }

    fun setEnableSurfaceTexture(enabled: Boolean) {
        themeRepository.setEnableSurfaceTexture(enabled)
    }

    fun setIncludeApiKeys(include: Boolean) {
        _includeApiKeys.value = include
    }

    fun refreshLocalDataOverview() {
        viewModelScope.launch {
            _localDataOverview.value = backupManager.getLocalDataOverview()
        }
    }

    fun generateDefaultBackupFileName(): String {
        return BackupRestoreManager.generateDefaultBackupFileName()
    }

    fun createBackup(destinationUri: Uri) {
        viewModelScope.launch {
            backupManager.exportBackupToUri(
                destinationUri = destinationUri,
                includeApiKeys = _includeApiKeys.value,
                onStatusChange = { status ->
                    _backupRestoreStatus.value = status
                }
            )
            refreshLocalDataOverview()
        }
    }

    fun requestRestoreConfirmation(sourceUri: Uri) {
        _pendingRestoreUri.value = sourceUri
    }

    fun cancelPendingRestore() {
        _pendingRestoreUri.value = null
    }

    fun confirmAndRunRestore() {
        val targetUri = _pendingRestoreUri.value ?: return
        _pendingRestoreUri.value = null
        viewModelScope.launch {
            backupManager.restoreBackupFromUri(
                sourceUri = targetUri,
                onStatusChange = { status ->
                    _backupRestoreStatus.value = status
                }
            )
            refreshLocalDataOverview()
        }
    }

    fun restoreBackupDirect(sourceUri: Uri) {
        viewModelScope.launch {
            backupManager.restoreBackupFromUri(
                sourceUri = sourceUri,
                onStatusChange = { status ->
                    _backupRestoreStatus.value = status
                }
            )
            refreshLocalDataOverview()
        }
    }

    fun dismissBackupStatus() {
        _backupRestoreStatus.value = BackupRestoreStatus.Idle
    }
}
