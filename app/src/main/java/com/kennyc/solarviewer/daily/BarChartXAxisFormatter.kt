package com.kennyc.solarviewer.daily

import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.formatter.IAxisValueFormatter
import java.text.SimpleDateFormat
import java.util.*

class BarChartXAxisFormatter(private val times: List<Date>) : IAxisValueFormatter {

    private val formatter = SimpleDateFormat("ha", Locale.getDefault()).apply {
        timeZone = TimeZone.getDefault()
    }

    override fun getFormattedValue(value: Float, axis: AxisBase): String {
        if (times.isEmpty()) return ""

        return times[value.toInt()].let { formatter.format(it) }
    }
}