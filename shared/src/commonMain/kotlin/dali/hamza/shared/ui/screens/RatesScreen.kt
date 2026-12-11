package dali.hamza.shared.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.favourites.FavouritePair
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.ui.components.CurrencyPickerSheet
import dali.hamza.shared.ui.components.EmptyState
import dali.hamza.shared.ui.components.LedgerChip
import dali.hamza.shared.ui.components.LedgerSearchField
import dali.hamza.shared.ui.components.LedgerLogoMark
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.components.ShimmerBox
import dali.hamza.shared.ui.components.ShimmerHost
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.ChevronRight
import dali.hamza.shared.ui.icons.outlined.Star
import dali.hamza.shared.ui.icons.outlined.StarOutline
import dali.hamza.shared.ui.icons.outlined.Sync
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.theme.LedgerNumeric
import dali.hamza.shared.ui.viewmodel.RatesQuote
import dali.hamza.shared.ui.viewmodel.RatesViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.acct_base_currency
import echangecurrencyapp.shared.generated.resources.acct_base_pick
import echangecurrencyapp.shared.generated.resources.acct_title
import echangecurrencyapp.shared.generated.resources.home_refresh_desc
import echangecurrencyapp.shared.generated.resources.metals_retry
import echangecurrencyapp.shared.generated.resources.home_loading_rates
import echangecurrencyapp.shared.generated.resources.metals_section_title
import echangecurrencyapp.shared.generated.resources.rates_crypto_assets
import echangecurrencyapp.shared.generated.resources.rates_crypto_banner_body
import echangecurrencyapp.shared.generated.resources.rates_crypto_banner_title
import echangecurrencyapp.shared.generated.resources.rates_crypto_footnote
import echangecurrencyapp.shared.generated.resources.rates_crypto_per_coin
import echangecurrencyapp.shared.generated.resources.rates_crypto_quote_label
import echangecurrencyapp.shared.generated.resources.rates_crypto_soon
import echangecurrencyapp.shared.generated.resources.metals_stale_note
import echangecurrencyapp.shared.generated.resources.nav_rates
import echangecurrencyapp.shared.generated.resources.rates_clear_search
import echangecurrencyapp.shared.generated.resources.rates_disclaimer
import echangecurrencyapp.shared.generated.resources.rates_error_body
import echangecurrencyapp.shared.generated.resources.rates_error_title
import echangecurrencyapp.shared.generated.resources.rates_favourite_desc
import echangecurrencyapp.shared.generated.resources.rates_filter_favourites
import echangecurrencyapp.shared.generated.resources.rates_intro
import echangecurrencyapp.shared.generated.resources.rates_metals_teaser_desc
import echangecurrencyapp.shared.generated.resources.rates_metals_teaser_title
import echangecurrencyapp.shared.generated.resources.rates_no_favourites_body
import echangecurrencyapp.shared.generated.resources.rates_no_favourites_title
import echangecurrencyapp.shared.generated.resources.rates_no_match_body
import echangecurrencyapp.shared.generated.resources.rates_no_match_title
import echangecurrencyapp.shared.generated.resources.rates_search_hint
import echangecurrencyapp.shared.generated.resources.rates_seg_currencies
import echangecurrencyapp.shared.generated.resources.rates_seg_crypto
import echangecurrencyapp.shared.generated.resources.rates_show_all
import echangecurrencyapp.shared.generated.resources.rates_table_change
import echangecurrencyapp.shared.generated.resources.rates_table_equals
import org.jetbrains.compose.resources.stringResource

/** Unknown quote metadata: a real dash, never a zero. */
private const val UNKNOWN = "—"

/**
 * Rates — Option C's dedicated browsing/comparison root.
 *
 * Shows what 1 unit of an explicit base equals across currencies. Read-only:
 * choosing a base here is local to the screen (it never writes the stored
 * market base or the converter pair), and opening a row only opens that
 * pair's price history — nothing on this screen records a conversion.
 */
