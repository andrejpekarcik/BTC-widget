package com.btcwidget.app.data

import org.json.JSONException
import org.json.JSONObject

object YahooFinanceParser {

    /**
     * Parses a Yahoo Finance v8 chart JSON payload for BTC-USD into a [BtcQuote].
     *
     * Expected structure:
     * {
     *   "chart": {
     *     "result": [
     *       {
     *         "meta": {
     *           "currency": "USD",
     *           "regularMarketPrice": 96450.25,
     *           "previousClose": 95100.00,
     *           "chartPreviousClose": 95100.00,
     *           "regularMarketTime": 1700000000
     *         },
     *         "indicators": { "quote": [ { "close": [ ... ] } ] }
     *       }
     *     ],
     *     "error": null
     *   }
     * }
     */
    fun parse(jsonBody: String, fetchedAtEpochMs: Long = System.currentTimeMillis()): BtcQuote {
        val root = try {
            JSONObject(jsonBody)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid JSON from Yahoo Finance", e)
        }

        val chart = root.optJSONObject("chart")
            ?: throw IllegalArgumentException("Missing 'chart' object in Yahoo Finance response")

        if (!chart.isNull("error")) {
            val errorObj = chart.optJSONObject("error")
            val code = errorObj?.optString("code").orEmpty()
            val description = errorObj?.optString("description").orEmpty()
            val detail = listOf(code, description).filter { it.isNotBlank() }.joinToString(": ")
            throw IllegalStateException(
                if (detail.isNotBlank()) "Yahoo Finance error ($detail)" else "Yahoo Finance returned an error"
            )
        }

        val results = chart.optJSONArray("result")
        if (results == null || results.length() == 0) {
            throw IllegalArgumentException("Yahoo Finance response contains no chart result")
        }

        val firstResult = results.optJSONObject(0)
            ?: throw IllegalArgumentException("Yahoo Finance chart result[0] is null")

        val meta = firstResult.optJSONObject("meta")
            ?: throw IllegalArgumentException("Missing 'meta' object in Yahoo Finance chart result")

        val closeHistory = extractCloseHistory(firstResult)

        val regularPrice = meta.optDouble("regularMarketPrice", Double.NaN)
        val priceUsd = if (regularPrice.isFinite() && regularPrice > 0.0) {
            regularPrice
        } else {
            closeHistory.lastOrNull()
                ?: throw IllegalArgumentException("Missing valid regularMarketPrice in Yahoo Finance response")
        }

        val historyPrices = when {
            closeHistory.isEmpty() -> emptyList()
            closeHistory.last() != priceUsd -> closeHistory + priceUsd
            else -> closeHistory
        }

        val prevCloseCandidate = meta.optDouble("previousClose", Double.NaN)
            .takeIf { it.isFinite() && it > 0.0 }
            ?: meta.optDouble("chartPreviousClose", Double.NaN)
                .takeIf { it.isFinite() && it > 0.0 }

        val changeUsd = prevCloseCandidate?.let { priceUsd - it }
        val changePercent = if (prevCloseCandidate != null && changeUsd != null) {
            (changeUsd / prevCloseCandidate) * 100.0
        } else {
            null
        }

        val marketTimeEpochSec = if (meta.has("regularMarketTime") && !meta.isNull("regularMarketTime")) {
            meta.optLong("regularMarketTime", -1L).takeIf { it > 0L }
        } else {
            null
        }

        val currency = meta.optString("currency", "USD").ifBlank { "USD" }

        return BtcQuote(
            priceUsd = priceUsd,
            previousCloseUsd = prevCloseCandidate,
            changeUsd = changeUsd,
            changePercent = changePercent,
            marketTimeEpochSec = marketTimeEpochSec,
            fetchedAtEpochMs = fetchedAtEpochMs,
            currency = currency,
            historyPrices = historyPrices,
        )
    }

    private fun extractCloseHistory(result: JSONObject): List<Double> {
        val indicators = result.optJSONObject("indicators") ?: return emptyList()
        val quotes = indicators.optJSONArray("quote") ?: return emptyList()
        if (quotes.length() == 0) return emptyList()
        val quote0 = quotes.optJSONObject(0) ?: return emptyList()
        val closes = quote0.optJSONArray("close") ?: return emptyList()
        val values = ArrayList<Double>(closes.length())
        for (i in 0 until closes.length()) {
            if (!closes.isNull(i)) {
                val value = closes.optDouble(i, Double.NaN)
                if (value.isFinite() && value > 0.0) {
                    values.add(value)
                }
            }
        }
        return values
    }
}
