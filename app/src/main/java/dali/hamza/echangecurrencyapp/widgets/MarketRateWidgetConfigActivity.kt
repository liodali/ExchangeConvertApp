package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.alpha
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import dali.hamza.echangecurrencyapp.R
import dali.hamza.shared.platform.WidgetsHostBridge
import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.AMOUNT_PRESETS
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_AMOUNT
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_ELEMENTS
import dali.hamza.shared.domain.models.MAX_WIDGET_AMOUNT
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetLayoutPlan
import dali.hamza.shared.domain.models.WidgetLabels
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSizeClass
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import dali.hamza.shared.domain.models.formatWidgetCount
import dali.hamza.shared.domain.models.formatWidgetPercent
import dali.hamza.shared.platform.currencySymbol
import dali.hamza.shared.platform.currentLanguageTag
import dali.hamza.shared.ui.theme.WidgetTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.mp.KoinPlatform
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

    /** A message from the designer — the launcher could not pin, say. */
    private var designMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The designer is this same sheet before anything is placed (Account →
        // Widgets → Add): size and theme first, then "Add to home screen".
        val designing = intent?.extras?.getBoolean(EXTRA_DESIGN, false) == true
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && !designing) {
            finish()
            return
        }
        // backing out must cancel the widget placement
        if (!designing) {
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val koin = KoinPlatform.getKoin()
        val repository = koin?.get<WidgetsRepository>()
        if (repository == null) {
            finish()
            return
        }
        val storage = koin.get<ISessionStorage>()
        // which picker entry is being configured — the kind of a new
        // instance until its self-configuration stores one
        val providerClass = if (designing) {
            ""
        } else {
            AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className.orEmpty()
        }
        // the market widget comes in three sizes, each its own picker entry;
        // it is resizable, so a placed one reflects the cell it actually occupies
        val entrySize = WidgetSizeOption.ofProvider(providerClass)
        // the launcher's real cell, when it reports one; a widget placed without
        // options yet (some hosts) keeps its entry's nominal size
        val options = if (designing) null else AppWidgetManager.getInstance(this).getAppWidgetOptions(appWidgetId)
        val reported = options != null && (
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) > 0 ||
                !options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, android.util.SizeF::class.java).isNullOrEmpty()
            )
        val launcherCell = if (reported) smallestWidgetSize(options!!) else null
        val placedSize = entrySize?.let { entry ->
            launcherCell?.let { c ->
                WidgetSizeOption.ofSizeClass(
                    WidgetLayout.sizeClassOf(
                        widthDp = c.width.value.roundToInt(),
                        contentHeightDp = c.height.value.roundToInt() - 2 * WidgetLayout.PADDING_VERTICAL_DP,
                    ),
                )
            } ?: entry
        }
        // gold widgets get their own config surface: XAU base is fixed, the
        // user picks the display FIAT and the mass unit (g/oz/kg, oz default)
        val isGold = providerClass.endsWith("GoldWidgetReceiver")
        val glanceManager = GlanceAppWidgetManager(this)
        val glanceId by lazy { glanceManager.getGlanceIdBy(appWidgetId) }
        // the cell the sheet previews: the launcher's real cell for a placed
        // widget, the chosen size's nominal cell in the designer
        val cell = if (designing) {
            WidgetSizeOption.SMALL.nominal
        } else {
            launcherCell ?: entrySize?.nominal ?: DpSize(WidgetLayout.SMALL_CELL_DP.dp, WidgetLayout.SMALL_CELL_DP.dp)
        }
        val codes = CurrenciesCatalog.currencies.map { it.name }
        // quick-select: existing widget pairs + Account market preferences
        val suggestions = buildList {
            repository.configs().forEach { add(it.base to it.quote) }
            val prefsBase = storage.getCurrency().ifBlank { "USD" }
            storage.getMarketPreferences().filter { it != prefsBase }.forEach { add(prefsBase to it) }
        }.distinct()
        // prefill chain: an existing config (reconfigure) → a design stashed
        // by the in-app designer (the launcher opened this sheet after the pin
        // request) → pin extras → the pending pair from the add flow
        // (launchers don't reliably forward pin extras) → session defaults.
        // Both stashes are consumed here: this sheet is where they end.
        val existing = repository.configs().firstOrNull { it.id == appWidgetId.toString() }
        val designed = runCatching { repository.takePendingConfig() }.getOrNull()
        // keep the widget's kind on reconfigure; a new instance takes the
        // kind of the picker entry it was dropped from
        val existingType = existing?.type ?: providerWidgetType(providerClass) ?: WidgetType.MARKET_CARD
        // the single-market widgets (card and wave) are the configurable ones
        val isSingleMarket = existingType == WidgetType.MARKET_CARD || existingType == WidgetType.MARKET_WAVE
        val prefillBase = intent?.extras?.getString(dali.hamza.shared.platform.WidgetExtras.PREFILL_BASE)
        val prefillQuote = intent?.extras?.getString(dali.hamza.shared.platform.WidgetExtras.PREFILL_QUOTE)
        val pending = runCatching { repository.takePendingPair() }.getOrNull()
        val fallbackBase = storage.getCurrency().ifBlank { "USD" }
        val defaultBase = existing?.base ?: designed?.base ?: prefillBase ?: pending?.first ?: fallbackBase
        val defaultQuote = existing?.quote
            ?: designed?.quote
            ?: prefillQuote
            ?: pending?.second
            ?: if (defaultBase == "USD") "EUR" else "USD"
        // what a new widget starts from: the design when there is one, else
        // what a cell of this size shows by default
        val defaults = existing ?: designed
        val defaultSizeClass = placedSize?.sizeClass ?: WidgetSizeOption.SMALL.sizeClass
        val hostBridge = runCatching { koin.get<WidgetsHostBridge>() }.getOrNull()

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
                    // the designer designs the market widget; a picker entry
                    // knows its size
                    design = if (designing && isSingleMarket) DesignSetup else null,
                    placedSize = placedSize.takeIf { isSingleMarket },
                    designMessage = designMessage,
                    elements = if (isSingleMarket) {
                        ElementsSetup(
                            // the widget's stored theme; a new one starts from the dark look
                            initialTheme = WidgetTheme.fromStored(defaults?.theme).stored,
                            cell = cell,
                            initialElements = defaults?.elements
                                ?: WidgetLayout.defaultElementsFor(defaultSizeClass),
                            initialRange = defaults?.chartRange ?: WidgetChartRange.ONE_MONTH,
                            // a widget that stored no amount reconfigures to the default
                            initialAmount = defaults?.amount ?: DEFAULT_WIDGET_AMOUNT,
                        )
                    } else {
                        null
                    },
                    storedSnapshot = { b, q ->
                        runCatching { repository.snapshotFor(WidgetConfig(id = "", base = b, quote = q)) }.getOrNull()
                    },
                    // a pair nobody placed yet has no stored rate: ask for it
                    fetchSnapshot = { b, q ->
                        runCatching { withTimeoutOrNull(RATE_TIMEOUT_MS) { repository.fetchSnapshot(b, q) } }.getOrNull()
                    },
                    storedSeries = { b, q, range ->
                        runCatching {
                            repository.seriesFor(WidgetConfig(id = "", base = b, quote = q, chartRange = range))
                        }.getOrNull()
                    },
                    onConfirm = { base, quote, amount, elements, chartRange, theme ->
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
                                amount = amount,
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
                    onDesign = { base, quote, size, amount, elements, chartRange, theme ->
                        lifecycleScope.launch {
                            val config = WidgetConfig(
                                id = "",
                                type = WidgetType.MARKET_CARD,
                                base = base,
                                quote = quote,
                                amount = amount,
                                elements = elements,
                                chartRange = chartRange,
                                theme = theme.stored,
                            )
                            // the design travels with the pin: the widget adopts it
                            // whether or not the launcher opens this sheet
                            repository.savePendingConfig(config)
                            withTimeoutOrNull(SERIES_TIMEOUT_MS) { repository.ensureSeries(config) }
                            val pinned = (hostBridge as? WidgetsHostBridgeAndroid)?.requestPin(size, base, quote) == true
                            if (pinned) {
                                finish()
                            } else {
                                designMessage = getString(R.string.widget_cfg_pin_unsupported)
                            }
                        }
                    },
                    onCancel = {
                        if (designing) runCatching { repository.takePendingPair() }
                        finish()
                    },
                )
                }
            }
        }
    }

    companion object {
        /** The sheet runs as the in-app designer (nothing is placed yet). */
        const val EXTRA_DESIGN = "widget.extra.DESIGN"
    }
}

