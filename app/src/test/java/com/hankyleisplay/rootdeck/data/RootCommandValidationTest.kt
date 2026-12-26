package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.root.RootCommand
import com.hankyleisplay.rootdeck.data.root.RootCommandBuilder
import com.hankyleisplay.rootdeck.data.root.ValidModuleId
import com.hankyleisplay.rootdeck.data.root.ValidStagedZipPath
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RootCommandValidationTest {

    @Test
    fun validModuleIdAcceptsSafeNamesAndRejectsTraversalOrInjection() {
        assertNotNull(ValidModuleId.parse("zygisk_next"))
        assertNotNull(ValidModuleId.parse("play-integrity-fix.v18"))
        assertNotNull(ValidModuleId.parse("ABC_123"))

        assertNull(ValidModuleId.parse(""))
        assertNull(ValidModuleId.parse("."))
        assertNull(ValidModuleId.parse(".."))
        assertNull(ValidModuleId.parse("../etc"))
        assertNull(ValidModuleId.parse("mod/sub"))
        assertNull(ValidModuleId.parse("mod;rm -rf /"))
        assertNull(ValidModuleId.parse("mod\$(id)"))
        assertNull(ValidModuleId.parse("mod name"))
        assertNull(ValidModuleId.parse("mod'quote"))
        assertNull(ValidModuleId.parse("a".repeat(129)))
    }

    @Test
    fun validStagedZipPathEnforcesCacheStagingPattern() {
        val valid = "/data/user/0/com.hankyleisplay.rootdeck/cache/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip"
        assertNotNull(ValidStagedZipPath.parse(valid))

        assertNull(ValidStagedZipPath.parse("/sdcard/Download/evil.zip"))
        assertNull(ValidStagedZipPath.parse("/data/user/0/com.hankyleisplay.rootdeck/cache/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip;id"))
        assertNull(ValidStagedZipPath.parse("/data/../cache/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip"))
        assertNull(ValidStagedZipPath.parse("relative/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip"))
    }

    @Test
    fun commandBuilderGeneratesExpectedWhitelistedScripts() {
        val id = ValidModuleId.parse("zygisk_next")!!
        val disableScript = RootCommandBuilder.buildScript(RootCommand.SetModuleDisabled(id, true))
        val enableScript = RootCommandBuilder.buildScript(RootCommand.SetModuleDisabled(id, false))
        val removeScript = RootCommandBuilder.buildScript(RootCommand.SetModuleRemove(id, true))
        val undoRemoveScript = RootCommandBuilder.buildScript(RootCommand.SetModuleRemove(id, false))

        assertTrue(disableScript.contains("touch '/data/adb/modules/zygisk_next/disable'"))
        assertTrue(enableScript.contains("rm -f '/data/adb/modules/zygisk_next/disable'"))
        assertTrue(removeScript.contains("touch '/data/adb/modules/zygisk_next/remove'"))
        assertFalse(removeScript.contains("rm -rf"))
        assertTrue(undoRemoveScript.contains("rm -f '/data/adb/modules/zygisk_next/remove'"))

        val zip = ValidStagedZipPath.parse(
            "/data/user/0/com.hankyleisplay.rootdeck/cache/module_staging/module_123e4567-e89b-12d3-a456-426614174000.zip",
        )!!
        assertEquals(
            "magisk --install-module '${zip.value}'",
            RootCommandBuilder.buildScript(RootCommand.InstallModuleZip(RootBackend.MAGISK, zip)),
        )
        assertTrue(
            RootCommandBuilder.buildScript(RootCommand.InstallModuleZip(RootBackend.KERNEL_SU, zip))
                .contains("ksud module install '${zip.value}'"),
        )
        assertEquals("setprop ctl.restart zygote", RootCommandBuilder.buildScript(RootCommand.SoftReboot))
        assertEquals("reboot", RootCommandBuilder.buildScript(RootCommand.Reboot))
        assertEquals("reboot recovery", RootCommandBuilder.buildScript(RootCommand.RebootRecovery))
        assertEquals("reboot bootloader", RootCommandBuilder.buildScript(RootCommand.RebootBootloader))
    }

    @Test(expected = IllegalArgumentException::class)
    fun updateMagiskPolicyRejectsInvalidPolicyCode() {
        RootCommand.UpdateMagiskPolicy(uid = 10241, policyCode = 99)
    }

    @Test(expected = IllegalArgumentException::class)
    fun updateMagiskPolicyRejectsNegativeUid() {
        RootCommand.UpdateMagiskPolicy(uid = -1, policyCode = RootCommand.UpdateMagiskPolicy.POLICY_ALLOW)
    }
}
