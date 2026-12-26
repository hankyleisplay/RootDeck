package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.root.KsuPoliciesParser
import com.hankyleisplay.rootdeck.data.root.MagiskPoliciesParser
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun ksuParserHandlesJsonArrayAndTextLines() {
        val json = """
            [
              {"uid": 10241, "key": "com.termux", "allow_su": true},
              {"uid": 10302, "package": "com.example.denied", "allow_su": false}
            ]
        """.trimIndent()

        val fromJson = KsuPoliciesParser.parse(json)
        assertEquals(2, fromJson.size)
        assertEquals("com.termux", fromJson[0].packageName)
        assertEquals(SuPolicy.ALLOW, fromJson[0].policy)
        assertEquals(SuPolicy.DENY, fromJson[1].policy)

        val text = """
            # header comment
            10241|com.termux|1
            10302 com.example.denied deny
        """.trimIndent()
        val fromText = KsuPoliciesParser.parse(text)
        assertEquals(2, fromText.size)
        assertEquals(SuPolicy.ALLOW, fromText[0].policy)
        assertEquals(SuPolicy.DENY, fromText[1].policy)
    }

    @Test
    fun ksuParserReturnsEmptyOnInvalidJson() {
        assertTrue(KsuPoliciesParser.parse("[broken-json").isEmpty())
    }
}
