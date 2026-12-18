package com.hackyouth.soccerbot.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hackyouth.soccerbot.model.BrakeMode
import com.hackyouth.soccerbot.model.RobotConfig

@Entity(tableName = "tuning_profiles")
data class TuningProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isPreset: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val basePwm: Int,
    val maxPwm: Int,
    val turnPwm: Int,
    val slewStep: Int,
    val deadzone: Int,
    val expoPct: Int,
    val kickMs: Int,
    val kickCdMs: Int,
    val brakeMode: String,
    val invLeft: Boolean,
    val invRight: Boolean,
    val imuAssist: Boolean
) {
    fun toRobotConfig(): RobotConfig {
        return RobotConfig(
            basePwm = basePwm,
            maxPwm = maxPwm,
            turnPwm = turnPwm,
            slewStep = slewStep,
            deadzone = deadzone,
            expoPct = expoPct,
            kickMs = kickMs,
            kickCdMs = kickCdMs,
            brakeMode = BrakeMode.fromWire(brakeMode),
            invLeft = invLeft,
            invRight = invRight,
            imuAssist = imuAssist
        )
    }

    companion object {
        fun fromConfig(
            id: Long = 0L,
            name: String,
            config: RobotConfig,
            isPreset: Boolean = false
        ): TuningProfileEntity {
            return TuningProfileEntity(
                id = id,
                name = name,
                isPreset = isPreset,
                updatedAtMs = System.currentTimeMillis(),
                basePwm = config.basePwm,
                maxPwm = config.maxPwm,
                turnPwm = config.turnPwm,
                slewStep = config.slewStep,
                deadzone = config.deadzone,
                expoPct = config.expoPct,
                kickMs = config.kickMs,
                kickCdMs = config.kickCdMs,
                brakeMode = config.brakeMode.wireName,
                invLeft = config.invLeft,
                invRight = config.invRight,
                imuAssist = config.imuAssist
            )
        }
    }
}

@Entity(tableName = "blackbox_sessions")
data class BlackboxSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val robotId: Int,
    val startedAtMs: Long,
    val endedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val frameCount: Int = 0
)

@Entity(
    tableName = "blackbox_frames",
    foreignKeys = [
        ForeignKey(
            entity = BlackboxSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class BlackboxFrameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val receivedAtMs: Long,
    val robotTimeMs: Long,
    val robotId: Int,
    val state: String,
    val estop: Boolean,
    val ds4Conn: Boolean,
    val ds4AgeMs: Int,
    val ds4Ly: Int,
    val ds4Rx: Int,
    val ds4R2: Int,
    val ds4L1: Int,
    val ds4R1: Int,
    val motL: Int,
    val motR: Int,
    val lLpwm: Int,
    val lRpwm: Int,
    val rLpwm: Int,
    val rRpwm: Int,
    val motFlt: Int,
    val kickEn: Boolean,
    val kickAct: Boolean,
    val kickCdMs: Int,
    val imuOk: Boolean,
    val imuYaw: Double?,
    val imuRate: Double?,
    val vbatMv: Int?,
    val loopUs: Int,
    val heap: Int,
    val rawJson: String
)
