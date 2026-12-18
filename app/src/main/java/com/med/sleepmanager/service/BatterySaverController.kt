package com.med.sleepmanager.service

import android.content.Context
import android.util.Log
import com.med.sleepmanager.data.AppPreferences
import com.med.sleepmanager.rules.BatterySaverPolicy
import com.med.sleepmanager.rules.BatterySaverPowerEventDecision
import com.med.sleepmanager.rules.BatterySaverRestoreDecision
import com.med.sleepmanager.device.DeviceControlController
import com.med.sleepmanager.device.DeviceControlStore
import com.med.sleepmanager.data.DiagnosticsStateStore
import com.med.sleepmanager.data.SleepCycleStore

/**
 * Battery Saver during sleep: turn it on for sleep, defer it while external
 * power is connected, restore the user's previous state on wake, and lift it
 * briefly for periodic sync. Ownership is persisted in DeviceControlStore so
 * a restart can still restore it.
 *
 * Moved verbatim from SleepManagerService; the service supplies its sleep and
 * wake state.
 */
internal class BatterySaverController(
    private val context: Context,
    private val isEffectivelySleeping: () -> Boolean,
    private val isRealWake: () -> Boolean
) {
    fun willEnableForSleep(): Boolean {
        val manageEnabled = AppPreferences.manageBatterySaver(context)
        if (!manageEnabled) return false

        val controlSupported =
            DeviceControlController.supportsBatterySaverControl(context)
        if (!controlSupported) return false

        val owned = DeviceControlStore.batterySaver(context)
        if (owned.owned) return false

        return BatterySaverPolicy.shouldEnableForSleep(
            manageEnabled = manageEnabled,
            controlSupported = controlSupported,
            owned = false,
            currentlyEnabled =
                DeviceControlController.batterySaverEnabled(context),
            externalPowerConnected =
                DeviceControlController.externalPowerConnected(context)
        )
    }

    fun applyForSleep() {
        val manageEnabled = AppPreferences.manageBatterySaver(context)
        if (!manageEnabled) {
            DeviceControlStore.setBatterySaverDeferredForExternalPower(
                context,
                deferred = false
            )
            return
        }

        val controlSupported =
            DeviceControlController.supportsBatterySaverControl(context)
        if (!controlSupported) {
            DeviceControlStore.setBatterySaverDeferredForExternalPower(
                context,
                deferred = false
            )
            return
        }

        val owned = DeviceControlStore.batterySaver(context)
        if (owned.owned) return

        val previous = DeviceControlController.batterySaverEnabled(context)
        val externalPowerConnected =
            DeviceControlController.externalPowerConnected(context)
        if (
            !BatterySaverPolicy.shouldEnableForSleep(
                manageEnabled = manageEnabled,
                controlSupported = controlSupported,
                owned = false,
                currentlyEnabled = previous,
                externalPowerConnected = externalPowerConnected
            )
        ) {
            if (externalPowerConnected && !previous) {
                DeviceControlStore.setBatterySaverDeferredForExternalPower(
                    context,
                    deferred = true
                )
                Log.i(
                    TAG,
                    "Battery Saver skipped for sleep: external power connected"
                )
                DiagnosticsStateStore.recordEvent(
                    context,
                    "Sleep → Battery Saver deferred · external power"
                )
            } else {
                DeviceControlStore.setBatterySaverDeferredForExternalPower(
                    context,
                    deferred = false
                )
            }
            return
        }

        DeviceControlStore.setBatterySaverDeferredForExternalPower(
            context,
            deferred = false
        )

        // Persist ownership before the privileged call. If the process dies
        // immediately after the toggle, wake recovery still knows what to undo.
        DeviceControlStore.takeBatterySaverOwnership(
            context,
            previous = false
        )

        if (DeviceControlController.setBatterySaverEnabled(true)) {
            Log.i(TAG, "Battery Saver enabled for sleep")
            DiagnosticsStateStore.recordEvent(
                context,
                "Sleep → Battery Saver enabled"
            )
        } else {
            DeviceControlStore.clearBatterySaverOwnership(context)
            Log.w(TAG, "Unable to enable Battery Saver for sleep")
            DiagnosticsStateStore.recordEvent(
                context,
                "Sleep → Battery Saver enable failed"
            )
        }
    }

    fun onExternalPowerChanged(connected: Boolean) {
        val effectivelySleeping = isEffectivelySleeping()
        val manageEnabled = AppPreferences.manageBatterySaver(context)
        val controlSupported =
            DeviceControlController.supportsBatterySaverControl(context)
        val deferred =
            DeviceControlStore.batterySaverDeferredForExternalPower(context)
        val owned = DeviceControlStore.batterySaver(context)
        val current = DeviceControlController.batterySaverEnabled(context)

        if (!effectivelySleeping) {
            DeviceControlStore.setBatterySaverDeferredForExternalPower(
                context,
                deferred = false
            )
            return
        }

        when (
            BatterySaverPolicy.powerEventDecision(
                manageEnabled = manageEnabled,
                controlSupported = controlSupported,
                effectivelySleeping = true,
                externalPowerConnected = connected,
                deferredForExternalPower = deferred,
                owned = owned.owned,
                previous = owned.previous,
                currentlyEnabled = current
            )
        ) {
            BatterySaverPowerEventDecision.NOTHING -> {
                if (!manageEnabled && deferred) {
                    DeviceControlStore.setBatterySaverDeferredForExternalPower(
                        context,
                        deferred = false
                    )
                }
            }

            BatterySaverPowerEventDecision.ENABLE_SLEEP_STATE -> {
                DeviceControlStore.takeBatterySaverOwnership(
                    context,
                    previous = current
                )
                if (DeviceControlController.setBatterySaverEnabled(true)) {
                    DeviceControlStore.setBatterySaverDeferredForExternalPower(
                        context,
                        deferred = false
                    )
                    Log.i(
                        TAG,
                        "External power disconnected during sleep -> Battery Saver enabled"
                    )
                    DiagnosticsStateStore.recordEvent(
                        context,
                        "Sleep power disconnected → Battery Saver enabled"
                    )
                } else {
                    DeviceControlStore.clearBatterySaverOwnership(context)
                    Log.w(
                        TAG,
                        "Unable to enable Battery Saver after external power disconnect"
                    )
                    DiagnosticsStateStore.recordEvent(
                        context,
                        "Sleep power disconnected → Battery Saver enable failed"
                    )
                }
            }

            BatterySaverPowerEventDecision.RESTORE_PREVIOUS -> {
                val restored =
                    restoreOwned("External power connected")
                if (
                    restored &&
                    manageEnabled &&
                    owned.owned &&
                    !owned.previous
                ) {
                    DeviceControlStore.setBatterySaverDeferredForExternalPower(
                        context,
                        deferred = true
                    )
                    DiagnosticsStateStore.recordEvent(
                        context,
                        "Sleep power connected → Battery Saver deferred"
                    )
                }
            }
        }
    }

    fun restoreOwned(reason: String): Boolean {
        val owned = DeviceControlStore.batterySaver(context)
        if (!owned.owned) return true

        val current = DeviceControlController.batterySaverEnabled(context)
        when (
            BatterySaverPolicy.restoreDecision(
                owned = true,
                previous = owned.previous,
                current = current
            )
        ) {
            BatterySaverRestoreDecision.NOTHING_TO_RESTORE -> return true

            BatterySaverRestoreDecision.CLEAR_OWNERSHIP -> {
                DeviceControlStore.clearBatterySaverOwnership(context)
                return true
            }

            BatterySaverRestoreDecision.RESTORE_PREVIOUS -> Unit
        }

        val restored =
            DeviceControlController.setBatterySaverEnabled(
                owned.previous
            )
        if (restored) {
            DeviceControlStore.clearBatterySaverOwnership(context)
            Log.i(TAG, "Battery Saver restored after $reason")
            DiagnosticsStateStore.recordEvent(
                context,
                "$reason → Battery Saver restored"
            )
        } else {
            Log.w(TAG, "Battery Saver restore failed after $reason")
            SleepCycleStore.markRestoreProblem(
                context,
                "Battery Saver restore is still pending."
            )
            DiagnosticsStateStore.recordEvent(
                context,
                "$reason → Battery Saver restore failed"
            )
        }
        return restored
    }

    fun temporarilyRestoreForMaintenance(): Boolean {
        val owned = DeviceControlStore.batterySaver(context)
        if (!owned.owned || owned.previous) return false

        val current = DeviceControlController.batterySaverEnabled(context)
        if (
            !BatterySaverPolicy.shouldTemporarilyRestoreForMaintenance(
                owned = true,
                previous = false,
                current = current
            )
        ) {
            return false
        }

        val restored =
            DeviceControlController.setBatterySaverEnabled(false)
        if (restored) {
            Log.i(TAG, "Battery Saver temporarily restored for periodic sync")
        }
        return restored
    }

    fun reapplyAfterMaintenance() {
        val owned = DeviceControlStore.batterySaver(context)
        if (!owned.owned || owned.previous) return

        val isRealWake = isRealWake()
        if (isRealWake) return

        val current = DeviceControlController.batterySaverEnabled(context)
        if (
            !BatterySaverPolicy.shouldReapplyAfterMaintenance(
                owned = true,
                previous = false,
                isRealWake = false,
                current = current
            )
        ) {
            return
        }

        if (DeviceControlController.setBatterySaverEnabled(true)) {
            Log.i(TAG, "Battery Saver re-enabled after periodic sync")
        } else {
            Log.w(TAG, "Unable to re-enable Battery Saver after periodic sync")
        }
    }

    private companion object {
        const val TAG = "SleepManager"
    }
}
