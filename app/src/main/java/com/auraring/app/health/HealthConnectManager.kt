package com.auraring.app.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyTemperatureMeasurementLocation
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Pressure
import androidx.health.connect.client.units.Temperature
import androidx.health.connect.client.units.TemperatureDelta
import com.auraring.app.data.RingLocalStore
import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.SleepSession
import com.auraring.app.model.SleepStageType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectStatusUi(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val grantedPermissionsCount: Int = 0,
    val totalPermissionsCount: Int = 0,
    val isConnected: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncMs: Long = 0L,
    val lastSyncSummary: String = "Not synced yet"
)

class HealthConnectManager(
    private val context: Context,
    private val store: RingLocalStore
) {
    private val tag = "AuraRingHC"
    private val syncMutex = Mutex()
    private val providerPkg = "com.google.android.apps.healthdata"

    private val coreWritePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(SleepSessionRecord::class),
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class),
        HealthPermission.getWritePermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getWritePermission(OxygenSaturationRecord::class),
        HealthPermission.getWritePermission(BloodPressureRecord::class),
        HealthPermission.getWritePermission(RespiratoryRateRecord::class),
        HealthPermission.getWritePermission(BodyTemperatureRecord::class)
    )

    private val skinTempWritePermission = HealthPermission.getWritePermission(SkinTemperatureRecord::class)

    private val _status = MutableStateFlow(
        HealthConnectStatusUi(
            availability = checkAvailability(),
            lastSyncMs = store.getLastHealthConnectSyncMs(),
            lastSyncSummary = store.getLastHealthConnectSummary()
        )
    )
    val status: StateFlow<HealthConnectStatusUi> = _status.asStateFlow()

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context, providerPkg)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> {
                // Also test default status (on Android 14+ system module)
                when (HealthConnectClient.getSdkStatus(context)) {
                    HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
                    HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
                    else -> HealthConnectAvailability.UNAVAILABLE
                }
            }
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else null
    }

    fun getRequestablePermissions(): Set<String> {
        val client = getClientOrNull()
        val skinSupported = client != null && runCatching {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
        return if (skinSupported) coreWritePermissions + skinTempWritePermission else coreWritePermissions
    }

    suspend fun refreshPermissionsState() {
        val avail = checkAvailability()
        val req = getRequestablePermissions()
        val client = getClientOrNull()
        val granted = if (client != null) {
            runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        } else emptySet()
        val grantedMatching = granted.count { it in req }
        _status.value = _status.value.copy(
            availability = avail,
            grantedPermissionsCount = grantedMatching,
            totalPermissionsCount = req.size,
            isConnected = avail == HealthConnectAvailability.AVAILABLE && grantedMatching > 0,
            lastSyncMs = store.getLastHealthConnectSyncMs(),
            lastSyncSummary = store.getLastHealthConnectSummary()
        )
    }

    fun openInstallOrSettingsIntent(): Intent {
        if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
            return Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        val uriString = "market://details?id=$providerPkg&url=healthconnect%3A%2F%2Fonboarding"
        return Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    suspend fun syncAll(
        samples: List<HealthSample>,
        sleeps: List<SleepSession>,
        todayActivity: LiveActivity,
        ringModelName: String
    ): Result<Int> = syncMutex.withLock {
        val avail = checkAvailability()
        if (avail != HealthConnectAvailability.AVAILABLE) {
            refreshPermissionsState()
            return Result.failure(IllegalStateException("Health Connect not available ($avail)"))
        }
        val client = getClientOrNull()
            ?: return Result.failure(IllegalStateException("Could not open HealthConnectClient"))

        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())
        val req = getRequestablePermissions()
        val grantedMatching = granted.count { it in req }
        if (grantedMatching == 0) {
            _status.value = _status.value.copy(
                availability = avail,
                grantedPermissionsCount = 0,
                totalPermissionsCount = req.size,
                isConnected = false
            )
            return Result.failure(SecurityException("No Health Connect write permissions granted"))
        }

        _status.value = _status.value.copy(isSyncing = true)

        return try {
            val device = Device(
                type = Device.TYPE_RING,
                manufacturer = "YC",
                model = ringModelName.ifBlank { "Smart Ring" }
            )
            val zoneId = ZoneId.systemDefault()
            val records = mutableListOf<Record>()
            val now = Instant.now()
            val nowMs = now.toEpochMilli()

            // 1. Sleep sessions with exact stage timelines
            val sleepPerm = HealthPermission.getWritePermission(SleepSessionRecord::class)
            var sleepCount = 0
            if (sleepPerm in granted) {
                for (session in sleeps) {
                    val rec = buildSleepRecord(session, zoneId, device)
                    if (rec != null) {
                        records.add(rec)
                        sleepCount++
                    }
                }
            }

            // 2. Daily activity totals (Steps, Distance, Total Calories)
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
            val startOfDayMs = run {
                val cal = java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis
            }
            val startInstant = Instant.ofEpochMilli(startOfDayMs)
            val endInstant = Instant.ofEpochMilli(maxOf(nowMs, startOfDayMs + 1000L))
            val startZone = zoneId.rules.getOffset(startInstant)
            val endZone = zoneId.rules.getOffset(endInstant)

            if (todayActivity.steps > 0 &&
                HealthPermission.getWritePermission(StepsRecord::class) in granted
            ) {
                records.add(
                    StepsRecord(
                        startTime = startInstant,
                        startZoneOffset = startZone,
                        endTime = endInstant,
                        endZoneOffset = endZone,
                        count = todayActivity.steps.toLong(),
                        metadata = Metadata.autoRecorded(
                            device = device,
                            clientRecordId = "auraring_daily_steps_$dayKey",
                            clientRecordVersion = nowMs
                        )
                    )
                )
            }
            if (todayActivity.distanceMeters > 0 &&
                HealthPermission.getWritePermission(DistanceRecord::class) in granted
            ) {
                records.add(
                    DistanceRecord(
                        startTime = startInstant,
                        startZoneOffset = startZone,
                        endTime = endInstant,
                        endZoneOffset = endZone,
                        distance = Length.meters(todayActivity.distanceMeters.toDouble()),
                        metadata = Metadata.autoRecorded(
                            device = device,
                            clientRecordId = "auraring_daily_dist_$dayKey",
                            clientRecordVersion = nowMs
                        )
                    )
                )
            }
            if (todayActivity.caloriesKcal > 0 &&
                HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class) in granted
            ) {
                records.add(
                    TotalCaloriesBurnedRecord(
                        startTime = startInstant,
                        startZoneOffset = startZone,
                        endTime = endInstant,
                        endZoneOffset = endZone,
                        energy = Energy.kilocalories(todayActivity.caloriesKcal.toDouble()),
                        metadata = Metadata.autoRecorded(
                            device = device,
                            clientRecordId = "auraring_daily_cal_$dayKey",
                            clientRecordVersion = nowMs
                        )
                    )
                )
            }

            // 3. Detailed per-timestamp biometrics
            val hrPerm = HealthPermission.getWritePermission(HeartRateRecord::class) in granted
            val hrvPerm = HealthPermission.getWritePermission(HeartRateVariabilityRmssdRecord::class) in granted
            val spo2Perm = HealthPermission.getWritePermission(OxygenSaturationRecord::class) in granted
            val bpPerm = HealthPermission.getWritePermission(BloodPressureRecord::class) in granted
            val respPerm = HealthPermission.getWritePermission(RespiratoryRateRecord::class) in granted
            val bodyTempPerm = HealthPermission.getWritePermission(BodyTemperatureRecord::class) in granted
            val skinTempPerm = skinTempWritePermission in granted && runCatching {
                client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) ==
                    HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
            }.getOrDefault(false)

            val recentSamples = samples.takeLast(500)
            val tempSamplesForSkin = mutableListOf<HealthSample>()

            for (s in recentSamples) {
                if (s.timestampMs <= 0L) continue
                val t = Instant.ofEpochMilli(s.timestampMs)
                val tEnd = t.plusSeconds(1)
                val z = zoneId.rules.getOffset(t)
                val zEnd = zoneId.rules.getOffset(tEnd)

                if (hrPerm && s.heartRate in 30..220) {
                    records.add(
                        HeartRateRecord(
                            startTime = t,
                            startZoneOffset = z,
                            endTime = tEnd,
                            endZoneOffset = zEnd,
                            samples = listOf(HeartRateRecord.Sample(t, s.heartRate.toLong())),
                            metadata = Metadata.autoRecorded(
                                device = device,
                                clientRecordId = "auraring_hr_${s.timestampMs}",
                                clientRecordVersion = 1L
                            )
                        )
                    )
                }

                if (hrvPerm && s.hrv in 1..250) {
                    records.add(
                        HeartRateVariabilityRmssdRecord(
                            time = t,
                            zoneOffset = z,
                            heartRateVariabilityMillis = s.hrv.toDouble(),
                            metadata = Metadata.autoRecorded(
                                device = device,
                                clientRecordId = "auraring_hrv_${s.timestampMs}",
                                clientRecordVersion = 1L
                            )
                        )
                    )
                }

                if (spo2Perm && s.spo2 in 70..100) {
                    records.add(
                        OxygenSaturationRecord(
                            time = t,
                            zoneOffset = z,
                            percentage = Percentage(s.spo2.toDouble()),
                            metadata = Metadata.autoRecorded(
                                device = device,
                                clientRecordId = "auraring_spo2_${s.timestampMs}",
                                clientRecordVersion = 1L
                            )
                        )
                    )
                }

                if (bpPerm && s.systolicBp in 60..240 && s.diastolicBp in 30..150 && s.systolicBp > s.diastolicBp) {
                    records.add(
                        BloodPressureRecord(
                            time = t,
                            zoneOffset = z,
                            metadata = Metadata.autoRecorded(
                                device = device,
                                clientRecordId = "auraring_bp_${s.timestampMs}",
                                clientRecordVersion = 1L
                            ),
                            systolic = Pressure.millimetersOfMercury(s.systolicBp.toDouble()),
                            diastolic = Pressure.millimetersOfMercury(s.diastolicBp.toDouble()),
                            bodyPosition = BloodPressureRecord.BODY_POSITION_UNKNOWN,
                            measurementLocation = BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN
                        )
                    )
                }

                if (respPerm && s.respiratoryRate in 5..60) {
                    records.add(
                        RespiratoryRateRecord(
                            time = t,
                            zoneOffset = z,
                            rate = s.respiratoryRate.toDouble(),
                            metadata = Metadata.autoRecorded(
                                device = device,
                                clientRecordId = "auraring_resp_${s.timestampMs}",
                                clientRecordVersion = 1L
                            )
                        )
                    )
                }

                if (s.temperatureC in 28f..43f) {
                    if (bodyTempPerm) {
                        records.add(
                            BodyTemperatureRecord(
                                time = t,
                                zoneOffset = z,
                                metadata = Metadata.autoRecorded(
                                    device = device,
                                    clientRecordId = "auraring_btemp_${s.timestampMs}",
                                    clientRecordVersion = 1L
                                ),
                                temperature = Temperature.celsius(s.temperatureC.toDouble()),
                                measurementLocation = BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_FINGER
                            )
                        )
                    }
                    if (skinTempPerm) {
                        tempSamplesForSkin.add(s)
                    }
                }
            }

            var skinRecords = emptyList<Record>()
            // Group SkinTemperatureRecord per local day when supported by provider
            if (skinTempPerm && tempSamplesForSkin.isNotEmpty()) {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val byDay = tempSamplesForSkin.groupBy { fmt.format(Date(it.timestampMs)) }
                skinRecords = byDay.mapNotNull { (dKey, list) ->
                    val sorted = list.sortedBy { it.timestampMs }
                    val minTs = sorted.first().timestampMs
                    val maxTs = maxOf(sorted.last().timestampMs, minTs + 1000L)
                    val baselineC = sorted.map { it.temperatureC.toDouble() }.average()
                    val deltas = sorted.distinctBy { it.timestampMs }.map { item ->
                        SkinTemperatureRecord.Delta(
                            time = Instant.ofEpochMilli(item.timestampMs),
                            delta = TemperatureDelta.celsius(item.temperatureC.toDouble() - baselineC)
                        )
                    }
                    val sInstant = Instant.ofEpochMilli(minTs)
                    val eInstant = Instant.ofEpochMilli(maxTs)
                    SkinTemperatureRecord(
                        startTime = sInstant,
                        startZoneOffset = zoneId.rules.getOffset(sInstant),
                        endTime = eInstant,
                        endZoneOffset = zoneId.rules.getOffset(eInstant),
                        metadata = Metadata.autoRecorded(
                            device = device,
                            clientRecordId = "auraring_skintemp_$dKey",
                            clientRecordVersion = nowMs
                        ),
                        deltas = deltas,
                        baseline = Temperature.celsius(baselineC),
                        measurementLocation = SkinTemperatureRecord.MEASUREMENT_LOCATION_FINGER
                    )
                }
            }

            if (records.isNotEmpty()) {
                for (chunk in records.chunked(200)) {
                    client.insertRecords(chunk)
                }
            }
            var totalInserted = records.size
            if (skinRecords.isNotEmpty()) {
                runCatching {
                    client.insertRecords(skinRecords)
                    totalInserted += skinRecords.size
                }.onFailure { err ->
                    Log.w(tag, "SkinTemperatureRecord insert skipped by provider: ${err.message}")
                }
            }

            val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
            val summary = "Synced $totalInserted records ($sleepCount sleep) at $timeLabel"
            store.setLastHealthConnectSyncMs(nowMs)
            store.setLastHealthConnectSummary(summary)
            _status.value = HealthConnectStatusUi(
                availability = avail,
                grantedPermissionsCount = grantedMatching,
                totalPermissionsCount = req.size,
                isConnected = true,
                isSyncing = false,
                lastSyncMs = nowMs,
                lastSyncSummary = summary
            )
            Result.success(totalInserted)
        } catch (t: Throwable) {
            Log.e(tag, "Health Connect sync failed", t)
            val errSummary = "Sync error: ${t.message ?: t.javaClass.simpleName}"
            _status.value = _status.value.copy(isSyncing = false, lastSyncSummary = errSummary)
            Result.failure(t)
        }
    }

    private fun buildSleepRecord(
        session: SleepSession,
        zoneId: ZoneId,
        device: Device
    ): SleepSessionRecord? {
        if (session.startTimeMs <= 0L || session.endTimeMs <= session.startTimeMs) return null

        val sessStartMs = session.startTimeMs
        val sessEndMs = session.endTimeMs

        // Sanitize exact stages so they are strictly monotonic, non-overlapping, and inside [sessStartMs, sessEndMs]
        val sortedSegments = session.segments.sortedBy { it.startTimeMs }
        val stages = mutableListOf<SleepSessionRecord.Stage>()
        var cursorMs = sessStartMs

        for (seg in sortedSegments) {
            val rawEnd = seg.startTimeMs + (seg.durationSec.coerceAtLeast(1) * 1000L)
            val sStart = maxOf(cursorMs, seg.startTimeMs.coerceIn(sessStartMs, sessEndMs))
            val sEnd = rawEnd.coerceIn(sStart, sessEndMs)
            if (sEnd > sStart) {
                val stageType = when (seg.type) {
                    SleepStageType.DEEP -> SleepSessionRecord.STAGE_TYPE_DEEP
                    SleepStageType.LIGHT -> SleepSessionRecord.STAGE_TYPE_LIGHT
                    SleepStageType.REM -> SleepSessionRecord.STAGE_TYPE_REM
                    SleepStageType.AWAKE -> SleepSessionRecord.STAGE_TYPE_AWAKE
                }
                stages.add(
                    SleepSessionRecord.Stage(
                        startTime = Instant.ofEpochMilli(sStart),
                        endTime = Instant.ofEpochMilli(sEnd),
                        stage = stageType
                    )
                )
                cursorMs = sEnd
            }
        }

        val startInstant = Instant.ofEpochMilli(sessStartMs)
        val endInstant = Instant.ofEpochMilli(sessEndMs)
        val remMin = session.segments.filter { it.type == SleepStageType.REM }.sumOf { it.durationSec } / 60
        val notes = "Score ${session.sleepScore}/100 · Deep ${session.deepMinutes}m · Light ${session.lightMinutes}m · REM ${remMin}m"

        return SleepSessionRecord(
            startTime = startInstant,
            startZoneOffset = zoneId.rules.getOffset(startInstant),
            endTime = endInstant,
            endZoneOffset = zoneId.rules.getOffset(endInstant),
            metadata = Metadata.autoRecorded(
                device = device,
                clientRecordId = "auraring_sleep_${session.startTimeMs}",
                clientRecordVersion = session.endTimeMs
            ),
            title = "AuraRing Sleep",
            notes = notes,
            stages = stages
        )
    }
}
