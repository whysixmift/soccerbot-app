package com.hackyouth.soccerbot.ble

import com.hackyouth.soccerbot.model.BleDeviceItem
import com.hackyouth.soccerbot.model.ControlMessage
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.model.TelemetryFrame
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface TelemetryTransport {
    val linkStatus: StateFlow<LinkStatus>
    val connectedDeviceName: StateFlow<String?>
    val connectedDeviceAddress: StateFlow<String?>
    val negotiatedMtu: StateFlow<Int>
    val reconnectAttempt: StateFlow<Int>
    val nextRetryDelayMs: StateFlow<Long>
    val telemetryStream: SharedFlow<TelemetryFrame>
    val controlStream: SharedFlow<ControlMessage>

    fun sendCommand(json: String): Boolean
    fun disconnect()
    fun release()
}

interface BleScannerSource {
    val scannedDevices: StateFlow<List<BleDeviceItem>>
    val isScanning: StateFlow<Boolean>
    fun startScan()
    fun stopScan()
}
