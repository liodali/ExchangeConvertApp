package dali.hamza.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.alerts_at_cap
import echangecurrencyapp.shared.generated.resources.alerts_delivery
import echangecurrencyapp.shared.generated.resources.alerts_delivery_local
import echangecurrencyapp.shared.generated.resources.alerts_delivery_note
import echangecurrencyapp.shared.generated.resources.alerts_delivery_push
import echangecurrencyapp.shared.generated.resources.alerts_guest_note
import echangecurrencyapp.shared.generated.resources.alerts_mode_hourly
import echangecurrencyapp.shared.generated.resources.alerts_mode_on_move
import echangecurrencyapp.shared.generated.resources.alerts_mode_section
import echangecurrencyapp.shared.generated.resources.alerts_mode_two_hours
import echangecurrencyapp.shared.generated.resources.alerts_new
import echangecurrencyapp.shared.generated.resources.alerts_no_guarantee_body
import echangecurrencyapp.shared.generated.resources.alerts_no_guarantee_title
import echangecurrencyapp.shared.generated.resources.alerts_pair_section
import echangecurrencyapp.shared.generated.resources.alerts_pick_base
import echangecurrencyapp.shared.generated.resources.alerts_pick_quote
import echangecurrencyapp.shared.generated.resources.alerts_rule_section
import echangecurrencyapp.shared.generated.resources.alerts_save
import echangecurrencyapp.shared.generated.resources.alerts_threshold
import echangecurrencyapp.shared.generated.resources.alerts_threshold_hint
import echangecurrencyapp.shared.generated.resources.alerts_threshold_note
import echangecurrencyapp.shared.generated.resources.common_from
import echangecurrencyapp.shared.generated.resources.common_to
import dali.hamza.shared.domain.models.AlertSource
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.DataTier
import dali.hamza.shared.domain.models.RateAlert
import dali.hamza.shared.domain.models.RateAlertMode
import dali.hamza.shared.ui.theme.LedgerColors
import org.jetbrains.compose.resources.stringResource

/** Add-dialog preset (UI-only) mapped onto [RateAlertMode] + params. */
private enum class AlertPreset {
    HOURLY,
    TWO_HOURS,
    ON_MOVE,
}

/** Localized preset label (enum constructors cannot be composable). */
@Composable
private fun AlertPreset.label(): String = when (this) {
    AlertPreset.HOURLY -> stringResource(Res.string.alerts_mode_hourly)
    AlertPreset.TWO_HOURS -> stringResource(Res.string.alerts_mode_two_hours)
    AlertPreset.ON_MOVE -> stringResource(Res.string.alerts_mode_on_move)
}

/**
 * Cadence presets per delivery engine:
 * - **On device** — as it always was: hourly / 2-hourly / on-move, run by
 *   the local engine for every tier.
 * - **Server push** — tier-gated ([RateAlert.serverIntervalsForTier]):
 *   guests get the 2-hour digest only (their push budget is 1 per 2h);
 *   login will offer 1h + 2h; paid cadence is defined with the tier work.
 */
private fun presetsFor(source: AlertSource, tier: DataTier): List<AlertPreset> = when (source) {
    AlertSource.LOCAL -> listOf(AlertPreset.HOURLY, AlertPreset.TWO_HOURS, AlertPreset.ON_MOVE)
    AlertSource.SERVER -> RateAlert.serverIntervalsForTier(tier).map { interval ->
        if (interval == RateAlert.INTERVAL_HOURLY) AlertPreset.HOURLY else AlertPreset.TWO_HOURS
    }
}

