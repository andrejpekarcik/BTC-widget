package com.btcwidget.app.data

object SparklineNormalizer {

    /**
     * Filters finite positive prices, optionally downsamples to [maxPoints], and normalizes
     * each point into `[0f, 1f]` where `0f` is the minimum and `1f` is the maximum.
     * Returns an empty list if fewer than 2 valid points exist.
     */
    fun normalize(prices: List<Double>, maxPoints: Int = 64): List<Float> {
        val valid = prices.filter { it.isFinite() && it > 0.0 }
        if (valid.size < 2) return emptyList()

        val sampled = if (maxPoints >= 2 && valid.size > maxPoints) {
            downsample(valid, maxPoints)
        } else {
            valid
        }

        val minVal = sampled.min()
        val maxVal = sampled.max()
        val span = maxVal - minVal

        if (span <= 0.0) {
            return List(sampled.size) { 0.5f }
        }

        return sampled.map { ((it - minVal) / span).toFloat().coerceIn(0f, 1f) }
    }

    private fun downsample(values: List<Double>, targetCount: Int): List<Double> {
        val lastIndex = values.lastIndex
        return List(targetCount) { i ->
            val idx = ((i.toDouble() * lastIndex) / (targetCount - 1)).toInt().coerceIn(0, lastIndex)
            values[idx]
        }
    }
}