/** The designer: nothing is placed yet, the sheet adds the widget itself. */
private object DesignSetup

/** How long the preview waits for a pair's rate. */
private const val RATE_TIMEOUT_MS = 5_000L

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ConfigScreen(
    codes: List<String>,
    initialBase: String,
    initialQuote: String,
    suggested: List<Pair<String, String>>,
    /** Non-null for the configurable market widget. */
    elements: ElementsSetup?,
    /** Non-null in the designer: nothing is placed yet, the sheet adds the widget. */
    design: DesignSetup?,
    /** A pair's live rate for the preview, when none is stored. */
    fetchSnapshot: suspend (base: String, quote: String) -> WidgetSnapshot?,
    /** The size of the picker entry being configured, when it is a market size. */
    placedSize: WidgetSizeOption?,
    /** What the designer wants said back — the launcher could not pin, say. */
    designMessage: String?,
    storedSnapshot: (base: String, quote: String) -> WidgetSnapshot?,
    storedSeries: (base: String, quote: String, range: WidgetChartRange) -> WidgetSeries?,
    onConfirm: (base: String, quote: String, amount: Double, elements: List<WidgetElement>, chartRange: WidgetChartRange, theme: WidgetTheme) -> Unit,
    onDesign: (base: String, quote: String, size: WidgetSizeOption, amount: Double, elements: List<WidgetElement>, chartRange: WidgetChartRange, theme: WidgetTheme) -> Unit,
    onCancel: () -> Unit,
) {
    var base by remember { mutableStateOf(initialBase) }
    var quote by remember { mutableStateOf(initialQuote) }
    // which elements the widget shows — the configurable widget's whole point
    var selected by remember { mutableStateOf(elements?.initialElements ?: DEFAULT_WIDGET_ELEMENTS) }
    var chartRange by remember { mutableStateOf(elements?.initialRange ?: WidgetChartRange.ONE_MONTH) }
    var theme by remember { mutableStateOf(WidgetTheme.fromStored(elements?.initialTheme)) }
    // how much of the base currency the widget converts
    var amount by remember { mutableStateOf(elements?.initialAmount ?: DEFAULT_WIDGET_AMOUNT) }
    var customAmount by remember { mutableStateOf(elements != null && elements.initialAmount !in AMOUNT_PRESETS) }
    var customText by remember { mutableStateOf(formatWidgetCount(elements?.initialAmount ?: DEFAULT_WIDGET_AMOUNT)) }
    var amountError by remember { mutableStateOf(false) }
    // in the designer the size is the user's choice — it picks the entry the
    // launcher is asked to add; a picker entry's size is fixed
    var size by remember { mutableStateOf(WidgetSizeOption.SMALL) }
    // null = pair fields, 0 = picking base, 1 = picking quote
    var pickerOpen by remember { mutableStateOf<Int?>(null) }
    var query by remember { mutableStateOf("") }
    val sheetInteraction = remember { MutableInteractionSource() }

    fun parseAmount(text: String): Double? =
        text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 && it <= MAX_WIDGET_AMOUNT }

    fun typeCustomAmount(text: String) {
        customText = text
        val parsed = parseAmount(text)
        // the last usable amount stays while the field is incomplete
        parsed?.let { amount = it }
        amountError = parsed == null
    }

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
                // the pair and the options scroll together; the actions stay put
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
                                    val chosen = b == base && q == quote
                                    androidx.compose.material3.Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (chosen) Color(0x294EDEA3) else Color(0xFF2A2A2A),
                                        contentColor = if (chosen) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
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
                            amount = amount,
                            onAmount = { preset ->
                                amount = preset
                                customAmount = false
                                amountError = false
                            },
                            customAmount = customAmount,
                            onCustomAmount = { open ->
                                customAmount = open
                                amountError = false
                                if (open) customText = formatWidgetCount(amount)
                            },
                            customText = customText,
                            onCustomText = ::typeCustomAmount,
                            amountError = amountError,
                            storedSnapshot = storedSnapshot,
                            fetchSnapshot = fetchSnapshot,
                            storedSeries = storedSeries,
                            cell = if (design != null) size.nominal else elements.cell,
                            placedSize = placedSize,
                            designing = design != null,
                            size = size,
                            onSize = { size = it },
                        )
                    }
                }
                if (designMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(designMessage.orEmpty(), fontSize = 12.sp, color = Color(0xFFE9C349))
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = Color(0xFF8F9097)) }
                    Spacer(Modifier.width(12.dp))
                    // a widget of nothing but its pair label is no widget
                    OutlinedButton(
                        onClick = {
                            if (design != null) {
                                onDesign(base, quote, size, amount, selected, chartRange, theme)
                            } else {
                                onConfirm(base, quote, amount, selected, chartRange, theme)
                            }
                        },
                        enabled = base != quote && selected.any { it != WidgetElement.PAIR } && !(customAmount && amountError),
                    ) {
                        Text(
                            if (design != null) stringResource(R.string.widget_cfg_add_home) else "Add widget",
                            color = Color(0xFF4EDEA3),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** What the Elements section needs for one market widget instance. */
private class ElementsSetup(
    /** The cell the preview is drawn for: the launcher's for a placed widget. */
    val cell: DpSize,
    /** The stored theme name; the theme a widget without one keeps. */
    val initialTheme: String,
    val initialElements: List<WidgetElement>,
    val initialRange: WidgetChartRange,
    /** How much the widget converts today — 1 for one stored before amounts. */
    val initialAmount: Double,
)

/** How long the sheet waits for the chart's series before it places the widget. */
private const val SERIES_TIMEOUT_MS = 8_000L

/** The elements the user can switch on and off — the pair label is always shown. */
private val TOGGLEABLE_ELEMENTS = listOf(
    WidgetElement.RATE,
    WidgetElement.DAY_CHANGE,
    WidgetElement.DATE,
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
    WidgetElement.DATE -> stringResource(R.string.widget_cfg_element_date)
    WidgetElement.INVERSE_RATE -> stringResource(R.string.widget_cfg_element_inverse)
    WidgetElement.CHART -> stringResource(R.string.widget_cfg_element_chart)
    WidgetElement.PERIOD_HIGH_LOW -> stringResource(R.string.widget_cfg_element_high_low)
    WidgetElement.QUICK_AMOUNTS -> stringResource(R.string.widget_cfg_element_quick_amounts)
}

/** The numbers the preview draws for a pair: its real ones when it has some, a neutral sample otherwise. */
private class PreviewData(
    val config: WidgetConfig,
    val labels: WidgetLabels,
    val series: WidgetSeries,
    /** The day of the rate as written ("Dec 17") — today for a pair without a rate yet. */
    val date: String,
) {
    /** An element without its data cannot be drawn yet — a day change with no previous close. */
    fun canDraw(element: WidgetElement): Boolean = when (element) {
        WidgetElement.DAY_CHANGE -> labels.dayDeltaPercent != null
        WidgetElement.INVERSE_RATE -> labels.inverse != null
        WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW -> labels.hasSeries
        WidgetElement.DATE -> date.isNotBlank()
        else -> true
    }
}

private fun previewData(
    base: String,
    quote: String,
    chartRange: WidgetChartRange,
    amount: Double,
    storedSnapshot: (String, String) -> WidgetSnapshot?,
    storedSeries: (String, String, WidgetChartRange) -> WidgetSeries?,
    languageTag: String,
): PreviewData {
    val config = WidgetConfig(id = "", base = base, quote = quote, chartRange = chartRange, amount = amount)
    val snapshot = storedSnapshot(base, quote)
        ?: WidgetSnapshot(base = base, quote = quote, rate = 1.0834, prevClose = 1.0801, fetchedAt = 0L)
    val series = storedSeries(base, quote, chartRange) ?: sampleSeries(base, chartRange, snapshot.rate)
    val labels = WidgetLabels(config, snapshot, series, currencySymbol(quote, languageTag))
    val today = DateUtils.toIsoDate(DateUtils.epochDayOf(System.currentTimeMillis()))
    return PreviewData(config, labels, series, formatWidgetDate(labels.lastDay ?: today, languageTag) ?: "")
}

/** A line that rises with a dip on the way and ends on the sample rate — a shape, not a promise. */
private fun sampleSeries(base: String, range: WidgetChartRange, last: Double): WidgetSeries =
    WidgetSeries(
        base = base,
        quote = "EUR",
        range = range,
        points = List(16) { index ->
            val t = index / 15.0
            WidgetSeriesPoint(day = "", rate = last * (0.962 + 0.038 * t - 0.006 * sin(index * 1.3)))
        },
        fetchedAt = 0L,
    )

/**
 * The widget's options: how much it converts, which predefined pieces it
 * shows, the chart's range and the color theme — and the result, drawn at
 * the cell the launcher reports. The preview runs the widget's own layout
 * rule, so it never shows an element the widget then drops — it names the
 * ones that do not fit instead.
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
    amount: Double,
    onAmount: (Double) -> Unit,
    customAmount: Boolean,
    onCustomAmount: (Boolean) -> Unit,
    customText: String,
    onCustomText: (String) -> Unit,
    amountError: Boolean,
    storedSnapshot: (String, String) -> WidgetSnapshot?,
    fetchSnapshot: suspend (base: String, quote: String) -> WidgetSnapshot?,
    storedSeries: (String, String, WidgetChartRange) -> WidgetSeries?,
    cell: DpSize,
    /** The size of the picker entry being configured; null in the designer. */
    placedSize: WidgetSizeOption?,
    designing: Boolean,
    /** The designer's chosen size. */
    size: WidgetSizeOption,
    onSize: (WidgetSizeOption) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val languageTag = currentLanguageTag()
    val context = LocalContext.current
    val words = remember(languageTag, base, quote) { widgetStrings(context, base, quote, languageTag) }
    // a pair with no stored rate yet (nobody placed it) gets its real one
    // for the preview; until it arrives the preview draws a neutral sample
    var liveRates by remember { mutableStateOf<Map<Pair<String, String>, WidgetSnapshot>>(emptyMap()) }
    LaunchedEffect(base, quote) {
        if (storedSnapshot(base, quote) == null && (base to quote) !in liveRates) {
            fetchSnapshot(base, quote)?.let { liveRates = liveRates + ((base to quote) to it) }
        }
    }
    val data = remember(base, quote, chartRange, amount, languageTag, liveRates) {
        previewData(
            base, quote, chartRange, amount,
            storedSnapshot = { b, q -> storedSnapshot(b, q) ?: liveRates[b to q] },
            storedSeries = storedSeries,
            languageTag = languageTag,
        )
    }
    val plan = remember(selected, data, cell, fontScale, words, languageTag) {
        marketWidgetPlan(
            config = data.config.copy(elements = selected),
            labels = data.labels,
            size = cell,
            fontScale = fontScale,
            words = words,
            dateText = data.date,
        )
    }
    val showsChart = WidgetElement.CHART in selected || WidgetElement.PERIOD_HIGH_LOW in selected
    // only an element that has its data and still did not fit is "not shown at this size"
    val notShown = selected.filter { it != WidgetElement.PAIR && it !in plan.visible && data.canDraw(it) }
    val waiting = selected.filter { !data.canDraw(it) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Size and theme first — what the widget is, before what it says.
        // In the designer the size picks the entry the launcher is asked to
        // add; a placed widget shows the size it currently occupies and is
        // resized on the home screen, not here.
        SectionLabel(stringResource(R.string.widget_cfg_size))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WidgetSizeOption.entries.forEach { option ->
                val chosen = if (designing) option == size else option == placedSize
                ElementChip(
                    label = sizeLabel(option),
                    selected = chosen,
                    enabled = designing,
                    onClick = { onSize(option) },
                )
            }
        }
        if (!designing && placedSize != null) {
            Text(
                stringResource(R.string.widget_cfg_size_fixed_hint),
                fontSize = 11.sp,
                color = Color(0xFF8F9097),
            )
        }
        SectionLabel(stringResource(R.string.widget_cfg_theme))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
        WidgetPreview(plan = plan, data = data, words = words, theme = selectedTheme, cell = cell)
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
        SectionLabel(stringResource(R.string.widget_cfg_amount))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AMOUNT_PRESETS.forEach { preset ->
                ElementChip(
                    label = formatWidgetCount(preset),
                    selected = !customAmount && amount == preset,
                    onClick = { onAmount(preset) },
                )
            }
            ElementChip(
                label = stringResource(R.string.widget_cfg_amount_custom),
                selected = customAmount,
                onClick = { onCustomAmount(!customAmount) },
            )
        }
        if (customAmount) {
            OutlinedTextField(
                value = customText,
                onValueChange = onCustomText,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.widget_cfg_amount_hint)) },
                isError = amountError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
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
    }
}

