package com.med.sleepmanager.ui.screens

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.med.sleepmanager.R
import com.med.sleepmanager.data.BatterySleepStore
import com.med.sleepmanager.rules.SleepReportRules
import com.med.sleepmanager.ui.components.LinkRow
import com.med.sleepmanager.ui.components.MainButton
import com.med.sleepmanager.ui.components.SettingsCard
import com.med.sleepmanager.ui.components.ToggleRow
import com.med.sleepmanager.ui.components.UpdateAvailableCard
import com.med.sleepmanager.ui.controller.focusRing
import com.med.sleepmanager.ui.feedbackClick
import com.med.sleepmanager.ui.state.HomeEnvironment
import com.med.sleepmanager.ui.state.SleepManagerUiState
import java.util.Date

/** How much room the page has; decides the arrangement, never the device model. */
internal enum class HomeLayout {
    /** Two cards side by side. */
    WIDE,

    /** One column with a short summary: square, 4:3 and small screens. */
    SHORT,

    /** One column with the full summary: vertical screens. */
    TALL
}

/** The app that kept the device awake, when the user can do something about it. */
@Immutable
internal data class SleepBlocker(
    val packageName: String,
    val name: String,
    val isSound: Boolean,
    /** The sound option is off and would probably solve it. */
    val pausingMayHelp: Boolean,
    val canClose: Boolean
)

/** Problems banner plus the gap below it. */
private val BannerHeight = 72.dp

internal val BlockedColor = Color(0xFFFFC98A)
internal val OnBlockedColor = Color(0xFF2E1800)

/**
 * The result of the last sleep and the few options most people change.
 * Everything else lives on the Sleep page.
 */
@Composable
internal fun HomePage(
    uiState: SleepManagerUiState,
    environment: HomeEnvironment,
    lastSession: BatterySleepStore.SleepSession?,
    blocker: SleepBlocker?,
    batterySaverSupported: Boolean,
    problems: Int,
    layout: HomeLayout,
    availableHeight: Dp,
    onWirelessChange: (Boolean) -> Unit,
    onBatterySaverChange: (Boolean) -> Unit,
    onPauseGameChange: (Boolean) -> Unit,
    onOpenSleepOptions: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenDeviceCheck: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenReleaseNotes: (String) -> Unit,
    onForgetPendingRestore: () -> Unit,
    onCloseBlocker: () -> Unit,
    onKeepBlocker: () -> Unit
) {
    val update = environment.availableUpdate
    val helperUpdate = environment.availableHelperUpdate
    val sleptBadly =
        lastSession?.deepSleepPercent?.let(SleepReportRules::sleptBadly) == true &&
            lastSession.keptAwakeBy != null

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        environment.restoreProblem?.let {
            PendingRestoreCard(problem = it, onForget = onForgetPendingRestore)
        }
        if (problems > 0) ProblemsBanner(problems, onOpenDeviceCheck)
        if (update != null || helperUpdate != null) {
            UpdateAvailableCard(
                update = update,
                helperUpdate = helperUpdate,
                onUpdate = onOpenUpdates,
                onReleaseNotes =
                    (update?.releaseUrl ?: helperUpdate?.releaseUrl)
                        ?.let { url -> { onOpenReleaseNotes(url) } }
            )
        }

        // Fill the page only as far as the banners above leave room for it.
        val cardHeight =
            when {
                environment.restoreProblem != null || update != null || helperUpdate != null -> 0.dp
                problems > 0 -> availableHeight - BannerHeight
                else -> availableHeight
            }

        val options: @Composable (Modifier) -> Unit = { modifier ->
            if (blocker != null) {
                BlockerCard(blocker, onCloseBlocker, onKeepBlocker, modifier)
            } else {
                QuickOptions(
                    uiState = uiState,
                    environment = environment,
                    batterySaverSupported = batterySaverSupported,
                    onWirelessChange = onWirelessChange,
                    onBatterySaverChange = onBatterySaverChange,
                    onPauseGameChange = onPauseGameChange,
                    onOpenSleepOptions = onOpenSleepOptions,
                    fillHeight = layout == HomeLayout.WIDE,
                    modifier = modifier
                )
            }
        }

        when (layout) {
            HomeLayout.WIDE ->
                Row(
                    modifier = Modifier
                        .heightIn(min = cardHeight.coerceAtLeast(0.dp))
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LastSleepCard(
                        lastSession,
                        sleptBadly,
                        onOpenStats,
                        Modifier.width(290.dp).fillMaxHeight()
                    )
                    options(Modifier.weight(1f).fillMaxHeight())
                }
            HomeLayout.SHORT -> {
                LastSleepBanner(lastSession, sleptBadly, onOpenStats)
                options(Modifier)
            }
            HomeLayout.TALL -> {
                LastSleepCard(lastSession, sleptBadly, onOpenStats, Modifier.fillMaxWidth().heightIn(min = 300.dp))
                options(Modifier)
            }
        }
    }
}

