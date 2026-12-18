package dali.hamza.shared.domain.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The layout rule of the dynamic single-market widget: a fixed order, a
 * chart that takes the height that is left, a rate that only keeps the big
 * type while it fits on one line, and — when the cell is too short — the
 * least important additions dropped instead of clipped.
 */
class WidgetLayoutTest {

    private val original = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE)
    private val everything = WidgetElement.entries

    /** A six-character rate: 77 dp in the big type by the widget's own estimate. */
    private val rate = "1.0834"

    /** A 2×2 cell: 110 dp square, less the widget's 8 + 8 dp of vertical padding. */
    private fun small(elements: List<WidgetElement>, fontScale: Float = 1f) =
        WidgetLayout.plan(elements, widthDp = 110, contentHeightDp = 94, fontScale = fontScale, rateLabel = rate)

    @Test
    fun theOriginalLookIsUnchanged() {
        val plan = small(original)

        assertEquals(original, plan.visible)
        assertEquals(0, plan.chartHeightDp)
        assertFalse(plan.compactRate, "a six-character rate fits a 2×2 cell in the big type")
    }

    @Test
    fun theChartTakesTheHeightThatIsLeft() {
        val plan = small(original + WidgetElement.CHART)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.CHART), plan.visible)
        // 94 − (pair 15 + rate 33 + chip 19 + gap 4)
        assertEquals(23, plan.chartHeightDp)
    }

    @Test
    fun aRoomyCellShowsEverything() {
        // no real labels: the widest possible ones have to fit for everything to stay
        val plan = WidgetLayout.plan(everything, widthDp = 150, contentHeightDp = 134)

        assertEquals(everything, plan.visible)
        // 134 − (15 + 33 + 19 + 17 + 4 + 17)
        assertEquals(29, plan.chartHeightDp)
        assertFalse(plan.compactRate)
        assertEquals(1, plan.inverseRateLines)
        assertFalse(plan.highLowStacked)
    }

    @Test
    fun theLeastUsefulAdditionsGoFirst() {
        // in a 2×2 cell the two labels do not fit on one line, so they cost double
        val plan = small(everything)

        assertEquals(
            listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.CHART),
            plan.visible,
        )
        assertEquals(23, plan.chartHeightDp)
        assertEquals(2, plan.inverseRateLines)
        assertTrue(plan.highLowStacked)
    }

    @Test
    fun theChartOutlivesTheDayChange() {
        // the wave's circle at 110 dp leaves its content 76 dp
        val plan = WidgetLayout.plan(original + WidgetElement.CHART, widthDp = 110, contentHeightDp = 76, rateLabel = rate)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(24, plan.chartHeightDp)
    }

    @Test
    fun theChartStopsGrowing() {
        val plan = WidgetLayout.plan(original + WidgetElement.CHART, widthDp = 110, contentHeightDp = 200, rateLabel = rate)

        assertEquals(WidgetLayout.CHART_MAX_DP, plan.chartHeightDp)
    }

    @Test
    fun aLabelThatFitsNeedsOneLine() {
        val labels = "H 1.1042" to "L 1.0871"
        val withLabels = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.INVERSE_RATE, WidgetElement.PERIOD_HIGH_LOW)
        val real = WidgetLayout.plan(withLabels, widthDp = 110, contentHeightDp = 134, rateLabel = rate, inverseLabel = "1 EUR = 1.0830 USD", highLowLabels = labels)
        // without the real values the widest possible label is assumed
        val assumed = WidgetLayout.plan(withLabels, widthDp = 110, contentHeightDp = 134, rateLabel = rate)

        assertEquals(1, real.inverseRateLines)
        assertFalse(real.highLowStacked)
        assertEquals(2, assumed.inverseRateLines)
        assertTrue(assumed.highLowStacked)
    }

    @Test
    fun aRateTooWideForOneLineTakesTheSmallerType() {
        // seven decimals — 119 dp in the big type by the estimate
        val narrow = WidgetLayout.plan(original, widthDp = 110, contentHeightDp = 94, rateLabel = "0.0068123")
        val roomy = WidgetLayout.plan(original, widthDp = 150, contentHeightDp = 134, rateLabel = "0.0068123")

        assertTrue(narrow.compactRate, "it would wrap in a 2×2 cell")
        assertFalse(roomy.compactRate, "it fits a roomier cell")
        assertEquals(original, narrow.visible, "the smaller type keeps the original look whole")
    }

    @Test
    fun largeTextFitsLess() {
        // at 1.3× the six-character rate no longer fits, so it too takes the smaller type
        val plan = small(original + WidgetElement.CHART, fontScale = 1.3f)

        assertTrue(plan.compactRate)
        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        // 94 − (pair 20 + rate 32 + gap 4)
        assertEquals(38, plan.chartHeightDp)
    }

    @Test
    fun theCompactTypeOnlyAddsTheChart() {
        val plan = WidgetLayout.plan(everything, widthDp = 80, contentHeightDp = 94, rateLabel = rate)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
        assertEquals(WidgetLayout.CHART_MAX_DP, plan.chartHeightDp)
        assertTrue(plan.compactRate)
    }

    @Test
    fun aSelectionIsReadInItsFixedOrder() {
        val plan = WidgetLayout.plan(
            listOf(WidgetElement.CHART, WidgetElement.RATE, WidgetElement.PAIR, WidgetElement.CHART),
            widthDp = 150, contentHeightDp = 134, rateLabel = rate,
        )

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), plan.visible)
    }

    @Test
    fun thePairAndTheRateAreNeverDropped() {
        val plan = WidgetLayout.plan(everything, widthDp = 40, contentHeightDp = 10, rateLabel = rate)

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE), plan.visible)
        assertEquals(0, plan.chartHeightDp)
    }
}
