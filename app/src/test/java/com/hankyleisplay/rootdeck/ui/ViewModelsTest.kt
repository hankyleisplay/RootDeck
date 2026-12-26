package com.hankyleisplay.rootdeck.ui

import com.hankyleisplay.rootdeck.data.mock.MockModuleRepository
import com.hankyleisplay.rootdeck.data.mock.MockRootSystemRepository
import com.hankyleisplay.rootdeck.data.mock.MockSuperuserRepository
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.ModuleFilter
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import com.hankyleisplay.rootdeck.ui.state.DashboardEvent
import com.hankyleisplay.rootdeck.ui.state.DashboardViewModel
import com.hankyleisplay.rootdeck.ui.state.ModulesViewModel
import com.hankyleisplay.rootdeck.ui.state.SettingsViewModel
import com.hankyleisplay.rootdeck.ui.state.SuperuserViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun dashboardViewModelReflectsLiveModuleAndSuperuserCounts() = runTest {
        val sysRepo = MockRootSystemRepository()
        val moduleRepo = MockModuleRepository()
        val suRepo = MockSuperuserRepository()
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = true))
        val vm = DashboardViewModel(sysRepo, moduleRepo, suRepo, settingsRepo)

        assertEquals(5, vm.uiState.value.enabledModulesCount)
        assertEquals(7, vm.uiState.value.totalModulesCount)
        assertEquals(6, vm.uiState.value.grantedAppsCount)

        moduleRepo.setModuleEnabled("zygisk_next", false)
        suRepo.setPolicy("com.termux", SuPolicy.DENY)
        advanceUntilIdle()

        assertEquals(4, vm.uiState.value.enabledModulesCount)
        assertEquals(5, vm.uiState.value.grantedAppsCount)
    }

    @Test
    fun dashboardViewModelHandlesQuickActionConfirmationFlow() = runTest {
        val sysRepo = MockRootSystemRepository()
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = true))
        val vm = DashboardViewModel(sysRepo, MockModuleRepository(), MockSuperuserRepository(), settingsRepo)

        val events = mutableListOf<DashboardEvent>()
        val collectJob = launch { vm.events.collect { events.add(it) } }

        vm.requestQuickAction(QuickActionType.RECOVERY)
        advanceUntilIdle()
        assertEquals(QuickActionType.RECOVERY, vm.uiState.value.pendingQuickAction)

        vm.dismissQuickAction()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingQuickAction)

        vm.requestQuickAction(QuickActionType.SOFT_REBOOT)
        advanceUntilIdle()
        vm.confirmQuickAction()
        advanceUntilIdle()

        assertNull(vm.uiState.value.pendingQuickAction)
        assertEquals(1, events.size)
        val done = events.single() as DashboardEvent.QuickActionDone
        assertEquals(QuickActionType.SOFT_REBOOT, done.result.action)
        assertTrue(done.result.executedInMockMode)
        assertTrue(done.result.success)

        collectJob.cancel()
    }

    @Test
    fun modulesViewModelFiltersSearchesMarksRemovalAndOpensDetails() = runTest {
        val vm = ModulesViewModel(MockModuleRepository(), MockRootSystemRepository())

        vm.onFilterSelect(ModuleFilter.DISABLED)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredModules.size)

        vm.onSearchChange("tricky")
        advanceUntilIdle()
        assertEquals(listOf("tricky_store"), vm.uiState.value.filteredModules.map { it.id })

        vm.onSelectModuleDetail("tricky_store")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.selectedModuleDetail)

        vm.onRequestRemoveModule("tricky_store")
        advanceUntilIdle()
        assertEquals("tricky_store", vm.uiState.value.pendingRemoveModule?.id)

        vm.onConfirmRemoveModule()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingRemoveModule)
        assertTrue(vm.uiState.value.allModules.first { it.id == "tricky_store" }.isMarkedForRemoval)

        vm.onUndoRemoveModule("tricky_store")
        advanceUntilIdle()
        assertTrue(!vm.uiState.value.allModules.first { it.id == "tricky_store" }.isMarkedForRemoval)

        vm.onToggleModule("tricky_store", enabled = true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.filteredModules.isEmpty())

        vm.onDismissDetail()
        advanceUntilIdle()
        assertNull(vm.uiState.value.selectedModuleDetail)
    }

    @Test
    fun superuserViewModelSwitchesSegmentsTogglesAndUndoesPolicy() = runTest {
        val vm = SuperuserViewModel(MockSuperuserRepository(), MockRootSystemRepository())

        assertEquals(SuPolicy.ALLOW, vm.uiState.value.selectedPolicyTab)
        assertEquals(6, vm.uiState.value.filteredApps.size)

        vm.onTogglePolicy("com.termux", allow = false)
        advanceUntilIdle()
        assertEquals(5, vm.uiState.value.allowedCount)
        assertEquals(4, vm.uiState.value.deniedCount)

        vm.onPolicyTabSelect(SuPolicy.DENY)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.filteredApps.any { it.packageName == "com.termux" })

        vm.undoPolicyChange("com.termux", SuPolicy.ALLOW)
        advanceUntilIdle()
        assertEquals(6, vm.uiState.value.allowedCount)
        assertEquals(3, vm.uiState.value.deniedCount)
    }

    @Test
    fun settingsViewModelUpdatesThemeLanguageAndMockMode() = runTest {
        val vm = SettingsViewModel(InMemorySettingsRepository())
        assertEquals(ThemeMode.DARK, vm.settings.value.themeMode)
        assertEquals(AppLanguage.ZH_TW, vm.settings.value.language)
        assertTrue(!vm.settings.value.useMockMode)

        vm.setThemeMode(ThemeMode.LIGHT)
        vm.setLanguage(AppLanguage.EN)
        vm.setUseMockMode(true)
        advanceUntilIdle()

        assertEquals(ThemeMode.LIGHT, vm.settings.value.themeMode)
        assertEquals(AppLanguage.EN, vm.settings.value.language)
        assertTrue(vm.settings.value.useMockMode)
    }
}
