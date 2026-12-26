package com.hankyleisplay.rootdeck.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hankyleisplay.rootdeck.data.update.AppUpdater
import com.hankyleisplay.rootdeck.domain.model.ReleaseInfo
import com.hankyleisplay.rootdeck.domain.model.UpdateCheckResult
import com.hankyleisplay.rootdeck.domain.model.UpdateDownloadProgress
import com.hankyleisplay.rootdeck.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UpdateStatusFeedback {
    data object Idle : UpdateStatusFeedback
    data class UpToDate(val version: String) : UpdateStatusFeedback
    data class Available(val tagName: String) : UpdateStatusFeedback
    data class Error(val message: String) : UpdateStatusFeedback
}

data class UpdateUiState(
    val availableRelease: ReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val isChecking: Boolean = false,
    val statusFeedback: UpdateStatusFeedback = UpdateStatusFeedback.Idle,
    val downloadProgress: UpdateDownloadProgress? = null,
    val needsInstallPermission: Boolean = false,
    val verifiedApkPath: String? = null,
    val installErrorMessage: String? = null,
)

class UpdateViewModel(
    private val appUpdater: AppUpdater?,
    private val settingsRepository: SettingsRepository,
    private val currentVersionName: String,
    private val currentVersionCode: Long,
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private var startupCheckAttempted = false

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    fun checkOnStartupIfDue() {
        if (startupCheckAttempted || appUpdater == null) return
        val settings = settingsRepository.observeSettings().value
        if (!settings.autoCheckUpdates) return
        val now = clockEpochMs()
        if (settings.lastUpdateCheckEpochMs > 0L && now - settings.lastUpdateCheckEpochMs < CHECK_INTERVAL_MS) {
            return
        }
        startupCheckAttempted = true
        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true) }
            try {
                when (val result = appUpdater.checkLatestRelease(currentVersionName)) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        settingsRepository.setLastUpdateCheckEpochMs(now)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                availableRelease = result.release,
                                statusFeedback = UpdateStatusFeedback.Available(result.release.tagName),
                            )
                        }
                    }
                    is UpdateCheckResult.UpToDate -> {
                        settingsRepository.setLastUpdateCheckEpochMs(now)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                statusFeedback = UpdateStatusFeedback.UpToDate(currentVersionName),
                            )
                        }
                    }
                    is UpdateCheckResult.Failed -> {
                        // Startup failures remain strictly silent to avoid nagging users offline.
                        _uiState.update { it.copy(isChecking = false) }
                    }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isChecking = false) }
            }
        }
    }

    fun checkNowManual() {
        if (appUpdater == null || _uiState.value.isChecking) return
        val now = clockEpochMs()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isChecking = true,
                    statusFeedback = UpdateStatusFeedback.Idle,
                    installErrorMessage = null,
                )
            }
            when (val result = appUpdater.checkLatestRelease(currentVersionName)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    settingsRepository.setLastUpdateCheckEpochMs(now)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = result.release,
                            showUpdateDialog = true,
                            statusFeedback = UpdateStatusFeedback.Available(result.release.tagName),
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    settingsRepository.setLastUpdateCheckEpochMs(now)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = null,
                            showUpdateDialog = false,
                            statusFeedback = UpdateStatusFeedback.UpToDate(currentVersionName),
                        )
                    }
                }
                is UpdateCheckResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusFeedback = UpdateStatusFeedback.Error(result.message),
                        )
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.availableRelease != null) {
            _uiState.update { it.copy(showUpdateDialog = true, installErrorMessage = null) }
        }
    }

    fun dismissUpdateDialog() {
        if (_uiState.value.downloadProgress is UpdateDownloadProgress.Downloading ||
            _uiState.value.downloadProgress is UpdateDownloadProgress.Verifying
        ) {
            return
        }
        _uiState.update {
            it.copy(
                showUpdateDialog = false,
                installErrorMessage = null,
            )
        }
    }

    fun startDownloadAndVerify() {
        val updater = appUpdater ?: return
        val release = _uiState.value.availableRelease ?: return
        val currentProgress = _uiState.value.downloadProgress
        if (currentProgress is UpdateDownloadProgress.Downloading ||
            currentProgress is UpdateDownloadProgress.Verifying
        ) {
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadProgress = UpdateDownloadProgress.Downloading(null, 0L, release.apkSizeBytes),
                    needsInstallPermission = false,
                    verifiedApkPath = null,
                    installErrorMessage = null,
                )
            }
            val finalState = updater.downloadAndVerify(
                release = release,
                currentVersionCode = currentVersionCode,
                onProgress = { progress ->
                    _uiState.update { it.copy(downloadProgress = progress) }
                },
            )
            when (finalState) {
                is UpdateDownloadProgress.Verified -> {
                    _uiState.update {
                        it.copy(
                            downloadProgress = finalState,
                            verifiedApkPath = finalState.apkPath,
                        )
                    }
                    installVerifiedApk()
                }
                is UpdateDownloadProgress.Failed -> {
                    _uiState.update {
                        it.copy(
                            downloadProgress = finalState,
                            verifiedApkPath = null,
                            installErrorMessage = finalState.message,
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    fun installVerifiedApk() {
        val updater = appUpdater ?: return
        val apkPath = _uiState.value.verifiedApkPath ?: return
        if (!updater.canRequestPackageInstalls()) {
            _uiState.update {
                it.copy(
                    needsInstallPermission = true,
                    installErrorMessage = null,
                )
            }
            return
        }
        val launchRes = updater.launchInstaller(apkPath)
        _uiState.update {
            it.copy(
                needsInstallPermission = false,
                installErrorMessage = if (launchRes.success) null else launchRes.errorMessage,
            )
        }
    }

    fun openInstallPermissionSettings() {
        val updater = appUpdater ?: return
        val res = updater.openUnknownSourcesSettings()
        if (!res.success) {
            _uiState.update { it.copy(installErrorMessage = res.errorMessage) }
        }
    }

    companion object {
        const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

        fun factory(
            appUpdater: AppUpdater?,
            settingsRepository: SettingsRepository,
            currentVersionName: String,
            currentVersionCode: Long,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return UpdateViewModel(
                    appUpdater = appUpdater,
                    settingsRepository = settingsRepository,
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                ) as T
            }
        }
    }
}
