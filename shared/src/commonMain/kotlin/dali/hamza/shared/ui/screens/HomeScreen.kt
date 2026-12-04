package dali.hamza.shared.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.automirrored.outlined.ArrowForward
import dali.hamza.shared.ui.icons.automirrored.outlined.ArrowRightAlt
import dali.hamza.shared.ui.icons.outlined.ArrowDropDown
import dali.hamza.shared.ui.icons.outlined.ArrowDropUp
import dali.hamza.shared.ui.icons.outlined.ChevronRight
import dali.hamza.shared.ui.icons.outlined.CurrencyExchange
import dali.hamza.shared.ui.icons.outlined.History
import dali.hamza.shared.ui.icons.outlined.NotificationsActive
import dali.hamza.shared.ui.icons.outlined.NotificationsNone
import dali.hamza.shared.ui.icons.outlined.Star
import dali.hamza.shared.ui.icons.outlined.SwapHoriz
import dali.hamza.shared.ui.icons.outlined.Sync
import dali.hamza.shared.domain.models.MetalQuote
import dali.hamza.shared.domain.models.PreciousMetal

import kotlinx.coroutines.launch
import dali.hamza.shared.ui.viewmodel.MetalsUiState
import dali.hamza.shared.ui.viewmodel.MetalsViewModel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.platform.currentHourOfDay
import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.ExchangeRate
import dali.hamza.shared.domain.models.Transaction
import dali.hamza.shared.ui.components.AddRateAlertDialog
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.ui.components.LedgerWindowMode
import dali.hamza.shared.ui.components.LedgerChart
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.components.isExpanded
import dali.hamza.shared.ui.components.EmptyState
import dali.hamza.shared.ui.components.LedgerButton
import dali.hamza.shared.ui.components.LedgerButtonVariant
import dali.hamza.shared.ui.components.LedgerInput
import dali.hamza.shared.ui.components.LedgerLogoMark
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.components.Sparkline
import dali.hamza.shared.ui.components.SectionHeader
import dali.hamza.shared.ui.components.GoldSection
import dali.hamza.shared.ui.components.ChartSkeleton
import dali.hamza.shared.ui.components.MarketCardSkeleton
import dali.hamza.shared.ui.components.ShimmerHost
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.theme.LedgerNumeric
import dali.hamza.shared.ui.viewmodel.HomeViewModel
import dali.hamza.shared.ui.viewmodel.GoldViewModel
import dali.hamza.shared.domain.repository.IRepository
import dali.hamza.shared.ui.viewmodel.PairCardData
import dali.hamza.shared.ui.viewmodel.RateAlertsViewModel
import dali.hamza.shared.ui.viewmodel.SharedViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.metals_retry
import echangecurrencyapp.shared.generated.resources.metals_row_desc
import echangecurrencyapp.shared.generated.resources.metals_stale_note
import echangecurrencyapp.shared.generated.resources.metals_strip_title
import echangecurrencyapp.shared.generated.resources.metals_unavailable
import echangecurrencyapp.shared.generated.resources.metals_usd_fallback
import echangecurrencyapp.shared.generated.resources.metal_name_gold
import echangecurrencyapp.shared.generated.resources.metal_name_palladium
import echangecurrencyapp.shared.generated.resources.metal_name_platinum
import echangecurrencyapp.shared.generated.resources.metal_name_silver
import echangecurrencyapp.shared.generated.resources.alerts_active_for
import echangecurrencyapp.shared.generated.resources.alerts_add_for
import echangecurrencyapp.shared.generated.resources.common_amount
import echangecurrencyapp.shared.generated.resources.common_from
import echangecurrencyapp.shared.generated.resources.common_to
import echangecurrencyapp.shared.generated.resources.home_day_high
import echangecurrencyapp.shared.generated.resources.home_day_low
import echangecurrencyapp.shared.generated.resources.home_change_7d
import echangecurrencyapp.shared.generated.resources.home_change
import echangecurrencyapp.shared.generated.resources.home_cta_convert_subtitle
import echangecurrencyapp.shared.generated.resources.home_cta_convert_title
import echangecurrencyapp.shared.generated.resources.home_headline
import echangecurrencyapp.shared.generated.resources.home_subtitle
import echangecurrencyapp.shared.generated.resources.home_watchlist
import echangecurrencyapp.shared.generated.resources.home_execute_exchange
import echangecurrencyapp.shared.generated.resources.home_fee
import echangecurrencyapp.shared.generated.resources.home_fee_value
import echangecurrencyapp.shared.generated.resources.home_from_currency
import echangecurrencyapp.shared.generated.resources.home_greeting_afternoon
import echangecurrencyapp.shared.generated.resources.home_greeting_evening
import echangecurrencyapp.shared.generated.resources.home_greeting_morning
import echangecurrencyapp.shared.generated.resources.home_greeting_night
import echangecurrencyapp.shared.generated.resources.home_history
import echangecurrencyapp.shared.generated.resources.home_live
import echangecurrencyapp.shared.generated.resources.home_loading_7d
import echangecurrencyapp.shared.generated.resources.home_loading_rates
import echangecurrencyapp.shared.generated.resources.home_market_overview
import echangecurrencyapp.shared.generated.resources.home_no_exchanges
import echangecurrencyapp.shared.generated.resources.home_open_full_converter
import echangecurrencyapp.shared.generated.resources.home_open_history_desc
import echangecurrencyapp.shared.generated.resources.home_recent_activity
import echangecurrencyapp.shared.generated.resources.home_refresh_desc
import echangecurrencyapp.shared.generated.resources.home_select
import echangecurrencyapp.shared.generated.resources.home_to_currency
import echangecurrencyapp.shared.generated.resources.home_today
import echangecurrencyapp.shared.generated.resources.home_yesterday
import echangecurrencyapp.shared.generated.resources.home_your_markets
import echangecurrencyapp.shared.generated.resources.quick_amount_placeholder
import echangecurrencyapp.shared.generated.resources.quick_swap_desc
import echangecurrencyapp.shared.generated.resources.quick_title
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

