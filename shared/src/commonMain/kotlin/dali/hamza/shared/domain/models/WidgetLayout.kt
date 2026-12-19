package dali.hamza.shared.domain.models

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Which of the widget's three layouts a cell gets — Small (the 2-column
 * card), Wide (4 columns, under three rows) or Large (4 columns and at
 * least three rows).
 */
enum class WidgetSizeClass { SMALL, WIDE, LARGE }

/**
 * What one render writes, for measuring it. Every string is optional: a
 * null is measured as the widest value it could take.
 */
data class WidgetLayoutLabels(
    val rate: String? = null,
    val amount: String? = null,
    val dayChange: String? = null,
    val date: String? = null,
    val inverse: String? = null,
    val low: String? = null,
    val high: String? = null,
    /** The words over the low and the high ("Low", "High") in the UI's language. */
    val lowLabel: String? = null,
    val highLabel: String? = null,
)

/**
 * What a single-market widget shows at one size — the outcome of
 * [WidgetLayout.plan]. Pure and platform-neutral: the Glance widget, the
 * SwiftUI widget and the config sheet's preview all read the same plan,
 * so the preview never promises what the widget drops.
 */
data class WidgetLayoutPlan(
    /** The elements that fit, top to bottom. */
    val visible: List<WidgetElement>,
    /** Height of the chart's drawing in dp — 0 when the chart is not visible. */
    val chartHeightDp: Int,
    /** Width of the chart's drawing in dp. */
    val chartWidthDp: Int,
    /** Wide: the chart stands in a column right of the texts. */
    val chartBesideTexts: Boolean,
    /** Wide: the quick amounts panel stands right of the texts. */
    val panelBesideTexts: Boolean,
    /** The amount line, the day change and the date share one line. */
    val metaRow: Boolean,
    /** How many lines the inverse rate needs at this width. */
    val inverseRateLines: Int,
    /** "Low …… €40.85" rows instead of two label-over-value columns. */
    val highLowRows: Boolean,
    /** Type sizes in sp, resolved — the renderers draw exactly these. */
    val rateSp: Int,
    val pairSp: Int,
    val amountSp: Int,
    val textSp: Int,
    val dateSp: Int,
    val smallSp: Int,
    val valueSp: Int,
    val panelLabelSp: Int,
    val panelValueSp: Int,
    /** The side of the day change's drawn arrow, in dp — what the row reserved for it. */
    val arrowDp: Int,
    /** Heights in dp at the current font scale — what the layout reserved. */
    val metaHeightDp: Int,
    val highLowHeightDp: Int,
    val panelHeightDp: Int,
    val compact: Boolean,
    val sizeClass: WidgetSizeClass,
) {
    val hasChart: Boolean get() = chartHeightDp > 0

    /** A wide cell too short for the pair label drops it and grows the rate. */
    val flat: Boolean get() = WidgetElement.PAIR !in visible && sizeClass == WidgetSizeClass.WIDE

    /** The refresh button rides the header row of the Large layout. */
    val showsRefresh: Boolean get() = sizeClass == WidgetSizeClass.LARGE
}

/**
 * The layout rule of the single-market widget — a small converter: the
 * amount line under the big converted number, the day change as an arrow,
 * the chart with the range's low and high under it, quick amounts last.
 *
 * **Small** (a 2-column cell, square or tall): everything stacks, the
 * chart takes the height that is left, and when the cell is too short the
 * least important additions are dropped — never silently clipped.
 *
 * **Wide** (4 columns, under 3 rows): the chart stands beside the texts;
 * without a chart, the quick amounts panel does. A cell too short for the
 * pair label drops it and gives the rate the big type instead.
 *
 * **Large** (4 columns, 3 rows and more): everything stacks under a
 * header with the refresh button; the amount, the day change and the
 * date share one line.
 *
 * The line heights below come from a rendered widget: a line of text is
 * 1.35 × its size (Roboto with its font padding), rounded up with a
 * margin.
 */
object WidgetLayout {
    /** Vertical padding the widget keeps above and below its content. */
    const val PADDING_VERTICAL_DP = 8

    /**
     * Horizontal padding around the content. It only limits how wide a
     * line may grow — the content is start-aligned — so it is kept as
     * narrow as the look allows.
     */
    const val PADDING_HORIZONTAL_DP = 12

    /** Space above every appended element. */
    const val GAP_DP = 4

    /** Between the texts and the chart or the panel standing beside them. */
    const val COLUMN_GAP_DP = 8

    /** A cell is a Wide/Large candidate from this width up (a 4-column cell). */
    const val WIDE_MIN_WIDTH_DP = 230

