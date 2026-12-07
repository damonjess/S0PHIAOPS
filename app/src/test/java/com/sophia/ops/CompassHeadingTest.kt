package com.sophia.ops

import com.sophia.ops.ui.radar.AtlasCompassMode
import com.sophia.ops.ui.radar.dialHeading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassHeadingTest {

    @Test
    fun `heading up counter rotates against the sensor`() {
        // Facing east: the top of the dial is east, so north sits to the left.
        assertEquals(270f, dialHeading(0f, 90f, AtlasCompassMode.HEADING_UP), 0.01f)
        assertEquals(180f, dialHeading(0f, 180f, AtlasCompassMode.HEADING_UP), 0.01f)
    }

    @Test
    fun `north up ignores the sensor`() {
        assertEquals(0f, dialHeading(0f, 90f, AtlasCompassMode.NORTH_UP), 0.01f)
        assertEquals(0f, dialHeading(0f, 271f, AtlasCompassMode.NORTH_UP), 0.01f)
    }

    @Test
    fun `a manual drag offsets either mode`() {
        assertEquals(290f, dialHeading(20f, 90f, AtlasCompassMode.HEADING_UP), 0.01f)
        assertEquals(20f, dialHeading(20f, 90f, AtlasCompassMode.NORTH_UP), 0.01f)
    }

    @Test
    fun `a missing compass falls back to the manual rotation`() {
        assertEquals(0f, dialHeading(0f, null, AtlasCompassMode.HEADING_UP), 0.01f)
        assertEquals(45f, dialHeading(45f, null, AtlasCompassMode.HEADING_UP), 0.01f)
    }

    @Test
    fun `heading stays wrapped into a full turn`() {
        assertEquals(30f, dialHeading(-30f, 300f, AtlasCompassMode.HEADING_UP), 0.01f)
        assertEquals(300f, dialHeading(660f, 0f, AtlasCompassMode.NORTH_UP), 0.01f)

        for (manual in -720..720 step 30) {
            for (azimuth in 0..350 step 10) {
                for (mode in AtlasCompassMode.values()) {
                    val heading = dialHeading(manual.toFloat(), azimuth.toFloat(), mode)
                    assertTrue("$manual/$azimuth/$mode -> $heading", heading >= 0f && heading < 360f)
                }
            }
        }
    }
}
