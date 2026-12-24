package com.med.sleepmanager.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.data.SleepCycleStore
import com.med.sleepmanager.integration.BasicSyncController
import com.med.sleepmanager.integration.JamesDspController
import com.med.sleepmanager.integration.KeyMapperController
import com.med.sleepmanager.integration.KeyMapperMappingsState
import com.med.sleepmanager.integration.RaOfflineProxyController
import com.med.sleepmanager.integration.SyncthingController
import com.med.sleepmanager.integration.TailscaleController
import com.med.sleepmanager.integration.raofflineproxy.RaOfflineProxyQueueState
import com.med.sleepmanager.integration.raofflineproxy.RaOfflineProxyStatus
import com.med.sleepmanager.sync.SyncCompletionState
import com.med.sleepmanager.sync.SyncMaintenanceScheduler
import com.med.sleepmanager.sync.basicSyncCompletionState
import com.med.sleepmanager.ui.components.CompactIntegrationRow
import com.med.sleepmanager.ui.components.CompactSupportedAppRow
import com.med.sleepmanager.ui.components.SettingsCard
import com.med.sleepmanager.ui.state.HomeEnvironment

/** Save sync apps have their own section; everything else is an integration. */
internal enum class IntegrationKind { SAVE_SYNC, OTHER }

private class IntegrationUiRow(
    val kind: IntegrationKind,
    val installed: Boolean,
    val icon: Int,
    val title: String,
    val preserveIconColors: Boolean = false,
    val content: @Composable () -> Unit
)

