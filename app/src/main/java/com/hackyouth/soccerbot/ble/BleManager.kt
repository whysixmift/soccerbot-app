package com.hackyouth.soccerbot.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import com.hackyouth.soccerbot.model.BleDeviceItem
import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.ControlMessage
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.model.TelemetryFrame
import com.hackyouth.soccerbot.model.TelemetryJsonCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import java.util.UUID

class BleManager(private val context: Context) : TelemetryTransport, BleScannerSource {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val scanner: BluetoothLeScanner? get() = adapter?.bluetoothLeScanner

    private val _linkStatus = MutableStateFlow(LinkStatus.DISCONNECTED)
    override val linkStatus: StateFlow<LinkStatus> = _linkStatus.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    override val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow<String?>(null)
    override val connectedDeviceAddress: StateFlow<String?> = _connectedDeviceAddress.asStateFlow()

    private val _negotiatedMtu = MutableStateFlow(23)
    override val negotiatedMtu: StateFlow<Int> = _negotiatedMtu.asStateFlow()

    private val _reconnectAttempt = MutableStateFlow(0)
    override val reconnectAttempt: StateFlow<Int> = _reconnectAttempt.asStateFlow()

    private val _nextRetryDelayMs = MutableStateFlow(0L)
    override val nextRetryDelayMs: StateFlow<Long> = _nextRetryDelayMs.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<BleDeviceItem>>(emptyList())
    override val scannedDevices: StateFlow<List<BleDeviceItem>> = _scannedDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    override val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _telemetryStream = MutableSharedFlow<TelemetryFrame>(extraBufferCapacity = 64)
    override val telemetryStream: SharedFlow<TelemetryFrame> = _telemetryStream.asSharedFlow()

    private val _controlStream = MutableSharedFlow<ControlMessage>(extraBufferCapacity = 32)
    override val controlStream: SharedFlow<ControlMessage> = _controlStream.asSharedFlow()

    private val deviceMap = LinkedHashMap<String, BleDeviceItem>()
    private val descriptorQueue = ArrayDeque<BluetoothGattCharacteristic>()

