package com.hackyouth.soccerbot.model

import org.json.JSONObject
import java.util.zip.CRC32

enum class RobotState(val wireName: String) {
    WAIT("WAIT"),
    CENTER("CENTER"),
    READY("READY"),
    DRIVE("DRIVE"),
    STOP("STOP"),
    TIMEOUT("TIMEOUT");

    companion object {
        fun fromWire(raw: String?): RobotState {
            return entries.firstOrNull { it.wireName.equals(raw, ignoreCase = true) } ?: WAIT
        }
    }
}

enum class LinkStatus {
    DISCONNECTED,
    CONNECTING,
    RECONNECTING,
    CONNECTED,
    LINK_DEGRADED
}

enum class BrakeMode(val wireName: String) {
    COAST("coast"),
    BRAKE("brake");

    companion object {
        fun fromWire(raw: String?): BrakeMode {
            return entries.firstOrNull { it.wireName.equals(raw, ignoreCase = true) } ?: COAST
        }
    }
}

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    INDONESIAN("in");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code == code } ?: SYSTEM
        }
    }
}

enum class ConsoleTab {
    TELEMETRY,
    TUNING,
    BLACKBOX,
    SETTINGS
}

data class Ds4State(
    val conn: Boolean = false,
    val ageMs: Int = 0,
    val ly: Int = 0,
    val rx: Int = 0,
    val r2: Int = 0,
    val l1: Int = 0,
    val r1: Int = 0
)

data class MotorState(
    val l: Int = 0,
    val r: Int = 0,
    val lLpwm: Int = 0,
    val lRpwm: Int = 0,
    val rLpwm: Int = 0,
    val rRpwm: Int = 0,
    val flt: Int = 0
) {
    val isMoving: Boolean get() = l != 0 || r != 0
    val hasLeftFault: Boolean get() = (flt and 1) != 0
    val hasRightFault: Boolean get() = (flt and 2) != 0
}

data class KickerState(
    val en: Boolean = true,
    val act: Boolean = false,
    val cdMs: Int = 0
)

data class ImuState(
    val ok: Boolean = false,
    val yaw: Double? = null,
    val rate: Double? = null
)

data class SysState(
    val vbatMv: Int? = null,
    val loopUs: Int = 0,
    val heap: Int = 0
)

data class TelemetryFrame(
    val t: Long = 0L,
    val id: Int = 0,
    val st: RobotState = RobotState.WAIT,
    val estop: Boolean = false,
    val ds4: Ds4State = Ds4State(),
    val mot: MotorState = MotorState(),
    val kick: KickerState = KickerState(),
    val imu: ImuState = ImuState(),
    val sys: SysState = SysState(),
    val receivedAtMs: Long = System.currentTimeMillis(),
    val rawJson: String = ""
)

