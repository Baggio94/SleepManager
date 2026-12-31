package com.med.sleepmanager.integration

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Finds out whether mappings are paused when Key Mapper was already running.
 *
 * Key Mapper cannot be asked: it only announces a change, or its own start.
 * So SleepManager first wakes it with a request that does nothing. If it stays
 * silent, mappings are switched over and put back at once: the answer to the
 * first switch gives the state.
 *
 * The switch is saved before it is sent, so a restarted SleepManager still puts
 * mappings back when the answer arrives.
 */
internal object KeyMapperStateRequest {
    private const val TAG = "SleepManager"
    private const val PREFS = "key_mapper_request"
    private const val KEY_SWITCHED = "switched"

    /** Enough for a stopped Key Mapper to start and announce its state. */
    private const val START_MS = 2_000L

    /** Key Mapper may announce its start just before the switch: the last answer counts. */
    private const val SETTLE_MS = 400L
    private const val ANSWER_TIMEOUT_MS = 5_000L

    private val handler = Handler(Looper.getMainLooper())
    private var onFinished: (() -> Unit)? = null
    private var restore: Runnable? = null
    private var running = false

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun switched(context: Context) = prefs(context).getBoolean(KEY_SWITCHED, false)

    /** Saved before the broadcast leaves, not some time later. */
    private fun setSwitched(context: Context, value: Boolean): Boolean =
        prefs(context).edit().putBoolean(KEY_SWITCHED, value).commit()

    fun needed(context: Context): Boolean =
        KeyMapperController.isCompatible(context) &&
            KeyMapperController.currentState(context) == KeyMapperMappingsState.UNKNOWN

    /** Main thread only. [finished] also runs when Key Mapper did not answer. */
    fun start(context: Context, finished: () -> Unit) {
        val app = context.applicationContext
        onFinished = finished
        if (running) return
        running = true
        if (!KeyMapperController.sendNothing(app)) return finish()
        handler.postDelayed({ switchMappings(app) }, START_MS)
    }

    private fun switchMappings(context: Context) {
        if (!needed(context) || switched(context)) return finish()
        if (!setSwitched(context, true)) return finish()
        if (!KeyMapperController.sendToggle(context)) {
            setSwitched(context, false)
            return finish()
        }
        handler.postDelayed({ giveUp(context) }, ANSWER_TIMEOUT_MS)
    }

    /** True when [paused] is the switched state, which must not be kept as the real one. */
    fun onAnnounced(context: Context, paused: Boolean): Boolean {
        if (!switched(context)) return false
        val app = context.applicationContext
        restore?.let(handler::removeCallbacks)
        restore = Runnable { putBack(app, paused) }.also { handler.postDelayed(it, SETTLE_MS) }
        return true
    }

    private fun putBack(context: Context, switchedToPaused: Boolean) {
        restore = null
        if (!switched(context)) return
        val wasPaused = KeyMapperPolicy.pausedBeforeSwitch(switchedToPaused)
        setSwitched(context, false)
        if (KeyMapperController.sendPaused(context, wasPaused)) {
            KeyMapperController.observeState(context, wasPaused)
            Log.i(TAG, "Key Mapper state read: paused=$wasPaused")
        }
        finish()
    }

    /** No answer: a second switch undoes the first one, even if both arrive late. */
    private fun giveUp(context: Context) {
        if (!switched(context) || restore != null) return
        setSwitched(context, false)
        KeyMapperController.sendToggle(context)
        Log.w(TAG, "Key Mapper did not announce its state")
        finish()
    }

    private fun finish() {
        running = false
        handler.removeCallbacksAndMessages(null)
        onFinished?.invoke()
        onFinished = null
    }
}
