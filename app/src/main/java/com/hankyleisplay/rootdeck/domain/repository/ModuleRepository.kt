package com.hankyleisplay.rootdeck.domain.repository

import com.hankyleisplay.rootdeck.domain.model.RootModule
import kotlinx.coroutines.flow.StateFlow

interface ModuleRepository {
    fun observeModules(): StateFlow<List<RootModule>>
    suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): Boolean
    suspend fun resetMockState()
}
