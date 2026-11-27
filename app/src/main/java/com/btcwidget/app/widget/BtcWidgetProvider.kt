package com.btcwidget.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BtcWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        BtcRefreshScheduler.scheduleNextRefresh(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            BtcWidgetUpdater.renderWidget(context, appWidgetManager, appWidgetId)
        }
        BtcRefreshScheduler.scheduleNextRefresh(context)
        triggerAsyncFetch(context, showLoadingState = false)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        BtcWidgetUpdater.renderWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        BtcRefreshScheduler.cancelScheduledRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_AUTO_REFRESH -> {
                if (BtcRefreshScheduler.hasActiveWidgets(context)) {
                    triggerAsyncFetch(context, showLoadingState = false)
                } else {
                    BtcRefreshScheduler.cancelScheduledRefresh(context)
                }
            }
            ACTION_MANUAL_REFRESH -> {
                triggerAsyncFetch(context, showLoadingState = true)
            }
        }
    }

    private fun triggerAsyncFetch(context: Context, showLoadingState: Boolean) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                BtcWidgetUpdater.fetchAndUpdateAll(appContext, showLoadingState = showLoadingState)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_AUTO_REFRESH = "com.btcwidget.app.ACTION_AUTO_REFRESH"
        const val ACTION_MANUAL_REFRESH = "com.btcwidget.app.ACTION_MANUAL_REFRESH"

        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
