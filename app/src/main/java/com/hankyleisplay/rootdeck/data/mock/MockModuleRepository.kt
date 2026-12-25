package com.hankyleisplay.rootdeck.data.mock

import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MockModuleRepository(
    private val initialModules: List<RootModule> = MockRootDataSource.initialModules(),
) : ModuleRepository {

    private val modules = MutableStateFlow(initialModules)

    override fun observeModules(): StateFlow<List<RootModule>> = modules.asStateFlow()

    override suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): Boolean {
        var found = false
        modules.update { list ->
            list.map { module ->
                if (module.id == moduleId) {
                    found = true
                    module.copy(isEnabled = enabled)
                } else {
                    module
                }
            }
        }
        return found
    }

    override suspend fun resetMockState() {
        modules.value = initialModules
    }
}
