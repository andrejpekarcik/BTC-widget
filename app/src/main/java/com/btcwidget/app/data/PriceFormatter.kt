package com.btcwidget.app.data

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object PriceFormatter {

    private val shortTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val detailedTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

    fun formatUsdPrice(priceUsd: Double): String {
        val format = NumberFormat.getCurrencyInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return format.format(priceUsd)
    }

    fun formatChange(changeUsd: Double?, changePercent: Double?): String? {
        if (changeUsd == null || changePercent == null) return null
        if (!changeUsd.isFinite() || !changePercent.isFinite()) return null

        val usdFormat = NumberFormat.getCurrencyInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val absUsd = usdFormat.format(abs(changeUsd))
        val absPct = String.format(Locale.US, "%.2f%%", abs(changePercent))

        return when {
            changeUsd > 0.0 -> "▲ +$absUsd (+$absPct)"
            changeUsd < 0.0 -> "▼ -$absUsd (-$absPct)"
            else -> "$absUsd (0.00%)"
        }
    }

    fun formatIntervalShort(minutes: Int): String {
        val safe = minutes.coerceAtLeast(1)
        return when {
            safe < 60 -> "${safe}m"
            safe % 60 == 0 -> "${safe / 60}h"
            else -> "${safe / 60}h ${safe % 60}m"
        }
    }

    fun formatIntervalLong(minutes: Int): String {
        val safe = minutes.coerceAtLeast(1)
        return when {
            safe == 1 -> "Every 1 minute"
            safe < 60 -> "Every $safe minutes"
            safe == 60 -> "Every 1 hour"
            safe % 60 == 0 -> "Every ${safe / 60} hours"
            else -> {
                val hours = safe / 60
                val rem = safe % 60
                val hLabel = if (hours == 1) "1 hr" else "$hours hrs"
                val mLabel = if (rem == 1) "1 min" else "$rem mins"
                "Every $hLabel $mLabel"
            }
        }
    }

    fun formatClockTime(epochMs: Long, includeSeconds: Boolean = false, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val formatter = if (includeSeconds) detailedTimeFormatter else shortTimeFormatter
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(formatter)
    }
}
