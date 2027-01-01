package com.kennyc.solarviewer.daily

import com.kennyc.solarviewer.data.model.ConsumptionStats
import com.kennyc.solarviewer.data.model.ProductionStats
import com.kennyc.solarviewer.data.model.SolarGraphData
import java.time.Instant
import java.time.ZoneId
import kotlin.math.min

private const val HOURS_IN_DAY = 24

/**
 * Adds the 15 minute readings up into 24 hours. Solar use, imports and exports are worked out for
 * each reading before adding, the same as the Home totals, so an hour can have both.
 */
internal fun groupByHour(
    consumed: List<ConsumptionStats>,
    produced: List<ProductionStats>,
    zone: ZoneId = ZoneId.systemDefault()
): List<SolarGraphData> {
    val consumedByTime = consumed.associate { it.endingAtTS to it.powerConsumedInWh }
    val producedByTime = produced.associate { it.endingAtTS to it.powerCreatedInWh }
    val hours = MutableList(HOURS_IN_DAY) { SolarGraphData(it) }

    for (endingAt in consumedByTime.keys + producedByTime.keys) {
        val used = consumedByTime[endingAt] ?: 0
        val solar = producedByTime[endingAt] ?: 0
        val solarUsed = min(used, solar)
        // Readings are stamped with their end, so the one ending at 9:00 belongs to the 8:00 hour
        val hour = Instant.ofEpochSecond(endingAt - 1).atZone(zone).hour
        val total = hours[hour]
        hours[hour] = total.copy(
            solarUsed = total.solarUsed + solarUsed,
            imported = total.imported + used - solarUsed,
            exported = total.exported + solar - solarUsed
        )
    }

    return hours
}
