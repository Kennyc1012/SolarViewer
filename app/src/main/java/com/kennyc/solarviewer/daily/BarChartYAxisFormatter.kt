package com.kennyc.solarviewer.daily

import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.formatter.IAxisValueFormatter
import kotlin.math.abs

class BarChartYAxisFormatter : IAxisValueFormatter {
    override fun getFormattedValue(value: Float, axis: AxisBase): String = abs(value.toInt()).toString() + "wH"
}