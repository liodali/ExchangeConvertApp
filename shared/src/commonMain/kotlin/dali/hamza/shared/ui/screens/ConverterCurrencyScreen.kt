package dali.hamza.shared.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dali.hamza.shared.common.AmountExpression
import dali.hamza.shared.common.MetalPricing
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.ui.components.CurrencyPickerSheet
import dali.hamza.shared.ui.components.LedgerButton
import dali.hamza.shared.ui.components.LedgerChip
import dali.hamza.shared.ui.components.LedgerLogoMark
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.KeyboardArrowDown
import dali.hamza.shared.ui.icons.outlined.SwapHoriz
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.theme.LedgerNumeric
import dali.hamza.shared.ui.viewmodel.SharedViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.acct_title
import echangecurrencyapp.shared.generated.resources.common_convert
import echangecurrencyapp.shared.generated.resources.conv_converted_amount
import echangecurrencyapp.shared.generated.resources.conv_disclaimer
import echangecurrencyapp.shared.generated.resources.conv_full_converter
import echangecurrencyapp.shared.generated.resources.conv_metal_unit_hint
import echangecurrencyapp.shared.generated.resources.conv_subtitle
import echangecurrencyapp.shared.generated.resources.conv_updates_as_you_type
import echangecurrencyapp.shared.generated.resources.fconv_amount_label
import echangecurrencyapp.shared.generated.resources.fconv_rate_line
import echangecurrencyapp.shared.generated.resources.gold_unit_desc
import echangecurrencyapp.shared.generated.resources.home_from_currency
import echangecurrencyapp.shared.generated.resources.home_live
import echangecurrencyapp.shared.generated.resources.home_to_currency
import echangecurrencyapp.shared.generated.resources.nav_convert
import echangecurrencyapp.shared.generated.resources.quick_swap_desc
import org.jetbrains.compose.resources.stringResource

/**
 * Convert — Option C's focused calculator root.
 *
 * Amount entry, the currency pair and the result, nothing else: the rates
 * list lives on Rates and a pair's price history on History. The calculation
 * itself is unchanged — amount parsing, swaps, metal units and rate
 * derivation stay in [SharedViewModel], and the only thing that records a
 * conversion is the explicit Convert action.
 */
