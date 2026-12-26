package com.hankyleisplay.rootdeck.data.preferences

import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import com.hankyleisplay.rootdeck.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class InMemorySettingsRepository(
    initialSettings: AppSettings = AppSettings(),
) : SettingsRepository {

    private val settings = MutableStateFlow(initialSettings)

    override fun observeSettings(): StateFlow<AppSettings> = settings.asStateFlow()

    override suspend fun setThemeMode(mode: ThemeMode) {
        settings.update { it.copy(themeMode = mode) }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        settings.update { it.copy(language = language) }
    }

    override suspend fun setUseMockMode(enabled: Boolean) {
        settings.update { it.copy(useMockMode = enabled) }
    }

    override suspend fun setRootGrantHistory(everGranted: Boolean, previouslyDenied: Boolean) {
        settings.update {
            it.copy(
                rootEverGranted = everGranted,
                rootPreviouslyDenied = previouslyDenied,
            )
        }
    }

    override suspend fun setAutoCheckUpdates(enabled: Boolean) {
        settings.update { it.copy(autoCheckUpdates = enabled) }
    }

    override suspend fun setLastUpdateCheckEpochMs(epochMs: Long) {
        settings.update { it.copy(lastUpdateCheckEpochMs = epochMs) }
    }
}
