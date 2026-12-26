package com.hankyleisplay.rootdeck.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SuperuserCapabilities
import com.hankyleisplay.rootdeck.domain.model.filterSuperuserApps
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

data class SuperuserUiState(
    val allApps: List<SuperuserApp>,
    val filteredApps: List<SuperuserApp>,
    val selectedPolicyTab: SuPolicy = SuPolicy.ALLOW,
    val searchQuery: String = "",
    val capabilities: SuperuserCapabilities = SuperuserCapabilities(),
    val rootAccessState: RootAccessState = RootAccessState.CHECKING,
) {
    val allowedCount: Int get() = allApps.count { it.policy == SuPolicy.ALLOW }
    val deniedCount: Int get() = allApps.count { it.policy == SuPolicy.DENY }
}

sealed interface SuperuserUiEvent {
    data class PolicyChanged(
        val packageName: String,
        val appName: String,
        val previousPolicy: SuPolicy,
        val newPolicy: SuPolicy,
    ) : SuperuserUiEvent

    data class Error(val message: String) : SuperuserUiEvent
}

class SuperuserViewModel(
    private val superuserRepository: SuperuserRepository,
    rootSystemRepository: RootSystemRepository,
) : ViewModel() {

    private val selectedPolicyTab = MutableStateFlow(SuPolicy.ALLOW)
    private val searchQuery = MutableStateFlow("")

    private val _events = MutableSharedFlow<SuperuserUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SuperuserUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SuperuserUiState> = combine(
        superuserRepository.observeSuperuserApps(),
        selectedPolicyTab,
        searchQuery,
        superuserRepository.observeCapabilities(),
        rootSystemRepository.observeRootStatus(),
    ) { apps, tab, query, caps, status ->
        SuperuserUiState(
            allApps = apps,
            filteredApps = filterSuperuserApps(
                apps = apps,
                policyFilter = tab,
                query = query,
            ),
            selectedPolicyTab = tab,
            searchQuery = query,
            capabilities = caps,
            rootAccessState = status.accessState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SuperuserUiState(
            allApps = superuserRepository.observeSuperuserApps().value,
            filteredApps = filterSuperuserApps(
                apps = superuserRepository.observeSuperuserApps().value,
                policyFilter = SuPolicy.ALLOW,
                query = "",
            ),
            capabilities = superuserRepository.observeCapabilities().value,
            rootAccessState = rootSystemRepository.observeRootStatus().value.accessState,
        ),
    )

    fun onPolicyTabSelect(policy: SuPolicy) {
        selectedPolicyTab.value = policy
    }

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    fun onTogglePolicy(packageName: String, allow: Boolean) {
        viewModelScope.launch {
            val current = superuserRepository.observeSuperuserApps().value
                .firstOrNull { it.packageName == packageName } ?: return@launch
            val newPolicy = if (allow) SuPolicy.ALLOW else SuPolicy.DENY
            if (current.policy == newPolicy) return@launch
            val result = superuserRepository.setPolicy(packageName, newPolicy)
            if (result.success) {
                _events.tryEmit(
                    SuperuserUiEvent.PolicyChanged(
                        packageName = current.packageName,
                        appName = current.appName,
                        previousPolicy = current.policy,
                        newPolicy = newPolicy,
                    ),
                )
            } else {
                _events.tryEmit(
                    SuperuserUiEvent.Error(result.errorMessage ?: "無法更新超級使用者權限"),
                )
            }
        }
    }

    fun undoPolicyChange(packageName: String, previousPolicy: SuPolicy) {
        viewModelScope.launch {
            val result = superuserRepository.setPolicy(packageName, previousPolicy)
            if (!result.success) {
                _events.tryEmit(
                    SuperuserUiEvent.Error(result.errorMessage ?: "無法復原權限變更"),
                )
            }
        }
    }

    fun onToggleLogging(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            val result = superuserRepository.setLogging(packageName, enabled)
            if (!result.success) {
                _events.tryEmit(
                    SuperuserUiEvent.Error(result.errorMessage ?: "無法更新紀錄設定"),
                )
            }
        }
    }

    companion object {
        fun factory(
            superuserRepository: SuperuserRepository,
            rootSystemRepository: RootSystemRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SuperuserViewModel(superuserRepository, rootSystemRepository) as T
            }
        }
    }
}
