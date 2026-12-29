package com.med.sleepmanager.rules

import com.med.sleepmanager.integration.BasicSyncController
import com.med.sleepmanager.integration.KeyMapperMappingsState
import com.med.sleepmanager.integration.SyncthingController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveStateRulesTest {
    @Test
    fun nothingIsShownWhileAStateIsUnknown() {
        assertNull(LiveStateRules.tailscale(null))
        assertNull(LiveStateRules.keyMapper(KeyMapperMappingsState.UNKNOWN))
        assertNull(LiveStateRules.syncthing(null))
        assertNull(LiveStateRules.syncthing(SyncthingController.RuntimeState.UNKNOWN))
        assertNull(LiveStateRules.basicSync(null))
        assertNull(LiveStateRules.raOfflineProxy(null))
        assertNull(LiveStateRules.onOff(null))
    }

    @Test
    fun basicSyncSaysWhenItIsSyncing() {
        assertEquals(LiveState.RUNNING, basicSync(BasicSyncController.RunState.RUNNING, 0))
        assertEquals(LiveState.SYNCING, basicSync(BasicSyncController.RunState.RUNNING, 1))
        // Counters can lag behind a stop.
        assertEquals(LiveState.STOPPED, basicSync(BasicSyncController.RunState.NOT_RUNNING, 1))
        assertEquals(LiveState.PAUSED, basicSync(BasicSyncController.RunState.PAUSED, 0))
    }

    @Test
    fun radiosAndPower() {
        assertEquals(LiveState.ON, LiveStateRules.onOff(true))
        assertEquals(LiveState.OFF, LiveStateRules.onOff(false))
        assertEquals(LiveState.CHARGING, LiveStateRules.power(PowerState.CHARGING))
        assertEquals(LiveState.ON_BATTERY, LiveStateRules.power(PowerState.ON_BATTERY))
        assertEquals(LiveState.NOT_CHARGING, LiveStateRules.power(PowerState.PLUGGED_IN_NOT_CHARGING))
    }

    private fun basicSync(runState: BasicSyncController.RunState, syncing: Int) =
        LiveStateRules.basicSync(
            BasicSyncController.RemoteState(
                mode = BasicSyncController.Mode.AUTO_MODE,
                runState = runState,
                syncCounters = BasicSyncController.SyncCounters(0, 0, syncing, 0, 0, 0, 0, 0, 0)
            )
        )
}
