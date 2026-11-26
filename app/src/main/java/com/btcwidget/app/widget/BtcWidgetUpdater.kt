package com.btcwidget.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.btcwidget.app.R
import com.btcwidget.app.data.BtcQuote
import com.btcwidget.app.data.BtcWidgetPrefs
import com.btcwidget.app.data.PriceFormatter
import com.btcwidget.app.data.YahooFinanceClient
import com.btcwidget.app.ui.MainActivity

object BtcWidgetUpdater {

    suspend fun fetchAndUpdateAll(
        context: Context,
        showLoadingState: Boolean = false,
    ): Result<BtcQuote> {
        val appContext = context.applicationContext
        val prefs = BtcWidgetPrefs(appContext)

        if (showLoadingState) {
            prefs.setRefreshing(true)
            renderAllWidgets(appContext)
        }

        val result = YahooFinanceClient.fetchBtcUsdQuote()
        result.fold(
            onSuccess = { quote ->
                prefs.saveQuote(quote)
            },
            onFailure = { error ->
                val message = error.message?.take(80) ?: "Network error"
                prefs.saveError(message)
            },
        )

        renderAllWidgets(appContext)
        BtcRefreshScheduler.scheduleNextRefresh(appContext)
        return result
    }

    fun renderAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val widgetIds = manager.getAppWidgetIds(ComponentName(appContext, BtcWidgetProvider::class.java))
        for (widgetId in widgetIds) {
            renderWidget(appContext, manager, widgetId)
        }
    }

    fun renderWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
    ) {
        val prefs = BtcWidgetPrefs(context)
        val quote = prefs.getLastQuote()
        val lastError = prefs.getLastError()
        val isRefreshing = prefs.isRefreshing()
        val intervalMinutes = prefs.getRefreshIntervalMinutes()

        val views = RemoteViews(context.packageName, R.layout.widget_btc_price)

        views.setTextViewText(R.id.tv_interval, PriceFormatter.formatIntervalShort(intervalMinutes))

        if (quote != null) {
            views.setTextViewText(R.id.tv_price, PriceFormatter.formatUsdPrice(quote.priceUsd))

            val changeText = PriceFormatter.formatChange(quote.changeUsd, quote.changePercent)
            if (changeText != null) {
                views.setViewVisibility(R.id.tv_change, View.VISIBLE)
                views.setTextViewText(R.id.tv_change, changeText)
                val changeColorRes = when {
                    (quote.changeUsd ?: 0.0) > 0.0 -> R.color.btc_positive
                    (quote.changeUsd ?: 0.0) < 0.0 -> R.color.btc_negative
                    else -> R.color.widget_text_secondary
                }
                views.setTextColor(R.id.tv_change, ContextCompat.getColor(context, changeColorRes))
            } else {
                views.setViewVisibility(R.id.tv_change, View.GONE)
            }
        } else {
            val placeholder = if (isRefreshing) {
                context.getString(R.string.widget_loading)
            } else {
                context.getString(R.string.widget_no_price)
            }
            views.setTextViewText(R.id.tv_price, placeholder)
            views.setViewVisibility(R.id.tv_change, View.GONE)
        }

        val statusText = when {
            isRefreshing -> context.getString(R.string.widget_status_refreshing)
            lastError != null && quote != null -> {
                val time = PriceFormatter.formatClockTime(quote.fetchedAtEpochMs)
                context.getString(R.string.widget_status_offline_cached, time)
            }
            lastError != null -> context.getString(R.string.widget_status_error)
            quote != null -> {
                val time = PriceFormatter.formatClockTime(quote.fetchedAtEpochMs)
                context.getString(R.string.widget_status_updated, time)
            }
            else -> context.getString(R.string.widget_source_label)
        }
        views.setTextViewText(R.id.tv_status, statusText)

        // Manual refresh button
        val refreshIntent = Intent(context, BtcWidgetProvider::class.java).apply {
            action = BtcWidgetProvider.ACTION_MANUAL_REFRESH
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val refreshPendingIntent = PendingIntent.getBroadcast(
            context,
            widgetIdRequestCode(appWidgetId, 1),
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.btn_refresh, refreshPendingIntent)

        // Settings button & widget body tap -> open configuration screen
        val configIntent = Intent(context, MainActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val configPendingIntent = PendingIntent.getActivity(
            context,
            widgetIdRequestCode(appWidgetId, 2),
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.btn_settings, configPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_root, configPendingIntent)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun widgetIdRequestCode(appWidgetId: Int, salt: Int): Int {
        return (appWidgetId * 31) + salt
    }
}
