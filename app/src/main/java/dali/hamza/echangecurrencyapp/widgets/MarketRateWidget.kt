package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dali.hamza.echangecurrencyapp.R
import dali.hamza.echangecurrencyapp.ui.MainActivity
import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_AMOUNT
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_THEME
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetLayoutLabels
import dali.hamza.shared.domain.models.WidgetLayoutPlan
import dali.hamza.shared.domain.models.WidgetLabels
import dali.hamza.shared.domain.models.WidgetSizeClass
import dali.hamza.shared.domain.models.formatUnitRate
import dali.hamza.shared.domain.models.formatWidgetPercent
import dali.hamza.shared.platform.currencySymbol
import dali.hamza.shared.platform.currentLanguageTag
import dali.hamza.shared.ui.DeepLinkNav
import dali.hamza.shared.ui.theme.WidgetTheme
import org.koin.mp.KoinPlatform
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * The single configurable market widget — a small converter with the
 * market's chart. The big number is what [WidgetConfig.baseAmount] of the
 * base currency buys ("€41.07" for "1,000 CZK"), under it the day change,
 * then the additions the user switched on.
 *
 * **Small** (a 2-column cell): everything stacks, the chart taking the
 * height that is left. **Wide** (4 columns, under three rows): the chart
 * stands beside the texts — or the quick amounts panel when there is no
 * chart. **Large** (4 columns, 3 rows and more): everything stacks under a
 * header with a refresh button. The launcher reports the cell and the
 * composition re-lays out.
 *
 * Which elements show is the user's choice ([WidgetConfig.elements]); the
 * color scheme is [WidgetConfig.theme]. Tap opens the app on the pair.
 */
class MarketRateCardWidget : GlanceAppWidget() {

    // re-render on every cell-size change
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = manager.getAppWidgetId(id)
        val repository = KoinPlatform.getKoin()?.get<WidgetsRepository>()

        // Self-configuration: launchers like Funtouch place the widget
        // WITHOUT running the config activity — adopt the design stashed by
        // the in-app widget designer (size, theme, amount, elements), else
        // the pair stashed by the add flow, with what a cell of this size
        // shows by default.
        if (repository?.configs()?.none { it.id == appWidgetId.toString() } == true) {
            val designed = repository.takePendingConfig()
            val pending = repository.takePendingPair()
            val config = designed?.copy(id = appWidgetId.toString(), removed = false)
                ?: pending?.let { pair ->
                    WidgetConfig(
                        id = appWidgetId.toString(),
                        base = pair.first,
                        quote = pair.second,
                        amount = DEFAULT_WIDGET_AMOUNT,
                        elements = WidgetLayout.defaultElementsFor(sizeClassOf(context, id)),
                        theme = DEFAULT_WIDGET_THEME,
                    )
                }
            config?.let {
                repository.saveConfig(it)
                WidgetRefreshScheduler.refreshNow(context)
            }
        }

        // The store is not read here on purpose — see MarketRateContent.
        provideContent {
            MarketRateContent(repository, appWidgetId)
        }
    }
}

/** A chart's bitmap and the box it is drawn in. */
private data class ChartArt(val bitmap: Bitmap, val widthDp: Int, val heightDp: Int)

/** The widget's words in the language the app is showing. */
internal class WidgetStrings(val pair: String, val low: String, val high: String, val refresh: String) {
    companion object {
        /** For a render that has no context to ask (the plain layout rule). */
        val PLAIN = WidgetStrings(pair = "", low = "Low", high = "High", refresh = "Refresh")
    }
}

/** What one render read from the store: the config, its data, its theme, and what fits. */
private class MarketRender(
    val config: WidgetConfig?,
    /** The widget's numbers; null before the first snapshot lands. */
    val labels: WidgetLabels?,
    val theme: WidgetTheme,
    val plan: WidgetLayoutPlan?,
    val words: WidgetStrings,
    /** The day of the rate, as it is written ("Dec 17"); null without one. */
    val date: String?,
    val chart: ChartArt?,
    val refreshIcon: Bitmap?,
)

