package dali.hamza.echangecurrencyapp.widgets

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLabels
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
 * be drawn right now, the words it writes, and the kind a new instance
 * takes. The fit rule itself is covered by `WidgetLayoutTest` in the
 * shared module.
 */
class MarketWidgetPlanTest {

    private val everything = listOf(
        WidgetElement.PAIR,
        WidgetElement.RATE,
        WidgetElement.DAY_CHANGE,
        WidgetElement.DATE,
        WidgetElement.INVERSE_RATE,
        WidgetElement.CHART,
        WidgetElement.PERIOD_HIGH_LOW,
        WidgetElement.QUICK_AMOUNTS,
    )

    /** The reference design's market: 1,000 CZK is €41.07, in the light theme. */
    private val config = WidgetConfig(id = "1", base = "CZK", quote = "EUR", elements = everything, amount = 1000.0, theme = "porcelain")
    private val snapshot = WidgetSnapshot(base = "CZK", quote = "EUR", rate = 0.04107, prevClose = 0.0410286, fetchedAt = 1L)

    /** A fortnight that rises steadily to the snapshot's rate. */
    private val series = WidgetSeries(
        base = "CZK",
        quote = "EUR",
        range = WidgetChartRange.ONE_MONTH,
        points = List(16) { index ->
            WidgetSeriesPoint("2026-12-" + (index + 1).toString().padStart(2, '0'), 0.0400 + 0.00107 * index / 15)
        },
        fetchedAt = 1L,
    )

    private fun labels(
        config: WidgetConfig = this.config,
        snapshot: WidgetSnapshot = this.snapshot,
        series: WidgetSeries? = this.series,
    ): WidgetLabels = WidgetLabels(config, snapshot, series, quoteSymbol = "€")

    private fun plan(
        config: WidgetConfig = this.config,
        size: DpSize,
        labels: WidgetLabels = labels(config),
    ) = marketWidgetPlan(
        config,
        labels,
        size,
        fontScale = 1f,
        words = WidgetStrings.PLAIN,
        dateText = formatWidgetDate(labels.lastDay, "en"),
    )

    @Test
    fun aSmallCellDropsTheChipForTheChart() {
        val plan = plan(config, DpSize(110.dp, 110.dp))

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(27, plan.chartHeightDp)
        assertEquals(WidgetSizeClass.SMALL, plan.sizeClass)
        assertEquals(86, plan.chartWidthDp)
    }

    @Test
    fun aPixelSizedCellShowsEverythingButThePanel() {
        // a Pixel launcher's 2×2: 130 × 204 dp — plenty for everything
        // except the quick amounts panel, which needs 4 columns
        val plan = plan(config, DpSize(130.dp, 204.dp))

        assertEquals(everything - WidgetElement.QUICK_AMOUNTS, plan.visible)
        assertEquals(31, plan.chartHeightDp)
        assertEquals(WidgetSizeClass.SMALL, plan.sizeClass)
    }

    @Test
    fun aWideCellPutsTheChartBesideTheTexts() {
        val plan = plan(config, DpSize(260.dp, 204.dp))

        assertTrue(plan.chartBesideTexts)
        assertFalse("the panel cannot stand beside a chart", plan.panelBesideTexts)
        assertEquals(everything - WidgetElement.QUICK_AMOUNTS, plan.visible)
        assertEquals(94, plan.chartWidthDp)
        assertEquals(146, plan.chartHeightDp)
    }

    @Test
    fun aWideCellWithoutAChartPutsThePanelBesideTheTexts() {
        val noChart = config.copy(elements = everything - WidgetElement.CHART)

        val plan = plan(noChart, DpSize(260.dp, 204.dp))

        assertTrue(plan.panelBesideTexts)
        assertTrue(plan.metaRow)
        // the texts column is narrow beside the panel: the amount and the
        // day change fill its one line and the date gives way
        assertEquals(noChart.elements - WidgetElement.DATE, plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }

    @Test
    fun aLargeCellStacksEverythingUnderAHeader() {
        val plan = plan(config, DpSize(260.dp, 306.dp))

        assertEquals(everything, plan.visible)
        assertEquals(WidgetSizeClass.LARGE, plan.sizeClass)
        assertTrue(plan.showsRefresh)
        assertFalse(plan.panelBesideTexts)
    }

    @Test
    fun withoutASeriesTheChartAndTheHighLowGiveTheirPlaceBack() {
        val plan = plan(config, DpSize(150.dp, 150.dp), labels(config, series = null))

        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.DATE, WidgetElement.INVERSE_RATE),
            plan.visible,
        )
        assertEquals(0, plan.chartHeightDp)
    }

    @Test
    fun aOnePointSeriesIsNoSeries() {
        val plan = plan(config, DpSize(150.dp, 150.dp), labels(config, series = series.copy(points = series.points.take(1))))

        assertFalse(plan.hasChart)
        assertFalse(WidgetElement.PERIOD_HIGH_LOW in plan.visible)
    }

    @Test
    fun withoutAPreviousCloseTheChipGivesItsPlaceBack() {
        val plan = plan(config, DpSize(150.dp, 150.dp), labels(config, snapshot.copy(prevClose = null), null))

        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DATE, WidgetElement.INVERSE_RATE),
            plan.visible,
        )
    }

    @Test
    fun theWordsAreTheReferenceDesigns() {
        val labels = labels()

        assertEquals("1,000 CZK", labels.amount)
        assertEquals("€41.07", labels.rate)
        assertEquals("1 EUR = 24.3487 CZK", labels.inverse)
        assertEquals("€40.00", labels.low)
        assertEquals("€41.07", labels.high)
        assertEquals(listOf("100" to "€4.11", "500" to "€20.54", "5,000" to "€205", "10,000" to "€411"), labels.quickRows)
        assertEquals("2026-12-16", labels.lastDay)
    }

    @Test
    fun aWidgetThatStoredNoAmountConvertsOne() {
        val labels = labels(config.copy(amount = null))

        assertEquals("1 CZK", labels.amount)
        assertEquals("under one unit, four decimals — a cent cannot carry it", "€0.0411", labels.rate)
    }

    @Test
    fun aCustomAmountIsConverted() {
        val labels = labels(config.copy(amount = 2000.0))

        assertEquals("2,000 CZK", labels.amount)
        assertEquals("cents even above 100 — only the quick panel goes whole", "€82.14", labels.rate)
    }

    @Test
    fun theDateIsWrittenInTheAppsLanguage() {
        assertEquals("Dec 17", formatWidgetDate("2026-12-17", "en"))
        // the month's abbreviation is the platform's to spell (CLDR versions differ)
        val german = formatWidgetDate("2026-12-17", "de")!!
        assertTrue(german, german.contains("17") && german.contains("Dez"))
        assertNull(formatWidgetDate(null, "en"))
        assertNull(formatWidgetDate("not a day", "en"))
    }

    @Test
    fun theUnitRateLadderIsTheSharedOne() {
        assertEquals("1.0834", formatRate(1.08342))
        assertEquals("149.25", formatRate(149.2537))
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
