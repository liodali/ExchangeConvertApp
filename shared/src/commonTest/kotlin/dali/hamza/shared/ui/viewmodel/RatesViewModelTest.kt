package dali.hamza.shared.ui.viewmodel

import dali.hamza.shared.data.favourites.FavouritePair
import dali.hamza.shared.domain.models.ExchangeRate
import dali.hamza.shared.domain.models.HistoricalRate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Rates screen entry: opening the tab must always end with quotes on screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RatesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun usdRates() = listOf(
        ExchangeRate(name = "EUR", rate = 0.92, calculatedAmount = 0.92, time = 0L),
        ExchangeRate(name = "TND", rate = 3.10, calculatedAmount = 3.10, time = 0L),
        ExchangeRate(name = "XAU", rate = 0.0005, calculatedAmount = 0.0005, time = 0L),
    )

    private fun repository(rates: Map<String, List<ExchangeRate>>) =
        FakeRepository().apply { ratesByBase = rates }

    private fun RatesViewModel.codes() = state.value.quotes.map { it.code }

    @Test
    fun openingWithTheDefaultBaseLoadsQuotes() = runTest(dispatcher) {
        // A default install stores USD as the market base (or nothing at all),
        // and USD is also the screen's own starting base.
        val repository = repository(mapOf("USD" to usdRates()))
        val viewModel = RatesViewModel(repository)

        viewModel.start("USD")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("EUR", "TND", "XAU"), state.quotes.map { it.code })
        assertFalse(state.isLoading)
        assertFalse(state.error)
        assertEquals(listOf("USD"), repository.ratesRequests)
    }

    @Test
    fun openingWithAnotherStoredBaseSwitchesToIt() = runTest(dispatcher) {
        val repository = repository(
            mapOf("EUR" to listOf(ExchangeRate(name = "USD", rate = 1.08, calculatedAmount = 1.08, time = 0L))),
        )
        val viewModel = RatesViewModel(repository)

        viewModel.start("EUR")
        advanceUntilIdle()

        assertEquals("EUR", viewModel.state.value.base)
        assertEquals(listOf("USD"), viewModel.codes())
        assertEquals(listOf("EUR"), repository.ratesRequests)
    }

    @Test
    fun reopeningWithTheSameBaseKeepsTheRowsAlreadyShown() = runTest(dispatcher) {
        val repository = repository(mapOf("USD" to usdRates()))
        val viewModel = RatesViewModel(repository)
        viewModel.start("USD")
        advanceUntilIdle()
        // rates changed upstream in the meantime — a re-entry must not refetch
        repository.ratesByBase = mapOf("USD" to emptyList())

        viewModel.start("USD")
        advanceUntilIdle()

        assertEquals(listOf("EUR", "TND", "XAU"), viewModel.codes())
        assertEquals(listOf("USD"), repository.ratesRequests)
    }

    @Test
    fun reopeningAfterAFailedLoadTriesAgain() = runTest(dispatcher) {
        val repository = repository(emptyMap())
        val viewModel = RatesViewModel(repository)
        viewModel.start("USD")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.error)
        repository.ratesByBase = mapOf("USD" to usdRates())

        viewModel.start("USD")
        advanceUntilIdle()

        assertFalse(viewModel.state.value.error)
        assertEquals(listOf("EUR", "TND", "XAU"), viewModel.codes())
        assertEquals(listOf("USD", "USD"), repository.ratesRequests)
    }

    @Test
    fun openingWhileALoadIsInFlightDoesNotFetchTwice() = runTest(dispatcher) {
        val repository = repository(mapOf("USD" to usdRates())).apply { ratesGate = CompletableDeferred() }
        val viewModel = RatesViewModel(repository)
        viewModel.start("USD")
        advanceUntilIdle() // suspended on the gate
        assertTrue(viewModel.state.value.isLoading)

        viewModel.start("USD")
        advanceUntilIdle()

        assertEquals(listOf("USD"), repository.ratesRequests)
        repository.ratesGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("EUR", "TND", "XAU"), viewModel.codes())
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun pickingTheCurrentBaseAgainDoesNotRefetch() = runTest(dispatcher) {
        // The picker contract start() relies on: re-tapping the selected base
        // must not fire a request.
        val repository = repository(mapOf("USD" to usdRates()))
        val viewModel = RatesViewModel(repository)
        viewModel.start("USD")
        advanceUntilIdle()

        viewModel.selectBase("USD")
        advanceUntilIdle()

        assertEquals(listOf("USD"), repository.ratesRequests)
        assertEquals(listOf("EUR", "TND", "XAU"), viewModel.codes())
    }

    @Test
    fun toggleHandsTheExplicitSelectedBasePairToTheShell() = runTest(dispatcher) {
        val repository = repository(mapOf("USD" to usdRates()))
        val viewModel = RatesViewModel(repository)
        viewModel.start("USD")
        advanceUntilIdle()

        val toggled = mutableListOf<Pair<FavouritePair, Boolean>>()
        val eur = viewModel.state.value.quotes.first { it.code == "EUR" }
        viewModel.toggleFavourite(eur) { pair, add -> toggled += pair to add }
        // toggling the now-favourite row requests the removal
        val favourited = viewModel.state.value.quotes.first { it.code == "EUR" }
            .copy(isFavourite = true)
        viewModel.toggleFavourite(favourited) { pair, add -> toggled += pair to add }

        assertEquals(FavouritePair("USD", "EUR"), toggled[0].first)
        assertTrue(toggled[0].second, "a non-favourite row must request the add")
        assertEquals(FavouritePair("USD", "EUR"), toggled[1].first)
        assertFalse(toggled[1].second, "a favourited row must request the remove")
    }

    @Test
    fun toggleAfterABaseSwitchUsesTheNewExplicitBase() = runTest(dispatcher) {
        val repository = repository(
            mapOf(
                "GBP" to listOf(
                    ExchangeRate(name = "TND", rate = 3.9, calculatedAmount = 3.9, time = 0L),
                ),
            ),
        )
        val viewModel = RatesViewModel(repository)
        viewModel.start("GBP")
        advanceUntilIdle()

        val toggled = mutableListOf<FavouritePair>()
        viewModel.toggleFavourite(viewModel.state.value.quotes.single()) { pair, _ ->
            toggled += pair
        }

        assertEquals(FavouritePair("GBP", "TND"), toggled.single())
    }

    @Test
    fun favouritesMatchPairKeysNotBareCodes() = runTest(dispatcher) {
        val repository = repository(
            mapOf(
                "USD" to usdRates(),
                "GBP" to listOf(
                    ExchangeRate(name = "EUR", rate = 1.17, calculatedAmount = 1.17, time = 0L),
                    ExchangeRate(name = "USD", rate = 1.27, calculatedAmount = 1.27, time = 0L),
                ),
            ),
        )
        val viewModel = RatesViewModel(repository)
        viewModel.start("USD")
        advanceUntilIdle()
        viewModel.setFavourites(listOf(FavouritePair("USD", "EUR")))

        assertTrue(
            viewModel.state.value.quotes.first { it.code == "EUR" }.isFavourite,
            "USD→EUR is favourited",
        )

        // switching the base must not leak the favourite from another base
        viewModel.selectBase("GBP")
        advanceUntilIdle()

        assertFalse(
            viewModel.state.value.quotes.first { it.code == "EUR" }.isFavourite,
            "GBP→EUR is a different pair — never favourited by USD→EUR",
        )
    }

    // ---- prices first, day changes after ------------------------------------

    @Test
    fun pricesLandBeforeTheDayChangesAreKnown() = runTest(dispatcher) {
        val repository = repository(mapOf("USD" to usdRates())).apply {
            historicalGate = CompletableDeferred()
            gridDeltas = mapOf(
                "EUR" to listOf(HistoricalRate("2026-12-15", 0.90), HistoricalRate("2026-12-16", 0.92)),
            )
        }
        val viewModel = RatesViewModel(repository)

        viewModel.start("USD")
        advanceUntilIdle() // prices are in; the day changes are still waiting on history

        val state = viewModel.state.value
        assertEquals(listOf("EUR", "TND", "XAU"), state.quotes.map { it.code })
        assertFalse(state.isLoading)
        assertTrue(
            state.quotes.all { it.changePercent == null },
            "unknown day changes must not hold the prices back",
        )

        repository.historicalGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(percentChange(0.90, 0.92), change(viewModel, "EUR")!!, 1e-9)
        assertNull(change(viewModel, "TND"), "no series for TND: its change stays unknown")
    }

    @Test
    fun anExpiredSnapshotIsShownButFlaggedStale() = runTest(dispatcher) {
        // the backend is unreachable and the stored snapshot has expired
        val repository = repository(mapOf("USD" to usdRates().map { it.copy(stale = true) }))
        val viewModel = RatesViewModel(repository)

        viewModel.start("USD")
        advanceUntilIdle()

        assertEquals(listOf("EUR", "TND", "XAU"), viewModel.codes())
        assertTrue(viewModel.state.value.isStale)
    }

    @Test
    fun dayChangesFromASupersededLoadNeverReachTheNewPrices() = runTest(dispatcher) {
        val repository = repository(mapOf("USD" to usdRates())).apply { historyIgnoresCancellation = true }
        val viewModel = RatesViewModel(repository)
        val supersededHistory = CompletableDeferred<Unit>().also { repository.historicalGate = it }
        repository.gridDeltas = mapOf(
            "EUR" to listOf(HistoricalRate("2026-12-15", 0.90), HistoricalRate("2026-12-16", 0.92)),
        )
        viewModel.start("USD")
        advanceUntilIdle() // the first EUR day change is still pending here

        // the price changes upstream and a refresh replaces the rows meanwhile
        repository.ratesByBase = mapOf("USD" to listOf(ExchangeRate("EUR", 0.95, 0.95, 0L)))
        repository.gridDeltas = mapOf(
            "EUR" to listOf(HistoricalRate("2026-12-15", 0.90), HistoricalRate("2026-12-16", 0.95)),
        )
        val currentHistory = CompletableDeferred<Unit>().also { repository.historicalGate = it }
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(0.95, viewModel.state.value.quotes.single().rate)

        currentHistory.complete(Unit)
        advanceUntilIdle()
        assertEquals(percentChange(0.90, 0.95), change(viewModel, "EUR")!!, 1e-9)

        // the superseded load finishes late: its day change belongs to a
        // price that is no longer on screen
        supersededHistory.complete(Unit)
        advanceUntilIdle()

        assertEquals(0.95, viewModel.state.value.quotes.single().rate)
        assertEquals(percentChange(0.90, 0.95), change(viewModel, "EUR")!!, 1e-9)
    }

    private fun change(viewModel: RatesViewModel, code: String): Double? =
        viewModel.state.value.quotes.first { it.code == code }.changePercent

    private fun percentChange(first: Double, last: Double): Double = (last - first) / first * 100.0
}
