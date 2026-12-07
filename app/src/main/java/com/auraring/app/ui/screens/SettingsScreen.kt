package com.auraring.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.auraring.app.model.ConnectionState
import com.auraring.app.model.RingDeviceInfo
import com.auraring.app.model.RingSettings
import com.auraring.app.model.ScannedRing
import com.auraring.app.ui.theme.AuraColors

@Composable
fun SettingsScreen(
    connectionState: ConnectionState,
    connectedName: String?,
    statusMessage: String,
    deviceInfo: RingDeviceInfo,
    scannedRings: List<ScannedRing>,
    settings: RingSettings,
    demoMode: Boolean,
    morningNotifEnabled: Boolean,
    batteryNotifEnabled: Boolean,
    lastRingName: String?,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (ScannedRing) -> Unit,
    onReconnectLast: () -> Unit,
    onDisconnect: () -> Unit,
    onSyncNow: () -> Unit,
    onFindRing: () -> Unit,
    onUpdateSettings: (RingSettings) -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onToggleMorningNotif: (Boolean) -> Unit,
    onToggleBatteryNotif: (Boolean) -> Unit,
    onTestNotification: () -> Unit,
    onExportCsv: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onClearData: () -> Unit
) {
    var showAllBle by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val visibleRings = if (showAllBle) scannedRings else scannedRings.filter { it.isYcCompatible }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when (connectionState) {
                                ConnectionState.READY -> Icons.Rounded.BluetoothConnected
                                ConnectionState.SCANNING -> Icons.Rounded.BluetoothSearching
                                else -> Icons.Rounded.Bluetooth
                            },
                            contentDescription = null,
                            tint = if (connectionState == ConnectionState.READY) AuraColors.Teal else AuraColors.Cyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (connectionState == ConnectionState.READY) (connectedName ?: "Smart Ring") else "Ring Connection",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraColors.TextPrimary
                            )
                            Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                        }
                    }
                    if (connectionState == ConnectionState.READY) {
                        Text(
                            text = "${deviceInfo.batteryPercent}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = AuraColors.Emerald
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (connectionState == ConnectionState.READY) {
                    Text(
                        text = "Firmware v${deviceInfo.firmwareVersion} • Device ID ${deviceInfo.deviceId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraColors.TextMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncNow,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Teal, contentColor = AuraColors.Background)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync")
                        }
                        OutlinedButton(
                            onClick = onFindRing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Vibration, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Find Ring")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Disconnect", color = AuraColors.Coral)
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (connectionState == ConnectionState.SCANNING) onStopScan() else onStartScan() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Teal, contentColor = AuraColors.Background)
                        ) {
                            Text(if (connectionState == ConnectionState.SCANNING) "Stop Scan" else "Scan for Ring")
                        }
                        if (lastRingName != null) {
                            OutlinedButton(
                                onClick = onReconnectLast,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Reconnect")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show all nearby BLE devices", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                        Switch(
                            checked = showAllBle,
                            onCheckedChange = { showAllBle = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = AuraColors.Teal)
                        )
                    }
                }
            }
        }

        if (visibleRings.isNotEmpty() && connectionState != ConnectionState.READY) {
            items(visibleRings, key = { it.address }) { ring ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AuraColors.SurfaceElevated)
                        .clickable { onConnect(ring) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(ring.name, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                        Text(
                            "${ring.address} • ${ring.rssi} dBm" + if (ring.isYcCompatible) " • SmartHealth Ring" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ring.isYcCompatible) AuraColors.Teal else AuraColors.TextMuted
                        )
                    }
                    Text("Connect", style = MaterialTheme.typography.labelMedium, color = AuraColors.Cyan)
                }
            }
        }

        item {
            AuraCard {
                Text("Ring Preferences", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Step Goal", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                    Text("${settings.stepGoal} steps", style = MaterialTheme.typography.labelMedium, color = AuraColors.Teal)
                }
                Slider(
                    value = settings.stepGoal.toFloat(),
                    onValueChange = { onUpdateSettings(settings.copy(stepGoal = (it.toInt() / 500) * 500)) },
                    valueRange = 2000f..20000f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Teal, activeTrackColor = AuraColors.Teal)
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sleep Goal", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                    Text("${settings.sleepGoalHours} hours", style = MaterialTheme.typography.labelMedium, color = AuraColors.Violet)
                }
                Slider(
                    value = settings.sleepGoalHours.toFloat(),
                    onValueChange = { onUpdateSettings(settings.copy(sleepGoalHours = it.toInt())) },
                    valueRange = 5f..10f,
                    steps = 4,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Violet, activeTrackColor = AuraColors.Violet)
                )
                Spacer(Modifier.height(6.dp))
                Text("Auto-Monitor Interval", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = settings.autoMonitorIntervalMin == mins,
                            onClick = { onUpdateSettings(settings.copy(autoMonitorIntervalMin = mins)) },
                            label = { Text("${mins}m") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow("Left Hand Wear", settings.leftHand) { onUpdateSettings(settings.copy(leftHand = it)) }
                SettingSwitchRow("Metric Units (km / kg)", settings.metricUnits) { onUpdateSettings(settings.copy(metricUnits = it)) }
                SettingSwitchRow("Celsius (°C)", settings.celsiusTemp) { onUpdateSettings(settings.copy(celsiusTemp = it)) }
                SettingSwitchRow("Do Not Disturb (${settings.dndStartHour}:00–0${settings.dndEndHour}:00)", settings.dndEnabled) {
                    onUpdateSettings(settings.copy(dndEnabled = it))
                }
            }
        }

        item {
            AuraCard {
                Text("Body Profile (for VO2 Max & Calories)", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Age: ${settings.age} yrs", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                    Text("Height: ${settings.heightCm} cm • Weight: ${settings.weightKg} kg", style = MaterialTheme.typography.labelSmall, color = AuraColors.Teal)
                }
                Slider(
                    value = settings.age.toFloat(),
                    onValueChange = { onUpdateSettings(settings.copy(age = it.toInt())) },
                    valueRange = 16f..85f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Teal, activeTrackColor = AuraColors.Teal)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.isMale,
                        onClick = { onUpdateSettings(settings.copy(isMale = true)) },
                        label = { Text("Male") }
                    )
                    FilterChip(
                        selected = !settings.isMale,
                        onClick = { onUpdateSettings(settings.copy(isMale = false)) },
                        label = { Text("Female") }
                    )
                }
            }
        }

        item {
            AuraCard {
                Text("Backup, Export & Privacy", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                SettingSwitchRow("Preview Demo Mode", demoMode, onToggleDemo)
                SettingSwitchRow("Morning Wake-Up Sleep Summary", morningNotifEnabled, onToggleMorningNotif)
                SettingSwitchRow("Battery Alerts (Low ≤20% & Full)", batteryNotifEnabled, onToggleBatteryNotif)
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onTestNotification,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Send Test Wake-Up Notification")
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onBackupJson,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Cyan, contentColor = AuraColors.Background)
                    ) {
                        Text("Backup JSON")
                    }
                    OutlinedButton(
                        onClick = onRestoreJson,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Restore JSON")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Health Data (CSV)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (showClearConfirm) "Tap again? Wait — use confirm below" else "Clear Local Database", color = AuraColors.Coral)
                }
                if (showClearConfirm) {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showClearConfirm = false
                                onClearData()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Coral, contentColor = AuraColors.Background)
                        ) { Text("Confirm Delete") }
                        OutlinedButton(
                            onClick = { showClearConfirm = false },
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancel") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, null, tint = AuraColors.Emerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "100% offline • No internet permission • Zero trackers, ads, or analytics.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
        Switch(
            checked = checked,
            onCheckedChange = onChanged,
            colors = SwitchDefaults.colors(checkedThumbColor = AuraColors.Teal)
        )
    }
}
