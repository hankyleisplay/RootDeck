package com.hankyleisplay.rootdeck.domain.repository

import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SuperuserCapabilities
import kotlinx.coroutines.flow.StateFlow

interface SuperuserRepository {
    fun observeSuperuserApps(): StateFlow<List<SuperuserApp>>
    fun observeCapabilities(): StateFlow<SuperuserCapabilities>
    suspend fun refreshPolicies(): OperationResult
    suspend fun setPolicy(packageName: String, policy: SuPolicy): OperationResult
    suspend fun setLogging(packageName: String, enabled: Boolean): OperationResult
}
