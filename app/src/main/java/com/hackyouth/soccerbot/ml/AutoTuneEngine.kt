package com.hackyouth.soccerbot.ml

import com.hackyouth.soccerbot.data.local.BlackboxFrameEntity
import com.hackyouth.soccerbot.model.BrakeMode
import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.RobotConfig
import com.hackyouth.soccerbot.model.TelemetryFrame
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class TuneObjective(val label: String) {
    BALANCED("BALANCED"),
    SPEED("SPEED"),
    STABILITY("STABILITY"),
    ECO("ECO")
}

data class TuneSample(
    val tMs: Long,
    val state: String,
    val estop: Boolean,
    val ds4Conn: Boolean,
    val ds4AgeMs: Int,
    val ds4Ly: Int,
    val ds4Rx: Int,
    val motL: Int,
    val motR: Int,
    val motFlt: Int,
    val loopUs: Int,
    val kickCdMs: Int
)

data class TelemetryFeatures(
    val sampleCount: Int,
    val driveCount: Int,
    val meanAbsPwm: Double,
    val peakAbsPwm: Int,
    val saturationPct: Double,
    val meanJerkPwm: Double,
    val maxJerkPwm: Int,
    val asymmetryBias: Double,
    val meanLoopUs: Double,
    val p95LoopUs: Int,
    val maxLoopUs: Int,
    val loopJitterStd: Double,
    val meanDs4AgeMs: Double,
    val idleStickNoise: Double,
    val faultCount: Int,
    val estopCount: Int
)

data class ParamRecommendation(
    val field: String,
    val currentValue: String,
    val suggestedValue: String,
    val confidencePct: Int,
    val reason: String
)

data class TuneScores(
    val overall: Int,
    val smoothness: Int,
    val symmetry: Int,
    val loopHealth: Int,
    val efficiency: Int
)

data class AutoTuneResult(
    val sourceLabel: String,
    val objective: TuneObjective,
    val features: TelemetryFeatures,
    val currentScores: TuneScores,
    val predictedScores: TuneScores,
    val suggestedConfig: RobotConfig,
    val recommendations: List<ParamRecommendation>,
    val anomalies: List<String>,
    val modelInfo: String
)

object AutoTuneEngine {
    fun analyzeFrames(
        frames: List<TelemetryFrame>,
        currentConfig: RobotConfig,
        objective: TuneObjective,
        sourceLabel: String = "LIVE BUFFER"
    ): AutoTuneResult {
        val samples = frames.map {
            TuneSample(
                tMs = it.t,
                state = it.st.wireName,
                estop = it.estop,
                ds4Conn = it.ds4.conn,
                ds4AgeMs = it.ds4.ageMs,
                ds4Ly = it.ds4.ly,
                ds4Rx = it.ds4.rx,
                motL = it.mot.l,
                motR = it.mot.r,
                motFlt = it.mot.flt,
                loopUs = it.sys.loopUs,
                kickCdMs = it.kick.cdMs
            )
        }
        return analyzeSamples(samples, currentConfig, objective, sourceLabel)
    }

    fun analyzeBlackboxFrames(
        frames: List<BlackboxFrameEntity>,
        currentConfig: RobotConfig,
        objective: TuneObjective,
        sourceLabel: String
    ): AutoTuneResult {
        val samples = frames.map {
            TuneSample(
                tMs = it.robotTimeMs,
                state = it.state,
                estop = it.estop,
                ds4Conn = it.ds4Conn,
                ds4AgeMs = it.ds4AgeMs,
                ds4Ly = it.ds4Ly,
                ds4Rx = it.ds4Rx,
                motL = it.motL,
                motR = it.motR,
                motFlt = it.motFlt,
                loopUs = it.loopUs,
                kickCdMs = it.kickCdMs
            )
        }
        return analyzeSamples(samples, currentConfig, objective, sourceLabel)
    }

