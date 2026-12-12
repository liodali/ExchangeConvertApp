package dali.hamza.shared.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.data.alerts.formatPercent
import dali.hamza.shared.data.alerts.formatRate
import dali.hamza.shared.domain.models.AlertSource
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.RateAlert
import dali.hamza.shared.domain.models.RateAlertMode
import dali.hamza.shared.ui.components.AddRateAlertDialog
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.ui.components.EmptyState
import dali.hamza.shared.ui.components.LedgerButton
import dali.hamza.shared.ui.components.LedgerButtonVariant
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.Add
import dali.hamza.shared.ui.icons.outlined.CloudUpload
import dali.hamza.shared.ui.icons.outlined.DeleteOutline
import dali.hamza.shared.ui.icons.outlined.NotificationsActive
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.theme.LedgerNumeric
import dali.hamza.shared.ui.viewmodel.RateAlertToggled
import dali.hamza.shared.ui.viewmodel.RateAlertsMessage
import dali.hamza.shared.ui.viewmodel.RateAlertsViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.alerts_awaiting
import echangecurrencyapp.shared.generated.resources.alerts_delete_body
import echangecurrencyapp.shared.generated.resources.alerts_delete_confirm
import echangecurrencyapp.shared.generated.resources.alerts_delete_title
import echangecurrencyapp.shared.generated.resources.alerts_desc_periodic
import echangecurrencyapp.shared.generated.resources.alerts_desc_threshold
import echangecurrencyapp.shared.generated.resources.alerts_delivery_local
import echangecurrencyapp.shared.generated.resources.alerts_delivery_push
import echangecurrencyapp.shared.generated.resources.alerts_empty_message
import echangecurrencyapp.shared.generated.resources.alerts_empty_title
import echangecurrencyapp.shared.generated.resources.alerts_every
import echangecurrencyapp.shared.generated.resources.alerts_free_note
import echangecurrencyapp.shared.generated.resources.alerts_header
import echangecurrencyapp.shared.generated.resources.alerts_last_rate
import echangecurrencyapp.shared.generated.resources.alerts_local_deleted
import echangecurrencyapp.shared.generated.resources.alerts_local_hint
import echangecurrencyapp.shared.generated.resources.alerts_local_section
import echangecurrencyapp.shared.generated.resources.alerts_moved_to_push
import echangecurrencyapp.shared.generated.resources.alerts_move_to_push
import echangecurrencyapp.shared.generated.resources.alerts_new
import echangecurrencyapp.shared.generated.resources.alerts_notified_at
import echangecurrencyapp.shared.generated.resources.alerts_pair
import echangecurrencyapp.shared.generated.resources.alerts_paused
import echangecurrencyapp.shared.generated.resources.alerts_perm_body
import echangecurrencyapp.shared.generated.resources.alerts_perm_title
import echangecurrencyapp.shared.generated.resources.alerts_permission_enable
import echangecurrencyapp.shared.generated.resources.alerts_push_fallback
import echangecurrencyapp.shared.generated.resources.alerts_resumed
import echangecurrencyapp.shared.generated.resources.alerts_saved_label
import echangecurrencyapp.shared.generated.resources.alerts_server_deleted
import echangecurrencyapp.shared.generated.resources.alerts_server_section
import echangecurrencyapp.shared.generated.resources.alerts_status_monitoring
import echangecurrencyapp.shared.generated.resources.alerts_status_paused
import echangecurrencyapp.shared.generated.resources.alerts_threshold_value
import echangecurrencyapp.shared.generated.resources.alerts_title
import echangecurrencyapp.shared.generated.resources.common_cancel
import echangecurrencyapp.shared.generated.resources.common_delete
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Rate Alerts (pushed route from Account) — manage the tier-capped
 * alerts: server-push (guest: one 2-hour digest alert, Phase 2) plus any
 * pre-Phase-2 local alerts still running on the on-device engine.
 */
