package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetLayoutPlan
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSizeClass
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.ui.theme.WidgetTheme
import dali.hamza.shared.ui.DeepLinkNav
import dali.hamza.echangecurrencyapp.ui.MainActivity
import org.koin.mp.KoinPlatform
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The single configurable market widget — one widget, three layouts.
 *
 * **Small** (the 2×2 card): pair, rate and the day-change chip, with the
 * optional additions stacking below. **Wide** (4×2): texts left, the quick
 * amounts panel right, the sparkline below, plus a refresh button.
 * **Large** (4×3 and taller): everything stacked with a tall chart and the
 * high / low row. The launcher reports the cell and the composition
 * re-lays out.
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
        // WITHOUT running the config activity — adopt the pair stashed by
        // the Account add flow (or a pin extra handoff) and fetch its rate.
        if (repository?.configs()?.none { it.id == appWidgetId.toString() } == true) {
            repository.takePendingPair()?.let { pending ->
                repository.saveConfig(
                    WidgetConfig(
                        id = appWidgetId.toString(),
                        base = pending.first,
                        quote = pending.second,
                    ),
                )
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

/** What one render read from the store: the config, its data, its theme, and what fits. */
private class MarketRender(
    val config: WidgetConfig?,
    val snapshot: WidgetSnapshot?,
    val series: WidgetSeries?,
    val theme: WidgetTheme,
    val plan: WidgetLayoutPlan?,
    val chart: ChartArt?,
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
): MarketRender {
    val config = repository?.configs()?.firstOrNull { it.id == appWidgetId.toString() }
    val snapshot = config?.let { c -> repository.snapshotFor(c) }
    val series = config?.let { c -> repository.seriesFor(c) }
    val theme = WidgetTheme.fromStored(config?.theme)
    if (config == null || config.removed || snapshot == null) {
        return MarketRender(config, snapshot, series, theme, plan = null, chart = null)
    }
    val plan = marketWidgetPlan(config, snapshot, series, size, fontScale)
    val chart = if (plan.hasChart && series != null && series.points.size >= 2) {
        val density = context.resources.displayMetrics.density
        val width = size.width.value.roundToInt().coerceAtLeast(1)
        val chartWidth = chartWidthDp(width)
        ChartArt(
            bitmap = SparklineRenderer.render(
                values = series.points.map { it.rate },
                widthPx = (chartWidth * density).roundToInt().coerceAtLeast(2),
                heightPx = (plan.chartHeightDp * density).roundToInt().coerceAtLeast(2),
                // the line wears the theme accent when it rises over the
                // range, the negative tint when it falls
                lineArgb = (if (series.isRising) theme.accent else theme.negative).toArgb(),
                fillArgb = theme.chartFill.toArgb(),
                density = density,
            ),
            widthDp = chartWidth,
            heightDp = plan.chartHeightDp,
        )
    } else {
        null
    }
    return MarketRender(config, snapshot, series, theme, plan, chart)
}

/**
 * What [config] can draw right now at [size]. An element without its data
 * — no series for the chart or the high/low, no previous close for the
 * chip — gives its place back to the others, and the quick amounts panel
 * needs a wide cell. Pure: the config sheet's preview runs this same
 * function, so it never shows what the widget then drops.
 */
internal fun marketWidgetPlan(
    config: WidgetConfig,
    snapshot: WidgetSnapshot,
    series: WidgetSeries?,
    size: DpSize,
    fontScale: Float,
): WidgetLayoutPlan {
    val width = size.width.value.roundToInt().coerceAtLeast(1)
    val height = size.height.value.roundToInt().coerceAtLeast(1)
    val drawable = config.effectiveElements.filter { element ->
        when (element) {
            WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW -> (series?.points?.size ?: 0) >= 2
            WidgetElement.DAY_CHANGE -> snapshot.dayDeltaPercent != null
            WidgetElement.INVERSE_RATE -> snapshot.rate > 0.0
            WidgetElement.QUICK_AMOUNTS -> width >= WidgetLayout.WIDE_MIN_WIDTH_DP
            else -> true
        }
    }
    return WidgetLayout.plan(
        elements = drawable,
        widthDp = width,
        contentHeightDp = height - 2 * WidgetLayout.PADDING_VERTICAL_DP,
        fontScale = fontScale,
        rateLabel = formatRate(snapshot.rate),
        inverseLabel = if (snapshot.rate > 0.0) inverseRateLabel(config.base, config.quote, snapshot.rate) else null,
        highLowLabels = highLowLabels(series),
    )
}

/** Width of the chart's drawing: the content width; in a wide cell it shares the row with nothing. */
internal fun chartWidthDp(widthDp: Int): Int =
    (widthDp - 2 * WidgetLayout.PADDING_HORIZONTAL_DP).coerceAtLeast(1)

/** "1 USD = 0.9234 EUR" — the pair the other way round ([base] over [quote]). */
internal fun inverseRateLabel(base: String, quote: String, rate: Double): String =
    "1 $quote = ${formatRate(1.0 / rate)} $base"

/** "H 1.1042" / "L 1.0871" for a series that has points. */
internal fun highLowLabels(series: WidgetSeries?): Pair<String, String>? {
    val high = series?.high ?: return null
    val low = series.low ?: return null
    return "H ${formatRate(high)}" to "L ${formatRate(low)}"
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

/** Widget tap → the app's HISTORY page for this pair. */
internal fun pairHistoryIntent(context: Context, base: String, quote: String): Intent =
    Intent(context, dali.hamza.echangecurrencyapp.ui.MainActivity::class.java)
        .putExtra(DeepLinkNav.EXTRA_ROUTE, "history")
        .putExtra(DeepLinkNav.EXTRA_PAIR_BASE, base)
        .putExtra(DeepLinkNav.EXTRA_PAIR_QUOTE, quote)

/** Rates keep tabular digits and the design's precision ladder. */
internal fun formatRate(rate: Double): String {
    val pattern = when {
        rate >= 100.0 -> "%.2f"
        rate >= 1.0 -> "%.4f"
        rate >= 0.01 -> "%.5f"
        else -> "%.7f"
    }
    return pattern.format(Locale.US, rate)
}

@Composable
private fun MarketRateContent(repository: WidgetsRepository?, appWidgetId: Int) {
    val context = LocalContext.current
    val revision = if (repository != null) WidgetStore.revisionOf(repository) else 0L
    // launcher-reported size — this composition's own cell
    val options = androidx.glance.appwidget.LocalAppWidgetOptions.current
    val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: WidgetLayout.SMALL_CELL_DP
    val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: WidgetLayout.SMALL_CELL_DP
    val fontScale = context.resources.configuration.fontScale
    val render = remember(revision, widthDp, heightDp, fontScale) {
        readMarketWidget(context, repository, appWidgetId, DpSize(widthDp.dp, heightDp.dp), fontScale)
    }
    val theme = render.theme
    val config = render.config
    val snapshot = render.snapshot
    val series = render.series
    val plan = render.plan
    val visible = plan?.visible.orEmpty()
    val sizeClass = plan?.sizeClass ?: WidgetSizeClass.SMALL
    val wide = sizeClass != WidgetSizeClass.SMALL
    val compact = widthDp < WidgetLayout.COMPACT_BELOW_WIDTH_DP
    val pairSize = if (compact) 9.sp else 11.sp
    // the rate drops to the smaller type wherever the big one would not fit
    // on one line
    val rateSize = if (compact || plan?.compactRate == true) 17.sp else 24.sp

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
        .cornerRadius(24.dp)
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
                Text("Removed", style = theme.tStyle(theme.textMuted, 11.sp))
                Text("Long-press to delete", style = theme.tStyle(theme.textMuted, 9.sp, bold = false))
            }
            config == null -> {
                Text("Pick a market", style = theme.tStyle(theme.textSecondary, 12.sp))
            }
            else -> Column(modifier = GlanceModifier.fillMaxSize()) {
                // the refresh button rides the top-right corner on the wide layouts
                val refreshButton: @Composable () -> Unit = {
                    Box(
                        modifier = GlanceModifier
                            .background(theme.panel)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .clickable(actionRunCallback<RefreshMarketAction>()),
                    ) {
                        Text("⟳", maxLines = 1, style = theme.tStyle(theme.textSecondary, 13.sp))
                    }
                }
                if (!wide) {
                    // SMALL — the original stacked look, themed
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Text(
                            "${config.base}/${config.quote}",
                            maxLines = 1,
                            style = theme.tStyle(theme.textSecondary, pairSize),
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        refreshButton()
                    }
                    if (snapshot == null) {
                        Text("…", style = theme.tStyle(theme.textPrimary, rateSize))
                    } else {
                        Text(formatRate(snapshot.rate), style = theme.tStyle(theme.textPrimary, rateSize))
                        if (WidgetElement.DAY_CHANGE in visible) {
                            snapshot.dayDeltaPercent?.let { delta -> if (!compact) DeltaChip(delta, theme) }
                        }
                        if (WidgetElement.INVERSE_RATE in visible && snapshot.rate > 0.0) {
                            Text(
                                inverseRateLabel(config.base, config.quote, snapshot.rate),
                                modifier = GlanceModifier.padding(top = WidgetLayout.GAP_DP.dp),
                                style = theme.tSmall(),
                                maxLines = plan?.inverseRateLines ?: 1,
                            )
                        }
                        render.chart?.let { chart ->
                            Image(
                                provider = ImageProvider(chart.bitmap),
                                contentDescription = null,
                                modifier = GlanceModifier
                                    .padding(top = WidgetLayout.GAP_DP.dp)
                                    .width(chart.widthDp.dp)
                                    // Glance's padding sits inside a view's fixed size, so the
                                    // gap goes on top of the chart's own height
                                    .height((chart.heightDp + WidgetLayout.GAP_DP).dp),
                                contentScale = ContentScale.FillBounds,
                            )
                        }
                        if (WidgetElement.PERIOD_HIGH_LOW in visible && plan != null) {
                            highLowLabels(series)?.let { (high, low) ->
                                val hl = GlanceModifier.padding(top = WidgetLayout.GAP_DP.dp)
                                if (plan.highLowStacked) {
                                    Column(modifier = hl, horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(high, style = theme.tSmall(), maxLines = 1)
                                        Text(low, style = theme.tSmall(), maxLines = 1)
                                    }
                                } else {
                                    Row(modifier = hl, verticalAlignment = Alignment.CenterVertically) {
                                        Text(high, style = theme.tSmall(), maxLines = 1)
                                        Spacer(modifier = GlanceModifier.width(WidgetLayout.HIGH_LOW_GAP_DP.dp))
                                        Text(low, style = theme.tSmall(), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // WIDE / LARGE — texts left, quick amounts right, chart below
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.Top) {
                            Text(
                                "${config.base}/${config.quote}",
                                maxLines = 1,
                                style = theme.tStyle(theme.textSecondary, 11.sp),
                            )
                            if (snapshot == null) {
                                Text("…", style = theme.tStyle(theme.textPrimary, rateSize))
                            } else {
                                Text(formatRate(snapshot.rate), style = theme.tStyle(theme.textPrimary, rateSize))
                                if (WidgetElement.DAY_CHANGE in visible) {
                                    snapshot.dayDeltaPercent?.let { delta ->
                                        Text(
                                            "${if (delta >= 0) "▲ +" else "▼ -"}%.2f%%".format(Locale.US, abs(delta)),
                                            style = theme.tStyle(
                                                if (delta >= 0) theme.accent else theme.negative,
                                                11.sp,
                                            ),
                                            modifier = GlanceModifier.padding(top = 2.dp),
                                        )
                                    }
                                }
                                if (WidgetElement.INVERSE_RATE in visible && snapshot.rate > 0.0) {
                                    Text(
                                        inverseRateLabel(config.base, config.quote, snapshot.rate),
                                        style = theme.tSmall(),
                                        maxLines = plan?.inverseRateLines ?: 1,
                                        modifier = GlanceModifier.padding(top = WidgetLayout.GAP_DP.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        refreshButton()
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        if (WidgetElement.QUICK_AMOUNTS in visible && snapshot != null) {
                            QuickAmountsPanel(config, snapshot, theme, compactRows = sizeClass == WidgetSizeClass.WIDE)
                        }
                    }
                    render.chart?.let { chart ->
                        Image(
                            provider = ImageProvider(chart.bitmap),
                            contentDescription = null,
                            modifier = GlanceModifier
                                .padding(top = WidgetLayout.GAP_DP.dp)
                                .fillMaxWidth()
                                .height((chart.heightDp + WidgetLayout.GAP_DP).dp),
                            contentScale = ContentScale.FillBounds,
                        )
                    }
                    if (WidgetElement.PERIOD_HIGH_LOW in visible && plan != null) {
                        highLowLabels(series)?.let { (high, low) ->
                            Row(
                                modifier = GlanceModifier
                                    .padding(top = WidgetLayout.GAP_DP.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(high, style = theme.tSmall(), maxLines = 1)
                                Spacer(modifier = GlanceModifier.width(WidgetLayout.HIGH_LOW_GAP_DP.dp))
                                Text(low, style = theme.tSmall(), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun WidgetTheme.tStyle(color: Color, size: TextUnit, bold: Boolean = true) = TextStyle(
    color = ColorProvider(color),
    fontSize = size,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
)

private fun WidgetTheme.tSmall() = tStyle(textSecondary, 9.sp)

/** The quick amounts panel: four presets with each converted at the current rate. */
@Composable
private fun QuickAmountsPanel(
    config: WidgetConfig,
    snapshot: WidgetSnapshot,
    theme: WidgetTheme,
    compactRows: Boolean,
) {
    Column(
        modifier = GlanceModifier
            .background(theme.panel)
            .cornerRadius(14.dp)
            .padding(horizontal = 10.dp, vertical = if (compactRows) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AMOUNT_ROWS.forEachIndexed { index, amount ->
            if (index > 0) Spacer(modifier = GlanceModifier.height(if (compactRows) 2.dp else 4.dp))
            Row(
                // fixed width — fillMaxWidth rows inside a wrap-content panel
                // would stretch the panel across the whole widget
                modifier = GlanceModifier.width((WidgetLayout.PANEL_WIDTH_DP.dp - 20.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    trimAmount(amount),
                    maxLines = 1,
                    style = theme.tStyle(theme.textSecondary, if (compactRows) 9.sp else 10.sp, bold = false),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    formatRate(amount * snapshot.rate),
                    maxLines = 1,
                    style = theme.tStyle(theme.textPrimary, if (compactRows) 10.sp else 11.sp),
                )
            }
        }
    }
}

private val AMOUNT_ROWS = listOf(1.0, 10.0, 100.0, 1000.0)

@Composable
private fun DeltaChip(delta: Double, theme: WidgetTheme) {
    val positive = delta >= 0
    val color = if (positive) theme.accent else theme.negative
    Box(
        modifier = GlanceModifier
            .cornerRadius(10.dp)
            .background(color.copy(alpha = 0.2f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            "${if (positive) "▲ +" else "▼ -"}%.2f%%".format(Locale.US, abs(delta)),
            style = theme.tStyle(color, 10.sp),
        )
    }
}

/** Refresh tap — refetch the rates; the store change repaints this widget. */
class RefreshMarketAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetRefreshScheduler.refreshNow(context)
        MarketRateCardWidget().update(context, glanceId)
    }
}
