package dali.hamza.shared.domain.models

import dali.hamza.shared.common.DateUtils
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToLong

/**
 * How the single-market widget writes its numbers — money the way people
 * read it, not a raw exchange rate. Locale-stable on purpose (Western
 * digits, "." and ","), like the rest of the app's numbers. Pure Kotlin:
 * the Android widget, the config sheet's preview and (later) the iOS
 * widget all write the same strings.
 */

/**
 * An amount without its currency: whole from 100 ("205", "1,083"), two
 * decimals from 1 ("41.07"), four from 0.01 ("0.0391"), six below — so a
 * price never shows digits that are only noise.
 */
fun formatWidgetNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    val magnitude = abs(value)
    val decimals = when {
        magnitude >= 99.995 -> 0
        magnitude >= 0.99995 -> 2
        magnitude >= 0.009_999_5 -> 4
        else -> 6
    }
    val factor = POW10[decimals]
    val scaled = (magnitude * factor).roundToLong()
    val text = groupThousands(scaled / factor) +
        if (decimals == 0) "" else "." + (scaled % factor).toString().padStart(decimals, '0')
    return if (value < 0 && scaled != 0L) "-$text" else text
}

/**
 * A money amount with its currency: "€41.07" when the currency has a sign
 * of its own, "41.07 TND" with its code when it does not (the ISO way).
 */
fun formatWidgetMoney(value: Double, code: String, symbol: String?): String {
    val number = formatWidgetNumber(value)
    return if (symbol != null) "$symbol$number" else "$number $code"
}

/**
 * "1,000 CZK" — the base side of a conversion. A whole amount is written
 * whole ("1", not "1.00").
 */
fun formatWidgetAmount(value: Double, code: String): String = formatWidgetCount(value) + " " + code

/**
 * A price with its currency — the widget's main number. From one unit up
 * it always keeps its cents ("€937.50", "€41.07"), where a whole number
 * would read as a different price; under one unit it shows four decimals
 * ("€0.0411"), which a cent cannot carry. Whole from 100 is only for the
 * quick amounts panel, which has to stay narrow ([formatWidgetMoney]).
 */
fun formatWidgetPrice(value: Double, code: String, symbol: String?): String {
    val number = when {
        !value.isFinite() -> formatWidgetNumber(value)
        abs(value) >= 0.99995 -> {
            val scaled = (abs(value) * 100).roundToLong()
            (if (value < 0 && scaled != 0L) "-" else "") + groupThousands(scaled / 100) +
                "." + (scaled % 100).toString().padStart(2, '0')
        }
        abs(value) >= 0.009_999_5 -> {
            val scaled = (abs(value) * 10_000).roundToLong()
            (if (value < 0 && scaled != 0L) "-" else "") + "0." + scaled.toString().padStart(4, '0')
        }
        else -> formatWidgetNumber(value)
    }
    return if (symbol != null) "$symbol$number" else "$number $code"
}

/** "1" · "1,000" — a count or an amount: whole numbers are written whole. */
fun formatWidgetCount(value: Double): String =
    if (value.isFinite() && abs(value - round(value)) < 1e-9) groupThousands(value.roundToLong()) else formatWidgetNumber(value)

/**
 * The unit exchange rate with the design's precision ladder — two decimals
 * from 100, four from 1, five from 0.01, seven below ("149.25", "1.0834",
 * "0.92302", "0.0068123").
 */
fun formatUnitRate(rate: Double): String {
    if (rate.isNaN() || rate.isInfinite()) return "—"
    val decimals = when {
        rate >= 100.0 -> 2
        rate >= 1.0 -> 4
        rate >= 0.01 -> 5
        else -> 7
    }
    val factor = POW10[decimals]
    val scaled = (abs(rate) * factor).roundToLong()
    val text = groupThousands(scaled / factor) + "." + (scaled % factor).toString().padStart(decimals, '0')
    return if (rate < 0 && scaled != 0L) "-$text" else text
}

/** "0.10" — a day change in percent, without its sign (the arrow carries it). */
fun formatWidgetPercent(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    val scaled = (abs(value) * 100).roundToLong()
    return (scaled / 100).toString() + "." + (scaled % 100).toString().padStart(2, '0')
}

private val POW10 = longArrayOf(1L, 10L, 100L, 1_000L, 10_000L, 100_000L, 1_000_000L, 10_000_000L)

/** "1234567" → "1,234,567". */
private fun groupThousands(whole: Long): String {
    if (whole in -999..999) return whole.toString()
    val digits = abs(whole).toString()
    val groups = mutableListOf<String>()
    var index = digits.length % 3
    if (index > 0) groups += digits.substring(0, index)
    while (index < digits.length) {
        groups += digits.substring(index, index + 3)
        index += 3
    }
    val text = groups.joinToString(",")
    return if (whole < 0) "-$text" else text
}

/**
 * Everything the single-market widget writes for one pair, resolved once
 * per render. The widget, the config sheet's preview and the layout rule
 * all read the same strings, so what is measured is what is drawn.
 */
class WidgetLabels(
    config: WidgetConfig,
    snapshot: WidgetSnapshot,
    series: WidgetSeries?,
    /** The quote currency's sign ("€"), or null to write its code. */
    quoteSymbol: String?,
) {
    /** "1,000 CZK" — what the big number converts. */
    val amount: String = formatWidgetAmount(config.baseAmount, config.base)

    /** "€41.07" — [WidgetConfig.baseAmount] of the base, in the quote, cents and all. */
    val rate: String = formatWidgetPrice(config.baseAmount * snapshot.rate, config.quote, quoteSymbol)

    /** Day change in percent; null without a previous close. */
    val dayDeltaPercent: Double? = snapshot.dayDeltaPercent

    /** Two points make a line: one point is not a series. */
    val hasSeries: Boolean = (series?.points?.size ?: 0) >= 2

    /**
     * ISO day of the rate shown: the series' last point when there is a
     * series, otherwise the day of the last fetch.
     */
    val lastDay: String? =
        series?.points?.lastOrNull()?.day?.takeIf { it.isNotBlank() }
            ?: if (snapshot.fetchedAt > 0L) DateUtils.toIsoDate(DateUtils.epochDayOf(snapshot.fetchedAt)) else null

    /** "1 EUR = 24.3479 CZK" — null for a rate that cannot be inverted. */
    val inverse: String? =
        if (snapshot.rate > 0.0) "1 ${config.quote} = ${formatUnitRate(1.0 / snapshot.rate)} ${config.base}" else null

    /** The range's low and high, in the widget's own amount. */
    val low: String? = series?.low?.let { formatWidgetPrice(config.baseAmount * it, config.quote, quoteSymbol) }
    val high: String? = series?.high?.let { formatWidgetPrice(config.baseAmount * it, config.quote, quoteSymbol) }

    /**
     * The quick amounts panel's rows: the preset in the base, its value in
     * the quote, written compact (whole from 100) so four rows fit a narrow
     * panel. The preset goes without its code — the amount line above has
     * said which currency this is.
     */
    val quickRows: List<Pair<String, String>> = QUICK_AMOUNT_PRESETS.map { preset ->
        formatWidgetNumber(preset) to formatWidgetMoney(preset * snapshot.rate, config.quote, quoteSymbol)
    }
}
