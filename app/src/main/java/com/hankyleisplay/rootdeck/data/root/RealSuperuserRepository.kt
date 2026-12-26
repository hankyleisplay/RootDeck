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
                apps.value = listOf(createSelfGrantedEntry())
                capabilities.value = SuperuserCapabilities(
                    canModify = false,
                    notice = SuperuserNotice.APATCH_READ_ONLY,
                )
                OperationResult(success = true)
            }
            RootBackend.INDETERMINATE -> {
                apps.value = listOf(createSelfGrantedEntry())
                capabilities.value = SuperuserCapabilities(
                    canModify = false,
                    notice = SuperuserNotice.BACKEND_INDETERMINATE,
                    diagnostics = status.diagnostics,
                )
                OperationResult(success = true)
            }
            RootBackend.OTHER, RootBackend.NONE -> {
                apps.value = listOf(createSelfGrantedEntry())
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
                errorMessage = "KernelSU 授權清單目前為唯讀模式，請於 KernelSU 管理器中修改",
            )
            RootBackend.INDETERMINATE -> OperationResult(
                success = false,
                errorMessage = "無法判定目前 Root 後端，已停用授權修改",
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
            apps.value = listOf(createSelfGrantedEntry())
            capabilities.value = SuperuserCapabilities(
                canModify = false,
                notice = SuperuserNotice.MAGISK_DB_ERROR,
                diagnostics = result.bestError,
            )
            return OperationResult(success = false, errorMessage = result.bestError)
        }
        val rawEntries = MagiskPoliciesParser.parse(result.stdout)
        val resolvedList = ensureSelfIncluded(rawEntries.map { entry -> toSuperuserApp(entry) })
        apps.value = resolvedList
        capabilities.value = SuperuserCapabilities(
            canModify = true,
            notice = SuperuserNotice.NONE,
        )
        return OperationResult(success = true)
    }

    /**
     * KernelSU-Next v3.4+ exposes `ksud profile get <package>` (JSON via KSU_IOCTL_GET_APP_PROFILE),
     * and does NOT have `profile list` or `allowlist list`.
     * We first probe `ksud profile get <self>`; if supported, we query installed app packages in
     * validated batches of 60 (prioritizing user apps, capped at 300). If the installed `ksud` build
     * lacks `profile get`, we degrade gracefully with a concise Traditional Chinese notice and
     * include RootDeck itself so the granted count is never falsely shown as 0.
     */
    private suspend fun loadKsuPolicies(): OperationResult {
        val selfPkgName = appMetadataResolver.selfPackageName()
        val selfValidPkg = ValidPackageName.parse(selfPkgName)
        if (selfValidPkg == null) {
            apps.value = listOf(createSelfGrantedEntry())
            capabilities.value = SuperuserCapabilities(
                canModify = false,
                notice = SuperuserNotice.KSU_UNSUPPORTED,
                diagnostics = "Invalid self package name: $selfPkgName",
            )
            return OperationResult(success = true)
        }

        val probeRes = rootShell.execute(RootCommand.KsuProfileGet(selfValidPkg))
        val selfProfile = if (probeRes.isSuccess) {
            KsuProfileParser.parseSingleProfileJson(probeRes.stdout, fallbackPackage = selfPkgName)
        } else {
            null
        }

        if (selfProfile == null) {
            apps.value = listOf(createSelfGrantedEntry())
            capabilities.value = SuperuserCapabilities(
                canModify = false,
                notice = SuperuserNotice.KSU_UNSUPPORTED,
                diagnostics = probeRes.bestError.takeIf { it.isNotBlank() }
                    ?: "ksud profile get did not return valid JSON",
            )
            return OperationResult(success = true)
        }

        val installedPackages = appMetadataResolver.getInstalledPackages()
            .filter { it.uid >= 10000 || it.packageName == selfPkgName }
            .sortedWith(
                compareByDescending<InstalledPackageInfo> { it.packageName == selfPkgName }
                    .thenBy { it.isSystemApp }
                    .thenBy { it.packageName },
            )
            .mapNotNull { ValidPackageName.parse(it.packageName) }
            .distinct()
            .take(MAX_KSU_QUERY_PACKAGES)

        val candidates = if (installedPackages.isEmpty()) listOf(selfValidPkg) else installedPackages
        val allRecords = mutableListOf<KsuProfileRecord>()
        var batchError: String? = null

        candidates.chunked(KSU_BATCH_SIZE).forEach { chunk ->
            val batchRes = rootShell.execute(RootCommand.KsuProfileGetBatch(chunk))
            if (batchRes.isSuccess) {
                allRecords.addAll(KsuProfileParser.parseBatchOutput(batchRes.stdout))
            } else if (batchError == null) {
                batchError = batchRes.bestError
            }
        }

        if (allRecords.none { it.packageName == selfPkgName }) {
            allRecords.add(selfProfile.copy(allowSu = true, stored = true))
        }

        val policyEntries = KsuProfileParser.toPolicyEntries(allRecords)
        apps.value = ensureSelfIncluded(policyEntries.map { entry -> toSuperuserApp(entry) })
        capabilities.value = SuperuserCapabilities(
            canModify = false,
            notice = SuperuserNotice.KSU_READ_ONLY,
            diagnostics = batchError,
        )
        return OperationResult(success = true)
    }

    private fun ensureSelfIncluded(list: List<SuperuserApp>): List<SuperuserApp> {
        val selfPkg = appMetadataResolver.selfPackageName()
        return if (list.any { it.packageName == selfPkg }) {
            list
        } else {
            listOf(createSelfGrantedEntry()) + list
        }
    }

    private fun createSelfGrantedEntry(): SuperuserApp {
        val selfUid = appMetadataResolver.selfUid().coerceAtLeast(0)
        val selfPkg = appMetadataResolver.selfPackageName()
        val resolved = appMetadataResolver.resolveForUid(selfUid, selfPkg)
        return SuperuserApp(
            uid = selfUid,
            packageName = resolved.packageName,
            appName = resolved.appName,
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.SHIELD,
            requestCount = 0,
            lastActionTimeLabel = "已授權",
            shellLoggingEnabled = true,
        )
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

    companion object {
        const val KSU_BATCH_SIZE = 60
        const val MAX_KSU_QUERY_PACKAGES = 300
    }
}
