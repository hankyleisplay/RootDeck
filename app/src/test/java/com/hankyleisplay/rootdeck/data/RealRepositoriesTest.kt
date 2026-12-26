package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.mock.MockModuleRepository
import com.hankyleisplay.rootdeck.data.mock.MockRootSystemRepository
import com.hankyleisplay.rootdeck.data.mock.MockSuperuserRepository
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.root.AppMetadataResolver
import com.hankyleisplay.rootdeck.data.root.DeviceInfoProvider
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealRepositoriesTest {

    private class FakeRootShell(
        var probe: SuProbeResult,
        private val handler: (RootCommand) -> ShellResult,
    ) : RootShell {
        val executedCommands = mutableListOf<RootCommand>()

        override suspend fun probeSuAvailability(): SuProbeResult = probe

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

    private val fakeResolver = object : AppMetadataResolver {
        override fun resolveForUid(uid: Int, fallbackPackage: String?): ResolvedAppMetadata =
            when (uid) {
                10241 -> ResolvedAppMetadata("com.termux", "Termux")
                10268 -> ResolvedAppMetadata("com.denied.app", "Denied App")
                else -> ResolvedAppMetadata(fallbackPackage ?: "uid.$uid", "UID $uid")
            }
    }

    @Test
    fun realRootSystemRepositoryDetectsMagiskAndNoRootAndDenied() = runTest {
        val shell = FakeRootShell(
            probe = SuProbeResult(
                accessState = RootAccessState.GRANTED,
                suBinaryFound = true,
                result = ShellResult(0, "uid=0(root) gid=0(root)", ""),
            ),
        ) { cmd ->
            when (cmd) {
                RootCommand.DetectKsuVersion -> ShellResult(127, "", "")
                RootCommand.DetectApatchVersion -> ShellResult(127, "", "")
                RootCommand.DetectMagiskVersion -> ShellResult(0, "28.1:MAGISK\n28100", "")
                RootCommand.GetEnforce -> ShellResult(0, "Enforcing", "")
                RootCommand.CheckZygiskStatus -> ShellResult(0, "ACTIVE=1", "")
                RootCommand.CheckDenyListStatus -> ShellResult(0, "DenyList is enforced", "")
                RootCommand.RebootRecovery -> ShellResult(1, "", "permission denied")
                else -> ShellResult(0, "", "")
            }
        }

        val repo = RealRootSystemRepository(shell, fakeDeviceProvider)
        val granted = repo.refreshStatus()
        assertEquals(RootAccessState.GRANTED, granted.accessState)
        assertEquals(RootBackend.MAGISK, granted.backend)
        assertEquals("28.1:MAGISK (28100)", granted.backendVersion)
        assertTrue(repo.observeSystemIntegrity().value.zygiskActive)
        assertTrue(repo.observeSystemIntegrity().value.selinuxEnforcing)
        assertTrue(repo.observeSystemIntegrity().value.denyListActive)
        assertFalse(repo.observeSystemIntegrity().value.playIntegrityChecked)

        // Error surfacing on quick action failure
        val actionRes = repo.executeQuickAction(QuickActionType.RECOVERY)
        assertFalse(actionRes.success)
        assertEquals("permission denied", actionRes.errorMessage)

        // No-Root degradation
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
    fun realModuleRepositoryListsTogglesMarksRemoveAndInstallsZip() = runTest {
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

        val shell = FakeRootShell(
            probe = SuProbeResult(
                RootAccessState.GRANTED,
                true,
                ShellResult(0, "uid=0(root)", ""),
            ),
        ) { cmd ->
            when (cmd) {
                RootCommand.DetectKsuVersion -> ShellResult(127, "", "")
                RootCommand.DetectApatchVersion -> ShellResult(127, "", "")
                RootCommand.DetectMagiskVersion -> ShellResult(0, "28.1:MAGISK\n28100", "")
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

        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider)
        sysRepo.refreshStatus()
        val moduleRepo = RealModuleRepository(shell, sysRepo)

        assertTrue(moduleRepo.refreshModules().success)
        assertEquals(1, moduleRepo.observeModules().value.size)

        assertTrue(moduleRepo.setModuleEnabled("zygisk_next", false).success)
        assertFalse(moduleRepo.observeModules().value.single().isEnabled)

        assertTrue(moduleRepo.setModuleMarkedForRemoval("zygisk_next", true).success)
        assertTrue(moduleRepo.observeModules().value.single().isMarkedForRemoval)

        // Rejects unsafe module IDs without calling shell
        val countBefore = shell.executedCommands.size
        assertFalse(moduleRepo.setModuleEnabled("../bad", false).success)
        assertEquals(countBefore, shell.executedCommands.size)

        // Valid staged ZIP installs cleanly
        val stagedPath = "/data/user/0/com.hankyleisplay.rootdeck/cache/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip"
        val installRes = moduleRepo.installModuleZip(stagedPath)
        assertTrue(installRes.success)
        assertTrue(installRes.output.contains("Done"))

        // Rejects unsafe ZIP path
        assertFalse(moduleRepo.installModuleZip("/sdcard/evil.zip;id").success)
    }

    @Test
    fun realSuperuserRepositorySupportsMagiskReadWriteAndKsuReadOnly() = runTest {
        var backendIsKsu = false
        val shell = FakeRootShell(
            probe = SuProbeResult(
                RootAccessState.GRANTED,
                true,
                ShellResult(0, "uid=0(root)", ""),
            ),
        ) { cmd ->
            when (cmd) {
                RootCommand.DetectKsuVersion -> if (backendIsKsu) ShellResult(0, "KSU_BIN=ksud\nksud 1.0.5", "") else ShellResult(127, "", "")
                RootCommand.DetectApatchVersion -> ShellResult(127, "", "")
                RootCommand.DetectMagiskVersion -> ShellResult(0, "28.1:MAGISK\n28100", "")
                RootCommand.ReadMagiskPolicies -> ShellResult(
                    0,
                    "logging=1|notification=1|policy=2|uid=10241|until=0\nlogging=0|notification=1|policy=1|uid=10268|until=0",
                    "",
                )
                is RootCommand.UpdateMagiskPolicy -> ShellResult(0, "", "")
                RootCommand.ReadKsuProfiles -> ShellResult(0, """[{"uid":10241,"key":"com.termux","allow_su":true}]""", "")
                else -> ShellResult(0, "", "")
            }
        }

        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider)
        val suRepo = RealSuperuserRepository(shell, sysRepo, fakeResolver)

        // Magisk read/write
        sysRepo.refreshStatus()
        assertTrue(suRepo.refreshPolicies().success)
        assertTrue(suRepo.observeCapabilities().value.canModify)
        assertEquals(2, suRepo.observeSuperuserApps().value.size)
        assertTrue(suRepo.setPolicy("com.termux", SuPolicy.DENY).success)
        assertEquals(
            SuPolicy.DENY,
            suRepo.observeSuperuserApps().value.first { it.packageName == "com.termux" }.policy,
        )

        // KernelSU read-only fallback
        backendIsKsu = true
        sysRepo.refreshStatus()
        assertTrue(suRepo.refreshPolicies().success)
        assertFalse(suRepo.observeCapabilities().value.canModify)
        assertEquals(SuperuserNotice.KSU_READ_ONLY, suRepo.observeCapabilities().value.notice)
        assertFalse(suRepo.setPolicy("com.termux", SuPolicy.DENY).success)
    }

    @Test
    fun switchableRepositoriesFlipBetweenRealAndMockModes() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val noRootShell = FakeRootShell(
            SuProbeResult(RootAccessState.NO_ROOT, false, ShellResult(-1, "", "", errorMessage = "no su")),
        ) { ShellResult(-1, "", "", errorMessage = "no su") }

        val realSys = RealRootSystemRepository(noRootShell, fakeDeviceProvider)
        val mockSys = MockRootSystemRepository()
        val realMod = RealModuleRepository(noRootShell, realSys)
        val mockMod = MockModuleRepository()
        val realSu = RealSuperuserRepository(noRootShell, realSys, fakeResolver)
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
