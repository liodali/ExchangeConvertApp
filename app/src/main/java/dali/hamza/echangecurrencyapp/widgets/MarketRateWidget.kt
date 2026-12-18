package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.util.SizeF
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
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
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetLayoutPlan
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.ui.theme.LedgerColorPalette
import dali.hamza.shared.ui.theme.LedgerThemeMode
import dali.hamza.shared.ui.theme.resolvePalette
import org.koin.mp.KoinPlatform
import java.util.concurrent.atomic.AtomicLong
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** The two market-widget looks (`ui-design.pen`: `RxvJn` wave blob, `prEnT` card). */
enum class MarketRateVisual { WAVE, CARD }

private fun MarketRateVisual.widgetType(): dali.hamza.shared.domain.models.WidgetType =
    if (this == MarketRateVisual.WAVE) {
        dali.hamza.shared.domain.models.WidgetType.MARKET_WAVE
    } else {
        dali.hamza.shared.domain.models.WidgetType.MARKET_CARD
    }

/** A chart's bitmap and the box it is drawn in. */
private data class ChartArt(val bitmap: Bitmap, val widthDp: Int, val heightDp: Int)

/** What one render read from the store: the config, its data, and what fits. */
private class MarketRender(
    val config: WidgetConfig?,
    val snapshot: WidgetSnapshot?,
    val series: WidgetSeries?,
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
 * Shared engine for the single-market widget; [MarketRateWidget] (wave) and
 * [MarketRateCardWidget] (card) are the picker entries. Which elements a
 * widget shows is the user's choice ([WidgetConfig.elements]); they stack
 * in a fixed order and follow the same rule on both platforms. Tap opens
 * the app.
 */
abstract class BaseMarketRateGlanceWidget(
    private val visual: MarketRateVisual,
) : GlanceAppWidget() {

    // re-render on every cell-size change; backgrounds scale with bounds
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = manager.getAppWidgetId(id)
        val koin = KoinPlatform.getKoin()
        val repository = koin?.get<WidgetsRepository>()
        val storage = koin?.get<ISessionStorage>()

        // Self-configuration: launchers like Funtouch place the widget
        // WITHOUT running the config activity — adopt the pair stashed by
        // the Account add flow (or a pin extra handoff) and fetch its rate.
        if (repository?.configs()?.none { it.id == appWidgetId.toString() } == true) {
            repository.takePendingPair()?.let { pending ->
                repository.saveConfig(
                    WidgetConfig(
                        id = appWidgetId.toString(),
                        type = visual.widgetType(),
                        base = pending.first,
                        quote = pending.second,
                    ),
                )
                WidgetRefreshScheduler.refreshNow(context)
            }
        }

        // accents follow the Account palette (dark surface keeps contrast on
        // any wallpaper)
        val palette = LedgerColorPalette.fromStored(storage?.getColorPalette())
        val mode = LedgerThemeMode.fromStored(storage?.getThemeMode())
        val accent = resolvePalette(mode, palette, systemDark = true).green.toArgb()

        val blob = if (visual == MarketRateVisual.WAVE) WaveBlobRenderer.render(accentArgb = accent) else null

        // The store is not read here on purpose — see MarketRateContent.
        provideContent {
            MarketRateContent(repository, appWidgetId, visual, accent, blob)
        }
    }
}


/** Wave-blob widget — the widget's silhouette IS a circular wave. */
class MarketRateWidget : BaseMarketRateGlanceWidget(MarketRateVisual.WAVE)

/** Rounded-card widget — the classic look (`prEnT` sketch). */
class MarketRateCardWidget : BaseMarketRateGlanceWidget(MarketRateVisual.CARD)

/** The negative tint the day-change chip already uses. */
private val NEGATIVE = Color(0xFFFFB4AB)

/**
 * The smallest size the launcher reports for a widget — the one its plan
 * has to fit, since one composition serves every size bucket. A 2×2 cell
 * when it reports none.
 *
 * Android 12+ hosts list their exact sizes in dp (`appWidgetSizes`, see
 * "Provide flexible widget layouts"); older ones only give the dp bounds.
 */
internal fun smallestWidgetSize(options: Bundle): DpSize {
    val reported = options.reportedSizes()
    if (reported.isNotEmpty()) {
        return DpSize(reported.minOf { it.width }.dp, reported.minOf { it.height }.dp)
    }
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    return if (minWidth > 0 && minHeight > 0) DpSize(minWidth.dp, minHeight.dp) else SMALL_CELL
}

/** Android 12+ hosts: the widget's exact sizes, in dp. */
private fun Bundle.reportedSizes(): List<SizeF> =
    getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java) ?: emptyList()

private val SMALL_CELL = DpSize(WidgetLayout.SMALL_CELL_DP.dp, WidgetLayout.SMALL_CELL_DP.dp)

/**
 * What [config] can draw right now at [size]. An element without its data
 * — no series for the chart, no previous close for the chip — gives its
 * place back to the others. Pure: the config sheet's preview runs this
 * same function, so it never shows what the widget then drops.
 */