/**
 * Sovereign Market Dashboard (design frame `RbQhR`) — Home tab.
 *
 * Layout follows the pen file section by section:
 * 1. Market Overview — top pairs with live rates (mini charts land with
 *    Phase 4 /historical data)
 * 2. Asset Explorer & Conversion Tool — Quick Exchange with fee row
 *    (design copy) and "Execute Exchange" action
 * 3. Recent Activity — minimized bento; transactions arrive in Phase 4
 *
 * The top bar shows the profile username (design: "SOVEREIGN"), not the
 * app name.
 */
@Composable
fun HomeScreen(
    viewModel: SharedViewModel,
    homeViewModel: HomeViewModel,
    onOpenConverter: () -> Unit,
    onOpenHistory: () -> Unit,
    /** Open one tracked market's price history (defaults to the app pair). */
    onOpenPair: (base: String, quote: String) -> Unit = { _, _ -> onOpenHistory() },
    marketPreferences: List<String> = emptyList(),
    onOpenRateAlerts: () -> Unit = {},
    chartStyle: LedgerChartStyle = LedgerChartStyle.LINE,
    goldViewModel: GoldViewModel? = null,
    onConvertGold: (from: String, to: String, unit: dali.hamza.shared.common.MetalPricing.GoldUnit) -> Unit = { _, _, _ -> },
    metalsViewModel: MetalsViewModel? = null,
    onOpenMetal: (PreciousMetal) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val homeState by homeViewModel.state.collectAsState()

    // rate alerts: bell on the market cards — a tracked market becomes a
    // local alert in one tap (add dialog pre-filled with the pair)
    val rateAlertsViewModel = remember {
        KoinPlatform.getKoin()?.get<RateAlertsViewModel>()
            ?: error("initSharedKoin() must run before HomeScreen()")
    }
    var alertQuote by remember { mutableStateOf<String?>(null) }

    // Gold section (plans/gold-section.md): loads independently of the
    // market cards — its failure never blocks Home or clears fiat data.
    // Resolves from Koin when the host didn't inject one (same pattern as
    // RateAlertsViewModel above).
    val goldVm = goldViewModel ?: remember {
        KoinPlatform.getKoin()?.get<GoldViewModel>()
            ?: GoldViewModel(
                KoinPlatform.getKoin()?.get<IRepository>()
                    ?: error("initSharedKoin() must run before HomeScreen()")
            )
    }
    val goldState by goldVm.state.collectAsState()

    // Metals strip (metals v3, Option C): silver/platinum/palladium live
    // below the Gold section — the strip loads its own three quotes via
    // [MetalsViewModel.loadStrip], never the full detail route's history
    // fan-out. Same Koin-fallback pattern as the Gold section above.
    val metalsVm = metalsViewModel ?: remember {
        KoinPlatform.getKoin()?.get<MetalsViewModel>()
            ?: MetalsViewModel(
                KoinPlatform.getKoin()?.get<IRepository>()
                    ?: error("initSharedKoin() must run before HomeScreen()")
            )
    }
    val metalsState by metalsVm.state.collectAsState()
    LaunchedEffect(state.marketBase) { metalsVm.loadStrip(state.marketBase.ifEmpty { "USD" }) }

    val topRates = state.rates.topPairs()

    // market-overview cards: the user's onboarding selections (Account can
    // change them); falls back to the design majors while nothing is chosen.
    // Keyed on the stored market base — never on the converter's
    // From: changing a quick exchange must not re-quote the dashboard.
    val marketBase = state.marketBase.ifEmpty { "USD" }
    val cardsRates = remember(state.rates, marketPreferences, marketBase) {
        marketPreferences
            .filter { it != marketBase }
            .mapNotNull { code -> state.rates.firstOrNull { it.name == code } }
            .let { selected -> if (marketPreferences.isEmpty()) topRates.take(3) else selected }
    }
    // skeleton count mirrors the loaded card list: one per tracked market
    // (minus the base), or the design default of 3 while nothing is chosen
    val expectedCardCount = if (marketPreferences.isEmpty()) {
        3
    } else {
        marketPreferences.count { it != marketBase }.coerceAtLeast(1)
    }

    // pair cards: reload when the market base or selected rates change
    LaunchedEffect(marketBase, cardsRates) {
        homeViewModel.load(marketBase, cardsRates)
    }
    // gold: keyed by the display base — the ViewModel coalesces duplicates,
    // cancels outdated loads and keeps the last valid snapshot on failure
    LaunchedEffect(marketBase) {
        goldVm.load(marketBase)
    }
    // recent activity: keep fresh while Home is visible
    LaunchedEffect(Unit) {
        homeViewModel.loadTransactions()
        while (true) {
            kotlinx.coroutines.delay(10_000)
            homeViewModel.refreshTransactions()
        }
    }

    LedgerWindowMode { windowMode ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        LedgerTopAppBar(
            title = state.username,
            leading = { LedgerLogoMark() },
            greeting = greetingForHour(currentHourOfDay()),
            avatarInitials = state.username,
            trailing = {
                // app-bar refresh: one tap force-refreshes every Home
                // section — shared rate table (guest hourly window still
                // applies there by design), gold section, metals strip —
                // with a spinning icon while any of them is in flight
                val refreshScope = rememberCoroutineScope()
                var refreshing by remember { mutableStateOf(false) }
                val spin by rememberInfiniteTransition(label = "refresh")
                    .animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
                        label = "spin",
                    )
                IconButton(onClick = {
                    if (refreshing) return@IconButton
                    refreshing = true
                    refreshScope.launch {
                        viewModel.refresh()
                        goldVm.retry()
                        metalsVm.loadStrip(state.marketBase.ifEmpty { "USD" }, forceRefresh = true)
                        refreshing = false
                    }
                }) {
                    Icon(
                        Icons.Outlined.Sync,
                        contentDescription = stringResource(Res.string.home_refresh_desc),
                        tint = LedgerColors.Blue,
                        modifier = if (refreshing) {
                            Modifier.graphicsLayer { rotationZ = spin }
                        } else {
                            Modifier
                        },
                    )
                }
            },
        )

        // ---- design rhythm: 24dp side margins, 32dp between sections -----
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {

            Spacer(Modifier.height(24.dp))

            if (windowMode.isExpanded) {
                // ---- iPad layout (plans/tablet-ui.md): market column = the
                // user's markets as a selector + the SELECTED market's chart
                // + quick exchange below; 292dp tools column = favorites
                // (all markets w/ selection + 7-day stats) + recent activity
                var selectedQuote by remember { mutableStateOf<String?>(null) }
                val expandedCards = homeState.pairCards.ifEmpty {
                    cardsRates.map { PairCardData(quote = it.name, rate = it.rate) }
                }
                val selectedCard = expandedCards.firstOrNull { it.quote == selectedQuote }
                    ?: expandedCards.firstOrNull()

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MarketOverviewSection(
                            pairCards = expandedCards,
                            base = marketBase,
                            alertedQuotes = rateAlertsViewModel.alerts.map { it.quote }.toSet(),
                            onAddAlert = { alertQuote = it },
                            onOpenRateAlerts = onOpenRateAlerts,
                            chartStyle = chartStyle,
                            expanded = true,
                            selectedQuote = selectedCard?.quote,
                            onSelectQuote = { selectedQuote = it },
                            skeletonCount = expectedCardCount,
                            historyLoading = homeState.isLoading,
                        )

                        selectedCard?.let { card ->
                            Spacer(Modifier.height(16.dp))
                            SelectedMarketPanel(
                                card = card,
                                base = marketBase,
                                chartStyle = chartStyle,
                            )
                        }

                        // ---- design order: Market Overview → Gold → Quick
                        // Exchange (plans/gold-section.md) — same card spans
                        // the market column on tablets; 16dp matches this
                        // column's block rhythm
                        Spacer(Modifier.height(16.dp))
                        GoldSection(
                            state = goldState,
                            onConvertGold = onConvertGold,
                            onRetry = goldVm::retry,
                        )

                        // metals v3, Option C (design node kksWv): the Home
                        // Gold section stays authoritative for gold — the
                        // LIVE silver/platinum/palladium strip sits right
                        // below it; a row pushes the metal detail screen
                        Spacer(Modifier.height(12.dp))
                        MetalsLiveStrip(
                            state = metalsState,
                            onOpenMetal = onOpenMetal,
                            onRetry = metalsVm::retry,
                        )

                        Spacer(Modifier.height(16.dp))
                        // shortcut only: the converter is a root of its own
                        ConverterShortcut(onOpenConverter = onOpenConverter)
                    }
                    Column(modifier = Modifier.width(292.dp)) {
                        FavoritesPanel(
                            cards = expandedCards,
                            base = marketBase,
                            selectedQuote = selectedCard?.quote,
                            onSelect = { selectedQuote = it },
                        )
                        Spacer(Modifier.height(16.dp))
                        RecentActivitySection(
                            transactions = homeState.recentTransactions,
                            onOpenHistory = onOpenHistory,
                        )
                    }
                }
            } else {
                // ============ Option C compact Home ===========================
                // Spotlight -> watchlist -> gold -> other metals -> shortcuts ->
                // recent activity. Discovery only: the converter has its own
                // root, so nothing on Home executes or records a conversion.
                val cards = homeState.pairCards.ifEmpty {
                    cardsRates.map { PairCardData(quote = it.name, rate = it.rate) }
                }
                val alertedQuotes = rateAlertsViewModel.alerts.map { it.quote }.toSet()

                // 1. headline
                HomeHeadline()

                // 2. spotlight: the first tracked market, full card
                MarketOverviewSection(
                    pairCards = cards.take(1),
                    base = marketBase,
                    alertedQuotes = alertedQuotes,
                    onAddAlert = { alertQuote = it },
                    onOpenRateAlerts = onOpenRateAlerts,
                    chartStyle = chartStyle,
                    skeletonCount = 1,
                    historyLoading = homeState.isLoading,
                )

                // 3. the rest of the watchlist as compact rows
                if (cards.size > 1) {
                    Spacer(Modifier.height(24.dp))
                    WatchlistRows(
                        cards = cards.drop(1),
                        base = marketBase,
                        alertedQuotes = alertedQuotes,
                        onAddAlert = { alertQuote = it },
                        onOpenPair = onOpenPair,
                    )
                }

                // 4. Gold (per-gram by karat) - unchanged feature set
                Spacer(Modifier.height(28.dp))
                GoldSection(
                    state = goldState,
                    onConvertGold = onConvertGold,
                    onRetry = goldVm::retry,
                )

                // metals v3, Option C - Home Gold stays authoritative, the
                // LIVE strip below loads its own three quotes
                Spacer(Modifier.height(12.dp))
                MetalsLiveStrip(
                    state = metalsState,
                    onOpenMetal = onOpenMetal,
                    onRetry = metalsVm::retry,
                )

                // 5. shortcut to the dedicated converter
                Spacer(Modifier.height(28.dp))
                ConverterShortcut(onOpenConverter = onOpenConverter)

                // 6. history entry + recent activity
                Spacer(Modifier.height(28.dp))
                RecentActivitySection(
                    transactions = homeState.recentTransactions,
                    onOpenHistory = onOpenHistory,
                )
            }

            Spacer(Modifier.height(48.dp))
        }
    }
    }

    // market-card bell → add an alert for that pair
    alertQuote?.let { quote ->
        AddRateAlertDialog(
            currencies = state.currencies,
            initialBase = marketBase,
            initialQuote = quote,
            tier = rateAlertsViewModel.tier,
            atLocalCap = rateAlertsViewModel.localAlerts.size >= rateAlertsViewModel.maxLocalAlerts,
            atServerCap = rateAlertsViewModel.serverAlerts.size >= rateAlertsViewModel.maxServerAlerts,
            onDismiss = { alertQuote = null },
            onConfirm = { base, quoteCurrency, mode, intervalMinutes, thresholdPercent, source ->
                alertQuote = null
                rateAlertsViewModel.addAlert(
                    base,
                    quoteCurrency,
                    mode,
                    intervalMinutes,
                    thresholdPercent,
                    source,
                )
            },
        )
    }
}

