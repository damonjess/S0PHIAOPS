package com.sophia.ops.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sophia.ops.rules.WatchAction
import com.sophia.ops.rules.WatchField
import com.sophia.ops.rules.WatchRule
import com.sophia.ops.ui.theme.SophiaThemeColors
import com.sophia.ops.viewmodel.DashboardViewModel

/**
 * Operator-defined watch rules. Rules are evaluated locally on every live
 * scan and never leave the device.
 */
@Composable
internal fun WatchRulesSection(vm: DashboardViewModel) {
    var showDialog by remember { mutableStateOf(false) }

    SettingsSection(
        title = "Watch rules",
        description = "Match a Wi-Fi SSID, BSSID/OUI prefix, Bluetooth name or service UUID. Rules only highlight, notify or mute locally — they never connect, block or identify an owner.",
    ) {
        if (vm.watchRules.isEmpty()) {
            Text(
                text = "No rules yet. Add one to flag a network or device by name or hardware prefix.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            vm.watchRules.forEachIndexed { index, rule ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                WatchRuleRow(
                    rule = rule,
                    onToggle = { enabled -> vm.setWatchRuleEnabled(rule.id, enabled) },
                    onDelete = { vm.deleteWatchRule(rule.id) },
                )
            }
        }

        OutlinedButton(
            onClick = { showDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        ) {
            Text("Add rule")
        }

        Text(
            text = vm.lastRuleAlertStatus,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    if (showDialog) {
        WatchRuleDialog(vm = vm, onDismiss = { showDialog = false })
    }
}

@Composable
private fun WatchRuleRow(
    rule: WatchRule,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(rule.label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = rule.describe(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = rule.actions.sortedBy { it.name }.joinToString("  ·  ") { it.label },
                style = MaterialTheme.typography.labelSmall,
                color = if (rule.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (!rule.enabled) {
                Text(
                    text = "Disabled",
                    style = MaterialTheme.typography.labelSmall,
                    color = SophiaThemeColors.statusYellow,
                )
            }
        }
        Switch(checked = rule.enabled, onCheckedChange = onToggle)
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Delete rule ${rule.label}",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun WatchRuleDialog(
    vm: DashboardViewModel,
    onDismiss: () -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var field by remember { mutableStateOf(WatchField.SSID) }
    var pattern by remember { mutableStateOf("") }
    var actions by remember { mutableStateOf(setOf(WatchAction.HIGHLIGHT)) }
    var error by remember { mutableStateOf<String?>(null) }
    var fieldMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New watch rule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Rule name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Box {
                    OutlinedButton(
                        onClick = { fieldMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Match: ${field.label}", modifier = Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = fieldMenuOpen,
                        onDismissRequest = { fieldMenuOpen = false },
                    ) {
                        WatchField.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    field = option
                                    fieldMenuOpen = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text(field.hint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Actions",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WatchAction.entries.forEach { action ->
                        FilterChip(
                            selected = action in actions,
                            onClick = {
                                actions = if (action in actions) actions - action else actions + action
                                error = null
                            },
                            label = { Text(action.label) },
                        )
                    }
                }

                if (WatchAction.MUTE in actions) {
                    Text(
                        text = "Mute wins over notify for the same observation. Muted devices stay visible and are still scored; they just cannot raise a device-driven alert.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val message = vm.addWatchRule(label, field, pattern, actions)
                    if (message == null) onDismiss() else error = message
                },
            ) {
                Text("Add rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