/**
 * Bumped on every write to the widget store.
 *
 * A widget's composition lives as long as Glance keeps its session open,
 * and `GlanceAppWidget.update()` does not run `provideGlance` again on a
 * running session. So the composition reads the store itself, and reads
 * it again whenever this changes.
 */
private object WidgetStore {
    private val writes = AtomicLong(0L)
    val revision = mutableStateOf(0L)

    /** The revision to read the store with; hooks the repository up on first use. */
    fun revisionOf(repository: WidgetsRepository): Long {
        repository.onStoreChanged = { revision.value = writes.incrementAndGet() }
        return revision.value
    }
}

/**
 * One render's read of the store: the config, its data, its theme, and
 * what fits. The config sheet's preview runs the same [marketWidgetPlan]
 * on the same numbers, so it never shows what the widget then drops.
 */
private fun readMarketWidget(
    context: Context,
    repository: WidgetsRepository?,
    appWidgetId: Int,
    size: DpSize,
    fontScale: Float,
    languageTag: String,
): MarketRender {
    val config = repository?.configs()?.firstOrNull { it.id == appWidgetId.toString() }
    val theme = WidgetTheme.fromStored(config?.theme)
    if (repository == null || config == null || config.removed) {
        return MarketRender(config, null, theme, null, WidgetStrings.PLAIN, null, null, null)
    }
    val words = widgetStrings(context, config.base, config.quote, languageTag)
    val snapshot = repository.snapshotFor(config)
    if (snapshot == null) {
        return MarketRender(config, null, theme, null, words, null, null, null)
    }
    val series = repository.seriesFor(config)
    val labels = WidgetLabels(config, snapshot, series, currencySymbol(config.quote, languageTag))
    val date = formatWidgetDate(labels.lastDay, languageTag)
    val plan = marketWidgetPlan(config, labels, size, fontScale, words, date)
    val density = context.resources.displayMetrics.density
    // the line wears the theme accent when it rises over the range, the negative tint when it falls
    val rising = series?.isRising ?: true
    val line = (if (rising) theme.accent else theme.negative).toArgb()
    val fill = (if (rising) theme.chartFill else theme.negative.copy(alpha = theme.chartFill.alpha)).toArgb()
    val chart = series
        ?.takeIf { plan.hasChart && it.points.size >= 2 }
        ?.let { s ->
            ChartArt(
                bitmap = SparklineRenderer.render(
                    values = s.points.map { it.rate },
                    widthPx = (plan.chartWidthDp * density).roundToInt().coerceAtLeast(2),
                    heightPx = (plan.chartHeightDp * density).roundToInt().coerceAtLeast(2),
                    lineArgb = line,
                    fillArgb = fill,
                    density = density,
                ),
                widthDp = plan.chartWidthDp,
                heightDp = plan.chartHeightDp,
            )
        }
    val refreshIcon = if (plan.showsRefresh) {
        RefreshIconRenderer.render(
            sizePx = (WidgetLayout.REFRESH_BUTTON_DP * density).roundToInt().coerceAtLeast(2),
            discArgb = theme.control.toArgb(),
            iconArgb = theme.textPrimary.toArgb(),
            density = density,
        )
    } else {
        null
    }
    return MarketRender(
        config,
        labels,
        theme,
        plan,
        words,
        date,
        chart,
        refreshIcon,
    )
}

/** Which arrangement the launcher's smallest cell for this instance gets; Small when it reports none. */
private suspend fun sizeClassOf(context: Context, id: GlanceId): WidgetSizeClass {
    val smallest = GlanceAppWidgetManager(context).getAppWidgetSizes(id).minByOrNull { it.width.value }
        ?: return WidgetSizeClass.SMALL
    return WidgetLayout.sizeClassOf(
        widthDp = smallest.width.value.roundToInt(),
        contentHeightDp = smallest.height.value.roundToInt() - 2 * WidgetLayout.PADDING_VERTICAL_DP,
    )
}

