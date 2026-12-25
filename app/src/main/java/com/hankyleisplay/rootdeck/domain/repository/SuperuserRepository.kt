package com.hankyleisplay.rootdeck.domain.repository

import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import kotlinx.coroutines.flow.StateFlow

interface SuperuserRepository {
    fun observeSuperuserApps(): StateFlow<List<SuperuserApp>>
    suspend fun setPolicy(packageName: String, policy: SuPolicy): Boolean
    suspend fun setLogging(packageName: String, enabled: Boolean): Boolean
}