data class RobotConfig(
    val basePwm: Int = ContractConstants.BASE_PWM_DEFAULT,
    val maxPwm: Int = ContractConstants.MAX_PWM_DEFAULT,
    val turnPwm: Int = ContractConstants.TURN_PWM_DEFAULT,
    val slewStep: Int = ContractConstants.SLEW_STEP_DEFAULT,
    val deadzone: Int = ContractConstants.DEADZONE_DEFAULT,
    val expoPct: Int = ContractConstants.EXPO_PCT_DEFAULT,
    val kickMs: Int = ContractConstants.KICK_MS_DEFAULT,
    val kickCdMs: Int = ContractConstants.KICK_CD_MS_DEFAULT,
    val brakeMode: BrakeMode = BrakeMode.COAST,
    val invLeft: Boolean = true,
    val invRight: Boolean = false,
    val imuAssist: Boolean = false
) {
    fun validate(): ConfigValidationResult {
        val errors = mutableListOf<String>()
        if (basePwm !in ContractConstants.BASE_PWM_MIN..ContractConstants.BASE_PWM_MAX) errors.add("base_pwm")
        if (maxPwm !in ContractConstants.MAX_PWM_MIN..ContractConstants.MAX_PWM_MAX) errors.add("max_pwm")
        if (basePwm > maxPwm) errors.add("base_pwm>max_pwm")
        if (turnPwm !in ContractConstants.TURN_PWM_MIN..ContractConstants.TURN_PWM_MAX) errors.add("turn_pwm")
        if (slewStep !in ContractConstants.SLEW_STEP_MIN..ContractConstants.SLEW_STEP_MAX) errors.add("slew_step")
        if (deadzone !in ContractConstants.DEADZONE_MIN..ContractConstants.DEADZONE_MAX) errors.add("deadzone")
        if (expoPct !in ContractConstants.EXPO_PCT_MIN..ContractConstants.EXPO_PCT_MAX) errors.add("expo_pct")
        if (kickMs !in ContractConstants.KICK_MS_MIN..ContractConstants.KICK_MS_MAX) errors.add("kick_ms")
        if (kickCdMs !in ContractConstants.KICK_CD_MS_MIN..ContractConstants.KICK_CD_MS_MAX) errors.add("kick_cd_ms")
        return ConfigValidationResult(
            isValid = errors.isEmpty(),
            baseExceedsMax = basePwm > maxPwm,
            invalidFields = errors
        )
    }

    fun toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("base_pwm", basePwm)
            put("max_pwm", maxPwm)
            put("turn_pwm", turnPwm)
            put("slew_step", slewStep)
            put("deadzone", deadzone)
            put("expo_pct", expoPct)
            put("kick_ms", kickMs)
            put("kick_cd_ms", kickCdMs)
            put("brake_mode", brakeMode.wireName)
            put("inv_left", invLeft)
            put("inv_right", invRight)
            put("imu_assist", imuAssist)
        }
    }

    fun computeCrcHex(): String {
        val bytes = toJsonObject().toString().toByteArray(Charsets.UTF_8)
        val crc = CRC32()
        crc.update(bytes)
        return String.format("%08X", crc.value)
    }
}

data class ConfigValidationResult(
    val isValid: Boolean,
    val baseExceedsMax: Boolean,
    val invalidFields: List<String>
)

sealed class ControlMessage {
    data class Pong(val ts: Long, val espMs: Long) : ControlMessage()
    data class ConfigPayload(
        val seq: Int,
        val version: Int,
        val crc: String,
        val profile: String,
        val config: RobotConfig
    ) : ControlMessage()
    data class Ack(
        val cmd: String,
        val seq: Int,
        val ok: Boolean,
        val saved: Boolean,
        val crc: String?,
        val estop: Boolean?,
        val err: String?,
        val field: String?
    ) : ControlMessage()
}

data class BleDeviceItem(
    val name: String,
    val address: String,
    val rssi: Int,
    val lastSeenMs: Long
)

data class KickerInterlockState(
    val canFire: Boolean,
    val reason: KickerLockReason?
)

enum class KickerLockReason {
    ESTOP_ACTIVE,
    KICKER_DISABLED,
    MOTORS_MOVING,
    COOLDOWN_ACTIVE
}

