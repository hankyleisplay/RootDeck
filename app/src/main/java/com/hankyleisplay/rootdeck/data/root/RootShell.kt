package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean = false,
    val errorMessage: String? = null,
) {
    val isSuccess: Boolean
        get() = exitCode == 0 && !timedOut && errorMessage == null

    val bestError: String
        get() = when {
            !errorMessage.isNullOrBlank() -> errorMessage
            timedOut -> "指令執行逾時"
            stderr.isNotBlank() -> stderr.trim()
            stdout.isNotBlank() -> stdout.trim()
            else -> "指令失敗（exit code: $exitCode）"
        }
}

data class SuProbeResult(
    val accessState: RootAccessState,
    val suBinaryFound: Boolean,
    val result: ShellResult,
)

/**
 * Validated Magisk / KernelSU / APatch module directory name.
 * Rejects path traversal, slashes, spaces, quotes, and shell metacharacters.
 */
@JvmInline
value class ValidModuleId private constructor(val value: String) {
    companion object {
        private val MODULE_ID_REGEX = Regex("^[A-Za-z0-9._-]{1,128}$")

        fun parse(raw: String): ValidModuleId? {
            if (!MODULE_ID_REGEX.matches(raw)) return null
            if (raw == "." || raw == ".." || raw.contains("..")) return null
            return ValidModuleId(raw)
        }
    }
}

/**
 * Validated Android package name safe to pass inside single-quoted whitelisted commands
 * such as `ksud profile get '<package>'`.
 */
@JvmInline
value class ValidPackageName private constructor(val value: String) {
    companion object {
        private val PACKAGE_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

        fun parse(raw: String): ValidPackageName? {
            if (raw.length < 3 || raw.length > 255) return null
            if (!PACKAGE_REGEX.matches(raw)) return null
            if (raw.contains("..")) return null
            return ValidPackageName(raw)
        }
    }
}

/**
 * Validated staging path inside app cache created strictly by ZipStagingHelper.
 * Never accepts arbitrary user-supplied filenames or shell metacharacters.
 */
@JvmInline
value class ValidStagedZipPath private constructor(val value: String) {
    companion object {
        private val STAGED_ZIP_REGEX =
            Regex("^/[A-Za-z0-9._/-]+/module_staging/module_[a-f0-9-]{36}\\.zip$")

        fun parse(raw: String): ValidStagedZipPath? {
            if (!STAGED_ZIP_REGEX.matches(raw)) return null
            if (raw.contains("..")) return null
            return ValidStagedZipPath(raw)
        }
    }
}

/**
 * Strictly whitelisted root commands. No raw shell strings can be passed across the RootShell boundary.
 */
sealed interface RootCommand {
    // Detection & status
    data object CheckId : RootCommand
    data class ProbeActiveBackend(
        val selfUid: Int,
        val selfPackage: ValidPackageName,
    ) : RootCommand {
        init {
            require(selfUid >= 0) { "selfUid must be non-negative" }
        }
    }

    data object GetEnforce : RootCommand
    data object CheckZygiskStatus : RootCommand
    data object CheckDenyListStatus : RootCommand

    // Modules (unchanged proven v0.2.0 commands)
    data object ListModules : RootCommand
    data class SetModuleDisabled(val moduleId: ValidModuleId, val disabled: Boolean) : RootCommand
    data class SetModuleRemove(val moduleId: ValidModuleId, val markedForRemoval: Boolean) : RootCommand
    data class InstallModuleZip(val backend: RootBackend, val stagedZipPath: ValidStagedZipPath) : RootCommand

    // Superuser - Magisk
    data object ReadMagiskPolicies : RootCommand
    data class UpdateMagiskPolicy(val uid: Int, val policyCode: Int) : RootCommand {
        init {
            require(uid >= 0) { "uid must be non-negative" }
            require(policyCode == POLICY_DENY || policyCode == POLICY_ALLOW) {
                "policyCode must be 1 (DENY) or 2 (ALLOW)"
            }
        }

        companion object {
            const val POLICY_DENY = 1
            const val POLICY_ALLOW = 2
        }
    }

    data class UpdateMagiskLogging(val uid: Int, val logging: Boolean) : RootCommand {
        init {
            require(uid >= 0) { "uid must be non-negative" }
        }
    }

