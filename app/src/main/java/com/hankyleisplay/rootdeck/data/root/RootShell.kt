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
    data object DetectMagiskVersion : RootCommand
    data object DetectKsuVersion : RootCommand
    data object DetectApatchVersion : RootCommand
    data object GetEnforce : RootCommand
    data object CheckZygiskStatus : RootCommand
    data object CheckDenyListStatus : RootCommand

    // Modules
    data object ListModules : RootCommand
    data class SetModuleDisabled(val moduleId: ValidModuleId, val disabled: Boolean) : RootCommand
    data class SetModuleRemove(val moduleId: ValidModuleId, val markedForRemoval: Boolean) : RootCommand
    data class InstallModuleZip(val backend: RootBackend, val stagedZipPath: ValidStagedZipPath) : RootCommand

    // Superuser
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

    data object ReadKsuProfiles : RootCommand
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

    fun buildScript(command: RootCommand): String = when (command) {
        RootCommand.CheckId -> "id"

        RootCommand.DetectMagiskVersion ->
            "if command -v magisk >/dev/null 2>&1; then magisk -v; magisk -V; else exit 127; fi"

        RootCommand.DetectKsuVersion ->
            "if command -v ksud >/dev/null 2>&1; then echo KSU_BIN=ksud; ksud --version 2>&1 || true; " +
                "elif [ -x /data/adb/ksud ]; then echo KSU_BIN=/data/adb/ksud; /data/adb/ksud --version 2>&1 || true; " +
                "elif [ -d /data/adb/ksu ]; then echo KSU_DIR=/data/adb/ksu; " +
                "else exit 127; fi"

        RootCommand.DetectApatchVersion ->
            "if command -v apd >/dev/null 2>&1; then echo APATCH_BIN=apd; apd --version 2>&1 || true; " +
                "elif [ -x /data/adb/apd ]; then echo APATCH_BIN=/data/adb/apd; /data/adb/apd --version 2>&1 || true; " +
                "elif [ -d /data/adb/ap ]; then echo APATCH_DIR=/data/adb/ap; " +
                "else exit 127; fi"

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
                RootBackend.OTHER, RootBackend.NONE ->
                    "echo 'Unsupported root backend for ZIP installation' >&2; exit 126"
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

        RootCommand.ReadKsuProfiles ->
            "KSU_BIN=''; " +
                "if command -v ksud >/dev/null 2>&1; then KSU_BIN=ksud; " +
                "elif [ -x /data/adb/ksud ]; then KSU_BIN=/data/adb/ksud; fi; " +
                "if [ -z \"\$KSU_BIN\" ]; then echo 'ksud binary not found' >&2; exit 127; fi; " +
                "\"\$KSU_BIN\" profile list 2>&1 || \"\$KSU_BIN\" allowlist list 2>&1"

        is RootCommand.UpdateKsuPolicy ->
            "echo 'KernelSU CLI policy modification is not supported on this build; use KernelSU Manager.' >&2; exit 126"

        RootCommand.Reboot -> "reboot"
        RootCommand.SoftReboot -> "setprop ctl.restart zygote"
        RootCommand.RebootRecovery -> "reboot recovery"
        RootCommand.RebootBootloader -> "reboot bootloader"
    }

    fun timeoutMillis(command: RootCommand): Long = when (command) {
        is RootCommand.InstallModuleZip -> 120_000L
        RootCommand.ListModules -> 20_000L
        else -> 15_000L
    }
}

interface RootShell {
    suspend fun probeSuAvailability(): SuProbeResult
    suspend fun execute(command: RootCommand): ShellResult
}

class ProcessRootShell(
    private val suBinaryCandidates: List<String> = DEFAULT_SU_PATHS,
) : RootShell {

    override suspend fun probeSuAvailability(): SuProbeResult {
        val binaryExists = suBinaryCandidates.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val idResult = execute(RootCommand.CheckId)
        val accessState = when {
            idResult.isSuccess && idResult.stdout.contains("uid=0") -> RootAccessState.GRANTED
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

    override suspend fun execute(command: RootCommand): ShellResult = withContext(Dispatchers.IO) {
        val script = RootCommandBuilder.buildScript(command)
        val timeoutMs = RootCommandBuilder.timeoutMillis(command)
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
                errorMessage = "su 指令執行逾時（>${timeoutMs / 1000}s）",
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
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
        )
    }
}
