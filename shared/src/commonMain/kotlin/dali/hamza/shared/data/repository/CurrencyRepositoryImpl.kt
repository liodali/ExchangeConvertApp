package dali.hamza.shared.data.repository

import dali.hamza.shared.common.DateUtils
import dali.hamza.shared.data.rates.FetchedRates
import dali.hamza.shared.data.rates.RatesSnapshotStore
import dali.hamza.shared.data.rates.ServedRates
import dali.hamza.shared.data.rates.SqlDelightRatesSnapshotStorage
import dali.hamza.shared.platform.HttpTelemetryEvent
import dali.hamza.shared.platform.reportHttpTelemetry
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.network.AlertsApiError
import dali.hamza.shared.data.network.CurrencyApi
import dali.hamza.shared.data.network.RateAlertsApi
import dali.hamza.shared.data.network.models.AlertDataAPI
import dali.hamza.shared.data.session.PushSessionManager
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.database.AppDatabase
import dali.hamza.shared.domain.models.AlertServiceUnavailableException
import dali.hamza.shared.domain.models.AlertSource
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.models.DataTier
import dali.hamza.shared.domain.models.ExchangeRate
import dali.hamza.shared.domain.models.HistoricalRate
import dali.hamza.shared.domain.models.MyResponse
import dali.hamza.shared.domain.models.RateAlert
import dali.hamza.shared.domain.models.RateAlertMode
import dali.hamza.shared.domain.models.Transaction
import dali.hamza.shared.domain.repository.IRepository
import dali.hamza.shared.platform.currentEpochMillis
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val TAG = "CurrencyRepository"

