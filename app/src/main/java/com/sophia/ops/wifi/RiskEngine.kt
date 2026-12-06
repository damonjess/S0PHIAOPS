package com.sophia.ops.wifi

/**
 * Security posture reported by [android.net.wifi.ScanResult.capabilities].
 *
 * Android reports WPA3-Personal as `[RSN-SAE-...]` and Enhanced Open as
 * `[RSN-OWE-...]`, so checking for the literal "WPA" alone misreads the
 * strongest modern networks as open. The markers below match the ones AOSP
 * itself uses in `ScanResultUtil`.
 */
enum class WifiSecurity {
    OPEN,
    WEP,
    WPA_PSK,
    WPA3_SAE,
    WPA_ENTERPRISE,
    OWE;

    /** True only for legacy networks with no link-layer encryption at all. */
    val isLegacyOpen: Boolean get() = this == OPEN

    /** True for any network that actually encrypts traffic. */
    val isEncrypted: Boolean get() = this != OPEN

    val label: String
        get() = when (this) {
            OPEN -> "Open"
            WEP -> "WEP"
            WPA_PSK -> "WPA/WPA2"
            WPA3_SAE -> "WPA3"
            WPA_ENTERPRISE -> "WPA-Enterprise"
            OWE -> "Enhanced Open (OWE)"
        }

    companion object {
        fun classify(capabilities: String): WifiSecurity {
            val value = capabilities.uppercase()
            return when {
                value.contains("WEP") -> WEP
                value.contains("OWE") -> OWE
                value.contains("SAE") || value.contains("WPA3") -> WPA3_SAE
                value.contains("EAP") || value.contains("802.1X") -> WPA_ENTERPRISE
                value.contains("WPA") || value.contains("RSN") ||
                    value.contains("PSK") || value.contains("CCMP") ||
                    value.contains("TKIP") -> WPA_PSK
                else -> OPEN
            }
        }
    }
}

object RiskEngine {

    fun calculate(
        security: String,
        signal: Int,
        sensitivityAdjustment: Int = 0,
        proximityThreshold: Int = -55,
    ): Int {
        val tunedProximity = proximityThreshold.coerceIn(-75, -40)
        val weakSignalCutoff = tunedProximity - 25
        if (signal < weakSignalCutoff) return 0

        var score = 15
        when (WifiSecurity.classify(security)) {
            WifiSecurity.OPEN -> {
                score += 35
                if (signal > tunedProximity) score += 30
            }
            WifiSecurity.WEP -> score += 25
            // OWE is unauthenticated but still encrypted, so it is not a legacy
            // open network; it only carries a small "no passphrase" premium.
            WifiSecurity.OWE -> score += 5
            WifiSecurity.WPA_PSK,
            WifiSecurity.WPA3_SAE,
            WifiSecurity.WPA_ENTERPRISE -> Unit
        }

        if (signal > tunedProximity + 5) score += 20

        return (score + sensitivityAdjustment.coerceIn(-20, 20)).coerceIn(0, 100)
    }
}
