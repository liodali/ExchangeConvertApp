package dali.hamza.shared.platform

import dali.hamza.shared.data.favourites.readFavouritePairs
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.data.widgets.WidgetsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.koin.core.qualifier.named
import platform.Foundation.NSUserDefaults

private const val APP_GROUP = "group.dali.hamza.ExchangeConvertApp"
private const val ACTIVE_KEY = "widgets.ios.active.json"
private const val MARKETS_KEY = "widgets.ios.markets.json"
private const val API_HOST_KEY = "widgets.ios.apihost"
private const val SESSION_TOKEN_KEY = "widgets.ios.session_token"

/**
 * Swift hook for the WidgetKit call — the shared framework does not link
 * WidgetKit; the app side sets this in AppDelegate and performs
 * `WidgetCenter.shared.reloadAllTimelines()` (main thread).
 */
object IosWidgetRelay {
    var onRefresh: (() -> Unit)? = null
}

/**
 * iOS bridge: exports the app's market pairs into the App Group (the grid
 * widget mirrors them) and relays refresh requests to WidgetKit via Swift.
 * Reads the extension's render reports for the "on your home screen" list —
 * iOS offers no widget enumeration, this is detection-by-render.
 */
object IosWidgetsHostBridge : WidgetsHostBridge {
    override val canPin: Boolean = false
    override val canManage: Boolean = false

    override fun requestPin(kind: WidgetKind, base: String, quote: String) = Unit

    override fun reconfigure(id: String) = Unit

    override fun refreshAll() {
        exportMarketPairs()
        exportApiContext()
        // the WidgetKit extension has no data path of its own: fetch fresh
        // snapshots + series for the placed pairs into the App Group, then
        // let the Swift relay reload the timelines over the fresh store
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch {
            val koin = org.koin.mp.KoinPlatform.getKoin() ?: return@launch
            val repository = runCatching { koin.get<WidgetsRepository>() }.getOrNull() ?: return@launch
            runCatching { repository.refreshSnapshots() }
            IosWidgetRelay.onRefresh?.invoke()
        }
    }

    override fun applyRefreshPolicy(realtime: Boolean) = refreshAll()

    override fun activeWidgetPairs(): List<Pair<String, String>> {
        val defaults = NSUserDefaults(suiteName = APP_GROUP) ?: return emptyList()
        val raw = defaults.stringForKey(ACTIVE_KEY) ?: return emptyList()
        val pairs = runCatching {
            Json { ignoreUnknownKeys = true }.decodeFromString(
                ListSerializer(String.serializer()),
                raw,
            )
        }.getOrNull() ?: return emptyList()
        return pairs.mapNotNull { pair ->
            pair.split("/").takeIf { it.size == 2 }?.let { it[0] to it[1] }
        }.distinct()
    }

    /** Favourite pairs for the iOS grid widget (App Group). */
    private fun exportMarketPairs() {
        val koin = org.koin.mp.KoinPlatform.getKoin() ?: return
        val storage = runCatching { koin.get<ISessionStorage>() }.getOrNull() ?: return
        val base = storage.getCurrency().ifBlank { "USD" }
        // favourites first (Phase 4); legacy slots keep pre-favourites
        // installs working — capped like the shared repository's grid
        val quotes = readFavouritePairs(storage)
            ?.filter { it.base == base }
            ?.map { it.quote }
            ?.take(3)
            ?: storage.getMarketPreferences().filter { it != base }
        val pairs = quotes.map { "$base/$it" }
        val defaults = NSUserDefaults(suiteName = APP_GROUP) ?: return
        runCatching {
            defaults.setObject(
                Json.encodeToString(ListSerializer(String.serializer()), pairs),
                forKey = MARKETS_KEY,
            )
        }
    }

    /**
     * The widget's direct-fetch fallback runs against the app's own backend
     * (the session rides along): production requires the Bearer session,
     * which the extension cannot mint itself. The Swift side reads these.
     */
    private fun exportApiContext() {
        val koin = org.koin.mp.KoinPlatform.getKoin() ?: return
        val defaults = NSUserDefaults(suiteName = APP_GROUP) ?: return
        runCatching { koin.get<String>(named("SERVER")) }.getOrNull()?.let { host ->
            defaults.setObject(host, forKey = API_HOST_KEY)
        }
        runCatching { koin.get<ISessionStorage>().getSessionToken() }.getOrNull()?.let { token ->
            defaults.setObject(token, forKey = SESSION_TOKEN_KEY)
        }
    }
}

actual fun createWidgetsHostBridge(): WidgetsHostBridge = IosWidgetsHostBridge
