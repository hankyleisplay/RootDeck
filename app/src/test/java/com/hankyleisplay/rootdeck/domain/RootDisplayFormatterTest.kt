package com.hankyleisplay.rootdeck.domain

import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.DiagnosticsReportFormatter
import com.hankyleisplay.rootdeck.domain.model.ModuleIconType
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootDisplayFormatter
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.ui.theme.isReducedMotionScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootDisplayFormatterTest {

    @Test
    fun targetSweepAngleMatchesSpecForEveryState() {
        assertEquals(360f, RootDisplayFormatter.targetSweepAngle(RootAccessState.GRANTED, RootBackend.MAGISK), 0.01f)
        assertEquals(360f, RootDisplayFormatter.targetSweepAngle(RootAccessState.GRANTED, RootBackend.KERNEL_SU), 0.01f)
        assertEquals(360f, RootDisplayFormatter.targetSweepAngle(RootAccessState.MOCK, RootBackend.KERNEL_SU), 0.01f)
        assertEquals(220f, RootDisplayFormatter.targetSweepAngle(RootAccessState.GRANTED, RootBackend.INDETERMINATE), 0.01f)
        assertEquals(130f, RootDisplayFormatter.targetSweepAngle(RootAccessState.DENIED, RootBackend.NONE), 0.01f)
        assertEquals(130f, RootDisplayFormatter.targetSweepAngle(RootAccessState.TIMED_OUT, RootBackend.NONE), 0.01f)
        assertEquals(130f, RootDisplayFormatter.targetSweepAngle(RootAccessState.MANAGER_GRANT_REQUIRED, RootBackend.KERNEL_SU), 0.01f)
        assertEquals(90f, RootDisplayFormatter.targetSweepAngle(RootAccessState.CHECKING, RootBackend.NONE), 0.01f)
        assertEquals(90f, RootDisplayFormatter.targetSweepAngle(RootAccessState.NEEDS_REQUEST, RootBackend.NONE), 0.01f)
        assertEquals(90f, RootDisplayFormatter.targetSweepAngle(RootAccessState.REQUESTING, RootBackend.NONE), 0.01f)
        assertEquals(56f, RootDisplayFormatter.targetSweepAngle(RootAccessState.NO_ROOT, RootBackend.NONE), 0.01f)
    }

    @Test
    fun formatCompactVersionStripsBackendSuffixesAndTruncatesLongStrings() {
        assertEquals("31.1", RootDisplayFormatter.formatCompactVersion("31.1:MAGISK:R"))
        assertEquals("28.1", RootDisplayFormatter.formatCompactVersion("28.1:MAGISK (28100)"))
        assertEquals("28.1", RootDisplayFormatter.formatCompactVersion("28.1:MAGISKSU"))
        assertEquals("3.4.2", RootDisplayFormatter.formatCompactVersion("3.4.2 (k12345)"))
        assertEquals("v1.0.5", RootDisplayFormatter.formatCompactVersion("v1.0.5"))
        assertEquals("", RootDisplayFormatter.formatCompactVersion("—"))

        val truncated = RootDisplayFormatter.formatCompactVersion("1.2.3.4.5.6.7.8.9.0", maxLength = 10)
        assertEquals(10, truncated.length)
        assertTrue(truncated.endsWith("…"))
    }

    @Test
    fun formatRingSubtitleAndModeSummaryKeepTextShort() {
        assertEquals(
            "Magisk · 31.1",
            RootDisplayFormatter.formatRingSubtitle(RootBackend.MAGISK, "31.1:MAGISK:R", "無法判定"),
        )
        assertEquals(
            "無法判定",
            RootDisplayFormatter.formatRingSubtitle(RootBackend.INDETERMINATE, "—", "無法判定"),
        )
        assertEquals(
            "模式: magiskd · su 31.1",
            RootDisplayFormatter.formatModeSummary("模式", "magiskd", "31.1:MAGISK:R", false, "無法判定"),
        )
        assertEquals(
            "無法判定 · su 3.4.2",
            RootDisplayFormatter.formatModeSummary("模式", "無法判定", "3.4.2:KernelSU", true, "無法判定"),
        )
    }

    @Test
    fun reducedMotionScaleHelperRespectsZeroAnimatorScale() {
        assertTrue(isReducedMotionScale(0f))
        assertFalse(isReducedMotionScale(0.5f))
        assertFalse(isReducedMotionScale(1f))
    }

    @Test
    fun diagnosticsReportFormatterIncludesKeySectionsWithoutSecrets() {
        val report = DiagnosticsReportFormatter.format(
            appVersion = "0.2.2",
            rootStatus = RootStatus(
                isRooted = true,
                backend = RootBackend.MAGISK,
                backendVersion = "31.1:MAGISK:R",
                suVersion = "31.1:MAGISK:R",
                workingMode = "magiskd",
                lastCheckedEpochMs = 0L,
                diagnostics = "su -v: 31.1:MAGISKSU",
            ),
            deviceInfo = DeviceInfo("WSA-Next", "wsa", "15", 35, "6.1.0", "2026-12-05", "x86_64", "Enforcing"),
            integrity = SystemIntegrity(false, false, false, zygiskActive = true, selinuxEnforcing = true, denyListActive = false, playIntegrityChecked = false),
            modules = listOf(
                RootModule(
                    id = "gapps",
                    name = "GApps",
                    version = "v33",
                    versionCode = 33,
                    author = "MindTheGapps",
                    descriptionZh = "zh",
                    descriptionEn = "en",
                    tags = emptyList(),
                    sizeBytes = 1024L,
                    isEnabled = true,
                    iconType = ModuleIconType.SYSTEM,
                ),
            ),
        )
        assertTrue(report.contains("RootDeck v0.2.2 Diagnostics"))
        assertTrue(report.contains("Backend: Magisk"))
        assertTrue(report.contains("WSA-Next"))
        assertTrue(report.contains("gapps [v33] (enabled)"))
        assertTrue(report.contains("su -v: 31.1:MAGISKSU"))
    }
}
