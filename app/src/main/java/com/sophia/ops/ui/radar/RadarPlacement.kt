package com.sophia.ops.ui.radar

import com.sophia.ops.model.NetworkDevice
import kotlin.math.pow

/**
 * Radar range and ranging model.
 *
 * A radar plot is only useful if the distance means something, so the radius of
 * a blip is derived from its signal strength with the log-distance path-loss
 * model rather than its rank in the list:
 *
 *     distance = 10 ^ ((referenceRssi - rssi) / (10 * pathLossExponent))
 *
 * [REFERENCE_RSSI_AT_ONE_METRE] is the usual 2.4 GHz reference level at 1 m and
 * the exponent assumes a furnished indoor space (walls, furniture, people). The
 * result is an estimate, not a measurement: RSSI has no direction and is
 * affected by obstructions, so the dial stays honest about being approximate.
 */

/** Metres represented by the outer ring of the dial. */
internal const val MAX_RADAR_RANGE_METRES = 10f

/** Signal level expected roughly one metre from a 2.4 GHz access point, in dBm. */
private const val REFERENCE_RSSI_AT_ONE_METRE = -59f

/** Indoor path-loss exponent (free space is 2.0; a home is roughly 2.5-3.5). */
private const val PATH_LOSS_EXPONENT = 3.0f

/** Never place a blip exactly on the antenna, even for a very strong signal. */
private const val MIN_DISTANCE_METRES = 0.3f

/**
 * Innermost radial fraction. Slightly outside the compass disc (0.32 of the main
 * ring) so a nearby device is still readable instead of hiding under the centre.
 */
internal const val MIN_RADIAL_FRACTION = 0.36f

/** Estimated distance in metres for an RSSI reading in dBm. */
internal fun estimateDistanceMetres(rssi: Int): Float {
    val exponent = (REFERENCE_RSSI_AT_ONE_METRE - rssi) / (10f * PATH_LOSS_EXPONENT)
    return 10f.pow(exponent).coerceIn(MIN_DISTANCE_METRES, MAX_RADAR_RANGE_METRES * 2f)
}

/** Where a device belongs on the dial: 0.36 (close) up to 1.0 (10 m or further). */
internal fun radialFractionFor(rssi: Int): Float =
    (estimateDistanceMetres(rssi) / MAX_RADAR_RANGE_METRES).coerceIn(MIN_RADIAL_FRACTION, 1f)

/** Every device's radial fraction, keyed by id. */
internal fun computeRadialFractions(devices: List<NetworkDevice>): Map<String, Float> =
    devices.associate { it.id to radialFractionFor(it.signal) }

/** Wraps any angle into 0..360. */
internal fun normalizeAngle(value: Float): Float = ((value % 360f) + 360f) % 360f
