package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.RootBackend

data class BackendProbeEvidence(
    val suVersionOutput: String = "",
    val suSelinuxContext: String = "",
    val magiskDaemonVersion: String = "",
    val magiskDaemonCode: String = "",
    val magiskPath: String = "",
    val magiskSelfPolicy: Int? = null,
    val ksuUserspaceVersion: String = "",
    val ksuKernelVersion: Int? = null,
    val ksuDebugInfo: String = "",
    val ksuSelfAllowSu: Boolean? = null,
    val apatchVersion: String = "",
    val apatchSelfGranted: Boolean = false,
) {
    val suIdentifiesMagisk: Boolean
        get() = suVersionOutput.contains("MAGISKSU", ignoreCase = true) ||
            // APatch (and some KernelSU builds) reuse Magisk's `u:r:magisk:s0` SELinux domain,
            // so only fall back to the SELinux context when `su -v` doesn't name another backend.
            (suSelinuxContext.contains("u:r:magisk", ignoreCase = true) && !suIdentifiesApatch && !suIdentifiesKsu)

    val magiskDaemonAlive: Boolean
        get() = magiskDaemonVersion.contains("MAGISK", ignoreCase = true) ||
            magiskDaemonCode.trim().all { it.isDigit() } && magiskDaemonCode.isNotBlank() ||
            magiskPath.isNotBlank()

    val magiskSelfPolicyAllows: Boolean
        get() = magiskSelfPolicy != null && magiskSelfPolicy >= 2

    val suIdentifiesKsu: Boolean
        get() = suVersionOutput.contains("KernelSU", ignoreCase = true)

    val ksuDriverResponding: Boolean
        get() = (ksuKernelVersion ?: 0) > 0

    val suIdentifiesApatch: Boolean
        get() = suVersionOutput.contains("APatch", ignoreCase = true)
}

data class BackendDetectionResult(
    val backend: RootBackend,
    val version: String,
    val workingMode: String,
    val suVersion: String,
    val diagnostics: String,
)

/**
 * Determines which Root backend is *actively providing `su`* right now by cross-checking
 * runtime signals rather than static binary or `/data/adb/<dir>` directory existence.
 *
 * Official upstream evidence sources:
 * - Magisk (`topjohnwu/Magisk` `native/src/core/su/su.cpp`, `magisk.rs`):
 *   - `su -v` prints `<VER>:MAGISKSU`.
 *   - Default root shell SELinux context is `u:r:magisk:s0`.
 *   - `magisk -v`, `magisk -V`, and `magisk --path` connect to the live `magiskd` socket
 *     (unlike `magisk -c`, which reads the static binary version even when inactive).
 * - KernelSU / KernelSU-Next (`KernelSU-Next/KernelSU-Next` `userspace/ksud/src/su.rs`, `cli.rs`, `profile.rs`):
 *   - `su -v` prints `<VER>:KernelSU`.
 *   - `ksud debug version` queries kernel UAPI `get_version()` (`Kernel Version: <N>`, N > 0 only when driver is live).
 *   - `ksud profile get <pkg>` queries `KSU_IOCTL_GET_APP_PROFILE` and reports `allow_su`.
 * - APatch (`bmax121/APatch` `apd/src/apd.rs`):
 *   - `su -v` prints `<VER>:APatch`.
 *   - `/data/adb/ap/package_config` records granted packages.
 *
 * Multi-root environments (such as WSA-Next) can keep residual `ksud`/`magisk` binaries on disk
 * while only one backend actually serves `su`. When signals conflict or no active proof exists,
 * returns [RootBackend.INDETERMINATE] so destructive/backend-specific operations stay safely disabled.
 */
object RootBackendDetector {

