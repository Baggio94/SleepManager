package com.med.sleepmanager.rules

/** The name printed on the box, not the one the firmware reports. */
object DeviceNames {
    /** Consoles whose model is only a factory code. */
    private val factoryCodes = mapOf("GT78-VN" to "KONKR Pocket Advance")

    private val brand = Regex("(?i)^(ayn|retroid|anbernic|ayaneo|mangmi)\\s+")
    private val odin = Regex("(?i)^odin(\\d)")

    /** "Odin 3", not "AYN Odin3". */
    fun friendly(model: String): String {
        val name = model.trim()
        return factoryCodes[name.uppercase()]
            ?: name.replace(brand, "").replace(odin, "Odin $1").ifBlank { "handheld" }
    }
}
