package dali.hamza.shared.domain.models

import kotlinx.serialization.Serializable

@Serializable
data class Currency(
    val name: String,
    val fullCountryName: String
)

data class ExchangeRate(
    val name: String,
    val calculatedAmount: Double,
    val rate: Double,
    val time: Long, // Using Long timestamp for KMP compatibility
    /**
     * True when this quote comes from a stored snapshot that has EXPIRED and
     * could not be refreshed (backend unreachable). The price is real but
     * may be old — screens say so instead of hiding it.
     */
    val stale: Boolean = false,
)

data class CurrencyRate(
    val name: String,
    val rate: Double,
    val time: Long, // Using Long timestamp for KMP compatibility
)
