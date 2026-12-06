package com.sophia.ops

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.sophia.ops.navigation.AppNavigation
import com.sophia.ops.ui.theme.SophiaOpsTheme
import com.sophia.ops.viewmodel.DashboardViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels()

    /**
     * Set when the user has declined the permissions needed to scan. Android
     * stops showing the system dialog after a second denial, so the only way
     * back is an explicit route to the app's settings page.
     */
    private var showPermissionNotice by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (hasCoreScanPermissions()) {
            showPermissionNotice = false
            viewModel.scan()
        } else {
            showPermissionNotice = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            SophiaOpsTheme {
                Surface {
                    AppNavigation(viewModel = viewModel)
                    if (showPermissionNotice) {
                        PermissionNoticeDialog(
                            onOpenSettings = ::openAppSettings,
                            onDismiss = { showPermissionNotice = false },
                        )
                    }
                }
            }
        }

        // Only ask on a fresh launch: re-requesting on every recreation (for
        // example a rotation) would re-show the sheet for no reason.
        if (savedInstanceState == null) {
            requestScanPermissions()
        }
    }

    override fun onResume() {
        super.onResume()
        if (showPermissionNotice && hasCoreScanPermissions()) {
            showPermissionNotice = false
        }
    }

    private fun requestScanPermissions() {
        if (hasCoreScanPermissions()) {
            viewModel.scan()
            return
        }
        permissionLauncher.launch(requiredPermissions().toTypedArray())
    }

    /**
     * Wi-Fi scan results still require a location permission even on Android
     * 13+, while Nearby Wi-Fi devices is additionally required from API 33.
     */
    private fun hasCoreScanPermissions(): Boolean {
        val locationGranted = isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        val nearbyWifiGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            isGranted(Manifest.permission.NEARBY_WIFI_DEVICES)
        return locationGranted && nearbyWifiGranted
    }

    private fun requiredPermissions(): List<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }
}

@Composable
private fun PermissionNoticeDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scanning permissions needed") },
        text = {
            Text(
                "Wi-Fi scanning needs the Location permission and Bluetooth " +
                    "scanning needs Nearby devices. Grant them in system settings " +
                    "to see live results."
            )
        },
        confirmButton = {
            TextButton(onClick = onOpenSettings) { Text("Open settings") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now") }
        },
    )
}