object TelemetryJsonCodec {
    fun parseTelemetry(json: String, receivedAtMs: Long = System.currentTimeMillis()): TelemetryFrame? {
        return try {
            val obj = JSONObject(json)
            val ds4Obj = obj.optJSONObject("ds4")
            val motObj = obj.optJSONObject("mot")
            val kickObj = obj.optJSONObject("kick")
            val imuObj = obj.optJSONObject("imu")
            val sysObj = obj.optJSONObject("sys")

            val yawVal = if (imuObj != null && !imuObj.isNull("yaw")) {
                imuObj.optDouble("yaw").takeIf { !it.isNaN() }
            } else {
                null
            }
            val rateVal = if (imuObj != null && !imuObj.isNull("rate")) {
                imuObj.optDouble("rate").takeIf { !it.isNaN() }
            } else {
                null
            }
            val vbatVal = if (sysObj != null && !sysObj.isNull("vbat_mv")) {
                sysObj.optInt("vbat_mv")
            } else {
                null
            }

            TelemetryFrame(
                t = obj.optLong("t", 0L),
                id = obj.optInt("id", 0),
                st = RobotState.fromWire(obj.optString("st", "WAIT")),
                estop = obj.optBoolean("estop", false),
                ds4 = Ds4State(
                    conn = ds4Obj?.optBoolean("conn", false) ?: false,
                    ageMs = ds4Obj?.optInt("age_ms", 0) ?: 0,
                    ly = ds4Obj?.optInt("ly", 0) ?: 0,
                    rx = ds4Obj?.optInt("rx", 0) ?: 0,
                    r2 = ds4Obj?.optInt("r2", 0) ?: 0,
                    l1 = ds4Obj?.optInt("l1", 0) ?: 0,
                    r1 = ds4Obj?.optInt("r1", 0) ?: 0
                ),
                mot = MotorState(
                    l = motObj?.optInt("l", 0) ?: 0,
                    r = motObj?.optInt("r", 0) ?: 0,
                    lLpwm = motObj?.optInt("l_lpwm", 0) ?: 0,
                    lRpwm = motObj?.optInt("l_rpwm", 0) ?: 0,
                    rLpwm = motObj?.optInt("r_lpwm", 0) ?: 0,
                    rRpwm = motObj?.optInt("r_rpwm", 0) ?: 0,
                    flt = motObj?.optInt("flt", 0) ?: 0
                ),
                kick = KickerState(
                    en = kickObj?.optBoolean("en", false) ?: false,
                    act = kickObj?.optBoolean("act", false) ?: false,
                    cdMs = kickObj?.optInt("cd_ms", 0) ?: 0
                ),
                imu = ImuState(
                    ok = imuObj?.optBoolean("ok", false) ?: false,
                    yaw = yawVal,
                    rate = rateVal
                ),
                sys = SysState(
                    vbatMv = vbatVal,
                    loopUs = sysObj?.optInt("loop_us", 0) ?: 0,
                    heap = sysObj?.optInt("heap", 0) ?: 0
                ),
                receivedAtMs = receivedAtMs,
                rawJson = json
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeTelemetry(frame: TelemetryFrame): String {
        val obj = JSONObject()
        obj.put("t", frame.t)
        obj.put("id", frame.id)
        obj.put("st", frame.st.wireName)
        obj.put("estop", frame.estop)
        obj.put("ds4", JSONObject().apply {
            put("conn", frame.ds4.conn)
            put("age_ms", frame.ds4.ageMs)
            put("ly", frame.ds4.ly)
            put("rx", frame.ds4.rx)
            put("r2", frame.ds4.r2)
            put("l1", frame.ds4.l1)
            put("r1", frame.ds4.r1)
        })
        obj.put("mot", JSONObject().apply {
            put("l", frame.mot.l)
            put("r", frame.mot.r)
            put("l_lpwm", frame.mot.lLpwm)
            put("l_rpwm", frame.mot.lRpwm)
            put("r_lpwm", frame.mot.rLpwm)
            put("r_rpwm", frame.mot.rRpwm)
            put("flt", frame.mot.flt)
        })
        obj.put("kick", JSONObject().apply {
            put("en", frame.kick.en)
            put("act", frame.kick.act)
            put("cd_ms", frame.kick.cdMs)
        })
        obj.put("imu", JSONObject().apply {
            put("ok", frame.imu.ok)
            put("yaw", frame.imu.yaw ?: JSONObject.NULL)
            put("rate", frame.imu.rate ?: JSONObject.NULL)
        })
        obj.put("sys", JSONObject().apply {
            put("vbat_mv", frame.sys.vbatMv ?: JSONObject.NULL)
            put("loop_us", frame.sys.loopUs)
            put("heap", frame.sys.heap)
        })
        return obj.toString()
    }

    fun parseControlMessage(json: String): ControlMessage? {
        return try {
            val obj = JSONObject(json)
            when (obj.optString("type")) {
                "pong" -> ControlMessage.Pong(
                    ts = obj.optLong("ts", 0L),
                    espMs = obj.optLong("esp_ms", 0L)
                )
                "config" -> {
                    val cfgObj = obj.optJSONObject("cfg") ?: JSONObject()
                    ControlMessage.ConfigPayload(
                        seq = obj.optInt("seq", 0),
                        version = obj.optInt("ver", 1),
                        crc = obj.optString("crc", ""),
                        profile = obj.optString("profile", "ESP32-Active"),
                        config = parseConfigObject(cfgObj)
                    )
                }
                "ack" -> ControlMessage.Ack(
                    cmd = obj.optString("cmd", ""),
                    seq = obj.optInt("seq", 0),
                    ok = obj.optBoolean("ok", false),
                    saved = obj.optBoolean("saved", false),
                    crc = if (obj.has("crc") && !obj.isNull("crc")) obj.optString("crc") else null,
                    estop = if (obj.has("estop") && !obj.isNull("estop")) obj.optBoolean("estop") else null,
                    err = if (obj.has("err") && !obj.isNull("err")) obj.optString("err") else null,
                    field = if (obj.has("field") && !obj.isNull("field")) obj.optString("field") else null
                )
                else -> {
                    if (obj.has("ok") && !obj.optBoolean("ok")) {
                        ControlMessage.Ack(
                            cmd = obj.optString("cmd", ""),
                            seq = obj.optInt("seq", 0),
                            ok = false,
                            saved = false,
                            crc = null,
                            estop = null,
                            err = obj.optString("err", "UNKNOWN"),
                            field = if (obj.has("field") && !obj.isNull("field")) obj.optString("field") else null
                        )
                    } else {
                        null
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun parseConfigObject(obj: JSONObject): RobotConfig {
        return RobotConfig(
            basePwm = obj.optInt("base_pwm", ContractConstants.BASE_PWM_DEFAULT),
            maxPwm = obj.optInt("max_pwm", ContractConstants.MAX_PWM_DEFAULT),
            turnPwm = obj.optInt("turn_pwm", ContractConstants.TURN_PWM_DEFAULT),
            slewStep = obj.optInt("slew_step", ContractConstants.SLEW_STEP_DEFAULT),
            deadzone = obj.optInt("deadzone", ContractConstants.DEADZONE_DEFAULT),
            expoPct = obj.optInt("expo_pct", ContractConstants.EXPO_PCT_DEFAULT),
            kickMs = obj.optInt("kick_ms", ContractConstants.KICK_MS_DEFAULT),
            kickCdMs = obj.optInt("kick_cd_ms", ContractConstants.KICK_CD_MS_DEFAULT),
            brakeMode = BrakeMode.fromWire(obj.optString("brake_mode", "coast")),
            invLeft = obj.optBoolean("inv_left", true),
            invRight = obj.optBoolean("inv_right", false),
            imuAssist = obj.optBoolean("imu_assist", false)
        )
    }

    fun buildPingCommand(epochMs: Long): String {
        return JSONObject().apply {
            put("cmd", "ping")
            put("ts", epochMs)
        }.toString()
    }

    fun buildGetConfigCommand(seq: Int): String {
        return JSONObject().apply {
            put("cmd", "get_config")
            put("seq", seq)
        }.toString()
    }

    fun buildApplyProfileCommand(
        seq: Int,
        profileName: String,
        config: RobotConfig,
        save: Boolean = true
    ): String {
        return JSONObject().apply {
            put("cmd", "apply_profile")
            put("seq", seq)
            put("save", save)
            put("profile", profileName)
            put("cfg", config.toJsonObject())
        }.toString()
    }

    fun buildTestKickCommand(seq: Int, pulseMs: Int): String {
        return JSONObject().apply {
            put("cmd", "test_kick")
            put("seq", seq)
            put("pulse_ms", pulseMs)
        }.toString()
    }

    fun buildEstopCommand(seq: Int, reason: String = "app_button"): String {
        return JSONObject().apply {
            put("cmd", "estop")
            put("seq", seq)
            put("reason", reason)
        }.toString()
    }

    fun buildResetEstopCommand(seq: Int): String {
        return JSONObject().apply {
            put("cmd", "reset_estop")
            put("seq", seq)
        }.toString()
    }
}
