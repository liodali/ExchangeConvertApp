package dali.hamza.shared.domain.models

import kotlin.math.ceil

/**
 * Which of the widget's three layouts a cell gets — Small (the 2×2 card),
 * Wide (4×2: chart + quick amounts side by side) or Large (4×3+:
 * everything stacked with a tall chart).
 */
enum class WidgetSizeClass { SMALL, WIDE, LARGE }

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
    /** Small, wide or large layout. */
    val sizeClass: WidgetSizeClass,
) {
    val hasChart: Boolean get() = chartHeightDp > 0
}

/**
 * The layout rule of the single-market widget.
 *
 * **Small** (the 2×2 card): the selected elements stack in their fixed
 * order, the chart takes the height that is left, and when the cell is
 * too short the least important additions are dropped from the bottom of
 * the priority list — never silently clipped.
 *
 * **Wide / Large** (4×2 and up): there is room for everything the user
 * selected — the quick amounts panel sits beside the texts (wide) or full
 * width under the chart (large) — so nothing is dropped; only elements
 * without their data go.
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

    /** A cell is a Wide/Large candidate from this width up (a 4-column cell). */
    const val WIDE_MIN_WIDTH_DP = 230

    /** …and a Large from this content height up (3 rows or more). */
    const val LARGE_MIN_CONTENT_HEIGHT_DP = 280

    const val CHART_MIN_DP = 22
    const val CHART_MAX_DP = 42
    const val CHART_WIDE_MIN_DP = 18
    const val CHART_LARGE_MIN_DP = 30
    // wide and large cells have the height for a statement chart
    const val CHART_LARGE_MAX_DP = 96

    /** Below this width the pair and the rate switch to the smaller type. */
    const val COMPACT_BELOW_WIDTH_DP = 90

    /** A 2×2 cell as the old `cells × 74 − 2` formula gives it — the size assumed when none is reported. */
    const val SMALL_CELL_DP = 110

    /** Space between the high and the low when they share a line. */
    const val HIGH_LOW_GAP_DP = 6

    /** Height of the quick amounts panel (4 rows + its padding), measured on a rendered widget. */
    const val PANEL_HEIGHT_DP = 68

    /**
     * The refresh button that rides the pair row is taller than the pair
     * line itself — the row is as tall as the button.
     */
    const val REFRESH_BUTTON_HEIGHT_DP = 28

    /** Width of the quick amounts panel. */
    const val PANEL_WIDTH_DP = 100

    /**
     * Ascending priority when a Small cell runs out of space: the period
     * high / low goes first, then the inverse rate, then the day change.
     * The chart is the reason the widget is configurable, so it outlives
     * the chip. The pair label and the rate are never dropped, and quick
     * amounts need a wide cell to begin with.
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
     * Which of the widget's three layouts a cell gets. A 4-column cell
     * (250 dp) and up is wide; it becomes Large when it is also at least
     * three rows tall.
     */
    fun sizeClassOf(widthDp: Int, contentHeightDp: Int): WidgetSizeClass = when {
        widthDp >= WIDE_MIN_WIDTH_DP && contentHeightDp >= LARGE_MIN_CONTENT_HEIGHT_DP -> WidgetSizeClass.LARGE
        widthDp >= WIDE_MIN_WIDTH_DP -> WidgetSizeClass.WIDE
        else -> WidgetSizeClass.SMALL
    }

    /**
     * Decide what fits.
     *
     * @param elements the selection in any order — pass
     * [WidgetConfig.effectiveElements] for the pair label to be kept, and
     * leave out anything without its data (no series → no chart).
     * @param widthDp the widget's width.
     * @param contentHeightDp the height the content may use — the widget's
     * height less [PADDING_VERTICAL_DP] twice.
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
        val sizeClass = sizeClassOf(widthDp, contentHeightDp)
        val compact = widthDp < COMPACT_BELOW_WIDTH_DP
        val contentWidth = widthDp - 2 * PADDING_HORIZONTAL_DP

        fun textHeight(baseDp: Int): Int = ceil(baseDp * scale).toInt()
        fun width(text: String, sp: Int): Int = estimateTextWidthDp(text, sp, scale)

        val candidates = elements.distinct().sortedBy { it.ordinal }.filter {
            when {
                // the compact type adds nothing but the chart to the pair and the rate
                compact && it != WidgetElement.PAIR && it != WidgetElement.RATE && it != WidgetElement.CHART -> false
                // the quick amounts panel needs a wide cell to sit in
                it == WidgetElement.QUICK_AMOUNTS && sizeClass == WidgetSizeClass.SMALL -> false
                else -> true
            }
        }
        val compactRate = compact || width(rateLabel ?: WIDEST_RATE_LABEL, RATE_SP) > contentWidth
        val inverseLines = if (contentWidth >= width(inverseLabel ?: WIDEST_INVERSE_LABEL, SMALL_TEXT_SP)) 1 else 2
        val highLow = highLowLabels ?: (WIDEST_HIGH_LABEL to WIDEST_LOW_LABEL)
        val highLowStacked = contentWidth <
            width(highLow.first, SMALL_TEXT_SP) + HIGH_LOW_GAP_DP + width(highLow.second, SMALL_TEXT_SP)

        fun cost(element: WidgetElement): Int = when (element) {
            // the refresh button rides beside the pair and is the taller of the two
            WidgetElement.PAIR -> maxOf(
                textHeight(if (compact) COMPACT_PAIR_HEIGHT_DP else PAIR_HEIGHT_DP),
                REFRESH_BUTTON_HEIGHT_DP,
            )
            WidgetElement.RATE -> textHeight(if (compactRate) COMPACT_RATE_HEIGHT_DP else RATE_HEIGHT_DP)
            WidgetElement.DAY_CHANGE -> textHeight(DAY_CHANGE_HEIGHT_DP)
            WidgetElement.INVERSE_RATE -> GAP_DP + textHeight(SMALL_TEXT_HEIGHT_DP) * inverseLines
            WidgetElement.CHART -> GAP_DP // its height is the variable
            WidgetElement.PERIOD_HIGH_LOW ->
                GAP_DP + textHeight(SMALL_TEXT_HEIGHT_DP) * (if (highLowStacked) 2 else 1)
            // the panel sits beside the texts in a wide cell
            WidgetElement.QUICK_AMOUNTS -> if (sizeClass == WidgetSizeClass.LARGE) GAP_DP + PANEL_HEIGHT_DP else 0
        }

        var kept = candidates
        val chartMin = when (sizeClass) {
            WidgetSizeClass.LARGE -> CHART_LARGE_MIN_DP
            WidgetSizeClass.WIDE -> CHART_WIDE_MIN_DP
            else -> CHART_MIN_DP
        }
        val chartMax = if (sizeClass == WidgetSizeClass.SMALL) CHART_MAX_DP else CHART_LARGE_MAX_DP

        // The chart takes what is left. In a wide cell the texts and the
        // quick amounts panel sit side by side, so the row is as tall as the
        // taller of the two; in a large cell the panel stacks below.
        fun chartFor(list: List<WidgetElement>): Int {
            // the chart's own height is the variable — exclude it and the gap above it
            val texts = list
                .filter { it != WidgetElement.QUICK_AMOUNTS && it != WidgetElement.CHART }
                .sumOf { cost(it) }
            val panel = if (WidgetElement.QUICK_AMOUNTS in list) PANEL_HEIGHT_DP else 0
            return contentHeightDp - maxOf(texts, panel)
        }
        // a cell with a chart needs chartMin of chart space PLUS the gap
        // above it; without a chart it only needs to stay non-negative
        val chartFloor = if (WidgetElement.CHART in kept) chartMin + GAP_DP else 0
        while (chartFor(kept) < chartFloor) {
            val victim = DROP_ORDER.firstOrNull { it in kept } ?: break
            kept = kept - victim
        }

        val chartHeight = if (WidgetElement.CHART in kept) {
            (chartFor(kept) - GAP_DP).coerceIn(chartMin, chartMax)
        } else {
            0
        }
        return WidgetLayoutPlan(
            visible = kept,
            chartHeightDp = chartHeight,
            inverseRateLines = inverseLines,
            highLowStacked = highLowStacked,
            compactRate = compactRate,
            sizeClass = sizeClass,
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