@Composable
private fun ProblemsBanner(problems: Int, onOpen: () -> Unit) {
    val text = pluralStringResource(R.plurals.home_problems, problems, problems)
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .testTag("problems_banner")
    ) {
        LinkRow(
            title = text,
            subtitle = stringResource(R.string.home_problems_description),
            onClick = onOpen,
            icon = R.drawable.ic_attention
        )
    }
}

@Composable
private fun QuickOptions(
    uiState: SleepManagerUiState,
    environment: HomeEnvironment,
    batterySaverSupported: Boolean,
    onWirelessChange: (Boolean) -> Unit,
    onBatterySaverChange: (Boolean) -> Unit,
    onPauseGameChange: (Boolean) -> Unit,
    onOpenSleepOptions: () -> Unit,
    fillHeight: Boolean,
    modifier: Modifier
) {
    val wifi = uiState.manageWifiEnabled
    val bluetooth = uiState.manageBluetoothEnabled
    SettingsCard(modifier.testTag("quick_options")) {
        Text(
            stringResource(R.string.home_when_screen_off),
            modifier = Modifier.padding(start = 18.dp, top = 14.dp, end = 18.dp, bottom = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Column(
            modifier = Modifier
                .then(if (fillHeight) Modifier.weight(1f) else Modifier)
                .padding(bottom = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            ToggleRow(
                title = stringResource(R.string.home_wireless),
                subtitle =
                    stringResource(
                        when {
                            !environment.wifiControlReady && !environment.bluetoothControlReady ->
                                R.string.home_wireless_needs_setup
                            wifi && !bluetooth -> R.string.home_wireless_wifi_only
                            bluetooth && !wifi -> R.string.home_wireless_bluetooth_only
                            else -> R.string.home_wireless_description
                        }
                    ),
                checked = wifi || bluetooth,
                onCheckedChange = onWirelessChange,
                icon = R.drawable.ic_wifi
            )
            if (batterySaverSupported) {
                ToggleRow(
                    title = stringResource(R.string.battery_saver),
                    subtitle = stringResource(R.string.home_battery_saver_short),
                    checked = uiState.manageBatterySaverEnabled,
                    onCheckedChange = onBatterySaverChange,
                    icon = R.drawable.ic_battery
                )
            }
            if (environment.directRadioAvailable) {
                ToggleRow(
                    title = stringResource(R.string.pause_game),
                    subtitle = stringResource(R.string.pause_game_short),
                    checked = uiState.pauseGameEnabled,
                    onCheckedChange = onPauseGameChange,
                    icon = R.drawable.ic_pause
                )
            }
            LinkRow(
                title = stringResource(R.string.home_all_options),
                subtitle = null,
                onClick = onOpenSleepOptions,
                modifier = Modifier.testTag("all_sleep_options"),
                emphasized = true
            )
        }
    }
}

@Composable
private fun BlockerCard(
    blocker: SleepBlocker,
    onClose: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier
) {
    SettingsCard(modifier.testTag("blocker_card")) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(
                        if (blocker.isSound) R.string.blocked_sound_title else R.string.blocked_work_title
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(
                        when {
                            blocker.pausingMayHelp -> R.string.blocked_sound_pause_text
                            blocker.isSound -> R.string.blocked_sound_text
                            else -> R.string.blocked_work_text
                        },
                        blocker.name
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!blocker.pausingMayHelp && blocker.canClose) {
                    Text(
                        stringResource(R.string.blocked_unsaved_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Column {
                MainButton(
                    text = stringResource(R.string.blocked_keep),
                    onClick = onKeep,
                    modifier = Modifier.testTag("blocker_keep"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                if (blocker.pausingMayHelp || blocker.canClose) {
                    MainButton(
                        text =
                            if (blocker.pausingMayHelp) {
                                stringResource(R.string.blocked_pause)
                            } else {
                                stringResource(R.string.blocked_close, blocker.name)
                            },
                        onClick = onClose,
                        modifier = Modifier.testTag("blocker_close")
                    )
                }
            }
        }
    }
}

@Composable
private fun heroColors(sleptBadly: Boolean): Pair<Color, Color> =
    when {
        sleptBadly -> BlockedColor to OnBlockedColor
        isSystemInDarkTheme() ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }

@Composable
private fun LastSleepCard(
    session: BatterySleepStore.SleepSession?,
    sleptBadly: Boolean,
    onOpenStats: () -> Unit,
    modifier: Modifier
) {
    val (container, content) = heroColors(sleptBadly)
    val context = LocalContext.current
    Column(
        modifier = modifier
            .focusRing(RoundedCornerShape(22.dp), separated = true)
            .clip(RoundedCornerShape(22.dp))
            .background(container)
            .clickable(
                onClickLabel = stringResource(R.string.nav_stats),
                onClick = feedbackClick(onOpenStats)
            )
            .testTag("last_sleep")
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val deepSleep = session?.deepSleepPercent
        if (session == null || deepSleep == null) {
            NoSleepYet(content)
            return@Column
        }
        Column {
            Text(
                stringResource(
                    R.string.home_last_sleep,
                    formatSleepSessionDuration(session.durationMs)
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = content.copy(alpha = 0.85f)
            )
            Text(
                "${deepSleep.toInt()}%",
                fontSize = 76.sp,
                lineHeight = 82.sp,
                letterSpacing = (-3).sp,
                fontWeight = FontWeight.Bold,
                color = content
            )
            Text(
                stringResource(R.string.home_deep_sleep),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = content
            )
        }
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DeepSleepBar(deepSleep.toFloat() / 100f, content)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(session.startedAt, session.endedAt).forEach {
                    Text(
                        clockTime(context, it),
                        style = MaterialTheme.typography.labelMedium,
                        color = content.copy(alpha = 0.85f)
                    )
                }
            }
        }
        Column { SleepFacts(session, content) }
    }
}

@Composable
private fun LastSleepBanner(
    session: BatterySleepStore.SleepSession?,
    sleptBadly: Boolean,
    onOpenStats: () -> Unit
) {
    val (container, content) = heroColors(sleptBadly)
    val deepSleep = session?.deepSleepPercent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusRing(RoundedCornerShape(22.dp), separated = true)
            .clip(RoundedCornerShape(22.dp))
            .background(container)
            .clickable(
                onClickLabel = stringResource(R.string.nav_stats),
                onClick = feedbackClick(onOpenStats)
            )
            .testTag("last_sleep")
            .heightIn(min = 92.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (session == null || deepSleep == null) {
            Column { NoSleepYet(content) }
            return@Row
        }
        Text(
            "${deepSleep.toInt()}%",
            fontSize = 52.sp,
            lineHeight = 56.sp,
            letterSpacing = (-2).sp,
            fontWeight = FontWeight.Bold,
            color = content
        )
        Column {
            Text(
                stringResource(
                    R.string.home_deep_sleep_of,
                    formatSleepSessionDuration(session.durationMs)
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = content
            )
            SleepFacts(session, content)
        }
    }
}

@Composable
private fun NoSleepYet(content: Color) {
    Icon(
        painterResource(R.drawable.ic_nav_sleep),
        contentDescription = null,
        modifier = Modifier.size(36.dp),
        tint = content
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.home_no_sleep_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = content
        )
        Text(
            stringResource(R.string.home_no_sleep_text),
            style = MaterialTheme.typography.bodyMedium,
            color = content.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun SleepFacts(session: BatterySleepStore.SleepSession, content: Color) {
    val battery =
        when {
            session.chargedDuringSleep -> stringResource(R.string.home_charged)
            session.drainPercent <= 0 -> stringResource(R.string.home_battery_under_one)
            else -> stringResource(R.string.home_battery_used, session.drainPercent)
        }
    val openApp =
        session.openApp?.let { name ->
            session.openAppClosed
                ?.let { stringResource(R.string.home_app_closed, name, it) }
                ?: stringResource(R.string.home_app_stayed_open, name)
        }
    listOfNotNull(battery, openApp).forEach {
        Text(
            it,
            style = MaterialTheme.typography.bodyMedium,
            color = content
        )
    }
}

@Composable
private fun DeepSleepBar(fraction: Float, content: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(CircleShape)
            .border(2.dp, content.copy(alpha = 0.55f), CircleShape)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(content.copy(alpha = 0.8f))
        )
    }
}

private fun clockTime(context: Context, time: Long): String =
    DateFormat.getTimeFormat(context).format(Date(time))
