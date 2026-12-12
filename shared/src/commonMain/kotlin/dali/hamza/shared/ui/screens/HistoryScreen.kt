package dali.hamza.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.CurrencyExchange
import dali.hamza.shared.ui.icons.outlined.QueryStats
import dali.hamza.shared.ui.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.domain.models.Transaction
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.ui.components.LedgerChart
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.components.LedgerChip
import dali.hamza.shared.ui.components.LedgerLogoMark
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.viewmodel.AssetBalance
import dali.hamza.shared.ui.viewmodel.HistoryRange
import dali.hamza.shared.ui.viewmodel.HistoryViewModel
import dali.hamza.shared.ui.viewmodel.SharedViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.acct_title
import echangecurrencyapp.shared.generated.resources.nav_history
import echangecurrencyapp.shared.generated.resources.hist_achieved_on
import echangecurrencyapp.shared.generated.resources.hist_best
import echangecurrencyapp.shared.generated.resources.hist_comparison
import echangecurrencyapp.shared.generated.resources.hist_current
import echangecurrencyapp.shared.generated.resources.hist_for_pair
import echangecurrencyapp.shared.generated.resources.hist_from_history
import echangecurrencyapp.shared.generated.resources.hist_from_peak
import echangecurrencyapp.shared.generated.resources.hist_high
import echangecurrencyapp.shared.generated.resources.hist_live_rate
import echangecurrencyapp.shared.generated.resources.hist_no_records
import echangecurrencyapp.shared.generated.resources.hist_appear
import echangecurrencyapp.shared.generated.resources.hist_pair_header
import echangecurrencyapp.shared.generated.resources.hist_premium
import echangecurrencyapp.shared.generated.resources.hist_range_all
import echangecurrencyapp.shared.generated.resources.hist_start_building
import echangecurrencyapp.shared.generated.resources.hist_top_percent
import echangecurrencyapp.shared.generated.resources.hist_view_all
import echangecurrencyapp.shared.generated.resources.hist_zero_fees
import org.jetbrains.compose.resources.stringResource

/**
 * Asset Performance & Records (design frame `72Xe2`) — History tab.
 *
 * Balance wallets (computed from the recorded ledger), premium benefit card,
 * the historical graph with range chips, the all-time-best comparison, and
 * the transaction list for the active pair.
 *
 * Collects the pair from [sharedViewModel] itself (same pattern as Home) —
 * destination-content params fed from the NavHost don't reliably propagate
 * state changes in the JetBrains navigation fork.
 */
