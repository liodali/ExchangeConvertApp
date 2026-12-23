package dali.hamza.shared.data.widgets

import dali.hamza.shared.data.network.CurrencyApi
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetType
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Widget snapshot fetching (plans/widgets.md tests, deferred from Phase 1):
 * fiat pairs ride the no-symbol `latest` payload, but asset bases
 * (XAU/XAG/BTC) never do — they resolve through the symbol-filtered pair
 * call so the backend's all-fiat USD pivot applies (plans/gold-section.md),
 * and their day-Δ is omitted (mixed spot/futures provenance).
 */
class WidgetsRepositoryTest {

    private class Recorder {
        val requests = mutableListOf<String>()
        val responses = mutableMapOf<String, String>()
        fun respond(path: String, body: String) {
            responses[path] = body
        }
    }

    private fun api(recorder: Recorder): CurrencyApi {
        val engine = MockEngine { request ->
            recorder.requests += "${request.url.encodedPath}?${request.url.encodedQuery}"
            val body = recorder.responses["${request.url.encodedPath}?${request.url.encodedQuery}"]
                ?: recorder.responses[request.url.encodedPath]
                ?: return@MockEngine respond(
                    """{"base":"X","time":"now","rates":{}}""",
                    HttpStatusCode.OK,
                    jsonHeaders(),
                )
            respond(body, HttpStatusCode.OK, jsonHeaders())
        }
        return CurrencyApi(
            httpClient = HttpClient(engine) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true; isLenient = true })
                }
            },
            bearerProvider = { null },
        )
    }

    private fun jsonHeaders() = headersOf(
        "Content-Type",
        listOf(ContentType.Application.Json.toString()),
    )

    @Test
    fun fiatPairReadsTheNoSymbolLatestPayload() = runTest {
        val recorder = Recorder().apply {
            respond(
                "/latest?base=EUR",
                """{"base":"EUR","time":"now","rates":{"TND":3.35,"USD":1.08}}""",
            )
        }
        val snapshots = fetchSnapshots(api(recorder), listOf("EUR" to "TND"), now = 1_000L, yesterday = "2026-11-06")

        assertEquals(1, snapshots.size)
        assertEquals(3.35, snapshots.single().rate)
        assertEquals("EUR", snapshots.single().base)
        assertEquals("TND", snapshots.single().quote)
    }

    @Test
    fun wantedPairsDeduplicateConfigsGridAndPlaced() = runTest {
        val config = WidgetConfig(id = "1", base = "EUR", quote = "USD")
        val wanted = wantedWidgetPairs(
            configs = listOf(config),
            defaultGridPairs = listOf("EUR" to "GBP"),
            placedPairs = listOf("EUR" to "TND", "EUR" to "USD"), // USD duplicates the config
            sessionBase = "EUR",
        )
        assertEquals(listOf("EUR" to "USD", "EUR" to "GBP", "EUR" to "TND"), wanted)
    }

    @Test
    fun aGoldFollowConfigResolvesToTheSessionBase() = runTest {
        val config = WidgetConfig(id = "g", type = WidgetType.GOLD, base = "XAU", quote = "") // blank quote = follow
        val wanted = wantedWidgetPairs(
            configs = listOf(config),
            defaultGridPairs = emptyList(),
            placedPairs = emptyList(),
            sessionBase = "TND",
        )
        assertEquals(listOf("XAU" to "TND"), wanted)
    }

    @Test
    fun goldPairUsesTheSymbolFilteredCall() = runTest {
        val recorder = Recorder().apply {
            // the no-symbol payload has NO TND row for XAU (direct quotes
            // only) — the pivot only answers explicit symbol requests
            respond(
                "/latest?base=XAU",
                """{"base":"XAU","time":"now","rates":{"USD":3876.4,"EUR":3471.7}}""",
            )
            respond(
                "/latest?base=XAU&symbol=TND&amount=1.0",
                """{"base":"XAU","time":"now","rates":{"TND":11599.05}}""",
            )
        }
        val snapshots = fetchSnapshots(api(recorder), listOf("XAU" to "TND"), now = 1_000L, yesterday = "2026-11-06")

        assertEquals(1, snapshots.size)
        assertEquals(11599.05, snapshots.single().rate, "the widget must not read the direct-only payload")
        assertTrue(
            recorder.requests.any { it.startsWith("/latest?base=XAU&symbol=TND") },
            "the pair call is the one that must be made",
        )
    }

    @Test
    fun metalDayDeltaIsOmitted() = runTest {
        val recorder = Recorder().apply {
            respond(
                "/latest?base=XAU&symbol=USD&amount=1.0",
                """{"base":"XAU","time":"now","rates":{"USD":3876.4}}""",
            )
            // even if a historic close existed, metals must not show a Δ
            respond(
                "/historical",
                """{"base":"XAU","time":"now","quotes":{"XAUUSD":4100.0}}""",
            )
        }
        val snapshots = fetchSnapshots(api(recorder), listOf("XAU" to "USD"), now = 1_000L, yesterday = "2026-11-06")

        assertNull(snapshots.single().prevClose, "mixed spot/futures provenance — no day Δ")
        assertNull(snapshots.single().dayDeltaPercent)
    }

    @Test
    fun quotableNowherePairIsSkippedNotZero() = runTest {
        val recorder = Recorder() // everything answers empty rates
        val snapshots = fetchSnapshots(api(recorder), listOf("XAU" to "TND", "EUR" to "USD"), now = 1L, yesterday = "d")

        assertTrue(snapshots.isEmpty(), "failed pairs are skipped, never fabricated as 0.0")
    }

    @Test
    fun invalidQuotesAreRejected() = runTest {
        val recorder = Recorder().apply {
            respond(
                "/latest?base=XAU&symbol=TND&amount=1.0",
                """{"base":"XAU","time":"now","rates":{"TND":0.0}}""",
            )
        }
        val snapshots = fetchSnapshots(api(recorder), listOf("XAU" to "TND"), now = 1L, yesterday = "d")
        assertTrue(snapshots.isEmpty(), "zero is not a price")
    }

    @Test
    fun perGramGoldMathMatchesTheHomeCard() = runTest {
        val recorder = Recorder().apply {
            respond(
                "/latest?base=XAU&symbol=TND&amount=1.0",
                """{"base":"XAU","time":"now","rates":{"TND":11599.05}}""",
            )
        }
        val snapshots = fetchSnapshots(api(recorder), listOf("XAU" to "TND"), now = 1L, yesterday = "d")
        // widget renders rate/TROY_OUNCE_GRAMS — 24K per gram, same as Home
        val perGram = snapshots.single().rate / dali.hamza.shared.common.MetalPricing.TROY_OUNCE_GRAMS
        assertEquals(372.918, perGram, 0.01)
    }

    // ---- chart series (dynamic single-market widget) ----------------------
    //
    // A widget that shows a chart (or its period high / low) needs the
    // pair's daily series over the chosen range — one `historic` call per
    // pair-and-range, kept for six hours.

    /** 2026-01-01T00:00:00Z — the series window is a whole number of days back from here. */
    private val seriesNow = 1_767_225_600_000L
    private val usdEurMonth = SeriesKey("USD", "EUR", WidgetChartRange.ONE_MONTH)

    private fun series(fetchedAt: Long, vararg rates: Double) = WidgetSeries(
        base = "USD",
        quote = "EUR",
        range = WidgetChartRange.ONE_MONTH,
        points = rates.mapIndexed { index, rate ->
            WidgetSeriesPoint("2026-12-" + (index + 1).toString().padStart(2, '0'), rate)
        },
        fetchedAt = fetchedAt,
    )

    @Test
    fun seriesIsOneCallSortedByDayAndFilteredToThePair() = runTest {
        val recorder = Recorder().apply {
            respond(
                "/historic",
                // out of order, another symbol, a zero that is not a price and a junk day
                """{"base":"USD","time":"now","rates":{
                    "2026-12-02":{"EUR":1.05,"GBP":0.80},
                    "2026-12-01":{"EUR":1.04},
                    "2026-12-03":{"EUR":0.0},
                    "2026-12-04":{"EUR":1.06},
                    "not-a-day":{"EUR":9.9}}}""",
            )
        }
        val out = refreshSeries(api(recorder), stored = emptyList(), wanted = setOf(usdEurMonth), now = seriesNow)

        val stored = out.single()
        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-04"), stored.points.map { it.day })
        assertEquals(listOf(1.04, 1.05, 1.06), stored.points.map { it.rate })
        assertEquals(1.06, stored.high)
        assertEquals(1.04, stored.low)
        assertEquals(seriesNow, stored.fetchedAt)
        // the History screen's window: the range back from today, today included
        assertEquals(
            listOf("/historic?base=USD&symbol=EUR&from=2025-12-02&to=2026-01-01"),
            recorder.requests,
        )
    }

    @Test
    fun aFreshSeriesIsNotFetchedAgain() = runTest {
        val recorder = Recorder()
        val fresh = series(fetchedAt = seriesNow - 60 * 60 * 1000, 1.0, 1.1)

        val out = refreshSeries(api(recorder), listOf(fresh), setOf(usdEurMonth), seriesNow)

        assertEquals(listOf(fresh), out)
        assertTrue(recorder.requests.isEmpty(), "a daily series does not change within the hour")
    }

    @Test
    fun aStaleSeriesIsReplacedByAFreshOne() = runTest {
        val recorder = Recorder().apply {
            respond("/historic", """{"base":"USD","rates":{"2026-01-01":{"EUR":1.09},"2026-01-02":{"EUR":1.10}}}""")
        }
        val stale = series(fetchedAt = seriesNow - 7 * 60 * 60 * 1000, 1.0, 1.1)

        val out = refreshSeries(api(recorder), listOf(stale), setOf(usdEurMonth), seriesNow)

        assertEquals(listOf(1.09, 1.10), out.single().points.map { it.rate })
    }

    @Test
    fun aFailedFetchKeepsThePreviousSeries() = runTest {
        val recorder = Recorder() // the historic call answers an empty rate map
        val stale = series(fetchedAt = seriesNow - 7 * 60 * 60 * 1000, 1.0, 1.1)

        val out = refreshSeries(api(recorder), listOf(stale), setOf(usdEurMonth), seriesNow)

        assertEquals(listOf(stale), out, "the last known line is better than none")
    }

    @Test
    fun seriesNobodyShowsAreDropped() = runTest {
        val shown = series(fetchedAt = seriesNow, 1.0, 1.1)
        val other = shown.copy(quote = "GBP")

        val kept = refreshSeries(api(Recorder()), listOf(shown, other), setOf(usdEurMonth), seriesNow)
        val none = refreshSeries(api(Recorder()), listOf(shown, other), wanted = emptySet(), now = seriesNow)

        assertEquals(listOf(shown), kept)
        assertTrue(none.isEmpty())
    }

    @Test
    fun aOnePointAnswerIsNotALine() = runTest {
        val recorder = Recorder().apply {
            respond("/historic", """{"base":"USD","rates":{"2026-01-01":{"EUR":1.09}}}""")
        }

        val out = refreshSeries(api(recorder), stored = emptyList(), wanted = setOf(usdEurMonth), now = seriesNow)

        assertTrue(out.isEmpty())
    }
}