/**
 * What [config] can draw right now at [size]. An element without its data
 * — no series for the chart or the low / high, no previous close for the
 * day change — gives its place back to the others. Pure: the config
 * sheet's preview runs this same function, so it never shows what the
 * widget then drops.
 *
 * @param dateText the day of the rate as it will be written, or null.
 */
internal fun marketWidgetPlan(
    config: WidgetConfig,
    labels: WidgetLabels,
    size: DpSize,
    fontScale: Float,
    words: WidgetStrings = WidgetStrings.PLAIN,
    dateText: String? = null,
): WidgetLayoutPlan {
    val width = size.width.value.roundToInt().coerceAtLeast(1)
    val height = size.height.value.roundToInt().coerceAtLeast(1)
    val drawable = config.effectiveElements.filter { element ->
        when (element) {
            WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW -> labels.hasSeries
            WidgetElement.DAY_CHANGE -> labels.dayDeltaPercent != null
            WidgetElement.INVERSE_RATE -> labels.inverse != null
            else -> true
        }
    }
    return WidgetLayout.plan(
        elements = drawable,
        widthDp = width,
        contentHeightDp = height - 2 * WidgetLayout.PADDING_VERTICAL_DP,
        labels = WidgetLayoutLabels(
            rate = labels.rate,
            amount = labels.amount,
            dayChange = labels.dayDeltaPercent?.let(::formatWidgetPercent),
            date = dateText,
            inverse = labels.inverse,
            low = labels.low,
            high = labels.high,
            lowLabel = words.low,
            highLabel = words.high,
        ),
        fontScale = fontScale,
    )
}

/**
 * The widget's words in the language the app is showing. The app's own
 * language override lives below the system's configuration on Android 12
 * and older, so the strings are resolved for that language explicitly —
 * on every version the widget then reads like the app.
 */
internal fun widgetStrings(context: Context, base: String, quote: String, languageTag: String): WidgetStrings {
    val resources = localizedResources(context, languageTag)
    return WidgetStrings(
        pair = resources.getString(R.string.widget_pair_label, base, quote),
        low = resources.getString(R.string.widget_low),
        high = resources.getString(R.string.widget_high),
        refresh = resources.getString(R.string.widget_refresh),
    )
}

private var cachedLanguageTag: String? = null
private var cachedResources: Resources? = null

private fun localizedResources(context: Context, languageTag: String): Resources {
    cachedResources?.let { if (cachedLanguageTag == languageTag) return it }
    // from the application, so the cache never holds on to a screen
    val app = context.applicationContext
    val override = Configuration(app.resources.configuration).apply {
        setLocale(Locale.forLanguageTag(languageTag))
    }
    val resources = app.createConfigurationContext(override).resources
    cachedLanguageTag = languageTag
    cachedResources = resources
    return resources
}

/** "Dec 17" — the day of a rate, in the app's language. */
internal fun formatWidgetDate(isoDay: String?, languageTag: String): String? {
    val epochDay = isoDay?.let { DateUtils.epochDayOf(it) } ?: return null
    val format = SimpleDateFormat("MMM d", Locale.forLanguageTag(languageTag))
    // the ISO day is a civil date: read it at noon UTC wherever the phone is
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(epochDay * 86_400_000L + 43_200_000L))
}

/**
 * The smallest size the launcher reports for a widget — a 2×2 cell when it
 * reports none. Android 12+ hosts list their exact sizes in dp
 * (`appWidgetSizes`); older ones only give the dp bounds.
 */
fun smallestWidgetSize(options: Bundle): DpSize {
    val reported = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, android.util.SizeF::class.java) ?: emptyList()
    if (reported.isNotEmpty()) {
        return DpSize(reported.minOf { it.width }.dp, reported.minOf { it.height }.dp)
    }
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    return if (minWidth > 0 && minHeight > 0) {
        DpSize(minWidth.dp, minHeight.dp)
    } else {
        DpSize(WidgetLayout.SMALL_CELL_DP.dp, WidgetLayout.SMALL_CELL_DP.dp)
    }
}

