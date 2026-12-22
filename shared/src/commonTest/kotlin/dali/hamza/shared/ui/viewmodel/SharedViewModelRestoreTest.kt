package dali.hamza.shared.ui.viewmodel

import dali.hamza.shared.common.MetalPricing
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.domain.models.ExchangeRate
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
import kotlin.test.assertNull

/**
 * The Convert screen keeps its own pair + typed amount across an app
 * restart: whatever the user was converting comes back when they return,
 * instead of resetting to USD/EUR and an empty field.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedViewModelRestoreTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class FakeConverterStorage : ISessionStorage {
        var pair: String? = null
        var amount: String? = null
        var unit: String? = null

        override fun getCurrency(): String = "EUR"
        override fun setCurrency(value: String) {}
        override fun getLastUpdate(): Long = 0L
        override fun setLastUpdate(timestamp: Long) {}
        override fun setUsername(value: String) {}

        override fun getConverterPair(): String? = pair
        override fun setConverterPair(value: String) { pair = value }
        override fun getConverterAmount(): String? = amount
        override fun setConverterAmount(value: String?) { amount = value }
        override fun getConverterFromUnit(): String? = unit
        override fun setConverterFromUnit(value: String?) { unit = value }
    }

    private fun rate(code: String, value: Double) = ExchangeRate(code, value, value, 0L)

    @Test
    fun selectionAndAmountSurviveARestart() = runTest(dispatcher) {
        val repository = FakeRepository().apply {
            liveRates = listOf(rate("USD", 1.2), rate("EUR", 0.9), rate("GBP", 0.8))
        }
        val storage = FakeConverterStorage()
        val viewModel = SharedViewModel(repository, storage)
        advanceUntilIdle()

        viewModel.selectFromCurrency(CurrenciesCatalog.byCode("GBP")!!)
        viewModel.selectToCurrency(CurrenciesCatalog.byCode("USD")!!)
        viewModel.onAmountChange("100 + 200")
        assertEquals("GBP/USD", storage.pair)
        assertEquals("100+200", storage.amount)

        // close and reopen: the same storage, a fresh view model
        val restarted = SharedViewModel(repository, storage)
        advanceUntilIdle()
        assertEquals("GBP", restarted.state.value.fromCurrency?.name)
        assertEquals("USD", restarted.state.value.toCurrency?.name)
        assertEquals("100+200", restarted.state.value.amount)
        assertNull(restarted.state.value.fromUnit)
    }

    @Test
    fun aMetalFromRestoresItsStoredUnitOrTheDefault() = runTest(dispatcher) {
        val repository = FakeRepository().apply {
            liveRates = listOf(rate("USD", 2400.0), rate("EUR", 2200.0))
        }
        val storage = FakeConverterStorage().apply {
            pair = "XAU/EUR"
            amount = "5"
        }
        val restarted = SharedViewModel(repository, storage)
        advanceUntilIdle()
        assertEquals("XAU", restarted.state.value.fromCurrency?.name)
        assertEquals("EUR", restarted.state.value.toCurrency?.name)
        assertEquals("5", restarted.state.value.amount)
        // no unit stored: the per-metal default (grams for gold) applies
        assertEquals(MetalPricing.GoldUnit.GRAM, restarted.state.value.fromUnit)

        // a stored unit comes back as it was picked
        storage.unit = MetalPricing.GoldUnit.TROY_OUNCE.name
        val ounceUser = SharedViewModel(repository, storage)
        advanceUntilIdle()
        assertEquals(MetalPricing.GoldUnit.TROY_OUNCE, ounceUser.state.value.fromUnit)
    }

    @Test
    fun unknownOrSelfPairsFallBackToTheDefaults() = runTest(dispatcher) {
        val repository = FakeRepository().apply {
            liveRates = listOf(rate("USD", 1.2), rate("EUR", 0.9))
        }
        val storage = FakeConverterStorage().apply { pair = "ZZZ/ZZZ" }
        val restarted = SharedViewModel(repository, storage)
        advanceUntilIdle()
        assertEquals("USD", restarted.state.value.fromCurrency?.name)
        assertEquals("EUR", restarted.state.value.toCurrency?.name)
    }

    @Test
    fun clearingTheAmountForgetsTheStoredOne() = runTest(dispatcher) {
        val repository = FakeRepository().apply {
            liveRates = listOf(rate("USD", 1.2), rate("EUR", 0.9))
        }
        val storage = FakeConverterStorage()
        val viewModel = SharedViewModel(repository, storage)
        advanceUntilIdle()

        viewModel.onAmountChange("42")
        assertEquals("42", storage.amount)
        viewModel.onAmountChange("")
        assertNull(storage.amount)
    }
}
