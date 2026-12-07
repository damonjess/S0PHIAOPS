package com.sophia.ops.ui.radar

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Azimuth of the top of the screen in degrees clockwise from north, or null while
 * no reading is available (or on a device without an orientation sensor).
 *
 * Compose has no built-in compass, so this bridges the rotation-vector sensor
 * into state. Readings are low-pass filtered because a raw magnetometer twitches
 * by a couple of degrees even when the phone is still, which would make the dial
 * shiver. The listener is removed when the radar leaves composition.
 */
@Composable
fun rememberCompassAzimuth(): Float? {
    val context = LocalContext.current
    var azimuth by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        if (manager == null || sensor == null) return@DisposableEffect onDispose {}

        val deviceFrame = FloatArray(9)
        val screenFrame = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(deviceFrame, event.values)
                remapToScreen(context, deviceFrame, screenFrame)
                SensorManager.getOrientation(screenFrame, orientation)
                val degrees = normalizeAngle(Math.toDegrees(orientation[0].toDouble()).toFloat())
                azimuth = azimuth?.let { smoothAzimuth(it, degrees) } ?: degrees
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }

    return azimuth
}

/**
 * Re-expresses the device frame in the current screen orientation. Without this
 * a phone held sideways reads 90° off, because the sensor frame follows the
 * handset's natural (portrait) orientation rather than the rotated screen.
 */
private fun remapToScreen(context: Context, source: FloatArray, destination: FloatArray) {
    val (xAxis, yAxis) = when (currentDisplayRotation(context)) {
        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
    }
    if (!SensorManager.remapCoordinateSystem(source, xAxis, yAxis, destination)) {
        source.copyInto(destination)
    }
}

@Suppress("DEPRECATION")
private fun currentDisplayRotation(context: Context): Int = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display.rotation
    } else {
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }
} catch (e: RuntimeException) {
    Surface.ROTATION_0
}

/**
 * Circular low-pass filter: steps a fraction of the shortest way round, so a
 * reading of 359° followed by 1° moves by 2° instead of sweeping back through
 * the whole dial.
 */
internal fun smoothAzimuth(previous: Float, next: Float, factor: Float = 0.18f): Float {
    val delta = ((next - previous + 540f) % 360f) - 180f
    return normalizeAngle(previous + delta * factor)
}

/** Which way the dial is oriented. */
internal enum class AtlasCompassMode { HEADING_UP, NORTH_UP }

/**
 * Rotation applied to the dial, in degrees clockwise. Bearings are drawn at
 * (bearing + heading), so this is also the screen angle of north.
 *
 * [AtlasCompassMode.HEADING_UP] counter-rotates against the sensor, keeping the
 * top of the dial pointing where the phone points. [AtlasCompassMode.NORTH_UP]
 * pins north to the top and leaves the sensor out of it. A manual drag is an
 * offset on top of either mode, so the dial can still be spun to any angle.
 */
internal fun dialHeading(
    manualRotation: Float,
    azimuth: Float?,
    mode: AtlasCompassMode,
): Float = when {
    mode == AtlasCompassMode.NORTH_UP -> normalizeAngle(manualRotation)
    azimuth == null -> normalizeAngle(manualRotation)
    else -> normalizeAngle(manualRotation - azimuth)
}
