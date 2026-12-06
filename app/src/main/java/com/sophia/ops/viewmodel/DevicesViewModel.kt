package com.sophia.ops.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sophia.ops.data.db.SophiaDatabase
import com.sophia.ops.model.NetworkDevice
import com.sophia.ops.model.toNetworkDevice
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DevicesViewModel(application: Application) : AndroidViewModel(application) {
    private val db = SophiaDatabase.getInstance(application)

    private val bluetoothDao = db.bluetoothDao()
    private val wifiDao = db.wifiDao()

    val devices: StateFlow<List<NetworkDevice>> = combine(
        bluetoothDao.getAll(),
        wifiDao.getAll()
    ) { bluetoothDevices, wifiNetworks ->
        val context = getApplication<Application>()
        (
            bluetoothDevices.filterNot { it.ignored }.map { it.toNetworkDevice(context) } +
                wifiNetworks.map { it.toNetworkDevice(context) }
            )
            .sortedByDescending { it.lastSeen }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun clearDevices() {
        viewModelScope.launch {
            bluetoothDao.deleteAllDevices()
            wifiDao.deleteAllNetworks()
        }
    }

    fun toggleFavourite(device: NetworkDevice) {
        if (device.type == com.sophia.ops.model.DeviceType.BLUETOOTH) {
            viewModelScope.launch {
                bluetoothDao.updateFavourite(device.address, !device.favourite)
            }
        }
    }

    fun updateNickname(device: NetworkDevice, nickname: String?) {
        if (device.type == com.sophia.ops.model.DeviceType.BLUETOOTH) {
            viewModelScope.launch {
                bluetoothDao.updateNickname(device.address, nickname)
            }
        }
    }

    fun toggleIgnored(device: NetworkDevice) {
        if (device.type == com.sophia.ops.model.DeviceType.BLUETOOTH) {
            viewModelScope.launch {
                val current = bluetoothDao.getDeviceByAddress(device.address)
                val newIgnored = current?.ignored != true
                bluetoothDao.updateIgnored(device.address, newIgnored)
            }
        }
    }
}