// ------------------------------------------------------ 1. market overview

/** Top pairs — majors first, MAD included (design shows EUR/BTC/XAU rows). */
private val TOP_PAIRS = listOf("EUR", "GBP", "MAD", "JPY", "CHF", "CAD")

private fun List<ExchangeRate>.topPairs(): List<ExchangeRate> =
    TOP_PAIRS.mapNotNull { symbol -> firstOrNull { it.name == symbol } }

@Composable
private fun MarketOverviewSection(
    pairCards: List<PairCardData>,
    base: String?,
    alertedQuotes: Set<String>,
    onAddAlert: (String) -> Unit,
    onOpenRateAlerts: () -> Unit,
    chartStyle: LedgerChartStyle = LedgerChartStyle.LINE,
    expanded: Boolean = false,
    // tablet drill-in: when set, cards act as a selector for the detail
    // panel (selected card outlined, click switches the chart/favorites)
    selectedQuote: String? = null,
    onSelectQuote: ((String) -> Unit)? = null,
    // how many skeleton cards to show while pairCards is empty — pass the
    // user's market count so loading mirrors the loaded layout
    skeletonCount: Int = 3,
    // 7-day history still fetching? cards keep the chart slot shimmering
    // instead of collapsing it (see PairCard)
    historyLoading: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SectionHeader(
            title = stringResource(Res.string.home_market_overview),
            icon = Icons.Outlined.CurrencyExchange,
            modifier = Modifier.weight(1f),
        )
        LiveChip()
    }
    Spacer(Modifier.height(16.dp))

    if (pairCards.isEmpty()) {
        // Skeleton loading: placeholder cards mirror the real ones (same
        // shell, same geometry, fake chart silhouette) and match the number
        // of markets the user tracks — one per market, default 3 — so the
        // section is fully laid out before data lands and nothing reflows.
        // One announcement for the whole section; the bars stay decorative.
        val count = skeletonCount.coerceIn(1, 6)
        val loadingDescription = stringResource(Res.string.home_loading_rates)
        ShimmerHost {
            if (expanded) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.semantics { contentDescription = loadingDescription },
                ) {
                    repeat(count) {
                        Box(modifier = Modifier.weight(1f)) {
                            MarketCardSkeleton(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.semantics { contentDescription = loadingDescription },
                ) {
                    repeat(count) { MarketCardSkeleton() }
                }
            }
        }
        return
    }

    // long-press drag reordering lives in Onboarding + Account → Market
    // Preferences (same persisted order); Home cards just render it.
    // Expanded (iPad): snapshot strip — the cards share one row and act as
    // a selector for the detail panel when onSelectQuote is set.
    if (expanded) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pairCards.forEach { card ->
                val hasAlert = card.quote in alertedQuotes
                val isSelected = onSelectQuote != null && card.quote == selectedQuote
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 1.5.dp,
                                    color = LedgerColors.Green,
                                    shape = RoundedCornerShape(16.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .then(
                            if (onSelectQuote != null) {
                                Modifier.clickable { onSelectQuote(card.quote) }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    PairCard(
                        card = card,
                        base = base,
                        hasAlert = hasAlert,
                        onAlert = {
                            if (hasAlert) onOpenRateAlerts() else onAddAlert(card.quote)
                        },
                        chartStyle = chartStyle,
                        historyLoading = historyLoading,
                    )
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            pairCards.forEach { card ->
                val hasAlert = card.quote in alertedQuotes
                PairCard(
                    card = card,
                    base = base,
                    hasAlert = hasAlert,
                    onAlert = {
                        // tracked market → manage it; untracked → offer to add
                        if (hasAlert) onOpenRateAlerts() else onAddAlert(card.quote)
                    },
                    chartStyle = chartStyle,
                    historyLoading = historyLoading,
                )
            }
        }
    }
}

/**
 * Design "EUR/USD Card" (updated pen): full-width #2A2A2A card —
 * one-line pair title + full name, 7-day delta chip, 4-decimal rate
 * (Manrope 700/30) and the 64dp warm-white sparkline. The trailing bell
 * adds (or manages) the local rate alert for the pair.
 */
@Composable
private fun PairCard(
    card: PairCardData,
    base: String?,
    hasAlert: Boolean,
    onAlert: () -> Unit,
    chartStyle: LedgerChartStyle = LedgerChartStyle.LINE,
    // true while the 7-day history is still being fetched; the chart slot
    // is ALWAYS reserved (loading/success/unavailable) so the card never
    // changes height when history lands — the skeleton reserves it too
    historyLoading: Boolean = false,
) {
    val pairTitle = base?.let { "${card.quote}/$it" } ?: card.quote
    BentoCard(
        fill = LedgerColors.Card,
        padding = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // full pair title (design "EUR/USD Card"): quote against
                    // the session base, so the card answers "compared to what?"
                    text = pairTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    ),
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = shortCurrencyName(card.quote),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextTertiary,
                )
            }
            card.deltaPercent?.let { delta ->
                DeltaChip(percent = delta)
            }
            Spacer(Modifier.width(12.dp))
            AlertBell(pair = pairTitle, hasAlert = hasAlert, onAlert = onAlert)
        }
        Text(
            modifier = Modifier.padding(top = 16.dp),
            text = formatRateDigits(card.rate, 4),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
            ),
            color = LedgerColors.TextPrimary,
        )
        if (card.spark.size >= 2) {
            Spacer(Modifier.height(16.dp))
            Sparkline(
                values = card.spark,
                color = LedgerColors.TextPrimary,
                style = chartStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
            )
        } else if (historyLoading) {
            // history on its way — shimmering chart silhouette in the
            // reserved slot (same 16+64dp geometry as the real chart)
            Spacer(Modifier.height(16.dp))
            ShimmerHost {
                ChartSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                )
            }
        } else {
            // history unavailable — keep the slot reserved with a quiet
            // baseline instead of collapsing the card
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(LedgerColors.GridLine),
                )
            }
        }
    }
}

