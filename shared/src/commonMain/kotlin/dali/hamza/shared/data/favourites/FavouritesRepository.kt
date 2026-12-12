package dali.hamza.shared.data.favourites

import dali.hamza.shared.data.storage.DEFAULT_CURRENCY
import dali.hamza.shared.data.storage.ISessionStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One favourite market pair with an EXPLICIT direction: [base] first,
 * [quote] second (plans/option-c-implementation.md — favourites decision).
 * A saved USD/EUR market is never inverted to match a mock.
 */
data class FavouritePair(val base: String, val quote: String) {
    /** How the pair reads on cards: 1 [base] = x [quote] → "QUOTE/BASE". */
    val display: String get() = "$quote/$base"

    /** Stable identity ("BASE/QUOTE") — dedupe, reorder keys, Rates filter. */
    val key: String get() = "$base/$quote"
}

/** Versioned storage record; pairs are ordered "BASE/QUOTE" strings. */
@Serializable
private data class FavouritesRecord(
    val version: Int = 1,
    val migrated: Boolean = false,
    val pairs: List<String> = emptyList(),
)

private val favouritesJson = Json { ignoreUnknownKeys = true }

/** Stored record, or null when missing OR corrupt (both mean "unreadable"). */
private fun readRecord(storage: ISessionStorage): FavouritesRecord? =
    storage.getFavouriteMarkets()?.let { raw ->
        runCatching { favouritesJson.decodeFromString(FavouritesRecord.serializer(), raw) }
            .getOrNull()
    }

/** Lenient pair decode — a malformed key is dropped, never a crash. */
private fun decodePairs(keys: List<String>): List<FavouritePair> =
    keys.mapNotNull { key ->
        key.split('/').takeIf { it.size == 2 }
            ?.map { part -> part.trim() }
            ?.takeIf { parts -> parts.all { it.isNotEmpty() } }
            ?.let { (base, quote) -> FavouritePair(base, quote) }
    }

/**
 * The stored favourite pairs in order, once the record was migrated.
 * Null when the record is missing, corrupt or pre-migration — callers
 * (widgets) fall back to the legacy market-preference slots.
 */
fun readFavouritePairs(storage: ISessionStorage): List<FavouritePair>? =
    readRecord(storage)?.takeIf { it.migrated }?.let { decodePairs(it.pairs) }

/**
 * Explicit market-onboarding gate (Phase 4). The completion flag decides;
 * a non-empty legacy slot list keeps upgrading installs out of onboarding.
 * An intentionally EMPTY favourites list after completion must never
 * reopen the first-launch flow.
 */
fun onboardingComplete(storage: ISessionStorage): Boolean =
    storage.getOnboardingComplete() || storage.getMarketPreferences().isNotEmpty()

/**
 * The single reactive source behind Home, Rates and Account (Option C
 * Phase 4): an ordered, uncapped list of explicit market pairs.
 *
 * One-time migration seeds from the legacy market-preference slots —
 * direction preserved, base skipped. `migrated = true` is authoritative, so
 * a deliberately emptied list is never mistaken for "not migrated" and
 * never reseeded. The legacy "market_preferences" key is never modified
 * (rollback reads it) and rate alerts are never touched.
 *
 * Mutation discipline: synchronous, like the other shared state holders —
 * every write updates the flow AND persists the record in one step, so
 * there is no torn state between memory and storage.
 */
class FavouritesRepository(private val storage: ISessionStorage) {

    private val _favourites = MutableStateFlow<List<FavouritePair>>(emptyList())

    /** The ordered watchlist. One repository instance owns it. */
    val favourites: StateFlow<List<FavouritePair>> = _favourites.asStateFlow()

    init {
        migrate()
    }

    private fun migrate() {
        val stored = readRecord(storage)
        when {
            // a completed migration owns the list — strict no-op on re-init
            stored?.migrated == true -> _favourites.value = decodePairs(stored.pairs)
            // missing, corrupt or pre-migration record: seed from the slots
            else -> {
                val base = storage.getCurrency().ifBlank { DEFAULT_CURRENCY }
                val seeded = decodePairs(storage.getMarketPreferences().map { "$base/$it" })
                    .filter { it.quote != it.base }
                    .distinct()
                _favourites.value = seeded
                persist(seeded)
                if (storage.getMarketPreferences().isNotEmpty()) {
                    storage.setOnboardingComplete(true)
                }
            }
        }
    }

    /** Append a pair; a duplicate key is a no-op. Appends at the end. */
    fun add(pair: FavouritePair) {
        mutate { current ->
            if (current.any { it.key == pair.key }) current else current + pair
        }
    }

    /** Remove a pair (identity is the key — direction matters). */
    fun remove(pair: FavouritePair) {
        mutate { current -> current.filterNot { it.key == pair.key } }
    }

    /** Reorder — bounds-checked; a bad index pair is silently ignored. */
    fun move(from: Int, to: Int) {
        mutate { current ->
            if (from == to || from !in current.indices || to !in current.indices) {
                current
            } else {
                current.toMutableList().apply { add(to, removeAt(from)) }
            }
        }
    }

    /** Bulk replace (onboarding handoff) — dedupes, preserves order. */
    fun replaceAll(pairs: List<FavouritePair>) {
        mutate { _ -> pairs.distinctBy { it.key } }
    }

    private fun mutate(transform: (List<FavouritePair>) -> List<FavouritePair>) {
        val next = transform(_favourites.value)
        if (next == _favourites.value) return
        _favourites.value = next
        persist(next)
    }

    private fun persist(pairs: List<FavouritePair>) {
        storage.setFavouriteMarkets(
            favouritesJson.encodeToString(
                FavouritesRecord.serializer(),
                FavouritesRecord(migrated = true, pairs = pairs.map { it.key }),
            ),
        )
    }
}
