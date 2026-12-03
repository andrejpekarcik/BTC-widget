package com.btcwidget.app.data

data class BtcQuote(
    val priceUsd: Double,
    val previousCloseUsd: Double?,
    val changeUsd: Double?,
    val changePercent: Double?,
    val marketTimeEpochSec: Long?,
    val fetchedAtEpochMs: Long,
    val currency: String = "USD",
    val historyPrices: List<Double> = emptyList(),
)