class CurrencyRepositoryImpl(
    private val currencyApi: CurrencyApi,
    private val database: AppDatabase,
    private val sessionStorage: ISessionStorage,
    private val alertsApi: RateAlertsApi,
    private val sessionManager: PushSessionManager,
) : IRepository {

    /**
     * The app's one hourly rates cache. It lives here because this
     * repository is a singleton: Home, Rates, History and the manual refresh
     * all read the same per-base snapshots and share the same in-flight
     * fetches. Nothing else may call `/latest` for a full base snapshot.
     */
    private val snapshotStore = RatesSnapshotStore(
        storage = SqlDelightRatesSnapshotStorage(database),
        fetch = { base -> fetchRates(base) },
        tier = { sessionStorage.getDataTier() },
        now = { currentEpochMillis() },
    )

    override suspend fun getListCurrencies(): MyResponse<List<Currency>> =
        withContext(Dispatchers.Default) {
            val stored = database.currenciesQueries
                .selectCurrencies()
                .executeAsList()
                .map { Currency(name = it.name, fullCountryName = it.fullCountryName) }
            if (stored.isEmpty()) {
                // fresh install: seed the table straight from the static
                // catalog (persist — do not rely on the in-memory fallback)
                CurrenciesCatalog.currencies.forEach { currency ->
                    database.currenciesQueries.insertCurrency(
                        name = currency.name,
                        fullCountryName = currency.fullCountryName,
                    )
                }
                MyResponse.Success(CurrenciesCatalog.currencies)
            } else {
                // self-heal: the static catalog can grow after an install
                // (metals v3 added XPT/XPD) — the seeded table must follow,
                // or pickers silently drop the new codes
                val known = stored.map { it.name }.toSet()
                val missing = CurrenciesCatalog.currencies.filter { it.name !in known }
                if (missing.isNotEmpty()) {
                    missing.forEach { currency ->
                        database.currenciesQueries.insertCurrency(
                            name = currency.name,
                            fullCountryName = currency.fullCountryName,
                        )
                    }
                    MyResponse.Success(stored + missing)
                } else {
                    MyResponse.Success(stored)
                }
            }
        }

    override suspend fun saveListCurrencies(): Flow<MyResponse<List<Currency>>> =
        flow {
            CurrenciesCatalog.currencies.forEach { currency ->
                database.currenciesQueries.insertCurrency(
                    name = currency.name,
                    fullCountryName = currency.fullCountryName
                )
            }
            emit(MyResponse.Success(CurrenciesCatalog.currencies))
        }.flowOn(Dispatchers.Default)

    /**
     * Re-sync currency display names from the backend for [lang] (BCP-47 —
     * server uses CLDR). Seeds the bundled catalog first on a fresh install
     * (the table starts empty), then only rewrites rows whose name actually
     * changed. Returns true when the caller should reload the list.
     * Offline/unreachable: returns false, names stay as stored.
     */
    override suspend fun syncCurrencyNames(lang: String): Boolean =
        withContext(Dispatchers.Default) {
            if (lang.isBlank()) return@withContext false
            val response = currencyApi.getCurrencies(lang).getOrNull()
                ?: return@withContext false
            val stored = database.currenciesQueries
                .selectCurrencies()
                .executeAsList()
                .map { it.name to it.fullCountryName }
                .toMap()
                .ifEmpty {
                    // fresh install (nothing seeds the table today): write
                    // the supported set from the bundled catalog so the
                    // localized names have rows to land on
                    database.currenciesQueries.transaction {
                        CurrenciesCatalog.currencies.forEach { currency ->
                            database.currenciesQueries.insertCurrency(
                                currency.name,
                                currency.fullCountryName,
                            )
                        }
                    }
                    CurrenciesCatalog.currencies.associate { it.name to it.fullCountryName }
                }
            var changed = false
            database.currenciesQueries.transaction {
                response.forEach { entry ->
                    val code = entry.currency?.trim()?.uppercase() ?: return@forEach
                    val displayName = entry.name?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
                    // localize the supported set only — never grow the
                    // catalog from the server's (larger) list
                    if (code in stored && stored[code] != displayName) {
                        database.currenciesQueries.insertCurrency(code, displayName)
                        changed = true
                    }
                }
            }
            changed
        }

    override suspend fun saveExchangeRatesOfCurrentCurrency() = withContext(Dispatchers.Default) {
        snapshotStore.rates(sessionStorage.getCurrency())
        Unit
    }

    override suspend fun getListRatesCurrencies(amount: Double): MyResponse<List<ExchangeRate>> =
        withContext(Dispatchers.Default) {
            val base = sessionStorage.getCurrency()
            snapshotStore.rates(base)
                ?.let { stored -> MyResponse.Success(toExchangeRates(stored, amount)) }
                ?: MyResponse.Error("Rates unavailable for $base")
        }

    override suspend fun getCurrentCurrency(): String =
        withContext(Dispatchers.Default) { sessionStorage.getCurrency() }

    override suspend fun getUsername(): String =
        withContext(Dispatchers.Default) { sessionStorage.getUsername() }

    override suspend fun setCurrentCurrency(value: String) = withContext(Dispatchers.Default) {
        if (sessionStorage.getCurrency() != value) {
            sessionStorage.setCurrency(value)
        }
        // no cache reset: every base keeps its own snapshot and expiry, so
        // switching back to a base seen this hour reuses what it fetched
        Unit
    }

    /** Manual refresh — the same policy as every screen, never a bypass. */
    override suspend fun refreshExchangeRates() = saveExchangeRatesOfCurrentCurrency()

    /**
     * Rates for an EXPLICIT base (not the stored session base). Used by
     * screens whose base may differ from Home's: Rates and History. Served
     * from the shared hourly cache exactly like Home's own base.
     */
    override suspend fun getRatesForBase(base: String): MyResponse<List<ExchangeRate>> =
        withContext(Dispatchers.Default) {
            snapshotStore.rates(base)
                ?.let { stored -> MyResponse.Success(toExchangeRates(stored, amount = 1.0)) }
                ?: MyResponse.Error("Rates unavailable for $base")
        }

    /**
     * One `/latest` call for [base] — the only place a full base snapshot is
     * fetched. A success also advances the "last sync" clock shown on
     * Account; the backend's remaining source freshness travels with it.
     */
    private suspend fun fetchRates(base: String): Result<FetchedRates> {
        val started = kotlin.time.TimeSource.Monotonic.markNow()
        val response = currencyApi.getLiveRatesSnapshot(base)
        reportHttpTelemetry(
            HttpTelemetryEvent(
                operation = "latest",
                detail = base,
                durationMs = started.elapsedNow().inWholeMilliseconds,
                ok = response.isSuccess,
            ),
        )
        return response.mapCatching { live ->
            // exchange-api shape: rates keyed by quote code {"EUR": 0.88}.
            // The server "time" is a display string — the fetch time is stored.
            val rates = live.data.rates.orEmpty()
            if (rates.isNotEmpty()) sessionStorage.setLastUpdate(currentEpochMillis())
            FetchedRates(rates = rates, maxAgeMs = live.maxAgeMs)
        }
    }

    private fun toExchangeRates(stored: ServedRates, amount: Double): List<ExchangeRate> =
        stored.rates.map { (target, rate) ->
            ExchangeRate(
                name = target,
                rate = rate,
                calculatedAmount = amount * rate,
                time = stored.fetchedAt,
                stale = stored.stale,
            )
        }

    override suspend fun getLiveRateForPair(base: String, symbol: String): MyResponse<Double> =
        withContext(Dispatchers.Default) {
            val response = currencyApi.convert(from = base, to = symbol, amount = 1.0)
            when (val rate = response.getOrNull()) {
                null -> when (val exception = response.exceptionOrNull()) {
                    // transport/HTTP failure → caller shows stale/retry
                    null -> MyResponse.Empty // 2xx with no quote row → USD fallback
                    else -> MyResponse.Error(exception.message ?: "Rate unavailable for $base→$symbol")
                }
                else -> if (rate > 0.0 && rate.isFinite()) {
                    MyResponse.Success(rate)
                } else {
                    // zero/negative/NaN quotes are rejected, never displayed
                    MyResponse.Empty
                }
            }
        }

    // ---- historic-rate local cache (read-through) ------------------------
    // Historic daily rates are immutable: rows live in the HistoricRate
    // table (time = epoch-day) and only the missing date tail is fetched.
    // Per-process attempted-window set: a provider window that yielded
    // nothing new (e.g. metal weekends) must not refetch the IDENTICAL
    // window — but a wider range (1W → 3M) is a new window and fetches.

    /** ("base:symbol", fetchFrom-day, to-day) windows already attempted. */
    private val attemptedHistoryWindows = mutableSetOf<Triple<String, Long, Long>>()

    /** Stored series for [base]: symbol → (epoch-day → rate). */
    private fun storedHistory(base: String): Map<String, Map<Long, Double>> =
        database.currenciesQueries
            .selectHistoricRates(base)
            .executeAsList()
            .groupBy({ it.name }, { it.time to it.rate })
            .mapValues { (_, points) -> points.toMap() }

    private fun seriesOf(
        stored: Map<Long, Double>,
        fromDay: Long,
        toDay: Long,
    ): List<HistoricalRate> = stored
        .filterKeys { it in fromDay..toDay }
        .entries
        .sortedBy { it.key }
        .map { (day, rate) -> HistoricalRate(DateUtils.toIsoDate(day), rate) }

    override suspend fun getHistoricalRates(
        base: String,
        symbol: String,
        from: String,
        to: String,
    ): MyResponse<List<HistoricalRate>> = withContext(Dispatchers.Default) {
        val fromDay = DateUtils.epochDayOf(from)
        val toDay = DateUtils.epochDayOf(to)
        if (fromDay == null || toDay == null || fromDay > toDay) {
            return@withContext MyResponse.Error("Invalid history range")
        }
        val stored = storedHistory(base)[symbol].orEmpty()
        val fetchKey = "$base:$symbol"
        val missingFrom = (fromDay..toDay).firstOrNull { it !in stored }
        // fetch exactly the missing window; skip only an identical retry
        if (missingFrom != null &&
            attemptedHistoryWindows.add(Triple(fetchKey, missingFrom, toDay))
        ) {
            val started = kotlin.time.TimeSource.Monotonic.markNow()
            val response = currencyApi
                .getHistoricalSeries(
                    base,
                    symbol,
                    DateUtils.toIsoDate(missingFrom),
                    DateUtils.toIsoDate(toDay),
                )
            reportHttpTelemetry(
                HttpTelemetryEvent(
                    operation = "historic",
                    detail = "$base/$symbol ${DateUtils.toIsoDate(fromDay)}..${DateUtils.toIsoDate(toDay)}",
                    durationMs = started.elapsedNow().inWholeMilliseconds,
                    ok = response.isSuccess,
                    cachedDays = (missingFrom - fromDay).coerceAtLeast(0),
                    fetchedDays = toDay - missingFrom + 1,
                ),
            )
            response
                .onSuccess { dto ->
                    database.currenciesQueries.transaction {
                        dto.rates?.forEach { (date, symbols) ->
                            val rate = symbols[symbol]
                            val day = DateUtils.epochDayOf(date)
                            if (rate != null && day != null && day !in stored) {
                                database.currenciesQueries
                                    .insertHistoricRate(symbol, rate, day, base, 0.0)
                            }
                        }
                    }
                }
        }
        // re-read (merged) — offline failures simply serve the stored tail
        val merged = storedHistory(base)[symbol].orEmpty()
        val series = seriesOf(merged, fromDay, toDay)
        if (series.isEmpty()) {
            MyResponse.Error("No historical rates for $base/$symbol")
        } else {
            MyResponse.Success(series)
        }
    }

    override suspend fun getHistoricalRates(
        base: String,
        symbols: List<String>,
        from: String,
        to: String,
    ): MyResponse<Map<String, List<HistoricalRate>>> = withContext(Dispatchers.Default) {
        val fromDay = DateUtils.epochDayOf(from)
        val toDay = DateUtils.epochDayOf(to)
        if (fromDay == null || toDay == null || fromDay > toDay) {
            return@withContext MyResponse.Error("Invalid history range")
        }
        val stored = storedHistory(base)
        val fetchKey = "$base:*"
        val missingFrom = symbols
            .mapNotNull { symbol ->
                (fromDay..toDay).firstOrNull { it !in (stored[symbol] ?: emptyMap()) }
            }
            .minOrNull()
        // fetch exactly the missing window; skip only an identical retry
        if (missingFrom != null &&
            attemptedHistoryWindows.add(Triple(fetchKey, missingFrom, toDay))
        ) {
            val started = kotlin.time.TimeSource.Monotonic.markNow()
            val response = currencyApi
                .getHistoricalSeries(
                    base,
                    symbols.joinToString(","),
                    DateUtils.toIsoDate(missingFrom),
                    DateUtils.toIsoDate(toDay),
                )
            reportHttpTelemetry(
                HttpTelemetryEvent(
                    operation = "historic",
                    detail = "$base/${symbols.joinToString(",")} ${DateUtils.toIsoDate(fromDay)}..${DateUtils.toIsoDate(toDay)}",
                    durationMs = started.elapsedNow().inWholeMilliseconds,
                    ok = response.isSuccess,
                    cachedDays = (missingFrom - fromDay).coerceAtLeast(0),
                    fetchedDays = toDay - missingFrom + 1,
                ),
            )
            response
                .onSuccess { dto ->
                    database.currenciesQueries.transaction {
                        dto.rates?.forEach { (date, values) ->
                            val day = DateUtils.epochDayOf(date)
                            if (day != null) {
                                symbols.forEach { symbol ->
                                    val rate = values[symbol]
                                    if (rate != null && day !in (stored[symbol] ?: emptyMap())) {
                                        database.currenciesQueries
                                            .insertHistoricRate(symbol, rate, day, base, 0.0)
                                    }
                                }
                            }
                        }
                    }
                }
        }
        val merged = storedHistory(base)
        val series = symbols.mapNotNull { symbol ->
            merged[symbol]?.takeIf { it.isNotEmpty() }?.let { storedRates ->
                symbol to seriesOf(storedRates, fromDay, toDay)
            }
        }.toMap()
        if (series.isEmpty()) {
            MyResponse.Error("No historical rates for $base")
        } else {
            MyResponse.Success(series)
        }
    }

    override suspend fun getTransactions(): List<Transaction> =
        withContext(Dispatchers.Default) {
            database.transactionsQueries
                .selectTransactions()
                .executeAsList()
                .map { row ->
                    Transaction(
                        id = row.id,
                        base = row.base,
                        quote = row.quote,
                        amountBase = row.amountBase,
                        amountQuote = row.amountQuote,
                        rate = row.rate,
                        timestamp = row.timestamp,
                        direction = row.direction,
                    )
                }
        }

    override suspend fun recordTransaction(transaction: Transaction) =
        withContext(Dispatchers.Default) {
            database.transactionsQueries.transaction {
                database.transactionsQueries.insertTransaction(
                    base = transaction.base,
                    quote = transaction.quote,
                    amountBase = transaction.amountBase,
                    amountQuote = transaction.amountQuote,
                    rate = transaction.rate,
                    timestamp = transaction.timestamp,
                    direction = transaction.direction,
                )
            }
        }

    override suspend fun clearTransactions(): Unit = withContext(Dispatchers.Default) {
        database.transactionsQueries.deleteAllTransactions()
    }

    // ---- rate alerts (local notifications) -----------------------------

    override suspend fun getRateAlerts(): List<RateAlert> =
        withContext(Dispatchers.Default) {
            database.rateAlertsQueries.selectAlerts().executeAsList().map(::toRateAlert)
        }

    override suspend fun getEnabledRateAlerts(): List<RateAlert> =
        withContext(Dispatchers.Default) {
            database.rateAlertsQueries.selectEnabledAlerts().executeAsList().map(::toRateAlert)
        }

    override suspend fun addRateAlert(alert: RateAlert): Result<RateAlert> =
        withContext(Dispatchers.Default) {
            val existing = database.rateAlertsQueries.selectAlerts().executeAsList()
            if (existing.any { it.base == alert.base && it.quote == alert.quote }) {
                return@withContext Result.failure(IllegalStateException(RateAlert.DUPLICATE_MESSAGE))
            }
            val maxAlerts = RateAlert.maxAlertsForTier(sessionStorage.getDataTier())
            if (existing.size >= maxAlerts) {
                return@withContext Result.failure(IllegalStateException(RateAlert.LIMIT_MESSAGE))
            }
            val now = currentEpochMillis()
            database.rateAlertsQueries.insertAlert(
                base = alert.base,
                quote = alert.quote,
                mode = alert.mode.name,
                intervalMinutes = alert.intervalMinutes,
                thresholdPercent = alert.thresholdPercent,
                enabled = 1L,
                lastRate = null,
                // seeded with the creation time so a periodic alert waits a
                // full interval before its first notification
                lastNotifiedAt = now,
                createdAt = now,
            )
            val id = database.rateAlertsQueries.lastInsertRowId().executeAsOne()
            Result.success(
                alert.copy(id = id, enabled = true, lastNotifiedAt = now, createdAt = now)
            )
        }

    override suspend fun removeRateAlert(id: Long): Unit = withContext(Dispatchers.Default) {
        database.rateAlertsQueries.deleteAlert(id)
    }

    override suspend fun setRateAlertEnabled(id: Long, enabled: Boolean): Unit =
        withContext(Dispatchers.Default) {
            // boolean stored as 0/1 INTEGER (sqlite-3.25 dialect)
            database.rateAlertsQueries.updateAlertEnabled(if (enabled) 1L else 0L, id)
        }

    override suspend fun updateRateAlertState(
        id: Long,
        lastRate: Double?,
        lastNotifiedAt: Long,
    ): Unit = withContext(Dispatchers.Default) {
        database.rateAlertsQueries.updateAlertState(lastRate, lastNotifiedAt, id)
    }

    // ---- server-push alerts (Phase 2) ----------------------------------

    override suspend fun getServerRateAlerts(): List<RateAlert> =
        withContext(Dispatchers.Default) {
            sessionManager.withSession { bearer -> alertsApi.listAlerts(bearer) }
                .fold(
                    onSuccess = { list -> list.map(::toRateAlert) },
                    onFailure = { error ->
                        Napier.w(tag = TAG, throwable = error) { "server alert list failed" }
                        emptyList()
                    },
                )
        }

    override suspend fun addServerRateAlert(alert: RateAlert): Result<RateAlert> =
        withContext(Dispatchers.Default) {
            val serverAlerts = getServerRateAlerts()
            if (serverAlerts.any { it.base == alert.base && it.quote == alert.quote }) {
                return@withContext Result.failure(IllegalStateException(RateAlert.DUPLICATE_MESSAGE))
            }
            if (serverAlerts.size >= RateAlert.maxServerAlertsForTier(sessionStorage.getDataTier())) {
                return@withContext Result.failure(IllegalStateException(RateAlert.SERVER_LIMIT_MESSAGE))
            }
            sessionManager.withSession { bearer ->
                alertsApi.createAlert(
                    bearerToken = bearer,
                    base = alert.base,
                    quote = alert.quote,
                    mode = alert.mode,
                    intervalMinutes = alert.intervalMinutes,
                    thresholdPercent = alert.thresholdPercent,
                )
            }.mapCatching { dto -> toRateAlert(dto) }.recoverCatching { error ->
                throw when (error) {
                    is AlertsApiError -> IllegalStateException(
                        when (error.errorCode) {
                            AlertsApiError.CODE_DUPLICATE -> RateAlert.DUPLICATE_MESSAGE
                            AlertsApiError.CODE_ALERT_CAP -> RateAlert.SERVER_LIMIT_MESSAGE
                            else -> error.message
                        }
                    )
                    // transport-level failure (offline, DNS, timeout, no
                    // session) — lets callers fall back to a local alert
                    // instead of dead-ending
                    else -> AlertServiceUnavailableException()
                }
            }
        }

    override suspend fun removeServerRateAlert(id: Long): Unit =
        withContext(Dispatchers.Default) {
            sessionManager.withSession { bearer -> alertsApi.deleteAlert(bearer, id) }
                .onFailure { error ->
                    Napier.w(tag = TAG, throwable = error) { "server alert delete failed (id=$id)" }
                }
            Unit
        }

    override suspend fun setServerRateAlertEnabled(id: Long, enabled: Boolean): Unit =
        withContext(Dispatchers.Default) {
            sessionManager.withSession { bearer -> alertsApi.updateAlert(bearer, id, enabled = enabled) }
                .onFailure { error ->
                    Napier.w(tag = TAG, throwable = error) { "server alert toggle failed (id=$id)" }
                }
            Unit
        }

    private fun toRateAlert(dto: AlertDataAPI): RateAlert = RateAlert(
        id = dto.id,
        base = dto.base,
        quote = dto.quote,
        mode = runCatching { RateAlertMode.valueOf(dto.mode) }
            .getOrDefault(RateAlertMode.PERIODIC),
        intervalMinutes = dto.intervalMinutes,
        thresholdPercent = dto.thresholdPercent,
        enabled = dto.enabled,
        lastRate = dto.lastRate,
        lastNotifiedAt = dto.lastNotifiedAt,
        createdAt = dto.createdAt,
        source = AlertSource.SERVER,
    )

    private fun toRateAlert(
        row: dali.hamza.shared.database.RateAlert,
    ): RateAlert = RateAlert(
        id = row.id,
        base = row.base,
        quote = row.quote,
        mode = runCatching { RateAlertMode.valueOf(row.mode) }
            .getOrDefault(RateAlertMode.PERIODIC),
        intervalMinutes = row.intervalMinutes,
        thresholdPercent = row.thresholdPercent,
        enabled = row.enabled != 0L,
        lastRate = row.lastRate,
        lastNotifiedAt = row.lastNotifiedAt,
        createdAt = row.createdAt,
    )

    companion object {
        /**
         * Longest time a rates snapshot may be reused per data tier — guests
         * hourly, Sovereign (login, coming soon) every 30 minutes — before
         * the backend's own source expiry shortens it. The policy itself
         * lives in [RatesSnapshotStore].
         */
        fun refreshIntervalMs(tier: DataTier): Long = RatesSnapshotStore.intervalMs(tier)
    }
}
