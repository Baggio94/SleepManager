package com.med.sleepmanager.service

import android.content.Context
import android.util.Log
import com.med.sleepmanager.data.DiagnosticsStateStore
import com.med.sleepmanager.data.SleepCycleStore
import com.med.sleepmanager.integration.BasicSyncController
import com.med.sleepmanager.integration.KeyMapperController
import com.med.sleepmanager.integration.RaOfflineProxyController
import com.med.sleepmanager.integration.TailscaleController
import com.med.sleepmanager.integration.connector.BasicSyncConnector
import com.med.sleepmanager.integration.connector.JamesDspConnector
import com.med.sleepmanager.integration.connector.RaOfflineProxyConnector
import com.med.sleepmanager.integration.connector.SyncthingConnector
import com.med.sleepmanager.integration.connector.TailscaleConnector

/** An app removed during sleep cannot be restored: waiting for it would never end. */
internal object UninstalledAppRestores {
    private class App(
        val connectorId: String,
        val name: String,
        /** The package to restore, from the token saved when the app was stopped. */
        val packageName: (String?) -> String?
    )

    private val APPS =
        listOf(
            App(SyncthingConnector.id, "Syncthing", SyncthingConnector::restoreTargetPackage),
            App(TailscaleConnector.id, "Tailscale") { TailscaleController.PACKAGE },
            App(JamesDspConnector.id, "JamesDSP") { it },
            App(KeyMapperController.CONNECTOR_ID, "Key Mapper") { KeyMapperController.PACKAGE },
            App(BasicSyncConnector.id, "BasicSync") { BasicSyncController.PACKAGE },
            App(RaOfflineProxyConnector.id, "RAOfflineProxy") { RaOfflineProxyController.PACKAGE }
        )

    fun forget(context: Context, reason: String) {
        APPS.forEach { app ->
            val change =
                SleepCycleStore.connectorChange(context, app.connectorId) ?: return@forEach
            val packageName = app.packageName(change.restoreToken) ?: return@forEach
            if (isInstalled(context, packageName)) return@forEach

            SleepCycleStore.clearConnectorChange(context, app.connectorId)
            Log.i(TAG, "$packageName is no longer installed; nothing left to restore")
            DiagnosticsStateStore.recordEvent(
                context,
                "$reason → ${app.name} is no longer installed"
            )
        }
    }

    private fun isInstalled(context: Context, packageName: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess

    private const val TAG = "SleepManager"
}
