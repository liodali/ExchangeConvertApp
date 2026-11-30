package dali.hamza.shared.ui.navigation

import dali.hamza.shared.ui.Routes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrimaryNavigationTest {
    private val ready = NavigationChromeContext(isOnboarded = true)

    private val pushedOwners = mapOf(
        Routes.HISTORY to PrimaryDestination.HOME,
        Routes.FULL_CONVERTER to PrimaryDestination.CONVERT,
        Routes.METALS to PrimaryDestination.RATES,
        Routes.RATE_ALERTS to PrimaryDestination.ACCOUNT,
        Routes.WIDGETS to PrimaryDestination.ACCOUNT,
        Routes.SUPPORT to PrimaryDestination.ACCOUNT,
        Routes.FAQ to PrimaryDestination.ACCOUNT,
        Routes.CONTACT to PrimaryDestination.ACCOUNT,
        Routes.FEEDBACK to PrimaryDestination.ACCOUNT,
        Routes.CHAT to PrimaryDestination.ACCOUNT,
        Routes.TERMS to PrimaryDestination.ACCOUNT,
        Routes.PRIVACY to PrimaryDestination.ACCOUNT,
        Routes.ABOUT to PrimaryDestination.ACCOUNT,
    )

    @Test
    fun primaryDestinationsHaveStableRoutesInDesignOrder() {
        assertEquals(
            listOf("home", "rates", "converter", "account"),
            PrimaryDestination.entries.map { it.route },
        )
        assertEquals(4, PrimaryDestination.entries.map { it.route }.toSet().size)
    }

    @Test
    fun eachReadyRootShowsTheBarAndSelectsItself() {
        PrimaryDestination.entries.forEach { destination ->
            val state = PrimaryNavigation.resolve(destination.route, ready)
            assertEquals(destination, state.selectedDestination, destination.route)
            assertEquals(BottomBarVisibility.VISIBLE, state.visibility, destination.route)
            assertTrue(state.isBottomBarVisible, destination.route)
        }
    }

    @Test
    fun aRootCannotBeOverriddenByAnOldOrOptimisticSelection() {
        PrimaryDestination.entries.forEach { destination ->
            PrimaryDestination.entries.forEach { oldOwner ->
                val state = PrimaryNavigation.resolve(destination.route, ready, oldOwner)
                assertEquals(destination, state.selectedDestination)
            }
        }
    }

    @Test
    fun coldPushedEntriesHaveDeterministicOwnersAndNoBottomBar() {
        pushedOwners.forEach { (route, owner) ->
            val state = PrimaryNavigation.resolve(route, ready)
            assertEquals(owner, state.selectedDestination, route)
            assertEquals(BottomBarVisibility.PUSHED_ROUTE, state.visibility, route)
            assertFalse(state.isBottomBarVisible, route)
        }
    }

    @Test
    fun pushedEntriesPreserveTheirActualParentDestination() {
        pushedOwners.keys.forEach { route ->
            PrimaryDestination.entries.forEach { owner ->
                val state = PrimaryNavigation.resolve(route, ready, owner)
                assertEquals(owner, state.selectedDestination, route)
                assertFalse(state.isBottomBarVisible, route)
            }
        }
    }

    @Test
    fun historyFromHomeAndAccountHasTheCorrectOwnerButIsNeverARoot() {
        listOf(PrimaryDestination.HOME, PrimaryDestination.ACCOUNT).forEach { owner ->
            val state = PrimaryNavigation.resolve(Routes.HISTORY, ready, owner)
            assertEquals(owner, state.selectedDestination)
            assertEquals(BottomBarVisibility.PUSHED_ROUTE, state.visibility)
        }
    }

    @Test
    fun focusedConverterKeepsItsPublicRouteAndHidesPrimaryChrome() {
        val state = PrimaryNavigation.resolve(Routes.FULL_CONVERTER, ready)
        assertEquals(PrimaryDestination.CONVERT, state.selectedDestination)
        assertEquals(BottomBarVisibility.PUSHED_ROUTE, state.visibility)
        assertFalse(state.isBottomBarVisible)
    }

    @Test
    fun supportIsPushedInOptionCDespiteTheLegacyBarException() {
        val state = PrimaryNavigation.resolve(Routes.SUPPORT, ready)
        assertEquals(PrimaryDestination.ACCOUNT, state.selectedDestination)
        assertEquals(BottomBarVisibility.PUSHED_ROUTE, state.visibility)
        assertFalse(state.isBottomBarVisible)
    }

    @Test
    fun defaultContextDoesNotExposeNavigationBeforeOnboardingStateArrives() {
        PrimaryDestination.entries.forEach { destination ->
            val state = PrimaryNavigation.resolve(destination.route)
            assertEquals(BottomBarVisibility.ONBOARDING, state.visibility)
            assertFalse(state.isBottomBarVisible)
        }
    }

    @Test
    fun aMissingBackStackEntryDoesNotGuessHomeOrExposeTheBar() {
        val state = PrimaryNavigation.resolve(null, ready, PrimaryDestination.HOME)
        assertNull(state.selectedDestination)
        assertEquals(BottomBarVisibility.INITIALIZING, state.visibility)
        assertFalse(state.isBottomBarVisible)
    }

    @Test
    fun unknownRoutesAndRawUrlsFailClosedEvenWithAnOwner() {
        listOf("", "missing", "Home", "rates?base=USD", "sovereign://history").forEach { route ->
            val state = PrimaryNavigation.resolve(route, ready, PrimaryDestination.ACCOUNT)
            assertNull(state.selectedDestination, route)
            assertEquals(BottomBarVisibility.UNKNOWN_ROUTE, state.visibility, route)
            assertFalse(state.isBottomBarVisible, route)
        }
    }

    @Test
    fun lockSuppressesChromeOnEveryRoute() {
        val routes = PrimaryDestination.entries.map { it.route } + pushedOwners.keys + listOf(null, "missing")
        routes.forEach { route ->
            val state = PrimaryNavigation.resolve(route, ready.copy(isLocked = true))
            assertEquals(BottomBarVisibility.LOCKED, state.visibility, route)
            assertFalse(state.isBottomBarVisible, route)
        }
    }

    @Test
    fun incompleteOnboardingSuppressesChromeOnEveryRoute() {
        val routes = PrimaryDestination.entries.map { it.route } + pushedOwners.keys
        routes.forEach { route ->
            val state = PrimaryNavigation.resolve(route, ready.copy(isOnboarded = false))
            assertEquals(BottomBarVisibility.ONBOARDING, state.visibility, route)
            assertFalse(state.isBottomBarVisible, route)
        }
    }

    @Test
    fun railLayoutsDoNotRenderASecondBottomBar() {
        PrimaryDestination.entries.forEach { destination ->
            val state = PrimaryNavigation.resolve(destination.route, ready.copy(useRail = true))
            assertEquals(destination, state.selectedDestination)
            assertEquals(BottomBarVisibility.RAIL_LAYOUT, state.visibility)
            assertFalse(state.isBottomBarVisible)
        }
    }

    @Test
    fun keyboardHidesTheBarWithoutLosingTheSelectedRoot() {
        PrimaryDestination.entries.forEach { destination ->
            val state = PrimaryNavigation.resolve(destination.route, ready.copy(isKeyboardVisible = true))
            assertEquals(destination, state.selectedDestination)
            assertEquals(BottomBarVisibility.KEYBOARD, state.visibility)
            assertFalse(state.isBottomBarVisible)
        }
    }

    @Test
    fun modalHidesTheBarWithoutLosingTheSelectedRoot() {
        PrimaryDestination.entries.forEach { destination ->
            val state = PrimaryNavigation.resolve(destination.route, ready.copy(isModalVisible = true))
            assertEquals(destination, state.selectedDestination)
            assertEquals(BottomBarVisibility.MODAL, state.visibility)
            assertFalse(state.isBottomBarVisible)
        }
    }

    @Test
    fun suppressionReasonsHaveExplicitSecurityFirstPrecedence() {
        var context = NavigationChromeContext(
            isOnboarded = false,
            isLocked = true,
            useRail = true,
            isKeyboardVisible = true,
            isModalVisible = true,
        )
        assertEquals(BottomBarVisibility.LOCKED, PrimaryNavigation.resolve(Routes.HOME, context).visibility)
        context = context.copy(isLocked = false)
        assertEquals(BottomBarVisibility.ONBOARDING, PrimaryNavigation.resolve(Routes.HOME, context).visibility)
        context = context.copy(isOnboarded = true)
        assertEquals(BottomBarVisibility.RAIL_LAYOUT, PrimaryNavigation.resolve(Routes.HOME, context).visibility)
        context = context.copy(useRail = false)
        assertEquals(BottomBarVisibility.MODAL, PrimaryNavigation.resolve(Routes.HOME, context).visibility)
        context = context.copy(isModalVisible = false)
        assertEquals(BottomBarVisibility.KEYBOARD, PrimaryNavigation.resolve(Routes.HOME, context).visibility)
        context = context.copy(isKeyboardVisible = false)
        assertEquals(BottomBarVisibility.VISIBLE, PrimaryNavigation.resolve(Routes.HOME, context).visibility)
    }

    @Test
    fun noCombinationOfHostConditionsCanExposePushedChrome() {
        pushedOwners.keys.forEach { route ->
            for (mask in 0 until 32) {
                val context = NavigationChromeContext(
                    isOnboarded = mask and 1 != 0,
                    isLocked = mask and 2 != 0,
                    useRail = mask and 4 != 0,
                    isKeyboardVisible = mask and 8 != 0,
                    isModalVisible = mask and 16 != 0,
                )
                assertFalse(PrimaryNavigation.resolve(route, context).isBottomBarVisible, "$route / $mask")
            }
        }
    }

    @Test
    fun rootsAreVisibleOnlyWhenAllHostConditionsPermitIt() {
        PrimaryDestination.entries.forEach { destination ->
            for (mask in 0 until 32) {
                val context = NavigationChromeContext(
                    isOnboarded = mask and 1 != 0,
                    isLocked = mask and 2 != 0,
                    useRail = mask and 4 != 0,
                    isKeyboardVisible = mask and 8 != 0,
                    isModalVisible = mask and 16 != 0,
                )
                assertEquals(
                    mask == 1,
                    PrimaryNavigation.resolve(destination.route, context).isBottomBarVisible,
                    "${destination.route} / $mask",
                )
            }
        }
    }
}
