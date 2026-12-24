package com.med.sleepmanager.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.data.AppPreferences
import com.med.sleepmanager.ui.components.LinkRow
import com.med.sleepmanager.ui.components.SettingsCard
import com.med.sleepmanager.ui.components.StepperRow
import com.med.sleepmanager.ui.components.ToggleRow
import com.med.sleepmanager.ui.controller.focusRing
import com.med.sleepmanager.ui.feedbackClick
import com.med.sleepmanager.ui.state.HomeEnvironment

/** The sections of the Sleep page. */
internal enum class SleepCategory(
    @StringRes val title: Int,
    @StringRes val description: Int
) {
    WIRELESS(R.string.category_wireless, R.string.category_wireless_description),
    RUNNING_GAME(R.string.category_running_game, R.string.category_running_game_description),
    SAVE_SYNC(R.string.category_save_sync, R.string.category_save_sync_description),
    INTEGRATIONS(R.string.category_integrations, R.string.category_integrations_description),
    LID(R.string.category_lid, R.string.category_lid_description),
    CONDITIONS(R.string.category_conditions, R.string.category_conditions_description);

    companion object {
        /** A section without any usable option on this device is not shown. */
        fun available(environment: HomeEnvironment, lidExpected: Boolean): List<SleepCategory> =
            entries.filter { category ->
                when (category) {
                    RUNNING_GAME -> environment.directRadioAvailable
                    SAVE_SYNC ->
                        environment.selectedSyncthingTarget != null || environment.basicSyncInstalled
                    LID -> environment.closedLidProtectionSupported || lidExpected
                    else -> true
                }
            }
    }
}

