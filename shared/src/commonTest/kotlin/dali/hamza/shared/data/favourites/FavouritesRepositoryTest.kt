package dali.hamza.shared.data.favourites

import dali.hamza.shared.data.storage.ISessionStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [FavouritesRepository] Phase 4 tests: one-time migration from the legacy
 * market-preference slots (direction preserved), strict idempotence, the
 * explicit empty list, ordering/dedupe and the onboarding gate
 * (plans/option-c-implementation.md — favourites decision).
 */
class FavouritesRepositoryTest {

    /** In-memory [ISessionStorage] — the keys favourites touch, nothing more. */
    private class FakeSessionStorage : ISessionStorage {
        // named differently from their getX()/setX() overrides: on the JVM a
        // matching property would generate the same signature as the override
        var storedCurrency = "USD"
        var slots: List<String> = emptyList()
        var storedFavouriteMarkets: String? = null
        var storedOnboardingComplete = false

        override fun getCurrency(): String = storedCurrency
        override fun setCurrency(value: String) { storedCurrency = value }
        override fun getLastUpdate(): Long = 0L
        override fun setLastUpdate(timestamp: Long) = Unit
        override fun setUsername(value: String) = Unit
        override fun getMarketPreferences(): List<String> = slots
        override fun setMarketPreferences(codes: List<String>) { slots = codes }
        override fun getFavouriteMarkets(): String? = storedFavouriteMarkets
        override fun setFavouriteMarkets(json: String) { storedFavouriteMarkets = json }
        override fun getOnboardingComplete(): Boolean = storedOnboardingComplete
        override fun setOnboardingComplete(value: Boolean) { storedOnboardingComplete = value }
    }

    private fun pair(key: String): FavouritePair {
        val (base, quote) = key.split('/')
        return FavouritePair(base, quote)
    }

    @Test
    fun migrationSeedsOrderedPairsPreservingDirection() {
        val storage = FakeSessionStorage().apply {
            storedCurrency = "USD"
            slots = listOf("EUR", "GBP", "USD", "JPY")
        }

        val repository = FavouritesRepository(storage)

        // slot order kept, base skipped, every pair in the BASE's direction
        assertEquals(
            listOf(
                FavouritePair("USD", "EUR"),
                FavouritePair("USD", "GBP"),
                FavouritePair("USD", "JPY"),
            ),
            repository.favourites.value,
        )
        // legacy key untouched — rollback reads it
        assertEquals(listOf("EUR", "GBP", "USD", "JPY"), storage.slots)
        // upgrade: non-empty slots mark onboarding complete
        assertTrue(storage.storedOnboardingComplete)
    }

    @Test
    fun secondInitIsAStrictNoOp() {
        val storage = FakeSessionStorage().apply { slots = listOf("EUR", "GBP") }
        FavouritesRepository(storage)

        // the user reshapes the watchlist after the migration
        val first = FavouritesRepository(storage).apply {
            remove(FavouritePair("USD", "EUR"))
            add(FavouritePair("USD", "CHF"))
            move(0, 1)
        }
        val expected = first.favourites.value

        // relaunch: the migrated record wins — the stale slots never replay
        assertEquals(expected, FavouritesRepository(storage).favourites.value)
    }

    @Test
    fun migratedEmptyNeverReseedsAndNeverSetsOnboardingComplete() {
        val storage = FakeSessionStorage() // fresh install: no slots at all

        val repository = FavouritesRepository(storage)
        assertTrue(repository.favourites.value.isEmpty())
        assertFalse(storage.storedOnboardingComplete)

        // the user empties the list on purpose, then relaunches: the
        // deliberate emptiness must survive
        repository.replaceAll(emptyList())
        assertTrue(FavouritesRepository(storage).favourites.value.isEmpty())
    }

    @Test
    fun legacyNonEmptySlotsSetOnboardingComplete() {
        val storage = FakeSessionStorage().apply { slots = listOf("EUR") }

        FavouritesRepository(storage)

        assertTrue(storage.storedOnboardingComplete)
    }

    @Test
    fun addDedupesAndAppends() {
        val repository = FavouritesRepository(FakeSessionStorage())

        repository.add(FavouritePair("USD", "EUR"))
        repository.add(FavouritePair("USD", "EUR")) // duplicate: no-op
        repository.add(FavouritePair("USD", "GBP"))

        assertEquals(
            listOf(FavouritePair("USD", "EUR"), FavouritePair("USD", "GBP")),
            repository.favourites.value,
        )
    }

    @Test
    fun removeAndMovePreserveOrder() {
        val repository = FavouritesRepository(FakeSessionStorage()).apply {
            replaceAll(listOf(pair("USD/EUR"), pair("USD/GBP"), pair("USD/JPY"), pair("USD/CHF")))
        }

        repository.move(0, 2)
        assertEquals(
            listOf(pair("USD/GBP"), pair("USD/JPY"), pair("USD/EUR"), pair("USD/CHF")),
            repository.favourites.value,
        )

        // bad indices and same-index moves are silently ignored
        repository.move(9, 0)
        repository.move(1, 1)
        assertEquals(
            listOf(pair("USD/GBP"), pair("USD/JPY"), pair("USD/EUR"), pair("USD/CHF")),
            repository.favourites.value,
        )

        repository.remove(pair("USD/JPY"))
        assertEquals(
            listOf(pair("USD/GBP"), pair("USD/EUR"), pair("USD/CHF")),
            repository.favourites.value,
        )
    }

    @Test
    fun replaceAllDedupesAndPreservesOrder() {
        val repository = FavouritesRepository(FakeSessionStorage())

        repository.replaceAll(
            listOf(pair("USD/GBP"), pair("USD/EUR"), pair("USD/GBP"), pair("USD/CHF")),
        )

        assertEquals(
            listOf(pair("USD/GBP"), pair("USD/EUR"), pair("USD/CHF")),
            repository.favourites.value,
        )
    }

    @Test
    fun corruptRecordWithNoSlotsYieldsMigratedEmpty() {
        val storage = FakeSessionStorage().apply { storedFavouriteMarkets = "{not json" }

        val repository = FavouritesRepository(storage)

        assertTrue(repository.favourites.value.isEmpty())
        assertFalse(storage.storedOnboardingComplete)
        // the recovery persisted a migrated record: the corrupt raw never
        // replays the migration on relaunch
        assertTrue(FavouritesRepository(storage).favourites.value.isEmpty())
    }

    @Test
    fun corruptRecordIsTreatedAsMissingAndReseedsFromSlots() {
        val storage = FakeSessionStorage().apply {
            slots = listOf("EUR", "GBP")
            storedFavouriteMarkets = "<<<corrupt"
        }

        assertEquals(
            listOf(FavouritePair("USD", "EUR"), FavouritePair("USD", "GBP")),
            FavouritesRepository(storage).favourites.value,
        )
    }

    // ---- onboarding gate -------------------------------------------------

    @Test
    fun onboardingGateFreshInstallShowsOnboarding() {
        assertFalse(onboardingComplete(FakeSessionStorage()))
    }

    @Test
    fun onboardingGateUpgradeSkipsOnboarding() {
        val storage = FakeSessionStorage().apply { slots = listOf("EUR", "GBP") }

        assertTrue(onboardingComplete(storage))
    }

    @Test
    fun onboardingGateCompletedWithEmptyFavouritesStaysComplete() {
        val storage = FakeSessionStorage().apply { setOnboardingComplete(true) }

        assertTrue(onboardingComplete(storage))
    }
}
