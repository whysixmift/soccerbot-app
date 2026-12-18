package com.hackyouth.soccerbot.data.repository

import com.hackyouth.soccerbot.data.local.BlackboxDao
import com.hackyouth.soccerbot.data.local.BlackboxFrameEntity
import com.hackyouth.soccerbot.data.local.BlackboxSessionEntity
import com.hackyouth.soccerbot.data.local.SoccerBotDatabase
import com.hackyouth.soccerbot.data.local.TuningProfileDao
import com.hackyouth.soccerbot.data.local.TuningProfileEntity
import com.hackyouth.soccerbot.model.RobotConfig
import com.hackyouth.soccerbot.model.TelemetryFrame
import kotlinx.coroutines.flow.Flow

class SoccerBotRepository(
    private val tuningDao: TuningProfileDao,
    private val blackboxDao: BlackboxDao
) {
    val profiles: Flow<List<TuningProfileEntity>> = tuningDao.observeAll()
    val sessions: Flow<List<BlackboxSessionEntity>> = blackboxDao.observeSessions()

    suspend fun seedPresetsIfEmpty() {
        if (tuningDao.count() == 0) {
            tuningDao.insertAll(SoccerBotDatabase.defaultPresets())
        }
    }

    suspend fun saveProfile(name: String, config: RobotConfig, existingId: Long = 0L, isPreset: Boolean = false): Long {
        val entity = TuningProfileEntity.fromConfig(
            id = existingId,
            name = name,
            config = config,
            isPreset = isPreset
        )
        return if (existingId == 0L) {
            tuningDao.insert(entity)
        } else {
            tuningDao.update(entity)
            existingId
        }
    }

    suspend fun deleteProfile(id: Long) {
        tuningDao.deleteById(id)
    }

    suspend fun createSession(name: String, robotId: Int, startedAtMs: Long): Long {
        return blackboxDao.insertSession(
            BlackboxSessionEntity(
                name = name,
                robotId = robotId,
                startedAtMs = startedAtMs
            )
        )
    }

    suspend fun updateSessionStats(sessionId: Long, endedAtMs: Long, durationMs: Long, frameCount: Int) {
        blackboxDao.updateSessionStats(sessionId, endedAtMs, durationMs, frameCount)
    }

    suspend fun insertFrames(sessionId: Long, frames: List<TelemetryFrame>) {
        if (frames.isEmpty()) return
        val entities = frames.map { frame ->
            BlackboxFrameEntity(
                sessionId = sessionId,
                receivedAtMs = frame.receivedAtMs,
                robotTimeMs = frame.t,
                robotId = frame.id,
                state = frame.st.wireName,
                estop = frame.estop,
                ds4Conn = frame.ds4.conn,
                ds4AgeMs = frame.ds4.ageMs,
                ds4Ly = frame.ds4.ly,
                ds4Rx = frame.ds4.rx,
                ds4R2 = frame.ds4.r2,
                ds4L1 = frame.ds4.l1,
                ds4R1 = frame.ds4.r1,
                motL = frame.mot.l,
                motR = frame.mot.r,
                lLpwm = frame.mot.lLpwm,
                lRpwm = frame.mot.lRpwm,
                rLpwm = frame.mot.rLpwm,
                rRpwm = frame.mot.rRpwm,
                motFlt = frame.mot.flt,
                kickEn = frame.kick.en,
                kickAct = frame.kick.act,
                kickCdMs = frame.kick.cdMs,
                imuOk = frame.imu.ok,
                imuYaw = frame.imu.yaw,
                imuRate = frame.imu.rate,
                vbatMv = frame.sys.vbatMv,
                loopUs = frame.sys.loopUs,
                heap = frame.sys.heap,
                rawJson = frame.rawJson
            )
        }
        blackboxDao.insertFrames(entities)
    }

    suspend fun getFramesForSession(sessionId: Long): List<BlackboxFrameEntity> {
        return blackboxDao.getFramesForSession(sessionId)
    }

    suspend fun deleteSession(sessionId: Long) {
        blackboxDao.deleteSessionById(sessionId)
    }
}
