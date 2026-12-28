package com.med.sleepmanager.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceNamesTest {
    @Test
    fun usesTheNamePeopleKnow() {
        mapOf(
            "GT78-VN" to "KONKR Pocket Advance",
            "gt78-vn" to "KONKR Pocket Advance",
            "AYN Odin3" to "Odin 3",
            "Odin3" to "Odin 3",
            "Retroid Pocket Nova" to "Pocket Nova",
            "Pixel 9" to "Pixel 9",
            " " to "handheld"
        ).forEach { (model, name) -> assertEquals(name, DeviceNames.friendly(model)) }
    }
}
