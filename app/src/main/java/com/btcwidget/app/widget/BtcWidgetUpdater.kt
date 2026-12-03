package com.btcwidget.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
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

    private const val COMPACT_WIDTH_THRESHOLD_DP = 110
    private const val FULL_WIDTH_THRESHOLD_DP = 215
    private const val FULL_HEIGHT_THRESHOLD_DP = 115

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
        optionsOverride: Bundle? = null,
    ) {
        val prefs = BtcWidgetPrefs(context)
        val quote = prefs.getLastQuote()
        val lastError = prefs.getLastError()
        val isRefreshing = prefs.isRefreshing()
        val intervalMinutes = prefs.getRefreshIntervalMinutes()
        val showDecimals = prefs.getShowDecimals()

        val options = optionsOverride ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
        val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
            .coerceAtLeast(40)
        val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 72)
            .coerceAtLeast(40)

        val compactContentWidthDp = if (minWidthDp < COMPACT_WIDTH_THRESHOLD_DP) {
            (minWidthDp - 12).coerceAtLeast(36).toFloat()
        } else {
            60f
        }
        val mediumContentWidthDp = if (minWidthDp in COMPACT_WIDTH_THRESHOLD_DP until FULL_WIDTH_THRESHOLD_DP) {
            (minWidthDp - 24).coerceAtLeast(96).toFloat()
        } else {
            148f
        }
        val fullContentWidthDp = (minWidthDp.coerceAtLeast(FULL_WIDTH_THRESHOLD_DP) - 24)
            .coerceAtLeast(168)
            .toFloat()

        val configPendingIntent = buildConfigPendingIntent(context, appWidgetId)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val compactViews = buildCompactRemoteViews(
                context = context,
                quote = quote,
                isRefreshing = isRefreshing,
                contentWidthDp = compactContentWidthDp,
                configPendingIntent = configPendingIntent,
            )
            val mediumViews = buildStandardRemoteViews(
                context = context,
                appWidgetId = appWidgetId,
                quote = quote,
                lastError = lastError,
                isRefreshing = isRefreshing,
                intervalMinutes = intervalMinutes,
                showDecimals = showDecimals,
                showBottomRow = false,
                contentWidthDp = mediumContentWidthDp,
                configPendingIntent = configPendingIntent,
            )
            val fullViews = buildStandardRemoteViews(
                context = context,
                appWidgetId = appWidgetId,
                quote = quote,
                lastError = lastError,
                isRefreshing = isRefreshing,
                intervalMinutes = intervalMinutes,
                showDecimals = showDecimals,
                showBottomRow = true,
                contentWidthDp = fullContentWidthDp,
                configPendingIntent = configPendingIntent,
            )
            val responsiveViews = RemoteViews(
                mapOf(
                    SizeF(40f, 40f) to compactViews,
                    SizeF(COMPACT_WIDTH_THRESHOLD_DP.toFloat(), 40f) to mediumViews,
                    SizeF(FULL_WIDTH_THRESHOLD_DP.toFloat(), 40f) to fullViews,
                    SizeF(COMPACT_WIDTH_THRESHOLD_DP.toFloat(), FULL_HEIGHT_THRESHOLD_DP.toFloat()) to fullViews,
                ),
            )
            appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
        } else {
            val views = when {
                minWidthDp < COMPACT_WIDTH_THRESHOLD_DP -> buildCompactRemoteViews(
                    context = context,
                    quote = quote,
                    isRefreshing = isRefreshing,
                    contentWidthDp = compactContentWidthDp,
                    configPendingIntent = configPendingIntent,
                )
                minWidthDp < FULL_WIDTH_THRESHOLD_DP && minHeightDp < FULL_HEIGHT_THRESHOLD_DP ->
                    buildStandardRemoteViews(
                        context = context,
                        appWidgetId = appWidgetId,
                        quote = quote,
                        lastError = lastError,
                        isRefreshing = isRefreshing,
                        intervalMinutes = intervalMinutes,
                        showDecimals = showDecimals,
                        showBottomRow = false,
                        contentWidthDp = mediumContentWidthDp,
                        configPendingIntent = configPendingIntent,
                    )
                else -> buildStandardRemoteViews(
                    context = context,
                    appWidgetId = appWidgetId,
                    quote = quote,
                    lastError = lastError,
                    isRefreshing = isRefreshing,
                    intervalMinutes = intervalMinutes,
                    showDecimals = showDecimals,
                    showBottomRow = true,
                    contentWidthDp = fullContentWidthDp,
                    configPendingIntent = configPendingIntent,
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun buildCompactRemoteViews(
        context: Context,
        quote: BtcQuote?,
        isRefreshing: Boolean,
        contentWidthDp: Float,
        configPendingIntent: PendingIntent,
    ): RemoteViews {
        val primaryColor = ContextCompat.getColor(context, R.color.widget_text_primary)
        val views = RemoteViews(context.packageName, R.layout.widget_btc_price_compact)

        val compactText = when {
            quote != null -> PriceFormatter.formatCompactUsdPrice(quote.priceUsd)
            isRefreshing -> "..."
            else -> "--"
        }

        views.setImageViewBitmap(
            R.id.iv_compact_price,
            PixeloidTextRenderer.render(
                context = context,
                text = compactText,
                font = PixeloidFont.SANS_BOLD,
                textSizeDp = 22f,
                color = primaryColor,
                maxWidthDp = contentWidthDp,
                minTextSizeDp = 11f,
            ),
        )
        views.setContentDescription(R.id.iv_compact_price, compactText)
        views.setOnClickPendingIntent(R.id.widget_compact_root, configPendingIntent)
        return views
    }

    private fun buildStandardRemoteViews(
        context: Context,
        appWidgetId: Int,
        quote: BtcQuote?,
        lastError: String?,
        isRefreshing: Boolean,
        intervalMinutes: Int,
        showDecimals: Boolean,
        showBottomRow: Boolean,
        contentWidthDp: Float,
        configPendingIntent: PendingIntent,
    ): RemoteViews {
        val whiteColor = ContextCompat.getColor(context, R.color.white)
        val primaryColor = ContextCompat.getColor(context, R.color.widget_text_primary)
        val secondaryColor = ContextCompat.getColor(context, R.color.widget_text_secondary)
        val orangeColor = ContextCompat.getColor(context, R.color.btc_orange)

        val views = RemoteViews(context.packageName, R.layout.widget_btc_price)

        // Header: Bitcoin glyph + pair + interval pill rendered in Pixeloid
        views.setImageViewBitmap(
            R.id.iv_btc_badge,
            PixeloidTextRenderer.render(
                context = context,
                text = context.getString(R.string.btc_symbol_glyph),
                font = PixeloidFont.SANS_BOLD,
                textSizeDp = 13f,
                color = whiteColor,
            ),
        )

        val pairText = context.getString(R.string.btc_usd_pair)
        views.setImageViewBitmap(
            R.id.iv_pair,
            PixeloidTextRenderer.render(
                context = context,
                text = pairText,
                font = PixeloidFont.SANS_BOLD,
                textSizeDp = 12f,
                color = primaryColor,
            ),
        )
        views.setContentDescription(R.id.iv_pair, pairText)

        val intervalText = PriceFormatter.formatIntervalShort(intervalMinutes)
        views.setImageViewBitmap(
            R.id.iv_interval,
            PixeloidTextRenderer.render(
                context = context,
                text = intervalText,
                font = PixeloidFont.MONO,
                textSizeDp = 10f,
                color = orangeColor,
            ),
        )
        views.setContentDescription(R.id.iv_interval, PriceFormatter.formatIntervalLong(intervalMinutes))

        // Main Price & optional 24h sparkline (shown on 3x1+ / 2x2+ alongside bottom row)
        if (quote != null) {
            val priceText = PriceFormatter.formatUsdPrice(quote.priceUsd, showDecimals)
            val willShowSparkline = showBottomRow && quote.historyPrices.size >= 2
            val priceMaxWidthDp = if (willShowSparkline) {
                ((contentWidthDp - 8f) * 0.5f).coerceAtLeast(72f)
            } else {
                contentWidthDp
            }

            val renderedPrice = PixeloidTextRenderer.renderWithMetrics(
                context = context,
                text = priceText,
                font = PixeloidFont.SANS_BOLD,
                textSizeDp = 24f,
                color = primaryColor,
                maxWidthDp = priceMaxWidthDp,
                minTextSizeDp = 12f,
            )
            views.setImageViewBitmap(R.id.iv_price, renderedPrice.bitmap)
            views.setContentDescription(R.id.iv_price, priceText)

            if (willShowSparkline) {
                val trendDelta = quote.changeUsd
                    ?: (quote.historyPrices.last() - quote.historyPrices.first())
                val sparkColorRes = when {
                    trendDelta > 0.0 -> R.color.btc_positive
                    trendDelta < 0.0 -> R.color.btc_negative
                    else -> R.color.widget_text_secondary
                }
                val sparkBitmap = SparklineRenderer.render(
                    context = context,
                    prices = quote.historyPrices,
                    widthPx = renderedPrice.bitmap.width,
                    totalHeightPx = renderedPrice.bitmap.height,
                    drawTopPx = renderedPrice.glyphTopPx,
                    drawBottomPx = renderedPrice.glyphBottomPx,
                    lineColor = ContextCompat.getColor(context, sparkColorRes),
                )
                if (sparkBitmap != null) {
                    views.setViewVisibility(R.id.iv_sparkline, View.VISIBLE)
                    views.setImageViewBitmap(R.id.iv_sparkline, sparkBitmap)
                } else {
                    views.setViewVisibility(R.id.iv_sparkline, View.GONE)
                }
            } else {
                views.setViewVisibility(R.id.iv_sparkline, View.GONE)
            }
        } else {
            val placeholder = if (isRefreshing) {
                context.getString(R.string.widget_loading)
            } else {
                context.getString(R.string.widget_no_price)
            }
            views.setImageViewBitmap(
                R.id.iv_price,
                PixeloidTextRenderer.render(
                    context = context,
                    text = placeholder,
                    font = PixeloidFont.SANS_BOLD,
                    textSizeDp = 20f,
                    color = primaryColor,
                    maxWidthDp = contentWidthDp,
                    minTextSizeDp = 12f,
                ),
            )
            views.setContentDescription(R.id.iv_price, placeholder)
            views.setViewVisibility(R.id.iv_sparkline, View.GONE)
        }

        // Bottom row: 24h change + Yahoo Finance timestamp (hidden at 2x1 so it never clips)
        if (!showBottomRow) {
            views.setViewVisibility(R.id.ll_bottom_row, View.GONE)
        } else {
            views.setViewVisibility(R.id.ll_bottom_row, View.VISIBLE)

            val changeText = if (quote != null) {
                PriceFormatter.formatChange(quote.changeUsd, quote.changePercent, showDecimals)
            } else {
                null
            }
            if (quote != null && changeText != null) {
                val changeColorRes = when {
                    (quote.changeUsd ?: 0.0) > 0.0 -> R.color.btc_positive
                    (quote.changeUsd ?: 0.0) < 0.0 -> R.color.btc_negative
                    else -> R.color.widget_text_secondary
                }
                val changeColor = ContextCompat.getColor(context, changeColorRes)
                views.setViewVisibility(R.id.iv_change, View.VISIBLE)
                views.setImageViewBitmap(
                    R.id.iv_change,
                    PixeloidTextRenderer.render(
                        context = context,
                        text = changeText,
                        font = PixeloidFont.MONO,
                        textSizeDp = 10.5f,
                        color = changeColor,
                        maxWidthDp = (contentWidthDp * 0.65f).coerceAtLeast(80f),
                        minTextSizeDp = 8.5f,
                    ),
                )
                views.setContentDescription(R.id.iv_change, changeText)
            } else {
                views.setViewVisibility(R.id.iv_change, View.GONE)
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
            views.setImageViewBitmap(
                R.id.iv_status,
                PixeloidTextRenderer.render(
                    context = context,
                    text = statusText,
                    font = PixeloidFont.MONO,
                    textSizeDp = 9.5f,
                    color = secondaryColor,
                    maxWidthDp = (contentWidthDp * 0.45f).coerceAtLeast(64f),
                    minTextSizeDp = 8f,
                ),
            )
            views.setContentDescription(R.id.iv_status, statusText)
        }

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
        views.setOnClickPendingIntent(R.id.btn_settings, configPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_root, configPendingIntent)

        return views
    }

    private fun buildConfigPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val configIntent = Intent(context, MainActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            widgetIdRequestCode(appWidgetId, 2),
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun widgetIdRequestCode(appWidgetId: Int, salt: Int): Int {
        return (appWidgetId * 31) + salt
    }
}
