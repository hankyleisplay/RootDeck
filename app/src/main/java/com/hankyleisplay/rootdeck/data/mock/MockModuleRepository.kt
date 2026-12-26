package com.hankyleisplay.rootdeck.data.mock

import com.hankyleisplay.rootdeck.domain.model.ModuleInstallResult
import com.hankyleisplay.rootdeck.domain.model.OperationResult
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

    override suspend fun refreshModules(): OperationResult = OperationResult(success = true)

    override suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): OperationResult {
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
        return if (found) {
            OperationResult(success = true)
        } else {
            OperationResult(success = false, errorMessage = "找不到模組：$moduleId")
        }
    }

    override suspend fun setModuleMarkedForRemoval(moduleId: String, marked: Boolean): OperationResult {
        var found = false
        modules.update { list ->
            list.map { module ->
                if (module.id == moduleId) {
                    found = true
                    module.copy(isMarkedForRemoval = marked)
                } else {
                    module
                }
            }
        }
        return if (found) {
            OperationResult(success = true)
        } else {
            OperationResult(success = false, errorMessage = "找不到模組：$moduleId")
        }
    }

    override suspend fun installModuleZip(stagedZipPath: String): ModuleInstallResult {
        return ModuleInstallResult(
            success = true,
            output = "[Mock 模式] 已模擬安裝模組套件：\n$stagedZipPath\n- 不會修改真實 /data/adb/modules 目錄",
        )
    }

    override suspend fun resetMockState() {
        modules.value = initialModules
    }
}
