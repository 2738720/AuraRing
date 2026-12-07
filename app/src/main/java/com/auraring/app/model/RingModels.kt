package com.auraring.app.model

enum class ConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    DISCOVERING_SERVICES,
    READY
}

data class ScannedRing(
    val name: String,
    val address: String,
    val rssi: Int,
    val isYcCompatible: Boolean
)

data class RingDeviceInfo(
    val deviceId: Int = 0,
    val firmwareVersion: String = "--",
    val batteryPercent: Int = 0,
    val batteryState: Int = 0 // 0=normal, 1=charging, 2=full
)

data class LiveActivity(
    val steps: Int = 0,
    val caloriesKcal: Int = 0,
    val distanceMeters: Int = 0
)

data class HealthSample(
    val timestampMs: Long,
    val steps: Int = 0,
    val heartRate: Int = 0,
    val spo2: Int = 0,
    val systolicBp: Int = 0,
    val diastolicBp: Int = 0,
    val respiratoryRate: Int = 0,
    val hrv: Int = 0,
    val cvrr: Int = 0,
    val temperatureC: Float = 0f
)

data class SleepSegment(
    val type: SleepStageType,
    val startTimeMs: Long,
    val durationSec: Int
)

enum class SleepStageType {
    DEEP, LIGHT, REM, AWAKE
}

data class SleepSession(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val deepMinutes: Int,
    val lightMinutes: Int,
    val deepCount: Int,
    val lightCount: Int,
    val segments: List<SleepSegment>
) {
    val totalMinutes: Int get() = ((endTimeMs - startTimeMs) / 60_000L).toInt().coerceAtLeast(deepMinutes + lightMinutes)
    val efficiencyPercent: Int
        get() {
            val total = totalMinutes
            if (total <= 0) return 0
            return (((deepMinutes + lightMinutes).toFloat() / total) * 100f).toInt().coerceIn(0, 100)
        }
    val sleepScore: Int
        get() {
            val durationScore = ((totalMinutes / 480f) * 50f).coerceIn(0f, 50f)
            val deepRatio = if (totalMinutes > 0) deepMinutes.toFloat() / totalMinutes else 0f
            val deepScore = ((deepRatio / 0.25f) * 30f).coerceIn(0f, 30f)
            val effScore = (efficiencyPercent / 100f) * 20f
            return (durationScore + deepScore + effScore).toInt().coerceIn(0, 100)
        }
}

data class RingSettings(
    val stepGoal: Int = 8000,
    val sleepGoalHours: Int = 8,
    val calorieGoal: Int = 450,
    val autoMonitorIntervalMin: Int = 30,
    val leftHand: Boolean = true,
    val metricUnits: Boolean = true,
    val celsiusTemp: Boolean = true,
    val dndEnabled: Boolean = false,
    val dndStartHour: Int = 23,
    val dndEndHour: Int = 7,
    val age: Int = 28,
    val heightCm: Int = 175,
    val weightKg: Int = 70,
    val isMale: Boolean = true
)

data class ReadinessSummary(
    val score: Int,
    val label: String,
    val restingHr: Int,
    val avgHrv: Int,
    val avgSpo2: Int,
    val avgTempC: Float,
    val vo2Max: Float = 0f,
    val mapMmHg: Int = 0,
    val pulsePressure: Int = 0,
    val stressScore: Int = 0,
    val stressLabel: String = "--",
    val sleepDebtMinutes: Int = 0,
    val tempDeltaC: Float = 0f,
    val respRate: Int = 0,
    val insights: List<String>
)
