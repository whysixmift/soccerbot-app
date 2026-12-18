package com.hackyouth.soccerbot.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.hackyouth.soccerbot.ble.MockScenarioState
import com.hackyouth.soccerbot.model.KickerInterlockState
import com.hackyouth.soccerbot.model.TelemetryFrame
import com.hackyouth.soccerbot.ui.components.ChartSeries
import com.hackyouth.soccerbot.ui.components.HoldToKickButton
import com.hackyouth.soccerbot.ui.components.LiveTelemetryChart
import com.hackyouth.soccerbot.ui.components.StatusBadge
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette
import java.util.Locale

private enum class ZoomChart { MOTOR, PWM, LOOP, DS4 }

@Composable
fun TelemetryScreen(
    latestTelemetry: TelemetryFrame?,
    telemetryHistory: List<TelemetryFrame>,
    isPaused: Boolean,
    isMockMode: Boolean,
    mockScenario: MockScenarioState,
    interlockState: KickerInterlockState,
    onTogglePause: () -> Unit,
    onUpdateScenario: ((MockScenarioState) -> MockScenarioState) -> Unit,
    onTriggerKick: () -> Unit
) {
    var zoomedChart by remember { mutableStateOf<ZoomChart?>(null) }

    val seriesData = remember(telemetryHistory) {
        val count = telemetryHistory.size
        val motL = FloatArray(count)
        val motR = FloatArray(count)
        val lLpwm = FloatArray(count)
        val lRpwm = FloatArray(count)
        val rLpwm = FloatArray(count)
        val rRpwm = FloatArray(count)
        val loopUs = FloatArray(count)
        val ds4Age = FloatArray(count)
        for (i in 0 until count) {
            val f = telemetryHistory[i]
            motL[i] = f.mot.l.toFloat()
            motR[i] = f.mot.r.toFloat()
            lLpwm[i] = f.mot.lLpwm.toFloat()
            lRpwm[i] = f.mot.lRpwm.toFloat()
            rLpwm[i] = f.mot.rLpwm.toFloat()
            rRpwm[i] = f.mot.rRpwm.toFloat()
            loopUs[i] = f.sys.loopUs.toFloat()
            ds4Age[i] = f.ds4.ageMs.toFloat()
        }
        arrayOf(motL, motR, lLpwm, lRpwm, rLpwm, rRpwm, loopUs, ds4Age)
    }

    val frame = latestTelemetry

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoccerBotPalette.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .background(SoccerBotPalette.Surface)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .background(if (isPaused) SoccerBotPalette.StatusWarnDim else SoccerBotPalette.Background)
                    .border(1.dp, if (isPaused) SoccerBotPalette.StatusWarn else SoccerBotPalette.BorderStrong)
                    .clickable { onTogglePause() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("telemetry_pause_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPaused) "RESUME LIVE" else "PAUSE / FREEZE",
                    style = MonoNumberStyle.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPaused) SoccerBotPalette.StatusWarn else SoccerBotPalette.TextPrimary
                    )
                )
            }
            if (zoomedChart != null) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .background(SoccerBotPalette.SurfaceElevated)
                        .border(1.dp, SoccerBotPalette.BorderStrong)
                        .clickable { zoomedChart = null }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("chart_zoom_reset"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "2x2 VIEW",
                        style = MonoNumberStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SoccerBotPalette.TextPrimary)
                    )
                }
            }
            if (isMockMode) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScenarioChip("DRV", mockScenario.forceDrive, SoccerBotPalette.StatusOk) { onUpdateScenario { it.copy(forceDrive = !it.forceDrive) } }
                    ScenarioChip("FLT-L", mockScenario.forceFaultLeft, SoccerBotPalette.StatusDanger) { onUpdateScenario { it.copy(forceFaultLeft = !it.forceFaultLeft) } }
                    ScenarioChip("FLT-R", mockScenario.forceFaultRight, SoccerBotPalette.StatusDanger) { onUpdateScenario { it.copy(forceFaultRight = !it.forceFaultRight) } }
                    ScenarioChip("DS4-X", mockScenario.forceDs4Lost, SoccerBotPalette.StatusDanger) { onUpdateScenario { it.copy(forceDs4Lost = !it.forceDs4Lost) } }
                    ScenarioChip("LAG", mockScenario.forceDegradedLink, SoccerBotPalette.StatusWarn) { onUpdateScenario { it.copy(forceDegradedLink = !it.forceDegradedLink) } }
                    ScenarioChip("ADC", mockScenario.enableBatteryAdc, SoccerBotPalette.StatusOk) { onUpdateScenario { it.copy(enableBatteryAdc = !it.enableBatteryAdc) } }
                    ScenarioChip("K-OFF", mockScenario.forceKickerDisabled, SoccerBotPalette.StatusWarn) { onUpdateScenario { it.copy(forceKickerDisabled = !it.forceKickerDisabled) } }
                }
            } else {
                Text(
                    text = "TAP CHART TO ZOOM · 10s",
                    style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted),
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)

        val motorChart: @Composable (Modifier) -> Unit = { mod ->
            LiveTelemetryChart(
                title = stringResource(R.string.chart_motor_title),
                unitSuffix = "",
                minY = -850f,
                maxY = 850f,
                showZeroLine = true,
                isZoomed = zoomedChart == ZoomChart.MOTOR,
                onToggleZoom = { zoomedChart = if (zoomedChart == ZoomChart.MOTOR) null else ZoomChart.MOTOR },
                series = listOf(
                    ChartSeries("L", SoccerBotPalette.ChartSeriesA, seriesData[0], frame?.mot?.l?.toString() ?: "--"),
                    ChartSeries("R", SoccerBotPalette.ChartSeriesB, seriesData[1], frame?.mot?.r?.toString() ?: "--")
                ),
                modifier = mod
            )
        }
        val pwmChart: @Composable (Modifier) -> Unit = { mod ->
            LiveTelemetryChart(
                title = "PWM (LPWM / RPWM)",
                unitSuffix = "",
                minY = 0f,
                maxY = 900f,
                isZoomed = zoomedChart == ZoomChart.PWM,
                onToggleZoom = { zoomedChart = if (zoomedChart == ZoomChart.PWM) null else ZoomChart.PWM },
                series = listOf(
                    ChartSeries("LL", SoccerBotPalette.ChartSeriesA, seriesData[2], frame?.mot?.lLpwm?.toString() ?: "--"),
                    ChartSeries("LR", SoccerBotPalette.ChartSeriesD, seriesData[3], frame?.mot?.lRpwm?.toString() ?: "--", dashed = true),
                    ChartSeries("RL", SoccerBotPalette.ChartSeriesC, seriesData[4], frame?.mot?.rLpwm?.toString() ?: "--"),
                    ChartSeries("RR", SoccerBotPalette.StatusDanger, seriesData[5], frame?.mot?.rRpwm?.toString() ?: "--", dashed = true)
                ),
                modifier = mod
            )
        }
        val loopChart: @Composable (Modifier) -> Unit = { mod ->
            LiveTelemetryChart(
                title = stringResource(R.string.chart_loop_title),
                unitSuffix = "µs",
                minY = 0f,
                maxY = 2000f,
                isZoomed = zoomedChart == ZoomChart.LOOP,
                onToggleZoom = { zoomedChart = if (zoomedChart == ZoomChart.LOOP) null else ZoomChart.LOOP },
                series = listOf(
                    ChartSeries("LOOP", SoccerBotPalette.ChartSeriesB, seriesData[6], frame?.let { "${it.sys.loopUs}µs" } ?: "--")
                ),
                modifier = mod
            )
        }
        val ds4Chart: @Composable (Modifier) -> Unit = { mod ->
            LiveTelemetryChart(
                title = stringResource(R.string.chart_ds4_title),
                unitSuffix = "ms",
                minY = 0f,
                maxY = 1000f,
                isZoomed = zoomedChart == ZoomChart.DS4,
                onToggleZoom = { zoomedChart = if (zoomedChart == ZoomChart.DS4) null else ZoomChart.DS4 },
                series = listOf(
                    ChartSeries("AGE", SoccerBotPalette.ChartSeriesC, seriesData[7], frame?.let { "${it.ds4.ageMs}ms" } ?: "--")
                ),
                modifier = mod
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isWide = maxWidth >= 540.dp
            if (zoomedChart != null) {
                when (zoomedChart) {
                    ZoomChart.MOTOR -> motorChart(Modifier.fillMaxSize())
                    ZoomChart.PWM -> pwmChart(Modifier.fillMaxSize())
                    ZoomChart.LOOP -> loopChart(Modifier.fillMaxSize())
                    ZoomChart.DS4 -> ds4Chart(Modifier.fillMaxSize())
                    null -> Unit
                }
            } else if (isWide) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        motorChart(Modifier.weight(1f).fillMaxHeight())
                        VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                        pwmChart(Modifier.weight(1f).fillMaxHeight())
                    }
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        loopChart(Modifier.weight(1f).fillMaxHeight())
                        VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                        ds4Chart(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    motorChart(Modifier.fillMaxWidth().height(145.dp))
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    pwmChart(Modifier.fillMaxWidth().height(145.dp))
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    loopChart(Modifier.fillMaxWidth().height(130.dp))
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    ds4Chart(Modifier.fillMaxWidth().height(130.dp))
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 540.dp) {
                TelemetryBottomStripWide(frame, interlockState, onTriggerKick)
            } else {
                TelemetryBottomStripCompact(frame, interlockState, onTriggerKick)
            }
        }
    }
}