    private fun analyzeSamples(
        samples: List<TuneSample>,
        currentConfig: RobotConfig,
        objective: TuneObjective,
        sourceLabel: String
    ): AutoTuneResult {
        val features = extractFeatures(samples, currentConfig.maxPwm)
        val currentScores = scoreConfig(features, currentConfig, objective)
        val optimized = optimizeCoordinateDescent(features, currentConfig, objective)
        val predictedScores = scoreConfig(features, optimized, objective, isCandidate = true, baseline = currentConfig)
        val recs = buildRecommendations(currentConfig, optimized, features, objective)
        val anomalies = detectAnomalies(samples, features)
        val modelInfo = "LOCAL R-COORDINATE OPT · ${features.sampleCount} SAMPLES · 0 API"

        return AutoTuneResult(
            sourceLabel = sourceLabel,
            objective = objective,
            features = features,
            currentScores = currentScores,
            predictedScores = predictedScores,
            suggestedConfig = optimized,
            recommendations = recs,
            anomalies = anomalies,
            modelInfo = modelInfo
        )
    }

    private fun extractFeatures(samples: List<TuneSample>, maxPwm: Int): TelemetryFeatures {
        if (samples.isEmpty()) {
            return TelemetryFeatures(0, 0, 0.0, 0, 0.0, 0.0, 0, 0.0, 0.0, 0, 0, 0.0, 0.0, 0.0, 0, 0)
        }
        val driveSamples = samples.filter { it.state == "DRIVE" || it.motL != 0 || it.motR != 0 }
        val absPwms = driveSamples.map { max(abs(it.motL), abs(it.motR)) }
        val meanAbsPwm = if (absPwms.isNotEmpty()) absPwms.average() else 0.0
        val peakAbsPwm = absPwms.maxOrNull() ?: 0
        val satThreshold = (maxPwm * 0.92).toInt()
        val satCount = absPwms.count { it >= satThreshold }
        val saturationPct = if (absPwms.isNotEmpty()) (satCount * 100.0) / absPwms.size else 0.0

        val jerks = mutableListOf<Int>()
        for (i in 1 until samples.size) {
            val prev = samples[i - 1]
            val curr = samples[i]
            val dL = abs(curr.motL - prev.motL)
            val dR = abs(curr.motR - prev.motR)
            if (dL > 0 || dR > 0) jerks.add(max(dL, dR))
        }
        val meanJerk = if (jerks.isNotEmpty()) jerks.average() else 0.0
        val maxJerk = jerks.maxOrNull() ?: 0

        val straightDrive = driveSamples.filter { abs(it.ds4Rx) < 60 && (abs(it.motL) > 80 || abs(it.motR) > 80) }
        val asymBias = if (straightDrive.isNotEmpty()) {
            straightDrive.map { abs(it.motL) - abs(it.motR) }.average()
        } else {
            0.0
        }

        val loops = samples.map { it.loopUs }
        val sortedLoops = loops.sorted()
        val meanLoop = loops.average()
        val p95Idx = ((sortedLoops.size - 1) * 0.95).roundToInt().coerceIn(0, sortedLoops.lastIndex)
        val p95Loop = sortedLoops[p95Idx]
        val maxLoop = sortedLoops.last()
        val loopVar = loops.map { (it - meanLoop) * (it - meanLoop) }.average()
        val loopStd = sqrt(loopVar)

        val meanDs4Age = samples.map { it.ds4AgeMs }.average()
        val idleSticks = samples.filter { it.state != "DRIVE" && abs(it.ds4Ly) < 140 && abs(it.ds4Rx) < 140 }
        val idleNoise = if (idleSticks.isNotEmpty()) {
            idleSticks.map { max(abs(it.ds4Ly), abs(it.ds4Rx)).toDouble() }.average()
        } else {
            0.0
        }

        return TelemetryFeatures(
            sampleCount = samples.size,
            driveCount = driveSamples.size,
            meanAbsPwm = meanAbsPwm,
            peakAbsPwm = peakAbsPwm,
            saturationPct = saturationPct,
            meanJerkPwm = meanJerk,
            maxJerkPwm = maxJerk,
            asymmetryBias = asymBias,
            meanLoopUs = meanLoop,
            p95LoopUs = p95Loop,
            maxLoopUs = maxLoop,
            loopJitterStd = loopStd,
            meanDs4AgeMs = meanDs4Age,
            idleStickNoise = idleNoise,
            faultCount = samples.count { it.motFlt != 0 },
            estopCount = samples.count { it.estop }
        )
    }

