package dali.hamza.shared.ui.navigation

import dali.hamza.shared.ui.Routes

/**
 * Option C's stable primary destinations, in compact navigation order.
 *
 * Android and native iOS chrome will consume these IDs, not maintain separate
 * destination lists or use enum ordinals as a persisted/wire identifier.
 */
enum class PrimaryDestination(val route: String) {
    HOME(Routes.HOME),
    RATES(Routes.RATES),
    CONVERT(Routes.CONVERTER),
    ACCOUNT(Routes.ACCOUNT),
}

/**
 * Host conditions affecting compact navigation. Defaults keep chrome hidden
 * until the shared host explicitly reports that onboarding has completed.
 */
data class NavigationChromeContext(
    val isOnboarded: Boolean = false,
    val isLocked: Boolean = false,
    val useRail: Boolean = false,
    val isKeyboardVisible: Boolean = false,
    val isModalVisible: Boolean = false,
)

/** The highest-priority reason the compact bar is shown or suppressed. */
enum class BottomBarVisibility {
    LOCKED,
    ONBOARDING,
    INITIALIZING,
    UNKNOWN_ROUTE,
    RAIL_LAYOUT,
    MODAL,
    KEYBOARD,
    PUSHED_ROUTE,
    VISIBLE,
}

data class PrimaryNavigationState(
    val selectedDestination: PrimaryDestination?,
    val visibility: BottomBarVisibility,
) {
    /** Hidden chrome must also be removed from hit testing/accessibility. */
    val isBottomBarVisible: Boolean
        get() = visibility == BottomBarVisibility.VISIBLE
}

/**
 * Pure Option C navigation policy. It does not navigate or mutate screen state.
 * The current three-tab shell does not consume this policy until cutover.
 *
 * [route] is a registered destination ID, not a raw URL. [owningDestination]
 * comes from the pushed entry's parent graph/origin, not a global last-tapped
 * tab. This lets History opened from Account belong to Account, while a cold
 * History deep link has a deterministic Home owner. A root always owns itself.
 *
 * Both renderers must use the shared back stack as their authority. Never
 * independently infer a selected tab from a native button's optimistic state.
 */
object PrimaryNavigation {
    /** The primary destination that owns a stable [Routes] id, or null for any other id. */
    fun destination(route: String?): PrimaryDestination? =
        PrimaryDestination.entries.firstOrNull { it.route == route }

    fun resolve(
        route: String?,
        context: NavigationChromeContext = NavigationChromeContext(),
        owningDestination: PrimaryDestination? = null,
    ): PrimaryNavigationState {
        val root = destination(route)
        val defaultOwner = root ?: when (route) {
            Routes.HISTORY -> PrimaryDestination.HOME
            Routes.FULL_CONVERTER -> PrimaryDestination.CONVERT
            Routes.METALS -> PrimaryDestination.RATES
            Routes.RATE_ALERTS, Routes.WIDGETS, Routes.SUPPORT, Routes.FAQ,
            Routes.CONTACT, Routes.FEEDBACK, Routes.CHAT, Routes.TERMS,
            Routes.PRIVACY, Routes.ABOUT -> PrimaryDestination.ACCOUNT
            else -> null
        }
        val selectedDestination = when {
            root != null -> root
            defaultOwner != null -> owningDestination ?: defaultOwner
            else -> null
        }
        val visibility = when {
            context.isLocked -> BottomBarVisibility.LOCKED
            !context.isOnboarded -> BottomBarVisibility.ONBOARDING
            route == null -> BottomBarVisibility.INITIALIZING
            defaultOwner == null -> BottomBarVisibility.UNKNOWN_ROUTE
            context.useRail -> BottomBarVisibility.RAIL_LAYOUT
            context.isModalVisible -> BottomBarVisibility.MODAL
            context.isKeyboardVisible -> BottomBarVisibility.KEYBOARD
            root == null -> BottomBarVisibility.PUSHED_ROUTE
            else -> BottomBarVisibility.VISIBLE
        }
        return PrimaryNavigationState(selectedDestination, visibility)
    }
}
