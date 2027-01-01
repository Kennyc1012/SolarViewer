package com.kennyc.solarviewer.data.model

/** Where the energy went, in watt hours, during one [hour] (0-23) of the day. */
data class SolarGraphData(
    val hour: Int,
    val solarUsed: Int = 0,
    val imported: Int = 0,
    val exported: Int = 0
) {
    val consumed: Int get() = solarUsed + imported

    val produced: Int get() = solarUsed + exported
}
