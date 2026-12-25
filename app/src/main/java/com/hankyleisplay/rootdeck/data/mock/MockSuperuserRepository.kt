package com.hankyleisplay.rootdeck.data.mock

import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MockSuperuserRepository(
    initialApps: List<SuperuserApp> = MockRootDataSource.initialSuperuserApps(),
) : SuperuserRepository {

    private val apps = MutableStateFlow(initialApps)

    override fun observeSuperuserApps(): StateFlow<List<SuperuserApp>> = apps.asStateFlow()

    override suspend fun setPolicy(packageName: String, policy: SuPolicy): Boolean {
        var found = false
        apps.update { list ->
            list.map { app ->
                if (app.packageName == packageName) {
                    found = true
                    app.copy(policy = policy)
                } else {
                    app
                }
            }
        }
        return found
    }

    override suspend fun setLogging(packageName: String, enabled: Boolean): Boolean {
        var found = false
        apps.update { list ->
            list.map { app ->
                if (app.packageName == packageName) {
                    found = true
                    app.copy(shellLoggingEnabled = enabled)
                } else {
                    app
                }
            }
        }
        return found
    }
}
