package com.auraring.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.auraring.app.health.HealthConnectAvailability
import com.auraring.app.model.ConnectionState
import com.auraring.app.ui.screens.LiveScreen
import com.auraring.app.ui.screens.SettingsScreen
import com.auraring.app.ui.screens.SleepScreen
import com.auraring.app.ui.screens.TodayScreen
import com.auraring.app.ui.theme.AuraColors
import com.auraring.app.ui.theme.AuraRingTheme
import com.auraring.app.update.AppUpdateState
import com.auraring.app.viewmodel.RingViewModel

class MainActivity : ComponentActivity() {

    private val vm: RingViewModel by viewModels()

    private var pendingBleAction: (() -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        pendingBleAction?.invoke()
        pendingBleAction = null
    }

    private val hcPermissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        vm.refreshHealthConnectStatus()
        vm.syncHealthConnectNow()
    }

    private val restoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            val ok = json != null && vm.restoreBackupJson(json)
            android.widget.Toast.makeText(
                this,
                if (ok) "Backup restored!" else "Invalid backup file",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestBlePermissions()
        setContent {
            AuraRingTheme {
                AuraRingApp(
                    vm = vm,
                    onRequestPermissions = { action ->
                        pendingBleAction = action
                        requestBlePermissions()
                    },
                    onShareCsv = {
                        val intent = vm.buildShareCsvIntent()
                        startActivity(Intent.createChooser(intent, "Export Health Data"))
                    },
                    onBackupJson = {
                        val intent = vm.buildBackupJsonIntent()
                        startActivity(Intent.createChooser(intent, "Save AuraRing Backup"))
                    },
                    onRestoreJson = {
                        restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onClearData = {
                        vm.clearLocalData()
                        android.widget.Toast.makeText(this, "Local data cleared", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    onConnectHealthConnect = {
                        val avail = vm.hcStatus.value.availability
                        if (avail == HealthConnectAvailability.AVAILABLE) {
                            hcPermissionLauncher.launch(vm.getHealthConnectPermissions())
                        } else {
                            runCatching { startActivity(vm.getHealthConnectIntent()) }
                                .onFailure {
                                    android.widget.Toast.makeText(this, "Health Connect not found on device", android.widget.Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    onOpenHealthConnectSettings = {
                        runCatching { startActivity(vm.getHealthConnectIntent()) }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshHealthConnectStatus()
        vm.autoSyncOrReconnect()
    }

    private fun requestBlePermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.BLUETOOTH)
                add(Manifest.permission.BLUETOOTH_ADMIN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuraRingApp(
    vm: RingViewModel,
    onRequestPermissions: ((() -> Unit)?) -> Unit,
    onShareCsv: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onClearData: () -> Unit,
    onConnectHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        NavTab("Today", Icons.Rounded.Dashboard),
        NavTab("Sleep", Icons.Rounded.Bedtime),
        NavTab("Live", Icons.Rounded.Favorite),
        NavTab("Ring", Icons.Rounded.Bluetooth)
    )

    val connectionState by vm.connectionState.collectAsState()
    val connectedName by vm.connectedName.collectAsState()
    val statusMessage by vm.statusMessage.collectAsState()
    val deviceInfo by vm.deviceInfo.collectAsState()
    val activity by vm.liveActivity.collectAsState()
    val heartRate by vm.liveHeartRate.collectAsState()
    val spo2 by vm.liveSpo2.collectAsState()
    val bp by vm.liveBp.collectAsState()
    val samples by vm.displaySamples.collectAsState()
    val sleepSessions by vm.displaySleepSessions.collectAsState()
    val selectedDateMs by vm.selectedDateMs.collectAsState()
    val isToday by vm.isTodaySelected.collectAsState()
    val readiness by vm.readiness.collectAsState()
    val scannedRings by vm.scannedRings.collectAsState()
    val bleLogs by vm.bleLogs.collectAsState()
    val settings by vm.settings.collectAsState()
    val demoMode by vm.demoMode.collectAsState()
    val morningNotifEnabled by vm.morningNotifEnabled.collectAsState()
    val batteryNotifEnabled by vm.batteryNotifEnabled.collectAsState()
    val isMeasuring by vm.isMeasuring.collectAsState()
    val measureAllSecondsLeft by vm.measureAllSecondsLeft.collectAsState()
    val isWorkoutActive by vm.isWorkoutActive.collectAsState()
    val workoutSeconds by vm.workoutSeconds.collectAsState()
    val selectedSport by vm.selectedSport.collectAsState()
    val isBreathingActive by vm.isBreathingActive.collectAsState()
    val breathingPhase by vm.breathingPhase.collectAsState()
    val breathingCountdown by vm.breathingCountdown.collectAsState()
    val hcStatus by vm.hcStatus.collectAsState()
    val hcAutoSync by vm.hcAutoSync.collectAsState()
    val bgAutoMeasure by vm.bgAutoMeasure.collectAsState()
    val updateState by vm.updateState.collectAsState()
    val autoUpdateCheckEnabled by vm.autoUpdateCheckEnabled.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("AuraRing", style = MaterialTheme.typography.titleLarge)
                        if (demoMode && connectionState != ConnectionState.READY) {
                            Spacer(Modifier.width(8.dp))
                            androidx.compose.material3.Surface(
                                shape = CircleShape,
                                color = AuraColors.Amber.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "DEMO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AuraColors.Amber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    androidx.compose.material3.Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.padding(end = 14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (connectionState) {
                                            ConnectionState.READY -> AuraColors.Emerald
                                            ConnectionState.SCANNING, ConnectionState.CONNECTING, ConnectionState.DISCOVERING_SERVICES -> AuraColors.Amber
                                            ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                            )
                            if (connectionState == ConnectionState.READY || demoMode) {
                                Icon(Icons.Rounded.BatteryChargingFull, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text("${deviceInfo.batteryPercent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            } else {
                                Text("Offline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> TodayScreen(
                    connectionState = connectionState,
                    selectedDateMs = selectedDateMs,
                    isToday = isToday,
                    readiness = readiness,
                    activity = activity,
                    heartRate = heartRate,
                    spo2 = spo2,
                    bp = bp,
                    samples = samples,
                    settings = settings,
                    measureAllSecondsLeft = measureAllSecondsLeft,
                    onPrevDay = { vm.prevDay() },
                    onNextDay = { vm.nextDay() },
                    onJumpToday = { vm.jumpToToday() },
                    onSyncNow = { vm.syncNow() },
                    onMeasureAllNow = { vm.toggleMeasureAllNow() },
                    onGoToRing = { selectedTab = 3 }
                )
                1 -> SleepScreen(
                    selectedDateMs = selectedDateMs,
                    isToday = isToday,
                    sessions = sleepSessions,
                    samples = samples,
                    settings = settings,
                    onPrevDay = { vm.prevDay() },
                    onNextDay = { vm.nextDay() },
                    onJumpToday = { vm.jumpToToday() }
                )
                2 -> LiveScreen(
                    connectionState = connectionState,
                    demoMode = demoMode,
                    heartRate = heartRate,
                    spo2 = spo2,
                    isMeasuring = isMeasuring,
                    isWorkoutActive = isWorkoutActive,
                    workoutSeconds = workoutSeconds,
                    selectedSport = selectedSport,
                    isBreathingActive = isBreathingActive,
                    breathingPhase = breathingPhase,
                    breathingCountdown = breathingCountdown,
                    onToggleMeasure = { vm.toggleMeasure() },
                    onSelectSport = { vm.selectSport(it) },
                    onToggleWorkout = { vm.toggleWorkout() },
                    onToggleBreathing = { vm.toggleBreathing() }
                )
                3 -> SettingsScreen(
                    connectionState = connectionState,
                    connectedName = connectedName,
                    statusMessage = statusMessage,
                    deviceInfo = deviceInfo,
                    scannedRings = scannedRings,
                    bleLogs = bleLogs,
                    settings = settings,
                    demoMode = demoMode,
                    morningNotifEnabled = morningNotifEnabled,
                    batteryNotifEnabled = batteryNotifEnabled,
                    lastRingName = vm.getLastRingName(),
                    onStartScan = {
                        if (vm.hasScanPermission() && vm.hasConnectPermission()) {
                            vm.startScan()
                        } else {
                            onRequestPermissions { vm.startScan() }
                        }
                    },
                    onStopScan = { vm.stopScan() },
                    onConnect = { ring ->
                        if (vm.hasConnectPermission()) {
                            vm.connect(ring)
                        } else {
                            onRequestPermissions { vm.connect(ring) }
                        }
                    },
                    onReconnectLast = {
                        if (vm.hasConnectPermission()) {
                            vm.reconnectLast()
                        } else {
                            onRequestPermissions { vm.reconnectLast() }
                        }
                    },
                    onDisconnect = { vm.disconnect() },
                    onSyncNow = { vm.syncNow() },
                    onFindRing = { vm.findRing() },
                    onUpdateSettings = { vm.updateSettings(it) },
                    onToggleDemo = { vm.setDemoMode(it) },
                    onToggleMorningNotif = {
                        onRequestPermissions(null)
                        vm.setMorningNotifEnabled(it)
                    },
                    onToggleBatteryNotif = {
                        onRequestPermissions(null)
                        vm.setBatteryNotifEnabled(it)
                    },
                    onTestNotification = {
                        onRequestPermissions(null)
                        vm.sendTestSleepNotification()
                    },
                    onExportCsv = onShareCsv,
                    onBackupJson = onBackupJson,
                    onRestoreJson = onRestoreJson,
                    onClearData = onClearData,
                    hcStatus = hcStatus,
                    hcAutoSync = hcAutoSync,
                    bgAutoMeasure = bgAutoMeasure,
                    onConnectHealthConnect = onConnectHealthConnect,
                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                    onSyncHealthConnectNow = { vm.syncHealthConnectNow() },
                    onToggleHcAutoSync = { vm.setHealthConnectAutoSync(it) },
                    onToggleBgAutoMeasure = {
                        onRequestPermissions(null)
                        vm.setBackgroundAutoMeasureEnabled(it)
                    },
                    currentVersionName = vm.currentVersionName,
                    autoUpdateCheckEnabled = autoUpdateCheckEnabled,
                    onToggleAutoUpdateCheck = { vm.setAutoUpdateCheckEnabled(it) },
                    onCheckForUpdates = { vm.checkForUpdates(manual = true) }
                )
            }
        }
    }

    AppUpdateDialog(
        state = updateState,
        onUpdateNow = { vm.downloadAndInstallUpdate(it) },
        onSkipVersion = { vm.skipUpdate(it) },
        onLater = { vm.postponeUpdate() },
        onDismiss = { vm.dismissUpdateDialog() },
        onOpenInstallPermission = { vm.openInstallPermissionSettings() },
        onLaunchInstaller = { vm.launchUpdateInstaller(it) },
        onRetryCheck = { vm.checkForUpdates(manual = true) }
    )
}

@Composable
private fun AppUpdateDialog(
    state: AppUpdateState,
    onUpdateNow: (com.auraring.app.update.ReleaseInfo) -> Unit,
    onSkipVersion: (String) -> Unit,
    onLater: () -> Unit,
    onDismiss: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onLaunchInstaller: (java.io.File) -> Unit,
    onRetryCheck: () -> Unit
) {
    when (state) {
        AppUpdateState.Idle -> Unit
        AppUpdateState.Checking -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("Checking for Updates") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Checking GitHub Releases for a newer version of AuraRing…")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text("Hide") }
                }
            )
        }
        is AppUpdateState.Available -> {
            val sizeMb = if (state.release.sizeBytes > 0) {
                String.format(java.util.Locale.US, "%.1f MB", state.release.sizeBytes / (1024f * 1024f))
            } else ""
            AlertDialog(
                onDismissRequest = onLater,
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("Update Available • ${state.release.tagName}") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (sizeMb.isNotEmpty()) {
                            Text(
                                "Package: ${state.release.apkName} ($sizeMb)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            state.release.releaseNotes.ifBlank { "A new release of AuraRing is ready to install." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onSkipVersion(state.release.version) }) { Text("Skip") }
                        TextButton(onClick = onLater) { Text("Later") }
                        Button(onClick = { onUpdateNow(state.release) }) { Text("Update") }
                    }
                }
            )
        }
        is AppUpdateState.NeedsInstallPermission -> {
            AlertDialog(
                onDismissRequest = onLater,
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("Allow App Installs") },
                text = {
                    Text("Android requires permission for AuraRing to install update APKs. Tap Allow, enable \"Allow from this source\", then return and tap Continue.")
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onLater) { Text("Later") }
                        TextButton(onClick = onOpenInstallPermission) { Text("Allow") }
                        Button(onClick = { onUpdateNow(state.release) }) { Text("Continue") }
                    }
                }
            )
        }
        is AppUpdateState.Downloading -> {
            val pct = (state.progress * 100).toInt()
            AlertDialog(
                onDismissRequest = {},
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("Downloading ${state.release.tagName}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            String.format(
                                java.util.Locale.US,
                                "%d%% • %.1f / %.1f MB",
                                pct,
                                state.downloadedMb,
                                state.totalMb
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {}
            )
        }
        is AppUpdateState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("Ready to Install • ${state.release.tagName}") },
                text = { Text("The update APK has finished downloading. Tap Install if the system installer did not open automatically.") },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onDismiss) { Text("Later") }
                        Button(onClick = { onLaunchInstaller(state.apkFile) }) { Text("Install") }
                    }
                }
            )
        }
        is AppUpdateState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("You're Up to Date") },
                text = { Text("AuraRing v${state.currentVersion} is already the latest version.") },
                confirmButton = {
                    Button(onClick = onDismiss) { Text("OK") }
                }
            )
        }
        is AppUpdateState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = { Text("Update Error") },
                text = { Text(state.message) },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onDismiss) { Text("Close") }
                        Button(onClick = {
                            val rel = state.release
                            if (rel != null) onUpdateNow(rel) else onRetryCheck()
                        }) { Text("Retry") }
                    }
                }
            )
        }
    }
}
