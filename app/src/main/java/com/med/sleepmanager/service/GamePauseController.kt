package com.med.sleepmanager.service

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.med.sleepmanager.data.AppPreferences
import com.med.sleepmanager.data.DiagnosticsStateStore
import com.med.sleepmanager.device.DeviceControlController
import com.med.sleepmanager.device.DeviceControlStore
import com.med.sleepmanager.device.GameFreezer
import com.med.sleepmanager.device.GameResumeResult
import com.med.sleepmanager.device.PausedGame
import com.med.sleepmanager.integration.BasicSyncController
import com.med.sleepmanager.integration.HelperController
import com.med.sleepmanager.integration.JamesDspController
import com.med.sleepmanager.integration.KeyMapperController
import com.med.sleepmanager.integration.RaOfflineProxyController
import com.med.sleepmanager.integration.SyncthingController
import com.med.sleepmanager.integration.TailscaleController
import com.med.sleepmanager.rules.GamePauseRules
import com.med.sleepmanager.rules.OpenAppTraits
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Pauses the open game or emulator during sleep and resumes it on wake.
 *
 * Many emulators keep a silent audio output open while paused. Android then
 * holds a wake lock for it, and the device never reaches deep sleep.
 *
 * All work runs on one thread, so a resume always follows a pause that is
 * still in progress. Paused apps are saved before they are touched, so a
 * restarted service can still resume them.
 */
internal class GamePauseController(private val context: Context) {
    private val freezer = GameFreezer(DeviceControlController::executePrivileged)
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** True from sleep until the next real wake. */
    @Volatile
    private var sleeping = false

    /** Only used on [executor]. */
    private var keepingResponsive = false