    fun parseProbeOutput(stdout: String): BackendProbeEvidence {
        val values = mutableMapOf<String, String>()
        val ksuProfileLines = mutableListOf<String>()
        var inKsuProfile = false

        stdout.lineSequence().forEach { originalLine ->
            val line = originalLine.trimEnd('\r')
            val trimmed = line.trim()
            when {
                trimmed == RootCommandBuilder.PROBE_KSU_PROFILE_START -> {
                    inKsuProfile = true
                }
                trimmed == RootCommandBuilder.PROBE_KSU_PROFILE_END -> {
                    inKsuProfile = false
                }
                inKsuProfile -> {
                    ksuProfileLines.add(line)
                }
                else -> {
                    val eq = line.indexOf('=')
                    if (eq > 0) {
                        val key = line.substring(0, eq).trim()
                        val value = line.substring(eq + 1).trim()
                        values[key] = value
                    }
                }
            }
        }

        val magiskPolicyRaw = values["MAGISK_SELF_POLICY"].orEmpty()
        val magiskPolicy = parsePolicyValue(magiskPolicyRaw)

        val ksuKernelRaw = values["KSU_KERNEL_VER"].orEmpty()
        val ksuKernelVer = parseKsuKernelVersion(ksuKernelRaw)

        val ksuProfile = KsuProfileParser.parseSingleProfileJson(ksuProfileLines.joinToString("\n"))

        return BackendProbeEvidence(
            suVersionOutput = values["SU_VERSION"].orEmpty(),
            suSelinuxContext = values["SU_SELINUX"].orEmpty(),
            magiskDaemonVersion = values["MAGISK_DAEMON_VER"].orEmpty(),
            magiskDaemonCode = values["MAGISK_DAEMON_CODE"].orEmpty(),
            magiskPath = values["MAGISK_PATH"].orEmpty(),
            magiskSelfPolicy = magiskPolicy,
            ksuUserspaceVersion = values["KSU_USERSPACE_VER"].orEmpty(),
            ksuKernelVersion = ksuKernelVer,
            ksuDebugInfo = values["KSU_DEBUG_INFO"].orEmpty(),
            ksuSelfAllowSu = ksuProfile?.allowSu,
            apatchVersion = values["APATCH_VER"].orEmpty(),
            apatchSelfGranted = values["APATCH_SELF_GRANT"] == "1",
        )
    }

    fun detect(evidence: BackendProbeEvidence): BackendDetectionResult {
        val diagnostics = formatDiagnostics(evidence)

        // Direct identity of the live `su` binary handling our commands
        val suStrongMatches = linkedSetOf<RootBackend>()
        if (evidence.suIdentifiesMagisk) suStrongMatches.add(RootBackend.MAGISK)
        if (evidence.suIdentifiesKsu) suStrongMatches.add(RootBackend.KERNEL_SU)
        if (evidence.suIdentifiesApatch) suStrongMatches.add(RootBackend.APATCH)

        // Active runtime/IPC proofs from each backend's daemon or kernel driver
        val magiskActive = evidence.suIdentifiesMagisk ||
            evidence.magiskDaemonAlive ||
            (evidence.magiskSelfPolicyAllows && evidence.ksuSelfAllowSu != true)

        val ksuActive = evidence.suIdentifiesKsu ||
            evidence.ksuSelfAllowSu == true ||
            // In dual-root images (e.g. WSA-Next with built-in KernelSU kernel driver),
            // `ksud debug version` can return >0 even while Magisk serves `su` and KSU has
            // `allow_su=false` for RootDeck. Only treat KSU kernel driver alone as active
            // when Magisk is NOT the confirmed live `su` provider with denied KSU profile.
            (evidence.ksuDriverResponding && !(evidence.suIdentifiesMagisk && evidence.magiskDaemonAlive && evidence.ksuSelfAllowSu != true))

        val apatchActive = evidence.suIdentifiesApatch ||
            (evidence.apatchSelfGranted && !evidence.suIdentifiesMagisk && !evidence.suIdentifiesKsu)

        // Case 1: `su -v` / SELinux context unmistakably identifies a single live provider,
        // and no OTHER backend claims RootDeck is granted root (`allow_su=true` / `policy=2` / `package_config`).
        if (suStrongMatches.size == 1) {
            val suOwner = suStrongMatches.first()
            val otherSelfGranted = (suOwner != RootBackend.MAGISK && evidence.magiskSelfPolicyAllows && evidence.magiskDaemonAlive) ||
                (suOwner != RootBackend.KERNEL_SU && evidence.ksuSelfAllowSu == true) ||
                (suOwner != RootBackend.APATCH && evidence.apatchSelfGranted)
            if (!otherSelfGranted) {
                return buildResult(suOwner, evidence, diagnostics)
            }
        }

        // Case 2: Symmetrical active runtime check when `su -v` is generic or self-grant overlaps.
        val activeSet = linkedSetOf<RootBackend>()
        if (magiskActive) activeSet.add(RootBackend.MAGISK)
        if (ksuActive) activeSet.add(RootBackend.KERNEL_SU)
        if (apatchActive) activeSet.add(RootBackend.APATCH)

        return if (activeSet.size == 1) {
            buildResult(activeSet.first(), evidence, diagnostics)
        } else {
            val reason = if (activeSet.isEmpty()) {
                "No active runtime evidence"
            } else {
                "Conflicting active backends: ${activeSet.joinToString { it.displayName }}"
            }
            BackendDetectionResult(
                backend = RootBackend.INDETERMINATE,
                version = "—",
                workingMode = "無法判定",
                suVersion = evidence.suVersionOutput.ifBlank { "unknown" },
                diagnostics = "$reason\n$diagnostics",
            )
        }
    }

