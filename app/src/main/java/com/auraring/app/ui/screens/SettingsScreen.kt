package com.auraring.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.auraring.app.health.HealthConnectAvailability
import com.auraring.app.health.HealthConnectStatusUi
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
    bleLogs: List<String>,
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
    onClearData: () -> Unit,
    hcStatus: HealthConnectStatusUi,
    hcAutoSync: Boolean,
    bgAutoMeasure: Boolean,
    onConnectHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onSyncHealthConnectNow: () -> Unit,
    onToggleHcAutoSync: (Boolean) -> Unit,
    onToggleBgAutoMeasure: (Boolean) -> Unit
) {
    var onlySmartRings by remember { mutableStateOf(true) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showBleLogs by remember { mutableStateOf(false) }
    val visibleRings = if (onlySmartRings) scannedRings.filter { it.isYcCompatible } else scannedRings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraColors.Background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (connectionState == ConnectionState.READY) (connectedName ?: "Smart Ring") else "DEVICE",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraColors.TextMuted
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(statusMessage, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    }
                    if (connectionState == ConnectionState.READY) {
                        Text(
                            text = "${deviceInfo.batteryPercent}%",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AuraColors.Emerald
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (connectionState == ConnectionState.READY) {
                    Text(
                        text = "Firmware ${deviceInfo.firmwareVersion} · ID ${deviceInfo.deviceId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraColors.TextMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncNow,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AuraColors.TextPrimary, contentColor = AuraColors.Background)
                        ) { Text("Sync") }
                        OutlinedButton(
                            onClick = onFindRing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Find Ring", color = AuraColors.TextPrimary) }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Disconnect", color = AuraColors.Coral) }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (connectionState == ConnectionState.SCANNING) onStopScan() else onStartScan() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AuraColors.TextPrimary, contentColor = AuraColors.Background)
                        ) {
                            Text(if (connectionState == ConnectionState.SCANNING) "Stop Scan" else "Scan Devices")
                        }
                        if (lastRingName != null) {
                            OutlinedButton(
                                onClick = onReconnectLast,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Reconnect", color = AuraColors.TextPrimary) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow("Filter SmartHealth rings only", onlySmartRings) { onlySmartRings = it }
                }
            }
        }

        if (visibleRings.isNotEmpty() && connectionState != ConnectionState.READY) {
            item {
                Text("NEARBY & PAIRED", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
            }
            items(visibleRings, key = { it.address }) { ring ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AuraColors.Surface)
                        .clickable { onConnect(ring) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ring.name, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                        Text(
                            "${ring.address} · ${ring.rssi} dBm" + if (ring.isYcCompatible) " · Compatible" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ring.isYcCompatible) AuraColors.Emerald else AuraColors.TextMuted
                        )
                    }
                    Button(
                        onClick = { onConnect(ring) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AuraColors.SurfaceElevated, contentColor = AuraColors.TextPrimary)
                    ) {
                        Text("Connect", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HEALTH CONNECT & BACKGROUND", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                    val hcBadgeText = when {
                        hcStatus.availability == HealthConnectAvailability.UNAVAILABLE -> "Unavailable"
                        hcStatus.availability == HealthConnectAvailability.UPDATE_REQUIRED -> "Needs Setup"
                        hcStatus.isConnected -> "Connected (${hcStatus.grantedPermissionsCount}/${hcStatus.totalPermissionsCount})"
                        else -> "Permissions Needed"
                    }
                    val hcBadgeColor = when {
                        hcStatus.isConnected -> AuraColors.Emerald
                        hcStatus.availability == HealthConnectAvailability.AVAILABLE -> AuraColors.Amber
                        else -> AuraColors.TextMuted
                    }
                    Text(hcBadgeText, style = MaterialTheme.typography.labelSmall, color = hcBadgeColor)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Syncs exact sleep stages (Deep, Light, REM, Awake), steps, calories, distance, HR, HRV, SpO2, BP, resp. rate & finger temperature to Health Connect.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraColors.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConnectHealthConnect,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hcStatus.isConnected) AuraColors.SurfaceElevated else AuraColors.Teal,
                            contentColor = if (hcStatus.isConnected) AuraColors.TextPrimary else AuraColors.Background
                        )
                    ) {
                        Text(
                            when {
                                hcStatus.availability == HealthConnectAvailability.UPDATE_REQUIRED -> "Install Health Connect"
                                hcStatus.isConnected && hcStatus.grantedPermissionsCount >= hcStatus.totalPermissionsCount -> "Connected"
                                hcStatus.isConnected -> "Update Permissions"
                                else -> "Connect Health Connect"
                            }
                        )
                    }
                    if (hcStatus.isConnected) {
                        OutlinedButton(
                            onClick = onSyncHealthConnectNow,
                            enabled = !hcStatus.isSyncing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (hcStatus.isSyncing) "Syncing..." else "Sync Now", color = AuraColors.TextPrimary)
                        }
                    }
                }
                if (hcStatus.availability == HealthConnectAvailability.AVAILABLE && hcStatus.isConnected) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenHealthConnectSettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Manage in Health Connect App", color = AuraColors.TextSecondary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(hcStatus.lastSyncSummary, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                Spacer(Modifier.height(8.dp))
                SettingDivider()
                SettingSwitchRow("Auto-Sync to Health Connect", hcAutoSync, onToggleHcAutoSync)
                SettingSwitchRow("Background Auto-Measure (${settings.autoMonitorIntervalMin}m)", bgAutoMeasure, onToggleBgAutoMeasure)
                Text(
                    "Auto-measures vitals & syncs in the background every ${settings.autoMonitorIntervalMin} min (sync-only during Do Not Disturb).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraColors.TextMuted
                )
            }
        }

        item {
            AuraCard {
                Text("GOALS & SENSOR", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                Spacer(Modifier.height(10.dp))
                StepperRow(
                    label = "Daily Step Goal",
                    valueText = "${settings.stepGoal}",
                    onMinus = { onUpdateSettings(settings.copy(stepGoal = (settings.stepGoal - 500).coerceAtLeast(2000))) },
                    onPlus = { onUpdateSettings(settings.copy(stepGoal = (settings.stepGoal + 500).coerceAtMost(25000))) }
                )
                SettingDivider()
                StepperRow(
                    label = "Sleep Target",
                    valueText = "${settings.sleepGoalHours}h",
                    onMinus = { onUpdateSettings(settings.copy(sleepGoalHours = (settings.sleepGoalHours - 1).coerceAtLeast(5))) },
                    onPlus = { onUpdateSettings(settings.copy(sleepGoalHours = (settings.sleepGoalHours + 1).coerceAtMost(11))) }
                )
                SettingDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Monitor Interval", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 15, 30, 60).forEach { mins ->
                            val selected = settings.autoMonitorIntervalMin == mins
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) AuraColors.TextPrimary else AuraColors.SurfaceElevated)
                                    .clickable { onUpdateSettings(settings.copy(autoMonitorIntervalMin = mins)) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "${mins}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) AuraColors.Background else AuraColors.TextSecondary
                                )
                            }
                        }
                    }
                }
                SettingDivider()
                SettingSwitchRow("Left Hand", settings.leftHand) { onUpdateSettings(settings.copy(leftHand = it)) }
                SettingSwitchRow("Metric (km / kg)", settings.metricUnits) { onUpdateSettings(settings.copy(metricUnits = it)) }
                SettingSwitchRow("Celsius (°C)", settings.celsiusTemp) { onUpdateSettings(settings.copy(celsiusTemp = it)) }
                SettingSwitchRow("Do Not Disturb (${settings.dndStartHour}:00–0${settings.dndEndHour}:00)", settings.dndEnabled) {
                    onUpdateSettings(settings.copy(dndEnabled = it))
                }
            }
        }

        item {
            AuraCard {
                Text("BODY PROFILE", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                Spacer(Modifier.height(10.dp))
                StepperRow(
                    label = "Age",
                    valueText = "${settings.age} yrs",
                    onMinus = { onUpdateSettings(settings.copy(age = (settings.age - 1).coerceAtLeast(15))) },
                    onPlus = { onUpdateSettings(settings.copy(age = (settings.age + 1).coerceAtMost(90))) }
                )
                SettingDivider()
                StepperRow(
                    label = "Height",
                    valueText = "${settings.heightCm} cm",
                    onMinus = { onUpdateSettings(settings.copy(heightCm = (settings.heightCm - 1).coerceAtLeast(120))) },
                    onPlus = { onUpdateSettings(settings.copy(heightCm = (settings.heightCm + 1).coerceAtMost(220))) }
                )
                SettingDivider()
                StepperRow(
                    label = "Weight",
                    valueText = "${settings.weightKg} kg",
                    onMinus = { onUpdateSettings(settings.copy(weightKg = (settings.weightKg - 1).coerceAtLeast(35))) },
                    onPlus = { onUpdateSettings(settings.copy(weightKg = (settings.weightKg + 1).coerceAtMost(180))) }
                )
            }
        }

        item {
            AuraCard {
                Text("NOTIFICATIONS & DATA", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow("Morning Sleep Summary", morningNotifEnabled, onToggleMorningNotif)
                SettingSwitchRow("Battery Alerts (Low & Full)", batteryNotifEnabled, onToggleBatteryNotif)
                SettingSwitchRow("Preview Demo Mode", demoMode, onToggleDemo)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onTestNotification,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Test Wake-Up Notification", color = AuraColors.TextPrimary) }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onBackupJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Backup JSON", color = AuraColors.TextPrimary)
                    }
                    OutlinedButton(onClick = onRestoreJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Restore", color = AuraColors.TextPrimary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text("Export CSV", color = AuraColors.TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showClearConfirm = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text("Clear Local Data", color = AuraColors.Coral)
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
                        ) { Text("Confirm") }
                        OutlinedButton(onClick = { showClearConfirm = false }, modifier = Modifier.weight(1f)) {
                            Text("Cancel", color = AuraColors.TextPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingSwitchRow("Show BLE Diagnostics Log", showBleLogs) { showBleLogs = it }
                if (showBleLogs) {
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AuraColors.Background)
                            .padding(10.dp)
                    ) {
                        if (bleLogs.isEmpty()) {
                            Text("No packets yet", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                        } else {
                            bleLogs.takeLast(15).forEach { line ->
                                Text(line, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Offline only · No internet permission · Zero trackers or analytics.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun StepperRow(label: String, valueText: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepperButton("−", onMinus)
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
            StepperButton("+", onPlus)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(AuraColors.SurfaceElevated)
            .clickable(onClick = onClick)
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = AuraColors.SurfaceBorder)
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
        Switch(
            checked = checked,
            onCheckedChange = onChanged,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AuraColors.Background,
                checkedTrackColor = AuraColors.Teal,
                uncheckedThumbColor = AuraColors.TextMuted,
                uncheckedTrackColor = AuraColors.SurfaceElevated
            )
        )
    }
}
