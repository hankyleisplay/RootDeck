package com.hankyleisplay.rootdeck.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import com.hankyleisplay.rootdeck.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SharedPreferencesSettingsRepository(
    context: Context,
) : SettingsRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val settings = MutableStateFlow(readSettings())

    override fun observeSettings(): StateFlow<AppSettings> = settings.asStateFlow()

    override suspend fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        settings.update { it.copy(themeMode = mode) }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.name).apply()
        settings.update { it.copy(language = language) }
    }

    override suspend fun setUseMockMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_MOCK_MODE, enabled).apply()
        settings.update { it.copy(useMockMode = enabled) }
    }

    override suspend fun setRootGrantHistory(everGranted: Boolean, previouslyDenied: Boolean) {
        prefs.edit()
            .putBoolean(KEY_ROOT_EVER_GRANTED, everGranted)
            .putBoolean(KEY_ROOT_PREVIOUSLY_DENIED, previouslyDenied)
            .apply()
        settings.update {
            it.copy(
                rootEverGranted = everGranted,
                rootPreviouslyDenied = previouslyDenied,
            )
        }
    }

    override suspend fun setAutoCheckUpdates(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).apply()
        settings.update { it.copy(autoCheckUpdates = enabled) }
    }

    override suspend fun setLastUpdateCheckEpochMs(epochMs: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_EPOCH_MS, epochMs).apply()
        settings.update { it.copy(lastUpdateCheckEpochMs = epochMs) }
    }

    private fun readSettings(): AppSettings {
        val rawTheme = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)
        val rawLanguage = prefs.getString(KEY_LANGUAGE, AppLanguage.ZH_TW.name)
        val useMockMode = prefs.getBoolean(KEY_USE_MOCK_MODE, false)
        val rootEverGranted = prefs.getBoolean(KEY_ROOT_EVER_GRANTED, false)
        val rootPreviouslyDenied = prefs.getBoolean(KEY_ROOT_PREVIOUSLY_DENIED, false)
        val autoCheckUpdates = prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true)
        val lastUpdateCheckEpochMs = prefs.getLong(KEY_LAST_UPDATE_CHECK_EPOCH_MS, 0L)
        val themeMode = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.DARK
        val language = AppLanguage.entries.firstOrNull { it.name == rawLanguage } ?: AppLanguage.ZH_TW
        return AppSettings(
            themeMode = themeMode,
            language = language,
            useMockMode = useMockMode,
            rootEverGranted = rootEverGranted,
            rootPreviouslyDenied = rootPreviouslyDenied,
            autoCheckUpdates = autoCheckUpdates,
            lastUpdateCheckEpochMs = lastUpdateCheckEpochMs,
        )
    }

    companion object {
        const val PREFS_NAME = "rootdeck_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LANGUAGE = "language"
        const val KEY_USE_MOCK_MODE = "use_mock_mode"
        const val KEY_ROOT_EVER_GRANTED = "root_ever_granted"
        const val KEY_ROOT_PREVIOUSLY_DENIED = "root_previously_denied"
        const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        const val KEY_LAST_UPDATE_CHECK_EPOCH_MS = "last_update_check_epoch_ms"
    }
}
