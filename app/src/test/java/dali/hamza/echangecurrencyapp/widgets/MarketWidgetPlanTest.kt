package dali.hamza.echangecurrencyapp.widgets

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Android side of the configurable market widget: which elements can
 * be drawn right now, how the wave's circle limits them, and the labels.
 * The rule itself is covered by `WidgetLayoutTest` in the shared module.
 */
class MarketWidgetPlanTest {

    private val everything = listOf(
        WidgetElement.PAIR,
        WidgetElement.RATE,
        WidgetElement.DAY_CHANGE,
        WidgetElement.INVERSE_RATE,
        WidgetElement.CHART,
        WidgetElement.PERIOD_HIGH_LOW,
    )
    private val config = WidgetConfig(id = "1", base = "USD", quote = "EUR", elements = everything)
    private val snapshot = WidgetSnapshot(base = "USD", quote = "EUR", rate = 1.0834, prevClose = 1.0801, fetchedAt = 1L)
    private val series = WidgetSeries(
        base = "USD",
        quote = "EUR",
        range = WidgetChartRange.ONE_MONTH,
        points = List(16) { index -> WidgetSeriesPoint("2026-12-" + (index + 1).toString().padStart(2, '0'), 1.04 + 0.004 * index) },
        fetchedAt = 1L,
    )
    private val squareCell = DpSize(110.dp, 110.dp)

    @Test
    fun aSquareCellShowsTheChartAndKeepsTheChipOnTheCard() {
        val plan = marketWidgetPlan(config, snapshot, series, squareCell, fontScale = 1f, visual = MarketRateVisual.CARD)

        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.CHART),
            plan.visible,
        )
        assertEquals(23, plan.chartHeightDp)
        assertEquals(86, chartWidthDp(widthDp = 110, sideDp = 110, visual = MarketRateVisual.CARD))
    }

    @Test
    fun theWaveOnlyHasItsCircleToShow() {
        val plan = marketWidgetPlan(config, snapshot, series, squareCell, fontScale = 1f, visual = MarketRateVisual.WAVE)

        // the chip gives way to the chart — the circle at 110 dp leaves its content 76 dp
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(24, plan.chartHeightDp)
        assertEquals(44, chartWidthDp(widthDp = 110, sideDp = 110, visual = MarketRateVisual.WAVE))
    }

    @Test
    fun aTallCellDoesNotMakeTheWaveTaller() {
        val tall = DpSize(110.dp, 220.dp)

        val plan = marketWidgetPlan(config, snapshot, series, tall, fontScale = 1f, visual = MarketRateVisual.WAVE)

        assertEquals(76, WaveBlobRenderer.contentHeightDp(sideDp = 110))
        assertEquals(
            "the blob is fitted to the shorter side, so a taller cell adds nothing inside it",
            marketWidgetPlan(config, snapshot, series, squareCell, fontScale = 1f, visual = MarketRateVisual.WAVE).visible,
            plan.visible,
        )
        // the card takes the whole cell
        assertEquals(
            everything,
            marketWidgetPlan(config, snapshot, series, tall, fontScale = 1f, visual = MarketRateVisual.CARD).visible,
        )
    }

    @Test
    fun withoutASeriesTheChartAndTheHighLowGiveTheirPlaceBack() {
        val roomy = DpSize(150.dp, 150.dp)

        val plan = marketWidgetPlan(config, snapshot, series = null, size = roomy, fontScale = 1f, visual = MarketRateVisual.CARD)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.INVERSE_RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
        assertNull(highLowLabels(null))
    }

    @Test
    fun aOnePointSeriesIsNoSeries() {
        val single = series.copy(points = series.points.take(1))

        val plan = marketWidgetPlan(config, snapshot, single, DpSize(150.dp, 150.dp), fontScale = 1f, visual = MarketRateVisual.CARD)

        assertFalse(plan.hasChart)
    }

    @Test
    fun withoutAPreviousCloseTheChipGivesItsPlaceBack() {
        val plan = marketWidgetPlan(
            config,
            snapshot.copy(prevClose = null),
            series = null,
            size = DpSize(150.dp, 150.dp),
            fontScale = 1f,
            visual = MarketRateVisual.CARD,
        )

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.INVERSE_RATE), plan.visible)
    }

    @Test
    fun theInverseIsThePairTheOtherWayRound() {
        assertEquals("1 EUR = 1.0830 USD", inverseRateLabel(base = "USD", quote = "EUR", rate = 0.9234))
        // a rate above 100 prints two decimals — the widget's precision ladder
        assertEquals("1 USD = 149.25 JPY", inverseRateLabel(base = "JPY", quote = "USD", rate = 0.0067))
    }

    @Test
    fun theHighAndLowFollowTheSameLadder() {
        // 1.5 prints four decimals, 0.9 is below 1 so it prints five
        assertEquals("H 1.5000" to "L 0.90000", highLowLabels(series.copy(points = listOf(WidgetSeriesPoint("2026-12-01", 0.9), WidgetSeriesPoint("2026-12-02", 1.5)))))
        assertEquals("H 150.23", highLowLabels(series.copy(points = listOf(WidgetSeriesPoint("2026-12-01", 150.234), WidgetSeriesPoint("2026-12-02", 149.0))))?.first)
    }

    @Test
    fun aRateThatWouldWrapTakesTheSmallerType() {
        // seven decimals need 119 dp in the big type: a 2×2 cell has 86
        val sevenDecimals = snapshot.copy(rate = 0.0068123)

        val narrow = marketWidgetPlan(config, sevenDecimals, series = null, size = squareCell, fontScale = 1f, visual = MarketRateVisual.CARD)
        val roomy = marketWidgetPlan(config, sevenDecimals, series = null, size = DpSize(150.dp, 150.dp), fontScale = 1f, visual = MarketRateVisual.CARD)

        assertTrue("$narrow", narrow.compactRate)
        assertFalse("$roomy", roomy.compactRate)
        // the smaller type leaves the chart the room the second line would have taken
        assertEquals(32, marketWidgetPlan(config, sevenDecimals, series, squareCell, fontScale = 1f, visual = MarketRateVisual.CARD).let { it.chartHeightDp })
    }

    @Test
    fun aNewInstanceTakesTheKindOfItsPickerEntry() {
        assertEquals(WidgetType.MARKET_WAVE, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.MarketRateWidgetReceiver"))
        assertEquals(WidgetType.MARKET_CARD, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.MarketRateCardWidgetReceiver"))
        assertEquals(WidgetType.QUICK_CONVERT, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.QuickConvertWidgetReceiver"))
        assertEquals(WidgetType.GOLD, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.GoldWidgetReceiver"))
        assertNull(providerWidgetType(""))
    }
}