    // Superuser - KernelSU / KernelSU-Next official `ksud profile get <package>` JSON commands
    data class KsuProfileGet(val packageName: ValidPackageName) : RootCommand
    data class KsuProfileGetBatch(val packages: List<ValidPackageName>) : RootCommand
    data class UpdateKsuPolicy(val uid: Int, val allow: Boolean) : RootCommand {
        init {
            require(uid >= 0) { "uid must be non-negative" }
        }
    }

    // Power actions
    data object Reboot : RootCommand
    data object SoftReboot : RootCommand
    data object RebootRecovery : RootCommand
    data object RebootBootloader : RootCommand
}

object RootCommandBuilder {
    const val MODULES_DIR = "/data/adb/modules"
    const val MOD_START = "===ROOTDECK_MOD_START==="
    const val MOD_PROP_START = "===ROOTDECK_PROP_START==="
    const val MOD_END = "===ROOTDECK_MOD_END==="

    const val KSU_PROF_START = "===ROOTDECK_KSU_PROF_START==="
    const val KSU_PROF_END = "===ROOTDECK_KSU_PROF_END==="

    const val PROBE_KSU_PROFILE_START = "===ROOTDECK_PROBE_KSU_PROFILE_START==="
    const val PROBE_KSU_PROFILE_END = "===ROOTDECK_PROBE_KSU_PROFILE_END==="

