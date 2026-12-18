package com.med.sleepmanager.service

import android.content.Context
import android.os.Handler
import android.util.Log
import com.med.sleepmanager.integration.connector.TailscaleConnector
import com.med.sleepmanager.data.DiagnosticsStateStore
import com.med.sleepmanager.data.SleepCycleStore
import com.med.sleepmanager.integration.TailscaleController

/**
 * Confirms that Tailscale really disconnected before sleep and reconnected
 * after wake, retrying on [handler] and recording the outcome in the sleep
 * cycle. What happens next (continuing sleep actions, finishing a disable)
 * stays with SleepManagerService through the callbacks.
 *
 * Moved verbatim from SleepManagerService.
 */
internal class TailscaleVerifier(
    private val context: Context,
    private val handler: Handler,
    private val acquireWakeLock: (Long) -> Unit,
    private val releaseWakeLock: () -> Unit,
    private val isDisableRestoreRequested: () -> Boolean,
    private val onSleepVerificationFinished: () -> Unit,
    private val onWakeReconnectVerified: () -> Unit,
    private val onWakeRetriesExhausted: () -> Unit
) {
    private val state = TailscaleVerificationRuntimeState()

    private val sleepVerifyRunnable = Runnable { verifySleepDisconnect() }
    private val wakeVerifyRunnable = Runnable { verifyWakeReconnect() }

    fun isSleepVerificationPending(): Boolean =
        SleepCycleStore.connectorChange(context, TailscaleConnector.id)
            ?.restoreToken == TailscaleConnector.TOKEN_VERIFY_DISCONNECT

    fun prepareForWake() {
        if (!isSleepVerificationPending()) return

        state.markWakeRestoreNeeded()
        scheduleSleepVerification(resetAttempts = true)
        Log.i(TAG, "Tailscale disconnect verification continuing during wake")
    }

    fun scheduleSleepVerification(resetAttempts: Boolean) {
        handler.removeCallbacks(sleepVerifyRunnable)
        if (resetAttempts) {
            state.resetSleepAttempts()
        }

        acquireWakeLock(
            VERIFY_INTERVAL_MS *
                (VERIFY_MAX_ATTEMPTS + 2)
        )
        handler.postDelayed(
            sleepVerifyRunnable,
            VERIFY_INTERVAL_MS
        )
    }

    fun scheduleWakeVerification() {
        handler.removeCallbacks(wakeVerifyRunnable)
        state.resetWakeAttempts()
        handler.postDelayed(
            wakeVerifyRunnable,
            VERIFY_INTERVAL_MS
        )
    }

    /** Whether a wake arrived while the sleep disconnect was being verified. */
    fun consumeWakeRestoreNeeded(): Boolean = state.consumeWakeRestoreNeeded()

    fun cancel() {
        handler.removeCallbacks(sleepVerifyRunnable)
        handler.removeCallbacks(wakeVerifyRunnable)
        state.reset()
    }

    private fun verifySleepDisconnect() {
        val change =
            SleepCycleStore.connectorChange(context, TailscaleConnector.id)
                ?: return releaseWakeLock()

        if (change.restoreToken != TailscaleConnector.TOKEN_VERIFY_DISCONNECT) {
            releaseWakeLock()
            return
        }

        if (!TailscaleController.isConnected(context)) {
            SleepCycleStore.recordConnectorChange(
                context,
                TailscaleConnector.id,
                TailscaleConnector.TOKEN_RESTORE
            )
            Log.i(TAG, "Tailscale disconnect verified")
            DiagnosticsStateStore.recordEvent(
                context,
                "Sleep → Tailscale disconnected"
            )
            finishSleepVerification()
            return
        }

        val sleepVerifyAttempts = state.incrementSleepAttempts()
        if (sleepVerifyAttempts < VERIFY_MAX_ATTEMPTS) {
            handler.postDelayed(
                sleepVerifyRunnable,
                VERIFY_INTERVAL_MS
            )
            return
        }

        SleepCycleStore.clearConnectorChange(context, TailscaleConnector.id)
        Log.i(
            TAG,
            "Tailscale disconnect not verified; no restore will be scheduled"
        )
        DiagnosticsStateStore.recordEvent(
            context,
            "Sleep → Tailscale unchanged"
        )
        finishSleepVerification()
    }

    private fun finishSleepVerification() {
        handler.removeCallbacks(sleepVerifyRunnable)
        state.resetSleepAttempts()
        releaseWakeLock()
        onSleepVerificationFinished()
    }

    private fun verifyWakeReconnect() {
        val change =
            SleepCycleStore.connectorChange(context, TailscaleConnector.id)
                ?: return

        if (change.restoreToken != TailscaleConnector.TOKEN_RESTORE) {
            return
        }

        if (TailscaleController.isConnected(context)) {
            SleepCycleStore.clearConnectorChange(context, TailscaleConnector.id)
            Log.i(TAG, "Tailscale reconnect verified")

            if (!isDisableRestoreRequested()) {
                DiagnosticsStateStore.recordEvent(
                    context,
                    "Wake → Tailscale restored"
                )
            }

            onWakeReconnectVerified()
            return
        }

        val wakeVerifyAttempts = state.incrementWakeAttempts()

        if (wakeVerifyAttempts == WAKE_RETRY_AT_ATTEMPT) {
            val retrySent = TailscaleController.sendConnect(context)
            Log.i(
                TAG,
                "Tailscale reconnect still pending -> CONNECT retry sent=$retrySent"
            )
        }

        if (wakeVerifyAttempts < WAKE_MAX_ATTEMPTS) {
            handler.postDelayed(
                wakeVerifyRunnable,
                VERIFY_INTERVAL_MS
            )
            return
        }

        Log.w(TAG, "Tailscale reconnect not verified; restore remains pending")
        DiagnosticsStateStore.recordEvent(
            context,
            if (isDisableRestoreRequested()) {
                "Disable → Tailscale restore pending · retries exhausted"
            } else {
                "Wake → Tailscale restore pending · retries exhausted"
            }
        )
        onWakeRetriesExhausted()
    }

    private companion object {
        const val TAG = "SleepManager"
        const val VERIFY_INTERVAL_MS = 500L
        const val VERIFY_MAX_ATTEMPTS = 8
        const val WAKE_RETRY_AT_ATTEMPT = 4
        const val WAKE_MAX_ATTEMPTS = 12
    }
}
