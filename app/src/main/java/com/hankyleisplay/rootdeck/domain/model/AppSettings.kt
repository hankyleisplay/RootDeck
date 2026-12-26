package com.hankyleisplay.rootdeck.domain.model

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AppLanguage {
    ZH_TW,
    EN,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ZH_TW,
    val useMockMode: Boolean = false,
    val rootEverGranted: Boolean = false,
    val rootPreviouslyDenied: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckEpochMs: Long = 0L,
)
