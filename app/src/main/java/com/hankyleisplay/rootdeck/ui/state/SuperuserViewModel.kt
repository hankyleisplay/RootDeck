package com.hankyleisplay.rootdeck.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.filterSuperuserApps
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
) {
    val allowedCount: Int get() = allApps.count { it.policy == SuPolicy.ALLOW }
    val deniedCount: Int get() = allApps.count { it.policy == SuPolicy.DENY }
}

data class PolicyChangeEvent(
    val packageName: String,
    val appName: String,
    val previousPolicy: SuPolicy,
    val newPolicy: SuPolicy,
)

class SuperuserViewModel(
    private val superuserRepository: SuperuserRepository,
) : ViewModel() {

    private val selectedPolicyTab = MutableStateFlow(SuPolicy.ALLOW)
    private val searchQuery = MutableStateFlow("")

    private val _events = MutableSharedFlow<PolicyChangeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PolicyChangeEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SuperuserUiState> = combine(
        superuserRepository.observeSuperuserApps(),
        selectedPolicyTab,
        searchQuery,
    ) { apps, tab, query ->
        SuperuserUiState(
            allApps = apps,
            filteredApps = filterSuperuserApps(
                apps = apps,
                policyFilter = tab,
                query = query,
            ),
            selectedPolicyTab = tab,
            searchQuery = query,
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
            val changed = superuserRepository.setPolicy(packageName, newPolicy)
            if (changed) {
                _events.tryEmit(
                    PolicyChangeEvent(
                        packageName = current.packageName,
                        appName = current.appName,
                        previousPolicy = current.policy,
                        newPolicy = newPolicy,
                    ),
                )
            }
        }
    }

    fun undoPolicyChange(packageName: String, previousPolicy: SuPolicy) {
        viewModelScope.launch {
            superuserRepository.setPolicy(packageName, previousPolicy)
        }
    }

    fun onToggleLogging(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            superuserRepository.setLogging(packageName, enabled)
        }
    }

    companion object {
        fun factory(superuserRepository: SuperuserRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SuperuserViewModel(superuserRepository) as T
                }
            }
    }
}
