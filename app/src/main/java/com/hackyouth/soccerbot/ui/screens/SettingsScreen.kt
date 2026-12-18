package com.hackyouth.soccerbot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.hackyouth.soccerbot.model.AppLanguage
import com.hackyouth.soccerbot.model.ContractConstants
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.ui.components.LabeledMetricRow
import com.hackyouth.soccerbot.ui.components.SharpOutlinedButton
import com.hackyouth.soccerbot.ui.components.StatusBadge
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette

@Composable
fun SettingsScreen(
    linkStatus: LinkStatus,
    deviceName: String?,
    deviceAddress: String?,
    negotiatedMtu: Int,
    isMockMode: Boolean,
    selectedLanguage: AppLanguage,
    onToggleMockMode: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDisconnect: () -> Unit
) {
    val leftPane: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.settings_connection), style = MaterialTheme.typography.titleSmall)
                StatusBadge(
                    text = if (isMockMode) {
                        stringResource(R.string.status_mock)
                    } else {
                        when (linkStatus) {
                            LinkStatus.CONNECTED -> stringResource(R.string.status_connected)
                            LinkStatus.LINK_DEGRADED -> stringResource(R.string.status_degraded)
                            LinkStatus.CONNECTING -> stringResource(R.string.status_connecting)
                            LinkStatus.RECONNECTING -> stringResource(R.string.status_reconnecting)
                            LinkStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
                        }
                    },
                    color = when {
                        isMockMode -> SoccerBotPalette.StatusWarn
                        linkStatus == LinkStatus.CONNECTED -> SoccerBotPalette.StatusOk
                        linkStatus == LinkStatus.DISCONNECTED -> SoccerBotPalette.StatusDanger
                        else -> SoccerBotPalette.StatusWarn
                    },
                    backgroundColor = when {
                        isMockMode -> SoccerBotPalette.StatusWarnDim
                        linkStatus == LinkStatus.CONNECTED -> SoccerBotPalette.StatusOkDim
                        linkStatus == LinkStatus.DISCONNECTED -> SoccerBotPalette.StatusDangerDim
                        else -> SoccerBotPalette.StatusWarnDim
                    }
                )
            }
            HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
            LabeledMetricRow(stringResource(R.string.settings_device), deviceName ?: stringResource(R.string.na_value))
            LabeledMetricRow("ADDRESS", deviceAddress ?: stringResource(R.string.na_value))
            LabeledMetricRow(stringResource(R.string.mtu_label), "$negotiatedMtu B")
            Text(stringResource(R.string.settings_ble_disconnect_note), style = MaterialTheme.typography.bodySmall, color = SoccerBotPalette.TextMuted)
            SharpOutlinedButton(
                text = stringResource(R.string.settings_disconnect),
                onClick = onDisconnect,
                borderColor = SoccerBotPalette.StatusDanger,
                contentColor = SoccerBotPalette.StatusDanger,
                modifier = Modifier.fillMaxWidth(),
                testTag = "disconnect_button"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(stringResource(R.string.settings_mode), style = MaterialTheme.typography.titleSmall)
            HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_mock_title), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(stringResource(R.string.settings_mock_desc), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = isMockMode,
                    onCheckedChange = onToggleMockMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SoccerBotPalette.Background,
                        checkedTrackColor = SoccerBotPalette.StatusWarn,
                        uncheckedThumbColor = SoccerBotPalette.TextSecondary,
                        uncheckedTrackColor = SoccerBotPalette.Surface,
                        uncheckedBorderColor = SoccerBotPalette.BorderStrong
                    ),
                    modifier = Modifier.testTag("mock_mode_switch")
                )
            }
        }
    }

    val rightPane: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall)
            HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
            LanguageOptionRow(stringResource(R.string.settings_lang_system), selectedLanguage == AppLanguage.SYSTEM, { onSelectLanguage(AppLanguage.SYSTEM) }, "lang_system_option")
            LanguageOptionRow(stringResource(R.string.settings_lang_id), selectedLanguage == AppLanguage.INDONESIAN, { onSelectLanguage(AppLanguage.INDONESIAN) }, "lang_id_option")
            LanguageOptionRow(stringResource(R.string.settings_lang_en), selectedLanguage == AppLanguage.ENGLISH, { onSelectLanguage(AppLanguage.ENGLISH) }, "lang_en_option")
            Spacer(modifier = Modifier.height(6.dp))
            Text(stringResource(R.string.settings_contract), style = MaterialTheme.typography.titleSmall)
            HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
            LabeledMetricRow(stringResource(R.string.settings_contract_ver), ContractConstants.CONTRACT_VERSION)
            UuidRow(stringResource(R.string.settings_service_uuid), ContractConstants.SERVICE_UUID.toString())
            UuidRow(stringResource(R.string.settings_tx_uuid), ContractConstants.TELEMETRY_CHAR_UUID.toString())
            UuidRow(stringResource(R.string.settings_rx_uuid), ContractConstants.COMMAND_RX_CHAR_UUID.toString())
            UuidRow(stringResource(R.string.settings_ack_uuid), ContractConstants.CONFIG_ACK_CHAR_UUID.toString())
            UuidRow("PACKAGE ID", "com.hackyouth.soccerbot")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(SoccerBotPalette.Background)) {
        if (maxWidth >= 600.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                leftPane(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp))
                VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                rightPane(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                leftPane(Modifier.fillMaxWidth())
                HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                rightPane(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun LanguageOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(if (selected) SoccerBotPalette.SurfaceElevated else SoccerBotPalette.Surface)
            .border(1.dp, if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Border)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = SoccerBotPalette.TextPrimary,
                unselectedColor = SoccerBotPalette.TextMuted
            )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.TextSecondary
            )
        )
    }
}

@Composable
private fun UuidRow(label: String, uuid: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted))
        Text(uuid, style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextPrimary))
    }
}
