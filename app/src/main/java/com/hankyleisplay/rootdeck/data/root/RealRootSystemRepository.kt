package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionResult
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RealRootSystemRepository(
    private val rootShell: RootShell,
    private val deviceInfoProvider: DeviceInfoProvider,
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
) : RootSystemRepository {

    private val rootStatus = MutableStateFlow(
        RootStatus(
            isRooted = false,
            backend = RootBackend.NONE,
            backendVersion = "—",
            suVersion = "—",
            workingMode = "—",
            lastCheckedEpochMs = clockEpochMs(),
            accessState = RootAccessState.CHECKING,
        ),
    )

    private val deviceInfo = MutableStateFlow(deviceInfoProvider.readDeviceInfo(selinuxMode = "Unknown"))

    private val systemIntegrity = MutableStateFlow(
        SystemIntegrity(
            basicIntegrity = false,
            deviceIntegrity = false,
            strongIntegrity = false,
            zygiskActive = false,
            selinuxEnforcing = false,
            denyListActive = false,
            playIntegrityChecked = false,
        ),
    )

    override fun observeRootStatus(): StateFlow<RootStatus> = rootStatus.asStateFlow()

    override fun observeDeviceInfo(): StateFlow<DeviceInfo> = deviceInfo.asStateFlow()

    override fun observeSystemIntegrity(): StateFlow<SystemIntegrity> = systemIntegrity.asStateFlow()

    override suspend fun refreshStatus(): RootStatus {
        val now = clockEpochMs()
        deviceInfo.value = deviceInfoProvider.readDeviceInfo(selinuxMode = deviceInfo.value.selinuxMode)

        val probe = rootShell.probeSuAvailability()
        if (probe.accessState != RootAccessState.GRANTED) {
            val status = RootStatus(
                isRooted = false,
                backend = RootBackend.NONE,
                backendVersion = "—",
                suVersion = "—",
                workingMode = "—",
                lastCheckedEpochMs = now,
                accessState = probe.accessState,
                errorMessage = if (probe.accessState == RootAccessState.DENIED) {
                    probe.result.bestError
                } else {
                    probe.result.errorMessage
                },
            )
            rootStatus.value = status
            deviceInfo.value = deviceInfoProvider.readDeviceInfo(selinuxMode = "Unknown")
            systemIntegrity.value = SystemIntegrity(
                basicIntegrity = false,
                deviceIntegrity = false,
                strongIntegrity = false,
                zygiskActive = false,
                selinuxEnforcing = false,
                denyListActive = false,
                playIntegrityChecked = false,
            )
            return status
        }

        val (backend, version, workingMode, suVersion) = detectBackend(probe.result.stdout)
        val enforceRes = rootShell.execute(RootCommand.GetEnforce)
        val selinuxMode = enforceRes.stdout.lineSequence().firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() } ?: "Unknown"
        val selinuxEnforcing = selinuxMode.equals("Enforcing", ignoreCase = true)

        val zygiskRes = rootShell.execute(RootCommand.CheckZygiskStatus)
        val zygiskActive = zygiskRes.isSuccess && zygiskRes.stdout.contains("ACTIVE=1")

        val denyRes = rootShell.execute(RootCommand.CheckDenyListStatus)
        val denyListActive = denyRes.isSuccess && (
            denyRes.stdout.contains("enabled", ignoreCase = true) ||
                denyRes.stdout.contains("enforced", ignoreCase = true) ||
                denyRes.stdout.contains("Shamiko active", ignoreCase = true)
            )

        val status = RootStatus(
            isRooted = true,
            backend = backend,
            backendVersion = version,
            suVersion = suVersion,
            workingMode = workingMode,
            lastCheckedEpochMs = now,
            accessState = RootAccessState.GRANTED,
            errorMessage = null,
        )
        rootStatus.value = status
        deviceInfo.value = deviceInfoProvider.readDeviceInfo(selinuxMode = selinuxMode)
        systemIntegrity.value = SystemIntegrity(
            basicIntegrity = false,
            deviceIntegrity = false,
            strongIntegrity = false,
            zygiskActive = zygiskActive,
            selinuxEnforcing = selinuxEnforcing,
            denyListActive = denyListActive,
            playIntegrityChecked = false,
        )
        return status
    }

    override suspend fun executeQuickAction(action: QuickActionType): QuickActionResult {
        val now = clockEpochMs()
        if (rootStatus.value.accessState != RootAccessState.GRANTED) {
            return QuickActionResult(
                action = action,
                executedInMockMode = false,
                timestampEpochMs = now,
                success = false,
                errorMessage = "尚未取得 Root 授權，無法執行系統操作",
            )
        }
        val command = when (action) {
            QuickActionType.REBOOT -> RootCommand.Reboot
            QuickActionType.SOFT_REBOOT -> RootCommand.SoftReboot
            QuickActionType.RECOVERY -> RootCommand.RebootRecovery
            QuickActionType.BOOTLOADER -> RootCommand.RebootBootloader
        }
        val result = rootShell.execute(command)
        return QuickActionResult(
            action = action,
            executedInMockMode = false,
            timestampEpochMs = now,
            success = result.isSuccess,
            errorMessage = if (result.isSuccess) null else result.bestError,
        )
    }

    private data class BackendInfo(
        val backend: RootBackend,
        val version: String,
        val workingMode: String,
        val suVersion: String,
    )

    private suspend fun detectBackend(idStdout: String): BackendInfo {
        val ksuRes = rootShell.execute(RootCommand.DetectKsuVersion)
        if (ksuRes.isSuccess) {
            val lines = ksuRes.stdout.lines().map { it.trim() }.filter { it.isNotBlank() }
            val verLine = lines.firstOrNull { !it.startsWith("KSU_") } ?: "Detected"
            return BackendInfo(
                backend = RootBackend.KERNEL_SU,
                version = verLine,
                workingMode = if (ksuRes.stdout.contains("KSU_BIN")) "ksud CLI" else "/data/adb/ksu",
                suVersion = verLine.substringBefore(" "),
            )
        }

        val apatchRes = rootShell.execute(RootCommand.DetectApatchVersion)
        if (apatchRes.isSuccess) {
            val lines = apatchRes.stdout.lines().map { it.trim() }.filter { it.isNotBlank() }
            val verLine = lines.firstOrNull { !it.startsWith("APATCH_") } ?: "Detected"
            return BackendInfo(
                backend = RootBackend.APATCH,
                version = verLine,
                workingMode = if (apatchRes.stdout.contains("APATCH_BIN")) "apd CLI" else "/data/adb/ap",
                suVersion = verLine.substringBefore(" "),
            )
        }

        val magiskRes = rootShell.execute(RootCommand.DetectMagiskVersion)
        if (magiskRes.isSuccess) {
            val lines = magiskRes.stdout.lines().map { it.trim() }.filter { it.isNotBlank() }
            val verName = lines.getOrNull(0) ?: "Detected"
            val verCode = lines.getOrNull(1)
            val fullVersion = if (verCode != null) "$verName ($verCode)" else verName
            return BackendInfo(
                backend = RootBackend.MAGISK,
                version = fullVersion,
                workingMode = "Magisk su",
                suVersion = verName,
            )
        }

        val fallback = idStdout.trim().takeIf { it.isNotBlank() } ?: "uid=0"
        return BackendInfo(
            backend = RootBackend.OTHER,
            version = "su",
            workingMode = fallback.take(28),
            suVersion = "su",
        )
    }
}
