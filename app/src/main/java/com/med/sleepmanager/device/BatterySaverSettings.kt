package com.med.sleepmanager.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log

/** Battery Saver through Android's own settings, once SleepManager has the permission for it. */
internal object BatterySaverSettings {
    const val PERMISSION = Manifest.permission.WRITE_SECURE_SETTINGS

    private const val TAG = "SleepManagerDeviceControl"
    private const val LOW_POWER = "low_power"
    private const val LOW_POWER_STICKY = "low_power_sticky"
    private const val CONSTANTS = "battery_saver_constants"
    private const val CONFIRM_TIMEOUT_MS = 1_500L
    private const val CONFIRM_STEP_MS = 20L

    fun permissionGranted(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Android applies the setting a moment later, so the real state is what counts. */
    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        if (!write(context, LOW_POWER, if (enabled) "1" else "0")) return false
        if (reaches(context, enabled)) return true

        Log.w(TAG, "Battery Saver setting was not applied enabled=$enabled")
        // A refused request must not take effect later, once the device is awake.
        if (enabled) write(context, LOW_POWER, "0")
        return false
    }

    fun clearSticky(context: Context): Boolean = write(context, LOW_POWER_STICKY, "0")

    fun constants(context: Context): Result<String?> =
        runCatching { Settings.Global.getString(context.contentResolver, CONSTANTS) }

    fun setConstants(context: Context, value: String?): Boolean = write(context, CONSTANTS, value)

    private fun reaches(context: Context, enabled: Boolean): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return false
        val deadline = SystemClock.elapsedRealtime() + CONFIRM_TIMEOUT_MS
        while (powerManager.isPowerSaveMode != enabled) {
            if (SystemClock.elapsedRealtime() >= deadline) return false
            SystemClock.sleep(CONFIRM_STEP_MS)
        }
        return true
    }

    private fun write(context: Context, key: String, value: String?): Boolean =
        runCatching { Settings.Global.putString(context.contentResolver, key, value) }
            .onFailure { Log.e(TAG, "Setting $key could not be written", it) }
            .getOrDefault(false)
}
