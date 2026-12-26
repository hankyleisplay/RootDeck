package com.hankyleisplay.rootdeck.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.preferences.SharedPreferencesSettingsRepository
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsRepositoryTest {

    @Test
    fun inMemorySettingsDefaultsToDarkTraditionalChineseAndRealMode() = runTest {
        val repo = InMemorySettingsRepository()
        assertEquals(ThemeMode.DARK, repo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.ZH_TW, repo.observeSettings().value.language)
        assertFalse(repo.observeSettings().value.useMockMode)

        repo.setThemeMode(ThemeMode.LIGHT)
        repo.setLanguage(AppLanguage.EN)
        repo.setUseMockMode(true)
        repo.setRootGrantHistory(everGranted = false, previouslyDenied = true)
        assertEquals(ThemeMode.LIGHT, repo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.EN, repo.observeSettings().value.language)
        assertTrue(repo.observeSettings().value.useMockMode)
        assertFalse(repo.observeSettings().value.rootEverGranted)
        assertTrue(repo.observeSettings().value.rootPreviouslyDenied)
    }

    @Test
    fun sharedPreferencesRepositoryPersistsAcrossInstances() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(SharedPreferencesSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()

        val firstRepo = SharedPreferencesSettingsRepository(context)
        assertEquals(ThemeMode.DARK, firstRepo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.ZH_TW, firstRepo.observeSettings().value.language)
        assertFalse(firstRepo.observeSettings().value.useMockMode)
        assertFalse(firstRepo.observeSettings().value.rootEverGranted)
        assertFalse(firstRepo.observeSettings().value.rootPreviouslyDenied)

        firstRepo.setThemeMode(ThemeMode.SYSTEM)
        firstRepo.setLanguage(AppLanguage.EN)
        firstRepo.setUseMockMode(true)
        firstRepo.setRootGrantHistory(everGranted = true, previouslyDenied = false)

        val secondRepo = SharedPreferencesSettingsRepository(context)
        assertEquals(ThemeMode.SYSTEM, secondRepo.observeSettings().value.themeMode)
        assertEquals(AppLanguage.EN, secondRepo.observeSettings().value.language)
        assertTrue(secondRepo.observeSettings().value.useMockMode)
        assertTrue(secondRepo.observeSettings().value.rootEverGranted)
        assertFalse(secondRepo.observeSettings().value.rootPreviouslyDenied)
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
        assertFalse(repo.observeSettings().value.useMockMode)
    }
}
