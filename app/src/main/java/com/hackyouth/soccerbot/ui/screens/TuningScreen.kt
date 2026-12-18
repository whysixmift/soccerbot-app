package com.hackyouth.soccerbot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.hackyouth.soccerbot.data.local.TuningProfileEntity
import com.hackyouth.soccerbot.ml.AutoTuneResult
import com.hackyouth.soccerbot.ml.TuneObjective
import com.hackyouth.soccerbot.model.BrakeMode
import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.RobotConfig
import com.hackyouth.soccerbot.ui.components.SharpOutlinedButton
import com.hackyouth.soccerbot.ui.components.SharpPrimaryButton
import com.hackyouth.soccerbot.ui.components.StatusBadge
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette
import kotlin.math.roundToInt

@Composable
fun TuningScreen(
    profiles: List<TuningProfileEntity>,
    selectedProfileId: Long?,
    selectedProfileName: String,
    editingConfig: RobotConfig,
    lastSyncedConfig: RobotConfig?,
    activeEspCrc: String?,
    activeEspVersion: Int?,
    isMotorMoving: Boolean,
    isRobotDriving: Boolean,
    autoTuneObjective: TuneObjective,
    autoTuneResult: AutoTuneResult?,
    onSelectAutoTuneObjective: (TuneObjective) -> Unit,
    onRunAutoTune: () -> Unit,
    onApplyAutoTune: () -> Unit,
    onDismissAutoTune: () -> Unit,
    onSelectProfile: (TuningProfileEntity) -> Unit,
    onUpdateConfig: ((RobotConfig) -> RobotConfig) -> Unit,
    onRevertToSynced: () -> Unit,
    onSaveLocalProfile: () -> Unit,
    onCreateProfile: (String) -> Unit,
    onRenameProfile: (String) -> Unit,
    onDeleteProfile: (TuningProfileEntity) -> Unit,
    onPullConfig: () -> Unit,
    onPushConfig: () -> Unit
) {
    if (autoTuneResult != null) {
        AutoTuneAnalyzerView(
            result = autoTuneResult,
            objective = autoTuneObjective,
            onSelectObjective = onSelectAutoTuneObjective,
            onRerun = onRunAutoTune,
            onApply = onApplyAutoTune,
            onDismiss = onDismissAutoTune
        )
        return
    }
    val validation = editingConfig.validate()
    val localCrc = remember(editingConfig) { editingConfig.computeCrcHex() }
    val selectedEntity = profiles.firstOrNull { it.id == selectedProfileId }
    val diffCount = remember(editingConfig, lastSyncedConfig) {
        if (lastSyncedConfig == null) 0 else countConfigDiffs(editingConfig, lastSyncedConfig)
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDriveConfirmDialog by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    val paramsList: @Composable (Modifier) -> Unit = { mod ->
        LazyColumn(
            modifier = mod,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            if (!validation.isValid) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoccerBotPalette.StatusDangerDim)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = SoccerBotPalette.StatusDanger, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (validation.baseExceedsMax) stringResource(R.string.tuning_cross_error) else validation.invalidFields.joinToString(", "),
                            style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.StatusDanger)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            item { SectionLabel(stringResource(R.string.tuning_section_drive)) }
            item { CompactSliderRow(stringResource(R.string.param_base_pwm), editingConfig.basePwm, lastSyncedConfig?.basePwm, ContractConstants.BASE_PWM_MIN, ContractConstants.BASE_PWM_MAX, ContractConstants.BASE_PWM_STEP, hasError = validation.baseExceedsMax) { v -> onUpdateConfig { it.copy(basePwm = v) } } }
            item { CompactSliderRow(stringResource(R.string.param_max_pwm), editingConfig.maxPwm, lastSyncedConfig?.maxPwm, ContractConstants.MAX_PWM_MIN, ContractConstants.MAX_PWM_MAX, ContractConstants.MAX_PWM_STEP, hasError = validation.baseExceedsMax) { v -> onUpdateConfig { it.copy(maxPwm = v) } } }
            item { CompactSliderRow(stringResource(R.string.param_turn_pwm), editingConfig.turnPwm, lastSyncedConfig?.turnPwm, ContractConstants.TURN_PWM_MIN, ContractConstants.TURN_PWM_MAX, ContractConstants.TURN_PWM_STEP) { v -> onUpdateConfig { it.copy(turnPwm = v) } } }
            item { CompactSliderRow(stringResource(R.string.param_slew_step), editingConfig.slewStep, lastSyncedConfig?.slewStep, ContractConstants.SLEW_STEP_MIN, ContractConstants.SLEW_STEP_MAX, ContractConstants.SLEW_STEP_STEP) { v -> onUpdateConfig { it.copy(slewStep = v) } } }

            item { SectionLabel(stringResource(R.string.tuning_section_input)) }
            item { CompactSliderRow(stringResource(R.string.param_deadzone), editingConfig.deadzone, lastSyncedConfig?.deadzone, ContractConstants.DEADZONE_MIN, ContractConstants.DEADZONE_MAX, ContractConstants.DEADZONE_STEP) { v -> onUpdateConfig { it.copy(deadzone = v) } } }
            item { CompactSliderRow(stringResource(R.string.param_expo_pct), editingConfig.expoPct, lastSyncedConfig?.expoPct, ContractConstants.EXPO_PCT_MIN, ContractConstants.EXPO_PCT_MAX, ContractConstants.EXPO_PCT_STEP, "%") { v -> onUpdateConfig { it.copy(expoPct = v) } } }

            item { SectionLabel(stringResource(R.string.tuning_section_kicker)) }
            item { CompactSliderRow(stringResource(R.string.param_kick_ms), editingConfig.kickMs, lastSyncedConfig?.kickMs, ContractConstants.KICK_MS_MIN, ContractConstants.KICK_MS_MAX, ContractConstants.KICK_MS_STEP, "ms") { v -> onUpdateConfig { it.copy(kickMs = v) } } }
            item { CompactSliderRow(stringResource(R.string.param_kick_cd_ms), editingConfig.kickCdMs, lastSyncedConfig?.kickCdMs, ContractConstants.KICK_CD_MS_MIN, ContractConstants.KICK_CD_MS_MAX, ContractConstants.KICK_CD_MS_STEP, "ms") { v -> onUpdateConfig { it.copy(kickCdMs = v) } } }

            item {
                SectionLabel(stringResource(R.string.tuning_section_flags))
                val brakeDiff = lastSyncedConfig != null && editingConfig.brakeMode != lastSyncedConfig.brakeMode
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.width(100.dp)) {
                        Text(stringResource(R.string.param_brake_mode), style = MonoNumberStyle.copy(fontSize = 11.sp, color = if (brakeDiff) SoccerBotPalette.StatusWarn else SoccerBotPalette.TextSecondary))
                        if (brakeDiff) Text("ESP: ${lastSyncedConfig?.brakeMode?.wireName}", style = MonoNumberStyle.copy(fontSize = 8.sp, color = SoccerBotPalette.StatusWarn))
                    }
                    BrakeSegment(stringResource(R.string.tuning_brake_coast), editingConfig.brakeMode == BrakeMode.COAST, { onUpdateConfig { it.copy(brakeMode = BrakeMode.COAST) } }, Modifier.weight(1f))
                    BrakeSegment(stringResource(R.string.tuning_brake_brake), editingConfig.brakeMode == BrakeMode.BRAKE, { onUpdateConfig { it.copy(brakeMode = BrakeMode.BRAKE) } }, Modifier.weight(1f))
                }
                if (isMotorMoving) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(SoccerBotPalette.StatusWarnDim).padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, null, tint = SoccerBotPalette.StatusWarn, modifier = Modifier.size(13.dp))
                        Text(stringResource(R.string.tuning_polarity_locked), style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.StatusWarn))
                    }
                }
                CompactSwitch(stringResource(R.string.param_inv_left), editingConfig.invLeft, lastSyncedConfig?.invLeft, !isMotorMoving) { c -> onUpdateConfig { it.copy(invLeft = c) } }
                CompactSwitch(stringResource(R.string.param_inv_right), editingConfig.invRight, lastSyncedConfig?.invRight, !isMotorMoving) { c -> onUpdateConfig { it.copy(invRight = c) } }
                CompactSwitch(stringResource(R.string.param_imu_assist), editingConfig.imuAssist, lastSyncedConfig?.imuAssist, true) { c -> onUpdateConfig { it.copy(imuAssist = c) } }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SoccerBotPalette.Background)
    ) {
        if (maxWidth >= 600.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                        .background(SoccerBotPalette.Surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.tuning_profiles_header), style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { draftName = ""; showCreateDialog = true }, modifier = Modifier.testTag("create_profile_button")) {
                            Icon(Icons.Outlined.Add, stringResource(R.string.tuning_new_profile), tint = SoccerBotPalette.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        items(profiles, key = { it.id }) { profile ->
                            val active = profile.id == selectedProfileId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(if (active) SoccerBotPalette.SurfaceElevated else SoccerBotPalette.Surface)
                                    .clickable { onSelectProfile(profile) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("profile_chip_${profile.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(profile.name, style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = if (active) SoccerBotPalette.TextPrimary else SoccerBotPalette.TextSecondary), maxLines = 1)
                                if (profile.isPreset) Text("STD", style = MonoNumberStyle.copy(fontSize = 8.sp, color = SoccerBotPalette.TextMuted))
                            }
                            HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                        }
                    }
                    if (selectedEntity != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            IconButton(onClick = { draftName = selectedProfileName; showRenameDialog = true }, modifier = Modifier.testTag("rename_profile_button")) {
                                Icon(Icons.Outlined.Edit, stringResource(R.string.tuning_rename), tint = SoccerBotPalette.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onCreateProfile("${selectedProfileName}-Copy") }, modifier = Modifier.testTag("duplicate_profile_button")) {
                                Icon(Icons.Outlined.ContentCopy, stringResource(R.string.tuning_duplicate), tint = SoccerBotPalette.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.testTag("delete_profile_button")) {
                                Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.delete), tint = SoccerBotPalette.StatusDanger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("CRC ${activeEspCrc ?: localCrc}", style = MonoNumberStyle.copy(fontSize = 10.sp, color = if (activeEspCrc != null) SoccerBotPalette.StatusOk else SoccerBotPalette.TextSecondary))
                            if (diffCount > 0) StatusBadge("$diffCount MOD", SoccerBotPalette.StatusWarn, SoccerBotPalette.StatusWarnDim)
                        }
                        if (diffCount > 0) {
                            SharpOutlinedButton("REVERT ESP32", onRevertToSynced, borderColor = SoccerBotPalette.StatusWarn, contentColor = SoccerBotPalette.StatusWarn, modifier = Modifier.fillMaxWidth(), testTag = "revert_config_button")
                        }
                        SharpOutlinedButton("AUTO-TUNE (LOCAL ML)", onRunAutoTune, borderColor = SoccerBotPalette.StatusOk, contentColor = SoccerBotPalette.StatusOk, modifier = Modifier.fillMaxWidth(), testTag = "run_autotune_button")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SharpOutlinedButton("SAVE", onSaveLocalProfile, Modifier.weight(1f), enabled = validation.isValid, testTag = "save_local_profile_button")
                            SharpOutlinedButton("PULL", onPullConfig, Modifier.weight(1f), testTag = "pull_config_button")
                        }
                        SharpPrimaryButton(
                            text = stringResource(R.string.tuning_push),
                            onClick = { if (isRobotDriving) showDriveConfirmDialog = true else onPushConfig() },
                            enabled = validation.isValid,
                            containerColor = SoccerBotPalette.StatusOk,
                            contentColor = SoccerBotPalette.Background,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "push_config_button"
                        )
                    }
                }
                VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                paramsList(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxWidth().background(SoccerBotPalette.Surface).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CRC ${activeEspCrc ?: localCrc} · v${activeEspVersion ?: 1}", style = MonoNumberStyle.copy(fontSize = 10.sp, color = if (activeEspCrc != null) SoccerBotPalette.StatusOk else SoccerBotPalette.TextSecondary))
                        if (diffCount > 0) StatusBadge("$diffCount MOD", SoccerBotPalette.StatusWarn, SoccerBotPalette.StatusWarnDim)
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        profiles.forEach { profile ->
                            val active = profile.id == selectedProfileId
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .background(if (active) SoccerBotPalette.TextPrimary else SoccerBotPalette.Background)
                                    .border(1.dp, if (active) SoccerBotPalette.TextPrimary else SoccerBotPalette.Border)
                                    .clickable { onSelectProfile(profile) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("profile_chip_${profile.name}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(profile.name, style = MonoNumberStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active) SoccerBotPalette.Background else SoccerBotPalette.TextPrimary))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (diffCount > 0) SharpOutlinedButton("REVERT", onRevertToSynced, borderColor = SoccerBotPalette.StatusWarn, contentColor = SoccerBotPalette.StatusWarn, testTag = "revert_config_button")
                        SharpOutlinedButton("ML TUNE", onRunAutoTune, borderColor = SoccerBotPalette.StatusOk, contentColor = SoccerBotPalette.StatusOk, testTag = "run_autotune_button")
                        SharpOutlinedButton("PULL", onPullConfig, Modifier.weight(1f), testTag = "pull_config_button")
                        SharpPrimaryButton("PUSH NVS", { if (isRobotDriving) showDriveConfirmDialog = true else onPushConfig() }, Modifier.weight(1f), enabled = validation.isValid, containerColor = SoccerBotPalette.StatusOk, contentColor = SoccerBotPalette.Background, testTag = "push_config_button")
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                paramsList(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }

    if (showCreateDialog) {
        ProfileNameDialog(stringResource(R.string.tuning_new_profile), draftName, { draftName = it }, { showCreateDialog = false }) {
            showCreateDialog = false
            onCreateProfile(draftName)
        }
    }
    if (showRenameDialog) {
        ProfileNameDialog(stringResource(R.string.tuning_rename), draftName, { draftName = it }, { showRenameDialog = false }) {
            showRenameDialog = false
            onRenameProfile(draftName)
        }
    }
    if (showDeleteDialog && selectedEntity != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = SoccerBotPalette.Surface,
            shape = RoundedCornerShape(2.dp),
            title = { Text(stringResource(R.string.tuning_delete_title), style = MaterialTheme.typography.titleMedium) },
            text = { Text(stringResource(R.string.tuning_delete_message, selectedEntity.name), style = MaterialTheme.typography.bodyMedium, color = SoccerBotPalette.TextSecondary) },
            dismissButton = { SharpOutlinedButton(stringResource(R.string.cancel), { showDeleteDialog = false }) },
            confirmButton = { SharpPrimaryButton(stringResource(R.string.delete), { showDeleteDialog = false; onDeleteProfile(selectedEntity) }, containerColor = SoccerBotPalette.StatusDanger, contentColor = SoccerBotPalette.TextPrimary) }
        )
    }
    if (showDriveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDriveConfirmDialog = false },
            containerColor = SoccerBotPalette.Surface,
            shape = RoundedCornerShape(2.dp),
            icon = { Icon(Icons.Outlined.WarningAmber, null, tint = SoccerBotPalette.StatusWarn) },
            title = { Text(stringResource(R.string.tuning_drive_confirm_title), style = MaterialTheme.typography.titleMedium) },
            text = { Text(stringResource(R.string.tuning_drive_confirm_body), style = MaterialTheme.typography.bodyMedium, color = SoccerBotPalette.TextSecondary) },
            dismissButton = { SharpOutlinedButton(stringResource(R.string.cancel), { showDriveConfirmDialog = false }, testTag = "drive_push_cancel") },
            confirmButton = { SharpPrimaryButton(stringResource(R.string.confirm), { showDriveConfirmDialog = false; onPushConfig() }, containerColor = SoccerBotPalette.StatusWarn, contentColor = SoccerBotPalette.Background, testTag = "drive_push_confirm") }
        )
    }
}

private fun countConfigDiffs(current: RobotConfig, synced: RobotConfig): Int {
    var count = 0
    if (current.basePwm != synced.basePwm) count++
    if (current.maxPwm != synced.maxPwm) count++
    if (current.turnPwm != synced.turnPwm) count++
    if (current.slewStep != synced.slewStep) count++
    if (current.deadzone != synced.deadzone) count++
    if (current.expoPct != synced.expoPct) count++
    if (current.kickMs != synced.kickMs) count++
    if (current.kickCdMs != synced.kickCdMs) count++
    if (current.brakeMode != synced.brakeMode) count++
    if (current.invLeft != synced.invLeft) count++
    if (current.invRight != synced.invRight) count++
    if (current.imuAssist != synced.imuAssist) count++
    return count
}

@Composable
private fun SectionLabel(text: String) {
    Column(modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) {
        Text(text = text, style = MaterialTheme.typography.titleSmall)
        HorizontalDivider(modifier = Modifier.padding(top = 4.dp), thickness = 1.dp, color = SoccerBotPalette.Border)
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    value: Int,
    syncedValue: Int?,
    min: Int,
    max: Int,
    step: Int,
    unit: String = "",
    hasError: Boolean = false,
    onValueChange: (Int) -> Unit
) {
    val isModified = syncedValue != null && value != syncedValue
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .let { if (isModified) it.background(SoccerBotPalette.StatusWarnDim.copy(alpha = 0.4f)) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isModified) {
            Box(modifier = Modifier.width(2.dp).height(34.dp).background(SoccerBotPalette.StatusWarn))
        }
        Column(modifier = Modifier.width(102.dp)) {
            Text(
                text = label,
                style = MonoNumberStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        hasError -> SoccerBotPalette.StatusDanger
                        isModified -> SoccerBotPalette.StatusWarn
                        else -> SoccerBotPalette.TextPrimary
                    }
                ),
                maxLines = 1
            )
            Text(
                text = if (isModified) "ESP: $syncedValue$unit" else "$min..$max /$step",
                style = MonoNumberStyle.copy(
                    fontSize = 9.sp,
                    color = if (isModified) SoccerBotPalette.StatusWarn else SoccerBotPalette.TextMuted
                )
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(SoccerBotPalette.Surface)
                .border(1.dp, SoccerBotPalette.Border)
                .clickable { onValueChange((value - step).coerceIn(min, max)) }
                .testTag("step_dec_$label"),
            contentAlignment = Alignment.Center
        ) {
            Text("-", style = MonoNumberStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw - min) / step).roundToInt() * step + min
                onValueChange(snapped.coerceIn(min, max))
            },
            valueRange = min.toFloat()..max.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = when {
                    hasError -> SoccerBotPalette.StatusDanger
                    isModified -> SoccerBotPalette.StatusWarn
                    else -> SoccerBotPalette.TextPrimary
                },
                activeTrackColor = when {
                    hasError -> SoccerBotPalette.StatusDanger
                    isModified -> SoccerBotPalette.StatusWarn
                    else -> SoccerBotPalette.StatusOk
                },
                inactiveTrackColor = SoccerBotPalette.BorderStrong
            ),
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(SoccerBotPalette.Surface)
                .border(1.dp, SoccerBotPalette.Border)
                .clickable { onValueChange((value + step).coerceIn(min, max)) }
                .testTag("step_inc_$label"),
            contentAlignment = Alignment.Center
        ) {
            Text("+", style = MonoNumberStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
        Text(
            text = "$value$unit",
            style = MonoNumberStyle.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    hasError -> SoccerBotPalette.StatusDanger
                    isModified -> SoccerBotPalette.StatusWarn
                    else -> SoccerBotPalette.TextPrimary
                }
            ),
            modifier = Modifier.width(52.dp)
        )
    }
    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border.copy(alpha = 0.6f))
}