@Composable
internal fun SleepCategoryList(
    categories: List<SleepCategory>,
    /** Null when the list is its own page and rows open the section. */
    selected: SleepCategory?,
    onSelect: (SleepCategory) -> Unit
) {
    if (selected == null) {
        SettingsCard(Modifier.padding(bottom = 8.dp)) {
            Column(Modifier.padding(vertical = 4.dp)) {
                categories.forEach { category ->
                    LinkRow(
                        title = stringResource(category.title),
                        subtitle = stringResource(category.description),
                        onClick = { onSelect(category) },
                        modifier = Modifier.testTag("category_${category.name.lowercase()}")
                    )
                }
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        categories.forEach { category ->
            val current = category == selected
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_${category.name.lowercase()}")
                    .focusRing(shape)
                    .clip(shape)
                    .background(
                        if (current) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent
                    )
                    .selectable(
                        selected = current,
                        role = Role.Tab,
                        onClick = feedbackClick { onSelect(category) }
                    )
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    stringResource(category.title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium
                )
                Text(
                    stringResource(category.description),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun WirelessOptions(
    wifiReady: Boolean,
    bluetoothReady: Boolean,
    manageWifi: Boolean,
    manageBluetooth: Boolean,
    batterySaverSupported: Boolean,
    manageBatterySaver: Boolean,
    onWifiChange: (Boolean) -> Unit,
    onBluetoothChange: (Boolean) -> Unit,
    onBatterySaverChange: (Boolean) -> Unit,
    onOpenDeviceCheck: () -> Unit
) {
    SettingsCard(Modifier.testTag("wireless_options")) {
        Column(Modifier.padding(vertical = 4.dp)) {
            ToggleRow(
                title = stringResource(R.string.wifi),
                subtitle = stringResource(R.string.wireless_wifi_description),
                checked = manageWifi,
                onCheckedChange = onWifiChange,
                enabled = wifiReady || manageWifi
            )
            ToggleRow(
                title = stringResource(R.string.bluetooth),
                subtitle = stringResource(R.string.wireless_bluetooth_description),
                checked = manageBluetooth,
                onCheckedChange = onBluetoothChange,
                enabled = bluetoothReady || manageBluetooth
            )
            if (batterySaverSupported) {
                ToggleRow(
                    title = stringResource(R.string.battery_saver),
                    subtitle = stringResource(R.string.wireless_battery_saver_description),
                    checked = manageBatterySaver,
                    onCheckedChange = onBatterySaverChange
                )
            }
            if (!wifiReady || !bluetoothReady) {
                LinkRow(
                    title = stringResource(R.string.wireless_needs_setup),
                    subtitle = stringResource(R.string.wireless_needs_setup_description),
                    onClick = onOpenDeviceCheck,
                    icon = R.drawable.ic_attention
                )
            }
        }
    }
}

@Composable
internal fun RunningGameOptions(
    pauseSound: Boolean,
    statusBarFixSupported: Boolean,
    statusBarFix: Boolean,
    warnWhenBlocked: Boolean,
    cleanerActive: Boolean,
    protectFromCleaner: Boolean,
    appsToClose: Int,
    onPauseSoundChange: (Boolean) -> Unit,
    onStatusBarFixChange: (Boolean) -> Unit,
    onWarnWhenBlockedChange: (Boolean) -> Unit,
    onProtectFromCleanerChange: (Boolean) -> Unit,
    onChooseApps: () -> Unit
) {
    SettingsCard(Modifier.testTag("running_game_options")) {
        Column(Modifier.padding(vertical = 4.dp)) {
            ToggleRow(
                title = stringResource(R.string.pause_game),
                subtitle = stringResource(R.string.pause_game_description),
                checked = pauseSound,
                onCheckedChange = onPauseSoundChange
            )
            if (statusBarFixSupported) {
                ToggleRow(
                    title = stringResource(R.string.restore_full_screen),
                    subtitle = stringResource(R.string.restore_full_screen_description),
                    checked = statusBarFix,
                    onCheckedChange = onStatusBarFixChange
                )
            }
            ToggleRow(
                title = stringResource(R.string.warn_blocked),
                subtitle = stringResource(R.string.warn_blocked_description),
                checked = warnWhenBlocked,
                onCheckedChange = onWarnWhenBlockedChange
            )
            if (cleanerActive) {
                ToggleRow(
                    title = stringResource(R.string.protect_open_game),
                    subtitle = stringResource(R.string.protect_open_game_description),
                    checked = protectFromCleaner,
                    onCheckedChange = onProtectFromCleanerChange
                )
            }
            LinkRow(
                title = stringResource(R.string.close_apps),
                subtitle =
                    if (appsToClose == 0) {
                        stringResource(R.string.close_apps_none)
                    } else {
                        pluralStringResource(
                            R.plurals.close_apps_count,
                            appsToClose,
                            appsToClose
                        )
                    },
                onClick = onChooseApps,
                modifier = Modifier.testTag("choose_apps_to_close")
            )
        }
    }
}

@Composable
internal fun SaveSyncTiming(
    available: Boolean,
    syncAroundSleep: Boolean,
    syncWhileSleeping: Boolean,
    onSyncAroundSleepChange: (Boolean) -> Unit,
    onSyncWhileSleepingChange: (Boolean) -> Unit
) {
    SettingsCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            ToggleRow(
                title = stringResource(R.string.sync_then_stop_sleep_wake),
                subtitle = stringResource(
                    if (available) {
                        R.string.sync_then_stop_sleep_wake_description
                    } else {
                        R.string.advanced_sync_unavailable
                    }
                ),
                checked = syncAroundSleep,
                enabled = available,
                onCheckedChange = onSyncAroundSleepChange
            )
            ToggleRow(
                title = stringResource(R.string.periodic_sync_while_sleeping),
                subtitle = stringResource(
                    if (available) {
                        R.string.periodic_sync_while_sleeping_description
                    } else {
                        R.string.advanced_sync_unavailable
                    }
                ),
                checked = syncWhileSleeping,
                enabled = available,
                onCheckedChange = onSyncWhileSleepingChange
            )
        }
    }
}

/** All delays in one list. From one minute on, Android needs an exact alarm. */
internal object SleepDelays {
    const val FIRST_ALARM_DELAY_MS = 60_000L

    val steps = listOf(
        0L, 5_000L, 10_000L, 60_000L, 120_000L, 180_000L, 300_000L,
        600_000L, 900_000L, 1_800_000L, 3_600_000L
    )

    fun next(currentMs: Long, direction: Int): Long =
        if (direction > 0) {
            steps.firstOrNull { it > currentMs } ?: steps.last()
        } else {
            steps.lastOrNull { it < currentMs } ?: steps.first()
        }
}

@Composable
private fun delayLabel(delayMs: Long): String {
    val seconds = delayMs / 1000L
    return when {
        seconds == 0L -> stringResource(R.string.delay_none)
        seconds < 60L -> stringResource(R.string.delay_seconds, seconds.toInt())
        seconds < 3600L -> stringResource(R.string.delay_minutes, (seconds / 60L).toInt())
        else -> stringResource(R.string.duration_1_hour)
    }
}

private const val MINUTES_PER_DAY = 24 * 60
private const val SCHEDULE_STEP_MINUTES = 30

/** Moves to the next half hour, so any time picked in an older version stays reachable. */
internal fun stepSchedule(minutes: Int, direction: Int): Int {
    val next =
        if (direction > 0) {
            (minutes / SCHEDULE_STEP_MINUTES + 1) * SCHEDULE_STEP_MINUTES
        } else {
            (minutes + SCHEDULE_STEP_MINUTES - 1) / SCHEDULE_STEP_MINUTES * SCHEDULE_STEP_MINUTES -
                SCHEDULE_STEP_MINUTES
        }
    return Math.floorMod(next, MINUTES_PER_DAY)
}

@Composable
internal fun ConditionOptions(
    delayMs: Long,
    batteryConditionEnabled: Boolean,
    batteryBelowPercent: Int,
    notChargingOnly: Boolean,
    batterySaverMode: String,
    scheduleEnabled: Boolean,
    scheduleStartMinutes: Int,
    scheduleEndMinutes: Int,
    onDelayChange: (Long) -> Unit,
    onBatteryConditionEnabledChange: (Boolean) -> Unit,
    onBatteryBelowPercentChange: (Int) -> Unit,
    onNotChargingOnlyChange: (Boolean) -> Unit,
    onBatterySaverModeChange: (String) -> Unit,
    onScheduleEnabledChange: (Boolean) -> Unit,
    onScheduleStartChange: (Int) -> Unit,
    onScheduleEndChange: (Int) -> Unit
) {
    SettingsCard(Modifier.testTag("condition_options")) {
        Column(Modifier.padding(vertical = 4.dp)) {
            StepperRow(
                title = stringResource(R.string.delay_title),
                subtitle = stringResource(R.string.delay_description),
                value = delayLabel(delayMs),
                canDecrease = delayMs > SleepDelays.steps.first(),
                canIncrease = delayMs < SleepDelays.steps.last(),
                onStep = { onDelayChange(SleepDelays.next(delayMs, it)) },
                tag = "delay"
            )
            ToggleRow(
                title = stringResource(R.string.condition_battery),
                subtitle = stringResource(
                    if (batteryConditionEnabled) {
                        R.string.condition_battery_on
                    } else {
                        R.string.condition_battery_off
                    }
                ),
                checked = batteryConditionEnabled,
                onCheckedChange = onBatteryConditionEnabledChange
            )
            if (batteryConditionEnabled) {
                StepperRow(
                    title = stringResource(R.string.condition_battery_below),
                    subtitle = null,
                    value = stringResource(R.string.stats_percent_int_value, batteryBelowPercent),
                    canDecrease = batteryBelowPercent > 10,
                    canIncrease = batteryBelowPercent < 90,
                    onStep = {
                        onBatteryBelowPercentChange((batteryBelowPercent + it * 10).coerceIn(10, 90))
                    },
                    tag = "battery_threshold"
                )
            }
            ToggleRow(
                title = stringResource(R.string.condition_unplugged),
                subtitle = stringResource(
                    if (notChargingOnly) {
                        R.string.condition_unplugged_on
                    } else {
                        R.string.condition_unplugged_off
                    }
                ),
                checked = notChargingOnly,
                onCheckedChange = onNotChargingOnlyChange
            )
            ToggleRow(
                title = stringResource(R.string.condition_hours),
                subtitle = stringResource(
                    if (scheduleEnabled) R.string.condition_hours_on else R.string.condition_hours_off
                ),
                checked = scheduleEnabled,
                onCheckedChange = onScheduleEnabledChange
            )
            if (scheduleEnabled) {
                StepperRow(
                    title = stringResource(R.string.condition_from),
                    subtitle = null,
                    value = formatTime(scheduleStartMinutes),
                    canDecrease = true,
                    canIncrease = true,
                    onStep = { onScheduleStartChange(stepSchedule(scheduleStartMinutes, it)) },
                    tag = "schedule_from"
                )
                StepperRow(
                    title = stringResource(R.string.condition_to),
                    subtitle = null,
                    value = formatTime(scheduleEndMinutes),
                    canDecrease = true,
                    canIncrease = true,
                    onStep = { onScheduleEndChange(stepSchedule(scheduleEndMinutes, it)) },
                    tag = "schedule_to"
                )
            }
            BatterySaverCondition(batterySaverMode, onBatterySaverModeChange)
        }
    }
}

@Composable
private fun BatterySaverCondition(mode: String, onChange: (String) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            stringResource(R.string.condition_battery_saver),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                R.string.condition_any to AppPreferences.BATTERY_SAVER_IGNORE,
                R.string.condition_when_on to AppPreferences.BATTERY_SAVER_ON,
                R.string.condition_when_off to AppPreferences.BATTERY_SAVER_OFF
            ).forEach { (label, value) ->
                val text = stringResource(label)
                val description = stringResource(R.string.battery_saver_option, text)
                FilterChip(
                    selected = mode == value,
                    onClick = feedbackClick { onChange(value) },
                    label = { Text(text) },
                    modifier = Modifier
                        .testTag("battery_saver_mode_$value")
                        .focusRing(RoundedCornerShape(10.dp))
                        .semantics { contentDescription = description }
                )
            }
        }
    }
}

/** Marks a recommended option in both the first launch and the Sleep page. */
internal data class RecommendedOption(@StringRes val title: Int, @StringRes val description: Int)

internal fun recommendedOptions(
    environment: HomeEnvironment,
    batterySaverSupported: Boolean,
    statusBarFixSupported: Boolean
): List<RecommendedOption> =
    buildList {
        add(
            RecommendedOption(
                R.string.home_wireless,
                if (environment.radioBackendAvailable) {
                    R.string.setup_wireless_description
                } else {
                    R.string.setup_wireless_helper_description
                }
            )
        )
        if (batterySaverSupported) {
            add(RecommendedOption(R.string.battery_saver, R.string.setup_battery_saver_description))
        }
        if (environment.directRadioAvailable) {
            add(RecommendedOption(R.string.pause_game, R.string.setup_pause_description))
        }
        if (statusBarFixSupported) {
            add(RecommendedOption(R.string.restore_full_screen, R.string.setup_status_bar_description))
        }
    }
