package com.sophia.ops.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sophia.ops.data.InvestigationStore
import com.sophia.ops.data.db.SophiaDatabase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StatisticsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SophiaDatabase.getInstance(application)

    private val scanDao = db.scanSessionDao()
    private val wifiDao = db.wifiDao()
    private val bluetoothDao = db.bluetoothDao()

    private val investigationStore = InvestigationStore(application)

    private val refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val incidentCount = MutableStateFlow(investigationStore.loadIncidents().size)

    fun refresh() {
        incidentCount.value = investigationStore.loadIncidents().size
        viewModelScope.launch {
            refreshTrigger.emit(Unit)
        }
    }

    val totalScans: StateFlow<Int> = scanDao.getCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val wifiNetworks: StateFlow<Int> = wifiDao.getCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val bluetoothDevices: StateFlow<Int> = bluetoothDao.getCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Local analyst incidents recorded by the on-device assessment pipeline. */
    val incidents: StateFlow<Int> = incidentCount

    val lastScanTime: StateFlow<String> = scanDao.getLatestSession()
        .map { it?.timestamp?.let { ts -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts)) } ?: "Never" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Never")

    val lastScanDate: StateFlow<String> = scanDao.getLatestSession()
        .map { it?.timestamp?.let { ts -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ts)) } ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val databaseSize: StateFlow<String> = combine(
        scanDao.getCount(),
        refreshTrigger.onStart { emit(Unit) }
    ) { _, _ ->
        val dbFile = getApplication<Application>().getDatabasePath("sophia-db")
        // Room runs in WAL mode, so the -wal/-shm sidecars are part of the
        // on-disk size; counting only the main file under-reports usage.
        val sizeInBytes = listOf(dbFile, File("${dbFile.path}-wal"), File("${dbFile.path}-shm"))
            .filter { it.exists() }
            .sumOf { it.length() }
        val sizeInMb = sizeInBytes.toDouble() / (1024 * 1024)
        String.format(Locale.getDefault(), "%.1f MB", sizeInMb)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "0.0 MB")
}
