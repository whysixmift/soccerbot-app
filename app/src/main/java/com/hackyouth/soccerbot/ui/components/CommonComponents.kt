package com.hackyouth.soccerbot.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.KickerInterlockState
import com.hackyouth.soccerbot.model.KickerLockReason
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.model.TelemetryFrame
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PanelCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SoccerBotPalette.Border,
    backgroundColor: Color = SoccerBotPalette.Surface,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .border(1.dp, borderColor)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun SharpPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = SoccerBotPalette.TextPrimary,
    contentColor: Color = SoccerBotPalette.Background,
    testTag: String? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = SoccerBotPalette.SurfaceElevated,
            disabledContentColor = SoccerBotPalette.TextMuted
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SharpOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = SoccerBotPalette.BorderStrong,
    contentColor: Color = SoccerBotPalette.TextPrimary,
    testTag: String? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(1.dp, if (enabled) borderColor else SoccerBotPalette.Border),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor,
            disabledContentColor = SoccerBotPalette.TextMuted
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(backgroundColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(color)
        )
        Text(
            text = text,
            style = MonoNumberStyle.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                letterSpacing = 0.4.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
fun StickyEstopBar(
    linkStatus: LinkStatus,
    isMockMode: Boolean,
    latestTelemetry: TelemetryFrame?,
    rttMs: Int?,
    packetLossPct: Int,
    onEstopClick: () -> Unit,
    onResetEstopConfirmed: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }
    val estopActive = latestTelemetry?.estop == true
    val linkColor = when (linkStatus) {
        LinkStatus.CONNECTED -> SoccerBotPalette.StatusOk
        LinkStatus.LINK_DEGRADED, LinkStatus.CONNECTING, LinkStatus.RECONNECTING -> SoccerBotPalette.StatusWarn
        LinkStatus.DISCONNECTED -> SoccerBotPalette.StatusDanger
    }
    val linkBg = when (linkStatus) {
        LinkStatus.CONNECTED -> SoccerBotPalette.StatusOkDim
        LinkStatus.LINK_DEGRADED, LinkStatus.CONNECTING, LinkStatus.RECONNECTING -> SoccerBotPalette.StatusWarnDim
        LinkStatus.DISCONNECTED -> SoccerBotPalette.StatusDangerDim
    }
    val linkLabel = when (linkStatus) {
        LinkStatus.CONNECTED -> stringResource(R.string.status_connected)
        LinkStatus.LINK_DEGRADED -> stringResource(R.string.status_degraded)
        LinkStatus.CONNECTING -> stringResource(R.string.status_connecting)
        LinkStatus.RECONNECTING -> stringResource(R.string.status_reconnecting)
        LinkStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
    }
    val robotId = latestTelemetry?.id ?: 0
    val stateLabel = latestTelemetry?.st?.wireName ?: "--"
    val rttLabel = rttMs?.let { "${it}ms" } ?: "--"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (estopActive) SoccerBotPalette.StatusDangerDim else SoccerBotPalette.Surface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatusBadge(
                    text = linkLabel,
                    color = linkColor,
                    backgroundColor = linkBg
                )
                if (isMockMode) {
                    Text(
                        text = stringResource(R.string.connect_mock_badge),
                        style = MonoNumberStyle.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoccerBotPalette.StatusWarn
                        )
                    )
                }
                InlineTelemetryStat(
                    label = "ID",
                    value = stringResource(R.string.robot_id_format, robotId)
                )
                InlineTelemetryStat(
                    label = stringResource(R.string.state_label),
                    value = stateLabel,
                    valueColor = if (estopActive) SoccerBotPalette.StatusDanger else SoccerBotPalette.TextPrimary
                )
                InlineTelemetryStat(
                    label = stringResource(R.string.rtt_label),
                    value = rttLabel
                )
                InlineTelemetryStat(
                    label = stringResource(R.string.loss_label),
                    value = "${packetLossPct}%",
                    valueColor = if (packetLossPct > 10) SoccerBotPalette.StatusWarn else SoccerBotPalette.TextSecondary
                )
            }

            if (estopActive) {
                Button(
                    onClick = { showResetDialog = true },
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoccerBotPalette.StatusWarn,
                        contentColor = SoccerBotPalette.Background
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_estop_button")
                ) {
                    Text(
                        text = stringResource(R.string.reset_estop_button),
                        style = MonoNumberStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoccerBotPalette.Background
                        ),
                        maxLines = 1
                    )
                }
            } else {
                Button(
                    onClick = onEstopClick,
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoccerBotPalette.StatusDanger,
                        contentColor = SoccerBotPalette.TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("estop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.estop_button),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.estop_button),
                        style = MonoNumberStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoccerBotPalette.TextPrimary
                        ),
                        maxLines = 1
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = if (estopActive) SoccerBotPalette.StatusDanger else SoccerBotPalette.Border
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = SoccerBotPalette.Surface,
            shape = RoundedCornerShape(2.dp),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = SoccerBotPalette.StatusWarn
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.reset_estop_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.reset_estop_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoccerBotPalette.TextSecondary
                )
            },
            dismissButton = {
                SharpOutlinedButton(
                    text = stringResource(R.string.cancel),
                    onClick = { showResetDialog = false },
                    testTag = "reset_estop_cancel"
                )
            },
            confirmButton = {
                SharpPrimaryButton(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        showResetDialog = false
                        onResetEstopConfirmed()
                    },
                    containerColor = SoccerBotPalette.StatusWarn,
                    contentColor = SoccerBotPalette.Background,
                    testTag = "reset_estop_confirm"
                )
            }
        )
    }
}

