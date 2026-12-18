package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import dali.hamza.echangecurrencyapp.R
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_ELEMENTS
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetLayoutPlan
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import dali.hamza.shared.ui.theme.WidgetTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.mp.KoinPlatform
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * APPWIDGET_CONFIGURE activity for the market-rate widget: pick base +
 * quote from the shared catalog (defaults: session base + USD), then the
 * widget is placed and an immediate refresh worker fetches its snapshot.
 *
 * Follows the platform contract: RESULT_CANCELED up front (widget removed
 * if the user backs out), RESULT_OK with EXTRA_APPWIDGET_ID on confirm.
 */
class MarketRateWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        // backing out must cancel the widget placement
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))

        val koin = KoinPlatform.getKoin()
        val repository = koin?.get<WidgetsRepository>()
        if (repository == null) {
            finish()
            return
        }
        val storage = koin.get<ISessionStorage>()
        // which picker entry is being configured — the kind of a new
        // instance until its self-configuration stores one
        val providerClass = AppWidgetManager.getInstance(this)
            .getAppWidgetInfo(appWidgetId)?.provider?.className.orEmpty()
        // gold widgets get their own config surface: XAU base is fixed, the
        // user picks the display FIAT and the mass unit (g/oz/kg, oz default)
        val isGold = providerClass.endsWith("GoldWidgetReceiver")
        val glanceManager = GlanceAppWidgetManager(this)
        val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
        // the cell the launcher gives this widget, for the sheet's preview
        val cell = smallestWidgetSize(AppWidgetManager.getInstance(this).getAppWidgetOptions(appWidgetId))
        val codes = CurrenciesCatalog.currencies.map { it.name }
        // quick-select: existing widget pairs + Account market preferences
        val suggestions = buildList {
            repository.configs().forEach { add(it.base to it.quote) }
            val prefsBase = storage.getCurrency().ifBlank { "USD" }
            storage.getMarketPreferences().filter { it != prefsBase }.forEach { add(prefsBase to it) }
        }.distinct()
        // prefill chain: an existing config (reconfigure) → pin extras →
        // pending pair from the Account add flow (launchers don't reliably
        // forward pin extras) → session defaults
        val existing = repository.configs().firstOrNull { it.id == appWidgetId.toString() }
        // keep the widget's kind on reconfigure; a new instance takes the
        // kind of the picker entry it was dropped from
        val existingType = existing?.type ?: providerWidgetType(providerClass) ?: WidgetType.MARKET_CARD
        // the single-market widgets (card and wave) are the configurable ones
        val isSingleMarket = existingType == WidgetType.MARKET_CARD || existingType == WidgetType.MARKET_WAVE
        val prefillBase = intent?.extras?.getString(dali.hamza.shared.platform.WidgetExtras.PREFILL_BASE)
        val prefillQuote = intent?.extras?.getString(dali.hamza.shared.platform.WidgetExtras.PREFILL_QUOTE)
        val pending = runCatching { repository.takePendingPair() }.getOrNull()
        val fallbackBase = storage.getCurrency().ifBlank { "USD" }
        val defaultBase = existing?.base ?: prefillBase ?: pending?.first ?: fallbackBase
        val defaultQuote = existing?.quote
            ?: prefillQuote
            ?: pending?.second
            ?: if (defaultBase == "USD") "EUR" else "USD"

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color(0xFF131313))) {
                if (isGold) {
                    GoldConfigScreen(
                        fiatCodes = codes.filterNot { it in CurrenciesCatalog.assetCodes },
                        initialQuote = (existing?.quote ?: pending?.second ?: fallbackBase)
                            .takeIf { it.isNotBlank() && it !in CurrenciesCatalog.assetCodes }
                            ?: "USD",
                        initialFollow = existing?.quote.isNullOrBlank() || existing == null,
                        initialUnit = existing?.unit ?: dali.hamza.shared.common.MetalPricing.GoldUnit.TROY_OUNCE.name,
                        onConfirm = { quote, unit ->
                            lifecycleScope.launch {
                                repository.saveConfig(
                                    WidgetConfig(
                                        id = appWidgetId.toString(),
                                        type = WidgetType.GOLD,
                                        base = "XAU",
                                        quote = quote,
                                        unit = unit,
                                    ),
                                )
                                runCatching {
                                    val manager = GlanceAppWidgetManager(this@MarketRateWidgetConfigActivity)
                                    GoldWidget().update(
                                        this@MarketRateWidgetConfigActivity,
                                        manager.getGlanceIdBy(appWidgetId),
                                    )
                                }
                                WidgetRefreshScheduler.refreshNow(this@MarketRateWidgetConfigActivity)
                                WidgetRefreshScheduler.update(this@MarketRateWidgetConfigActivity, hasWidgets = true)
                                setResult(
                                    RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                                )
                                finish()
                            }
                        },
                        onCancel = { finish() },
                    )
                } else {
                ConfigScreen(
                    codes = codes,
                    initialBase = defaultBase,
                    initialQuote = defaultQuote,
                    suggested = suggestions,
                    elements = if (isSingleMarket) {
                        ElementsSetup(
                            initialTheme = existing?.theme ?: WidgetTheme.GRAPHITE.stored,
                            cell = cell,
                            initialElements = existing?.elements ?: DEFAULT_WIDGET_ELEMENTS,
                            initialRange = existing?.chartRange ?: WidgetChartRange.ONE_MONTH,
                        )
                    } else {
                        null
                    },
                    storedSnapshot = { b, q ->
                        runCatching { repository.snapshotFor(WidgetConfig(id = "", base = b, quote = q)) }.getOrNull()
                    },
                    storedSeries = { b, q, range ->
                        runCatching {
                            repository.seriesFor(WidgetConfig(id = "", base = b, quote = q, chartRange = range))
                        }.getOrNull()
                    },
                    onConfirm = { base, quote, elements, chartRange, theme ->
                        lifecycleScope.launch {
                            // an existing instance keeps what else it stores
                            val config = (existing ?: WidgetConfig(
                                id = appWidgetId.toString(),
                                type = WidgetType.MARKET_CARD,
                                base = base,
                                quote = quote,
                            )).copy(
                                type = existingType,
                                base = base,
                                quote = quote,
                                removed = false,
                                elements = elements,
                                chartRange = chartRange,
                                theme = theme.stored,
                            )
                            repository.saveConfig(config)
                            // fetch the chart's series first, so the widget's
                            // very first render already has its line
                            withTimeoutOrNull(SERIES_TIMEOUT_MS) { repository.ensureSeries(config) }
                            // paint the pair immediately (the widget shows "…"
                            // until the refresh worker lands its snapshot)
                            runCatching {
                                widgetOf(existingType).update(this@MarketRateWidgetConfigActivity, glanceId)
                            }
                            WidgetRefreshScheduler.refreshNow(this@MarketRateWidgetConfigActivity)
                            WidgetRefreshScheduler.update(this@MarketRateWidgetConfigActivity, hasWidgets = true)
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                            )
                            finish()
                        }
                    },
                    onCancel = { finish() },
                )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ConfigScreen(
    codes: List<String>,
    initialBase: String,
    initialQuote: String,
    suggested: List<Pair<String, String>>,
    /** Non-null for the configurable market widget. */
    elements: ElementsSetup?,
    storedSnapshot: (base: String, quote: String) -> WidgetSnapshot?,
    storedSeries: (base: String, quote: String, range: WidgetChartRange) -> WidgetSeries?,
    onConfirm: (base: String, quote: String, elements: List<WidgetElement>, chartRange: WidgetChartRange, theme: WidgetTheme) -> Unit,
    onCancel: () -> Unit,
) {
    var base by remember { mutableStateOf(initialBase) }
    var quote by remember { mutableStateOf(initialQuote) }
    // which elements the widget shows — the configurable widget's whole point
    var selected by remember { mutableStateOf(elements?.initialElements ?: DEFAULT_WIDGET_ELEMENTS) }
    var chartRange by remember { mutableStateOf(elements?.initialRange ?: WidgetChartRange.ONE_MONTH) }
    var theme by remember { mutableStateOf(WidgetTheme.fromStored(elements?.initialTheme)) }
    // null = pair fields, 0 = picking base, 1 = picking quote
    var pickerOpen by remember { mutableStateOf<Int?>(null) }
    var query by remember { mutableStateOf("") }
    val sheetInteraction = remember { MutableInteractionSource() }

    // bottom-sheet presentation: scrim tap cancels, sheet swallows taps
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Top
            ))
            .clickable(interactionSource = sheetInteraction, indication = null) { onCancel() },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(interactionSource = sheetInteraction, indication = null) {}
                .background(
                    Color(0xFF1C1B1B),
                    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 44.dp, height = 4.dp)
                    .background(Color(0xFF4A4A4A), RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(14.dp))

            if (pickerOpen != null) {
                // picking mode: the sheet becomes a dedicated currency step —
                // search + list own the space, no crowding under NEW PAIR
                val pickingBase = pickerOpen == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFFC5C6CD),
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { pickerOpen = null; query = "" },
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Choose ${if (pickingBase) "from" else "to"} currency",
                        fontSize = 16.sp,
                        color = Color(0xFFE5E2E1),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (pickingBase) base else quote,
                        fontSize = 13.sp,
                        color = Color(0xFF8F9097),
                        modifier = Modifier
                            .background(Color(0xFF2A2A2A), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Picker(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 4.dp),
                    codes = codes,
                    query = query,
                    onQueryChange = { query = it },
                    onPick = { code ->
                        if (pickingBase) {
                            if (code == quote) quote = base
                            base = code
                        } else {
                            if (code == base) base = quote
                            quote = code
                        }
                        pickerOpen = null
                        query = ""
                    },
                )
                Spacer(Modifier.height(12.dp))
            } else {
                // the pair and the elements scroll together; the actions stay put
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Select market", fontSize = 20.sp, color = Color(0xFFE5E2E1))
                    if (suggested.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("YOUR MARKETS", fontSize = 10.sp, color = Color(0xFF8F9097))
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                suggested.take(8).forEach { (b, q) ->
                                    val selected = b == base && q == quote
                                    androidx.compose.material3.Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) Color(0x294EDEA3) else Color(0xFF2A2A2A),
                                        contentColor = if (selected) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { base = b; quote = q },
                                    ) {
                                        Text(
                                            "$b/$q",
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text("NEW PAIR", fontSize = 10.sp, color = Color(0xFF8F9097))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PairField("FROM", base, Modifier.weight(1f)) { pickerOpen = 0; query = "" }
                        PairField("TO", quote, Modifier.weight(1f)) { pickerOpen = 1; query = "" }
                    }
                    if (elements != null) {
                        ElementsSection(
                            selected = selected,
                            onToggle = { element -> selected = toggleElement(selected, element) },
                            chartRange = chartRange,
                            onRange = { chartRange = it },
                            selectedTheme = theme,
                            onTheme = { theme = it },
                            base = base,
                            quote = quote,
                            storedSnapshot = storedSnapshot,
                            storedSeries = storedSeries,
                            cell = elements.cell,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = Color(0xFF8F9097)) }
                    Spacer(Modifier.width(12.dp))
                    // a widget of nothing but its pair label is no widget
                    OutlinedButton(
                        onClick = { onConfirm(base, quote, selected, chartRange, theme) },
                        enabled = base != quote && selected.any { it != WidgetElement.PAIR },
                    ) {
                        Text("Add widget", color = Color(0xFF4EDEA3))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** What the Elements section needs for one market widget instance. */
private class ElementsSetup(
    /** The cell the launcher reports for the instance; a 2×2 one when it reports none. */
    val cell: DpSize,
    /** The stored theme name; null keeps the default. */
    val initialTheme: String,
    val initialElements: List<WidgetElement>,
    val initialRange: WidgetChartRange,
)

/** How long the sheet waits for the chart's series before it places the widget. */
private const val SERIES_TIMEOUT_MS = 8_000L

/** The elements the user can switch on and off — the pair label is always shown. */
private val TOGGLEABLE_ELEMENTS = listOf(
    WidgetElement.RATE,
    WidgetElement.DAY_CHANGE,
    WidgetElement.INVERSE_RATE,
    WidgetElement.CHART,
    WidgetElement.QUICK_AMOUNTS,
    WidgetElement.PERIOD_HIGH_LOW,
)

/** Add or remove one element, keeping the selection in its fixed visual order. */
private fun toggleElement(selected: List<WidgetElement>, element: WidgetElement): List<WidgetElement> {
    val next = if (element in selected) selected - element else selected + element
    return WidgetElement.entries.filter { it in next }
}

/** The kind a not-yet-configured instance has, read from the picker entry it was dropped from. */
internal fun providerWidgetType(providerClass: String): WidgetType? = when {
    providerClass.endsWith("GoldWidgetReceiver") -> WidgetType.GOLD
    // the wave widget was retired: its old instances render the card look
    providerClass.endsWith("MarketRateWidgetReceiver") -> WidgetType.MARKET_CARD
    providerClass.endsWith("MarketRateCardWidgetReceiver") -> WidgetType.MARKET_CARD
    providerClass.endsWith("QuickConvertWidgetReceiver") -> WidgetType.QUICK_CONVERT
    providerClass.endsWith("MarketGridWidgetReceiver") -> WidgetType.MARKET_GRID
    else -> null
}

/** The widget that renders this kind — updating another paints its look on the instance. */
private fun widgetOf(type: WidgetType): GlanceAppWidget = when (type) {
    WidgetType.QUICK_CONVERT -> QuickConvertWidget()
    WidgetType.MARKET_GRID -> MarketGridWidget()
    else -> MarketRateCardWidget()
}

@Composable
private fun elementLabel(element: WidgetElement): String = when (element) {
    WidgetElement.PAIR -> ""
    WidgetElement.RATE -> stringResource(R.string.widget_cfg_element_rate)
    WidgetElement.DAY_CHANGE -> stringResource(R.string.widget_cfg_element_day_change)
    WidgetElement.INVERSE_RATE -> stringResource(R.string.widget_cfg_element_inverse)
    WidgetElement.CHART -> stringResource(R.string.widget_cfg_element_chart)
    WidgetElement.PERIOD_HIGH_LOW -> stringResource(R.string.widget_cfg_element_high_low)
    WidgetElement.QUICK_AMOUNTS -> stringResource(R.string.widget_cfg_element_quick_amounts)
}

/** The numbers the preview draws for a pair: its real ones when it has some, a neutral sample otherwise. */
private class PreviewData(val snapshot: WidgetSnapshot, val series: WidgetSeries) {
    /** An element without its data cannot be drawn yet — a day change with no previous close. */
    fun canDraw(element: WidgetElement): Boolean = when (element) {
        WidgetElement.DAY_CHANGE -> snapshot.dayDeltaPercent != null
        WidgetElement.INVERSE_RATE -> snapshot.rate > 0.0
        else -> true
    }
}

private fun previewData(
    base: String,
    quote: String,
    chartRange: WidgetChartRange,
    storedSnapshot: (String, String) -> WidgetSnapshot?,
    storedSeries: (String, String, WidgetChartRange) -> WidgetSeries?,
): PreviewData {
    val snapshot = storedSnapshot(base, quote)
        ?: WidgetSnapshot(base = base, quote = quote, rate = 1.0834, prevClose = 1.0801, fetchedAt = 0L)
    val series = storedSeries(base, quote, chartRange) ?: sampleSeries(base, quote, chartRange, snapshot.rate)
    return PreviewData(snapshot, series)
}

/** A line that rises with a dip on the way and ends on the sample rate — a shape, not a promise. */
private fun sampleSeries(base: String, quote: String, range: WidgetChartRange, last: Double): WidgetSeries =
    WidgetSeries(
        base = base,
        quote = quote,
        range = range,
        points = List(16) { index ->
            val t = index / 15.0
            WidgetSeriesPoint(day = "", rate = last * (0.962 + 0.038 * t - 0.006 * sin(index * 1.3)))
        },
        fetchedAt = 0L,
    )

/**
 * The Elements section: toggle the predefined pieces, pick the chart's
 * range, and see the result. The preview runs the widget's own layout
 * rule at the cell the launcher reports, so it never shows an element
 * the widget then drops — it names the ones that do not fit instead.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ElementsSection(
    selected: List<WidgetElement>,
    onToggle: (WidgetElement) -> Unit,
    chartRange: WidgetChartRange,
    onRange: (WidgetChartRange) -> Unit,
    selectedTheme: WidgetTheme,
    onTheme: (WidgetTheme) -> Unit,
    base: String,
    quote: String,
    storedSnapshot: (String, String) -> WidgetSnapshot?,
    storedSeries: (String, String, WidgetChartRange) -> WidgetSeries?,
    cell: DpSize,
) {
    val fontScale = LocalDensity.current.fontScale
    val data = remember(base, quote, chartRange) { previewData(base, quote, chartRange, storedSnapshot, storedSeries) }
    val plan = remember(selected, data, cell, fontScale, base, quote) {
        marketWidgetPlan(
            config = WidgetConfig(id = "", base = base, quote = quote, elements = selected, chartRange = chartRange),
            snapshot = data.snapshot,
            series = data.series,
            size = cell,
            fontScale = fontScale,
        )
    }
    val showsChart = WidgetElement.CHART in selected || WidgetElement.PERIOD_HIGH_LOW in selected
    // only an element that has its data and still did not fit is "not shown at this size"
    val notShown = selected.filter { it != WidgetElement.PAIR && it !in plan.visible && data.canDraw(it) }
    val waiting = selected.filter { !data.canDraw(it) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(stringResource(R.string.widget_cfg_elements))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TOGGLEABLE_ELEMENTS.forEach { element ->
                ElementChip(
                    label = elementLabel(element),
                    selected = element in selected,
                    onClick = { onToggle(element) },
                )
            }
        }
        if (showsChart) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.widget_cfg_chart_range))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetChartRange.entries.forEach { range ->
                        ElementChip(label = range.label, selected = range == chartRange, onClick = { onRange(range) })
                    }
                }
            }
        }
        WidgetPreview(plan = plan, base = base, quote = quote, data = data, theme = selectedTheme, cell = cell)
        Text(
            stringResource(R.string.widget_cfg_preview_hint),
            fontSize = 11.sp,
            color = Color(0xFF8F9097),
        )
        // map is inline, so the labels can be resolved composable by composable
        if (notShown.isNotEmpty()) {
            val names = notShown.map { elementLabel(it) }
            Text(
                stringResource(R.string.widget_cfg_not_shown, names.joinToString(", ")),
                fontSize = 11.sp,
                color = Color(0xFFE9C349),
            )
        }
        if (waiting.isNotEmpty()) {
            val names = waiting.map { elementLabel(it) }
            Text(
                stringResource(R.string.widget_cfg_waiting_data, names.joinToString(", ")),
                fontSize = 11.sp,
                color = Color(0xFF8F9097),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(stringResource(R.string.widget_cfg_theme))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetTheme.entries.forEach { candidate ->
                    val chosen = candidate.stored == selectedTheme.stored
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) Color(0x294EDEA3) else Color(0xFF2A2A2A),
                        contentColor = if (chosen) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onTheme(candidate) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(candidate.surface)
                                    .border(1.dp, candidate.textPrimary.copy(alpha = 0.5f), RoundedCornerShape(7.dp)),
                            )
                            Text(candidate.label, fontSize = 12.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(label: String) {
    Text(label.uppercase(), fontSize = 10.sp, color = Color(0xFF8F9097))
}

/** One of the sheet's pills — selected ones take the accent. */
@Composable
private fun ElementChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0x294EDEA3) else Color(0xFF2A2A2A),
        contentColor = if (selected) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/** The preview is drawn at the widget's real size, then scaled to fit the sheet. */
private const val PREVIEW_MAX_SIDE_DP = 168f
private const val PREVIEW_SCALE = 1.3f

/**
 * The widget as its launcher will draw it, at the cell's real size — the
 * same plan the widget composes from, in the chosen theme.
 */
@Composable
private fun WidgetPreview(
    plan: WidgetLayoutPlan,
    base: String,
    quote: String,
    data: PreviewData,
    theme: WidgetTheme,
    cell: DpSize,
) {
    val width = cell.width.value
    val height = cell.height.value
    val scale = min(PREVIEW_MAX_SIDE_DP / max(width, height), PREVIEW_SCALE).coerceAtLeast(0.35f)
    val accent = theme.accent
    val compact = width < WidgetLayout.COMPACT_BELOW_WIDTH_DP
    val gap = (WidgetLayout.GAP_DP * scale).dp
    val smallText = (9 * scale).sp

    Box(
        modifier = Modifier
            .size((width * scale).dp, (height * scale).dp)
            .clip(RoundedCornerShape(24.dp * scale))
            .background(theme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = (WidgetLayout.PADDING_HORIZONTAL_DP * scale).dp,
                    vertical = (WidgetLayout.PADDING_VERTICAL_DP * scale).dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "$base/$quote",
                fontSize = ((if (compact) 9 else 11) * scale).sp,
                fontWeight = FontWeight.Bold,
                color = theme.textSecondary,
                maxLines = 1,
            )
            Text(
                formatRate(data.snapshot.rate),
                fontSize = ((if (compact || plan.compactRate) 17 else 24) * scale).sp,
                fontWeight = FontWeight.Bold,
                color = theme.textPrimary,
                maxLines = 1,
            )
            val visible = plan.visible
            val rate = data.snapshot.rate
            if (WidgetElement.DAY_CHANGE in visible) {
                data.snapshot.dayDeltaPercent?.let { PreviewDeltaChip(it, accent, scale) }
            }
            if (WidgetElement.INVERSE_RATE in visible && rate > 0.0) {
                Text(
                    inverseRateLabel(base, quote, rate),
                    fontSize = smallText,
                    fontWeight = FontWeight.Bold,
                    color = theme.textSecondary,
                    maxLines = plan.inverseRateLines,
                    modifier = Modifier.padding(top = gap),
                )
            }
            if (plan.hasChart) {
                SparklinePreview(
                    values = data.series.points.map { it.rate },
                    color = if (data.series.isRising) theme.accent else theme.negative,
                    modifier = Modifier
                        .padding(top = gap)
                        .width((chartWidthDp(width.roundToInt()) * scale).dp)
                        .height((plan.chartHeightDp * scale).dp),
                )
            }
            if (WidgetElement.PERIOD_HIGH_LOW in visible) {
                highLowLabels(data.series)?.let { (high, low) ->
                    val annotated = Modifier.padding(top = gap)
                    if (plan.highLowStacked) {
                        Column(modifier = annotated, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(high, fontSize = smallText, fontWeight = FontWeight.Bold, color = theme.textSecondary, maxLines = 1)
                            Text(low, fontSize = smallText, fontWeight = FontWeight.Bold, color = theme.textSecondary, maxLines = 1)
                        }
                    } else {
                        Row(modifier = annotated, verticalAlignment = Alignment.CenterVertically) {
                            Text(high, fontSize = smallText, fontWeight = FontWeight.Bold, color = theme.textSecondary, maxLines = 1)
                            Spacer(Modifier.width((WidgetLayout.HIGH_LOW_GAP_DP * scale).dp))
                            Text(low, fontSize = smallText, fontWeight = FontWeight.Bold, color = theme.textSecondary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** The preview's day-change chip, the widget's recipe in scaled units. */
@Composable
private fun PreviewDeltaChip(delta: Double, accent: Color, scale: Float) {
    val positive = delta >= 0
    val color = if (positive) accent else Color(0xFFFFB4AB)
    Text(
        "${if (positive) "▲ +" else "▼ -"}%.2f%%".format(Locale.US, abs(delta)),
        fontSize = (10 * scale).sp,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .padding(horizontal = 8.dp * scale, vertical = 2.dp * scale)
            .background(color.copy(alpha = 0.2f), RoundedCornerShape(10.dp * scale)),
    )
}

/** The chart's preview — [SparklineRenderer]'s drawing, in the sheet. */
@Composable
private fun SparklinePreview(values: List<Double>, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val low = values.minOrNull() ?: return@Canvas
        val high = values.maxOrNull() ?: return@Canvas
        val span = high - low
        val inset = 2.dp.toPx()
        fun x(index: Int): Float = inset + (size.width - 2 * inset) * index / (values.size - 1)
        fun y(value: Double): Float =
            if (span <= 0.0) {
                size.height / 2f
            } else {
                inset + (size.height - 2 * inset) * (1 - (value - low) / span).toFloat()
            }
        val line = Path().apply {
            moveTo(x(0), y(values.first()))
            for (index in 1 until values.size) lineTo(x(index), y(values[index]))
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(x(values.lastIndex), size.height)
            lineTo(x(0), size.height)
            close()
        }
        drawPath(
            fill,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0f)),
                startY = 0f,
                endY = size.height,
            ),
        )
        drawPath(line, color, style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, radius = 2.6.dp.toPx(), center = Offset(x(values.lastIndex), y(values.last())))
    }
}

/**
 * Gold widget configuration (same bottom-sheet recipe): pick the display
 * FIAT (base is fixed XAU) and the mass unit — g / oz / kg, oz default.
 */
@Composable
private fun GoldConfigScreen(
    fiatCodes: List<String>,
    initialQuote: String,
    initialFollow: Boolean,
    initialUnit: String,
    onConfirm: (quote: String, unit: String) -> Unit,
    onCancel: () -> Unit,
) {
    var quote by remember { mutableStateOf(initialQuote) }
    var unitName by remember { mutableStateOf(initialUnit) }
    // by default the widget follows the app's display base at RUNTIME;
    // "Pick a currency" pins a fixed fiat (blank quote = follow)
    var follow by remember { mutableStateOf(initialFollow) }
    val units = dali.hamza.shared.common.MetalPricing.GoldUnit.entries
    val unit = units.firstOrNull { it.name == unitName }
        ?: dali.hamza.shared.common.MetalPricing.GoldUnit.TROY_OUNCE
    var pickerOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Top
            ))
            .clickable(interactionSource = sheetInteraction, indication = null) { onCancel() },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(interactionSource = sheetInteraction, indication = null) {}
                .background(
                    Color(0xFF1C1B1B),
                    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 44.dp, height = 4.dp)
                    .background(Color(0xFF4A4A4A), RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(14.dp))

            if (pickerOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFFC5C6CD),
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { pickerOpen = false; query = "" },
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Gold price currency",
                        fontSize = 16.sp,
                        color = Color(0xFFE5E2E1),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Picker(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 4.dp),
                    codes = fiatCodes,
                    query = query,
                    onQueryChange = { query = it },
                    onPick = { code ->
                        quote = code
                        pickerOpen = false
                        query = ""
                    },
                )
                Spacer(Modifier.height(12.dp))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Gold price", fontSize = 20.sp, color = Color(0xFFE5E2E1))
                    Text("XAU (troy ounce) is fixed — choose the price currency.", fontSize = 12.sp, color = Color(0xFF8F9097))
                    Text("CURRENCY", fontSize = 10.sp, color = Color(0xFF8F9097))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (follow) Color(0x294EDEA3) else Color(0xFF2A2A2A),
                            contentColor = if (follow) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { follow = true },
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text("Follow the app", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("tracks your currency live", fontSize = 10.sp, color = Color(0xFF8F9097))
                            }
                        }
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (!follow) Color(0x294EDEA3) else Color(0xFF2A2A2A),
                            contentColor = if (!follow) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { follow = false },
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text("Pick a currency", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(quote, fontSize = 10.sp, color = Color(0xFF8F9097))
                            }
                        }
                    }
                    if (follow) {
                        PairField("APP (tracks your currency)", "auto", Modifier.fillMaxWidth()) { }
                    } else {
                        PairField("CURRENCY", quote, Modifier.fillMaxWidth()) { pickerOpen = true; query = "" }
                    }
                    Text("UNIT", fontSize = 10.sp, color = Color(0xFF8F9097))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        units.forEach { candidate ->
                            val selected = candidate == unit
                            androidx.compose.material3.Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) Color(0x29E9C349) else Color(0xFF2A2A2A),
                                contentColor = if (selected) Color(0xFFE9C349) else Color(0xFFE5E2E1),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { unitName = candidate.name },
                            ) {
                                Text(
                                    candidate.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = Color(0xFF8F9097)) }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = { onConfirm(if (follow) "" else quote, unit.name) }) {
                        Text("Add widget", color = Color(0xFF4EDEA3))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PairField(label: String, code: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A2A)),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, fontSize = 10.sp, color = Color(0xFF8F9097))
            Text(code, fontSize = 20.sp, color = Color(0xFFE5E2E1))
        }
    }
}

@Composable
private fun Picker(
    modifier: Modifier,
    codes: List<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search currency", color = Color(0xFF8F9097)) },
            singleLine = true,
        )
        LazyColumn {
            items(codes.filter { it.contains(query, ignoreCase = true) }) { code ->
                Text(
                    code,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(code) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    color = Color(0xFFE5E2E1),
                    fontSize = 15.sp,
                )
            }
        }
    }
}
