package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hackyouth.soccerbot.model.AppLanguage
import com.hackyouth.soccerbot.model.ConsoleTab
import com.hackyouth.soccerbot.ui.FeedbackBanner
import com.hackyouth.soccerbot.ui.MainViewModel
import com.hackyouth.soccerbot.ui.components.StickyEstopBar
import com.hackyouth.soccerbot.ui.screens.BlackboxScreen
import com.hackyouth.soccerbot.ui.screens.BleConnectScreen
import com.hackyouth.soccerbot.ui.screens.SettingsScreen
import com.hackyouth.soccerbot.ui.screens.TelemetryScreen
import com.hackyouth.soccerbot.ui.screens.TuningScreen
import com.hackyouth.soccerbot.ui.theme.MonoNumberStyle
import com.hackyouth.soccerbot.ui.theme.SoccerBotPalette
import com.hackyouth.soccerbot.ui.theme.SoccerBotTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SoccerBotTheme {
                SoccerBotApp()
            }
        }
    }
}

@Composable
private fun SoccerBotApp(viewModel: MainViewModel = viewModel()) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, language) {
        baseContext.withAppLanguage(language)
    }
    val localizedConfig = remember(localizedContext) {
        localizedContext.resources.configuration
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig
    ) {
        SoccerBotConsoleContent(viewModel = viewModel)
    }
}

private fun Context.withAppLanguage(language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) return this
    val locale = Locale(language.code)
    Locale.setDefault(locale)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}

