package com.med.sleepmanager.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.data.AppPreferences
import com.med.sleepmanager.data.BatterySleepStore
import com.med.sleepmanager.data.DiagnosticsStateStore
import com.med.sleepmanager.data.SleepCycleStore
import com.med.sleepmanager.device.BackgroundCleaning
import com.med.sleepmanager.integration.HelperController
import com.med.sleepmanager.integration.SyncthingController
import com.med.sleepmanager.integration.connector.SyncthingConnector
import com.med.sleepmanager.rules.DeviceCheckId
import com.med.sleepmanager.rules.DeviceCheckRules
import com.med.sleepmanager.rules.FullScreenRules
import com.med.sleepmanager.rules.SleepReportRules
import com.med.sleepmanager.sync.ManagedSyncProviders
import com.med.sleepmanager.sync.SyncMaintenanceScheduler
import com.med.sleepmanager.ui.AppSection
import com.med.sleepmanager.ui.components.BottomNavigation
import com.med.sleepmanager.ui.components.ClamshellOptionsCard
import com.med.sleepmanager.ui.components.ControllerHints
import com.med.sleepmanager.ui.components.QuietButton
import com.med.sleepmanager.ui.components.SideNavigation
import com.med.sleepmanager.ui.components.SyncthingTargetDialog
import com.med.sleepmanager.ui.controller.LocalController
import com.med.sleepmanager.ui.controller.controllerScroll
import com.med.sleepmanager.ui.controller.focusRing
import com.med.sleepmanager.ui.feedbackChange
import com.med.sleepmanager.ui.state.HomeEnvironment
import com.med.sleepmanager.ui.state.SleepManagerUiState
import com.med.sleepmanager.ui.titleRes
import com.med.sleepmanager.update.UpdateCheckScheduler
import com.med.sleepmanager.update.UpdateChecker
import kotlinx.coroutines.android.awaitFrame

/** Pages opened from another page; B or Back returns to it. */
internal enum class SubPage { DEVICE_CHECK, CLOSE_APPS }

private val isExpectedThorClamshell: Boolean by lazy {
    Build.MODEL.contains("thor", ignoreCase = true) ||
        (
            Build.MANUFACTURER.contains("ayn", ignoreCase = true) &&
                Build.DEVICE.contains("thor", ignoreCase = true)
            )
}

