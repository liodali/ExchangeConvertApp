package dali.hamza.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.KeyboardArrowDown
import dali.hamza.shared.ui.icons.outlined.SwapHoriz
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.domain.models.ExchangeRate
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.common.MetalPricing
import dali.hamza.shared.ui.components.CurrencyPickerSheet
import dali.hamza.shared.ui.components.LedgerChart
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.components.LedgerLogoMark
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.viewmodel.HistoryRange
import dali.hamza.shared.ui.viewmodel.HistoryViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.common_amount
import echangecurrencyapp.shared.generated.resources.common_convert
import echangecurrencyapp.shared.generated.resources.conv_30d_trend
import echangecurrencyapp.shared.generated.resources.conv_available_rates
import echangecurrencyapp.shared.generated.resources.conv_converted_amount
import echangecurrencyapp.shared.generated.resources.conv_full_converter
import echangecurrencyapp.shared.generated.resources.conv_loading_history
import echangecurrencyapp.shared.generated.resources.conv_live_base
import echangecurrencyapp.shared.generated.resources.conv_price_history
import echangecurrencyapp.shared.generated.resources.conv_quick_desc
import echangecurrencyapp.shared.generated.resources.conv_title
import echangecurrencyapp.shared.generated.resources.conv_title_crypto
import echangecurrencyapp.shared.generated.resources.conv_title_gold
import echangecurrencyapp.shared.generated.resources.conv_title_silver
import echangecurrencyapp.shared.generated.resources.conv_title_metal
import echangecurrencyapp.shared.generated.resources.conv_metal_unit_hint
import echangecurrencyapp.shared.generated.resources.gold_unit_desc
import echangecurrencyapp.shared.generated.resources.home_from_currency
import echangecurrencyapp.shared.generated.resources.home_to_currency
import echangecurrencyapp.shared.generated.resources.quick_amount_placeholder
import echangecurrencyapp.shared.generated.resources.quick_swap_desc
import echangecurrencyapp.shared.generated.resources.quick_title
import org.jetbrains.compose.resources.stringResource
import dali.hamza.shared.ui.viewmodel.SharedViewModel

/**
 * Exchange Rates page (design frame `2XSA3` — Home Page / Rates Display) —
 * pushed converter route.
 *
 * Sections: header, Quick Exchange card (amount + from/to selectors + result
 * + Convert — recording into the Phase 4 ledger via `SharedViewModel.convert`),
 * Price History (30-day chart for the active pair), and the Available Rates
 * grid with day-over-day change chips.
 */
