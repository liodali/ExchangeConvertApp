package dali.hamza.shared.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dali.hamza.shared.ui.components.capsuleClearance
import dali.hamza.shared.ui.navigation.NativeChromeBinding
import dali.hamza.shared.ui.navigation.NativeNavigationBridge
import dali.hamza.shared.ui.navigation.PrimaryDestination
import dali.hamza.shared.ui.navigation.PrimaryNavigationState

/**
 * iOS production connection: the native Liquid Glass bar over the shared
 * shell. [ChromeBinding] is the drop-in the binding KDoc asks for; the root
 * clearance reuses the Compose-capsule formula but with the bar height the
 * native side measures and reports ([NativeNavigationBridge.measuredBarHeightDp]).
 */
class IOSNativeChromeConnection(private val bridge: NativeNavigationBridge) : NativeChromeConnection {
    @Composable
    override fun ChromeBinding(state: PrimaryNavigationState, onSelect: (PrimaryDestination) -> Unit) {
        NativeChromeBinding(bridge = bridge, state = state, onSelect = { onSelect(it) })
    }

    @Composable
    override fun rootClearance(): Dp {
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val measured = bridge.measuredBarHeightDp
        return if (measured != null) {
            navigationBarBottom + measured.dp + 10.dp + 24.dp
        } else {
            capsuleClearance(navigationBarBottom)
        }
    }
}
