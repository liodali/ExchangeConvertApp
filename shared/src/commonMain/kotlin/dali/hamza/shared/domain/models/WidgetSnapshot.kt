package dali.hamza.shared.domain.models

import kotlinx.serialization.Serializable

/**
 * Widget types — one entry per picker look. The stored [WidgetConfig.type]
 * is set by the widget itself at self-configuration; old configs carrying
 * the pre-split `MARKET_RATE` value coerce back to [MARKET_CARD]
 * (`coerceInputValues` in the store's Json).
 */
enum class WidgetType {
    MARKET_CARD,
    MARKET_WAVE,
    MARKET_GRID,
    QUICK_CONVERT,
    /** Gold spot per gram (base is always XAU; quote = display fiat). */
    GOLD,
}

/**
 * Predefined building blocks of the single-market widget (MARKET_CARD /
 * MARKET_WAVE). The user toggles them; the order is fixed — it is the
 * declaration order, top to bottom — so a widget never has to be laid
 * out by hand and looks the same on every platform.
 */
enum class WidgetElement {
    /** "EUR to USD" — the widget's identity, always shown. */
    PAIR,
    /**
     * The big number: [WidgetConfig.baseAmount] of [WidgetConfig.base]
     * converted into [WidgetConfig.quote] ("€41.07"), with its amount line
     * ("1,000 CZK") under it.
     */
    RATE,
    /** Day change against the previous close: "0.10% ↑". */
    DAY_CHANGE,
    /** The day of the last rate: "Dec 17". Rides the day change's line. */
    DATE,
    /** The pair the other way round: "1 USD = 0.92 EUR". */
    INVERSE_RATE,
    /** Sparkline of the daily series over [WidgetConfig.chartRange]. */
    CHART,
    /** Lowest and highest of the chart's range, in the widget's own amount. */
    PERIOD_HIGH_LOW,
    /**
     * Quick amounts panel: four presets ([QUICK_AMOUNT_PRESETS]) with each
     * converted at the current rate — needs a wide cell.
     */
    QUICK_AMOUNTS,
    ;

    /** Elements after the day-change chip are additions to the original look. */
    val isAppended: Boolean get() = ordinal > DAY_CHANGE.ordinal
}

/** The quick amounts panel's presets, in the widget's base currency. */
val QUICK_AMOUNT_PRESETS: List<Double> = listOf(100.0, 500.0, 5_000.0, 10_000.0)

/** The amounts the config sheet offers for the widget's own conversion. */
val AMOUNT_PRESETS: List<Double> = listOf(1.0, 10.0, 100.0, DEFAULT_WIDGET_AMOUNT, 10_000.0)

/** What a new widget converts: 1,000 of its base currency. */
const val DEFAULT_WIDGET_AMOUNT: Double = 1_000.0

/** The largest custom amount — anything bigger no longer reads in a widget. */
const val MAX_WIDGET_AMOUNT: Double = 10_000_000.0

/** What the single-market widget showed before it became configurable. */
val DEFAULT_WIDGET_ELEMENTS: List<WidgetElement> = listOf(
    WidgetElement.PAIR,
    WidgetElement.RATE,
    WidgetElement.DAY_CHANGE,
)

/**
 * Window of the daily series behind [WidgetElement.CHART] and
 * [WidgetElement.PERIOD_HIGH_LOW] — the History screen's four ranges.
 */
enum class WidgetChartRange(val label: String, val days: Long) {
    ONE_WEEK("1W", 7),
    ONE_MONTH("1M", 30),
    THREE_MONTHS("3M", 90),
    ONE_YEAR("1Y", 365),
}

/**
 * User configuration for one widget instance.
 *
 * [id] is the host's instance id — Android `appWidgetId` (as string);
 * iOS instances get a UUID when the WidgetKit phase lands.
 */
