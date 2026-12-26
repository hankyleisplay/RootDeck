package com.hankyleisplay.rootdeck.data.mock

import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionResult
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockRootSystemRepository(
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
) : RootSystemRepository {

    private val rootStatus = MutableStateFlow(MockRootDataSource.initialRootStatus())
    private val deviceInfo = MutableStateFlow(MockRootDataSource.initialDeviceInfo())
    private val systemIntegrity = MutableStateFlow(MockRootDataSource.initialSystemIntegrity())

    override fun observeRootStatus(): StateFlow<RootStatus> = rootStatus.asStateFlow()

    override fun observeDeviceInfo(): StateFlow<DeviceInfo> = deviceInfo.asStateFlow()

    override fun observeSystemIntegrity(): StateFlow<SystemIntegrity> = systemIntegrity.asStateFlow()

    override suspend fun preCheckStartup(everGranted: Boolean, previouslyDenied: Boolean): RootStatus =
        rootStatus.value

    override suspend fun requestRootAccess(): RootStatus = refreshStatus()

    override suspend fun refreshStatus(): RootStatus {
        val updated = rootStatus.value.copy(lastCheckedEpochMs = clockEpochMs())
        rootStatus.value = updated
        return updated
    }

    override suspend fun executeQuickAction(action: QuickActionType): QuickActionResult {
        return QuickActionResult(
            action = action,
            executedInMockMode = true,
            timestampEpochMs = clockEpochMs(),
        )
    }
}
