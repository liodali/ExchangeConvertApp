package dali.hamza.shared.data.widgets

import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.favourites.readFavouritePairs
import dali.hamza.shared.data.network.CurrencyApi
import dali.hamza.shared.data.network.models.HistoricSeriesDataAPI
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import dali.hamza.shared.platform.currentEpochMillis
import io.github.aakira.napier.Napier
import kotlin.math.floor

/**
 * Effective display fiat for a gold widget ([WidgetType.GOLD]): the
 * explicitly picked currency, else "FOLLOW" the app's session base
 * at runtime (config quote blank), else USD for a non-fiat session base.
 * Never another asset — metals quote one way only.
 */
fun resolveGoldQuote(config: WidgetConfig, sessionBase: String?): String =
    config.quote
        .takeIf { it.isNotBlank() && it !in CurrenciesCatalog.assetCodes }
        ?: sessionBase
            ?.takeIf { it.isNotBlank() && it !in CurrenciesCatalog.assetCodes }
            ?: "USD"

/**
 * Shared data source for home-screen widgets (`plans/widgets.md`).
 *
 * Fetch strategy (mirrors the rate-alerts engine): ONE live-rates call per
 * DISTINCT base currency across all configured widgets, plus one historic
 * call per base for the previous close (day Δ). The chart lines add one
 * `historic` call per pair-and-range, at most every six hours — a daily
 * series does not change faster. Failures degrade — a pair without a live
 * rate is skipped, without a close just hides its Δ chip, without a series
 * hides its chart.
 */
