package com.btcwidget.app.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.btcwidget.app.data.BtcWidgetPrefs

/**
 * Periodic safety-net worker (every 15 minutes) that recovers the 1-minute AlarmManager chain
 * if the OS clears alarms or delays execution during deep Doze.
 */
class BtcWatchdogWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!BtcRefreshScheduler.hasActiveWidgets(applicationContext)) {
            BtcRefreshScheduler.cancelScheduledRefresh(applicationContext)
            return Result.success()
        }

        val prefs = BtcWidgetPrefs(applicationContext)
        val intervalMs = prefs.getRefreshIntervalMinutes() * 60_000L
        val lastQuote = prefs.getLastQuote()
        val now = System.currentTimeMillis()
        val isStale = lastQuote == null || (now - lastQuote.fetchedAtEpochMs) >= intervalMs

        if (isStale) {
            BtcWidgetUpdater.fetchAndUpdateAll(applicationContext, showLoadingState = false)
        } else {
            BtcRefreshScheduler.scheduleNextRefresh(applicationContext)
        }

        return Result.success()
    }
}
