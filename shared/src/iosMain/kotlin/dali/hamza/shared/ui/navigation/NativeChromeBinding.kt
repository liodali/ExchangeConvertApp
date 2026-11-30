package dali.hamza.shared.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.toArgb
import dali.hamza.shared.ui.theme.LocalLedgerAppearance
import dali.hamza.shared.ui.theme.LocalLedgerPalette

/**
 * Compose side of [NativeNavigationBridge]: the one place where the shared
 * navigation policy meets the native renderer.
 *
 * - Runs inside the themed composition, so [LocalLedgerAppearance] is the
 *   *resolved in-app* appearance (System already folded in, palette applied).
 * - Publishes a [NativeBarSnapshot] after each applied composition in which the
 *   relevant inputs changed (the bridge drops equal snapshots).
 * - Native taps call the latest [onSelect] through a remembered-updated
 *   reference, so a recomposition never leaves a stale handler subscribed.
 * - `onDispose` detaches; the bridge (owned by the host) is never disposed here.
 *
 * Drop-in for the production shell later: call it once from the app root with
 * the resolved [PrimaryNavigationState] and a lambda that navigates.
 */
@Composable
fun NativeChromeBinding(
    bridge: NativeNavigationBridge,
    state: PrimaryNavigationState,
    onSelect: (PrimaryDestination) -> Unit,
) {
    val appearance = LocalLedgerAppearance.current
    val palette = LocalLedgerPalette.current
    val labels = primaryDestinationLabels()
    val currentOnSelect by rememberUpdatedState(onSelect)

    DisposableEffect(bridge) {
        // An unknown route id never guesses a tab
        bridge.attach { route -> PrimaryNavigation.destination(route)?.let(currentOnSelect) }
        onDispose { bridge.detach() }
    }

    val snapshot = remember(state, labels, appearance.dark, appearance.palette, palette) {
        primaryNavigationSnapshot(
            state = state,
            labels = labels,
            isDark = appearance.dark,
            paletteId = appearance.palette.stored,
            // Option C tints the selected lens with the palette accent; the
            // token refinement itself is Phase 3 work.
            tintArgb = palette.green.toArgb().toLong() and 0xFFFFFFFFL,
            mutedArgb = palette.textMuted.toArgb().toLong() and 0xFFFFFFFFL,
            surfaceArgb = palette.surfaceRaised.toArgb().toLong() and 0xFFFFFFFFL,
            edgeArgb = palette.glassEdge.toArgb().toLong() and 0xFFFFFFFFL,
        )
    }
    SideEffect { bridge.publish(snapshot) }
}
