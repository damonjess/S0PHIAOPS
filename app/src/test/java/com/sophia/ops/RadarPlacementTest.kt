package com.sophia.ops

import com.sophia.ops.model.DeviceType
import com.sophia.ops.model.NetworkDevice
import com.sophia.ops.ui.radar.MIN_RADIAL_FRACTION
import com.sophia.ops.ui.radar.computeRadialFractions
import com.sophia.ops.ui.radar.estimateDistanceMetres
import com.sophia.ops.ui.radar.radialFractionFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarPlacementTest {

    private fun device(id: String, rssi: Int) = NetworkDevice(
        id = id,
        name = id,
        address = id,
        type = DeviceType.WIFI,
        signal = rssi,
    )

    @Test
    fun `reference signal estimates about one metre`() {
        assertEquals(1f, estimateDistanceMetres(-59), 0.15f)
    }

    @Test
    fun `weaker signal estimates a longer distance`() {
        assertTrue(estimateDistanceMetres(-80) > estimateDistanceMetres(-70))
        assertTrue(estimateDistanceMetres(-95) > estimateDistanceMetres(-80))
    }

    @Test
    fun `closer devices sit nearer the centre`() {
        assertTrue(radialFractionFor(-70) < radialFractionFor(-82))
        assertTrue(radialFractionFor(-82) < radialFractionFor(-95))
    }

    @Test
    fun `every reading stays between the compass edge and the rim`() {
        for (rssi in -100..-30) {
            val fraction = radialFractionFor(rssi)
            assertTrue("$rssi dBm -> $fraction", fraction in MIN_RADIAL_FRACTION..1f)
        }
    }

    @Test
    fun `device map keys each blip by its own signal`() {
        val fractions = computeRadialFractions(listOf(device("near", -60), device("far", -92)))

        assertEquals(2, fractions.size)
        assertTrue(fractions.getValue("near") < fractions.getValue("far"))
    }
}
