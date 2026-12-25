package com.hankyleisplay.rootdeck.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hankyleisplay.rootdeck.domain.model.ModuleFilter
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.model.filterModules
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ModulesUiState(
    val allModules: List<RootModule>,
    val filteredModules: List<RootModule>,
    val searchQuery: String = "",
    val selectedFilter: ModuleFilter = ModuleFilter.ALL,
    val selectedModuleDetail: RootModule? = null,
    val showInstallZipNotice: Boolean = false,
) {
    val totalCount: Int get() = allModules.size
    val enabledCount: Int get() = allModules.count { it.isEnabled }
    val disabledCount: Int get() = allModules.count { !it.isEnabled }
}

data class ModuleToggleEvent(
    val moduleName: String,
    val enabled: Boolean,
)

class ModulesViewModel(
    private val moduleRepository: ModuleRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(ModuleFilter.ALL)
    private val selectedModuleId = MutableStateFlow<String?>(null)
    private val showInstallZipNotice = MutableStateFlow(false)

    private val _events = MutableSharedFlow<ModuleToggleEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ModuleToggleEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ModulesUiState> = combine(
        moduleRepository.observeModules(),
        searchQuery,
        selectedFilter,
        selectedModuleId,
        showInstallZipNotice,
    ) { modules, query, filter, detailId, showNotice ->
        ModulesUiState(
            allModules = modules,
            filteredModules = filterModules(modules = modules, query = query, filter = filter),
            searchQuery = query,
            selectedFilter = filter,
            selectedModuleDetail = detailId?.let { id -> modules.firstOrNull { it.id == id } },
            showInstallZipNotice = showNotice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ModulesUiState(
            allModules = moduleRepository.observeModules().value,
            filteredModules = moduleRepository.observeModules().value,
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
                .firstOrNull { it.id == moduleId }?.name
            val updated = moduleRepository.setModuleEnabled(moduleId, enabled)
            if (updated && moduleName != null) {
                _events.tryEmit(ModuleToggleEvent(moduleName = moduleName, enabled = enabled))
            }
        }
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
        fun factory(moduleRepository: ModuleRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ModulesViewModel(moduleRepository) as T
                }
            }
    }
}