class WidgetsRepository(
    private val currencyApi: CurrencyApi,
    private val store: WidgetSnapshotStore,
    private val storage: ISessionStorage? = null,
    /** Pairs currently placed on the home screen (iOS: detection-by-render;
     *  Android: empty — configured widgets already carry their pairs). */
    private val placedPairsProvider: () -> List<Pair<String, String>> = {
        dali.hamza.shared.platform.createWidgetsHostBridge().activeWidgetPairs()
    },
) {

    fun configs(): List<WidgetConfig> = store.readConfigs()

    /**
     * Told about every write. A widget's composition re-reads the store
     * when it fires instead of trusting what it read when it started: a
     * composition outlives its `provideGlance` (Glance keeps the session
     * running and does not re-run it on `update()`), so a widget placed
     * through the config sheet would otherwise go on showing what the
     * launcher's at-drop render read — before any config existed.
     * One listener, assigned by the reader.
     */
    var onStoreChanged: (() -> Unit)? = null

    private fun storeChanged() {
        runCatching { onStoreChanged?.invoke() }
    }

    /** Insert or replace one widget's config (keyed by [WidgetConfig.id]). */
    fun saveConfig(config: WidgetConfig) {
        val next = store.readConfigs().filterNot { it.id == config.id } + config
        store.saveConfigs(next)
        storeChanged()
    }

    fun removeConfig(id: String) {
        store.saveConfigs(store.readConfigs().filterNot { it.id == id })
        storeChanged()
    }

    /**
     * Forget from the management list — marks the config removed so the
     * placed widget renders its dead state (Android providers cannot
     * unplace widgets; the user long-presses on the launcher to finish).
     */
    fun forgetConfig(id: String) {
        store.saveConfigs(
            store.readConfigs().map { if (it.id == id) it.copy(removed = true) else it },
        )
        storeChanged()
    }

    fun hasConfigs(): Boolean = store.readConfigs().isNotEmpty()

    /** Stash the pair for the config activity (pin flow handoff). */
    fun savePendingPair(base: String, quote: String) = store.savePendingPair(base, quote)

    /** Return and clear the pending pin pair; `null` when none stashed. */
    fun takePendingPair(): Pair<String, String>? = store.takePendingPair()

    /** Multi-pair pending handoff for the grid widget. */
    fun savePendingPairs(pairs: List<Pair<String, String>>) = store.savePendingPairs(pairs)

    fun takePendingPairs(): List<Pair<String, String>>? = store.takePendingPairs()

    /** Stash a whole design for the next market widget placed — see [WidgetSnapshotStore.savePendingConfig]. */
    fun savePendingConfig(config: WidgetConfig) = store.savePendingConfig(config)

    /** Return and clear the stashed design; null when there is none, or it has expired. */
    fun takePendingConfig(): WidgetConfig? = store.takePendingConfig()

    /** Latest stored snapshot for one config; `null` before the first fetch. */
    fun snapshotFor(config: WidgetConfig): WidgetSnapshot? =
        store.readSnapshots().firstOrNull { it.base == config.base && it.quote == config.quote }

    /** Snapshots keyed by "BASE/QUOTE" — the management list lookup. */
    fun readSnapshotsForPairs(): Map<String, WidgetSnapshot> =
        store.readSnapshots().associateBy { "${it.base}/${it.quote}" }

    /** Latest stored series for the widget's pair and chart range; `null` before the first fetch. */
    fun seriesFor(config: WidgetConfig): WidgetSeries? {
        if (!config.wantsSeries) return null
        val key = SeriesKey(config.base, config.quote, config.chartRange)
        return store.readSeries().firstOrNull { key.isSeriesOf(it) }
    }

    /**
     * Make sure a fresh series exists for [config]. Called right after the
     * config sheet saves, so the widget's very first render already has
     * its line instead of gaining it a few seconds later. Never throws;
     * `null` when the widget shows no chart or the series cannot be fetched.
     */
    suspend fun ensureSeries(config: WidgetConfig): WidgetSeries? {
        if (!config.wantsSeries) return null
        val key = SeriesKey(config.base, config.quote, config.chartRange)
        return runCatching {
            val stored = store.readSeries()
            val wanted = stored.map { SeriesKey(it.base, it.quote, it.range) }.toSet() + key
            val next = refreshSeries(currencyApi, stored, wanted, currentEpochMillis())
            if (next != stored) {
                store.saveSeries(next)
                storeChanged()
            }
            next.firstOrNull { key.isSeriesOf(it) }
        }.getOrNull()
    }

    /**
     * Fetch fresh snapshots for every configured pair and persist them.
     * Returns the new snapshot list (empty when no widgets are configured
     * or every fetch failed — never throws).
     */
    suspend fun refreshSnapshots(): List<WidgetSnapshot> {
        val configs = store.readConfigs()
        // the DEFAULT grid has no config — it mirrors the favourite markets
        // (favourites first, Phase 4; legacy slots keep pre-favourites
        // installs working). Capped: an uncapped watchlist must not fan the
        // snapshot fetches out.
        val defaultGridPairs = storage?.let { s ->
            val base = s.getCurrency().ifBlank { "USD" }
            val quotes = readFavouritePairs(s)
                ?.filter { it.base == base }
                ?.map { it.quote }
                ?.take(3)
                ?: s.getMarketPreferences().filter { it != base }
            quotes.map { base to it }
        }.orEmpty()
        // pairs the host reports as placed (iOS: detection-by-render) — the
        // WidgetKit extension has no data path of its own, so the app
        // fetches what its home-screen widgets show
        val placedPairs = runCatching { placedPairsProvider() }.getOrDefault(emptyList())
        if (configs.isEmpty() && defaultGridPairs.isEmpty() && placedPairs.isEmpty()) {
            // nothing left to draw a chart for — do not keep stale lines around
            if (store.readSeries().isNotEmpty()) {
                store.saveSeries(emptyList())
                storeChanged()
            }
            return emptyList()
        }

        val now = currentEpochMillis()
        val yesterday = isoDateOf(now - DAY_MS)
        val sessionBase = storage?.getCurrency()
        val wanted = wantedWidgetPairs(
            configs = configs,
            defaultGridPairs = defaultGridPairs,
            placedPairs = placedPairs,
            sessionBase = sessionBase,
        )

        val out = fetchSnapshots(currencyApi, wanted, now, yesterday)
        if (out.isNotEmpty()) {
            store.saveSnapshots(out)
            storeChanged()
        }
        // the chart lines ride the same pass — before the widgets re-render
        runCatching { refreshSeriesFor(configs.filterNot { it.removed }, placedPairs, now) }
        Napier.i(tag = TAG) { "refreshed ${out.size}/${wanted.size} widget snapshot(s)" }
        return out
    }

    /**
     * One pair's rate right now — for the designer's preview, before any
     * widget exists. Never stored, never throws; `null` when it cannot be had.
     */
    suspend fun fetchSnapshot(base: String, quote: String): WidgetSnapshot? = runCatching {
        val now = currentEpochMillis()
        fetchSnapshots(currencyApi, listOf(base to quote), now, isoDateOf(now - DAY_MS)).firstOrNull()
    }.getOrNull()

    /** Refresh the chart series of every widget that shows one, plus the placed pairs (1-month window). */
    private suspend fun refreshSeriesFor(
        active: List<WidgetConfig>,
        placedPairs: List<Pair<String, String>> = emptyList(),
        now: Long,
    ) {
        val stored = store.readSeries()
        val wanted = (active.filter { it.wantsSeries }
            .map { SeriesKey(it.base, it.quote, it.chartRange) }.toSet()
            + placedPairs.map { SeriesKey(it.first, it.second, WidgetChartRange.ONE_MONTH) }.toSet())
        if (wanted.isEmpty() && stored.isEmpty()) return
        val next = refreshSeries(currencyApi, stored, wanted, now)
        if (next != stored) {
            store.saveSeries(next)
            storeChanged()
        }
    }

    private companion object {
        const val TAG = "WidgetsRepo"
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}

/**
 * The distinct pairs one refresh pass fetches: configured widget pairs
 * (gold "follow" configs track the app's base), the default grid's pairs
 * (base + favourites/market preferences) and the pairs placed on the home
 * screen — deduplicated, gold resolution applied.
 */
internal fun wantedWidgetPairs(
    configs: List<WidgetConfig>,
    defaultGridPairs: List<Pair<String, String>>,
    placedPairs: List<Pair<String, String>>,
    sessionBase: String?,
): List<Pair<String, String>> = (
    configs.filterNot { it.removed }.map { config ->
        // gold "follow" configs (blank quote) track the app's base
        if (config.type == WidgetType.GOLD) {
            config.base to resolveGoldQuote(config, sessionBase)
        } else {
            config.base to config.quote
        }
    } + defaultGridPairs + placedPairs
    ).distinct()

/**
 * One snapshot per pair, best-effort (internal for tests — no store).
 *
 * Asset bases (XAU/XAG/BTC) never ride in the no-symbol `latest` payload:
 * they resolve through the symbol-filtered pair call so the backend's
 * all-fiat USD pivot applies (plans/gold-section.md). Their day-Δ is
 * omitted — the historic waterfall mixes spot and futures quotes, so no
 * comparable previous close exists (same decision as the Home gold card).
 */
internal suspend fun fetchSnapshots(
    api: CurrencyApi,
    wanted: List<Pair<String, String>>,
    now: Long,
    yesterday: String,
): List<WidgetSnapshot> {
    val out = mutableListOf<WidgetSnapshot>()
    for ((base, quote) in wanted) {
        val isAssetBase = base in CurrenciesCatalog.assetCodes
        val rate: Double? = if (isAssetBase) {
            runCatching { api.convert(from = base, to = quote, amount = 1.0) }
                .getOrNull()?.getOrNull()
        } else {
            val live = runCatching { api.getLiveRates(base) }
                .getOrNull()?.getOrNull()
            if (live?.rates == null) {
                Napier.w(tag = "WidgetsRepo") { "live rates fetch failed for base=$base — skipping" }
                null
            } else {
                live.rates[quote]
            }
        }
        val validRate = rate?.takeIf { it > 0.0 && it.isFinite() } ?: continue
        val prevClose = if (isAssetBase) {
            null // metals: no comparable previous close (mixed provenance)
        } else {
            runCatching { api.getHistoricRates(yesterday, base) }
                .getOrNull()?.getOrNull()?.quotes
                ?.let { historicQuotes ->
                    // key format varies by backend shape: "BASEQUOTE" or plain quote
                    historicQuotes["$base$quote"] ?: historicQuotes[quote]
                }
        }
        out += WidgetSnapshot(
            base = base,
            quote = quote,
            rate = validRate,
            prevClose = prevClose,
            fetchedAt = now,
        )
    }
    return out
}

/** Which series a widget chart needs: one pair over one range. */
internal data class SeriesKey(val base: String, val quote: String, val range: WidgetChartRange)

private fun SeriesKey.isSeriesOf(series: WidgetSeries): Boolean =
    series.base == base && series.quote == quote && series.range == range

/** A daily series changes once a day; polling it more often only spends the `/historic` allowance. */
internal const val SERIES_TTL_MS: Long = 6L * 60 * 60 * 1000

/** One point is not a line — a shorter answer counts as "no series". */
internal const val MIN_SERIES_POINTS = 2

/**
 * The series list to store for [wanted] (internal for tests — no store).
 * A stored series that is still fresh is kept as it is, a stale or missing
 * one is fetched, a failed fetch leaves the previous series in place, and
 * series nobody shows any more are dropped.
 */
internal suspend fun refreshSeries(
    api: CurrencyApi,
    stored: List<WidgetSeries>,
    wanted: Set<SeriesKey>,
    now: Long,
): List<WidgetSeries> {
    if (wanted.isEmpty()) return emptyList()
    val today = DateUtils.epochDayOf(now)
    val out = stored.filter { series -> wanted.any { it.isSeriesOf(series) } }.toMutableList()
    for (key in wanted) {
        val current = out.firstOrNull { key.isSeriesOf(it) }
        if (current != null && now - current.fetchedAt < SERIES_TTL_MS) continue
        val fresh = fetchSeries(api, key, today, now) ?: continue
        current?.let { out -= it }
        out += fresh
    }
    return out
}

/** One `GET /historic` for the range ending today, the History screen's window. Never throws. */
internal suspend fun fetchSeries(
    api: CurrencyApi,
    key: SeriesKey,
    today: Long,
    now: Long,
): WidgetSeries? {
    val response = runCatching {
        api.getHistoricalSeries(
            base = key.base,
            symbol = key.quote,
            from = DateUtils.toIsoDate(today - key.range.days),
            to = DateUtils.toIsoDate(today),
        )
    }.getOrNull()?.getOrNull() ?: return null
    return parseSeries(response, key, now)
}

/**
 * `{"2026-12-10": {"USD": 1.0842}, ...}` → ascending points. Days without
 * a usable quote for this pair are left out rather than filled in.
 */
internal fun parseSeries(
    response: HistoricSeriesDataAPI,
    key: SeriesKey,
    now: Long,
): WidgetSeries? {
    val points = response.rates.orEmpty()
        .mapNotNull { (day, quotes) ->
            val rate = quotes[key.quote]?.takeIf { it > 0.0 && it.isFinite() }
                ?: return@mapNotNull null
            val epochDay = DateUtils.epochDayOf(day) ?: return@mapNotNull null
            epochDay to rate
        }
        .sortedBy { it.first }
    if (points.size < MIN_SERIES_POINTS) return null
    return WidgetSeries(
        base = key.base,
        quote = key.quote,
        range = key.range,
        points = points.map { (epochDay, rate) -> WidgetSeriesPoint(DateUtils.toIsoDate(epochDay), rate) },
        fetchedAt = now,
    )
}

/**
 * Epoch millis → ISO `yyyy-MM-dd` (local civil date, no date library —
 * Howard Hinnant's civil-from-days algorithm).
 */
private const val ISO_DAY_MS = 24L * 60 * 60 * 1000

internal fun isoDateOf(epochMillis: Long): String {
    val days = floor(epochMillis.toDouble() / ISO_DAY_MS.toDouble()).toLong()
    val z = days + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val year = if (m <= 2) y + 1 else y
    return year.toString().padStart(4, '0') + "-" +
        m.toString().padStart(2, '0') + "-" +
        d.toString().padStart(2, '0')
}