/**
 * The platform's own widget corner radius where it has one (Android 12+),
 * so the card's corners meet the launcher's mask exactly — a radius of our
 * own would either be cut by that mask or leave gaps inside it. Rounded
 * corners are an outline clip, which only the launcher's hardware
 * rendering shows; before Android 12 the fallback is for a launcher that
 * rounds widgets itself.
 */
private fun platformCornerRadius(inner: Boolean): GlanceModifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return GlanceModifier.cornerRadius(if (inner) WidgetLayout.PANEL_CORNER_DP.dp else 24.dp)
    }
    return GlanceModifier.cornerRadius(
        if (inner) android.R.dimen.system_app_widget_inner_radius else android.R.dimen.system_app_widget_background_radius,
    )
}

/** Widget tap → the app's HISTORY page for this pair. */
internal fun pairHistoryIntent(context: Context, base: String, quote: String): Intent =
    Intent(context, MainActivity::class.java)
        .putExtra(DeepLinkNav.EXTRA_ROUTE, "history")
        .putExtra(DeepLinkNav.EXTRA_PAIR_BASE, base)
        .putExtra(DeepLinkNav.EXTRA_PAIR_QUOTE, quote)

/** Rates keep the design's precision ladder (shared with the other widgets). */
internal fun formatRate(rate: Double): String = formatUnitRate(rate)

@Composable
private fun MarketRateContent(repository: WidgetsRepository?, appWidgetId: Int) {
    val context = LocalContext.current
    val revision = if (repository != null) WidgetStore.revisionOf(repository) else 0L
    // launcher-reported size — this composition's own cell
    val options = androidx.glance.appwidget.LocalAppWidgetOptions.current
    val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: WidgetLayout.SMALL_CELL_DP
    val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: WidgetLayout.SMALL_CELL_DP
    val fontScale = context.resources.configuration.fontScale
    val languageTag = currentLanguageTag()
    val render = remember(revision, widthDp, heightDp, fontScale, languageTag) {
        readMarketWidget(context, repository, appWidgetId, DpSize(widthDp.dp, heightDp.dp), fontScale, languageTag)
    }
    val theme = render.theme
    val config = render.config

    val action = if (config != null) {
        actionStartActivity(pairHistoryIntent(context, config.base, config.quote))
    } else {
        actionStartActivity(
            Intent(context, MarketRateWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
    val root = GlanceModifier
        .fillMaxSize()
        .background(theme.surface)
        .then(platformCornerRadius(inner = false))
        .clickable(action)
        .padding(
            horizontal = WidgetLayout.PADDING_HORIZONTAL_DP.dp,
            vertical = WidgetLayout.PADDING_VERTICAL_DP.dp,
        )

    Box(modifier = root) {
        when {
            // forgotten from the app — dead state until the launcher
            // removal finishes it (tap just opens the app)
            config?.removed == true -> {
                Text("Removed", style = theme.tStyle(theme.textMuted, 11.sp, bold = false))
                Text("Long-press to delete", style = theme.tStyle(theme.textMuted, 9.sp, bold = false))
            }
            config == null -> {
                Text("Pick a market", style = theme.tStyle(theme.textSecondary, 12.sp, bold = false))
            }
            render.plan == null || render.labels == null -> {
                // placed, but the first snapshot has not landed yet
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Text(render.words.pair, maxLines = 1, style = theme.tStyle(theme.textSecondary, 11.sp, bold = false))
                    Text("…", style = theme.tStyle(theme.textPrimary, 24.sp))
                }
            }
            else -> MarketBody(render)
        }
    }
}

// ---- the three layouts -------------------------------------------------------

@Composable
private fun MarketBody(render: MarketRender) {
    val plan = render.plan ?: return
    when (plan.sizeClass) {
        WidgetSizeClass.SMALL -> Column(
            modifier = GlanceModifier.fillMaxSize(),
            // without a chart to fill the cell, sit the block in the middle so
            // the card uses its full size instead of leaving a strip at the bottom
            verticalAlignment = if (plan.hasChart) Alignment.Top else Alignment.CenterVertically,
        ) {
            TextsColumn(render, plan)
            UnderTheTexts(render, plan)
        }
        WidgetSizeClass.WIDE -> WideBody(render, plan)
        WidgetSizeClass.LARGE -> Column(modifier = GlanceModifier.fillMaxSize()) {
            HeaderRow(render, plan)
            RateText(render, plan)
            MetaLine(render, plan)
            InverseText(render, plan)
            UnderTheTexts(render, plan)
            if (WidgetElement.QUICK_AMOUNTS in plan.visible) {
                Spacer(modifier = GlanceModifier.height(WidgetLayout.GAP_DP.dp))
                QuickAmountsPanel(render, plan, beside = false)
            }
        }
    }
}

/**
 * Wide: the chart in a column right of the texts; without a chart, the
 * quick amounts panel is what stands beside them; a cell too short for
 * the pair label shows the big number and one line under it.
 */
@Composable
private fun WideBody(render: MarketRender, plan: WidgetLayoutPlan) {
    when {
        plan.chartBesideTexts -> Row(modifier = GlanceModifier.fillMaxSize()) {
            TextsColumn(render, plan, modifier = GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(WidgetLayout.COLUMN_GAP_DP.dp))
            // the chart column is as wide as the chart; the low / high sit under it
            Column(modifier = GlanceModifier.width(plan.chartWidthDp.dp)) {
                UnderTheTexts(render, plan)
            }
        }
        plan.panelBesideTexts -> Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                TextsColumn(render, plan, modifier = GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(WidgetLayout.COLUMN_GAP_DP.dp))
                QuickAmountsPanel(render, plan, beside = true)
            }
            LowHighBlock(render, plan)
        }
        else -> Column(modifier = GlanceModifier.fillMaxSize()) {
            TextsColumn(render, plan)
            LowHighBlock(render, plan)
        }
    }
}

