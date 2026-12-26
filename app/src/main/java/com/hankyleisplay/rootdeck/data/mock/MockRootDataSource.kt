package com.hankyleisplay.rootdeck.data.mock

import com.hankyleisplay.rootdeck.domain.model.AppIconType
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.ModuleIconType
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity

object MockRootDataSource {
    const val DEFAULT_CHECKED_EPOCH_MS = 1_798_204_800_000L

    fun initialRootStatus(): RootStatus = RootStatus(
        isRooted = true,
        backend = RootBackend.KERNEL_SU,
        backendVersion = "v1.0.5 (12086)",
        suVersion = "1.0.5-KSU",
        workingMode = "GKI LKM (Mock)",
        lastCheckedEpochMs = DEFAULT_CHECKED_EPOCH_MS,
        accessState = RootAccessState.MOCK,
    )

    fun initialDeviceInfo(): DeviceInfo = DeviceInfo(
        model = "Pixel 9 Pro",
        codename = "caiman",
        androidVersion = "15",
        apiLevel = 35,
        kernelVersion = "6.1.99-android15-8-gki",
        securityPatch = "2026-12-05",
        abi = "arm64-v8a",
        selinuxMode = "Enforcing",
    )

    fun initialSystemIntegrity(): SystemIntegrity = SystemIntegrity(
        basicIntegrity = true,
        deviceIntegrity = true,
        strongIntegrity = false,
        zygiskActive = true,
        selinuxEnforcing = true,
        denyListActive = true,
        playIntegrityChecked = true,
    )

    fun initialModules(): List<RootModule> = listOf(
        RootModule(
            id = "zygisk_next",
            name = "Zygisk Next",
            version = "v1.2.8",
            versionCode = 482,
            author = "5ec1cff / Dr-TSNG",
            descriptionZh = "獨立於 Magisk 的 Zygisk 實作，為 KernelSU 與 APatch 提供穩定的模組掛載環境。",
            descriptionEn = "Standalone implementation of Zygisk providing stable runtime injection for KernelSU and APatch.",
            tags = listOf("Zygisk", "Core"),
            sizeBytes = 6_710_886L,
            isEnabled = true,
            iconType = ModuleIconType.ZYGISK,
        ),
        RootModule(
            id = "play_integrity_fix",
            name = "Play Integrity Fix",
            version = "v18.9",
            versionCode = 18900,
            author = "chiteroman",
            descriptionZh = "自動更新驗證指紋與屬性，協助裝置通過基礎與裝置層級的系統完整性檢查。",
            descriptionEn = "Maintains verified device fingerprint props to help pass Basic and Device integrity checks.",
            tags = listOf("Integrity", "Security"),
            sizeBytes = 1_258_291L,
            isEnabled = true,
            iconType = ModuleIconType.SECURITY,
        ),
        RootModule(
            id = "lsposed_it",
            name = "LSPosed Framework",
            version = "v1.10.1",
            versionCode = 7112,
            author = "LSPosed Team",
            descriptionZh = "基於 Zygisk 的現代化 Xposed 框架，支援依範圍隔離載入與細緻的模組控制。",
            descriptionEn = "Modern ART hooking framework built on Zygisk with per-app scoping and strict isolation.",
            tags = listOf("Framework", "Zygisk"),
            sizeBytes = 14_889_779L,
            isEnabled = true,
            iconType = ModuleIconType.FRAMEWORK,
        ),
        RootModule(
            id = "tricky_store",
            name = "Tricky Store",
            version = "v1.2.1",
            versionCode = 158,
            author = "5ec1cff",
            descriptionZh = "透過 Keystore 憑證鏈管理改善金鑰驗證相容性，支援目標應用程式清單設定。",
            descriptionEn = "Keystore attestation chain helper with per-package target configuration.",
            tags = listOf("Security", "Keystore"),
            sizeBytes = 4_089_446L,
            isEnabled = false,
            iconType = ModuleIconType.KEY,
        ),
        RootModule(
            id = "systemless_hosts",
            name = "Systemless Hosts",
            version = "v2.4",
            versionCode = 24,
            author = "RootDeck Community",
            descriptionZh = "以無系統修改方式掛載 /etc/hosts，供廣告阻擋與本機網域對應工具使用。",
            descriptionEn = "Systemless mount overlay for /etc/hosts used by local domain mapping and ad blockers.",
            tags = listOf("Network", "System"),
            sizeBytes = 184_320L,
            isEnabled = true,
            iconType = ModuleIconType.NETWORK,
        ),
        RootModule(
            id = "adguard_cert",
            name = "User CA Trust",
            version = "v1.6",
            versionCode = 16,
            author = "LocalSec",
            descriptionZh = "安全同步使用者自行匯入的 TLS 除錯憑證至系統信任區，方便本機網路分析。",
            descriptionEn = "Safely mirrors user-installed TLS debugging certificates into the system trust store.",
            tags = listOf("Security", "DNS"),
            sizeBytes = 524_288L,
            isEnabled = false,
            iconType = ModuleIconType.DNS,
        ),
        RootModule(
            id = "font_noto_tc",
            name = "Noto Sans TC System Font",
            version = "v2.0.1",
            versionCode = 201,
            author = "CJK Typography",
            descriptionZh = "以 systemless 方式替換繁體中文介面字體，提供更清晰的閱讀體驗與字重階層。",
            descriptionEn = "Systemless Traditional Chinese font override delivering crisp legibility and balanced weights.",
            tags = listOf("UI", "Font"),
            sizeBytes = 28_730_982L,
            isEnabled = true,
            iconType = ModuleIconType.SYSTEM,
        ),
    )

