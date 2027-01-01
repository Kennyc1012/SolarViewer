package com.kennyc.solarviewer.daily

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.kennyc.solarviewer.R
import com.kennyc.solarviewer.data.model.ConsumptionStats
import com.kennyc.solarviewer.data.model.ProductionStats
import com.kennyc.solarviewer.data.model.SolarGraphData
import com.kennyc.solarviewer.ui.AppTheme
import com.kennyc.solarviewer.ui.Aurora_Outline
import com.kennyc.solarviewer.ui.Aurora_Surface_High
import com.kennyc.solarviewer.ui.Aurora_Text_Muted
import com.kennyc.solarviewer.ui.Consumption
import com.kennyc.solarviewer.ui.Error
import com.kennyc.solarviewer.ui.Exported
import com.kennyc.solarviewer.ui.Loading
import com.kennyc.solarviewer.ui.Production
import com.kennyc.solarviewer.ui.RefreshLifecycle
import com.kennyc.solarviewer.utils.ContentState
import com.kennyc.solarviewer.utils.ErrorState
import com.kennyc.solarviewer.utils.UiState
import com.kennyc.solarviewer.utils.asKilowatt
import com.kennyc.solarviewer.utils.asKilowattString
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

//region Header and legend
/** Shows the whole day, or [selected] when an hour is tapped. */
@Composable
private fun DailyHeader(
        hours: List<SolarGraphData>,
        selected: SolarGraphData?,
        modifier: Modifier = Modifier
) {
    val consumed = selected?.consumed ?: hours.sumOf { it.consumed }
    val produced = (selected?.produced ?: hours.sumOf { it.produced }).asKilowattString()

    Column(modifier = modifier) {
        Text(
                text = stringResource(R.string.daily_used, consumed.asKilowattString()),
                style = MaterialTheme.typography.headlineMedium
        )
        Text(
                text = if (selected == null) {
                    stringResource(R.string.daily_produced, produced)
                } else {
                    val formatter = DateTimeFormatter.ofPattern("h:mma", Locale.getDefault())
                    val start = LocalTime.of(selected.hour, 0)
                    stringResource(
                            R.string.daily_produced_between,
                            produced,
                            start.format(formatter),
                            start.plusHours(1).format(formatter)
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyLegend(
        hours: List<SolarGraphData>,
        selected: SolarGraphData?,
        modifier: Modifier = Modifier
) {
    val solarUsed = selected?.solarUsed ?: hours.sumOf { it.solarUsed }
    val imported = selected?.imported ?: hours.sumOf { it.imported }
    val exported = selected?.exported ?: hours.sumOf { it.exported }

    FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LegendItem(Production, stringResource(R.string.daily_legend_solar, solarUsed.asKilowattString()))
        LegendItem(Consumption, stringResource(R.string.daily_legend_imported, imported.asKilowattString()))
        LegendItem(Exported, stringResource(R.string.daily_legend_exported, exported.asKilowattString()))
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(2.dp)))
        Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
//endregion

//region BarChart
@Composable
private fun BarGraph(
        hours: List<SolarGraphData>,
        modifier: Modifier = Modifier,
        hourSelected: (SolarGraphData?) -> Unit = {}
) {
    // The factory only runs once, so new data needs a new chart
    key(hours) {
        AndroidView(modifier = modifier,
                factory = { context ->
                    BarChart(context).apply {
                        val labelColor = Aurora_Text_Muted.toArgb()
                        description.isEnabled = false
                        legend.isEnabled = false
                        axisRight.isEnabled = false
                        isPinchZoomEnabled = false
                        isScaleEnabled = false
                        isTouchEnabled = true
                        isHighlightFullBarEnabled = true

                        axisLeft.axisMinimum = 0f
                        axisLeft.textColor = labelColor
                        axisLeft.gridColor = Aurora_Surface_High.toArgb()
                        axisLeft.isDrawAxisLineEnabled = false
                        axisLeft.valueFormatter = BarChartYAxisFormatter()

                        xAxis.position = XAxis.XAxisPosition.BOTTOM
                        xAxis.textColor = labelColor
                        xAxis.axisLineColor = Aurora_Outline.toArgb()
                        xAxis.isDrawGridLinesEnabled = false
                        xAxis.granularity = 1f
                        xAxis.labelCount = hours.size
                        xAxis.valueFormatter = BarChartXAxisFormatter()

                        data = BarData(createDataSet(hours)).apply { barWidth = 0.8f }
                        onChartValueSelectedListener = createBarListener(hours, hourSelected)
                        invalidate()
                    }
                })
    }
}

private fun createDataSet(hours: List<SolarGraphData>): BarDataSet<Int> {
    val entries = hours.map {
        val stack = listOf(it.solarUsed, it.imported, it.exported).map { wh -> wh.asKilowatt().toFloat() }
        BarEntry(it.hour.toFloat(), stack, data = it.hour)
    }

    return BarDataSet(entries, "").apply {
        colors = listOf(Production.toArgb(), Consumption.toArgb(), Exported.toArgb())
        highlightColor = Color.White.toArgb()
        isDrawValuesEnabled = false
    }
}

private fun createBarListener(
        hours: List<SolarGraphData>,
        hourSelected: (SolarGraphData?) -> Unit
): OnChartValueSelectedListener {
    return object : OnChartValueSelectedListener {
        override fun onNothingSelected() {
            hourSelected(null)
        }

        override fun onValueSelected(e: Entry<*>, h: Highlight) {
            // Hours without readings, such as the rest of today, keep showing the day's totals
            hourSelected(hours.getOrNull(e.x.toInt())?.takeIf { it.consumed > 0 || it.produced > 0 })
        }
    }
}
//endregion

@Composable
fun DailyScreen(viewModel: DailyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selectedHour by viewModel.selectedHour.collectAsStateWithLifecycle()
    val refresh = { viewModel.refresh() }
    RefreshLifecycle(onRefresh = refresh)

    DailyScreenUi(
            state = state,
            selectedHour = selectedHour,
            refresh = refresh) {
        viewModel.setSelectedHour(it)
    }
}

@Composable
private fun DailyScreenUi(
        state: UiState,
        selectedHour: SolarGraphData?,
        refresh: () -> Unit = {},
        hourSelected: (SolarGraphData?) -> Unit = {}
) {
    when (state) {
        is ContentState<*> -> {
            require(state.item is List<*>)
            @Suppress("UNCHECKED_CAST")
            val hours = state.item as List<SolarGraphData>
            Column(
                    modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 16.dp)
            ) {
                DailyHeader(hours, selectedHour, Modifier.padding(horizontal = 16.dp))
                BarGraph(
                        hours,
                        Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 8.dp),
                        hourSelected
                )
                DailyLegend(hours, selectedHour, Modifier.padding(horizontal = 16.dp))
            }
        }

        is ErrorState -> {
            Error(state.error) {
                refresh.invoke()
            }
        }

        else -> Loading()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A1220)
@Composable
private fun PreviewDailyScreen() {
    val hours = remember {
        val midnight = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
        val used = listOf(
                796, 1113, 593, 647, 619, 232, 237, 186, 175, 164, 226, 226,
                403, 872, 701, 171, 211, 237, 236, 207, 295, 889, 1100, 974,
                226, 199, 186, 193, 193, 189, 535, 933, 466, 134, 178, 150
        )
        val solar = List(29) { 0 } + listOf(10, 80, 181, 261, 307, 339, 371)
        groupByHour(
                used.mapIndexed { i, wh -> ConsumptionStats(midnight + (i + 1) * 900, wh) },
                solar.mapIndexed { i, wh -> ProductionStats(midnight + (i + 1) * 900, wh) }
        )
    }
    var selected by remember { mutableStateOf<SolarGraphData?>(null) }
    AppTheme {
        DailyScreenUi(ContentState(hours), selected) { selected = it }
    }
}