/** The pair label, the converted amount and what belongs under it. */
@Composable
private fun TextsColumn(
    render: MarketRender,
    plan: WidgetLayoutPlan,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(modifier = modifier) {
        if (WidgetElement.PAIR in plan.visible) {
            PairText(render.words.pair, render.theme, plan)
        }
        RateText(render, plan)
        if (plan.metaRow) MetaLine(render, plan) else StackedMeta(render, plan)
        InverseText(render, plan)
    }
}

/** The chart with the low and the high under it — or, without a chart, the low and the high alone. */
@Composable
private fun UnderTheTexts(render: MarketRender, plan: WidgetLayoutPlan) {
    if (plan.hasChart) {
        Spacer(modifier = GlanceModifier.height(WidgetLayout.GAP_DP.dp))
        render.chart?.let { chart ->
            Image(
                provider = ImageProvider(chart.bitmap),
                contentDescription = null,
                modifier = GlanceModifier
                    .width(chart.widthDp.dp)
                    .height(chart.heightDp.dp),
                contentScale = ContentScale.FillBounds,
            )
        }
    }
    LowHighBlock(render, plan)
}

/** Large: the pair label with the refresh disc at the end of its row. */
@Composable
private fun HeaderRow(render: MarketRender, plan: WidgetLayoutPlan) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PairText(render.words.pair, render.theme, plan, modifier = GlanceModifier.defaultWeight())
        render.refreshIcon?.let { icon ->
            Image(
                provider = ImageProvider(icon),
                contentDescription = render.words.refresh,
                modifier = GlanceModifier
                    .size(WidgetLayout.REFRESH_BUTTON_DP.dp)
                    .clickable(actionRunCallback<RefreshMarketAction>()),
            )
        }
    }
}

// ---- the pieces ---------------------------------------------------------------

@Composable
private fun PairText(text: String, theme: WidgetTheme, plan: WidgetLayoutPlan, modifier: GlanceModifier = GlanceModifier) {
    Text(
        text,
        maxLines = 1,
        style = theme.tStyle(theme.textSecondary, plan.pairSp.sp, bold = false),
        modifier = modifier,
    )
}

