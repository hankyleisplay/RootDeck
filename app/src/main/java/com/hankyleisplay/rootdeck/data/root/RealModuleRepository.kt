package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.ModuleInstallResult
import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class RealModuleRepository(
    private val rootShell: RootShell,
    private val rootSystemRepository: RootSystemRepository,
) : ModuleRepository {

    private val modules = MutableStateFlow<List<RootModule>>(emptyList())

    override fun observeModules(): StateFlow<List<RootModule>> = modules.asStateFlow()

    override suspend fun refreshModules(): OperationResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED) {
            modules.value = emptyList()
            return OperationResult(success = false, errorMessage = "尚未取得 Root 授權")
        }

        val result = rootShell.execute(RootCommand.ListModules)
        if (!result.isSuccess) {
            return OperationResult(success = false, errorMessage = result.bestError)
        }
        modules.value = ModulePropParser.parseModulesListing(result.stdout)
        return OperationResult(success = true)
    }

    override suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): OperationResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED) {
            return OperationResult(success = false, errorMessage = "尚未取得 Root 授權")
        }
        val validId = ValidModuleId.parse(moduleId)
            ?: return OperationResult(success = false, errorMessage = "無效的模組 ID：$moduleId")

        val result = rootShell.execute(
            RootCommand.SetModuleDisabled(moduleId = validId, disabled = !enabled),
        )
        if (!result.isSuccess) {
            return OperationResult(success = false, errorMessage = result.bestError)
        }

        modules.update { list ->
            list.map { module ->
                if (module.id == moduleId) module.copy(isEnabled = enabled) else module
            }
        }
        return OperationResult(success = true)
    }

    override suspend fun setModuleMarkedForRemoval(moduleId: String, marked: Boolean): OperationResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED) {
            return OperationResult(success = false, errorMessage = "尚未取得 Root 授權")
        }
        val validId = ValidModuleId.parse(moduleId)
            ?: return OperationResult(success = false, errorMessage = "無效的模組 ID：$moduleId")

        val result = rootShell.execute(
            RootCommand.SetModuleRemove(moduleId = validId, markedForRemoval = marked),
        )
        if (!result.isSuccess) {
            return OperationResult(success = false, errorMessage = result.bestError)
        }

        modules.update { list ->
            list.map { module ->
                if (module.id == moduleId) module.copy(isMarkedForRemoval = marked) else module
            }
        }
        return OperationResult(success = true)
    }

    override suspend fun installModuleZip(stagedZipPath: String): ModuleInstallResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED) {
            return ModuleInstallResult(
                success = false,
                output = "",
                errorMessage = "尚未取得 Root 授權，無法安裝模組 ZIP",
            )
        }
        if (status.backend == RootBackend.INDETERMINATE) {
            return ModuleInstallResult(
                success = false,
                output = "",
                errorMessage = "無法判定目前實際提供 su 的 Root 後端，已停用模組 ZIP 安裝以避免送錯後端",
            )
        }
        if (status.backend == RootBackend.NONE || status.backend == RootBackend.OTHER) {
            return ModuleInstallResult(
                success = false,
                output = "",
                errorMessage = "目前 Root 方案不支援直接安裝模組 ZIP（需要 Magisk、KernelSU 或 APatch）",
            )
        }
        val validPath = ValidStagedZipPath.parse(stagedZipPath)
            ?: return ModuleInstallResult(
                success = false,
                output = "",
                errorMessage = "模組暫存路徑未通過安全驗證",
            )

        val result = rootShell.execute(
            RootCommand.InstallModuleZip(
                backend = status.backend,
                stagedZipPath = validPath,
            ),
        )
        val combinedOutput = buildString {
            if (result.stdout.isNotBlank()) append(result.stdout.trim())
            if (result.stderr.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append(result.stderr.trim())
            }
        }
        if (result.isSuccess) {
            refreshModules()
        }
        return ModuleInstallResult(
            success = result.isSuccess,
            output = combinedOutput,
            errorMessage = if (result.isSuccess) null else result.bestError,
        )
    }

    override suspend fun resetMockState() {
        refreshModules()
    }
}
