package com.auraring.app.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyTemperatureMeasurementLocation
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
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
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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

@OptIn(ExperimentalMindfulnessSessionApi::class)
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
        HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class),
        HealthPermission.getWritePermission(RestingHeartRateRecord::class),
        HealthPermission.getWritePermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getWritePermission(OxygenSaturationRecord::class),
        HealthPermission.getWritePermission(BloodPressureRecord::class),
        HealthPermission.getWritePermission(RespiratoryRateRecord::class),
        HealthPermission.getWritePermission(BodyTemperatureRecord::class),
        HealthPermission.getWritePermission(MindfulnessSessionRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class)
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

    suspend fun recordMindfulnessSession(startMs: Long, endMs: Long, ringModelName: String) {
        if (endMs - startMs < 15_000L) return
        val client = getClientOrNull() ?: return
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (HealthPermission.getWritePermission(MindfulnessSessionRecord::class) !in granted) return

        val zoneId = ZoneId.systemDefault()
        val s = Instant.ofEpochMilli(startMs)
        val e = Instant.ofEpochMilli(endMs)
        val device = Device(Device.TYPE_RING, "YC", ringModelName.ifBlank { "Smart Ring" })
        runCatching {
            client.insertRecords(
                listOf(
                    MindfulnessSessionRecord(
                        startTime = s,
                        startZoneOffset = zoneId.rules.getOffset(s),
                        endTime = e,
                        endZoneOffset = zoneId.rules.getOffset(e),
                        metadata = Metadata.activelyRecorded(device, "auraring_mindful_$startMs"),
                        mindfulnessSessionType = MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_BREATHING,
                        title = "4-7-8 Guided Breathing",
                        notes = "Recorded with AuraRing"
                    )
                )
            )
        }
    }

    suspend fun recordExerciseSession(sportName: String, startMs: Long, endMs: Long, ringModelName: String) {
        if (endMs - startMs < 15_000L) return
        val client = getClientOrNull() ?: return
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (HealthPermission.getWritePermission(ExerciseSessionRecord::class) !in granted) return

        val zoneId = ZoneId.systemDefault()
        val s = Instant.ofEpochMilli(startMs)
        val e = Instant.ofEpochMilli(endMs)
        val device = Device(Device.TYPE_RING, "YC", ringModelName.ifBlank { "Smart Ring" })
        val exType = when (sportName) {
            "Running" -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
            "Walking" -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
            "Cycling" -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING
            "Yoga" -> ExerciseSessionRecord.EXERCISE_TYPE_YOGA
            else -> ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT
        }
        runCatching {
            client.insertRecords(
                listOf(
                    ExerciseSessionRecord(
                        startTime = s,
                        startZoneOffset = zoneId.rules.getOffset(s),
                        endTime = e,
                        endZoneOffset = zoneId.rules.getOffset(e),
                        metadata = Metadata.activelyRecorded(device, "auraring_workout_$startMs"),
                        exerciseType = exType,
                        title = "AuraRing $sportName"
                    )
                )
            )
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
            val nowMs = System.currentTimeMillis()
            val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

            val sleepList = mutableListOf<Record>()
            val stepsList = mutableListOf<Record>()
            val distList = mutableListOf<Record>()
            val totalCalList = mutableListOf<Record>()
            val activeCalList = mutableListOf<Record>()
            val hrList = mutableListOf<Record>()
            val rhrList = mutableListOf<Record>()
            val hrvList = mutableListOf<Record>()
            val spo2List = mutableListOf<Record>()
            val bpList = mutableListOf<Record>()
            val respList = mutableListOf<Record>()
            val bodyTempList = mutableListOf<Record>()
            val skinTempList = mutableListOf<Record>()

            // 1. Sleep sessions with exact stages
            if (HealthPermission.getWritePermission(SleepSessionRecord::class) in granted) {
                for (session in sleeps) {
                    buildSleepRecord(session, zoneId, device)?.let { sleepList.add(it) }
                }
            }

            // 2. Daily activity totals (Steps, Distance, Active & Total Calories)
            val dayKey = dayFmt.format(Date(nowMs))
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

            if (todayActivity.steps > 0 && HealthPermission.getWritePermission(StepsRecord::class) in granted) {
                stepsList.add(
                    StepsRecord(
                        startTime = startInstant,
                        startZoneOffset = startZone,
                        endTime = endInstant,
                        endZoneOffset = endZone,
                        count = todayActivity.steps.toLong(),
                        metadata = Metadata.autoRecorded(device, "auraring_daily_steps_$dayKey", nowMs)
                    )
                )
            }
            if (todayActivity.distanceMeters > 0 && HealthPermission.getWritePermission(DistanceRecord::class) in granted) {
                distList.add(
                    DistanceRecord(
                        startTime = startInstant,
                        startZoneOffset = startZone,
                        endTime = endInstant,
                        endZoneOffset = endZone,
                        distance = Length.meters(todayActivity.distanceMeters.toDouble()),
                        metadata = Metadata.autoRecorded(device, "auraring_daily_dist_$dayKey", nowMs)
                    )
                )
            }
            if (todayActivity.caloriesKcal > 0) {
                if (HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class) in granted) {
                    totalCalList.add(
                        TotalCaloriesBurnedRecord(
                            startTime = startInstant,
                            startZoneOffset = startZone,
                            endTime = endInstant,
                            endZoneOffset = endZone,
                            energy = Energy.kilocalories(todayActivity.caloriesKcal.toDouble()),
                            metadata = Metadata.autoRecorded(device, "auraring_daily_cal_$dayKey", nowMs)
                        )
                    )
                }
                if (HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class) in granted) {
                    activeCalList.add(
                        ActiveCaloriesBurnedRecord(
                            startTime = startInstant,
                            startZoneOffset = startZone,
                            endTime = endInstant,
                            endZoneOffset = endZone,
                            energy = Energy.kilocalories(todayActivity.caloriesKcal.toDouble()),
                            metadata = Metadata.autoRecorded(device, "auraring_daily_acal_$dayKey", nowMs)
                        )
                    )
                }
            }

            // 3. Detailed per-timestamp biometrics
            val hrPerm = HealthPermission.getWritePermission(HeartRateRecord::class) in granted
            val rhrPerm = HealthPermission.getWritePermission(RestingHeartRateRecord::class) in granted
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
            val hrByDay = linkedMapOf<String, MutableList<HealthSample>>()

            for (s in recentSamples) {
                if (s.timestampMs <= 0L) continue
                val t = Instant.ofEpochMilli(s.timestampMs)
                val tEnd = t.plusSeconds(1)
                val z = zoneId.rules.getOffset(t)
                val zEnd = zoneId.rules.getOffset(tEnd)

                if (s.heartRate in 30..220) {
                    val dKey = dayFmt.format(Date(s.timestampMs))
                    hrByDay.getOrPut(dKey) { mutableListOf() }.add(s)
                    if (hrPerm) {
                        hrList.add(
                            HeartRateRecord(
                                startTime = t,
                                startZoneOffset = z,
                                endTime = tEnd,
                                endZoneOffset = zEnd,
                                samples = listOf(HeartRateRecord.Sample(t, s.heartRate.toLong())),
                                metadata = Metadata.autoRecorded(device, "auraring_hr_${s.timestampMs}", 1L)
                            )
                        )
                    }
                }

                if (hrvPerm && s.hrv in 1..200) {
                    hrvList.add(
                        HeartRateVariabilityRmssdRecord(
                            time = t,
                            zoneOffset = z,
                            heartRateVariabilityMillis = s.hrv.toDouble(),
                            metadata = Metadata.autoRecorded(device, "auraring_hrv_${s.timestampMs}", 1L)
                        )
                    )
                }

                if (spo2Perm && s.spo2 in 70..100) {
                    spo2List.add(
                        OxygenSaturationRecord(
                            time = t,
                            zoneOffset = z,
                            percentage = Percentage(s.spo2.toDouble()),
                            metadata = Metadata.autoRecorded(device, "auraring_spo2_${s.timestampMs}", 1L)
                        )
                    )
                }

                if (bpPerm && s.systolicBp in 60..240 && s.diastolicBp in 30..150 && s.systolicBp > s.diastolicBp) {
                    bpList.add(
                        BloodPressureRecord(
                            time = t,
                            zoneOffset = z,
                            metadata = Metadata.autoRecorded(device, "auraring_bp_${s.timestampMs}", 1L),
                            systolic = Pressure.millimetersOfMercury(s.systolicBp.toDouble()),
                            diastolic = Pressure.millimetersOfMercury(s.diastolicBp.toDouble()),
                            bodyPosition = BloodPressureRecord.BODY_POSITION_UNKNOWN,
                            measurementLocation = BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN
                        )
                    )
                }

                if (respPerm && s.respiratoryRate in 5..60) {
                    respList.add(
                        RespiratoryRateRecord(
                            time = t,
                            zoneOffset = z,
                            rate = s.respiratoryRate.toDouble(),
                            metadata = Metadata.autoRecorded(device, "auraring_resp_${s.timestampMs}", 1L)
                        )
                    )
                }

                if (s.temperatureC in 28f..43f) {
                    if (bodyTempPerm) {
                        bodyTempList.add(
                            BodyTemperatureRecord(
                                time = t,
                                zoneOffset = z,
                                metadata = Metadata.autoRecorded(device, "auraring_btemp_${s.timestampMs}", 1L),
                                temperature = Temperature.celsius(s.temperatureC.toDouble()),
                                measurementLocation = BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_FINGER
                            )
                        )
                    }
                    if (skinTempPerm) tempSamplesForSkin.add(s)
                }
            }

            // Daily Resting Heart Rate (lowest 20th percentile of day's valid HR readings)
            if (rhrPerm) {
                for ((dKey, list) in hrByDay) {
                    val sortedHrs = list.map { it.heartRate }.sorted()
                    val rhr = sortedHrs.take((sortedHrs.size / 5).coerceAtLeast(1)).average().roundToInt()
                    if (rhr in 30..180) {
                        val t = Instant.ofEpochMilli(list.last().timestampMs)
                        rhrList.add(
                            RestingHeartRateRecord(
                                time = t,
                                zoneOffset = zoneId.rules.getOffset(t),
                                beatsPerMinute = rhr.toLong(),
                                metadata = Metadata.autoRecorded(device, "auraring_rhr_$dKey", nowMs)
                            )
                        )
                    }
                }
            }

            // Daily Skin Temperature variation when supported
            if (skinTempPerm && tempSamplesForSkin.isNotEmpty()) {
                val byDay = tempSamplesForSkin.groupBy { dayFmt.format(Date(it.timestampMs)) }
                for ((dKey, list) in byDay) {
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
                    skinTempList.add(
                        SkinTemperatureRecord(
                            startTime = sInstant,
                            startZoneOffset = zoneId.rules.getOffset(sInstant),
                            endTime = eInstant,
                            endZoneOffset = zoneId.rules.getOffset(eInstant),
                            metadata = Metadata.autoRecorded(device, "auraring_skintemp_$dKey", nowMs),
                            deltas = deltas,
                            baseline = Temperature.celsius(baselineC),
                            measurementLocation = SkinTemperatureRecord.MEASUREMENT_LOCATION_FINGER
                        )
                    )
                }
            }

            // Insert each record group independently so one unsupported/rejected group never blocks others
            suspend fun insertGroup(name: String, list: List<Record>): Int {
                if (list.isEmpty()) return 0
                var inserted = 0
                for (chunk in list.chunked(200)) {
                    runCatching {
                        client.insertRecords(chunk)
                        inserted += chunk.size
                    }.onFailure { e ->
                        Log.w(tag, "Health Connect insert failed for $name: ${e.message}")
                    }
                }
                return inserted
            }

            val cSleep = insertGroup("Sleep", sleepList)
            val cSteps = insertGroup("Steps", stepsList)
            val cDist = insertGroup("Distance", distList)
            val cTotalCal = insertGroup("TotalCal", totalCalList)
            val cActiveCal = insertGroup("ActiveCal", activeCalList)
            val cHr = insertGroup("HR", hrList)
            val cRhr = insertGroup("RHR", rhrList)
            val cHrv = insertGroup("HRV", hrvList)
            val cSpo2 = insertGroup("SpO2", spo2List)
            val cBp = insertGroup("BP", bpList)
            val cResp = insertGroup("Resp", respList)
            val cBodyTemp = insertGroup("BodyTemp", bodyTempList)
            val cSkinTemp = insertGroup("SkinTemp", skinTempList)

            val totalInserted = cSleep + cSteps + cDist + cTotalCal + cActiveCal + cHr + cRhr + cHrv + cSpo2 + cBp + cResp + cBodyTemp + cSkinTemp
            val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
            val parts = buildList {
                if (cHr > 0) add("HR $cHr")
                if (cRhr > 0) add("RHR $cRhr")
                if (cBp > 0) add("BP $cBp")
                if (cSpo2 > 0) add("SpO2 $cSpo2")
                if (cHrv > 0) add("HRV $cHrv")
                if (cResp > 0) add("Resp $cResp")
                if (cBodyTemp + cSkinTemp > 0) add("Temp ${cBodyTemp + cSkinTemp}")
                if (cSleep > 0) add("Sleep $cSleep")
                if (cSteps > 0) add("Steps")
            }
            val missing = buildList {
                if (sleeps.isEmpty()) add("Sleep")
                if (spo2List.isEmpty()) add("SpO2")
                if (hrvList.isEmpty()) add("HRV")
                if (respList.isEmpty()) add("Resp")
                if (bodyTempList.isEmpty() && skinTempList.isEmpty()) add("Temp")
            }
            val summary = buildString {
                append("Synced $totalInserted at $timeLabel")
                if (parts.isNotEmpty()) append(" (${parts.joinToString(" · ")})")
                if (missing.isNotEmpty()) append("\nNo ring data yet for: ${missing.joinToString(", ")}")
            }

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
