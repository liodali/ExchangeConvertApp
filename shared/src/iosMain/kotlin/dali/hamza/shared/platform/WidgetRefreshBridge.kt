package dali.hamza.shared.platform

import dali.hamza.shared.data.widgets.WidgetsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/**
 * Swift-callable widget data refresh — the app's foreground hook. Fetches
 * fresh snapshots + series for the configured and placed widget pairs into
 * the App Group store (the WidgetKit extension has no data path of its own
 * beyond a fallback), then reports the fetched count (−1 on failure). The
 * Swift side reloads the WidgetKit timelines afterwards.
 */
fun refreshWidgetData(onDone: (Int) -> Unit) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    scope.launch {
        val count = runCatching {
            val koin = KoinPlatform.getKoin() ?: error("koin is not initialised")
            // export the market pairs (grid) and the API context (host +
            // session for the extension's fallback fetch) before fetching
            IosWidgetsHostBridge.exportMarketPairs()
            IosWidgetsHostBridge.exportApiContext()
            val placed = runCatching { createWidgetsHostBridge().activeWidgetPairs() }
                .getOrDefault(emptyList())
            println("[Widgets] refreshSnapshots: placedPairs=$placed")
            koin.get<WidgetsRepository>().refreshSnapshots().size
        }.getOrDefault(-1)
        println("[Widgets] refreshWidgetData done, fetched=$count")
        onDone(count)
    }
}
