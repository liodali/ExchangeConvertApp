package dali.hamza.shared.ui.viewmodel

import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.common.nowMillis
import dali.hamza.shared.data.favourites.FavouritePair
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.MyResponse
import dali.hamza.shared.domain.repository.IRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One quote row on Rates: [rate] units of [code] per 1 unit of the base. */
data class RatesQuote(
    val code: String,
    /** Localised display name when the catalog has one; the code otherwise. */
    val name: String,
    val rate: Double,
    /** Day-over-day change in percent from the daily series; null when unknown. */
    val changePercent: Double?,
    val isFavourite: Boolean,
)

data class RatesUiState(
    val base: String = RatesViewModel.DEFAULT_BASE,
    val quotes: List<RatesQuote> = emptyList(),
    val isLoading: Boolean = false,
    /** Nothing can be shown for this base: the load failed with no cached rows. */
    val error: Boolean = false,
    /** Rows of an earlier successful load are shown, but the latest refresh failed. */
    val isStale: Boolean = false,
) {
    val hasQuotes: Boolean get() = quotes.isNotEmpty()
}

/**
 * State holder for the Rates root (Option C): comparison quotes for an
 * EXPLICIT base.
 *
 * Read-only by contract. Selecting a base here never writes the stored market
 * base, never touches the converter pair, and nothing in this class records a
 * conversion — browsing rates must not create history.
 */
class RatesViewModel(private val repository: IRepository) {

    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Cancels the in-flight load so a base switch cannot race an older one. */
    private var loadJob: Job? = null

    /** Pair keys ("BASE/QUOTE") currently favourited — direction matters. */
    private var favourites: Set<String> = emptySet()
    private var names: Map<String, String> = emptyMap()

    private val _state = MutableStateFlow(RatesUiState())
    val state: StateFlow<RatesUiState> = _state.asStateFlow()

    /**
     * Favourites as explicit pairs. A row is favourite when ITS pair (this
     * screen's selected base + the quote) is in the set — switching the base
     * must never leak a favourite from another base.
     */
    fun setFavourites(pairs: List<FavouritePair>) {
        val next = pairs.map { it.key }.toSet()
        if (next == favourites) return
        favourites = next
        rebind()
    }

    /**
     * Star toggle from a quote row. This ViewModel stays storage-free: it
     * resolves the EXPLICIT pair from its own selected base (never Home's
     * market base) and hands the requested next state to [onResult] — the
     * shell wires that to the favourites repository. Browsing still never
     * writes the market base or the converter pair.
     */
    fun toggleFavourite(quote: RatesQuote, onResult: (FavouritePair, Boolean) -> Unit) {
        onResult(FavouritePair(_state.value.base, quote.code), !quote.isFavourite)
    }

    /** Localised display names from the shared catalog. */
    fun setCurrencyNames(currencies: List<Currency>) {
        val next = currencies.associate { it.name to it.fullCountryName }
        if (next == names) return
        names = next
        rebind()
    }

    /**
     * Screen entry. Seeds the base from the stored market base and makes sure
     * quotes are on their way.
     *
     * [selectBase] is deliberately a no-op for the current base (tapping the
     * already-selected entry in the picker must not refetch), so it cannot be
     * used here: a default install stores USD, the screen also starts on USD,
     * and nothing would ever load. Re-entering with rows already on screen
     * keeps them instead of refetching.
     */
    fun start(code: String) {
        if (code != _state.value.base) {
            selectBase(code)
            return
        }
        if (!_state.value.hasQuotes && !_state.value.isLoading) load()
    }

    /** Browse quotes for another base. Local to this screen — never persisted. */
    fun selectBase(code: String) {
        if (code == _state.value.base) return
        _state.update { it.copy(base = code, quotes = emptyList(), error = false, isStale = false) }
        load()
    }

    fun refresh() = load()

    private fun rebind() {
        val currentFavourites = favourites
        val currentNames = names
        _state.update { state ->
            val base = state.base
            state.copy(
                quotes = state.quotes.map { quote ->
                    quote.copy(
                        isFavourite = "$base/${quote.code}" in currentFavourites,
                        name = currentNames[quote.code] ?: quote.code,
                    )
                },
            )
        }
    }

    private fun load() {
        val base = _state.value.base
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true) }
        loadJob = viewModelScope.launch {
            val currentFavourites = favourites
            val currentNames = names
            val response = repository.getRatesForBase(base)
            when (response) {
                is MyResponse.Success -> {
                    val rows = response.data
                    val deltas = deltas(base, rows.map { it.name })
                    val quotes = rows
                        .filter { it.name != base && it.rate > 0.0 }
                        .map { row ->
                            RatesQuote(
                                code = row.name,
                                name = currentNames[row.name] ?: row.name,
                                rate = row.rate,
                                changePercent = deltas[row.name],
                                isFavourite = "$base/${row.name}" in currentFavourites,
                            )
                        }
                    _state.update {
                        it.copy(quotes = quotes, isLoading = false, error = quotes.isEmpty(), isStale = false)
                    }
                }

                // failed or empty: keep showing what the last good load gave us
                else -> _state.update {
                    it.copy(isLoading = false, error = !it.hasQuotes, isStale = it.hasQuotes)
                }
            }
        }
    }

    /**
     * Day-over-day % change per symbol: yesterday → the latest point of the
     * daily series. Decoration only — a missing delta never blocks the list.
     */
    private suspend fun deltas(base: String, symbols: List<String>): Map<String, Double> {
        if (symbols.isEmpty()) return emptyMap()
        val today = DateUtils.epochDayOf(nowMillis())
        val from = DateUtils.toIsoDate(today - 2)
        val to = DateUtils.toIsoDate(today)
        // the whole fiat list — one batched historic call (Frankfurter), so
        // the marquee pairs (EUR/GBP/MAD…) beyond the first 30 alphabetical
        // codes still get their day change
        val response = repository.getHistoricalRates(base, symbols, from, to)
        return when (response) {
            is MyResponse.Success -> response.data.mapNotNull { (symbol, series) ->
                val first = series.firstOrNull()?.rate ?: return@mapNotNull null
                val last = series.lastOrNull()?.rate ?: return@mapNotNull null
                if (first == 0.0) null else symbol to (last - first) / first * 100.0
            }.toMap()

            else -> emptyMap()
        }
    }

    companion object {
        const val DEFAULT_BASE = "USD"
    }
}
