package com.kennyc.solarviewer.daily

import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.formatter.IAxisValueFormatter
import java.text.DecimalFormat

class BarChartYAxisFormatter : IAxisValueFormatter {

    private val formatter = DecimalFormat("#.##")

    override fun getFormattedValue(value: Float, axis: AxisBase): String = formatter.format(value) + "kWh"
}
