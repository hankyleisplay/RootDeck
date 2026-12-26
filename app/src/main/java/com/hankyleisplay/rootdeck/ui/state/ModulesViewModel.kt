package com.hankyleisplay.rootdeck.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hankyleisplay.rootdeck.domain.model.ModuleFilter
import com.hankyleisplay.rootdeck.domain.model.ModuleInstallResult
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.model.filterModules
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ModuleInstallUiState {
    data object Idle : ModuleInstallUiState
    data class Installing(val fileName: String) : ModuleInstallUiState
    data class Completed(val fileName: String, val result: ModuleInstallResult) : ModuleInstallUiState
}

data class ModulesUiState(
    val allModules: List<RootModule>,
    val filteredModules: List<RootModule>,
    val searchQuery: String = "",
    val selectedFilter: ModuleFilter = ModuleFilter.ALL,
    val selectedModuleDetail: RootModule? = null,
    val pendingRemoveModule: RootModule? = null,
    val showInstallZipNotice: Boolean = false,
    val installUiState: ModuleInstallUiState = ModuleInstallUiState.Idle,
    val rootAccessState: RootAccessState = RootAccessState.CHECKING,
    val rootBackend: com.hankyleisplay.rootdeck.domain.model.RootBackend = com.hankyleisplay.rootdeck.domain.model.RootBackend.NONE,
) {
    val totalCount: Int get() = allModules.size
    val enabledCount: Int get() = allModules.count { it.isEnabled }
    val disabledCount: Int get() = allModules.count { !it.isEnabled }
    val canInstallZip: Boolean
        get() = rootAccessState == RootAccessState.MOCK || (
            rootAccessState == RootAccessState.GRANTED &&
                (
                    rootBackend == com.hankyleisplay.rootdeck.domain.model.RootBackend.MAGISK ||
                        rootBackend == com.hankyleisplay.rootdeck.domain.model.RootBackend.KERNEL_SU ||
                        rootBackend == com.hankyleisplay.rootdeck.domain.model.RootBackend.APATCH
                    )
            )
}

sealed interface ModuleUiEvent {
    data class Toggled(val moduleName: String, val enabled: Boolean) : ModuleUiEvent
    data class RemoveFlagChanged(val moduleName: String, val marked: Boolean) : ModuleUiEvent
    data class Error(val message: String) : ModuleUiEvent
}

