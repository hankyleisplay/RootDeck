package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.mock.MockModuleRepository
import com.hankyleisplay.rootdeck.data.mock.MockRootSystemRepository
import com.hankyleisplay.rootdeck.data.mock.MockSuperuserRepository
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.root.AppMetadataResolver
import com.hankyleisplay.rootdeck.data.root.DeviceInfoProvider
import com.hankyleisplay.rootdeck.data.root.InstalledPackageInfo
import com.hankyleisplay.rootdeck.data.root.InstalledRootManager
import com.hankyleisplay.rootdeck.data.root.RealModuleRepository
import com.hankyleisplay.rootdeck.data.root.RealRootSystemRepository
import com.hankyleisplay.rootdeck.data.root.RealSuperuserRepository
import com.hankyleisplay.rootdeck.data.root.ResolvedAppMetadata
import com.hankyleisplay.rootdeck.data.root.RootCommand
import com.hankyleisplay.rootdeck.data.root.RootCommandBuilder
import com.hankyleisplay.rootdeck.data.root.RootShell
import com.hankyleisplay.rootdeck.data.root.ShellResult
import com.hankyleisplay.rootdeck.data.root.SuProbeResult
import com.hankyleisplay.rootdeck.data.root.SwitchableModuleRepository
import com.hankyleisplay.rootdeck.data.root.SwitchableRootSystemRepository
import com.hankyleisplay.rootdeck.data.root.SwitchableSuperuserRepository
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealRepositoriesTest {

    private class FakeRootShell(
        var probe: SuProbeResult,
        var suVisible: Boolean = true,
        private val handler: (RootCommand) -> ShellResult,
    ) : RootShell {
        val executedCommands = mutableListOf<RootCommand>()

        override fun hasVisibleSuBinary(): Boolean = suVisible

        override suspend fun probeSuAvailability(timeoutMs: Long): SuProbeResult = probe

        override suspend fun requestRootAccess(timeoutMs: Long): SuProbeResult = probe

        override suspend fun execute(command: RootCommand): ShellResult {
            executedCommands.add(command)
            return handler(command)
        }
    }

    private val fakeDeviceProvider = object : DeviceInfoProvider {
        override fun readDeviceInfo(selinuxMode: String): DeviceInfo = DeviceInfo(
            model = "Pixel 9 Test",
            codename = "test",
            androidVersion = "15",
            apiLevel = 35,
            kernelVersion = "6.1.99-test",
            securityPatch = "2026-12-05",
            abi = "arm64-v8a",
            selinuxMode = selinuxMode,
        )
    }

    private class FakeResolver(
        var managers: List<InstalledRootManager> = emptyList(),
        var installed: List<InstalledPackageInfo> = listOf(
            InstalledPackageInfo("com.hankyleisplay.rootdeck", 10333, "RootDeck", false),
            InstalledPackageInfo("com.termux", 10241, "Termux", false),
            InstalledPackageInfo("com.denied.app", 10268, "Denied App", false),
        ),
    ) : AppMetadataResolver {
        override fun resolveForUid(uid: Int, fallbackPackage: String?): ResolvedAppMetadata =
            when (uid) {
                10333 -> ResolvedAppMetadata("com.hankyleisplay.rootdeck", "RootDeck")
                10241 -> ResolvedAppMetadata("com.termux", "Termux")
                10268 -> ResolvedAppMetadata("com.denied.app", "Denied App")
                else -> ResolvedAppMetadata(fallbackPackage ?: "uid.$uid", "UID $uid")
            }

        override fun selfPackageName(): String = "com.hankyleisplay.rootdeck"
        override fun selfUid(): Int = 10333
        override fun getInstalledPackages(): List<InstalledPackageInfo> = installed
        override fun detectInstalledRootManagers(): List<InstalledRootManager> = managers
    }

    private fun magiskProbeOutput(withLeftoverKsud: Boolean = false): String = buildString {
        appendLine("SU_VERSION=28.1:MAGISKSU")
        appendLine("SU_SELINUX=u:r:magisk:s0")
        appendLine("MAGISK_DAEMON_VER=28.1:MAGISK")
        appendLine("MAGISK_DAEMON_CODE=28100")
        appendLine("MAGISK_PATH=/debug_ramdisk/.magisk")
        appendLine("MAGISK_SELF_POLICY=policy=2")
        if (withLeftoverKsud) {
            appendLine("KSU_USERSPACE_VER=ksud 3.4.2")
            appendLine("KSU_KERNEL_VER=Kernel Version: 12345")
            appendLine(RootCommandBuilder.PROBE_KSU_PROFILE_START)
            appendLine("""{"key":"com.hankyleisplay.rootdeck","uid":10333,"stored":false,"allow_su":false}""")
            appendLine(RootCommandBuilder.PROBE_KSU_PROFILE_END)
        }
    }

    private fun ksuProbeOutput(): String = """
        SU_VERSION=3.4.2:KernelSU
        SU_SELINUX=u:r:su:s0
        KSU_USERSPACE_VER=ksud 3.4.2
        KSU_KERNEL_VER=Kernel Version: 12345
        KSU_DEBUG_INFO=lkm: true;
        ${RootCommandBuilder.PROBE_KSU_PROFILE_START}
        {"key":"com.hankyleisplay.rootdeck","uid":10333,"stored":true,"allow_su":true}
        ${RootCommandBuilder.PROBE_KSU_PROFILE_END}
    """.trimIndent()

    @Test
    fun realRootSystemRepositoryDetectsMagiskEvenWithLeftoverKsudAndHandlesNoRoot() = runTest {
        val shell = FakeRootShell(
            probe = SuProbeResult(
                accessState = RootAccessState.GRANTED,
                suBinaryFound = true,
                result = ShellResult(0, "uid=0(root) gid=0(root)", ""),
            ),
        ) { cmd ->
            when (cmd) {
                is RootCommand.ProbeActiveBackend -> ShellResult(0, magiskProbeOutput(withLeftoverKsud = true), "")
                RootCommand.GetEnforce -> ShellResult(0, "Enforcing", "")
                RootCommand.CheckZygiskStatus -> ShellResult(0, "ACTIVE=1", "")
                RootCommand.CheckDenyListStatus -> ShellResult(0, "DenyList is enforced", "")
                RootCommand.RebootRecovery -> ShellResult(1, "", "permission denied")
                else -> ShellResult(0, "", "")
            }
        }

        val repo = RealRootSystemRepository(shell, fakeDeviceProvider, FakeResolver())
        val granted = repo.refreshStatus()
        assertEquals(RootAccessState.GRANTED, granted.accessState)
        assertEquals(RootBackend.MAGISK, granted.backend)
        assertEquals("28.1:MAGISK (28100)", granted.backendVersion)
        assertTrue(repo.observeSystemIntegrity().value.zygiskActive)
        assertTrue(repo.observeSystemIntegrity().value.selinuxEnforcing)
        assertTrue(repo.observeSystemIntegrity().value.denyListActive)
        assertFalse(repo.observeSystemIntegrity().value.playIntegrityChecked)

        val actionRes = repo.executeQuickAction(QuickActionType.RECOVERY)
        assertFalse(actionRes.success)
        assertEquals("permission denied", actionRes.errorMessage)

        shell.probe = SuProbeResult(
            accessState = RootAccessState.NO_ROOT,
            suBinaryFound = false,
            result = ShellResult(-1, "", "", errorMessage = "No su binary"),
        )
        val noRoot = repo.refreshStatus()
        assertEquals(RootAccessState.NO_ROOT, noRoot.accessState)
        assertFalse(noRoot.isRooted)
        assertFalse(repo.executeQuickAction(QuickActionType.REBOOT).success)
    }

    @Test
    fun realModuleRepositoryListsTogglesMarksRemoveAndBlocksIndeterminateZipInstall() = runTest {
        val sampleListing = """
            ${RootCommandBuilder.MOD_START}
            DIR_ID=zygisk_next
            DISABLED=0
            REMOVE=0
            UPDATE=0
            SIZE_KB=1024
            ${RootCommandBuilder.MOD_PROP_START}
            id=zygisk_next
            name=Zygisk Next
            version=v1.2.8
            versionCode=482
            author=Dr-TSNG
            description=Zygisk runtime
            ${RootCommandBuilder.MOD_END}
        """.trimIndent()

        var ambiguousBackend = false
        val shell = FakeRootShell(
            probe = SuProbeResult(RootAccessState.GRANTED, true, ShellResult(0, "uid=0(root)", "")),
        ) { cmd ->
            when (cmd) {
                is RootCommand.ProbeActiveBackend -> {
                    val out = if (ambiguousBackend) {
                        "SU_VERSION=generic\nSU_SELINUX=u:r:shell:s0"
                    } else {
                        magiskProbeOutput()
                    }
                    ShellResult(0, out, "")
                }
                RootCommand.GetEnforce -> ShellResult(0, "Enforcing", "")
                RootCommand.CheckZygiskStatus -> ShellResult(0, "ACTIVE=1", "")
                RootCommand.CheckDenyListStatus -> ShellResult(0, "", "")
                RootCommand.ListModules -> ShellResult(0, sampleListing, "")
                is RootCommand.SetModuleDisabled -> ShellResult(0, "", "")
                is RootCommand.SetModuleRemove -> ShellResult(0, "", "")
                is RootCommand.InstallModuleZip -> ShellResult(0, "- Installing module\n- Done", "")
                else -> ShellResult(0, "", "")
            }
        }

        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, FakeResolver())
        sysRepo.refreshStatus()
        val moduleRepo = RealModuleRepository(shell, sysRepo)

        assertTrue(moduleRepo.refreshModules().success)
        assertEquals(1, moduleRepo.observeModules().value.size)

        assertTrue(moduleRepo.setModuleEnabled("zygisk_next", false).success)
        assertFalse(moduleRepo.observeModules().value.single().isEnabled)

        assertTrue(moduleRepo.setModuleMarkedForRemoval("zygisk_next", true).success)
        assertTrue(moduleRepo.observeModules().value.single().isMarkedForRemoval)

        val countBefore = shell.executedCommands.size
        assertFalse(moduleRepo.setModuleEnabled("../bad", false).success)
        assertEquals(countBefore, shell.executedCommands.size)

        val stagedPath = "/data/user/0/com.hankyleisplay.rootdeck/cache/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip"
        val installRes = moduleRepo.installModuleZip(stagedPath)
        assertTrue(installRes.success)
        assertTrue(installRes.output.contains("Done"))

        assertFalse(moduleRepo.installModuleZip("/sdcard/evil.zip;id").success)

        // When backend is INDETERMINATE, ZIP install must be blocked before calling RootShell
        ambiguousBackend = true
        sysRepo.refreshStatus()
        assertEquals(RootBackend.INDETERMINATE, sysRepo.observeRootStatus().value.backend)
        val beforeBlocked = shell.executedCommands.size
        val blockedRes = moduleRepo.installModuleZip(stagedPath)
        assertFalse(blockedRes.success)
        assertEquals(beforeBlocked, shell.executedCommands.size)
    }

    @Test
    fun realSuperuserRepositorySupportsMagiskRwKsuProfileGetBatchAndUnsupportedFallback() = runTest {
        var mode = "MAGISK"
        val shell = FakeRootShell(
            probe = SuProbeResult(RootAccessState.GRANTED, true, ShellResult(0, "uid=0(root)", "")),
        ) { cmd ->
            when (cmd) {
                is RootCommand.ProbeActiveBackend -> when (mode) {
                    "MAGISK" -> ShellResult(0, magiskProbeOutput(), "")
                    "KSU", "KSU_UNSUPPORTED" -> ShellResult(0, ksuProbeOutput(), "")
                    else -> ShellResult(0, "SU_VERSION=generic", "")
                }
                RootCommand.ReadMagiskPolicies -> ShellResult(
                    0,
                    "logging=1|notification=1|policy=2|uid=10241|until=0\nlogging=0|notification=1|policy=1|uid=10268|until=0",
                    "",
                )
                is RootCommand.UpdateMagiskPolicy -> ShellResult(0, "", "")
                is RootCommand.KsuProfileGet -> if (mode == "KSU_UNSUPPORTED") {
                    ShellResult(2, "", "error: unrecognized subcommand 'profile'")
                } else {
                    ShellResult(0, """{"key":"com.hankyleisplay.rootdeck","uid":10333,"stored":true,"allow_su":true}""", "")
                }
                is RootCommand.KsuProfileGetBatch -> ShellResult(
                    0,
                    """
                        ${RootCommandBuilder.KSU_PROF_START}
                        PKG=com.hankyleisplay.rootdeck
                        {"key":"com.hankyleisplay.rootdeck","uid":10333,"stored":true,"allow_su":true}
                        ${RootCommandBuilder.KSU_PROF_END}
                        ${RootCommandBuilder.KSU_PROF_START}
                        PKG=com.termux
                        {"key":"com.termux","uid":10241,"stored":true,"allow_su":true}
                        ${RootCommandBuilder.KSU_PROF_END}
                        ${RootCommandBuilder.KSU_PROF_START}
                        PKG=com.denied.app
                        {"key":"com.denied.app","uid":10268,"stored":false,"allow_su":false}
                        ${RootCommandBuilder.KSU_PROF_END}
                    """.trimIndent(),
                    "",
                )
                else -> ShellResult(0, "", "")
            }
        }

        val resolver = FakeResolver()
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val suRepo = RealSuperuserRepository(shell, sysRepo, resolver)

        // Magisk read/write (includes RootDeck self + Termux + Denied App = 3)
        sysRepo.refreshStatus()
        assertTrue(suRepo.refreshPolicies().success)
        assertTrue(suRepo.observeCapabilities().value.canModify)
        assertEquals(3, suRepo.observeSuperuserApps().value.size)
        assertTrue(suRepo.setPolicy("com.termux", SuPolicy.DENY).success)
        assertEquals(
            SuPolicy.DENY,
            suRepo.observeSuperuserApps().value.first { it.packageName == "com.termux" }.policy,
        )

        // KernelSU read-only via `ksud profile get` batch
        mode = "KSU"
        sysRepo.refreshStatus()
        assertTrue(suRepo.refreshPolicies().success)
        assertFalse(suRepo.observeCapabilities().value.canModify)
        assertEquals(SuperuserNotice.KSU_READ_ONLY, suRepo.observeCapabilities().value.notice)
        val ksuApps = suRepo.observeSuperuserApps().value
        assertEquals(2, ksuApps.size) // RootDeck + Termux (unstored default com.denied.app excluded)
        assertTrue(ksuApps.all { it.policy == SuPolicy.ALLOW })
        assertFalse(suRepo.setPolicy("com.termux", SuPolicy.DENY).success)

        // KernelSU unsupported CLI degrades gracefully with RootDeck self-included and raw error in diagnostics only
        mode = "KSU_UNSUPPORTED"
        sysRepo.refreshStatus()
        assertTrue(suRepo.refreshPolicies().success)
        assertEquals(SuperuserNotice.KSU_UNSUPPORTED, suRepo.observeCapabilities().value.notice)
        assertEquals(1, suRepo.observeSuperuserApps().value.size)
        assertEquals("com.hankyleisplay.rootdeck", suRepo.observeSuperuserApps().value.single().packageName)
        assertEquals(SuPolicy.ALLOW, suRepo.observeSuperuserApps().value.single().policy)
        assertNotNull(suRepo.observeCapabilities().value.diagnostics)
        assertTrue(suRepo.observeCapabilities().value.diagnostics!!.contains("unrecognized subcommand"))

        // INDETERMINATE backend blocks policy modification
        mode = "INDETERMINATE"
        sysRepo.refreshStatus()
        assertTrue(suRepo.refreshPolicies().success)
        assertFalse(suRepo.observeCapabilities().value.canModify)
        assertEquals(SuperuserNotice.BACKEND_INDETERMINATE, suRepo.observeCapabilities().value.notice)
        assertFalse(suRepo.setPolicy("com.hankyleisplay.rootdeck", SuPolicy.DENY).success)
    }

    @Test
    fun switchableRepositoriesFlipBetweenRealAndMockModes() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val noRootShell = FakeRootShell(
            SuProbeResult(RootAccessState.NO_ROOT, false, ShellResult(-1, "", "", errorMessage = "no su")),
            suVisible = false,
        ) { ShellResult(-1, "", "", errorMessage = "no su") }

        val resolver = FakeResolver()
        val realSys = RealRootSystemRepository(noRootShell, fakeDeviceProvider, resolver)
        val mockSys = MockRootSystemRepository()
        val realMod = RealModuleRepository(noRootShell, realSys)
        val mockMod = MockModuleRepository()
        val realSu = RealSuperuserRepository(noRootShell, realSys, resolver)
        val mockSu = MockSuperuserRepository()

        val sys = SwitchableRootSystemRepository(realSys, mockSys, settingsRepo, scope)
        val mod = SwitchableModuleRepository(realMod, mockMod, settingsRepo, scope)
        val su = SwitchableSuperuserRepository(realSu, mockSu, settingsRepo, scope)

        sys.refreshStatus()
        advanceUntilIdle()
        assertEquals(RootAccessState.NO_ROOT, sys.observeRootStatus().value.accessState)
        assertEquals(0, mod.observeModules().value.size)

        settingsRepo.setUseMockMode(true)
        advanceUntilIdle()
        assertEquals(RootAccessState.MOCK, sys.observeRootStatus().value.accessState)
        assertEquals(7, mod.observeModules().value.size)
        assertEquals(9, su.observeSuperuserApps().value.size)
    }
}
