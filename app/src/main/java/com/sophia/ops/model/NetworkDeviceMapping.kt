package com.sophia.ops.model

import android.content.Context
import com.sophia.ops.data.OuiLookup
import com.sophia.ops.data.entities.BluetoothDeviceEntity
import com.sophia.ops.data.entities.WifiNetwork
import com.sophia.ops.utils.DeviceDisplayName

/**
 * The only mapping from persisted observations to the UI model. Keeping one
 * copy means risk score, first/seen counts, and vendor naming cannot drift
 * between the radar, the devices list, and the details screen.
 */
fun BluetoothDeviceEntity.toNetworkDevice(context: Context): NetworkDevice {
    val resolvedVendor = OuiLookup.getVendor(context, address)
    return NetworkDevice(
        id = address,
        name = DeviceDisplayName.forBluetooth(nickname ?: name, resolvedVendor),
        address = address,
        vendor = resolvedVendor,
        type = DeviceType.BLUETOOTH,
        signal = rssi,
        favourite = favourite,
        lastSeen = lastSeen,
        firstSeen = firstSeen,
        riskScore = riskScore,
        timesSeen = timesSeen,
        threatScore = riskScore.toFloat(),
        radarAngle = address.hashCode().toFloat() % 360f,
        serviceUuids = serviceUuids,
    )
}

fun WifiNetwork.toNetworkDevice(context: Context): NetworkDevice {
    val resolvedVendor = OuiLookup.getVendor(context, bssid)
    return NetworkDevice(
        id = bssid,
        name = DeviceDisplayName.forWifi(ssid, resolvedVendor),
        address = bssid,
        vendor = resolvedVendor,
        type = DeviceType.WIFI,
        signal = signal,
        favourite = false,
        lastSeen = timestamp,
        firstSeen = timestamp,
        riskScore = riskScore,
        timesSeen = 1,
        threatScore = riskScore.toFloat(),
        radarAngle = bssid.hashCode().toFloat() % 360f + angularOffset,
    )
}
