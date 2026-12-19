package dali.hamza.shared.domain.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The layout rule of the single-market widget: Small (the 2-column card)
 * drops the least useful additions when the cell is short; Wide puts the
 * chart — or the quick amounts panel — beside the texts; Large stacks
 * everything under a header. The chart takes what is left of the height.
 */
class WidgetLayoutTest {

    private val original = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE)
    private val everything = WidgetElement.entries

    /** The reference design's numbers. */
    private val labels = WidgetLayoutLabels(
        rate = "€41.07", amount = "1,000 CZK", dayChange = "0.10%", date = "Dec 17",
        inverse = "1 EUR = 24.3487 CZK", low = "€40.85", high = "€41.10",
    )

    private fun small(elements: List<WidgetElement>, fontScale: Float = 1f, contentHeight: Int = 94, width: Int = 110) =
        WidgetLayout.plan(elements, widthDp = width, contentHeightDp = contentHeight, labels = labels, fontScale = fontScale)

    // ---- small --------------------------------------------------------------

    @Test
    fun theDefaultSelectionStacksOnASmallCell() {
        val plan = small(original)

        assertEquals(original, plan.visible)
        assertEquals(0, plan.chartHeightDp)
        assertEquals(WidgetSizeClass.SMALL, plan.sizeClass)
        assertFalse(plan.metaRow, "on a small cell the day change takes its own line")
        assertEquals(86, plan.chartWidthDp)
        assertEquals(22, plan.rateSp)
    }

    @Test
    fun aSmallCellGivesTheChartTheHeightThatIsLeft() {
        val plan = small(original + WidgetElement.CHART)

        // the chip gives way to the chart
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        // 94 − (pair 16 + rate 31 + amount 16) − the gap above the chart
        assertEquals(27, plan.chartHeightDp)
    }

    @Test
    fun aTallSmallCellShowsEverythingButThePanel() {
        // a Pixel launcher's 2×2: 130 × 204 dp — content 130 × 188
        val plan = small(everything, contentHeight = 188, width = 130)

        assertEquals(everything - WidgetElement.QUICK_AMOUNTS, plan.visible)
        assertFalse(plan.chartBesideTexts)
        // 188 − texts 120 − low/high 33 − the gap above the chart
        assertEquals(31, plan.chartHeightDp)
        assertFalse(plan.highLowRows, "two columns fit 106 dp")
    }

    @Test
    fun theLowAndHighStackWhenTwoColumnsDoNotFit() {
        assertTrue(small(everything).highLowRows, "86 dp cannot hold two columns")
    }

    @Test
    fun quickAmountsNeedAWideCell() {
        val tight = small(original + WidgetElement.QUICK_AMOUNTS)
        val wide = WidgetLayout.plan(
            original + WidgetElement.QUICK_AMOUNTS,
            widthDp = 260, contentHeightDp = 188, labels = labels,
        )

        assertFalse(tight.visible.contains(WidgetElement.QUICK_AMOUNTS), "four rows do not fit a 2-column cell")
        assertTrue(wide.panelBesideTexts)
        assertTrue(wide.metaRow)
    }

    @Test
    fun theLeastUsefulAdditionsGoFirst() {
        val plan = small(everything)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(27, plan.chartHeightDp)
    }

    @Test
    fun aShortCellKeepsOnlyThePairAndTheConvertedAmount() {
        // 76 dp of content cannot fit the chart above the amount line
        val plan = WidgetLayout.plan(original + WidgetElement.CHART, widthDp = 110, contentHeightDp = 76, labels = labels)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }

    @Test
    fun aRateTooWideForOneLineTakesTheSmallerType() {
        val wide = labels.copy(rate = "€1,234.56")
        val narrow = WidgetLayout.plan(original, widthDp = 110, contentHeightDp = 94, labels = wide)
        val roomy = WidgetLayout.plan(original, widthDp = 150, contentHeightDp = 134, labels = wide)

        assertEquals(17, narrow.rateSp, "nine characters bill 103 dp in the big type; a 2×2 cell has 86")
        assertEquals(22, roomy.rateSp)
        assertEquals(original, narrow.visible)
    }

    @Test
    fun anAmountWithoutASignIsMeasuredWithItsCode() {
        // "41.07 TND" is wider than "€41.07" — and still fits a 2×2
        val plan = WidgetLayout.plan(original, widthDp = 110, contentHeightDp = 94, labels = labels.copy(rate = "41.07 TND"))

        assertEquals(17, plan.rateSp)
    }

    @Test
    fun largeTextFitsLess() {
        // at 1.3× the rate takes the smaller type and a 110 dp square fits
        // nothing under the converted amount
        val plan = small(original + WidgetElement.CHART, fontScale = 1.3f)

        assertEquals(17, plan.rateSp)
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }

    @Test
    fun theCompactTypeOnlyAddsTheChart() {
        val plan = WidgetLayout.plan(everything, widthDp = 80, contentHeightDp = 94, labels = labels)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        // "€41.07" bills 57 dp at 17 sp in a 56 dp column: the smallest type it is
        assertEquals(13, plan.rateSp)
        assertEquals(43, plan.chartHeightDp)
        assertTrue(plan.compact)
    }

    @Test
    fun thePairAndTheConvertedAmountAreNeverDropped() {
        val plan = WidgetLayout.plan(everything, widthDp = 40, contentHeightDp = 10, labels = labels)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }

    // ---- wide (4 columns, under 3 rows) ------------------------------------

    /** A Pixel launcher's 4×2: 260 dp of content width, 188 dp of height. */
    private fun wide(elements: List<WidgetElement>, contentHeight: Int = 188, width: Int = 260) =
        WidgetLayout.plan(elements, widthDp = width, contentHeightDp = contentHeight, labels = labels)

    @Test
    fun aWideCellPutsTheChartBesideTheTexts() {
        val plan = wide(everything)

        assertTrue(plan.chartBesideTexts)
        assertFalse(plan.panelBesideTexts, "the panel cannot stand beside a chart")
        assertEquals(everything - WidgetElement.QUICK_AMOUNTS, plan.visible)
        assertFalse(plan.metaRow, "the texts column is too narrow for one line")
        assertEquals(94, plan.chartWidthDp, "40% of the 236 dp of content")
        // the chart column is as tall as the cell, less the low / high under it
        assertEquals(188 - 42, plan.chartHeightDp)
        assertTrue(plan.highLowRows, "two columns do not fit the 94 dp chart column")
    }

    @Test
    fun aWideCellPutsThePanelBesideTheTextsWhenThereIsNoChart() {
        val plan = wide(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.QUICK_AMOUNTS))

        assertTrue(plan.panelBesideTexts)
        assertTrue(plan.metaRow)
        assertEquals(83, plan.panelHeightDp)
        assertEquals(0, plan.chartHeightDp)
    }

    @Test
    fun aWideCellTooNarrowForOneLineStacksTheDayChange() {
        // 4 columns at their narrowest: the texts have 122 dp beside the panel,
        // and the amount and the day change bill 123 on one line
        val plan = wide(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.QUICK_AMOUNTS),
            width = 250, contentHeight = 110,
        )

        assertTrue(plan.panelBesideTexts)
        assertFalse(plan.metaRow, "the day change takes its own line rather than lose its arrow")
        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.QUICK_AMOUNTS),
            plan.visible,
        )
    }

    @Test
    fun aDenseWideCellDropsByPriority() {
        // a dense launcher's 4×2: content only 94 dp tall
        val plan = wide(everything, contentHeight = 94)

        // the day change stays; the rest gives way before the chart
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.CHART), plan.visible)
        assertEquals(94, plan.chartHeightDp, "the chart column is as tall as the cell")
    }

    @Test
    fun aShortWideCellDropsThePairAndGrowsTheRate() {
        // a 4×1: content 66 dp tall
        val plan = wide(original, contentHeight = 66)

        assertTrue(plan.flat)
        assertFalse(WidgetElement.PAIR in plan.visible)
        assertEquals(34, plan.rateSp)
        assertEquals(listOf(WidgetElement.RATE, WidgetElement.DAY_CHANGE), plan.visible)
    }

    @Test
    fun aFlatCellBesideAChartKeepsTheDayChangeOnTheAmountsLine() {
        // a 4×1 with the chart selected: the texts column is too short for
        // the day change's own line, so it shares the amount's
        val plan = wide(everything, contentHeight = 66)

        assertTrue(plan.flat)
        assertTrue(plan.chartBesideTexts)
        assertTrue(plan.metaRow)
        assertEquals(
            listOf(WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.CHART),
            plan.visible,
        )
    }

    @Test
    fun anEvenShorterWideCellKeepsTheNormalRate() {
        // 56 dp: the big type and the meta row do not share it
        val plan = wide(original, contentHeight = 56)

        assertTrue(plan.flat)
        assertEquals(26, plan.rateSp)
        assertEquals(listOf(WidgetElement.RATE, WidgetElement.DAY_CHANGE), plan.visible)
    }

    // ---- large (4 columns, 3 rows and more) --------------------------------

    @Test
    fun aLargeCellStacksEverythingUnderAHeader() {
        // a Pixel 4×3: 260 × 306 dp, content 290 dp tall
        val plan = WidgetLayout.plan(everything, widthDp = 260, contentHeightDp = 290, labels = labels)

        assertEquals(everything, plan.visible)
        assertEquals(WidgetSizeClass.LARGE, plan.sizeClass)
        assertTrue(plan.showsRefresh)
        assertTrue(plan.metaRow)
        assertFalse(plan.panelBesideTexts, "the panel stacks under the chart")
        assertFalse(plan.highLowRows)
        // 290 − header 30 − rate 37 − meta 19 − inverse 19 − low/high 38 − panel 111 − the gap above the chart
        assertEquals(32, plan.chartHeightDp)
    }

    @Test
    fun aTallLargeCellGrowsTheChart() {
        val plan = WidgetLayout.plan(everything, widthDp = 260, contentHeightDp = 404, labels = labels)

        assertEquals(everything, plan.visible)
        assertEquals(146, plan.chartHeightDp)
    }

    @Test
    fun theDateGivesWayWhenTheMetaRowIsTooNarrow() {
        // 4 columns at their narrowest: 206 dp of content
        val long = labels.copy(amount = "10,000,000 CZK", rate = "$10,834,000", dayChange = "100.00%")
        val plan = WidgetLayout.plan(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.DATE),
            widthDp = 230, contentHeightDp = 290, labels = long,
        )

        assertFalse(WidgetElement.DATE in plan.visible, "the amount and the day change fill the line")
        assertTrue(WidgetElement.DAY_CHANGE in plan.visible)
    }

    @Test
    fun aCrampedLargeCellDropsTheLowAndHighBeforeTheChart() {
        val plan = WidgetLayout.plan(everything, widthDp = 230, contentHeightDp = 280, labels = labels)

        assertFalse(WidgetElement.PERIOD_HIGH_LOW in plan.visible)
        assertTrue(plan.hasChart, "the chart outlives everything else")
        assertTrue(WidgetElement.QUICK_AMOUNTS in plan.visible)
    }

    @Test
    fun defaultsGrowWithTheCell() {
        // nobody chose: the pair and the converted amount always, the day
        // change on any cell, the chart from a wide one, the rest from a large one
        val small = WidgetLayout.defaultElementsFor(WidgetSizeClass.SMALL)
        val wide = WidgetLayout.defaultElementsFor(WidgetSizeClass.WIDE)
        val large = WidgetLayout.defaultElementsFor(WidgetSizeClass.LARGE)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE), small)
        assertEquals(small + listOf(WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW), wide)
        assertEquals(everything, large)
        // and each set is what its own cell can actually draw
        assertEquals(WidgetSizeClass.SMALL, WidgetLayout.sizeClassOf(130, 134))
        assertEquals(wide, WidgetLayout.plan(wide, widthDp = 250, contentHeightDp = 134, labels = labels).visible)
        assertEquals(large, WidgetLayout.plan(large, widthDp = 250, contentHeightDp = 384, labels = labels).visible)
    }

    @Test
    fun theArrowIsBilledWhereItIsDrawn() {
        // a square of 0.6 em at the chip's size: 8 dp at 13 sp
        assertEquals(8, wide(original).arrowDp)
    }

    @Test
    fun aSelectionIsReadInItsFixedOrder() {
        val plan = WidgetLayout.plan(
            listOf(WidgetElement.CHART, WidgetElement.RATE, WidgetElement.PAIR, WidgetElement.CHART),
            widthDp = 260, contentHeightDp = 188, labels = labels,
        )

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
    }
}
