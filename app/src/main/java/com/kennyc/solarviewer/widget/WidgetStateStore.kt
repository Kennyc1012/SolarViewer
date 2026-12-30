package com.kennyc.solarviewer.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.kennyc.solarviewer.data.Clock
import com.kennyc.solarviewer.data.LocalSettings
import com.kennyc.solarviewer.data.Logger
import com.kennyc.solarviewer.data.model.SolarSystemReport
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "WidgetStateStore"
private const val KEY_WIDGET_STATE = "KEY_WIDGET_STATE"

data class WidgetState(
    val signedIn: Boolean = true,
    val report: SolarSystemReport? = null,
    // When the report was last downloaded, 0 if never
    val fetchedAt: Long = 0L,
    // Changes on every update so the "as of" label is redrawn even when the report is the same
    val updatedAt: Long = 0L
)

/** Holds what the widget shows, saved to disk so it survives the app being closed. */
@Singleton
class WidgetStateStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: LocalSettings,
    private val clock: Clock,
    private val logger: Logger
) {
    private val mutex = Mutex()
    private var loaded = false

    private val _state = MutableStateFlow(WidgetState())
    val state: StateFlow<WidgetState> = _state.asStateFlow()

    suspend fun load() = mutex.withLock { loadLocked() }

    /** Shows [report], or keeps the previous one if null. */
    suspend fun showReport(report: SolarSystemReport?) = update {
        val now = clock.currentTime()
        if (report == null) {
            it.copy(signedIn = true, updatedAt = now)
        } else {
            WidgetState(signedIn = true, report = report, fetchedAt = now, updatedAt = now)
        }
    }

    suspend fun showSignedOut() = update { WidgetState(signedIn = false, updatedAt = clock.currentTime()) }

    private suspend fun update(transform: (WidgetState) -> WidgetState) {
        mutex.withLock {
            loadLocked()
            val new = transform(_state.value)
            _state.value = new
            try {
                settings.store(KEY_WIDGET_STATE, new.toJson())
            } catch (e: IOException) {
                logger.w(TAG, "Unable to save widget state: $e")
            }
        }
        TodayWidget().updateAll(context)
    }

    private suspend fun loadLocked() {
        if (loaded) return
        val json = settings.getStoredString(KEY_WIDGET_STATE, "")
        if (json.isNotEmpty()) {
            try {
                _state.value = json.toWidgetState()
            } catch (e: JSONException) {
                logger.w(TAG, "Ignoring unreadable widget state: $e")
            }
        }
        loaded = true
    }
}

private fun WidgetState.toJson(): String = JSONObject().apply {
    put("signedIn", signedIn)
    put("fetchedAt", fetchedAt)
    put("updatedAt", updatedAt)
    report?.let {
        put("report", JSONObject().apply {
            put("production", it.productionInWatts)
            put("consumption", it.consumptionInWatts)
            put("exported", it.exportedInWatts)
            put("imported", it.importedInWatts)
            put("lastReported", it.lastReported.time)
        })
    }
}.toString()

private fun String.toWidgetState(): WidgetState {
    val json = JSONObject(this)
    return WidgetState(
        signedIn = json.getBoolean("signedIn"),
        fetchedAt = json.optLong("fetchedAt"),
        updatedAt = json.getLong("updatedAt"),
        report = json.optJSONObject("report")?.let {
            SolarSystemReport(
                productionInWatts = it.getInt("production"),
                consumptionInWatts = it.getInt("consumption"),
                exportedInWatts = it.getInt("exported"),
                importedInWatts = it.getInt("imported"),
                lastReported = Date(it.getLong("lastReported"))
            )
        }
    )
}