    private fun buildResult(
        backend: RootBackend,
        evidence: BackendProbeEvidence,
        diagnostics: String,
    ): BackendDetectionResult = when (backend) {
        RootBackend.MAGISK -> {
            val verName = evidence.magiskDaemonVersion.takeIf { it.isNotBlank() }
                ?: evidence.suVersionOutput.substringBefore(":").takeIf { it.isNotBlank() }
                ?: "Magisk"
            val verCode = evidence.magiskDaemonCode.takeIf { it.isNotBlank() }
            val fullVersion = if (verCode != null && !verName.contains(verCode)) "$verName ($verCode)" else verName
            val mode = when {
                evidence.magiskDaemonAlive -> "magiskd"
                evidence.suSelinuxContext.contains("u:r:magisk", ignoreCase = true) -> "u:r:magisk"
                else -> "Magisk su"
            }
            BackendDetectionResult(
                backend = RootBackend.MAGISK,
                version = fullVersion,
                workingMode = mode,
                suVersion = verName,
                diagnostics = diagnostics,
            )
        }

        RootBackend.KERNEL_SU -> {
            val userspaceVer = evidence.ksuUserspaceVersion
                .removePrefix("ksud ")
                .trim()
                .takeIf { it.isNotBlank() }
            val suVer = evidence.suVersionOutput.takeIf { it.isNotBlank() }
                ?: userspaceVer
                ?: evidence.ksuKernelVersion?.let { "k$it" }
                ?: "KernelSU"
            val displayVer = when {
                userspaceVer != null && evidence.ksuKernelVersion != null -> "$userspaceVer (k${evidence.ksuKernelVersion})"
                userspaceVer != null -> userspaceVer
                evidence.ksuKernelVersion != null -> "Kernel v${evidence.ksuKernelVersion}"
                else -> suVer
            }
            val mode = when {
                evidence.ksuDebugInfo.contains("late_load: true", ignoreCase = true) -> "Late-load"
                evidence.ksuDebugInfo.contains("lkm: true", ignoreCase = true) -> "LKM"
                evidence.ksuDriverResponding -> "Kernel UAPI"
                else -> "KernelSU su"
            }
            BackendDetectionResult(
                backend = RootBackend.KERNEL_SU,
                version = displayVer,
                workingMode = mode,
                suVersion = suVer.substringBefore(" "),
                diagnostics = diagnostics,
            )
        }

        RootBackend.APATCH -> {
            val ver = evidence.apatchVersion.takeIf { it.isNotBlank() }
                ?: evidence.suVersionOutput.substringBefore(":").takeIf { it.isNotBlank() }
                ?: "APatch"
            BackendDetectionResult(
                backend = RootBackend.APATCH,
                version = ver,
                workingMode = "APatch su",
                suVersion = ver.substringBefore(" "),
                diagnostics = diagnostics,
            )
        }

        else -> BackendDetectionResult(
            backend = RootBackend.INDETERMINATE,
            version = "—",
            workingMode = "無法判定",
            suVersion = evidence.suVersionOutput.ifBlank { "unknown" },
            diagnostics = diagnostics,
        )
    }

    private fun parsePolicyValue(raw: String): Int? {
        if (raw.isBlank()) return null
        val match = Regex("policy=(\\d+)").find(raw)
        if (match != null) return match.groupValues[1].toIntOrNull()
        return raw.trim().toIntOrNull()
    }

    private fun parseKsuKernelVersion(raw: String): Int? {
        if (raw.isBlank()) return null
        val match = Regex("Kernel Version:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(raw)
        if (match != null) return match.groupValues[1].toIntOrNull()
        return raw.trim().toIntOrNull()
    }

    private fun formatDiagnostics(evidence: BackendProbeEvidence): String = buildString {
        appendLine("su -v: ${evidence.suVersionOutput.ifBlank { "(empty)" }}")
        appendLine("su context: ${evidence.suSelinuxContext.ifBlank { "(empty)" }}")
        appendLine("magiskd: ver=${evidence.magiskDaemonVersion.ifBlank { "-" }}, code=${evidence.magiskDaemonCode.ifBlank { "-" }}, path=${evidence.magiskPath.ifBlank { "-" }}, selfPolicy=${evidence.magiskSelfPolicy ?: "-"}")
        appendLine("ksud: ver=${evidence.ksuUserspaceVersion.ifBlank { "-" }}, kernelVer=${evidence.ksuKernelVersion ?: "-"}, selfAllowSu=${evidence.ksuSelfAllowSu ?: "-"}")
        append("apatch: ver=${evidence.apatchVersion.ifBlank { "-" }}, selfGranted=${evidence.apatchSelfGranted}")
    }
}