@Composable
private fun sizeLabel(size: WidgetSizeOption): String = when (size) {
    WidgetSizeOption.SMALL -> stringResource(R.string.widget_cfg_size_small)
    WidgetSizeOption.MEDIUM -> stringResource(R.string.widget_cfg_size_medium)
    WidgetSizeOption.LARGE -> stringResource(R.string.widget_cfg_size_large)
}

@Composable
private fun SectionLabel(label: String) {
    Text(label.uppercase(), fontSize = 10.sp, color = Color(0xFF8F9097))
}

/** One of the sheet's pills — selected ones take the accent; a disabled one only shows. */
@Composable
private fun ElementChip(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0x294EDEA3) else Color(0xFF2A2A2A),
        contentColor = if (selected) Color(0xFF4EDEA3) else Color(0xFFE5E2E1),
        modifier = Modifier
            .alpha(if (enabled || selected) 1f else 0.45f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() },
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

// ---- the preview: the widget's three layouts, drawn at the cell's real size ----------------------------

private const val PREVIEW_MAX_SIDE_DP = 200f
private const val PREVIEW_SCALE = 1.3f

/** The widget's real dp and sp, scaled to fit the sheet. */
private class PreviewScale(val factor: Float) {
    fun dp(value: Float): Dp = (value * factor).dp
    fun dp(value: Int): Dp = dp(value.toFloat())
    fun sp(value: Int): TextUnit = (value * factor).sp
}