@Composable
private fun RateText(render: MarketRender, plan: WidgetLayoutPlan) {
    Text(
        render.labels?.rate ?: "…",
        maxLines = 1,
        style = render.theme.tStyle(render.theme.textPrimary, plan.rateSp.sp),
    )
}

@Composable
private fun AmountText(render: MarketRender, plan: WidgetLayoutPlan, modifier: GlanceModifier = GlanceModifier) {
    Text(
        render.labels?.amount ?: "",
        maxLines = 1,
        style = render.theme.tStyle(render.theme.textSecondary, plan.amountSp.sp, bold = false),
        modifier = modifier,
    )
}

/** "0.10% ↑" — the change without its sign; the arrow carries it. */
@Composable
private fun DayChangeText(render: MarketRender, plan: WidgetLayoutPlan) {
    val delta = render.labels?.dayDeltaPercent ?: return
    val rising = delta >= 0
    val color = if (rising) render.theme.accent else render.theme.negative
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            formatWidgetPercent(delta) + "%",
            maxLines = 1,
            style = render.theme.tStyle(color, plan.textSp.sp),
        )
        Spacer(modifier = GlanceModifier.width(WidgetLayout.CHIP_ARROW_GAP_DP.dp))
        // drawn, not typed: the glyph is missing from some phones' fonts
        Image(
            provider = ImageProvider(if (rising) R.drawable.widget_arrow_up else R.drawable.widget_arrow_down),
            contentDescription = null,
            modifier = GlanceModifier.size(plan.arrowDp.dp),
            colorFilter = ColorFilter.tint(ColorProvider(color)),
        )
    }
}

@Composable
private fun DateText(render: MarketRender, plan: WidgetLayoutPlan) {
    Text(
        render.date ?: "",
        maxLines = 1,
        style = render.theme.tStyle(render.theme.textMuted, plan.dateSp.sp, bold = false),
    )
}

@Composable
private fun InverseText(render: MarketRender, plan: WidgetLayoutPlan) {
    if (WidgetElement.INVERSE_RATE !in plan.visible) return
    Text(
        render.labels?.inverse ?: "",
        maxLines = plan.inverseRateLines,
        style = render.theme.tStyle(render.theme.textSecondary, plan.smallSp.sp, bold = false),
        modifier = GlanceModifier.padding(top = WidgetLayout.GAP_DP.dp),
    )
}

/** One line: the amount, the day change, the date. */
@Composable
private fun MetaLine(render: MarketRender, plan: WidgetLayoutPlan) {
    val showsChange = WidgetElement.DAY_CHANGE in plan.visible
    val showsDate = WidgetElement.DATE in plan.visible && render.date != null
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // wrap-content, so the day change follows the amount closely, as in
        // the design — the plan only chose one line for what it measured to fit
        AmountText(render, plan)
        if (showsChange) {
            Spacer(modifier = GlanceModifier.width(WidgetLayout.META_GAP_DP.dp))
            DayChangeText(render, plan)
        }
        if (showsDate) {
            Spacer(modifier = GlanceModifier.width(WidgetLayout.META_GAP_DP.dp))
            DateText(render, plan)
        }
    }
}

/** Stacked: the amount, then the day change and the date on their own lines. */
@Composable
private fun StackedMeta(render: MarketRender, plan: WidgetLayoutPlan) {
    Column {
        AmountText(render, plan)
        // on the small card the lines under the amount get air above them
        val gap = if (plan.sizeClass == WidgetSizeClass.SMALL) WidgetLayout.GAP_DP.dp else 0.dp
        if (WidgetElement.DAY_CHANGE in plan.visible) {
            Spacer(modifier = GlanceModifier.height(gap))
            DayChangeText(render, plan)
        }
        if (WidgetElement.DATE in plan.visible && render.date != null) {
            Spacer(modifier = GlanceModifier.height(WidgetLayout.GAP_DP.dp))
            DateText(render, plan)
        }
    }
}

