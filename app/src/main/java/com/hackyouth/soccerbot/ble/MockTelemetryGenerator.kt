package com.hackyouth.soccerbot.ble

import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.ControlMessage
import com.hackyouth.soccerbot.model.Ds4State
import com.hackyouth.soccerbot.model.ImuState
import com.hackyouth.soccerbot.model.KickerState
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.model.MotorState
import com.hackyouth.soccerbot.model.RobotConfig
import com.hackyouth.soccerbot.model.RobotState
import com.hackyouth.soccerbot.model.SysState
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class MockScenarioState(
    val forceDrive: Boolean = false,
    val forceFaultLeft: Boolean = false,
    val forceFaultRight: Boolean = false,
    val forceDs4Lost: Boolean = false,
    val forceDegradedLink: Boolean = false,
    val enableBatteryAdc: Boolean = false,
    val forceKickerDisabled: Boolean = false
)

class MockTelemetryGenerator : TelemetryTransport {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _linkStatus = MutableStateFlow(LinkStatus.DISCONNECTED)
    override val linkStatus: StateFlow<LinkStatus> = _linkStatus.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    override val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow<String?>(null)
    override val connectedDeviceAddress: StateFlow<String?> = _connectedDeviceAddress.asStateFlow()

    private val _negotiatedMtu = MutableStateFlow(ContractConstants.TARGET_MTU)
    override val negotiatedMtu: StateFlow<Int> = _negotiatedMtu.asStateFlow()

    private val _reconnectAttempt = MutableStateFlow(0)
    override val reconnectAttempt: StateFlow<Int> = _reconnectAttempt.asStateFlow()

    private val _nextRetryDelayMs = MutableStateFlow(0L)
    override val nextRetryDelayMs: StateFlow<Long> = _nextRetryDelayMs.asStateFlow()

    private val _telemetryStream = MutableSharedFlow<TelemetryFrame>(extraBufferCapacity = 64)
    override val telemetryStream: SharedFlow<TelemetryFrame> = _telemetryStream.asSharedFlow()

    private val _controlStream = MutableSharedFlow<ControlMessage>(extraBufferCapacity = 32)
    override val controlStream: SharedFlow<ControlMessage> = _controlStream.asSharedFlow()

    private val _scenario = MutableStateFlow(MockScenarioState())
    val scenario: StateFlow<MockScenarioState> = _scenario.asStateFlow()

    private var streamJob: Job? = null
    private var tickCount = 0L
    private var espStartMs = 0L
    @Volatile
    private var estopActive = false
    @Volatile
    private var activeConfig = RobotConfig()
    @Volatile
    private var activeProfileName = "Match-Balanced"
    @Volatile
    private var configVersion = 1
    @Volatile
    private var kickActiveRemainingMs = 0
    @Volatile
    private var kickCooldownMs = 0
    @Volatile
    private var currentMotL = 0
    @Volatile
    private var currentMotR = 0

    fun updateScenario(transform: (MockScenarioState) -> MockScenarioState) {
        _scenario.value = transform(_scenario.value)
    }

