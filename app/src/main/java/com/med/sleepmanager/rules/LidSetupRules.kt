package com.med.sleepmanager.rules

/** Closed-lid protection in the recommended setup, and the permission it needs. */
object LidSetupRules {
    /**
     * Only for devices with a lid. A sensor that says "closed" while someone is
     * using the app would put the device back to sleep on every wake.
     */
    fun recommended(sensorReadable: Boolean, lidExpected: Boolean, readsClosed: Boolean): Boolean =
        (sensorReadable || lidExpected) && !readsClosed

    /** For Device check. Null while the permission is of no use. */
    fun permissionAllowed(
        sensorReadable: Boolean,
        wanted: Boolean,
        protectionOn: Boolean,
        adminActive: Boolean
    ): Boolean? = adminActive.takeIf { sensorReadable && (wanted || protectionOn) }

    /** Nothing is missing any more. */
    fun canTurnOn(sensorReadable: Boolean, adminActive: Boolean): Boolean =
        sensorReadable && adminActive
}