    @Volatile
    private var activeGatt: BluetoothGatt? = null
    @Volatile
    private var commandChar: BluetoothGattCharacteristic? = null
    @Volatile
    private var targetAddress: String? = null
    @Volatile
    private var targetName: String? = null
    @Volatile
    private var userInitiatedDisconnect = true
    private var reconnectJob: Job? = null
    private var isWritingDescriptor = false
    private val telemetryRxBuffer = StringBuilder()
    private val ackRxBuffer = StringBuilder()

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    override fun startScan() {
        val leScanner = scanner ?: return
        if (!isBluetoothEnabled()) return
        if (_isScanning.value) return
        deviceMap.clear()
        _scannedDevices.value = emptyList()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        try {
            leScanner.startScan(null, settings, scanCallback)
            _isScanning.value = true
        } catch (_: SecurityException) {
            _isScanning.value = false
        } catch (_: Exception) {
            _isScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopScan() {
        if (!_isScanning.value) return
        try {
            scanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        } finally {
            _isScanning.value = false
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = try {
                device.name ?: result.scanRecord?.deviceName
            } catch (_: SecurityException) {
                null
            } ?: return
            if (!name.startsWith(ContractConstants.DEVICE_NAME_PREFIX)) return
            val address = device.address ?: return
            synchronized(deviceMap) {
                deviceMap[address] = BleDeviceItem(
                    name = name,
                    address = address,
                    rssi = result.rssi,
                    lastSeenMs = System.currentTimeMillis()
                )
                _scannedDevices.value = deviceMap.values.sortedByDescending { it.rssi }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _isScanning.value = false
        }
    }

    fun connect(address: String, name: String) {
        stopScan()
        userInitiatedDisconnect = false
        targetAddress = address
        targetName = name
        _connectedDeviceName.value = name
        _connectedDeviceAddress.value = address
        _reconnectAttempt.value = 0
        _nextRetryDelayMs.value = 0L
        reconnectJob?.cancel()
        openGattConnection(address, isReconnect = false)
    }

    @SuppressLint("MissingPermission")
    private fun closeActiveGatt() {
        val gatt = activeGatt
        activeGatt = null
        commandChar = null
        descriptorQueue.clear()
        isWritingDescriptor = false
        telemetryRxBuffer.clear()
        ackRxBuffer.clear()
        if (gatt != null) {
            try {
                gatt.disconnect()
            } catch (_: Exception) {
            }
            try {
                gatt.close()
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openGattConnection(address: String, isReconnect: Boolean) {
        closeActiveGatt()
        val btAdapter = adapter ?: run {
            _linkStatus.value = LinkStatus.DISCONNECTED
            return
        }
        val device: BluetoothDevice = try {
            btAdapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            _linkStatus.value = LinkStatus.DISCONNECTED
            return
        }
        _linkStatus.value = if (isReconnect) LinkStatus.RECONNECTING else LinkStatus.CONNECTING
        try {
            activeGatt = device.connectGatt(
                context,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (_: SecurityException) {
            _linkStatus.value = LinkStatus.DISCONNECTED
        } catch (_: Exception) {
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        if (userInitiatedDisconnect) {
            _linkStatus.value = LinkStatus.DISCONNECTED
            return
        }
        val address = targetAddress ?: run {
            _linkStatus.value = LinkStatus.DISCONNECTED
            return
        }
        val attempt = _reconnectAttempt.value
        val delays = ContractConstants.BACKOFF_DELAYS_MS
        val delayMs = delays[attempt.coerceAtMost(delays.lastIndex)]
        _reconnectAttempt.value = attempt + 1
        _nextRetryDelayMs.value = delayMs
        _linkStatus.value = LinkStatus.RECONNECTING

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            closeActiveGatt()
            delay(delayMs)
            if (!userInitiatedDisconnect && targetAddress == address) {
                openGattConnection(address, isReconnect = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNextNotification(gatt: BluetoothGatt) {
        if (isWritingDescriptor) return
        val nextChar = descriptorQueue.pollFirst()
        if (nextChar == null) {
            _linkStatus.value = LinkStatus.CONNECTED
            _reconnectAttempt.value = 0
            _nextRetryDelayMs.value = 0L
            return
        }
        val localOk = try {
            gatt.setCharacteristicNotification(nextChar, true)
        } catch (_: SecurityException) {
            false
        }
        if (!localOk) {
            enableNextNotification(gatt)
            return
        }
        val descriptor = nextChar.getDescriptor(ContractConstants.CCCD_UUID)
        if (descriptor == null) {
            enableNextNotification(gatt)
            return
        }
        isWritingDescriptor = true
        val started = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == 0
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        } catch (_: Exception) {
            false
        }
        if (!started) {
            isWritingDescriptor = false
            enableNextNotification(gatt)
        }
    }

    private fun handleCharacteristicPayload(uuid: UUID, bytes: ByteArray) {
        val chunk = String(bytes, Charsets.UTF_8)
        when (uuid) {
            ContractConstants.TELEMETRY_CHAR_UUID -> {
                drainJsonObjects(chunk, telemetryRxBuffer) { json ->
                    TelemetryJsonCodec.parseTelemetry(json)?.let { frame ->
                        _telemetryStream.tryEmit(frame)
                    }
                }
            }
            ContractConstants.CONFIG_ACK_CHAR_UUID -> {
                drainJsonObjects(chunk, ackRxBuffer) { json ->
                    TelemetryJsonCodec.parseControlMessage(json)?.let { msg ->
                        _controlStream.tryEmit(msg)
                    }
                }
            }
        }
    }

    private fun drainJsonObjects(chunk: String, buffer: StringBuilder, onObject: (String) -> Unit) {
        if (chunk.trimStart().startsWith("{") && chunk.trimEnd().endsWith("}")) {
            onObject(chunk.trim())
            buffer.clear()
            return
        }
        buffer.append(chunk)
        val combined = buffer.toString()
        val lines = combined.split("\n")
        if (lines.size > 1) {
            for (i in 0 until lines.lastIndex) {
                val candidate = lines[i].trim()
                if (candidate.startsWith("{") && candidate.endsWith("}")) {
                    onObject(candidate)
                }
            }
            buffer.clear()
            buffer.append(lines.last())
        }
        val current = buffer.toString().trim()
        if (current.startsWith("{") && current.endsWith("}")) {
            onObject(current)
            buffer.clear()
        } else if (buffer.length > 4096) {
            buffer.clear()
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                try {
                    val requested = gatt.requestMtu(ContractConstants.TARGET_MTU)
                    if (!requested) {
                        gatt.discoverServices()
                    }
                } catch (_: Exception) {
                    scheduleReconnect()
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                if (userInitiatedDisconnect) {
                    closeActiveGatt()
                    _linkStatus.value = LinkStatus.DISCONNECTED
                } else {
                    scheduleReconnect()
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            _negotiatedMtu.value = mtu
            if (status == BluetoothGatt.GATT_SUCCESS && mtu < ContractConstants.MIN_MTU) {
                try {
                    gatt.requestMtu(ContractConstants.MIN_MTU)
                } catch (_: Exception) {
                }
            }
            try {
                gatt.discoverServices()
            } catch (_: Exception) {
                scheduleReconnect()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                scheduleReconnect()
                return
            }
            val service = gatt.getService(ContractConstants.SERVICE_UUID) ?: run {
                scheduleReconnect()
                return
            }
            commandChar = service.getCharacteristic(ContractConstants.COMMAND_RX_CHAR_UUID)
            descriptorQueue.clear()
            service.getCharacteristic(ContractConstants.TELEMETRY_CHAR_UUID)?.let {
                descriptorQueue.addLast(it)
            }
            service.getCharacteristic(ContractConstants.CONFIG_ACK_CHAR_UUID)?.let {
                descriptorQueue.addLast(it)
            }
            isWritingDescriptor = false
            enableNextNotification(gatt)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            isWritingDescriptor = false
            enableNextNotification(gatt)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val data = characteristic.value ?: return
            handleCharacteristicPayload(characteristic.uuid, data)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleCharacteristicPayload(characteristic.uuid, value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                @Suppress("DEPRECATION")
                val data = characteristic.value ?: return
                handleCharacteristicPayload(characteristic.uuid, data)
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                handleCharacteristicPayload(characteristic.uuid, value)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun sendCommand(json: String): Boolean {
        val gatt = activeGatt ?: return false
        val char = commandChar ?: return false
        val payload = json.toByteArray(Charsets.UTF_8)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val writeType = if (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                }
                gatt.writeCharacteristic(char, payload, writeType) == 0
            } else {
                @Suppress("DEPRECATION")
                char.writeType = if (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                }
                @Suppress("DEPRECATION")
                char.value = payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(char)
            }
        } catch (_: Exception) {
            false
        }
    }

    override fun disconnect() {
        userInitiatedDisconnect = true
        reconnectJob?.cancel()
        targetAddress = null
        targetName = null
        closeActiveGatt()
        _connectedDeviceName.value = null
        _connectedDeviceAddress.value = null
        _negotiatedMtu.value = 23
        _reconnectAttempt.value = 0
        _nextRetryDelayMs.value = 0L
        _linkStatus.value = LinkStatus.DISCONNECTED
    }

    override fun release() {
        stopScan()
        disconnect()
        scope.cancel()
    }
}
