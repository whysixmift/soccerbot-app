package com.hackyouth.soccerbot.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.hackyouth.soccerbot.data.local.BlackboxFrameEntity
import com.hackyouth.soccerbot.data.local.BlackboxSessionEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ExportHelper {
    fun buildCsv(frames: List<BlackboxFrameEntity>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "received_at_ms,t_ms,id,state,estop,ds4_conn,ds4_age_ms,ds4_ly,ds4_rx,ds4_r2,ds4_l1,ds4_r1," +
                "mot_l,mot_r,l_lpwm,l_rpwm,r_lpwm,r_rpwm,mot_flt,kick_en,kick_act,kick_cd_ms," +
                "imu_ok,imu_yaw,imu_rate,vbat_mv,loop_us,heap"
        )
        for (f in frames) {
            sb.append(f.receivedAtMs).append(',')
                .append(f.robotTimeMs).append(',')
                .append(f.robotId).append(',')
                .append(f.state).append(',')
                .append(f.estop).append(',')
                .append(f.ds4Conn).append(',')
                .append(f.ds4AgeMs).append(',')
                .append(f.ds4Ly).append(',')
                .append(f.ds4Rx).append(',')
                .append(f.ds4R2).append(',')
                .append(f.ds4L1).append(',')
                .append(f.ds4R1).append(',')
                .append(f.motL).append(',')
                .append(f.motR).append(',')
                .append(f.lLpwm).append(',')
                .append(f.lRpwm).append(',')
                .append(f.rLpwm).append(',')
                .append(f.rRpwm).append(',')
                .append(f.motFlt).append(',')
                .append(f.kickEn).append(',')
                .append(f.kickAct).append(',')
                .append(f.kickCdMs).append(',')
                .append(f.imuOk).append(',')
                .append(f.imuYaw?.toString() ?: "").append(',')
                .append(f.imuRate?.toString() ?: "").append(',')
                .append(f.vbatMv?.toString() ?: "").append(',')
                .append(f.loopUs).append(',')
                .append(f.heap)
                .appendLine()
        }
        return sb.toString()
    }

    fun buildJson(session: BlackboxSessionEntity, frames: List<BlackboxFrameEntity>): String {
        val root = JSONObject()
        root.put("session_name", session.name)
        root.put("robot_id", session.robotId)
        root.put("started_at_ms", session.startedAtMs)
        root.put("ended_at_ms", session.endedAtMs)
        root.put("duration_ms", session.durationMs)
        root.put("frame_count", frames.size)
        val array = JSONArray()
        for (f in frames) {
            val item = if (f.rawJson.isNotBlank()) {
                try {
                    JSONObject(f.rawJson)
                } catch (_: Exception) {
                    buildFallbackObject(f)
                }
            } else {
                buildFallbackObject(f)
            }
            item.put("received_at_ms", f.receivedAtMs)
            array.put(item)
        }
        root.put("frames", array)
        return root.toString(2)
    }

    private fun buildFallbackObject(f: BlackboxFrameEntity): JSONObject {
        return JSONObject().apply {
            put("t", f.robotTimeMs)
            put("id", f.robotId)
            put("st", f.state)
            put("estop", f.estop)
            put("mot_l", f.motL)
            put("mot_r", f.motR)
            put("loop_us", f.loopUs)
            put("heap", f.heap)
        }
    }

    fun shareTextFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Result<Unit> {
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, sanitizeFileName(fileName))
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, fileName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> {
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Unable to open output stream")
            stream.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
            }
        }
    }

    fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