@Composable
fun RateAlertsScreen(
    viewModel: RateAlertsViewModel,
    currencies: List<Currency>,
    defaultBase: String?,
    onBack: () -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    // the swipe-revealed delete only OPENS the confirmation sheet — the rule
    // leaves its engine after the confirm tap (one sheet at a time; the sheet
    // closes immediately and the in-flight spinner stays on the revealed row)
    var pendingDelete by remember { mutableStateOf<RateAlert?>(null) }
    // each engine has its own cap — the dialog owns the per-delivery UX
    val serverAtCap = viewModel.serverAlerts.size >= viewModel.maxServerAlerts
    val localAtCap = viewModel.localAlerts.size >= viewModel.maxLocalAlerts

    // delete confirmations ride a snackbar (server deletes are a network
    // round-trip — the row's button already showed a spinner meanwhile)
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.deleteEvents.collect { source ->
            snackbarHostState.showSnackbar(
                getString(
                    when (source) {
                        AlertSource.SERVER -> Res.string.alerts_server_deleted
                        AlertSource.LOCAL -> Res.string.alerts_local_deleted
                    }
                )
            )
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.toggleEvents.collect { event ->
            snackbarHostState.showSnackbar(
                getString(
                    if (event.enabled) Res.string.alerts_resumed else Res.string.alerts_paused,
                    event.base,
                    event.quote,
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
        LedgerTopAppBar(
            title = stringResource(Res.string.alerts_title),
            onBack = onBack,
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                modifier = Modifier.padding(top = 16.dp),
                text = stringResource(Res.string.alerts_header),
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.TextTertiary,
            )
            Spacer(Modifier.height(16.dp))

            // honest per-engine usage — no unified quota anywhere
            QuotaCard(
                localCount = viewModel.localAlerts.size,
                localMax = viewModel.maxLocalAlerts,
                serverCount = viewModel.serverAlerts.size,
                serverMax = viewModel.maxServerAlerts,
            )
            Spacer(Modifier.height(16.dp))

            if (!viewModel.permissionGranted && viewModel.alerts.isNotEmpty()) {
                PermissionBanner(onEnable = viewModel::requestPermission)
                Spacer(Modifier.height(16.dp))
            }

            viewModel.message?.let { message ->
                val messageText = when (message) {
                    is RateAlertsMessage.PushFallback -> stringResource(Res.string.alerts_push_fallback)
                    is RateAlertsMessage.MovedToPush -> stringResource(
                        Res.string.alerts_moved_to_push,
                        message.base,
                        message.quote,
                    )
                    is RateAlertsMessage.Failure -> message.text
                }
                Text(
                    text = messageText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (viewModel.messageIsPositive) {
                        LedgerColors.Gold
                    } else {
                        LedgerColors.Error
                    },
                )
                Spacer(Modifier.height(16.dp))
            }

            if (viewModel.alerts.isEmpty()) {
                EmptyState(
                    title = stringResource(Res.string.alerts_empty_title),
                    message = stringResource(Res.string.alerts_empty_message),
                    icon = Icons.Outlined.NotificationsActive,
                    iconTint = LedgerColors.Green,
                    actionLabel = stringResource(Res.string.alerts_new),
                    onAction = { showAddDialog = true },
                )
            } else {
                // two engines, two sections — an alert lives in exactly one
                if (viewModel.serverAlerts.isNotEmpty()) {
                    SectionLabel(title = stringResource(Res.string.alerts_server_section))
                    Spacer(Modifier.height(12.dp))
                    BentoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            viewModel.serverAlerts.forEach { alert ->
                                key(alert.id) {
                                    AlertRow(
                                        alert = alert,
                                        onToggle = { viewModel.setEnabled(alert, it) },
                                        onDelete = { pendingDelete = alert },
                                        deleting = viewModel.deletingKey == "${alert.source}:${alert.id}",
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                if (viewModel.localAlerts.isNotEmpty()) {
                    SectionLabel(title = stringResource(Res.string.alerts_local_section))
                    // exactly the "locals but nothing pushed" case: nudge
                    // the upgrade the tier still has room for
                    if (viewModel.serverAlerts.isEmpty() && !serverAtCap) {
                        Text(
                            modifier = Modifier.padding(top = 6.dp),
                            text = stringResource(Res.string.alerts_local_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerColors.TextTertiary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    BentoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            viewModel.localAlerts.forEach { alert ->
                                key(alert.id) {
                                    AlertRow(
                                        alert = alert,
                                        onToggle = { viewModel.setEnabled(alert, it) },
                                        onDelete = { pendingDelete = alert },
                                        deleting = viewModel.deletingKey == "${alert.source}:${alert.id}",
                                        onConvertToPush = if (!serverAtCap) {
                                            { viewModel.convertToPush(alert) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                Text(
                    text = stringResource(Res.string.alerts_free_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextTertiary,
                )

                LedgerButton(
                    text = stringResource(Res.string.alerts_new),
                    onClick = { showAddDialog = true },
                    leadingIcon = Icons.Outlined.Add,
                    enabled = !(serverAtCap && localAtCap),
                    modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.height(ledgerNavClearance()))
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    pendingDelete?.let { alert ->
        DeleteConfirmSheet(
            alert = alert,
            onConfirm = {
                pendingDelete = null
                viewModel.removeAlert(alert)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    if (showAddDialog) {
        AddRateAlertDialog(
            currencies = currencies,
            initialBase = defaultBase,
            tier = viewModel.tier,
            atLocalCap = localAtCap,
            atServerCap = serverAtCap,
            onDismiss = {
                showAddDialog = false
                viewModel.clearMessage()
            },
            onConfirm = { base, quote, mode, intervalMinutes, thresholdPercent, source ->
                showAddDialog = false
                viewModel.addAlert(base, quote, mode, intervalMinutes, thresholdPercent, source)
            },
        )
    }
}

/**
 * Honest usage card under the header caption: one row per engine
 * (On device / Push), each with its own "x / y" count and slim progress
 * bar. Gold marks the engine at its cap — never a unified quota.
 */
@Composable
private fun QuotaCard(
    localCount: Int,
    localMax: Int,
    serverCount: Int,
    serverMax: Int,
) {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        fill = LedgerColors.GreenSoft,
        cornerRadius = 16.dp,
        padding = PaddingValues(16.dp),
    ) {
        Text(
            text = stringResource(Res.string.alerts_saved_label),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.TextMuted,
        )
        Spacer(Modifier.height(12.dp))
        QuotaRow(
            label = stringResource(Res.string.alerts_local_section),
            count = localCount,
            max = localMax,
        )
        Spacer(Modifier.height(10.dp))
        QuotaRow(
            label = stringResource(Res.string.alerts_server_section),
            count = serverCount,
            max = serverMax,
        )
    }
}

/** One engine's honest usage line: label, "x / y" count and a 4dp bar. */
@Composable
private fun QuotaRow(label: String, count: Int, max: Int) {
    val atCap = count >= max
    val accent = if (atCap) LedgerColors.Gold else LedgerColors.Green
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$count / $max",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LedgerNumeric,
                ),
                color = accent,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { count / max.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = accent,
            trackColor = LedgerColors.Canvas,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** Small-caps section label above an alert list (usage moved to the quota card). */
@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = LedgerColors.TextSecondary,
    )
}

/** Delivery-off card: headline + body + the Enable action (Gold-tinted). */
@Composable
private fun PermissionBanner(onEnable: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LedgerColors.Gold.copy(alpha = 0.10f))
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(Res.string.alerts_perm_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LedgerColors.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(Res.string.alerts_perm_body),
            style = MaterialTheme.typography.bodySmall,
            color = LedgerColors.TextTertiary,
        )
        Spacer(Modifier.height(12.dp))
        LedgerButton(
            text = stringResource(Res.string.alerts_permission_enable),
            onClick = onEnable,
            variant = LedgerButtonVariant.TONAL,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Delete confirmation (design 04.4) — the swipe-revealed delete opens this
 * sheet first; the rule is only removed after the explicit confirm tap.
 * Favourites are a separate watchlist and are never touched by alerts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteConfirmSheet(
    alert: RateAlert,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(Res.string.alerts_delete_title, alert.base, alert.quote),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.alerts_delete_body),
                style = MaterialTheme.typography.bodyMedium,
                color = LedgerColors.TextSecondary,
            )
            Spacer(Modifier.height(24.dp))
            LedgerButton(
                text = stringResource(Res.string.alerts_delete_confirm),
                onClick = onConfirm,
                variant = LedgerButtonVariant.DESTRUCTIVE,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            LedgerButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                variant = LedgerButtonVariant.TONAL,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Anchors for the swipe-to-reveal delete action (right → left). */
private enum class AlertRowAnchor { Settled, Revealed }

/** Width of the revealed delete strip (icon-only action). */
private val AlertRevealWidth = 72.dp

/**
 * One alert row. Swiping **right → left** reveals a delete strip that
 * stays open until tapped — the tap opens the confirmation sheet, the
 * delete happens only after that confirm (push rows DELETE on the server
 * via [RateAlertsViewModel.removeAlert]'s source dispatch; the spinner on
 * the revealed button covers the round-trip). On-device rows below the
 * push cap also show a compact "Move to push" action under the content.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlertRow(
    alert: RateAlert,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    /** Non-null (and below the push cap) shows the "move to push" action. */
    onConvertToPush: (() -> Unit)? = null,
    /** True while this row's deletion is in flight — spinner on the button. */
    deleting: Boolean = false,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val revealPx = with(density) { AlertRevealWidth.toPx() }
    // anchors at CONSTRUCTION: the offset lambda below runs during the
    // very first layout pass, before any LaunchedEffect coroutine —
    // requireOffset()/late anchoring would crash that frame (SIGABRT on
    // iOS). Anchors in the constructor + the non-throwing offset property.
    val swipeState = remember(revealPx) {
        AnchoredDraggableState(
            initialValue = AlertRowAnchor.Settled,
            anchors = DraggableAnchors {
                AlertRowAnchor.Settled at 0f
                AlertRowAnchor.Revealed at -revealPx
            },
        )
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        // revealed action — anchored to the right edge; a solid red
        // circular button (no strip tint), tap it to open the confirm sheet
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(AlertRevealWidth),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(LedgerColors.Error.copy(alpha = 0.90f))
                    .clickable(enabled = !deleting) { onDelete() },
                contentAlignment = Alignment.Center,
            ) {
                if (deleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = LedgerColors.Canvas,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(Res.string.common_delete),
                        tint = LedgerColors.Canvas,
                    )
                }
            }
        }

        // foreground card — slides left, revealing the action behind it
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeState.offset.roundToInt(), 0) }
                .anchoredDraggable(swipeState, Orientation.Horizontal)
                .clip(RoundedCornerShape(16.dp))
                .background(LedgerColors.Canvas)
                // tapping the card while revealed collapses the action
                .clickable(
                    interactionSource = null,
                    indication = null,
                ) {
                    if (swipeState.currentValue == AlertRowAnchor.Revealed) {
                        scope.launch { swipeState.animateTo(AlertRowAnchor.Settled) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(Res.string.alerts_pair, alert.base, alert.quote),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = LedgerColors.TextPrimary,
                )
                // human mode description (what the rule does)
                Text(
                    text = when (alert.mode) {
                        RateAlertMode.THRESHOLD -> stringResource(
                            Res.string.alerts_desc_threshold,
                            formatPercent(alert.thresholdPercent),
                        )
                        RateAlertMode.PERIODIC -> stringResource(
                            Res.string.alerts_desc_periodic,
                            alert.intervalMinutes / 60,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LedgerColors.TextSecondary,
                )
                // delivery + mode summary, mint accent
                Text(
                    text = stringResource(
                        if (alert.source == AlertSource.SERVER) {
                            Res.string.alerts_delivery_push
                        } else {
                            Res.string.alerts_delivery_local
                        },
                    ) + " · " + modeChipLabel(alert),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LedgerColors.Green,
                )
                Text(
                    text = stringResource(
                        if (alert.enabled) {
                            Res.string.alerts_status_monitoring
                        } else {
                            Res.string.alerts_status_paused
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextTertiary,
                )
                alert.lastRate?.let { rate ->
                    Text(
                        text = stringResource(Res.string.alerts_last_rate, formatRate(rate)),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextSecondary,
                    )
                } ?: Text(
                    text = stringResource(Res.string.alerts_awaiting),
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerColors.TextTertiary,
                )
                // lastNotifiedAt is seeded with the creation time (so periodic
                // alerts wait a full interval) — only real firings are shown
                if (alert.lastNotifiedAt > alert.createdAt) {
                    Text(
                        text = stringResource(
                            Res.string.alerts_notified_at,
                            DateUtils.formatDateTime(alert.lastNotifiedAt),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LedgerColors.TextTertiary,
                    )
                }
                // upgrade path: move this on-device alert to server push
                if (onConvertToPush != null && alert.source == AlertSource.LOCAL) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LedgerColors.GreenSoft)
                            .clickable { onConvertToPush() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = LedgerColors.Green,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(Res.string.alerts_move_to_push),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = LedgerColors.Green,
                        )
                    }
                }
            }
            Switch(
                checked = alert.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = LedgerColors.Green,
                    checkedTrackColor = LedgerColors.Green.copy(alpha = 0.25f),
                ),
            )
        }
    }
}

@Composable
private fun modeChipLabel(alert: RateAlert): String = when (alert.mode) {
    RateAlertMode.PERIODIC -> stringResource(
        Res.string.alerts_every,
        alert.intervalMinutes / 60,
    )
    RateAlertMode.THRESHOLD -> stringResource(
        Res.string.alerts_threshold_value,
        formatPercent(alert.thresholdPercent),
    )
}