@Serializable
data class WidgetConfig(
    val id: String,
    val type: WidgetType = WidgetType.MARKET_CARD,
    val base: String,
    val quote: String,
    /**
     * Which predefined elements the single-market widget shows. Configs
     * stored before the widget became configurable carry no such field and
     * decode to [DEFAULT_WIDGET_ELEMENTS] — the look they always had.
     */
    val elements: List<WidgetElement> = DEFAULT_WIDGET_ELEMENTS,
    /** Range of the [WidgetElement.CHART] / [WidgetElement.PERIOD_HIGH_LOW] series. */
    val chartRange: WidgetChartRange = WidgetChartRange.ONE_MONTH,
    /**
     * How much of [base] the big number converts. `null` is a config
     * stored before amounts existed — it reads as 1 ([baseAmount]), the
     * unit rate it always showed.
     */
    val amount: Double? = null,
    /**
     * Widget color theme — a [dali.hamza.shared.ui.theme.WidgetTheme]
     * `stored` name. `null` is a config stored before themes existed, and
     * an unknown name: both read as Graphite, the look they always had.
     */
    val theme: String? = null,
    /**
     * Forgotten from the app: the placed instance renders a dead "Removed"
     * state (providers cannot unplace widgets — the launcher must remove
     * them) and the management list hides it.
     */
    val removed: Boolean = false,
    /**
     * MARKET_GRID only: custom pairs as "BASE/QUOTE" strings (2–3). Empty
     * means "follow the Account market preferences" (the default grid).
     */
    val pairs: List<String> = emptyList(),
    /**
     * GOLD only: mass unit the price is shown in — [dali.hamza.shared.common
     * .MetalPricing.GoldUnit] name (`GRAM`/`TROY_OUNCE`/`KILOGRAM`); null
     * renders the oz default.
     */
    val unit: String? = null,
) {
    val pair: String get() = "$base/$quote"

    /** The amount the widget converts — the stored one when it is usable, else 1. */
    val baseAmount: Double
        get() = amount?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0

    /** Grid pairs — custom when present, otherwise defaults to preferences. */
    val gridPairs: List<Pair<String, String>>
        get() = pairs.mapNotNull { raw ->
            raw.split("/").takeIf { it.size == 2 }?.let { it[0] to it[1] }
        }

    /**
     * The selection in visual order — the pair label kept (a widget must
     * say what it is showing), duplicates and unknown order removed.
     */
    val effectiveElements: List<WidgetElement>
        get() = WidgetElement.entries.filter { it == WidgetElement.PAIR || it in elements }

    /** The widget shows something that needs the daily series. */
    val wantsSeries: Boolean
        get() = WidgetElement.CHART in elements || WidgetElement.PERIOD_HIGH_LOW in elements
}

/**
 * The widget color theme new widgets start from: Graphite, the dark look.
 * The sheet's Theme row switches a widget's theme at any time — the app's
 * palettes (Dinarly, Summer, Orchid, Forest) and a Light look. A config
 * that stores no theme reads as Graphite too — see [WidgetConfig.theme].
 */
const val DEFAULT_WIDGET_THEME = "graphite"

/** One daily rate of a [WidgetSeries]. [day] is an ISO `yyyy-MM-dd`. */
@Serializable
data class WidgetSeriesPoint(val day: String, val rate: Double)

/**
 * The daily series a widget's chart is drawn from — one per pair and
 * range. Kept beside the snapshots (not in SQLDelight) so a widget
 * process never has to open the app database.
 */
@Serializable
data class WidgetSeries(
    val base: String,
    val quote: String,
    val range: WidgetChartRange,
    /** Ascending by day; every rate is finite and > 0. */
    val points: List<WidgetSeriesPoint>,
    val fetchedAt: Long,
) {
    val high: Double? get() = points.maxOfOrNull { it.rate }
    val low: Double? get() = points.minOfOrNull { it.rate }

    /** The line rises over the range (last point not below the first). */
    val isRising: Boolean
        get() = points.size < 2 || points.last().rate >= points.first().rate
}

/**
 * Latest fetched data for one pair — what a widget renders.
 * [prevClose] is the previous session close (day-Δ base); `null` when the
 * historic lookup failed (widget hides the Δ chip).
 */
@Serializable
data class WidgetSnapshot(
    val base: String,
    val quote: String,
    val rate: Double,
    val prevClose: Double? = null,
    val fetchedAt: Long,
) {
    /** Day change in percent; `null` without a [prevClose] baseline. */
    val dayDeltaPercent: Double?
        get() = prevClose?.takeIf { it > 0.0 }?.let { (rate - it) / it * 100.0 }
}
