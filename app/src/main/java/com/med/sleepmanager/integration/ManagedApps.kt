package com.med.sleepmanager.integration

import android.content.Context

/** SleepManager itself and the apps it already controls in its own way. */
object ManagedApps {
    fun packages(context: Context): Set<String> =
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
}
