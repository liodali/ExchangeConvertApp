package dali.hamza.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.DeleteOutline
import dali.hamza.shared.ui.icons.outlined.Fingerprint
import dali.hamza.shared.ui.icons.outlined.History
import dali.hamza.shared.ui.icons.outlined.Language
import dali.hamza.shared.ui.icons.outlined.ManageAccounts
import dali.hamza.shared.ui.icons.outlined.Notifications
import dali.hamza.shared.ui.icons.outlined.NotificationsActive
import dali.hamza.shared.ui.icons.outlined.Password
import dali.hamza.shared.ui.icons.outlined.Widgets
import dali.hamza.shared.ui.icons.outlined.PersonOutline
import dali.hamza.shared.ui.icons.outlined.PhotoCamera
import dali.hamza.shared.ui.icons.outlined.Star
import dali.hamza.shared.ui.icons.outlined.SupportAgent
import dali.hamza.shared.ui.icons.automirrored.outlined.Logout
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.key
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import dali.hamza.shared.ui.components.BentoCard
import dali.hamza.shared.ui.components.CurrencyPickerSheet
import dali.hamza.shared.ui.components.LedgerButton
import dali.hamza.shared.ui.components.LedgerButtonVariant
import dali.hamza.shared.ui.components.ReorderableColumn
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.components.LedgerChip
import dali.hamza.shared.ui.components.LedgerInfoField
import dali.hamza.shared.ui.components.LedgerInput
import dali.hamza.shared.ui.components.LedgerListRow
import dali.hamza.shared.ui.components.LedgerTopAppBar
import dali.hamza.shared.ui.components.SectionHeader
import dali.hamza.shared.ui.theme.LedgerColorPalette
import dali.hamza.shared.ui.theme.LedgerPalette
import dali.hamza.shared.ui.theme.resolvePalette
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.theme.LedgerThemeMode
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.DataTier
import dali.hamza.shared.ui.viewmodel.AccountViewModel
import dali.hamza.shared.platform.applyLanguageOverride
import dali.hamza.shared.ui.components.LanguagePickerSheet
import dali.hamza.shared.ui.components.endonymFor
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.acct_add_market
import echangecurrencyapp.shared.generated.resources.acct_appearance_desc
import echangecurrencyapp.shared.generated.resources.acct_appearance_section
import echangecurrencyapp.shared.generated.resources.acct_alerts_desc
import echangecurrencyapp.shared.generated.resources.acct_device_section
import echangecurrencyapp.shared.generated.resources.acct_history_desc
import echangecurrencyapp.shared.generated.resources.acct_mode_label
import echangecurrencyapp.shared.generated.resources.acct_privacy_section
import echangecurrencyapp.shared.generated.resources.nav_history
import echangecurrencyapp.shared.generated.resources.acct_appearance_title
import echangecurrencyapp.shared.generated.resources.acct_badge_guest
import echangecurrencyapp.shared.generated.resources.acct_badge_private
import echangecurrencyapp.shared.generated.resources.acct_badge_verified
import echangecurrencyapp.shared.generated.resources.acct_base_label
import echangecurrencyapp.shared.generated.resources.acct_base_pick
import echangecurrencyapp.shared.generated.resources.acct_biometric
import echangecurrencyapp.shared.generated.resources.acct_change_password
import echangecurrencyapp.shared.generated.resources.acct_chart_bar
import echangecurrencyapp.shared.generated.resources.acct_chart_desc
import echangecurrencyapp.shared.generated.resources.acct_chart_line
import echangecurrencyapp.shared.generated.resources.acct_chart_title
import echangecurrencyapp.shared.generated.resources.acct_clear_confirm
import echangecurrencyapp.shared.generated.resources.acct_clear_ledger
import echangecurrencyapp.shared.generated.resources.acct_clear_message
import echangecurrencyapp.shared.generated.resources.acct_clear_title
import echangecurrencyapp.shared.generated.resources.acct_clearance
import echangecurrencyapp.shared.generated.resources.acct_clearance_score
import echangecurrencyapp.shared.generated.resources.acct_coming_soon
import echangecurrencyapp.shared.generated.resources.acct_data_plan
import echangecurrencyapp.shared.generated.resources.acct_data_plan_guest
import echangecurrencyapp.shared.generated.resources.acct_data_plan_note
import echangecurrencyapp.shared.generated.resources.acct_data_plan_sovereign
import echangecurrencyapp.shared.generated.resources.acct_delete_account
import echangecurrencyapp.shared.generated.resources.acct_disabled
import echangecurrencyapp.shared.generated.resources.acct_edit_profile
import echangecurrencyapp.shared.generated.resources.acct_edit_profile_hint
import echangecurrencyapp.shared.generated.resources.acct_enabled
import echangecurrencyapp.shared.generated.resources.acct_footer
import echangecurrencyapp.shared.generated.resources.acct_language
import echangecurrencyapp.shared.generated.resources.acct_language_value
import echangecurrencyapp.shared.generated.resources.acct_local_data_section
import echangecurrencyapp.shared.generated.resources.acct_log_out
import echangecurrencyapp.shared.generated.resources.acct_login
import echangecurrencyapp.shared.generated.resources.acct_market_pick
import echangecurrencyapp.shared.generated.resources.acct_market_section
import echangecurrencyapp.shared.generated.resources.acct_market_slot
import echangecurrencyapp.shared.generated.resources.acct_mode_dark
import echangecurrencyapp.shared.generated.resources.acct_mode_light
import echangecurrencyapp.shared.generated.resources.acct_mode_system
import echangecurrencyapp.shared.generated.resources.acct_palette_section
import echangecurrencyapp.shared.generated.resources.acct_personal_info
import echangecurrencyapp.shared.generated.resources.acct_phone_label
import echangecurrencyapp.shared.generated.resources.acct_preferences
import echangecurrencyapp.shared.generated.resources.acct_push
import echangecurrencyapp.shared.generated.resources.acct_remove_market_desc
import echangecurrencyapp.shared.generated.resources.acct_residence_label
import echangecurrencyapp.shared.generated.resources.acct_residence_value
import echangecurrencyapp.shared.generated.resources.acct_security_desc
import echangecurrencyapp.shared.generated.resources.acct_security_health
import echangecurrencyapp.shared.generated.resources.acct_security_section
import echangecurrencyapp.shared.generated.resources.acct_support_cta
import echangecurrencyapp.shared.generated.resources.acct_support_desc
import echangecurrencyapp.shared.generated.resources.acct_support_section
import echangecurrencyapp.shared.generated.resources.acct_support_title
import echangecurrencyapp.shared.generated.resources.acct_sync_days
import echangecurrencyapp.shared.generated.resources.acct_sync_hours
import echangecurrencyapp.shared.generated.resources.acct_sync_just_now
import echangecurrencyapp.shared.generated.resources.acct_sync_minutes
import echangecurrencyapp.shared.generated.resources.acct_sync_never
import echangecurrencyapp.shared.generated.resources.acct_title
import echangecurrencyapp.shared.generated.resources.acct_vault_section
import echangecurrencyapp.shared.generated.resources.alerts_title
import echangecurrencyapp.shared.generated.resources.common_cancel
import echangecurrencyapp.shared.generated.resources.common_save
import echangecurrencyapp.shared.generated.resources.wg_title
import org.jetbrains.compose.resources.stringResource

