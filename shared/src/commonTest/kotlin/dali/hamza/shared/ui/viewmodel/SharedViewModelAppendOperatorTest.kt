package dali.hamza.shared.ui.viewmodel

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
 * The + − × ÷ row under the converter's amount field: taps append an
 * operator without stacking them, a leading one is only allowed as a minus,
 * and every append lands in the persisted amount too.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedViewModelAppendOperatorTest {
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

    private fun viewModelWith(storage: FakeConverterStorage): SharedViewModel {
        val repository = FakeRepository().apply {
            liveRates = listOf(ExchangeRate("USD", 1.2, 1.2, 0L))
        }
        return SharedViewModel(repository, storage)
    }

    @Test
    fun anOperatorAppendsToTheTypedNumber() = runTest(dispatcher) {
        val storage = FakeConverterStorage()
        val viewModel = viewModelWith(storage)
        advanceUntilIdle()
        viewModel.onAmountChange("100")
        viewModel.appendOperator('+')
        assertEquals("100+", viewModel.state.value.amount)
        assertEquals("100+", storage.amount)
    }

    @Test
    fun aTrailingOperatorIsReplacedNotStacked() = runTest(dispatcher) {
        val storage = FakeConverterStorage()
        val viewModel = viewModelWith(storage)
        advanceUntilIdle()
        viewModel.onAmountChange("100")
        viewModel.appendOperator('+')
        viewModel.appendOperator('+')
        assertEquals("100+", viewModel.state.value.amount)
        viewModel.appendOperator('*')
        assertEquals("100*", viewModel.state.value.amount)
    }

    @Test
    fun aLeadingOperatorIsOnlyAMinus() = runTest(dispatcher) {
        val storage = FakeConverterStorage()
        val viewModel = viewModelWith(storage)
        advanceUntilIdle()
        viewModel.appendOperator('+')
        assertEquals("", viewModel.state.value.amount)
        viewModel.appendOperator('-')
        assertEquals("-", viewModel.state.value.amount)
        assertEquals("-", storage.amount) // kept; it evaluates to null until completed
    }

    @Test
    fun afterAnOpenParenthesisOnlyAMinusMayFollow() = runTest(dispatcher) {
        val storage = FakeConverterStorage()
        val viewModel = viewModelWith(storage)
        advanceUntilIdle()
        viewModel.onAmountChange("(")
        viewModel.appendOperator('+') // ignored right after "("
        assertEquals("(", viewModel.state.value.amount)
        viewModel.appendOperator('-') // a minus is allowed
        assertEquals("(-", viewModel.state.value.amount)
        viewModel.onAmountChange("(-5")
        viewModel.appendOperator('*')
        assertEquals("(-5*", viewModel.state.value.amount)
        viewModel.onAmountChange("5(")
        viewModel.appendOperator('*') // ignored right after "("
        assertEquals("5(", viewModel.state.value.amount)
    }

    @Test
    fun theCompleteCalculationIsTypedByKeypadAndEvaluates() = runTest(dispatcher) {
        val storage = FakeConverterStorage()
        val repository = FakeRepository().apply {
            liveRates = listOf(ExchangeRate("EUR", 0.9, 0.9, 0L), ExchangeRate("USD", 1.2, 1.2, 0L))
        }
        val viewModel = SharedViewModel(repository, storage)
        advanceUntilIdle()
        viewModel.onAmountChange("100")
        viewModel.appendOperator('+')
        viewModel.onAmountChange("100+200")
        viewModel.appendOperator('*')
        viewModel.onAmountChange("100+200*2")
        // default pair USD→EUR with the EUR-quoted table: 500 × (1/1.2)
        assertEquals(500.0 / 1.2, viewModel.state.value.convertedAmount!!, 1e-9)
    }
}
