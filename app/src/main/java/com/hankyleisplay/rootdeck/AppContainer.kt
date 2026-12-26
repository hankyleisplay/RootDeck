package com.hankyleisplay.rootdeck

import android.content.Context
import com.hankyleisplay.rootdeck.data.mock.MockModuleRepository
import com.hankyleisplay.rootdeck.data.mock.MockRootSystemRepository
import com.hankyleisplay.rootdeck.data.mock.MockSuperuserRepository
import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.preferences.SharedPreferencesSettingsRepository
import com.hankyleisplay.rootdeck.data.root.AndroidAppMetadataResolver
import com.hankyleisplay.rootdeck.data.root.AndroidDeviceInfoProvider
import com.hankyleisplay.rootdeck.data.root.ProcessRootShell
import com.hankyleisplay.rootdeck.data.root.RealModuleRepository
import com.hankyleisplay.rootdeck.data.root.RealRootSystemRepository
import com.hankyleisplay.rootdeck.data.root.RealSuperuserRepository
import com.hankyleisplay.rootdeck.data.root.RootCommand
import com.hankyleisplay.rootdeck.data.root.RootShell
import com.hankyleisplay.rootdeck.data.root.ShellResult
import com.hankyleisplay.rootdeck.data.root.SuProbeResult
import com.hankyleisplay.rootdeck.data.root.SwitchableModuleRepository
import com.hankyleisplay.rootdeck.data.root.SwitchableRootSystemRepository
import com.hankyleisplay.rootdeck.data.root.SwitchableSuperuserRepository
import com.hankyleisplay.rootdeck.data.root.ZipStagingHelper
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.repository.ModuleRepository
import com.hankyleisplay.rootdeck.domain.repository.RootSystemRepository
import com.hankyleisplay.rootdeck.domain.repository.SettingsRepository
import com.hankyleisplay.rootdeck.domain.repository.SuperuserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container isolating repository implementations from ViewModels and UI.
 * In v0.2.0, DefaultAppContainer wires Real* repositories by default and supports instant
 * runtime switching to Mock showcase mode via Settings.
 */
interface AppContainer {
    val rootSystemRepository: RootSystemRepository
    val moduleRepository: ModuleRepository
    val superuserRepository: SuperuserRepository
    val settingsRepository: SettingsRepository
    val zipStagingHelper: ZipStagingHelper?
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val settingsRepository: SettingsRepository = SharedPreferencesSettingsRepository(context)
    override val zipStagingHelper: ZipStagingHelper = ZipStagingHelper(context)

    private val rootShell: RootShell = ProcessRootShell()
    private val deviceInfoProvider = AndroidDeviceInfoProvider()
    private val appMetadataResolver = AndroidAppMetadataResolver(context)

    private val realRootSystemRepository = RealRootSystemRepository(
        rootShell = rootShell,
        deviceInfoProvider = deviceInfoProvider,
    )
    private val realModuleRepository = RealModuleRepository(
        rootShell = rootShell,
        rootSystemRepository = realRootSystemRepository,
    )
    private val realSuperuserRepository = RealSuperuserRepository(
        rootShell = rootShell,
        rootSystemRepository = realRootSystemRepository,
        appMetadataResolver = appMetadataResolver,
    )

    private val mockRootSystemRepository = MockRootSystemRepository()
    private val mockModuleRepository = MockModuleRepository()
    private val mockSuperuserRepository = MockSuperuserRepository()

    override val rootSystemRepository: RootSystemRepository = SwitchableRootSystemRepository(
        realDelegate = realRootSystemRepository,
        mockDelegate = mockRootSystemRepository,
        settingsRepository = settingsRepository,
        scope = appScope,
    )
    override val moduleRepository: ModuleRepository = SwitchableModuleRepository(
        realDelegate = realModuleRepository,
        mockDelegate = mockModuleRepository,
        settingsRepository = settingsRepository,
        scope = appScope,
    )
    override val superuserRepository: SuperuserRepository = SwitchableSuperuserRepository(
        realDelegate = realSuperuserRepository,
        mockDelegate = mockSuperuserRepository,
        settingsRepository = settingsRepository,
        scope = appScope,
    )
}

class MockAppContainer(
    initialSettings: AppSettings = AppSettings(useMockMode = true),
) : AppContainer {
    override val rootSystemRepository: RootSystemRepository = MockRootSystemRepository()
    override val moduleRepository: ModuleRepository = MockModuleRepository()
    override val superuserRepository: SuperuserRepository = MockSuperuserRepository()
    override val settingsRepository: SettingsRepository = InMemorySettingsRepository(initialSettings)
    override val zipStagingHelper: ZipStagingHelper? = null
}

/**
 * Preview/screenshot container simulating a device without Root access while exposing realistic DeviceInfo.
 */
class NoRootPreviewContainer(
    initialSettings: AppSettings = AppSettings(useMockMode = false),
    deviceInfo: DeviceInfo = DeviceInfo(
        model = "Pixel 9 Pro",
        codename = "caiman",
        androidVersion = "15",
        apiLevel = 35,
        kernelVersion = "6.1.99-android15-8-gki",
        securityPatch = "2026-12-05",
        abi = "arm64-v8a",
        selinuxMode = "Enforcing",
    ),
) : AppContainer {
    private val noRootShell = object : RootShell {
        override suspend fun probeSuAvailability(): SuProbeResult = SuProbeResult(
            accessState = RootAccessState.NO_ROOT,
            suBinaryFound = false,
            result = ShellResult(exitCode = -1, stdout = "", stderr = "", errorMessage = "找不到 su 執行檔"),
        )

        override suspend fun execute(command: RootCommand): ShellResult =
            ShellResult(exitCode = -1, stdout = "", stderr = "", errorMessage = "找不到 su 執行檔")
    }

    private val provider = object : com.hankyleisplay.rootdeck.data.root.DeviceInfoProvider {
        override fun readDeviceInfo(selinuxMode: String): DeviceInfo = deviceInfo
    }

    private val resolver = object : com.hankyleisplay.rootdeck.data.root.AppMetadataResolver {
        override fun resolveForUid(uid: Int, fallbackPackage: String?) =
            com.hankyleisplay.rootdeck.data.root.ResolvedAppMetadata(
                packageName = fallbackPackage ?: "uid.$uid",
                appName = "UID $uid",
            )
    }

    override val rootSystemRepository: RootSystemRepository = RealRootSystemRepository(noRootShell, provider)
    override val moduleRepository: ModuleRepository = RealModuleRepository(noRootShell, rootSystemRepository)
    override val superuserRepository: SuperuserRepository = RealSuperuserRepository(noRootShell, rootSystemRepository, resolver)
    override val settingsRepository: SettingsRepository = InMemorySettingsRepository(initialSettings)
    override val zipStagingHelper: ZipStagingHelper? = null
}
