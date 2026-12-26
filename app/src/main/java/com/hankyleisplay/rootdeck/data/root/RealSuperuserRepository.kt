package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.AppIconType
import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SuperuserCapabilities
import com.hankyleisplay.rootdeck.domain.model.SuperuserNotice
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

class RealSuperuserRepository(
    private val rootShell: RootShell,
    private val rootSystemRepository: RootSystemRepository,
    private val appMetadataResolver: AppMetadataResolver,
) : SuperuserRepository {

    private val apps = MutableStateFlow<List<SuperuserApp>>(emptyList())
    private val capabilities = MutableStateFlow(SuperuserCapabilities(canModify = false))

    override fun observeSuperuserApps(): StateFlow<List<SuperuserApp>> = apps.asStateFlow()

    override fun observeCapabilities(): StateFlow<SuperuserCapabilities> = capabilities.asStateFlow()

    override suspend fun refreshPolicies(): OperationResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED) {
            apps.value = emptyList()
            capabilities.value = SuperuserCapabilities(canModify = false)
            return OperationResult(success = false, errorMessage = "尚未取得 Root 授權")
        }

        return when (status.backend) {
            RootBackend.MAGISK -> loadMagiskPolicies()
            RootBackend.KERNEL_SU -> loadKsuPolicies()
            RootBackend.APATCH -> {
                apps.value = emptyList()
                capabilities.value = SuperuserCapabilities(
                    canModify = false,
                    notice = SuperuserNotice.APATCH_READ_ONLY,
                    detailMessage = "APatch 超級使用者授權請於 APatch 管理器中調整。",
                )
                OperationResult(success = true)
            }
            RootBackend.OTHER, RootBackend.NONE -> {
                apps.value = emptyList()
                capabilities.value = SuperuserCapabilities(
                    canModify = false,
                    notice = SuperuserNotice.KSU_UNSUPPORTED,
                )
                OperationResult(success = true)
            }
        }
    }

    override suspend fun setPolicy(packageName: String, policy: SuPolicy): OperationResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED) {
            return OperationResult(success = false, errorMessage = "尚未取得 Root 授權")
        }
        if (!capabilities.value.canModify) {
            return OperationResult(
                success = false,
                errorMessage = capabilities.value.detailMessage ?: "目前的 Root 方案僅支援唯讀檢視",
            )
        }
        val targetApp = apps.value.firstOrNull { it.packageName == packageName }
            ?: return OperationResult(success = false, errorMessage = "找不到套件：$packageName")

        return when (status.backend) {
            RootBackend.MAGISK -> {
                val policyCode = if (policy == SuPolicy.ALLOW) {
                    RootCommand.UpdateMagiskPolicy.POLICY_ALLOW
                } else {
                    RootCommand.UpdateMagiskPolicy.POLICY_DENY
                }
                val result = rootShell.execute(
                    RootCommand.UpdateMagiskPolicy(uid = targetApp.uid, policyCode = policyCode),
                )
                if (!result.isSuccess) {
                    OperationResult(success = false, errorMessage = result.bestError)
                } else {
                    apps.update { list ->
                        list.map { app ->
                            if (app.packageName == packageName) app.copy(policy = policy) else app
                        }
                    }
                    OperationResult(success = true)
                }
            }
            RootBackend.KERNEL_SU -> OperationResult(
                success = false,
                errorMessage = "KernelSU CLI 尚未支援修改授權清單，請於 KernelSU 管理器中操作",
            )
            else -> OperationResult(
                success = false,
                errorMessage = "目前的 Root 方案不支援修改超級使用者權限",
            )
        }
    }

    override suspend fun setLogging(packageName: String, enabled: Boolean): OperationResult {
        val status = rootSystemRepository.observeRootStatus().value
        if (status.accessState != RootAccessState.GRANTED || status.backend != RootBackend.MAGISK) {
            return OperationResult(success = false, errorMessage = "僅 Magisk 支援修改紀錄設定")
        }
        val targetApp = apps.value.firstOrNull { it.packageName == packageName }
            ?: return OperationResult(success = false, errorMessage = "找不到套件：$packageName")
        val result = rootShell.execute(
            RootCommand.UpdateMagiskLogging(uid = targetApp.uid, logging = enabled),
        )
        if (!result.isSuccess) {
            return OperationResult(success = false, errorMessage = result.bestError)
        }
        apps.update { list ->
            list.map { app ->
                if (app.packageName == packageName) app.copy(shellLoggingEnabled = enabled) else app
            }
        }
        return OperationResult(success = true)
    }

    private suspend fun loadMagiskPolicies(): OperationResult {
        val result = rootShell.execute(RootCommand.ReadMagiskPolicies)
        if (!result.isSuccess) {
            apps.value = emptyList()
            capabilities.value = SuperuserCapabilities(
                canModify = false,
                notice = SuperuserNotice.MAGISK_DB_ERROR,
                detailMessage = result.bestError,
            )
            return OperationResult(success = false, errorMessage = result.bestError)
        }
        val rawEntries = MagiskPoliciesParser.parse(result.stdout)
        apps.value = rawEntries.map { entry -> toSuperuserApp(entry) }
        capabilities.value = SuperuserCapabilities(
            canModify = true,
            notice = SuperuserNotice.NONE,
        )
        return OperationResult(success = true)
    }

    private suspend fun loadKsuPolicies(): OperationResult {
        val result = rootShell.execute(RootCommand.ReadKsuProfiles)
        if (!result.isSuccess) {
            apps.value = emptyList()
            capabilities.value = SuperuserCapabilities(
                canModify = false,
                notice = SuperuserNotice.KSU_UNSUPPORTED,
                detailMessage = result.bestError,
            )
            return OperationResult(success = false, errorMessage = result.bestError)
        }
        val rawEntries = KsuPoliciesParser.parse(result.stdout)
        apps.value = rawEntries.map { entry -> toSuperuserApp(entry) }
        capabilities.value = SuperuserCapabilities(
            canModify = false,
            notice = SuperuserNotice.KSU_READ_ONLY,
            detailMessage = null,
        )
        return OperationResult(success = true)
    }

    private fun toSuperuserApp(entry: RawPolicyEntry): SuperuserApp {
        val resolved = appMetadataResolver.resolveForUid(entry.uid, entry.packageName)
        return SuperuserApp(
            uid = entry.uid,
            packageName = resolved.packageName,
            appName = resolved.appName,
            policy = entry.policy,
            iconType = inferAppIconType(resolved.packageName, resolved.appName),
            requestCount = 0,
            lastActionTimeLabel = if (entry.until > 0L) "限時" else "常駐",
            shellLoggingEnabled = entry.logging,
        )
    }

    private fun inferAppIconType(pkg: String, name: String): AppIconType {
        val text = "$pkg $name".lowercase(Locale.ROOT)
        return when {
            text.contains("termux") || text.contains("shell") || text.contains("terminal") -> AppIconType.TERMINAL
            text.contains("backup") -> AppIconType.BACKUP
            text.contains("explorer") || text.contains("file") -> AppIconType.FOLDER
            text.contains("kernel") -> AppIconType.SPEED
            text.contains("adaway") || text.contains("guard") || text.contains("shield") -> AppIconType.SHIELD
            text.contains("net") || text.contains("vpn") -> AppIconType.NETWORK
            else -> AppIconType.TUNE
        }
    }
}