    /** …and a Large from this content height up (3 rows or more). */
    const val LARGE_MIN_CONTENT_HEIGHT_DP = 280

    /** Below this width the texts switch to the compact type. */
    const val COMPACT_BELOW_WIDTH_DP = 90

    /** A 2×2 cell as the old `cells × 74 − 2` formula gives it — the size assumed when none is reported. */
    const val SMALL_CELL_DP = 110

    const val CHART_MIN_DP = 22
    const val CHART_WIDE_MIN_DP = 18
    const val CHART_LARGE_MIN_DP = 30
    const val CHART_SMALL_MAX_DP = 56

    /** The chart's share of the content width when it stands beside the texts. */
    const val CHART_BESIDE_SHARE = 0.4f

    /** The refresh button: a round disc in the Large layout's header row. */
    const val REFRESH_BUTTON_DP = 30
    const val REFRESH_ICON_DP = 16

    /** The quick amounts panel beside the texts (wide). */
    const val PANEL_WIDTH_DP = 96
    const val PANEL_PADDING_DP = 8
    const val PANEL_COMPACT_PADDING_DP = 5
    const val PANEL_GAP_DP = 5
    const val PANEL_COMPACT_GAP_DP = 3
    const val PANEL_CORNER_DP = 14

    /** Between the low and the high columns. */
    const val HIGH_LOW_GAP_DP = 24

    /** Between the amount, the day change and the date on one line. */
    const val META_GAP_DP = 10

    /** Between a day change and its arrow. */
    const val CHIP_ARROW_GAP_DP = 3

    /** The drawn arrow beside a day change: a square of this many em at the text's size. */
    private const val CHIP_ARROW_EM = 0.6

    // Type sizes in sp.
    const val PAIR_SP = 12
    const val SMALL_PAIR_SP = 11
    const val COMPACT_PAIR_SP = 9
    const val TEXT_SP = 13
    const val SMALL_TEXT_SP = 11
    const val COMPACT_TEXT_SP = 9
    const val LABEL_SP = 10
    const val SMALL_LABEL_SP = 9
    const val COMPACT_LABEL_SP = 8
    const val VALUE_SP = 13
    const val SMALL_VALUE_SP = 10
    const val COMPACT_VALUE_SP = 9
    const val PANEL_LABEL_SP = 13
    const val PANEL_VALUE_SP = 13
    const val PANEL_COMPACT_LABEL_SP = 10
    const val PANEL_COMPACT_VALUE_SP = 11
    const val FLAT_RATE_SP = 34

    /** The rate's type sizes, largest first; it takes the first that fits on one line. */
    val SMALL_RATE_LADDER = intArrayOf(22, 17, 13)
    val COMPACT_RATE_LADDER = intArrayOf(17, 13)
    val WIDE_RATE_LADDER = intArrayOf(26, 20, 15)

    /** A rendered line of text is this many times its size. */
    private const val LINE_FACTOR = 1.35

    /**
     * Ascending priority when a cell runs out of space: the first one here
     * is dropped first. The pair label and the converted amount are never
     * dropped, and the chart is the reason the widget is configurable, so
     * it outlives everything else.
     */
    private val DROP_ORDER = listOf(
        WidgetElement.PERIOD_HIGH_LOW,
        WidgetElement.QUICK_AMOUNTS,
        WidgetElement.INVERSE_RATE,
        WidgetElement.DATE,
        WidgetElement.DAY_CHANGE,
        WidgetElement.CHART,
    )

