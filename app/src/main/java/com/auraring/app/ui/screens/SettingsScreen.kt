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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
    onToggleBgAutoMeasure: (Boolean) -> Unit,
    currentVersionName: String,
    autoUpdateCheckEnabled: Boolean,
    onToggleAutoUpdateCheck: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit
) {
    var onlySmartRings by remember { mutableStateOf(true) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showBleLogs by remember { mutableStateOf(false) }
    val visibleRings = if (onlySmartRings) scannedRings.filter { it.isYcCompatible } else scannedRings
    val intervals = listOf(10, 15, 30, 60)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Device Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (connectionState == ConnectionState.READY)
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                else
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    imageVector = if (connectionState == ConnectionState.SCANNING)
                                        Icons.Rounded.BluetoothSearching else Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (connectionState == ConnectionState.READY) (connectedName ?: "Smart Ring") else "SMART RING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(statusMessage, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        if (connectionState == ConnectionState.READY) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.BatteryChargingFull, null, tint = AuraColors.Emerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${deviceInfo.batteryPercent}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (connectionState == ConnectionState.READY) {
                        Text(
                            text = "Firmware ${deviceInfo.firmwareVersion} · Device ID ${deviceInfo.deviceId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSyncNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync")
                            }
                            FilledTonalButton(
                                onClick = onFindRing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Find Ring")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = CircleShape
                        ) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (connectionState == ConnectionState.SCANNING) onStopScan() else onStartScan() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                shape = CircleShape
                            ) {
                                Text(if (connectionState == ConnectionState.SCANNING) "Stop Scan" else "Scan for Ring")
                            }
                            if (lastRingName != null) {
                                FilledTonalButton(
                                    onClick = onReconnectLast,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = CircleShape
                                ) { Text("Reconnect") }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SettingSwitchRow("Filter SmartHealth rings only", onlySmartRings) { onlySmartRings = it }
                    }
                }
            }
        }

        if (visibleRings.isNotEmpty() && connectionState != ConnectionState.READY) {
            item {
                Text(
                    "NEARBY & PAIRED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(visibleRings, key = { it.address }) { ring ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onConnect(ring) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ring.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${ring.address} · ${ring.rssi} dBm" + if (ring.isYcCompatible) " · Compatible" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ring.isYcCompatible) AuraColors.Emerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onConnect(ring) },
                            shape = CircleShape
                        ) {
                            Text("Connect")
                        }
                    }
                }
            }
        }

        // 2. Health Connect & Background Sync Card
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(Icons.Rounded.FavoriteBorder, "Health Connect")
                    val hcBadgeText = when {
                        hcStatus.availability == HealthConnectAvailability.UNAVAILABLE -> "Unavailable"
                        hcStatus.availability == HealthConnectAvailability.UPDATE_REQUIRED -> "Needs Setup"
                        hcStatus.isConnected -> "${hcStatus.grantedPermissionsCount}/${hcStatus.totalPermissionsCount} Active"
                        else -> "Not Connected"
                    }
                    val hcBadgeColor = when {
                        hcStatus.isConnected -> AuraColors.Emerald
                        hcStatus.availability == HealthConnectAvailability.AVAILABLE -> AuraColors.Amber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = CircleShape,
                        color = hcBadgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            hcBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = hcBadgeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Syncs exact sleep stages (Deep, Light, REM, Awake), steps, distance, calories, HR, HRV, SpO2, BP, resp. rate & finger temperature.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConnectHealthConnect,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = if (hcStatus.isConnected)
                            ButtonDefaults.filledTonalButtonColors()
                        else
                            ButtonDefaults.buttonColors()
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
                        FilledTonalButton(
                            onClick = onSyncHealthConnectNow,
                            enabled = !hcStatus.isSyncing,
                            modifier = Modifier
                                .weight(0.85f)
                                .height(44.dp),
                            shape = CircleShape
                        ) {
                            Text(if (hcStatus.isSyncing) "Syncing..." else "Sync Now")
                        }
                    }
                }
                if (hcStatus.availability == HealthConnectAvailability.AVAILABLE && hcStatus.isConnected) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenHealthConnectSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = CircleShape
                    ) {
                        Text("Manage in Health Connect App")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(hcStatus.lastSyncSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SettingDivider()
                SettingSwitchRow("Auto-Sync to Health Connect", hcAutoSync, onToggleHcAutoSync)
                SettingSwitchRow("Background Auto-Measure (${settings.autoMonitorIntervalMin}m)", bgAutoMeasure, onToggleBgAutoMeasure)
                Text(
                    "Auto-measures & syncs every ${settings.autoMonitorIntervalMin}m in background (sync-only during Do Not Disturb).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Goals & Sensor Settings Card
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                SectionHeader(Icons.Rounded.Tune, "Goals & Sensors")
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
                Spacer(Modifier.height(10.dp))
                Text("Auto-Monitor Interval", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    intervals.forEachIndexed { idx, mins ->
                        SegmentedButton(
                            selected = settings.autoMonitorIntervalMin == mins,
                            onClick = { onUpdateSettings(settings.copy(autoMonitorIntervalMin = mins)) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = intervals.size),
                            label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingDivider()
                SettingSwitchRow("Left Hand", settings.leftHand) { onUpdateSettings(settings.copy(leftHand = it)) }
                SettingSwitchRow("Metric Units (km / kg)", settings.metricUnits) { onUpdateSettings(settings.copy(metricUnits = it)) }
                SettingSwitchRow("Celsius (°C)", settings.celsiusTemp) { onUpdateSettings(settings.copy(celsiusTemp = it)) }
                SettingSwitchRow("Do Not Disturb (${settings.dndStartHour}:00–0${settings.dndEndHour}:00)", settings.dndEnabled) {
                    onUpdateSettings(settings.copy(dndEnabled = it))
                }
            }
        }

        // 4. Body Profile Card
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                SectionHeader(Icons.Rounded.Person, "Body Profile")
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

        // 5. Notifications & Data Backup Card
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                SectionHeader(Icons.Rounded.Notifications, "Notifications & Data")
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow("Morning Sleep Summary", morningNotifEnabled, onToggleMorningNotif)
                SettingSwitchRow("Battery Alerts (Low & Full)", batteryNotifEnabled, onToggleBatteryNotif)
                SettingSwitchRow("Preview Demo Mode", demoMode, onToggleDemo)
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onTestNotification,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = CircleShape
                ) { Text("Test Wake-Up Notification") }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onBackupJson, modifier = Modifier.weight(1f), shape = CircleShape) {
                        Text("Backup JSON")
                    }
                    OutlinedButton(onClick = onRestoreJson, modifier = Modifier.weight(1f), shape = CircleShape) {
                        Text("Restore")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth(), shape = CircleShape) {
                    Text("Export CSV")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showClearConfirm = true }, modifier = Modifier.fillMaxWidth(), shape = CircleShape) {
                    Text("Clear Local Data", color = MaterialTheme.colorScheme.error)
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
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) { Text("Confirm") }
                        OutlinedButton(onClick = { showClearConfirm = false }, modifier = Modifier.weight(1f), shape = CircleShape) {
                            Text("Cancel")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingSwitchRow("Show BLE Diagnostics Log", showBleLogs) { showBleLogs = it }
                if (showBleLogs) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (bleLogs.isEmpty()) {
                                Text("No packets yet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                bleLogs.takeLast(15).forEach { line ->
                                    Text(line, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingDivider()
                SettingSwitchRow("Check for Updates on Launch", autoUpdateCheckEnabled, onToggleAutoUpdateCheck)
                Spacer(Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = onCheckForUpdates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = CircleShape
                ) { Text("Check for Updates (v$currentVersionName)") }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Private · Internet used only for GitHub Releases updates · Zero trackers or analytics.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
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
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalIconButton(
                onClick = onMinus,
                modifier = Modifier.size(34.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
            }
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            FilledTonalIconButton(
                onClick = onPlus,
                modifier = Modifier.size(34.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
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
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