    fun initialSuperuserApps(): List<SuperuserApp> = listOf(
        SuperuserApp(
            uid = 10241,
            packageName = "com.termux",
            appName = "Termux",
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.TERMINAL,
            requestCount = 128,
            lastActionTimeLabel = "2 分鐘前",
        ),
        SuperuserApp(
            uid = 10256,
            packageName = "com.machiav3lli.backup",
            appName = "Neo Backup",
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.BACKUP,
            requestCount = 42,
            lastActionTimeLabel = "1 小時前",
        ),
        SuperuserApp(
            uid = 10268,
            packageName = "io.github.vvb2060.mahoshojo",
            appName = "Momo Detector",
            policy = SuPolicy.DENY,
            iconType = AppIconType.SHIELD,
            requestCount = 3,
            lastActionTimeLabel = "昨天",
        ),
        SuperuserApp(
            uid = 10275,
            packageName = "pl.solidexplorer2",
            appName = "Solid Explorer",
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.FOLDER,
            requestCount = 67,
            lastActionTimeLabel = "3 小時前",
        ),
        SuperuserApp(
            uid = 10288,
            packageName = "org.adaway",
            appName = "AdAway",
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.SHIELD,
            requestCount = 19,
            lastActionTimeLabel = "昨天",
        ),
        SuperuserApp(
            uid = 10294,
            packageName = "com.smartpack.kernelmanager",
            appName = "SmartPack Kernel",
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.SPEED,
            requestCount = 85,
            lastActionTimeLabel = "30 分鐘前",
        ),
        SuperuserApp(
            uid = 10302,
            packageName = "com.example.untrusted.cleaner",
            appName = "Speed Booster",
            policy = SuPolicy.DENY,
            iconType = AppIconType.BUG,
            requestCount = 5,
            lastActionTimeLabel = "3 天前",
        ),
        SuperuserApp(
            uid = 10315,
            packageName = "com.franco.kernel",
            appName = "FK Kernel Manager",
            policy = SuPolicy.ALLOW,
            iconType = AppIconType.TUNE,
            requestCount = 54,
            lastActionTimeLabel = "5 小時前",
        ),
        SuperuserApp(
            uid = 10329,
            packageName = "com.telemetry.probe.demo",
            appName = "Net Probe Demo",
            policy = SuPolicy.DENY,
            iconType = AppIconType.NETWORK,
            requestCount = 2,
            lastActionTimeLabel = "5 天前",
        ),
    )
}
