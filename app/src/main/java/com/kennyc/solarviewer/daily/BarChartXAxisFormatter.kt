package com.kennyc.solarviewer.daily

import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.formatter.IAxisValueFormatter
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.*

/** Labels every sixth hour: 12AM, 6AM, 12PM and 6PM */
class BarChartXAxisFormatter : IAxisValueFormatter {

    private val formatter = DateTimeFormatter.ofPattern("ha", Locale.getDefault())

    override fun getFormattedValue(value: Float, axis: AxisBase): String {
        val hour = value.toInt()
        return if (hour in 0..23 && hour % 6 == 0) LocalTime.of(hour, 0).format(formatter) else ""
    }
}