@Composable
fun HistoryScreen(
    sharedViewModel: SharedViewModel,
    historyViewModel: HistoryViewModel,
    chartStyle: LedgerChartStyle = LedgerChartStyle.LINE,
    /**
     * Widget deep-link pair — shown INSTEAD of the shared app pair without
     * mutating it (tapping a widget must not change the Home markets).
     * Cleared when the user opens the History tab directly.
     */
    pairOverride: Pair<String, String>? = null,
    isExpanded: Boolean = false,
    /**
     * Option C: History is a pushed route, so it carries a back arrow. `null`
     * keeps the brand header this screen had as a legacy top-level tab.
     */
    onBack: (() -> Unit)? = null,
) {
    val state by historyViewModel.state.collectAsState()
    val sharedState by sharedViewModel.state.collectAsState()
    val base = pairOverride?.first ?: sharedState.fromCurrency?.name
    val quote = pairOverride?.second ?: sharedState.toCurrency?.name
    val username = sharedState.username

    LaunchedEffect(base, quote) {
        historyViewModel.load(base, quote)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        LedgerTopAppBar(
            title = if (onBack == null) stringResource(Res.string.acct_title) else stringResource(Res.string.nav_history),
            onBack = onBack,
            leading = if (onBack == null) ({ LedgerLogoMark() }) else null,
            avatarInitials = if (onBack == null) username else null,
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(24.dp))

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.Error,
                )
                Spacer(Modifier.height(12.dp))
            }

            // ============ Premium benefit =================================
            BentoCard(fill = LedgerColors.Canvas, cornerRadius = 24.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = null,
                        tint = LedgerColors.Gold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(Res.string.hist_premium),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = LedgerColors.Gold,
                    )
                }
                Text(
                    modifier = Modifier.padding(top = 14.dp),
                    text = stringResource(Res.string.hist_zero_fees),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LedgerColors.TextSecondary,
                )
            }

            FlowRow(
                modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
                maxItemsInEachRow = if (isExpanded) 2 else 1,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // ============ Historical graph ================================
                BentoCard(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.hist_pair_header, state.base ?: "—", state.quote ?: "—"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LedgerColors.TextSecondary,
                        )
                        state.changePercent?.let { percent ->
                            LedgerChip(
                                text = signed(percent, 2, "%"),
                                tint = if (percent >= 0) LedgerColors.Green else LedgerColors.Error,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = state.currentRate?.let { formatRate(it) } ?: "—",
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = LedgerColors.TextPrimary,
                        )
                        state.delta?.let { delta ->
                            Text(
                                text = signed(delta, 6, ""),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (delta >= 0) LedgerColors.Green else LedgerColors.Error,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = stringResource(Res.string.hist_live_rate) + (state.lastUpdatedLabel?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LedgerColors.TextSecondary,
                    )
                    Spacer(Modifier.height(16.dp))

                    // ---- range chips -----------------------------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LedgerColors.Canvas)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HistoryRange.entries.forEach { range ->
                            val selected = state.range == range
                            Text(
                                text = if (range == HistoryRange.ALL) {
                                    stringResource(Res.string.hist_range_all)
                                } else {
                                    range.label
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                // accent pairing on both modes (white text was
                                // unreadable on the light chip)
                                color = if (selected) LedgerColors.Green else LedgerColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) LedgerColors.GreenSoft else Color.Transparent)
                                    .clickable { historyViewModel.selectRange(range) }
                                    .padding(vertical = 8.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    LedgerChart(
                        points = state.series.map { it.rate },
                        labels = state.series.map { it.date },
                        style = chartStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    )
                    Row(
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        state.series.firstOrNull()?.let {
                            MonoDate(it.date)
                        }
                        state.series.getOrNull(state.series.size / 2)?.let {
                            MonoDate(it.date)
                        }
                        state.series.lastOrNull()?.let {
                            MonoDate(it.date)
                        }
                    }
                }

                // ============ All-time best rate ==============================
                BentoCard(
                    modifier = Modifier.weight(1f),
                    fill = LedgerColors.SurfaceRaised,
                    cornerRadius = 32.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = null,
                            tint = LedgerColors.Gold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(Res.string.hist_best),
                            style = MaterialTheme.typography.labelMedium,
                            color = LedgerColors.TextSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier.padding(top = 16.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = state.bestRate?.let { formatRate(it) } ?: "—",
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = LedgerColors.TextPrimary,
                        )
                        Text(
                            text = "${state.base ?: ""}/${state.quote ?: ""}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = LedgerColors.Gold,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = state.bestTimestamp?.let {
                            stringResource(Res.string.hist_achieved_on, DateUtils.formatDateTime(it))
                        } ?: stringResource(Res.string.hist_from_history),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LedgerColors.TextSecondary,
                    )

                    Spacer(Modifier.height(24.dp))

                    // ---- comparison ------------------------------------------
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(LedgerColors.SurfaceElevated)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.hist_comparison),
                            style = MaterialTheme.typography.labelSmall,
                            color = LedgerColors.TextSecondary,
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(Res.string.hist_current),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LedgerColors.TextSecondary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = state.currentRate?.let { formatRate(it) } ?: "—",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                color = LedgerColors.TextPrimary,
                            )
                        }
                        val current = state.currentRate
                        val best = state.bestRate
                        val fraction = if (current != null && best != null && best > 0.0) {
                            (current / best).coerceIn(0.0, 1.0).toFloat()
                        } else {
                            0f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(9999.dp))
                                .background(LedgerColors.CardHigh),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(9999.dp))
                                    .background(LedgerColors.Green),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            val fromPeak = if (current != null && best != null && best > 0.0) {
                                stringResource(
                                    Res.string.hist_from_peak,
                                    signed((current - best) / best * 100.0, 2, "%"),
                                )
                            } else {
                                "—"
                            }
                            Text(
                                text = fromPeak,
                                style = MaterialTheme.typography.labelSmall,
                                color = LedgerColors.TextSecondary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = stringResource(Res.string.hist_high),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = LedgerColors.Green,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // ---- insight ---------------------------------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LedgerColors.Green.copy(alpha = 0.06f))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QueryStats,
                            contentDescription = null,
                            tint = LedgerColors.Green,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.topPercentile?.let { top ->
                                stringResource(Res.string.hist_top_percent, top)
                            } ?: stringResource(Res.string.hist_start_building),
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerColors.TextSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // ============ History for this pair ===========================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.hist_for_pair),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    ),
                    color = LedgerColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(Res.string.hist_view_all),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.Blue,
                )
            }
            Spacer(Modifier.height(16.dp))
            BentoCard(fill = LedgerColors.SurfaceElevated, cornerRadius = 24.dp, padding = PaddingValues(0.dp)) {
                if (state.transactions.isEmpty()) {
                    EmptyLedger()
                } else {
                    state.transactions.take(10).forEachIndexed { index, tx ->
                        TransactionRow(tx)
                        if (index != minOf(9, state.transactions.size - 1)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(1.dp)
                                    .background(LedgerColors.Steel.copy(alpha = 0.30f)),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.height(ledgerNavClearance()))    // liquid-glass nav clearance
        }
    }
}