@Composable
private fun InlineTelemetryStat(
    label: String,
    value: String,
    valueColor: Color = SoccerBotPalette.TextPrimary
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted)
        )
        Text(
            text = value,
            style = MonoNumberStyle.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor
            ),
            maxLines = 1
        )
    }
}

data class ChartSeries(
    val label: String,
    val color: Color,
    val values: FloatArray,
    val latestText: String,
    val dashed: Boolean = false
)

private val GridDashEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
private val SeriesDashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)

@Composable
fun LiveTelemetryChart(
    title: String,
    unitSuffix: String,
    minY: Float,
    maxY: Float,
    series: List<ChartSeries>,
    showZeroLine: Boolean = false,
    isZoomed: Boolean = false,
    onToggleZoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val drawPath = remember { Path() }

    Column(
        modifier = modifier
            .background(SoccerBotPalette.Background)
            .let { if (onToggleZoom != null) it.clickable { onToggleZoom() } else it }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isZoomed) {
                    Text(
                        text = "ZOOM",
                        style = MonoNumberStyle.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoccerBotPalette.StatusOk
                        )
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                series.forEach { s ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 8.dp, height = 2.dp)
                                .background(if (s.dashed) s.color.copy(alpha = 0.65f) else s.color)
                        )
                        Text(
                            text = "${s.label} ${s.latestText}",
                            style = MonoNumberStyle.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (s.dashed) SoccerBotPalette.TextSecondary else SoccerBotPalette.TextPrimary
                            )
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(SoccerBotPalette.Surface.copy(alpha = 0.45f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
            ) {
                val width = size.width
                val height = size.height
                val span = (maxY - minY).coerceAtLeast(1f)

                drawLine(SoccerBotPalette.Border, Offset(0f, height * 0.25f), Offset(width, height * 0.25f), 1f, pathEffect = GridDashEffect)
                drawLine(SoccerBotPalette.Border, Offset(0f, height * 0.5f), Offset(width, height * 0.5f), 1f, pathEffect = GridDashEffect)
                drawLine(SoccerBotPalette.Border, Offset(0f, height * 0.75f), Offset(width, height * 0.75f), 1f, pathEffect = GridDashEffect)

                if (showZeroLine && minY < 0f && maxY > 0f) {
                    val yZero = height * (maxY / span)
                    drawLine(SoccerBotPalette.BorderStrong, Offset(0f, yZero), Offset(width, yZero), 1.2f)
                }

                val maxSlots = (ContractConstants.RING_BUFFER_CAPACITY - 1).coerceAtLeast(1).toFloat()
                for (s in series) {
                    val vals = s.values
                    val count = vals.size
                    if (count < 2) continue
                    drawPath.reset()
                    val offsetSlots = (ContractConstants.RING_BUFFER_CAPACITY - count).coerceAtLeast(0)
                    for (idx in 0 until count) {
                        val x = ((idx + offsetSlots) / maxSlots) * width
                        val clamped = vals[idx].coerceIn(minY, maxY)
                        val y = height - (((clamped - minY) / span) * height)
                        if (idx == 0) drawPath.moveTo(x, y) else drawPath.lineTo(x, y)
                    }
                    drawPath(
                        path = drawPath,
                        color = s.color,
                        style = Stroke(
                            width = if (isZoomed) 2.2f else 1.8f,
                            cap = StrokeCap.Butt,
                            join = StrokeJoin.Miter,
                            pathEffect = if (s.dashed) SeriesDashEffect else null
                        )
                    )
                }
            }
            Text(
                text = "${maxY.toInt()}$unitSuffix",
                style = MonoNumberStyle.copy(fontSize = 8.sp, color = SoccerBotPalette.TextMuted),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
            Text(
                text = "${minY.toInt()}$unitSuffix",
                style = MonoNumberStyle.copy(fontSize = 8.sp, color = SoccerBotPalette.TextMuted),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
fun HoldToKickButton(
    interlock: KickerInterlockState,
    cooldownMs: Int,
    onTriggerKick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }

    val lockReasonText = when (interlock.reason) {
        KickerLockReason.ESTOP_ACTIVE -> stringResource(R.string.interlock_estop)
        KickerLockReason.MOTORS_MOVING -> stringResource(R.string.interlock_moving)
        KickerLockReason.KICKER_DISABLED -> stringResource(R.string.interlock_disabled)
        KickerLockReason.COOLDOWN_ACTIVE -> stringResource(R.string.interlock_cooldown, cooldownMs)
        null -> null
    }

    val accentColor = if (interlock.canFire) SoccerBotPalette.StatusWarn else SoccerBotPalette.TextMuted

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (interlock.canFire) SoccerBotPalette.StatusWarnDim else SoccerBotPalette.Surface)
            .border(1.dp, if (interlock.canFire) SoccerBotPalette.StatusWarn else SoccerBotPalette.Border)
            .testTag("test_kick_button")
            .pointerInput(interlock.canFire) {
                if (!interlock.canFire) return@pointerInput
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        holdProgress = 0f
                        val job = scope.launch {
                            val steps = 20
                            val stepDelay = ContractConstants.TEST_KICK_HOLD_MS / steps
                            var completed = true
                            for (i in 1..steps) {
                                delay(stepDelay)
                                if (!isHolding) {
                                    completed = false
                                    break
                                }
                                holdProgress = i / steps.toFloat()
                            }
                            if (completed && isHolding) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTriggerKick()
                                delay(140L)
                            }
                            holdProgress = 0f
                            isHolding = false
                        }
                        tryAwaitRelease()
                        isHolding = false
                        if (holdProgress < 1f) {
                            job.cancel()
                            holdProgress = 0f
                        }
                    }
                )
            }
    ) {
        if (holdProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(holdProgress)
                    .fillMaxHeight()
                    .background(SoccerBotPalette.StatusWarn.copy(alpha = 0.4f))
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!interlock.canFire) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = stringResource(R.string.test_kicker_locked),
                        tint = SoccerBotPalette.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Column {
                    Text(
                        text = if (interlock.canFire) {
                            if (holdProgress >= 1f) "KICKING..." else "TEST KICK (300ms)"
                        } else {
                            stringResource(R.string.test_kicker_locked)
                        },
                        style = MonoNumberStyle.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        ),
                        maxLines = 1
                    )
                    if (lockReasonText != null) {
                        Text(
                            text = lockReasonText,
                            style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted),
                            maxLines = 1
                        )
                    }
                }
            }
            if (interlock.canFire) {
                Text(
                    text = "${(holdProgress * 100).toInt()}%",
                    style = MonoNumberStyle.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SoccerBotPalette.StatusWarn
                    )
                )
            }
        }
    }
}

@Composable
fun LabeledMetricRow(
    label: String,
    value: String,
    valueColor: Color = SoccerBotPalette.TextPrimary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextMuted),
            maxLines = 1
        )
        Text(
            text = value,
            style = MonoNumberStyle.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            ),
            maxLines = 1
        )
    }
}