/**
 * The widget as its launcher will draw it, at the cell's real size — the
 * same plan, labels and renderers the widget composes from, in the chosen
 * theme. Branch for branch it mirrors `MarketRateWidget`'s layouts.
 */
@Composable
private fun WidgetPreview(
    plan: WidgetLayoutPlan,
    data: PreviewData,
    words: WidgetStrings,
    theme: WidgetTheme,
    cell: DpSize,
) {
    val width = cell.width.value
    val height = cell.height.value
    val scale = PreviewScale(min(PREVIEW_MAX_SIDE_DP / max(width, height), PREVIEW_SCALE).coerceAtLeast(0.35f))
    Box(
        modifier = Modifier
            .size(scale.dp(width), scale.dp(height))
            .clip(RoundedCornerShape(24.dp * scale.factor))
            .background(theme.surface),
    ) {
        PreviewBody(
            plan = plan,
            data = data,
            words = words,
            theme = theme,
            scale = scale,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = scale.dp(WidgetLayout.PADDING_HORIZONTAL_DP),
                    vertical = scale.dp(WidgetLayout.PADDING_VERTICAL_DP),
                ),
        )
    }
}

@Composable
private fun PreviewBody(
    plan: WidgetLayoutPlan,
    data: PreviewData,
    words: WidgetStrings,
    theme: WidgetTheme,
    scale: PreviewScale,
    modifier: Modifier,
) {
    when (plan.sizeClass) {
        WidgetSizeClass.SMALL -> Column(
            modifier,
            verticalArrangement = if (plan.hasChart) Arrangement.Top else Arrangement.Center,
        ) {
            PreviewTexts(plan, data, words, theme, scale)
            PreviewUnderTheTexts(plan, data, words, theme, scale)
        }
        WidgetSizeClass.WIDE -> when {
            plan.chartBesideTexts -> Row(modifier) {
                PreviewTexts(plan, data, words, theme, scale, Modifier.weight(1f))
                Spacer(Modifier.width(scale.dp(WidgetLayout.COLUMN_GAP_DP)))
                Column(Modifier.width(scale.dp(plan.chartWidthDp))) {
                    PreviewUnderTheTexts(plan, data, words, theme, scale)
                }
            }
            plan.panelBesideTexts -> Column(modifier) {
                Row(Modifier.fillMaxWidth()) {
                    PreviewTexts(plan, data, words, theme, scale, Modifier.weight(1f))
                    Spacer(Modifier.width(scale.dp(WidgetLayout.COLUMN_GAP_DP)))
                    PreviewPanel(plan, data, theme, scale, beside = true)
                }
                PreviewLowHigh(plan, data, words, theme, scale)
            }
            else -> Column(modifier) {
                PreviewTexts(plan, data, words, theme, scale)
                PreviewLowHigh(plan, data, words, theme, scale)
            }
        }
        WidgetSizeClass.LARGE -> Column(modifier) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PreviewText(words.pair, theme.textSecondary, plan.pairSp, bold = false, scale = scale, modifier = Modifier.weight(1f))
                PreviewRefresh(theme, scale)
            }
            PreviewRate(plan, data, theme, scale)
            PreviewMetaLine(plan, data, theme, scale)
            PreviewInverse(plan, data, theme, scale)
            PreviewUnderTheTexts(plan, data, words, theme, scale)
            if (WidgetElement.QUICK_AMOUNTS in plan.visible) {
                Spacer(Modifier.height(scale.dp(WidgetLayout.GAP_DP)))
                PreviewPanel(plan, data, theme, scale, beside = false)
            }
        }
    }
}

