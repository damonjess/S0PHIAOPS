package com.sophia.ops

import com.sophia.ops.model.DeviceType
import com.sophia.ops.model.NetworkDevice
import com.sophia.ops.rules.WatchAction
import com.sophia.ops.rules.WatchField
import com.sophia.ops.rules.WatchRule
import com.sophia.ops.rules.WatchRuleMatcher
import com.sophia.ops.rules.WatchTarget
import com.sophia.ops.rules.toWatchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchRuleMatcherTest {

    private fun rule(
        field: WatchField,
        pattern: String,
        actions: Set<WatchAction> = setOf(WatchAction.HIGHLIGHT),
        enabled: Boolean = true,
        id: String = "rule-$field-$pattern",
    ) = WatchRule(
        id = id,
        label = "Rule $pattern",
        field = field,
        pattern = pattern,
        actions = actions,
        enabled = enabled,
    )

    private val wifi = WatchTarget(
        ssid = "DJI-Phantom-4A2C",
        address = "A4:CF:12:9B:00:31",
    )

    private val ble = WatchTarget(
        address = "C8:1F:66:AA:BB:CC",
        bleName = "Mavic 3 Pro",
        serviceUuids = listOf("0000fff0-0000-1000-8000-00805f9b34fb"),
    )

    @Test
    fun `ssid match ignores case and a trailing wildcard`() {
        assertTrue(WatchRuleMatcher.matches(rule(WatchField.SSID, "dji-phantom"), wifi))
        assertTrue(WatchRuleMatcher.matches(rule(WatchField.SSID, "PHANTOM*"), wifi))
    }

    @Test
    fun `ssid rule never matches a bluetooth name`() {
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.SSID, "Mavic"), ble))
    }

    @Test
    fun `bssid prefix ignores separators and case`() {
        val rule = rule(WatchField.BSSID_PREFIX, "a4cf12")
        assertTrue(WatchRuleMatcher.matches(rule, wifi))
        assertTrue(WatchRuleMatcher.matches(rule(WatchField.BSSID_PREFIX, "A4:CF:12"), wifi))
    }

    @Test
    fun `bssid prefix applies to bluetooth addresses too`() {
        assertTrue(WatchRuleMatcher.matches(rule(WatchField.BSSID_PREFIX, "c8:1f"), ble))
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.BSSID_PREFIX, "c8:20"), ble))
    }

    @Test
    fun `ble name match is case-insensitive`() {
        assertTrue(WatchRuleMatcher.matches(rule(WatchField.BLE_NAME, "mavic"), ble))
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.BLE_NAME, "phantom"), ble))
    }

    @Test
    fun `short uuid matches its full form and vice versa`() {
        assertTrue(WatchRuleMatcher.matches(rule(WatchField.SERVICE_UUID, "FFF0"), ble))
        assertTrue(
            WatchRuleMatcher.matches(
                rule(WatchField.SERVICE_UUID, "0000FFF0-0000-1000-8000-00805F9B34FB"),
                ble,
            ),
        )
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.SERVICE_UUID, "FFF1"), ble))
    }

    @Test
    fun `uuid matching tolerates braces and a missing suffix`() {
        val target = WatchTarget(serviceUuids = listOf("2A37"))
        assertTrue(
            WatchRuleMatcher.matches(
                rule(WatchField.SERVICE_UUID, "{00002a37-0000-1000-8000-00805f9b34fb}"),
                target,
            ),
        )
    }

    @Test
    fun `blank patterns and null fields never match`() {
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.SSID, "  "), wifi))
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.BLE_NAME, ""), WatchTarget()))
        assertFalse(WatchRuleMatcher.matches(rule(WatchField.SERVICE_UUID, ""), WatchTarget()))
    }

    @Test
    fun `disabled rules are ignored`() {
        val disabled = rule(WatchField.SSID, "DJI", enabled = false)
        assertTrue(WatchRuleMatcher.matchingRules(listOf(disabled), wifi).isEmpty())
        assertTrue(WatchRuleMatcher.actionsFor(listOf(disabled), wifi).isEmpty())
    }

    @Test
    fun `actions are the union of every matching rule`() {
        val rules = listOf(
            rule(WatchField.SSID, "DJI", setOf(WatchAction.HIGHLIGHT), id = "a"),
            rule(WatchField.BSSID_PREFIX, "a4cf12", setOf(WatchAction.NOTIFY), id = "b"),
            rule(WatchField.SSID, "nothing-here", setOf(WatchAction.MUTE), id = "c"),
        )
        assertEquals(
            setOf(WatchAction.HIGHLIGHT, WatchAction.NOTIFY),
            WatchRuleMatcher.actionsFor(rules, wifi),
        )
    }

    @Test
    fun `mute suppresses notify for the same observation`() {
        val rules = listOf(
            rule(WatchField.SSID, "DJI", setOf(WatchAction.NOTIFY), id = "notify"),
            rule(WatchField.BSSID_PREFIX, "a4cf12", setOf(WatchAction.MUTE), id = "mute"),
        )
        assertTrue(WatchRuleMatcher.notifyingRules(rules, wifi).isEmpty())
        assertTrue(WatchRuleMatcher.isMuted(rules, wifi))
    }

    @Test
    fun `notifying rules are returned when no mute applies`() {
        val rules = listOf(
            rule(WatchField.SSID, "DJI", setOf(WatchAction.NOTIFY), id = "notify"),
            rule(WatchField.SSID, "other", setOf(WatchAction.NOTIFY), id = "other"),
        )
        assertEquals(listOf("notify"), WatchRuleMatcher.notifyingRules(rules, wifi).map { it.id })
    }

    @Test
    fun `first match label is null when nothing matches`() {
        assertNull(WatchRuleMatcher.firstMatchLabel(emptyList(), wifi))
        assertEquals(
            "Rule DJI",
            WatchRuleMatcher.firstMatchLabel(listOf(rule(WatchField.SSID, "DJI")), wifi),
        )
    }

    @Test
    fun `network device projection keeps wifi and bluetooth fields apart`() {
        val wifiDevice = NetworkDevice(
            id = "a4cf12",
            name = "Office Wi-Fi",
            address = "A4:CF:12:00:00:01",
            type = DeviceType.WIFI,
            signal = -60,
        ).toWatchTarget()
        assertNull(wifiDevice.bleName)
        assertEquals("Office Wi-Fi", wifiDevice.ssid)

        val bleDevice = NetworkDevice(
            id = "c81f66",
            name = "Mavic 3 Pro",
            address = "C8:1F:66:00:00:02",
            type = DeviceType.BLUETOOTH,
            signal = -55,
            serviceUuids = listOf("0000fff0-0000-1000-8000-00805f9b34fb"),
        ).toWatchTarget()
        assertNull(bleDevice.ssid)
        assertEquals("Mavic 3 Pro", bleDevice.bleName)
        assertEquals(1, bleDevice.serviceUuids.size)
    }
}