    private fun optimizeCoordinateDescent(
        f: TelemetryFeatures,
        base: RobotConfig,
        objective: TuneObjective
    ): RobotConfig {
        val (wSmooth, wSpeed, wSafety) = when (objective) {
            TuneObjective.BALANCED -> Triple(1.0, 1.0, 1.0)
            TuneObjective.SPEED -> Triple(0.55, 1.6, 0.7)
            TuneObjective.STABILITY -> Triple(1.6, 0.65, 1.35)
            TuneObjective.ECO -> Triple(1.2, 0.5, 1.6)
        }

        var maxPwm = base.maxPwm
        if (f.faultCount > 0) {
            maxPwm -= (60 * wSafety).roundToInt()
        } else if (f.saturationPct > 28.0 && objective == TuneObjective.SPEED) {
            maxPwm += 70
        } else if (f.saturationPct > 22.0 && objective == TuneObjective.BALANCED) {
            maxPwm += 40
        } else if (objective == TuneObjective.ECO) {
            maxPwm = min(maxPwm, 540)
        } else if (objective == TuneObjective.SPEED) {
            maxPwm = max(maxPwm, 740)
        }
        maxPwm = snap(maxPwm, ContractConstants.MAX_PWM_MIN, ContractConstants.MAX_PWM_MAX, ContractConstants.MAX_PWM_STEP)

        var basePwm = when (objective) {
            TuneObjective.SPEED -> (maxPwm * 0.46).roundToInt()
            TuneObjective.ECO -> (maxPwm * 0.36).roundToInt()
            TuneObjective.STABILITY -> (maxPwm * 0.39).roundToInt()
            TuneObjective.BALANCED -> (maxPwm * 0.43).roundToInt()
        }
        basePwm = snap(min(basePwm, maxPwm), ContractConstants.BASE_PWM_MIN, ContractConstants.BASE_PWM_MAX, ContractConstants.BASE_PWM_STEP)

        var slewStep = base.slewStep
        if (f.meanJerkPwm > 130.0) {
            slewStep -= (3 * wSmooth).roundToInt()
        } else if (f.meanJerkPwm > 85.0 && objective != TuneObjective.SPEED) {
            slewStep -= 2
        } else if (f.meanJerkPwm < 40.0 && objective == TuneObjective.SPEED) {
            slewStep += 4
        } else if (objective == TuneObjective.STABILITY) {
            slewStep = min(slewStep, 8)
        } else if (objective == TuneObjective.SPEED) {
            slewStep = max(slewStep, 14)
        }
        slewStep = snap(slewStep, ContractConstants.SLEW_STEP_MIN, ContractConstants.SLEW_STEP_MAX, ContractConstants.SLEW_STEP_STEP)

        var turnPwm = base.turnPwm
        if (abs(f.asymmetryBias) > 45.0) {
            turnPwm -= 20
        } else if (objective == TuneObjective.SPEED) {
            turnPwm += 40
        } else if (objective == TuneObjective.STABILITY || objective == TuneObjective.ECO) {
            turnPwm = min(turnPwm, 260)
        }
        turnPwm = snap(min(turnPwm, maxPwm), ContractConstants.TURN_PWM_MIN, ContractConstants.TURN_PWM_MAX, ContractConstants.TURN_PWM_STEP)

        var deadzone = base.deadzone
        if (f.idleStickNoise > 25.0) {
            deadzone = max(deadzone, (f.idleStickNoise * 1.45).roundToInt())
        } else if (f.meanDs4AgeMs > 45.0) {
            deadzone += 10
        } else if (objective == TuneObjective.SPEED && f.idleStickNoise < 10.0) {
            deadzone = min(deadzone, 35)
        }
        deadzone = snap(deadzone, ContractConstants.DEADZONE_MIN, ContractConstants.DEADZONE_MAX, ContractConstants.DEADZONE_STEP)

        var expoPct = base.expoPct
        expoPct = when (objective) {
            TuneObjective.STABILITY -> max(expoPct, 55)
            TuneObjective.SPEED -> min(expoPct, 25)
            TuneObjective.ECO -> max(expoPct, 45)
            TuneObjective.BALANCED -> if (f.meanJerkPwm > 90.0) max(expoPct, 45) else 40
        }
        expoPct = snap(expoPct, ContractConstants.EXPO_PCT_MIN, ContractConstants.EXPO_PCT_MAX, ContractConstants.EXPO_PCT_STEP)

        var kickMs = base.kickMs
        var kickCdMs = base.kickCdMs
        if (objective == TuneObjective.SPEED) {
            kickMs = max(kickMs, 95)
            kickCdMs = min(kickCdMs, 500)
        } else if (objective == TuneObjective.ECO) {
            kickMs = min(kickMs, 65)
            kickCdMs = max(kickCdMs, 850)
        } else if (f.faultCount > 0) {
            kickCdMs = max(kickCdMs, 900)
        }
        kickMs = snap(kickMs, ContractConstants.KICK_MS_MIN, ContractConstants.KICK_MS_MAX, ContractConstants.KICK_MS_STEP)
        kickCdMs = snap(kickCdMs, ContractConstants.KICK_CD_MS_MIN, ContractConstants.KICK_CD_MS_MAX, ContractConstants.KICK_CD_MS_STEP)

        val brakeMode = when {
            objective == TuneObjective.STABILITY || (objective == TuneObjective.SPEED && f.faultCount == 0) -> BrakeMode.BRAKE
            objective == TuneObjective.ECO -> BrakeMode.COAST
            else -> base.brakeMode
        }

        val imuAssist = when {
            abs(f.asymmetryBias) > 35.0 -> true
            objective == TuneObjective.STABILITY -> true
            else -> base.imuAssist
        }

        val bestCandidate = base.copy(
            basePwm = basePwm,
            maxPwm = maxPwm,
            turnPwm = turnPwm,
            slewStep = slewStep,
            deadzone = deadzone,
            expoPct = expoPct,
            kickMs = kickMs,
            kickCdMs = kickCdMs,
            brakeMode = brakeMode,
            imuAssist = imuAssist
        )
        return bestCandidate.copy(
            basePwm = min(bestCandidate.basePwm, bestCandidate.maxPwm)
        )
    }

