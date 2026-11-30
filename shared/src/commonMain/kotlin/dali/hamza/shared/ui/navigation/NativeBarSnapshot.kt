package dali.hamza.shared.ui.navigation

/**
 * Wire snapshot of the compact navigation state, published by the shared
 * navigation authority to a platform chrome renderer — today the native iOS
 * bar; Android's Scaffold bar reads [PrimaryNavigationState] directly.
 *
 * Platform-neutral on purpose: plain strings, numbers and packed colours cross
 * any bridge (Kotlin/Native → ObjC → Swift) without sharing UI types.
 * [routes] and [labels] are parallel lists in compact navigation order;
 * colours are packed `0xAARRGGBB` (same layout as Compose `Color.toArgb()`).
 *
 * A hidden bar still carries [selectedRoute] when the policy knows it, so the
 * renderer can restore selection without guessing; [visibility] names why the
 * bar is hidden (INITIALIZING / UNKNOWN_ROUTE carry no selection).
 */
data class NativeBarSnapshot(
    val routes: List<String>,
    val labels: List<String>,
    val selectedRoute: String?,
    /** [BottomBarVisibility] name — a stable wire identifier, never an ordinal. */
    val visibility: String,
    /** Resolved in-app appearance (System mode already folded in). */
    val isDark: Boolean,
    /** Stored palette id (`sovereign`, `summer`, `orchid`, `forest`). */
    val paletteId: String,
    /** Palette accent tinting the selected item. */
    val tintArgb: Long,
    /** Icon/label colour for unselected items. */
    val mutedArgb: Long,
    /** Opaque capsule backing (Reduce Transparency / opaque fallback). */
    val surfaceArgb: Long,
    /** Capsule hairline: specular in dark, dark hairline in light. */
    val edgeArgb: Long,
) {
    val isVisible: Boolean
        get() = visibility == BottomBarVisibility.VISIBLE.name
}

/**
 * Pure mapping from resolved navigation policy + appearance to the wire
 * snapshot. Performs no navigation and holds no state; callers own when it is
 * published (the iOS bridge publishes after each applied composition).
 */
fun primaryNavigationSnapshot(
    state: PrimaryNavigationState,
    labels: List<String>,
    isDark: Boolean,
    paletteId: String,
    tintArgb: Long,
    mutedArgb: Long,
    surfaceArgb: Long,
    edgeArgb: Long,
): NativeBarSnapshot = NativeBarSnapshot(
    routes = PrimaryDestination.entries.map { it.route },
    labels = labels,
    selectedRoute = state.selectedDestination?.route,
    visibility = state.visibility.name,
    isDark = isDark,
    paletteId = paletteId,
    tintArgb = tintArgb,
    mutedArgb = mutedArgb,
    surfaceArgb = surfaceArgb,
    edgeArgb = edgeArgb,
)