@Composable
internal fun IntegrationsCard(
    kinds: Set<IntegrationKind>,
    environment: HomeEnvironment,
    managerEnabled: Boolean,
    manageSyncthing: Boolean,
    manageTailscale: Boolean,
    manageJamesDsp: Boolean,
    manageKeyMapper: Boolean,
    manageBasicSync: Boolean,
    manageRaOfflineProxy: Boolean,
    syncthingState: SyncthingController.RuntimeState?,
    tailscaleConnected: Boolean?,
    basicSyncState: BasicSyncController.RemoteState?,
    basicSyncReadinessProbeComplete: Boolean,
    raOfflineProxyStatus: RaOfflineProxyStatus?,
    raOfflineProxyStatusProbeComplete: Boolean,
    context: Context,
    onServiceRefreshRequested: () -> Unit,
    onManageSyncthingChange: (Boolean) -> Unit,
    onManageTailscaleChange: (Boolean) -> Unit,
    onManageJamesDspChange: (Boolean) -> Unit,
    onManageKeyMapperChange: (Boolean) -> Unit,
    onManageBasicSyncChange: (Boolean) -> Unit,
    onManageRaOfflineProxyChange: (Boolean) -> Unit,
    onOpenRaOfflineProxySettingsRequested: () -> Unit,
    onRequestRaOfflineProxyControlPermissionRequested: () -> Unit,
    onRestoreSyncthingRequested: () -> Unit,
    onRestoreJamesDspRequested: () -> Unit,
    onRestoreBasicSyncRequested: () -> Unit,
    onShowSyncthingTargetDialog: () -> Unit
) {
    val env = environment
    val selectedTarget = env.selectedSyncthingTarget
    val targets = env.syncthingTargets
    val raReady = env.raOfflineProxyReady(raOfflineProxyStatus)
    val raApiCompatible =
        RaOfflineProxyController.isSupportedApiVersion(raOfflineProxyStatus?.version)
    val basicSyncReady =
        env.basicSyncInstalled &&
            !env.basicSyncStopped &&
            env.basicSyncStateApi &&
            basicSyncReadinessProbeComplete &&
            basicSyncState != null

    SettingsCard(modifier = Modifier.testTag("app_integrations_card")) {
        val syncthingBroadcastReminder =
            stringResource(R.string.home_syncthing_broadcast_reminder)
        val raOfflineProxyStatusText =
            when {
                !env.raOfflineProxyInstalled -> null
                !env.raOfflineProxyProviderAvailable ->
                    stringResource(R.string.raofflineproxy_api_unavailable)
                !env.raOfflineProxyControlPermission ->
                    stringResource(
                        if (env.raOfflineProxyRuntimePermissionSupported) {
                            R.string.raofflineproxy_permission_grant_needed
                        } else {
                            R.string.raofflineproxy_permission_missing
                        }
                    )
                !env.raOfflineProxyBatteryUnrestricted ->
                    stringResource(R.string.raofflineproxy_needs_unrestricted)
                raOfflineProxyStatus == null ->
                    stringResource(
                        if (raOfflineProxyStatusProbeComplete) {
                            R.string.raofflineproxy_api_unavailable
                        } else {
                            R.string.checking
                        }
                    )
                !raApiCompatible ->
                    stringResource(
                        R.string.raofflineproxy_api_unsupported,
                        raOfflineProxyStatus.version
                    )
                else -> {
                    val runtime = stringResource(
                        if (raOfflineProxyStatus.running || raOfflineProxyStatus.shouldBeRunning) {
                            R.string.running
                        } else {
                            R.string.stopped
                        }
                    )
                    when (raOfflineProxyStatus.queue.state) {
                        RaOfflineProxyQueueState.CACHING ->
                            runtime + " · " + stringResource(
                                R.string.raofflineproxy_queue_caching,
                                raOfflineProxyStatus.queue.count
                            )
                        RaOfflineProxyQueueState.WAITING ->
                            runtime + " · " + stringResource(
                                R.string.raofflineproxy_queue_waiting,
                                raOfflineProxyStatus.queue.count
                            )
                        RaOfflineProxyQueueState.BLOCKED ->
                            runtime + " · " +
                                stringResource(R.string.raofflineproxy_queue_blocked)
                        RaOfflineProxyQueueState.IDLE -> runtime
                        RaOfflineProxyQueueState.UNKNOWN ->
                            runtime + " · " + stringResource(R.string.unknown)
                    }
                }
            }

        val integrationRows = listOf(
            IntegrationUiRow(
                kind = IntegrationKind.SAVE_SYNC,
                installed = selectedTarget != null,
                icon = R.drawable.ic_syncthing,
                title = stringResource(R.string.home_syncthing_fork)
            ) {
                CompactIntegrationRow(
                    icon = R.drawable.ic_syncthing,
                    title = stringResource(R.string.home_syncthing_fork),
                    version = selectedTarget?.displayName
                        ?.substringAfter("•")
                        ?.trim()
                        ?: stringResource(R.string.installed),
                    status = stringResource(
                        when (syncthingState) {
                            SyncthingController.RuntimeState.RUNNING -> R.string.running
                            SyncthingController.RuntimeState.STOPPED -> R.string.stopped
                            SyncthingController.RuntimeState.UNKNOWN -> R.string.unknown
                            null -> R.string.checking
                        }
                    ),
                    checked = manageSyncthing,
                    enabled = true,
                    onCheckedChange = {
                        onManageSyncthingChange(it)
                        if (it) {
                            Toast.makeText(
                                context,
                                syncthingBroadcastReminder,
                                Toast.LENGTH_LONG
                            ).show()
                        } else if (managerEnabled) {
                            onRestoreSyncthingRequested()
                            SleepCycleStore.completeIfRestored(context)
                        }
                    },
                    onOpen = { SyncthingController.open(context) },
                    secondaryActionLabel =
                        if (targets.size > 1) stringResource(R.string.change_target) else null,
                    onSecondaryAction =
                        if (targets.size > 1) onShowSyncthingTargetDialog else null
                )
            },
            IntegrationUiRow(
                kind = IntegrationKind.OTHER,
                installed = env.tailscaleInstalled,
                icon = R.drawable.ic_tailscale,
                title = stringResource(R.string.integration_tailscale)
            ) {
                CompactIntegrationRow(
                    icon = R.drawable.ic_tailscale,
                    title = stringResource(R.string.integration_tailscale),
                    version = env.tailscaleVersion?.substringBefore("-")
                        ?: stringResource(R.string.installed),
                    status = tailscaleConnected?.let {
                        stringResource(if (it) R.string.connected else R.string.disconnected)
                    } ?: stringResource(R.string.checking),
                    checked = manageTailscale,
                    enabled = true,
                    onCheckedChange = onManageTailscaleChange,
                    onOpen = { TailscaleController.open(context) }
                )
            },
            IntegrationUiRow(
                kind = IntegrationKind.OTHER,
                installed = env.jamesDspTarget != null,
                icon = R.drawable.ic_equalizer,
                title = stringResource(R.string.integration_jamesdsp)
            ) {
                CompactIntegrationRow(
                    icon = R.drawable.ic_equalizer,
                    title = stringResource(R.string.integration_jamesdsp),
                    version = env.jamesDspTarget?.versionName
                        ?: stringResource(R.string.installed),
                    status = null,
                    checked = manageJamesDsp,
                    enabled = true,
                    onCheckedChange = {
                        onManageJamesDspChange(it)
                        if (!it && managerEnabled) {
                            onRestoreJamesDspRequested()
                            SleepCycleStore.completeIfRestored(context)
                        }
                    },
                    onOpen = { JamesDspController.open(context) }
                )
            },
            IntegrationUiRow(
                kind = IntegrationKind.OTHER,
                installed = env.keyMapperInstalled,
                icon = R.drawable.ic_key_mapper,
                title = stringResource(R.string.integration_keymapper)
            ) {
                val compatible = env.keyMapperCompatible
                CompactIntegrationRow(
                    icon = R.drawable.ic_key_mapper,
                    title = stringResource(R.string.integration_keymapper),
                    version = env.keyMapperVersion ?: stringResource(R.string.installed),
                    status = if (!compatible) {
                        stringResource(R.string.integration_keymapper_requires_47)
                    } else {
                        when (env.keyMapperState) {
                            KeyMapperMappingsState.ACTIVE ->
                                stringResource(R.string.integration_keymapper_active)
                            KeyMapperMappingsState.PAUSED ->
                                stringResource(R.string.integration_keymapper_paused)
                            KeyMapperMappingsState.UNKNOWN ->
                                stringResource(R.string.integration_keymapper_unknown)
                        }
                    },
                    checked = manageKeyMapper && compatible,
                    enabled = compatible,
                    onCheckedChange = onManageKeyMapperChange,
                    onOpen = { KeyMapperController.open(context) },
                    statusActive = compatible &&
                        env.keyMapperState == KeyMapperMappingsState.ACTIVE
                )
            },
            IntegrationUiRow(
                kind = IntegrationKind.SAVE_SYNC,
                installed = env.basicSyncInstalled,
                icon = R.drawable.ic_sync,
                title = stringResource(R.string.integration_basicsync)
            ) {
                CompactIntegrationRow(
                    icon = R.drawable.ic_sync,
                    title = stringResource(R.string.integration_basicsync),
                    version = env.basicSyncVersion ?: stringResource(R.string.installed),
                    status = basicSyncStatusText(
                        stopped = env.basicSyncStopped,
                        stateApi = env.basicSyncStateApi,
                        syncCounters = env.basicSyncSyncCounters,
                        state = basicSyncState,
                        readinessProbeComplete = basicSyncReadinessProbeComplete
                    ),
                    checked = manageBasicSync,
                    enabled = basicSyncReady || manageBasicSync,
                    onCheckedChange = {
                        onManageBasicSyncChange(it)
                        if (!it && managerEnabled) {
                            onRestoreBasicSyncRequested()
                            SleepCycleStore.completeIfRestored(context)
                            SyncMaintenanceScheduler.cancel(context)
                            onServiceRefreshRequested()
                        }
                        if (it && managerEnabled) {
                            onServiceRefreshRequested()
                        }
                    },
                    onOpen = { BasicSyncController.open(context) }
                )
            },
            IntegrationUiRow(
                kind = IntegrationKind.OTHER,
                installed = env.raOfflineProxyInstalled,
                icon = R.drawable.ic_raofflineproxy_mono,
                title = stringResource(R.string.integration_raofflineproxy)
            ) {
                val openBatteryUsageSettings: () -> Unit = {
                    Toast.makeText(
                        context,
                        context.getString(R.string.raofflineproxy_unrestricted_hint),
                        Toast.LENGTH_LONG
                    ).show()
                    onOpenRaOfflineProxySettingsRequested()
                }
                val secondaryAction: (() -> Unit)? =
                    when {
                        env.raOfflineProxyRuntimePermissionSupported ->
                            onRequestRaOfflineProxyControlPermissionRequested
                        !env.raOfflineProxyBatteryUnrestricted -> openBatteryUsageSettings
                        else -> null
                    }
                CompactIntegrationRow(
                    icon = R.drawable.ic_raofflineproxy_mono,
                    title = stringResource(R.string.integration_raofflineproxy),
                    version = env.raOfflineProxyVersion ?: stringResource(R.string.installed),
                    status = raOfflineProxyStatusText,
                    checked = manageRaOfflineProxy && raReady,
                    enabled = raReady,
                    onCheckedChange = {
                        onManageRaOfflineProxyChange(it)
                        if (it && managerEnabled) {
                            onServiceRefreshRequested()
                        }
                    },
                    onOpen = { RaOfflineProxyController.open(context) },
                    secondaryActionLabel =
                        if (secondaryAction != null) {
                            stringResource(R.string.raofflineproxy_app_settings)
                        } else {
                            null
                        },
                    onSecondaryAction = secondaryAction
                )
            }
        )

        val shownRows = integrationRows.filter { it.kind in kinds }
        val installedRows = shownRows.filter { it.installed }
        val supportedRows = shownRows.filterNot { it.installed }

        installedRows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 64.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
            row.content()
        }

        if (supportedRows.isNotEmpty()) {
            if (installedRows.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Text(
                text = stringResource(
                    if (installedRows.isEmpty()) {
                        R.string.home_supported_apps
                    } else {
                        R.string.home_also_supported
                    }
                ),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            supportedRows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 64.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                CompactSupportedAppRow(
                    icon = row.icon,
                    title = row.title,
                    version = stringResource(R.string.not_installed),
                    preserveIconColors = row.preserveIconColors
                )
            }
        }
    }
}

