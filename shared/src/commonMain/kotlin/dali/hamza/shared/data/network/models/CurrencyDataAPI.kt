package dali.hamza.shared.data.network.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One `/currencies` entry (our exchange-api backend):
 * `currency` is the ISO code, `name` the (optionally localized) display name.
 */
@Serializable
data class CurrencyNameDataAPI(
    @SerialName("currency") val currency: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("type") val type: String? = null,
)

/**
 * DTOs for the exchangerate.host API (currencylayer-compatible endpoints):
 * GET /live?source=BASE, GET /convert, GET /historical?date=...
 * All requests require an `access_key` query parameter.
 */
@Serializable
data class LatestRatesDataAPI(
    /** base currency ISO code, e.g. "USD" */
    @SerialName("base") val base: String? = null,
    /** server timestamp (free-form string; display only) */
    @SerialName("time") val time: String? = null,
    /** rates keyed by quote ISO code: {"EUR": 0.88, ...} — for convert()
     *  requests with amount, the value already includes the amount */
    @SerialName("rates") val rates: Map<String, Double>? = null,
)

/**
 * One `/latest` response as a whole: the payload plus the freshness the
 * backend attached to it in a response header (never part of the JSON body).
 *
 * [maxAgeMs] is how long the backend's contributing provider snapshot stays
 * fresh, measured on the SERVER's clock when it answered — a duration, so a
 * wrong device clock cannot stretch it. Null means the backend did not say.
 */
data class LiveRates(
    val data: LatestRatesDataAPI,
    val maxAgeMs: Long?,
)

/**
 * GET /historic?base=&symbol=&from=&to= — daily series for one pair.
 * `rates` is keyed by ISO date: {"2026-09-02": {"USD": 0.3435}, ...}
 */
@Serializable
data class HistoricSeriesDataAPI(
    @SerialName("base") val base: String? = null,
    @SerialName("time") val time: String? = null,
    @SerialName("rates") val rates: Map<String, Map<String, Double>>? = null,
)

// ---------------------------------------------------------------------------
// Legacy exchangerate.host DTOs (currencylayer-compatible). The /live and
// /convert flows now use LatestRatesDataAPI against our own exchange-api
// backend; the historical DTO stays until Phase 4 migrates /historic.
// ---------------------------------------------------------------------------

@Serializable
data class ApiError(
    @SerialName("code") val code: Int? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("info") val info: String? = null,
) {
    fun message(): String = info ?: type ?: "Unknown API error"
}

@Serializable
data class LiveRatesDataAPI(
    @SerialName("success") val success: Boolean? = null,
    @SerialName("timestamp") val timestamp: Long? = null,
    @SerialName("source") val source: String? = null,
    @SerialName("quotes") val quotes: Map<String, Double>? = null,
    @SerialName("error") val error: ApiError? = null,
)

@Serializable
data class ConvertQuery(
    @SerialName("from") val from: String,
    @SerialName("to") val to: String,
    @SerialName("amount") val amount: Double,
)

@Serializable
data class ConvertInfo(
    @SerialName("timestamp") val timestamp: Long? = null,
    @SerialName("quote") val quote: Double? = null,
)

@Serializable
data class ConvertDataAPI(
    @SerialName("success") val success: Boolean? = null,
    @SerialName("query") val query: ConvertQuery? = null,
    @SerialName("info") val info: ConvertInfo? = null,
    @SerialName("result") val result: Double? = null,
    @SerialName("error") val error: ApiError? = null,
)

@Serializable
data class HistoricRatesDataAPI(
    @SerialName("success") val success: Boolean? = null,
    @SerialName("historical") val historical: Boolean? = null,
    @SerialName("date") val date: String? = null,
    @SerialName("source") val source: String? = null,
    @SerialName("quotes") val quotes: Map<String, Double>? = null,
    @SerialName("error") val error: ApiError? = null,
)
