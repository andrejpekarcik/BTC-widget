package com.btcwidget.app.widget

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val shouldReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED

        if (shouldReschedule && BtcRefreshScheduler.hasActiveWidgets(context)) {
            BtcWidgetUpdater.renderAllWidgets(context)
            BtcRefreshScheduler.scheduleNextRefresh(context)
        }
    }
}
