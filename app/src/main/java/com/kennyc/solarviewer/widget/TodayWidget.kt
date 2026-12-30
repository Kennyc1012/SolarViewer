package com.kennyc.solarviewer.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kennyc.solarviewer.MainActivityCompose
import com.kennyc.solarviewer.R
import com.kennyc.solarviewer.data.model.SolarSystemReport
import com.kennyc.solarviewer.ui.AuroraColorScheme
import com.kennyc.solarviewer.ui.Aurora_Surface
import com.kennyc.solarviewer.ui.Consumption
import com.kennyc.solarviewer.ui.Exported
import com.kennyc.solarviewer.ui.Production
import com.kennyc.solarviewer.utils.asKilowatt
import java.text.DecimalFormat
import java.util.Date

private const val RING_STROKE_FRACTION = 0.09f

private val widgetColors = ColorProviders(AuroraColorScheme)

class TodayWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.widgetEntryPoint().widgetStateStore()
        store.load()
        provideContent {
            val state by store.state.collectAsState()
            GlanceTheme(colors = widgetColors) { TodayContent(state) }
        }
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) = WidgetUpdateWorker.updateNow(context)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TodayContent(state: WidgetState) {
    Scaffold(
        modifier = GlanceModifier.clickable(actionStartActivity<MainActivityCompose>()),
        backgroundColor = ColorProvider(Aurora_Surface),
        horizontalPadding = 16.dp
    ) {
        val report = state.report
        when {
            !state.signedIn -> Message(R.string.widget_signed_out)
            report == null -> Message(R.string.widget_no_data)
            else -> Report(report)
        }
    }
}

@Composable
private fun Message(@StringRes text: Int) {
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = LocalContext.current.getString(text),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
private fun Report(report: SolarSystemReport) {
    val ringSize = (LocalSize.current.height - 24.dp).coerceIn(80.dp, 120.dp)
    Row(
        modifier = GlanceModifier.fillMaxSize().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Ring(report, ringSize)
        Spacer(GlanceModifier.width(16.dp))
        Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
            val row = GlanceModifier.fillMaxWidth().defaultWeight()
            Stat(
                R.drawable.ic_wb_sunny_24, ColorProvider(Production),
                R.string.widget_solar, report.productionInWatts.asKwh(), row
            )
            Stat(
                R.drawable.ic_export_power_24, ColorProvider(Exported),
                R.string.widget_exported, report.exportedInWatts.asKwh(), row
            )
            Stat(
                R.drawable.ic_flash_on_24, ColorProvider(Consumption),
                R.string.widget_imported, report.importedInWatts.asKwh(), row
            )
            Spacer(
                GlanceModifier.fillMaxWidth().height(1.dp)
                    .background(GlanceTheme.colors.outline)
            )
            Stat(
                if (report.isNetPositive) R.drawable.ic_arrow_top_right_24 else R.drawable.ic_arrow_bottom_left_24,
                GlanceTheme.colors.tertiary,
                R.string.widget_net,
                (if (report.isNetPositive) "+" else "") + report.netEnergy.asKwh(),
                row,
                FontWeight.Bold
            )
            Footer(report.lastReported, row)
        }
    }
}

@Composable
private fun Ring(report: SolarSystemReport, size: Dp) {
    val context = LocalContext.current
    val sizePx = (size.value * context.resources.displayMetrics.density).toInt()
    val used = report.consumptionInWatts.asKwh()
    Box(modifier = GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(ringBitmap(sizePx, report.solarFraction())),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize()
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = used,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = context.getString(R.string.widget_used),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Stat(
    @DrawableRes icon: Int,
    iconColor: ColorProvider,
    @StringRes label: Int,
    value: String,
    modifier: GlanceModifier,
    weight: FontWeight = FontWeight.Normal
) {
    val style = TextStyle(
        color = GlanceTheme.colors.onSurface,
        fontSize = 13.sp,
        fontWeight = weight
    )
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconColor),
            modifier = GlanceModifier.size(16.dp)
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = LocalContext.current.getString(label),
            style = style,
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        Text(text = value, style = style, maxLines = 1)
    }
}

@Composable
private fun Footer(lastReported: Date, modifier: GlanceModifier) {
    val context = LocalContext.current
    // Only today's readings can go without a date. A reading at 12AM is the last one of the previous day.
    val dateFlags = if (DateUtils.isToday(lastReported.time - 1)) {
        0
    } else {
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    }
    val time = DateUtils.formatDateTime(
        context, lastReported.time, DateUtils.FORMAT_SHOW_TIME or dateFlags
    )
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = context.getString(R.string.widget_as_of, time),
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        Box(
            modifier = GlanceModifier.width(48.dp).fillMaxHeight()
                .clickable(actionRunCallback<RefreshAction>()),
            contentAlignment = Alignment.CenterEnd
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh_24),
                contentDescription = context.getString(R.string.widget_refresh),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                modifier = GlanceModifier.size(16.dp)
            )
        }
    }
}

/** How much of the energy used came straight from solar, from 0 to 1. */
private fun SolarSystemReport.solarFraction(): Float {
    if (consumptionInWatts <= 0) return 0f
    val solarUsed = productionInWatts - exportedInWatts
    return (solarUsed.toFloat() / consumptionInWatts).coerceIn(0f, 1f)
}

private fun Int.asKwh(): String = DecimalFormat("0.##").format(asKilowatt())

// Widgets can't draw arcs, so the ring has to be an image
private fun ringBitmap(sizePx: Int, solarFraction: Float): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val stroke = sizePx * RING_STROKE_FRACTION
    val inset = stroke / 2f
    val end = sizePx - inset

    fun drawArc(color: Color, sweep: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = color.toArgb()
        }
        canvas.drawArc(inset, inset, end, end, 270f, sweep, false, paint)
    }

    drawArc(Consumption, 360f)
    drawArc(Production, 360f * solarFraction)
    return bitmap
}
