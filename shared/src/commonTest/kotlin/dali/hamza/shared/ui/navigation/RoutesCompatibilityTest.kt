package dali.hamza.shared.ui.navigation

import dali.hamza.shared.ui.Routes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class RoutesCompatibilityTest {
    @Test
    fun existingRouteIdsRemainCompatibleWithHostsWidgetsAndAgentTools() {
        val expected = mapOf(
            "home" to Routes.HOME,
            "rates" to Routes.RATES,
            "history" to Routes.HISTORY,
            "account" to Routes.ACCOUNT,
            "converter" to Routes.CONVERTER,
            "full-converter" to Routes.FULL_CONVERTER,
            "rate-alerts" to Routes.RATE_ALERTS,
            "metals" to Routes.METALS,
            "widgets" to Routes.WIDGETS,
            "faq" to Routes.FAQ,
            "support" to Routes.SUPPORT,
            "contact" to Routes.CONTACT,
            "feedback" to Routes.FEEDBACK,
            "chat" to Routes.CHAT,
            "terms" to Routes.TERMS,
            "privacy" to Routes.PRIVACY,
            "about" to Routes.ABOUT,
        )
        expected.forEach { (stableId, route) -> assertEquals(stableId, route) }
        assertEquals(expected.size, expected.values.toSet().size)
    }

    @Test
    fun everyExistingRouteHasAnOptionCOwner() {
        val routes = listOf(
            Routes.HOME, Routes.RATES, Routes.HISTORY, Routes.ACCOUNT, Routes.CONVERTER,
            Routes.FULL_CONVERTER, Routes.RATE_ALERTS, Routes.METALS,
            Routes.WIDGETS, Routes.FAQ, Routes.SUPPORT, Routes.CONTACT,
            Routes.FEEDBACK, Routes.CHAT, Routes.TERMS, Routes.PRIVACY, Routes.ABOUT,
        )
        val context = NavigationChromeContext(isOnboarded = true)
        routes.forEach { route ->
            assertFalse(
                PrimaryNavigation.resolve(route, context).visibility == BottomBarVisibility.UNKNOWN_ROUTE,
                route,
            )
        }
    }

    @Test
    fun shellRootsAreTheOptionCFour() {
        // Deliberate cutover (Phase 2): Rates and Convert are roots, History
        // is pushed. The compact bar, the rail and the native iOS chrome all
        // derive from this set — keep it and `PrimaryDestination` in lock-step.
        assertEquals(setOf("home", "rates", "converter", "account"), Routes.topLevel)
        assertEquals(PrimaryDestination.entries.map { it.route }.toSet(), Routes.topLevel)
    }
}