internal fun marketWidgetPlan(
    config: WidgetConfig,
    snapshot: WidgetSnapshot,
    series: WidgetSeries?,
    size: DpSize,
    fontScale: Float,
    visual: MarketRateVisual,
): WidgetLayoutPlan {
    val width = size.width.value.roundToInt().coerceAtLeast(1)
    val height = size.height.value.roundToInt().coerceAtLeast(1)
    val drawable = config.effectiveElements.filter { element ->
        when (element) {
            WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW -> (series?.points?.size ?: 0) >= 2
            WidgetElement.DAY_CHANGE -> snapshot.dayDeltaPercent != null
            WidgetElement.INVERSE_RATE -> snapshot.rate > 0.0
            else -> true
        }
    }
    return WidgetLayout.plan(
        elements = drawable,
        widthDp = width,
        contentHeightDp = if (visual == MarketRateVisual.WAVE) {
            // the content sits inside the wave's circle, which is only as
            // tall as the widget's shorter side
            WaveBlobRenderer.contentHeightDp(minOf(width, height))
        } else {
            height - 2 * WidgetLayout.PADDING_VERTICAL_DP
        },
        fontScale = fontScale,
        rateLabel = formatRate(snapshot.rate),
        inverseLabel = if (snapshot.rate > 0.0) inverseRateLabel(config.base, config.quote, snapshot.rate) else null,
        highLowLabels = highLowLabels(series),
    )
}

/** Width of the chart's drawing: the content width, or a share of the wave's circle. */
internal fun chartWidthDp(widthDp: Int, sideDp: Int, visual: MarketRateVisual): Int =
    if (visual == MarketRateVisual.WAVE) {
        WaveBlobRenderer.chartWidthDp(sideDp)
    } else {
        (widthDp - 2 * WidgetLayout.PADDING_HORIZONTAL_DP).coerceAtLeast(1)
    }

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
 * One render's read of the store. The config sheet's preview runs the same
 * [marketWidgetPlan] on the same numbers, so it never shows an element the
 * widget then drops.
 */
private fun readMarketWidget(
    context: Context,
    repository: WidgetsRepository?,
    appWidgetId: Int,
    size: DpSize,
    fontScale: Float,
    visual: MarketRateVisual,
    accentArgb: Int,
): MarketRender {
    val config = repository?.configs()?.firstOrNull { it.id == appWidgetId.toString() }
    val snapshot = config?.let { c -> repository.snapshotFor(c) }
    val series = config?.let { c -> repository.seriesFor(c) }
    if (config == null || config.removed || snapshot == null) {
        return MarketRender(config, snapshot, series, plan = null, chart = null)
    }
    val plan = marketWidgetPlan(
        config = config,
        snapshot = snapshot,
        series = series,
        size = size,
        fontScale = fontScale,
        visual = visual,
    )
    val chart = if (plan.hasChart && series != null && series.points.size >= 2) {
        val width = size.width.value.roundToInt().coerceAtLeast(1)
        val height = size.height.value.roundToInt().coerceAtLeast(1)
        val chartWidth = chartWidthDp(width, minOf(width, height), visual)
        val density = context.resources.displayMetrics.density
        ChartArt(
            bitmap = SparklineRenderer.render(
                values = series.points.map { it.rate },
                widthPx = (chartWidth * density).roundToInt().coerceAtLeast(2),
                heightPx = (plan.chartHeightDp * density).roundToInt().coerceAtLeast(2),
                // the line wears the palette accent when it rises over the
                // range, the negative tint when it falls
                lineArgb = if (series.isRising) accentArgb else NEGATIVE.toArgb(),
                density = density,
            ),
            widthDp = chartWidth,
            heightDp = plan.chartHeightDp,
        )
    } else {
        null
    }
    return MarketRender(config, snapshot, series, plan, chart)
}

/**
 * The widget.
 *
 * The store is read here rather than in `provideGlance`, and read again
 * whenever the store or the cell changes. A composition outlives
 * `provideGlance`: Glance keeps its session running for a while, and
 * `update()` only re-runs `provideGlance` once the session has closed. A
 * widget placed through the config sheet would otherwise go on showing
 * what the launcher's at-drop render read — before any config existed.
 */
