package com.hankyleisplay.rootdeck.domain.model

/**
 * Pure-Kotlin formatter producing a concise, secret-free plain-text diagnostics report
 * as the scoped roadmap foundation for sharing troubleshooting context across backends.
 */
object DiagnosticsReportFormatter {

    fun format(
        appVersion: String,
        rootStatus: RootStatus,
        deviceInfo: DeviceInfo,
        integrity: SystemIntegrity,
        modules: List<RootModule>,
    ): String = buildString {
        appendLine("RootDeck v$appVersion Diagnostics")
        appendLine("================================")
        appendLine("Root State: ${rootStatus.accessState.name}")
        appendLine("Backend: ${rootStatus.backend.displayName} (${rootStatus.backendVersion})")
        appendLine("Working Mode: ${rootStatus.workingMode}")
        appendLine("su Version: ${rootStatus.suVersion}")
        if (!rootStatus.detectedManagerPackage.isNullOrBlank()) {
            appendLine("Manager Package: ${rootStatus.detectedManagerName ?: rootStatus.detectedManagerHint.displayName} (${rootStatus.detectedManagerPackage})")
        }
        appendLine()
        appendLine("Device: ${deviceInfo.model} (${deviceInfo.codename})")
        appendLine("Android: ${deviceInfo.androidVersion} (API ${deviceInfo.apiLevel})")
        appendLine("Kernel: ${deviceInfo.kernelVersion}")
        appendLine("Security Patch: ${deviceInfo.securityPatch}")
        appendLine("ABI: ${deviceInfo.abi}")
        appendLine("SELinux: ${deviceInfo.selinuxMode}")
        appendLine("Zygisk: ${if (integrity.zygiskActive) "Active" else "Inactive"}")
        appendLine("DenyList: ${if (integrity.denyListActive) "Active" else "Inactive"}")
        appendLine()
        appendLine("Modules (${modules.count { it.isEnabled }}/${modules.size} enabled):")
        if (modules.isEmpty()) {
            appendLine("- (none)")
        } else {
            modules.forEach { m ->
                val state = when {
                    m.isMarkedForRemoval -> "pending-remove"
                    m.isEnabled -> "enabled"
                    else -> "disabled"
                }
                appendLine("- ${m.id} [${m.version}] ($state)")
            }
        }
        if (!rootStatus.diagnostics.isNullOrBlank()) {
            appendLine()
            appendLine("Backend Probe Evidence:")
            append(rootStatus.diagnostics.trim())
        }
    }.trimEnd()
}
