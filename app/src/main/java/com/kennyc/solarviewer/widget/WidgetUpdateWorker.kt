package com.kennyc.solarviewer.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kennyc.solarviewer.data.AuthManager
import com.kennyc.solarviewer.data.AuthState
import com.kennyc.solarviewer.data.Clock
import com.kennyc.solarviewer.data.LocalSettings
import com.kennyc.solarviewer.data.Logger
import com.kennyc.solarviewer.data.SolarRepository
import com.kennyc.solarviewer.data.model.SolarSystemReport
import com.kennyc.solarviewer.utils.findCurrentSystem
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import java.time.ZonedDateTime
import java.util.Date
import java.util.concurrent.TimeUnit

private const val TAG = "WidgetUpdateWorker"
private const val WORK_PERIODIC = "widget_update_periodic"
private const val WORK_NOW = "widget_update_now"

// Updates run at 12AM, 3AM, 6AM and so on. Each costs two Enphase API calls, so this is up to 496 of the
// 1,000 a month the free plan allows. The rest is for opening the app and manual refreshes.
private const val UPDATE_INTERVAL_HOURS = 3

// Enphase has new readings every 15 minutes, so updating sooner would waste calls
private val MIN_AGE = TimeUnit.MINUTES.toMillis(15)

// A new day has few or no readings at first, so show the final totals of the previous day until then
private val NEW_DAY_DELAY = TimeUnit.HOURS.toMillis(1)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetStateStore(): WidgetStateStore
    fun solarRepository(): SolarRepository
    fun authManager(): AuthManager
    fun localSettings(): LocalSettings
    fun clock(): Clock
    fun logger(): Logger
}

fun Context.widgetEntryPoint(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

class WidgetUpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val deps = context.widgetEntryPoint()

    override suspend fun doWork(): Result {
        // Set the next time on every run, as the periodic interval alone would drift
        schedule(applicationContext)

        val store = deps.widgetStateStore()
        store.load()
        val report = if (isSignedIn() && isOutdated(store.state.value.fetchedAt)) {
            fetchReport()
        } else {
            null
        }

        // Checked again as the session may have been found to be expired while fetching
        if (isSignedIn()) store.showReport(report) else store.showSignedOut()

        // Failures wait for the next update instead of retrying, to stay within the API limits
        return Result.success()
    }

    private fun isOutdated(fetchedAt: Long): Boolean =
        deps.clock().currentTime() - fetchedAt >= MIN_AGE

    private suspend fun isSignedIn(): Boolean {
        val authManager = deps.authManager()
        authManager.refreshAuthState()
        return authManager.state.value == AuthState.Authorized
    }

    private suspend fun fetchReport(): SolarSystemReport? = try {
        val repo = deps.solarRepository()
        val clock = deps.clock()
        val today = clock.midnight(clock.currentDate())
        val isNewDay = clock.currentTime() - today < NEW_DAY_DELAY
        val start = if (isNewDay) clock.midnight(Date(today - 1)) else today
        val end = if (isNewDay) today else null
        repo.findCurrentSystem(deps.localSettings())?.let { repo.getSystemReport(it, start, end) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        deps.logger().w(TAG, "Unable to update widget: $e")
        null
    }

    companion object {
        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(
                UPDATE_INTERVAL_HOURS.toLong(), TimeUnit.HOURS
            )
                .setNextScheduleTimeOverride(nextUpdateTime(ZonedDateTime.now()))
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        private fun nextUpdateTime(now: ZonedDateTime): Long {
            val hour = (now.hour / UPDATE_INTERVAL_HOURS + 1) * UPDATE_INTERVAL_HOURS
            val date = now.toLocalDate()
            val next = if (hour < 24) date.atTime(hour, 0) else date.plusDays(1).atStartOfDay()
            return next.atZone(now.zone).toInstant().toEpochMilli()
        }

        fun updateNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NOW, ExistingWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).run {
                cancelUniqueWork(WORK_PERIODIC)
                cancelUniqueWork(WORK_NOW)
            }
        }
    }
}