class ModulesViewModel(
    private val moduleRepository: ModuleRepository,
    rootSystemRepository: RootSystemRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(ModuleFilter.ALL)
    private val selectedModuleId = MutableStateFlow<String?>(null)
    private val pendingRemoveModuleId = MutableStateFlow<String?>(null)
    private val showInstallZipNotice = MutableStateFlow(false)
    private val installUiState = MutableStateFlow<ModuleInstallUiState>(ModuleInstallUiState.Idle)

    private val _events = MutableSharedFlow<ModuleUiEvent>(extraBufferCapacity = 6)
    val events: SharedFlow<ModuleUiEvent> = _events.asSharedFlow()

    private val dialogStateFlow = combine(
        selectedModuleId,
        pendingRemoveModuleId,
        showInstallZipNotice,
        installUiState,
    ) { detailId, removeId, showNotice, installState ->
        DialogSelection(detailId, removeId, showNotice, installState)
    }

    private data class DialogSelection(
        val detailId: String?,
        val removeId: String?,
        val showNotice: Boolean,
        val installState: ModuleInstallUiState,
    )

    val uiState: StateFlow<ModulesUiState> = combine(
        moduleRepository.observeModules(),
        searchQuery,
        selectedFilter,
        dialogStateFlow,
        rootSystemRepository.observeRootStatus(),
    ) { modules, query, filter, dialog, status ->
        ModulesUiState(
            allModules = modules,
            filteredModules = filterModules(modules = modules, query = query, filter = filter),
            searchQuery = query,
            selectedFilter = filter,
            selectedModuleDetail = dialog.detailId?.let { id -> modules.firstOrNull { it.id == id } },
            pendingRemoveModule = dialog.removeId?.let { id -> modules.firstOrNull { it.id == id } },
            showInstallZipNotice = dialog.showNotice,
            installUiState = dialog.installState,
            rootAccessState = status.accessState,
            rootBackend = status.backend,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ModulesUiState(
            allModules = moduleRepository.observeModules().value,
            filteredModules = moduleRepository.observeModules().value,
            rootAccessState = rootSystemRepository.observeRootStatus().value.accessState,
            rootBackend = rootSystemRepository.observeRootStatus().value.backend,
        ),
    )

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelect(filter: ModuleFilter) {
        selectedFilter.value = filter
    }

    fun onToggleModule(moduleId: String, enabled: Boolean) {
        viewModelScope.launch {
            val moduleName = moduleRepository.observeModules().value
                .firstOrNull { it.id == moduleId }?.name ?: moduleId
            val result = moduleRepository.setModuleEnabled(moduleId, enabled)
            if (result.success) {
                _events.tryEmit(ModuleUiEvent.Toggled(moduleName = moduleName, enabled = enabled))
            } else {
                _events.tryEmit(ModuleUiEvent.Error(result.errorMessage ?: "無法切換模組狀態"))
            }
        }
    }

    fun onRequestRemoveModule(moduleId: String) {
        pendingRemoveModuleId.value = moduleId
    }

    fun onDismissRemoveModule() {
        pendingRemoveModuleId.value = null
    }

    fun onConfirmRemoveModule() {
        val moduleId = pendingRemoveModuleId.value ?: return
        pendingRemoveModuleId.value = null
        viewModelScope.launch {
            val moduleName = moduleRepository.observeModules().value
                .firstOrNull { it.id == moduleId }?.name ?: moduleId
            val result = moduleRepository.setModuleMarkedForRemoval(moduleId, marked = true)
            if (result.success) {
                _events.tryEmit(ModuleUiEvent.RemoveFlagChanged(moduleName = moduleName, marked = true))
            } else {
                _events.tryEmit(ModuleUiEvent.Error(result.errorMessage ?: "無法標記移除模組"))
            }
        }
    }

    fun onUndoRemoveModule(moduleId: String) {
        viewModelScope.launch {
            val moduleName = moduleRepository.observeModules().value
                .firstOrNull { it.id == moduleId }?.name ?: moduleId
            val result = moduleRepository.setModuleMarkedForRemoval(moduleId, marked = false)
            if (result.success) {
                _events.tryEmit(ModuleUiEvent.RemoveFlagChanged(moduleName = moduleName, marked = false))
            } else {
                _events.tryEmit(ModuleUiEvent.Error(result.errorMessage ?: "無法取消移除標記"))
            }
        }
    }

    fun onInstallModuleZip(
        stagedZipPath: String,
        displayName: String,
        onCleanup: () -> Unit = {},
    ) {
        viewModelScope.launch {
            installUiState.value = ModuleInstallUiState.Installing(displayName)
            try {
                val result = moduleRepository.installModuleZip(stagedZipPath)
                installUiState.value = ModuleInstallUiState.Completed(displayName, result)
            } finally {
                onCleanup()
            }
        }
    }

    fun onDismissInstallDialog() {
        if (installUiState.value !is ModuleInstallUiState.Installing) {
            installUiState.value = ModuleInstallUiState.Idle
        }
    }

    fun onShowInstallError(message: String) {
        _events.tryEmit(ModuleUiEvent.Error(message))
    }

    fun onSelectModuleDetail(moduleId: String) {
        selectedModuleId.value = moduleId
    }

    fun onDismissDetail() {
        selectedModuleId.value = null
    }

    fun onOpenInstallZipNotice() {
        showInstallZipNotice.value = true
    }

    fun onDismissInstallZipNotice() {
        showInstallZipNotice.value = false
    }

    companion object {
        fun factory(
            moduleRepository: ModuleRepository,
            rootSystemRepository: RootSystemRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ModulesViewModel(moduleRepository, rootSystemRepository) as T
            }
        }
    }
}
