package com.hankyleisplay.rootdeck.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.preferences.SharedPreferencesSettingsRepository
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsRepositoryTest {

    @Test
    fun inMemorySettingsDefaultsToDarkAndTraditionalChinese() = runTest {
        val repo = InMemorySettingsRepository()
        assertEquals(ThemeMode.DARK, repo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.ZH_TW, repo.observeSettings().value.language)

        repo.setThemeMode(ThemeMode.LIGHT)
        repo.setLanguage(AppLanguage.EN)
        assertEquals(ThemeMode.LIGHT, repo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.EN, repo.observeSettings().value.language)
    }

    @Test
    fun sharedPreferencesRepositoryPersistsAcrossInstances() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(SharedPreferencesSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()

        val firstRepo = SharedPreferencesSettingsRepository(context)
        assertEquals(ThemeMode.DARK, firstRepo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.ZH_TW, firstRepo.observeSettings().value.language)

        firstRepo.setThemeMode(ThemeMode.SYSTEM)
        firstRepo.setLanguage(AppLanguage.EN)

        val secondRepo = SharedPreferencesSettingsRepository(context)
        assertEquals(ThemeMode.SYSTEM, secondRepo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.EN, secondRepo.observeSettings().value.language)
    }

    @Test
    fun sharedPreferencesRepositoryFallsBackSafelyOnCorruptedValues() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(SharedPreferencesSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SharedPreferencesSettingsRepository.KEY_THEME_MODE, "INVALID_THEME")
            .putString(SharedPreferencesSettingsRepository.KEY_LANGUAGE, "INVALID_LANG")
            .commit()

        val repo = SharedPreferencesSettingsRepository(context)
        assertEquals(ThemeMode.DARK, repo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.ZH_TW, repo.observeSettings().value.language)
    }
}
