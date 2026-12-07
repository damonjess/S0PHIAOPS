package com.sophia.ops.rules

/**
 * What a [WatchRule] compares against an observation.
 *
 * A rule matches one field only, so "DJI" cannot accidentally match a vendor
 * name or an unrelated value. Prefix matching is hex-normalised, which lets an
 * operator paste a BSSID with or without separators.
 */
enum class WatchField(val label: String, val hint: String) {
    SSID(
        label = "Wi-Fi SSID",
        hint = "Substring of the network name, case-insensitive",
    ),
    BSSID_PREFIX(
        label = "BSSID / OUI prefix",
        hint = "Hex prefix of a Wi-Fi BSSID or Bluetooth MAC, e.g. A4:CF:12",
    ),
    BLE_NAME(
        label = "Bluetooth name",
        hint = "Substring of the advertised Bluetooth name, case-insensitive",
    ),
    SERVICE_UUID(
        label = "Service UUID",
        hint = "16-bit (2A37) or full 128-bit UUID",
    ),
}

/**
 * What happens when a rule matches.
 *
 * Mute wins over notify for the same observation: an operator who muted a
 * device should not be notified about it by a broader rule.
 */
enum class WatchAction(val label: String) {
    HIGHLIGHT("Highlight"),
    NOTIFY("Notify"),
    MUTE("Mute"),
}

data class WatchRule(
    val id: String,
    val label: String,
    val field: WatchField,
    val pattern: String,
    val actions: Set<WatchAction> = setOf(WatchAction.HIGHLIGHT),
    val enabled: Boolean = true,
) {
    /** Shown under the rule name in the settings list. */
    fun describe(): String = when (field) {
        WatchField.SSID -> "SSID contains \"$pattern\""
        WatchField.BSSID_PREFIX -> "BSSID / OUI starts with $pattern"
        WatchField.BLE_NAME -> "Bluetooth name contains \"$pattern\""
        WatchField.SERVICE_UUID -> "Service UUID is $pattern"
    }
}
