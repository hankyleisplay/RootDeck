package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.root.KsuProfileParser
import com.hankyleisplay.rootdeck.data.root.MagiskPoliciesParser
import com.hankyleisplay.rootdeck.data.root.RootCommandBuilder
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliciesParserTest {

    @Test
    fun magiskParserHandlesKeyValueSqliteFormat() {
        val stdout = """
            logging=1|notification=1|policy=2|uid=10241|until=0
            logging=0|notification=1|policy=1|uid=10268|until=0
            logging=1|notification=0|policy=2|uid=2000|until=1800000000
            malformed|row
        """.trimIndent()

        val entries = MagiskPoliciesParser.parse(stdout)
        assertEquals(3, entries.size)

        // Sorted by uid
        assertEquals(2000, entries[0].uid)
        assertEquals(SuPolicy.ALLOW, entries[0].policy)
        assertEquals(1800000000L, entries[0].until)
        assertTrue(entries[0].logging)
        assertFalse(entries[0].notification)

        assertEquals(10241, entries[1].uid)
        assertEquals(SuPolicy.ALLOW, entries[1].policy)
        assertNull(entries[1].packageName)

        assertEquals(10268, entries[2].uid)
        assertEquals(SuPolicy.DENY, entries[2].policy)
        assertFalse(entries[2].logging)
    }

    @Test
    fun magiskParserHandlesPositionalFiveAndSixColumnFormats() {
        val stdout = """
            10256|2|0|1|0
            10302|com.example.cleaner|1|0|0|1
            -5|2|0|1|1
            bad|cols
        """.trimIndent()

        val entries = MagiskPoliciesParser.parse(stdout)
        assertEquals(2, entries.size)

        assertEquals(10256, entries[0].uid)
        assertEquals(SuPolicy.ALLOW, entries[0].policy)
        assertNull(entries[0].packageName)
        assertTrue(entries[0].logging)
        assertFalse(entries[0].notification)

        assertEquals(10302, entries[1].uid)
        assertEquals("com.example.cleaner", entries[1].packageName)
        assertEquals(SuPolicy.DENY, entries[1].policy)
        assertFalse(entries[1].logging)
        assertTrue(entries[1].notification)
    }

    @Test
    fun ksuProfileParserReadsTopLevelFieldsAndIgnoresNestedObjects() {
        val json = """
            {
              "key": "com.termux",
              "uid": 10241,
              "stored": true,
              "allow_su": true,
              "root": {
                "uid": 0,
                "use_default": true,
                "allow_su": false,
                "key": "nested_should_be_ignored"
              }
            }
        """.trimIndent()

        val record = KsuProfileParser.parseSingleProfileJson(json)
        assertNotNull(record)
        assertEquals("com.termux", record!!.packageName)
        assertEquals(10241, record.uid)
        assertTrue(record.stored)
        assertTrue(record.allowSu)
    }

    @Test
    fun ksuProfileParserHandlesBatchOutputAndFiltersUnstoredDefaults() {
        val batch = """
            ${RootCommandBuilder.KSU_PROF_START}
            PKG=com.termux
            {"key":"com.termux","uid":10241,"stored":true,"allow_su":true}
            ${RootCommandBuilder.KSU_PROF_END}
            ${RootCommandBuilder.KSU_PROF_START}
            PKG=com.example.denied
            {"key":"com.example.denied","uid":10302,"stored":true,"allow_su":false}
            ${RootCommandBuilder.KSU_PROF_END}
            ${RootCommandBuilder.KSU_PROF_START}
            PKG=com.example.default
            {"key":"com.example.default","uid":10399,"stored":false,"allow_su":false}
            ${RootCommandBuilder.KSU_PROF_END}
        """.trimIndent()

        val records = KsuProfileParser.parseBatchOutput(batch)
        assertEquals(3, records.size)

        val entries = KsuProfileParser.toPolicyEntries(records)
        assertEquals(2, entries.size)
        assertEquals("com.termux", entries[0].packageName)
        assertEquals(SuPolicy.ALLOW, entries[0].policy)
        assertEquals("com.example.denied", entries[1].packageName)
        assertEquals(SuPolicy.DENY, entries[1].policy)
    }

    @Test
    fun ksuProfileParserReturnsNullOnInvalidJson() {
        assertNull(KsuProfileParser.parseSingleProfileJson("{broken-json"))
        assertNull(KsuProfileParser.parseSingleProfileJson("unrecognized subcommand 'list'"))
        assertTrue(KsuProfileParser.parseBatchOutput("no markers here").isEmpty())
    }
}