/**
 * "Add a rate alert" form — shared by the Rate Alerts screen and the Home
 * market-overview cards (bell action on a tracked market).
 *
 * Hosted in a [ModalBottomSheet] (not a [androidx.compose.ui.window.Dialog]):
 * the sheet is the app's established cross-platform modal — Compose
 * Multiplatform's Dialog mislays its content on iOS (full-height window,
 * scattered layout), while sheets render correctly on both platforms
 * (see CurrencyPickerSheet).
 *
 * The pair is pre-filled from [initialBase]/[initialQuote] but stays
 * editable through the currency pickers. Delivery is a toggle — **On
 * device** (local engine, all modes) or **Push** (server-evaluated, 2h
 * digest for guests); each list has its own cap and disables creation
 * when reached. Dismiss is the sheet's swipe/scrim (no extra Cancel).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRateAlertDialog(
    currencies: List<Currency>,
    initialBase: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        base: String,
        quote: String,
        mode: RateAlertMode,
        intervalMinutes: Long,
        thresholdPercent: Double,
        source: AlertSource,
    ) -> Unit,
    modifier: Modifier = Modifier,
    initialQuote: String? = null,
    tier: DataTier = DataTier.GUEST,
    atLocalCap: Boolean = false,
    atServerCap: Boolean = false,
    /** Pre-selects the delivery toggle (Home bell defaults to Push). */
    initialSource: AlertSource = AlertSource.LOCAL,
) {
    var base by remember { mutableStateOf(initialBase ?: "USD") }
    var quote by remember {
        mutableStateOf(
            initialQuote?.takeIf { it != (initialBase ?: "USD") }
                ?: currencies.firstOrNull { it.name != (initialBase ?: "USD") }?.name
                ?: "EUR"
        )
    }
    // local delivery stays the default — push is the opt-in upgrade
    var source by remember { mutableStateOf(initialSource) }
    val presets = presetsFor(source, tier)
    var preset by remember(source) { mutableStateOf(presets.first()) }
    val thresholdHint = stringResource(Res.string.alerts_threshold_hint)
    var thresholdText by remember(thresholdHint) { mutableStateOf(thresholdHint) }
    var picking by remember { mutableStateOf(0) } // 1 = base, 2 = quote

    val atCap = if (source == AlertSource.SERVER) atServerCap else atLocalCap
    val threshold = thresholdText.toDoubleOrNull()
    val valid = !atCap && base != quote &&
        (preset != AlertPreset.ON_MOVE || (threshold != null && threshold > 0.0 && threshold <= 50.0))

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .then(if (dali.hamza.shared.platform.isIos()) Modifier else Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )),
        ) {
            Text(
                text = stringResource(Res.string.alerts_new),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )

            // MARKET PAIR — small-caps label over the two picker rows
            BentoCard(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .fillMaxWidth(),
                fill = LedgerColors.Card,
                cornerRadius = 16.dp,
                padding = PaddingValues(12.dp),
            ) {
                Text(
                    text = stringResource(Res.string.alerts_pair_section),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextMuted,
                )
                Spacer(Modifier.height(8.dp))
                LedgerListRow(
                    label = stringResource(Res.string.common_from),
                    value = base,
                    onClick = { picking = 1 },
                )
                Spacer(Modifier.height(8.dp))
                LedgerListRow(
                    label = stringResource(Res.string.common_to),
                    value = quote,
                    onClick = { picking = 2 },
                )
            }

            Text(
                modifier = Modifier.padding(top = 20.dp),
                text = stringResource(Res.string.alerts_rule_section),
                style = MaterialTheme.typography.labelMedium,
                color = LedgerColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            SegmentedRow(
                options = presets.map { it.label() to it },
                selected = preset,
                onSelect = { preset = it },
            )
            if (preset == AlertPreset.ON_MOVE) {
                LedgerInput(
                    modifier = Modifier.padding(top = 16.dp),
                    value = thresholdText,
                    onValueChange = { input ->
                        thresholdText = input.filter { it.isDigit() || it == '.' }
                    },
                    label = stringResource(Res.string.alerts_threshold),
                    trailing = {
                        Text(
                            text = stringResource(Res.string.alerts_threshold_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerColors.TextTertiary,
                        )
                    },
                )
            }

            Text(
                modifier = Modifier.padding(top = 20.dp),
                text = stringResource(Res.string.alerts_delivery),
                style = MaterialTheme.typography.labelMedium,
                color = LedgerColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            SegmentedRow(
                options = listOf(
                    stringResource(Res.string.alerts_delivery_local) to AlertSource.LOCAL,
                    stringResource(Res.string.alerts_delivery_push) to AlertSource.SERVER,
                ),
                selected = source,
                onSelect = { source = it },
            )
            // honest delivery footnote — both engines, always
            Text(
                modifier = Modifier.padding(top = 12.dp),
                text = stringResource(Res.string.alerts_delivery_note),
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.TextTertiary,
            )
            if (source == AlertSource.SERVER && tier == DataTier.GUEST) {
                Text(
                    modifier = Modifier.padding(top = 8.dp),
                    text = stringResource(Res.string.alerts_guest_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextTertiary,
                )
            }
            if (atCap) {
                Text(
                    modifier = Modifier.padding(top = 16.dp),
                    text = stringResource(Res.string.alerts_at_cap),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.Gold,
                )
            }

            // no-guarantee card — the honest limits of both engines
            BentoCard(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .fillMaxWidth(),
                fill = LedgerColors.GreenSoft,
                cornerRadius = 16.dp,
                padding = PaddingValues(16.dp),
            ) {
                Text(
                    text = stringResource(Res.string.alerts_no_guarantee_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.alerts_no_guarantee_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextTertiary,
                )
            }

            LedgerButton(
                text = stringResource(Res.string.alerts_save),
                onClick = {
                    onConfirm(
                        base,
                        quote,
                        if (preset == AlertPreset.ON_MOVE) RateAlertMode.THRESHOLD else RateAlertMode.PERIODIC,
                        if (preset == AlertPreset.TWO_HOURS) RateAlert.INTERVAL_TWO_HOURS else RateAlert.INTERVAL_HOURLY,
                        threshold ?: RateAlert.DEFAULT_THRESHOLD_PERCENT,
                        source,
                    )
                },
                enabled = valid,
                modifier = Modifier
                    .padding(top = 24.dp)
                    .fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (picking != 0) {
        val excluded = if (picking == 1) quote else base
        CurrencyPickerSheet(
            visible = true,
            currencies = currencies.filter { it.name != excluded },
            title = if (picking == 1) {
                stringResource(Res.string.alerts_pick_base)
            } else {
                stringResource(Res.string.alerts_pick_quote)
            },
            onDismiss = { picking = 0 },
            onCurrencySelected = { currency ->
                if (picking == 1) base = currency.name else quote = currency.name
                picking = 0
            },
        )
    }
}
