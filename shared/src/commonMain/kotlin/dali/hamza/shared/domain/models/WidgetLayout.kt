package dali.hamza.shared.domain.models

import kotlin.math.ceil

/**
 * What a single-market widget shows at one size — the outcome of
 * [WidgetLayout.plan]. Pure and platform-neutral: the Glance widget, the
 * SwiftUI widget and the config sheet's preview all read the same plan,
 * so the preview never promises what the widget drops.
 */
data class WidgetLayoutPlan(
    /** The elements that fit, top to bottom. The pair label and the rate always stay. */
    val visible: List<WidgetElement>,
    /** Height of the chart's drawing in dp — 0 when the chart is not visible. */
    val chartHeightDp: Int,
    /** How many lines the inverse rate needs at this width. */
    val inverseRateLines: Int,
    /** The period high / low stack instead of sitting side by side. */
    val highLowStacked: Boolean,
    /**
     * The rate takes the smaller type. It would not fit on one line
     * otherwise, and a rate that wraps to two lines pushes everything
     * below it out of the widget.
     */
    val compactRate: Boolean,
) {
    val hasChart: Boolean get() = chartHeightDp > 0
}

/**
 * The layout rule of the dynamic single-market widget: the selected
 * elements stack in their fixed order, the chart takes whatever height is
 * left (between [CHART_MIN_DP] and [CHART_MAX_DP]), and when the cell is
 * too short the least important additions are dropped from the bottom of
 * the priority list — never silently clipped.
 *
 * The text heights below were read off a rendered widget at font scale 1
 * (pair 14.9 dp, rate 32.4, chip 17.5, a small line 12.2) and rounded up.
 */
object WidgetLayout {
    /** Vertical padding the widget keeps above and below its content. */
    const val PADDING_VERTICAL_DP = 8

    /**
     * Horizontal padding around the content. It only limits how wide a
     * line may grow — the content is centred — so it is kept as narrow as
     * the look allows: at 20 dp a six-character rate wrapped in a 2×2 cell.
     */
    const val PADDING_HORIZONTAL_DP = 12

    /** Space above every appended element. */
    const val GAP_DP = 4

    const val CHART_MIN_DP = 22
    const val CHART_MAX_DP = 42

    /** Below this width the pair and the rate switch to the smaller type. */
    const val COMPACT_BELOW_WIDTH_DP = 90

    /** A 2×2 cell as the old `cells × 74 − 2` formula gives it — the size assumed when none is reported. */
    const val SMALL_CELL_DP = 110

    /** Space between the high and the low when they share a line. */
    const val HIGH_LOW_GAP_DP = 6

    /**
     * Ascending priority when space runs out: the period high / low goes
     * first, then the inverse rate, then the day change. The chart is the
     * reason the widget is configurable, so it outlives the chip. The pair
     * label and the rate are never dropped.
     */
    private val DROP_ORDER = listOf(
        WidgetElement.PERIOD_HIGH_LOW,
        WidgetElement.INVERSE_RATE,
        WidgetElement.DAY_CHANGE,
        WidgetElement.CHART,
    )

    // Text heights in dp at font scale 1: a line with its font padding,
    // rounded up. The day-change chip includes its own 2 + 2 dp padding.
    private const val PAIR_HEIGHT_DP = 15
    private const val RATE_HEIGHT_DP = 33
    private const val DAY_CHANGE_HEIGHT_DP = 19
    private const val SMALL_TEXT_HEIGHT_DP = 13
    private const val COMPACT_PAIR_HEIGHT_DP = 13
    private const val COMPACT_RATE_HEIGHT_DP = 24

    private const val RATE_SP = 24
    private const val COMPACT_RATE_SP = 17
    private const val SMALL_TEXT_SP = 9

    // The widest labels a widget can have to find room for when the real
    // values are not known yet (a rate below 0.01 prints seven decimals).
    private const val WIDEST_RATE_LABEL = "0.0000000"
    private const val WIDEST_INVERSE_LABEL = "1 XXX = 0.0000000 XXX"
    private const val WIDEST_HIGH_LABEL = "H 0.0000000"
    private const val WIDEST_LOW_LABEL = "L 0.0000000"

