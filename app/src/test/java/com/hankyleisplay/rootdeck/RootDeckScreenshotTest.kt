package com.hankyleisplay.rootdeck

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import com.hankyleisplay.rootdeck.ui.RootDeckApp
import com.hankyleisplay.rootdeck.ui.RootDeckTab
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.i18n.ZhTwStrings
import com.hankyleisplay.rootdeck.ui.screens.DashboardScreen
import com.hankyleisplay.rootdeck.ui.state.DashboardUiState
import com.hankyleisplay.rootdeck.ui.theme.LocalReducedMotion
import com.hankyleisplay.rootdeck.ui.theme.RootDeckTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7, sdk = [35])
class RootDeckScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun dashboard_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW, useMockMode = true))
        composeTestRule.setContent {
            RootDeckApp(
                container = container,
                initialTab = RootDeckTab.HOME,
                autoRefreshOnStart = false,
                reducedMotionOverride = true,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/dashboard-dark.png")
    }

    @Test
    fun dashboard_light() {
        val container = MockAppContainer(AppSettings(ThemeMode.LIGHT, AppLanguage.ZH_TW, useMockMode = true))
        composeTestRule.setContent {
            RootDeckApp(
                container = container,
                initialTab = RootDeckTab.HOME,
                autoRefreshOnStart = false,
                reducedMotionOverride = true,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/dashboard-light.png")
    }

    @Test
    fun dashboard_noroot() {
        val container = NoRootPreviewContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW, useMockMode = false))
        runBlocking {
            container.rootSystemRepository.refreshStatus()
        }
        composeTestRule.setContent {
            RootDeckApp(
                container = container,
                initialTab = RootDeckTab.HOME,
                autoRefreshOnStart = false,
                reducedMotionOverride = true,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/dashboard-noroot.png")
    }

    @Test
    fun modules_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW, useMockMode = true))
        composeTestRule.setContent {
            RootDeckApp(
                container = container,
                initialTab = RootDeckTab.MODULES,
                autoRefreshOnStart = false,
                reducedMotionOverride = true,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/modules-dark.png")
    }

    @Test
    fun superuser_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW, useMockMode = true))
        composeTestRule.setContent {
            RootDeckApp(
                container = container,
                initialTab = RootDeckTab.SUPERUSER,
                autoRefreshOnStart = false,
                reducedMotionOverride = true,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/superuser-dark.png")
    }

    @Test
    fun settings_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW, useMockMode = false))
        composeTestRule.setContent {
            RootDeckApp(
                container = container,
                initialTab = RootDeckTab.SETTINGS,
                autoRefreshOnStart = false,
                reducedMotionOverride = true,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/settings-dark.png")
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-xhdpi", sdk = [35])
    fun dashboard_wide_long_magisk_version() {
        val state = DashboardUiState(
            rootStatus = RootStatus(
                isRooted = true,
                backend = RootBackend.MAGISK,
                backendVersion = "31.1:MAGISK:R (31100)",
                suVersion = "31.1:MAGISK:R",
                workingMode = "magiskd",
                lastCheckedEpochMs = 0L,
                accessState = RootAccessState.GRANTED,
            ),
            deviceInfo = DeviceInfo("WSA-Next", "wsa", "15", 35, "6.1.0", "2026-12-05", "x86_64", "Enforcing"),
            systemIntegrity = SystemIntegrity(false, false, false, zygiskActive = true, selinuxEnforcing = true, denyListActive = false, playIntegrityChecked = false),
            enabledModulesCount = 2,
            totalModulesCount = 2,
            grantedAppsCount = 3,
            isMockMode = false,
        )
        composeTestRule.setContent {
            RootDeckTheme(themeMode = ThemeMode.DARK) {
                CompositionLocalProvider(
                    LocalAppStrings provides ZhTwStrings,
                    LocalReducedMotion provides true,
                ) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        DashboardScreen(
                            uiState = state,
                            onRefresh = {},
                            onSwitchToMockMode = {},
                            onSwitchToRealMode = {},
                            onQuickActionClick = {},
                            onConfirmQuickAction = {},
                            onDismissQuickAction = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Root Active").assertIsDisplayed()
        composeTestRule.onNodeWithText("Magisk · 31.1").assertIsDisplayed()
        composeTestRule.onNodeWithText("模式: magiskd · su 31.1").assertIsDisplayed()
    }
}