/**
 * The range's low and high. Two label-over-value columns when they fit
 * side by side; on a narrow widget "Low …… €40.85" rows instead.
 */
@Composable
private fun LowHighBlock(render: MarketRender, plan: WidgetLayoutPlan, modifier: GlanceModifier = GlanceModifier) {
    if (WidgetElement.PERIOD_HIGH_LOW !in plan.visible) return
    val low = render.labels?.low ?: return
    val high = render.labels?.high ?: return
    val theme = render.theme
    Column(modifier = modifier) {
        Spacer(modifier = GlanceModifier.height(WidgetLayout.GAP_DP.dp))
        if (plan.highLowRows) {
            LowHighRow(render.words.low, low, theme, plan)
            LowHighRow(render.words.high, high, theme, plan)
        } else {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Column {
                    LowHighLabel(render.words.low, theme, plan)
                    LowHighValue(low, theme, plan)
                }
                Spacer(modifier = GlanceModifier.width(WidgetLayout.HIGH_LOW_GAP_DP.dp))
                Column {
                    LowHighLabel(render.words.high, theme, plan)
                    LowHighValue(high, theme, plan)
                }
            }
        }
    }
}

@Composable
private fun LowHighRow(label: String, value: String, theme: WidgetTheme, plan: WidgetLayoutPlan) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            maxLines = 1,
            style = theme.tStyle(theme.textMuted, plan.smallSp.sp, bold = false),
            modifier = GlanceModifier.defaultWeight(),
        )
        Text(value, maxLines = 1, style = theme.tStyle(theme.textPrimary, plan.valueSp.sp))
    }
}

@Composable
private fun LowHighLabel(label: String, theme: WidgetTheme, plan: WidgetLayoutPlan) {
    Text(label, maxLines = 1, style = theme.tStyle(theme.textMuted, plan.smallSp.sp, bold = false))
}

@Composable
private fun LowHighValue(value: String, theme: WidgetTheme, plan: WidgetLayoutPlan) {
    Text(value, maxLines = 1, style = theme.tStyle(theme.textPrimary, plan.valueSp.sp))
}

/** The quick amounts panel: four presets with each converted at the current rate. */
@Composable
private fun QuickAmountsPanel(render: MarketRender, plan: WidgetLayoutPlan, beside: Boolean) {
    val theme = render.theme
    val rows = render.labels?.quickRows ?: return
    val padding = if (beside) WidgetLayout.PANEL_COMPACT_PADDING_DP else WidgetLayout.PANEL_PADDING_DP
    val gap = if (beside) WidgetLayout.PANEL_COMPACT_GAP_DP else WidgetLayout.PANEL_GAP_DP
    val panel = if (beside) {
        // wrap-content: the panel is as wide as its rows
        GlanceModifier.width(WidgetLayout.PANEL_WIDTH_DP.dp)
    } else {
        GlanceModifier.fillMaxWidth()
    }
    Column(
        modifier = panel
            .background(theme.panel)
            // the platform's inner radius: the outer one less the widget's padding
            .then(platformCornerRadius(inner = true))
            .padding(horizontal = WidgetLayout.PANEL_PADDING_DP.dp, vertical = padding.dp),
    ) {
        rows.forEachIndexed { index, (amount, value) ->
            if (index > 0) Spacer(modifier = GlanceModifier.height(gap.dp))
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    amount,
                    maxLines = 1,
                    style = theme.tStyle(theme.textSecondary, plan.panelLabelSp.sp, bold = false),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(value, maxLines = 1, style = theme.tStyle(theme.textPrimary, plan.panelValueSp.sp))
            }
        }
    }
}

private fun WidgetTheme.tStyle(color: Color, size: TextUnit, bold: Boolean = true) = TextStyle(
    color = ColorProvider(color),
    fontSize = size,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
)

/** Refresh tap — refetch the rates; the store change repaints this widget. */
class RefreshMarketAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetRefreshScheduler.refreshNow(context)
        MarketRateCardWidget().update(context, glanceId)
    }
}
