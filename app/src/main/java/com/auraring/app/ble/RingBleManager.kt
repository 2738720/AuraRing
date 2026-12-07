package com.auraring.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.auraring.app.model.ConnectionState
import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.RingDeviceInfo
import com.auraring.app.model.ScannedRing
import com.auraring.app.model.SleepSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentLinkedQueue

@SuppressLint("MissingPermission")
class RingBleManager(private val context: Context) {

    private val tag = "AuraRingBLE"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var enablingWriteCharCccd = false

    private val sendQueue = ConcurrentLinkedQueue<ByteArray>()
    private var isSending = false
    private var scanJob: Job? = null
    private var batteryPollJob: Job? = null

    private var activeHistoryType = 0
    private val historyBuffer = ByteArrayOutputStream()

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _connectedAddress = MutableStateFlow<String?>(null)
    val connectedAddress: StateFlow<String?> = _connectedAddress.asStateFlow()

    private val _connectedName = MutableStateFlow<String?>(null)
    val connectedName: StateFlow<String?> = _connectedName.asStateFlow()

    private val _scannedRings = MutableStateFlow<List<ScannedRing>>(emptyList())
    val scannedRings: StateFlow<List<ScannedRing>> = _scannedRings.asStateFlow()

    private val _deviceInfo = MutableStateFlow(RingDeviceInfo())
    val deviceInfo: StateFlow<RingDeviceInfo> = _deviceInfo.asStateFlow()

    private val _liveActivity = MutableStateFlow(LiveActivity())
    val liveActivity: StateFlow<LiveActivity> = _liveActivity.asStateFlow()

    private val _liveHeartRate = MutableStateFlow(0)
    val liveHeartRate: StateFlow<Int> = _liveHeartRate.asStateFlow()

    private val _liveSpo2 = MutableStateFlow(0)
    val liveSpo2: StateFlow<Int> = _liveSpo2.asStateFlow()

    private val _liveBp = MutableStateFlow(0 to 0)
    val liveBp: StateFlow<Pair<Int, Int>> = _liveBp.asStateFlow()

    private val _historySamples = MutableSharedFlow<List<HealthSample>>(extraBufferCapacity = 8)
    val historySamples: SharedFlow<List<HealthSample>> = _historySamples.asSharedFlow()

    private val _sleepSessions = MutableSharedFlow<List<SleepSession>>(extraBufferCapacity = 8)
    val sleepSessions: SharedFlow<List<SleepSession>> = _sleepSessions.asSharedFlow()