    // The widest labels a widget can have — measured when the real values are not known yet.
    private const val WIDEST_RATE_LABEL = "1,234.56 XXX"
    private const val WIDEST_AMOUNT_LABEL = "10,000,000 XXX"
    private const val WIDEST_CHIP_LABEL = "100.00%"
    private const val WIDEST_DATE_LABEL = "Dec 31"
    private const val WIDEST_INVERSE_LABEL = "1 XXX = 0.0000000 XXX"
    private const val WIDEST_VALUE_LABEL = "1,234.56 XXX"
    private const val WIDEST_LOW_HIGH_LABEL = "High"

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
     * What a market widget shows when nobody chose: the bigger the cell,
     * the more it carries. The pair label and the converted amount are
     * always in.
     */
    fun defaultElementsFor(sizeClass: WidgetSizeClass): List<WidgetElement> = when (sizeClass) {
        WidgetSizeClass.SMALL -> listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE)
        WidgetSizeClass.WIDE -> listOf(
            WidgetElement.PAIR,
            WidgetElement.RATE,
            WidgetElement.DAY_CHANGE,
            WidgetElement.CHART,
            WidgetElement.PERIOD_HIGH_LOW,
        )
        WidgetSizeClass.LARGE -> listOf(
            WidgetElement.PAIR,
            WidgetElement.RATE,
            WidgetElement.DAY_CHANGE,
            WidgetElement.DATE,
            WidgetElement.INVERSE_RATE,
            WidgetElement.CHART,
            WidgetElement.PERIOD_HIGH_LOW,
            WidgetElement.QUICK_AMOUNTS,
        )
    }

    /** Height of a text line of [sp] at [fontScale]. */
    fun lineDp(sp: Int, fontScale: Float): Int = ceil(LINE_FACTOR * sp * fontScale.coerceAtLeast(1f) + 1).toInt()

    /** Height of the quick amounts panel: four rows, their gaps and its padding. */
    fun panelHeightDp(rowSp: Int, paddingDp: Int, gapDp: Int, fontScale: Float): Int =
        2 * paddingDp + 4 * lineDp(rowSp, fontScale) + 3 * gapDp

    /**
     * Decide what fits.
     *
     * @param elements the selection in any order — pass
     * [WidgetConfig.effectiveElements] for the pair label to be kept, and
     * leave out anything without its data (no series → no chart).
     * @param widthDp the widget's width.
     * @param contentHeightDp the height the content may use — the widget's
     * height less [PADDING_VERTICAL_DP] twice.
     * @param labels the strings as they will be drawn; a null is measured
     * as the widest value it could take.
     * @param fontScale the system font scale; text grows with it.
     */
    fun plan(
        elements: List<WidgetElement>,
        widthDp: Int,
        contentHeightDp: Int,
        labels: WidgetLayoutLabels = WidgetLayoutLabels(),
        fontScale: Float = 1f,
    ): WidgetLayoutPlan {
        val scale = fontScale.coerceAtLeast(1f)
        val sizeClass = sizeClassOf(widthDp, contentHeightDp)
        val compact = widthDp < COMPACT_BELOW_WIDTH_DP
        val contentWidth = (widthDp - 2 * PADDING_HORIZONTAL_DP).coerceAtLeast(1)

        fun line(sp: Int): Int = lineDp(sp, scale)
        fun width(text: String, sp: Int): Int = estimateTextWidthDp(text, sp, scale)

        // ---- the arrangement ------------------------------------------------
        val chartWanted = WidgetElement.CHART in elements
        val chartBeside = sizeClass == WidgetSizeClass.WIDE && chartWanted
        val panelBeside = sizeClass == WidgetSizeClass.WIDE && !chartWanted && WidgetElement.QUICK_AMOUNTS in elements
        val chartWidth = if (chartBeside) (contentWidth * CHART_BESIDE_SHARE).roundToInt() else contentWidth
        val textsWidth = when {
            chartBeside -> contentWidth - COLUMN_GAP_DP - chartWidth
            panelBeside -> contentWidth - COLUMN_GAP_DP - PANEL_WIDTH_DP
            else -> contentWidth
        }.coerceAtLeast(1)

        // ---- type sizes -----------------------------------------------------
        val pairSp = when {
            compact -> COMPACT_PAIR_SP
            sizeClass == WidgetSizeClass.SMALL -> SMALL_PAIR_SP
            else -> PAIR_SP
        }
        val textSp = when {
            compact -> COMPACT_TEXT_SP
            sizeClass == WidgetSizeClass.SMALL -> SMALL_TEXT_SP
            else -> TEXT_SP
        }
        val dateSp = if (compact) textSp else textSp - 1
        val smallSp = when {
            compact -> COMPACT_LABEL_SP
            sizeClass == WidgetSizeClass.SMALL -> SMALL_LABEL_SP
            else -> LABEL_SP
        }
        val valueSp = when {
            compact -> COMPACT_VALUE_SP
            sizeClass == WidgetSizeClass.SMALL -> SMALL_VALUE_SP
            else -> VALUE_SP
        }
        val panelLabelSp = if (panelBeside) PANEL_COMPACT_LABEL_SP else PANEL_LABEL_SP
        val panelValueSp = if (panelBeside) PANEL_COMPACT_VALUE_SP else PANEL_VALUE_SP

        val amountText = labels.amount ?: WIDEST_AMOUNT_LABEL
        var amountSp = textSp
        if (width(amountText, amountSp) > textsWidth) amountSp -= 2

        val chipText = labels.dayChange ?: WIDEST_CHIP_LABEL
        val dateText = labels.date ?: WIDEST_DATE_LABEL
        fun arrowDp(): Int = ceil(CHIP_ARROW_EM * textSp * scale).toInt()
        fun chipWidth(): Int = width(chipText, textSp) + CHIP_ARROW_GAP_DP + arrowDp()

        // ---- what sits under the amount --------------------------------------
        // on a wide or a large cell the amount, the day change and the date
        // share one line — unless the amount and the day change do not fit on
        // it together; then the day change takes its own line, as on a small
        // cell, where the lines under the amount get air above them
        val chipWanted = WidgetElement.DAY_CHANGE in elements
        val amountAndChipFit = !chipWanted || width(amountText, amountSp) + META_GAP_DP + chipWidth() <= textsWidth
        // beside a chart the texts column is narrow: the day change takes its
        // own line there — unless the cell is too short for that (see "flat" below)
        var metaRow = sizeClass != WidgetSizeClass.SMALL && !chartBeside && amountAndChipFit
        val ownLine = if (sizeClass == WidgetSizeClass.SMALL) GAP_DP else 0
        fun metaHeight(list: List<WidgetElement>, oneLine: Boolean = metaRow): Int {
            val amount = line(amountSp)
            if (!oneLine) return amount + if (WidgetElement.DAY_CHANGE in list) ownLine + line(textSp) else 0
            if (WidgetElement.DAY_CHANGE !in list && WidgetElement.DATE !in list) return amount
            return max(amount, line(textSp))
        }

        val rateText = labels.rate ?: WIDEST_RATE_LABEL
        val ladder = when {
            compact -> COMPACT_RATE_LADDER
            sizeClass == WidgetSizeClass.SMALL -> SMALL_RATE_LADDER
            else -> WIDE_RATE_LADDER
        }
        fun fittingRate(sizes: IntArray): Int = sizes.firstOrNull { width(rateText, it) <= textsWidth } ?: sizes.last()

        // a wide cell too short for the pair label above the rate drops the
        // label and gives the rate the big type when that fits
        var flat = false
        var rateSp = fittingRate(ladder)
        if (sizeClass == WidgetSizeClass.WIDE && contentHeightDp < line(pairSp) + line(rateSp) + metaHeight(elements)) {
            flat = true
            // a flat cell beside a chart has one line under the rate, not two
            if (chartBeside && amountAndChipFit) metaRow = true
            if (line(FLAT_RATE_SP) + metaHeight(elements) <= contentHeightDp && width(rateText, FLAT_RATE_SP) <= textsWidth) {
                rateSp = FLAT_RATE_SP
            }
        }

        fun dateSharesTheMetaRow(): Boolean {
            var used = width(amountText, amountSp)
            if (WidgetElement.DAY_CHANGE in elements) used += META_GAP_DP + chipWidth()
            return used + META_GAP_DP + width(dateText, dateSp) <= textsWidth
        }

        // ---- what may be drawn at all ---------------------------------------
        var kept = elements.distinct().sortedBy { it.ordinal }.filter { element ->
            when {
                element == WidgetElement.PAIR && flat -> false
                // the compact type adds nothing but the chart to the pair and the converted amount
                compact && element != WidgetElement.PAIR && element != WidgetElement.RATE && element != WidgetElement.CHART -> false
                // the panel needs a wide cell, and cannot stand beside a chart
                element == WidgetElement.QUICK_AMOUNTS && (sizeClass == WidgetSizeClass.SMALL || chartBeside) -> false
                element == WidgetElement.DATE && metaRow && !dateSharesTheMetaRow() -> false
                else -> true
            }
        }

        // ---- low / high -----------------------------------------------------
        val lowText = labels.low ?: WIDEST_VALUE_LABEL
        val highText = labels.high ?: WIDEST_VALUE_LABEL
        val lowLabel = labels.lowLabel ?: WIDEST_LOW_HIGH_LABEL
        val highLabel = labels.highLabel ?: WIDEST_LOW_HIGH_LABEL
        val labelWidth = max(width(lowLabel, smallSp), width(highLabel, smallSp))
        val columnWidth = max(
            max(labelWidth, width(lowText, valueSp)),
            max(labelWidth, width(highText, valueSp)),
        )
        val highLowWidth = if (chartBeside) chartWidth else contentWidth
        val highLowRows = 2 * columnWidth + HIGH_LOW_GAP_DP > highLowWidth
        val highLowHeight = if (highLowRows) 2 * line(valueSp) else line(smallSp) + line(valueSp)

        val inverseText = labels.inverse ?: WIDEST_INVERSE_LABEL
        val inverseLines = if (textsWidth >= width(inverseText, smallSp)) 1 else 2

        // ---- the heights ----------------------------------------------------
        fun cost(element: WidgetElement, list: List<WidgetElement>): Int = when (element) {
            // the refresh button is the taller of the header row
            WidgetElement.PAIR -> if (sizeClass == WidgetSizeClass.LARGE) REFRESH_BUTTON_DP else line(pairSp)
            // the amount line — and, stacked, the day change's own line under it — ride with the rate
            WidgetElement.RATE -> line(rateSp) + metaHeight(list)
            WidgetElement.DAY_CHANGE -> 0
            WidgetElement.DATE -> if (metaRow) 0 else GAP_DP + line(dateSp)
            WidgetElement.INVERSE_RATE -> GAP_DP + line(smallSp) * inverseLines
            // the chart's height is the variable; the low / high and the panel are counted below
            else -> 0
        }
        fun texts(list: List<WidgetElement>): Int = list.sumOf { cost(it, list) }
        fun underChart(list: List<WidgetElement>): Int =
            if (WidgetElement.PERIOD_HIGH_LOW in list) GAP_DP + highLowHeight else 0

        val chartMin = when (sizeClass) {
            WidgetSizeClass.LARGE -> CHART_LARGE_MIN_DP
            WidgetSizeClass.WIDE -> CHART_WIDE_MIN_DP
            else -> CHART_MIN_DP
        }
        val panelHeight = panelHeightDp(
            rowSp = panelValueSp,
            paddingDp = if (panelBeside) PANEL_COMPACT_PADDING_DP else PANEL_PADDING_DP,
            gapDp = if (panelBeside) PANEL_COMPACT_GAP_DP else PANEL_GAP_DP,
            fontScale = scale,
        )
        // the height the whole selection needs at its minimum
        fun needed(list: List<WidgetElement>): Int {
            val chart = WidgetElement.CHART in list
            val panel = WidgetElement.QUICK_AMOUNTS in list
            return when {
                chartBeside -> max(texts(list), (if (chart) GAP_DP + chartMin else 0) + underChart(list))
                panelBeside -> max(texts(list), panelHeight) + underChart(list)
                else -> texts(list) + underChart(list) +
                    (if (panel) GAP_DP + panelHeight else 0) +
                    (if (chart) GAP_DP + chartMin else 0)
            }
        }
        while (needed(kept) > contentHeightDp) {
            val victim = DROP_ORDER.firstOrNull { it in kept } ?: break
            kept = kept - victim
        }

        // ---- the chart takes what is left ----------------------------------
        val chartHeight = if (WidgetElement.CHART in kept) {
            // beside the texts the chart tops its own column; stacked, it takes what is left under the rest
            val rest = if (chartBeside) {
                contentHeightDp - underChart(kept)
            } else {
                contentHeightDp - (needed(kept) - (GAP_DP + chartMin)) - GAP_DP
            }
            val height = rest.coerceAtLeast(chartMin)
            if (sizeClass == WidgetSizeClass.SMALL) min(height, CHART_SMALL_MAX_DP) else height
        } else {
            0
        }

        return WidgetLayoutPlan(
            visible = kept,
            chartHeightDp = chartHeight,
            chartWidthDp = chartWidth,
            chartBesideTexts = chartBeside,
            panelBesideTexts = panelBeside && WidgetElement.QUICK_AMOUNTS in kept,
            metaRow = metaRow,
            inverseRateLines = inverseLines,
            highLowRows = highLowRows,
            arrowDp = arrowDp(),
            rateSp = rateSp,
            pairSp = pairSp,
            amountSp = amountSp,
            textSp = textSp,
            dateSp = dateSp,
            smallSp = smallSp,
            valueSp = valueSp,
            panelLabelSp = panelLabelSp,
            panelValueSp = panelValueSp,
            metaHeightDp = metaHeight(kept),
            highLowHeightDp = highLowHeight,
            panelHeightDp = panelHeight,
            compact = compact,
            sizeClass = sizeClass,
        )
    }

    /**
     * Width of one line of sans-serif text, in whole dp. Each kind of
     * character is billed at the wider of Roboto's regular and bold
     * advances, rounded up (a digit 0.60 em, the percent sign 0.75, a
     * space 0.24) — measured on a rendered widget — and the total is
     * rounded up again, so a line that is planned as fitting really fits.
     */
    private fun estimateTextWidthDp(text: String, sp: Int, fontScale: Float): Int {
        var em = 0.0
        for (c in text) {
            em += when {
                c.isDigit() || c == '=' || c == '+' -> 0.60
                c == '.' || c == ',' -> 0.27
                c == ' ' -> 0.24
                c == '/' -> 0.38
                c == '%' -> 0.75
                c.isUpperCase() -> 0.68
                else -> 0.66
            }
        }
        return ceil(em * sp * fontScale).toInt()
    }
}
