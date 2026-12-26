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
    private val appMetadataResolver: AppMetadataResolver,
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
            accessState = RootAccessState.NEEDS_REQUEST,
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

    override suspend fun preCheckStartup(everGranted: Boolean, previouslyDenied: Boolean): RootStatus {
        val now = clockEpochMs()
        deviceInfo.value = deviceInfoProvider.readDeviceInfo(selinuxMode = "Unknown")
        val managers = appMetadataResolver.detectInstalledRootManagers()
        val managerHint = pickPrimaryManagerHint(managers)

        if (previouslyDenied) {
            val status = RootStatus(
                isRooted = false,
                backend = RootBackend.NONE,
                backendVersion = "—",
                suVersion = "—",
                workingMode = "—",
                lastCheckedEpochMs = now,
                accessState = RootAccessState.DENIED,
                detectedManagerHint = managerHint,
            )
            rootStatus.value = status
            return status
        }

        if (everGranted) {
            return refreshStatus()
        }

        // First launch: do NOT blindly fire `su -c id` without user intent.
        // If no `su` binary is visible and KernelSU / APatch Manager is installed (without Magisk),
        // guide the user directly to the manager because those backends typically hide `su` from
        // unauthorized apps instead of showing a popup dialog.
        val suVisible = rootShell.hasVisibleSuBinary()
        val initialState = if (!suVisible &&
            RootBackend.MAGISK !in managers &&
            (RootBackend.KERNEL_SU in managers || RootBackend.APATCH in managers)
        ) {
            RootAccessState.MANAGER_GRANT_REQUIRED
        } else {
            RootAccessState.NEEDS_REQUEST
        }

        val status = RootStatus(
            isRooted = false,
            backend = RootBackend.NONE,
            backendVersion = "—",
            suVersion = "—",
            workingMode = "—",
            lastCheckedEpochMs = now,
            accessState = initialState,
            detectedManagerHint = managerHint,
        )
        rootStatus.value = status
        return status
    }

    override suspend fun requestRootAccess(): RootStatus {
        val now = clockEpochMs()
        val managers = appMetadataResolver.detectInstalledRootManagers()
        val managerHint = pickPrimaryManagerHint(managers)

        rootStatus.value = rootStatus.value.copy(
            accessState = RootAccessState.REQUESTING,
            lastCheckedEpochMs = now,
            errorMessage = null,
            detectedManagerHint = managerHint,
        )

        val probe = rootShell.requestRootAccess(timeoutMs = RootShell.REQUEST_ROOT_TIMEOUT_MS)
        return finalizeProbe(probe = probe, managers = managers, now = clockEpochMs())
    }

    override suspend fun refreshStatus(): RootStatus {
        val now = clockEpochMs()
        val managers = appMetadataResolver.detectInstalledRootManagers()
        deviceInfo.value = deviceInfoProvider.readDeviceInfo(selinuxMode = deviceInfo.value.selinuxMode)

        val probe = rootShell.probeSuAvailability()
        return finalizeProbe(probe = probe, managers = managers, now = now)
    }

    private suspend fun finalizeProbe(
        probe: SuProbeResult,
        managers: Set<RootBackend>,
        now: Long,
    ): RootStatus {
        val managerHint = pickPrimaryManagerHint(managers)
        if (probe.accessState != RootAccessState.GRANTED) {
            val resolvedState = when {
                probe.accessState == RootAccessState.NO_ROOT &&
                    RootBackend.MAGISK !in managers &&
                    (RootBackend.KERNEL_SU in managers || RootBackend.APATCH in managers) ->
                    RootAccessState.MANAGER_GRANT_REQUIRED
                else -> probe.accessState
            }
            val status = RootStatus(
                isRooted = false,
                backend = RootBackend.NONE,
                backendVersion = "—",
                suVersion = "—",
                workingMode = "—",
                lastCheckedEpochMs = now,
                accessState = resolvedState,
                errorMessage = when (resolvedState) {
                    RootAccessState.DENIED -> probe.result.bestError
                    RootAccessState.TIMED_OUT -> probe.result.bestError
                    RootAccessState.NO_ROOT -> probe.result.errorMessage
                    RootAccessState.MANAGER_GRANT_REQUIRED -> null
                    else -> probe.result.errorMessage
                },
                detectedManagerHint = managerHint,
                diagnostics = probe.result.stderr.takeIf { it.isNotBlank() } ?: probe.result.errorMessage,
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

        val detection = detectActiveBackend()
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
            backend = detection.backend,
            backendVersion = detection.version,
            suVersion = detection.suVersion,
            workingMode = detection.workingMode,
            lastCheckedEpochMs = now,
            accessState = RootAccessState.GRANTED,
            errorMessage = null,
            detectedManagerHint = managerHint,
            diagnostics = detection.diagnostics,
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

    private suspend fun detectActiveBackend(): BackendDetectionResult {
        val selfPkg = ValidPackageName.parse(appMetadataResolver.selfPackageName())
            ?: ValidPackageName.parse("com.hankyleisplay.rootdeck")!!
        val selfUid = appMetadataResolver.selfUid().coerceAtLeast(0)
        val probeRes = rootShell.execute(
            RootCommand.ProbeActiveBackend(
                selfUid = selfUid,
                selfPackage = selfPkg,
            ),
        )
        if (!probeRes.isSuccess && probeRes.stdout.isBlank()) {
            return BackendDetectionResult(
                backend = RootBackend.INDETERMINATE,
                version = "—",
                workingMode = "無法判定",
                suVersion = "unknown",
                diagnostics = "Active backend probe failed: ${probeRes.bestError}",
            )
        }
        val evidence = RootBackendDetector.parseProbeOutput(probeRes.stdout)
        return RootBackendDetector.detect(evidence)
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

    private fun pickPrimaryManagerHint(managers: Set<RootBackend>): RootBackend = when {
        RootBackend.KERNEL_SU in managers -> RootBackend.KERNEL_SU
        RootBackend.APATCH in managers -> RootBackend.APATCH
        RootBackend.MAGISK in managers -> RootBackend.MAGISK
        else -> RootBackend.NONE
    }
}