    private val _statusMessage = MutableStateFlow("Tap Scan to find your ring")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val scanMap = LinkedHashMap<String, ScannedRing>()

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun seedBondedAndConnectedDevices() {
        if (!hasConnectPermission()) return
        try {
            val paired = adapter?.bondedDevices.orEmpty()
            val connectedGatt = bluetoothManager.getConnectedDevices(BluetoothProfile.GATT)
            synchronized(scanMap) {
                for (dev in (connectedGatt + paired)) {
                    val addr = dev.address ?: continue
                    if (!scanMap.containsKey(addr)) {
                        val name = dev.name?.takeIf { it.isNotBlank() } ?: "Paired Device ($addr)"
                        scanMap[addr] = ScannedRing(
                            name = name,
                            address = addr,
                            rssi = -50,
                            isYcCompatible = name.contains("ring", ignoreCase = true) ||
                                name.contains("smart", ignoreCase = true) ||
                                name.contains("yc", ignoreCase = true) ||
                                name.startsWith("TK", ignoreCase = true)
                        )
                    }
                }
                _scannedRings.value = scanMap.values.sortedWith(
                    compareByDescending<ScannedRing> { it.isYcCompatible }.thenByDescending { it.rssi }
                )
            }
        } catch (e: SecurityException) {
            Log.w(tag, "Cannot read bonded devices: ${e.message}")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val addr = device.address ?: return
            val rawBytes = result.scanRecord?.bytes
            val hex = rawBytes?.joinToString("") { "%02X".format(it) } ?: ""
            val safeName = try {
                if (hasConnectPermission()) device.name else null
            } catch (_: SecurityException) {
                null
            }
            val advName = safeName?.takeIf { it.isNotBlank() }
                ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
            val isYc = hex.contains("1078") || hex.contains("6641") ||
                result.scanRecord?.serviceUuids?.any { it.uuid == YcProtocol.SERVICE_UUID } == true ||
                (advName != null && (advName.contains("ring", ignoreCase = true) ||
                    advName.startsWith("TK", ignoreCase = true) ||
                    advName.contains("smart", ignoreCase = true)))

            val name = advName
                ?: if (isYc) "Smart Ring ($addr)" else "BLE Device ($addr)"

            synchronized(scanMap) {
                scanMap[addr] = ScannedRing(
                    name = name,
                    address = addr,
                    rssi = result.rssi,
                    isYcCompatible = isYc
                )
                _scannedRings.value = scanMap.values.sortedWith(
                    compareByDescending<ScannedRing> { it.isYcCompatible }.thenByDescending { it.rssi }
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _statusMessage.value = "Scan failed (code $errorCode)"
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun startScan(durationMs: Long = 12_000L) {
        if (!hasScanPermission()) {
            _statusMessage.value = "Bluetooth scan permission required"
            return
        }
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _statusMessage.value = "Please turn on Bluetooth"
            return
        }
        val scanner = btAdapter.bluetoothLeScanner
        if (scanner == null) {
            _statusMessage.value = "Bluetooth LE scanner unavailable"
            return
        }

        stopScan()
        synchronized(scanMap) { scanMap.clear() }
        seedBondedAndConnectedDevices()

        _connectionState.value = ConnectionState.SCANNING
        _statusMessage.value = "Scanning nearby Bluetooth devices..."

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner.startScan(null, settings, scanCallback)
        } catch (e: SecurityException) {
            _connectionState.value = ConnectionState.DISCONNECTED
            _statusMessage.value = "Permission denied: ${e.message}"
            return
        }

        scanJob = scope.launch {
            delay(durationMs)
            stopScan()
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        try {
            if (hasScanPermission()) {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            }
        } catch (_: Throwable) {
        }
        if (_connectionState.value == ConnectionState.SCANNING) {
            _connectionState.value = ConnectionState.DISCONNECTED
            _statusMessage.value = if (_scannedRings.value.isEmpty()) "No BLE devices found" else "Select your ring to connect"
        }
    }

    fun connect(address: String, name: String? = null) {
        if (!hasConnectPermission()) {
            _statusMessage.value = "Bluetooth connect permission required"
            return
        }
        stopScan()
        val device: BluetoothDevice = try {
            adapter?.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            null
        } ?: run {
            _statusMessage.value = "Invalid Bluetooth address"
            return
        }

        disconnectInternal(resetStatus = false)
        _connectionState.value = ConnectionState.CONNECTING
        _connectedAddress.value = address
        _connectedName.value = name ?: "Smart Ring"
        _statusMessage.value = "Connecting to ${_connectedName.value}..."

        mainHandler.post {
            try {
                gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                if (gatt == null) {
                    _connectionState.value = ConnectionState.DISCONNECTED
                    _statusMessage.value = "Could not open GATT connection"
                }
            } catch (e: SecurityException) {
                _connectionState.value = ConnectionState.DISCONNECTED
                _statusMessage.value = "Bluetooth permission error"
            }
        }
    }

    fun disconnect() {
        disconnectInternal(resetStatus = true)
    }

    private fun disconnectInternal(resetStatus: Boolean) {
        batteryPollJob?.cancel()
        batteryPollJob = null
        sendQueue.clear()
        isSending = false
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Throwable) {
        }
        gatt = null
        writeChar = null
        notifyChar = null
        if (resetStatus) {
            _connectionState.value = ConnectionState.DISCONNECTED
            _statusMessage.value = "Disconnected"
        }
    }

    fun syncAllData() {
        if (_connectionState.value != ConnectionState.READY) return
        _statusMessage.value = "Syncing ring data..."
        enqueue(YcProtocol.makeDeviceInfoPacket())
        enqueue(YcProtocol.makeNowStepPacket())
        enqueue(YcProtocol.makeHistoryAllPacket())
        enqueue(YcProtocol.makeHistorySleepPacket())
        enqueue(YcProtocol.makeHistoryHeartPacket())
        enqueue(YcProtocol.makeHistoryBloodPacket())
    }

    fun findRing() {
        enqueue(YcProtocol.makeFindDevicePacket(true))
    }

    fun toggleRealTimeHeart(start: Boolean) {
        enqueue(YcProtocol.makeRealTimeMeasurePacket(start, 1))
    }

    fun toggleSportMode(start: Boolean, sportType: Int = 1) {
        enqueue(YcProtocol.makeSportModePacket(start, sportType))
    }

    fun enqueue(packet: ByteArray) {
        if (gatt == null || writeChar == null) return
        sendQueue.add(packet)
        drainQueue()
    }

    private fun drainQueue() {
        if (isSending) return
        val next = sendQueue.poll() ?: return
        val g = gatt ?: return
        val wc = writeChar ?: return
        isSending = true

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeCharacteristic(wc, next, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            } else {
                @Suppress("DEPRECATION")
                wc.value = next
                @Suppress("DEPRECATION")
                g.writeCharacteristic(wc)
            }
        } catch (_: SecurityException) {
            isSending = false
        }
    }

    private fun enableIndication(char: BluetoothGattCharacteristic) {
        val g = gatt ?: return
        g.setCharacteristicNotification(char, true)
        val desc = char.getDescriptor(YcProtocol.CCCD_UUID) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_INDICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            desc.value = BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            @Suppress("DEPRECATION")
            g.writeDescriptor(desc)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _connectionState.value = ConnectionState.DISCOVERING_SERVICES
                _statusMessage.value = "Connected, reading services..."
                mainHandler.post { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                batteryPollJob?.cancel()
                sendQueue.clear()
                isSending = false
                _connectionState.value = ConnectionState.DISCONNECTED
                _statusMessage.value = if (status != 0) "Connection failed (status $status)" else "Ring disconnected"
                try {
                    gatt.close()
                } catch (_: Throwable) {
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _statusMessage.value = "Service discovery failed ($status)"
                disconnect()
                return
            }
            val service = gatt.getService(YcProtocol.SERVICE_UUID)
            if (service == null) {
                val found = gatt.services.joinToString(", ") { it.uuid.toString().take(8) }
                _statusMessage.value = "Incompatible ring (services: $found)"
                disconnectInternal(resetStatus = false)
                _connectionState.value = ConnectionState.DISCONNECTED
                return
            }
            writeChar = service.getCharacteristic(YcProtocol.WRITE_CHAR_UUID)
            notifyChar = service.getCharacteristic(YcProtocol.NOTIFY_CHAR_UUID)
            val nc = notifyChar
            if (writeChar == null || nc == null) {
                _statusMessage.value = "Missing ring characteristics"
                disconnect()
                return
            }
            enablingWriteCharCccd = false
            enableIndication(nc)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (!enablingWriteCharCccd) {
                enablingWriteCharCccd = true
                writeChar?.let { enableIndication(it) }
            } else {
                _connectionState.value = ConnectionState.READY
                _statusMessage.value = "Connected • Syncing..."
                enqueue(YcProtocol.buildPacket(YcProtocol.CMD_SET_TIME, YcProtocol.makeTimePayload()))
                syncAllData()
                startBatteryPolling()
            }
        }

        private fun startBatteryPolling() {
            batteryPollJob?.cancel()
            batteryPollJob = scope.launch {
                while (_connectionState.value == ConnectionState.READY) {
                    val waitMs = if (_deviceInfo.value.batteryState == 1) 120_000L else 600_000L
                    delay(waitMs)
                    if (_connectionState.value == ConnectionState.READY) {
                        enqueue(YcProtocol.makeDeviceInfoPacket())
                    }
                }
            }
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            isSending = false
            drainQueue()
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val data = characteristic.value ?: return
            handleIncomingPacket(data)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingPacket(value)
        }
    }

    private fun handleIncomingPacket(packet: ByteArray) {
        if (packet.size < 6) return
        val group = packet[0].toInt() and 0xFF
        val key = packet[1].toInt() and 0xFF
        val len = (packet[2].toInt() and 0xFF) or ((packet[3].toInt() and 0xFF) shl 8)
        if (len < 6 || len > packet.size) return
        val payload = packet.copyOfRange(4, len - 2)

        when (group) {
            1 -> if (key == 0) _statusMessage.value = "Connected"
            2 -> handleGetPacket(key, payload)
            5 -> handleHealthPacket(key, payload)
            6 -> handleRealPacket(key, payload)
        }
    }

    private fun handleGetPacket(key: Int, payload: ByteArray) {
        when (key) {
            0 -> YcProtocol.parseDeviceInfo(payload)?.let { _deviceInfo.value = it }
            12 -> YcProtocol.parseNowStep(payload)?.let { _liveActivity.value = it }
        }
    }

    private fun handleRealPacket(key: Int, payload: ByteArray) {
        when (key) {
            0 -> if (payload.size >= 6) {
                val steps = (payload[0].toInt() and 0xFF) or ((payload[1].toInt() and 0xFF) shl 8)
                val dist = (payload[2].toInt() and 0xFF) or ((payload[3].toInt() and 0xFF) shl 8)
                val cal = (payload[4].toInt() and 0xFF) or ((payload[5].toInt() and 0xFF) shl 8)
                _liveActivity.value = LiveActivity(steps, cal, dist)
            }
            1 -> if (payload.isNotEmpty()) {
                val hr = payload[0].toInt() and 0xFF
                if (hr in 30..220) {
                    _liveHeartRate.value = hr
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = System.currentTimeMillis(), heartRate = hr)))
                }
            }
            2 -> if (payload.isNotEmpty()) {
                val spo2 = payload[0].toInt() and 0xFF
                if (spo2 in 70..100) {
                    _liveSpo2.value = spo2
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = System.currentTimeMillis(), spo2 = spo2)))
                }
            }
            3 -> if (payload.size >= 3) {
                val dbp = payload[0].toInt() and 0xFF
                val sbp = payload[1].toInt() and 0xFF
                val hr = payload[2].toInt() and 0xFF
                _liveBp.value = sbp to dbp
                if (hr in 30..220) _liveHeartRate.value = hr
                _historySamples.tryEmit(
                    listOf(
                        HealthSample(
                            timestampMs = System.currentTimeMillis(),
                            heartRate = if (hr in 30..220) hr else 0,
                            systolicBp = sbp,
                            diastolicBp = dbp
                        )
                    )
                )
            }
        }
    }

    private fun handleHealthPacket(key: Int, payload: ByteArray) {
        when (key) {
            2, 4, 6, 8, 9 -> {
                activeHistoryType = key
                historyBuffer.reset()
                if (payload.size <= 2) _statusMessage.value = "Synced"
            }
            17, 19, 21, 23, 24 -> historyBuffer.write(payload)
            128 -> {
                if (payload.size < 6) return
                val expectedCrc = (payload[4].toInt() and 0xFF) or ((payload[5].toInt() and 0xFF) shl 8)
                val raw = historyBuffer.toByteArray()
                val actualCrc = YcProtocol.crc16(raw)
                val crcOk = actualCrc == expectedCrc
                enqueue(YcProtocol.makeHistoryBlockAckPacket(crcOk))
                if (!crcOk) return
                when (activeHistoryType) {
                    9 -> YcProtocol.parseHistoryAll(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
                    6 -> YcProtocol.parseHistoryHeart(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
                    8 -> YcProtocol.parseHistoryBlood(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
                    4 -> YcProtocol.parseHistorySleep(raw).takeIf { it.isNotEmpty() }?.let { _sleepSessions.tryEmit(it) }
                }
                _statusMessage.value = "Synced"
            }
        }
    }
}
