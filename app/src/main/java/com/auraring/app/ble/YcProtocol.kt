package com.auraring.app.ble

import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.RingDeviceInfo
import com.auraring.app.model.SleepSegment
import com.auraring.app.model.SleepSession
import com.auraring.app.model.SleepStageType
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

/**
 * Clean-room Kotlin implementation of the YC / SmartHealth BLE protocol
 * (Service UUID be940000-7333-be46-b7ae-689e71722bd5).
 */
object YcProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("be940000-7333-be46-b7ae-689e71722bd5")
    val WRITE_CHAR_UUID: UUID = UUID.fromString("be940001-7333-be46-b7ae-689e71722bd5")
    val NOTIFY_CHAR_UUID: UUID = UUID.fromString("be940003-7333-be46-b7ae-689e71722bd5")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val SEC_FROM_2000 = 946684800L

    // Command IDs (Group << 8 | Key)
    const val CMD_SET_TIME = 0x0100           // 256
    const val CMD_SET_GOAL = 0x0102           // 258
    const val CMD_SET_USER_INFO = 0x0103      // 259
    const val CMD_SET_UNIT = 0x0104           // 260
    const val CMD_SET_HAND_WEAR = 0x0108      // 264
    const val CMD_SET_HEART_MONITOR = 0x010C  // 268
    const val CMD_SET_NOT_DISTURB = 0x010F    // 271

    const val CMD_GET_DEVICE_INFO = 0x0200    // 512
    const val CMD_GET_CUR_HR = 0x0205         // 517
    const val CMD_GET_CUR_BP = 0x0206         // 518
    const val CMD_GET_NOW_STEP = 0x020C       // 524
    const val CMD_GET_HISTORY_OUTLINE = 0x020D // 525
    const val CMD_GET_REAL_TEMP = 0x020E      // 526

    const val CMD_APP_FIND_DEVICE = 0x0300    // 768
    const val CMD_APP_HEART_SWITCH = 0x0301   // 769
    const val CMD_APP_BLOOD_SWITCH = 0x0302   // 770
    const val CMD_APP_CONTROL_REAL = 0x0309   // 777
    const val CMD_APP_RUN_MODE = 0x030C       // 780
    const val CMD_APP_PPG_HZ = 0x030F         // 783
    const val CMD_APP_SPO2_SWITCH = 0x0310    // 784
    const val CMD_APP_REAL_TEMP = 0x0318      // 792

    const val CMD_HEALTH_SPORT = 0x0502       // 1282
    const val CMD_HEALTH_SLEEP = 0x0504       // 1284
    const val CMD_HEALTH_HEART = 0x0506       // 1286
    const val CMD_HEALTH_BLOOD = 0x0508       // 1288
    const val CMD_HEALTH_ALL = 0x0509         // 1289
    const val CMD_HEALTH_BLOCK = 0x0580       // 1408

    const val CMD_REAL_SPORT = 0x0600         // 1536
    const val CMD_REAL_HEART = 0x0601         // 1537
    const val CMD_REAL_SPO2 = 0x0602          // 1538
    const val CMD_REAL_BLOOD = 0x0603         // 1539

    fun crc16(data: ByteArray, length: Int = data.size): Int {
        var crc = 0xFFFF
        for (i in 0 until length) {
            crc = ((crc shl 8) and 0xFF00) or ((crc ushr 8) and 0xFF)
            crc = crc xor (data[i].toInt() and 0xFF)
            crc = crc xor ((crc and 0xFF) ushr 4)
            crc = crc xor ((crc shl 12) and 0xFFFF)
            crc = crc xor (((crc and 0xFF) shl 5) and 0xFFFF)
        }
        return crc and 0xFFFF
    }

    fun buildPacket(cmdId: Int, payload: ByteArray = byteArrayOf()): ByteArray {
        val totalLen = payload.size + 6
        val packet = ByteArray(totalLen)
        packet[0] = ((cmdId ushr 8) and 0xFF).toByte()
        packet[1] = (cmdId and 0xFF).toByte()
        packet[2] = (totalLen and 0xFF).toByte()
        packet[3] = ((totalLen ushr 8) and 0xFF).toByte()
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, packet, 4, payload.size)
        }
        val crc = crc16(packet, totalLen - 2)
        packet[totalLen - 2] = (crc and 0xFF).toByte()
        packet[totalLen - 1] = ((crc ushr 8) and 0xFF).toByte()
        return packet
    }

    fun makeTimePayload(): ByteArray {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val protoDow = if (dow == Calendar.SUNDAY) 6 else dow - 2
        return byteArrayOf(
            (year and 0xFF).toByte(),
            ((year ushr 8) and 0xFF).toByte(),
            month.toByte(),
            day.toByte(),
            cal.get(Calendar.HOUR_OF_DAY).toByte(),
            cal.get(Calendar.MINUTE).toByte(),
            cal.get(Calendar.SECOND).toByte(),
            protoDow.toByte()
        )
    }

    fun makeDeviceInfoPacket(): ByteArray = buildPacket(CMD_GET_DEVICE_INFO, byteArrayOf(0x47, 0x43)) // "GC"
    fun makeNowStepPacket(): ByteArray = buildPacket(CMD_GET_NOW_STEP)
    fun makeCurrentHrPacket(): ByteArray = buildPacket(CMD_GET_CUR_HR, byteArrayOf(0x48, 0x52)) // "HR"
    fun makeCurrentBpPacket(): ByteArray = buildPacket(CMD_GET_CUR_BP, byteArrayOf(0x42, 0x50)) // "BP"
    fun makeCurrentTempPacket(): ByteArray = buildPacket(CMD_GET_REAL_TEMP)

    fun makeHistoryAllPacket(): ByteArray = buildPacket(CMD_HEALTH_ALL, byteArrayOf(1))
    fun makeHistorySleepPacket(): ByteArray = buildPacket(CMD_HEALTH_SLEEP, byteArrayOf(1))
    fun makeHistoryHeartPacket(): ByteArray = buildPacket(CMD_HEALTH_HEART, byteArrayOf(1))
    fun makeHistorySportPacket(): ByteArray = buildPacket(CMD_HEALTH_SPORT, byteArrayOf(1))
    fun makeHistoryBloodPacket(): ByteArray = buildPacket(CMD_HEALTH_BLOOD, byteArrayOf(1))
    fun makeHistoryBlockAckPacket(code: Int = 1): ByteArray = buildPacket(CMD_HEALTH_BLOCK, byteArrayOf(code.toByte()))
    fun makeFindDevicePacket(on: Boolean = true): ByteArray = buildPacket(CMD_APP_FIND_DEVICE, byteArrayOf(if (on) 1 else 0, 5, 1))
    fun makeHeartMonitorPacket(enable: Boolean, intervalMin: Int): ByteArray =
        buildPacket(CMD_SET_HEART_MONITOR, byteArrayOf(if (enable) 1 else 0, intervalMin.toByte()))
    fun makeGoalPacket(steps: Int, sleepHours: Int, calories: Int): ByteArray =
        buildPacket(
            CMD_SET_GOAL,
            byteArrayOf(
                0,
                (steps and 0xFF).toByte(),
                ((steps ushr 8) and 0xFF).toByte(),
                ((steps ushr 16) and 0xFF).toByte(),
                ((steps ushr 24) and 0xFF).toByte(),
                sleepHours.toByte(),
                calories.coerceIn(0, 255).toByte()
            )
        )

    fun makeUserInfoPacket(heightCm: Int, weightKg: Int, isMale: Boolean, age: Int): ByteArray =
        buildPacket(
            CMD_SET_USER_INFO,
            byteArrayOf(heightCm.toByte(), weightKg.toByte(), if (isMale) 0 else 1, age.toByte())
        )

    fun makeUnitPacket(metric: Boolean, celsius: Boolean, time24h: Boolean = true): ByteArray =
        buildPacket(
            CMD_SET_UNIT,
            byteArrayOf(
                if (metric) 0 else 1,
                if (celsius) 0 else 1,
                if (time24h) 0 else 1,
                0
            )
        )

    fun makeHandWearPacket(leftHand: Boolean): ByteArray =
        buildPacket(CMD_SET_HAND_WEAR, byteArrayOf(if (leftHand) 0 else 1))

    fun makeNotDisturbPacket(enabled: Boolean, startH: Int, endH: Int): ByteArray =
        buildPacket(
            CMD_SET_NOT_DISTURB,
            byteArrayOf(if (enabled) 1 else 0, startH.toByte(), 0, endH.toByte(), 0)
        )

    fun makeStartHeartPackets(): List<ByteArray> = listOf(
        buildPacket(CMD_APP_PPG_HZ, byteArrayOf(3, 1)),
        buildPacket(CMD_APP_HEART_SWITCH, byteArrayOf(2)),
        buildPacket(CMD_APP_CONTROL_REAL, byteArrayOf(1, 1, 1))
    )

    fun makeStopHeartPackets(): List<ByteArray> = listOf(
        buildPacket(CMD_APP_HEART_SWITCH, byteArrayOf(0)),
        buildPacket(CMD_APP_PPG_HZ, byteArrayOf(0, 0)),
        buildPacket(CMD_APP_CONTROL_REAL, byteArrayOf(0, 1, 1))
    )

    fun makeStartBpPackets(): List<ByteArray> = listOf(
        buildPacket(CMD_APP_BLOOD_SWITCH, byteArrayOf(2)),
        buildPacket(CMD_APP_CONTROL_REAL, byteArrayOf(1, 3, 1))
    )

    fun makeStopBpPackets(): List<ByteArray> = listOf(
        buildPacket(CMD_APP_BLOOD_SWITCH, byteArrayOf(0))
    )

    fun makeStartTempPacket(): ByteArray = buildPacket(CMD_APP_REAL_TEMP, byteArrayOf(2))
    fun makeStopTempPacket(): ByteArray = buildPacket(CMD_APP_REAL_TEMP, byteArrayOf(0))

    fun makeRealTimeMeasurePacket(start: Boolean, type: Int = 1): ByteArray =
        buildPacket(CMD_APP_CONTROL_REAL, byteArrayOf(if (start) 1 else 0, type.toByte(), 1))

    fun makeSportModePacket(start: Boolean, sportType: Int = 1): ByteArray =
        buildPacket(CMD_APP_RUN_MODE, byteArrayOf(if (start) 1 else 0, sportType.toByte()))

    fun parseDeviceInfo(payload: ByteArray): RingDeviceInfo? {
        if (payload.size < 6) return null
        val deviceId = (payload[0].toInt() and 0xFF) + ((payload[1].toInt() and 0xFF) shl 8)
        val minor = payload[2].toInt() and 0xFF
        val major = payload[3].toInt() and 0xFF
        val batState = payload[4].toInt() and 0xFF
        val batVal = (payload[5].toInt() and 0xFF).coerceIn(0, 100)
        return RingDeviceInfo(
            deviceId = deviceId,
            firmwareVersion = "$major.$minor",
            batteryPercent = batVal,
            batteryState = batState
        )
    }

    fun parseNowStep(payload: ByteArray): LiveActivity? {
        if (payload.size < 7) return null
        val steps = (payload[0].toInt() and 0xFF) +
            ((payload[1].toInt() and 0xFF) shl 8) +
            ((payload[2].toInt() and 0xFF) shl 16)
        val calories = (payload[3].toInt() and 0xFF) + ((payload[4].toInt() and 0xFF) shl 8)
        val distance = (payload[5].toInt() and 0xFF) + ((payload[6].toInt() and 0xFF) shl 8)
        return LiveActivity(steps = steps, caloriesKcal = calories, distanceMeters = distance)
    }

    fun parseHistoryAll(raw: ByteArray): List<HealthSample> {
        val tzOffset = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
        val list = mutableListOf<HealthSample>()
        var i = 0
        while (i + 19 < raw.size) {
            val sec = u32le(raw, i)
            val tsMs = ((sec + SEC_FROM_2000) * 1000L) - tzOffset
            val steps = u16le(raw, i + 4)
            val hr = raw[i + 6].toInt() and 0xFF
            val dbp = raw[i + 7].toInt() and 0xFF
            val sbp = raw[i + 8].toInt() and 0xFF
            val spo2 = raw[i + 9].toInt() and 0xFF
            val resp = raw[i + 10].toInt() and 0xFF
            val hrv = raw[i + 11].toInt() and 0xFF
            val cvrr = raw[i + 12].toInt() and 0xFF
            val tempInt = raw[i + 13].toInt() and 0xFF
            val tempFrac = raw[i + 14].toInt() and 0xFF
            val tempC = if (tempInt in 25..45 && tempFrac in 0..9) tempInt + (tempFrac / 10f) else 0f
            list.add(
                HealthSample(
                    timestampMs = tsMs,
                    steps = steps,
                    heartRate = hr,
                    spo2 = spo2,
                    systolicBp = sbp,
                    diastolicBp = dbp,
                    respiratoryRate = resp,
                    hrv = hrv,
                    cvrr = cvrr,
                    temperatureC = tempC
                )
            )
            i += 20
        }
        return list
    }

    fun parseHistoryBlood(raw: ByteArray): List<HealthSample> {
        val tzOffset = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
        val list = mutableListOf<HealthSample>()
        var i = 0
        while (i + 7 < raw.size) {
            val sec = u32le(raw, i)
            val tsMs = ((sec + SEC_FROM_2000) * 1000L) - tzOffset
            val dbp = raw[i + 5].toInt() and 0xFF
            val sbp = raw[i + 6].toInt() and 0xFF
            if (sbp in 60..240 && dbp in 30..150) {
                list.add(HealthSample(timestampMs = tsMs, systolicBp = sbp, diastolicBp = dbp))
            }
            i += 8
        }
        return list
    }

    fun parseHistoryHeart(raw: ByteArray): List<HealthSample> {
        val tzOffset = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
        val list = mutableListOf<HealthSample>()
        var i = 0
        while (i + 5 < raw.size) {
            val sec = u32le(raw, i)
            val tsMs = ((sec + SEC_FROM_2000) * 1000L) - tzOffset
            val hr = raw[i + 5].toInt() and 0xFF
            if (hr in 30..220) {
                list.add(HealthSample(timestampMs = tsMs, heartRate = hr))
            }
            i += 6
        }
        return list
    }

    fun parseHistorySleep(raw: ByteArray): List<SleepSession> {
        val tzOffset = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
        val sessions = mutableListOf<SleepSession>()
        var i = 0
        while (i + 19 < raw.size) {
            // Seek to 0xAF 0xFA sleep block marker if present
            if ((raw[i].toInt() and 0xFF) != 0xAF || (raw[i + 1].toInt() and 0xFF) != 0xFA) {
                var found = false
                for (j in i until raw.size - 19) {
                    if ((raw[j].toInt() and 0xFF) == 0xAF && (raw[j + 1].toInt() and 0xFF) == 0xFA) {
                        i = j
                        found = true
                        break
                    }
                }
                if (!found && i > 0) break
            }
            val blockLen = u16le(raw, i + 2)
            if (blockLen < 20 || i + blockLen > raw.size) break
            val startSec = u32le(raw, i + 4)
            val endSec = u32le(raw, i + 8)
            val deepCount = u16le(raw, i + 12)
            val lightCount = u16le(raw, i + 14)
            val deepTotal = u16le(raw, i + 16)
            val lightTotal = u16le(raw, i + 18)

            val segments = mutableListOf<SleepSegment>()
            var segIdx = i + 20
            val blockEnd = i + blockLen
            while (segIdx + 7 < blockEnd) {
                val typeCode = raw[segIdx].toInt() and 0xFF
                val segSec = u32le(raw, segIdx + 1)
                val segLen = (raw[segIdx + 5].toInt() and 0xFF) +
                    ((raw[segIdx + 6].toInt() and 0xFF) shl 8) +
                    ((raw[segIdx + 7].toInt() and 0xFF) shl 16)
                val stage = when (typeCode) {
                    0xF1 -> SleepStageType.DEEP
                    0xF2 -> SleepStageType.LIGHT
                    0xF3 -> SleepStageType.REM
                    else -> SleepStageType.AWAKE
                }
                segments.add(
                    SleepSegment(
                        type = stage,
                        startTimeMs = ((segSec + SEC_FROM_2000) * 1000L) - tzOffset,
                        durationSec = segLen
                    )
                )
                segIdx += 8
            }

            sessions.add(
                SleepSession(
                    startTimeMs = ((startSec + SEC_FROM_2000) * 1000L) - tzOffset,
                    endTimeMs = ((endSec + SEC_FROM_2000) * 1000L) - tzOffset,
                    deepMinutes = deepTotal,
                    lightMinutes = lightTotal,
                    deepCount = deepCount,
                    lightCount = lightCount,
                    segments = segments
                )
            )
            i += blockLen
        }
        return sessions
    }

    private fun u16le(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or ((b[offset + 1].toInt() and 0xFF) shl 8)

    private fun u32le(b: ByteArray, offset: Int): Long =
        (b[offset].toLong() and 0xFF) or
            ((b[offset + 1].toLong() and 0xFF) shl 8) or
            ((b[offset + 2].toLong() and 0xFF) shl 16) or
            ((b[offset + 3].toLong() and 0xFF) shl 24)
}