@Composable
private fun ScenarioChip(
    label: String,
    active: Boolean,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .background(if (active) color.copy(alpha = 0.2f) else SoccerBotPalette.Background)
            .border(1.dp, if (active) color else SoccerBotPalette.Border)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("scenario_$label"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MonoNumberStyle.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) color else SoccerBotPalette.TextMuted
            )
        )
    }
}

@Composable
private fun TelemetryBottomStripWide(
    frame: TelemetryFrame?,
    interlockState: KickerInterlockState,
    onTriggerKick: () -> Unit
) {
    val ds4 = frame?.ds4
    val isLinked = ds4?.conn == true
    val ly = ds4?.ly ?: 0
    val rx = ds4?.rx ?: 0
    val r2 = (ds4?.r2 ?: 0).coerceIn(0, 1023)
    val mot = frame?.mot
    val kick = frame?.kick
    val flt = mot?.flt ?: 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .background(SoccerBotPalette.Surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Ds4Crosshair(isLinked, ly, rx)
            Column(modifier = Modifier.width(102.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("DS4", style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
                    StatusBadge(if (isLinked) "OK" else "LOST", if (isLinked) SoccerBotPalette.StatusOk else SoccerBotPalette.StatusDanger, if (isLinked) SoccerBotPalette.StatusOkDim else SoccerBotPalette.StatusDangerDim)
                }
                Text("LY $ly  RX $rx", style = MonoNumberStyle.copy(fontSize = 10.sp), maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniFlag("L1", ds4?.l1 == 1)
                    MiniFlag("R1", ds4?.r1 == 1)
                    LinearProgressIndicator({ r2 / 1023f }, Modifier.weight(1f).height(5.dp), SoccerBotPalette.TextPrimary, SoccerBotPalette.Background)
                }
            }
        }
        VerticalDivider(Modifier.fillMaxHeight(), 1.dp, SoccerBotPalette.Border)
        Column(modifier = Modifier.width(106.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("FLT / RPWM", style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
            FaultBadge(flt, mot?.hasLeftFault == true, mot?.hasRightFault == true)
            Text("R ${mot?.lRpwm ?: 0}/${mot?.rRpwm ?: 0}", style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextSecondary), maxLines = 1)
        }
        VerticalDivider(Modifier.fillMaxHeight(), 1.dp, SoccerBotPalette.Border)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactMetric("VBAT", frame?.sys?.vbatMv?.let { String.format(Locale.US, "%.2fV", it / 1000f) } ?: "N/A")
                CompactMetric("HEAP", frame?.sys?.heap?.let { "${it / 1024}KB" } ?: "N/A")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactMetric("YAW", frame?.imu?.yaw?.let { String.format(Locale.US, "%.1f°", it) } ?: "N/A")
                CompactMetric("RATE", frame?.imu?.rate?.let { String.format(Locale.US, "%.1f°/s", it) } ?: "N/A")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactMetric("KICK", kickerStatusText(kick))
                CompactMetric("T", frame?.let { "${it.t}ms" } ?: "N/A")
            }
        }
        HoldToKickButton(interlockState, kick?.cdMs ?: 0, onTriggerKick, Modifier.width(156.dp).fillMaxHeight())
    }
}