    fun buildScript(command: RootCommand): String = when (command) {
        RootCommand.CheckId -> "id"

        is RootCommand.ProbeActiveBackend -> {
            val pkg = command.selfPackage.value
            val uid = command.selfUid
            // Gather ONLY runtime/active evidence across Magisk, KernelSU(-Next), and APatch.
            // Never rely on static binary or /data/adb/* directory existence alone.
            "echo \"SU_VERSION=\$(su -v 2>/dev/null || true)\"; " +
                "SECTX=\$(id -Z 2>/dev/null || cat /proc/self/attr/current 2>/dev/null || true); " +
                "echo \"SU_SELINUX=\$SECTX\"; " +
                // Magisk: `magisk -v`, `-V`, and `--path` connect over UNIX socket to live magiskd
                // (unlike `magisk -c`, which prints the static binary version even when inactive).
                "if command -v magisk >/dev/null 2>&1; then " +
                "echo \"MAGISK_DAEMON_VER=\$(magisk -v 2>/dev/null || true)\"; " +
                "echo \"MAGISK_DAEMON_CODE=\$(magisk -V 2>/dev/null || true)\"; " +
                "echo \"MAGISK_PATH=\$(magisk --path 2>/dev/null || true)\"; " +
                "echo \"MAGISK_SELF_POLICY=\$(magisk --sqlite 'SELECT policy FROM policies WHERE uid=$uid;' 2>/dev/null | head -n 1 || true)\"; " +
                "fi; " +
                // KernelSU / KernelSU-Next: `ksud debug version` invokes kernel UAPI get_version()
                // returning `Kernel Version: <N>` (>0 only when the kernel driver is active).
                // `ksud profile get <pkg>` invokes KSU_IOCTL_GET_APP_PROFILE on KernelSU-Next.
                "KSU_BIN=''; " +
                "if command -v ksud >/dev/null 2>&1; then KSU_BIN=ksud; " +
                "elif [ -x /data/adb/ksud ]; then KSU_BIN=/data/adb/ksud; fi; " +
                "if [ -n \"\$KSU_BIN\" ]; then " +
                "echo \"KSU_USERSPACE_VER=\$(\"\$KSU_BIN\" --version 2>/dev/null | head -n 1 || true)\"; " +
                "echo \"KSU_KERNEL_VER=\$(\"\$KSU_BIN\" debug version 2>/dev/null | head -n 1 || true)\"; " +
                "echo \"KSU_DEBUG_INFO=\$(\"\$KSU_BIN\" debug info 2>/dev/null | tr '\\n' ';' || true)\"; " +
                "echo '$PROBE_KSU_PROFILE_START'; " +
                "\"\$KSU_BIN\" profile get '$pkg' 2>/dev/null || true; " +
                "echo ''; " +
                "echo '$PROBE_KSU_PROFILE_END'; " +
                "fi; " +
                // APatch: `su -v` prints `<VER>:APatch`; `/data/adb/ap/package_config` tracks grants.
                "AP_BIN=''; " +
                "if command -v apd >/dev/null 2>&1; then AP_BIN=apd; " +
                "elif [ -x /data/adb/apd ]; then AP_BIN=/data/adb/apd; fi; " +
                "if [ -n \"\$AP_BIN\" ]; then " +
                "echo \"APATCH_VER=\$(\"\$AP_BIN\" --version 2>/dev/null | head -n 1 || true)\"; " +
                "fi; " +
                "if [ -f /data/adb/ap/package_config ]; then " +
                "if grep -q '^$pkg,' /data/adb/ap/package_config 2>/dev/null; then " +
                "echo 'APATCH_SELF_GRANT=1'; else echo 'APATCH_SELF_GRANT=0'; fi; " +
                "fi; " +
                "true"
        }

        RootCommand.GetEnforce ->
            "if command -v getenforce >/dev/null 2>&1; then getenforce; else echo Unknown; fi"

        RootCommand.CheckZygiskStatus ->
            "if [ -d /data/adb/modules/zygisksu ] && [ ! -f /data/adb/modules/zygisksu/disable ]; then echo ACTIVE=1; " +
                "elif command -v magisk >/dev/null 2>&1; then " +
                "Z=\$(magisk --sqlite \"SELECT value FROM settings WHERE key='zygisk';\" 2>/dev/null | head -n 1); " +
                "if echo \"\$Z\" | grep -q '1'; then echo ACTIVE=1; else echo ACTIVE=0; fi; " +
                "else echo ACTIVE=0; fi"

        RootCommand.CheckDenyListStatus ->
            "if command -v magisk >/dev/null 2>&1; then " +
                "magisk --denylist status 2>&1 || exit 0; " +
                "elif [ -d /data/adb/modules/zygisk_shamiko ] && [ ! -f /data/adb/modules/zygisk_shamiko/disable ]; then " +
                "echo Shamiko active; else echo UNAVAILABLE; fi"

        RootCommand.ListModules ->
            "if [ ! -d $MODULES_DIR ]; then exit 0; fi; " +
                "for d in $MODULES_DIR/*; do " +
                "[ -d \"\$d\" ] || continue; " +
                "id=\$(basename \"\$d\"); " +
                "disabled=0; [ -f \"\$d/disable\" ] && disabled=1; " +
                "remove=0; [ -f \"\$d/remove\" ] && remove=1; " +
                "update=0; [ -f \"\$d/update\" ] && update=1; " +
                "size_kb=\$(du -sk \"\$d\" 2>/dev/null | awk '{print \$1}'); " +
                "[ -z \"\$size_kb\" ] && size_kb=0; " +
                "echo '$MOD_START'; " +
                "echo \"DIR_ID=\$id\"; " +
                "echo \"DISABLED=\$disabled\"; " +
                "echo \"REMOVE=\$remove\"; " +
                "echo \"UPDATE=\$update\"; " +
                "echo \"SIZE_KB=\$size_kb\"; " +
                "echo '$MOD_PROP_START'; " +
                "if [ -f \"\$d/module.prop\" ]; then cat \"\$d/module.prop\"; fi; " +
                "echo ''; " +
                "echo '$MOD_END'; " +
                "done"

        is RootCommand.SetModuleDisabled -> {
            val modulePath = "$MODULES_DIR/${command.moduleId.value}"
            val flagFile = "$modulePath/disable"
            if (command.disabled) {
                "if [ -d '$modulePath' ]; then touch '$flagFile'; else echo 'Module directory not found' >&2; exit 2; fi"
            } else {
                "if [ -d '$modulePath' ]; then rm -f '$flagFile'; else echo 'Module directory not found' >&2; exit 2; fi"
            }
        }

        is RootCommand.SetModuleRemove -> {
            val modulePath = "$MODULES_DIR/${command.moduleId.value}"
            val flagFile = "$modulePath/remove"
            if (command.markedForRemoval) {
                "if [ -d '$modulePath' ]; then touch '$flagFile'; else echo 'Module directory not found' >&2; exit 2; fi"
            } else {
                "if [ -d '$modulePath' ]; then rm -f '$flagFile'; else echo 'Module directory not found' >&2; exit 2; fi"
            }
        }

        is RootCommand.InstallModuleZip -> {
            val path = command.stagedZipPath.value
            when (command.backend) {
                RootBackend.MAGISK ->
                    "magisk --install-module '$path'"
                RootBackend.KERNEL_SU ->
                    "if command -v ksud >/dev/null 2>&1; then ksud module install '$path'; " +
                        "elif [ -x /data/adb/ksud ]; then /data/adb/ksud module install '$path'; " +
                        "else echo 'ksud binary not found' >&2; exit 127; fi"
                RootBackend.APATCH ->
                    "if command -v apd >/dev/null 2>&1; then apd module install '$path'; " +
                        "elif [ -x /data/adb/apd ]; then /data/adb/apd module install '$path'; " +
                        "else echo 'apd binary not found' >&2; exit 127; fi"
                RootBackend.INDETERMINATE, RootBackend.OTHER, RootBackend.NONE ->
                    "echo 'Root backend is indeterminate or unsupported for ZIP installation' >&2; exit 126"
            }
        }

        RootCommand.ReadMagiskPolicies ->
            "if [ ! -f /data/adb/magisk.db ]; then echo 'magisk.db not found' >&2; exit 2; fi; " +
                "if command -v magisk >/dev/null 2>&1; then " +
                "magisk --sqlite 'SELECT uid, policy, until, logging, notification FROM policies ORDER BY uid ASC;'; " +
                "elif command -v sqlite3 >/dev/null 2>&1; then " +
                "sqlite3 /data/adb/magisk.db 'SELECT uid, policy, until, logging, notification FROM policies ORDER BY uid ASC;'; " +
                "else echo 'Neither magisk --sqlite nor sqlite3 is available' >&2; exit 127; fi"

        is RootCommand.UpdateMagiskPolicy -> {
            val sql = "UPDATE policies SET policy=${command.policyCode} WHERE uid=${command.uid};"
            "if command -v magisk >/dev/null 2>&1; then " +
                "magisk --sqlite \"$sql\"; " +
                "elif command -v sqlite3 >/dev/null 2>&1; then " +
                "sqlite3 /data/adb/magisk.db \"$sql\"; " +
                "else echo 'Neither magisk --sqlite nor sqlite3 is available' >&2; exit 127; fi"
        }

        is RootCommand.UpdateMagiskLogging -> {
            val flag = if (command.logging) 1 else 0
            val sql = "UPDATE policies SET logging=$flag WHERE uid=${command.uid};"
            "if command -v magisk >/dev/null 2>&1; then " +
                "magisk --sqlite \"$sql\"; " +
                "elif command -v sqlite3 >/dev/null 2>&1; then " +
                "sqlite3 /data/adb/magisk.db \"$sql\"; " +
                "else echo 'Neither magisk --sqlite nor sqlite3 is available' >&2; exit 127; fi"
        }

        is RootCommand.KsuProfileGet ->
            "KSU_BIN=''; " +
                "if command -v ksud >/dev/null 2>&1; then KSU_BIN=ksud; " +
                "elif [ -x /data/adb/ksud ]; then KSU_BIN=/data/adb/ksud; fi; " +
                "if [ -z \"\$KSU_BIN\" ]; then echo 'ksud binary not found' >&2; exit 127; fi; " +
                "\"\$KSU_BIN\" profile get '${command.packageName.value}'"

        is RootCommand.KsuProfileGetBatch -> {
            if (command.packages.isEmpty()) {
                "exit 0"
            } else {
                val pkgArgs = command.packages.joinToString(" ") { "'${it.value}'" }
                "KSU_BIN=''; " +
                    "if command -v ksud >/dev/null 2>&1; then KSU_BIN=ksud; " +
                    "elif [ -x /data/adb/ksud ]; then KSU_BIN=/data/adb/ksud; fi; " +
                    "if [ -z \"\$KSU_BIN\" ]; then echo 'ksud binary not found' >&2; exit 127; fi; " +
                    "for pkg in $pkgArgs; do " +
                    "out=\$(\"\$KSU_BIN\" profile get \"\$pkg\" 2>/dev/null) || continue; " +
                    "echo '$KSU_PROF_START'; " +
                    "echo \"PKG=\$pkg\"; " +
                    "echo \"\$out\"; " +
                    "echo '$KSU_PROF_END'; " +
                    "done"
            }
        }

        is RootCommand.UpdateKsuPolicy ->
            "echo 'KernelSU CLI policy modification is read-only; use KernelSU Manager.' >&2; exit 126"

        RootCommand.Reboot -> "reboot"
        RootCommand.SoftReboot -> "setprop ctl.restart zygote"
        RootCommand.RebootRecovery -> "reboot recovery"
        RootCommand.RebootBootloader -> "reboot bootloader"
    }