    fun start() {
        streamJob?.cancel()
        tickCount = 0L
        espStartMs = System.currentTimeMillis()
        estopActive = false
        kickActiveRemainingMs = 0
        kickCooldownMs = 0
        _connectedDeviceName.value = "SoccerBot-02 (DEMO)"
        _connectedDeviceAddress.value = "DE:AD:BE:EF:00:02"
        _negotiatedMtu.value = ContractConstants.TARGET_MTU
        _linkStatus.value = LinkStatus.CONNECTED

        streamJob = scope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val elapsed = now - espStartMs
                val sc = _scenario.value
                val phaseSec = (tickCount / 20.0) % 16.0

                val state: RobotState
                val ly: Int
                val rx: Int
                val r2: Int
                val l1: Int
                val r1: Int

                if (estopActive) {
                    state = RobotState.STOP
                    ly = 0
                    rx = 0
                    r2 = 0
                    l1 = 0
                    r1 = 0
                    currentMotL = 0
                    currentMotR = 0
                } else if (sc.forceDs4Lost) {
                    state = RobotState.TIMEOUT
                    ly = 0
                    rx = 0
                    r2 = 0
                    l1 = 0
                    r1 = 0
                    currentMotL = 0
                    currentMotR = 0
                } else if (sc.forceDrive || phaseSec in 4.0..12.0) {
                    state = RobotState.DRIVE
                    val t = if (sc.forceDrive) tickCount / 20.0 else phaseSec - 4.0
                    ly = (sin(t * 1.1) * -620).roundToInt()
                    rx = (cos(t * 0.85) * 240).roundToInt()
                    r2 = if (sin(t * 0.7) > 0.2) 1023 else (abs(sin(t)) * 420).roundToInt()
                    l1 = if (sin(t * 0.9) > 0.4) 1 else 0
                    r1 = if (cos(t * 0.9) > 0.4) 1 else 0
                    val maxPwm = activeConfig.maxPwm
                    val targetL = ((ly * -0.75 + rx * 0.45) * maxPwm / 650.0).roundToInt().coerceIn(-maxPwm, maxPwm)
                    val targetR = ((ly * -0.75 - rx * 0.45) * maxPwm / 650.0).roundToInt().coerceIn(-maxPwm, maxPwm)
                    currentMotL = targetL
                    currentMotR = targetR
                } else if (phaseSec < 4.0) {
                    state = RobotState.READY
                    ly = 0
                    rx = 0
                    r2 = 0
                    l1 = 0
                    r1 = 0
                    currentMotL = 0
                    currentMotR = 0
                } else {
                    state = RobotState.STOP
                    ly = 0
                    rx = 0
                    r2 = 0
                    l1 = 0
                    r1 = 0
                    currentMotL = 0
                    currentMotR = 0
                }

                if (kickActiveRemainingMs > 0) {
                    kickActiveRemainingMs = (kickActiveRemainingMs - 50).coerceAtLeast(0)
                }
                if (kickCooldownMs > 0) {
                    kickCooldownMs = (kickCooldownMs - 50).coerceAtLeast(0)
                }

                val faultMask = (if (sc.forceFaultLeft) 1 else 0) or (if (sc.forceFaultRight) 2 else 0)
                val lLpwm = if (currentMotL >= 0) currentMotL else 0
                val lRpwm = if (currentMotL < 0) abs(currentMotL) else 0
                val rLpwm = if (currentMotR >= 0) currentMotR else 0
                val rRpwm = if (currentMotR < 0) abs(currentMotR) else 0
                val loopUs = 380 + (sin(tickCount * 0.17) * 55).roundToInt() +
                    (if (state == RobotState.DRIVE) 65 else 0) +
                    (if (faultMask != 0) 240 else 0)
                val ds4Age = if (sc.forceDs4Lost) 980 else (11 + abs(sin(tickCount * 0.11) * 9)).roundToInt()
                val heap = 184320 - ((tickCount % 40) * 64).toInt()
                val imuEnabled = activeConfig.imuAssist
                val imuYaw = if (imuEnabled) ((tickCount * 0.9) % 360.0) - 180.0 else null
                val imuRate = if (imuEnabled) sin(tickCount * 0.15) * 42.0 else null
                val vbatMv = if (sc.enableBatteryAdc) (11850 - (tickCount % 250) * 2).toInt() else null

                if (!sc.forceDegradedLink || tickCount % 4L == 0L) {
                    val baseFrame = TelemetryFrame(
                        t = elapsed,
                        id = 2,
                        st = state,
                        estop = estopActive,
                        ds4 = Ds4State(
                            conn = !sc.forceDs4Lost,
                            ageMs = ds4Age,
                            ly = ly,
                            rx = rx,
                            r2 = r2,
                            l1 = l1,
                            r1 = r1
                        ),
                        mot = MotorState(
                            l = currentMotL,
                            r = currentMotR,
                            lLpwm = lLpwm,
                            lRpwm = lRpwm,
                            rLpwm = rLpwm,
                            rRpwm = rRpwm,
                            flt = faultMask
                        ),
                        kick = KickerState(
                            en = !sc.forceKickerDisabled,
                            act = kickActiveRemainingMs > 0,
                            cdMs = kickCooldownMs
                        ),
                        imu = ImuState(
                            ok = imuEnabled,
                            yaw = imuYaw,
                            rate = imuRate
                        ),
                        sys = SysState(
                            vbatMv = vbatMv,
                            loopUs = loopUs,
                            heap = heap
                        ),
                        receivedAtMs = now
                    )
                    val encoded = TelemetryJsonCodec.encodeTelemetry(baseFrame)
                    _telemetryStream.tryEmit(baseFrame.copy(rawJson = encoded))
                }
                tickCount += 1L
                delay(if (sc.forceDegradedLink) 650L else 50L)
            }
        }
    }

    override fun sendCommand(json: String): Boolean {
        if (_linkStatus.value != LinkStatus.CONNECTED) return false
        val sc = _scenario.value
        scope.launch {
            val obj = try {
                JSONObject(json)
            } catch (_: Exception) {
                return@launch
            }
            val cmd = obj.optString("cmd")
            if (cmd == "ping" && sc.forceDegradedLink && (tickCount % 2L == 0L)) {
                return@launch
            }
            delay(if (sc.forceDegradedLink) 340L else 18L + (tickCount % 16L))
            val seq = obj.optInt("seq", 0)
            when (cmd) {
                "ping" -> {
                    val ts = obj.optLong("ts", System.currentTimeMillis())
                    _controlStream.emit(ControlMessage.Pong(ts = ts, espMs = System.currentTimeMillis() - espStartMs))
                }
                "get_config" -> {
                    _controlStream.emit(
                        ControlMessage.ConfigPayload(
                            seq = seq,
                            version = configVersion,
                            crc = activeConfig.computeCrcHex(),
                            profile = activeProfileName,
                            config = activeConfig
                        )
                    )
                }
                "apply_profile" -> {
                    val cfgObj = obj.optJSONObject("cfg") ?: JSONObject()
                    val parsed = TelemetryJsonCodec.parseConfigObject(cfgObj)
                    val validation = parsed.validate()
                    if (!validation.isValid) {
                        _controlStream.emit(
                            ControlMessage.Ack(
                                cmd = "apply_profile",
                                seq = seq,
                                ok = false,
                                saved = false,
                                crc = null,
                                estop = null,
                                err = "OUT_OF_RANGE",
                                field = validation.invalidFields.firstOrNull()
                            )
                        )
                    } else {
                        activeConfig = parsed
                        activeProfileName = obj.optString("profile", activeProfileName)
                        configVersion += 1
                        _controlStream.emit(
                            ControlMessage.Ack(
                                cmd = "apply_profile",
                                seq = seq,
                                ok = true,
                                saved = obj.optBoolean("save", true),
                                crc = activeConfig.computeCrcHex(),
                                estop = null,
                                err = null,
                                field = null
                            )
                        )
                    }
                }
                "test_kick" -> {
                    when {
                        estopActive -> _controlStream.emit(
                            ControlMessage.Ack("test_kick", seq, false, false, null, true, "ESTOP_ACTIVE", null)
                        )
                        sc.forceKickerDisabled -> _controlStream.emit(
                            ControlMessage.Ack("test_kick", seq, false, false, null, null, "KICKER_DISABLED", null)
                        )
                        currentMotL != 0 || currentMotR != 0 -> _controlStream.emit(
                            ControlMessage.Ack("test_kick", seq, false, false, null, null, "INTERLOCK_MOVING", null)
                        )
                        kickCooldownMs > 0 -> _controlStream.emit(
                            ControlMessage.Ack("test_kick", seq, false, false, null, null, "COOLDOWN_ACTIVE", null)
                        )
                        else -> {
                            val pulseMs = obj.optInt("pulse_ms", activeConfig.kickMs)
                            kickActiveRemainingMs = pulseMs.coerceIn(20, 200)
                            kickCooldownMs = activeConfig.kickCdMs
                            _controlStream.emit(
                                ControlMessage.Ack("test_kick", seq, true, false, null, null, null, null)
                            )
                        }
                    }
                }
                "estop" -> {
                    estopActive = true
                    currentMotL = 0
                    currentMotR = 0
                    _controlStream.emit(
                        ControlMessage.Ack("estop", seq, true, false, null, true, null, null)
                    )
                }
                "reset_estop" -> {
                    estopActive = false
                    _controlStream.emit(
                        ControlMessage.Ack("reset_estop", seq, true, false, null, false, null, null)
                    )
                }
            }
        }
        return true
    }

    override fun disconnect() {
        streamJob?.cancel()
        streamJob = null
        _linkStatus.value = LinkStatus.DISCONNECTED
        _connectedDeviceName.value = null
        _connectedDeviceAddress.value = null
    }

    override fun release() {
        disconnect()
        scope.cancel()
    }
}
