package dali.hamza.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.Home
import dali.hamza.shared.ui.icons.outlined.Person
import dali.hamza.shared.ui.icons.outlined.QueryStats
import dali.hamza.shared.ui.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.nav_account
import echangecurrencyapp.shared.generated.resources.nav_convert
import echangecurrencyapp.shared.generated.resources.nav_home
import echangecurrencyapp.shared.generated.resources.nav_rates
import dali.hamza.shared.platform.isIos
import dali.hamza.shared.ui.Routes
import dali.hamza.shared.ui.theme.LedgerColors
import org.jetbrains.compose.resources.stringResource

/**
 * Compact primary destinations — Option C's four roots (Home · Rates ·
 * Convert · Account). Route IDs and order mirror the shared navigation
 * contract (`PrimaryDestination`); only the chrome differs per platform.
 */
enum class LedgerDestination(val route: String, val icon: ImageVector) {
    HOME(Routes.HOME, Icons.Outlined.Home),
    RATES(Routes.RATES, Icons.Outlined.QueryStats),
    CONVERT(Routes.CONVERTER, Icons.Outlined.SwapHoriz),
    ACCOUNT(Routes.ACCOUNT, Icons.Outlined.Person),
}

/** Localized tab label (enum constructors cannot be composable). */
@Composable
fun LedgerDestination.label(): String = when (this) {
    LedgerDestination.HOME -> stringResource(Res.string.nav_home)
    LedgerDestination.RATES -> stringResource(Res.string.nav_rates)
    LedgerDestination.CONVERT -> stringResource(Res.string.nav_convert)
    LedgerDestination.ACCOUNT -> stringResource(Res.string.nav_account)
}

// ---- iOS: floating liquid-glass capsule ----

/** Capsule content height — sized to what an icon+label tab actually needs. */
private val CapsuleHeight = 60.dp
private val CapsuleRadius = CapsuleHeight / 2
private val CapsuleInset = 5.dp
private val IndicatorHeight = CapsuleHeight - CapsuleInset * 2
private val IndicatorRadius = CapsuleRadius - CapsuleInset

/** Gap between the capsule and the system gesture inset (it floats). */
private val FloatGap = 10.dp

/**
 * Optional bottom clearance supplied by a native chrome host (iOS Liquid
 * Glass spike: the SwiftUI bar measures itself and reports its height).
 * `null` — the default, i.e. the production shell — keeps the Compose capsule
 * formula in [ledgerNavClearance] unchanged.
 */
val LocalNativeNavClearance = staticCompositionLocalOf<Dp?> { null }

/**
 * Total vertical clearance iOS top-level hosts reserve so their last item
 * scrolls clear of the floating capsule. Android uses the Scaffold
 * bottomBar slot — the framework pads content, so hosts need none.
 */