/** The pair label, the converted amount and what belongs under it. */
@Composable
private fun PreviewTexts(plan: WidgetLayoutPlan, data: PreviewData, words: WidgetStrings, theme: WidgetTheme, scale: PreviewScale, modifier: Modifier = Modifier) {
    Column(modifier) {
        if (WidgetElement.PAIR in plan.visible) {
            PreviewText(words.pair, theme.textSecondary, plan.pairSp, bold = false, scale = scale)
        }
        PreviewRate(plan, data, theme, scale)
        if (plan.metaRow) PreviewMetaLine(plan, data, theme, scale) else PreviewStackedMeta(plan, data, theme, scale)
        PreviewInverse(plan, data, theme, scale)
    }
}

/** The chart with the low and the high under it — or, without a chart, the low and the high alone. */
@Composable
private fun PreviewUnderTheTexts(plan: WidgetLayoutPlan, data: PreviewData, words: WidgetStrings, theme: WidgetTheme, scale: PreviewScale) {
    if (plan.hasChart) {
        Spacer(Modifier.height(scale.dp(WidgetLayout.GAP_DP)))
        PreviewChart(plan, data, theme, scale)
    }
    PreviewLowHigh(plan, data, words, theme, scale)
}

@Composable
private fun PreviewText(text: String, color: Color, sp: Int, bold: Boolean, scale: PreviewScale, maxLines: Int = 1, modifier: Modifier = Modifier) {
    Text(
        text,
        color = color,
        fontSize = scale.sp(sp),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun PreviewRate(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    PreviewText(data.labels.rate, theme.textPrimary, plan.rateSp, bold = true, scale = scale)
}

@Composable
private fun PreviewAmount(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale, modifier: Modifier = Modifier) {
    PreviewText(data.labels.amount, theme.textSecondary, plan.amountSp, bold = false, scale = scale, modifier = modifier)
}

/** "0.10% ↑" — the change without its sign; the arrow carries it. */
@Composable
private fun PreviewDayChange(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    val delta = data.labels.dayDeltaPercent ?: return
    val rising = delta >= 0
    val color = if (rising) theme.accent else theme.negative
    Row(verticalAlignment = Alignment.CenterVertically) {
        PreviewText(formatWidgetPercent(delta) + "%", color, plan.textSp, bold = true, scale = scale)
        Spacer(Modifier.width(scale.dp(WidgetLayout.CHIP_ARROW_GAP_DP)))
        Image(
            painter = painterResource(if (rising) R.drawable.widget_arrow_up else R.drawable.widget_arrow_down),
            contentDescription = null,
            modifier = Modifier.size(scale.dp(plan.arrowDp)),
            colorFilter = ColorFilter.tint(color),
        )
    }
}

@Composable
private fun PreviewDate(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    PreviewText(data.date, theme.textMuted, plan.dateSp, bold = false, scale = scale)
}

@Composable
private fun PreviewInverse(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    if (WidgetElement.INVERSE_RATE !in plan.visible) return
    PreviewText(
        data.labels.inverse.orEmpty(),
        theme.textSecondary,
        plan.smallSp,
        bold = false,
        scale = scale,
        maxLines = plan.inverseRateLines,
        modifier = Modifier.padding(top = scale.dp(WidgetLayout.GAP_DP)),
    )
}

/** One line: the amount, the day change, the date. */
@Composable
private fun PreviewMetaLine(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PreviewAmount(plan, data, theme, scale)
        if (WidgetElement.DAY_CHANGE in plan.visible) {
            Spacer(Modifier.width(scale.dp(WidgetLayout.META_GAP_DP)))
            PreviewDayChange(plan, data, theme, scale)
        }
        if (WidgetElement.DATE in plan.visible && data.date.isNotBlank()) {
            Spacer(Modifier.width(scale.dp(WidgetLayout.META_GAP_DP)))
            PreviewDate(plan, data, theme, scale)
        }
    }
}

/** Stacked: the amount, then the day change and the date on their own lines. */
@Composable
private fun PreviewStackedMeta(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    Column {
        PreviewAmount(plan, data, theme, scale)
        // on the small card the lines under the amount get air above them
        val air = if (plan.sizeClass == WidgetSizeClass.SMALL) WidgetLayout.GAP_DP else 0
        if (WidgetElement.DAY_CHANGE in plan.visible) {
            Spacer(Modifier.height(scale.dp(air)))
            PreviewDayChange(plan, data, theme, scale)
        }
        if (WidgetElement.DATE in plan.visible && data.date.isNotBlank()) {
            Spacer(Modifier.height(scale.dp(WidgetLayout.GAP_DP)))
            PreviewDate(plan, data, theme, scale)
        }
    }
}

/**
 * The range's low and high. Two label-over-value columns when they fit
 * side by side; on a narrow widget "Low …… €40.85" rows instead.
 */
@Composable
private fun PreviewLowHigh(plan: WidgetLayoutPlan, data: PreviewData, words: WidgetStrings, theme: WidgetTheme, scale: PreviewScale) {
    if (WidgetElement.PERIOD_HIGH_LOW !in plan.visible) return
    val low = data.labels.low ?: return
    val high = data.labels.high ?: return
    Column {
        Spacer(Modifier.height(scale.dp(WidgetLayout.GAP_DP)))
        if (plan.highLowRows) {
            PreviewLowHighRow(words.low, low, theme, plan, scale)
            PreviewLowHighRow(words.high, high, theme, plan, scale)
        } else {
            Row(Modifier.fillMaxWidth()) {
                Column {
                    PreviewText(words.low, theme.textMuted, plan.smallSp, bold = false, scale = scale)
                    PreviewText(low, theme.textPrimary, plan.valueSp, bold = true, scale = scale)
                }
                Spacer(Modifier.width(scale.dp(WidgetLayout.HIGH_LOW_GAP_DP)))
                Column {
                    PreviewText(words.high, theme.textMuted, plan.smallSp, bold = false, scale = scale)
                    PreviewText(high, theme.textPrimary, plan.valueSp, bold = true, scale = scale)
                }
            }
        }
    }
}

@Composable
private fun PreviewLowHighRow(label: String, value: String, theme: WidgetTheme, plan: WidgetLayoutPlan, scale: PreviewScale) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PreviewText(label, theme.textMuted, plan.smallSp, bold = false, scale = scale, modifier = Modifier.weight(1f))
        PreviewText(value, theme.textPrimary, plan.valueSp, bold = true, scale = scale)
    }
}