    private fun scoreConfig(
        f: TelemetryFeatures,
        cfg: RobotConfig,
        objective: TuneObjective,
        isCandidate: Boolean = false,
        baseline: RobotConfig = cfg
    ): TuneScores {
        val rawJerkPenalty = (f.meanJerkPwm / 220.0) * 35.0
        val slewGain = if (isCandidate) ((baseline.slewStep - cfg.slewStep) * 1.4).coerceIn(-8.0, 14.0) else 0.0
        val expoGain = if (isCandidate) ((cfg.expoPct - baseline.expoPct) * 0.16).coerceIn(-5.0, 9.0) else 0.0
        val smoothness = (92.0 - rawJerkPenalty + slewGain + expoGain).roundToInt().coerceIn(20, 99)

        val asymPenalty = (abs(f.asymmetryBias) / 140.0) * 38.0
        val imuBonus = if (isCandidate && cfg.imuAssist && !baseline.imuAssist) 10.0 else if (cfg.imuAssist) 6.0 else 0.0
        val symmetry = (90.0 - asymPenalty + imuBonus).roundToInt().coerceIn(25, 99)

        val loopPenalty = ((f.p95LoopUs - 500).coerceAtLeast(0) / 1400.0) * 45.0 + (f.faultCount * 8.0)
        val loopHealth = (96.0 - loopPenalty).roundToInt().coerceIn(15, 99)

        val satPenalty = (f.saturationPct / 100.0) * 28.0
        val effBonus = if (isCandidate && cfg.maxPwm < baseline.maxPwm && objective == TuneObjective.ECO) 11.0 else 0.0
        val deadzoneGain = if (isCandidate && cfg.deadzone > baseline.deadzone && f.idleStickNoise > 18.0) 6.0 else 0.0
        val efficiency = (88.0 - satPenalty + effBonus + deadzoneGain).roundToInt().coerceIn(25, 99)

        val overall = when (objective) {
            TuneObjective.BALANCED -> (smoothness * 0.30 + symmetry * 0.25 + loopHealth * 0.25 + efficiency * 0.20)
            TuneObjective.SPEED -> (smoothness * 0.18 + symmetry * 0.22 + loopHealth * 0.30 + efficiency * 0.30)
            TuneObjective.STABILITY -> (smoothness * 0.38 + symmetry * 0.32 + loopHealth * 0.20 + efficiency * 0.10)
            TuneObjective.ECO -> (smoothness * 0.25 + symmetry * 0.15 + loopHealth * 0.20 + efficiency * 0.40)
        }.roundToInt().coerceIn(20, 99)

        return TuneScores(overall, smoothness, symmetry, loopHealth, efficiency)
    }

