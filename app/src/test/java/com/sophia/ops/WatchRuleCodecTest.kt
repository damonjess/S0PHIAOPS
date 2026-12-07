package com.sophia.ops

import com.sophia.ops.rules.WatchAction
import com.sophia.ops.rules.WatchField
import com.sophia.ops.rules.WatchRule
import com.sophia.ops.rules.WatchRuleCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchRuleCodecTest {

    private val rules = listOf(
        WatchRule(
            id = "a",
            label = "Drone names",
            field = WatchField.SSID,
            pattern = "DJI-*",
            actions = setOf(WatchAction.HIGHLIGHT, WatchAction.NOTIFY),
        ),
        WatchRule(
            id = "b",
            label = "Known camera OUI",
            field = WatchField.BSSID_PREFIX,
            pattern = "A4:CF:12",
            actions = setOf(WatchAction.MUTE),
            enabled = false,
        ),
    )

    @Test
    fun `round trip preserves every field`() {
        assertEquals(rules, WatchRuleCodec.decode(WatchRuleCodec.encode(rules)))
    }

    @Test
    fun `empty input decodes to an empty list`() {
        assertTrue(WatchRuleCodec.decode(null).isEmpty())
        assertTrue(WatchRuleCodec.decode("").isEmpty())
        assertTrue(WatchRuleCodec.decode(WatchRuleCodec.encode(emptyList())).isEmpty())
    }

    @Test
    fun `malformed json is discarded instead of throwing`() {
        assertTrue(WatchRuleCodec.decode("{not json").isEmpty())
        assertTrue(WatchRuleCodec.decode("[1,2,3]").isEmpty())
    }

    @Test
    fun `unknown field is skipped but valid siblings load`() {
        val raw = """
            [
              {"id":"a","label":"Good","field":"SSID","pattern":"DJI","actions":["HIGHLIGHT"]},
              {"id":"b","label":"Bad","field":"GPS","pattern":"x","actions":["NOTIFY"]}
            ]
        """.trimIndent()
        val decoded = WatchRuleCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("a", decoded.single().id)
    }

    @Test
    fun `blank identifiers and patterns are skipped`() {
        val raw = """
            [
              {"id":"","label":"No id","field":"SSID","pattern":"x","actions":["HIGHLIGHT"]},
              {"id":"b","label":"No pattern","field":"SSID","pattern":"   ","actions":["HIGHLIGHT"]}
            ]
        """.trimIndent()
        assertTrue(WatchRuleCodec.decode(raw).isEmpty())
    }

    @Test
    fun `missing actions default to highlight`() {
        val raw = """[{"id":"a","label":"L","field":"BLE_NAME","pattern":"Mavic"}]"""
        assertEquals(setOf(WatchAction.HIGHLIGHT), WatchRuleCodec.decode(raw).single().actions)
    }

    @Test
    fun `unknown actions are dropped and an empty action set discards the rule`() {
        val raw = """
            [
              {"id":"a","label":"L","field":"SSID","pattern":"x","actions":["TELEPORT"]},
              {"id":"b","label":"M","field":"SSID","pattern":"y","actions":["TELEPORT","MUTE"]}
            ]
        """.trimIndent()
        val decoded = WatchRuleCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals(setOf(WatchAction.MUTE), decoded.single().actions)
    }
}
