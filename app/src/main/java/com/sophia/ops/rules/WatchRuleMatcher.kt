package com.sophia.ops.rules

import com.sophia.ops.model.DeviceType
import com.sophia.ops.model.NetworkDevice

/**
 * The fields of one observation a rule can inspect. Nulls mean "not
 * applicable": a Wi-Fi network has no Bluetooth name, a classic Bluetooth
 * device advertises no service UUIDs.
 */
data class WatchTarget(
    val ssid: String? = null,
    val address: String? = null,
    val bleName: String? = null,
    val serviceUuids: List<String> = emptyList(),
)

/**
 * Deterministic matcher. Kept free of Android so the rule semantics are
 * unit-tested without a device.
 */
object WatchRuleMatcher {

    /** Rules that are enabled and match [target], in the order supplied. */
    fun matchingRules(rules: List<WatchRule>, target: WatchTarget): List<WatchRule> =
        rules.filter { it.enabled && matches(it, target) }

    /** Union of every action contributed by the matching rules. */
    fun actionsFor(rules: List<WatchRule>, target: WatchTarget): Set<WatchAction> =
        matchingRules(rules, target).flatMap { it.actions }.toSet()

    fun matches(rule: WatchRule, target: WatchTarget): Boolean {
        val pattern = rule.pattern.trim()
        if (pattern.isEmpty()) return false
        return when (rule.field) {
            WatchField.SSID -> containsIgnoringCase(target.ssid, pattern)
            WatchField.BSSID_PREFIX -> {
                val prefix = normalizeHex(pattern)
                prefix.isNotEmpty() && normalizeHex(target.address).startsWith(prefix)
            }
            WatchField.BLE_NAME -> containsIgnoringCase(target.bleName, pattern)
            WatchField.SERVICE_UUID -> {
                val wanted = normalizeUuid(pattern)
                wanted.isNotEmpty() && target.serviceUuids.any { normalizeUuid(it) == wanted }
            }
        }
    }

    fun isMuted(rules: List<WatchRule>, target: WatchTarget): Boolean =
        WatchAction.MUTE in actionsFor(rules, target)

    /**
     * Rules that should raise a notification. Mute wins: if any matching rule
     * mutes the observation, none of its notify rules fire.
     */
    fun notifyingRules(rules: List<WatchRule>, target: WatchTarget): List<WatchRule> {
        val matching = matchingRules(rules, target)
        if (matching.any { WatchAction.MUTE in it.actions }) return emptyList()
        return matching.filter { WatchAction.NOTIFY in it.actions }
    }

    /** Human-readable summary of the first matching rule, for list badges. */
    fun firstMatchLabel(rules: List<WatchRule>, target: WatchTarget): String? =
        matchingRules(rules, target).firstOrNull()?.label

    /** Lowercase hex with separators removed, so prefixes compare consistently. */
    fun normalizeHex(value: String?): String =
        value.orEmpty()
            .trim()
            .lowercase()
            .removePrefix("0x")
            .filter { it in '0'..'9' || it in 'a'..'f' }

    /**
     * Canonical 32-hex-digit form of a Bluetooth UUID. 16- and 32-bit short
     * forms are expanded onto the standard base UUID so `2A37` matches
     * `00002a37-0000-1000-8000-00805f9b34fb`.
     */
    fun normalizeUuid(value: String?): String {
        val cleaned = value.orEmpty()
            .trim()
            .lowercase()
            .removePrefix("urn:uuid:")
            .removePrefix("0x")
            .replace("{", "")
            .replace("}", "")
            .replace("-", "")
        if (cleaned.isEmpty()) return ""
        if (cleaned.any { it !in '0'..'9' && it !in 'a'..'f' }) return ""
        return when (cleaned.length) {
            4 -> "0000$cleaned$SHORT_UUID_SUFFIX"
            8 -> "$cleaned$SHORT_UUID_SUFFIX"
            32 -> cleaned
            else -> ""
        }
    }

    private fun containsIgnoringCase(value: String?, pattern: String): Boolean {
        if (value.isNullOrBlank()) return false
        // A trailing * is a common wildcard habit; contains-matching already
        // provides it, so accept and ignore the character.
        val needle = pattern.removeSuffix("*").trim()
        if (needle.isEmpty()) return false
        return value.contains(needle, ignoreCase = true)
    }

    private const val SHORT_UUID_SUFFIX = "00001000800000805f9b34fb"
}

/**
 * Projects the UI model onto the fields rules care about. The address is
 * matched as a MAC for both radio types, because a Bluetooth OUI is just as
 * meaningful as a Wi-Fi BSSID prefix.
 */
fun NetworkDevice.toWatchTarget(): WatchTarget = WatchTarget(
    ssid = name.takeIf { type == DeviceType.WIFI },
    address = address,
    bleName = name.takeIf { type == DeviceType.BLUETOOTH },
    serviceUuids = serviceUuids,
)
