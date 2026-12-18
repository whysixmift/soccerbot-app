package com.hackyouth.soccerbot.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.hackyouth.soccerbot.model.BrakeMode
import com.hackyouth.soccerbot.model.RobotConfig

@Database(
    entities = [
        TuningProfileEntity::class,
        BlackboxSessionEntity::class,
        BlackboxFrameEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SoccerBotDatabase : RoomDatabase() {
    abstract fun tuningProfileDao(): TuningProfileDao
    abstract fun blackboxDao(): BlackboxDao

    companion object {
        @Volatile
        private var instance: SoccerBotDatabase? = null

        fun getInstance(context: Context): SoccerBotDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SoccerBotDatabase::class.java,
                    "soccerbot_console.db"
                ).build().also { instance = it }
            }
        }

        fun defaultPresets(): List<TuningProfileEntity> {
            return listOf(
                TuningProfileEntity.fromConfig(
                    name = "Match-Balanced",
                    isPreset = true,
                    config = RobotConfig(
                        basePwm = 280,
                        maxPwm = 650,
                        turnPwm = 300,
                        slewStep = 10,
                        deadzone = 45,
                        expoPct = 40,
                        kickMs = 80,
                        kickCdMs = 600,
                        brakeMode = BrakeMode.COAST,
                        invLeft = true,
                        invRight = false,
                        imuAssist = false
                    )
                ),
                TuningProfileEntity.fromConfig(
                    name = "Aggressive-Striker",
                    isPreset = true,
                    config = RobotConfig(
                        basePwm = 380,
                        maxPwm = 820,
                        turnPwm = 420,
                        slewStep = 22,
                        deadzone = 35,
                        expoPct = 25,
                        kickMs = 120,
                        kickCdMs = 450,
                        brakeMode = BrakeMode.BRAKE,
                        invLeft = true,
                        invRight = false,
                        imuAssist = true
                    )
                ),
                TuningProfileEntity.fromConfig(
                    name = "Low-Power-Safe",
                    isPreset = true,
                    config = RobotConfig(
                        basePwm = 180,
                        maxPwm = 420,
                        turnPwm = 200,
                        slewStep = 6,
                        deadzone = 55,
                        expoPct = 55,
                        kickMs = 50,
                        kickCdMs = 1200,
                        brakeMode = BrakeMode.COAST,
                        invLeft = true,
                        invRight = false,
                        imuAssist = false
                    )
                )
            )
        }
    }
}
