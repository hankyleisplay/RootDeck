package com.hankyleisplay.rootdeck.domain.repository

import com.hankyleisplay.rootdeck.domain.model.ModuleInstallResult
import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.RootModule
import kotlinx.coroutines.flow.StateFlow

interface ModuleRepository {
    fun observeModules(): StateFlow<List<RootModule>>
    suspend fun refreshModules(): OperationResult
    suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): OperationResult
    suspend fun setModuleMarkedForRemoval(moduleId: String, marked: Boolean): OperationResult
    suspend fun installModuleZip(stagedZipPath: String): ModuleInstallResult
    suspend fun resetMockState()
}