@Composable
private fun TelemetryBottomStripCompact(
    frame: TelemetryFrame?,
    interlockState: KickerInterlockState,
    onTriggerKick: () -> Unit
) {
    val ds4 = frame?.ds4
    val isLinked = ds4?.conn == true
    val mot = frame?.mot
    val kick = frame?.kick

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SoccerBotPalette.Surface)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Ds4Crosshair(isLinked, ds4?.ly ?: 0, ds4?.rx ?: 0)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(if (isLinked) "DS4 OK" else "DS4 LOST", if (isLinked) SoccerBotPalette.StatusOk else SoccerBotPalette.StatusDanger, if (isLinked) SoccerBotPalette.StatusOkDim else SoccerBotPalette.StatusDangerDim)
                    FaultBadge(mot?.flt ?: 0, mot?.hasLeftFault == true, mot?.hasRightFault == true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactMetric("VBAT", frame?.sys?.vbatMv?.let { String.format(Locale.US, "%.2fV", it / 1000f) } ?: "N/A")
                    CompactMetric("HEAP", frame?.sys?.heap?.let { "${it / 1024}KB" } ?: "N/A")
                    CompactMetric("KICK", kickerStatusText(kick))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactMetric("YAW", frame?.imu?.yaw?.let { String.format(Locale.US, "%.1f°", it) } ?: "N/A")
                    CompactMetric("RPWM", "${mot?.lRpwm ?: 0}/${mot?.rRpwm ?: 0}")
                }
            }
        }
        HoldToKickButton(interlockState, kick?.cdMs ?: 0, onTriggerKick, Modifier.fillMaxWidth().height(48.dp))
    }
}

