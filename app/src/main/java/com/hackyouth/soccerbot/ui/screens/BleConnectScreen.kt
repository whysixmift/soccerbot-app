package com.hackyouth.soccerbot.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.hackyouth.soccerbot.model.BleDeviceItem
import com.hackyouth.soccerbot.model.LinkStatus
import com.hackyouth.soccerbot.ui.components.SharpOutlinedButton
import com.hackyouth.soccerbot.ui.components.SharpPrimaryButton
import com.hackyouth.soccerbot.ui.components.StatusBadge
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette

@Composable
fun BleConnectScreen(
    scannedDevices: List<BleDeviceItem>,
    isScanning: Boolean,
    linkStatus: LinkStatus,
    reconnectAttempt: Int,
    nextRetryDelayMs: Long,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (BleDeviceItem) -> Unit,
    onLaunchDemo: () -> Unit
) {
    val context = LocalContext.current
    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun checkPermissions() = requiredPermissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    fun checkBluetoothEnabled(): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    var hasPermissions by remember { mutableStateOf(checkPermissions()) }
    var isBtEnabled by remember { mutableStateOf(checkBluetoothEnabled()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermissions = result.values.all { it }
        isBtEnabled = checkBluetoothEnabled()
        if (hasPermissions && isBtEnabled) onStartScan()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isBtEnabled = checkBluetoothEnabled()
        if (hasPermissions && isBtEnabled) onStartScan()
    }

    LaunchedEffect(hasPermissions, isBtEnabled) {
        if (hasPermissions && isBtEnabled) onStartScan()
    }

    DisposableEffect(Unit) {
        onDispose { onStopScan() }
    }

    val headerPane: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod
                .background(SoccerBotPalette.Surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(
                    text = when (linkStatus) {
                        LinkStatus.CONNECTING -> stringResource(R.string.status_connecting)
                        LinkStatus.RECONNECTING -> stringResource(R.string.status_reconnecting)
                        else -> stringResource(R.string.status_disconnected)
                    },
                    color = if (linkStatus == LinkStatus.DISCONNECTED) SoccerBotPalette.StatusDanger else SoccerBotPalette.StatusWarn,
                    backgroundColor = if (linkStatus == LinkStatus.DISCONNECTED) SoccerBotPalette.StatusDangerDim else SoccerBotPalette.StatusWarnDim
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 19.sp)
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextSecondary)
                )
                Text(
                    text = stringResource(R.string.connect_protocol_info),
                    style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted)
                )
                if (linkStatus == LinkStatus.RECONNECTING && reconnectAttempt > 0) {
                    Text(
                        text = stringResource(R.string.connect_backoff_msg, reconnectAttempt, nextRetryDelayMs),
                        style = MonoNumberStyle.copy(fontSize = 11.sp, color = SoccerBotPalette.StatusWarn)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.connect_demo_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoccerBotPalette.TextMuted
                )
                SharpPrimaryButton(
                    text = stringResource(R.string.connect_demo_launch),
                    onClick = onLaunchDemo,
                    containerColor = SoccerBotPalette.StatusWarn,
                    contentColor = SoccerBotPalette.Background,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "launch_demo_button"
                )
            }
        }
    }

    val scannerPane: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SoccerBotPalette.Background)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.connect_header),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.connect_filter_hint),
                        style = MonoNumberStyle.copy(fontSize = 9.sp, color = SoccerBotPalette.TextMuted)
                    )
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp,
                            color = SoccerBotPalette.StatusOk
                        )
                    }
                }
                if (hasPermissions && isBtEnabled) {
                    SharpOutlinedButton(
                        text = if (isScanning) stringResource(R.string.connect_stop_scan) else stringResource(R.string.connect_scan),
                        onClick = { if (isScanning) onStopScan() else onStartScan() },
                        testTag = "ble_scan_toggle_button"
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)

            when {
                !hasPermissions -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Icon(Icons.Outlined.Security, null, tint = SoccerBotPalette.StatusWarn, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.connect_permission_title), style = MaterialTheme.typography.titleSmall.copy(color = SoccerBotPalette.TextPrimary))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.connect_permission_body), style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(12.dp))
                    SharpPrimaryButton(
                        text = stringResource(R.string.connect_permission_grant),
                        onClick = { permissionLauncher.launch(requiredPermissions) },
                        testTag = "grant_ble_permission_button"
                    )
                }
                !isBtEnabled -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Icon(Icons.Outlined.BluetoothDisabled, null, tint = SoccerBotPalette.StatusDanger, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.connect_bt_off_title), style = MaterialTheme.typography.titleSmall.copy(color = SoccerBotPalette.TextPrimary))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.connect_bt_off_body), style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(12.dp))
                    SharpPrimaryButton(
                        text = stringResource(R.string.connect_bt_enable),
                        onClick = { enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                        testTag = "enable_bluetooth_button"
                    )
                }
                scannedDevices.isEmpty() -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Outlined.BluetoothSearching, null, tint = SoccerBotPalette.TextMuted, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.connect_empty_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.connect_empty_body), style = MaterialTheme.typography.bodySmall, color = SoccerBotPalette.TextMuted)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(scannedDevices, key = { it.address }) { device ->
                        val rssiColor = when {
                            device.rssi >= -65 -> SoccerBotPalette.StatusOk
                            device.rssi >= -80 -> SoccerBotPalette.StatusWarn
                            else -> SoccerBotPalette.StatusDanger
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Outlined.Bluetooth, device.name, tint = SoccerBotPalette.TextSecondary, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(device.name, style = MonoNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold))
                                    Text(device.address, style = MonoNumberStyle.copy(fontSize = 10.sp, color = SoccerBotPalette.TextMuted))
                                }
                            }
                            Text(
                                text = "${device.rssi} dBm",
                                style = MonoNumberStyle.copy(fontSize = 11.sp, color = rssiColor, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(end = 16.dp)
                            )
                            SharpPrimaryButton(
                                text = stringResource(R.string.connect_action),
                                onClick = { onConnectDevice(device) },
                                testTag = "connect_device_${device.name}"
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SoccerBotPalette.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (maxWidth >= 600.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                headerPane(Modifier.width(276.dp).fillMaxHeight())
                VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                scannerPane(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                headerPane(Modifier.fillMaxWidth())
                HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                scannerPane(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}