@Composable
fun RatesScreen(
    viewModel: RatesViewModel,
    currencies: List<Currency>,
    /** Favourite pairs — the filter pill and the row stars read these. */
    favourites: List<FavouritePair>,
    username: String,
    /** The stored market base — only seeds this screen, never written back. */
    initialBase: String?,
    /**
     * Star toggle: (pair, shouldNowBeFavourite). The screen never writes
     * storage — the shell resolves the pair against the favourites
     * repository (this screen's explicit base, not Home's market base).
     */
    onToggleFavourite: (FavouritePair, Boolean) -> Unit = { _, _ -> },
    onOpenPair: (base: String, quote: String) -> Unit,
    onOpenMetals: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.start(initialBase?.takeIf { it.isNotEmpty() } ?: RatesViewModel.DEFAULT_BASE)
    }
    LaunchedEffect(currencies) { viewModel.setCurrencyNames(currencies) }
    LaunchedEffect(favourites) { viewModel.setFavourites(favourites) }

    var search by remember { mutableStateOf("") }
    var favouritesOnly by remember { mutableStateOf(false) }
    var showBasePicker by remember { mutableStateOf(false) }

    // Currencies segment: fiat only. Metals have their own units (per troy
    // ounce) and live behind the metals teaser; crypto is a PREVIEW segment
    // (plans/option-c-implementation.md truthfulness rule: the backend has
    // no crypto rates, so the designed frame renders WITHOUT mock prices —
    // banner explains the preview, assets list shows names only).
    var segment by remember { mutableStateOf(RatesSegment.CURRENCIES) }
    val inCurrencies = segment == RatesSegment.CURRENCIES
    val query = search.trim()
    val visible = state.quotes
        .filter { it.code !in CurrenciesCatalog.assetCodes }
        .filter { !favouritesOnly || it.isFavourite }
        .filter {
            query.isEmpty() ||
                it.code.contains(query, ignoreCase = true) ||
                it.name.contains(query, ignoreCase = true)
        }
        .sortedWith(compareByDescending<RatesQuote> { it.isFavourite }.thenBy { it.code })

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            LedgerTopAppBar(
                title = stringResource(Res.string.acct_title),
                leading = { LedgerLogoMark() },
                avatarInitials = username,
                trailing = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Outlined.Sync,
                            contentDescription = stringResource(Res.string.home_refresh_desc),
                            tint = LedgerColors.TextSecondary,
                        )
                    }
                },
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.nav_rates),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = stringResource(Res.string.rates_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LedgerColors.TextMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(16.dp))

                BaseSelector(
                    base = state.base,
                    name = currencies.firstOrNull { it.name == state.base }?.fullCountryName,
                    onClick = { showBasePicker = true },
                )
                Spacer(Modifier.height(12.dp))
                // Metals have their own units (per troy ounce) and their own
                // screen. The teaser leads the page so it stays reachable
                // without scrolling past ~170 fiat rows, and it survives the
                // list's loading, error and empty states.
                // Metals teaser + search only serve the currencies list.
                if (inCurrencies) {
                    MetalsTeaser(onClick = onOpenMetals)
                    Spacer(Modifier.height(12.dp))
                    LedgerSearchField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = stringResource(Res.string.rates_search_hint),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentPill(
                        label = stringResource(Res.string.rates_seg_currencies),
                        selected = inCurrencies,
                        onClick = { segment = RatesSegment.CURRENCIES },
                    )
                    SegmentPill(
                        label = stringResource(Res.string.metals_section_title),
                        selected = false,
                        onClick = onOpenMetals,
                    )
                    SegmentPill(
                        label = stringResource(Res.string.rates_seg_crypto),
                        selected = segment == RatesSegment.CRYPTO,
                        onClick = { segment = RatesSegment.CRYPTO },
                    )
                    if (inCurrencies) {
                        Spacer(Modifier.weight(1f))
                        SegmentPill(
                            label = stringResource(Res.string.rates_filter_favourites),
                            selected = favouritesOnly,
                            onClick = { favouritesOnly = !favouritesOnly },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                if (segment == RatesSegment.CRYPTO) {
                    CryptoPreview()
                } else when {
                    state.isLoading && !state.hasQuotes -> ShimmerHost {
                        // skeletons mirror the ROW layout that replaces them
                        // (badge + code/name + rate/change), not Home's pair
                        // cards — same count fills the viewport, nothing reflows
                        val loadingDescription = stringResource(Res.string.home_loading_rates)
                        Column(
                            modifier = Modifier.semantics { contentDescription = loadingDescription },
                        ) {
                            repeat(8) { RateRowSkeleton(modifier = Modifier.padding(bottom = 2.dp)) }
                        }
                    }

                    state.error && !state.hasQuotes -> EmptyState(
                        title = stringResource(Res.string.rates_error_title),
                        message = stringResource(Res.string.rates_error_body),
                        icon = Icons.Outlined.Sync,
                        iconTint = LedgerColors.TextMuted,
                        actionLabel = stringResource(Res.string.metals_retry),
                        onAction = viewModel::refresh,
                    )

                    visible.isEmpty() && query.isNotEmpty() -> EmptyState(
                        title = stringResource(Res.string.rates_no_match_title, query),
                        message = stringResource(Res.string.rates_no_match_body),
                        icon = Icons.Outlined.Star,
                        iconTint = LedgerColors.TextMuted,
                        actionLabel = stringResource(Res.string.rates_clear_search),
                        onAction = { search = "" },
                    )

                    visible.isEmpty() && favouritesOnly -> EmptyState(
                        title = stringResource(Res.string.rates_no_favourites_title),
                        message = stringResource(Res.string.rates_no_favourites_body),
                        icon = Icons.Outlined.Star,
                        iconTint = LedgerColors.TextMuted,
                        actionLabel = stringResource(Res.string.rates_show_all),
                        onAction = { favouritesOnly = false },
                    )

                    else -> {
                        if (state.isStale) StaleNote()
                        TableHeader(base = state.base)
                        visible.forEachIndexed { index, quote ->
                            RateRow(
                                quote = quote,
                                showDivider = index < visible.lastIndex,
                                onClick = { onOpenPair(state.base, quote.code) },
                                onToggleFavourite = {
                                    // the VM resolves the explicit pair from
                                    // ITS base; the shell does the storage write
                                    viewModel.toggleFavourite(quote, onToggleFavourite)
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(Res.string.rates_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = LedgerColors.TextMuted,
                )
                Spacer(Modifier.height(ledgerNavClearance()))
            }
        }

        CurrencyPickerSheet(
            visible = showBasePicker,
            currencies = currencies,
            title = stringResource(Res.string.acct_base_pick),
            onDismiss = { showBasePicker = false },
            onCurrencySelected = { currency ->
                showBasePicker = false
                viewModel.selectBase(currency.name)
            },
            fiatOnly = true,
        )
    }
}

@Composable
private fun BaseSelector(base: String, name: String?, onClick: () -> Unit) {
    BentoCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        fill = LedgerColors.Card,
        cornerRadius = 14.dp,
        padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        stroke = LedgerColors.BorderSoft,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.acct_base_currency),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextMuted,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "1 $base · ${name ?: base}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = LedgerColors.TextMuted,
            )
        }
    }
}

