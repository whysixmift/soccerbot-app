package com.hackyouth.soccerbot.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.hackyouth.soccerbot.data.local.BlackboxFrameEntity
import com.hackyouth.soccerbot.data.local.BlackboxSessionEntity
import com.hackyouth.soccerbot.ui.components.LabeledMetricRow
import com.hackyouth.soccerbot.ui.components.SharpOutlinedButton
import com.hackyouth.soccerbot.ui.components.SharpPrimaryButton
import com.hackyouth.soccerbot.ui.components.StatusBadge
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ReplayEventType { ESTOP, FAULT, KICK, DRIVE }

private data class ReplayEvent(val index: Int, val type: ReplayEventType)

@Composable
fun BlackboxScreen(
    sessions: List<BlackboxSessionEntity>,
    isRecording: Boolean,
    recordingDurationMs: Long,
    recordedFrames: Int,
    replaySession: BlackboxSessionEntity?,
    replayFrames: List<BlackboxFrameEntity>,
    onStartRecording: (String?) -> Unit,
    onStopRecording: () -> Unit,
    onDeleteSession: (BlackboxSessionEntity) -> Unit,
    onOpenReplay: (BlackboxSessionEntity) -> Unit,
    onAutoTuneSession: (BlackboxSessionEntity) -> Unit,
    onCloseReplay: () -> Unit,
    onShareCsv: (BlackboxSessionEntity) -> Unit,
    onShareJson: (BlackboxSessionEntity) -> Unit,
    onSaveCsv: (BlackboxSessionEntity) -> Unit,
    onSaveJson: (BlackboxSessionEntity) -> Unit
) {
    if (replaySession != null) {
        SessionReplayViewer(
            session = replaySession,
            frames = replayFrames,
            onClose = onCloseReplay
        )
        return
    }

    var sessionNameDraft by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<BlackboxSessionEntity?>(null) }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    val recorderPane: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod
                .background(if (isRecording) SoccerBotPalette.StatusDangerDim else SoccerBotPalette.Surface)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.blackbox_header), style = MaterialTheme.typography.titleSmall)
                    if (isRecording) {
                        StatusBadge(stringResource(R.string.blackbox_recording_badge), SoccerBotPalette.StatusDanger, SoccerBotPalette.Background)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                if (!isRecording) {
                    OutlinedTextField(
                        value = sessionNameDraft,
                        onValueChange = { sessionNameDraft = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.blackbox_session_name_hint)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SoccerBotPalette.TextPrimary,
                            unfocusedBorderColor = SoccerBotPalette.BorderStrong,
                            focusedTextColor = SoccerBotPalette.TextPrimary,
                            unfocusedTextColor = SoccerBotPalette.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("blackbox_session_name_input")
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(stringResource(R.string.blackbox_duration), style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
                            Text(formatDuration(recordingDurationMs), style = MonoNumberStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.blackbox_frames), style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
                            Text(recordedFrames.toString(), style = MonoNumberStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = SoccerBotPalette.StatusOk))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (!isRecording) {
                SharpPrimaryButton(
                    text = stringResource(R.string.blackbox_record),
                    onClick = { onStartRecording(sessionNameDraft.ifBlank { null }); sessionNameDraft = "" },
                    containerColor = SoccerBotPalette.StatusDanger,
                    contentColor = SoccerBotPalette.TextPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "blackbox_record_button"
                )
            } else {
                SharpPrimaryButton(
                    text = stringResource(R.string.blackbox_stop),
                    onClick = onStopRecording,
                    containerColor = SoccerBotPalette.TextPrimary,
                    contentColor = SoccerBotPalette.Background,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "blackbox_stop_button"
                )
            }
        }
    }

    val listPane: @Composable (Modifier) -> Unit = { mod ->
        if (sessions.isEmpty()) {
            Column(
                modifier = mod.padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.FiberManualRecord, null, tint = SoccerBotPalette.TextMuted, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.blackbox_empty_title), style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text(stringResource(R.string.blackbox_empty_body), style = MaterialTheme.typography.bodySmall, color = SoccerBotPalette.TextMuted)
            }
        } else {
            LazyColumn(modifier = mod, contentPadding = PaddingValues(vertical = 4.dp)) {
                items(sessions, key = { it.id }) { session ->
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.name, style = MonoNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                                Text(
                                    text = "${dateFormat.format(Date(session.startedAtMs))} · ${formatDuration(session.durationMs)} · ${session.frameCount}f",
                                    style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextSecondary)
                                )
                            }
                            IconButton(onClick = { pendingDelete = session }, modifier = Modifier.testTag("delete_session_${session.id}")) {
                                Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.delete), tint = SoccerBotPalette.StatusDanger, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            SharpPrimaryButton("REPLAY", { onOpenReplay(session) }, containerColor = SoccerBotPalette.StatusOk, contentColor = SoccerBotPalette.Background, testTag = "replay_session_${session.id}")
                            SharpOutlinedButton("ML", { onAutoTuneSession(session) }, borderColor = SoccerBotPalette.StatusWarn, contentColor = SoccerBotPalette.StatusWarn, testTag = "autotune_session_${session.id}")
                            SharpOutlinedButton("CSV", { onShareCsv(session) }, testTag = "share_csv_${session.id}")
                            SharpOutlinedButton("JSON", { onShareJson(session) }, testTag = "share_json_${session.id}")
                            SharpOutlinedButton("SAVE", { onSaveCsv(session) }, borderColor = SoccerBotPalette.Border, contentColor = SoccerBotPalette.TextSecondary, testTag = "save_csv_${session.id}")
                            SharpOutlinedButton("SAV-J", { onSaveJson(session) }, borderColor = SoccerBotPalette.Border, contentColor = SoccerBotPalette.TextSecondary, testTag = "save_json_${session.id}")
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(SoccerBotPalette.Background)) {
        if (maxWidth >= 600.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                recorderPane(Modifier.width(248.dp).fillMaxHeight())
                VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                listPane(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                recorderPane(Modifier.fillMaxWidth())
                HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                listPane(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }

    pendingDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SoccerBotPalette.Surface,
            shape = RoundedCornerShape(2.dp),
            title = { Text(stringResource(R.string.blackbox_delete_title), style = MaterialTheme.typography.titleMedium) },
            text = { Text(stringResource(R.string.blackbox_delete_message, session.name, session.frameCount), style = MaterialTheme.typography.bodyMedium, color = SoccerBotPalette.TextSecondary) },
            dismissButton = { SharpOutlinedButton(stringResource(R.string.cancel), { pendingDelete = null }) },
            confirmButton = { SharpPrimaryButton(stringResource(R.string.delete), { pendingDelete = null; onDeleteSession(session) }, containerColor = SoccerBotPalette.StatusDanger, contentColor = SoccerBotPalette.TextPrimary) }
        )
    }
}

@Composable
private fun SessionReplayViewer(
    session: BlackboxSessionEntity,
    frames: List<BlackboxFrameEntity>,
    onClose: () -> Unit
) {
    var cursor by remember(frames) { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var speed2x by remember { mutableStateOf(false) }
    val pathL = remember { Path() }
    val pathR = remember { Path() }

    val events = remember(frames) {
        val list = mutableListOf<ReplayEvent>()
        var prevEstop = false
        var prevFlt = 0
        var prevKick = false
        var prevDrive = false
        frames.forEachIndexed { idx, f ->
            if (f.estop && !prevEstop) list.add(ReplayEvent(idx, ReplayEventType.ESTOP))
            if (f.motFlt != 0 && prevFlt == 0) list.add(ReplayEvent(idx, ReplayEventType.FAULT))
            if (f.kickAct && !prevKick) list.add(ReplayEvent(idx, ReplayEventType.KICK))
            val isDrive = f.state == "DRIVE"
            if (isDrive && !prevDrive) list.add(ReplayEvent(idx, ReplayEventType.DRIVE))
            prevEstop = f.estop
            prevFlt = f.motFlt
            prevKick = f.kickAct
            prevDrive = isDrive
        }
        list
    }

    LaunchedEffect(isPlaying, speed2x, frames.size) {
        while (isPlaying && frames.isNotEmpty()) {
            delay(if (speed2x) 25L else 50L)
            if (cursor < frames.lastIndex) {
                cursor += 1
            } else {
                isPlaying = false
            }
        }
    }

    val current = frames.getOrNull(cursor)

    Column(modifier = Modifier.fillMaxSize().background(SoccerBotPalette.Background)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(SoccerBotPalette.Surface).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("REPLAY · ${session.name}", style = MonoNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text("${frames.size} frames · ${events.size} events", style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextSecondary))
            }
            SharpOutlinedButton("CLOSE", onClose, testTag = "replay_close_button")
        }
        HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)

        if (frames.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("NO FRAMES RECORDED", style = MonoNumberStyle.copy(color = SoccerBotPalette.TextMuted))
            }
            return
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(12.dp)
                .background(SoccerBotPalette.Surface.copy(alpha = 0.5f))
                .border(1.dp, SoccerBotPalette.Border)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val w = size.width
                val h = size.height
                val denom = frames.lastIndex.coerceAtLeast(1).toFloat()
                drawLine(SoccerBotPalette.BorderStrong, Offset(0f, h / 2f), Offset(w, h / 2f), 1f)

                pathL.reset()
                pathR.reset()
                frames.forEachIndexed { i, f ->
                    val x = (i / denom) * w
                    val yL = h - (((f.motL.coerceIn(-850, 850) + 850f) / 1700f) * h)
                    val yR = h - (((f.motR.coerceIn(-850, 850) + 850f) / 1700f) * h)
                    if (i == 0) {
                        pathL.moveTo(x, yL)
                        pathR.moveTo(x, yR)
                    } else {
                        pathL.lineTo(x, yL)
                        pathR.lineTo(x, yR)
                    }
                }
                drawPath(pathL, SoccerBotPalette.ChartSeriesA, style = Stroke(1.8f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                drawPath(pathR, SoccerBotPalette.ChartSeriesB, style = Stroke(1.8f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))

                events.forEach { ev ->
                    val ex = (ev.index / denom) * w
                    val col = when (ev.type) {
                        ReplayEventType.ESTOP -> SoccerBotPalette.StatusDanger
                        ReplayEventType.FAULT -> SoccerBotPalette.StatusDanger
                        ReplayEventType.KICK -> SoccerBotPalette.StatusWarn
                        ReplayEventType.DRIVE -> SoccerBotPalette.StatusOk
                    }
                    drawLine(col.copy(alpha = 0.65f), Offset(ex, 0f), Offset(ex, h), 1.5f)
                }

                val cx = (cursor / denom) * w
                drawLine(SoccerBotPalette.TextPrimary, Offset(cx, 0f), Offset(cx, h), 2.5f)
            }
        }

        Column(modifier = Modifier.fillMaxWidth().background(SoccerBotPalette.Surface).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Slider(
                value = cursor.toFloat(),
                onValueChange = { isPlaying = false; cursor = it.toInt().coerceIn(0, frames.lastIndex) },
                valueRange = 0f..frames.lastIndex.coerceAtLeast(1).toFloat(),
                colors = SliderDefaults.colors(thumbColor = SoccerBotPalette.TextPrimary, activeTrackColor = SoccerBotPalette.StatusOk, inactiveTrackColor = SoccerBotPalette.BorderStrong)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SharpPrimaryButton(if (isPlaying) "PAUSE" else "PLAY", { isPlaying = !isPlaying }, testTag = "replay_play_toggle")
                SharpOutlinedButton(if (speed2x) "2x" else "1x", { speed2x = !speed2x })
                SharpOutlinedButton("PREV EV", {
                    val prev = events.lastOrNull { it.index < cursor }
                    if (prev != null) cursor = prev.index
                }, enabled = events.any { it.index < cursor })
                SharpOutlinedButton("NEXT EV", {
                    val next = events.firstOrNull { it.index > cursor }
                    if (next != null) cursor = next.index
                }, enabled = events.any { it.index > cursor })
                Spacer(modifier = Modifier.weight(1f))
                Text("${cursor + 1}/${frames.size}", style = MonoNumberStyle.copy(fontSize = 11.sp))
            }
            if (current != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LabeledMetricRow("ST", current.state, modifier = Modifier.weight(1f))
                    LabeledMetricRow("MOT", "${current.motL}/${current.motR}", modifier = Modifier.weight(1f))
                    LabeledMetricRow("LOOP", "${current.loopUs}µs", modifier = Modifier.weight(1f))
                    LabeledMetricRow("FLT", "0x${current.motFlt.toString(16)}", if (current.motFlt != 0) SoccerBotPalette.StatusDanger else SoccerBotPalette.StatusOk, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    val tenths = (durationMs % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", min, sec, tenths)
}
