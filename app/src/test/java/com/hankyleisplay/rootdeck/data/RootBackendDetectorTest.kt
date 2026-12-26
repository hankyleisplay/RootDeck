package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.root.BackendProbeEvidence
import com.hankyleisplay.rootdeck.data.root.RootBackendDetector
import com.hankyleisplay.rootdeck.data.root.RootCommandBuilder
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootBackendDetectorTest {

    @Test
    fun residualKsudBinaryWithActiveMagiskDetectsMagisk() {
        val evidence = BackendProbeEvidence(
            suVersionOutput = "28.1:MAGISKSU",
            suSelinuxContext = "u:r:magisk:s0",
            magiskDaemonVersion = "28.1:MAGISK",
            magiskDaemonCode = "28100",
            magiskPath = "/debug_ramdisk/.magisk",
            magiskSelfPolicy = 2,
            ksuUserspaceVersion = "ksud 3.4.2",
            ksuKernelVersion = null,
            ksuSelfAllowSu = null,
        )

        val result = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.MAGISK, result.backend)
        assertEquals("28.1:MAGISK (28100)", result.version)
        assertEquals("magiskd", result.workingMode)
        assertEquals("28.1:MAGISK", result.suVersion)
    }

    @Test
    fun wsaNextDualRootWithActiveMagiskAndKsuDriverDeniedDetectsMagisk() {
        val evidence = BackendProbeEvidence(
            suVersionOutput = "28.1:MAGISKSU",
            suSelinuxContext = "u:r:magisk:s0",
            magiskDaemonVersion = "28.1:MAGISK",
            magiskDaemonCode = "28100",
            magiskSelfPolicy = 2,
            ksuUserspaceVersion = "ksud 3.4.2",
            ksuKernelVersion = 12345,
            ksuSelfAllowSu = false,
        )

        val result = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.MAGISK, result.backend)
        assertEquals("magiskd", result.workingMode)
    }

    @Test
    fun residualMagiskBinaryAndStaleDbWithActiveKsuDetectsKernelSu() {
        val evidence = BackendProbeEvidence(
            suVersionOutput = "3.4.2:KernelSU",
            suSelinuxContext = "u:r:su:s0",
            magiskDaemonVersion = "",
            magiskDaemonCode = "",
            magiskPath = "",
            magiskSelfPolicy = 2,
            ksuUserspaceVersion = "ksud 3.4.2",
            ksuKernelVersion = 12345,
            ksuDebugInfo = "lkm: true;late_load: false;",
            ksuSelfAllowSu = true,
        )

        val result = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.KERNEL_SU, result.backend)
        assertEquals("3.4.2 (k12345)", result.version)
        assertEquals("LKM", result.workingMode)
    }

    @Test
    fun activeApatchDetectsApatch() {
        val evidence = BackendProbeEvidence(
            suVersionOutput = "11000:APatch",
            suSelinuxContext = "u:r:magisk:s0",
            apatchVersion = "11000",
            apatchSelfGranted = true,
        )

        val result = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.APATCH, result.backend)
        assertEquals("11000", result.version)
        assertEquals("APatch su", result.workingMode)
    }

    @Test
    fun conflictingActiveGrantsReturnIndeterminateWithDiagnostics() {
        val evidence = BackendProbeEvidence(
            suVersionOutput = "28.1:MAGISKSU",
            suSelinuxContext = "u:r:magisk:s0",
            magiskDaemonVersion = "28.1:MAGISK",
            magiskDaemonCode = "28100",
            magiskSelfPolicy = 2,
            ksuUserspaceVersion = "ksud 3.4.2",
            ksuKernelVersion = 12345,
            ksuSelfAllowSu = true,
        )

        val result = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.INDETERMINATE, result.backend)
        assertEquals("無法判定", result.workingMode)
        assertTrue(result.diagnostics.contains("Conflicting active backends"))
        assertTrue(result.diagnostics.contains("Magisk"))
        assertTrue(result.diagnostics.contains("KernelSU"))
    }

    @Test
    fun noActiveEvidenceReturnsIndeterminateWithDiagnostics() {
        val evidence = BackendProbeEvidence(
            suVersionOutput = "generic-su 1.0",
            suSelinuxContext = "u:r:shell:s0",
            ksuUserspaceVersion = "ksud 3.4.2",
            ksuKernelVersion = 0,
            ksuSelfAllowSu = null,
        )

        val result = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.INDETERMINATE, result.backend)
        assertEquals("無法判定", result.workingMode)
        assertTrue(result.diagnostics.contains("No active runtime evidence"))
    }

    @Test
    fun parseProbeOutputParsesDelimitedKsuProfileJson() {
        val stdout = """
            SU_VERSION=3.4.2:KernelSU
            SU_SELINUX=u:r:su:s0
            MAGISK_DAEMON_VER=
            MAGISK_DAEMON_CODE=
            MAGISK_PATH=
            MAGISK_SELF_POLICY=
            KSU_USERSPACE_VER=ksud 3.4.2
            KSU_KERNEL_VER=Kernel Version: 12345
            KSU_DEBUG_INFO=lkm: false;late_load: true;
            ${RootCommandBuilder.PROBE_KSU_PROFILE_START}
            {
              "key": "com.hankyleisplay.rootdeck",
              "uid": 10333,
              "stored": true,
              "allow_su": true,
              "root": {
                "use_default": true
              }
            }
            ${RootCommandBuilder.PROBE_KSU_PROFILE_END}
            APATCH_VER=
            APATCH_SELF_GRANT=0
        """.trimIndent()

        val evidence = RootBackendDetector.parseProbeOutput(stdout)
        assertEquals("3.4.2:KernelSU", evidence.suVersionOutput)
        assertEquals("u:r:su:s0", evidence.suSelinuxContext)
        assertEquals(12345, evidence.ksuKernelVersion)
        assertEquals(true, evidence.ksuSelfAllowSu)
        assertFalse(evidence.magiskDaemonAlive)
        assertFalse(evidence.apatchSelfGranted)

        val detected = RootBackendDetector.detect(evidence)
        assertEquals(RootBackend.KERNEL_SU, detected.backend)
        assertEquals("Late-load", detected.workingMode)
    }
}
