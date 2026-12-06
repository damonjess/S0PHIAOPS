package com.sophia.ops

import com.sophia.ops.wifi.RiskEngine
import com.sophia.ops.wifi.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiSecurityTest {

    @Test
    fun `wpa3 personal is not treated as open`() {
        assertEquals(WifiSecurity.WPA3_SAE, WifiSecurity.classify("[RSN-SAE-CCMP][ESS]"))
        assertTrue(WifiSecurity.WPA3_SAE.isEncrypted)
    }

    @Test
    fun `enhanced open is encrypted`() {
        assertEquals(WifiSecurity.OWE, WifiSecurity.classify("[RSN-OWE-CCMP]"))
        assertTrue(WifiSecurity.OWE.isEncrypted)
    }

    @Test
    fun `legacy open network is detected`() {
        assertEquals(WifiSecurity.OPEN, WifiSecurity.classify("[ESS]"))
        assertTrue(WifiSecurity.OPEN.isLegacyOpen)
    }

    @Test
    fun `wep and wpa2 are classified`() {
        assertEquals(WifiSecurity.WEP, WifiSecurity.classify("[WEP][ESS]"))
        assertEquals(WifiSecurity.WPA_PSK, WifiSecurity.classify("[WPA2-PSK-CCMP][ESS]"))
    }

    @Test
    fun `wpa3 scores lower than an open network at the same signal`() {
        val open = RiskEngine.calculate("[ESS]", -50)
        val wpa3 = RiskEngine.calculate("[RSN-SAE-CCMP]", -50)
        assertTrue("WPA3 ($wpa3) must score below open ($open)", wpa3 < open)
    }

    @Test
    fun `owe is not scored as a legacy open network`() {
        val open = RiskEngine.calculate("[ESS]", -50)
        val owe = RiskEngine.calculate("[RSN-OWE-CCMP]", -50)
        assertTrue("OWE ($owe) must score below open ($open)", owe < open)
    }
}
