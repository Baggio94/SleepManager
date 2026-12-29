package com.med.sleepmanager

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.med.sleepmanager.data.SleepCycleStore
import com.med.sleepmanager.integration.BasicSyncController
import com.med.sleepmanager.integration.connector.BasicSyncConnector
import com.med.sleepmanager.integration.connector.JamesDspConnector
import com.med.sleepmanager.service.UninstalledAppRestores
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The device goes back to sleep before every app is restored. */
@RunWith(AndroidJUnit4::class)
class InterruptedWakeRegressionTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    @After
    fun resetState() = SleepCycleStore.clear(context)

    private fun begin() =
        SleepCycleStore.begin(
            context = context,
            helperExpected = true,
            wifiManaged = true,
            bluetoothManaged = true
        )

    @Test
    fun nextSleep_isNewButKeepsTheAppsStillToRestore() {
        val first = begin()
        SleepCycleStore.markHelperSleepRequested(context)
        SleepCycleStore.recordConnectorChange(
            context, BasicSyncConnector.id, BasicSyncConnector.TOKEN_AUTO_MODE
        )
        assertFalse(SleepCycleStore.current(context).wakeStarted)

        SleepCycleStore.markWakeStarted(context)
        SleepCycleStore.markHelperRestored(context)
        SleepCycleStore.markRestoreProblem(context, "BasicSync")
        assertTrue(SleepCycleStore.current(context).wakeStarted)
        assertFalse(SleepCycleStore.completeIfRestored(context))

        Thread.sleep(5)
        val second = begin()
        assertTrue(second.cycleId != first.cycleId)
        assertFalse(second.wakeStarted)
        assertFalse(second.helperSleepRequested)
        assertFalse(second.helperRestored)
        assertEquals(null, SleepCycleStore.restoreProblem(context))
        assertEquals(
            BasicSyncConnector.TOKEN_AUTO_MODE,
            SleepCycleStore.connectorChange(context, BasicSyncConnector.id)?.restoreToken
        )
    }

    @Test
    fun wakeWithoutSleep_leavesNothingBehind() {
        SleepCycleStore.markWakeStarted(context)
        assertFalse(SleepCycleStore.current(context).wakeStarted)
    }

    @Test
    fun uninstalledApps_areNotWaitedFor() {
        assumeFalse(BasicSyncController.isInstalled(context))
        begin()
        SleepCycleStore.markHelperRestored(context)
        SleepCycleStore.recordConnectorChange(
            context, BasicSyncConnector.id, BasicSyncConnector.TOKEN_AUTO_MODE
        )
        // An installed package stays on the list.
        SleepCycleStore.recordConnectorChange(
            context, JamesDspConnector.id, context.packageName
        )

        UninstalledAppRestores.forget(context, "Wake")

        assertFalse(SleepCycleStore.hasConnectorChange(context, BasicSyncConnector.id))
        assertTrue(SleepCycleStore.hasConnectorChange(context, JamesDspConnector.id))
    }
}