@Composable
private fun Ds4Crosshair(isLinked: Boolean, ly: Int, rx: Int) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .background(SoccerBotPalette.Background)
            .border(1.dp, SoccerBotPalette.BorderStrong)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(SoccerBotPalette.Border, Offset(cx, 0f), Offset(cx, size.height), 1f)
            drawLine(SoccerBotPalette.Border, Offset(0f, cy), Offset(size.width, cy), 1f)
            val px = cx + (rx / 512f).coerceIn(-1f, 1f) * (size.width * 0.4f)
            val py = cy + (ly / 512f).coerceIn(-1f, 1f) * (size.height * 0.4f)
            drawCircle(if (isLinked) SoccerBotPalette.StatusOk else SoccerBotPalette.TextMuted, 4f, Offset(px, py))
        }
    }
}

@Composable
private fun FaultBadge(flt: Int, left: Boolean, right: Boolean) {
    if (flt == 0) {
        StatusBadge("OK 0x00", SoccerBotPalette.StatusOk, SoccerBotPalette.StatusOkDim)
    } else {
        StatusBadge(
            buildString {
                if (left) append("L ")
                if (right) append("R")
            }.trim(),
            SoccerBotPalette.StatusDanger,
            SoccerBotPalette.StatusDangerDim
        )
    }
}

private fun kickerStatusText(kick: com.hackyouth.soccerbot.model.KickerState?): String {
    return when {
        kick == null -> "N/A"
        kick.act -> "FIRE"
        !kick.en -> "OFF"
        kick.cdMs > 0 -> "${kick.cdMs}ms"
        else -> "ARMED"
    }
}

@Composable
private fun CompactMetric(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
        Text(
            text = value,
            style = MonoNumberStyle.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (value == "N/A") SoccerBotPalette.TextMuted else SoccerBotPalette.TextPrimary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun MiniFlag(label: String, active: Boolean) {
    Box(
        modifier = Modifier
            .background(if (active) SoccerBotPalette.StatusOkDim else SoccerBotPalette.Background)
            .border(1.dp, if (active) SoccerBotPalette.StatusOk else SoccerBotPalette.Border)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            style = MonoNumberStyle.copy(
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) SoccerBotPalette.StatusOk else SoccerBotPalette.TextMuted
            )
        )
    }
}