/** The chart, from the widget's own renderer at the preview's pixel size. */
@Composable
private fun PreviewChart(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale) {
    val density = LocalDensity.current
    val width = scale.dp(plan.chartWidthDp)
    val height = scale.dp(plan.chartHeightDp)
    val rising = data.series.isRising
    val bitmap = remember(data.series, width, height, theme, rising, density) {
        SparklineRenderer.render(
            values = data.series.points.map { it.rate },
            widthPx = (width.value * density.density).roundToInt().coerceAtLeast(2),
            heightPx = (height.value * density.density).roundToInt().coerceAtLeast(2),
            lineArgb = (if (rising) theme.accent else theme.negative).toArgb(),
            fillArgb = (if (rising) theme.chartFill else theme.negative.copy(alpha = theme.chartFill.alpha)).toArgb(),
            density = density.density,
        )
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.size(width, height),
        contentScale = ContentScale.FillBounds,
    )
}

/** The refresh disc, from the widget's own renderer. */
@Composable
private fun PreviewRefresh(theme: WidgetTheme, scale: PreviewScale) {
    val density = LocalDensity.current
    val side = scale.dp(WidgetLayout.REFRESH_BUTTON_DP)
    val bitmap = remember(theme, side, density) {
        RefreshIconRenderer.render(
            sizePx = (side.value * density.density).roundToInt().coerceAtLeast(2),
            discArgb = theme.control.toArgb(),
            iconArgb = theme.textPrimary.toArgb(),
            density = density.density,
        )
    }
    Image(bitmap = bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(side, side))
}

