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
    private var mtuRequested = false
    @Volatile private var initialSyncStarted = false

    private val sendQueue = ArrayDeque<ByteArray>()
    private val ackQueue = ArrayDeque<ByteArray>()
    @Volatile private var awaitingResponse = false
    @Volatile private var activeCommandGroup = 0
    @Volatile private var isWriteBusy = false
    @Volatile private var isLiveMeasurementActive = false
    private var lastSyncAtMs = 0L
    private var responseTimeoutJob: Job? = null
    private var scanJob: Job? = null
    private var autoSyncJob: Job? = null

    private var activeHistoryType = 0
    private var expectedHistoryBytes = 0
    private var historyParsed = false
    private val historyBuffer = ByteArrayOutputStream()
    private val rxBuffer = ByteArrayOutputStream()

    private val _bleLogs = MutableStateFlow<List<String>>(emptyList())
    val bleLogs: StateFlow<List<String>> = _bleLogs.asStateFlow()

    private fun logBle(dir: String, bytes: ByteArray) {
        val hex = bytes.take(24).joinToString(" ") { "%02X".format(it) } + if (bytes.size > 24) " …(${bytes.size}B)" else ""
        val entry = "$dir $hex"
        Log.d(tag, entry)
        _bleLogs.value = (_bleLogs.value + entry).takeLast(40)
    }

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

    private val _liveTemp = MutableStateFlow(0f)
    val liveTemp: StateFlow<Float> = _liveTemp.asStateFlow()

    private val _liveHrv = MutableStateFlow(0)
    val liveHrv: StateFlow<Int> = _liveHrv.asStateFlow()

    private val _liveRespRate = MutableStateFlow(0)
    val liveRespRate: StateFlow<Int> = _liveRespRate.asStateFlow()

    private val _historySamples = MutableSharedFlow<List<HealthSample>>(extraBufferCapacity = 16)
    val historySamples: SharedFlow<List<HealthSample>> = _historySamples.asSharedFlow()

    private val _sleepSessions = MutableSharedFlow<List<SleepSession>>(extraBufferCapacity = 16)
    val sleepSessions: SharedFlow<List<SleepSession>> = _sleepSessions.asSharedFlow()

    private val _measurementCompleted = MutableSharedFlow<Pair<Int, Int>>(extraBufferCapacity = 16)
    val measurementCompleted: SharedFlow<Pair<Int, Int>> = _measurementCompleted.asSharedFlow()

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

            val name = advName ?: if (isYc) "Smart Ring ($addr)" else "BLE Device ($addr)"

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
        val scanner = btAdapter.bluetoothLeScanner ?: run {
            _statusMessage.value = "Bluetooth LE scanner unavailable"
            return
        }

        stopScan()
        synchronized(scanMap) { scanMap.clear() }
        seedBondedAndConnectedDevices()

        _connectionState.value = ConnectionState.SCANNING
        _statusMessage.value = "Scanning for smart rings..."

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
            _statusMessage.value = if (_scannedRings.value.isEmpty()) "No compatible rings found" else "Select your ring to connect"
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
            } catch (_: SecurityException) {
                _connectionState.value = ConnectionState.DISCONNECTED
                _statusMessage.value = "Bluetooth permission error"
            }
        }
    }

    fun disconnect() {
        disconnectInternal(resetStatus = true)
    }

    private fun disconnectInternal(resetStatus: Boolean) {
        autoSyncJob?.cancel()
        autoSyncJob = null
        responseTimeoutJob?.cancel()
        responseTimeoutJob = null
        synchronized(sendQueue) {
            sendQueue.clear()
            ackQueue.clear()
        }
        awaitingResponse = false
        activeCommandGroup = 0
        isWriteBusy = false
        isLiveMeasurementActive = false
        initialSyncStarted = false
        rxBuffer.reset()
        historyBuffer.reset()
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

    fun syncAllData(force: Boolean = true) {
        if (_connectionState.value != ConnectionState.READY) return
        val now = System.currentTimeMillis()
        if (!force && (isLiveMeasurementActive || now - lastSyncAtMs < 15_000L)) return
        lastSyncAtMs = now
        _statusMessage.value = "Syncing ring data..."
        enqueue(YcProtocol.buildPacket(YcProtocol.CMD_APP_CONTROL_REAL, byteArrayOf(0, 0, 2)))
        enqueue(YcProtocol.makeDeviceInfoPacket())
        enqueue(YcProtocol.makeNowStepPacket())
        enqueue(YcProtocol.makeAllRealDataPacket())
        enqueue(YcProtocol.makeHistoryAllPacket())
        enqueue(YcProtocol.makeHistorySleepPacket())
        enqueue(YcProtocol.makeHistoryHeartPacket())
        enqueue(YcProtocol.makeHistoryBloodPacket())
        enqueue(YcProtocol.buildPacket(YcProtocol.CMD_APP_CONTROL_REAL, byteArrayOf(1, 0, 2)))
    }

    fun findRing() {
        enqueueUrgent(YcProtocol.makeFindDevicePacket(true), clearBackgroundSync = false)
    }

    fun startMeasurement(type: Int) {
        if (_connectionState.value != ConnectionState.READY) return
        isLiveMeasurementActive = true
        enqueueUrgent(YcProtocol.makeStartMeasurementPacket(true, type), clearBackgroundSync = true)
    }

    fun stopMeasurement(type: Int) {
        if (_connectionState.value != ConnectionState.READY) return
        isLiveMeasurementActive = false
        enqueueUrgent(YcProtocol.makeStartMeasurementPacket(false, type), clearBackgroundSync = false)
    }

    fun toggleRealTimeHeart(start: Boolean) {
        isLiveMeasurementActive = start
        enqueueUrgent(
            YcProtocol.makeStartMeasurementPacket(start, YcProtocol.MEASURE_TYPE_HR),
            clearBackgroundSync = start
        )
    }

    fun startTempMeasurement() {
        if (_connectionState.value != ConnectionState.READY) return
        isLiveMeasurementActive = true
        enqueueUrgent(YcProtocol.makeStartTempPacket(), clearBackgroundSync = true)
    }

    fun stopTempMeasurement() {
        if (_connectionState.value != ConnectionState.READY) return
        isLiveMeasurementActive = false
        enqueueUrgent(YcProtocol.makeStopTempPacket(), clearBackgroundSync = false)
    }

    fun startMeasureAll() {
        if (_connectionState.value != ConnectionState.READY) return
        isLiveMeasurementActive = true
        _statusMessage.value = "Measuring vitals..."
        startMeasurement(YcProtocol.MEASURE_TYPE_BP)
    }

    fun pollLiveVitals() {
        if (_connectionState.value != ConnectionState.READY) return
        enqueueUrgent(YcProtocol.makeCurrentTempPacket(), clearBackgroundSync = false)
        enqueueUrgent(YcProtocol.makeRealBloodOxygenPacket(), clearBackgroundSync = false)
        enqueueUrgent(YcProtocol.makeAllRealDataPacket(), clearBackgroundSync = false)
    }

    fun pollSpo2() {
        if (_connectionState.value != ConnectionState.READY) return
        enqueueUrgent(YcProtocol.makeRealBloodOxygenPacket(), clearBackgroundSync = false)
    }

    fun pollTemp() {
        if (_connectionState.value != ConnectionState.READY) return
        enqueueUrgent(YcProtocol.makeCurrentTempPacket(), clearBackgroundSync = false)
    }

    fun stopMeasureAll() {
        if (_connectionState.value != ConnectionState.READY) return
        isLiveMeasurementActive = false
        stopMeasurement(YcProtocol.MEASURE_TYPE_HR)
        stopMeasurement(YcProtocol.MEASURE_TYPE_BP)
        stopMeasurement(YcProtocol.MEASURE_TYPE_SPO2)
        stopMeasurement(YcProtocol.MEASURE_TYPE_HRV)
        stopMeasurement(YcProtocol.MEASURE_TYPE_BODY_TEMP)
        stopTempMeasurement()
        syncAllData(force = true)
    }

    fun toggleSportMode(start: Boolean, sportType: Int = 1) {
        enqueue(YcProtocol.makeSportModePacket(start, sportType))
        if (start) {
            enqueue(YcProtocol.makeRealTimeMeasurePacket(true, 1))
        } else {
            enqueue(YcProtocol.makeRealTimeMeasurePacket(false, 1))
        }
    }

    fun enqueue(packet: ByteArray) {
        if (gatt == null || writeChar == null) return
        synchronized(sendQueue) {
            sendQueue.addLast(packet)
        }
        drainQueue()
    }

    private fun enqueueUrgent(packet: ByteArray, clearBackgroundSync: Boolean) {
        if (gatt == null || writeChar == null) return
        synchronized(sendQueue) {
            if (clearBackgroundSync) {
                sendQueue.removeAll { pkt ->
                    val g = pkt[0].toInt() and 0xFF
                    g == 5 || g == 2 || (g == 3 && (pkt[1].toInt() and 0xFF) == 9)
                }
                if (awaitingResponse && (activeCommandGroup == 5 || activeCommandGroup == 2)) {
                    responseTimeoutJob?.cancel()
                    awaitingResponse = false
                    activeCommandGroup = 0
                }
            }
            sendQueue.addFirst(packet)
        }
        drainQueue()
    }

    @Synchronized
    private fun drainQueue() {
        if (isWriteBusy) return
        val g = gatt ?: return
        val wc = writeChar ?: return

        val ack = synchronized(sendQueue) { ackQueue.removeFirstOrNull() }
        if (ack != null) {
            isWriteBusy = true
            writePacket(g, wc, ack)
            return
        }

        if (awaitingResponse) return
        val next = synchronized(sendQueue) { sendQueue.removeFirstOrNull() } ?: return
        val group = next[0].toInt() and 0xFF
        awaitingResponse = true
        activeCommandGroup = group
        isWriteBusy = true

        scheduleResponseTimeout(group)
        writePacket(g, wc, next)
    }

    private fun scheduleResponseTimeout(group: Int) {
        val timeoutMs = if (group == 5) 2500L else 900L
        responseTimeoutJob?.cancel()
        responseTimeoutJob = scope.launch {
            delay(timeoutMs)
            if (awaitingResponse) {
                awaitingResponse = false
                activeCommandGroup = 0
                isWriteBusy = false
                drainQueue()
            }
        }
    }

    private fun writePacket(g: BluetoothGatt, wc: BluetoothGattCharacteristic, packet: ByteArray) {
        try {
            logBle("TX", packet)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeCharacteristic(wc, packet, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            } else {
                @Suppress("DEPRECATION")
                wc.value = packet
                @Suppress("DEPRECATION")
                g.writeCharacteristic(wc)
            }
        } catch (_: SecurityException) {
            awaitingResponse = false
            activeCommandGroup = 0
            isWriteBusy = false
        }
    }

    private fun completeCurrentCommand() {
        responseTimeoutJob?.cancel()
        awaitingResponse = false
        activeCommandGroup = 0
        drainQueue()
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
                mtuRequested = false
                mainHandler.post { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                autoSyncJob?.cancel()
                responseTimeoutJob?.cancel()
                synchronized(sendQueue) {
                    sendQueue.clear()
                    ackQueue.clear()
                }
                awaitingResponse = false
                activeCommandGroup = 0
                isWriteBusy = false
                isLiveMeasurementActive = false
                initialSyncStarted = false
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
                _statusMessage.value = "Connected • Negotiating MTU..."
                if (!mtuRequested) {
                    mtuRequested = true
                    mainHandler.post { gatt.requestMtu(247) }
                    // Fallback if onMtuChanged doesn't fire within 500ms
                    scope.launch {
                        delay(500L)
                        if (synchronized(sendQueue) { sendQueue.isEmpty() } && !awaitingResponse && _connectionState.value == ConnectionState.READY) {
                            beginInitialSync()
                        }
                    }
                } else {
                    beginInitialSync()
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            Log.d(tag, "MTU changed to $mtu (status=$status)")
            if (_connectionState.value == ConnectionState.READY) {
                beginInitialSync()
            }
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            isWriteBusy = false
            drainQueue()
        }

        private fun beginInitialSync() {
            if (initialSyncStarted) return
            initialSyncStarted = true
            enqueue(YcProtocol.buildPacket(YcProtocol.CMD_SET_TIME, YcProtocol.makeTimePayload()))
            syncAllData(force = true)
            startAutoSyncLoop()
        }

        private fun startAutoSyncLoop() {
            autoSyncJob?.cancel()
            autoSyncJob = scope.launch {
                while (_connectionState.value == ConnectionState.READY) {
                    delay(180_000L) // Auto-resync every 3 minutes
                    if (_connectionState.value == ConnectionState.READY) {
                        syncAllData(force = false)
                    }
                }
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val data = characteristic.value ?: return
            onBytesReceived(data)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            onBytesReceived(value)
        }
    }

    private fun onBytesReceived(chunk: ByteArray) {
        if (chunk.isEmpty()) return
        synchronized(rxBuffer) {
            rxBuffer.write(chunk)
            var bytes = rxBuffer.toByteArray()
            while (bytes.size >= 6) {
                val len = (bytes[2].toInt() and 0xFF) or ((bytes[3].toInt() and 0xFF) shl 8)
                if (len < 6 || len > 4096) {
                    // Resync if malformed length
                    rxBuffer.reset()
                    return
                }
                if (bytes.size < len) {
                    // Wait for remaining chunks
                    return
                }
                val packet = bytes.copyOfRange(0, len)
                val remaining = bytes.copyOfRange(len, bytes.size)
                rxBuffer.reset()
                if (remaining.isNotEmpty()) rxBuffer.write(remaining)
                handleIncomingPacket(packet)
                bytes = rxBuffer.toByteArray()
            }
        }
    }

    private fun handleIncomingPacket(packet: ByteArray) {
        logBle("RX", packet)
        val group = packet[0].toInt() and 0xFF
        val key = packet[1].toInt() and 0xFF
        val payload = packet.copyOfRange(4, packet.size - 2)

        when (group) {
            1 -> {
                if (key == 0) _statusMessage.value = "Connected"
                completeCurrentCommand()
            }
            2 -> {
                handleGetPacket(key, payload)
                completeCurrentCommand()
            }
            3 -> {
                // App control ACK (e.g. AppStartMeasurement 0x032F, AppFindDevice)
                completeCurrentCommand()
            }
            4 -> handleDeviceToAppPacket(key, payload)
            5 -> handleHealthPacket(key, payload)
            6 -> handleRealPacket(key, payload)
            else -> completeCurrentCommand()
        }
    }

    private fun handleDeviceToAppPacket(key: Int, payload: ByteArray) {
        // SDK v1.28.02 sends an ACK packet [cmdId, [0]] for device-to-app control messages
        sendNoResponseAck(YcProtocol.makeDevToAppAckPacket(0x0400 or key, 0))
        when (key) {
            14 -> if (payload.size >= 2) {
                val measureType = payload[0].toInt() and 0xFF
                val result = payload[1].toInt() and 0xFF
                _measurementCompleted.tryEmit(measureType to result)
            }
            19 -> if (payload.size >= 4) {
                val type = payload[0].toInt() and 0xFF
                val now = System.currentTimeMillis()
                when (type) {
                    0 -> {
                        val hr = payload[2].toInt() and 0xFF
                        if (hr in 30..220) {
                            _liveHeartRate.value = hr
                            _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, heartRate = hr)))
                        }
                    }
                    1 -> {
                        val sbp = payload[2].toInt() and 0xFF
                        val dbp = payload[3].toInt() and 0xFF
                        if (sbp in 60..240 && dbp in 30..150) {
                            _liveBp.value = sbp to dbp
                            _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, systolicBp = sbp, diastolicBp = dbp)))
                        }
                    }
                    2 -> {
                        val spo2 = payload[2].toInt() and 0xFF
                        if (spo2 in 70..100) {
                            _liveSpo2.value = spo2
                            _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, spo2 = spo2)))
                        }
                    }
                    3 -> {
                        val resp = payload[2].toInt() and 0xFF
                        if (resp in 5..60) {
                            _liveRespRate.value = resp
                            _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, respiratoryRate = resp)))
                        }
                    }
                    4 -> {
                        val temp = YcProtocol.parseTempPair(payload[2].toInt() and 0xFF, payload[3].toInt() and 0xFF)
                        if (temp > 0f) {
                            _liveTemp.value = temp
                            _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, temperatureC = temp)))
                        }
                    }
                }
            }
        }
    }

    private fun handleGetPacket(key: Int, payload: ByteArray) {
        val now = System.currentTimeMillis()
        when (key) {
            0 -> YcProtocol.parseDeviceInfo(payload)?.let { _deviceInfo.value = it }
            5 -> if (payload.size >= 2) {
                val hr = payload[1].toInt() and 0xFF
                if (hr in 30..220) {
                    _liveHeartRate.value = hr
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, heartRate = hr)))
                }
            }
            6 -> if (payload.size >= 3) {
                // TK5 returns payload[1]=DBP, payload[2]=SBP
                val a = payload[1].toInt() and 0xFF
                val b = payload[2].toInt() and 0xFF
                val dbp = minOf(a, b)
                val sbp = maxOf(a, b)
                if (sbp in 60..240 && dbp in 30..150) {
                    _liveBp.value = sbp to dbp
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, systolicBp = sbp, diastolicBp = dbp)))
                }
            }
            12 -> YcProtocol.parseNowStep(payload)?.let { _liveActivity.value = it }
            14 -> if (payload.size >= 2) {
                val temp = YcProtocol.parseTempPair(payload[0].toInt() and 0xFF, payload[1].toInt() and 0xFF)
                if (temp > 0f) {
                    _liveTemp.value = temp
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, temperatureC = temp)))
                }
            }
            17 -> if (payload.size >= 2) {
                val spo2 = payload[1].toInt() and 0xFF
                if (spo2 in 70..100) {
                    _liveSpo2.value = spo2
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, spo2 = spo2)))
                }
            }
            32 -> if (payload.size >= 14) {
                val hr = payload[0].toInt() and 0xFF
                val bpA = payload[1].toInt() and 0xFF
                val bpB = payload[2].toInt() and 0xFF
                val sbp = maxOf(bpA, bpB)
                val dbp = minOf(bpA, bpB)
                val spo2 = payload[3].toInt() and 0xFF
                val resp = payload[4].toInt() and 0xFF
                val temp = YcProtocol.parseTempPair(payload[5].toInt() and 0xFF, payload[6].toInt() and 0xFF)
                val steps = (payload[7].toInt() and 0xFF) or
                    ((payload[8].toInt() and 0xFF) shl 8) or
                    ((payload[9].toInt() and 0xFF) shl 16)
                val cal = (payload[10].toInt() and 0xFF) or ((payload[11].toInt() and 0xFF) shl 8)
                val dist = (payload[12].toInt() and 0xFF) or ((payload[13].toInt() and 0xFF) shl 8)
                if (steps > 0 || cal > 0 || dist > 0) {
                    _liveActivity.value = LiveActivity(steps = steps, caloriesKcal = cal, distanceMeters = dist)
                }
                if (hr in 30..220) _liveHeartRate.value = hr
                if (spo2 in 70..100) _liveSpo2.value = spo2
                if (sbp in 60..240 && dbp in 30..150 && sbp > dbp) _liveBp.value = sbp to dbp
                if (resp in 5..60) _liveRespRate.value = resp
                if (temp > 0f) _liveTemp.value = temp
                if (hr in 30..220 || spo2 in 70..100 || (sbp in 60..240 && dbp in 30..150 && sbp > dbp) || temp > 0f || resp in 5..60) {
                    _historySamples.tryEmit(
                        listOf(
                            HealthSample(
                                timestampMs = now,
                                steps = steps,
                                heartRate = if (hr in 30..220) hr else 0,
                                spo2 = if (spo2 in 70..100) spo2 else 0,
                                systolicBp = if (sbp in 60..240 && dbp in 30..150 && sbp > dbp) sbp else 0,
                                diastolicBp = if (sbp in 60..240 && dbp in 30..150 && sbp > dbp) dbp else 0,
                                respiratoryRate = if (resp in 5..60) resp else 0,
                                temperatureC = temp
                            )
                        )
                    )
                }
            }
        }
    }

    private fun handleRealPacket(key: Int, payload: ByteArray) {
        val now = System.currentTimeMillis()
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
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, heartRate = hr)))
                }
            }
            2 -> if (payload.isNotEmpty()) {
                val spo2 = payload[0].toInt() and 0xFF
                if (spo2 in 70..100) {
                    _liveSpo2.value = spo2
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, spo2 = spo2)))
                }
            }
            3 -> if (payload.size >= 3) {
                // DataUnpack.unpackRealBloodData: bArr[0]=SBP, bArr[1]=DBP, bArr[2]=HR, bArr[3]=HRV, bArr[4]=SpO2, bArr[5..6]=Temp
                val sbp = payload[0].toInt() and 0xFF
                val dbp = payload[1].toInt() and 0xFF
                val hr = payload[2].toInt() and 0xFF
                val hrv = if (payload.size > 3) (payload[3].toInt() and 0xFF) else 0
                val spo2 = if (payload.size > 4) (payload[4].toInt() and 0xFF) else 0
                val temp = if (payload.size > 6) {
                    YcProtocol.parseTempPair(payload[5].toInt() and 0xFF, payload[6].toInt() and 0xFF)
                } else 0f
                val validBp = sbp in 60..240 && dbp in 30..150 && sbp > dbp
                if (validBp) _liveBp.value = sbp to dbp
                if (hr in 30..220) _liveHeartRate.value = hr
                if (hrv in 1..250) _liveHrv.value = hrv
                if (spo2 in 70..100) _liveSpo2.value = spo2
                if (temp > 0f) _liveTemp.value = temp
                _historySamples.tryEmit(
                    listOf(
                        HealthSample(
                            timestampMs = now,
                            heartRate = if (hr in 30..220) hr else 0,
                            spo2 = if (spo2 in 70..100) spo2 else 0,
                            systolicBp = if (validBp) sbp else 0,
                            diastolicBp = if (validBp) dbp else 0,
                            hrv = if (hrv in 1..250) hrv else 0,
                            temperatureC = temp
                        )
                    )
                )
            }
            7 -> if (payload.isNotEmpty()) {
                val resp = payload[0].toInt() and 0xFF
                if (resp in 5..60) {
                    _liveRespRate.value = resp
                    _historySamples.tryEmit(listOf(HealthSample(timestampMs = now, respiratoryRate = resp)))
                }
            }
            10 -> if (payload.size >= 14) {
                val steps = (payload[0].toInt() and 0xFF) or
                    ((payload[1].toInt() and 0xFF) shl 8) or
                    ((payload[2].toInt() and 0xFF) shl 16)
                val dist = (payload[3].toInt() and 0xFF) or ((payload[4].toInt() and 0xFF) shl 8)
                val cal = (payload[5].toInt() and 0xFF) or ((payload[6].toInt() and 0xFF) shl 8)
                val hr = payload[7].toInt() and 0xFF
                val bpA = payload[8].toInt() and 0xFF
                val bpB = payload[9].toInt() and 0xFF
                val sbp = maxOf(bpA, bpB)
                val dbp = minOf(bpA, bpB)
                val spo2 = payload[10].toInt() and 0xFF
                val resp = payload[11].toInt() and 0xFF
                val temp = YcProtocol.parseTempPair(payload[12].toInt() and 0xFF, payload[13].toInt() and 0xFF)
                if (steps > 0 || cal > 0 || dist > 0) _liveActivity.value = LiveActivity(steps, cal, dist)
                if (hr in 30..220) _liveHeartRate.value = hr
                if (spo2 in 70..100) _liveSpo2.value = spo2
                if (sbp in 60..240 && dbp in 30..150 && sbp > dbp) _liveBp.value = sbp to dbp
                if (resp in 5..60) _liveRespRate.value = resp
                if (temp > 0f) _liveTemp.value = temp
                _historySamples.tryEmit(
                    listOf(
                        HealthSample(
                            timestampMs = now,
                            steps = steps,
                            heartRate = if (hr in 30..220) hr else 0,
                            spo2 = if (spo2 in 70..100) spo2 else 0,
                            systolicBp = if (sbp in 60..240 && dbp in 30..150 && sbp > dbp) sbp else 0,
                            diastolicBp = if (sbp in 60..240 && dbp in 30..150 && sbp > dbp) dbp else 0,
                            respiratoryRate = if (resp in 5..60) resp else 0,
                            temperatureC = temp
                        )
                    )
                )
            }
        }
    }

    private fun handleHealthPacket(key: Int, payload: ByteArray) {
        when (key) {
            2, 4, 6, 8, 9, 26, 28, 30, 32, 41, 43, 45, 47, 49, 51 -> {
                activeHistoryType = key
                historyBuffer.reset()
                historyParsed = false
                val minHeaderLen = if (key == 8 || key == 9) 8 else 9
                if (payload.size <= minHeaderLen) {
                    expectedHistoryBytes = 0
                    _statusMessage.value = "Synced"
                    completeCurrentCommand()
                } else {
                    expectedHistoryBytes = (payload[6].toInt() and 0xFF) or
                        ((payload[7].toInt() and 0xFF) shl 8) or
                        ((payload[8].toInt() and 0xFF) shl 16) or
                        ((payload[9].toInt() and 0xFF) shl 24)
                    if (expectedHistoryBytes <= 0) {
                        _statusMessage.value = "Synced"
                        completeCurrentCommand()
                    }
                }
            }
            17, 19, 21, 23, 24, 34, 36, 38, 40, 42, 44, 46, 48, 50, 52 -> {
                historyBuffer.write(payload)
                scheduleResponseTimeout(5)
            }
            128 -> {
                if (!historyParsed && historyBuffer.size() > 0) {
                    val raw = historyBuffer.toByteArray()
                    val crcOk = if (payload.size >= 6) {
                        val expectedCrc = (payload[4].toInt() and 0xFF) or ((payload[5].toInt() and 0xFF) shl 8)
                        YcProtocol.crc16(raw) == expectedCrc
                    } else true
                    sendNoResponseAck(YcProtocol.makeHistoryBlockAckPacket(if (crcOk) 0 else 4))
                    if (crcOk) emitParsedHistory(raw)
                }
                historyParsed = true
                _statusMessage.value = "Synced"
                completeCurrentCommand()
            }
            else -> completeCurrentCommand()
        }
    }

    private fun emitParsedHistory(raw: ByteArray) {
        when (activeHistoryType) {
            9 -> YcProtocol.parseHistoryAll(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
            6 -> YcProtocol.parseHistoryHeart(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
            8 -> YcProtocol.parseHistoryBlood(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
            4 -> YcProtocol.parseHistorySleep(raw).takeIf { it.isNotEmpty() }?.let { _sleepSessions.tryEmit(it) }
            26 -> YcProtocol.parseHistorySpo2(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
            30 -> YcProtocol.parseHistoryTemp(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
            43 -> YcProtocol.parseHistoryMonitoring(raw).takeIf { it.isNotEmpty() }?.let { _historySamples.tryEmit(it) }
        }
    }

    private fun sendNoResponseAck(packet: ByteArray) {
        if (gatt == null || writeChar == null) return
        synchronized(sendQueue) {
            ackQueue.addLast(packet)
        }
        drainQueue()
    }
}
