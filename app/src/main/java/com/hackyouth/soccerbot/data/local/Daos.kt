package com.hackyouth.soccerbot.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TuningProfileDao {
    @Query("SELECT * FROM tuning_profiles ORDER BY isPreset DESC, updatedAtMs DESC")
    fun observeAll(): Flow<List<TuningProfileEntity>>

    @Query("SELECT COUNT(*) FROM tuning_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: TuningProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<TuningProfileEntity>)

    @Update
    suspend fun update(profile: TuningProfileEntity)

    @Query("DELETE FROM tuning_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BlackboxDao {
    @Query("SELECT * FROM blackbox_sessions ORDER BY startedAtMs DESC")
    fun observeSessions(): Flow<List<BlackboxSessionEntity>>

    @Insert
    suspend fun insertSession(session: BlackboxSessionEntity): Long

    @Query("UPDATE blackbox_sessions SET endedAtMs = :endedAtMs, durationMs = :durationMs, frameCount = :frameCount WHERE id = :id")
    suspend fun updateSessionStats(id: Long, endedAtMs: Long, durationMs: Long, frameCount: Int)

    @Query("DELETE FROM blackbox_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Insert
    suspend fun insertFrames(frames: List<BlackboxFrameEntity>)

    @Query("SELECT * FROM blackbox_frames WHERE sessionId = :sessionId ORDER BY id ASC")
    suspend fun getFramesForSession(sessionId: Long): List<BlackboxFrameEntity>
}
