package dali.hamza.shared.ui.viewmodel

import dali.hamza.shared.domain.models.ExchangeRate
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
}