/**
 * Market-card bell — muted/outline when the pair has no alert (tap: add),
 * gold/active when one exists (tap: manage alerts).
 */
@Composable
private fun AlertBell(
    pair: String,
    hasAlert: Boolean,
    onAlert: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (hasAlert) LedgerColors.Gold.copy(alpha = 0.12f) else LedgerColors.NavyDeep
            )
            .clickable(onClick = onAlert),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (hasAlert) {
                Icons.Outlined.NotificationsActive
            } else {
                Icons.Outlined.NotificationsNone
            },
            contentDescription = if (hasAlert) {
                stringResource(Res.string.alerts_active_for, pair)
            } else {
                stringResource(Res.string.alerts_add_for, pair)
            },
            tint = if (hasAlert) LedgerColors.Gold else LedgerColors.TextTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Metals live strip (metals v3, Option C — design node `kksWv`): a card
 * under the Home Gold section with LIVE silver/platinum/palladium rows.
 * Each row: code badge, name, trimmed spot, day-Δ chip, chevron — tapping
 * pushes the metal detail screen. Gold itself stays in its own section.
 */
@Composable
private fun MetalsLiveStrip(
    state: MetalsUiState,
    onOpenMetal: (PreciousMetal) -> Unit,
    onRetry: () -> Unit,
) {
    val strip = listOf(PreciousMetal.SILVER, PreciousMetal.PLATINUM, PreciousMetal.PALLADIUM)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LedgerColors.Card)
            .border(1.dp, LedgerColors.GridLine, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(Res.string.metals_strip_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            LiveChip()
        }
        if (state.quotes.isEmpty() && !state.loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(Res.string.metals_unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color = LedgerColors.TextMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(Res.string.metals_retry),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.Gold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        } else {
            strip.forEach { metal ->
                MetalStripRow(
                    metal = metal,
                    quote = state.quotes[metal],
                    requestedCurrency = state.requestedCurrency,
                    usdFallback = metal in state.usdFallbackMetals,
                    onClick = { onOpenMetal(metal) },
                )
            }
        }
        if (state.staleMetals.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.metals_stale_note),
                style = MaterialTheme.typography.labelSmall,
                color = LedgerColors.TextMuted,
            )
        }
    }
}