@Composable
private fun basicSyncStatusText(
    stopped: Boolean,
    stateApi: Boolean,
    syncCounters: Boolean,
    state: BasicSyncController.RemoteState?,
    readinessProbeComplete: Boolean
): String {
    if (stopped) return stringResource(R.string.home_basicsync_stopped)
    if (!stateApi) return stringResource(R.string.home_basicsync_legacy_status)
    if (state == null) {
        return stringResource(
            if (readinessProbeComplete) {
                R.string.home_basicsync_remote_control_required
            } else {
                R.string.checking
            }
        )
    }

    val mode = stringResource(
        when (state.mode) {
            BasicSyncController.Mode.AUTO_MODE -> R.string.auto_mode
            BasicSyncController.Mode.MANUAL_MODE_STARTED -> R.string.manual_mode
            BasicSyncController.Mode.MANUAL_MODE_STOPPED -> R.string.manual_mode
        }
    )
    val runState = stringResource(
        when (state.runState) {
            BasicSyncController.RunState.RUNNING -> R.string.running
            BasicSyncController.RunState.NOT_RUNNING -> R.string.stopped
            BasicSyncController.RunState.PAUSED -> R.string.paused
            BasicSyncController.RunState.STARTING -> R.string.starting
            BasicSyncController.RunState.STOPPING -> R.string.stopping
            BasicSyncController.RunState.IMPORTING -> R.string.importing
            BasicSyncController.RunState.EXPORTING -> R.string.exporting
        }
    )
    val syncState =
        if (syncCounters) {
            when (basicSyncCompletionState(state)) {
                SyncCompletionState.SYNCING -> stringResource(R.string.syncing)
                SyncCompletionState.SYNCED -> stringResource(R.string.synced)
                SyncCompletionState.UNKNOWN -> null
            }
        } else {
            null
        }
    return listOfNotNull(mode, runState, syncState).joinToString(" · ")
}

/** Same readiness rule the Home row and the behavior summary always shared. */
internal fun HomeEnvironment.raOfflineProxyReady(status: RaOfflineProxyStatus?): Boolean =
    raOfflineProxyInstalled &&
        raOfflineProxyProviderAvailable &&
        raOfflineProxyControlPermission &&
        raOfflineProxyBatteryUnrestricted &&
        RaOfflineProxyController.isSupportedApiVersion(status?.version)
