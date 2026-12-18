package com.hackyouth.soccerbot.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hackyouth.soccerbot.ble.BleManager
import com.hackyouth.soccerbot.ble.MockScenarioState
import com.hackyouth.soccerbot.ble.MockTelemetryGenerator
import com.hackyouth.soccerbot.ble.TelemetryTransport
import com.hackyouth.soccerbot.data.local.BlackboxFrameEntity
import com.hackyouth.soccerbot.data.local.BlackboxSessionEntity
import com.hackyouth.soccerbot.data.local.PreferencesManager
import com.hackyouth.soccerbot.data.local.SoccerBotDatabase
import com.hackyouth.soccerbot.data.local.TuningProfileEntity
import com.hackyouth.soccerbot.data.repository.SoccerBotRepository
import com.hackyouth.soccerbot.ml.AutoTuneEngine
import com.hackyouth.soccerbot.ml.AutoTuneResult
import com.hackyouth.soccerbot.ml.TuneObjective
import com.hackyouth.soccerbot.model.AppLanguage
import com.hackyouth.soccerbot.model.BleDeviceItem
import com.hackyouth.soccerbot.model.ConsoleTab
import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.ControlMessage
import com.hackyouth.soccerbot.model.KickerInterlockState
import com.hackyouth.soccerbot.model.KickerLockReason
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.model.RobotConfig
import com.hackyouth.soccerbot.model.RobotState
import com.hackyouth.soccerbot.model.TelemetryFrame
import com.hackyouth.soccerbot.model.TelemetryJsonCodec
import com.hackyouth.soccerbot.util.ExportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

sealed class FeedbackBanner {
    data class ConfigLoaded(val crc: String) : FeedbackBanner()
    data class ProfileSaved(val crc: String) : FeedbackBanner()
    data object KickOk : FeedbackBanner()
    data object EstopSent : FeedbackBanner()
    data object ResetEstopOk : FeedbackBanner()
    data class CommandError(val cmd: String, val err: String, val field: String?) : FeedbackBanner()
    data class LocalProfileSaved(val name: String) : FeedbackBanner()
    data object LocalProfileDeleted : FeedbackBanner()
    data object ExportSaved : FeedbackBanner()
    data class ExportFailed(val message: String) : FeedbackBanner()
}