/** Accent per strip metal — mirrors the Metals overview badge palette. */
@Composable
private fun stripMetalAccent(metal: PreciousMetal) = when (metal) {
    PreciousMetal.SILVER -> LedgerColors.TextSecondary
    PreciousMetal.PLATINUM -> LedgerColors.BlueSoft
    else -> LedgerColors.TextMuted
}

/** Localized strip metal name (design shows the full name, not the code). */
@Composable
private fun stripMetalLabel(metal: PreciousMetal): String = when (metal) {
    PreciousMetal.SILVER -> stringResource(Res.string.metal_name_silver)
    PreciousMetal.PLATINUM -> stringResource(Res.string.metal_name_platinum)
    PreciousMetal.PALLADIUM -> stringResource(Res.string.metal_name_palladium)
    PreciousMetal.GOLD -> stringResource(Res.string.metal_name_gold)
}

/** One strip row — design `Silver/Platinum/Palladium Row` (node kksWv). */
@Composable
private fun MetalStripRow(
    metal: PreciousMetal,
    quote: MetalQuote?,
    requestedCurrency: String,
    usdFallback: Boolean,
    onClick: () -> Unit,
) {
    val accent = stripMetalAccent(metal)
    val name = stripMetalLabel(metal)
    val rowDescription = stringResource(Res.string.metals_row_desc, name)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = quote != null, onClick = onClick)
            .semantics { contentDescription = rowDescription }
            .padding(vertical = 2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = metal.code,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = when {
                    quote != null -> formatMetalNumber(quote.spotPerTroyOunce)
                    else -> "…"
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (quote != null) LedgerColors.TextPrimary else LedgerColors.TextMuted,
            )
            val delta = quote?.deltaPercent
            if (delta != null) {
                DeltaChip(delta)
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextMuted,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = LedgerColors.TextTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
    if (usdFallback && quote != null) {
        Text(
            text = stringResource(Res.string.metals_usd_fallback, requestedCurrency),
            style = MaterialTheme.typography.labelSmall,
            color = LedgerColors.TextMutedAlt,
            modifier = Modifier.padding(start = 40.dp),
        )
    }
}

/** 7-day change chip: tiny direction arrow + Inter 600/14, green/red. */
@Composable
private fun DeltaChip(percent: Double) {

    val positive = percent >= 0
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(
                (if (positive) LedgerColors.Green else LedgerColors.Error).copy(alpha = 0.10f)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = if (positive) {
                Icons.Outlined.ArrowDropUp
            } else {
                Icons.Outlined.ArrowDropDown
            },
            contentDescription = null,
            tint = if (positive) LedgerColors.Green else LedgerColors.Error,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = (if (positive) "+" else "-") +
                formatLedgerNumber(kotlin.math.abs(percent)).trimEnd('0').trimEnd('.') + "%",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = if (positive) LedgerColors.Green else LedgerColors.Error,
        )
    }
}

