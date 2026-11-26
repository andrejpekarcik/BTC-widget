package com.btcwidget.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.btcwidget.app.data.BtcWidgetPrefs
import java.util.concurrent.TimeUnit

object BtcRefreshScheduler {

    private const val ALARM_REQUEST_CODE = 42001
    private const val WORK_WATCHDOG_NAME = "btc_widget_watchdog_work"

    fun hasActiveWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, BtcWidgetProvider::class.java))
        return ids.isNotEmpty()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun scheduleNextRefresh(context: Context, overrideMinutes: Int? = null) {
        val appContext = context.applicationContext
        if (!hasActiveWidgets(appContext)) {
            cancelScheduledRefresh(appContext)
            return
        }

        val intervalMinutes = (overrideMinutes ?: BtcWidgetPrefs(appContext).getRefreshIntervalMinutes())
            .coerceIn(BtcWidgetPrefs.MIN_REFRESH_MINUTES, BtcWidgetPrefs.MAX_REFRESH_MINUTES)

        val delayMs = intervalMinutes * 60_000L
        val triggerAtElapsed = SystemClock.elapsedRealtime() + delayMs

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildAlarmPendingIntent(appContext)

        alarmManager.cancel(pendingIntent)

        val scheduledExact = if (canScheduleExactAlarms(appContext)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
                true
            } catch (_: SecurityException) {
                false
            }
        } else {
            false
        }

        if (!scheduledExact) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsed,
                pendingIntent,
            )
        }

        ensureWatchdogWorker(appContext)
    }

    fun cancelScheduledRefresh(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildAlarmPendingIntent(appContext))
        WorkManager.getInstance(appContext).cancelUniqueWork(WORK_WATCHDOG_NAME)
    }

    private fun ensureWatchdogWorker(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val watchdogRequest = PeriodicWorkRequestBuilder<BtcWatchdogWorker>(
            15L,
            TimeUnit.MINUTES,
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_WATCHDOG_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            watchdogRequest,
        )
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BtcWidgetProvider::class.java).apply {
            action = BtcWidgetProvider.ACTION_AUTO_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
