package dali.hamza.shared.ui.components

import dali.hamza.shared.domain.models.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The picker's order and search: alphabetical by code no matter how the list
 * arrived (a name sync re-inserts renamed rows last), and search that hits the
 * code or the display name, forgiving of case, spaces and accents.
 */
class CurrencyPickerFilterTest {

    private val usd = Currency("USD", "US Dollar")
    private val eur = Currency("EUR", "Euro")
    private val czk = Currency("CZK", "Czech Republic Koruna")
    private val xau = Currency("XAU", "Gold")
    private val btc = Currency("BTC", "Bitcoin")
    private val all = listOf(usd, czk, eur, xau, btc)

    @Test
    fun orderIsAlphabeticalRegardlessOfInputOrder() {
        assertEquals(listOf("CZK", "EUR", "USD"), CurrencyPickerFilter.filter(listOf(usd, czk, eur), "").map { it.name })
        assertEquals(listOf("CZK", "EUR", "USD"), CurrencyPickerFilter.filter(listOf(eur, usd, czk), "").map { it.name })
    }

    @Test
    fun searchHitsTheCodeCaseInsensitively() {
        assertEquals(listOf(eur), CurrencyPickerFilter.filter(all, "eur"))
        assertEquals(listOf(usd), CurrencyPickerFilter.filter(all, "USD"))
        assertEquals(listOf(czk), CurrencyPickerFilter.filter(all, "czk"))
    }

    @Test
    fun searchHitsTheDisplayName() {
        assertEquals(listOf(eur), CurrencyPickerFilter.filter(all, "euro"))
        assertEquals(listOf(usd), CurrencyPickerFilter.filter(all, "dollar"))
        assertEquals(listOf(czk), CurrencyPickerFilter.filter(all, "koruna"))
    }

    @Test
    fun searchForgivesSpacesAndAccents() {
        assertEquals(listOf(usd), CurrencyPickerFilter.filter(all, "u s d"))
        assertEquals(listOf(eur), CurrencyPickerFilter.filter(all, "ëuro"))
    }

    @Test
    fun anUnknownTermMatchesNothing() {
        assertTrue(CurrencyPickerFilter.filter(all, "zzz").isEmpty())
    }

    @Test
    fun theSlotConstraintsStillApply() {
        // fiatOnly hides metals AND crypto; hideMetals keeps crypto
        assertEquals(listOf(czk, eur, usd), CurrencyPickerFilter.filter(all, "", fiatOnly = true))
        assertEquals(listOf(xau), CurrencyPickerFilter.filter(all, "", metalOnly = true))
        assertEquals(listOf(btc, czk, eur, usd), CurrencyPickerFilter.filter(all, "", hideMetals = true))
    }
}