    /**
     * Decide what fits.
     *
     * @param elements the selection in any order — pass
     * [WidgetConfig.effectiveElements] for the pair label to be kept.
     * @param widthDp the widget's width.
     * @param contentHeightDp the height the content may use — the widget's
     * height less [PADDING_VERTICAL_DP] twice, and less again for a visual
     * that cannot use its full height.
     * @param fontScale the system font scale; text grows with it.
     * @param rateLabel the rate as it will be drawn, to tell whether it
     * fits on one line; `null` assumes the widest possible.
     * @param inverseLabel the inverse-rate line as it will be drawn, for
     * the same reason.
     * @param highLowLabels the high and low labels as they will be drawn.
     */
    fun plan(
        elements: List<WidgetElement>,
        widthDp: Int,
        contentHeightDp: Int,
        fontScale: Float = 1f,
        rateLabel: String? = null,
        inverseLabel: String? = null,
        highLowLabels: Pair<String, String>? = null,
    ): WidgetLayoutPlan {
        val scale = fontScale.coerceAtLeast(1f)
        val compact = widthDp < COMPACT_BELOW_WIDTH_DP
        val contentWidth = widthDp - 2 * PADDING_HORIZONTAL_DP

        fun textHeight(baseDp: Int): Int = ceil(baseDp * scale).toInt()
        fun width(text: String, sp: Int): Int = estimateTextWidthDp(text, sp, scale)

        // In the compact type nothing but the chart is added to the pair and
        // the rate. The rate drops to the smaller type wherever the big one
        // would not fit on one line.
        val candidates = elements.distinct().sortedBy { it.ordinal }.filter {
            !compact || it == WidgetElement.PAIR || it == WidgetElement.RATE || it == WidgetElement.CHART
        }
        val compactRate = compact || width(rateLabel ?: WIDEST_RATE_LABEL, RATE_SP) > contentWidth
        val inverseLines = if (contentWidth >= width(inverseLabel ?: WIDEST_INVERSE_LABEL, SMALL_TEXT_SP)) 1 else 2
        val highLow = highLowLabels ?: (WIDEST_HIGH_LABEL to WIDEST_LOW_LABEL)
        val highLowStacked = contentWidth <
            width(highLow.first, SMALL_TEXT_SP) + HIGH_LOW_GAP_DP + width(highLow.second, SMALL_TEXT_SP)

        fun cost(element: WidgetElement): Int = when (element) {
            WidgetElement.PAIR -> textHeight(if (compact) COMPACT_PAIR_HEIGHT_DP else PAIR_HEIGHT_DP)
            WidgetElement.RATE -> textHeight(if (compactRate) COMPACT_RATE_HEIGHT_DP else RATE_HEIGHT_DP)
            WidgetElement.DAY_CHANGE -> textHeight(DAY_CHANGE_HEIGHT_DP)
            WidgetElement.INVERSE_RATE -> GAP_DP + textHeight(SMALL_TEXT_HEIGHT_DP) * inverseLines
            WidgetElement.CHART -> GAP_DP // its height is the variable
            WidgetElement.PERIOD_HIGH_LOW ->
                GAP_DP + textHeight(SMALL_TEXT_HEIGHT_DP) * (if (highLowStacked) 2 else 1)
        }
        fun fixed(list: List<WidgetElement>): Int = list.sumOf { cost(it) }

        var kept = candidates
        fun fits(): Boolean =
            fixed(kept) + (if (WidgetElement.CHART in kept) CHART_MIN_DP else 0) <= contentHeightDp
        while (!fits()) {
            val victim = DROP_ORDER.firstOrNull { it in kept } ?: break
            kept = kept - victim
        }

        val chartHeight = if (WidgetElement.CHART in kept) {
            (contentHeightDp - fixed(kept)).coerceIn(CHART_MIN_DP, CHART_MAX_DP)
        } else {
            0
        }
        return WidgetLayoutPlan(
            visible = kept,
            chartHeightDp = chartHeight,
            inverseRateLines = inverseLines,
            highLowStacked = highLowStacked,
            compactRate = compactRate,
        )
    }

    /**
     * Width of one line of bold sans-serif text, in whole dp — deliberately
     * a little generous (uppercase letters are billed at the wide end), so
     * a line that is planned as fitting really fits. A six-character rate
     * at 24 sp measures 75.4 dp and is billed 76.
     */
    private fun estimateTextWidthDp(text: String, sp: Int, fontScale: Float): Int {
        var em = 0.0
        for (c in text) {
            em += when {
                c.isDigit() || c == '=' || c == '+' -> 0.58
                c == '.' || c == ',' -> 0.28
                c == ' ' -> 0.25
                c == '/' -> 0.36
                c.isUpperCase() -> 0.70
                else -> 0.65
            }
        }
        return ceil(em * sp * fontScale).toInt()
    }
}