@Composable
internal fun SleepManagerScreen(
    uiState: SleepManagerUiState,
    context: Context,
    openUpdatesOnLaunch: Boolean,
    useSystemColors: Boolean,
    onRefreshRequested: () -> Unit,
    onServiceRefreshRequested: () -> Unit,
    onManagerEnabledChange: (Boolean) -> Unit,
    onManageWifiChange: (Boolean) -> Unit,
    onManageBluetoothChange: (Boolean) -> Unit,
    onManageBatterySaverChange: (Boolean) -> Unit,
    onPauseGameChange: (Boolean) -> Unit,
    onRestoreFullScreenChange: (Boolean) -> Unit,
    onChargingSeparationWithLidChange: (Boolean) -> Unit,
    onManageSyncthingChange: (Boolean) -> Unit,
    onManageTailscaleChange: (Boolean) -> Unit,
    onManageJamesDspChange: (Boolean) -> Unit,
    onManageKeyMapperChange: (Boolean) -> Unit,
    onManageBasicSyncChange: (Boolean) -> Unit,
    onManageRaOfflineProxyChange: (Boolean) -> Unit,
    onPeriodicSyncWhileSleepingChange: (Boolean) -> Unit,
    onSyncThenStopOnSleepWakeChange: (Boolean) -> Unit,
    onSleepGraceChange: (Long) -> Unit,
    onCustomDelayEnabledChange: (Boolean) -> Unit,
    onCustomDelayChange: (Long) -> Unit,
    onBatteryConditionEnabledChange: (Boolean) -> Unit,
    onBatteryBelowPercentChange: (Int) -> Unit,
    onNotChargingOnlyChange: (Boolean) -> Unit,
    onBatterySaverModeChange: (String) -> Unit,
    onScheduleEnabledChange: (Boolean) -> Unit,
    onScheduleStartMinutesChange: (Int) -> Unit,
    onScheduleEndMinutesChange: (Int) -> Unit,
    onAutomaticUpdateChecksChange: (Boolean) -> Unit,
    onSetupFinished: () -> Unit,
    onClosedLidProtectionChangeRequested: (Boolean) -> Unit,
    onDockDisconnectSleepsChange: (Boolean) -> Unit,
    onClosedLidPowerSleepsChange: (Boolean) -> Unit,
    onCopyDiagnosticsRequested: () -> Unit,
    onOpenExternalUrlRequested: (String) -> Unit,
    onOpenAppInfoRequested: () -> Unit,
    onOpenBatteryOptimizationRequested: () -> Unit,
    onOpenSystemSettingsRequested: () -> Unit,
    onHideFromRecentsChange: (Boolean) -> Unit,
    onOpenHelperBatteryOptimizationRequested: () -> Unit,
    onOpenHelperWifiControlSettingsRequested: () -> Unit,
    onOpenRaOfflineProxySettingsRequested: () -> Unit,
    onRequestRaOfflineProxyControlPermissionRequested: () -> Unit,
    onOpenUnusedAppRestrictionsRequested: () -> Unit,
    onRequestUpdateNotificationPermissionRequested: () -> Unit,
    onInstallVerifiedUpdateRequested: (String) -> Unit,
    onCanScheduleExactAlarmsRequested: () -> Boolean,
    onRequestExactAlarmAccessRequested: () -> Unit,
    onRestoreSyncthingRequested: () -> Unit,
    onRestoreJamesDspRequested: () -> Unit,
    onRestoreBasicSyncRequested: () -> Unit,
    onUseSystemColorsChanged: (Boolean) -> Unit
) {
    val controller = LocalController.current
    var showTargetDialog by remember { mutableStateOf(false) }
    var currentSection by rememberSaveable {
        mutableStateOf(if (openUpdatesOnLaunch) AppSection.ABOUT else AppSection.HOME)
    }
    var subPage by rememberSaveable { mutableStateOf<SubPage?>(null) }
    var openCategory by rememberSaveable { mutableStateOf<SleepCategory?>(null) }
    var aboutScrollTarget by remember {
        mutableStateOf(if (openUpdatesOnLaunch) AboutScrollTarget.UPDATES else null)
    }
    var aboutScrollRequestId by remember { mutableIntStateOf(if (openUpdatesOnLaunch) 1 else 0) }
    // Options that are only read here and by the service.
    var localRevision by remember { mutableIntStateOf(0) }

    val scrollStates = AppSection.entries.associateWith { rememberScrollState() }
    val categoryScroll = rememberScrollState()
    val subPageScroll = rememberScrollState()
    val currentScrollState = scrollStates.getValue(currentSection)

    // While a finger or fling is moving the page, keep showing the values
    // from when the gesture started; the 3-second live poll is applied as
    // soon as scrolling settles, so no card recomposes mid-swipe.
    val liveState = rememberHeldWhile(
        value = uiState,
        hold = currentScrollState.isScrollInProgress
    )

    // Normally provided by the live-refresh worker. The synchronous read
    // only covers the very first frame, before that worker has answered.
    val environment = liveState.homeEnvironment
        ?: remember { HomeEnvironment.read(context) }
    val batteryDashboard = liveState.liveBatteryDashboard
        ?: remember { BatterySleepStore.dashboard(context) }
    val batteryStats = liveState.liveBatteryStats
        ?: remember { BatterySleepStore.stats(context) }

    val managerEnabled = liveState.managerEnabled
    val capabilities = liveState.currentDeviceControlCapabilities
    val batterySaverSupported = capabilities?.batterySaverControl == true
    val chargingSeparationSupported =
        environment.closedLidProtectionSupported && capabilities?.chargingSeparationControl == true
    val statusBarFixSupported =
        environment.directRadioAvailable && FullScreenRules.isAffectedModel(Build.MODEL)
    val checkItems =
        deviceCheckItems(
            environment = environment,
            reliability = liveState.currentBackgroundReliability,
            usesExactAlarms = liveState.customDelayEnabled || liveState.periodicSyncWhileSleeping,
            lidExpected = isExpectedThorClamshell
        )

    fun showSection(section: AppSection) {
        subPage = null
        openCategory = null
        currentSection = section
    }

    fun openAbout(target: AboutScrollTarget) {
        showSection(AppSection.ABOUT)
        aboutScrollTarget = target
        aboutScrollRequestId++
    }

    fun changeBatterySaver(enabled: Boolean) {
        onManageBatterySaverChange(enabled)
        if (enabled) onBatterySaverModeChange(AppPreferences.BATTERY_SAVER_IGNORE)
        onServiceRefreshRequested()
    }

    fun applyRecommended() {
        onManageWifiChange(true)
        onManageBluetoothChange(true)
        if (batterySaverSupported) changeBatterySaver(true)
        if (environment.directRadioAvailable) onPauseGameChange(true)
        if (statusBarFixSupported) onRestoreFullScreenChange(true)
    }

    fun fix(id: DeviceCheckId) {
        when (id) {
            DeviceCheckId.BATTERY -> onOpenBatteryOptimizationRequested()
            DeviceCheckId.NOTIFICATIONS -> onRequestUpdateNotificationPermissionRequested()
            DeviceCheckId.EXACT_ALARMS -> onRequestExactAlarmAccessRequested()
            DeviceCheckId.UNUSED_APP_RESTRICTIONS -> onOpenUnusedAppRestrictionsRequested()
            DeviceCheckId.HELPER -> openAbout(AboutScrollTarget.HELPER)
            DeviceCheckId.HELPER_BACKGROUND -> onOpenHelperBatteryOptimizationRequested()
            DeviceCheckId.HELPER_WIFI -> onOpenHelperWifiControlSettingsRequested()
            DeviceCheckId.CLEANER -> {
                val done = BackgroundCleaning.protectSelf(context)
                Toast.makeText(
                    context,
                    if (done) R.string.check_cleaner_done else R.string.check_cleaner_failed,
                    Toast.LENGTH_LONG
                ).show()
                onRefreshRequested()
            }
            DeviceCheckId.DURASPEED, DeviceCheckId.LID_SENSOR -> onOpenSystemSettingsRequested()
            DeviceCheckId.SYSTEM_ACCESS -> Unit
        }
    }

    if (showTargetDialog) {
        SyncthingTargetDialog(
            targets = environment.syncthingTargets,
            selected = environment.selectedSyncthingTarget?.packageName,
            onDismiss = { showTargetDialog = false },
            onSelect = { target ->
                val previous = SyncthingController.selectedTarget(context)?.packageName

                if (
                    managerEnabled &&
                    liveState.manageSyncthingEnabled &&
                    previous != null &&
                    previous != target.packageName
                ) {
                    val change = SleepCycleStore.connectorChange(context, SyncthingConnector.id)
                    if (SyncthingConnector.restoreTargetPackage(change?.restoreToken) == previous) {
                        onRestoreSyncthingRequested()
                        SleepCycleStore.completeIfRestored(context)
                    }
                }

                SyncthingController.select(context, target.packageName)
                showTargetDialog = false
                onRefreshRequested()
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (!environment.setupComplete) {
            SetupScreen(
                options = recommendedOptions(environment, batterySaverSupported, statusBarFixSupported),
                onUseRecommended = {
                    applyRecommended()
                    onManagerEnabledChange(true)
                    subPage = SubPage.DEVICE_CHECK
                    onSetupFinished()
                },
                onChooseMyself = {
                    onManagerEnabledChange(true)
                    currentSection = AppSection.SLEEP
                    onSetupFinished()
                }
            )
            return@Box
        }

        BackHandler(enabled = subPage != null || openCategory != null || currentSection != AppSection.HOME) {
            when {
                subPage != null -> subPage = null
                openCategory != null -> openCategory = null
                else -> currentSection = AppSection.HOME
            }
        }

        DisposableEffect(controller) {
            controller.onPageShift = { shift ->
                val sections = AppSection.entries
                showSection(
                    sections[Math.floorMod(sections.indexOf(currentSection) + shift, sections.size)]
                )
            }
            onDispose { controller.onPageShift = null }
        }

        val pageFocus = remember { FocusRequester() }
        val inputMode = LocalInputModeManager.current
        LaunchedEffect(currentSection, subPage, openCategory, controller.active) {
            if (!controller.active) return@LaunchedEffect
            awaitFrame()
            inputMode.requestInputMode(InputMode.Keyboard)
            runCatching { pageFocus.requestFocus() }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sideMenu = maxWidth >= 600.dp
            val pageWidth = if (sideMenu) maxWidth - 84.dp else maxWidth
            val screenHeight = maxHeight

            val page: @Composable (Modifier) -> Unit = { modifier ->
                Column(
                    modifier = modifier
                        .padding(horizontal = if (sideMenu) 20.dp else 14.dp)
                        .focusRequester(pageFocus)
                        .focusGroup()
                ) {
                    val lastSession = batteryStats.lastSession
                    val blocker =
                        remember(lastSession, localRevision, liveState.pauseGameEnabled) {
                            blockerOf(context, lastSession, liveState.pauseGameEnabled, environment)
                        }
                    when (subPage) {
                        SubPage.DEVICE_CHECK -> {
                            PageHeader(deviceCheckTitle(checkItems)) {
                                QuietButton(
                                    stringResource(R.string.done),
                                    onClick = { subPage = null },
                                    modifier = Modifier.testTag("device_check_done")
                                )
                            }
                            ScrollPage(subPageScroll) {
                                DeviceCheckPage(
                                    items = checkItems,
                                    sideBySide = pageWidth >= 680.dp,
                                    onFix = ::fix
                                )
                            }
                        }

                        SubPage.CLOSE_APPS -> {
                            PageHeader(stringResource(R.string.close_apps)) {
                                QuietButton(
                                    stringResource(R.string.done),
                                    onClick = {
                                        localRevision++
                                        subPage = null
                                    }
                                )
                            }
                            CloseAppsPage(context, Modifier.weight(1f).fillMaxWidth())
                        }

                        null -> when (currentSection) {
                            AppSection.HOME -> {
                                PageHeader(homeTitle(liveState, blocker)) {
                                    MasterSwitch(managerEnabled, pageWidth >= 560.dp) {
                                        onManagerEnabledChange(it)
                                        onRefreshRequested()
                                    }
                                }
                                ScrollPage(currentScrollState) { height ->
                                    HomePage(
                                        uiState = liveState,
                                        environment = environment,
                                        lastSession = lastSession,
                                        blocker = blocker,
                                        batterySaverSupported = batterySaverSupported,
                                        problems = DeviceCheckRules.problems(checkItems),
                                        layout =
                                            when {
                                                pageWidth >= 640.dp -> HomeLayout.WIDE
                                                screenHeight >= 700.dp -> HomeLayout.TALL
                                                else -> HomeLayout.SHORT
                                            },
                                        availableHeight = height,
                                        onWirelessChange = {
                                            onManageWifiChange(it)
                                            onManageBluetoothChange(it)
                                        },
                                        onBatterySaverChange = ::changeBatterySaver,
                                        onPauseGameChange = onPauseGameChange,
                                        onOpenSleepOptions = { showSection(AppSection.SLEEP) },
                                        onOpenStats = { showSection(AppSection.STATS) },
                                        onOpenDeviceCheck = { subPage = SubPage.DEVICE_CHECK },
                                        onOpenUpdates = { openAbout(AboutScrollTarget.UPDATES) },
                                        onOpenReleaseNotes = onOpenExternalUrlRequested,
                                        onForgetPendingRestore = {
                                            HelperController.forgetPendingState(context)
                                            SleepCycleStore.clear(context)
                                            DiagnosticsStateStore.recordEvent(
                                                context,
                                                "Recovery → pending restore forgotten"
                                            )
                                            onRefreshRequested()
                                        },
                                        onCloseBlocker = {
                                            blocker?.let {
                                                if (it.pausingMayHelp) {
                                                    onPauseGameChange(true)
                                                } else {
                                                    AppPreferences.setCloseAppDuringSleep(
                                                        context,
                                                        it.packageName,
                                                        true
                                                    )
                                                }
                                            }
                                            localRevision++
                                        },
                                        onKeepBlocker = {
                                            blocker?.let {
                                                AppPreferences.allowAppToBlockSleep(context, it.packageName)
                                            }
                                            localRevision++
                                        }
                                    )
                                }
                            }

                            AppSection.SLEEP -> {
                                val categories =
                                    SleepCategory.available(environment, isExpectedThorClamshell)
                                val content: @Composable (SleepCategory) -> Unit = { category ->
                                    // Reading the revision redraws options kept only in preferences.
                                    key(localRevision) {
                                    when (category) {
                                        SleepCategory.WIRELESS -> WirelessOptions(
                                            wifiReady = environment.wifiControlReady,
                                            bluetoothReady = environment.bluetoothControlReady,
                                            manageWifi = liveState.manageWifiEnabled,
                                            manageBluetooth = liveState.manageBluetoothEnabled,
                                            batterySaverSupported = batterySaverSupported,
                                            manageBatterySaver = liveState.manageBatterySaverEnabled,
                                            onWifiChange = onManageWifiChange,
                                            onBluetoothChange = onManageBluetoothChange,
                                            onBatterySaverChange = ::changeBatterySaver,
                                            onOpenDeviceCheck = { subPage = SubPage.DEVICE_CHECK }
                                        )

                                        SleepCategory.RUNNING_GAME -> {
                                            val cleaning = environment.backgroundCleaning
                                            RunningGameOptions(
                                                pauseSound = liveState.pauseGameEnabled,
                                                statusBarFixSupported = statusBarFixSupported,
                                                statusBarFix = liveState.restoreFullScreenEnabled,
                                                warnWhenBlocked = AppPreferences.warnWhenSleepIsBlocked(context),
                                                cleanerActive =
                                                    cleaning?.enabled == true && !cleaning.closesOpenApp,
                                                protectFromCleaner =
                                                    AppPreferences.protectOpenAppFromCleaning(context),
                                                appsToClose = AppPreferences.closeAppsDuringSleep(context).size,
                                                onPauseSoundChange = onPauseGameChange,
                                                onStatusBarFixChange = onRestoreFullScreenChange,
                                                onWarnWhenBlockedChange = {
                                                    AppPreferences.setWarnWhenSleepIsBlocked(context, it)
                                                    localRevision++
                                                },
                                                onProtectFromCleanerChange = {
                                                    AppPreferences.setProtectOpenAppFromCleaning(context, it)
                                                    localRevision++
                                                },
                                                onChooseApps = { subPage = SubPage.CLOSE_APPS }
                                            )
                                        }

                                        SleepCategory.SAVE_SYNC, SleepCategory.INTEGRATIONS -> {
                                            val syncShown = SleepCategory.SAVE_SYNC in categories
                                            IntegrationsCard(
                                                kinds =
                                                    when {
                                                        category == SleepCategory.SAVE_SYNC ->
                                                            setOf(IntegrationKind.SAVE_SYNC)
                                                        syncShown -> setOf(IntegrationKind.OTHER)
                                                        else -> IntegrationKind.entries.toSet()
                                                    },
                                                environment = environment,
                                                managerEnabled = managerEnabled,
                                                manageSyncthing = liveState.manageSyncthingEnabled,
                                                manageTailscale = liveState.manageTailscaleEnabled,
                                                manageJamesDsp = liveState.manageJamesDspEnabled,
                                                manageKeyMapper = liveState.manageKeyMapperEnabled,
                                                manageBasicSync = liveState.manageBasicSyncEnabled,
                                                manageRaOfflineProxy = liveState.manageRaOfflineProxyEnabled,
                                                syncthingState = liveState.currentSyncthingState,
                                                tailscaleConnected = liveState.currentTailscaleConnected,
                                                basicSyncState = liveState.currentBasicSyncState,
                                                basicSyncReadinessProbeComplete =
                                                    liveState.basicSyncReadinessProbeComplete,
                                                raOfflineProxyStatus = liveState.currentRaOfflineProxyStatus,
                                                raOfflineProxyStatusProbeComplete =
                                                    liveState.raOfflineProxyStatusProbeComplete,
                                                context = context,
                                                onServiceRefreshRequested = onServiceRefreshRequested,
                                                onManageSyncthingChange = onManageSyncthingChange,
                                                onManageTailscaleChange = onManageTailscaleChange,
                                                onManageJamesDspChange = onManageJamesDspChange,
                                                onManageKeyMapperChange = onManageKeyMapperChange,
                                                onManageBasicSyncChange = onManageBasicSyncChange,
                                                onManageRaOfflineProxyChange = onManageRaOfflineProxyChange,
                                                onOpenRaOfflineProxySettingsRequested =
                                                    onOpenRaOfflineProxySettingsRequested,
                                                onRequestRaOfflineProxyControlPermissionRequested =
                                                    onRequestRaOfflineProxyControlPermissionRequested,
                                                onRestoreSyncthingRequested = onRestoreSyncthingRequested,
                                                onRestoreJamesDspRequested = onRestoreJamesDspRequested,
                                                onRestoreBasicSyncRequested = onRestoreBasicSyncRequested,
                                                onShowSyncthingTargetDialog = { showTargetDialog = true }
                                            )
                                            if (category == SleepCategory.SAVE_SYNC) {
                                                SaveSyncTiming(
                                                    available = ManagedSyncProviders.completionReady(context),
                                                    syncAroundSleep = liveState.syncThenStopOnSleepWake,
                                                    syncWhileSleeping = liveState.periodicSyncWhileSleeping,
                                                    onSyncAroundSleepChange = {
                                                        onSyncThenStopOnSleepWakeChange(it)
                                                        // Disabling this option must hand
                                                        // BasicSync back to its pre-feature state.
                                                        if (managerEnabled) onServiceRefreshRequested()
                                                    },
                                                    onSyncWhileSleepingChange = {
                                                        onPeriodicSyncWhileSleepingChange(it)
                                                        if (!it) SyncMaintenanceScheduler.cancel(context)
                                                    }
                                                )
                                            }
                                        }

                                        SleepCategory.LID ->
                                            if (environment.closedLidProtectionSupported) {
                                                ClamshellOptionsCard(
                                                    closedLidProtectionEnabled =
                                                        liveState.closedLidProtectionEnabled &&
                                                            environment.closedLidAdminActive,
                                                    chargingSeparationSupported = chargingSeparationSupported,
                                                    chargingSeparationEnabled =
                                                        liveState.chargingSeparationWithLidEnabled,
                                                    sleepOnExternalDisplayDisconnect =
                                                        liveState.dockDisconnectSleeps,
                                                    powerButtonSleepSupported =
                                                        environment.closedLidPowerSupported,
                                                    powerButtonSleepsWithLidClosed =
                                                        liveState.closedLidPowerSleeps,
                                                    onClosedLidProtectionChange = {
                                                        onClosedLidProtectionChangeRequested(it)
                                                        onRefreshRequested()
                                                    },
                                                    onChargingSeparationChange = {
                                                        onChargingSeparationWithLidChange(it)
                                                        onServiceRefreshRequested()
                                                    },
                                                    onSleepOnExternalDisplayDisconnectChange =
                                                        onDockDisconnectSleepsChange,
                                                    onPowerButtonSleepsWithLidClosedChange =
                                                        onClosedLidPowerSleepsChange
                                                )
                                            } else {
                                                InfoCard(
                                                    title = stringResource(R.string.clamshell_lid_sensor_unavailable),
                                                    text = stringResource(
                                                        R.string.clamshell_lid_sensor_unavailable_description
                                                    ),
                                                    actionLabel = stringResource(R.string.check_open_settings),
                                                    onAction = onOpenSystemSettingsRequested
                                                )
                                            }

                                        SleepCategory.CONDITIONS -> ConditionOptions(
                                            delayMs =
                                                if (liveState.customDelayEnabled) {
                                                    liveState.customDelayMs
                                                } else {
                                                    liveState.sleepGraceMs
                                                },
                                            batteryConditionEnabled = liveState.batteryConditionEnabled,
                                            batteryBelowPercent = liveState.batteryBelowPercent,
                                            notChargingOnly = liveState.notChargingOnly,
                                            batterySaverMode = liveState.batterySaverMode,
                                            scheduleEnabled = liveState.scheduleEnabled,
                                            scheduleStartMinutes = liveState.scheduleStartMinutes,
                                            scheduleEndMinutes = liveState.scheduleEndMinutes,
                                            onDelayChange = { delay ->
                                                if (delay < SleepDelays.FIRST_ALARM_DELAY_MS) {
                                                    onCustomDelayEnabledChange(false)
                                                    onSleepGraceChange(delay)
                                                } else {
                                                    onCustomDelayChange(delay)
                                                    if (onCanScheduleExactAlarmsRequested()) {
                                                        onCustomDelayEnabledChange(true)
                                                        onSleepGraceChange(0L)
                                                    } else {
                                                        onRequestExactAlarmAccessRequested()
                                                    }
                                                }
                                            },
                                            onBatteryConditionEnabledChange = onBatteryConditionEnabledChange,
                                            onBatteryBelowPercentChange = onBatteryBelowPercentChange,
                                            onNotChargingOnlyChange = onNotChargingOnlyChange,
                                            onBatterySaverModeChange = {
                                                onBatterySaverModeChange(it)
                                                if (it != AppPreferences.BATTERY_SAVER_IGNORE) {
                                                    onManageBatterySaverChange(false)
                                                }
                                            },
                                            onScheduleEnabledChange = onScheduleEnabledChange,
                                            onScheduleStartChange = onScheduleStartMinutesChange,
                                            onScheduleEndChange = onScheduleEndMinutesChange
                                        )
                                    }
                                    }
                                }

                                val opened = openCategory?.takeIf { it in categories }
                                val twoPanes = pageWidth >= 620.dp
                                PageHeader(
                                    if (!twoPanes && opened != null) {
                                        stringResource(opened.title)
                                    } else {
                                        stringResource(R.string.sleep_page_title)
                                    }
                                ) {
                                    if (twoPanes || opened == null) {
                                        QuietButton(
                                            stringResource(
                                                if (pageWidth >= 480.dp) {
                                                    R.string.setup_use_recommended
                                                } else {
                                                    R.string.setup_use_recommended_short
                                                }
                                            ),
                                            onClick = {
                                                applyRecommended()
                                                Toast.makeText(
                                                    context,
                                                    R.string.recommended_applied,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    } else {
                                        QuietButton(
                                            stringResource(R.string.back_to_list),
                                            onClick = { openCategory = null },
                                            modifier = Modifier.testTag("back_to_categories")
                                        )
                                    }
                                }
                                if (twoPanes) {
                                    val shown = opened ?: categories.first()
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Column(
                                            Modifier
                                                .width(232.dp)
                                                .controllerScroll(categoryScroll)
                                                .verticalScroll(categoryScroll)
                                                .padding(bottom = 12.dp)
                                        ) {
                                            SleepCategoryList(categories, shown) { openCategory = it }
                                        }
                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .testTag("main_list")
                                                .controllerScroll(currentScrollState)
                                                .verticalScroll(currentScrollState)
                                                .padding(bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            content(shown)
                                        }
                                    }
                                } else {
                                    ScrollPage(currentScrollState) {
                                        if (opened == null) {
                                            SleepCategoryList(categories, null) { openCategory = it }
                                        } else {
                                            content(opened)
                                        }
                                    }
                                }
                            }

                            AppSection.STATS -> {
                                PageHeader(stringResource(currentSection.titleRes))
                                ScrollPage(currentScrollState) {
                                    BatteryDashboardCard(dashboard = batteryDashboard, stats = batteryStats)
                                    BatteryStatsPage(stats = batteryStats)
                                }
                            }

                            AppSection.ACTIVITY_LOG -> {
                                PageHeader(stringResource(currentSection.titleRes)) {
                                    QuietButton(
                                        stringResource(R.string.activity_copy_log),
                                        onClick = onCopyDiagnosticsRequested
                                    )
                                }
                                ScrollPage(currentScrollState) {
                                    ActivityLogPage(
                                        context = context,
                                        refreshToken =
                                            liveState.activityRefreshToken +
                                                liveState.activityLogRefreshToken
                                    )
                                }
                            }

                            AppSection.ABOUT -> {
                                PageHeader(stringResource(currentSection.titleRes))
                                ScrollPage(currentScrollState) {
                                    AboutPage(
                                        context = context,
                                        backgroundReliability = liveState.currentBackgroundReliability,
                                        automaticUpdateChecks = liveState.automaticUpdateChecks,
                                        notificationsAllowed = environment.updateNotificationsAllowed,
                                        useSystemColors = useSystemColors,
                                        onUseSystemColorsChange = onUseSystemColorsChanged,
                                        onOpenDeviceCheck = { subPage = SubPage.DEVICE_CHECK },
                                        onAutomaticUpdateChecksChange = { enabled ->
                                            onAutomaticUpdateChecksChange(enabled)
                                            UpdateCheckScheduler.sync(context)
                                            if (enabled) {
                                                UpdateChecker.checkOnForegroundAsync(context, notify = true)
                                            }
                                            onRefreshRequested()
                                        },
                                        onRequestNotificationPermission =
                                            onRequestUpdateNotificationPermissionRequested,
                                        onOpenExternalUrl = onOpenExternalUrlRequested,
                                        onOpenAppInfo = onOpenAppInfoRequested,
                                        onOpenBatteryOptimization = onOpenBatteryOptimizationRequested,
                                        onHideFromRecentsChange = onHideFromRecentsChange,
                                        onOpenUnusedAppRestrictions = onOpenUnusedAppRestrictionsRequested,
                                        onInstallVerifiedUpdate = onInstallVerifiedUpdateRequested,
                                        installerReturnToken = liveState.installerReturnToken,
                                        onUpdateStateChanged = onRefreshRequested,
                                        showCompatibilityHelper = !environment.directRadioAvailable,
                                        scrollTarget = aboutScrollTarget,
                                        scrollRequestId = aboutScrollRequestId,
                                        onScrollTargetConsumed = { aboutScrollTarget = null }
                                    )
                                }
                            }
                        }
                    }
                    if (sideMenu) ControllerHints(showPages = true)
                }
            }

            if (sideMenu) {
                Row(Modifier.fillMaxSize()) {
                    SideNavigation(currentSection, ::showSection)
                    page(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    page(Modifier.weight(1f))
                    BottomNavigation(currentSection, ::showSection)
                }
            }
        }
    }
    }
}

@Composable
private fun homeTitle(uiState: SleepManagerUiState, blocker: SleepBlocker?): String =
    when {
        !uiState.managerEnabled -> stringResource(R.string.status_off_title)
        blocker != null -> stringResource(R.string.blocked_title, blocker.name)
        else -> stringResource(R.string.home_ready)
    }

/** Only an app the user has not decided about yet is worth a card. */
private fun blockerOf(
    context: Context,
    session: BatterySleepStore.SleepSession?,
    pauseEnabled: Boolean,
    environment: HomeEnvironment
): SleepBlocker? {
    val packageName = session?.keptAwakePackage ?: return null
    val keptAwakeBy = session.keptAwakeBy ?: return null
    val deepSleep = session.deepSleepPercent ?: return null
    if (
        !SleepReportRules.sleptBadly(deepSleep) ||
        !AppPreferences.warnWhenSleepIsBlocked(context) ||
        packageName in AppPreferences.appsAllowedToBlockSleep(context) ||
        packageName in AppPreferences.closeAppsDuringSleep(context)
    ) {
        return null
    }
    val isSound = keptAwakeBy.endsWith(SOUND_SUFFIX)
    return SleepBlocker(
        packageName = packageName,
        name = keptAwakeBy.removeSuffix(SOUND_SUFFIX),
        isSound = isSound,
        pausingMayHelp = isSound && !pauseEnabled && environment.directRadioAvailable,
        canClose = environment.directRadioAvailable
    )
}

/** Added by the sleep report when the app only kept its sound open. */
private const val SOUND_SUFFIX = " sound"

@Composable
private fun PageHeader(title: String, action: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).testTag("top_app_title"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        action()
    }
}

@Composable
private fun ColumnScope.ScrollPage(
    state: ScrollState,
    content: @Composable ColumnScope.(Dp) -> Unit
) {
    BoxWithConstraints(Modifier.weight(1f)) {
        val height = maxHeight - 12.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("main_list")
                .controllerScroll(state)
                .verticalScroll(state)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content(height)
        }
    }
}

@Composable
private fun MasterSwitch(enabled: Boolean, showLabel: Boolean, onChange: (Boolean) -> Unit) {
    val description = stringResource(R.string.master_switch)
    Row(
        modifier = Modifier
            .focusRing(CircleShape)
            .clip(CircleShape)
            .toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = feedbackChange(onChange)
            )
            .testTag("master_switch")
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(
                when {
                    // The page title already says it when it is off.
                    showLabel && enabled -> R.string.master_on
                    enabled -> R.string.master_on_short
                    else -> R.string.master_off_short
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
        Switch(
            checked = enabled,
            onCheckedChange = null,
            modifier = Modifier.semantics { contentDescription = description }
        )
    }
}

/**
 * Returns [value], except while [hold] is true, when it keeps returning the
 * value observed when the hold began. Used to defer live-poll updates until
 * a scroll gesture settles.
 */
@Composable
private fun <T> rememberHeldWhile(value: T, hold: Boolean): T {
    val holder = remember { arrayOf<Any?>(value) }
    if (!hold) holder[0] = value
    @Suppress("UNCHECKED_CAST")
    return holder[0] as T
}
