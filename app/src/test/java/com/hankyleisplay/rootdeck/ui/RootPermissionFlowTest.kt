package com.hankyleisplay.rootdeck.ui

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
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.ui.state.DashboardEvent
import com.hankyleisplay.rootdeck.ui.state.DashboardViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RootPermissionFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FlowFakeRootShell(
        var suVisible: Boolean = true,
        var onRequest: suspend (Long) -> SuProbeResult = {
            SuProbeResult(RootAccessState.GRANTED, true, ShellResult(0, "uid=0(root)", ""))
        },
        var onProbe: suspend (Long) -> SuProbeResult = {
            SuProbeResult(RootAccessState.NO_ROOT, false, ShellResult(-1, "", "", errorMessage = "no su"))
        },
        var onExecute: (RootCommand) -> ShellResult = { cmd ->
            when (cmd) {
                is RootCommand.ProbeActiveBackend -> ShellResult(
                    0,
                    """
                        SU_VERSION=28.1:MAGISKSU
                        SU_SELINUX=u:r:magisk:s0
                        MAGISK_DAEMON_VER=28.1:MAGISK
                        MAGISK_DAEMON_CODE=28100
                        MAGISK_SELF_POLICY=policy=2
                    """.trimIndent(),
                    "",
                )
                RootCommand.GetEnforce -> ShellResult(0, "Enforcing", "")
                RootCommand.CheckZygiskStatus -> ShellResult(0, "ACTIVE=1", "")
                RootCommand.CheckDenyListStatus -> ShellResult(0, "DenyList is enforced", "")
                RootCommand.ListModules -> ShellResult(
                    0,
                    """
                        ${RootCommandBuilder.MOD_START}
                        DIR_ID=test_mod
                        DISABLED=0
                        REMOVE=0
                        UPDATE=0
                        SIZE_KB=128
                        ${RootCommandBuilder.MOD_PROP_START}
                        id=test_mod
                        name=Test Module
                        version=1.0
                        versionCode=1
                        author=Tester
                        description=Hello
                        ${RootCommandBuilder.MOD_END}
                    """.trimIndent(),
                    "",
                )
                RootCommand.ReadMagiskPolicies -> ShellResult(
                    0,
                    "logging=1|notification=1|policy=2|uid=10241|until=0",
                    "",
                )
                else -> ShellResult(0, "", "")
            }
        },
    ) : RootShell {
        var probeCallCount = 0
        var requestCallCount = 0
        var lastRequestTimeoutMs: Long? = null

        override fun hasVisibleSuBinary(): Boolean = suVisible

        override suspend fun probeSuAvailability(timeoutMs: Long): SuProbeResult {
            probeCallCount++
            return onProbe(timeoutMs)
        }

        override suspend fun requestRootAccess(timeoutMs: Long): SuProbeResult {
            requestCallCount++
            lastRequestTimeoutMs = timeoutMs
            return onRequest(timeoutMs)
        }

        override suspend fun execute(command: RootCommand): ShellResult = onExecute(command)
    }

    private val fakeDeviceProvider = object : DeviceInfoProvider {
        override fun readDeviceInfo(selinuxMode: String): DeviceInfo = DeviceInfo(
            model = "WSA Test",
            codename = "wsa",
            androidVersion = "15",
            apiLevel = 35,
            kernelVersion = "6.1.0",
            securityPatch = "2026-12-05",
            abi = "x86_64",
            selinuxMode = selinuxMode,
        )
    }

    private class FakeResolver(
        var managers: List<InstalledRootManager> = emptyList(),
    ) : AppMetadataResolver {
        override fun resolveForUid(uid: Int, fallbackPackage: String?): ResolvedAppMetadata =
            ResolvedAppMetadata(fallbackPackage ?: "uid.$uid", "App $uid")

        override fun selfPackageName(): String = "com.hankyleisplay.rootdeck"
        override fun selfUid(): Int = 10333
        override fun getInstalledPackages(): List<InstalledPackageInfo> = emptyList()
        override fun detectInstalledRootManagers(): List<InstalledRootManager> = managers
    }

    private fun magiskManagers() = listOf(
        InstalledRootManager(RootBackend.MAGISK, "com.topjohnwu.magisk", "Magisk"),
    )

    private fun ksuManagers() = listOf(
        InstalledRootManager(RootBackend.KERNEL_SU, "com.rifsxd.ksunext", "KernelSU Next"),
    )

    @Test
    fun firstLaunchStaysNeedsRequestWithoutCallingSu() = runTest {
        val shell = FlowFakeRootShell(suVisible = true)
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, FakeResolver(magiskManagers()))
        val modRepo = RealModuleRepository(shell, sysRepo)
        val suRepo = RealSuperuserRepository(shell, sysRepo, FakeResolver())
        val vm = DashboardViewModel(sysRepo, modRepo, suRepo, settingsRepo)

        vm.initializeOnStart()
        advanceUntilIdle()

        assertEquals(RootAccessState.NEEDS_REQUEST, vm.uiState.value.accessState)
        assertEquals(0, shell.probeCallCount)
        assertEquals(0, shell.requestCallCount)
    }

    @Test
    fun explicitRequestTransitionsThroughRequestingToGrantedAndAutoRefreshes() = runTest {
        val gate = CompletableDeferred<SuProbeResult>()
        val shell = FlowFakeRootShell(
            suVisible = true,
            onRequest = { gate.await() },
        )
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val resolver = FakeResolver(magiskManagers())
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val modRepo = RealModuleRepository(shell, sysRepo)
        val suRepo = RealSuperuserRepository(shell, sysRepo, resolver)
        val vm = DashboardViewModel(sysRepo, modRepo, suRepo, settingsRepo)

        val events = mutableListOf<DashboardEvent>()
        val job = launch { vm.events.collect { events.add(it) } }

        vm.requestRootAccess()
        runCurrent()

        assertEquals(RootAccessState.REQUESTING, vm.uiState.value.accessState)
        assertEquals(RootShell.REQUEST_ROOT_TIMEOUT_MS, shell.lastRequestTimeoutMs)
        assertEquals(60_000L, shell.lastRequestTimeoutMs)

        gate.complete(SuProbeResult(RootAccessState.GRANTED, true, ShellResult(0, "uid=0(root)", "")))
        advanceUntilIdle()

        assertEquals(RootAccessState.GRANTED, vm.uiState.value.accessState)
        assertEquals(RootBackend.MAGISK, vm.uiState.value.rootStatus.backend)
        assertEquals(1, vm.uiState.value.totalModulesCount)
        assertEquals(2, vm.uiState.value.grantedAppsCount) // RootDeck self + uid 10241
        assertTrue(settingsRepo.observeSettings().value.rootEverGranted)
        assertFalse(settingsRepo.observeSettings().value.rootPreviouslyDenied)
        assertTrue(events.contains(DashboardEvent.RootGranted))

        job.cancel()
    }

    @Test
    fun deniedGrantIsRememberedAndSkipsSuOnNextStartup() = runTest {
        val shell = FlowFakeRootShell(
            suVisible = true,
            onRequest = {
                SuProbeResult(RootAccessState.DENIED, true, ShellResult(13, "", "Permission denied"))
            },
        )
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val resolver = FakeResolver(magiskManagers())
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val vm = DashboardViewModel(
            sysRepo,
            RealModuleRepository(shell, sysRepo),
            RealSuperuserRepository(shell, sysRepo, resolver),
            settingsRepo,
        )

        vm.requestRootAccess()
        advanceUntilIdle()

        assertEquals(RootAccessState.DENIED, vm.uiState.value.accessState)
        assertFalse(settingsRepo.observeSettings().value.rootEverGranted)
        assertTrue(settingsRepo.observeSettings().value.rootPreviouslyDenied)

        // Next launch: must stay DENIED without running su again
        val secondSysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val secondVm = DashboardViewModel(
            secondSysRepo,
            RealModuleRepository(shell, secondSysRepo),
            RealSuperuserRepository(shell, secondSysRepo, resolver),
            settingsRepo,
        )
        secondVm.initializeOnStart()
        advanceUntilIdle()

        assertEquals(RootAccessState.DENIED, secondVm.uiState.value.accessState)
        assertEquals(0, shell.probeCallCount)
        assertEquals(1, shell.requestCallCount)
    }

    @Test
    fun timeoutIsDistinctFromDeniedAndDoesNotPersistDenial() = runTest {
        val shell = FlowFakeRootShell(
            suVisible = true,
            onRequest = {
                SuProbeResult(
                    RootAccessState.TIMED_OUT,
                    true,
                    ShellResult(-1, "", "", timedOut = true, errorMessage = "等待 su 回應逾時（>60s）"),
                )
            },
        )
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val resolver = FakeResolver(magiskManagers())
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val vm = DashboardViewModel(
            sysRepo,
            RealModuleRepository(shell, sysRepo),
            RealSuperuserRepository(shell, sysRepo, resolver),
            settingsRepo,
        )

        vm.requestRootAccess()
        advanceUntilIdle()

        assertEquals(RootAccessState.TIMED_OUT, vm.uiState.value.accessState)
        assertFalse(settingsRepo.observeSettings().value.rootPreviouslyDenied)
    }

    @Test
    fun ksuManagerWithoutVisibleSuGuidesToManagerGrantRequired() = runTest {
        val shell = FlowFakeRootShell(suVisible = false)
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val resolver = FakeResolver(ksuManagers())
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val vm = DashboardViewModel(
            sysRepo,
            RealModuleRepository(shell, sysRepo),
            RealSuperuserRepository(shell, sysRepo, resolver),
            settingsRepo,
        )

        vm.initializeOnStart()
        advanceUntilIdle()

        assertEquals(RootAccessState.MANAGER_GRANT_REQUIRED, vm.uiState.value.accessState)
        assertEquals(RootBackend.KERNEL_SU, vm.uiState.value.rootStatus.detectedManagerHint)
        assertEquals(0, shell.probeCallCount)
        assertEquals(0, shell.requestCallCount)
    }

    @Test
    fun noSuAndNoManagerResultsInNoRoot() = runTest {
        val shell = FlowFakeRootShell(
            suVisible = false,
            onRequest = {
                SuProbeResult(RootAccessState.NO_ROOT, false, ShellResult(-1, "", "", errorMessage = "No su"))
            },
        )
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val resolver = FakeResolver(emptyList())
        val sysRepo = RealRootSystemRepository(shell, fakeDeviceProvider, resolver)
        val vm = DashboardViewModel(
            sysRepo,
            RealModuleRepository(shell, sysRepo),
            RealSuperuserRepository(shell, sysRepo, resolver),
            settingsRepo,
        )

        vm.requestRootAccess()
        advanceUntilIdle()

        assertEquals(RootAccessState.NO_ROOT, vm.uiState.value.accessState)
        assertFalse(settingsRepo.observeSettings().value.rootPreviouslyDenied)
    }
}
