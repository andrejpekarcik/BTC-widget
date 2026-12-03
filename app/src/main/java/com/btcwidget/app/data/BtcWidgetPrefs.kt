package com.btcwidget.app.data

import android.content.Context
import android.content.SharedPreferences

class BtcWidgetPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRefreshIntervalMinutes(): Int {
        return prefs.getInt(KEY_REFRESH_INTERVAL_MINUTES, DEFAULT_REFRESH_MINUTES)
            .coerceIn(MIN_REFRESH_MINUTES, MAX_REFRESH_MINUTES)
    }

    fun setRefreshIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MIN_REFRESH_MINUTES, MAX_REFRESH_MINUTES)
        prefs.edit().putInt(KEY_REFRESH_INTERVAL_MINUTES, clamped).apply()
    }

    fun getShowDecimals(): Boolean {
        return prefs.getBoolean(KEY_SHOW_DECIMALS, DEFAULT_SHOW_DECIMALS)
    }

    fun setShowDecimals(showDecimals: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_DECIMALS, showDecimals).apply()
    }

    fun saveQuote(quote: BtcQuote) {
        val historyEncoded = quote.historyPrices
            .filter { it.isFinite() && it > 0.0 }
            .joinToString(",")
        prefs.edit()
            .putString(KEY_PRICE_USD, quote.priceUsd.toString())
            .putString(KEY_PREV_CLOSE_USD, quote.previousCloseUsd?.toString())
            .putString(KEY_CHANGE_USD, quote.changeUsd?.toString())
            .putString(KEY_CHANGE_PERCENT, quote.changePercent?.toString())
            .putLong(KEY_MARKET_TIME_SEC, quote.marketTimeEpochSec ?: -1L)
            .putLong(KEY_FETCHED_AT_MS, quote.fetchedAtEpochMs)
            .putString(KEY_CURRENCY, quote.currency)
            .putString(KEY_HISTORY_PRICES, historyEncoded)
            .remove(KEY_LAST_ERROR)
            .putBoolean(KEY_IS_REFRESHING, false)
            .apply()
    }

    fun getLastQuote(): BtcQuote? {
        val price = prefs.getString(KEY_PRICE_USD, null)?.toDoubleOrNull() ?: return null
        val prevClose = prefs.getString(KEY_PREV_CLOSE_USD, null)?.toDoubleOrNull()
        val changeUsd = prefs.getString(KEY_CHANGE_USD, null)?.toDoubleOrNull()
        val changePct = prefs.getString(KEY_CHANGE_PERCENT, null)?.toDoubleOrNull()
        val marketTime = prefs.getLong(KEY_MARKET_TIME_SEC, -1L).takeIf { it > 0L }
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT_MS, 0L)
        val currency = prefs.getString(KEY_CURRENCY, "USD") ?: "USD"
        val historyPrices = prefs.getString(KEY_HISTORY_PRICES, null)
            ?.split(",")
            ?.mapNotNull { it.toDoubleOrNull()?.takeIf { v -> v.isFinite() && v > 0.0 } }
            ?: emptyList()

        return BtcQuote(
            priceUsd = price,
            previousCloseUsd = prevClose,
            changeUsd = changeUsd,
            changePercent = changePct,
            marketTimeEpochSec = marketTime,
            fetchedAtEpochMs = fetchedAt,
            currency = currency,
            historyPrices = historyPrices,
        )
    }

    fun saveError(message: String) {
        prefs.edit()
            .putString(KEY_LAST_ERROR, message)
            .putBoolean(KEY_IS_REFRESHING, false)
            .apply()
    }

    fun getLastError(): String? = prefs.getString(KEY_LAST_ERROR, null)

    fun isRefreshing(): Boolean = prefs.getBoolean(KEY_IS_REFRESHING, false)

    fun setRefreshing(refreshing: Boolean) {
        prefs.edit().putBoolean(KEY_IS_REFRESHING, refreshing).apply()
    }

    companion object {
        private const val PREFS_NAME = "btc_price_widget_prefs"

        const val DEFAULT_REFRESH_MINUTES = 1
        const val MIN_REFRESH_MINUTES = 1
        const val MAX_REFRESH_MINUTES = 1440
        const val DEFAULT_SHOW_DECIMALS = true

        private const val KEY_REFRESH_INTERVAL_MINUTES = "refresh_interval_minutes"
        private const val KEY_SHOW_DECIMALS = "show_decimals"
        private const val KEY_PRICE_USD = "price_usd"
        private const val KEY_PREV_CLOSE_USD = "prev_close_usd"
        private const val KEY_CHANGE_USD = "change_usd"
        private const val KEY_CHANGE_PERCENT = "change_percent"
        private const val KEY_MARKET_TIME_SEC = "market_time_sec"
        private const val KEY_FETCHED_AT_MS = "fetched_at_ms"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_HISTORY_PRICES = "history_prices"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_IS_REFRESHING = "is_refreshing"
    }
}