@Composable
private fun MarketRateContent(
    repository: WidgetsRepository?,
    appWidgetId: Int,
    visual: MarketRateVisual,
    accentArgb: Int,
    blob: Bitmap?,
) {
    val context = LocalContext.current
    val revision = if (repository != null) WidgetStore.revisionOf(repository) else 0L
    // launcher-reported size — the plan fits this composition's own cell
    val options = androidx.glance.appwidget.LocalAppWidgetOptions.current
    val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: WidgetLayout.SMALL_CELL_DP
    val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: WidgetLayout.SMALL_CELL_DP
    val fontScale = context.resources.configuration.fontScale
    val render = remember(revision, widthDp, heightDp, fontScale, visual) {
        readMarketWidget(context, repository, appWidgetId, DpSize(widthDp.dp, heightDp.dp), fontScale, visual, accentArgb)
    }
    val config = render.config
    val snapshot = render.snapshot
    val series = render.series
    val accent = Color(accentArgb)
    // unconfigured → tapping opens the market picker; configured → history
    val action = if (config == null) {
        actionStartActivity(
            Intent(context, MarketRateWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } else {
        actionStartActivity(pairHistoryIntent(context, config.base, config.quote))
    }
    // compact styling below ~1.5 cells
    val compact = widthDp < 90
    val pairSize = if (compact) 9.sp else 11.sp
    // null while the first snapshot is still on its way — the loading look
    val plan = render.plan
    val visible = plan?.visible.orEmpty()
    // the rate drops to the smaller type wherever the big one would not fit
    // on one line
    val rateSize = if (compact || plan?.compactRate == true) 17.sp else 24.sp
    val root = if (visual == MarketRateVisual.CARD) {
        GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF2A2A2A))
            .cornerRadius(24.dp)
            .clickable(action)
    } else {
        GlanceModifier
            .fillMaxSize()
            .clickable(action)
    }
    Box(modifier = root) {
        if (blob != null) {
            Image(
                provider = ImageProvider(blob),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                // Fit — the square blob stays perfectly circular even when
                // the launcher cell is taller/wider than square
                contentScale = ContentScale.Fit,
            )
        }
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(
                    horizontal = WidgetLayout.PADDING_HORIZONTAL_DP.dp,
                    vertical = WidgetLayout.PADDING_VERTICAL_DP.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                // forgotten from the app — dead state until the launcher
                // removal finishes it (tap just opens the app)
                config?.removed == true -> {
                    Text(
                        "Removed",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF8F9097)),
                            fontSize = if (compact) 9.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        "Long-press to delete",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF6E6E6E)),
                            fontSize = if (compact) 7.sp else 9.sp,
                        ),
                    )
                }
                config == null -> {
                    Text(
                        "Pick a market",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFC5C6CD)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                else -> {
                    Text(
                        // one unbreakable token — codes never wrap mid-word even in
                        // squeezed cells ("TND" stays whole)
                        "${config.base}/${config.quote}",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFC5C6CD)),
                            fontSize = pairSize,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    if (snapshot == null) {
                        Text(
                            "…",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFE5E2E1)),
                                fontSize = rateSize,
                            ),
                        )
                    } else {
                        Text(
                            formatRate(snapshot.rate),
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFE5E2E1)),
                                fontSize = rateSize,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        // the rest in their fixed order; each addition sits a
                        // gap below the element before it
                        if (WidgetElement.DAY_CHANGE in visible) {
                            snapshot.dayDeltaPercent?.let { delta ->
                                if (!compact) DeltaChip(delta, accent)
                            }
                        }
                        if (WidgetElement.INVERSE_RATE in visible && snapshot.rate > 0.0) {
                            Text(
                                inverseRateLabel(config.base, config.quote, snapshot.rate),
                                modifier = GlanceModifier.padding(top = WidgetLayout.GAP_DP.dp),
                                style = smallTextStyle(),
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
                                // drawn at this box's exact pixel size
                                contentScale = ContentScale.FillBounds,
                            )
                        }
                        if (WidgetElement.PERIOD_HIGH_LOW in visible && plan != null) {
                            highLowLabels(series)?.let { (high, low) ->
                                val highLowModifier = GlanceModifier.padding(top = WidgetLayout.GAP_DP.dp)
                                if (plan.highLowStacked) {
                                    Column(modifier = highLowModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(high, style = smallTextStyle(), maxLines = 1)
                                        Text(low, style = smallTextStyle(), maxLines = 1)
                                    }
                                } else {
                                    Row(modifier = highLowModifier, verticalAlignment = Alignment.CenterVertically) {
                                        Text(high, style = smallTextStyle(), maxLines = 1)
                                        Spacer(modifier = GlanceModifier.width(WidgetLayout.HIGH_LOW_GAP_DP.dp))
                                        Text(low, style = smallTextStyle(), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SMALL_TEXT_COLOR = Color(0xFFC5C6CD)

private fun smallTextStyle() = TextStyle(
    color = ColorProvider(SMALL_TEXT_COLOR),
    fontSize = 9.sp,
    fontWeight = FontWeight.Bold,
)

@Composable
private fun DeltaChip(delta: Double, accent: Color) {
    val positive = delta >= 0
    val deltaColor = if (positive) accent else NEGATIVE
    Box(
        modifier = GlanceModifier
            .cornerRadius(10.dp)
            .background(Color((deltaColor.toArgb() and 0x00FFFFFF) or (0x33 shl 24)))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            "${if (positive) "▲ +" else "▼ -"}%.2f%%".format(Locale.US, abs(delta)),
            style = TextStyle(
                color = ColorProvider(deltaColor),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

/** Rates keep tabular digits and the sketch's precision ladder. */
internal fun formatRate(rate: Double): String {
    val pattern = when {
        rate >= 100.0 -> "%.2f"
        rate >= 1.0 -> "%.4f"
        rate >= 0.01 -> "%.5f"
        else -> "%.7f"
    }
    return pattern.format(Locale.US, rate)
}
