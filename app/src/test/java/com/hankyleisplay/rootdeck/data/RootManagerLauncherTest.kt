package com.hankyleisplay.rootdeck.data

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
import com.hankyleisplay.rootdeck.data.root.RootManagerIntentSpec
import com.hankyleisplay.rootdeck.data.root.RootShell
import com.hankyleisplay.rootdeck.data.root.ShellResult
import com.hankyleisplay.rootdeck.data.root.SuProbeResult
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.ui.state.DashboardEvent
import com.hankyleisplay.rootdeck.ui.state.DashboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RootManagerLauncherTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class ResumeFakeRootShell(
        var suVisible: Boolean = false,
        var probeResult: SuProbeResult = SuProbeResult(
            RootAccessState.NO_ROOT,
            false,
            ShellResult(-1, "", "", errorMessage = "no su"),
        ),
    ) : RootShell {
        var probeCalls = 0
        override fun hasVisibleSuBinary(): Boolean = suVisible
        override suspend fun probeSuAvailability(timeoutMs: Long): SuProbeResult {
            probeCalls++
            return probeResult
        }
        override suspend fun requestRootAccess(timeoutMs: Long): SuProbeResult = probeResult
        override suspend fun execute(command: RootCommand): ShellResult = when (command) {
            is RootCommand.ProbeActiveBackend -> ShellResult(
                0,
                """
                    SU_VERSION=3.4.2:KernelSU
                    SU_SELINUX=u:r:su:s0
                    KSU_USERSPACE_VER=ksud 3.4.2
                    KSU_KERNEL_VER=Kernel Version: 12345
                """.trimIndent(),
                "",
            )
            RootCommand.GetEnforce -> ShellResult(0, "Enforcing", "")
            RootCommand.CheckZygiskStatus -> ShellResult(0, "ACTIVE=0", "")
            RootCommand.CheckDenyListStatus -> ShellResult(0, "", "")
            else -> ShellResult(0, "", "")
        }
    }

    private val deviceProvider = object : DeviceInfoProvider {
        override fun readDeviceInfo(selinuxMode: String): DeviceInfo = DeviceInfo(
            model = "WSA Next",
            codename = "wsa",
            androidVersion = "15",
            apiLevel = 35,
            kernelVersion = "6.1.0",
            securityPatch = "2026-12-05",
            abi = "x86_64",
            selinuxMode = selinuxMode,
        )
    }

    private fun resolverWith(managers: List<InstalledRootManager>) = object : AppMetadataResolver {
        override fun resolveForUid(uid: Int, fallbackPackage: String?) =
            ResolvedAppMetadata(fallbackPackage ?: "uid.$uid", "App $uid")
        override fun selfPackageName(): String = "com.hankyleisplay.rootdeck"
        override fun selfUid(): Int = 10333
        override fun getInstalledPackages(): List<InstalledPackageInfo> = emptyList()
        override fun detectInstalledRootManagers(): List<InstalledRootManager> = managers
    }

    @Test
    fun intentSpecDeepLinksKsuNextToSuperuserAndFallsBackForOthers() {
        val ksuNext = RootManagerIntentSpec.deepLinkTarget("com.rifsxd.ksunext")
        assertNotNull(ksuNext)
        assertEquals("ACTION_SUPERUSER", ksuNext!!.action)
        assertEquals("com.rifsxd.ksunext.ui.MainActivity", ksuNext.className)

        assertNull(RootManagerIntentSpec.deepLinkTarget("me.weishu.kernelsu"))
        assertNull(RootManagerIntentSpec.deepLinkTarget("me.bmax.apatch"))
        assertNull(RootManagerIntentSpec.deepLinkTarget("com.topjohnwu.magisk"))
    }

    @Test
    fun ksuNextHiddenSuGuidesToManagerEvenIfMagiskApkAlsoInstalled() = runTest {
        val shell = ResumeFakeRootShell(suVisible = false)
        val resolver = resolverWith(
            listOf(
                InstalledRootManager(RootBackend.KERNEL_SU, "com.rifsxd.ksunext", "KernelSU Next"),
                InstalledRootManager(RootBackend.MAGISK, "com.topjohnwu.magisk", "Magisk"),
            ),
        )
        val repo = RealRootSystemRepository(shell, deviceProvider, resolver)

        val status = repo.preCheckStartup(everGranted = false, previouslyDenied = false)
        assertEquals(RootAccessState.MANAGER_GRANT_REQUIRED, status.accessState)
        assertEquals(RootBackend.KERNEL_SU, status.detectedManagerHint)
        assertEquals("com.rifsxd.ksunext", status.detectedManagerPackage)
        assertEquals("KernelSU Next", status.detectedManagerName)
        assertEquals(0, shell.probeCalls)
    }

    @Test
    fun onAppResumedAutoDetectsGrantAfterOpeningManagerAndDoesNotSpamOtherwise() = runTest {
        val shell = ResumeFakeRootShell(suVisible = false)
        val resolver = resolverWith(
            listOf(InstalledRootManager(RootBackend.KERNEL_SU, "com.rifsxd.ksunext", "KernelSU Next")),
        )
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val sysRepo = RealRootSystemRepository(shell, deviceProvider, resolver)
        val vm = DashboardViewModel(
            sysRepo,
            RealModuleRepository(shell, sysRepo),
            RealSuperuserRepository(shell, sysRepo, resolver),
            settingsRepo,
        )

        val events = mutableListOf<DashboardEvent>()
        val job = launch { vm.events.collect { events.add(it) } }

        vm.initializeOnStart()
        advanceUntilIdle()
        assertEquals(RootAccessState.MANAGER_GRANT_REQUIRED, vm.uiState.value.accessState)

        // Return before granting: rechecks once, does NOT persist denial
        vm.onAppResumed()
        advanceUntilIdle()
        assertEquals(RootAccessState.MANAGER_GRANT_REQUIRED, vm.uiState.value.accessState)
        assertFalse(settingsRepo.observeSettings().value.rootPreviouslyDenied)

        // User grants in KernelSU-Next Manager and switches back to RootDeck
        vm.markAwaitingManagerReturn()
        shell.suVisible = true
        shell.probeResult = SuProbeResult(RootAccessState.GRANTED, true, ShellResult(0, "uid=0(root)", ""))
        vm.onAppResumed()
        advanceUntilIdle()

        assertEquals(RootAccessState.GRANTED, vm.uiState.value.accessState)
        assertEquals(RootBackend.KERNEL_SU, vm.uiState.value.rootStatus.backend)
        assertTrue(settingsRepo.observeSettings().value.rootEverGranted)
        assertTrue(events.contains(DashboardEvent.RootGranted))

        job.cancel()
    }

    @Test
    fun onAppResumedDoesNotTriggerSuInNeedsRequestWithoutManagerReturn() = runTest {
        val shell = ResumeFakeRootShell(suVisible = true)
        val resolver = resolverWith(
            listOf(InstalledRootManager(RootBackend.MAGISK, "com.topjohnwu.magisk", "Magisk")),
        )
        val settingsRepo = InMemorySettingsRepository(AppSettings(useMockMode = false))
        val sysRepo = RealRootSystemRepository(shell, deviceProvider, resolver)
        val vm = DashboardViewModel(
            sysRepo,
            RealModuleRepository(shell, sysRepo),
            RealSuperuserRepository(shell, sysRepo, resolver),
            settingsRepo,
        )

        vm.initializeOnStart()
        advanceUntilIdle()
        assertEquals(RootAccessState.NEEDS_REQUEST, vm.uiState.value.accessState)

        vm.onAppResumed()
        advanceUntilIdle()
        assertEquals(0, shell.probeCalls)
    }
}
