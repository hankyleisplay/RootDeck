package com.hankyleisplay.rootdeck.domain.repository

import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    fun observeSettings(): StateFlow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setUseMockMode(enabled: Boolean)
    suspend fun setRootGrantHistory(everGranted: Boolean, previouslyDenied: Boolean)
    suspend fun setAutoCheckUpdates(enabled: Boolean)
    suspend fun setLastUpdateCheckEpochMs(epochMs: Long)
}
