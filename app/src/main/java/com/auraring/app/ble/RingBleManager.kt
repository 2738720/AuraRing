package com.auraring.app.ble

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
import android.os.Build
import android.util.Log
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

    // History reassembly buffer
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

    private val _statusMessage = MutableStateFlow("Ready to connect")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val scanMap = LinkedHashMap<String, ScannedRing>()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val addr = device.address ?: return
            val rawBytes = result.scanRecord?.bytes
            val hex = rawBytes?.joinToString("") { "%02X".format(it) } ?: ""
            val isYc = hex.contains("1078") || hex.contains("6641") ||
                result.scanRecord?.serviceUuids?.any { it.uuid == YcProtocol.SERVICE_UUID } == true
            val name = device.name?.takeIf { it.isNotBlank() }
                ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                ?: if (isYc) "Smart Ring ($addr)" else "BLE Device"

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
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || adapter?.isEnabled != true) {
            _statusMessage.value = "Please enable Bluetooth first"
            return
        }
        stopScan()
        synchronized(scanMap) { scanMap.clear() }
        _scannedRings.value = emptyList()
        _connectionState.value = ConnectionState.SCANNING
        _statusMessage.value = "Scanning for your smart ring..."

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, scanCallback)

        scanJob = scope.launch {
            delay(durationMs)
            stopScan()
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        try {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Throwable) {
        }
        if (_connectionState.value == ConnectionState.SCANNING) {
            _connectionState.value = ConnectionState.DISCONNECTED
            _statusMessage.value = if (_scannedRings.value.isEmpty()) "No devices found" else "Select your ring to connect"
        }
    }

    fun connect(address: String, name: String? = null) {
        stopScan()
        val device: BluetoothDevice = adapter?.getRemoteDevice(address) ?: run {
            _statusMessage.value = "Invalid Bluetooth address"
            return
        }
        disconnect()
        _connectionState.value = ConnectionState.CONNECTING
        _connectedAddress.value = address
        _connectedName.value = name ?: device.name ?: "Smart Ring"
        _statusMessage.value = "Connecting to ${_connectedName.value}..."

        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnect() {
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
        _connectionState.value = ConnectionState.DISCONNECTED
        _statusMessage.value = "Disconnected"
    }

    fun syncAllData() {
        if (_connectionState.value != ConnectionState.READY) return
        _statusMessage.value = "Syncing ring data..."
        enqueue(YcProtocol.makeDeviceInfoPacket())
        enqueue(YcProtocol.makeNowStepPacket())
        enqueue(YcProtocol.makeHistoryAllPacket())
        enqueue(YcProtocol.makeHistorySleepPacket())
        enqueue(YcProtocol.makeHistoryHeartPacket())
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(wc, next, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            @Suppress("DEPRECATION")
            wc.value = next
            @Suppress("DEPRECATION")
            g.writeCharacteristic(wc)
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
                _statusMessage.value = "Discovering ring services..."
                gatt.requestMtu(247)
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                sendQueue.clear()
                isSending = false
                _connectionState.value = ConnectionState.DISCONNECTED
                _statusMessage.value = "Ring disconnected"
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
                _statusMessage.value = "Not a SmartHealth/YC compatible ring"
                disconnect()
                return
            }
            writeChar = service.getCharacteristic(YcProtocol.WRITE_CHAR_UUID)
            notifyChar = service.getCharacteristic(YcProtocol.NOTIFY_CHAR_UUID)
            val nc = notifyChar
            if (writeChar == null || nc == null) {
                _statusMessage.value = "Missing ring GATT characteristics"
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
                // Sync time first, then pull device info & health history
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
            1 -> {
                if (key == 0) _statusMessage.value = "Connected"
            }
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
                if (hr in 30..220) _liveHeartRate.value = hr
            }
            2 -> if (payload.isNotEmpty()) {
                val spo2 = payload[0].toInt() and 0xFF
                if (spo2 in 70..100) _liveSpo2.value = spo2
            }
            3 -> if (payload.size >= 3) {
                val dbp = payload[0].toInt() and 0xFF
                val sbp = payload[1].toInt() and 0xFF
                val hr = payload[2].toInt() and 0xFF
                _liveBp.value = sbp to dbp
                if (hr in 30..220) _liveHeartRate.value = hr
            }
        }
    }

    private fun handleHealthPacket(key: Int, payload: ByteArray) {
        when (key) {
            2, 4, 6, 8, 9 -> {
                activeHistoryType = key
                historyBuffer.reset()
                if (payload.size <= 2) {
                    _statusMessage.value = "Sync up to date"
                }
            }
            17, 19, 21, 23, 24 -> {
                historyBuffer.write(payload)
            }
            128 -> {
                if (payload.size < 6) return
                val expectedCrc = (payload[4].toInt() and 0xFF) or ((payload[5].toInt() and 0xFF) shl 8)
                val raw = historyBuffer.toByteArray()
                val actualCrc = YcProtocol.crc16(raw)
                val crcOk = actualCrc == expectedCrc
                enqueue(YcProtocol.makeHistoryBlockAckPacket(crcOk))
                if (!crcOk) {
                    Log.w(tag, "History CRC mismatch: expected=$expectedCrc actual=$actualCrc")
                    return
                }
                when (activeHistoryType) {
                    9 -> {
                        val samples = YcProtocol.parseHistoryAll(raw)
                        if (samples.isNotEmpty()) _historySamples.tryEmit(samples)
                    }
                    6 -> {
                        val samples = YcProtocol.parseHistoryHeart(raw)
                        if (samples.isNotEmpty()) _historySamples.tryEmit(samples)
                    }
                    4 -> {
                        val sessions = YcProtocol.parseHistorySleep(raw)
                        if (sessions.isNotEmpty()) _sleepSessions.tryEmit(sessions)
                    }
                }
                _statusMessage.value = "Synced successfully"
            }
        }
    }
}