@Composable
private fun BrakeSegment(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Surface)
            .border(1.dp, if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Border)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selected) SoccerBotPalette.Background else SoccerBotPalette.TextSecondary))
    }
}

@Composable
private fun CompactSwitch(
    label: String,
    checked: Boolean,
    synced: Boolean?,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val isModified = synced != null && checked != synced
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .let { if (isModified) it.background(SoccerBotPalette.StatusWarnDim.copy(alpha = 0.4f)) else it }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = label,
                style = MonoNumberStyle.copy(
                    fontSize = 11.sp,
                    color = when {
                        !enabled -> SoccerBotPalette.TextMuted
                        isModified -> SoccerBotPalette.StatusWarn
                        else -> SoccerBotPalette.TextPrimary
                    }
                )
            )
            if (isModified) {
                Text("ESP:$synced", style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.StatusWarn))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SoccerBotPalette.Background,
                checkedTrackColor = if (isModified) SoccerBotPalette.StatusWarn else SoccerBotPalette.StatusOk,
                uncheckedThumbColor = SoccerBotPalette.TextSecondary,
                uncheckedTrackColor = SoccerBotPalette.Surface,
                uncheckedBorderColor = SoccerBotPalette.BorderStrong
            ),
            modifier = Modifier.testTag("switch_$label")
        )
    }
    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border.copy(alpha = 0.5f))
}