/** Design "LIVE" badge (Inter 600/10, green). */
@Composable
private fun LiveChip() {
    val transition = rememberInfiniteTransition(label = "live")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "live-alpha",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LedgerColors.GreenGlow)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(LedgerColors.Green)
        )
        Text(
            modifier = Modifier.padding(start = 6.dp),
            text = stringResource(Res.string.home_live),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.Green,
        )
    }
}

// ------------------------------------------------ Option C: Home shortcuts

/** Option C headline: discovery first - the converter is one tap away. */
@Composable
private fun HomeHeadline() {
    Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
        Text(
            text = stringResource(Res.string.home_headline),
            style = MaterialTheme.typography.headlineMedium,
            color = LedgerColors.TextPrimary,
        )
        Text(
            text = stringResource(Res.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = LedgerColors.TextMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/**
 * The tracked markets behind the spotlight, as compact rows. Same header
 * recipe and the same width as the Gold section below (SectionHeader: icon
 * tile + headline + trailing chip), so the title, the caption chip and the
 * bells line up with that section edge for edge.
 */
@Composable
private fun WatchlistRows(
    cards: List<PairCardData>,
    base: String,
    alertedQuotes: Set<String>,
    onAddAlert: (String) -> Unit,
    onOpenPair: (base: String, quote: String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(Res.string.home_watchlist),
            icon = Icons.Outlined.Star,
            iconTint = LedgerColors.Green,
            trailing = {
                CaptionChip(text = stringResource(Res.string.home_change_7d))
            },
        )
        Spacer(Modifier.height(8.dp))
        cards.forEachIndexed { index, card ->
            WatchlistRow(
                card = card,
                base = base,
                hasAlert = card.quote in alertedQuotes,
                onAlert = { onAddAlert(card.quote) },
                onClick = { onOpenPair(base, card.quote) },
                showDivider = index < cards.lastIndex,
            )
        }
    }
}

/** A column caption as a quiet chip, mirroring the Gold section's `XAU · 24K` tile. */
@Composable
private fun CaptionChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = LedgerColors.TextMuted,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LedgerColors.SurfaceRaised)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** One tracked market: badge, pair, live rate, 7-day change, alert bell. */
@Composable
private fun WatchlistRow(
    card: PairCardData,
    base: String,
    hasAlert: Boolean,
    onAlert: () -> Unit,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(LedgerColors.GreenSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = card.quote.take(2).uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.Green,
                )
            }
            Spacer(Modifier.width(12.dp))
            // line 1: the pair, never wrapped; line 2: the 7-day change.
            // A third line (the currency name) and the wide delta chip made
            // this row wrap to three lines on a 375 pt phone.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${card.quote}/$base",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                val delta = card.deltaPercent
                Text(
                    text = if (delta == null) "—" else signedChange(delta),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = when {
                        delta == null -> LedgerColors.TextMuted
                        delta < 0 -> LedgerColors.Error
                        else -> LedgerColors.Green
                    },
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatLedgerNumber(card.rate),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LedgerNumeric,
                ),
                color = LedgerColors.TextPrimary,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(8.dp))
            Spacer(Modifier.width(6.dp))
            AlertBell(pair = card.quote, hasAlert = hasAlert, onAlert = onAlert)
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 46.dp),
                thickness = 1.dp,
                color = LedgerColors.BorderSoft,
            )
        }
    }
}

