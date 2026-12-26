package com.hankyleisplay.rootdeck.data.mock

import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SuperuserCapabilities
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MockSuperuserRepository(
    initialApps: List<SuperuserApp> = MockRootDataSource.initialSuperuserApps(),
) : SuperuserRepository {

    private val apps = MutableStateFlow(initialApps)
    private val capabilities = MutableStateFlow(SuperuserCapabilities(canModify = true))

    override fun observeSuperuserApps(): StateFlow<List<SuperuserApp>> = apps.asStateFlow()

    override fun observeCapabilities(): StateFlow<SuperuserCapabilities> = capabilities.asStateFlow()

    override suspend fun refreshPolicies(): OperationResult = OperationResult(success = true)

    override suspend fun setPolicy(packageName: String, policy: SuPolicy): OperationResult {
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
        return if (found) {
            OperationResult(success = true)
        } else {
            OperationResult(success = false, errorMessage = "找不到套件：$packageName")
        }
    }

    override suspend fun setLogging(packageName: String, enabled: Boolean): OperationResult {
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
        return if (found) {
            OperationResult(success = true)
        } else {
            OperationResult(success = false, errorMessage = "找不到套件：$packageName")
        }
    }
}
