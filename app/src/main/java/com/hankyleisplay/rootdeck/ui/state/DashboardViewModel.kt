package com.hankyleisplay.rootdeck.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionResult
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val rootStatus: RootStatus,
    val deviceInfo: DeviceInfo,
    val systemIntegrity: SystemIntegrity,
    val enabledModulesCount: Int,
    val totalModulesCount: Int,
    val grantedAppsCount: Int,
    val pendingQuickAction: QuickActionType? = null,
    val isRefreshing: Boolean = false,
)

sealed interface DashboardEvent {
    data object Refreshed : DashboardEvent
    data class QuickActionDone(val result: QuickActionResult) : DashboardEvent
}

class DashboardViewModel(
    private val rootSystemRepository: RootSystemRepository,
    moduleRepository: ModuleRepository,
    superuserRepository: SuperuserRepository,
) : ViewModel() {

    private val pendingQuickAction = MutableStateFlow<QuickActionType?>(null)
    private val isRefreshing = MutableStateFlow(false)

    private val _events = MutableSharedFlow<DashboardEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<DashboardEvent> = _events.asSharedFlow()

    private val countsFlow = combine(
        moduleRepository.observeModules(),
        superuserRepository.observeSuperuserApps(),
    ) { modules, apps ->
        Triple(
            modules.count { it.isEnabled },
            modules.size,
            apps.count { it.policy == SuPolicy.ALLOW },
        )
    }

    private val systemFlow = combine(
        rootSystemRepository.observeRootStatus(),
        rootSystemRepository.observeDeviceInfo(),
        rootSystemRepository.observeSystemIntegrity(),
    ) { status, device, integrity ->
        Triple(status, device, integrity)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        systemFlow,
        countsFlow,
        pendingQuickAction,
        isRefreshing,
    ) { (status, device, integrity), (enabledModules, totalModules, grantedApps), pendingAction, refreshing ->
        DashboardUiState(
            rootStatus = status,
            deviceInfo = device,
            systemIntegrity = integrity,
            enabledModulesCount = enabledModules,
            totalModulesCount = totalModules,
            grantedAppsCount = grantedApps,
            pendingQuickAction = pendingAction,
            isRefreshing = refreshing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = DashboardUiState(
            rootStatus = rootSystemRepository.observeRootStatus().value,
            deviceInfo = rootSystemRepository.observeDeviceInfo().value,
            systemIntegrity = rootSystemRepository.observeSystemIntegrity().value,
            enabledModulesCount = moduleRepository.observeModules().value.count { it.isEnabled },
            totalModulesCount = moduleRepository.observeModules().value.size,
            grantedAppsCount = superuserRepository.observeSuperuserApps().value.count { it.policy == SuPolicy.ALLOW },
        ),
    )

    fun refresh() {
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                rootSystemRepository.refreshStatus()
                _events.tryEmit(DashboardEvent.Refreshed)
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun requestQuickAction(action: QuickActionType) {
        pendingQuickAction.value = action
    }

    fun dismissQuickAction() {
        pendingQuickAction.value = null
    }

    fun confirmQuickAction() {
        val action = pendingQuickAction.value ?: return
        pendingQuickAction.value = null
        viewModelScope.launch {
            val result = rootSystemRepository.executeQuickAction(action)
            _events.tryEmit(DashboardEvent.QuickActionDone(result))
        }
    }

    companion object {
        fun factory(
            rootSystemRepository: RootSystemRepository,
            moduleRepository: ModuleRepository,
            superuserRepository: SuperuserRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DashboardViewModel(
                    rootSystemRepository = rootSystemRepository,
                    moduleRepository = moduleRepository,
                    superuserRepository = superuserRepository,
                ) as T
            }
        }
    }
}
