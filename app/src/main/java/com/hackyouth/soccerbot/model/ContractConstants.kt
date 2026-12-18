package com.hackyouth.soccerbot.model

import java.util.UUID

object ContractConstants {
    const val CONTRACT_VERSION = "v1.0"
    const val DEVICE_NAME_PREFIX = "SoccerBot-"
    const val TARGET_MTU = 247
    const val MIN_MTU = 185
    const val HEARTBEAT_INTERVAL_MS = 1000L
    const val LOSS_WINDOW_MS = 10_000L
    const val LINK_DEGRADED_TIMEOUT_MS = 2500L
    const val RING_BUFFER_CAPACITY = 200
    const val TEST_KICK_HOLD_MS = 300L

    val BACKOFF_DELAYS_MS = longArrayOf(500L, 1000L, 2000L, 5000L)

    val SERVICE_UUID: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
    val TELEMETRY_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
    val COMMAND_RX_CHAR_UUID: UUID = UUID.fromString("beb5483f-36e1-4688-b7f5-ea07361b26a8")
    val CONFIG_ACK_CHAR_UUID: UUID = UUID.fromString("beb54840-36e1-4688-b7f5-ea07361b26a8")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val BASE_PWM_MIN = 100
    const val BASE_PWM_MAX = 500
    const val BASE_PWM_DEFAULT = 280
    const val BASE_PWM_STEP = 10

    const val MAX_PWM_MIN = 200
    const val MAX_PWM_MAX = 850
    const val MAX_PWM_DEFAULT = 650
    const val MAX_PWM_STEP = 10

    const val TURN_PWM_MIN = 100
    const val TURN_PWM_MAX = 500
    const val TURN_PWM_DEFAULT = 300
    const val TURN_PWM_STEP = 10

    const val SLEW_STEP_MIN = 1
    const val SLEW_STEP_MAX = 40
    const val SLEW_STEP_DEFAULT = 10
    const val SLEW_STEP_STEP = 1

    const val DEADZONE_MIN = 15
    const val DEADZONE_MAX = 120
    const val DEADZONE_DEFAULT = 45
    const val DEADZONE_STEP = 5

    const val EXPO_PCT_MIN = 0
    const val EXPO_PCT_MAX = 80
    const val EXPO_PCT_DEFAULT = 40
    const val EXPO_PCT_STEP = 5

    const val KICK_MS_MIN = 20
    const val KICK_MS_MAX = 150
    const val KICK_MS_DEFAULT = 80
    const val KICK_MS_STEP = 5

    const val KICK_CD_MS_MIN = 300
    const val KICK_CD_MS_MAX = 3000
    const val KICK_CD_MS_DEFAULT = 600
    const val KICK_CD_MS_STEP = 50
}