    fun pauseForSleep() {
        if (!AppPreferences.pauseGameDuringSleep(context)) return
        sleeping = true

        val wakeLock =
            context.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "${context.packageName}:game-pause")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(WAKE_LOCK_TIMEOUT_MS)
                }

        // Gives the game time to handle the screen turning off, for example
        // to pause itself and write its save file.
        submit(PAUSE_DELAY_MS) {
            if (sleeping) pauseOpenApps()
            // Android closes an idle audio output after about three seconds,
            // so checking right after the pause would always report it as open.
            submit(AUDIO_CHECK_DELAY_MS) {
                try {
                    if (sleeping) reportActiveAudio()
                } finally {
                    runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                }
            }
        }
    }

    fun resume(reason: String) {
        sleeping = false
        submit { resumeAll(reason, attempt = 1) }
    }

    /** Called when the service starts, possibly after it was killed during sleep. */
    fun recover(awake: Boolean) {
        if (awake) {
            resume("Recovery")
        } else {
            sleeping = true
            submit { keepPausedAppsResponsive() }
        }
    }

    fun shutdown() {
        resume("Service stopped")
        executor.shutdown()
    }

    private fun pauseOpenApps() {
        if (!DeviceControlController.supportsDirectRadioControl()) {
            record("Sleep → game not paused · system access unavailable")
            return
        }
        val open = freezer.focusedPackages()
        Log.i(TAG, "Open apps at sleep: $open")
        if (open.isEmpty()) {
            record("Sleep → game not paused · open app unknown")
            return
        }
        val homeApps = homeApps()
        val neverPause = managedApps()
        open.forEach { packageName ->
            if (sleeping) pause(packageName, homeApps, neverPause)
        }
        if (sleeping) keepPausedAppsResponsive() else resumeAll("Wake", attempt = 1)
    }

    /**
     * Keeps Android from closing paused apps as "not responding".
     *
     * The delay only counts while the CPU is awake, exactly like Android's
     * own timeouts, so this never wakes the device from deep sleep.
     */
    private fun keepPausedAppsResponsive() {
        if (keepingResponsive) return
        keepingResponsive = true
        scheduleResponse()
    }

    private fun scheduleResponse() {
        submit(RESPONSE_INTERVAL_MS) {
            val paused = DeviceControlStore.pausedGames(context)
            if (!sleeping || paused.isEmpty()) {
                keepingResponsive = false
            } else {
                paused.forEach { if (sleeping) freezer.letRespond(it) }
                scheduleResponse()
            }
        }
    }

    private fun pause(
        packageName: String,
        homeApps: Set<String>,
        neverPause: Set<String>
    ) {
        val name = label(packageName)
        val info =
            runCatching { context.packageManager.getApplicationInfo(packageName, 0) }
                .getOrNull()
        if (info == null) {
            record("Sleep → $name not paused · app details unavailable")
            return
        }
        val traits =
            OpenAppTraits(
                packageName = packageName,
                isSystemApp = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                isHomeApp = packageName in homeApps,
                category = info.category
            )
        if (!GamePauseRules.canPause(traits, neverPause)) {
            Log.i(TAG, "Open app is not pausable: $traits")
            record("Sleep → $name left running")
            return
        }
        if (DeviceControlStore.pausedGames(context).any { it.packageName == packageName }) return

        val located = freezer.locate(packageName, info.uid)
        if (located == null) {
            record("Sleep → $name not paused · process not found")
            return
        }

        val attempts =
            if (located.freezerPath != null) {
                listOf(located, located.copy(freezerPath = null))
            } else {
                listOf(located)
            }
        attempts.forEach { game ->
            DeviceControlStore.addPausedGame(context, game)
            if (freezer.freeze(game)) {
                val method = if (game.freezerPath != null) "freezer" else "signal"
                Log.i(TAG, "Game paused for sleep: $packageName method=$method")
                record("Sleep → $name paused")
                return
            }
            Log.w(TAG, "Game pause failed: $game")
            // Undo a pause that may have been applied without being confirmed.
            if (freezer.resume(game) != GameResumeResult.FAILED) {
                DeviceControlStore.removePausedGame(context, game)
            }
        }
        record("Sleep → $name could not be paused")
    }

    private fun reportActiveAudio() {
        if (DeviceControlStore.pausedGames(context).isEmpty()) return
        val active = freezer.audioKeepsDeviceAwake() ?: return
        Log.i(TAG, "Audio keeps the device awake after game pause: $active")
        if (active) record("Sleep → audio still active")
    }

    private fun resumeAll(reason: String, attempt: Int) {
        val paused = DeviceControlStore.pausedGames(context)
        if (paused.isEmpty()) return

        // Resume everything first; logging can wait until the game is back.
        val results = paused.associateWith(freezer::resume)
        results.forEach { (game, result) ->
            val name = label(game.packageName)
            when (result) {
                GameResumeResult.RESUMED -> {
                    DeviceControlStore.removePausedGame(context, game)
                    record("$reason → $name resumed")
                }
                GameResumeResult.CLOSED_DURING_SLEEP -> {
                    DeviceControlStore.removePausedGame(context, game)
                    record("$reason → $name was closed by Android during sleep")
                }
                GameResumeResult.FAILED -> {
                    Log.w(TAG, "Game resume failed attempt=$attempt: $game")
                    if (attempt == RESUME_ATTEMPTS) record("$reason → $name could not be resumed")
                }
            }
        }
        if (results.containsValue(GameResumeResult.FAILED) && attempt < RESUME_ATTEMPTS) {
            submit(RESUME_RETRY_MS) { if (!sleeping) resumeAll(reason, attempt + 1) }
        }
    }

    private fun homeApps(): Set<String> =
        context.packageManager
            .queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                0
            )
            .map { it.activityInfo.packageName }
            .toSet()

    /** SleepManager itself and the apps it already controls in its own way. */
    private fun managedApps(): Set<String> =
        setOf(
            context.packageName,
            HelperController.PACKAGE,
            BasicSyncController.PACKAGE,
            KeyMapperController.PACKAGE,
            JamesDspController.O2P_PACKAGE,
            JamesDspController.ROOTLESS_PACKAGE,
            RaOfflineProxyController.PACKAGE,
            TailscaleController.PACKAGE
        ) + SyncthingController.installedTargets(context).map { it.packageName }

    private fun label(packageName: String): String =
        runCatching {
            val packages = context.packageManager
            packages.getApplicationInfo(packageName, 0).loadLabel(packages).toString()
        }.getOrDefault(packageName)

    /** The event stores are only written from the main thread. */
    private fun record(message: String) {
        mainHandler.post { DiagnosticsStateStore.recordEvent(context, message) }
    }

    private fun submit(delayMs: Long = 0L, block: () -> Unit) {
        runCatching {
            executor.schedule(
                { runCatching(block).onFailure { Log.e(TAG, "Game pause task failed", it) } },
                delayMs,
                TimeUnit.MILLISECONDS
            )
        }
    }

    private companion object {
        const val TAG = "SleepManager"
        const val PAUSE_DELAY_MS = 3_000L

        // Android's shortest broadcast timeout is 10 seconds.
        const val RESPONSE_INTERVAL_MS = 5_000L
        const val AUDIO_CHECK_DELAY_MS = 6_000L
        const val WAKE_LOCK_TIMEOUT_MS = 20_000L
        const val RESUME_ATTEMPTS = 5
        const val RESUME_RETRY_MS = 500L
    }
}
