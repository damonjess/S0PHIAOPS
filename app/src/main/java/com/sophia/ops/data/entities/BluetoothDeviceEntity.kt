package com.sophia.ops.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "bluetooth_devices", indices = [Index(value = ["address"], unique = true)])
data class BluetoothDeviceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String?,
    val address: String,
    val deviceType: Int,
    val firstSeen: Long,
    val lastSeen: Long,
    val riskScore: Int,
    val rssi: Int = -100,
    val timesSeen: Int = 1,
    val favourite: Boolean = false,
    val nickname: String? = null,
    val notes: String? = null,
    val ignored: Boolean = false,
    val signalHistory: List<SignalPoint> = emptyList(),
    /** Service UUIDs advertised in the most recent scan record. */
    val serviceUuids: List<String> = emptyList(),
)

data class SignalPoint(
    val rssi: Int,
    val timestamp: Long
)
