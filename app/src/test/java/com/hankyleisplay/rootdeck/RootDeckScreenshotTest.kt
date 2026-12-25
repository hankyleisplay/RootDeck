package com.hankyleisplay.rootdeck

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import com.hankyleisplay.rootdeck.ui.RootDeckApp
import com.hankyleisplay.rootdeck.ui.RootDeckTab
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
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW))
        composeTestRule.setContent {
            RootDeckApp(container = container, initialTab = RootDeckTab.HOME)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/dashboard-dark.png")
    }

    @Test
    fun dashboard_light() {
        val container = MockAppContainer(AppSettings(ThemeMode.LIGHT, AppLanguage.ZH_TW))
        composeTestRule.setContent {
            RootDeckApp(container = container, initialTab = RootDeckTab.HOME)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/dashboard-light.png")
    }

    @Test
    fun modules_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW))
        composeTestRule.setContent {
            RootDeckApp(container = container, initialTab = RootDeckTab.MODULES)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/modules-dark.png")
    }

    @Test
    fun superuser_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW))
        composeTestRule.setContent {
            RootDeckApp(container = container, initialTab = RootDeckTab.SUPERUSER)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/superuser-dark.png")
    }

    @Test
    fun settings_dark() {
        val container = MockAppContainer(AppSettings(ThemeMode.DARK, AppLanguage.ZH_TW))
        composeTestRule.setContent {
            RootDeckApp(container = container, initialTab = RootDeckTab.SETTINGS)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/settings-dark.png")
    }
}
