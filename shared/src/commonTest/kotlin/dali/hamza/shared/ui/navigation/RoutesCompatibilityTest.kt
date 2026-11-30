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
            Routes.HOME, Routes.HISTORY, Routes.ACCOUNT, Routes.CONVERTER,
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
    fun foundationDoesNotCutTheCurrentShellOverToOptionC() {
        // Replace this legacy guard deliberately when the new NavHost/bar lands.
        assertEquals(setOf("home", "history", "account"), Routes.topLevel)
        assertFalse(Routes.RATES in Routes.topLevel)
    }
}