/**
 * Profile & Settings (design frame `qDCZE`) — Account tab.
 *
 * Sections follow the pen file: profile hero (avatar + tier badges + edit),
 * personal information, security health (clearance ring), security &
 * authentication, preferences (persisted notifications toggle), vault
 * management, a compact-layout support entry point and the node/version
 * footer. Wide layouts place the settings cards in a two-column grid.
 */
@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    onOpenSupport: () -> Unit,
    showSupportEntry: Boolean = true,
    currencies: List<Currency> = emptyList(),
    baseCurrency: String? = null,
    onMarketPreferencesChanged: (List<String>) -> Unit = {},
    onBaseCurrencyChanged: (String) -> Unit = {},
    onUsernameChanged: (String) -> Unit = {},
    onThemeModeChanged: (LedgerThemeMode) -> Unit = {},
    onColorPaletteChanged: (LedgerColorPalette) -> Unit = {},
    onChartStyleChanged: (LedgerChartStyle) -> Unit = {},
    onOpenRateAlerts: () -> Unit = {},
    onOpenWidgets: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var marketSlot by remember { mutableStateOf<Int?>(null) }
    var addingMarket by remember { mutableStateOf(false) }
    var pickingBase by remember { mutableStateOf(false) }
    val isSovereign = viewModel.dataTier == DataTier.SOVEREIGN
    val biometricAuthenticator = remember {
        org.koin.mp.KoinPlatform.getKoin()?.get<dali.hamza.shared.platform.BiometricAuthenticator>()
            ?: dali.hamza.shared.platform.createBiometricAuthenticator()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        LedgerTopAppBar(
            title = stringResource(Res.string.acct_title),
            avatarInitials = viewModel.username,
            trailing = {
                // Bell opens the local rate alerts.
                IconButton(onClick = onOpenRateAlerts) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = stringResource(Res.string.alerts_title),
                        tint = LedgerColors.TextMuted,
                    )
                }
            },
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(24.dp))
            ProfileHero(
                username = viewModel.username,
                email = viewModel.email,
                isSovereign = isSovereign,
                onEdit = { showEditDialog = true },
            )

            Spacer(Modifier.height(32.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val expandedGrid = maxWidth >= 720.dp
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    maxItemsInEachRow = if (expandedGrid) 2 else 1,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                // ============ Market preferences (dashboard cards) ============
                BentoCard(modifier = Modifier.weight(1f)) {
                    SectionLabel(stringResource(Res.string.acct_market_section))
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LedgerListRow(
                            label = stringResource(Res.string.acct_base_label) + " · " + (
                                currencies.firstOrNull { it.name == baseCurrency }?.fullCountryName
                                    ?: "Currency"
                                ),
                            value = baseCurrency ?: "—",
                            onClick = { pickingBase = true },
                        )
                        // market slots — long-press drag to reorder (persisted;
                        // mirrors the Home dashboard card drag); swipe a row to
                        // delete (kept: the last remaining market is not
                        // dismissible)
                        ReorderableColumn(
                            items = viewModel.marketPreferences,
                            key = { it },
                            onMove = { from, to ->
                                viewModel.moveMarketPreference(from, to)
                                onMarketPreferencesChanged(viewModel.marketPreferences)
                            },
                            spacing = 16.dp,
                        ) { code, _ ->
                            key(code) {
                            val slot = viewModel.marketPreferences.indexOf(code)
                            val name = currencies
                                .firstOrNull { it.name == code }?.fullCountryName
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (value == SwipeToDismissBoxValue.EndToStart &&
                                        viewModel.marketPreferences.size > 1
                                    ) {
                                        viewModel.removeMarketPreference(code)
                                        onMarketPreferencesChanged(viewModel.marketPreferences)
                                        true
                                    } else {
                                        false
                                    }
                                },
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                enableDismissFromEndToStart = viewModel.marketPreferences.size > 1,
                                backgroundContent = {
                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(LedgerColors.Error.copy(alpha = 0.14f))
                                            .padding(horizontal = 20.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(Res.string.acct_remove_market_desc),
                                            tint = LedgerColors.Error,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                },
                            ) {
                                LedgerListRow(
                                    label = stringResource(Res.string.acct_market_slot) + " 0${slot + 1}" +
                                        (name?.let { " · $it" } ?: ""),
                                    value = code,
                                    onClick = { marketSlot = slot },
                                )
                            }
                            }
                        }
                        // add-market row — visible whenever a slot is free
                        // (after a swipe-delete or from the start with < 3);
                        // same full-width button style as the Widgets screen
                        if (viewModel.marketPreferences.size < 3) {
                            LedgerButton(
                                text = stringResource(Res.string.acct_add_market),
                                onClick = { addingMarket = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        // alerts and saved calculations sit with the markets
                        // they watch (Option C: reachable from Home and Account)
                        LedgerListRow(
                            modifier = Modifier.padding(top = 8.dp),
                            label = stringResource(Res.string.alerts_title),
                            icon = Icons.Outlined.NotificationsActive,
                            subtitle = {
                                Text(
                                    text = stringResource(Res.string.acct_alerts_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LedgerColors.TextTertiary,
                                )
                            },
                            onClick = onOpenRateAlerts,
                        )
                        LedgerListRow(
                            label = stringResource(Res.string.nav_history),
                            icon = Icons.Outlined.History,
                            subtitle = {
                                Text(
                                    text = stringResource(Res.string.acct_history_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LedgerColors.TextTertiary,
                                )
                            },
                            onClick = onOpenHistory,
                        )
                    }
                }

                // ============ Appearance (Option C: mode, palette, chart) =====
                BentoCard(modifier = Modifier.weight(1f)) {
                    SectionLabel(stringResource(Res.string.acct_appearance_section))
                    Text(
                        modifier = Modifier.padding(top = 8.dp),
                        text = stringResource(Res.string.acct_appearance_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                    Spacer(Modifier.height(16.dp))
                    AppearanceLabel(stringResource(Res.string.acct_mode_label))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            stringResource(Res.string.acct_mode_system) to LedgerThemeMode.SYSTEM,
                            stringResource(Res.string.acct_mode_light) to LedgerThemeMode.LIGHT,
                            stringResource(Res.string.acct_mode_dark) to LedgerThemeMode.DARK,
                        ).forEach { (label, mode) ->
                            AppearancePill(
                                label = label,
                                selected = viewModel.themeMode == mode,
                                onClick = {
                                    viewModel.updateThemeMode(mode)
                                    onThemeModeChanged(mode)
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    AppearanceLabel(stringResource(Res.string.acct_palette_section))
                    Spacer(Modifier.height(8.dp))
                    // 2×2 grid of live previews: each card is painted in that
                    // palette's real dark tokens (canvas, card, accent). Plain
                    // rows ON PURPOSE — the same cards inside a nested FlowRow
                    // with weighted children made the Kotlin/Native Release
                    // link ~16× slower (2h15m instead of 8m) for identical
                    // output; see agents.md before changing this layout.
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LedgerColorPalette.entries.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { palette ->
                                    PalettePreview(
                                        palette = palette,
                                        preview = resolvePalette(LedgerThemeMode.DARK, palette, systemDark = true),
                                        selected = viewModel.colorPalette == palette,
                                        onClick = {
                                            viewModel.updateColorPalette(palette)
                                            onColorPaletteChanged(palette)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                // four palettes today; a lone last card stays half width
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    AppearanceLabel(stringResource(Res.string.acct_chart_title))
                    Text(
                        text = stringResource(Res.string.acct_chart_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            stringResource(Res.string.acct_chart_line) to LedgerChartStyle.LINE,
                            stringResource(Res.string.acct_chart_bar) to LedgerChartStyle.BAR,
                        ).forEach { (label, style) ->
                            AppearancePill(
                                label = label,
                                selected = viewModel.chartStyle == style,
                                onClick = {
                                    viewModel.updateChartStyle(style)
                                    onChartStyleChanged(style)
                                },
                            )
                        }
                    }
                }

                // ============ Device ==========================================
                BentoCard(modifier = Modifier.weight(1f)) {
                    SectionLabel(stringResource(Res.string.acct_device_section))
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LedgerListRow(
                            label = stringResource(Res.string.acct_push),
                            icon = Icons.Outlined.Notifications,
                            onClick = viewModel::toggleNotifications,
                            trailing = {
                                LedgerChip(
                                    text = if (viewModel.notificationsEnabled) {
                                        stringResource(Res.string.acct_enabled)
                                    } else {
                                        stringResource(Res.string.acct_disabled)
                                    },
                                    tint = if (viewModel.notificationsEnabled) {
                                        LedgerColors.Green
                                    } else {
                                        LedgerColors.TextTertiary
                                    },
                                    cornerRadius = 4.dp,
                                )
                            },
                        )
                        LedgerListRow(
                            label = stringResource(Res.string.acct_language),
                            icon = Icons.Outlined.Language,
                            value = viewModel.languageOverride?.let { endonymFor(it) }
                                ?: stringResource(Res.string.acct_language_value),
                            onClick = { showLanguageSheet = true },
                        )
                        LedgerListRow(
                            label = stringResource(Res.string.wg_title),
                            icon = Icons.Outlined.Widgets,
                            onClick = onOpenWidgets,
                        )
                    }
                }

                // ============ Privacy & security ==============================
                // one place for the lock and the local data (Sovereign adds the
                // account rows)
                BentoCard(modifier = Modifier.weight(1f)) {
                    SectionLabel(stringResource(Res.string.acct_privacy_section))
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (isSovereign) {
                            LedgerListRow(
                                label = stringResource(Res.string.acct_change_password),
                                icon = Icons.Outlined.Password,
                            )
                        }
                        LedgerListRow(
                            label = stringResource(Res.string.acct_biometric),
                            icon = Icons.Outlined.Fingerprint,
                            trailing = {
                                Switch(
                                    checked = viewModel.biometricUnlock,
                                    onCheckedChange = { enable ->
                                        if (enable) {
                                            // confirm with the system prompt before arming
                                            biometricAuthenticator.authenticate { ok ->
                                                if (ok) viewModel.updateBiometricUnlock(true)
                                            }
                                        } else {
                                            viewModel.updateBiometricUnlock(false)
                                        }
                                    },
                                    enabled = !viewModel.biometricUnlock || biometricAuthenticator.isAvailable(),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = LedgerColors.Green,
                                        checkedTrackColor = LedgerColors.Green.copy(alpha = 0.25f),
                                    ),
                                )
                            },
                        )
                        if (isSovereign) {
                            LedgerListRow(
                                modifier = Modifier.padding(top = 8.dp),
                                label = stringResource(Res.string.acct_log_out),
                                icon = Icons.AutoMirrored.Outlined.Logout,
                                emphasize = true,
                            )
                            LedgerListRow(
                                label = stringResource(Res.string.acct_delete_account),
                                icon = Icons.Outlined.DeleteOutline,
                                emphasize = true,
                            )
                        } else {
                            // guests have no session to log out of — local data
                            LedgerListRow(
                                modifier = Modifier.padding(top = 8.dp),
                                label = stringResource(Res.string.acct_clear_ledger),
                                icon = Icons.Outlined.DeleteOutline,
                                iconTint = LedgerColors.Error,
                                onClick = { showClearDialog = true },
                                emphasize = true,
                            )
                        }
                    }
                }

                // ============ Account access (guest mode) ====================
                // login ships later — guests only manage their display name
                BentoCard(modifier = Modifier.weight(1f)) {
                    LedgerListRow(
                        label = stringResource(Res.string.acct_login),
                        icon = Icons.Outlined.ManageAccounts,
                        subtitle = {
                            LedgerChip(
                                text = stringResource(Res.string.acct_coming_soon),
                                tint = LedgerColors.Gold,
                                cornerRadius = 4.dp,
                            )
                        },
                    )
                    LedgerListRow(
                        modifier = Modifier.padding(top = 16.dp),
                        label = stringResource(Res.string.acct_data_plan),
                        icon = Icons.Outlined.Star,
                        iconTint = if (viewModel.dataTier == DataTier.SOVEREIGN) {
                            LedgerColors.Green
                        } else {
                            LedgerColors.TextTertiary
                        },
                        subtitle = {
                            Text(
                                text = if (viewModel.dataTier == DataTier.SOVEREIGN) {
                                    stringResource(Res.string.acct_data_plan_sovereign)
                                } else {
                                    stringResource(Res.string.acct_data_plan_guest)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = LedgerColors.TextSecondary,
                            )
                        },
                    )
                    Text(
                        modifier = Modifier.padding(top = 12.dp),
                        text = stringResource(Res.string.acct_data_plan_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerColors.TextTertiary,
                    )
                }

                // ============ Security health ==================================
                BentoCard(modifier = Modifier.weight(1f)) {
                    SectionHeader(
                        title = stringResource(Res.string.acct_security_health),
                        icon = Icons.Outlined.SupportAgent,
                        iconTint = LedgerColors.Green,
                        titleColor = LedgerColors.Green,
                    )
                    Text(
                        modifier = Modifier.padding(top = 16.dp),
                        text = stringResource(Res.string.acct_security_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LedgerColors.TextSecondary,
                    )
                    Spacer(Modifier.height(24.dp))
                    ClearanceRow()
                }

                // ============ Personal information (Sovereign only) ============
                // guest mode has no profile backend — persona fields wait for login
                if (isSovereign) {
                    BentoCard(modifier = Modifier.weight(1f)) {
                    SectionHeader(
                        title = stringResource(Res.string.acct_personal_info),
                        icon = Icons.Outlined.PersonOutline,
                    )
                    Spacer(Modifier.height(24.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        LedgerInfoField(
                            label = stringResource(Res.string.acct_phone_label),
                            value = "+41 44 212 7700",
                        )
                        LedgerInfoField(
                            label = stringResource(Res.string.acct_residence_label),
                            value = stringResource(Res.string.acct_residence_value),
                        )
                    }
                    }
                }

                if (showSupportEntry) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionLabel(stringResource(Res.string.acct_support_section))
                        Spacer(Modifier.height(16.dp))
                        BentoCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                            ) {
                                IconTile(
                                    icon = Icons.Outlined.SupportAgent,
                                    tint = LedgerColors.Blue,
                                    size = 57.dp,
                                )
                                Column {
                                    Text(
                                        text = stringResource(Res.string.acct_support_title),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        modifier = Modifier.padding(top = 8.dp),
                                        text = stringResource(Res.string.acct_support_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LedgerColors.TextSecondary,
                                    )
                                }
                            }
                            LedgerButton(
                                text = stringResource(Res.string.acct_support_cta),
                                onClick = onOpenSupport,
                                modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
                            )
                        }
                    }
                }
                }
            }

            Text(
                modifier = Modifier.padding(top = 12.dp),
                text = stringResource(
                    Res.string.acct_footer,
                    dali.hamza.shared.platform.appVersionName(),
                    lastSyncLabel(viewModel.lastSyncMinutes()),
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = LedgerColors.Steel,
            )

            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.height(ledgerNavClearance()))    // liquid-glass nav clearance
        }
    }

    if (showEditDialog) {
        EditNameDialog(
            initial = viewModel.username,
            onDismiss = { showEditDialog = false },
            onSave = { name ->
                viewModel.rename(name)
                onUsernameChanged(name)
                showEditDialog = false
            },
        )
    }

    if (pickingBase) {
        CurrencyPickerSheet(
            visible = true,
            currencies = currencies,
            title = stringResource(Res.string.acct_base_pick),
            onDismiss = { pickingBase = false },
            onCurrencySelected = { currency ->
                pickingBase = false
                // the base can never be one of the markets: displace any
                // market equal to the new base with a fallback major
                val current = viewModel.marketPreferences
                val next = current.map { code ->
                    if (code == currency.name) {
                        fallbackMarketMajor(exclude = current + currency.name)
                    } else {
                        code
                    }
                }.toMutableList()
                while (next.size < 3) {
                    next.add(fallbackMarketMajor(exclude = next + currency.name))
                }
                if (next != current) {
                    viewModel.replaceMarketPreferences(next)
                    onMarketPreferencesChanged(viewModel.marketPreferences)
                }
                onBaseCurrencyChanged(currency.name)
            },
        )
    }

    marketSlot?.let { slot ->
        val others = viewModel.marketPreferences.filterIndexed { index, _ -> index != slot }
        CurrencyPickerSheet(
            visible = true,
            currencies = currencies.filter {
                it.name != baseCurrency && it.name !in others
            },
            title = stringResource(Res.string.acct_market_pick),
            onDismiss = { marketSlot = null },
            onCurrencySelected = { currency ->
                viewModel.updateMarketPreference(slot, currency.name)
                onMarketPreferencesChanged(viewModel.marketPreferences)
            },
        )
    }

    if (addingMarket) {
        CurrencyPickerSheet(
            visible = true,
            currencies = currencies.filter {
                it.name != baseCurrency && it.name !in viewModel.marketPreferences
            },
            title = stringResource(Res.string.acct_market_pick),
            onDismiss = { addingMarket = false },
            onCurrencySelected = { currency ->
                viewModel.addMarketPreference(currency.name)
                onMarketPreferencesChanged(viewModel.marketPreferences)
                addingMarket = false
            },
        )
    }

    if (showClearDialog) {
        ClearLedgerConfirmSheet(
            onDismiss = { showClearDialog = false },
            onConfirm = {
                showClearDialog = false
                viewModel.clearLedger()
            },
        )
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            currentOverride = viewModel.languageOverride,
            onSelect = { tag ->
                viewModel.setLanguageOverride(tag)
                // Android recreates and re-resolves immediately; iOS stores
                // the override and offers a restart
                applyLanguageOverride(tag)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
        )
    }
}

/** Caps section label — Inter 600/12 secondary (design `Heading 3`). */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LedgerColors.TextSecondary,
    )
}

/** Tinted icon tile used across the cluster (design `Overlay` recipe). */
@Composable
private fun IconTile(
    icon: ImageVector,
    tint: Color,
    size: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun ProfileHero(
    username: String,
    email: String,
    isSovereign: Boolean,
    onEdit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        // guests have no profile photo — the avatar waits for login
        if (isSovereign) {
        Box(modifier = Modifier.size(128.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(LedgerColors.SurfaceRaised)
                    .border(1.dp, LedgerColors.Blue.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = username.take(2).uppercase(),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black),
                    color = LedgerColors.Blue,
                )
            }
            // camera badge (design: 41x39 blue rounded-12, navy mark)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 4.dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LedgerColors.Blue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = stringResource(Res.string.acct_edit_profile),
                    tint = LedgerColors.NavyPanel,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        }

        Column {
            Text(
                text = username,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = LedgerColors.TextPrimary,
            )
            if (isSovereign) {
                Text(
                    modifier = Modifier.padding(top = 4.dp),
                    text = email,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LedgerColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerChip(
                    text = if (isSovereign) {
                        stringResource(Res.string.acct_badge_private)
                    } else {
                        stringResource(Res.string.acct_badge_guest)
                    },
                    tint = LedgerColors.Gold,
                )
                LedgerChip(
                    text = stringResource(Res.string.acct_badge_verified),
                    tint = LedgerColors.Green,
                )
            }
        }

        LedgerButton(
            text = stringResource(Res.string.acct_edit_profile),
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 48dp progress ring (75%, green arc on steel track) + clearance label. */
@Composable
private fun ClearanceRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LedgerColors.CardAlt)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val ringTrack = LedgerColors.Steel
            val ringProgress = LedgerColors.Green
            Canvas(modifier = Modifier.size(48.dp)) {
                val stroke = 4.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = ringTrack,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke),
                )
                drawArc(
                    color = ringProgress,
                    startAngle = -90f,
                    sweepAngle = 360f * 0.75f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke),
                )
            }
            Text(
                text = stringResource(Res.string.acct_clearance_score),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.Green,
            )
        }
        Text(
            text = stringResource(Res.string.acct_clearance),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/**
 * "Clear local ledger?" confirm — bottom sheet (CMP Dialog mislays its
 * content on iOS; the sheet is the app's cross-platform modal).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClearLedgerConfirmSheet(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .then(if (dali.hamza.shared.platform.isIos()) Modifier else Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )),
        ) {
            Text(
                text = stringResource(Res.string.acct_clear_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )
            Text(
                modifier = Modifier.padding(top = 12.dp),
                text = stringResource(Res.string.acct_clear_message),
                style = MaterialTheme.typography.bodyMedium,
                color = LedgerColors.TextSecondary,
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LedgerButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = LedgerButtonVariant.TONAL,
                    modifier = Modifier.weight(1f),
                )
                LedgerButton(
                    text = stringResource(Res.string.acct_clear_confirm),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Edit Profile — renames the Sovereign account (persisted in session). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditNameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .then(if (dali.hamza.shared.platform.isIos()) Modifier else Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )),
        ) {
            Text(
                text = stringResource(Res.string.acct_edit_profile),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
            )
            LedgerInput(
                modifier = Modifier.padding(top = 16.dp),
                value = name,
                onValueChange = { name = it },
                label = stringResource(Res.string.acct_edit_profile_hint),
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LedgerButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = LedgerButtonVariant.TONAL,
                    modifier = Modifier.weight(1f),
                )
                LedgerButton(
                    text = stringResource(Res.string.common_save),
                    onClick = { onSave(name) },
                    modifier = Modifier.weight(1f),
                    enabled = name.isNotBlank(),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** First design major that isn't excluded (base-chasing backfill). */
private fun fallbackMarketMajor(exclude: List<String>): String =
    listOf("EUR", "GBP", "MAD", "JPY", "CHF", "CAD").firstOrNull { it !in exclude }
        ?: "EUR"

/** Localized "JUST NOW" / "4M AGO" footer label (was VM-formatted copy). */
@Composable
private fun lastSyncLabel(minutes: Int?): String = when {
    minutes == null -> stringResource(Res.string.acct_sync_never)
    minutes <= 0 -> stringResource(Res.string.acct_sync_just_now)
    minutes < 60 -> stringResource(Res.string.acct_sync_minutes, minutes)
    minutes < 24 * 60 -> stringResource(Res.string.acct_sync_hours, minutes / 60)
    else -> stringResource(Res.string.acct_sync_days, minutes / (24 * 60))
}

/** Pill selector for the Appearance controls (same shape as the Rates pills). */
@Composable
private fun AppearancePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) LedgerColors.GreenSoft else LedgerColors.SurfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) LedgerColors.Green else LedgerColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun AppearanceLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = LedgerColors.TextMuted,
    )
}

/**
 * One palette choice, painted in that palette's real tokens (its dark canvas,
 * card and accent) so the preview is the thing the user will actually get.
 */
@Composable
private fun PalettePreview(
    palette: LedgerColorPalette,
    preview: LedgerPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(preview.canvas)
            .border(
                1.dp,
                if (selected) LedgerColors.Green else preview.borderSoft,
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(
            text = palette.label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = preview.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(preview.card)
                    .border(1.dp, preview.borderSoft, RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(preview.green),
            )
        }
    }
}