data class PendingSafExport(
    val fileName: String,
    val mimeType: String,
    val content: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = SoccerBotDatabase.getInstance(application)
    private val repository = SoccerBotRepository(
        database.tuningProfileDao(),
        database.blackboxDao()
    )
    private val preferences = PreferencesManager(application)
    val bleManager = BleManager(application)
    private val mockGenerator = MockTelemetryGenerator()

    private val seqCounter = AtomicInteger(0)
    private val sentPings = LinkedHashMap<Long, Boolean>()
    private val ringBufferArray = ArrayDeque<TelemetryFrame>(ContractConstants.RING_BUFFER_CAPACITY + 2)
    private val recordBatch = mutableListOf<TelemetryFrame>()

    private var activeTransport: TelemetryTransport = bleManager
    private var transportJobs: List<Job> = emptyList()
    private var heartbeatJob: Job? = null
    private var recordFlushJob: Job? = null
    private var recordingSessionId: Long? = null
    private var recordingStartMs: Long = 0L
    private var recordingFrameCount: Int = 0
    private var lastActivityMs: Long = 0L

    private val _selectedTab = MutableStateFlow(ConsoleTab.TELEMETRY)
    val selectedTab: StateFlow<ConsoleTab> = _selectedTab.asStateFlow()

    private val _isMockMode = MutableStateFlow(false)
    val isMockMode: StateFlow<Boolean> = _isMockMode.asStateFlow()

    private val _enteredConsole = MutableStateFlow(false)
    val enteredConsole: StateFlow<Boolean> = _enteredConsole.asStateFlow()

    private val _effectiveLinkStatus = MutableStateFlow(LinkStatus.DISCONNECTED)
    val effectiveLinkStatus: StateFlow<LinkStatus> = _effectiveLinkStatus.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow<String?>(null)
    val connectedDeviceAddress: StateFlow<String?> = _connectedDeviceAddress.asStateFlow()

    private val _negotiatedMtu = MutableStateFlow(23)
    val negotiatedMtu: StateFlow<Int> = _negotiatedMtu.asStateFlow()

    private val _reconnectAttempt = MutableStateFlow(0)
    val reconnectAttempt: StateFlow<Int> = _reconnectAttempt.asStateFlow()

    private val _nextRetryDelayMs = MutableStateFlow(0L)
    val nextRetryDelayMs: StateFlow<Long> = _nextRetryDelayMs.asStateFlow()

    private val _latestTelemetry = MutableStateFlow<TelemetryFrame?>(null)
    val latestTelemetry: StateFlow<TelemetryFrame?> = _latestTelemetry.asStateFlow()

    private val _telemetryHistory = MutableStateFlow<List<TelemetryFrame>>(emptyList())
    val telemetryHistory: StateFlow<List<TelemetryFrame>> = _telemetryHistory.asStateFlow()

    private val _rttMs = MutableStateFlow<Int?>(null)
    val rttMs: StateFlow<Int?> = _rttMs.asStateFlow()

    private val _packetLossPct = MutableStateFlow(0)
    val packetLossPct: StateFlow<Int> = _packetLossPct.asStateFlow()

    private val _editingConfig = MutableStateFlow(RobotConfig())
    val editingConfig: StateFlow<RobotConfig> = _editingConfig.asStateFlow()

    private val _lastSyncedEspConfig = MutableStateFlow<RobotConfig?>(null)
    val lastSyncedEspConfig: StateFlow<RobotConfig?> = _lastSyncedEspConfig.asStateFlow()

    private val _selectedProfileId = MutableStateFlow<Long?>(null)
    val selectedProfileId: StateFlow<Long?> = _selectedProfileId.asStateFlow()

    private val _selectedProfileName = MutableStateFlow("Match-Balanced")
    val selectedProfileName: StateFlow<String> = _selectedProfileName.asStateFlow()

    private val _activeEspCrc = MutableStateFlow<String?>(null)
    val activeEspCrc: StateFlow<String?> = _activeEspCrc.asStateFlow()

    private val _activeEspVersion = MutableStateFlow<Int?>(null)
    val activeEspVersion: StateFlow<Int?> = _activeEspVersion.asStateFlow()

    private val _isTelemetryPaused = MutableStateFlow(false)
    val isTelemetryPaused: StateFlow<Boolean> = _isTelemetryPaused.asStateFlow()

    private val _pausedTelemetrySnapshot = MutableStateFlow<List<TelemetryFrame>>(emptyList())
    val pausedTelemetrySnapshot: StateFlow<List<TelemetryFrame>> = _pausedTelemetrySnapshot.asStateFlow()

    private val _pausedLatestFrame = MutableStateFlow<TelemetryFrame?>(null)
    val pausedLatestFrame: StateFlow<TelemetryFrame?> = _pausedLatestFrame.asStateFlow()

    private val _replaySession = MutableStateFlow<BlackboxSessionEntity?>(null)
    val replaySession: StateFlow<BlackboxSessionEntity?> = _replaySession.asStateFlow()

    private val _replayFrames = MutableStateFlow<List<BlackboxFrameEntity>>(emptyList())
    val replayFrames: StateFlow<List<BlackboxFrameEntity>> = _replayFrames.asStateFlow()

    private val _autoTuneResult = MutableStateFlow<AutoTuneResult?>(null)
    val autoTuneResult: StateFlow<AutoTuneResult?> = _autoTuneResult.asStateFlow()

    private val _autoTuneObjective = MutableStateFlow(TuneObjective.BALANCED)
    val autoTuneObjective: StateFlow<TuneObjective> = _autoTuneObjective.asStateFlow()

    val mockScenario: StateFlow<MockScenarioState> = mockGenerator.scenario

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _recordedFrames = MutableStateFlow(0)
    val recordedFrames: StateFlow<Int> = _recordedFrames.asStateFlow()

    private val _feedback = MutableSharedFlow<FeedbackBanner>(extraBufferCapacity = 16)
    val feedback: SharedFlow<FeedbackBanner> = _feedback.asSharedFlow()

    private val _pendingSafExport = MutableStateFlow<PendingSafExport?>(null)
    val pendingSafExport: StateFlow<PendingSafExport?> = _pendingSafExport.asStateFlow()

    val scannedDevices: StateFlow<List<BleDeviceItem>> = bleManager.scannedDevices
    val isScanning: StateFlow<Boolean> = bleManager.isScanning

    val language: StateFlow<AppLanguage> = preferences.languageFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppLanguage.SYSTEM
    )

    val profiles: StateFlow<List<TuningProfileEntity>> = repository.profiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val sessions: StateFlow<List<BlackboxSessionEntity>> = repository.sessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            repository.seedPresetsIfEmpty()
        }
        viewModelScope.launch {
            profiles.collect { list ->
                if (_selectedProfileId.value == null && list.isNotEmpty()) {
                    selectProfile(list.first())
                }
            }
        }
        bindTransport(bleManager)
        startHeartbeatLoop()
    }

    private fun bindTransport(transport: TelemetryTransport) {
        transportJobs.forEach { it.cancel() }
        activeTransport = transport
        val jobs = mutableListOf<Job>()
        jobs += viewModelScope.launch {
            transport.linkStatus.collect { status ->
                if (status == LinkStatus.CONNECTED) {
                    lastActivityMs = System.currentTimeMillis()
                    _enteredConsole.value = true
                    _effectiveLinkStatus.value = LinkStatus.CONNECTED
                    pullConfigFromEsp32()
                } else {
                    _effectiveLinkStatus.value = status
                }
            }
        }
        jobs += viewModelScope.launch {
            transport.connectedDeviceName.collect { _connectedDeviceName.value = it }
        }
        jobs += viewModelScope.launch {
            transport.connectedDeviceAddress.collect { _connectedDeviceAddress.value = it }
        }
        jobs += viewModelScope.launch {
            transport.negotiatedMtu.collect { _negotiatedMtu.value = it }
        }
        jobs += viewModelScope.launch {
            transport.reconnectAttempt.collect { _reconnectAttempt.value = it }
        }
        jobs += viewModelScope.launch {
            transport.nextRetryDelayMs.collect { _nextRetryDelayMs.value = it }
        }
        jobs += viewModelScope.launch {
            transport.telemetryStream.collect { frame ->
                handleIncomingTelemetry(frame)
            }
        }
        jobs += viewModelScope.launch {
            transport.controlStream.collect { msg ->
                handleControlMessage(msg)
            }
        }
        transportJobs = jobs
    }

    private fun handleIncomingTelemetry(frame: TelemetryFrame) {
        val now = System.currentTimeMillis()
        lastActivityMs = now
        if (_effectiveLinkStatus.value == LinkStatus.LINK_DEGRADED) {
            _effectiveLinkStatus.value = LinkStatus.CONNECTED
        }
        _latestTelemetry.value = frame
        synchronized(ringBufferArray) {
            ringBufferArray.addLast(frame)
            while (ringBufferArray.size > ContractConstants.RING_BUFFER_CAPACITY) {
                ringBufferArray.removeFirst()
            }
            _telemetryHistory.value = ringBufferArray.toList()
        }
        if (_isRecording.value) {
            synchronized(recordBatch) {
                recordBatch.add(frame)
                recordingFrameCount += 1
            }
            _recordedFrames.value = recordingFrameCount
            _recordingDurationMs.value = now - recordingStartMs
        }
    }

    private fun handleControlMessage(msg: ControlMessage) {
        val now = System.currentTimeMillis()
        lastActivityMs = now
        if (_effectiveLinkStatus.value == LinkStatus.LINK_DEGRADED) {
            _effectiveLinkStatus.value = LinkStatus.CONNECTED
        }
        when (msg) {
            is ControlMessage.Pong -> {
                val rtt = (now - msg.ts).coerceAtLeast(0L).toInt()
                _rttMs.value = rtt
                synchronized(sentPings) {
                    if (sentPings.containsKey(msg.ts)) {
                        sentPings[msg.ts] = true
                    }
                    recomputePacketLoss(now)
                }
            }
            is ControlMessage.ConfigPayload -> {
                _editingConfig.value = msg.config
                _lastSyncedEspConfig.value = msg.config
                _selectedProfileName.value = msg.profile
                _activeEspCrc.value = msg.crc
                _activeEspVersion.value = msg.version
                _feedback.tryEmit(FeedbackBanner.ConfigLoaded(msg.crc))
            }
            is ControlMessage.Ack -> {
                if (msg.ok) {
                    when (msg.cmd) {
                        "apply_profile" -> {
                            msg.crc?.let { _activeEspCrc.value = it }
                            _lastSyncedEspConfig.value = _editingConfig.value
                            _feedback.tryEmit(FeedbackBanner.ProfileSaved(msg.crc ?: "-"))
                        }
                        "test_kick" -> _feedback.tryEmit(FeedbackBanner.KickOk)
                        "estop" -> _feedback.tryEmit(FeedbackBanner.EstopSent)
                        "reset_estop" -> _feedback.tryEmit(FeedbackBanner.ResetEstopOk)
                    }
                } else {
                    _feedback.tryEmit(
                        FeedbackBanner.CommandError(
                            cmd = msg.cmd,
                            err = msg.err ?: "ERROR",
                            field = msg.field
                        )
                    )
                }
            }
        }
    }

    private fun recomputePacketLoss(now: Long) {
        val cutoff = now - ContractConstants.LOSS_WINDOW_MS
        val iterator = sentPings.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key < cutoff) {
                iterator.remove()
            }
        }
        val total = sentPings.size
        if (total == 0) {
            _packetLossPct.value = 0
            return
        }
        val acked = sentPings.values.count { it }
        val lost = total - acked
        _packetLossPct.value = ((lost * 100f) / total).toInt().coerceIn(0, 100)
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                val transportStatus = activeTransport.linkStatus.value
                val now = System.currentTimeMillis()
                if (transportStatus == LinkStatus.CONNECTED) {
                    if (lastActivityMs > 0L && (now - lastActivityMs) > ContractConstants.LINK_DEGRADED_TIMEOUT_MS) {
                        _effectiveLinkStatus.value = LinkStatus.LINK_DEGRADED
                    }
                    synchronized(sentPings) {
                        sentPings[now] = false
                        recomputePacketLoss(now)
                    }
                    activeTransport.sendCommand(TelemetryJsonCodec.buildPingCommand(now))
                } else {
                    _effectiveLinkStatus.value = transportStatus
                }
                delay(ContractConstants.HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    fun selectTab(tab: ConsoleTab) {
        _selectedTab.value = tab
    }

    fun startBleScan() {
        bleManager.startScan()
    }

    fun stopBleScan() {
        bleManager.stopScan()
    }

    fun connectToBleDevice(device: BleDeviceItem) {
        if (_isMockMode.value) {
            mockGenerator.disconnect()
            _isMockMode.value = false
            viewModelScope.launch { preferences.setMockMode(false) }
            bindTransport(bleManager)
        }
        resetTelemetryBuffers()
        viewModelScope.launch { preferences.setLastAddress(device.address) }
        bleManager.connect(device.address, device.name)
    }

    fun launchDemoMode() {
        bleManager.stopScan()
        bleManager.disconnect()
        resetTelemetryBuffers()
        _isMockMode.value = true
        viewModelScope.launch { preferences.setMockMode(true) }
        bindTransport(mockGenerator)
        mockGenerator.start()
        _selectedTab.value = ConsoleTab.TELEMETRY
        _enteredConsole.value = true
    }

    fun setMockModeEnabled(enabled: Boolean) {
        if (enabled == _isMockMode.value) return
        if (enabled) {
            launchDemoMode()
        } else {
            disconnectCurrent()
        }
    }

    fun disconnectCurrent() {
        if (_isRecording.value) {
            stopRecording()
        }
        mockGenerator.disconnect()
        bleManager.disconnect()
        _isMockMode.value = false
        viewModelScope.launch { preferences.setMockMode(false) }
        bindTransport(bleManager)
        _enteredConsole.value = false
        _rttMs.value = null
        _packetLossPct.value = 0
        synchronized(sentPings) { sentPings.clear() }
        resetTelemetryBuffers()
    }

    private fun resetTelemetryBuffers() {
        synchronized(ringBufferArray) { ringBufferArray.clear() }
        _telemetryHistory.value = emptyList()
        _latestTelemetry.value = null
        _isTelemetryPaused.value = false
        _pausedTelemetrySnapshot.value = emptyList()
        _pausedLatestFrame.value = null
        _activeEspCrc.value = null
        _activeEspVersion.value = null
        _lastSyncedEspConfig.value = null
        lastActivityMs = 0L
    }

    fun toggleTelemetryPause() {
        if (_isTelemetryPaused.value) {
            _isTelemetryPaused.value = false
        } else {
            _pausedTelemetrySnapshot.value = _telemetryHistory.value
            _pausedLatestFrame.value = _latestTelemetry.value
            _isTelemetryPaused.value = true
        }
    }

    fun revertToSyncedConfig() {
        val synced = _lastSyncedEspConfig.value ?: return
        _editingConfig.value = synced
    }

    fun updateMockScenario(transform: (MockScenarioState) -> MockScenarioState) {
        mockGenerator.updateScenario(transform)
    }

    fun openSessionReplay(session: BlackboxSessionEntity) {
        viewModelScope.launch {
            val frames = withContext(Dispatchers.IO) { repository.getFramesForSession(session.id) }
            _replayFrames.value = frames
            _replaySession.value = session
        }
    }

    fun closeSessionReplay() {
        _replaySession.value = null
        _replayFrames.value = emptyList()
    }

    fun setAutoTuneObjective(objective: TuneObjective) {
        _autoTuneObjective.value = objective
        if (_autoTuneResult.value != null) {
            runAutoTuneFromLive(objective)
        }
    }

    fun runAutoTuneFromLive(objective: TuneObjective = _autoTuneObjective.value) {
        _autoTuneObjective.value = objective
        val frames = _telemetryHistory.value
        val cfg = _editingConfig.value
        viewModelScope.launch(Dispatchers.Default) {
            val result = AutoTuneEngine.analyzeFrames(
                frames = frames,
                currentConfig = cfg,
                objective = objective,
                sourceLabel = "LIVE BUFFER (${frames.size}f)"
            )
            _autoTuneResult.value = result
        }
    }

    fun runAutoTuneFromSession(session: BlackboxSessionEntity, objective: TuneObjective = _autoTuneObjective.value) {
        _autoTuneObjective.value = objective
        val cfg = _editingConfig.value
        viewModelScope.launch(Dispatchers.Default) {
            val frames = repository.getFramesForSession(session.id)
            val result = AutoTuneEngine.analyzeBlackboxFrames(
                frames = frames,
                currentConfig = cfg,
                objective = objective,
                sourceLabel = "${session.name} (${frames.size}f)"
            )
            _autoTuneResult.value = result
        }
    }

    fun applyAutoTuneResult() {
        val result = _autoTuneResult.value ?: return
        val candidate = result.suggestedConfig
        if (isMotorMoving()) {
            _editingConfig.value = candidate.copy(
                invLeft = _editingConfig.value.invLeft,
                invRight = _editingConfig.value.invRight
            )
        } else {
            _editingConfig.value = candidate
        }
        _autoTuneResult.value = null
    }

    fun dismissAutoTuneResult() {
        _autoTuneResult.value = null
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(language)
        }
    }

    fun computeKickerInterlock(): KickerInterlockState {
        val frame = _latestTelemetry.value
            ?: return KickerInterlockState(false, KickerLockReason.KICKER_DISABLED)
        return when {
            frame.estop -> KickerInterlockState(false, KickerLockReason.ESTOP_ACTIVE)
            !frame.kick.en -> KickerInterlockState(false, KickerLockReason.KICKER_DISABLED)
            frame.mot.isMoving -> KickerInterlockState(false, KickerLockReason.MOTORS_MOVING)
            frame.kick.cdMs > 0 -> KickerInterlockState(false, KickerLockReason.COOLDOWN_ACTIVE)
            else -> KickerInterlockState(true, null)
        }
    }

    fun sendEstop() {
        val seq = seqCounter.incrementAndGet()
        activeTransport.sendCommand(TelemetryJsonCodec.buildEstopCommand(seq, "app_button"))
    }

    fun sendResetEstop() {
        val seq = seqCounter.incrementAndGet()
        activeTransport.sendCommand(TelemetryJsonCodec.buildResetEstopCommand(seq))
    }

    fun sendTestKick() {
        if (!computeKickerInterlock().canFire) return
        val seq = seqCounter.incrementAndGet()
        val pulseMs = _editingConfig.value.kickMs.coerceIn(
            ContractConstants.KICK_MS_MIN,
            ContractConstants.KICK_MS_MAX
        )
        activeTransport.sendCommand(TelemetryJsonCodec.buildTestKickCommand(seq, pulseMs))
    }

    fun pullConfigFromEsp32() {
        val seq = seqCounter.incrementAndGet()
        activeTransport.sendCommand(TelemetryJsonCodec.buildGetConfigCommand(seq))
    }

    fun pushEditingConfigToEsp32(): Boolean {
        val cfg = _editingConfig.value
        val validation = cfg.validate()
        if (!validation.isValid) {
            _feedback.tryEmit(
                FeedbackBanner.CommandError(
                    cmd = "apply_profile",
                    err = "OUT_OF_RANGE",
                    field = validation.invalidFields.firstOrNull()
                )
            )
            return false
        }
        val seq = seqCounter.incrementAndGet()
        val json = TelemetryJsonCodec.buildApplyProfileCommand(
            seq = seq,
            profileName = _selectedProfileName.value,
            config = cfg,
            save = true
        )
        return activeTransport.sendCommand(json)
    }

    fun isRobotDriving(): Boolean {
        return _latestTelemetry.value?.st == RobotState.DRIVE
    }

    fun isMotorMoving(): Boolean {
        return _latestTelemetry.value?.mot?.isMoving == true
    }

    fun selectProfile(entity: TuningProfileEntity) {
        _selectedProfileId.value = entity.id
        _selectedProfileName.value = entity.name
        _editingConfig.value = entity.toRobotConfig()
    }

    fun updateEditingConfig(transform: (RobotConfig) -> RobotConfig) {
        val current = _editingConfig.value
        val updated = transform(current)
        if ((updated.invLeft != current.invLeft || updated.invRight != current.invRight) && isMotorMoving()) {
            return
        }
        _editingConfig.value = updated
    }

    fun saveCurrentProfileChanges() {
        val id = _selectedProfileId.value ?: 0L
        val name = _selectedProfileName.value.ifBlank { "Custom-Profile" }
        val cfg = _editingConfig.value
        if (!cfg.validate().isValid) return
        val existingPreset = profiles.value.firstOrNull { it.id == id }?.isPreset == true
        viewModelScope.launch {
            val savedId = repository.saveProfile(
                name = name,
                config = cfg,
                existingId = id,
                isPreset = existingPreset
            )
            _selectedProfileId.value = savedId
            _feedback.tryEmit(FeedbackBanner.LocalProfileSaved(name))
        }
    }

    fun createNewProfile(name: String, copyFromCurrent: Boolean = true) {
        val trimmed = name.trim().ifBlank { "Profile-${System.currentTimeMillis() % 1000}" }
        val cfg = if (copyFromCurrent) _editingConfig.value else RobotConfig()
        viewModelScope.launch {
            val newId = repository.saveProfile(name = trimmed, config = cfg, existingId = 0L, isPreset = false)
            _selectedProfileId.value = newId
            _selectedProfileName.value = trimmed
            _editingConfig.value = cfg
            _feedback.tryEmit(FeedbackBanner.LocalProfileSaved(trimmed))
        }
    }

    fun renameSelectedProfile(newName: String) {
        val id = _selectedProfileId.value ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val existing = profiles.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            repository.saveProfile(
                name = trimmed,
                config = _editingConfig.value,
                existingId = id,
                isPreset = existing.isPreset
            )
            _selectedProfileName.value = trimmed
            _feedback.tryEmit(FeedbackBanner.LocalProfileSaved(trimmed))
        }
    }

    fun deleteProfile(entity: TuningProfileEntity) {
        viewModelScope.launch {
            repository.deleteProfile(entity.id)
            if (_selectedProfileId.value == entity.id) {
                val fallback = profiles.value.firstOrNull { it.id != entity.id }
                if (fallback != null) {
                    selectProfile(fallback)
                } else {
                    _selectedProfileId.value = null
                    _selectedProfileName.value = "Default"
                    _editingConfig.value = RobotConfig()
                }
            }
            _feedback.tryEmit(FeedbackBanner.LocalProfileDeleted)
        }
    }

    fun startRecording(customName: String? = null) {
        if (_isRecording.value) return
        val now = System.currentTimeMillis()
        val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val robotId = _latestTelemetry.value?.id ?: 0
        val name = customName?.trim().takeUnless { it.isNullOrBlank() }
            ?: "BOT-${String.format(Locale.US, "%02d", robotId)}_${formatter.format(Date(now))}"
        viewModelScope.launch {
            val sessionId = repository.createSession(name = name, robotId = robotId, startedAtMs = now)
            recordingSessionId = sessionId
            recordingStartMs = now
            recordingFrameCount = 0
            synchronized(recordBatch) { recordBatch.clear() }
            _recordingDurationMs.value = 0L
            _recordedFrames.value = 0
            _isRecording.value = true
            startRecordFlusher()
        }
    }

    private fun startRecordFlusher() {
        recordFlushJob?.cancel()
        recordFlushJob = viewModelScope.launch {
            while (isActive && _isRecording.value) {
                delay(500L)
                flushRecordBatch(finalize = false)
            }
        }
    }

    private suspend fun flushRecordBatch(finalize: Boolean) {
        val sessionId = recordingSessionId ?: return
        val snapshot: List<TelemetryFrame>
        val count: Int
        synchronized(recordBatch) {
            snapshot = recordBatch.toList()
            recordBatch.clear()
            count = recordingFrameCount
        }
        val now = System.currentTimeMillis()
        val duration = (now - recordingStartMs).coerceAtLeast(0L)
        if (snapshot.isNotEmpty()) {
            repository.insertFrames(sessionId, snapshot)
        }
        repository.updateSessionStats(
            sessionId = sessionId,
            endedAtMs = if (finalize) now else 0L,
            durationMs = duration,
            frameCount = count
        )
    }

    fun stopRecording() {
        if (!_isRecording.value) return
        _isRecording.value = false
        recordFlushJob?.cancel()
        viewModelScope.launch {
            flushRecordBatch(finalize = true)
            recordingSessionId = null
        }
    }

    fun deleteSession(session: BlackboxSessionEntity) {
        viewModelScope.launch {
            repository.deleteSession(session.id)
        }
    }

    fun shareSessionCsv(session: BlackboxSessionEntity) {
        viewModelScope.launch {
            val frames = withContext(Dispatchers.IO) { repository.getFramesForSession(session.id) }
            val csv = ExportHelper.buildCsv(frames)
            val fileName = "${ExportHelper.sanitizeFileName(session.name)}.csv"
            val result = ExportHelper.shareTextFile(getApplication(), fileName, "text/csv", csv)
            result.onFailure {
                _feedback.tryEmit(FeedbackBanner.ExportFailed(it.message ?: "error"))
            }
        }
    }

    fun shareSessionJson(session: BlackboxSessionEntity) {
        viewModelScope.launch {
            val frames = withContext(Dispatchers.IO) { repository.getFramesForSession(session.id) }
            val json = ExportHelper.buildJson(session, frames)
            val fileName = "${ExportHelper.sanitizeFileName(session.name)}.json"
            val result = ExportHelper.shareTextFile(getApplication(), fileName, "application/json", json)
            result.onFailure {
                _feedback.tryEmit(FeedbackBanner.ExportFailed(it.message ?: "error"))
            }
        }
    }

    fun prepareSafExportCsv(session: BlackboxSessionEntity) {
        viewModelScope.launch {
            val frames = withContext(Dispatchers.IO) { repository.getFramesForSession(session.id) }
            val csv = ExportHelper.buildCsv(frames)
            _pendingSafExport.value = PendingSafExport(
                fileName = "${ExportHelper.sanitizeFileName(session.name)}.csv",
                mimeType = "text/csv",
                content = csv
            )
        }
    }

    fun prepareSafExportJson(session: BlackboxSessionEntity) {
        viewModelScope.launch {
            val frames = withContext(Dispatchers.IO) { repository.getFramesForSession(session.id) }
            val json = ExportHelper.buildJson(session, frames)
            _pendingSafExport.value = PendingSafExport(
                fileName = "${ExportHelper.sanitizeFileName(session.name)}.json",
                mimeType = "application/json",
                content = json
            )
        }
    }

    fun completeSafExport(uri: Uri?) {
        val pending = _pendingSafExport.value
        _pendingSafExport.value = null
        if (uri == null || pending == null) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = ExportHelper.writeToUri(getApplication(), uri, pending.content)
            result.onSuccess {
                _feedback.tryEmit(FeedbackBanner.ExportSaved)
            }.onFailure {
                _feedback.tryEmit(FeedbackBanner.ExportFailed(it.message ?: "error"))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        heartbeatJob?.cancel()
        recordFlushJob?.cancel()
        transportJobs.forEach { it.cancel() }
        bleManager.release()
        mockGenerator.release()
    }
}