/** The quick amounts panel: four presets with each converted at the current rate. */
@Composable
private fun PreviewPanel(plan: WidgetLayoutPlan, data: PreviewData, theme: WidgetTheme, scale: PreviewScale, beside: Boolean) {
    val padding = if (beside) WidgetLayout.PANEL_COMPACT_PADDING_DP else WidgetLayout.PANEL_PADDING_DP
    val gap = if (beside) WidgetLayout.PANEL_COMPACT_GAP_DP else WidgetLayout.PANEL_GAP_DP
    Column(
        modifier = (if (beside) Modifier.width(scale.dp(WidgetLayout.PANEL_WIDTH_DP)) else Modifier.fillMaxWidth())
            .clip(RoundedCornerShape(scale.dp(WidgetLayout.PANEL_CORNER_DP)))
            .background(theme.panel)
            .padding(horizontal = scale.dp(WidgetLayout.PANEL_PADDING_DP), vertical = scale.dp(padding)),
    ) {
        data.labels.quickRows.forEachIndexed { index, (preset, value) ->
            if (index > 0) Spacer(Modifier.height(scale.dp(gap)))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PreviewText(preset, theme.textSecondary, plan.panelLabelSp, bold = false, scale = scale, modifier = Modifier.weight(1f))
                PreviewText(value, theme.textPrimary, plan.panelValueSp, bold = true, scale = scale)
            }
        }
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
