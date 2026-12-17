package dali.hamza.shared.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * `/latest` carries the backend's REMAINING source freshness in a response
 * header (exchange-api `X-Rates-Max-Age`, whole seconds). It rides next to
 * the payload so the shared rates cache can honour the source expiry instead
 * of starting a fresh hour on receipt.
 */
class CurrencyApiFreshnessTest {

    private fun responding(maxAgeHeader: String?): HttpClient {
        val engine = MockEngine {
            val headers = mutableListOf<Pair<String, List<String>>>(
                HttpHeaders.ContentType to listOf(ContentType.Application.Json.toString()),
            )
            if (maxAgeHeader != null) headers += RATES_MAX_AGE to listOf(maxAgeHeader)
            respond(
                """{"base":"USD","time":"now","rates":{"EUR":0.9}}""",
                HttpStatusCode.OK,
                headersOf(*headers.toTypedArray()),
            )
        }
        return HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
        }
    }

    @Test
    fun remainingSourceFreshnessRidesWithThePayload() = runTest {
        val response = CurrencyApi(responding("781")).getLiveRatesSnapshot("USD").getOrThrow()

        assertEquals(781_000L, response.maxAgeMs)
        assertEquals(0.9, response.data.rates?.get("EUR"))
    }

    @Test
    fun noHeaderMeansTheBackendDidNotSay() = runTest {
        val response = CurrencyApi(responding(null)).getLiveRatesSnapshot("USD").getOrThrow()

        assertNull(response.maxAgeMs)
    }

    @Test
    fun valuesThatCarryNoInformationAreIgnored() = runTest {
        for (value in listOf("0", "-5", "soon", "3600.9")) {
            val response = CurrencyApi(responding(value)).getLiveRatesSnapshot("USD").getOrThrow()

            assertNull(response.maxAgeMs, "header value '$value' must not become a freshness claim")
        }
    }

    @Test
    fun thePlainRatesCallStillReturnsThePayload() = runTest {
        val rates = CurrencyApi(responding("781")).getLiveRates("USD").getOrThrow()

        assertEquals("USD", rates.base)
        assertEquals(0.9, rates.rates?.get("EUR"))
    }

    private companion object {
        const val RATES_MAX_AGE = "X-Rates-Max-Age"
    }
}
