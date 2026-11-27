package com.btcwidget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class PriceFormatterTest {

    @Test
    fun formatsUsdPriceWithCommasAndTwoDecimals() {
        assertEquals("$96,450.25", PriceFormatter.formatUsdPrice(96450.25))
        assertEquals("$100,000.00", PriceFormatter.formatUsdPrice(100000.0))
        assertEquals("$0.50", PriceFormatter.formatUsdPrice(0.5))
    }

    @Test
    fun formatsUsdPriceWithoutDecimalsUsingHalfUpRounding() {
        assertEquals("$96,450", PriceFormatter.formatUsdPrice(96450.25, showDecimals = false))
        assertEquals("$96,451", PriceFormatter.formatUsdPrice(96450.50, showDecimals = false))
        assertEquals("$100,000", PriceFormatter.formatUsdPrice(100000.0, showDecimals = false))
        assertEquals("$1", PriceFormatter.formatUsdPrice(0.5, showDecimals = false))
    }

    @Test
    fun formatsPositiveNegativeZeroAndNullChanges() {
        assertEquals("▲ +$1,350.25 (+1.42%)", PriceFormatter.formatChange(1350.25, 1.42))
        assertEquals("▼ -$420.10 (-0.45%)", PriceFormatter.formatChange(-420.10, -0.45))
        assertEquals("$0.00 (0.00%)", PriceFormatter.formatChange(0.0, 0.0))
        assertNull(PriceFormatter.formatChange(null, 1.0))
        assertNull(PriceFormatter.formatChange(10.0, null))
    }

    @Test
    fun formatsChangesWithoutUsdDecimalsWhileKeepingPercentDecimals() {
        assertEquals("▲ +$1,351 (+1.42%)", PriceFormatter.formatChange(1350.60, 1.42, showDecimals = false))
        assertEquals("▼ -$420 (-0.45%)", PriceFormatter.formatChange(-420.10, -0.45, showDecimals = false))
        assertEquals("$0 (0.00%)", PriceFormatter.formatChange(0.0, 0.0, showDecimals = false))
    }

    @Test
    fun formatsIntervalsShortAndLong() {
        assertEquals("1m", PriceFormatter.formatIntervalShort(1))
        assertEquals("15m", PriceFormatter.formatIntervalShort(15))
        assertEquals("1h", PriceFormatter.formatIntervalShort(60))
        assertEquals("1h 30m", PriceFormatter.formatIntervalShort(90))

        assertEquals("Every 1 minute", PriceFormatter.formatIntervalLong(1))
        assertEquals("Every 5 minutes", PriceFormatter.formatIntervalLong(5))
        assertEquals("Every 1 hour", PriceFormatter.formatIntervalLong(60))
        assertEquals("Every 2 hours", PriceFormatter.formatIntervalLong(120))
        assertEquals("Every 1 hr 30 mins", PriceFormatter.formatIntervalLong(90))
    }

    @Test
    fun formatsClockTimeInUtc() {
        val epochMs = 1_732_550_405_000L // 2024-11-25 16:00:05 UTC
        val utc = ZoneId.of("UTC")
        assertEquals("16:00", PriceFormatter.formatClockTime(epochMs, includeSeconds = false, zoneId = utc))
        assertEquals("16:00:05", PriceFormatter.formatClockTime(epochMs, includeSeconds = true, zoneId = utc))
    }
}
