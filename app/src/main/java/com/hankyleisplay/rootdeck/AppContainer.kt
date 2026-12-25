package com.hankyleisplay.rootdeck

import android.content.Context
import com.hankyleisplay.rootdeck.data.mock.MockModuleRepository
import com.hankyleisplay.rootdeck.data.mock.MockRootSystemRepository
import com.hankyleisplay.rootdeck.data.mock.MockSuperuserRepository
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.preferences.SharedPreferencesSettingsRepository
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import com.hankyleisplay.rootdeck.domain.repository.SettingsRepository
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository

/**
 * Manual dependency container isolating repository implementations from ViewModels and UI.
 * In v0.2.0, swap the Mock* repositories here with real Root/KernelSU/Magisk backends.
 */
interface AppContainer {
    val rootSystemRepository: RootSystemRepository
    val moduleRepository: ModuleRepository
    val superuserRepository: SuperuserRepository
    val settingsRepository: SettingsRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    override val rootSystemRepository: RootSystemRepository = MockRootSystemRepository()
    override val moduleRepository: ModuleRepository = MockModuleRepository()
    override val superuserRepository: SuperuserRepository = MockSuperuserRepository()
    override val settingsRepository: SettingsRepository = SharedPreferencesSettingsRepository(context)
}

class MockAppContainer(
    initialSettings: AppSettings = AppSettings(),
) : AppContainer {
    override val rootSystemRepository: RootSystemRepository = MockRootSystemRepository()
    override val moduleRepository: ModuleRepository = MockModuleRepository()
    override val superuserRepository: SuperuserRepository = MockSuperuserRepository()
    override val settingsRepository: SettingsRepository = InMemorySettingsRepository(initialSettings)
}
