package com.auraring.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.auraring.app.model.HealthSample
import com.auraring.app.model.RingSettings
import com.auraring.app.model.SleepSegment
import com.auraring.app.model.SleepSession
import com.auraring.app.model.SleepStageType

class RingLocalStore(context: Context) : SQLiteOpenHelper(context, "auraring.db", null, 1) {

    private val prefs = context.getSharedPreferences("auraring_prefs", Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE health_samples (
                timestamp_ms INTEGER PRIMARY KEY,
                steps INTEGER,
                heart_rate INTEGER,
                spo2 INTEGER,
                systolic_bp INTEGER,
                diastolic_bp INTEGER,
                respiratory_rate INTEGER,
                hrv INTEGER,
                cvrr INTEGER,
                temperature_c REAL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE sleep_sessions (
                start_ms INTEGER PRIMARY KEY,
                end_ms INTEGER,
                deep_min INTEGER,
                light_min INTEGER,
                deep_count INTEGER,
                light_count INTEGER,
                segments_blob TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun saveLastRing(address: String, name: String) {
        prefs.edit()
            .putString("last_mac", address)
            .putString("last_name", name)
            .apply()
    }

    fun getLastRing(): Pair<String, String>? {
        val mac = prefs.getString("last_mac", null) ?: return null
        val name = prefs.getString("last_name", "Smart Ring") ?: "Smart Ring"
        return mac to name
    }

    fun isDemoMode(): Boolean = prefs.getBoolean("demo_mode", false)

    fun setDemoMode(enabled: Boolean) {
        prefs.edit().putBoolean("demo_mode", enabled).apply()
    }

    fun isMorningNotifEnabled(): Boolean = prefs.getBoolean("morning_notif", true)

    fun setMorningNotifEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("morning_notif", enabled).apply()
    }

    fun getLastNotifiedSleepEndMs(): Long = prefs.getLong("last_sleep_notif_end", 0L)

    fun setLastNotifiedSleepEndMs(endMs: Long) {
        prefs.edit().putLong("last_sleep_notif_end", endMs).apply()
    }

    fun isBatteryNotifEnabled(): Boolean = prefs.getBoolean("battery_notif", true)

    fun setBatteryNotifEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("battery_notif", enabled).apply()
    }

    fun wasLowBatteryNotified(): Boolean = prefs.getBoolean("low_bat_notified", false)

    fun setLowBatteryNotified(v: Boolean) {
        prefs.edit().putBoolean("low_bat_notified", v).apply()
    }

    fun wasFullBatteryNotified(): Boolean = prefs.getBoolean("full_bat_notified", false)

    fun setFullBatteryNotified(v: Boolean) {
        prefs.edit().putBoolean("full_bat_notified", v).apply()
    }

    fun isHealthConnectAutoSync(): Boolean = prefs.getBoolean("hc_auto_sync", true)

    fun setHealthConnectAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean("hc_auto_sync", enabled).apply()
    }

    fun getLastHealthConnectSyncMs(): Long = prefs.getLong("hc_last_sync_ms", 0L)

    fun setLastHealthConnectSyncMs(ts: Long) {
        prefs.edit().putLong("hc_last_sync_ms", ts).apply()
    }

    fun getLastHealthConnectSummary(): String = prefs.getString("hc_last_summary", "Not synced yet") ?: "Not synced yet"

    fun setLastHealthConnectSummary(summary: String) {
        prefs.edit().putString("hc_last_summary", summary).apply()
    }

    fun isBackgroundAutoMeasureEnabled(): Boolean = prefs.getBoolean("bg_auto_measure", true)

    fun setBackgroundAutoMeasureEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("bg_auto_measure", enabled).apply()
    }

    fun saveTodayActivity(activity: com.auraring.app.model.LiveActivity) {
        val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        prefs.edit()
            .putString("act_day", dayKey)
            .putInt("act_steps", activity.steps)
            .putInt("act_cal", activity.caloriesKcal)
            .putInt("act_dist", activity.distanceMeters)
            .apply()
    }

    fun loadTodayActivity(): com.auraring.app.model.LiveActivity {
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        if (prefs.getString("act_day", null) != today) return com.auraring.app.model.LiveActivity()
        return com.auraring.app.model.LiveActivity(
            steps = prefs.getInt("act_steps", 0),
            caloriesKcal = prefs.getInt("act_cal", 0),
            distanceMeters = prefs.getInt("act_dist", 0)
        )
    }

    fun loadSettings(): RingSettings = RingSettings(
        stepGoal = prefs.getInt("step_goal", 8000),
        sleepGoalHours = prefs.getInt("sleep_goal", 8),
        calorieGoal = prefs.getInt("cal_goal", 450),
        autoMonitorIntervalMin = prefs.getInt("monitor_min", 30),
        leftHand = prefs.getBoolean("left_hand", true),
        metricUnits = prefs.getBoolean("metric_units", true),
        celsiusTemp = prefs.getBoolean("celsius_temp", true),
        dndEnabled = prefs.getBoolean("dnd_enabled", false),
        dndStartHour = prefs.getInt("dnd_start", 23),
        dndEndHour = prefs.getInt("dnd_end", 7),
        age = prefs.getInt("age", 28),
        heightCm = prefs.getInt("height_cm", 175),
        weightKg = prefs.getInt("weight_kg", 70),
        isMale = prefs.getBoolean("is_male", true)
    )

    fun saveSettings(s: RingSettings) {
        prefs.edit()
            .putInt("step_goal", s.stepGoal)
            .putInt("sleep_goal", s.sleepGoalHours)
            .putInt("cal_goal", s.calorieGoal)
            .putInt("monitor_min", s.autoMonitorIntervalMin)
            .putBoolean("left_hand", s.leftHand)
            .putBoolean("metric_units", s.metricUnits)
            .putBoolean("celsius_temp", s.celsiusTemp)
            .putBoolean("dnd_enabled", s.dndEnabled)
            .putInt("dnd_start", s.dndStartHour)
            .putInt("dnd_end", s.dndEndHour)
            .putInt("age", s.age)
            .putInt("height_cm", s.heightCm)
            .putInt("weight_kg", s.weightKg)
            .putBoolean("is_male", s.isMale)
            .apply()
    }

    fun upsertSamples(samples: List<HealthSample>) {
        if (samples.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (s in samples) {
                var merged = s
                db.rawQuery(
                    "SELECT steps, heart_rate, spo2, systolic_bp, diastolic_bp, respiratory_rate, hrv, cvrr, temperature_c FROM health_samples WHERE timestamp_ms = ?",
                    arrayOf(s.timestampMs.toString())
                ).use { c ->
                    if (c.moveToFirst()) {
                        merged = HealthSample(
                            timestampMs = s.timestampMs,
                            steps = maxOf(s.steps, c.getInt(0)),
                            heartRate = if (s.heartRate > 0) s.heartRate else c.getInt(1),
                            spo2 = if (s.spo2 > 0) s.spo2 else c.getInt(2),
                            systolicBp = if (s.systolicBp > 0) s.systolicBp else c.getInt(3),
                            diastolicBp = if (s.diastolicBp > 0) s.diastolicBp else c.getInt(4),
                            respiratoryRate = if (s.respiratoryRate > 0) s.respiratoryRate else c.getInt(5),
                            hrv = if (s.hrv > 0) s.hrv else c.getInt(6),
                            cvrr = if (s.cvrr > 0) s.cvrr else c.getInt(7),
                            temperatureC = if (s.temperatureC > 0f) s.temperatureC else c.getFloat(8)
                        )
                    }
                }
                val cv = ContentValues().apply {
                    put("timestamp_ms", merged.timestampMs)
                    put("steps", merged.steps)
                    put("heart_rate", merged.heartRate)
                    put("spo2", merged.spo2)
                    put("systolic_bp", merged.systolicBp)
                    put("diastolic_bp", merged.diastolicBp)
                    put("respiratory_rate", merged.respiratoryRate)
                    put("hrv", merged.hrv)
                    put("cvrr", merged.cvrr)
                    put("temperature_c", merged.temperatureC)
                }
                db.insertWithOnConflict("health_samples", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadRecentSamples(limit: Int = 2000): List<HealthSample> {
        val list = mutableListOf<HealthSample>()
        readableDatabase.rawQuery(
            "SELECT * FROM health_samples ORDER BY timestamp_ms DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    HealthSample(
                        timestampMs = c.getLong(0),
                        steps = c.getInt(1),
                        heartRate = c.getInt(2),
                        spo2 = c.getInt(3),
                        systolicBp = c.getInt(4),
                        diastolicBp = c.getInt(5),
                        respiratoryRate = c.getInt(6),
                        hrv = c.getInt(7),
                        cvrr = c.getInt(8),
                        temperatureC = c.getFloat(9)
                    )
                )
            }
        }
        return list.reversed()
    }

    fun upsertSleepSessions(sessions: List<SleepSession>) {
        if (sessions.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (s in sessions) {
                val blob = s.segments.joinToString(";") {
                    "${it.type.name},${it.startTimeMs},${it.durationSec}"
                }
                val cv = ContentValues().apply {
                    put("start_ms", s.startTimeMs)
                    put("end_ms", s.endTimeMs)
                    put("deep_min", s.deepMinutes)
                    put("light_min", s.lightMinutes)
                    put("deep_count", s.deepCount)
                    put("light_count", s.lightCount)
                    put("segments_blob", blob)
                }
                db.insertWithOnConflict("sleep_sessions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadSleepSessions(limit: Int = 60): List<SleepSession> {
        val list = mutableListOf<SleepSession>()
        readableDatabase.rawQuery(
            "SELECT * FROM sleep_sessions ORDER BY start_ms DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val blob = c.getString(6) ?: ""
                val segments = if (blob.isBlank()) emptyList() else blob.split(";").mapNotNull { part ->
                    val cols = part.split(",")
                    if (cols.size == 3) {
                        SleepSegment(
                            type = runCatching { SleepStageType.valueOf(cols[0]) }.getOrDefault(SleepStageType.LIGHT),
                            startTimeMs = cols[1].toLongOrNull() ?: 0L,
                            durationSec = cols[2].toIntOrNull() ?: 0
                        )
                    } else null
                }
                list.add(
                    SleepSession(
                        startTimeMs = c.getLong(0),
                        endTimeMs = c.getLong(1),
                        deepMinutes = c.getInt(2),
                        lightMinutes = c.getInt(3),
                        deepCount = c.getInt(4),
                        lightCount = c.getInt(5),
                        segments = segments
                    )
                )
            }
        }
        return mergeConsecutiveSleepSessions(list)
    }

    private fun mergeConsecutiveSleepSessions(
        sessions: List<SleepSession>,
        maxGapMs: Long = 3L * 3_600_000L
    ): List<SleepSession> {
        if (sessions.size <= 1) return sessions.sortedByDescending { it.startTimeMs }
        val sorted = sessions.sortedBy { it.startTimeMs }
        val merged = mutableListOf<SleepSession>()
        for (cur in sorted) {
            if (merged.isEmpty()) {
                merged.add(cur)
                continue
            }
            val prev = merged.last()
            if (cur.startTimeMs <= prev.endTimeMs + maxGapMs) {
                val combinedStart = minOf(prev.startTimeMs, cur.startTimeMs)
                val combinedEnd = maxOf(prev.endTimeMs, cur.endTimeMs)

                val combinedSegments = if (prev.segments.isNotEmpty() || cur.segments.isNotEmpty()) {
                    val allSegs = ArrayList<SleepSegment>(prev.segments.size + cur.segments.size + 1)
                    allSegs.addAll(prev.segments)
                    val gapMs = cur.startTimeMs - prev.endTimeMs
                    if (gapMs >= 60_000L) {
                        val hasAwakeGap = prev.segments.any {
                            it.type == SleepStageType.AWAKE && it.startTimeMs >= prev.endTimeMs - 60_000L
                        } || cur.segments.any {
                            it.type == SleepStageType.AWAKE && it.startTimeMs <= cur.startTimeMs + 60_000L
                        }
                        if (!hasAwakeGap) {
                            allSegs.add(
                                SleepSegment(
                                    type = SleepStageType.AWAKE,
                                    startTimeMs = prev.endTimeMs,
                                    durationSec = (gapMs / 1000L).toInt()
                                )
                            )
                        }
                    }
                    allSegs.addAll(cur.segments)
                    allSegs.sortedBy { it.startTimeMs }
                        .groupBy { it.startTimeMs }
                        .map { (_, group) -> group.maxBy { it.durationSec } }
                } else {
                    emptyList()
                }

                val deepMin: Int
                val lightMin: Int
                val deepCnt: Int
                val lightCnt: Int
                if (prev.segments.isNotEmpty() && cur.segments.isNotEmpty()) {
                    val deepSegs = combinedSegments.filter { it.type == SleepStageType.DEEP }
                    val lightSegs = combinedSegments.filter { it.type == SleepStageType.LIGHT }
                    deepMin = (deepSegs.sumOf { it.durationSec } / 60).takeIf { it > 0 }
                        ?: (prev.deepMinutes + cur.deepMinutes)
                    lightMin = (lightSegs.sumOf { it.durationSec } / 60).takeIf { it > 0 }
                        ?: (prev.lightMinutes + cur.lightMinutes)
                    deepCnt = deepSegs.size
                    lightCnt = lightSegs.size
                } else if (cur.startTimeMs >= prev.endTimeMs) {
                    deepMin = prev.deepMinutes + cur.deepMinutes
                    lightMin = prev.lightMinutes + cur.lightMinutes
                    deepCnt = prev.deepCount + cur.deepCount
                    lightCnt = prev.lightCount + cur.lightCount
                } else {
                    deepMin = maxOf(prev.deepMinutes, cur.deepMinutes)
                    lightMin = maxOf(prev.lightMinutes, cur.lightMinutes)
                    deepCnt = maxOf(prev.deepCount, cur.deepCount)
                    lightCnt = maxOf(prev.lightCount, cur.lightCount)
                }

                merged[merged.lastIndex] = SleepSession(
                    startTimeMs = combinedStart,
                    endTimeMs = combinedEnd,
                    deepMinutes = deepMin,
                    lightMinutes = lightMin,
                    deepCount = deepCnt,
                    lightCount = lightCnt,
                    segments = combinedSegments
                )
            } else {
                merged.add(cur)
            }
        }
        return merged.sortedByDescending { it.startTimeMs }
    }

    fun exportCsv(): String {
        val sb = StringBuilder("timestamp_ms,steps,heart_rate,spo2,sbp,dbp,resp_rate,hrv,temp_c\n")
        for (s in loadRecentSamples(1000)) {
            sb.append("${s.timestampMs},${s.steps},${s.heartRate},${s.spo2},${s.systolicBp},${s.diastolicBp},${s.respiratoryRate},${s.hrv},${s.temperatureC}\n")
        }
        return sb.toString()
    }

    fun exportJsonBackup(): String {
        val root = org.json.JSONObject()
        root.put("version", 1)
        root.put("exported_at_ms", System.currentTimeMillis())

        val s = loadSettings()
        val settingsObj = org.json.JSONObject().apply {
            put("stepGoal", s.stepGoal)
            put("sleepGoalHours", s.sleepGoalHours)
            put("calorieGoal", s.calorieGoal)
            put("autoMonitorIntervalMin", s.autoMonitorIntervalMin)
            put("leftHand", s.leftHand)
            put("metricUnits", s.metricUnits)
            put("celsiusTemp", s.celsiusTemp)
            put("dndEnabled", s.dndEnabled)
            put("dndStartHour", s.dndStartHour)
            put("dndEndHour", s.dndEndHour)
            put("age", s.age)
            put("heightCm", s.heightCm)
            put("weightKg", s.weightKg)
            put("isMale", s.isMale)
        }
        root.put("settings", settingsObj)

        val samplesArr = org.json.JSONArray()
        for (item in loadRecentSamples(5000)) {
            samplesArr.put(
                org.json.JSONObject().apply {
                    put("ts", item.timestampMs)
                    put("steps", item.steps)
                    put("hr", item.heartRate)
                    put("spo2", item.spo2)
                    put("sbp", item.systolicBp)
                    put("dbp", item.diastolicBp)
                    put("resp", item.respiratoryRate)
                    put("hrv", item.hrv)
                    put("cvrr", item.cvrr)
                    put("tempC", item.temperatureC.toDouble())
                }
            )
        }
        root.put("samples", samplesArr)

        val sleepArr = org.json.JSONArray()
        for (sl in loadSleepSessions(90)) {
            sleepArr.put(
                org.json.JSONObject().apply {
                    put("start", sl.startTimeMs)
                    put("end", sl.endTimeMs)
                    put("deepMin", sl.deepMinutes)
                    put("lightMin", sl.lightMinutes)
                    put("deepCount", sl.deepCount)
                    put("lightCount", sl.lightCount)
                }
            )
        }
        root.put("sleep", sleepArr)
        return root.toString(2)
    }

    fun importJsonBackup(json: String): Boolean = runCatching {
        val root = org.json.JSONObject(json)
        root.optJSONObject("settings")?.let { o ->
            saveSettings(
                RingSettings(
                    stepGoal = o.optInt("stepGoal", 8000),
                    sleepGoalHours = o.optInt("sleepGoalHours", 8),
                    calorieGoal = o.optInt("calorieGoal", 450),
                    autoMonitorIntervalMin = o.optInt("autoMonitorIntervalMin", 30),
                    leftHand = o.optBoolean("leftHand", true),
                    metricUnits = o.optBoolean("metricUnits", true),
                    celsiusTemp = o.optBoolean("celsiusTemp", true),
                    dndEnabled = o.optBoolean("dndEnabled", false),
                    dndStartHour = o.optInt("dndStartHour", 23),
                    dndEndHour = o.optInt("dndEndHour", 7),
                    age = o.optInt("age", 28),
                    heightCm = o.optInt("heightCm", 175),
                    weightKg = o.optInt("weightKg", 70),
                    isMale = o.optBoolean("isMale", true)
                )
            )
        }
        root.optJSONArray("samples")?.let { arr ->
            val list = ArrayList<HealthSample>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    HealthSample(
                        timestampMs = o.getLong("ts"),
                        steps = o.optInt("steps"),
                        heartRate = o.optInt("hr"),
                        spo2 = o.optInt("spo2"),
                        systolicBp = o.optInt("sbp"),
                        diastolicBp = o.optInt("dbp"),
                        respiratoryRate = o.optInt("resp"),
                        hrv = o.optInt("hrv"),
                        cvrr = o.optInt("cvrr"),
                        temperatureC = o.optDouble("tempC", 0.0).toFloat()
                    )
                )
            }
            upsertSamples(list)
        }
        root.optJSONArray("sleep")?.let { arr ->
            val list = ArrayList<SleepSession>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    SleepSession(
                        startTimeMs = o.getLong("start"),
                        endTimeMs = o.getLong("end"),
                        deepMinutes = o.optInt("deepMin"),
                        lightMinutes = o.optInt("lightMin"),
                        deepCount = o.optInt("deepCount"),
                        lightCount = o.optInt("lightCount"),
                        segments = emptyList()
                    )
                )
            }
            upsertSleepSessions(list)
        }
        true
    }.getOrDefault(false)

    fun getSkippedUpdateVersion(): String? = prefs.getString("skipped_update_version", null)
    fun setSkippedUpdateVersion(version: String?) {
        prefs.edit().apply {
            if (version == null) remove("skipped_update_version") else putString("skipped_update_version", version)
        }.apply()
    }

    fun isAutoUpdateCheckEnabled(): Boolean = prefs.getBoolean("auto_update_check", true)
    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_update_check", enabled).apply()
    }

    fun clearAllHealthData() {
        writableDatabase.apply {
            delete("health_samples", null, null)
            delete("sleep_sessions", null, null)
        }
    }
}
