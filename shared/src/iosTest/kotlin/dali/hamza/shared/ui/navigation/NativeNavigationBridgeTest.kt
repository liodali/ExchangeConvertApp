package dali.hamza.shared.ui.navigation

import dali.hamza.shared.ui.Routes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Lifecycle semantics of the Kotlin↔Swift bridge. These run on the Kotlin/Native
 * simulator test binary; the SwiftUI side of the contract (observer set on the
 * main thread, removed with the hosting scope) is covered by the XCUITest
 * harness in iosApp.
 */
class NativeNavigationBridgeTest {

    private fun snap(route: String?, visibility: BottomBarVisibility = BottomBarVisibility.VISIBLE) =
        NativeBarSnapshot(
            routes = listOf("home", "rates", "converter", "account"),
            labels = listOf("Home", "Rates", "Convert", "Account"),
            selectedRoute = route,
            visibility = visibility.name,
            isDark = true,
            paletteId = "sovereign",
            tintArgb = 1L,
            mutedArgb = 2L,
            surfaceArgb = 3L,
            edgeArgb = 4L,
        )

    @Test
    fun initialStateHasNoSnapshotAndNothingAttached() {
        val bridge = NativeNavigationBridge()
        assertNull(bridge.snapshot)
        assertFalse(bridge.isAttached)
        assertFalse(bridge.isDisposed)
        assertNull(bridge.listener)
        assertNull(bridge.measuredBarHeightDp)
        // no handler → a native tap is a harmless no-op
        bridge.select(Routes.RATES)
    }

    @Test
    fun publishDeliversToTheListenerAndDropsEqualRepeats() {
        val bridge = NativeNavigationBridge()
        val received = mutableListOf<NativeBarSnapshot>()
        bridge.listener = { received += it }

        bridge.publish(snap(Routes.HOME))
        bridge.publish(snap(Routes.HOME)) // same composition re-applied
        bridge.publish(snap(Routes.RATES))
        bridge.publish(snap(Routes.HOME))

        assertEquals(listOf("home", "rates", "home"), received.map { it.selectedRoute })
        assertEquals(3, bridge.deliveredCount)
        assertEquals("home", bridge.snapshot?.selectedRoute)
    }

    @Test
    fun publishWithoutAListenerIsStillRecordedForLateObservers() {
        val bridge = NativeNavigationBridge()
        bridge.publish(snap(Routes.ACCOUNT))
        assertEquals("account", bridge.snapshot?.selectedRoute)
        assertEquals(0, bridge.deliveredCount)
    }

    @Test
    fun selectOnlyReachesAnAttachedHandler() {
        val bridge = NativeNavigationBridge()
        val requested = mutableListOf<String>()

        bridge.select(Routes.RATES)
        assertTrue(requested.isEmpty())

        bridge.attach { requested += it }
        assertTrue(bridge.isAttached)
        bridge.select(Routes.RATES)
        bridge.select(Routes.CONVERTER)
        assertEquals(listOf("rates", "converter"), requested)

        bridge.detach()
        assertFalse(bridge.isAttached)
        bridge.select(Routes.ACCOUNT)
        assertEquals(listOf("rates", "converter"), requested)
    }

    @Test
    fun detachReleasesTheHandlerButKeepsServingTheRenderer() {
        val bridge = NativeNavigationBridge()
        bridge.attach { }
        bridge.listener = { }
        bridge.detach()
        // Compose went away (e.g. hosting scope ended first): the renderer
        // must not crash or re-create anything; publishing stays valid.
        bridge.publish(snap(Routes.HOME))
        assertEquals("home", bridge.snapshot?.selectedRoute)
    }

    @Test
    fun disposeClearsTheObserverAndStopsEveryPath() {
        val bridge = NativeNavigationBridge()
        val requested = mutableListOf<String>()
        val received = mutableListOf<NativeBarSnapshot>()
        bridge.attach { requested += it }
        bridge.listener = { received += it }
        bridge.publish(snap(Routes.HOME))
        bridge.reportBarHeight(62.0)

        bridge.dispose()
        bridge.dispose() // idempotent

        assertTrue(bridge.isDisposed)
        assertFalse(bridge.isAttached)
        assertNull(bridge.listener)
        assertNull(bridge.snapshot)
        assertEquals(1, received.size)

        bridge.attach { requested += it } // ignored after dispose
        assertFalse(bridge.isAttached)
        bridge.select(Routes.RATES)
        bridge.publish(snap(Routes.RATES))
        bridge.reportBarHeight(90.0)
        assertTrue(requested.isEmpty())
        assertEquals(1, received.size)
        assertEquals(1, bridge.deliveredCount)
        assertNull(bridge.snapshot)
        // the last measured height stays readable — harmless, and avoids a
        // recomposition storm during teardown
        assertEquals(62f, bridge.measuredBarHeightDp)
    }

    @Test
    fun barHeightReportsIgnoreNonPositiveAndDuplicateValues() {
        val bridge = NativeNavigationBridge()
        bridge.reportBarHeight(0.0)
        bridge.reportBarHeight(-4.0)
        assertNull(bridge.measuredBarHeightDp)
        bridge.reportBarHeight(62.0)
        bridge.reportBarHeight(62.0)
        bridge.reportBarHeight(84.5)
        assertEquals(84.5f, bridge.measuredBarHeightDp)
    }
}
