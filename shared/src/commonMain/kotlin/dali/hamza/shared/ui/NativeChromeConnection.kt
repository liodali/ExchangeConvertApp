package dali.hamza.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import dali.hamza.shared.ui.navigation.PrimaryDestination
import dali.hamza.shared.ui.navigation.PrimaryNavigationState

/**
 * Connection to a platform-native chrome host (iOS: the Liquid Glass bar).
 *
 * When a host hands this connection to [ExchangeCurrencyApp], the shell:
 * - binds it once per composition — publish the resolved state, install the
 *   select handler that switches roots,
 * - stops rendering its own Compose compact bar (the native bar replaces it),
 * - reserves the host's measured clearance on roots ([rootClearance]) instead
 *   of the Compose capsule's static formula.
 *
 * Android passes no connection: the Compose full-width bar stays.
 */
interface NativeChromeConnection {
    /** Bind the chrome to the shell (publish state, install the select handler). */
    @Composable
    fun ChromeBinding(state: PrimaryNavigationState, onSelect: (PrimaryDestination) -> Unit)

    /**
     * Clearance a root reserves under the native bar, or null to keep the
     * Compose-capsule formula. Read in composition: the host's measured bar
     * height drives recomposition.
     */
    @Composable
    fun rootClearance(): Dp?
}
