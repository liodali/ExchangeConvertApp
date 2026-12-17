package dali.hamza.shared.domain.repository

import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.ExchangeRate
import dali.hamza.shared.domain.models.HistoricalRate
import dali.hamza.shared.domain.models.MyResponse
import dali.hamza.shared.domain.models.RateAlert
import dali.hamza.shared.domain.models.Transaction
import kotlinx.coroutines.flow.Flow

interface IRepository {
    /**
     * Get list of currencies (local catalog / database)
     */
    suspend fun getListCurrencies(): MyResponse<List<Currency>>

    /**
     * Re-sync localized currency display names for [lang] (BCP-47) from the
     * backend (CLDR). True when names changed and the list should reload.
     */
    suspend fun syncCurrencyNames(lang: String): Boolean

    /**
     * Save list of currencies to local database
     */
    suspend fun saveListCurrencies(): Flow<MyResponse<List<Currency>>>

    // ---- live rates -------------------------------------------------------
    // All of these read ONE shared hourly cache
    // (dali.hamza.shared.data.rates.RatesSnapshotStore): snapshots are kept
    // per base, simultaneous callers share a single fetch, a snapshot is
    // reused only until the backend's own source expiry, and a failed
    // refresh serves the previous snapshot marked `ExchangeRate.stale`.

    /**
     * Make sure a fresh snapshot of the stored base exists — fetched only
     * when the cached one is missing or expired.
     */
    suspend fun saveExchangeRatesOfCurrentCurrency()

    /**
     * Rates of the stored base currency from the shared cache, with [amount]
     * applied to each rate. An error only when nothing can be shown.
     */
    suspend fun getListRatesCurrencies(amount: Double): MyResponse<List<ExchangeRate>>

    /**
     * Rates for an explicit [base] (not the stored session base), from the
     * same shared cache — screens whose base differs from Home (Rates,
     * History) reuse what that base already fetched this hour.
     */
    suspend fun getRatesForBase(base: String): MyResponse<List<ExchangeRate>>

    /**
     * Live rate for ONE explicit pair (`/latest?base=[base]&symbol=[symbol]`).
     * Metals need the symbol-filtered call so the backend's all-fiat USD
     * pivot applies to the requested target (plans/gold-section.md §4) — a
     * full-base fetch returns only directly-quoted fiats.
     *
     * [MyResponse.Empty] means the pair is quotable nowhere (e.g. a
     * non-quotable fiat or an asset-as-display-base) — distinct from
     * [MyResponse.Error] (transport/backend failure), so callers can fall
     * back to an explicitly labeled USD quote instead of showing stale data.
     */
    suspend fun getLiveRateForPair(base: String, symbol: String): MyResponse<Double> =
        when (val rates = getRatesForBase(base)) {
            is MyResponse.Success ->
                rates.data.firstOrNull { it.name == symbol }
                    ?.let { MyResponse.Success(it.rate) }
                    ?: MyResponse.Empty
            is MyResponse.Empty -> MyResponse.Empty
            is MyResponse.Error -> MyResponse.Error(rates.error)
        }

    /**
     * Get current selected currency (ISO code)
     */
    suspend fun getCurrentCurrency(): String

    /**
     * Set current selected currency (ISO code)
     */
    suspend fun setCurrentCurrency(value: String)

    /**
     * Manual refresh. It follows the same policy as every screen: a snapshot
     * that is still fresh is kept, an expired one is fetched again.
     */
    suspend fun refreshExchangeRates()

    /**
     * Profile display name (top bar) — additive, for the Account phase.
     */
    suspend fun getUsername(): String = ""

    /**
     * Daily historical series for a pair (Phase 4 — History cluster).
     * [from]/[to] are ISO dates `yyyy-MM-dd`; points are sorted by date.
     */
    suspend fun getHistoricalRates(
        base: String,
        symbol: String,
        from: String,
        to: String,
    ): MyResponse<List<HistoricalRate>>

    /**
     * Daily historical series for several symbols at once (rates grid deltas).
     * The backend accepts a comma-joined `symbol` list; results are keyed by
     * symbol, each series sorted by date.
     */
    suspend fun getHistoricalRates(
        base: String,
        symbols: List<String>,
        from: String,
        to: String,
    ): MyResponse<Map<String, List<HistoricalRate>>>

    /**
     * All recorded conversion transactions, newest first.
     */
    suspend fun getTransactions(): List<Transaction>

    /**
     * Record a conversion transaction (single call from the
     * `SharedViewModel.convert()` success path).
     */
    suspend fun recordTransaction(transaction: Transaction)

    /**
     * Remove all recorded transactions (guest-mode "Clear Local Ledger").
     */
    suspend fun clearTransactions()

    /**
     * All configured rate alerts (local notifications), newest first.
     */
    suspend fun getRateAlerts(): List<RateAlert>

    /**
     * Enabled rate alerts only — the alert engine's working set.
     */
    suspend fun getEnabledRateAlerts(): List<RateAlert>

    /**
     * Create a rate alert. Fails when the free-tier cap
     * ([RateAlert.maxAlertsForTier]) is reached or the pair is already
     * tracked.
     */
    suspend fun addRateAlert(alert: RateAlert): Result<RateAlert>

    suspend fun removeRateAlert(id: Long)

    suspend fun setRateAlertEnabled(id: Long, enabled: Boolean)

    /**
     * Persist the engine's evaluation state (observed rate + throttle
     * timestamp) for one alert.
     */
    suspend fun updateRateAlertState(id: Long, lastRate: Double?, lastNotifiedAt: Long)

    // ---- server-push alerts (Phase 2, plans/server-push-alerts.md) ---------
    // Evaluated on the exchange-api backend, delivered via FCM. An alert
    // lives in exactly one place: these rows never enter the local table.

    /**
     * Server alerts under the current session. Empty when the session is
     * unavailable (offline first launch) — best effort, never throws.
     */
    suspend fun getServerRateAlerts(): List<RateAlert>

    /**
     * Create a server-evaluated alert. Fails with
     * [dali.hamza.shared.domain.models.RateAlert.DUPLICATE_MESSAGE] /
     * `SERVER_LIMIT_MESSAGE` / `SERVER_UNAVAILABLE_MESSAGE`.
     */
    suspend fun addServerRateAlert(alert: RateAlert): Result<RateAlert>

    suspend fun removeServerRateAlert(id: Long)

    suspend fun setServerRateAlertEnabled(id: Long, enabled: Boolean)
}
