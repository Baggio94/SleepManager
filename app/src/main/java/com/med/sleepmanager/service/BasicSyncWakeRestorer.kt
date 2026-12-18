package com.med.sleepmanager.service

import android.content.Context
import android.os.Handler
import android.util.Log
import com.med.sleepmanager.integration.connector.BasicSyncConnector
import com.med.sleepmanager.integration.BasicSyncController
import com.med.sleepmanager.data.DiagnosticsStateStore
import com.med.sleepmanager.data.SleepCycleStore

/**
 * Restores BasicSync after wake and, when BasicSync exposes its state API,
 * waits for that state to confirm the restore (polling every 250 ms, giving up
 * after 5 s and keeping the restore pending). Completing the cycle or a
 * disable stays with SleepManagerService through the callbacks.
 *
 * Moved verbatim from SleepManagerService.
 */
internal class BasicSyncWakeRestorer(
    private val context: Context,
    private val handler: Handler,
    private val isDisableRestoreRequested: () -> Boolean,
    private val onRestoreConfirmed: () -> Unit,
    private val onRestoreNotConfirmed: () -> Unit
) {
    private var startedAtMs = 0L
    private val verifyRunnable = Runnable { verifyPending() }

    fun reset() {
        handler.removeCallbacks(verifyRunnable)
        startedAtMs = 0L
    }

    fun restorePending() {
        val change =
            SleepCycleStore.connectorChange(context, BasicSyncConnector.id)
                ?: run {
                    reset()
                    return
                }

        val wakeResult =
            BasicSyncConnector.wake(context, change.restoreToken)

        if (!wakeResult.success) {
            reset()
            SleepCycleStore.markRestoreProblem(
                context,
                "BasicSync restore is still pending: ${wakeResult.detail}."
            )
            DiagnosticsStateStore.recordEvent(
                context,
                if (isDisableRestoreRequested()) {
                    "Disable → BasicSync restore pending"
                } else {
                    "Wake → BasicSync restore pending"
                }
            )
            Log.w(TAG, "BasicSync restore failed; preserving transaction")
            return
        }

        val restoreTarget =
            BasicSyncConnector.restoreTargetName(change.restoreToken)

        if (!BasicSyncController.supportsStateApi(context)) {
            SleepCycleStore.clearConnectorChange(context, BasicSyncConnector.id)
            if (!isDisableRestoreRequested()) {
                DiagnosticsStateStore.recordEvent(
                    context,
                    "Wake → BasicSync restored · $restoreTarget"
                )
            }
            Log.i(
                TAG,
                "BasicSync restore sent without state API confirmation: $restoreTarget"
            )
            return
        }

        BasicSyncController.startStateObserver(context)
        reset()
        startedAtMs = System.currentTimeMillis()
        BasicSyncController.requestStateBroadcast(context)
        handler.postDelayed(
            verifyRunnable,
            CONFIRM_INTERVAL_MS
        )
        Log.i(
            TAG,
            "BasicSync restore sent: $restoreTarget; awaiting state confirmation"
        )
    }

    private fun verifyPending() {
        val change =
            SleepCycleStore.connectorChange(context, BasicSyncConnector.id)
                ?: run {
                    reset()
                    return
                }

        val restoreTarget =
            BasicSyncConnector.restoreTargetName(change.restoreToken)
        val state = BasicSyncController.lastObservedState()

        if (
            BasicSyncConnector.restoreConfirmed(
                change.restoreToken,
                state
            )
        ) {
            SleepCycleStore.clearConnectorChange(context, BasicSyncConnector.id)
            reset()

            if (!isDisableRestoreRequested()) {
                DiagnosticsStateStore.recordEvent(
                    context,
                    "Wake → BasicSync restored · $restoreTarget"
                )
            }
            Log.i(
                TAG,
                "BasicSync restore confirmed: $restoreTarget " +
                    "runState=${state?.runState}"
            )
            onRestoreConfirmed()
            return
        }

        val startedAt =
            startedAtMs.takeIf { it > 0L }
                ?: System.currentTimeMillis().also {
                    startedAtMs = it
                }
        val elapsed = System.currentTimeMillis() - startedAt

        if (elapsed >= CONFIRM_TIMEOUT_MS) {
            reset()
            SleepCycleStore.markRestoreProblem(
                context,
                "BasicSync restore is still pending: $restoreTarget was not confirmed."
            )
            DiagnosticsStateStore.recordEvent(
                context,
                if (isDisableRestoreRequested()) {
                    "Disable → BasicSync restore pending · $restoreTarget not confirmed"
                } else {
                    "Wake → BasicSync restore pending · $restoreTarget not confirmed"
                }
            )
            Log.w(
                TAG,
                "BasicSync restore not confirmed; preserving transaction " +
                    "target=$restoreTarget state=$state"
            )
            onRestoreNotConfirmed()
            return
        }

        BasicSyncController.requestStateBroadcast(context)
        handler.postDelayed(
            verifyRunnable,
            CONFIRM_INTERVAL_MS
        )
    }

    private companion object {
        const val TAG = "SleepManager"
        const val CONFIRM_INTERVAL_MS = 250L
        const val CONFIRM_TIMEOUT_MS = 5_000L
    }
}