@Composable
fun ConverterCurrencyScreen(
    viewModel: SharedViewModel,
    /** `null` on the root (the bar navigates); a back arrow when pushed. */
    onBack: (() -> Unit)? = null,
    onOpenFullConverter: () -> Unit = {},
    username: String = "",
) {
    val state by viewModel.state.collectAsState()
    var pickerFor by remember { mutableStateOf<Boolean?>(null) } // true=from, false=to

    val base = state.fromCurrency?.name
    val quote = state.toCurrency?.name
    val rate = viewModel.currentRate()
    val isMetal = base != null && base in CurrenciesCatalog.metalCodes
    // metals convert one way only — a metal From can never move to the
    // fiat-only To side
    val swapEnabled = state.fromCurrency?.name !in CurrenciesCatalog.assetCodes

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            LedgerTopAppBar(
                title = if (onBack == null) stringResource(Res.string.acct_title) else "DINARLY",
                onBack = onBack,
                leading = if (onBack == null) ({ LedgerLogoMark() }) else null,
                avatarInitials = username.takeIf { it.isNotBlank() && onBack == null },
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.nav_convert),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = stringResource(Res.string.conv_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LedgerColors.TextMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(20.dp))

                // ---- source: the amount + the currency it is typed in ---------
                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    fill = LedgerColors.Card,
                    cornerRadius = 20.dp,
                    padding = PaddingValues(16.dp),
                    stroke = LedgerColors.BorderSoft,
                ) {
                    Text(
                        text = stringResource(Res.string.fconv_amount_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LedgerColors.TextMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    AmountField(
                        value = state.amount,
                        onValueChange = viewModel::onAmountChange,
                        // unit suffix INSIDE the field (metals): shows what the
                        // typed number means and cycles the metal's units on tap
                        unitSuffix = state.fromUnit?.let { unit ->
                            {
                                // per-metal unit set + tint: platinum/palladium
                                // cycle oz <-> g (kg dropped — industrial
                                // metals quote per troy ounce)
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
                                            viewModel.selectFromUnit(
                                                units[(units.indexOf(unit) + 1) % units.size],
                                            )
                                        }
                                        .semantics { contentDescription = unitDescription }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        },
                    )
                    // a typed calculation ("100 + 200") shows its sum, so the
                    // user sees the number the conversion will run on
                    val expressionTotal = AmountExpression.evaluate(state.amount)
                    if (AmountExpression.isExpression(state.amount) && expressionTotal != null) {
                        Text(
                            modifier = Modifier.padding(top = 4.dp),
                            text = "= " + convFixed(expressionTotal, 2),
                            style = MaterialTheme.typography.labelMedium,
                            color = LedgerColors.TextSecondary,
                        )
                    }
                    // base-unit explainer: the XAU unit itself is a troy ounce
                    // (the suffix picks what the TYPED number means)
                    if (isMetal) {
                        Text(
                            modifier = Modifier.padding(top = 6.dp),
                            text = stringResource(Res.string.conv_metal_unit_hint, base ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = LedgerColors.TextMuted,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    CurrencySelector(
                        code = base,
                        name = state.fromCurrency?.fullCountryName,
                        onClick = { pickerFor = true },
                    )
                }

                // ---- swap, between the two cards ------------------------------
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LedgerColors.SurfaceRaised)
                            .border(1.dp, LedgerColors.BorderSoft, CircleShape)
                            .clickable(enabled = swapEnabled, onClick = viewModel::swapCurrencies),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(Res.string.quick_swap_desc),
                            tint = if (swapEnabled) LedgerColors.Green else LedgerColors.TextMuted,
                            modifier = Modifier.rotate(90f),
                        )
                    }
                }

                // ---- result: what the amount becomes --------------------------
                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    fill = LedgerColors.GreenSoft,
                    cornerRadius = 20.dp,
                    padding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.conv_converted_amount),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LedgerColors.Green,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.convertedAmount?.let { convFixed(it, 2) } ?: "0.00",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = LedgerNumeric,
                            fontSize = 32.sp,
                        ),
                        color = LedgerColors.Green,
                    )
                    Spacer(Modifier.height(10.dp))
                    CurrencySelector(
                        code = quote,
                        name = state.toCurrency?.fullCountryName,
                        onClick = { pickerFor = false },
                    )
                }

                Spacer(Modifier.height(16.dp))

                // ---- the applied rate, as the ViewModel derived it -------------
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                Res.string.fconv_rate_line,
                                base ?: "—",
                                rate?.let { convFixed(it, 4) } ?: "—",
                                quote ?: "—",
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = LedgerColors.TextPrimary,
                        )
                        Text(
                            text = stringResource(Res.string.conv_updates_as_you_type),
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerColors.TextMuted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    // honest status: an error when there is one, "live" only
                    // with a derived rate in hand, nothing while loading
                    val error = state.error
                    when {
                        error != null -> Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = LedgerColors.Error,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                        !state.isLoading && rate != null -> LedgerChip(
                            text = stringResource(Res.string.home_live),
                            tint = LedgerColors.Green,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(thickness = 1.dp, color = LedgerColors.BorderSoft)
                Spacer(Modifier.height(16.dp))

                // ---- the one explicit, recording action -----------------------
                LedgerButton(
                    text = stringResource(Res.string.common_convert),
                    onClick = viewModel::convert,
                    enabled = state.convertedAmount != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.conv_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = LedgerColors.TextMuted,
                )
                // the focused full-converter route stays reachable
                Text(
                    text = stringResource(Res.string.conv_full_converter),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.Green,
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .clickable(onClick = onOpenFullConverter),
                )
                Spacer(Modifier.height(ledgerNavClearance()))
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
                fiatOnly = !pickingFrom,
                metalOnly = pickingFrom && slotIsMetal,
                hideMetals = pickingFrom && !slotIsMetal,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// pieces
// ---------------------------------------------------------------------------

/** Amount input — numeric keyboard, no autofocus, optional unit suffix. */
@Composable
private fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    unitSuffix: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LedgerColors.Canvas.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = LedgerNumeric,
                fontSize = 32.sp,
                color = LedgerColors.TextPrimary,
            ),
            // Text, not Decimal: a calculation like "100 + 200" needs the '+' key
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Text),
            cursorBrush = SolidColor(LedgerColors.Green),
            decorationBox = { field ->
                if (value.isEmpty()) {
                    Text(
                        text = "0.00",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LedgerNumeric,
                            fontSize = 32.sp,
                        ),
                        color = LedgerColors.TextMuted,
                    )
                }
                field()
            },
        )
        unitSuffix?.invoke()
    }
}

/** Currency selector: asset badge, code, name, chevron. Opens the picker. */
@Composable
private fun CurrencySelector(
    code: String?,
    name: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).background(LedgerColors.GreenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = code?.take(2)?.uppercase() ?: "—",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.Green,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = code ?: "—",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextPrimary,
            )
            name?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = LedgerColors.TextMuted,
        )
    }
}

/** Fixed fraction digits (KMP-safe, locale-stable like the other screens). */
private fun convFixed(value: Double, precision: Int): String {
    var factor = 1.0
    repeat(precision) { factor *= 10.0 }
    val rounded = kotlin.math.round(value * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < precision) text += "0"
    return text
}
