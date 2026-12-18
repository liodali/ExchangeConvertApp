package dali.hamza.shared.domain.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The layout rule of the single-market widget: Small (the 2×2 card) drops
 * the least useful additions when the cell is short; Wide and Large have
 * room for everything the user selected. The chart takes what is left
 * after the texts (and, beside them, the quick amounts panel).
 */
class WidgetLayoutTest {

    private val original = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE)
    private val everything = WidgetElement.entries
    private val rate = "1.0834"

    private fun small(elements: List<WidgetElement>, fontScale: Float = 1f, contentHeight: Int = 94) =
        WidgetLayout.plan(elements, widthDp = 110, contentHeightDp = contentHeight, fontScale = fontScale, rateLabel = rate)

    @Test
    fun theOriginalLookIsUnchanged() {
        val plan = small(original)

        assertEquals(original, plan.visible)
        assertEquals(0, plan.chartHeightDp)
        assertFalse(plan.compactRate)
        assertEquals(WidgetSizeClass.SMALL, plan.sizeClass)
    }

    @Test
    fun theSmallChartTakesTheHeightThatIsLeft() {
        val plan = small(original + WidgetElement.CHART)

        // the refresh button rides the pair row at 28 dp, so the chip gives
        // way and the chart takes what is left
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        // 94 − (the pair row 28 + rate 33) − the gap above the chart
        assertEquals(29, plan.chartHeightDp)
    }

    @Test
    fun quickAmountsNeedAWideCell() {
        val tight = small(original + WidgetElement.QUICK_AMOUNTS)
        val wide = WidgetLayout.plan(
            original + WidgetElement.QUICK_AMOUNTS,
            widthDp = 260, contentHeightDp = 188, rateLabel = rate,
        )

        assertFalse(tight.visible.contains(WidgetElement.QUICK_AMOUNTS), "four rows do not fit a 2-column cell")
        assertEquals(WidgetSizeClass.SMALL, tight.sizeClass)
        assertTrue(wide.visible.contains(WidgetElement.QUICK_AMOUNTS))
    }

    @Test
    fun theLeastUsefulAdditionsGoFirst() {
        // in a small cell the two labels do not fit on one line, so they cost double
        val plan = small(everything)

        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART),
            plan.visible,
        )
        // 94 − (the pair row with the refresh button 28 + rate 33) − the gap above the chart
        assertEquals(29, plan.chartHeightDp)
    }

    @Test
    fun aShortCellKeepsOnlyThePairAndTheRate() {
        // 76 dp of content cannot fit the chart on top of the refresh button
        val plan = WidgetLayout.plan(original + WidgetElement.CHART, widthDp = 110, contentHeightDp = 76, rateLabel = rate)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }

    @Test
    fun aRateTooWideForOneLineTakesTheSmallerType() {
        // seven decimals bill 119 dp in the big type: a 2×2 cell has 86
        val sevenDecimals = "0.0068123"
        val narrow = WidgetLayout.plan(original, widthDp = 110, contentHeightDp = 94, rateLabel = sevenDecimals)
        val roomy = WidgetLayout.plan(original, widthDp = 150, contentHeightDp = 134, rateLabel = sevenDecimals)

        assertTrue(narrow.compactRate)
        assertFalse(roomy.compactRate)
        assertEquals(original, narrow.visible)
    }

    @Test
    fun largeTextFitsLess() {
        // at 1.3× the six-character rate no longer fits, so it takes the smaller type
        val plan = small(original + WidgetElement.CHART, fontScale = 1.3f)

        assertTrue(plan.compactRate)
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        // 94 − (the pair row 28 + rate 32) − the gap above the chart
        assertEquals(30, plan.chartHeightDp)
    }

    @Test
    fun theCompactTypeOnlyAddsTheChart() {
        val plan = WidgetLayout.plan(everything, widthDp = 80, contentHeightDp = 94, rateLabel = rate)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(38, plan.chartHeightDp)
    }

    @Test
    fun thePairAndTheRateAreNeverDropped() {
        val plan = WidgetLayout.plan(everything, widthDp = 40, contentHeightDp = 10, rateLabel = rate)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }

    // ---- wide (4×2) and large (4×3+) --------------------------------------

    /** A Pixel launcher's 4×2: 260 dp of content width, 188 dp of height. */
    private fun wide(elements: List<WidgetElement>, contentHeight: Int = 188) =
        WidgetLayout.plan(elements, widthDp = 260, contentHeightDp = contentHeight, rateLabel = rate)

    @Test
    fun aWideCellShowsEverythingTheUserSelected() {
        val plan = wide(everything)

        assertEquals(everything, plan.visible)
        assertEquals(WidgetSizeClass.WIDE, plan.sizeClass)
        // the panel sits beside the texts, so the chart takes the rest:
        // 188 − max(texts 114, panel 68) − the gap above the chart
        assertEquals(70, plan.chartHeightDp)
    }

    @Test
    fun aWideCellThatIsShortDropsByPriority() {
        // a dense launcher's 4×2: content only 94 dp tall
        val plan = wide(everything, contentHeight = 94)

        // the day change gives way before the chart
        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART, WidgetElement.QUICK_AMOUNTS),
            plan.visible,
        )
        // 94 − max(texts 80, panel 68) − the gap above the chart
        assertEquals(22, plan.chartHeightDp)
    }

    @Test
    fun aLargeCellShowsEverythingWithATallChart() {
        // a Pixel 4×3: 260 × 306 dp, content 290 dp tall
        val plan = WidgetLayout.plan(everything, widthDp = 260, contentHeightDp = 290, rateLabel = rate)

        assertEquals(everything, plan.visible)
        assertEquals(WidgetSizeClass.LARGE, plan.sizeClass)
        // 290 − max(texts 171, panel 68)
        assertEquals(96, plan.chartHeightDp)
    }

    @Test
    fun aSelectionIsReadInItsFixedOrder() {
        val plan = WidgetLayout.plan(
            listOf(WidgetElement.CHART, WidgetElement.RATE, WidgetElement.PAIR, WidgetElement.CHART),
            widthDp = 260, contentHeightDp = 188, rateLabel = rate,
        )

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
    }
}
