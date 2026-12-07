package com.auraring.app.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.auraring.app.AuraRingApplication
import com.auraring.app.ble.YcProtocol
import com.auraring.app.health.HealthConnectStatusUi
import com.auraring.app.update.AppUpdateManager
import com.auraring.app.update.AppUpdateState
import com.auraring.app.update.ReleaseInfo
import com.auraring.app.model.ConnectionState
import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.ReadinessSummary
import com.auraring.app.model.RingDeviceInfo
import com.auraring.app.model.RingSettings
import com.auraring.app.model.ScannedRing
import com.auraring.app.model.SleepSegment
import com.auraring.app.model.SleepSession
import com.auraring.app.model.SleepStageType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

class RingViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AuraRingApplication
    private val ble = app.ble
    private val store = app.store
    private val healthConnect = app.healthConnect
    private val updateManager = AppUpdateManager(application, store)

    val updateState: StateFlow<AppUpdateState> = updateManager.state
    val currentVersionName: String = updateManager.getCurrentVersionName()

    private val _autoUpdateCheckEnabled = MutableStateFlow(store.isAutoUpdateCheckEnabled())
    val autoUpdateCheckEnabled: StateFlow<Boolean> = _autoUpdateCheckEnabled.asStateFlow()

    val connectionState: StateFlow<ConnectionState> = ble.connectionState
    val scannedRings: StateFlow<List<ScannedRing>> = ble.scannedRings
    val statusMessage: StateFlow<String> = ble.statusMessage
    val connectedName: StateFlow<String?> = ble.connectedName
    val bleLogs: StateFlow<List<String>> = ble.bleLogs
    val hcStatus: StateFlow<HealthConnectStatusUi> = healthConnect.status

    private val _hcAutoSync = MutableStateFlow(store.isHealthConnectAutoSync())
    val hcAutoSync: StateFlow<Boolean> = _hcAutoSync.asStateFlow()

    private val _bgAutoMeasure = MutableStateFlow(store.isBackgroundAutoMeasureEnabled())
    val bgAutoMeasure: StateFlow<Boolean> = _bgAutoMeasure.asStateFlow()

    private val _demoMode = MutableStateFlow(store.isDemoMode())
    val demoMode: StateFlow<Boolean> = _demoMode.asStateFlow()

    private val _morningNotifEnabled = MutableStateFlow(store.isMorningNotifEnabled())
    val morningNotifEnabled: StateFlow<Boolean> = _morningNotifEnabled.asStateFlow()

    private val _batteryNotifEnabled = MutableStateFlow(store.isBatteryNotifEnabled())
    val batteryNotifEnabled: StateFlow<Boolean> = _batteryNotifEnabled.asStateFlow()

    private val _samples = MutableStateFlow(normalizeSamples(store.loadRecentSamples()))
    private val _sleepSessions = MutableStateFlow(store.loadSleepSessions())
    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<RingSettings> = _settings.asStateFlow()

    val deviceInfo: StateFlow<RingDeviceInfo> = combine(ble.deviceInfo, _demoMode) { real, demo ->
        if (demo) RingDeviceInfo(deviceId = 4102, firmwareVersion = "2.14", batteryPercent = 84, batteryState = 0)
        else real
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RingDeviceInfo())

    val liveActivity: StateFlow<LiveActivity> = combine(ble.liveActivity, _demoMode) { real, demo ->
        if (demo) LiveActivity(steps = 6842, caloriesKcal = 312, distanceMeters = 5140)
        else real
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LiveActivity())

    val liveHeartRate: StateFlow<Int> = combine(ble.liveHeartRate, _demoMode, _samples) { real, demo, hist ->
        when {
            real > 0 -> real
            demo -> 66
            else -> hist.lastOrNull { it.heartRate > 0 }?.heartRate ?: 0
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val liveSpo2: StateFlow<Int> = combine(ble.liveSpo2, _demoMode, _samples) { real, demo, hist ->
        when {
            real > 0 -> real
            demo -> 98
            else -> hist.lastOrNull { it.spo2 > 0 }?.spo2 ?: 0
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val liveBp: StateFlow<Pair<Int, Int>> = combine(ble.liveBp, _demoMode, _samples) { real, demo, hist ->
        when {
            real.first > 0 -> real
            demo -> 116 to 74
            else -> hist.lastOrNull { it.systolicBp > 0 }?.let { it.systolicBp to it.diastolicBp } ?: (0 to 0)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0 to 0)

    private val _selectedDateMs = MutableStateFlow(startOfDayMs(System.currentTimeMillis()))
    val selectedDateMs: StateFlow<Long> = _selectedDateMs.asStateFlow()

    val isTodaySelected: StateFlow<Boolean> = combine(_selectedDateMs, _demoMode) { sel, _ ->
        sel >= startOfDayMs(System.currentTimeMillis())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val displaySamples: StateFlow<List<HealthSample>> = combine(_samples, _demoMode, _selectedDateMs) { real, demo, dayStart ->
        val all = if (demo) generateDemoSamples() else real
        val dayEnd = dayStart + 86_400_000L
        all.filter { it.timestampMs in dayStart until dayEnd }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val displaySleepSessions: StateFlow<List<SleepSession>> = combine(_sleepSessions, _demoMode, _selectedDateMs) { real, demo, dayStart ->
        val all = if (demo) generateDemoSleep() else real
        val dayEnd = dayStart + 86_400_000L
        val forDay = all.filter { it.endTimeMs in dayStart until dayEnd }
        if (forDay.isNotEmpty()) forDay else if (dayStart >= startOfDayMs(System.currentTimeMillis())) all else emptyList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allSleepSessions: StateFlow<List<SleepSession>> = combine(_sleepSessions, _demoMode) { real, demo ->
        if (demo) generateDemoSleep() else real
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val liveSensorsFlow = combine(
        ble.liveTemp,
        ble.liveHrv,
        ble.liveRespRate,
        isTodaySelected,
        _demoMode
    ) { temp, hrv, resp, isToday, demo ->
        if (isToday && !demo) Triple(temp, hrv, resp) else Triple(0f, 0, 0)
    }

    val readiness: StateFlow<ReadinessSummary> = combine(
        displaySamples,
        displaySleepSessions,
        _settings,
        liveSensorsFlow
    ) { samples, sleeps, cfg, liveExtras ->
        computeReadiness(samples, sleeps, cfg, liveExtras.first, liveExtras.second, liveExtras.third)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReadinessSummary(0, "Sync ring", 0, 0, 0, 0f, insights = emptyList()))

    // Live measurement & workout state
    private val _isMeasuring = MutableStateFlow(false)
    val isMeasuring: StateFlow<Boolean> = _isMeasuring.asStateFlow()

    private val _measureAllSecondsLeft = MutableStateFlow(0)
    val measureAllSecondsLeft: StateFlow<Int> = _measureAllSecondsLeft.asStateFlow()

    private var measureAllJob: Job? = null
    @Volatile private var activePhaseDone = false
    @Volatile private var activePhaseType = -1

    private val _isWorkoutActive = MutableStateFlow(false)
    val isWorkoutActive: StateFlow<Boolean> = _isWorkoutActive.asStateFlow()

    private val _workoutSeconds = MutableStateFlow(0)
    val workoutSeconds: StateFlow<Int> = _workoutSeconds.asStateFlow()

    private val _selectedSport = MutableStateFlow("Running")
    val selectedSport: StateFlow<String> = _selectedSport.asStateFlow()

    // Guided breathing state
    private val _isBreathingActive = MutableStateFlow(false)
    val isBreathingActive: StateFlow<Boolean> = _isBreathingActive.asStateFlow()

    private val _breathingPhase = MutableStateFlow("Ready")
    val breathingPhase: StateFlow<String> = _breathingPhase.asStateFlow()

    private val _breathingCountdown = MutableStateFlow(0)
    val breathingCountdown: StateFlow<Int> = _breathingCountdown.asStateFlow()

    private var workoutJob: Job? = null
    private var breathingJob: Job? = null
    private var workoutStartMs = 0L
    private var breathingStartMs = 0L

    init {
        viewModelScope.launch {
            app.dataUpdated.collect {
                _samples.value = normalizeSamples(store.loadRecentSamples())
                _sleepSessions.value = store.loadSleepSessions()
            }
        }
        viewModelScope.launch {
            ble.measurementCompleted.collect { (measureType, result) ->
                if (measureType == activePhaseType && result in 1..2) {
                    activePhaseDone = true
                }
                if (_isMeasuring.value && _measureAllSecondsLeft.value == 0 && measureType == YcProtocol.MEASURE_TYPE_HR) {
                    delay(300L)
                    if (_isMeasuring.value) ble.toggleRealTimeHeart(true)
                }
            }
        }
        viewModelScope.launch {
            updateManager.checkForUpdates(manual = false)
        }
    }

    fun startScan() = ble.startScan()
    fun stopScan() = ble.stopScan()
    fun hasScanPermission(): Boolean = ble.hasScanPermission()
    fun hasConnectPermission(): Boolean = ble.hasConnectPermission()

    fun prevDay() {
        _selectedDateMs.value -= 86_400_000L
    }

    fun nextDay() {
        val today = startOfDayMs(System.currentTimeMillis())
        if (_selectedDateMs.value < today) {
            _selectedDateMs.value = (_selectedDateMs.value + 86_400_000L).coerceAtMost(today)
        }
    }

    fun jumpToToday() {
        _selectedDateMs.value = startOfDayMs(System.currentTimeMillis())
    }

    fun autoSyncOrReconnect() {
        if (connectionState.value == ConnectionState.READY) {
            ble.syncAllData(force = false)
        } else if (connectionState.value == ConnectionState.DISCONNECTED && hasConnectPermission()) {
            reconnectLast()
        }
    }

    private fun startOfDayMs(ts: Long): Long {
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = ts
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun connect(ring: ScannedRing) {
        store.saveLastRing(ring.address, ring.name)
        ble.connect(ring.address, ring.name)
        app.ensureBackgroundScheduling()
    }

    fun reconnectLast(): Boolean {
        val last = store.getLastRing() ?: return false
        ble.connect(last.first, last.second)
        app.ensureBackgroundScheduling()
        return true
    }

    fun getLastRingName(): String? = store.getLastRing()?.second

    fun disconnect() = ble.disconnect()
    fun syncNow() = ble.syncAllData(force = true)
    fun findRing() = ble.findRing()

    fun getHealthConnectPermissions(): Set<String> = healthConnect.getRequestablePermissions()

    fun refreshHealthConnectStatus() {
        viewModelScope.launch { healthConnect.refreshPermissionsState() }
    }

    fun getHealthConnectIntent(): Intent = healthConnect.openInstallOrSettingsIntent()

    fun syncHealthConnectNow() {
        viewModelScope.launch { app.syncHealthConnectNow() }
    }

    fun setHealthConnectAutoSync(enabled: Boolean) {
        store.setHealthConnectAutoSync(enabled)
        _hcAutoSync.value = enabled
        if (enabled) syncHealthConnectNow()
    }

    fun setBackgroundAutoMeasureEnabled(enabled: Boolean) {
        store.setBackgroundAutoMeasureEnabled(enabled)
        _bgAutoMeasure.value = enabled
        app.ensureBackgroundScheduling()
    }

    fun checkForUpdates(manual: Boolean = true) {
        viewModelScope.launch { updateManager.checkForUpdates(manual = manual) }
    }

    fun downloadAndInstallUpdate(release: ReleaseInfo) {
        viewModelScope.launch { updateManager.downloadAndInstall(release) }
    }

    fun launchUpdateInstaller(file: java.io.File) = updateManager.launchInstaller(file)
    fun openInstallPermissionSettings() = updateManager.openInstallPermissionSettings()
    fun skipUpdate(version: String) = updateManager.skipVersion(version)
    fun postponeUpdate() = updateManager.postponeUpdate()
    fun dismissUpdateDialog() = updateManager.dismiss()

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        store.setAutoUpdateCheckEnabled(enabled)
        _autoUpdateCheckEnabled.value = enabled
    }

    fun setDemoMode(enabled: Boolean) {
        store.setDemoMode(enabled)
        _demoMode.value = enabled
    }

    fun setMorningNotifEnabled(enabled: Boolean) {
        store.setMorningNotifEnabled(enabled)
        _morningNotifEnabled.value = enabled
    }

    fun setBatteryNotifEnabled(enabled: Boolean) {
        store.setBatteryNotifEnabled(enabled)
        _batteryNotifEnabled.value = enabled
    }

    fun sendTestSleepNotification() {
        val session = displaySleepSessions.value.firstOrNull() ?: generateDemoSleep().first()
        notifySleepSession(session)
    }

    private fun notifySleepSession(session: com.auraring.app.model.SleepSession) {
        val overnight = displaySamples.value.filter { it.timestampMs in session.startTimeMs..session.endTimeMs }
        val avgHr = overnight.map { it.heartRate }.filter { it in 35..180 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
        val avgHrv = overnight.map { it.hrv }.filter { it > 0 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
        com.auraring.app.notifications.SleepNotificationHelper.showMorningSummary(
            getApplication(),
            session,
            avgHr,
            avgHrv
        )
    }

    fun toggleMeasure() {
        val next = !_isMeasuring.value
        _isMeasuring.value = next
        if (!next) {
            measureAllJob?.cancel()
            _measureAllSecondsLeft.value = 0
        }
        ble.toggleRealTimeHeart(next)
    }

    fun toggleMeasureAllNow() {
        if (_measureAllSecondsLeft.value > 0) {
            measureAllJob?.cancel()
            activePhaseType = -1
            _measureAllSecondsLeft.value = 0
            _isMeasuring.value = false
            ble.stopMeasureAll()
            return
        }
        _isMeasuring.value = true
        measureAllJob?.cancel()
        measureAllJob = viewModelScope.launch {
            try {
                // Phase 1 (up to 16s): Green LED -> Blood Pressure + Heart Rate
                var totalRemaining = 48
                activePhaseType = YcProtocol.MEASURE_TYPE_BP
                activePhaseDone = false
                ble.startMeasurement(YcProtocol.MEASURE_TYPE_BP)
                for (i in 0 until 16) {
                    if (activePhaseDone) break
                    _measureAllSecondsLeft.value = totalRemaining.coerceAtLeast(1)
                    totalRemaining--
                    delay(1000L)
                }
                if (!activePhaseDone) ble.stopMeasurement(YcProtocol.MEASURE_TYPE_BP)
                delay(450L)

                // Phase 2 (up to 16s): Red/IR LED -> Blood Oxygen (SpO2) + polling 0x0211
                activePhaseType = YcProtocol.MEASURE_TYPE_SPO2
                activePhaseDone = false
                ble.startMeasurement(YcProtocol.MEASURE_TYPE_SPO2)
                for (i in 0 until 16) {
                    if (activePhaseDone) break
                    _measureAllSecondsLeft.value = totalRemaining.coerceAtLeast(1)
                    totalRemaining--
                    if (i == 9 || i == 13) ble.pollSpo2()
                    delay(1000L)
                }
                if (!activePhaseDone) ble.stopMeasurement(YcProtocol.MEASURE_TYPE_SPO2)
                delay(450L)

                // Phase 3 (up to 11s): HRV (type 10)
                activePhaseType = YcProtocol.MEASURE_TYPE_HRV
                activePhaseDone = false
                ble.startMeasurement(YcProtocol.MEASURE_TYPE_HRV)
                for (i in 0 until 11) {
                    if (activePhaseDone) break
                    _measureAllSecondsLeft.value = totalRemaining.coerceAtLeast(1)
                    totalRemaining--
                    delay(1000L)
                }
                if (!activePhaseDone) ble.stopMeasurement(YcProtocol.MEASURE_TYPE_HRV)
                delay(450L)

                // Phase 4 (5s): Body/Skin Temp (0x032F type 4 & 0x0318) + AllRealData & Temp Poll
                activePhaseType = YcProtocol.MEASURE_TYPE_BODY_TEMP
                activePhaseDone = false
                ble.startMeasurement(YcProtocol.MEASURE_TYPE_BODY_TEMP)
                ble.startTempMeasurement()
                for (sec in 5 downTo 1) {
                    _measureAllSecondsLeft.value = sec
                    if (sec == 3 || sec == 1) ble.pollLiveVitals()
                    delay(1000L)
                }
                ble.stopMeasurement(YcProtocol.MEASURE_TYPE_BODY_TEMP)
                ble.stopTempMeasurement()
                ble.syncAllData(force = true)
            } finally {
                activePhaseType = -1
                _measureAllSecondsLeft.value = 0
                _isMeasuring.value = false
            }
        }
    }

    fun selectSport(name: String) {
        _selectedSport.value = name
    }

    fun toggleWorkout() {
        val next = !_isWorkoutActive.value
        _isWorkoutActive.value = next
        val sportCode = when (_selectedSport.value) {
            "Running" -> 1
            "Walking" -> 2
            "Cycling" -> 3
            else -> 4
        }
        ble.toggleSportMode(next, sportCode)
        workoutJob?.cancel()
        if (next) {
            workoutStartMs = System.currentTimeMillis()
            _workoutSeconds.value = 0
            workoutJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _workoutSeconds.value += 1
                }
            }
        } else if (workoutStartMs > 0L) {
            val start = workoutStartMs
            val end = System.currentTimeMillis()
            val sport = _selectedSport.value
            val model = ble.connectedName.value ?: store.getLastRing()?.second ?: "Smart Ring"
            workoutStartMs = 0L
            viewModelScope.launch {
                healthConnect.recordExerciseSession(sport, start, end, model)
            }
        }
    }

    fun toggleBreathing() {
        val next = !_isBreathingActive.value
        _isBreathingActive.value = next
        breathingJob?.cancel()
        if (!next) {
            _breathingPhase.value = "Ready"
            _breathingCountdown.value = 0
            if (breathingStartMs > 0L) {
                val start = breathingStartMs
                val end = System.currentTimeMillis()
                val model = ble.connectedName.value ?: store.getLastRing()?.second ?: "Smart Ring"
                breathingStartMs = 0L
                viewModelScope.launch {
                    healthConnect.recordMindfulnessSession(start, end, model)
                }
            }
            return
        }
        breathingStartMs = System.currentTimeMillis()
        breathingJob = viewModelScope.launch {
            val phases = listOf("Inhale" to 4, "Hold" to 7, "Exhale" to 8)
            while (true) {
                for ((label, sec) in phases) {
                    _breathingPhase.value = label
                    for (t in sec downTo 1) {
                        _breathingCountdown.value = t
                        delay(1000L)
                    }
                }
            }
        }
    }

    fun updateSettings(newSettings: RingSettings) {
        _settings.value = newSettings
        store.saveSettings(newSettings)
        if (connectionState.value == ConnectionState.READY) {
            ble.enqueue(YcProtocol.makeGoalPacket(newSettings.stepGoal, newSettings.sleepGoalHours, newSettings.calorieGoal))
            app.pushMonitorSettingsToRing(newSettings)
            ble.enqueue(YcProtocol.makeHandWearPacket(newSettings.leftHand))
            ble.enqueue(YcProtocol.makeUnitPacket(newSettings.metricUnits, newSettings.celsiusTemp))
            ble.enqueue(YcProtocol.makeNotDisturbPacket(newSettings.dndEnabled, newSettings.dndStartHour, newSettings.dndEndHour))
            ble.enqueue(YcProtocol.makeUserInfoPacket(newSettings.heightCm, newSettings.weightKg, newSettings.isMale, newSettings.age))
        }
        app.ensureBackgroundScheduling()
    }

    fun buildShareCsvIntent(): Intent {
        val csv = store.exportCsv()
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "AuraRing Health Export")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
    }

    fun buildBackupJsonIntent(): Intent {
        val json = store.exportJsonBackup()
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "AuraRing Full Backup")
            putExtra(Intent.EXTRA_TEXT, json)
        }
    }

    fun restoreBackupJson(json: String): Boolean {
        val ok = store.importJsonBackup(json)
        if (ok) {
            _settings.value = store.loadSettings()
            _samples.value = store.loadRecentSamples()
            _sleepSessions.value = store.loadSleepSessions()
        }
        return ok
    }

    fun clearLocalData() {
        store.clearAllHealthData()
        _samples.value = emptyList()
        _sleepSessions.value = emptyList()
    }

    private fun computeReadiness(
        samples: List<HealthSample>,
        sleeps: List<SleepSession>,
        cfg: RingSettings,
        liveTempC: Float = 0f,
        liveHrvVal: Int = 0,
        liveRespVal: Int = 0
    ): ReadinessSummary {
        if (samples.isEmpty() && sleeps.isEmpty() && liveTempC <= 0f && liveHrvVal <= 0 && liveRespVal <= 0) {
            return ReadinessSummary(
                score = 0,
                label = "No Data",
                restingHr = 0,
                avgHrv = 0,
                avgSpo2 = 0,
                avgTempC = 0f,
                insights = listOf("Connect your ring or enable Demo Mode in the Ring tab to view insights.")
            )
        }
        val hrs = samples.map { it.heartRate }.filter { it in 35..180 }
        // Lowest 20th percentile resting HR when actually measured
        val sortedHrs = hrs.sorted()
        val restingHr = if (sortedHrs.isNotEmpty()) {
            sortedHrs.take((sortedHrs.size / 5).coerceAtLeast(1)).average().roundToInt()
        } else 0

        val histHrv = samples.map { it.hrv }.filter { it > 0 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
        val avgHrv = if (liveHrvVal > 0 && histHrv == 0) liveHrvVal else histHrv
        val avgSpo2 = samples.map { it.spo2 }.filter { it in 80..100 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
        val temps = samples.map { it.temperatureC }.filter { it in 30f..42f }
        val histTemp = temps.average().takeIf { !it.isNaN() }?.toFloat() ?: 0f
        val avgTemp = if (liveTempC in 30f..42f && histTemp <= 0f) liveTempC else histTemp
        val latestTemp = temps.lastOrNull() ?: if (liveTempC in 30f..42f) liveTempC else 0f
        val tempDelta = if (avgTemp > 0f && latestTemp > 0f) latestTemp - avgTemp else 0f
        val respRate = samples.lastOrNull { it.respiratoryRate in 5..60 }?.respiratoryRate ?: liveRespVal

        // Uth-Sorensen-Overgaard-Pedersen VO2 Max estimate only when real resting HR exists
        val hrMax = 208f - (0.7f * cfg.age.coerceIn(15, 90))
        val vo2Max = if (restingHr in 35..180) (15.3f * (hrMax / restingHr)).coerceIn(20f, 85f) else 0f

        // Mean Arterial Pressure & Pulse Pressure from latest valid BP
        val lastBp = samples.lastOrNull { it.systolicBp in 70..220 && it.diastolicBp in 40..140 && it.systolicBp > it.diastolicBp }
        val mapMmHg = if (lastBp != null) {
            lastBp.diastolicBp + ((lastBp.systolicBp - lastBp.diastolicBp) / 3f).roundToInt()
        } else 0
        val pulsePressure = if (lastBp != null) (lastBp.systolicBp - lastBp.diastolicBp) else 0

        // Autonomic Stress Index (0-100, lower is calmer) only when real HRV & HR exist
        val stressScore = if (avgHrv > 0 && restingHr > 0) {
            val latestHr = hrs.lastOrNull() ?: restingHr
            val hrElevation = (latestHr - restingHr).coerceAtLeast(0)
            (100f - (avgHrv * 1.15f) + (hrElevation * 0.7f)).roundToInt().coerceIn(5, 98)
        } else 0
        val stressLabel = when {
            stressScore == 0 -> "--"
            stressScore < 30 -> "Calm"
            stressScore < 55 -> "Balanced"
            stressScore < 75 -> "Moderate"
            else -> "High"
        }

        val lastSleep = sleeps.firstOrNull()
        val sleepGoalMin = cfg.sleepGoalHours * 60
        val sleepDebtMin = if (lastSleep != null) (sleepGoalMin - lastSleep.totalMinutes).coerceAtLeast(0) else 0

        // Compute Readiness only from non-missing real components
        var weightSum = 0f
        var weightedPts = 0f
        if (lastSleep != null) {
            weightedPts += lastSleep.sleepScore * 0.50f
            weightSum += 0.50f
        }
        if (avgHrv > 0) {
            val hrvScore = (((avgHrv - 20f) / 60f) * 100f).coerceIn(30f, 100f)
            weightedPts += hrvScore * 0.25f
            weightSum += 0.25f
        }
        if (avgSpo2 > 0) {
            weightedPts += (if (avgSpo2 >= 96) 95f else 65f) * 0.125f
            weightSum += 0.125f
        }
        if (restingHr > 0) {
            weightedPts += (if (restingHr in 45..70) 95f else 65f) * 0.125f
            weightSum += 0.125f
        }

        val score = if (weightSum > 0f && (lastSleep != null || restingHr > 0 || avgHrv > 0)) {
            (weightedPts / weightSum).roundToInt().coerceIn(0, 100)
        } else 0

        val label = when {
            score == 0 -> "No Data"
            score >= 85 -> "Optimal"
            score >= 70 -> "Good"
            score >= 55 -> "Fair"
            else -> "Rest"
        }

        val insights = mutableListOf<String>()
        if (lastSleep != null) {
            val hrsSlept = lastSleep.totalMinutes / 60f
            insights.add(String.format("Slept %.1fh (%d min deep, %d%% efficiency).", hrsSlept, lastSleep.deepMinutes, lastSleep.efficiencyPercent))
        }
        if (vo2Max > 0f) {
            insights.add(String.format("Estimated VO2 Max is %.1f mL/kg/min based on your %d bpm resting HR.", vo2Max, restingHr))
        }
        if (avgHrv >= 50) {
            insights.add("HRV is strong at $avgHrv ms — autonomic stress is $stressLabel ($stressScore/100).")
        } else if (avgHrv > 0) {
            insights.add("HRV is $avgHrv ms ($stressLabel stress) — guided breathing can help boost recovery.")
        }
        if (sleepDebtMin > 30) {
            insights.add("Sleep debt of ${sleepDebtMin}m vs your ${cfg.sleepGoalHours}h target.")
        }
        return ReadinessSummary(
            score = score,
            label = label,
            restingHr = restingHr,
            avgHrv = avgHrv,
            avgSpo2 = avgSpo2,
            avgTempC = avgTemp,
            vo2Max = vo2Max,
            mapMmHg = mapMmHg,
            pulsePressure = pulsePressure,
            stressScore = stressScore,
            stressLabel = stressLabel,
            sleepDebtMinutes = sleepDebtMin,
            tempDeltaC = tempDelta,
            respRate = respRate,
            insights = insights
        )
    }

    private fun generateDemoSamples(): List<HealthSample> {
        val now = System.currentTimeMillis()
        val rng = Random(42)
        return (0 until 24).map { idx ->
            val ts = now - ((23 - idx) * 3600_000L)
            HealthSample(
                timestampMs = ts,
                steps = if (idx in 7..21) rng.nextInt(150, 750) else 0,
                heartRate = if (idx in 0..6) rng.nextInt(54, 63) else rng.nextInt(64, 96),
                spo2 = rng.nextInt(96, 100),
                systolicBp = rng.nextInt(112, 124),
                diastolicBp = rng.nextInt(70, 80),
                respiratoryRate = rng.nextInt(14, 18),
                hrv = rng.nextInt(42, 68),
                cvrr = rng.nextInt(4, 9),
                temperatureC = 36.2f + rng.nextInt(0, 6) * 0.1f
            )
        }
    }

    private fun generateDemoSleep(): List<SleepSession> {
        val now = System.currentTimeMillis()
        val start = now - (9 * 3600_000L)
        val segments = listOf(
            SleepSegment(SleepStageType.LIGHT, start, 2100),
            SleepSegment(SleepStageType.DEEP, start + 2100_000L, 3300),
            SleepSegment(SleepStageType.LIGHT, start + 5400_000L, 2700),
            SleepSegment(SleepStageType.REM, start + 8100_000L, 1800),
            SleepSegment(SleepStageType.DEEP, start + 9900_000L, 3000),
            SleepSegment(SleepStageType.LIGHT, start + 12900_000L, 4200),
            SleepSegment(SleepStageType.REM, start + 17100_000L, 2400),
            SleepSegment(SleepStageType.AWAKE, start + 19500_000L, 600),
            SleepSegment(SleepStageType.LIGHT, start + 20100_000L, 3900)
        )
        val end = start + 24000_000L
        return listOf(
            SleepSession(
                startTimeMs = start,
                endTimeMs = end,
                deepMinutes = 105,
                lightMinutes = 215,
                deepCount = 2,
                lightCount = 4,
                segments = segments
            )
        )
    }

    private fun normalizeSamples(samples: List<HealthSample>): List<HealthSample> = samples.map { s ->
        if (s.systolicBp in 30..140 && s.diastolicBp in 70..240 && s.systolicBp < s.diastolicBp) {
            s.copy(systolicBp = s.diastolicBp, diastolicBp = s.systolicBp)
        } else {
            s
        }
    }

    override fun onCleared() {
        super.onCleared()
        measureAllJob?.cancel()
        workoutJob?.cancel()
        breathingJob?.cancel()
    }
}