@Composable
private fun SoccerBotConsoleContent(viewModel: MainViewModel) {
    val enteredConsole by viewModel.enteredConsole.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val linkStatus by viewModel.effectiveLinkStatus.collectAsStateWithLifecycle()
    val isMockMode by viewModel.isMockMode.collectAsStateWithLifecycle()
    val mockScenario by viewModel.mockScenario.collectAsStateWithLifecycle()
    val scannedDevices by viewModel.scannedDevices.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val reconnectAttempt by viewModel.reconnectAttempt.collectAsStateWithLifecycle()
    val nextRetryDelayMs by viewModel.nextRetryDelayMs.collectAsStateWithLifecycle()
    val latestTelemetry by viewModel.latestTelemetry.collectAsStateWithLifecycle()
    val telemetryHistory by viewModel.telemetryHistory.collectAsStateWithLifecycle()
    val isTelemetryPaused by viewModel.isTelemetryPaused.collectAsStateWithLifecycle()
    val pausedSnapshot by viewModel.pausedTelemetrySnapshot.collectAsStateWithLifecycle()
    val pausedLatest by viewModel.pausedLatestFrame.collectAsStateWithLifecycle()
    val rttMs by viewModel.rttMs.collectAsStateWithLifecycle()
    val packetLossPct by viewModel.packetLossPct.collectAsStateWithLifecycle()
    val deviceName by viewModel.connectedDeviceName.collectAsStateWithLifecycle()
    val deviceAddress by viewModel.connectedDeviceAddress.collectAsStateWithLifecycle()
    val negotiatedMtu by viewModel.negotiatedMtu.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()

    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val selectedProfileId by viewModel.selectedProfileId.collectAsStateWithLifecycle()
    val selectedProfileName by viewModel.selectedProfileName.collectAsStateWithLifecycle()
    val editingConfig by viewModel.editingConfig.collectAsStateWithLifecycle()
    val lastSyncedEspConfig by viewModel.lastSyncedEspConfig.collectAsStateWithLifecycle()
    val activeEspCrc by viewModel.activeEspCrc.collectAsStateWithLifecycle()
    val activeEspVersion by viewModel.activeEspVersion.collectAsStateWithLifecycle()

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val recordingDurationMs by viewModel.recordingDurationMs.collectAsStateWithLifecycle()
    val recordedFrames by viewModel.recordedFrames.collectAsStateWithLifecycle()
    val replaySession by viewModel.replaySession.collectAsStateWithLifecycle()
    val replayFrames by viewModel.replayFrames.collectAsStateWithLifecycle()
    val autoTuneObjective by viewModel.autoTuneObjective.collectAsStateWithLifecycle()
    val autoTuneResult by viewModel.autoTuneResult.collectAsStateWithLifecycle()
    val pendingSafExport by viewModel.pendingSafExport.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri -> viewModel.completeSafExport(uri) }

    LaunchedEffect(pendingSafExport) {
        pendingSafExport?.let { safLauncher.launch(it.fileName) }
    }

    LaunchedEffect(viewModel, context) {
        viewModel.feedback.collect { event ->
            val msg = when (event) {
                is FeedbackBanner.ConfigLoaded -> context.getString(R.string.ack_config_loaded, event.crc)
                is FeedbackBanner.ProfileSaved -> context.getString(R.string.ack_profile_saved, event.crc)
                FeedbackBanner.KickOk -> context.getString(R.string.ack_kick_ok)
                FeedbackBanner.EstopSent -> context.getString(R.string.ack_estop_sent)
                FeedbackBanner.ResetEstopOk -> context.getString(R.string.ack_reset_estop_ok)
                is FeedbackBanner.CommandError -> {
                    if (event.field != null) context.getString(R.string.ack_error_field, event.err, event.field)
                    else context.getString(R.string.ack_error_generic, event.cmd, event.err)
                }
                is FeedbackBanner.LocalProfileSaved -> context.getString(R.string.profile_created, event.name)
                FeedbackBanner.LocalProfileDeleted -> context.getString(R.string.profile_deleted)
                FeedbackBanner.ExportSaved -> context.getString(R.string.blackbox_saved_ok)
                is FeedbackBanner.ExportFailed -> context.getString(R.string.blackbox_export_error, event.message)
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (!enteredConsole) {
        BleConnectScreen(
            scannedDevices = scannedDevices,
            isScanning = isScanning,
            linkStatus = linkStatus,
            reconnectAttempt = reconnectAttempt,
            nextRetryDelayMs = nextRetryDelayMs,
            onStartScan = viewModel::startBleScan,
            onStopScan = viewModel::stopBleScan,
            onConnectDevice = viewModel::connectToBleDevice,
            onLaunchDemo = viewModel::launchDemoMode
        )
        return
    }

    BackHandler(enabled = replaySession != null) {
        viewModel.closeSessionReplay()
    }
    BackHandler(enabled = replaySession == null && selectedTab != ConsoleTab.TELEMETRY) {
        viewModel.selectTab(ConsoleTab.TELEMETRY)
    }

    val interlockState = remember(latestTelemetry) { viewModel.computeKickerInterlock() }
    val isMotorMoving = latestTelemetry?.mot?.isMoving == true
    val isRobotDriving = viewModel.isRobotDriving()

    val displayedTelemetry = if (isTelemetryPaused) pausedLatest else latestTelemetry
    val displayedHistory = if (isTelemetryPaused) pausedSnapshot else telemetryHistory

    val screenContent: @Composable (Modifier) -> Unit = { mod ->
        Box(modifier = mod) {
            when (selectedTab) {
                ConsoleTab.TELEMETRY -> TelemetryScreen(
                    latestTelemetry = displayedTelemetry,
                    telemetryHistory = displayedHistory,
                    isPaused = isTelemetryPaused,
                    isMockMode = isMockMode,
                    mockScenario = mockScenario,
                    interlockState = interlockState,
                    onTogglePause = viewModel::toggleTelemetryPause,
                    onUpdateScenario = viewModel::updateMockScenario,
                    onTriggerKick = viewModel::sendTestKick
                )
                ConsoleTab.TUNING -> TuningScreen(
                    profiles = profiles,
                    selectedProfileId = selectedProfileId,
                    selectedProfileName = selectedProfileName,
                    editingConfig = editingConfig,
                    lastSyncedConfig = lastSyncedEspConfig,
                    activeEspCrc = activeEspCrc,
                    activeEspVersion = activeEspVersion,
                    isMotorMoving = isMotorMoving,
                    isRobotDriving = isRobotDriving,
                    autoTuneObjective = autoTuneObjective,
                    autoTuneResult = autoTuneResult,
                    onSelectAutoTuneObjective = viewModel::setAutoTuneObjective,
                    onRunAutoTune = { viewModel.runAutoTuneFromLive() },
                    onApplyAutoTune = viewModel::applyAutoTuneResult,
                    onDismissAutoTune = viewModel::dismissAutoTuneResult,
                    onSelectProfile = viewModel::selectProfile,
                    onUpdateConfig = viewModel::updateEditingConfig,
                    onRevertToSynced = viewModel::revertToSyncedConfig,
                    onSaveLocalProfile = viewModel::saveCurrentProfileChanges,
                    onCreateProfile = viewModel::createNewProfile,
                    onRenameProfile = viewModel::renameSelectedProfile,
                    onDeleteProfile = viewModel::deleteProfile,
                    onPullConfig = viewModel::pullConfigFromEsp32,
                    onPushConfig = { viewModel.pushEditingConfigToEsp32() }
                )
                ConsoleTab.BLACKBOX -> BlackboxScreen(
                    sessions = sessions,
                    isRecording = isRecording,
                    recordingDurationMs = recordingDurationMs,
                    recordedFrames = recordedFrames,
                    replaySession = replaySession,
                    replayFrames = replayFrames,
                    onStartRecording = viewModel::startRecording,
                    onStopRecording = viewModel::stopRecording,
                    onDeleteSession = viewModel::deleteSession,
                    onOpenReplay = viewModel::openSessionReplay,
                    onAutoTuneSession = { session ->
                        viewModel.runAutoTuneFromSession(session)
                        viewModel.selectTab(ConsoleTab.TUNING)
                    },
                    onCloseReplay = viewModel::closeSessionReplay,
                    onShareCsv = viewModel::shareSessionCsv,
                    onShareJson = viewModel::shareSessionJson,
                    onSaveCsv = viewModel::prepareSafExportCsv,
                    onSaveJson = viewModel::prepareSafExportJson
                )
                ConsoleTab.SETTINGS -> SettingsScreen(
                    linkStatus = linkStatus,
                    deviceName = deviceName,
                    deviceAddress = deviceAddress,
                    negotiatedMtu = negotiatedMtu,
                    isMockMode = isMockMode,
                    selectedLanguage = language,
                    onToggleMockMode = viewModel::setMockModeEnabled,
                    onSelectLanguage = viewModel::setLanguage,
                    onDisconnect = viewModel::disconnectCurrent
                )
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(SoccerBotPalette.Background),
        containerColor = SoccerBotPalette.Background,
        contentWindowInsets = WindowInsets.navigationBars,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(2.dp),
                    containerColor = SoccerBotPalette.SurfaceElevated,
                    contentColor = SoccerBotPalette.TextPrimary
                )
            }
        },
        topBar = {
            StickyEstopBar(
                linkStatus = linkStatus,
                isMockMode = isMockMode,
                latestTelemetry = latestTelemetry,
                rttMs = rttMs,
                packetLossPct = packetLossPct,
                onEstopClick = viewModel::sendEstop,
                onResetEstopConfirmed = viewModel::sendResetEstop
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (maxWidth >= 600.dp) {
                Row(modifier = Modifier.fillMaxSize()) {
                    SideNavRail(selectedTab = selectedTab, onSelectTab = viewModel::selectTab)
                    VerticalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    screenContent(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    screenContent(Modifier.fillMaxWidth().weight(1f))
                    HorizontalDivider(thickness = 1.dp, color = SoccerBotPalette.Border)
                    CompactBottomNavStrip(selectedTab = selectedTab, onSelectTab = viewModel::selectTab)
                }
            }
        }
    }
}

private val NavItems = listOf(
    Triple(ConsoleTab.TELEMETRY, R.string.tab_telemetry, Pair(Icons.Rounded.ShowChart, Icons.Outlined.ShowChart)),
    Triple(ConsoleTab.TUNING, R.string.tab_tuning, Pair(Icons.Rounded.Tune, Icons.Outlined.Tune)),
    Triple(ConsoleTab.BLACKBOX, R.string.tab_blackbox, Pair(Icons.Rounded.FiberManualRecord, Icons.Outlined.FiberManualRecord)),
    Triple(ConsoleTab.SETTINGS, R.string.tab_settings, Pair(Icons.Rounded.Settings, Icons.Outlined.Settings))
)

private fun shortNavLabel(tab: ConsoleTab): String = when (tab) {
    ConsoleTab.TELEMETRY -> "LIVE"
    ConsoleTab.TUNING -> "TUNE"
    ConsoleTab.BLACKBOX -> "LOG"
    ConsoleTab.SETTINGS -> "CFG"
}

@Composable
private fun SideNavRail(selectedTab: ConsoleTab, onSelectTab: (ConsoleTab) -> Unit) {
    Column(
        modifier = Modifier.width(64.dp).fillMaxHeight().background(SoccerBotPalette.Surface),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        NavItems.forEach { (tab, labelRes, icons) ->
            val selected = selectedTab == tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(if (selected) SoccerBotPalette.SurfaceElevated else SoccerBotPalette.Surface)
                    .clickable { onSelectTab(tab) }
                    .testTag("nav_${tab.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Surface))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(if (selected) icons.first else icons.second, stringResource(labelRes), tint = if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.TextMuted, modifier = Modifier.size(18.dp))
                    Text(shortNavLabel(tab), style = MonoNumberStyle.copy(fontSize = 8.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.TextMuted), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CompactBottomNavStrip(selectedTab: ConsoleTab, onSelectTab: (ConsoleTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(52.dp).background(SoccerBotPalette.Surface)
    ) {
        NavItems.forEach { (tab, labelRes, icons) ->
            val selected = selectedTab == tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (selected) SoccerBotPalette.SurfaceElevated else SoccerBotPalette.Surface)
                    .clickable { onSelectTab(tab) }
                    .testTag("nav_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.Surface))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(if (selected) icons.first else icons.second, stringResource(labelRes), tint = if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.TextMuted, modifier = Modifier.size(18.dp))
                    Text(shortNavLabel(tab), style = MonoNumberStyle.copy(fontSize = 8.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) SoccerBotPalette.TextPrimary else SoccerBotPalette.TextMuted), maxLines = 1)
                }
            }
        }
    }
}