/** Design pill: soft accent fill when selected, raised surface otherwise. */
/** Rates content segments. Crypto is a preview: no backend rates exist. */
private enum class RatesSegment { CURRENCIES, CRYPTO }

/**
 * Crypto assets shown in the preview — names ONLY (no prices, no sparkline:
 * the backend has no crypto rates and plans/option-c-implementation.md
 * forbids mock numbers). UI-local list; never added to the shared catalog,
 * so these codes can't leak into pickers or converters.
 */
private val cryptoPreviewAssets = listOf(
    "BTC" to "Bitcoin",
    "ETH" to "Ethereum",
    "SOL" to "Solana",
    "USDC" to "USD Coin",
)

/**
 * The crypto segment's honest preview (design 01.6, truthfulness-adjusted):
 * the frame's structure — preview banner, quote-currency row, asset list,
 * footnote — without its illustrative prices. Nothing here fetches, stores
 * or promises numbers; the banner says exactly what is (not) connected.
 */
@Composable
private fun CryptoPreview() {
    BentoCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(Res.string.rates_crypto_banner_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.Green,
            )
            Text(
                text = stringResource(Res.string.rates_crypto_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.TextTertiary,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    BentoCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(Res.string.rates_crypto_quote_label),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.rates_crypto_per_coin),
                style = MaterialTheme.typography.labelSmall,
                color = LedgerColors.TextTertiary,
            )
        }
    }
    Spacer(Modifier.height(20.dp))
    Text(
        text = stringResource(Res.string.rates_crypto_assets),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = LedgerColors.TextSecondary,
    )
    Spacer(Modifier.height(6.dp))
    cryptoPreviewAssets.forEach { (code, name) ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp),
        ) {
            AssetBadge(code = code, favourite = false)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LedgerChip(
                text = stringResource(Res.string.rates_crypto_soon),
                tint = LedgerColors.TextTertiary,
                cornerRadius = 8.dp,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(Res.string.rates_crypto_footnote),
        style = MaterialTheme.typography.labelSmall,
        color = LedgerColors.TextMuted,
    )
}

