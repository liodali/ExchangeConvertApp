package dali.hamza.shared.ui.components

import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.domain.models.Currency

/**
 * The currency picker's selection, search and order — pure and testable, so
 * the sheet and any other picker read the same rule.
 *
 * Order is always alphabetical by code: the stored table can come back in
 * insertion order (a name sync re-inserts renamed rows last), which is how a
 * currency like CZK ends up at the bottom of the list.
 *
 * Search matches the code OR the display name, case-insensitively and
 * forgiving of spaces, dots and accent marks ("u s d", "euro", "EUR" all hit).
 */
object CurrencyPickerFilter {

    /** The codes the slot may offer, given the metal/fiat constraints. */
    fun selectable(
        currencies: List<Currency>,
        fiatOnly: Boolean = false,
        metalOnly: Boolean = false,
        hideMetals: Boolean = false,
    ): List<Currency> = currencies.filter { currency ->
        val isMetal = currency.name in CurrenciesCatalog.metalCodes
        when {
            metalOnly -> isMetal
            fiatOnly -> currency.name !in CurrenciesCatalog.assetCodes
            hideMetals -> !isMetal
            else -> true
        }
    }

    /** Alphabetical by code — stable regardless of how the list arrived. */
    fun sorted(currencies: List<Currency>): List<Currency> = currencies.sortedBy { it.name }

    /** True when [query] (already trimmed by the caller or not) hits code or name. */
    fun matches(currency: Currency, query: String): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        return normalize(currency.name).contains(q) || normalize(currency.fullCountryName).contains(q)
    }

    /** Selectable, alphabetical, then narrowed by the search query. */
    fun filter(
        currencies: List<Currency>,
        query: String,
        fiatOnly: Boolean = false,
        metalOnly: Boolean = false,
        hideMetals: Boolean = false,
    ): List<Currency> = sorted(selectable(currencies, fiatOnly, metalOnly, hideMetals))
        .filter { matches(it, query) }

    /** Lowercase, accent-folded, without spaces/dots/dashes — so typing is forgiving. */
    private fun normalize(text: String): String = buildString {
        for (ch in text.lowercase()) {
            val folded = fold(ch)
            if (folded != ' ' && folded != '.' && folded != '-') append(folded)
        }
    }

    private fun fold(ch: Char): Char = when (ch) {
        'à', 'á', 'â', 'ã', 'ä', 'å' -> 'a'
        'ç' -> 'c'
        'è', 'é', 'ê', 'ë' -> 'e'
        'ì', 'í', 'î', 'ï' -> 'i'
        'ñ' -> 'n'
        'ò', 'ó', 'ô', 'õ', 'ö' -> 'o'
        'ù', 'ú', 'û', 'ü' -> 'u'
        'ý', 'ÿ' -> 'y'
        else -> ch
    }
}