@Composable
fun ledgerNavClearance(): Dp {
    LocalNativeNavClearance.current?.let { return it }
    return if (isIos()) {
        capsuleClearance(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    } else {
        0.dp
    }
}

/**
 * Clearance for a ROOT under the Compose capsule — the formula
 * [ledgerNavClearance] falls back to on iOS. The shell provides it through
 * [LocalNativeNavClearance] so ownership lives in one place: roots keep the
 * room, also while the bar is transiently hidden, so content does not jump.
 */
fun capsuleClearance(navigationBarBottom: Dp): Dp =
    navigationBarBottom + CapsuleHeight + FloatGap + 24.dp

/** Clearance for a page without the capsule: pushed routes and the rail shell. */
fun pageClearance(navigationBarBottom: Dp): Dp = navigationBarBottom + 24.dp

/**
 * Ledger bottom navigation — platform split:
 *
 * - **iOS**: floating "liquid glass" capsule (Tier-1 emulation, iOS 26
 *   flavoured) — wraps its three tabs, floats 10dp above the home
 *   indicator; opaque surface backing, gloss wash, hairline edge;
 *   the selected tab sits in
 *   its own glass lens over a faint accent tint. Lives in an overlay Box
 *   in the app root so content slides beneath it.
 * - **Android**: the original design, unchanged — full-width 101dp bar,
 *   flat [LedgerColors.SurfaceBlur], 24dp top corners, 63dp item row with
 *   the solid raised pill (`#201F1F`, radius 16). Hosted in a Scaffold
 *   bottomBar slot; content stops at the bar — no glass peek-through.
 */
@Composable
fun LedgerBottomNav(
    currentDestination: LedgerDestination,
    onSelectDestination: (LedgerDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isIos()) {
        val capsule = RoundedCornerShape(CapsuleRadius)
        Row(
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = FloatGap)
                .widthIn(max = 360.dp)
                .height(CapsuleHeight)
                .clip(capsule)
                // Compose's translucent fill does not blur the scene behind
                // it. Back the glass finish with a solid surface so scrolling
                // amounts cannot show through the icons and labels.
                .background(LedgerColors.SurfaceBlur.copy(alpha = 1f))
                // gloss wash on top of the fill (palette gloss tokens)
                .background(
                    Brush.verticalGradient(listOf(LedgerColors.GlossTop, LedgerColors.GlossBottom))
                )
                // edge hairline — specular white in dark, dark hairline in light
                .border(1.dp, LedgerColors.GlassEdge, capsule)
                .padding(CapsuleInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            LedgerDestination.entries.forEach { destination ->
                LedgerNavItem(
                    destination = destination,
                    selected = currentDestination == destination,
                    onClick = { onSelectDestination(destination) },
                    modifier = Modifier.height(IndicatorHeight),
                    glass = true,
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                // fill recipe: mostly the background surface, a neutral
                // elevation step (Steel) for separation, and a whisper of
                // the primary — visible without reading as "green"
                .background(LedgerColors.SurfaceBlur.copy(alpha = 1f))
                .background(LedgerColors.Steel.copy(alpha = 0.08f))
                .background(LedgerColors.Green.copy(alpha = 0.03f))
                .navigationBarsPadding(),
        ) {
            // crisp top hairline — defines the bar edge in both themes
            // (square corners: no clip, no radius)
            Box(Modifier.fillMaxWidth().height(1.dp).background(LedgerColors.BorderSoft))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // 71dp content + ~16dp gesture inset ≈ 87dp total
                    .height(71.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(63.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    LedgerDestination.entries.forEach { destination ->
                        LedgerNavItem(
                            destination = destination,
                            selected = currentDestination == destination,
                            onClick = { onSelectDestination(destination) },
                            modifier = Modifier.weight(1f, fill = false),
                            glass = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerNavItem(
    destination: LedgerDestination,
    onClick: () -> Unit,
    selected: Boolean,
    glass: Boolean,
    modifier: Modifier = Modifier,
) {
    // Concentric curves: the indicator radius is the capsule radius minus
    // its inset, and its height is fixed rather than derived from the label.
    val pill = if (glass) RoundedCornerShape(IndicatorRadius) else RoundedCornerShape(16.dp)
    val contentColor by animateColorAsState(
        // the semantic accent, never the legacy info-blue
        targetValue = if (selected) LedgerColors.Green else LedgerColors.TextMuted,
        animationSpec = tween(200),
        label = "navColor",
    )
    Column(
        modifier = modifier
            .clip(pill)
            .then(
                if (selected) {
                    if (glass) {
                        // glass lens: faint accent tint under a bright gradient
                        // cap, edged with the specular hairline
                        Modifier
                            .background(LedgerColors.Green.copy(alpha = 0.14f))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        Color.White.copy(alpha = 0.07f),
                                    )
                                )
                            )
                            .border(1.dp, LedgerColors.GlassEdge, pill)
                    } else {
                        // classic raised pill (design `#201F1F`, radius 16)
                        Modifier.background(LedgerColors.SurfaceRaised)
                    }
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            // selection is semantics as well as colour (Option C accessibility)
            .semantics {
                role = Role.Tab
                if (selected) this.selected = true
            }
            .padding(
                horizontal = if (glass) 18.dp else 24.dp,
                vertical = if (glass) 7.dp else 8.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        val label = destination.label()
        Icon(
            imageVector = destination.icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}
