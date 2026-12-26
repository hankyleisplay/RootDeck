package com.hankyleisplay.rootdeck.domain.repository

import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionResult
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import kotlinx.coroutines.flow.StateFlow

interface RootSystemRepository {
    fun observeRootStatus(): StateFlow<RootStatus>
    fun observeDeviceInfo(): StateFlow<DeviceInfo>
    fun observeSystemIntegrity(): StateFlow<SystemIntegrity>
    suspend fun preCheckStartup(everGranted: Boolean, previouslyDenied: Boolean): RootStatus
    suspend fun requestRootAccess(): RootStatus
    suspend fun refreshStatus(): RootStatus
    suspend fun executeQuickAction(action: QuickActionType): QuickActionResult
}