@Composable
private fun ProfileNameDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SoccerBotPalette.Surface,
        shape = RoundedCornerShape(2.dp),
        title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                label = { Text(stringResource(R.string.tuning_profile_name)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SoccerBotPalette.TextPrimary,
                    unfocusedBorderColor = SoccerBotPalette.BorderStrong,
                    focusedTextColor = SoccerBotPalette.TextPrimary,
                    unfocusedTextColor = SoccerBotPalette.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
            )
        },
        dismissButton = { SharpOutlinedButton(stringResource(R.string.cancel), onDismiss) },
        confirmButton = { SharpPrimaryButton(stringResource(R.string.save), onConfirm, enabled = value.isNotBlank()) }
    )
}

@Composable
private fun AutoTuneAnalyzerView(
    result: AutoTuneResult,
    objective: TuneObjective,
    onSelectObjective: (TuneObjective) -> Unit,
    onRerun: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val delta = result.predictedScores.overall - result.currentScores.overall

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoccerBotPalette.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SoccerBotPalette.Surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("LOCAL ML AUTO-TUNE", style = MonoNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SoccerBotPalette.StatusOk))
                Text("${result.sourceLabel} · ${result.modelInfo}", style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted), maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SharpOutlinedButton("CLOSE", onDismiss, testTag = "autotune_close")
                SharpPrimaryButton(
                    text = "APPLY (${result.recommendations.size})",
                    onClick = onApply,
                    enabled = result.recommendations.isNotEmpty(),
                    containerColor = SoccerBotPalette.StatusOk,
                    contentColor = SoccerBotPalette.Background,
                    testTag = "autotune_apply"
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(SoccerBotPalette.Surface.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("GOAL:", style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
            TuneObjective.entries.forEach { obj ->
                val selected = obj == objective
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .background(if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Background)
                        .border(1.dp, if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Border)
                        .clickable { onSelectObjective(obj) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("autotune_obj_${obj.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(obj.label, style = MonoNumberStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (selected) SoccerBotPalette.Background else SoccerBotPalette.TextSecondary))
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            SharpOutlinedButton("RE-SCAN", onRerun, testTag = "autotune_rerun")
        }
        HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScoreTile("OVERALL", "${result.currentScores.overall} → ${result.predictedScores.overall}", if (delta >= 0) "+$delta" else "$delta", SoccerBotPalette.StatusOk, Modifier.weight(1.3f))
                    ScoreTile("SMOOTH", "${result.currentScores.smoothness}", "→ ${result.predictedScores.smoothness}", SoccerBotPalette.TextPrimary, Modifier.weight(1f))
                    ScoreTile("SYMM", "${result.currentScores.symmetry}", "→ ${result.predictedScores.symmetry}", SoccerBotPalette.TextPrimary, Modifier.weight(1f))
                    ScoreTile("LOOP", "${result.currentScores.loopHealth}", "→ ${result.predictedScores.loopHealth}", SoccerBotPalette.TextPrimary, Modifier.weight(1f))
                    ScoreTile("EFF", "${result.currentScores.efficiency}", "→ ${result.predictedScores.efficiency}", SoccerBotPalette.TextPrimary, Modifier.weight(1f))
                }
            }

            if (result.anomalies.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoccerBotPalette.StatusWarnDim)
                            .border(1.dp, SoccerBotPalette.StatusWarn.copy(alpha = 0.6f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("ANOMALIES DETECTED", style = MonoNumberStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = SoccerBotPalette.StatusWarn))
                        result.anomalies.forEach { msg ->
                            Text("· $msg", style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextPrimary))
                        }
                    }
                }
            }

            if (result.recommendations.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        Text("CURRENT CONFIG ALREADY OPTIMAL FOR ${objective.label}", style = MonoNumberStyle.copy(fontSize = 11.sp, color = SoccerBotPalette.StatusOk))
                    }
                }
            } else {
                item { SectionLabel("PARAMETER SUGGESTIONS") }
                items(result.recommendations, key = { it.field }) { rec ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(rec.field, style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                Text("${rec.currentValue} → ${rec.suggestedValue}", style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SoccerBotPalette.StatusOk))
                            }
                            Text(rec.reason, style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextSecondary))
                        }
                        Text("${rec.confidencePct}%", style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.StatusWarn, fontWeight = FontWeight.Bold))
                    }
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun ScoreTile(
    label: String,
    value: String,
    sub: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SoccerBotPalette.Surface)
            .border(1.dp, SoccerBotPalette.Border)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, style = MonoNumberStyle.copy(fontSize = 8.sp, color = SoccerBotPalette.TextMuted))
        Text(value, style = MonoNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent), maxLines = 1)
        Text(sub, style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextSecondary), maxLines = 1)
    }
}
