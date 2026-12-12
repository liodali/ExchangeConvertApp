package dali.hamza.shared.ui.navigation

import dali.hamza.shared.ui.Routes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Wire mapping shared by every native chrome host (pure — no bridge involved). */
class NativeBarSnapshotTest {

    private val labels = listOf("Start", "Kurse", "Umrechnen", "Konto")

    private fun snapshot(route: String?, chrome: NavigationChromeContext = NavigationChromeContext(isOnboarded = true)) =
        primaryNavigationSnapshot(
            state = PrimaryNavigation.resolve(route, chrome),
            labels = labels,
            isDark = true,
            paletteId = "sovereign",
            tintArgb = 0xFF4EDEA3L,
            mutedArgb = 0xFF8F9097L,
            surfaceArgb = 0xFF201F1FL,
            edgeArgb = 0x47FFFFFFL,
        )

    @Test
    fun routesAndLabelsTravelInCompactNavigationOrder() {
        val snap = snapshot(Routes.HOME)
        assertEquals(listOf("home", "rates", "converter", "account"), snap.routes)
        assertEquals(labels, snap.labels)
        assertEquals(snap.routes.size, snap.labels.size)
    }

    @Test
    fun selectedRouteIsTheStableRouteIdNotAnOrdinal() {
        PrimaryDestination.entries.forEach { destination ->
            assertEquals(destination.route, snapshot(destination.route).selectedRoute)
        }
        // pushed entries resolve to their default owner
        assertEquals(Routes.HOME, snapshot(Routes.HISTORY).selectedRoute)
        assertEquals(Routes.CONVERTER, snapshot(Routes.FULL_CONVERTER).selectedRoute)
        assertEquals(Routes.ACCOUNT, snapshot(Routes.SUPPORT).selectedRoute)
    }

    @Test
    fun everyPolicyOutcomeIsCarriedByStableNameAndFlag() {
        val onboarded = NavigationChromeContext(isOnboarded = true)
        val cases = listOf(
            Triple(Routes.HOME, onboarded, "VISIBLE"),
            Triple(Routes.RATES, onboarded, "VISIBLE"),
            Triple(Routes.HOME, onboarded.copy(isLocked = true), "LOCKED"),
            Triple(Routes.HOME, NavigationChromeContext(), "ONBOARDING"),
            Triple(null, onboarded, "INITIALIZING"),
            Triple("not-a-route", onboarded, "UNKNOWN_ROUTE"),
            Triple(Routes.HOME, onboarded.copy(useRail = true), "RAIL_LAYOUT"),
            Triple(Routes.HOME, onboarded.copy(isModalVisible = true), "MODAL"),
            Triple(Routes.HOME, onboarded.copy(isKeyboardVisible = true), "KEYBOARD"),
            Triple(Routes.HISTORY, onboarded, "PUSHED_ROUTE"),
        )
        BottomBarVisibility.entries.forEach { visibility ->
            assertTrue(cases.any { it.third == visibility.name }, "table must cover ${visibility.name}")
        }
        cases.forEach { (route, chrome, expected) ->
            val snap = snapshot(route, chrome)
            assertEquals(expected, snap.visibility, "route=$route chrome=$chrome")
            assertEquals(expected == "VISIBLE", snap.isVisible, "route=$route chrome=$chrome")
        }
    }

    @Test
    fun initializingAndUnknownStatesCarryNoSelection() {
        assertNull(snapshot(null).selectedRoute)
        assertNull(snapshot("not-a-route").selectedRoute)
    }

    @Test
    fun hiddenButKnownStatesKeepTheSelectionForRestore() {
        // keyboard/modal/lock hide the bar, yet the renderer must be able to
        // bring it back on the same tab without guessing
        val onboarded = NavigationChromeContext(isOnboarded = true)
        assertEquals(Routes.RATES, snapshot(Routes.RATES, onboarded.copy(isKeyboardVisible = true)).selectedRoute)
        assertEquals(Routes.ACCOUNT, snapshot(Routes.ACCOUNT, onboarded.copy(isLocked = true)).selectedRoute)
        assertEquals(Routes.CONVERTER, snapshot(Routes.CONVERTER, onboarded.copy(isModalVisible = true)).selectedRoute)
    }

    @Test
    fun appearanceRidesAlongUnchanged() {
        val snap = snapshot(Routes.HOME).copy(isDark = false, paletteId = "orchid")
        assertFalse(snap.isDark)
        assertEquals("orchid", snap.paletteId)
        assertEquals(0xFF4EDEA3L, snap.tintArgb)
        assertEquals(0xFF8F9097L, snap.mutedArgb)
        assertEquals(0xFF201F1FL, snap.surfaceArgb)
        assertEquals(0x47FFFFFFL, snap.edgeArgb)
    }

    @Test
    fun unknownRouteIdsNeverMapToADestination() {
        PrimaryDestination.entries.forEach { assertEquals(it, PrimaryNavigation.destination(it.route)) }
        listOf(Routes.HISTORY, "not-a-route", "").forEach { assertNull(PrimaryNavigation.destination(it), it) }
        assertNull(PrimaryNavigation.destination(null))
    }

    @Test
    fun equalSnapshotsCompareEqualSoTheBridgeCanDropRepeats() {
        assertEquals(snapshot(Routes.HOME), snapshot(Routes.HOME))
    }
}