/**
 * Shortcut to the dedicated converter root. Prefills nothing and records
 * nothing - the explicit Convert action lives on the Convert screen.
 */
@Composable
private fun ConverterShortcut(onOpenConverter: () -> Unit) {
    BentoCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clickable(onClick = onOpenConverter),
        fill = LedgerColors.GreenSoft,
        cornerRadius = 18.dp,
        padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.home_cta_convert_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = stringResource(Res.string.home_cta_convert_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = LedgerColors.Green,
            )
        }
    }
}

// ----------------------------------------------------- 3. recent activity

@Composable
private fun RecentActivitySection(
    transactions: List<Transaction>,
    onOpenHistory: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        Text(
            text = stringResource(Res.string.home_recent_activity),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            ),
            color = LedgerColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.clickable(onClick = onOpenHistory),
        ) {
            Text(
                text = stringResource(Res.string.home_history),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.Blue,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowRightAlt,
                contentDescription = stringResource(Res.string.home_open_history_desc),
                tint = LedgerColors.Blue,
                modifier = Modifier.size(12.dp),
            )
        }
    }
    Spacer(Modifier.height(16.dp))

    BentoCard(fill = LedgerColors.SurfaceElevated) {
        if (transactions.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LedgerColors.Green.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = LedgerColors.Green,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = stringResource(Res.string.home_no_exchanges),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LedgerColors.TextSecondary,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                transactions.forEachIndexed { index, tx ->
                    ActivityRow(tx = tx, tint = if (index % 2 == 0) LedgerColors.Green else LedgerColors.Blue)
                }
            }
        }
    Spacer(Modifier.height(ledgerNavClearance()))    // liquid-glass nav clearance
    }
}

/** Design activity row: icon tile + "Exchanged X to Y" + time, +received on the right. */
@Composable
private fun ActivityRow(tx: Transaction, tint: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LedgerColors.Card.copy(alpha = 0.50f))
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.CurrencyExchange,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${tx.base} → ${tx.quote}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )
            Text(
                text = activityTimeLabel(tx.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = LedgerColors.TextTertiary,
            )
        }
        Text(
            text = "+" + formatLedgerNumber(tx.amountQuote) + " " + tx.quote,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = LedgerColors.Green,
        )
    }
}

/** "Today, 15:30" / "Yesterday, 08:15" / "Oct 12, 09:05" style labels. */
@Composable
private fun activityTimeLabel(timestamp: Long): String {
    val now = dali.hamza.shared.common.nowMillis()
    val today = dali.hamza.shared.common.DateUtils.epochDayOf(now)
    val day = dali.hamza.shared.common.DateUtils.epochDayOf(timestamp)
    val time = DateUtils.formatDateTime(timestamp).substringAfter(' ')
    return when (today - day) {
        0L -> stringResource(Res.string.home_today, time)
        1L -> stringResource(Res.string.home_yesterday, time)
        else -> DateUtils.formatDateTime(timestamp).let {
            it.substring(5, 10).replace('-', '/') + ", " + time
        }
    }
}

// ------------------------------------------------------------------ helpers

/**
 * Time-based greeting shown above the username — used until a login /
 * guest profile exists (Account phase).
 */
@Composable
internal fun greetingForHour(hour: Int): String = when (hour) {
    in 5..11 -> stringResource(Res.string.home_greeting_morning)
    in 12..16 -> stringResource(Res.string.home_greeting_afternoon)
    in 17..21 -> stringResource(Res.string.home_greeting_evening)
    else -> stringResource(Res.string.home_greeting_night)
}

/**
 * Ledger-style number formatting (KMP-safe, locale-stable):
 * 3 fraction digits everywhere (design decision).
 */
