package dali.hamza.shared.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Lifecycle-safe bridge between the shared navigation authority (the Compose
 * host that owns the `NavController`) and a native chrome renderer (the SwiftUI
 * Liquid Glass bar in the iOS shell).
 *
 * Ownership
 * - The platform host (SwiftUI `ContentView`) creates exactly one bridge and
 *   hands the same instance to the Compose content controller and to the native
 *   bar, then calls [dispose] when that hosting scope goes away.
 * - The Compose host installs its selection handler with [attach] from a
 *   `DisposableEffect` and releases it with [detach] on dispose. Nothing here
 *   creates, recreates or retains a view controller.
 * - The renderer assigns [listener] to receive snapshots and calls [select]
 *   for native taps. A tap is only a *request*: the shared back stack stays
 *   authoritative and the confirmed route comes back as the next snapshot.
 *
 * Contract
 * - Main-thread confined (Compose effects and SwiftUI both run there).
 * - No polling, no global singleton, no retained platform views.
 * - Initial state is "no snapshot": the renderer must stay hidden until the
 *   shared policy reports a known state, so lock/onboarding never flash a bar.
 * - Equal snapshots are not re-published, so unrelated recompositions do not
 *   invalidate the SwiftUI tree.
 */
class NativeNavigationBridge {

    /** Renderer observer, replaced atomically. `null` = nobody is listening. */
    var listener: ((NativeBarSnapshot) -> Unit)? = null

    private var selectHandler: ((String) -> Unit)? = null

    /** True while a shared navigation authority is installed via [attach]. */
    var isAttached: Boolean = false
        private set

    /** True after [dispose]; every later call becomes a no-op. */
    var isDisposed: Boolean = false
        private set

    /** Last delivered snapshot, or null before the first [publish]. */
    var snapshot: NativeBarSnapshot? = null
        private set

    /**
     * Bar height in dp as measured by the native renderer (SwiftUI points map
     * 1:1 to Compose dp on iOS). Snapshot state so Compose content that reserves
     * bottom clearance recomposes when the bar grows (e.g. large text).
     */
    var measuredBarHeightDp: Float? by mutableStateOf(null)
        private set

    /** Snapshots actually delivered to a listener (diagnostics/tests). */
    var deliveredCount: Int = 0
        private set

    // ---- shared navigation authority (Compose host) ----------------------

    /** Installs the handler for native tab-selection requests. */
    fun attach(onSelect: (route: String) -> Unit) {
        if (isDisposed) return
        selectHandler = onSelect
        isAttached = true
    }

    /** Releases the handler; the Compose host calls this from `onDispose`. */
    fun detach() {
        selectHandler = null
        isAttached = false
    }

    /** Publishes the resolved chrome state; equal snapshots are ignored. */
    fun publish(snapshot: NativeBarSnapshot) {
        if (isDisposed) return
        if (snapshot == this.snapshot) return
        this.snapshot = snapshot
        listener?.let {
            deliveredCount++
            it(snapshot)
        }
    }

    // ---- native renderer --------------------------------------------------

    /** A native tap requested [route] (a stable `Routes` id, not a URL). */
    fun select(route: String) {
        if (isDisposed) return
        selectHandler?.invoke(route)
    }

    /** The renderer measured its own bar height. */
    fun reportBarHeight(heightDp: Double) {
        if (isDisposed) return
        val height = heightDp.toFloat()
        if (height > 0f && height != measuredBarHeightDp) measuredBarHeightDp = height
    }

    /** Called by the owning host when the bridge's scope ends. */
    fun dispose() {
        if (isDisposed) return
        listener = null
        detach()
        snapshot = null
        isDisposed = true
    }
}