    fun timeoutMillis(command: RootCommand): Long = when (command) {
        is RootCommand.InstallModuleZip -> 120_000L
        is RootCommand.KsuProfileGetBatch -> 45_000L
        is RootCommand.ProbeActiveBackend -> 20_000L
        RootCommand.ListModules -> 20_000L
        else -> 15_000L
    }
}

interface RootShell {
    fun hasVisibleSuBinary(): Boolean
    suspend fun probeSuAvailability(timeoutMs: Long = DEFAULT_PROBE_TIMEOUT_MS): SuProbeResult
    suspend fun requestRootAccess(timeoutMs: Long = REQUEST_ROOT_TIMEOUT_MS): SuProbeResult
    suspend fun execute(command: RootCommand): ShellResult

    companion object {
        const val DEFAULT_PROBE_TIMEOUT_MS = 15_000L
        const val REQUEST_ROOT_TIMEOUT_MS = 60_000L
    }
}

class ProcessRootShell(
    private val suBinaryCandidates: List<String> = DEFAULT_SU_PATHS,
) : RootShell {

    override fun hasVisibleSuBinary(): Boolean {
        val pathCandidates = System.getenv("PATH")
            ?.split(':')
            ?.filter { it.isNotBlank() }
            ?.map { dir -> "${dir.trimEnd('/')}/su" }
            .orEmpty()
        return (suBinaryCandidates + pathCandidates).distinct().any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
    }

    override suspend fun probeSuAvailability(timeoutMs: Long): SuProbeResult =
        executeIdProbe(timeoutMs)

    override suspend fun requestRootAccess(timeoutMs: Long): SuProbeResult =
        executeIdProbe(timeoutMs)

    private suspend fun executeIdProbe(timeoutMs: Long): SuProbeResult {
        val binaryExists = hasVisibleSuBinary()
        val idResult = executeWithTimeout(RootCommand.CheckId, timeoutMs)
        val accessState = when {
            idResult.isSuccess && idResult.stdout.contains("uid=0") -> RootAccessState.GRANTED
            idResult.timedOut -> RootAccessState.TIMED_OUT
            idResult.errorMessage != null && !binaryExists -> RootAccessState.NO_ROOT
            binaryExists || idResult.exitCode != 0 || idResult.stderr.isNotBlank() -> RootAccessState.DENIED
            else -> RootAccessState.NO_ROOT
        }
        return SuProbeResult(
            accessState = accessState,
            suBinaryFound = binaryExists || idResult.errorMessage == null,
            result = idResult,
        )
    }

    override suspend fun execute(command: RootCommand): ShellResult =
        executeWithTimeout(command, RootCommandBuilder.timeoutMillis(command))

    private suspend fun executeWithTimeout(
        command: RootCommand,
        timeoutMs: Long,
    ): ShellResult = withContext(Dispatchers.IO) {
        val script = RootCommandBuilder.buildScript(command)
        var process: Process? = null
        try {
            process = ProcessBuilder("su", "-c", script).start()
            val proc = process
            val (stdout, stderr) = coroutineScope {
                val outDeferred = async {
                    proc.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                val errDeferred = async {
                    proc.errorStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                val finished = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    outDeferred.cancel()
                    errDeferred.cancel()
                    return@coroutineScope null
                }
                outDeferred.await() to errDeferred.await()
            } ?: return@withContext ShellResult(
                exitCode = -1,
                stdout = "",
                stderr = "",
                timedOut = true,
                errorMessage = "等待 su 回應逾時（>${timeoutMs / 1000}s）",
            )

            ShellResult(
                exitCode = proc.exitValue(),
                stdout = stdout.trimEnd(),
                stderr = stderr.trimEnd(),
            )
        } catch (e: IOException) {
            ShellResult(
                exitCode = -1,
                stdout = "",
                stderr = "",
                errorMessage = e.message ?: "找不到 su 執行檔",
            )
        } catch (e: SecurityException) {
            ShellResult(
                exitCode = -1,
                stdout = "",
                stderr = "",
                errorMessage = e.message ?: "權限遭拒，無法執行 su",
            )
        } finally {
            process?.destroy()
        }
    }

    companion object {
        val DEFAULT_SU_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/debug_ramdisk/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
        )
    }
}
