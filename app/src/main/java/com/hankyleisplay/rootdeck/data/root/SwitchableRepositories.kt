package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.ModuleInstallResult
import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.QuickActionResult
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SuperuserCapabilities
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import com.hankyleisplay.rootdeck.domain.repository.SettingsRepository
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class SwitchableRootSystemRepository(
    private val realDelegate: RootSystemRepository,
    private val mockDelegate: RootSystemRepository,
    private val settingsRepository: SettingsRepository,
    scope: CoroutineScope,
) : RootSystemRepository {

    private fun active(): RootSystemRepository =
        if (settingsRepository.observeSettings().value.useMockMode) mockDelegate else realDelegate

    private val modeFlow = settingsRepository.observeSettings()
        .map { it.useMockMode }
        .distinctUntilChanged()

    private val rootStatus: StateFlow<RootStatus> = modeFlow
        .flatMapLatest { useMock ->
            if (useMock) mockDelegate.observeRootStatus() else realDelegate.observeRootStatus()
        }
        .stateIn(scope, SharingStarted.Eagerly, active().observeRootStatus().value)

    private val deviceInfo: StateFlow<DeviceInfo> = modeFlow
        .flatMapLatest { useMock ->
            if (useMock) mockDelegate.observeDeviceInfo() else realDelegate.observeDeviceInfo()
        }
        .stateIn(scope, SharingStarted.Eagerly, active().observeDeviceInfo().value)

    private val systemIntegrity: StateFlow<SystemIntegrity> = modeFlow
        .flatMapLatest { useMock ->
            if (useMock) mockDelegate.observeSystemIntegrity() else realDelegate.observeSystemIntegrity()
        }
        .stateIn(scope, SharingStarted.Eagerly, active().observeSystemIntegrity().value)

    override fun observeRootStatus(): StateFlow<RootStatus> = rootStatus

    override fun observeDeviceInfo(): StateFlow<DeviceInfo> = deviceInfo

    override fun observeSystemIntegrity(): StateFlow<SystemIntegrity> = systemIntegrity

    override suspend fun preCheckStartup(everGranted: Boolean, previouslyDenied: Boolean): RootStatus =
        active().preCheckStartup(everGranted, previouslyDenied)

    override suspend fun requestRootAccess(): RootStatus = active().requestRootAccess()

    override suspend fun refreshStatus(): RootStatus = active().refreshStatus()

    override suspend fun executeQuickAction(action: QuickActionType): QuickActionResult =
        active().executeQuickAction(action)
}

@OptIn(ExperimentalCoroutinesApi::class)
class SwitchableModuleRepository(
    private val realDelegate: ModuleRepository,
    private val mockDelegate: ModuleRepository,
    private val settingsRepository: SettingsRepository,
    scope: CoroutineScope,
) : ModuleRepository {

    private fun active(): ModuleRepository =
        if (settingsRepository.observeSettings().value.useMockMode) mockDelegate else realDelegate

    private val modeFlow = settingsRepository.observeSettings()
        .map { it.useMockMode }
        .distinctUntilChanged()

    private val modules: StateFlow<List<RootModule>> = modeFlow
        .flatMapLatest { useMock ->
            if (useMock) mockDelegate.observeModules() else realDelegate.observeModules()
        }
        .stateIn(scope, SharingStarted.Eagerly, active().observeModules().value)

    override fun observeModules(): StateFlow<List<RootModule>> = modules

    override suspend fun refreshModules(): OperationResult = active().refreshModules()

    override suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): OperationResult =
        active().setModuleEnabled(moduleId, enabled)

    override suspend fun setModuleMarkedForRemoval(moduleId: String, marked: Boolean): OperationResult =
        active().setModuleMarkedForRemoval(moduleId, marked)

    override suspend fun installModuleZip(stagedZipPath: String): ModuleInstallResult =
        active().installModuleZip(stagedZipPath)

    override suspend fun resetMockState() = mockDelegate.resetMockState()
}

@OptIn(ExperimentalCoroutinesApi::class)
class SwitchableSuperuserRepository(
    private val realDelegate: SuperuserRepository,
    private val mockDelegate: SuperuserRepository,
    private val settingsRepository: SettingsRepository,
    scope: CoroutineScope,
) : SuperuserRepository {

    private fun active(): SuperuserRepository =
        if (settingsRepository.observeSettings().value.useMockMode) mockDelegate else realDelegate

    private val modeFlow = settingsRepository.observeSettings()
        .map { it.useMockMode }
        .distinctUntilChanged()

    private val apps: StateFlow<List<SuperuserApp>> = modeFlow
        .flatMapLatest { useMock ->
            if (useMock) mockDelegate.observeSuperuserApps() else realDelegate.observeSuperuserApps()
        }
        .stateIn(scope, SharingStarted.Eagerly, active().observeSuperuserApps().value)

    private val capabilities: StateFlow<SuperuserCapabilities> = modeFlow
        .flatMapLatest { useMock ->
            if (useMock) mockDelegate.observeCapabilities() else realDelegate.observeCapabilities()
        }
        .stateIn(scope, SharingStarted.Eagerly, active().observeCapabilities().value)

    override fun observeSuperuserApps(): StateFlow<List<SuperuserApp>> = apps

    override fun observeCapabilities(): StateFlow<SuperuserCapabilities> = capabilities

    override suspend fun refreshPolicies(): OperationResult = active().refreshPolicies()

    override suspend fun setPolicy(packageName: String, policy: SuPolicy): OperationResult =
        active().setPolicy(packageName, policy)

    override suspend fun setLogging(packageName: String, enabled: Boolean): OperationResult =
        active().setLogging(packageName, enabled)
}