internal fun formatLedgerNumber(value: Double): String {
    val precision = 3
    val factor = pow10(precision)
    val rounded = kotlin.math.round(value * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < precision) text += "0"
    return text
}

/**
 * Short display names for pair cards — curated for majors, falls back to
 * the catalog's full name.
 */
internal fun shortCurrencyName(code: String): String = when (code) {
    "EUR" -> "Euro"
    "GBP" -> "Pound"
    "USD" -> "US Dollar"
    "MAD" -> "Dirham"
    "DZD" -> "Dinar"
    "TND" -> "Dinar"
    "JPY" -> "Yen"
    "CHF" -> "Franc"
    "CAD" -> "Cad Dollar"
    "AUD" -> "Aus Dollar"
    "NZD" -> "NZ Dollar"
    "CNY" -> "Yuan"
    "TRY" -> "Lira"
    "SAR" -> "Riyal"
    "AED" -> "Emir. Dirham"
    "EGP" -> "Egypt. Pound"
    "ZAR" -> "Rand"
    "INR" -> "Rupee"
    "SEK" -> "Krona"
    "NOK", "DKK" -> "Krone"
    "PLN" -> "Zloty"
    "CZK" -> "Koruna"
    "HKD" -> "HK Dollar"
    "SGD" -> "SG Dollar"
    "KRW" -> "Won"
    "BRL" -> "Real"
    "MXN" -> "Peso"
    else -> CurrenciesCatalog.byCode(code)?.fullCountryName ?: code
}

/** Signed 7-day change for a watchlist row ("+1.108%" / "−0.420%"). */
private fun signedChange(percent: Double): String =
    if (percent >= 0) {
        "+" + formatLedgerNumber(percent) + "%"
    } else {
        "\u2212" + formatLedgerNumber(kotlin.math.abs(percent)) + "%"
    }

/** KMP-safe 10^n for small integer exponents. */
private fun pow10(exponent: Int): Double {
    var result = 1.0
    repeat(exponent) { result *= 10.0 }
    return result
}

// ===========================================================================
// Tablet-only panels (expanded windows, plans/tablet-ui.md Phase 2)
// ===========================================================================

/**
 * The selected market's detail panel (iPad Home, market column): pair
 * title + live rate + Δ chip over its 7-day chart — design `Tablet EUR USD
 * Chart Panel` adapted to whichever market the user picked.
 */
@Composable
private fun SelectedMarketPanel(
    card: PairCardData,
    base: String?,
    chartStyle: LedgerChartStyle,
) {
    val pairTitle = base?.let { "${card.quote}/$it" } ?: card.quote
    BentoCard(
        fill = LedgerColors.Card,
        padding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pairTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = LedgerColors.TextPrimary,
                    )
                    Text(
                        text = shortCurrencyName(card.quote),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                }
                card.deltaPercent?.let { DeltaChip(percent = it) }
            }

            Text(
                text = formatRateForPanel(card.rate),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                ),
                color = LedgerColors.TextPrimary,
            )

            if (card.spark.isNotEmpty()) {
                LedgerChart(
                    points = card.spark,
                    style = chartStyle,
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.home_loading_7d),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                }
            }
        }
    }
}

/**
 * Favorites panel (iPad Home, tools column): every tracked market as a
 * selectable row (rate + Δ), plus the selected market's 7-day high/low —
 * the "history of favorites" view from the tablet review.
 */
@Composable
private fun FavoritesPanel(
    cards: List<PairCardData>,
    base: String?,
    selectedQuote: String?,
    onSelect: (String) -> Unit,
) {
    val selected = cards.firstOrNull { it.quote == selectedQuote }

    BentoCard(
        fill = LedgerColors.Card,
        padding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(Res.string.home_your_markets),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )

            cards.forEach { card ->
                val isSelected = card.quote == selectedQuote
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) LedgerColors.GreenSoft else Color.Transparent,
                        )
                        .clickable { onSelect(card.quote) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = base?.let { "${card.quote}/$it" } ?: card.quote,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) LedgerColors.Green else LedgerColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    card.deltaPercent?.let { delta ->
                        DeltaChip(percent = delta)
                    }
                }
            }

            selected?.let { sel ->
                if (sel.spark.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    HorizontalDivider(color = LedgerColors.BorderSoft, thickness = 1.dp)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.home_day_low),
                                style = MaterialTheme.typography.labelSmall,
                                color = LedgerColors.TextTertiary,
                            )
                            Text(
                                text = formatRateForPanel(sel.spark.minOrNull() ?: sel.rate),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = LedgerColors.TextSecondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(Res.string.home_day_high),
                                style = MaterialTheme.typography.labelSmall,
                                color = LedgerColors.TextTertiary,
                            )
                            Text(
                                text = formatRateForPanel(sel.spark.maxOrNull() ?: sel.rate),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = LedgerColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Compact rate formatting for the tablet panels (KMP-safe). */
private fun formatRateForPanel(rate: Double): String {
    val decimals = if (rate >= 100.0) 2 else if (rate >= 1.0) 4 else 6
    val factor = pow10(decimals)
    val rounded = kotlin.math.round(rate * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < decimals) text += "0"
    return text
}