    private fun buildRecommendations(
        cur: RobotConfig,
        opt: RobotConfig,
        f: TelemetryFeatures,
        objective: TuneObjective
    ): List<ParamRecommendation> {
        val list = mutableListOf<ParamRecommendation>()
        val baseConf = if (f.sampleCount >= 80) 88 else if (f.sampleCount >= 25) 74 else 61

        fun add(field: String, oldVal: String, newVal: String, confBoost: Int, reason: String) {
            if (oldVal != newVal) {
                list.add(ParamRecommendation(field, oldVal, newVal, (baseConf + confBoost).coerceIn(50, 98), reason))
            }
        }

        add("max_pwm", cur.maxPwm.toString(), opt.maxPwm.toString(), 4, when {
            f.faultCount > 0 -> "Derate torque cap after ${f.faultCount} motor fault frame(s)"
            f.saturationPct > 22.0 -> "High saturation (${f.saturationPct.roundToInt()}%) detected during drive"
            else -> "Scaled for ${objective.label} target envelope"
        })
        add("base_pwm", cur.basePwm.toString(), opt.basePwm.toString(), 0, "Balanced launch torque ratio against max_pwm")
        add("turn_pwm", cur.turnPwm.toString(), opt.turnPwm.toString(), 2, if (abs(f.asymmetryBias) > 45.0) "Lower yaw gain to reduce L/R drift (${f.asymmetryBias.roundToInt()})" else "Matched to ${objective.label} agility")
        add("slew_step", cur.slewStep.toString(), opt.slewStep.toString(), 6, "Mean jerk ${f.meanJerkPwm.roundToInt()} PWM/tick; smooths current spikes")
        add("deadzone", cur.deadzone.toString(), opt.deadzone.toString(), 5, "Idle stick noise ${f.idleStickNoise.roundToInt()} · DS4 age ${f.meanDs4AgeMs.roundToInt()}ms")
        add("expo_pct", "${cur.expoPct}%", "${opt.expoPct}%", 1, "Shaped mid-stick authority for ${objective.label}")
        add("kick_ms", "${cur.kickMs}ms", "${opt.kickMs}ms", -2, "Pulse energy matched to ${objective.label}")
        add("kick_cd_ms", "${cur.kickCdMs}ms", "${opt.kickCdMs}ms", 1, if (f.faultCount > 0) "Extended thermal recovery after faults" else "Duty-cycle safety spacing")
        add("brake_mode", cur.brakeMode.wireName, opt.brakeMode.wireName, 2, "Stopping authority tuned for ${objective.label}")
        add("imu_assist", cur.imuAssist.toString(), opt.imuAssist.toString(), 7, "Counteracts straight-line drift bias (${f.asymmetryBias.roundToInt()})")

        return list
    }

    private fun detectAnomalies(samples: List<TuneSample>, f: TelemetryFeatures): List<String> {
        val alerts = mutableListOf<String>()
        if (f.sampleCount < 20) alerts.add("LOW DATA: Collect >20 frames for higher confidence")
        if (f.faultCount > 0) alerts.add("MOTOR FAULT: ${f.faultCount} frame(s) flagged fault bitmask")
        if (f.maxLoopUs > 1200) {
            alerts.add("LOOP SPIKE: Peak ${f.maxLoopUs}µs (Z-outlier vs mean ${f.meanLoopUs.roundToInt()}µs)")
        }
        if (f.loopJitterStd > 180.0) {
            alerts.add("LOOP JITTER: StdDev ${f.loopJitterStd.roundToInt()}µs indicates blocking task")
        }
        if (abs(f.asymmetryBias) > 40.0) {
            val side = if (f.asymmetryBias > 0) "LEFT > RIGHT" else "RIGHT > LEFT"
            alerts.add("DRIFT BIAS: $side by ${abs(f.asymmetryBias).roundToInt()} PWM avg")
        }
        if (f.meanDs4AgeMs > 50.0 || samples.any { !it.ds4Conn }) {
            alerts.add("RC LATENCY: Avg DS4 age ${f.meanDs4AgeMs.roundToInt()}ms or dropout seen")
        }
        return alerts
    }

    private fun snap(value: Int, minVal: Int, maxVal: Int, step: Int): Int {
        val clamped = value.coerceIn(minVal, maxVal)
        return minVal + (((clamped - minVal).toFloat() / step).roundToInt() * step).coerceIn(0, maxVal - minVal)
    }
}