@Composable
private fun SegmentPill(label: String, selected: Boolean, onClick: (() -> Unit)?) {
    val foreground = when {
        selected -> LedgerColors.Green
        onClick == null -> LedgerColors.TextMuted.copy(alpha = 0.6f)
        else -> LedgerColors.TextMuted
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) LedgerColors.GreenSoft else LedgerColors.SurfaceRaised)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = foreground,
            maxLines = 1,
        )
    }
}

@Composable
private fun TableHeader(base: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.rates_table_equals, base),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.TextMuted,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(Res.string.rates_table_change),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.TextMuted,
        )
    }
}

/** Shimmer placeholder mirroring [RateRow]'s geometry — badge, code/name
 * column, right-aligned rate/change bars, trailing star slot — so loading
 * occupies the same rows the quotes will (no reflow when data lands). */
@Composable
private fun RateRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        ShimmerBox(modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            ShimmerBox(modifier = Modifier.size(width = 96.dp, height = 16.dp))
            Spacer(Modifier.height(7.dp))
            ShimmerBox(modifier = Modifier.size(width = 140.dp, height = 12.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            ShimmerBox(modifier = Modifier.size(width = 64.dp, height = 16.dp))
            Spacer(Modifier.height(6.dp))
            ShimmerBox(modifier = Modifier.size(width = 44.dp, height = 10.dp))
        }
        Spacer(Modifier.width(20.dp))
        ShimmerBox(modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun RateRow(
    quote: RatesQuote,
    showDivider: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssetBadge(code = quote.code, favourite = quote.isFavourite)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = quote.code,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = quote.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatQuoteRate(quote.rate),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LedgerNumeric,
                    ),
                    color = LedgerColors.TextPrimary,
                )
                val change = quote.changePercent
                Text(
                    text = if (change == null) UNKNOWN else formatDayChange(change),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = when {
                        change == null -> LedgerColors.TextMuted
                        change < 0 -> LedgerColors.Error
                        else -> LedgerColors.Green
                    },
                )
            }
            // favourite star: toggles THE pair (explicit base + quote) —
            // filled gold when favourited, outline when not
            IconButton(onClick = onToggleFavourite) {
                Icon(
                    imageVector = if (quote.isFavourite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(Res.string.rates_favourite_desc, quote.code),
                    tint = if (quote.isFavourite) LedgerColors.Gold else LedgerColors.TextMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .padding(start = 52.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LedgerColors.BorderSoft),
            )
        }
    }
}

/** Two-letter monogram; favourites get the gold treatment and a star. */
@Composable
private fun AssetBadge(code: String, favourite: Boolean) {
    Box {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (favourite) LedgerColors.Gold.copy(alpha = 0.18f) else LedgerColors.GreenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = code.take(2).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (favourite) LedgerColors.Gold else LedgerColors.Green,
            )
        }
        if (favourite) {
            Icon(
                imageVector = Icons.Outlined.Star,
                contentDescription = stringResource(Res.string.rates_favourite_desc, code),
                tint = LedgerColors.Gold,
                modifier = Modifier
                    .size(14.dp)
                    .align(Alignment.TopEnd)
                    .background(LedgerColors.Canvas, CircleShape),
            )
        }
    }
}

@Composable
private fun StaleNote() {
    Text(
        text = stringResource(Res.string.metals_stale_note),
        style = MaterialTheme.typography.labelSmall,
        color = LedgerColors.Gold,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

/** Entry to the existing metals screen (own units: per troy ounce). */
@Composable
private fun MetalsTeaser(onClick: () -> Unit) {
    BentoCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        fill = LedgerColors.Card,
        cornerRadius = 18.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(LedgerColors.SurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Au",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.Gold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.rates_metals_teaser_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = stringResource(Res.string.rates_metals_teaser_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextMuted,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = LedgerColors.Green,
            )
        }
    }
}

/** Fixed fraction digits (KMP-safe, locale-stable like the other screens). */
private fun ratesFixed(value: Double, precision: Int): String {
    var factor = 1.0
    repeat(precision) { factor *= 10.0 }
    val rounded = kotlin.math.round(value * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < precision) text += "0"
    return text
}

/** 4 decimals under 10, 3 under 100, 2 above — never a misleading 0.00. */
private fun formatQuoteRate(rate: Double): String = ratesFixed(rate, when {
    rate >= 100.0 -> 2
    rate >= 10.0 -> 3
    else -> 4
})

/** Signed day change with a true minus sign (design), never "+0.00" for unknown. */
private fun formatDayChange(percent: Double): String =
    if (percent >= 0) "+${ratesFixed(percent, 2)}%" else "−${ratesFixed(kotlin.math.abs(percent), 2)}%"
