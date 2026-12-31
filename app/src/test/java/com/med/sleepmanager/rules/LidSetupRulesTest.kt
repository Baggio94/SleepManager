package com.med.sleepmanager.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LidSetupRulesTest {
    @Test
    fun onlyDevicesWithALidGetTheOption() {
        assertTrue(LidSetupRules.recommended(sensorReadable = true, lidExpected = false, readsClosed = false))
        assertFalse(LidSetupRules.recommended(sensorReadable = false, lidExpected = false, readsClosed = false))
    }

    /** Force SELinux hides the sensor of a Thor until it is turned off. */
    @Test
    fun aThorWhoseSensorIsHiddenStillGetsIt() {
        assertTrue(LidSetupRules.recommended(sensorReadable = false, lidExpected = true, readsClosed = false))
    }

    @Test
    fun aSensorThatSaysClosedInUseIsNotTrusted() {
        assertFalse(LidSetupRules.recommended(sensorReadable = true, lidExpected = true, readsClosed = true))
    }

    @Test
    fun thePermissionIsOnlyAskedForWhenItIsUseful() {
        fun allowed(readable: Boolean, wanted: Boolean, on: Boolean, admin: Boolean) =
            LidSetupRules.permissionAllowed(readable, wanted, on, admin)

        assertNull(allowed(readable = true, wanted = false, on = false, admin = false))
        assertNull(allowed(readable = false, wanted = true, on = false, admin = false))
        assertEquals(false, allowed(readable = true, wanted = true, on = false, admin = false))
        assertEquals(true, allowed(readable = true, wanted = false, on = true, admin = true))
    }

    @Test
    fun theOptionsWaitForTheSensorAndThePermission() {
        assertTrue(LidSetupRules.canTurnOn(sensorReadable = true, adminActive = true))
        assertFalse(LidSetupRules.canTurnOn(sensorReadable = false, adminActive = true))
        assertFalse(LidSetupRules.canTurnOn(sensorReadable = true, adminActive = false))
    }
}
