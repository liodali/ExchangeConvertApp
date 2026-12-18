package dali.hamza.echangecurrencyapp.widgets

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSizeClass
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Android side of the configurable market widget: which elements can
 * be drawn right now, the labels, and the kind a new instance takes. The
 * fit rule itself is covered by `WidgetLayoutTest` in the shared module.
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

    /** The wide/large configs gain the quick amounts panel the user asked for. */
    private val configWide = config.copy(elements = everything + WidgetElement.QUICK_AMOUNTS)

    /** The wide/large configs gain the panel the user asked for. */
    private val everythingWide = everything + WidgetElement.QUICK_AMOUNTS
    private val snapshot = WidgetSnapshot(base = "USD", quote = "EUR", rate = 1.0834, prevClose = 1.0801, fetchedAt = 1L)
    private val series = WidgetSeries(
        base = "USD",
        quote = "EUR",
        range = WidgetChartRange.ONE_MONTH,
        points = List(16) { index -> WidgetSeriesPoint("2026-12-" + (index + 1).toString().padStart(2, '0'), 1.04 + 0.004 * index) },
        fetchedAt = 1L,
    )
    private val squareCell = DpSize(110.dp, 110.dp)
    private val pixelSmallCell = DpSize(130.dp, 204.dp)

    @Test
    fun aSmallCellDropsTheChipForTheChart() {
        val plan = marketWidgetPlan(config, snapshot, series, squareCell, fontScale = 1f)

        // the refresh button rides the pair row at 28 dp, so the chip gives
        // way and the chart takes what is left
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(29, plan.chartHeightDp)
        assertEquals(WidgetSizeClass.SMALL, plan.sizeClass)
        assertEquals(86, chartWidthDp(widthDp = 110))
    }

    @Test
    fun aPixelSizedCellShowsEverythingButThePanel() {
        // a Pixel launcher's 2×2: 130 × 204 dp, content 130 × 188 — plenty
        // for everything except the quick amounts panel, which needs 4 columns
        val plan = marketWidgetPlan(config, snapshot, series, pixelSmallCell, fontScale = 1f)

        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.INVERSE_RATE, WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW),
            plan.visible,
        )
        // the small class caps the chart at 42 dp
        assertEquals(42, plan.chartHeightDp)
        assertEquals(WidgetSizeClass.SMALL, plan.sizeClass)
        assertEquals(106, chartWidthDp(widthDp = 130))
    }

    @Test
    fun aWideCellShowsEverythingSideBySide() {
        // a Pixel launcher's 4×2: 276 × 204 dp, content 260 × 188
        val wide = DpSize(260.dp, 204.dp)

        val plan = marketWidgetPlan(configWide, snapshot, series, wide, fontScale = 1f)

        assertEquals(
            listOf(
                WidgetElement.PAIR,
                WidgetElement.RATE,
                WidgetElement.DAY_CHANGE,
                WidgetElement.INVERSE_RATE,
                WidgetElement.CHART,
                WidgetElement.PERIOD_HIGH_LOW,
                WidgetElement.QUICK_AMOUNTS,
            ),
            plan.visible,
        )
        assertEquals(WidgetSizeClass.WIDE, plan.sizeClass)
    }

    @Test
    fun aLargeCellShowsEverythingWithATallChart() {
        val large = DpSize(260.dp, 306.dp)

        val plan = marketWidgetPlan(configWide, snapshot, series, large, fontScale = 1f)

        assertEquals(everythingWide, plan.visible)
        assertEquals(WidgetSizeClass.LARGE, plan.sizeClass)
    }

    @Test
    fun withoutASeriesTheChartAndTheHighLowGiveTheirPlaceBack() {
        val roomy = DpSize(150.dp, 150.dp)

        val plan = marketWidgetPlan(config, snapshot, series = null, size = roomy, fontScale = 1f)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.INVERSE_RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
        assertNull(highLowLabels(null))
    }

    @Test
    fun aOnePointSeriesIsNoSeries() {
        val single = series.copy(points = series.points.take(1))

        val plan = marketWidgetPlan(config, snapshot, single, DpSize(150.dp, 150.dp), fontScale = 1f)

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
        assertEquals(
            "H 1.5000" to "L 0.90000",
            highLowLabels(series.copy(points = listOf(WidgetSeriesPoint("2026-12-01", 0.9), WidgetSeriesPoint("2026-12-02", 1.5))))
        )
        assertEquals(
            "H 150.23",
            highLowLabels(series.copy(points = listOf(WidgetSeriesPoint("2026-12-01", 150.234), WidgetSeriesPoint("2026-12-02", 149.0))))?.first,
        )
    }

    @Test
    fun aNewInstanceTakesTheKindOfItsPickerEntry() {
        assertEquals(WidgetType.MARKET_CARD, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.MarketRateCardWidgetReceiver"))
        assertEquals(WidgetType.MARKET_CARD, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.MarketRateWidgetReceiver"))
        assertEquals(WidgetType.QUICK_CONVERT, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.QuickConvertWidgetReceiver"))
        assertEquals(WidgetType.GOLD, providerWidgetType("dali.hamza.echangecurrencyapp.widgets.GoldWidgetReceiver"))
        assertNull(providerWidgetType(""))
    }
}
