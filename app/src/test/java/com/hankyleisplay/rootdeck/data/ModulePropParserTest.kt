package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.root.ModulePropParser
import com.hankyleisplay.rootdeck.data.root.RootCommandBuilder
import com.hankyleisplay.rootdeck.domain.model.ModuleIconType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModulePropParserTest {

    @Test
    fun parseModulePropHandlesCommentsEqualsInValuesCjkAndCrLf() {
        val raw = """
            # Sample module.prop comment
            id=play_integrity_fix
            name=Play Integrity 修復工具
            version=v18.9
            versionCode=18900
            author=chiteroman
            description=修復裝置指紋驗證，參數範例 foo=bar=baz
            updateJson=https://example.com/update.json?a=1&b=2
            invalidLineWithoutEquals
        """.trimIndent().replace("\n", "\r\n")

        val props = ModulePropParser.parseModuleProp(raw)
        assertEquals("play_integrity_fix", props["id"])
        assertEquals("Play Integrity 修復工具", props["name"])
        assertEquals("v18.9", props["version"])
        assertEquals("18900", props["versionCode"])
        assertEquals("chiteroman", props["author"])
        assertEquals("修復裝置指紋驗證，參數範例 foo=bar=baz", props["description"])
        assertEquals("https://example.com/update.json?a=1&b=2", props["updateJson"])
        assertFalse(props.containsKey("invalidLineWithoutEquals"))
    }

    @Test
    fun parseModulesListingParsesMultipleModulesFlagsAndSizes() {
        val stdout = """
            ${RootCommandBuilder.MOD_START}
            DIR_ID=tricky_store
            DISABLED=1
            REMOVE=1
            UPDATE=0
            SIZE_KB=4096
            ${RootCommandBuilder.MOD_PROP_START}
            id=tricky_store
            name=Tricky Store
            version=v1.2.1
            versionCode=not_a_number
            author=5ec1cff
            description=Keystore attestation helper
            ${RootCommandBuilder.MOD_END}
            ${RootCommandBuilder.MOD_START}
            DIR_ID=zygisk_next
            DISABLED=0
            REMOVE=0
            UPDATE=1
            SIZE_KB=6554
            ${RootCommandBuilder.MOD_PROP_START}
            id=zygisk_next
            name=Zygisk Next
            version=v1.2.8
            versionCode=482
            author=Dr-TSNG
            description=Standalone Zygisk implementation
            ${RootCommandBuilder.MOD_END}
        """.trimIndent()

        val modules = ModulePropParser.parseModulesListing(stdout)
        assertEquals(2, modules.size)

        // Enabled modules sorted first
        val first = modules[0]
        assertEquals("zygisk_next", first.id)
        assertEquals("Zygisk Next", first.name)
        assertEquals(482, first.versionCode)
        assertTrue(first.isEnabled)
        assertFalse(first.isMarkedForRemoval)
        assertTrue(first.isPendingUpdate)
        assertTrue(first.pendingReboot)
        assertEquals(6554L * 1024L, first.sizeBytes)
        assertEquals(ModuleIconType.ZYGISK, first.iconType)
        assertTrue(first.tags.contains("Zygisk"))

        val second = modules[1]
        assertEquals("tricky_store", second.id)
        assertEquals(0, second.versionCode)
        assertFalse(second.isEnabled)
        assertTrue(second.isMarkedForRemoval)
        assertTrue(second.pendingReboot)
        assertEquals(ModuleIconType.KEY, second.iconType)
    }

    @Test
    fun parseModulesListingFallsBackToDirIdWhenPropEmpty() {
        val stdout = """
            ${RootCommandBuilder.MOD_START}
            DIR_ID=custom_local_mod
            DISABLED=0
            REMOVE=0
            UPDATE=0
            SIZE_KB=120
            ${RootCommandBuilder.MOD_PROP_START}

            ${RootCommandBuilder.MOD_END}
        """.trimIndent()

        val modules = ModulePropParser.parseModulesListing(stdout)
        assertEquals(1, modules.size)
        assertEquals("custom_local_mod", modules[0].id)
        assertEquals("custom_local_mod", modules[0].name)
        assertEquals("Unknown", modules[0].author)
    }
}
