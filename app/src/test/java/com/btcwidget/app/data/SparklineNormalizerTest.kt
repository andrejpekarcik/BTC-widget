package com.btcwidget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparklineNormalizerTest {

    @Test
    fun returnsEmptyWhenFewerThanTwoValidPoints() {
        assertTrue(SparklineNormalizer.normalize(emptyList()).isEmpty())
        assertTrue(SparklineNormalizer.normalize(listOf(95000.0)).isEmpty())
        assertTrue(SparklineNormalizer.normalize(listOf(Double.NaN, -10.0, 95000.0)).isEmpty())
    }

    @Test
    fun normalizesPricesIntoZeroToOneRange() {
        val result = SparklineNormalizer.normalize(listOf(90000.0, 95000.0, 100000.0))
        assertEquals(3, result.size)
        assertEquals(0.0f, result[0], 0.0001f)
        assertEquals(0.5f, result[1], 0.0001f)
        assertEquals(1.0f, result[2], 0.0001f)
    }

    @Test
    fun centersFlatPriceSeriesAtHalf() {
        val result = SparklineNormalizer.normalize(listOf(95000.0, 95000.0, 95000.0))
        assertEquals(listOf(0.5f, 0.5f, 0.5f), result)
    }

    @Test
    fun downsamplesLongSeriesPreservingEndpoints() {
        val prices = (1..120).map { 90000.0 + it * 10.0 }
        val result = SparklineNormalizer.normalize(prices, maxPoints = 32)
        assertEquals(32, result.size)
        assertEquals(0.0f, result.first(), 0.0001f)
        assertEquals(1.0f, result.last(), 0.0001f)
    }
}
