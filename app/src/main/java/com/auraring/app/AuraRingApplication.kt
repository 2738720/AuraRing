package com.auraring.app

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.auraring.app.background.RingBackgroundService
import com.auraring.app.background.RingBackgroundWorker
import com.auraring.app.ble.RingBleManager
import com.auraring.app.ble.YcProtocol
import com.auraring.app.data.RingLocalStore
import com.auraring.app.health.HealthConnectManager
import com.auraring.app.model.ConnectionState
import com.auraring.app.model.HealthSample
import com.auraring.app.model.RingSettings
import com.auraring.app.model.SleepSession
import com.auraring.app.notifications.SleepNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class AuraRingApplication : Application() {

    val store by lazy { RingLocalStore(this) }
    val ble by lazy { RingBleManager(this) }
    val healthConnect by lazy { HealthConnectManager(this, store) }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _dataUpdated = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val dataUpdated: SharedFlow<Unit> = _dataUpdated.asSharedFlow()

    private val autoCycleMutex = Mutex()
    private var hcDebounceJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        SleepNotificationHelper.ensureChannel(this)

        appScope.launch {
            healthConnect.refreshPermissionsState()
        }

        // Persist incoming ring vitals globally (works even in background)
        appScope.launch {
            ble.historySamples.collect { incoming ->
                val clean = normalizeSamples(incoming)
                store.upsertSamples(clean)
                _dataUpdated.tryEmit(Unit)
                scheduleHealthConnectAutoSync()
            }
        }

        // Persist sleep sessions globally & fire wake-up summary once per session
        appScope.launch {
            ble.sleepSessions.collect { incoming ->
                store.upsertSleepSessions(incoming)
                _dataUpdated.tryEmit(Unit)
                val updated = store.loadSleepSessions()
                val newest = updated.firstOrNull()
                if (newest != null && store.isMorningNotifEnabled() && newest.endTimeMs > store.getLastNotifiedSleepEndMs()) {
                    store.setLastNotifiedSleepEndMs(newest.endTimeMs)
                    val overnight = store.loadRecentSamples()
                        .filter { it.timestampMs in newest.startTimeMs..newest.endTimeMs }
                    val avgHr = overnight.map { it.heartRate }.filter { it in 35..180 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
                    val avgHrv = overnight.map { it.hrv }.filter { it > 0 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
                    SleepNotificationHelper.showMorningSummary(this@AuraRingApplication, newest, avgHr, avgHrv)
                }
                scheduleHealthConnectAutoSync()
            }
        }

        // Monitor battery alerts & Health Connect step updates
        appScope.launch {
            ble.liveActivity.collect { act ->
                if (act.steps > 0 || act.caloriesKcal > 0 || act.distanceMeters > 0) {
                    store.saveTodayActivity(act)
                    scheduleHealthConnectAutoSync()
                }
            }
        }

        appScope.launch {
            ble.deviceInfo.collect { info ->
                if (!store.isBatteryNotifEnabled() || info.deviceId == 0) return@collect
                val pct = info.batteryPercent
                val state = info.batteryState
                if (pct in 1..20 && state == 0) {
                    if (!store.wasLowBatteryNotified()) {
                        store.setLowBatteryNotified(true)
                        SleepNotificationHelper.showLowBattery(this@AuraRingApplication, pct)
                    }
                } else if (pct > 25 || state != 0) {
                    store.setLowBatteryNotified(false)
                }
                if (state == 2 || (state == 1 && pct >= 99)) {
                    if (!store.wasFullBatteryNotified()) {
                        store.setFullBatteryNotified(true)
                        SleepNotificationHelper.showFullBattery(this@AuraRingApplication, pct)
                    }
                } else if (pct < 95 || state == 0) {
                    store.setFullBatteryNotified(false)
                }
            }
        }

        // Apply monitor interval & background service automatically when ring becomes READY
        appScope.launch {
            ble.connectionState.collect { state ->
                if (state == ConnectionState.READY) {
                    val s = store.loadSettings()
                    pushMonitorSettingsToRing(s)
                    ensureBackgroundScheduling()
                }
            }
        }

        ensureBackgroundScheduling()
    }

    fun pushMonitorSettingsToRing(s: RingSettings) {
        if (ble.connectionState.value != ConnectionState.READY) return
        val interval = s.autoMonitorIntervalMin
        ble.enqueue(YcProtocol.makeHeartMonitorPacket(true, interval))
        ble.enqueue(YcProtocol.makeTempMonitorPacket(true, interval))
        ble.enqueue(YcProtocol.makeSpo2MonitorPacket(true, interval))
    }

    fun scheduleHealthConnectAutoSync() {
        if (!store.isHealthConnectAutoSync()) return
        hcDebounceJob?.cancel()
        hcDebounceJob = appScope.launch {
            delay(2500L)
            syncHealthConnectNow()
        }
    }

    suspend fun syncHealthConnectNow(): Result<Int> {
        val samples = normalizeSamples(store.loadRecentSamples())
        val sleeps = store.loadSleepSessions()
        val liveAct = ble.liveActivity.value
        val activity = if (liveAct.steps > 0 || liveAct.caloriesKcal > 0 || liveAct.distanceMeters > 0) {
            liveAct
        } else {
            store.loadTodayActivity()
        }
        val model = ble.connectedName.value ?: store.getLastRing()?.second ?: "Smart Ring"
        return healthConnect.syncAll(
            samples = samples,
            sleeps = sleeps,
            todayActivity = activity,
            ringModelName = model
        )
    }

    fun ensureBackgroundScheduling() {
        val enabled = store.isBackgroundAutoMeasureEnabled()
        val intervalMin = store.loadSettings().autoMonitorIntervalMin.coerceIn(10, 60)

        // 1. Periodic WorkManager safety net (Android minimum 15m)
        val wm = WorkManager.getInstance(this)
        if (enabled && store.getLastRing() != null) {
            val req = PeriodicWorkRequestBuilder<RingBackgroundWorker>(
                maxOf(15, intervalMin).toLong(),
                TimeUnit.MINUTES
            ).build()
            wm.enqueueUniquePeriodicWork(
                RingBackgroundWorker.WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        } else {
            wm.cancelUniqueWork(RingBackgroundWorker.WORK_NAME)
        }

        // 2. Foreground Service for exact interval (10m/15m/30m/60m) & BLE keepalive when ring paired
        if (enabled && ble.hasConnectPermission() && store.getLastRing() != null) {
            val intent = Intent(this, RingBackgroundService::class.java).apply {
                action = RingBackgroundService.ACTION_RESCHEDULE
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(this, intent)
                } else {
                    startService(intent)
                }
            } catch (_: Throwable) {
                // Background start restrictions on some OEMs fall back to WorkManager cleanly
            }
        } else {
            stopService(Intent(this, RingBackgroundService::class.java))
        }
    }

    /**
     * Connects to the last ring if needed, triggers optical sensor measurements (unless in DND),
     * syncs history & sleep from the ring, and pushes all records to Health Connect.
     */
    suspend fun performBackgroundCycle(triggerOpticalSensors: Boolean) = autoCycleMutex.withLock {
        val settings = store.loadSettings()
        if (ble.connectionState.value != ConnectionState.READY) {
            val last = store.getLastRing()
            if (last != null && ble.hasConnectPermission()) {
                ble.connect(last.first, last.second)
                // Wait up to 8s for GATT ready
                for (i in 0 until 16) {
                    if (ble.connectionState.value == ConnectionState.READY) break
                    delay(500L)
                }
            }
        }

        if (ble.connectionState.value == ConnectionState.READY) {
            val insideDnd = isInsideDndWindow(settings)
            if (triggerOpticalSensors && !insideDnd) {
                // Sequential quick measurement: BP/HR -> SpO2 (+poll) -> HRV -> Temp (+poll)
                ble.startMeasurement(YcProtocol.MEASURE_TYPE_BP)
                delay(14_000L)
                ble.stopMeasurement(YcProtocol.MEASURE_TYPE_BP)
                delay(450L)

                ble.startMeasurement(YcProtocol.MEASURE_TYPE_SPO2)
                delay(12_000L)
                ble.pollSpo2()
                delay(4_000L)
                ble.pollSpo2()
                delay(2_000L)
                ble.stopMeasurement(YcProtocol.MEASURE_TYPE_SPO2)
                delay(450L)

                ble.startMeasurement(YcProtocol.MEASURE_TYPE_HRV)
                delay(12_000L)
                ble.stopMeasurement(YcProtocol.MEASURE_TYPE_HRV)
                delay(450L)

                ble.startMeasurement(YcProtocol.MEASURE_TYPE_BODY_TEMP)
                ble.startTempMeasurement()
                delay(2000L)
                ble.pollLiveVitals()
                delay(2000L)
                ble.pollTemp()
                delay(1000L)
                ble.stopMeasurement(YcProtocol.MEASURE_TYPE_BODY_TEMP)
                ble.stopTempMeasurement()
            }
            ble.syncAllData(force = true)
            delay(3500L)
        }

        if (store.isHealthConnectAutoSync()) {
            syncHealthConnectNow()
        }
    }

    fun isInsideDndWindow(s: RingSettings): Boolean {
        if (!s.dndEnabled) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (s.dndStartHour > s.dndEndHour) {
            hour >= s.dndStartHour || hour < s.dndEndHour
        } else {
            hour in s.dndStartHour until s.dndEndHour
        }
    }

    fun normalizeSamples(samples: List<HealthSample>): List<HealthSample> = samples.map { s ->
        if (s.systolicBp in 30..140 && s.diastolicBp in 70..240 && s.systolicBp < s.diastolicBp) {
            s.copy(systolicBp = s.diastolicBp, diastolicBp = s.systolicBp)
        } else {
            s
        }
    }
}