@Composable
fun ConverterCurrencyScreen(
    viewModel: SharedViewModel,
    historyViewModel: HistoryViewModel,
    onBack: (() -> Unit)? = null,
    onOpenFullConverter: () -> Unit = {},
    chartStyle: LedgerChartStyle = LedgerChartStyle.LINE,
    isExpanded: Boolean = false,
) {
    val state by viewModel.state.collectAsState()
    val historyState by historyViewModel.state.collectAsState()
    var pickerFor by remember { mutableStateOf<Boolean?>(null) } // true=from, false=to

    val base = state.fromCurrency?.name
    val quote = state.toCurrency?.name

    // 30-day trend for the active pair
    LaunchedEffect(base, quote) {
        if (base != null && quote != null && base != quote) {
            historyViewModel.load(base, quote, HistoryRange.ONE_MONTH)
        }
    }
    // day-over-day deltas for the rates grid
    LaunchedEffect(base, state.rates) {
        if (base != null && state.rates.isNotEmpty()) {
            historyViewModel.loadGridDeltas(base, state.rates.map { it.name })
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        LedgerTopAppBar(
            title = "DINARLY",
            onBack = onBack,
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            // contextual subject title: converting a metal/crypto isn't
            // "Exchange Rates" — gold gets gold rates, etc.
            val fromCode = state.fromCurrency?.name
            Text(
                modifier = Modifier.padding(top = 24.dp),
                text = when {
                    fromCode == "XAU" -> stringResource(Res.string.conv_title_gold)
                    fromCode == "XAG" -> stringResource(Res.string.conv_title_silver)
                    // platinum & palladium — a metal, but neither gold nor
                    // silver: they get the umbrella title
                    fromCode != null && fromCode in CurrenciesCatalog.metalCodes -> stringResource(Res.string.conv_title_metal)
                    fromCode == "BTC" -> stringResource(Res.string.conv_title_crypto)
                    else -> stringResource(Res.string.conv_title)
                },
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = LedgerColors.TextPrimary,
            )
            Text(
                modifier = Modifier.padding(top = 16.dp),
                text = stringResource(Res.string.conv_live_base, base ?: "—"),
                style = MaterialTheme.typography.bodyLarge,
                color = LedgerColors.TextSecondary,
            )

            FlowRow(
                modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
                maxItemsInEachRow = if (isExpanded) 2 else 1,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // ============ Quick Exchange ===============================
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.quick_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                ),
                                color = LedgerColors.TextPrimary,
                            )
                            Text(
                                modifier = Modifier.padding(top = 8.dp),
                                text = stringResource(Res.string.conv_quick_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = LedgerColors.TextTertiary,
                            )
                        }
                        Text(
                            text = stringResource(Res.string.conv_full_converter),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = LedgerColors.Blue,
                            modifier = Modifier.clickable(onClick = onOpenFullConverter),
                        )
                    }
                    BentoCard(
                        modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                        fill = LedgerColors.SurfaceElevated,
                        cornerRadius = 16.dp,
                    ) {
                        // ---- amount -----------------------------------------------
                        Text(
                            text = stringResource(Res.string.common_amount),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = LedgerColors.TextTertiary,
                        )
                        Spacer(Modifier.height(8.dp))
                        AmountField(
                            value = state.amount,
                            onValueChange = viewModel::onAmountChange,
                            // unit suffix INSIDE the field (metals): shows
                            // what the typed number means and cycles
                            // g → oz → kg on tap
                            unitSuffix = state.fromUnit?.let { unit ->
                                {
                                    // per-metal unit set + tint: platinum/
                                    // palladium cycle oz <-> g (kg dropped —
                                    // industrial metals quote per troy oz)
                                    val units = MetalPricing.unitsFor(base ?: "")
                                    val accent = when (base) {
                                        "XAU" -> LedgerColors.Gold
                                        "XAG" -> LedgerColors.TextSecondary
                                        "XPT" -> LedgerColors.BlueSoft
                                        else -> LedgerColors.TextMuted
                                    }
                                    val unitDescription = stringResource(Res.string.gold_unit_desc)
                                    Text(
                                        text = unit.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = accent,
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = 0.10f))
                                            .clickable {
                                                val entries = units
                                                viewModel.selectFromUnit(
                                                    entries[(units.indexOf(unit) + 1) % entries.size],
                                                )
                                            }
                                            .semantics { contentDescription = unitDescription }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            },
                        )
                        // base-unit explainer under the field: the XAU unit
                        // itself is a troy ounce (suffix picks what the
                        // TYPED number means; this explains the catalog unit)
                        if (base != null && base in CurrenciesCatalog.metalCodes) {
                            Text(
                                modifier = Modifier.padding(top = 6.dp),
                                text = stringResource(Res.string.conv_metal_unit_hint, base),
                                style = MaterialTheme.typography.labelSmall,
                                color = LedgerColors.TextTertiary,
                            )
                        }

                        Row(
                            modifier = Modifier.padding(top = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CurrencySelector(
                                code = base ?: "—",
                                modifier = Modifier.weight(1f),
                                onClick = { pickerFor = true },
                            )
                            // metals convert one way only — a metal From
                            // can never move to the fiat-only To side
                            IconButton(
                                onClick = viewModel::swapCurrencies,
                                enabled = state.fromCurrency?.name !in CurrenciesCatalog.assetCodes,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = stringResource(Res.string.quick_swap_desc),
                                    tint = LedgerColors.Blue,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            CurrencySelector(
                                code = quote ?: "—",
                                modifier = Modifier.weight(1f),
                                onClick = { pickerFor = false },
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // ---- result ----------------------------------------------
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LedgerColors.CardAlt.copy(alpha = 0.35f))
                                .padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.conv_converted_amount),
                                style = MaterialTheme.typography.bodySmall,
                                color = LedgerColors.TextTertiary,
                            )
                            Text(
                                modifier = Modifier.padding(top = 4.dp),
                                text = state.convertedAmount?.let { fixed(it, 2) } ?: "0.00",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = LedgerColors.TextPrimary,
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // ---- convert ---------------------------------------------
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(LedgerColors.Green.copy(alpha = 0.20f))
                                .clickable(enabled = state.convertedAmount != null) { viewModel.convert() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(Res.string.common_convert),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = LedgerColors.Green,
                            )
                        }
                    }
                }

                // ============ Price history ===============================
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.conv_price_history),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                        color = LedgerColors.TextPrimary,
                    )
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = stringResource(Res.string.conv_30d_trend, base ?: "—", quote ?: "—"),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                    BentoCard(
                        modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                        fill = LedgerColors.SurfaceElevated,
                        cornerRadius = 16.dp,
                    ) {
                        if (historyState.series.size >= 2) {
                            LedgerChart(
                                points = historyState.series.map { it.rate },
                                labels = historyState.series.map { it.date },
                                style = chartStyle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(192.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(192.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LedgerColors.Card.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(Res.string.conv_loading_history),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LedgerColors.TextTertiary,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = historyState.series.firstOrNull()?.date ?: "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = LedgerColors.TextSecondary.copy(alpha = 0.50f),
                        )
                        Text(
                            text = historyState.series.lastOrNull()?.date ?: "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = LedgerColors.TextSecondary.copy(alpha = 0.50f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // ============ Available rates ================================
            Text(
                text = stringResource(Res.string.conv_available_rates),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                color = LedgerColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            FlowRow(
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                maxItemsInEachRow = if (isExpanded) 3 else 1,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.rates.forEach { rate ->
                    val name = state.currencies
                        .firstOrNull { it.name == rate.name }
                        ?.fullCountryName
                        ?: ""
                    RateGridCard(
                        modifier = Modifier.weight(1f),
                        rate = rate,
                        currencyName = name,
                        deltaPercent = historyState.gridDeltas[rate.name],
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    pickerFor?.let { pickingFrom ->
        // the sheet mirrors the slot: metal slot lists metals only,
        // currency slot lists currencies only (fiats + cryptos); To stays
        // fiat-only (metals convert one way only)
        val slotCode = (if (pickingFrom) state.fromCurrency else state.toCurrency)?.name
        val slotIsMetal = slotCode != null && slotCode in CurrenciesCatalog.metalCodes
        CurrencyPickerSheet(
            visible = true,
            currencies = state.currencies,
            title = if (pickingFrom) stringResource(Res.string.home_from_currency) else stringResource(Res.string.home_to_currency),
            onDismiss = { pickerFor = null },
            onCurrencySelected = { currency ->
                if (pickingFrom) viewModel.selectFromCurrency(currency)
                else viewModel.selectToCurrency(currency)
                pickerFor = null
            },
            // metals convert one way only: To is always fiat
            fiatOnly = !pickingFrom,
            metalOnly = pickingFrom && slotIsMetal,
            hideMetals = pickingFrom && !slotIsMetal,
        )
    }
}

// ---------------------------------------------------------------------------
// pieces
// ---------------------------------------------------------------------------

/** Amount input — card fill, radius 12, numeric keyboard, no autofocus. */
@Composable
private fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    unitSuffix: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LedgerColors.Card)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = LedgerColors.TextPrimary,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            cursorBrush = SolidColor(LedgerColors.Blue),
            decorationBox = { field ->
                if (value.isEmpty()) {
                    Text(
                        text = "0.00",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                        ),
                        color = LedgerColors.TextTertiary,
                    )
                }
                field()
            },
        )
        unitSuffix?.invoke()
    }
}

/** From/To selector chip — card fill, radius 12, code + chevron. */
@Composable
private fun CurrencySelector(
    code: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LedgerColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.TextPrimary,
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = LedgerColors.TextTertiary,
        )
    }
}

/** One "Available Rates" card — code + name on the left, rate + delta right. */
@Composable
private fun RateGridCard(
    modifier: Modifier = Modifier,
    rate: ExchangeRate,
    currencyName: String,
    deltaPercent: Double?,
) {
    BentoCard(
        modifier = modifier,
        fill = LedgerColors.SurfaceElevated,
        cornerRadius = 16.dp,
        padding = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rate.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    color = LedgerColors.TextPrimary,
                )
                if (currencyName.isNotBlank()) {
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = currencyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = fixed(rate.rate, 2),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                    ),
                    color = LedgerColors.TextPrimary,
                )
                if (deltaPercent != null) {
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = signedPercent(deltaPercent),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (deltaPercent >= 0) LedgerColors.Green else LedgerColors.Error,
                    )
                }
            }
        }
    }
}

private fun fixed(value: Double, precision: Int): String {
    var factor = 1.0
    repeat(precision) { factor *= 10.0 }
    val rounded = kotlin.math.round(value * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < precision) text += "0"
    return text
}

private fun signedPercent(value: Double): String {
    val sign = if (value >= 0) "+" else "-"
    return "$sign${fixed(kotlin.math.abs(value), 2)}%"
}