// ---------------------------------------------------------------------------
// sections
// ---------------------------------------------------------------------------

@Composable
private fun TransactionRow(tx: Transaction) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(LedgerColors.Green.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.CurrencyExchange,
                contentDescription = null,
                tint = LedgerColors.Green,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${tx.base} → ${tx.quote}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextPrimary,
            )
            Text(
                text = DateUtils.formatDateTime(tx.timestamp),
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.TextSecondary,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "-${formatAmount(tx.amountBase)} ${tx.base}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextPrimary,
            )
            Text(
                text = "+${formatAmount(tx.amountQuote)} ${tx.quote}",
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.Green,
            )
        }
    }
}

@Composable
private fun EmptyLedger() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.hist_no_records),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.TextPrimary,
        )
        Text(
            text = stringResource(Res.string.hist_appear),
            style = MaterialTheme.typography.bodySmall,
            color = LedgerColors.TextSecondary,
        )
    }
}

@Composable
private fun MonoDate(date: String) {
    Text(
        text = date,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
        color = LedgerColors.TextSecondary.copy(alpha = 0.50f),
    )
}

// ---------------------------------------------------------------------------
// formatting helpers
// ---------------------------------------------------------------------------

private fun fixed(value: Double, precision: Int): String {
    val factor = pow10(precision)
    val rounded = kotlin.math.round(value * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < precision) text += "0"
    return text
}

private fun signed(value: Double, precision: Int, suffix: String): String {
    val sign = if (value >= 0) "+" else "-"
    return "$sign${fixed(kotlin.math.abs(value), precision)}$suffix"
}

private fun pow10(exponent: Int): Double {
    var result = 1.0
    repeat(exponent) { result *= 10.0 }
    return result
}

/** Rate display: 4 decimals ≥ 1, 6 below (small cross rates / crypto pairs). */
internal fun formatRate(value: Double): String =
    fixed(kotlin.math.abs(value), if (kotlin.math.abs(value) >= 1.0) 4 else 6)

internal fun formatAmount(value: Double): String = formatLedgerNumber(value)

/** Fixed-decimal rate display (design pair cards: "1.0842" — 4 digits). */
internal fun formatRateDigits(value: Double, precision: Int): String {
    var factor = 1.0
    repeat(precision) { factor *= 10.0 }
    val rounded = kotlin.math.round(value * factor) / factor
    var text = rounded.toString()
    if (!text.contains('.')) text += ".0"
    while (text.substringAfter('.').length < precision) text += "0"
    return text
}
