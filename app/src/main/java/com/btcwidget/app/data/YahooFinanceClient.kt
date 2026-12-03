package com.btcwidget.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object YahooFinanceClient {

    private val ENDPOINTS = listOf(
        "https://query2.finance.yahoo.com/v8/finance/chart/BTC-USD?interval=15m&range=1d",
        "https://query1.finance.yahoo.com/v8/finance/chart/BTC-USD?interval=15m&range=1d",
    )

    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 4_000
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    suspend fun fetchBtcUsdQuote(): Result<BtcQuote> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (endpoint in ENDPOINTS) {
            try {
                val body = httpGet(endpoint)
                val quote = YahooFinanceParser.parse(body, System.currentTimeMillis())
                return@withContext Result.success(quote)
            } catch (e: Throwable) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IOException("Failed to fetch BTC-USD from Yahoo Finance"))
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }

        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val errBody = connection.errorStream?.bufferedReader()?.use { it.readText() }?.take(200)
                throw IOException("HTTP $code from Yahoo Finance${if (!errBody.isNullOrBlank()) ": $errBody" else ""}")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
