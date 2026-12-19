package dali.hamza.shared.domain.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * How the single-market widget writes its numbers — the money the
 * reference design shows ("€41.07" for "1,000 CZK"), not a raw rate.
 */
class WidgetTextTest {

    @Test
    fun numbersDropTheDigitsThatAreOnlyNoise() {
        assertEquals("41.07", formatWidgetNumber(41.07))
        assertEquals("4.11", formatWidgetNumber(4.107))
        assertEquals("205", formatWidgetNumber(205.35), "whole from 100")
        assertEquals("411", formatWidgetNumber(410.7))
        assertEquals("1,083", formatWidgetNumber(1083.4))
        assertEquals("0.0411", formatWidgetNumber(0.04107), "four decimals under 1")
        assertEquals("0.000056", formatWidgetNumber(0.0000563), "six under a hundredth")
        assertEquals("99.99", formatWidgetNumber(99.994))
        assertEquals("100", formatWidgetNumber(99.996))
        assertEquals("1,234,567", formatWidgetNumber(1_234_567.0))
        assertEquals("—", formatWidgetNumber(Double.NaN))
    }

    @Test
    fun pricesKeepTheirCents() {
        // the main number always shows its cents where it has any
        assertEquals("€937.50", formatWidgetPrice(937.5, "EUR", "€"))
        assertEquals("$1,083.40", formatWidgetPrice(1083.4, "USD", "$"))
        // under a cent the precision comes back
        assertEquals("€0.0391", formatWidgetPrice(0.0391, "EUR", "€"))
        assertEquals("41.07 TND", formatWidgetPrice(41.07, "TND", null))
    }

    @Test
    fun moneyWearsItsSignOrItsCode() {
        assertEquals("€41.07", formatWidgetMoney(41.07, "EUR", "€"))
        assertEquals("$1,083", formatWidgetMoney(1083.4, "USD", "$"))
        assertEquals("41.07 TND", formatWidgetMoney(41.07, "TND", null), "no sign of its own: the ISO way")
    }

    @Test
    fun anAmountNamesItsCurrency() {
        assertEquals("1,000 CZK", formatWidgetAmount(1000.0, "CZK"))
        assertEquals("1 USD", formatWidgetAmount(1.0, "USD"))
        assertEquals("10,000 JPY", formatWidgetAmount(10_000.0, "JPY"))
    }

    @Test
    fun theUnitRateKeepsThePrecisionLadder() {
        assertEquals("1.0834", formatUnitRate(1.08342))
        assertEquals("149.25", formatUnitRate(149.2537))
        assertEquals("0.92302", formatUnitRate(1.0 / 1.0834))
        assertEquals("0.0068123", formatUnitRate(0.00681234))
        assertEquals("2.0000", formatUnitRate(2.0))
    }

    @Test
    fun aDayChangeCarriesItsSignInTheArrowNotTheText() {
        assertEquals("0.10", formatWidgetPercent(0.1))
        assertEquals("0.10", formatWidgetPercent(-0.1))
        assertEquals("12.30", formatWidgetPercent(-12.3))
    }

    @Test
    fun theLabelsConvertTheWidgetsOwnAmount() {
        // the reference design: 1,000 CZK is €41.07
        val config = WidgetConfig(id = "1", base = "CZK", quote = "EUR", amount = 1000.0)
        val snapshot = WidgetSnapshot(base = "CZK", quote = "EUR", rate = 0.04107, prevClose = 0.0410286, fetchedAt = 0L)
        val series = WidgetSeries(
            base = "CZK", quote = "EUR", range = WidgetChartRange.ONE_MONTH,
            points = listOf(WidgetSeriesPoint("2026-12-16", 0.04085), WidgetSeriesPoint("2026-12-17", 0.04110)),
            fetchedAt = 0L,
        )

        val labels = WidgetLabels(config, snapshot, series, quoteSymbol = "€")

        assertEquals("1,000 CZK", labels.amount)
        assertEquals("€41.07", labels.rate)
        assertEquals(listOf("100" to "€4.11", "500" to "€20.54", "5,000" to "€205", "10,000" to "€411"), labels.quickRows)
        assertEquals("€40.85", labels.low)
        assertEquals("€41.10", labels.high)
        assertEquals("2026-12-17", labels.lastDay, "the series' last point")
        assertEquals("1 EUR = 24.3487 CZK", labels.inverse)
        assertEquals(0.1, labels.dayDeltaPercent!!, absoluteTolerance = 1e-3)
    }

    @Test
    fun aConfigStoredBeforeAmountsConvertsOne() {
        assertEquals(1.0, WidgetConfig(id = "1", base = "USD", quote = "EUR").baseAmount)
        assertEquals(1.0, WidgetConfig(id = "1", base = "USD", quote = "EUR", amount = 0.0).baseAmount, "an unusable amount is none")
        assertEquals(2500.0, WidgetConfig(id = "1", base = "USD", quote = "EUR", amount = 2500.0).baseAmount)
    }

    @Test
    fun withoutASeriesTheDayOfTheRateIsTheFetchDay() {
        val config = WidgetConfig(id = "1", base = "USD", quote = "EUR")
        val fetched = WidgetLabels(config, WidgetSnapshot("USD", "EUR", 1.0834, fetchedAt = 1_767_225_600_000L), null, "$")

        assertEquals("2026-01-01", fetched.lastDay)
        assertNull(WidgetLabels(config, WidgetSnapshot("USD", "EUR", 1.0834, fetchedAt = 0L), null, "$").lastDay)
        assertNull(fetched.low)
        assertNull(fetched.high)
    }

    @Test
    fun aRateThatCannotBeInvertedHasNoInverse() {
        val labels = WidgetLabels(
            WidgetConfig(id = "1", base = "USD", quote = "EUR"),
            WidgetSnapshot("USD", "EUR", 0.0, fetchedAt = 0L),
            null,
            "€",
        )

        assertNull(labels.inverse)
        assertNull(labels.dayDeltaPercent)
        assertTrue(labels.rate.startsWith("€0"))
    }
}
