package com.btcwidget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YahooFinanceParserTest {

    @Test
    fun parseValidYahooChartResponse() {
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "USD",
                      "symbol": "BTC-USD",
                      "regularMarketPrice": 96450.25,
                      "previousClose": 95100.00,
                      "chartPreviousClose": 95000.00,
                      "regularMarketTime": 1732550400
                    },
                    "timestamp": [1732550340, 1732550400],
                    "indicators": {
                      "quote": [
                        {
                          "close": [96410.50, 96450.25]
                        }
                      ]
                    }
                  }
                ],
                "error": null
              }
            }
        """.trimIndent()

        val quote = YahooFinanceParser.parse(json, fetchedAtEpochMs = 1_732_550_405_000L)

        assertEquals(96450.25, quote.priceUsd, 0.0001)
        assertEquals(95100.00, quote.previousCloseUsd!!, 0.0001)
        assertEquals(1350.25, quote.changeUsd!!, 0.0001)
        assertEquals((1350.25 / 95100.00) * 100.0, quote.changePercent!!, 0.0001)
        assertEquals(1732550400L, quote.marketTimeEpochSec)
        assertEquals(1_732_550_405_000L, quote.fetchedAtEpochMs)
        assertEquals("USD", quote.currency)
        assertEquals(listOf(96410.50, 96450.25), quote.historyPrices)
    }

    @Test
    fun parseFallsBackToChartPreviousClose() {
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "USD",
                      "regularMarketPrice": 90000.0,
                      "chartPreviousClose": 92000.0
                    }
                  }
                ],
                "error": null
              }
            }
        """.trimIndent()

        val quote = YahooFinanceParser.parse(json, fetchedAtEpochMs = 1000L)

        assertEquals(90000.0, quote.priceUsd, 0.0001)
        assertEquals(92000.0, quote.previousCloseUsd!!, 0.0001)
        assertEquals(-2000.0, quote.changeUsd!!, 0.0001)
        assertEquals((-2000.0 / 92000.0) * 100.0, quote.changePercent!!, 0.0001)
        assertNull(quote.marketTimeEpochSec)
    }

    @Test
    fun parseFallsBackToLatestQuoteCloseWhenRegularMarketPriceMissing() {
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "USD"
                    },
                    "indicators": {
                      "quote": [
                        {
                          "close": [91000.0, 91234.56, null]
                        }
                      ]
                    }
                  }
                ],
                "error": null
              }
            }
        """.trimIndent()

        val quote = YahooFinanceParser.parse(json, fetchedAtEpochMs = 2000L)

        assertEquals(91234.56, quote.priceUsd, 0.0001)
        assertNull(quote.previousCloseUsd)
        assertNull(quote.changeUsd)
        assertNull(quote.changePercent)
    }

    @Test
    fun parseThrowsOnYahooApiError() {
        val json = """
            {
              "chart": {
                "result": null,
                "error": {
                  "code": "Not Found",
                  "description": "No data found"
                }
              }
            }
        """.trimIndent()

        val error = runCatching { YahooFinanceParser.parse(json) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("Not Found"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseThrowsOnMalformedJson() {
        YahooFinanceParser.parse("{not-json")
    }
}
